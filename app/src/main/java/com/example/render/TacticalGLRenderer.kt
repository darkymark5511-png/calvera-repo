package com.example.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.core.GameMode
import com.example.core.OperatorAppearance
import com.example.core.PlayerLoadout
import com.example.core.QualityTier
import com.example.core.Rng
import com.example.core.SuspectState
import com.example.data.CatalogDB
import com.example.data.GearDB
import com.example.data.SurfaceId
import com.example.data.missions.MissionsIndex
import com.example.data.missions.PropPlacement
import com.example.missions.MissionRunner
import com.example.world.BuiltWorld
import com.example.world.WorldBuilder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ArmoryPreset { FULL, MUZZLE, RECEIVER, OPTIC, MAGAZINE }
enum class OperatorPreset { FULL_BODY, HEAD, FACE, TORSO, LEGS, WEAPON }

class StudioCameraState {
    var yawDeg = 32f
    var pitchDeg = 12f
    var velYaw = 0f
    var velPitch = 0f
    var zoom = 1.0f
    var panX = 0f
    var panY = 0f

    var targetYaw = 32f
    var targetPitch = 12f
    var targetZoom = 1.0f
    var targetPanX = 0f
    var targetPanY = 0f
    var startYaw = 32f
    var startPitch = 12f
    var startZoom = 1.0f
    var startPanX = 0f
    var startPanY = 0f
    var transitionT = 1.0f

    fun animateTo(yaw: Float, pitch: Float, zoomVal: Float, px: Float, py: Float) {
        startYaw = yawDeg; startPitch = pitchDeg; startZoom = zoom; startPanX = panX; startPanY = panY
        targetYaw = yaw; targetPitch = pitch; targetZoom = zoomVal; targetPanX = px; targetPanY = py
        velYaw = 0f; velPitch = 0f
        transitionT = 0f
    }

    fun step(dt: Float) {
        if (transitionT < 1f) {
            transitionT = (transitionT + dt / 0.4f).coerceAtMost(1f)
            val u = 1f - (1f - transitionT) * (1f - transitionT) * (1f - transitionT)
            yawDeg = startYaw + (targetYaw - startYaw) * u
            pitchDeg = startPitch + (targetPitch - startPitch) * u
            zoom = startZoom + (targetZoom - startZoom) * u
            panX = startPanX + (targetPanX - startPanX) * u
            panY = startPanY + (targetPanY - startPanY) * u
        } else {
            yawDeg += velYaw
            pitchDeg = (pitchDeg + velPitch).coerceIn(-65f, 65f)
            velYaw *= 0.92f
            velPitch *= 0.92f
        }
    }
}

class TacticalGLRenderer(
    private val onQualityAutoSteppedDown: (QualityTier) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var mode: GameMode = GameMode.MAIN_MENU
    @Volatile var runner: MissionRunner? = null
    @Volatile var qualityTier: QualityTier = QualityTier.MEDIUM
    @Volatile var fovDeg: Float = 75f
    @Volatile var reduceMotion: Boolean = false
    @Volatile var reduceFlashing: Boolean = false
    @Volatile var previewLoadout: PlayerLoadout = PlayerLoadout()
    @Volatile var previewAppearance: OperatorAppearance = OperatorAppearance()

    val armoryCam = StudioCameraState()
    val operatorCam = StudioCameraState()

    private val shader = ShaderProgram()
    private val blitShader = BlitShaderProgram()
    private val textures = ProceduralTextures()

    private lateinit var cubeMesh: GlMesh
    private lateinit var fullscreenQuadMesh: GlMesh
    private lateinit var headMesh: GlMesh
    private lateinit var torsoLeanMesh: GlMesh
    private lateinit var torsoStdMesh: GlMesh
    private lateinit var torsoHeavyMesh: GlMesh
    private lateinit var limbArmMesh: GlMesh
    private lateinit var limbLegMesh: GlMesh
    private lateinit var contactShadowMesh: InstancedGlMesh
    private lateinit var shellCasingMesh: InstancedGlMesh

    private val propMeshes = HashMap<String, GlMesh>()
    private val instancedPropMeshes = HashMap<String, InstancedGlMesh>()
    private val weaponMeshCache = HashMap<String, GlMesh>()

    // Dynamic resolution FBO state
    private var fboId = 0
    private var fboColorTex = 0
    private var fboDepthRb = 0
    private var fboWidth = 0
    private var fboHeight = 0

    // Per-room baked static geometry batches (floors, ceilings, light panels, two-tone walls, baseboards, stairs)
    private data class StaticBatchChunk(
        val mesh: GlMesh,
        val surface: SurfaceId?,
        val colorHex: Int,
        val emR: Float,
        val emG: Float,
        val emB: Float
    )
    private data class InstancedPropGroup(
        val propType: String,
        val surface: SurfaceId,
        val items: List<PropPlacement>
    )

    private var cachedBuiltRef: BuiltWorld? = null
    private val roomStaticBatches = HashMap<String, List<StaticBatchChunk>>()
    private val roomPropGroups = HashMap<String, List<InstancedPropGroup>>()

    // Pre-allocated scratch arrays & direct buffers (ZERO per-frame heap allocations)
    private val maxInstancedCount = 96
    private val instanceFloatArray = FloatArray(maxInstancedCount * 20)
    private val instanceBuffer: FloatBuffer = ByteBuffer.allocateDirect(maxInstancedCount * 20 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private var surfaceWidth = 1280
    private var surfaceHeight = 720
    private var timeSec = 0f
    private var lastFrameNs = System.nanoTime()

    // Rolling 2-second frame-time monitor (> 22 ms steps down tier)
    private var monitorElapsed = 0f
    private var monitorFrames = 0

    // Skyline cache for Main Menu
    private data class CityTower(val x: Float, val z: Float, val w: Float, val h: Float, val d: Float, val seed: Long)
    private val skylineTowers: List<CityTower> = buildList {
        val rng = Rng(4207L)
        for (i in 0 until 42) {
            val tx = -55f + (i % 14) * 8.2f + rng.nextRange(-1.5f, 1.5f)
            val tz = -28f - (i / 14) * 12f + rng.nextRange(-2f, 2f)
            add(CityTower(tx, tz, rng.nextRange(2.4f, 4.8f), rng.nextRange(8f, 26f), rng.nextRange(2.4f, 4.8f), i.toLong()))
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        shader.compile()
        blitShader.compile()
        textures.setQualityTier(qualityTier)
        cubeMesh = ProceduralMeshLibrary.buildUnitCube()
        fullscreenQuadMesh = ProceduralMeshLibrary.buildFullscreenQuad()
        headMesh = ProceduralMeshLibrary.buildHumanHeadMesh()
        torsoLeanMesh = ProceduralMeshLibrary.buildHumanTorsoMesh("lean")
        torsoStdMesh = ProceduralMeshLibrary.buildHumanTorsoMesh("standard")
        torsoHeavyMesh = ProceduralMeshLibrary.buildHumanTorsoMesh("heavy")
        limbArmMesh = ProceduralMeshLibrary.buildLimbSegment(0.052f, 0.56f)
        limbLegMesh = ProceduralMeshLibrary.buildLimbSegment(0.072f, 0.78f)
        contactShadowMesh = ProceduralMeshLibrary.buildContactShadowMesh(maxInstancedCount)
        shellCasingMesh = ProceduralMeshLibrary.buildShellCasingMesh(32)
        cachedBuiltRef = null
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        ensureRenderTargetFbo()
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    private fun ensureRenderTargetFbo() {
        val targetW = (surfaceWidth * qualityTier.renderScale).roundToInt().coerceAtLeast(320)
        val targetH = (surfaceHeight * qualityTier.renderScale).roundToInt().coerceAtLeast(180)
        if (fboId != 0 && fboWidth == targetW && fboHeight == targetH) return

        if (fboId != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
            GLES30.glDeleteTextures(1, intArrayOf(fboColorTex), 0)
            GLES30.glDeleteRenderbuffers(1, intArrayOf(fboDepthRb), 0)
        }

        val fbos = IntArray(1)
        val texs = IntArray(1)
        val rbs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glGenRenderbuffers(1, rbs, 0)

        fboId = fbos[0]
        fboColorTex = texs[0]
        fboDepthRb = rbs[0]
        fboWidth = targetW
        fboHeight = targetH

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboColorTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, targetW, targetH, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, fboDepthRb)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, targetW, targetH)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, fboColorTex, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, fboDepthRb)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        timeSec += dt

        checkPerformanceMonitor(dt)
        textures.setQualityTier(qualityTier)
        ensureRenderTargetFbo()

        // Render scaled offscreen FBO (0.65x LOW, 0.80x MEDIUM, 1.00x HIGH)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glViewport(0, 0, fboWidth, fboHeight)
        GLES30.glUseProgram(shader.programId)
        GLES30.glUniform1i(shader.uUseInstancingLoc, 0)

        when (mode) {
            GameMode.MAIN_MENU -> renderMainMenu()
            GameMode.ARMORY_STUDIO -> {
                armoryCam.step(dt)
                renderArmoryStudio()
            }
            GameMode.OPERATOR_STUDIO -> {
                operatorCam.step(dt)
                renderOperatorStudio()
            }
            else -> renderMissionOrHq()
        }

        // Fullscreen linear blit to device screen
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(blitShader.programId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboColorTex)
        GLES30.glUniform1i(blitShader.uTexLoc, 0)
        fullscreenQuadMesh.draw()
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun checkPerformanceMonitor(dt: Float) {
        if (qualityTier == QualityTier.LOW) return
        monitorElapsed += dt
        monitorFrames++
        if (monitorElapsed >= 2.0f) {
            val avgMs = (monitorElapsed / monitorFrames.coerceAtLeast(1)) * 1000f
            monitorElapsed = 0f
            monitorFrames = 0
            if (avgMs > 22.0f) {
                val stepped = if (qualityTier == QualityTier.HIGH) QualityTier.MEDIUM else QualityTier.LOW
                qualityTier = stepped
                onQualityAutoSteppedDown(stepped)
            }
        }
    }

    private fun setupCamera(
        fov: Float, farDist: Float,
        eyeX: Float, eyeY: Float, eyeZ: Float,
        lookX: Float, lookY: Float, lookZ: Float
    ) {
        val aspect = fboWidth.toFloat() / fboHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.08f, farDist)
        Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uVpLoc, 1, false, vpMatrix, 0)
        GLES30.glUniform3f(shader.uCameraPosLoc, eyeX, eyeY, eyeZ)
    }

    private fun setLighting(
        fogR: Float, fogG: Float, fogB: Float, fogDensity: Float, amb: Float,
        dirX: Float, dirY: Float, dirZ: Float, dirR: Float, dirG: Float, dirB: Float,
        p0X: Float, p0Y: Float, p0Z: Float, p0R: Float, p0G: Float, p0B: Float,
        p1X: Float, p1Y: Float, p1Z: Float, p1R: Float, p1G: Float, p1B: Float,
        visionMode: Int = 0
    ) {
        GLES30.glUniform3f(shader.uFogColorLoc, fogR, fogG, fogB)
        GLES30.glUniform1f(shader.uFogDensityLoc, fogDensity)
        GLES30.glUniform1f(shader.uAmbientLoc, amb)
        GLES30.glUniform3f(shader.uLightDirLoc, dirX, dirY, dirZ)
        GLES30.glUniform3f(shader.uLightColorLoc, dirR, dirG, dirB)
        GLES30.glUniform3f(shader.uPointPos0Loc, p0X, p0Y, p0Z)
        GLES30.glUniform3f(shader.uPointColor0Loc, p0R, p0G, p0B)
        GLES30.glUniform3f(shader.uPointPos1Loc, p1X, p1Y, p1Z)
        GLES30.glUniform3f(shader.uPointColor1Loc, p1R, p1G, p1B)
        GLES30.glUniform1i(shader.uVisionModeLoc, visionMode)
    }

    private fun drawBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        yawDeg: Float, colorHex: Int, surface: SurfaceId? = null,
        emissiveR: Float = 0f, emissiveG: Float = 0f, emissiveB: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawBoundMesh(cubeMesh, colorHex, surface, emissiveR, emissiveG, emissiveB)
    }

    private fun drawBoundMesh(
        mesh: GlMesh, colorHex: Int, surface: SurfaceId? = null,
        emR: Float = 0f, emG: Float = 0f, emB: Float = 0f
    ) {
        GLES30.glUniform1i(shader.uUseInstancingLoc, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)

        val a = ((colorHex ushr 24) and 0xFF) / 255f
        val r = ((colorHex ushr 16) and 0xFF) / 255f
        val g = ((colorHex ushr 8) and 0xFF) / 255f
        val b = (colorHex and 0xFF) / 255f
        GLES30.glUniform4f(shader.uColorLoc, r, g, b, if (a <= 0f) 1f else a)
        GLES30.glUniform3f(shader.uEmissiveLoc, emR, emG, emB)
        GLES30.glUniform1f(shader.uRoughnessLoc, surface?.roughness ?: 0.55f)

        if (surface != null) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.getTexture(surface))
            GLES30.glUniform1i(shader.uTexLoc, 0)
            GLES30.glUniform1i(shader.uUseTexLoc, 1)
        } else {
            GLES30.glUniform1i(shader.uUseTexLoc, 0)
        }
        mesh.draw()
    }

    private fun drawInstancedBatch(
        mesh: InstancedGlMesh, count: Int,
        surface: SurfaceId?, emR: Float = 0f, emG: Float = 0f, emB: Float = 0f
    ) {
        if (count <= 0) return
        GLES30.glUniform1i(shader.uUseInstancingLoc, 1)
        GLES30.glUniform3f(shader.uEmissiveLoc, emR, emG, emB)
        GLES30.glUniform1f(shader.uRoughnessLoc, surface?.roughness ?: 0.65f)
        if (surface != null) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.getTexture(surface))
            GLES30.glUniform1i(shader.uTexLoc, 0)
            GLES30.glUniform1i(shader.uUseTexLoc, 1)
        } else {
            GLES30.glUniform1i(shader.uUseTexLoc, 0)
        }
        mesh.drawInstanced(count, instanceFloatArray, instanceBuffer)
        GLES30.glUniform1i(shader.uUseInstancingLoc, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun writeInstanceSlot(slotIdx: Int, r: Float, g: Float, b: Float, a: Float) {
        val base = slotIdx * 20
        System.arraycopy(modelMatrix, 0, instanceFloatArray, base, 16)
        instanceFloatArray[base + 16] = r
        instanceFloatArray[base + 17] = g
        instanceFloatArray[base + 18] = b
        instanceFloatArray[base + 19] = a
    }

    private fun drawCharacter(
        x: Float, y: Float, z: Float, yawDeg: Float,
        skinHex: Int, uniformHex: Int, vestHex: Int, helmetHex: Int,
        build: String, heightCm: Int, hasHelmet: Boolean,
        breathOffset: Float, handsUp: Boolean = false, downed: Boolean = false
    ) {
        val hScale = (heightCm / 180f).coerceIn(0.92f, 1.12f)
        val torsoMesh = when (build) {
            "lean" -> torsoLeanMesh
            "heavy" -> torsoHeavyMesh
            else -> torsoStdMesh
        }
        val pitchDown = if (downed) 85f else 0f

        // Torso
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + breathOffset, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (downed) Matrix.rotateM(modelMatrix, 0, pitchDown, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, 1f, hScale, 1f)
        drawBoundMesh(torsoMesh, uniformHex, SurfaceId.UNIFORM_FABRIC)

        // Head (sculpted)
        drawBoundMesh(headMesh, skinHex, null)

        // Helmet
        if (hasHelmet) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y + breathOffset, z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            if (downed) Matrix.rotateM(modelMatrix, 0, pitchDown, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, 0f, 1.70f * hScale, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.24f, 0.14f, 0.26f)
            drawBoundMesh(cubeMesh, helmetHex, SurfaceId.POLYMER)
        }

        // Ballistic Vest
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + breathOffset, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (downed) Matrix.rotateM(modelMatrix, 0, pitchDown, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, 0f, 1.21f * hScale, 0f)
        Matrix.scaleM(modelMatrix, 0, 0.44f, 0.40f, 0.28f)
        drawBoundMesh(cubeMesh, vestHex, SurfaceId.CORDURA)

        // Arms & Legs
        for (side in intArrayOf(-1, 1)) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y + breathOffset, z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            if (downed) Matrix.rotateM(modelMatrix, 0, pitchDown, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, side * 0.27f, if (handsUp) 1.38f * hScale else 0.88f * hScale, 0f)
            if (handsUp) Matrix.rotateM(modelMatrix, 0, 155f, 1f, 0f, 0f)
            drawBoundMesh(limbArmMesh, uniformHex, SurfaceId.UNIFORM_FABRIC)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y, z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            if (downed) Matrix.rotateM(modelMatrix, 0, pitchDown, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, side * 0.11f, 0.04f, 0f)
            Matrix.scaleM(modelMatrix, 0, 1f, hScale, 1f)
            drawBoundMesh(limbLegMesh, uniformHex, SurfaceId.UNIFORM_FABRIC)
        }
    }

    private fun renderMainMenu() {
        GLES30.glClearColor(0.035f, 0.052f, 0.082f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val sway = if (reduceMotion) 0f else sin(timeSec * 0.45f) * 0.14f
        setupCamera(56f, 140f, 1.4f + sway, 1.65f, 3.6f, -0.8f, 1.25f, -12f)
        setLighting(
            0.04f, 0.06f, 0.10f, 0.015f, 0.26f,
            -0.6f, -0.35f, -0.4f, 0.72f, 0.52f, 0.35f,
            -3f, 2.2f, 1.5f, 0.90f, 0.68f, 0.38f,
            3f, 2.2f, 0.5f, 0.45f, 0.58f, 0.85f
        )

        // Rooftop parapet & wet concrete floor (pass white tint so texture color isn't darkened twice)
        drawBox(0f, -0.15f, 1.5f, 14f, 0.3f, 8f, 0f, 0xFFFFFFFF.toInt(), SurfaceId.POURED_CONCRETE)
        drawBox(0f, 0.45f, -2.2f, 14f, 0.9f, 0.35f, 0f, 0xFFD0D5DC.toInt(), SurfaceId.POURED_CONCRETE)

        val uni = GearDB.uniforms.firstOrNull { it.id == previewAppearance.uniformId }?.primaryColor ?: 0xFF1F2B3D.toInt()
        val skin = GearDB.skinTones.getOrElse(previewAppearance.skinToneIdx) { GearDB.skinTones[1] }
        val breath1 = sin(timeSec * 1.4f) * 0.012f
        val breath2 = sin(timeSec * 1.4f + 1.7f) * 0.012f
        drawCharacter(0.85f, 0f, -0.8f, 198f, skin, uni, 0xFF232A33.toInt(), 0xFF22272E.toInt(), previewAppearance.bodyBuild, previewAppearance.heightCm, previewAppearance.helmetId != "helm_none", breath1)
        drawCharacter(2.05f, 0f, -0.4f, 184f, GearDB.skinTones[3], uni, 0xFF232A33.toInt(), 0xFF22272E.toInt(), "standard", 178, true, breath2)

        for (t in skylineTowers) {
            drawBox(t.x, t.h * 0.5f - 12f, t.z, t.w, t.h, t.d, 0f, 0xFF131922.toInt())
            val winY = t.h * 0.68f - 12f
            drawBox(t.x, winY, t.z + t.d * 0.51f, t.w * 0.65f, 0.25f, 0.05f, 0f, 0xFFFFFFFF.toInt(), null, 0.85f, 0.65f, 0.30f)
        }
        drawBox(-18f, -3f, -22f, 0.5f, 14f, 0.5f, 0f, 0xFF7B4824.toInt())
        drawBox(-15f, 3.5f, -22f, 8f, 0.4f, 0.4f, 0f, 0xFF7B4824.toInt())
        drawBox(22f, -5f, -45f, 44f, 0.6f, 1.6f, -12f, 0xFF28323F.toInt())
        drawBox(14f, 1f, -43f, 0.8f, 14f, 0.8f, 0f, 0xFF394452.toInt(), null, 0.35f, 0.22f, 0.08f)
        drawBox(30f, 1f, -47f, 0.8f, 14f, 0.8f, 0f, 0xFF394452.toInt(), null, 0.35f, 0.22f, 0.08f)
    }

    private fun renderArmoryStudio() {
        GLES30.glClearColor(0.06f, 0.08f, 0.11f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val dist = (0.72f / armoryCam.zoom).coerceIn(0.32f, 1.6f)
        val yawR = Math.toRadians(armoryCam.yawDeg.toDouble())
        val pitchR = Math.toRadians(armoryCam.pitchDeg.toDouble())
        val cx = armoryCam.panX
        val cy = armoryCam.panY
        val ex = cx + (sin(yawR) * cos(pitchR) * dist).toFloat()
        val ey = cy + (sin(pitchR) * dist).toFloat()
        val ez = (cos(yawR) * cos(pitchR) * dist).toFloat()

        setupCamera(45f, 20f, ex, ey, ez, cx, cy, 0f)
        setLighting(
            0.06f, 0.08f, 0.11f, 0.01f, 0.38f,
            -0.4f, -0.8f, -0.5f, 0.85f, 0.90f, 0.95f,
            0.6f, 0.8f, 0.7f, 0.72f, 0.82f, 1.0f,
            -0.6f, 0.6f, -0.6f, 0.65f, 0.55f, 0.45f
        )

        drawBox(0f, -0.26f, 0f, 0.7f, 0.04f, 0.4f, 0f, 0xFFFFFFFF.toInt(), SurfaceId.BRUSHED_STEEL)

        val weapon = CatalogDB.findWeapon(previewLoadout.primaryId) ?: CatalogDB.primaries.first()
        val hasOptic = previewLoadout.primaryAttachments.containsKey("optic")
        val hasSupp = previewLoadout.primaryAttachments["muzzle"] == "ironwood_qs9"
        val hasGrip = previewLoadout.primaryAttachments.containsKey("grip")
        val hasExt = previewLoadout.primaryAttachments.containsKey("magazine")
        val meshKey = "${weapon.id}_${hasOptic}_${hasSupp}_${hasGrip}_$hasExt"
        val wMesh = weaponMeshCache.getOrPut(meshKey) {
            ProceduralMeshLibrary.buildWeaponViewMesh(weapon.barrelLengthM, hasOptic, hasSupp, hasGrip, hasExt)
        }
        Matrix.setIdentityM(modelMatrix, 0)
        drawBoundMesh(wMesh, 0xFFFFFFFF.toInt(), SurfaceId.POLYMER)
    }

    private fun renderOperatorStudio() {
        GLES30.glClearColor(0.06f, 0.08f, 0.11f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val dist = (2.7f / operatorCam.zoom).coerceIn(0.85f, 4.2f)
        val yawR = Math.toRadians(operatorCam.yawDeg.toDouble())
        val pitchR = Math.toRadians(operatorCam.pitchDeg.toDouble())
        val cy = 0.95f + operatorCam.panY
        val ex = operatorCam.panX + (sin(yawR) * cos(pitchR) * dist).toFloat()
        val ey = cy + (sin(pitchR) * dist).toFloat()
        val ez = (cos(yawR) * cos(pitchR) * dist).toFloat()

        setupCamera(44f, 25f, ex, ey, ez, operatorCam.panX, cy, 0f)
        setLighting(
            0.06f, 0.08f, 0.11f, 0.01f, 0.36f,
            -0.5f, -0.6f, -0.4f, 0.95f, 0.88f, 0.78f,
            -1.2f, 2.0f, 1.5f, 0.75f, 0.85f, 1.0f,
            1.4f, 1.8f, -1.2f, 0.75f, 0.65f, 0.50f
        )

        drawBox(0f, -0.05f, 0f, 1.6f, 0.1f, 1.6f, 0f, 0xFFFFFFFF.toInt(), SurfaceId.SLATE_TILE)
        val skin = GearDB.skinTones.getOrElse(previewAppearance.skinToneIdx) { GearDB.skinTones[1] }
        val uni = GearDB.uniforms.firstOrNull { it.id == previewAppearance.uniformId }?.primaryColor ?: 0xFF1F2B3D.toInt()
        drawCharacter(0f, 0f, 0f, 0f, skin, uni, 0xFF28303B.toInt(), 0xFF222830.toInt(), previewAppearance.bodyBuild, previewAppearance.heightCm, previewAppearance.helmetId != "helm_none", 0f)
    }

    private fun renderMissionOrHq() {
        val r = runner ?: return
        ensureStaticBatches(r.built)

        val room = r.built.portalCuller.findRoomAt(r.playerFloor, r.playerX, r.playerZ)
        val flashWhite = if (reduceFlashing) (r.flashBlindTimer * 0.25f).coerceIn(0f, 0.5f) else (r.flashBlindTimer * 0.45f).coerceIn(0f, 0.9f)
        GLES30.glClearColor(0.05f + flashWhite, 0.07f + flashWhite, 0.10f + flashWhite, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val bobY = if (reduceMotion) 0f else sin(r.headBobPhase) * 0.025f
        val leanOffsetX = r.playerLean * 0.28f
        val yawRad = Math.toRadians(r.playerYawDeg.toDouble())
        val rightX = cos(yawRad).toFloat()
        val rightZ = -sin(yawRad).toFloat()

        val eyeX = r.playerX + rightX * leanOffsetX
        val eyeY = r.playerY + r.playerStance.eyeHeight + bobY
        val eyeZ = r.playerZ + rightZ * leanOffsetX

        val pitchRad = Math.toRadians((r.playerPitchDeg + r.recoilPitchOffset).toDouble())
        val fwdX = (-sin(yawRad) * cos(pitchRad)).toFloat()
        val fwdY = sin(pitchRad).toFloat()
        val fwdZ = (-cos(yawRad) * cos(pitchRad)).toFloat()

        val opticAttach = if (r.activeSlot == 0) CatalogDB.findAttachment(r.loadout.primaryAttachments["optic"] ?: "") else null
        val adsFovMult = 1f - r.adsBlend * (1f - (opticAttach?.zoomFovMult ?: 0.85f))
        val effectiveFov = (fovDeg * adsFovMult).coerceIn(22f, 105f)

        val visionMode = when {
            r.thermalOn -> 2
            r.nvgOn -> 1
            else -> 0
        }

        val lc = room?.lightColorHex ?: if (r.isHq) 0xFFFFE2B8.toInt() else 0xFFFFD9A8.toInt()
        val lr = ((lc ushr 16) and 0xFF) / 255f
        val lg = ((lc ushr 8) and 0xFF) / 255f
        val lb = (lc and 0xFF) / 255f
        val roomEnergy = room?.lightEnergy ?: if (r.isHq) 0.88f else 0.72f
        val roomY = r.playerFloor * WorldBuilder.FLOOR_HEIGHT + 2.85f
        val cx = if (room != null) (room.minX + room.maxX) * 0.5f else r.playerX
        val cz = if (room != null) (room.minZ + room.maxZ) * 0.5f else r.playerZ
        val spanX = if (room != null) (room.maxX - room.minX) * 0.24f else 2.5f
        val p1Gain = if (qualityTier.maxDynamicLightsPerRoom >= 2) 1.0f else 0.35f
        val ambientBase = if (r.isHq) 0.38f else 0.30f

        setupCamera(effectiveFov, qualityTier.renderDistance, eyeX, eyeY, eyeZ, eyeX + fwdX, eyeY + fwdY, eyeZ + fwdZ)
        setLighting(
            0.05f, 0.07f, 0.10f, if (r.isHq) 0.010f else 0.016f, ambientBase,
            -0.3f, -0.9f, -0.25f, 0.42f, 0.45f, 0.52f,
            cx - spanX, roomY, cz, lr * roomEnergy * 1.45f, lg * roomEnergy * 1.45f, lb * roomEnergy * 1.45f,
            cx + spanX, roomY, cz, lr * roomEnergy * 1.35f * p1Gain, lg * roomEnergy * 1.35f * p1Gain, lb * roomEnergy * 1.35f * p1Gain,
            visionMode
        )

        renderWorldGeometry(r)

        if (!r.playerDamage.downed) {
            renderFirstPersonWeapon(r, eyeX, eyeY, eyeZ, r.playerYawDeg, r.playerPitchDeg + r.recoilPitchOffset)
        }

        // Live PiP Pole Camera under door gap inside the scaled FBO
        r.poleCamDoor?.let { pDoor ->
            val pipW = (fboWidth * 0.28f).toInt()
            val pipH = (fboHeight * 0.28f).toInt()
            val pipX = fboWidth - pipW - 18
            val pipY = fboHeight - pipH - 72
            GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
            GLES30.glScissor(pipX, pipY, pipW, pipH)
            GLES30.glViewport(pipX, pipY, pipW, pipH)
            GLES30.glClearColor(0.03f, 0.06f, 0.05f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            val camY = pDoor.def.floor * WorldBuilder.FLOOR_HEIGHT + 0.14f
            setupCamera(82f, 28f, pDoor.def.x, camY, pDoor.def.z - 0.3f, pDoor.def.x, camY + 0.35f, pDoor.def.z - 6.0f)
            renderWorldGeometry(r)
            GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
            GLES30.glViewport(0, 0, fboWidth, fboHeight)
        }
    }

    private fun ensureStaticBatches(built: BuiltWorld) {
        if (cachedBuiltRef === built) return
        cachedBuiltRef = built

        roomStaticBatches.values.flatten().forEach { it.mesh.release() }
        roomStaticBatches.clear()
        roomPropGroups.clear()

        val wallsByRoom = built.wallBoxes.groupBy { it.tag }

        for (room in built.mission.rooms) {
            val builders = HashMap<Pair<SurfaceId?, Int>, MeshBuilder>()
            fun bucket(surface: SurfaceId?, colorHex: Int, emR: Float = 0f, emG: Float = 0f, emB: Float = 0f): MeshBuilder {
                val key = surface to colorHex
                return builders.getOrPut(key) { MeshBuilder() }
            }

            val fy = room.floor * WorldBuilder.FLOOR_HEIGHT
            val cx = (room.minX + room.maxX) * 0.5f
            val cz = (room.minZ + room.maxZ) * 0.5f
            val w = room.maxX - room.minX
            val d = room.maxZ - room.minZ

            // Floor slab (+Y upward normal guaranteed in MeshBuilder.addBox) — white tint so surface texture isn't squared!
            bucket(room.floorSurface, 0xFFFFFFFF.toInt()).addBox(cx, fy - 0.08f, cz, w, 0.16f, d, uvScale = 0.5f)

            if (!room.isOutdoor) {
                // Ceiling slab (-Y downward normal)
                bucket(SurfaceId.PAINTED_DRYWALL, 0xFFFFFFFF.toInt()).addBox(cx, fy + WorldBuilder.FLOOR_HEIGHT - 0.05f, cz, w, 0.10f, d, uvScale = 0.4f)

                // Recessed acoustic ceiling light panels (2 per room)
                val panelSpanX = w * 0.24f
                val panelY = fy + WorldBuilder.FLOOR_HEIGHT - 0.11f
                val panelTint = room.lightColorHex
                val pBuilder = bucket(SurfaceId.CEILING_PANEL, panelTint)
                pBuilder.addBox(cx - panelSpanX, panelY, cz, 1.45f, 0.03f, 0.65f, uvScale = 1.0f)
                pBuilder.addBox(cx + panelSpanX, panelY, cz, 1.45f, 0.03f, 0.65f, uvScale = 1.0f)
            }

            // Room walls (wainscoting + upper drywall + dark baseboards #1A1F26)
            val boxes = wallsByRoom[room.id].orEmpty()
            for (box in boxes) {
                val bw = box.maxX - box.minX
                val bh = box.maxY - box.minY
                val bd = box.maxZ - box.minZ
                val bx = (box.minX + box.maxX) * 0.5f
                val bz = (box.minZ + box.maxZ) * 0.5f
                if (box.surface == SurfaceId.PAINTED_DRYWALL && bh > 2.0f) {
                    // Dark architectural baseboard (#1A1F26)
                    bucket(null, 0xFF1A1F26.toInt()).addBox(bx, box.minY + 0.06f, bz, bw + 0.02f, 0.12f, bd + 0.02f, uvScale = 1f)
                    // Lower slate blue-grey wainscoting (#3A434E)
                    bucket(SurfaceId.DRYWALL_WAINSCOT, 0xFFFFFFFF.toInt()).addBox(bx, box.minY + 0.55f, bz, bw, 1.1f, bd, uvScale = 0.5f)
                    // Upper painted drywall (#CFD6DE)
                    bucket(SurfaceId.PAINTED_DRYWALL, 0xFFFFFFFF.toInt()).addBox(bx, box.minY + 1.1f + (bh - 1.1f) * 0.5f, bz, bw, bh - 1.1f, bd, uvScale = 0.5f)
                } else {
                    bucket(box.surface, 0xFFFFFFFF.toInt()).addBox(bx, (box.minY + box.maxY) * 0.5f, bz, bw, bh, bd, uvScale = 0.5f)
                }
            }

            // Include stairs originating in this room's floor bounds
            for (st in built.mission.stairs) {
                if (st.fromFloor == room.floor && st.x in room.minX..room.maxX && st.z in room.minZ..room.maxZ) {
                    val sfy = st.fromFloor * WorldBuilder.FLOOR_HEIGHT
                    for (stepIdx in 0 until 8) {
                        val frac = stepIdx / 8f
                        bucket(SurfaceId.POURED_CONCRETE, 0xFFFFFFFF.toInt()).addBox(
                            st.x, sfy + frac * WorldBuilder.FLOOR_HEIGHT + 0.15f, st.z - 1.4f + frac * 2.8f,
                            st.width, 0.25f, 0.42f, uvScale = 0.5f
                        )
                    }
                }
            }

            val compiled = ArrayList<StaticBatchChunk>(builders.size)
            for ((key, mb) in builders) {
                if (mb.isEmpty) continue
                val surf = key.first
                val col = key.second
                val isCeilingPanel = surf == SurfaceId.CEILING_PANEL
                val emR = if (isCeilingPanel) ((col ushr 16) and 0xFF) / 255f * 0.90f else 0f
                val emG = if (isCeilingPanel) ((col ushr 8) and 0xFF) / 255f * 0.90f else 0f
                val emB = if (isCeilingPanel) (col and 0xFF) / 255f * 0.90f else 0f
                compiled.add(StaticBatchChunk(mb.buildGlMesh(), surf, col, emR, emG, emB))
            }
            roomStaticBatches[room.id] = compiled

            // Group props by (propType, surface) inside this room for glDrawElementsInstanced
            val propsInRoom = built.mission.props.filter { it.roomId == room.id }
            roomPropGroups[room.id] = propsInRoom
                .groupBy { it.propType to it.surface }
                .map { (pair, list) -> InstancedPropGroup(pair.first, pair.second, list) }
        }
    }

    private fun renderWorldGeometry(r: MissionRunner) {
        val visible = r.visibleRooms

        // 1. Batched per-room static architecture (zero per-frame geometry allocation)
        for (roomId in visible) {
            val chunks = roomStaticBatches[roomId] ?: continue
            System.arraycopy(identityMatrix, 0, modelMatrix, 0, 16)
            for (chunk in chunks) {
                drawBoundMesh(chunk.mesh, chunk.colorHex, chunk.surface, chunk.emR, chunk.emG, chunk.emB)
            }
        }

        // 2. Doors rotating around physical hinge pivot (-0.575f local X edge)
        for (door in r.built.doors) {
            if (door.def.roomA !in visible && door.def.roomB !in visible) continue
            val fy = door.def.floor * WorldBuilder.FLOOR_HEIGHT
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, door.def.x, fy + 1.1f, door.def.z)
            Matrix.rotateM(modelMatrix, 0, door.def.yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, -0.575f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, door.openFraction * 90f, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, 0.575f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, 1.15f, 2.2f, 0.09f)
            drawBoundMesh(cubeMesh, 0xFFFFFFFF.toInt(), door.def.surface)
        }

        // 3. Instanced props (chairs, tables, banners, flagpoles, monitors, lockers, desks)
        var shadowCount = 0
        for (roomId in visible) {
            val groups = roomPropGroups[roomId] ?: continue
            for (group in groups) {
                val iMesh = instancedPropMeshes.getOrPut(group.propType) {
                    ProceduralMeshLibrary.buildInstancedPropMesh(group.propType, maxInstancedCount)
                }
                val isBannerOrMap = group.propType == "unit_banner" || group.propType == "flagpole"
                if (isBannerOrMap) GLES30.glDisable(GLES30.GL_CULL_FACE)

                var count = 0
                for (prop in group.items) {
                    if (count >= maxInstancedCount) break
                    val py = prop.floor * WorldBuilder.FLOOR_HEIGHT
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                    if (prop.yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                    writeInstanceSlot(count, 1f, 1f, 1f, 1f)
                    count++
                }
                drawInstancedBatch(iMesh, count, group.surface)
                if (isBannerOrMap) GLES30.glEnable(GLES30.GL_CULL_FACE)
            }
        }

        // 4. HQ 3D Relief Briefing Map & Glowing Sector Pins + 3-Lane Firing Range Targets
        if (r.isHq) {
            if ("hq_briefing" in visible) {
                drawBox(0f, 0.85f, -5f, 1.95f, 0.08f, 1.15f, 0f, 0xFFFFFFFF.toInt(), SurfaceId.FRAMED_MAP)
                for (m in MissionsIndex.all) {
                    val px = -0.82f + m.mapPinX * 1.64f
                    val pz = -5.48f + m.mapPinY * 0.96f
                    drawBox(px, 0.94f, pz, 0.045f, 0.11f, 0.045f, 0f, 0xFFFFC145.toInt(), null, 0.65f, 0.45f, 0.08f)
                }
            }
            if ("hq_range" in visible) {
                val fy = 2 * WorldBuilder.FLOOR_HEIGHT
                for (rt in r.built.rangeTargets) {
                    val col = if (rt.hitDownTimer > 0f) 0xFF4E5863.toInt() else 0xFFD99B26.toInt()
                    val h = if (rt.hitDownTimer > 0f) 0.2f else 1.55f
                    drawBox(rt.x, fy + h * 0.5f, rt.z, 0.55f, h, 0.08f, 0f, col, SurfaceId.PAINTED_STEEL)
                }
            }
        }

        // 5. Evidence items
        for (ev in r.remainingEvidence) {
            if (ev.roomId !in visible) continue
            drawBox(ev.x, ev.floor * WorldBuilder.FLOOR_HEIGHT + 0.82f, ev.z, 0.34f, 0.10f, 0.24f, 0f, 0xFFD99B26.toInt(), SurfaceId.OAK_VENEER, 0.22f, 0.15f, 0.02f)
        }

        // 6. World-space Squad, Suspects & Civilians (strictly decoupled from camera view transform)
        for (m in r.squad) {
            if (r.isHq && m.floor != r.playerFloor) continue
            val breath = if (reduceMotion) 0f else sin(m.idlePhase) * 0.012f
            drawCharacter(m.x, m.y, m.z, m.yawDeg, GearDB.skinTones[m.profile.skinToneIdx], 0xFF2B3E59.toInt(), 0xFF28313D.toInt(), 0xFF20252C.toInt(), "standard", 181, true, breath, false, m.damage.downed)
            if (shadowCount < maxInstancedCount) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, m.x, m.y, m.z)
                writeInstanceSlot(shadowCount++, 0.04f, 0.05f, 0.07f, 0.42f)
            }
        }
        for (s in r.suspects) {
            if (s.roomId !in visible && s.floor != r.playerFloor) continue
            val shirt = if (s.spawn.armored) 0xFF2E343D.toInt() else 0xFF6B3E39.toInt()
            drawCharacter(s.x, s.y, s.z, s.yawDeg, GearDB.skinTones[1], shirt, if (s.spawn.armored) 0xFF20252B.toInt() else shirt, 0xFF1F2328.toInt(), "standard", 180, false, 0f, s.state == SuspectState.SURRENDERED, s.damage.downed)
            if (shadowCount < maxInstancedCount) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, s.x, s.y, s.z)
                writeInstanceSlot(shadowCount++, 0.04f, 0.05f, 0.07f, 0.42f)
            }
        }
        for (c in r.civilians) {
            if (c.evacuated) continue
            if (c.roomId !in visible && c.floor != r.playerFloor) continue
            val cloth = if (c.isHostage) 0xFF475C72.toInt() else 0xFF6B737D.toInt()
            drawCharacter(c.x, c.y, c.z, c.yawDeg, GearDB.skinTones[2], cloth, cloth, cloth, "lean", 174, false, 0f, false, c.damage.downed)
            if (shadowCount < maxInstancedCount) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, c.x, c.y, c.z)
                writeInstanceSlot(shadowCount++, 0.04f, 0.05f, 0.07f, 0.40f)
            }
        }

        // Grounded contact shadows (1 instanced draw call)
        if (shadowCount > 0) {
            drawInstancedBatch(contactShadowMesh, shadowCount, null)
        }

        // 7. Instanced Ejected Brass Shell Casings (1 instanced draw call)
        var casingCount = 0
        for (c in r.shellCasings) {
            if (!c.active || c.floor != r.playerFloor) continue
            if (casingCount >= 32) break
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, c.x, c.y, c.z)
            Matrix.rotateM(modelMatrix, 0, c.yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
            writeInstanceSlot(casingCount++, 0.85f, 0.68f, 0.24f, 1.0f)
        }
        if (casingCount > 0) {
            drawInstancedBatch(shellCasingMesh, casingCount, SurfaceId.BRUSHED_STEEL)
        }

        // 8. Bullet tracers & decals
        for (t in r.tracers) {
            if (!t.active) continue
            val mx = (t.x0 + t.x1) * 0.5f
            val my = (t.y0 + t.y1) * 0.5f
            val mz = (t.z0 + t.z1) * 0.5f
            drawBox(mx, my, mz, 0.03f, 0.03f, 0.35f, r.playerYawDeg, 0xFFFFD980.toInt(), null, 0.95f, 0.72f, 0.25f)
        }
        for (d in r.decals) {
            if (!d.active) continue
            val col = if (d.kind == 2) 0xFF6B1A18.toInt() else 0xFF1A1E22.toInt()
            drawBox(d.x, d.y + 0.01f, d.z, 0.14f, 0.02f, 0.14f, 0f, col)
        }
    }

    private fun renderFirstPersonWeapon(r: MissionRunner, eyeX: Float, eyeY: Float, eyeZ: Float, yawDeg: Float, pitchDeg: Float) {
        val w = r.activeWeapon()
        val hasOptic = r.activeSlot == 0 && r.loadout.primaryAttachments.containsKey("optic")
        val hasSupp = r.activeSlot == 0 && r.loadout.primaryAttachments["muzzle"] == "ironwood_qs9"
        val hasGrip = r.activeSlot == 0 && r.loadout.primaryAttachments.containsKey("grip")
        val hasExt = r.activeSlot == 0 && r.loadout.primaryAttachments.containsKey("magazine")
        val meshKey = "${w.id}_${hasOptic}_${hasSupp}_${hasGrip}_$hasExt"
        val wMesh = weaponMeshCache.getOrPut(meshKey) {
            ProceduralMeshLibrary.buildWeaponViewMesh(w.barrelLengthM, hasOptic, hasSupp, hasGrip, hasExt)
        }

        val adsX = 0.20f * (1f - r.adsBlend)
        val adsY = -0.17f * (1f - r.adsBlend * 0.42f)
        val adsZ = -0.42f + r.adsBlend * 0.08f
        val recoilZ = if (r.muzzleFlashTimer > 0f) 0.028f else 0f

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, adsX, adsY, adsZ + recoilZ)
        drawBoundMesh(wMesh, 0xFF282E36.toInt(), SurfaceId.POLYMER)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, adsX - 0.03f, adsY - 0.04f, adsZ - 0.12f)
        Matrix.scaleM(modelMatrix, 0, 0.055f, 0.05f, 0.14f)
        drawBoundMesh(cubeMesh, 0xFF2B221E.toInt(), SurfaceId.LEATHER_GLOVES)

        if (r.muzzleFlashTimer > 0f) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, adsX, adsY + 0.03f, adsZ - 0.22f - w.barrelLengthM)
            Matrix.scaleM(modelMatrix, 0, 0.14f, 0.14f, 0.02f)
            drawBoundMesh(cubeMesh, 0xFFFFD480.toInt(), null, 0.9f, 0.65f, 0.2f)
        }
    }
}
