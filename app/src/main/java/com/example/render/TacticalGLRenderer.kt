package com.example.render

import android.content.res.AssetManager
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.combat.Ballistics
import com.example.combat.DamageTracker
import com.example.core.GameMode
import com.example.core.OperatorAppearance
import com.example.core.PlayerLoadout
import com.example.core.QualityTier
import com.example.core.Rng
import com.example.core.SuspectState
import com.example.core.WeaponTuning
import com.example.data.CatalogDB
import com.example.data.GearDB
import com.example.data.RosterDB
import com.example.data.SurfaceId
import com.example.data.WeaponClass
import com.example.data.WeaponDef
import com.example.data.missions.LightingMode
import com.example.data.missions.MissionsIndex
import com.example.data.missions.PropPlacement
import com.example.data.missions.StairDef
import com.example.missions.MissionRunner
import com.example.world.BuiltWorld
import com.example.world.WorldBuilder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class ArmoryPreset { FULL, MUZZLE, RECEIVER, OPTIC, MAGAZINE }
enum class OperatorPreset { FULL_BODY, HEAD, FACE, TORSO, LEGS, WEAPON }

data class ObjectiveMarker2D(
    val id: String,
    val kind: String,
    val labelKey: String,
    val nx: Float,
    val ny: Float,
    val onScreen: Boolean,
    val distanceM: Float
)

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
    private val onQualityAutoSteppedDown: (QualityTier) -> Unit,
    private val assetManager: AssetManager? = null
) : GLSurfaceView.Renderer {

    @Volatile var mode: GameMode = GameMode.MAIN_MENU
    @Volatile var runner: MissionRunner? = null
    @Volatile var qualityTier: QualityTier = QualityTier.MEDIUM
    @Volatile var autoAdjustQuality: Boolean = true
    @Volatile var bodyCamEnabled: Boolean = false
    @Volatile var armoryInspectOperator: Boolean = false
    @Volatile var armoryInspectWeaponId: String? = null
    @Volatile var gpuRendererName: String = ""
    @Volatile var fovDeg: Float = 75f
    @Volatile var reduceMotion: Boolean = false
    @Volatile var reduceFlashing: Boolean = false
    @Volatile var motionBlurEnabled: Boolean = true
    @Volatile var previewLoadout: PlayerLoadout = PlayerLoadout()
    @Volatile var previewAppearance: OperatorAppearance = OperatorAppearance()
    @Volatile var previewTuning: WeaponTuning = WeaponTuning()
    @Volatile var hqDetainedSuspectCount: Int = 1
    @Volatile var latestObjectiveMarkers: List<ObjectiveMarker2D> = emptyList()

    val armoryCam = StudioCameraState()
    val operatorCam = StudioCameraState()

    private val shader = ShaderProgram()
    private val shadowShader = ShadowShaderProgram()
    private val blitShader = BlitShaderProgram()
    private val textures = ProceduralTextures()

    private lateinit var cubeMesh: GlMesh
    private lateinit var fullscreenQuadMesh: GlMesh
    private lateinit var floorDiscMesh: GlMesh
    private lateinit var doorFrameMesh: GlMesh
    private lateinit var doorLeafMesh: GlMesh
    private lateinit var headMesh: GlMesh
    private lateinit var helmetMesh: GlMesh
    private lateinit var torsoLeanMesh: GlMesh
    private lateinit var torsoStdMesh: GlMesh
    private lateinit var torsoHeavyMesh: GlMesh
    private lateinit var carrierLeanMesh: GlMesh
    private lateinit var carrierStdMesh: GlMesh
    private lateinit var carrierHeavyMesh: GlMesh
    private lateinit var limbUpperArmMesh: GlMesh
    private lateinit var limbForearmMesh: GlMesh
    private lateinit var limbThighMesh: GlMesh
    private lateinit var limbCalfMesh: GlMesh
    private lateinit var bootMesh: GlMesh
    private lateinit var mercChestRigMesh: GlMesh
    private lateinit var balaclavaMaskMesh: GlMesh
    private lateinit var lowerGaiterMesh: GlMesh
    private lateinit var tacticalCapMesh: GlMesh
    private lateinit var eyeScleraMesh: GlMesh
    private lateinit var eyeIrisMesh: GlMesh
    private lateinit var eyePupilMesh: GlMesh
    private lateinit var eyebrowMesh: GlMesh
    private lateinit var facialHairMeshes: List<GlMesh>
    private lateinit var hairStyleMeshes: List<GlMesh>
    private lateinit var chinStrapMesh: GlMesh
    private lateinit var goggleFrameMesh: GlMesh
    private lateinit var commsHeadsetMesh: GlMesh
    private lateinit var nvgMountMesh: GlMesh
    private lateinit var thirdPersonHandMesh: GlMesh
    private lateinit var hairCapMesh: GlMesh
    private lateinit var hoodieCollarMesh: GlMesh
    private lateinit var tacticalGogglesMesh: GlMesh
    private var humanBaseMesh: GlMesh? = null
    private var humanRigMeshes: HumanRigMeshes? = null
    private lateinit var tacticalCrateMesh: GlMesh
    private lateinit var hvacUnitMesh: GlMesh
    private lateinit var fpLeftSleeveMesh: GlMesh
    private lateinit var fpRightSleeveMesh: GlMesh
    private lateinit var fpLeftHandMesh: GlMesh
    private lateinit var fpRightHandMesh: GlMesh
    private lateinit var fpWatchMesh: GlMesh
    private lateinit var grenadeFlashMesh: GlMesh
    private lateinit var grenadeFragMesh: GlMesh
    private lateinit var grenadeBreachMesh: GlMesh
    private lateinit var gibArmMesh: GlMesh
    private lateinit var gibLegMesh: GlMesh
    private lateinit var stumpCapMesh: GlMesh
    private lateinit var volConeMesh: GlMesh
    private lateinit var contactShadowMesh: InstancedGlMesh
    private lateinit var shellCasingMesh: InstancedGlMesh

    private val instancedPropMeshes = HashMap<String, InstancedGlMesh>()
    private val vehiclePartsCache = HashMap<String, VehicleMeshParts>()
    private val weaponPartsCache = HashMap<String, WeaponViewParts>()

    private var lastMonitoredMode: GameMode = GameMode.MAIN_MENU
    private var lastMonitoredTier: QualityTier = QualityTier.MEDIUM

    // Dynamic resolution FBO state
    private var fboId = 0
    private var fboColorTex = 0
    private var fboDepthRb = 0
    private var fboWidth = 0
    private var fboHeight = 0

    // Real-time depth shadow map FBO (active across all quality tiers)
    private var shadowFboId = 0
    private var shadowDepthTex = 0
    private var shadowSize = 0
    private val lightViewMatrix = FloatArray(16)
    private val lightProjMatrix = FloatArray(16)
    private val lightVpMatrix = FloatArray(16)
    private var activeShadowPass = false

    // Per-room baked static geometry batches
    private data class StaticBatchChunk(
        val mesh: GlMesh,
        val surface: SurfaceId?,
        val colorHex: Int,
        val emR: Float,
        val emG: Float,
        val emB: Float,
        val castsShadow: Boolean,
        val isCeilingPanel: Boolean = false
    )
    private data class InstancedPropGroup(
        val propType: String,
        val surface: SurfaceId,
        val items: List<PropPlacement>
    )

    private var cachedBuiltRef: BuiltWorld? = null
    private val roomStaticBatches = HashMap<String, List<StaticBatchChunk>>()
    private val roomPropGroups = HashMap<String, List<InstancedPropGroup>>()
    private val surroundingCityBatches = ArrayList<StaticBatchChunk>()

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
    private val actorRootMat = FloatArray(16)
    private val actorSpineMat = FloatArray(16)
    private val actorHeadMat = FloatArray(16)
    private val actorHeadBaseMat = FloatArray(16)
    private val actorLimbMat = FloatArray(16)
    private val projWorldVec = FloatArray(4)
    private val projClipVec = FloatArray(4)

    private var surfaceWidth = 1280
    private var surfaceHeight = 720
    private var timeSec = 0f
    private var lastFrameNs = System.nanoTime()

    // Motion blur & damage vignette state
    private var lastCamYawDeg = 0f
    private var lastCamPitchDeg = 0f
    private var blurVecX = 0f
    private var blurVecY = 0f
    private var blurStrength = 0f
    private var damagePulse = 0f

    // Rolling frame-time monitor (> 42 ms steps down tier after startup warmup)
    private var monitorElapsed = 0f
    private var monitorFrames = 0
    private var warmupFrames = 0

    // Skyline cache for Main Menu
    private data class CityTower(val x: Float, val z: Float, val w: Float, val h: Float, val d: Float, val seed: Long)
    private val skylineTowers: List<CityTower> = buildList {
        val rng = Rng(4207L)
        for (i in 0 until 42) {
            val tx = -55f + (i % 14) * 8.2f + rng.nextRange(-1.5f, 1.5f)
            val tz = -26f - (i / 14) * 12f + rng.nextRange(-2f, 2f)
            add(CityTower(tx, tz, rng.nextRange(2.4f, 4.8f), rng.nextRange(8f, 26f), rng.nextRange(2.4f, 4.8f), i.toLong()))
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        gpuRendererName = runCatching { GLES30.glGetString(GLES30.GL_RENDERER) ?: "" }.getOrDefault("")
        shader.compile()
        shadowShader.compile()
        blitShader.compile()
        textures.setQualityTier(qualityTier)
        textures.prewarmAsync(qualityTier)
        cubeMesh = ProceduralMeshLibrary.buildUnitCube()
        fullscreenQuadMesh = ProceduralMeshLibrary.buildFullscreenQuad()
        floorDiscMesh = ProceduralMeshLibrary.buildFloorDiscMesh()
        doorFrameMesh = ProceduralMeshLibrary.buildDoorFrameMesh(1.18f, 2.22f, 0.296f)
        doorLeafMesh = ProceduralMeshLibrary.buildDoorLeafMesh(1.15f, 2.20f, 0.075f)
        headMesh = ProceduralMeshLibrary.buildHumanHeadMesh()
        helmetMesh = ProceduralMeshLibrary.buildHelmetMesh()
        torsoLeanMesh = ProceduralMeshLibrary.buildHumanTorsoMesh("lean")
        torsoStdMesh = ProceduralMeshLibrary.buildHumanTorsoMesh("standard")
        torsoHeavyMesh = ProceduralMeshLibrary.buildHumanTorsoMesh("heavy")
        carrierLeanMesh = ProceduralMeshLibrary.buildPlateCarrierMesh("lean")
        carrierStdMesh = ProceduralMeshLibrary.buildPlateCarrierMesh("standard")
        carrierHeavyMesh = ProceduralMeshLibrary.buildPlateCarrierMesh("heavy")
        limbUpperArmMesh = ProceduralMeshLibrary.buildDownwardLimbSegment(0.056f, 0.28f, 0.044f)
        limbForearmMesh = ProceduralMeshLibrary.buildDownwardLimbSegment(0.046f, 0.28f, 0.036f)
        limbThighMesh = ProceduralMeshLibrary.buildDownwardLimbSegment(0.084f, 0.40f, 0.066f)
        limbCalfMesh = ProceduralMeshLibrary.buildDownwardLimbSegment(0.064f, 0.40f, 0.050f)
        bootMesh = ProceduralMeshLibrary.buildBootMesh()
        mercChestRigMesh = ProceduralMeshLibrary.buildMercChestRigMesh()
        balaclavaMaskMesh = ProceduralMeshLibrary.buildBalaclavaMaskMesh()
        lowerGaiterMesh = ProceduralMeshLibrary.buildLowerGaiterMesh()
        tacticalCapMesh = ProceduralMeshLibrary.buildTacticalCapMesh()
        eyeScleraMesh = ProceduralMeshLibrary.buildEyeScleraMesh()
        eyeIrisMesh = ProceduralMeshLibrary.buildEyeIrisMesh()
        eyePupilMesh = ProceduralMeshLibrary.buildEyePupilAndLidsMesh()
        eyebrowMesh = ProceduralMeshLibrary.buildEyebrowMesh()
        facialHairMeshes = (0..3).map { ProceduralMeshLibrary.buildFacialHairMesh(it) }
        hairStyleMeshes = (0..4).map { ProceduralMeshLibrary.buildHairStyleMesh(it) }
        chinStrapMesh = ProceduralMeshLibrary.buildHelmetChinStrapMesh()
        goggleFrameMesh = ProceduralMeshLibrary.buildGoggleFrameMesh()
        commsHeadsetMesh = ProceduralMeshLibrary.buildCommsHeadsetMesh()
        nvgMountMesh = ProceduralMeshLibrary.buildNvgMountMesh()
        thirdPersonHandMesh = ProceduralMeshLibrary.buildThirdPersonHandMesh()
        hairCapMesh = ProceduralMeshLibrary.buildHairCapMesh()
        hoodieCollarMesh = ProceduralMeshLibrary.buildHoodieCollarMesh()
        tacticalGogglesMesh = ProceduralMeshLibrary.buildTacticalGogglesMesh()
        humanBaseMesh = ModelLoader.loadNormalizedHumanMesh(assetManager)
        humanRigMeshes = ModelLoader.loadSlicedHumanRig(assetManager)
        tacticalCrateMesh = MeshBuilder().apply {
            addChamferedBox(0f, 0.36f, 0f, 1.15f, 0.70f, 0.80f, 0.03f)
            addChamferedBox(0f, 0.72f, 0f, 1.19f, 0.08f, 0.84f, 0.015f)
            addBox(-0.36f, 0.38f, 0.41f, 0.08f, 0.22f, 0.03f)
            addBox(0.36f, 0.38f, 0.41f, 0.08f, 0.22f, 0.03f)
        }.buildGlMesh()
        hvacUnitMesh = MeshBuilder().apply {
            addChamferedBox(0f, 0.56f, 0f, 1.80f, 1.10f, 1.15f, 0.04f)
            addCylinder(0.45f, 1.10f, 0f, 0.34f, 0.14f, 14)
            addCylinder(-0.45f, 1.10f, 0f, 0.34f, 0.14f, 14)
            addChamferedBox(0f, 0.56f, 0.59f, 1.32f, 0.65f, 0.04f, 0.008f)
        }.buildGlMesh()
        fpLeftSleeveMesh = ProceduralMeshLibrary.buildFirstPersonArmSleeveMesh(isLeft = true)
        fpRightSleeveMesh = ProceduralMeshLibrary.buildFirstPersonArmSleeveMesh(isLeft = false)
        fpLeftHandMesh = ProceduralMeshLibrary.buildFirstPersonGlovedHandMesh(isLeft = true)
        fpRightHandMesh = ProceduralMeshLibrary.buildFirstPersonGlovedHandMesh(isLeft = false)
        fpWatchMesh = ProceduralMeshLibrary.buildTacticalWatchMesh()
        grenadeFlashMesh = ProceduralMeshLibrary.buildGrenadeMesh("FLASH")
        grenadeFragMesh = ProceduralMeshLibrary.buildGrenadeMesh("FRAG")
        grenadeBreachMesh = ProceduralMeshLibrary.buildGrenadeMesh("BREACH")
        gibArmMesh = ProceduralMeshLibrary.buildGibMesh(isArm = true)
        gibLegMesh = ProceduralMeshLibrary.buildGibMesh(isArm = false)
        stumpCapMesh = ProceduralMeshLibrary.buildWoundStumpCapMesh()
        volConeMesh = ProceduralMeshLibrary.buildVolumetricConeMesh()
        contactShadowMesh = ProceduralMeshLibrary.buildContactShadowMesh(maxInstancedCount)
        shellCasingMesh = ProceduralMeshLibrary.buildShellCasingMesh(32)
        weaponPartsCache.clear()
        vehiclePartsCache.clear()
        instancedPropMeshes.clear()
        cachedBuiltRef = null
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        ensureRenderTargetFbo()
        ensureShadowMapFbo()
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    private fun ensureShadowMapFbo() {
        val targetSize = qualityTier.shadowMapSize.coerceIn(512, 1024)
        if (shadowFboId != 0 && shadowSize == targetSize) return

        if (shadowFboId != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(shadowFboId), 0)
            GLES30.glDeleteTextures(1, intArrayOf(shadowDepthTex), 0)
        }

        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        shadowFboId = fbos[0]
        shadowDepthTex = texs[0]
        shadowSize = targetSize

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24,
            targetSize, targetSize, 0, GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFboId)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowDepthTex, 0)
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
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
        textures.beginFrame()
        textures.setQualityTier(qualityTier)
        ensureRenderTargetFbo()
        ensureShadowMapFbo()

        when (mode) {
            GameMode.LOADING -> {
                blurStrength = 0f; damagePulse = 0f
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
                GLES30.glViewport(0, 0, fboWidth, fboHeight)
                GLES30.glClearColor(0.031f, 0.043f, 0.063f, 1f)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            }
            GameMode.MAIN_MENU -> {
                blurStrength = 0f; damagePulse = 0f
                renderMainMenu()
            }
            GameMode.MISSION_SELECT -> {
                blurStrength = 0f; damagePulse = 0f
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
                GLES30.glViewport(0, 0, fboWidth, fboHeight)
                GLES30.glClearColor(0.031f, 0.039f, 0.055f, 1f)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            }
            GameMode.ARMORY_STUDIO -> {
                blurStrength = 0f; damagePulse = 0f
                if (armoryInspectOperator) operatorCam.step(dt) else armoryCam.step(dt)
                renderArmoryStudio()
            }
            GameMode.OPERATOR_STUDIO -> {
                blurStrength = 0f; damagePulse = 0f
                operatorCam.step(dt)
                renderOperatorStudio()
            }
            else -> renderMissionOrHq(dt)
        }

        val activeFlashBlind = if (mode == GameMode.MISSION || mode == GameMode.HQ) {
            (runner?.flashBlindTimer ?: 0f)
        } else 0f
        val activeBodyCam = if (bodyCamEnabled && (mode == GameMode.MISSION || mode == GameMode.HQ)) 1 else 0

        // Single-pass mobile-tuned screen-space linear + motion-blur + flash glare + bodycam + blood vignette blit
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUseProgram(blitShader.programId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboColorTex)
        GLES30.glUniform1i(blitShader.uTexLoc, 0)
        GLES30.glUniform2f(blitShader.uBlurVecLoc, blurVecX, blurVecY)
        GLES30.glUniform1f(blitShader.uBlurStrengthLoc, blurStrength)
        GLES30.glUniform1i(blitShader.uMotionBlurEnabledLoc, if (motionBlurEnabled && !reduceMotion) 1 else 0)
        GLES30.glUniform1f(blitShader.uDamagePulseLoc, damagePulse)
        GLES30.glUniform1f(blitShader.uFlashBlindLoc, activeFlashBlind)
        GLES30.glUniform1i(blitShader.uReduceFlashingLoc, if (reduceFlashing) 1 else 0)
        GLES30.glUniform1i(blitShader.uBodyCamEnabledLoc, activeBodyCam)
        GLES30.glUniform1f(blitShader.uTimeSecLoc, timeSec)
        GLES30.glUniform1f(blitShader.uAspectLoc, surfaceWidth.toFloat() / surfaceHeight.toFloat().coerceAtLeast(1f))
        fullscreenQuadMesh.draw()
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    fun prewarmTextures() {
        textures.prewarmAsync(qualityTier)
    }

    fun shutdown() {
        textures.shutdown()
    }

    private fun checkPerformanceMonitor(dt: Float) {
        if (mode != lastMonitoredMode || qualityTier != lastMonitoredTier) {
            lastMonitoredMode = mode
            lastMonitoredTier = qualityTier
            warmupFrames = 0
            monitorElapsed = 0f
            monitorFrames = 0
            return
        }
        if (!autoAdjustQuality || (mode != GameMode.MISSION && mode != GameMode.HQ)) {
            monitorElapsed = 0f
            monitorFrames = 0
            return
        }
        if (warmupFrames < 120) {
            warmupFrames++
            return
        }
        if (qualityTier == QualityTier.LOW) return
        monitorElapsed += dt
        monitorFrames++
        if (monitorElapsed >= 6.0f) {
            val avgMs = (monitorElapsed / monitorFrames.coerceAtLeast(1)) * 1000f
            monitorElapsed = 0f
            monitorFrames = 0
            if (avgMs > 54.0f) {
                val stepped = when (qualityTier) {
                    QualityTier.ULTRA -> QualityTier.HIGH
                    QualityTier.HIGH -> QualityTier.MEDIUM
                    else -> QualityTier.LOW
                }
                qualityTier = stepped
                lastMonitoredTier = stepped
                warmupFrames = 0
                onQualityAutoSteppedDown(stepped)
            }
        }
    }

    private fun computeLightVp(
        targetX: Float, targetY: Float, targetZ: Float,
        dirX: Float, dirY: Float, dirZ: Float,
        orthoHalf: Float
    ) {
        val len = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(0.001f)
        val lx = targetX - (dirX / len) * 16f
        val ly = targetY - (dirY / len) * 16f
        val lz = targetZ - (dirZ / len) * 16f
        Matrix.setLookAtM(lightViewMatrix, 0, lx, ly, lz, targetX, targetY, targetZ, 0f, 1f, 0f)
        Matrix.orthoM(lightProjMatrix, 0, -orthoHalf, orthoHalf, -orthoHalf, orthoHalf, 1.5f, 36f)
        Matrix.multiplyMM(lightVpMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)
    }

    private fun beginShadowPass(
        targetX: Float, targetY: Float, targetZ: Float,
        dirX: Float, dirY: Float, dirZ: Float,
        orthoHalf: Float
    ) {
        computeLightVp(targetX, targetY, targetZ, dirX, dirY, dirZ, orthoHalf)
        activeShadowPass = true
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFboId)
        GLES30.glViewport(0, 0, shadowSize, shadowSize)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glPolygonOffset(2.2f, 3.0f)
        GLES30.glUseProgram(shadowShader.programId)
        GLES30.glUniformMatrix4fv(shadowShader.uLightVpLoc, 1, false, lightVpMatrix, 0)
        GLES30.glUniform1i(shadowShader.uUseInstancingLoc, 0)
    }

    private fun endShadowPassAndBindMainFbo(shadowEnabled: Boolean, worldCreaseStrength: Float) {
        activeShadowPass = false
        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glViewport(0, 0, fboWidth, fboHeight)
        GLES30.glUseProgram(shader.programId)
        GLES30.glUniform1i(shader.uUseInstancingLoc, 0)
        GLES30.glUniformMatrix4fv(shader.uLightVpLoc, 1, false, lightVpMatrix, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glUniform1i(shader.uShadowMapLoc, 3)
        GLES30.glUniform1i(shader.uShadowEnabledLoc, if (shadowEnabled) 1 else 0)
        GLES30.glUniform1f(shader.uShadowTexelSizeLoc, 1f / shadowSize.coerceAtLeast(1))
        GLES30.glUniform1f(shader.uWorldCreaseStrengthLoc, worldCreaseStrength)
    }

    private fun setupCamera(
        fov: Float, farDist: Float,
        eyeX: Float, eyeY: Float, eyeZ: Float,
        lookX: Float, lookY: Float, lookZ: Float,
        rollDeg: Float = 0f
    ) {
        val aspect = fboWidth.toFloat() / fboHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.08f, farDist)
        if (abs(rollDeg) > 0.01f) {
            val fx = lookX - eyeX; val fy = lookY - eyeY; val fz = lookZ - eyeZ
            val fLen = sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(0.0001f)
            val nfx = fx / fLen; val nfy = fy / fLen; val nfz = fz / fLen
            // right = normalize(fwd x (0,1,0)) = (-nfz, 0, nfx)
            var rx = -nfz; var rz = nfx
            val rLen = sqrt(rx * rx + rz * rz).coerceAtLeast(0.0001f)
            rx /= rLen; rz /= rLen
            // baseUp = right x fwd
            val ux = -nfy * rz
            val uy = rz * nfx - rx * nfz
            val uz = rx * nfy
            val rr = Math.toRadians(rollDeg.toDouble())
            val c = cos(rr).toFloat()
            val s = sin(rr).toFloat()
            val upX = ux * c + rx * s
            val upY = uy * c
            val upZ = uz * c + rz * s
            Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, lookX, lookY, lookZ, upX, upY, upZ)
        } else {
            Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        }
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uVpLoc, 1, false, vpMatrix, 0)
        GLES30.glUniform3f(shader.uCameraPosLoc, eyeX, eyeY, eyeZ)
    }

    private fun setLighting(
        fogR: Float, fogG: Float, fogB: Float, fogDensity: Float, amb: Float,
        dirX: Float, dirY: Float, dirZ: Float, dirR: Float, dirG: Float, dirB: Float,
        p0X: Float, p0Y: Float, p0Z: Float, p0R: Float, p0G: Float, p0B: Float,
        p1X: Float, p1Y: Float, p1Z: Float, p1R: Float, p1G: Float, p1B: Float,
        visionMode: Int = 0,
        flashOn: Boolean = false,
        flashDirX: Float = 0f,
        flashDirY: Float = 0f,
        flashDirZ: Float = -1f,
        flashLightPosX: Float = 0f,
        flashLightPosY: Float = 0f,
        flashLightPosZ: Float = 0f,
        flashLightColR: Float = 0f,
        flashLightColG: Float = 0f,
        flashLightColB: Float = 0f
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
        GLES30.glUniform1i(shader.uFlashOnLoc, if (flashOn) 1 else 0)
        GLES30.glUniform3f(shader.uFlashDirLoc, flashDirX, flashDirY, flashDirZ)
        GLES30.glUniform3f(shader.uFlashLightPosLoc, flashLightPosX, flashLightPosY, flashLightPosZ)
        GLES30.glUniform3f(shader.uFlashLightColLoc, flashLightColR, flashLightColG, flashLightColB)
    }

    private fun drawBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        yawDeg: Float, colorHex: Int, surface: SurfaceId? = null,
        emissiveR: Float = 0f, emissiveG: Float = 0f, emissiveB: Float = 0f,
        metallicOverride: Float = -1f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawBoundMesh(cubeMesh, colorHex, surface, emissiveR, emissiveG, emissiveB, false, null, metallicOverride)
    }

    private fun bindPbrSurface(surface: SurfaceId?, isSkin: Boolean, metallicOverride: Float) {
        if (isSkin) {
            val pack = textures.getSkinPack()
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pack.albedoTex)
            GLES30.glUniform1i(shader.uTexLoc, 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pack.normalTex)
            GLES30.glUniform1i(shader.uNormalTexLoc, 1)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pack.armTex)
            GLES30.glUniform1i(shader.uArmTexLoc, 2)
            GLES30.glUniform1i(shader.uUseTexLoc, 1)
            GLES30.glUniform1i(shader.uUsePbrLoc, 1)
            GLES30.glUniform1f(shader.uMetallicLoc, 0f)
            GLES30.glUniform1f(shader.uRoughnessLoc, 0.48f)
        } else if (surface != null) {
            val pack = textures.getPbrPack(surface)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pack.albedoTex)
            GLES30.glUniform1i(shader.uTexLoc, 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pack.normalTex)
            GLES30.glUniform1i(shader.uNormalTexLoc, 1)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pack.armTex)
            GLES30.glUniform1i(shader.uArmTexLoc, 2)
            GLES30.glUniform1i(shader.uUseTexLoc, 1)
            GLES30.glUniform1i(shader.uUsePbrLoc, 1)
            GLES30.glUniform1f(shader.uRoughnessLoc, surface.roughness)
            GLES30.glUniform1f(shader.uMetallicLoc, if (metallicOverride >= 0f) metallicOverride else surface.metallic)
        } else {
            GLES30.glUniform1i(shader.uUseTexLoc, 0)
            GLES30.glUniform1i(shader.uUsePbrLoc, 0)
            GLES30.glUniform1f(shader.uRoughnessLoc, 0.55f)
            GLES30.glUniform1f(shader.uMetallicLoc, if (metallicOverride >= 0f) metallicOverride else 0f)
        }
        GLES30.glUniform1i(shader.uIsSkinLoc, if (isSkin) 1 else 0)
    }

    private fun drawBoundMesh(
        mesh: GlMesh, colorHex: Int, surface: SurfaceId? = null,
        emR: Float = 0f, emG: Float = 0f, emB: Float = 0f,
        isSkin: Boolean = false,
        injuries: DamageTracker? = null,
        metallicOverride: Float = -1f
    ) {
        if (activeShadowPass) {
            GLES30.glUniform1i(shadowShader.uUseInstancingLoc, 0)
            GLES30.glUniformMatrix4fv(shadowShader.uModelLoc, 1, false, modelMatrix, 0)
            mesh.draw()
            return
        }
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
        if (injuries != null) {
            GLES30.glUniform4f(shader.uInjuryZonesLoc, injuries.headWound, injuries.torsoWound, injuries.armWound, injuries.legWound)
        } else {
            GLES30.glUniform4f(shader.uInjuryZonesLoc, 0f, 0f, 0f, 0f)
        }
        bindPbrSurface(surface, isSkin, metallicOverride)
        mesh.draw()
    }

    private fun drawCustomTexDisc(colorHex: Int, texId: Int, roughness: Float = 0.08f) {
        if (activeShadowPass) return
        GLES30.glUniform1i(shader.uUseInstancingLoc, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
        val a = ((colorHex ushr 24) and 0xFF) / 255f
        val r = ((colorHex ushr 16) and 0xFF) / 255f
        val g = ((colorHex ushr 8) and 0xFF) / 255f
        val b = (colorHex and 0xFF) / 255f
        GLES30.glUniform4f(shader.uColorLoc, r, g, b, if (a <= 0f) 1f else a)
        GLES30.glUniform3f(shader.uEmissiveLoc, 0f, 0f, 0f)
        GLES30.glUniform4f(shader.uInjuryZonesLoc, 0f, 0f, 0f, 0f)
        GLES30.glUniform1i(shader.uIsSkinLoc, 0)
        GLES30.glUniform1i(shader.uUsePbrLoc, 0)
        GLES30.glUniform1f(shader.uRoughnessLoc, roughness)
        GLES30.glUniform1f(shader.uMetallicLoc, 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glUniform1i(shader.uTexLoc, 0)
        GLES30.glUniform1i(shader.uUseTexLoc, 1)
        floorDiscMesh.draw()
    }

    private fun drawInstancedBatch(
        mesh: InstancedGlMesh, count: Int,
        surface: SurfaceId?, emR: Float = 0f, emG: Float = 0f, emB: Float = 0f
    ) {
        if (count <= 0) return
        if (activeShadowPass) {
            GLES30.glUniform1i(shadowShader.uUseInstancingLoc, 1)
            mesh.drawInstanced(count, instanceFloatArray, instanceBuffer)
            GLES30.glUniform1i(shadowShader.uUseInstancingLoc, 0)
            GLES30.glBindVertexArray(0)
            return
        }
        GLES30.glUniform1i(shader.uUseInstancingLoc, 1)
        GLES30.glUniform3f(shader.uEmissiveLoc, emR, emG, emB)
        GLES30.glUniform4f(shader.uInjuryZonesLoc, 0f, 0f, 0f, 0f)
        bindPbrSurface(surface, isSkin = false, metallicOverride = -1f)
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

    private fun getWeaponParts(
        w: WeaponDef,
        hasOptic: Boolean,
        hasLaser: Boolean,
        hasLight: Boolean,
        hasSupp: Boolean,
        hasGrip: Boolean,
        hasStock: Boolean,
        hasExt: Boolean,
        tuning: WeaponTuning
    ): WeaponViewParts {
        val key = "${w.id}_${w.weaponClass.name}_${hasOptic}_${hasLaser}_${hasLight}_${hasSupp}_${hasGrip}_${hasStock}_${hasExt}_${(tuning.opticRailOffset * 100f).roundToInt()}_${(tuning.stockPullOffset * 100f).roundToInt()}"
        return weaponPartsCache.getOrPut(key) {
            ProceduralMeshLibrary.buildWeaponViewParts(
                weaponClass = w.weaponClass,
                barrelLengthM = w.barrelLengthM,
                hasOptic = hasOptic,
                hasLaser = hasLaser,
                hasLight = hasLight,
                hasSuppressor = hasSupp,
                hasGrip = hasGrip,
                hasStockAttach = hasStock,
                hasExtendedMag = hasExt,
                opticRailOffset = tuning.opticRailOffset,
                stockPullOffset = tuning.stockPullOffset
            )
        }
    }

    private fun drawWeaponPartsAtCurrentModel(
        parts: WeaponViewParts,
        hasOptic: Boolean,
        hasAccessories: Boolean
    ) {
        drawBoundMesh(parts.receiverGunmetal, 0xFF47505D.toInt(), SurfaceId.PAINTED_STEEL, metallicOverride = 0.68f)
        drawBoundMesh(parts.steelBarrelAndBolt, 0xFF7B8592.toInt(), SurfaceId.BRUSHED_STEEL, metallicOverride = 0.90f)
        drawBoundMesh(parts.polymerFurniture, 0xFF282E36.toInt(), SurfaceId.POLYMER, metallicOverride = 0.05f)
        if (hasOptic) {
            drawBoundMesh(parts.opticHousing, 0xFF343B44.toInt(), SurfaceId.PAINTED_STEEL, metallicOverride = 0.60f)
        }
        if (hasAccessories && parts.railAccessories.vertexCount > 0) {
            drawBoundMesh(parts.railAccessories, 0xFF594F42.toInt(), SurfaceId.POLYMER, metallicOverride = 0.20f)
        }
    }

    private fun applyJointEuler(mat: FloatArray, e: JointEuler) {
        if (e.yawY != 0f) Matrix.rotateM(mat, 0, e.yawY, 0f, 1f, 0f)
        if (e.pitchX != 0f) Matrix.rotateM(mat, 0, e.pitchX, 1f, 0f, 0f)
        if (e.rollZ != 0f) Matrix.rotateM(mat, 0, e.rollZ, 0f, 0f, 1f)
    }

    private fun darkenColor(hex: Int, factor: Float): Int {
        val a = (hex ushr 24) and 0xFF
        val r = (((hex ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((hex ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((hex and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun setHeadFeatureOffset(dx: Float, dy: Float, dz: Float) {
        System.arraycopy(actorHeadBaseMat, 0, modelMatrix, 0, 16)
        if (dx != 0f || dy != 0f || dz != 0f) {
            Matrix.translateM(modelMatrix, 0, dx, dy, dz)
        }
    }

    private fun drawCharacterHeadFeatures(
        profile: CharacterVisualProfile,
        isSwat: Boolean,
        eyeDy: Float,
        faceDz: Float,
        crownDy: Float
    ) {
        val mode = profile.headwearMode
        val fullVisor = mode == HeadwearMode.HELMET_FULL_VISOR
        val faceUncovered = mode == HeadwearMode.OPEN_FACE ||
            mode == HeadwearMode.HELMET_ONLY ||
            mode == HeadwearMode.TACTICAL_CAP

        // 1. 3D Sculpted Eyes (sclera, colored iris, pupil/lids) & Eyebrows — visible even in open-eye balaclavas & gaiters!
        if (!activeShadowPass && !fullVisor) {
            setHeadFeatureOffset(0f, eyeDy, faceDz)
            drawBoundMesh(eyeScleraMesh, 0xFFF4F6FA.toInt(), null)
            drawBoundMesh(eyeIrisMesh, profile.eyeHex, null)
            drawBoundMesh(eyePupilMesh, 0xFF14171D.toInt(), null)
            drawBoundMesh(eyebrowMesh, profile.hairHex, null)
        }

        // 2. Sculpted Facial Hair (only when lower face is exposed so it never clips through gaiters/balaclavas)
        if (!activeShadowPass && faceUncovered && profile.facialHairMeshIdx in facialHairMeshes.indices) {
            setHeadFeatureOffset(0f, eyeDy * 0.85f, faceDz)
            drawBoundMesh(facialHairMeshes[profile.facialHairMeshIdx], profile.hairHex, SurfaceId.CARPET)
        }

        // 3. Unique 3D Hairstyles (or low bun tucking cleanly out from under patrol cap)
        if (profile.hairStyleMeshIdx in hairStyleMeshes.indices) {
            val drawFullHair = mode == HeadwearMode.OPEN_FACE || mode == HeadwearMode.LOWER_GAITER_ONLY
            val drawCapBun = mode == HeadwearMode.TACTICAL_CAP && profile.hairStyleMeshIdx == 3
            if (drawFullHair || drawCapBun) {
                setHeadFeatureOffset(0f, crownDy, faceDz * 0.45f)
                drawBoundMesh(hairStyleMeshes[profile.hairStyleMeshIdx], profile.hairHex, SurfaceId.CARPET)
            }
        }

        // 4. Open-eye Balaclavas, Lower Face Gaiters, Tactical Caps & Contoured FAST Helmets + Chin Straps
        if (mode == HeadwearMode.HELMET_BALACLAVA || mode == HeadwearMode.BALACLAVA_ONLY) {
            setHeadFeatureOffset(0f, eyeDy * 0.50f, faceDz * 0.85f)
            drawBoundMesh(balaclavaMaskMesh, profile.headgearHex, SurfaceId.UNIFORM_FABRIC)
        }
        if (mode == HeadwearMode.HELMET_GAITER || mode == HeadwearMode.LOWER_GAITER_ONLY || fullVisor) {
            setHeadFeatureOffset(0f, eyeDy * 0.60f, faceDz * 0.85f)
            drawBoundMesh(lowerGaiterMesh, if (fullVisor) 0xFF1C2026.toInt() else profile.headgearHex, SurfaceId.UNIFORM_FABRIC)
        }
        if (mode == HeadwearMode.TACTICAL_CAP) {
            setHeadFeatureOffset(0f, crownDy, faceDz * 0.45f)
            drawBoundMesh(tacticalCapMesh, profile.headgearHex, SurfaceId.UNIFORM_FABRIC)
            if (isSwat) {
                drawBoundMesh(commsHeadsetMesh, 0xFF272D35.toInt(), SurfaceId.POLYMER)
            }
        }

        val drawsHelmet = mode == HeadwearMode.HELMET_ONLY ||
            mode == HeadwearMode.HELMET_BALACLAVA ||
            mode == HeadwearMode.HELMET_GAITER ||
            fullVisor
        if (drawsHelmet) {
            setHeadFeatureOffset(0f, crownDy, faceDz * 0.45f)
            drawBoundMesh(helmetMesh, profile.helmetHex, SurfaceId.POLYMER)
            setHeadFeatureOffset(0f, eyeDy * 0.70f, faceDz * 0.55f)
            drawBoundMesh(chinStrapMesh, 0xFF1D2229.toInt(), SurfaceId.CORDURA)
            if (isSwat) {
                setHeadFeatureOffset(0f, crownDy, faceDz * 0.45f)
                drawBoundMesh(commsHeadsetMesh, 0xFF272D35.toInt(), SurfaceId.POLYMER)
                drawBoundMesh(nvgMountMesh, 0xFF2A313A.toInt(), SurfaceId.BRUSHED_STEEL, metallicOverride = 0.72f)
            }
        }

        // 5. Two-part Ballistic Polycarbonate Goggles (worn over eyes OR mounted cleanly on helmet forehead)
        if (!activeShadowPass) {
            if (fullVisor) {
                setHeadFeatureOffset(0f, eyeDy, faceDz)
                drawBoundMesh(goggleFrameMesh, 0xFF1D2229.toInt(), SurfaceId.POLYMER)
                drawBoundMesh(tacticalGogglesMesh, 0xFF2C3744.toInt(), SurfaceId.SAFETY_GLASS, metallicOverride = 0.56f)
            } else {
                when (profile.goggleMode) {
                    GoggleMode.OVER_EYES_CLEAR, GoggleMode.OVER_EYES_TINTED -> {
                        setHeadFeatureOffset(0f, eyeDy, faceDz)
                        drawBoundMesh(goggleFrameMesh, 0xFF232830.toInt(), SurfaceId.POLYMER)
                        val metal = if (profile.goggleMode == GoggleMode.OVER_EYES_TINTED) 0.52f else 0.34f
                        drawBoundMesh(tacticalGogglesMesh, profile.goggleTintHex, SurfaceId.SAFETY_GLASS, metallicOverride = metal)
                    }
                    GoggleMode.ON_HELMET_FOREHEAD -> {
                        System.arraycopy(actorHeadBaseMat, 0, modelMatrix, 0, 16)
                        Matrix.translateM(modelMatrix, 0, 0f, crownDy + 1.652f + 0.024f, faceDz * 0.45f + 0.005f + 0.018f)
                        Matrix.rotateM(modelMatrix, 0, -28f, 1f, 0f, 0f)
                        Matrix.translateM(modelMatrix, 0, 0f, -1.652f, -0.005f)
                        drawBoundMesh(goggleFrameMesh, 0xFF232830.toInt(), SurfaceId.POLYMER)
                        drawBoundMesh(tacticalGogglesMesh, profile.goggleTintHex, SurfaceId.SAFETY_GLASS, metallicOverride = 0.36f)
                    }
                    GoggleMode.NONE -> Unit
                }
            }
        }
    }

    private fun drawCharacter(
        x: Float, y: Float, z: Float, yawDeg: Float,
        skinHex: Int, uniformHex: Int, vestHex: Int, helmetHex: Int,
        build: String, heightCm: Int, hasHelmet: Boolean,
        breathOffset: Float, handsUp: Boolean = false, downed: Boolean = false,
        armed: Boolean = false, injuries: DamageTracker? = null,
        weaponDef: WeaponDef? = null,
        hasArmoredVest: Boolean = true,
        isSwat: Boolean = false,
        hasBalaclava: Boolean = false,
        hasHoodie: Boolean = false,
        moveSpeed: Float = 0f,
        isSprinting: Boolean = false,
        isAds: Boolean = false,
        flinchBlend: Float = 0f,
        kneeling: Boolean = false,
        phaseOffset: Float = 0f,
        visualProfile: CharacterVisualProfile? = null
    ) {
        val prof = visualProfile ?: CharacterVisualProfile(
            skinHex = skinHex,
            eyeHex = GearDB.eyeColors[0],
            hairHex = 0xFF261E19.toInt(),
            hairStyleMeshIdx = 0,
            facialHairMeshIdx = -1,
            headwearMode = when {
                hasHelmet && hasBalaclava -> HeadwearMode.HELMET_BALACLAVA
                hasHelmet -> HeadwearMode.HELMET_ONLY
                hasBalaclava -> HeadwearMode.BALACLAVA_ONLY
                else -> HeadwearMode.OPEN_FACE
            },
            goggleMode = if (hasHelmet) GoggleMode.ON_HELMET_FOREHEAD else GoggleMode.NONE,
            headgearHex = 0xFF1F242B.toInt(),
            helmetHex = helmetHex,
            torsoHex = uniformHex,
            pantsHex = if (isSwat) darkenColor(uniformHex, 0.90f) else if (hasArmoredVest) 0xFF282D36.toInt() else 0xFF2F3B4D.toInt(),
            vestHex = vestHex,
            build = build,
            heightCm = heightCm
        )
        val effSkin = prof.skinHex
        val effUniform = prof.torsoHex
        val effVest = prof.vestHex
        val effPants = prof.pantsHex
        val effBuild = prof.build
        val effHeightCm = prof.heightCm

        val hScale = (effHeightCm / 180f).coerceIn(0.92f, 1.12f)
        val wScale = when (effBuild) {
            "lean" -> 0.95f
            "heavy" -> 1.07f
            else -> 1.0f
        }
        val torsoMesh = when (effBuild) {
            "lean" -> torsoLeanMesh
            "heavy" -> torsoHeavyMesh
            else -> torsoStdMesh
        }
        val carrierMesh = when (effBuild) {
            "lean" -> carrierLeanMesh
            "heavy" -> carrierHeavyMesh
            else -> carrierStdMesh
        }
        val pose = CharacterAnimator.solvePose(
            CharacterPoseInput(
                timeSec = timeSec,
                phaseOffset = phaseOffset,
                moveSpeed = moveSpeed,
                isSprinting = isSprinting,
                isAds = isAds,
                flinchBlend = flinchBlend,
                handsUp = handsUp,
                kneeling = kneeling,
                downed = downed,
                armed = armed && !handsUp && !downed,
                isSwat = isSwat,
                weaponClass = weaponDef?.weaponClass ?: WeaponClass.CARBINE,
                breathOffset = breathOffset
            )
        )

        Matrix.setIdentityM(actorRootMat, 0)
        Matrix.translateM(actorRootMat, 0, x, y + pose.pelvisOffsetY, z)
        Matrix.rotateM(actorRootMat, 0, yawDeg, 0f, 1f, 0f)
        if (pose.downedPitchDeg != 0f) Matrix.rotateM(actorRootMat, 0, pose.downedPitchDeg, 1f, 0f, 0f)
        if (pose.pelvisYawY != 0f) Matrix.rotateM(actorRootMat, 0, pose.pelvisYawY, 0f, 1f, 0f)
        Matrix.scaleM(actorRootMat, 0, wScale, hScale, wScale)

        val pantsHex = effPants
        val bootHex = 0xFF1F242A.toInt()
        val handCol = if (isSwat || armed) 0xFF262B32.toInt() else effSkin
        val handSurf = if (isSwat || armed) SurfaceId.LEATHER_GLOVES else null
        val handIsSkin = !isSwat && !armed

        val rig = humanRigMeshes
        if (rig != null) {
            val meta = rig.rigMeta
            val pelvP = meta.pelvisPivot
            val spnP = meta.spinePivot
            val hdP = meta.headPivot

            // Pelvis
            System.arraycopy(actorRootMat, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, pelvP.first, pelvP.second, pelvP.third)
            rig.meshFor(HumanPartId.PELVIS)?.let { drawBoundMesh(it, pantsHex, SurfaceId.UNIFORM_FABRIC, injuries = injuries) }

            // Spine -> Upper Torso
            System.arraycopy(actorRootMat, 0, actorSpineMat, 0, 16)
            Matrix.translateM(actorSpineMat, 0, spnP.first, spnP.second, spnP.third)
            applyJointEuler(actorSpineMat, pose.torso)
            System.arraycopy(actorSpineMat, 0, modelMatrix, 0, 16)
            rig.meshFor(HumanPartId.UPPER_TORSO)?.let { drawBoundMesh(it, effUniform, SurfaceId.UNIFORM_FABRIC, injuries = injuries) }

            // Head & Neck (rotated around head pivot above spine)
            System.arraycopy(actorSpineMat, 0, actorHeadMat, 0, 16)
            Matrix.translateM(actorHeadMat, 0, hdP.first - spnP.first, hdP.second - spnP.second, hdP.third - spnP.third)
            applyJointEuler(actorHeadMat, pose.head)
            System.arraycopy(actorHeadMat, 0, modelMatrix, 0, 16)
            rig.meshFor(HumanPartId.HEAD_NECK)?.let { drawBoundMesh(it, effSkin, null, isSkin = true, injuries = injuries) }

            // Left & Right Arms (shoulder -> elbow -> wrist/hand in canonical -Y space)
            for (side in intArrayOf(1, -1)) {
                val isLeft = side > 0
                val severed = if (isLeft) (injuries?.leftArmSevered == true) else (injuries?.rightArmSevered == true)
                val shP = if (isLeft) meta.leftShoulderPivot else meta.rightShoulderPivot
                System.arraycopy(actorSpineMat, 0, actorLimbMat, 0, 16)
                Matrix.translateM(actorLimbMat, 0, shP.first - spnP.first, shP.second - spnP.second, shP.third - spnP.third)
                if (severed) {
                    if (!activeShadowPass) {
                        System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                        drawBoundMesh(stumpCapMesh, 0xFF5A0A0D.toInt(), null, injuries = injuries)
                    }
                } else {
                    applyJointEuler(actorLimbMat, if (isLeft) pose.leftUpperArm else pose.rightUpperArm)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    rig.meshFor(if (isLeft) HumanPartId.LEFT_UPPER_ARM else HumanPartId.RIGHT_UPPER_ARM)?.let {
                        drawBoundMesh(it, effUniform, SurfaceId.UNIFORM_FABRIC, injuries = injuries)
                    }

                    val upperLen = if (isLeft) meta.leftUpperArmLen else meta.rightUpperArmLen
                    Matrix.translateM(actorLimbMat, 0, 0f, -upperLen, 0f)
                    applyJointEuler(actorLimbMat, if (isLeft) pose.leftForearm else pose.rightForearm)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    val foreCol = if (!isSwat && !hasArmoredVest && !hasHoodie) effSkin else effUniform
                    val foreSurf = if (!isSwat && !hasArmoredVest && !hasHoodie) null else SurfaceId.UNIFORM_FABRIC
                    rig.meshFor(if (isLeft) HumanPartId.LEFT_FOREARM else HumanPartId.RIGHT_FOREARM)?.let {
                        drawBoundMesh(it, foreCol, foreSurf, isSkin = foreSurf == null, injuries = injuries)
                    }

                    val foreLen = if (isLeft) meta.leftForearmLen else meta.rightForearmLen
                    Matrix.translateM(actorLimbMat, 0, 0f, -foreLen, 0f)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    rig.meshFor(if (isLeft) HumanPartId.LEFT_HAND else HumanPartId.RIGHT_HAND)?.let {
                        drawBoundMesh(it, handCol, handSurf, isSkin = handIsSkin, injuries = injuries)
                    }
                }
            }

            // Left & Right Legs (hip -> knee -> ankle/boot in canonical -Y space)
            for (side in intArrayOf(1, -1)) {
                val isLeft = side > 0
                val severed = if (isLeft) (injuries?.leftLegSevered == true) else (injuries?.rightLegSevered == true)
                val hipP = if (isLeft) meta.leftHipPivot else meta.rightHipPivot
                System.arraycopy(actorRootMat, 0, actorLimbMat, 0, 16)
                Matrix.translateM(actorLimbMat, 0, hipP.first, hipP.second, hipP.third)
                if (severed) {
                    if (!activeShadowPass) {
                        System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                        drawBoundMesh(stumpCapMesh, 0xFF5A0A0D.toInt(), null, injuries = injuries)
                    }
                } else {
                    applyJointEuler(actorLimbMat, if (isLeft) pose.leftThigh else pose.rightThigh)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    rig.meshFor(if (isLeft) HumanPartId.LEFT_THIGH else HumanPartId.RIGHT_THIGH)?.let {
                        drawBoundMesh(it, pantsHex, SurfaceId.UNIFORM_FABRIC, injuries = injuries)
                    }

                    val thLen = if (isLeft) meta.leftThighLen else meta.rightThighLen
                    Matrix.translateM(actorLimbMat, 0, 0f, -thLen, 0f)
                    applyJointEuler(actorLimbMat, if (isLeft) pose.leftCalf else pose.rightCalf)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    rig.meshFor(if (isLeft) HumanPartId.LEFT_CALF else HumanPartId.RIGHT_CALF)?.let {
                        drawBoundMesh(it, pantsHex, SurfaceId.UNIFORM_FABRIC, injuries = injuries)
                    }

                    val caLen = if (isLeft) meta.leftCalfLen else meta.rightCalfLen
                    Matrix.translateM(actorLimbMat, 0, 0f, -caLen, 0f)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    rig.meshFor(if (isLeft) HumanPartId.LEFT_BOOT else HumanPartId.RIGHT_BOOT)?.let {
                        drawBoundMesh(it, bootHex, SurfaceId.LEATHER_GLOVES, injuries = injuries)
                    }
                }
            }

            // Modular Vest / Chest Rig anchored to rotated spine
            if (hasArmoredVest) {
                System.arraycopy(actorSpineMat, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, -spnP.first, -spnP.second, -spnP.third)
                drawBoundMesh(carrierMesh, effVest, SurfaceId.CORDURA, injuries = injuries)
            } else if (armed && !isSwat) {
                System.arraycopy(actorSpineMat, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, -spnP.first, -spnP.second, -spnP.third)
                drawBoundMesh(mercChestRigMesh, effVest, SurfaceId.CORDURA, injuries = injuries)
            }

            // Headwear, Eyes, Facial Hair & Ballistic Goggles flush-aligned to human_base.glb head landmarks
            System.arraycopy(actorHeadMat, 0, actorHeadBaseMat, 0, 16)
            Matrix.translateM(actorHeadBaseMat, 0, -hdP.first, -hdP.second, -hdP.third)
            val faceDz = (meta.headFaceFrontZ - 0.110f).coerceIn(-0.028f, 0.028f)
            val eyeDy = (meta.headEyeLevelY - 1.646f).coerceIn(-0.025f, 0.025f)
            val crownDy = (meta.headCrownY - 1.772f).coerceIn(-0.024f, 0.024f)
            drawCharacterHeadFeatures(prof, isSwat, eyeDy, faceDz, crownDy)

            val usesHelmet = prof.headwearMode == HeadwearMode.HELMET_ONLY ||
                prof.headwearMode == HeadwearMode.HELMET_BALACLAVA ||
                prof.headwearMode == HeadwearMode.HELMET_GAITER ||
                prof.headwearMode == HeadwearMode.HELMET_FULL_VISOR
            if (hasHoodie && !usesHelmet) {
                System.arraycopy(actorSpineMat, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, -spnP.first, -spnP.second, -spnP.third)
                drawBoundMesh(hoodieCollarMesh, effUniform, SurfaceId.UNIFORM_FABRIC)
            }
        } else {
            // Articulated Procedural Fallback (canonical -Y downward limbs matching CharacterAnimator)
            val spnY = 1.00f
            val hdY = 1.46f
            System.arraycopy(actorRootMat, 0, actorSpineMat, 0, 16)
            Matrix.translateM(actorSpineMat, 0, 0f, spnY, 0f)
            applyJointEuler(actorSpineMat, pose.torso)

            System.arraycopy(actorSpineMat, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, 0f, -spnY, 0f)
            drawBoundMesh(torsoMesh, effUniform, SurfaceId.UNIFORM_FABRIC, injuries = injuries)

            System.arraycopy(actorSpineMat, 0, actorHeadMat, 0, 16)
            Matrix.translateM(actorHeadMat, 0, 0f, hdY - spnY, 0f)
            applyJointEuler(actorHeadMat, pose.head)
            System.arraycopy(actorHeadMat, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, 0f, -hdY, 0f)
            drawBoundMesh(headMesh, effSkin, null, isSkin = true, injuries = injuries)

            val shoulderW = when (effBuild) {
                "lean" -> 0.21f
                "heavy" -> 0.26f
                else -> 0.23f
            }
            for (side in intArrayOf(1, -1)) {
                val isLeft = side > 0
                val armSevered = if (isLeft) (injuries?.leftArmSevered == true) else (injuries?.rightArmSevered == true)
                System.arraycopy(actorSpineMat, 0, actorLimbMat, 0, 16)
                Matrix.translateM(actorLimbMat, 0, side * shoulderW, 1.38f - spnY, 0f)
                if (armSevered) {
                    if (!activeShadowPass) {
                        System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                        drawBoundMesh(stumpCapMesh, 0xFF5A0A0D.toInt(), null, injuries = injuries)
                    }
                } else {
                    applyJointEuler(actorLimbMat, if (isLeft) pose.leftUpperArm else pose.rightUpperArm)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    drawBoundMesh(limbUpperArmMesh, effUniform, SurfaceId.UNIFORM_FABRIC, injuries = injuries)

                    Matrix.translateM(actorLimbMat, 0, 0f, -0.28f, 0f)
                    applyJointEuler(actorLimbMat, if (isLeft) pose.leftForearm else pose.rightForearm)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    val foreCol = if (!isSwat && !hasArmoredVest && !hasHoodie) effSkin else effUniform
                    val foreSurf = if (!isSwat && !hasArmoredVest && !hasHoodie) null else SurfaceId.UNIFORM_FABRIC
                    drawBoundMesh(limbForearmMesh, foreCol, foreSurf, isSkin = foreSurf == null, injuries = injuries)

                    Matrix.translateM(actorLimbMat, 0, 0f, -0.28f, 0f)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    drawBoundMesh(thirdPersonHandMesh, handCol, handSurf, isSkin = handIsSkin, injuries = injuries)
                }

                val legSevered = if (isLeft) (injuries?.leftLegSevered == true) else (injuries?.rightLegSevered == true)
                System.arraycopy(actorRootMat, 0, actorLimbMat, 0, 16)
                Matrix.translateM(actorLimbMat, 0, side * 0.11f, 0.86f, 0f)
                if (legSevered) {
                    if (!activeShadowPass) {
                        System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                        drawBoundMesh(stumpCapMesh, 0xFF5A0A0D.toInt(), null, injuries = injuries)
                    }
                } else {
                    applyJointEuler(actorLimbMat, if (isLeft) pose.leftThigh else pose.rightThigh)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    drawBoundMesh(limbThighMesh, pantsHex, SurfaceId.UNIFORM_FABRIC, injuries = injuries)

                    Matrix.translateM(actorLimbMat, 0, 0f, -0.40f, 0f)
                    applyJointEuler(actorLimbMat, if (isLeft) pose.leftCalf else pose.rightCalf)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    drawBoundMesh(limbCalfMesh, pantsHex, SurfaceId.UNIFORM_FABRIC, injuries = injuries)

                    Matrix.translateM(actorLimbMat, 0, 0f, -0.40f, 0f)
                    System.arraycopy(actorLimbMat, 0, modelMatrix, 0, 16)
                    drawBoundMesh(bootMesh, bootHex, SurfaceId.LEATHER_GLOVES, injuries = injuries)
                }
            }

            if (hasArmoredVest) {
                System.arraycopy(actorSpineMat, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, 0f, -spnY, 0f)
                drawBoundMesh(carrierMesh, effVest, SurfaceId.CORDURA, injuries = injuries)
            } else if (armed && !isSwat) {
                System.arraycopy(actorSpineMat, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, 0f, -spnY, 0f)
                drawBoundMesh(mercChestRigMesh, effVest, SurfaceId.CORDURA, injuries = injuries)
            }

            System.arraycopy(actorHeadMat, 0, actorHeadBaseMat, 0, 16)
            Matrix.translateM(actorHeadBaseMat, 0, 0f, -hdY, 0f)
            drawCharacterHeadFeatures(prof, isSwat, 0f, 0f, 0f)

            val usesHelmet = prof.headwearMode == HeadwearMode.HELMET_ONLY ||
                prof.headwearMode == HeadwearMode.HELMET_BALACLAVA ||
                prof.headwearMode == HeadwearMode.HELMET_GAITER ||
                prof.headwearMode == HeadwearMode.HELMET_FULL_VISOR
            if (hasHoodie && !usesHelmet) {
                System.arraycopy(actorSpineMat, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, 0f, -spnY, 0f)
                drawBoundMesh(hoodieCollarMesh, effUniform, SurfaceId.UNIFORM_FABRIC)
            }
        }

        // World-space multi-part weapon aligned to pose socket
        if (armed && !handsUp && !downed) {
            val wDef = weaponDef ?: CatalogDB.primaries.first()
            val showOptic = wDef.weaponClass != WeaponClass.PISTOL && wDef.weaponClass != WeaponClass.REVOLVER &&
                wDef.weaponClass != WeaponClass.CED && wDef.weaponClass != WeaponClass.BATON
            val wParts = getWeaponParts(
                w = wDef,
                hasOptic = showOptic,
                hasLaser = showOptic,
                hasLight = showOptic,
                hasSupp = false,
                hasGrip = showOptic,
                hasStock = false,
                hasExt = false,
                tuning = WeaponTuning()
            )
            System.arraycopy(actorRootMat, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, pose.weaponLocalX, pose.weaponLocalY, pose.weaponLocalZ)
            if (pose.weaponYawY != 0f) Matrix.rotateM(modelMatrix, 0, pose.weaponYawY, 0f, 1f, 0f)
            if (pose.weaponPitchX != 0f) Matrix.rotateM(modelMatrix, 0, pose.weaponPitchX, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            drawWeaponPartsAtCurrentModel(wParts, showOptic, showOptic)
        }

        // Expanding wet crimson arterial blood pool on floor beneath injured/downed units
        val poolR = injuries?.bloodPoolRadius ?: 0f
        if (!activeShadowPass && poolR > 0.05f) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y + 0.006f, z)
            Matrix.scaleM(modelMatrix, 0, poolR * 2.1f, 1f, poolR * 2.1f)
            drawCustomTexDisc(0xFF9C1214.toInt(), textures.getBloodSplatterTex(), roughness = 0.08f)
        }
    }

    private fun drawMainMenuRooftopScene(uni: Int, skin: Int, breath1: Float, breath2: Float, menuWeapon: WeaponDef?) {
        // Dark weathered concrete rooftop deck & low parapet overlooking night skyline
        drawBox(0f, -0.15f, 1.0f, 16f, 0.3f, 9.2f, 0f, 0xFF343B44.toInt(), SurfaceId.POURED_CONCRETE)
        drawBox(0f, 0.36f, -3.1f, 16f, 0.72f, 0.36f, 0f, 0xFF3E4752.toInt(), SurfaceId.POURED_CONCRETE)
        drawBox(0f, 0.74f, -3.1f, 16.1f, 0.07f, 0.44f, 0f, 0xFF2C343D.toInt(), SurfaceId.PAINTED_STEEL)
        for (px in -6..6 step 2) {
            drawBox(px * 1.15f, 0.94f, -3.1f, 0.045f, 0.38f, 0.045f, 0f, 0xFF4C5764.toInt(), SurfaceId.BRUSHED_STEEL)
        }
        drawBox(0f, 1.12f, -3.1f, 15.2f, 0.036f, 0.036f, 0f, 0xFF566270.toInt(), SurfaceId.BRUSHED_STEEL)

        // Subtle muted perimeter hazard beacons along parapet edge
        for (bx in floatArrayOf(-3.4f, 0.2f, 3.8f)) {
            drawBox(bx, 0.05f, -2.65f, 0.11f, 0.07f, 0.11f, 0f, 0xFFFFB347.toInt(), null, 0.95f, 0.52f, 0.12f)
        }

        // Rooftop tactical gear crate & brushed steel HVAC unit casting night shadows
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -2.45f, 0f, -1.55f)
        Matrix.rotateM(modelMatrix, 0, 18f, 0f, 1f, 0f)
        drawBoundMesh(tacticalCrateMesh, 0xFF2D362F.toInt(), SurfaceId.PAINTED_STEEL)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 4.45f, 0f, -1.85f)
        Matrix.rotateM(modelMatrix, 0, -10f, 0f, 1f, 0f)
        drawBoundMesh(hvacUnitMesh, 0xFF38404A.toInt(), SurfaceId.PAINTED_STEEL)

        // Two articulated SWAT operators in low-ready stance overlooking night skyline
        val heroProfile = ProceduralMeshLibrary.resolveAppearanceVisualProfile(previewAppearance, "player_hero")
        val wingmanProfile = ProceduralMeshLibrary.resolveRosterVisualProfile(RosterDB.operators[1], null).copy(torsoHex = uni)
        drawCharacter(0.85f, 0f, -0.70f, 198f, skin, uni, 0xFF28303A.toInt(), 0xFF232932.toInt(), previewAppearance.bodyBuild, previewAppearance.heightCm, previewAppearance.helmetId != "helm_none", breath1, armed = true, weaponDef = menuWeapon, isSwat = true, phaseOffset = 0.2f, visualProfile = heroProfile)
        drawCharacter(2.08f, 0f, -0.45f, 174f, wingmanProfile.skinHex, uni, 0xFF28303A.toInt(), 0xFF232932.toInt(), wingmanProfile.build, wingmanProfile.heightCm, true, breath2, armed = true, weaponDef = CatalogDB.primaries[4], isSwat = true, phaseOffset = 1.9f, visualProfile = wingmanProfile)
    }

    private fun renderMainMenu() {
        val dirX = -0.45f; val dirY = -0.68f; val dirZ = -0.58f
        val uni = GearDB.uniforms.firstOrNull { it.id == previewAppearance.uniformId }?.primaryColor ?: 0xFF223146.toInt()
        val skin = GearDB.skinTones[previewAppearance.skinToneIdx.coerceIn(0, GearDB.skinTones.lastIndex)]
        val breath1 = if (reduceMotion) 0f else sin(timeSec * 1.4f) * 0.010f
        val breath2 = if (reduceMotion) 0f else sin(timeSec * 1.4f + 1.7f) * 0.010f
        val menuWeapon = CatalogDB.findWeapon(previewLoadout.primaryId)

        // Pass 1: Real-time depth shadow map across rooftop + operators
        beginShadowPass(0.9f, 0.8f, -1.0f, dirX, dirY, dirZ, 7.5f)
        drawMainMenuRooftopScene(uni, skin, breath1, breath2, menuWeapon)
        endShadowPassAndBindMainFbo(shadowEnabled = true, worldCreaseStrength = 0.88f)

        // Pass 2: Deep atmospheric night overlook (#05080D) with cool moonlight rim & warm parapet accent
        GLES30.glClearColor(0.020f, 0.031f, 0.051f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val swayX = if (reduceMotion) 0f else sin(timeSec * 0.42f) * 0.08f
        val swayY = if (reduceMotion) 0f else cos(timeSec * 0.31f) * 0.03f
        setupCamera(46f, 160f, -0.78f + swayX, 1.36f + swayY, 1.78f, 1.18f, 1.34f, -4.6f)
        setLighting(
            0.020f, 0.031f, 0.051f, 0.014f, 0.24f,
            dirX, dirY, dirZ, 0.45f, 0.56f, 0.80f,
            -2.2f, 2.2f, -2.5f, 0.95f, 0.58f, 0.22f,
            2.8f, 2.4f, 1.2f, 0.36f, 0.58f, 0.94f
        )

        // Deep midnight sky dome & subtle city horizon haze
        drawBox(0f, 11f, -74f, 190f, 32f, 0.5f, 0f, 0xFFFFFFFF.toInt(), null, 0.018f, 0.032f, 0.064f)
        drawBox(0f, -7f, -74f, 190f, 12f, 0.5f, 0f, 0xFFFFFFFF.toInt(), null, 0.065f, 0.072f, 0.115f)

        drawMainMenuRooftopScene(uni, skin, breath1, breath2, menuWeapon)

        // Night metropolitan skyline with warm amber & cool cyan lit window grids
        for ((idx, t) in skylineTowers.withIndex()) {
            drawBox(t.x, t.h * 0.5f - 12f, t.z, t.w, t.h, t.d, 0f, 0xFF0E141E.toInt())
            drawBox(t.x, t.h - 11.4f, t.z, t.w * 0.46f, 1.1f, t.d * 0.46f, 0f, 0xFF151E2C.toInt())
            val floors = ((t.h * 0.55f).toInt()).coerceIn(3, 9)
            for (fl in 0 until floors) {
                if (((idx + fl * 3) % 5) == 0) continue
                val wy = t.h - 12.6f - fl * 1.45f
                val warm = ((idx + fl) % 3) != 0
                val er = if (warm) 0.95f else 0.38f
                val eg = if (warm) 0.68f else 0.72f
                val eb = if (warm) 0.28f else 0.96f
                drawBox(t.x, wy, t.z + t.d * 0.51f, t.w * 0.62f, 0.22f, 0.05f, 0f, 0xFFFFFFFF.toInt(), null, er, eg, eb)
            }
        }
    }

    private fun renderArmoryStudio() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glViewport(0, 0, fboWidth, fboHeight)
        GLES30.glUseProgram(shader.programId)
        GLES30.glUniform1i(shader.uUseInstancingLoc, 0)
        GLES30.glUniform1i(shader.uShadowEnabledLoc, 0)
        GLES30.glUniform1f(shader.uWorldCreaseStrengthLoc, 0f)
        // RON-inspired dark #080A0E Armory Studio backdrop
        GLES30.glClearColor(0.031f, 0.039f, 0.055f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        if (armoryInspectOperator) {
            val dist = (2.55f / operatorCam.zoom).coerceIn(0.85f, 4.2f)
            val yawR = Math.toRadians(operatorCam.yawDeg.toDouble())
            val pitchR = Math.toRadians(operatorCam.pitchDeg.toDouble())
            val cy = 0.94f + operatorCam.panY
            val ex = operatorCam.panX + (sin(yawR) * cos(pitchR) * dist).toFloat()
            val ey = cy + (sin(pitchR) * dist).toFloat()
            val ez = (cos(yawR) * cos(pitchR) * dist).toFloat()

            setupCamera(42f, 25f, ex, ey, ez, operatorCam.panX, cy, 0f)
            // Balanced studio key + cool fill + warm rear rim (prevents skin/face overexposure)
            setLighting(
                0.031f, 0.039f, 0.055f, 0.008f, 0.24f,
                -0.55f, -0.55f, -0.45f, 0.56f, 0.60f, 0.70f,
                -1.65f, 2.15f, 1.55f, 0.36f, 0.48f, 0.66f,
                1.55f, 1.60f, -1.05f, 0.76f, 0.26f, 0.13f
            )

            drawBox(0f, -0.04f, 0f, 1.38f, 0.08f, 1.38f, 0f, 0xFF151922.toInt(), SurfaceId.SLATE_TILE)
            val skin = GearDB.skinTones[previewAppearance.skinToneIdx.coerceIn(0, GearDB.skinTones.lastIndex)]
            val uni = GearDB.uniforms.firstOrNull { it.id == previewAppearance.uniformId }?.primaryColor ?: 0xFF233245.toInt()
            val showWeapon = CatalogDB.findWeapon(armoryInspectWeaponId ?: previewLoadout.primaryId)
            val breath = if (reduceMotion) 0f else sin(timeSec * 1.3f) * 0.009f
            val armoryProfile = ProceduralMeshLibrary.resolveAppearanceVisualProfile(previewAppearance, "armory_operator")
            drawCharacter(
                x = 0f, y = 0f, z = 0f, yawDeg = 0f,
                skinHex = skin, uniformHex = uni, vestHex = 0xFF2A313C.toInt(), helmetHex = 0xFF242B35.toInt(),
                build = previewAppearance.bodyBuild, heightCm = previewAppearance.heightCm,
                hasHelmet = previewAppearance.helmetId != "helm_none", breathOffset = breath,
                armed = true, weaponDef = showWeapon,
                hasArmoredVest = previewAppearance.torsoArmorId != "armor_none",
                isSwat = true,
                hasBalaclava = previewAppearance.maskId != "mask_none",
                visualProfile = armoryProfile
            )
            return
        }

        val dist = (0.74f / armoryCam.zoom).coerceIn(0.30f, 1.65f)
        val yawR = Math.toRadians(armoryCam.yawDeg.toDouble())
        val pitchR = Math.toRadians(armoryCam.pitchDeg.toDouble())
        val cx = armoryCam.panX
        val cy = armoryCam.panY
        val ex = cx + (sin(yawR) * cos(pitchR) * dist).toFloat()
        val ey = cy + (sin(pitchR) * dist).toFloat()
        val ez = (cos(yawR) * cos(pitchR) * dist).toFloat()

        setupCamera(44f, 20f, ex, ey, ez, cx, cy, 0f)
        setLighting(
            0.031f, 0.039f, 0.055f, 0.008f, 0.46f,
            -0.45f, -0.75f, -0.50f, 0.88f, 0.94f, 1.0f,
            -0.70f, 0.90f, 0.70f, 0.65f, 0.82f, 1.0f,
            0.70f, 0.65f, -0.55f, 1.0f, 0.34f, 0.18f
        )

        // Lowered Armory gun bench plinth (-0.34f, top -0.32f) so extended mags never intersect stand
        drawBox(0f, -0.34f, 0f, 0.88f, 0.04f, 0.50f, 0f, 0xFF1A2029.toInt(), SurfaceId.BRUSHED_STEEL)

        val weapon = CatalogDB.findWeapon(armoryInspectWeaponId ?: previewLoadout.primaryId)
            ?: CatalogDB.findWeapon(previewLoadout.primaryId)
            ?: CatalogDB.primaries.first()
        val isPrimary = weapon.id == previewLoadout.primaryId
        val attaches = if (isPrimary) previewLoadout.primaryAttachments else emptyMap()
        val hasOptic = attaches.containsKey("optic")
        val hasSupp = attaches["muzzle"] == "ironwood_qs9"
        val hasGrip = attaches.containsKey("grip")
        val hasStock = attaches.containsKey("stock")
        val hasExt = attaches.containsKey("magazine")
        val hasLaser = attaches.containsKey("laser") || ("corvane_ls5" in previewLoadout.equipmentIds)
        val hasLight = attaches.containsKey("light") || ("sallow_wl2" in previewLoadout.equipmentIds)
        val tuning = previewLoadout.weaponTunings[weapon.id] ?: previewTuning
        val parts = getWeaponParts(weapon, hasOptic, hasLaser, hasLight, hasSupp, hasGrip, hasStock, hasExt, tuning)

        Matrix.setIdentityM(modelMatrix, 0)
        drawWeaponPartsAtCurrentModel(parts, hasOptic, hasLaser || hasLight)
        if (hasOptic) {
            val oz = -0.015f + tuning.opticRailOffset.coerceIn(-0.05f, 0.05f)
            drawBox(0f, 0.092f, oz, 0.006f, 0.006f, 0.006f, 0f, 0xFFFF4D38.toInt(), null, 0.95f, 0.25f, 0.12f)
        }
    }

    private fun renderOperatorStudio() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glViewport(0, 0, fboWidth, fboHeight)
        GLES30.glUseProgram(shader.programId)
        GLES30.glUniform1i(shader.uUseInstancingLoc, 0)
        GLES30.glUniform1i(shader.uShadowEnabledLoc, 0)
        GLES30.glUniform1f(shader.uWorldCreaseStrengthLoc, 0f)
        GLES30.glClearColor(0.031f, 0.039f, 0.055f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val dist = (2.60f / operatorCam.zoom).coerceIn(0.85f, 4.2f)
        val yawR = Math.toRadians(operatorCam.yawDeg.toDouble())
        val pitchR = Math.toRadians(operatorCam.pitchDeg.toDouble())
        val cy = 0.95f + operatorCam.panY
        val ex = operatorCam.panX + (sin(yawR) * cos(pitchR) * dist).toFloat()
        val ey = cy + (sin(pitchR) * dist).toFloat()
        val ez = (cos(yawR) * cos(pitchR) * dist).toFloat()

        setupCamera(42f, 25f, ex, ey, ez, operatorCam.panX, cy, 0f)
        setLighting(
            0.031f, 0.039f, 0.055f, 0.008f, 0.24f,
            -0.55f, -0.55f, -0.45f, 0.56f, 0.60f, 0.70f,
            -1.65f, 2.15f, 1.55f, 0.36f, 0.48f, 0.66f,
            1.55f, 1.60f, -1.05f, 0.76f, 0.26f, 0.13f
        )

        drawBox(0f, -0.04f, 0f, 1.5f, 0.08f, 1.5f, 0f, 0xFF151922.toInt(), SurfaceId.SLATE_TILE)
        val skin = GearDB.skinTones[previewAppearance.skinToneIdx.coerceIn(0, GearDB.skinTones.lastIndex)]
        val uni = GearDB.uniforms.firstOrNull { it.id == previewAppearance.uniformId }?.primaryColor ?: 0xFF233245.toInt()
        val menuWeapon = CatalogDB.findWeapon(previewLoadout.primaryId)
        val breath = if (reduceMotion) 0f else sin(timeSec * 1.3f) * 0.009f
        val studioProfile = ProceduralMeshLibrary.resolveAppearanceVisualProfile(previewAppearance, "operator_studio")
        drawCharacter(
            x = 0f, y = 0f, z = 0f, yawDeg = 0f,
            skinHex = skin, uniformHex = uni, vestHex = 0xFF2A313C.toInt(), helmetHex = 0xFF242B35.toInt(),
            build = previewAppearance.bodyBuild, heightCm = previewAppearance.heightCm,
            hasHelmet = previewAppearance.helmetId != "helm_none", breathOffset = breath,
            armed = true, weaponDef = menuWeapon,
            hasArmoredVest = previewAppearance.torsoArmorId != "armor_none",
            isSwat = true,
            hasBalaclava = previewAppearance.maskId != "mask_none",
            visualProfile = studioProfile
        )
    }

    private fun renderMissionOrHq(dt: Float) {
        val r = runner ?: return
        ensureStaticBatches(r.built)

        val dirX = -0.32f; val dirY = -0.88f; val dirZ = -0.28f
        beginShadowPass(
            r.playerX, r.playerFloor * WorldBuilder.FLOOR_HEIGHT + 1.0f, r.playerZ,
            dirX, dirY, dirZ, orthoHalf = 14f
        )
        renderWorldGeometry(r)
        endShadowPassAndBindMainFbo(shadowEnabled = true, worldCreaseStrength = 1.0f)

        val isNight = !r.isHq && r.mission.lighting == LightingMode.NIGHT
        val room = r.built.portalCuller.findRoomAt(r.playerFloor, r.playerX, r.playerZ)
        val curRoomLightOn = room?.let { r.isRoomLightOn(it.id) } ?: true
        val flashWhite = if (reduceFlashing) (r.flashBlindTimer * 0.25f).coerceIn(0f, 0.5f) else (r.flashBlindTimer * 0.45f).coerceIn(0f, 0.9f)
        val skyBaseR = if (isNight) 0.015f else 0.060f
        val skyBaseG = if (isNight) 0.022f else 0.085f
        val skyBaseB = if (isNight) 0.042f else 0.125f
        GLES30.glClearColor(skyBaseR + flashWhite, skyBaseG + flashWhite, skyBaseB + flashWhite, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val leanPose = r.computeLeaningCamera()
        val bobY = if (reduceMotion) 0f else sin(r.headBobPhase) * (if (bodyCamEnabled) 0.032f else 0.025f)
        val shakeMag = if (reduceMotion) 0f else r.cameraConcussionShake
        val shakeX = if (shakeMag > 0.005f) sin(timeSec * 37f) * shakeMag * 0.045f else 0f
        val shakeY = if (shakeMag > 0.005f) cos(timeSec * 43f) * shakeMag * 0.045f else 0f
        val shakeRoll = if (shakeMag > 0.005f) sin(timeSec * 29f) * shakeMag * 7f else 0f
        val bodyCamDrop = if (bodyCamEnabled) 0.22f else 0f
        val bodyCamRoll = if (bodyCamEnabled && !reduceMotion) sin(r.headBobPhase * 0.5f) * 1.1f else 0f

        val eyeX = leanPose.camX + shakeX
        val eyeY = leanPose.camY + bobY + shakeY - bodyCamDrop
        val eyeZ = leanPose.camZ
        val totalRollDeg = leanPose.rollDeg + shakeRoll + bodyCamRoll

        val yawRad = Math.toRadians(r.playerYawDeg.toDouble())
        val curPitch = r.playerPitchDeg + r.recoilPitchOffset
        val pitchRad = Math.toRadians(curPitch.toDouble())
        val fwdX = (-sin(yawRad) * cos(pitchRad)).toFloat()
        val fwdY = sin(pitchRad).toFloat()
        val fwdZ = (-cos(yawRad) * cos(pitchRad)).toFloat()

        // Screen-space camera & sprint motion blur accumulation
        val dyaw = ((r.playerYawDeg - lastCamYawDeg + 540f) % 360f) - 180f
        val dpitch = curPitch - lastCamPitchDeg
        lastCamYawDeg = r.playerYawDeg
        lastCamPitchDeg = curPitch
        val sprintSpeedBoost = if (r.headBobPhase > 0f && r.stamina < 99.5f && r.adsBlend < 0.2f) 0.45f else 0.1f
        val targetStr = (hypot(dyaw, dpitch) * 0.0085f + (if (r.isSprintingNow) 0.55f else 0f) + r.recoilPitchOffset * 0.04f + sprintSpeedBoost * 0.1f).coerceIn(0f, 1.0f)
        blurStrength += (targetStr - blurStrength) * (dt * 12f).coerceAtMost(1f)
        val bx = (-dyaw * 0.08f).coerceIn(-1f, 1f)
        val by = (dpitch * 0.08f).coerceIn(-1f, 1f)
        blurVecX += (bx - blurVecX) * (dt * 14f).coerceAtMost(1f)
        blurVecY += (by - blurVecY) * (dt * 14f).coerceAtMost(1f)
        damagePulse = when {
            r.playerDamage.bleedPerSec > 0f -> (0.28f + 0.14f * sin(timeSec * 5f)).coerceIn(0f, 0.58f)
            r.playerDamage.hp < 42f -> ((42f - r.playerDamage.hp) / 65f).coerceIn(0f, 0.45f)
            r.damageFlashTimer > 0f -> (r.damageFlashTimer * 0.65f).coerceIn(0f, 0.45f)
            else -> 0f
        }

        val activeW = r.activeWeapon()
        val opticAttach = if (r.activeSlot == 0) CatalogDB.findAttachment(r.loadout.primaryAttachments["optic"] ?: "") else null
        val tuning = r.loadout.weaponTunings[activeW.id] ?: WeaponTuning()
        val zoomedMult = ((opticAttach?.zoomFovMult ?: 0.85f) / tuning.opticZoomTrim.coerceIn(0.85f, 1.15f)).coerceIn(0.35f, 0.94f)
        val adsFovMult = 1f - r.adsBlend * (1f - zoomedMult)
        val baseFov = if (bodyCamEnabled) 92f else fovDeg
        val effectiveFov = (baseFov * adsFovMult).coerceIn(22f, 102f)

        val visionMode = when {
            r.thermalOn -> 2
            r.nvgOn -> 1
            else -> 0
        }

        val lc = room?.lightColorHex ?: if (r.isHq) 0xFFFFE2B8.toInt() else 0xFFFFD9A8.toInt()
        val lr = ((lc ushr 16) and 0xFF) / 255f
        val lg = ((lc ushr 8) and 0xFF) / 255f
        val lb = (lc and 0xFF) / 255f
        val roomEnergy = if (!curRoomLightOn || room?.isOutdoor == true) 0f else (room?.lightEnergy ?: if (r.isHq) 0.88f else 0.72f)
        val roomY = r.playerFloor * WorldBuilder.FLOOR_HEIGHT + 2.82f
        val cx = if (room != null) (room.minX + room.maxX) * 0.5f else r.playerX
        val cz = if (room != null) (room.minZ + room.maxZ) * 0.5f else r.playerZ
        val spanX = if (room != null) (room.maxX - room.minX) * 0.24f else 2.5f
        val p1Gain = if (qualityTier.maxDynamicLightsPerRoom >= 2) 1.0f else 0.35f

        val ambientBase = when {
            r.isHq -> 0.40f
            isNight -> when {
                room?.isOutdoor == true -> 0.075f
                curRoomLightOn -> 0.28f
                else -> 0.022f
            }
            curRoomLightOn -> 0.32f
            else -> 0.10f
        }
        val indoorNightDim = if (isNight && room?.isOutdoor == false && !curRoomLightOn) 0.18f else 1.0f
        val dirR = (if (isNight) 0.14f else 0.52f) * indoorNightDim
        val dirG = (if (isNight) 0.18f else 0.56f) * indoorNightDim
        val dirB = (if (isNight) 0.28f else 0.62f) * indoorNightDim

        val flActive = r.flashLightTimer > 0f
        val flScale = if (flActive) (r.flashLightTimer / 0.35f).coerceIn(0f, 1.2f) else 0f
        val flR = if (r.flashLightOrange) 11.0f * flScale else 8.5f * flScale
        val flG = if (r.flashLightOrange) 5.2f * flScale else 9.2f * flScale
        val flB = if (r.flashLightOrange) 1.8f * flScale else 10.5f * flScale

        setupCamera(effectiveFov, qualityTier.renderDistance, eyeX, eyeY, eyeZ, eyeX + fwdX, eyeY + fwdY, eyeZ + fwdZ, totalRollDeg)
        setLighting(
            skyBaseR, skyBaseG, skyBaseB, if (r.isHq) 0.008f else if (isNight) 0.017f else 0.013f, ambientBase,
            dirX, dirY, dirZ, dirR, dirG, dirB,
            cx - spanX, roomY, cz, lr * roomEnergy * 1.55f, lg * roomEnergy * 1.55f, lb * roomEnergy * 1.55f,
            cx + spanX, roomY, cz, lr * roomEnergy * 1.45f * p1Gain, lg * roomEnergy * 1.45f * p1Gain, lb * roomEnergy * 1.45f * p1Gain,
            visionMode,
            flashOn = r.lightOn,
            flashDirX = fwdX,
            flashDirY = fwdY,
            flashDirZ = fwdZ,
            flashLightPosX = r.flashLightX,
            flashLightPosY = r.flashLightY,
            flashLightPosZ = r.flashLightZ,
            flashLightColR = flR,
            flashLightColG = flG,
            flashLightColB = flB
        )

        renderWorldGeometry(r)
        projectObjectiveMarkers(r, eyeX, eyeY, eyeZ)

        // Rail-aligned laser beam + dual-core surface dot projected from weapon rail bore axis
        if (r.laserOn && !r.playerDamage.downed) {
            val adsX = 0.145f * (1f - r.adsBlend)
            val adsY = -0.145f * (1f - r.adsBlend * 0.44f) + 0.066f
            val adsZ = -0.39f + r.adsBlend * 0.07f - tuning.stockPullOffset * 0.25f - 0.22f
            val swayOffsetX = if (reduceMotion) 0f else sin(timeSec * 2.1f) * (0.002f + r.fatigue * 0.006f) * (1f - r.adsBlend * 0.6f)
            val swayOffsetY = if (reduceMotion) 0f else cos(timeSec * 3.8f) * (0.0015f + r.fatigue * 0.005f) * (1f - r.adsBlend * 0.6f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
            Matrix.rotateM(modelMatrix, 0, r.playerYawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, curPitch, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, leanPose.weaponCantDeg, 0f, 0f, 1f)
            val emitLocal = floatArrayOf(adsX + swayOffsetX, adsY + swayOffsetY, adsZ, 1f)
            val emitWorld = FloatArray(4)
            Matrix.multiplyMV(emitWorld, 0, modelMatrix, 0, emitLocal, 0)

            // Converge weapon rail bore ray toward center aim point at 20m during ADS
            val convergeX = eyeX + fwdX * 20f
            val convergeY = eyeY + fwdY * 20f
            val convergeZ = eyeZ + fwdZ * 20f
            val aimDirX = lerp(fwdX, (convergeX - emitWorld[0]), r.adsBlend * 0.85f + 0.15f)
            val aimDirY = lerp(fwdY, (convergeY - emitWorld[1]), r.adsBlend * 0.85f + 0.15f)
            val aimDirZ = lerp(fwdZ, (convergeZ - emitWorld[2]), r.adsBlend * 0.85f + 0.15f)
            val dLen = sqrt(aimDirX * aimDirX + aimDirY * aimDirY + aimDirZ * aimDirZ).coerceAtLeast(0.0001f)
            val ldx = aimDirX / dLen; val ldy = aimDirY / dLen; val ldz = aimDirZ / dLen

            val ex0 = emitWorld[0]; val ey0 = emitWorld[1]; val ez0 = emitWorld[2]
            val laserHit = r.raycastLaser(ex0, ey0, ez0, ldx, ldy, ldz, 45f)
            val bx = laserHit.endX - ex0; val by = laserHit.endY - ey0; val bz = laserHit.endZ - ez0
            val bLen = sqrt(bx * bx + by * by + bz * bz).coerceAtLeast(0.05f)
            val bYaw = Math.toDegrees(atan2(-bx.toDouble(), -bz.toDouble())).toFloat()
            val bPitch = Math.toDegrees(atan2(by.toDouble(), hypot(bx.toDouble(), bz.toDouble()))).toFloat()

            val beamColor = if (r.nvgOn) 0x5539FF64 else 0x55FF2222
            val emR = if (r.nvgOn) 0.18f else 0.98f
            val emG = if (r.nvgOn) 0.98f else 0.12f
            val emB = if (r.nvgOn) 0.34f else 0.12f

            GLES30.glDepthMask(false)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, (ex0 + laserHit.endX) * 0.5f, (ey0 + laserHit.endY) * 0.5f, (ez0 + laserHit.endZ) * 0.5f)
            Matrix.rotateM(modelMatrix, 0, bYaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, bPitch, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.0045f, 0.0045f, bLen)
            drawBoundMesh(cubeMesh, beamColor, null, emR, emG, emB)
            GLES30.glDepthMask(true)

            drawBox(laserHit.endX, laserHit.endY, laserHit.endZ, 0.036f, 0.036f, 0.036f, 0f, beamColor, null, emR * 0.7f, emG * 0.7f, emB * 0.7f)
            drawBox(laserHit.endX, laserHit.endY, laserHit.endZ, 0.016f, 0.016f, 0.016f, 0f, 0xFFFFFFFF.toInt(), null, emR, emG, emB)
        }

        // Subtle volumetric haze cone for M600V tactical light
        if (r.lightOn && !r.playerDamage.downed) {
            val adsX = 0.145f * (1f - r.adsBlend) + 0.030f
            val adsY = -0.145f * (1f - r.adsBlend * 0.44f) + 0.032f
            val adsZ = -0.39f + r.adsBlend * 0.07f - 0.28f
            GLES30.glDepthMask(false)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
            Matrix.rotateM(modelMatrix, 0, r.playerYawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, curPitch, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, leanPose.weaponCantDeg, 0f, 0f, 1f)
            Matrix.translateM(modelMatrix, 0, adsX, adsY, adsZ)
            Matrix.scaleM(modelMatrix, 0, 1.15f, 1.15f, 4.2f)
            drawBoundMesh(volConeMesh, 0x0FFFF6E5, null, 0.08f, 0.07f, 0.055f)
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(true)
        }

        if (!r.playerDamage.downed) {
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glUniform1i(shader.uShadowEnabledLoc, 0)
            GLES30.glUniform1f(shader.uWorldCreaseStrengthLoc, 0f)
            val weapEyeY = if (bodyCamEnabled) eyeY + 0.02f else eyeY
            renderFirstPersonWeapon(r, eyeX, weapEyeY, eyeZ, r.playerYawDeg, curPitch, leanPose.weaponCantDeg)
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
            GLES30.glUniform1i(shader.uShadowEnabledLoc, 1)
            GLES30.glUniform1f(shader.uWorldCreaseStrengthLoc, 1.0f)
            val camY = pDoor.def.floor * WorldBuilder.FLOOR_HEIGHT + 0.14f
            setupCamera(82f, 28f, pDoor.def.x, camY, pDoor.def.z - 0.3f, pDoor.def.x, camY + 0.35f, pDoor.def.z - 6.0f)
            renderWorldGeometry(r)
            GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
            GLES30.glViewport(0, 0, fboWidth, fboHeight)
        }
    }

    private fun projectObjectiveMarkers(r: MissionRunner, eyeX: Float, eyeY: Float, eyeZ: Float) {
        val objectives = r.getActiveObjectives()
        if (objectives.isEmpty()) {
            latestObjectiveMarkers = emptyList()
            return
        }
        val list = ArrayList<ObjectiveMarker2D>(objectives.size)
        for (obj in objectives) {
            projWorldVec[0] = obj.x
            projWorldVec[1] = obj.y
            projWorldVec[2] = obj.z
            projWorldVec[3] = 1f
            Matrix.multiplyMV(projClipVec, 0, vpMatrix, 0, projWorldVec, 0)
            val dx = obj.x - eyeX
            val dy = obj.y - eyeY
            val dz = obj.z - eyeZ
            val distM = sqrt(dx * dx + dy * dy + dz * dz)

            val w = projClipVec[3]
            val behind = w <= 0.02f
            val invW = if (abs(w) < 0.02f) 50f else 1f / abs(w)
            var ndcX = projClipVec[0] * invW
            var ndcY = projClipVec[1] * invW
            if (behind) {
                ndcX = -ndcX
                ndcY = -max(abs(ndcY), 0.75f)
            }
            val nxRaw = ndcX * 0.5f + 0.5f
            val nyRaw = -ndcY * 0.5f + 0.5f
            val onScreen = !behind && nxRaw in 0.06f..0.94f && nyRaw in 0.08f..0.88f
            val nx = nxRaw.coerceIn(0.05f, 0.95f)
            val ny = nyRaw.coerceIn(0.08f, 0.90f)
            list.add(ObjectiveMarker2D(obj.id, obj.kind, obj.labelKey, nx, ny, onScreen, distM))
        }
        latestObjectiveMarkers = list
    }

    private fun addSlabWithHole(
        mb: MeshBuilder,
        minX: Float, maxX: Float, minZ: Float, maxZ: Float,
        centerY: Float, thickY: Float, uvScale: Float,
        holes: List<StairDef>
    ) {
        if (holes.isEmpty()) {
            mb.addBox((minX + maxX) * 0.5f, centerY, (minZ + maxZ) * 0.5f, maxX - minX, thickY, maxZ - minZ, uvScale)
            return
        }
        val h = holes.first()
        val hx0 = (h.x - h.width * 0.52f).coerceIn(minX, maxX)
        val hx1 = (h.x + h.width * 0.52f).coerceIn(minX, maxX)
        val hz0 = (h.z - h.length * 0.48f).coerceIn(minZ, maxZ)
        val hz1 = (h.z + h.length * 0.48f).coerceIn(minZ, maxZ)
        val rest = holes.drop(1)
        if (hx0 - minX > 0.08f) addSlabWithHole(mb, minX, hx0, minZ, maxZ, centerY, thickY, uvScale, rest)
        if (maxX - hx1 > 0.08f) addSlabWithHole(mb, hx1, maxX, minZ, maxZ, centerY, thickY, uvScale, rest)
        if (hx1 - hx0 > 0.08f) {
            if (hz0 - minZ > 0.08f) addSlabWithHole(mb, hx0, hx1, minZ, hz0, centerY, thickY, uvScale, rest)
            if (maxZ - hz1 > 0.08f) addSlabWithHole(mb, hx0, hx1, hz1, maxZ, centerY, thickY, uvScale, rest)
        }
    }

    private fun ensureStaticBatches(built: BuiltWorld) {
        if (cachedBuiltRef === built) return
        cachedBuiltRef = built

        roomStaticBatches.values.flatten().forEach { it.mesh.release() }
        roomStaticBatches.clear()
        roomPropGroups.clear()
        surroundingCityBatches.forEach { it.mesh.release() }
        surroundingCityBatches.clear()

        val wallsByRoom = built.wallBoxes.groupBy { it.tag }
        val isKillhouse = built.mission.id == "tutorial_killhouse"
        val isHq = built.mission.id == "hq"

        for (room in built.mission.rooms) {
            val builders = HashMap<Triple<SurfaceId?, Int, Boolean>, MeshBuilder>()
            fun bucket(surface: SurfaceId?, colorHex: Int, castsShadow: Boolean = true): MeshBuilder {
                val key = Triple(surface, colorHex, castsShadow)
                return builders.getOrPut(key) { MeshBuilder() }
            }

            val fy = room.floor * WorldBuilder.FLOOR_HEIGHT
            val cx = (room.minX + room.maxX) * 0.5f
            val cz = (room.minZ + room.maxZ) * 0.5f
            val w = room.maxX - room.minX
            val d = room.maxZ - room.minZ

            val floorHoles = built.mission.stairs.filter {
                it.toFloor == room.floor && it.x in room.minX..room.maxX && it.z in room.minZ..room.maxZ
            }
            val ceilHoles = built.mission.stairs.filter {
                it.fromFloor == room.floor && it.x in room.minX..room.maxX && it.z in room.minZ..room.maxZ
            }

            addSlabWithHole(
                bucket(room.floorSurface, 0xFFFFFFFF.toInt(), castsShadow = false),
                room.minX, room.maxX, room.minZ, room.maxZ,
                fy - 0.06f, 0.12f, 0.5f, floorHoles
            )

            if (!room.isOutdoor) {
                if (isKillhouse) {
                    // Full enclosed steel-truss industrial warehouse hangar over every Killhouse bay (y = 3.06m..5.75m)
                    val bayRoofY = 5.65f
                    val trussBottomY = 4.25f
                    val trussHeight = 1.28f
                    val roofSteel = bucket(SurfaceId.PAINTED_STEEL, 0xFF28303B.toInt(), castsShadow = true)
                    val roofDeck = bucket(SurfaceId.RUSTED_METAL, 0xFF2E3640.toInt(), castsShadow = true)
                    val upperEnvelope = bucket(SurfaceId.POURED_CONCRETE, 0xFF3A414A.toInt(), castsShadow = true)
                    // Corrugated dark steel roof deck & upper perimeter clerestory fascia sealing bay light tightly
                    roofDeck.addBox(cx, bayRoofY + 0.08f, cz, w + 0.36f, 0.16f, d + 0.36f, uvScale = 0.5f)
                    // Upper partition/exterior walls from y=3.06m up to roof deck y=5.65m
                    val upH = bayRoofY - (WorldBuilder.FLOOR_HEIGHT - 0.14f)
                    val upCenterY = WorldBuilder.FLOOR_HEIGHT - 0.14f + upH * 0.5f
                    upperEnvelope.addBox(cx, upCenterY, room.minZ + 0.08f, w, upH, 0.16f, uvScale = 0.5f)
                    upperEnvelope.addBox(cx, upCenterY, room.maxZ - 0.08f, w, upH, 0.16f, uvScale = 0.5f)
                    upperEnvelope.addBox(room.minX + 0.08f, upCenterY, cz, 0.16f, upH, d, uvScale = 0.5f)
                    upperEnvelope.addBox(room.maxX - 0.08f, upCenterY, cz, 0.16f, upH, d, uvScale = 0.5f)
                    // Side I-beam steel columns & Warren roof trusses + longitudinal purlins
                    for (tz in floatArrayOf(room.minZ + d * 0.25f, room.minZ + d * 0.75f)) {
                        roofSteel.addBox(room.minX + 0.16f, bayRoofY * 0.5f, tz, 0.20f, bayRoofY, 0.22f)
                        roofSteel.addBox(room.maxX - 0.16f, bayRoofY * 0.5f, tz, 0.20f, bayRoofY, 0.22f)
                        ProceduralMeshLibrary.populateSteelRoofTrussGeometry(roofSteel, w - 0.25f, tz, trussBottomY, trussHeight)
                    }
                    for (px in floatArrayOf(-w * 0.32f, 0f, w * 0.32f)) {
                        roofSteel.addBox(cx + px, bayRoofY - 0.08f, cz, 0.14f, 0.16f, d, uvScale = 1f)
                    }
                    // Suspended high-bay industrial LED fixtures (light switches control roomLit brightness)
                    val panelSpanX = w * 0.24f
                    val panelY = trussBottomY - 0.08f
                    val pFrame = bucket(SurfaceId.PAINTED_STEEL, 0xFF20262E.toInt(), castsShadow = false)
                    val pBuilder = bucket(SurfaceId.CEILING_PANEL, room.lightColorHex, castsShadow = false)
                    for (sx in floatArrayOf(-panelSpanX, panelSpanX)) {
                        roofSteel.addBox(cx + sx, (bayRoofY + panelY) * 0.5f, cz, 0.04f, bayRoofY - panelY, 0.04f)
                        pFrame.addChamferedBox(cx + sx, panelY + 0.02f, cz, 1.50f, 0.055f, 0.68f, 0.008f)
                        pBuilder.addBox(cx + sx, panelY - 0.01f, cz, 1.38f, 0.025f, 0.58f, uvScale = 1.0f)
                    }
                } else {
                    addSlabWithHole(
                        bucket(SurfaceId.PAINTED_DRYWALL, 0xFFFFFFFF.toInt(), castsShadow = false),
                        room.minX, room.maxX, room.minZ, room.maxZ,
                        fy + WorldBuilder.FLOOR_HEIGHT - 0.19f, 0.10f, 0.4f, ceilHoles
                    )
                    val panelSpanX = w * 0.24f
                    val panelY = fy + WorldBuilder.FLOOR_HEIGHT - 0.25f
                    val panelTint = room.lightColorHex
                    val pFrame = bucket(SurfaceId.PAINTED_STEEL, 0xFF28303B.toInt(), castsShadow = false)
                    pFrame.addChamferedBox(cx - panelSpanX, panelY + 0.015f, cz, 1.54f, 0.040f, 0.74f, 0.008f)
                    pFrame.addChamferedBox(cx + panelSpanX, panelY + 0.015f, cz, 1.54f, 0.040f, 0.74f, 0.008f)
                    val pBuilder = bucket(SurfaceId.CEILING_PANEL, panelTint, castsShadow = false)
                    pBuilder.addBox(cx - panelSpanX, panelY, cz, 1.44f, 0.024f, 0.64f, uvScale = 1.0f)
                    pBuilder.addBox(cx + panelSpanX, panelY, cz, 1.44f, 0.024f, 0.64f, uvScale = 1.0f)

                    // Solid exterior roof deck & parapet coping on top floor of campaign buildings so sky never leaks through
                    if (!isHq && room.floor == built.mission.floors - 1) {
                        val topY = fy + WorldBuilder.FLOOR_HEIGHT
                        bucket(SurfaceId.POURED_CONCRETE, 0xFF333B45.toInt(), castsShadow = true)
                            .addBox(cx, topY + 0.04f, cz, w + 0.20f, 0.20f, d + 0.20f, uvScale = 0.5f)
                        val parapet = bucket(SurfaceId.POURED_CONCRETE, 0xFF424B57.toInt(), castsShadow = true)
                        parapet.addBox(cx, topY + 0.36f, room.minZ, w + 0.20f, 0.48f, 0.22f)
                        parapet.addBox(cx, topY + 0.36f, room.maxZ, w + 0.20f, 0.48f, 0.22f)
                        parapet.addBox(room.minX, topY + 0.36f, cz, 0.22f, 0.48f, d + 0.20f)
                        parapet.addBox(room.maxX, topY + 0.36f, cz, 0.22f, 0.48f, d + 0.20f)
                        if (w >= 6f && d >= 5f) {
                            bucket(SurfaceId.PAINTED_STEEL, 0xFF4F5965.toInt(), castsShadow = true)
                                .addChamferedBox(cx, topY + 0.48f, cz, 1.4f, 0.68f, 1.1f, 0.04f)
                        }
                    }
                }
            } else if (!isHq && room.floor > 0) {
                // Architectural safety parapet/railings on exposed upper balconies, ship decks & rooftop helipads
                val sameFloor = built.mission.rooms.filter { it.floor == room.floor && it.id != room.id }
                val railSteel = bucket(SurfaceId.PAINTED_STEEL, 0xFF2D3540.toInt(), castsShadow = true)
                fun addTerraceRailIfExposed(start: Float, end: Float, fixed: Float, alongX: Boolean, outSign: Float) {
                    val mid = (start + end) * 0.5f
                    val testX = if (alongX) mid else fixed + outSign * 0.35f
                    val testZ = if (alongX) fixed + outSign * 0.35f else mid
                    val covered = sameFloor.any { testX in it.minX..it.maxX && testZ in it.minZ..it.maxZ }
                    val hasDoor = built.mission.doors.any {
                        it.floor == room.floor &&
                            if (alongX) abs(it.z - fixed) < 0.7f && it.x in start..end
                            else abs(it.x - fixed) < 0.7f && it.z in start..end
                    }
                    if (!covered && !hasDoor) {
                        val len = end - start
                        if (alongX) {
                            railSteel.addBox(mid, fy + 1.04f, fixed, len, 0.06f, 0.07f)
                            railSteel.addBox(mid, fy + 0.56f, fixed, len, 0.045f, 0.05f)
                            val count = (len / 2.2f).toInt().coerceAtLeast(2)
                            for (p in 0..count) {
                                val px = start + (p / count.toFloat()) * len
                                railSteel.addBox(px, fy + 0.54f, fixed, 0.06f, 1.08f, 0.06f)
                            }
                        } else {
                            railSteel.addBox(fixed, fy + 1.04f, mid, 0.07f, 0.06f, len)
                            railSteel.addBox(fixed, fy + 0.56f, mid, 0.05f, 0.045f, len)
                            val count = (len / 2.2f).toInt().coerceAtLeast(2)
                            for (p in 0..count) {
                                val pz = start + (p / count.toFloat()) * len
                                railSteel.addBox(fixed, fy + 0.54f, pz, 0.06f, 1.08f, 0.06f)
                            }
                        }
                    }
                }
                addTerraceRailIfExposed(room.minX, room.maxX, room.minZ, true, -1f)
                addTerraceRailIfExposed(room.minX, room.maxX, room.maxZ, true, 1f)
                addTerraceRailIfExposed(room.minZ, room.maxZ, room.minX, false, -1f)
                addTerraceRailIfExposed(room.minZ, room.maxZ, room.maxX, false, 1f)
            }

            // Room walls, doorway header lintels, and tall compound perimeter concrete + barbed-wire fence toppers
            val boxes = wallsByRoom[room.id].orEmpty()
            for (box in boxes) {
                val bw = box.maxX - box.minX
                val bh = box.maxY - box.minY
                val bd = box.maxZ - box.minZ
                val bx = (box.minX + box.maxX) * 0.5f
                val bz = (box.minZ + box.maxZ) * 0.5f
                if (room.isOutdoor && bh >= 4.4f) {
                    // Reinforced concrete perimeter barrier + coping cap + chain-link/barbed-wire security topper (to ~5.95m)
                    bucket(box.surface, 0xFF9EA6B0.toInt(), true).addBox(bx, (box.minY + box.maxY) * 0.5f, bz, bw, bh, bd, uvScale = 0.5f)
                    val cap = bucket(SurfaceId.POURED_CONCRETE, 0xFF565E68.toInt(), true)
                    cap.addBox(bx, box.maxY + 0.06f, bz, bw + 0.08f, 0.12f, bd + 0.08f, uvScale = 1f)
                    val steelFence = bucket(SurfaceId.PAINTED_STEEL, 0xFF39424D.toInt(), true)
                    val wireSteel = bucket(SurfaceId.BRUSHED_STEEL, 0xFF7B8591.toInt(), false)
                    val alongXWall = bw >= bd
                    val wallLen = if (alongXWall) bw else bd
                    val postCount = (wallLen / 2.6f).toInt().coerceAtLeast(2)
                    for (pi in 0..postCount) {
                        val u = -wallLen * 0.5f + (pi / postCount.toFloat()) * wallLen
                        val px = if (alongXWall) bx + u else bx
                        val pz = if (alongXWall) bz else bz + u
                        cap.addBox(px, box.maxY * 0.5f, pz, 0.36f, bh, 0.36f)
                        steelFence.addBox(px, box.maxY + 0.62f, pz, 0.07f, 1.12f, 0.07f)
                    }
                    // Upper chain-link frame rails & twin razor/barbed wire strands at 5.75m & 5.95m
                    steelFence.addBox(bx, box.maxY + 0.56f, bz, if (alongXWall) bw else 0.04f, 0.045f, if (alongXWall) 0.04f else bd)
                    steelFence.addBox(bx, box.maxY + 0.94f, bz, if (alongXWall) bw else 0.04f, 0.045f, if (alongXWall) 0.04f else bd)
                    wireSteel.addBox(bx, box.maxY + 1.08f, bz, if (alongXWall) bw else 0.025f, 0.025f, if (alongXWall) 0.025f else bd)
                    wireSteel.addBox(bx, box.maxY + 1.18f, bz, if (alongXWall) bw else 0.025f, 0.025f, if (alongXWall) 0.025f else bd)
                } else if (box.surface == SurfaceId.PAINTED_DRYWALL && bh > 2.0f) {
                    bucket(null, 0xFF1F2630.toInt(), true).addBox(bx, box.minY + 0.06f, bz, bw + 0.014f, 0.12f, bd + 0.014f, uvScale = 1f)
                    bucket(SurfaceId.DRYWALL_WAINSCOT, 0xFFFFFFFF.toInt(), true).addBox(bx, box.minY + 0.61f, bz, bw, 0.98f, bd, uvScale = 0.5f)
                    bucket(SurfaceId.PAINTED_DRYWALL, 0xFFFFFFFF.toInt(), true).addBox(bx, box.minY + 1.10f + (bh - 1.10f) * 0.5f, bz, bw, bh - 1.10f, bd, uvScale = 0.5f)
                } else {
                    bucket(box.surface, 0xFFFFFFFF.toInt(), true).addBox(bx, (box.minY + box.maxY) * 0.5f, bz, bw, bh, bd, uvScale = 0.5f)
                }
            }

            for (st in built.mission.stairs) {
                if (st.fromFloor == room.floor && st.x in room.minX..room.maxX && st.z in room.minZ..room.maxZ) {
                    val sfy = st.fromFloor * WorldBuilder.FLOOR_HEIGHT
                    for (stepIdx in 0 until 8) {
                        val frac = (stepIdx + 0.5f) / 8f
                        bucket(SurfaceId.POURED_CONCRETE, 0xFFD8DFE8.toInt(), true).addBox(
                            st.x, sfy + frac * WorldBuilder.FLOOR_HEIGHT, st.z - 1.35f + frac * 2.7f,
                            st.width, 0.22f, 0.42f, uvScale = 0.5f
                        )
                    }
                }
            }

            val compiled = ArrayList<StaticBatchChunk>(builders.size)
            for ((key, mb) in builders) {
                if (mb.isEmpty) continue
                val surf = key.first
                val col = key.second
                val castsShadow = key.third
                val isCeilingPanel = surf == SurfaceId.CEILING_PANEL
                val emR = if (isCeilingPanel) ((col ushr 16) and 0xFF) / 255f * 0.95f else 0f
                val emG = if (isCeilingPanel) ((col ushr 8) and 0xFF) / 255f * 0.95f else 0f
                val emB = if (isCeilingPanel) (col and 0xFF) / 255f * 0.95f else 0f
                compiled.add(StaticBatchChunk(mb.buildGlMesh(), surf, col, emR, emG, emB, castsShadow, isCeilingPanel))
            }
            roomStaticBatches[room.id] = compiled

            val propsInRoom = built.mission.props.filter { it.roomId == room.id }
            roomPropGroups[room.id] = propsInRoom
                .groupBy { it.propType to it.surface }
                .map { (pair, list) -> InstancedPropGroup(pair.first, pair.second, list) }
        }

        // Surrounding 360° Urban Mid-Rise Facades + Distant Lit City Skyline + Ground Skirt (Zero open void!)
        if (!isHq) {
            var envMinX = -15f; var envMaxX = 15f; var envMinZ = -22f; var envMaxZ = 22f
            for (rm in built.mission.rooms) {
                if (rm.minX < envMinX) envMinX = rm.minX
                if (rm.maxX > envMaxX) envMaxX = rm.maxX
                if (rm.minZ < envMinZ) envMinZ = rm.minZ
                if (rm.maxZ > envMaxZ) envMaxZ = rm.maxZ
            }
            val envCx = (envMinX + envMaxX) * 0.5f
            val envCz = (envMinZ + envMaxZ) * 0.5f
            val envHalfW = (envMaxX - envMinX) * 0.5f
            val envHalfD = (envMaxZ - envMinZ) * 0.5f

            val apronCol = if (built.mission.id == "m09") 0xFF141E2B.toInt() else 0xFF1D232C.toInt()
            val apronY = if (built.mission.id == "m09") -0.65f else -0.28f
            val apronMb = MeshBuilder()
            apronMb.addBox(envCx, apronY, envCz, (envHalfW + 95f) * 2f, 0.24f, (envHalfD + 95f) * 2f, uvScale = 0.2f)
            surroundingCityBatches.add(StaticBatchChunk(apronMb.buildGlMesh(), SurfaceId.WET_ASPHALT, apronCol, 0f, 0f, 0f, castsShadow = false))

            val midConcreteMb = MeshBuilder()
            val midBrickMb = MeshBuilder()
            val towerMb = MeshBuilder()
            val warmWinMb = MeshBuilder()
            val coolWinMb = MeshBuilder()
            val rng = Rng(built.mission.id.hashCode().toLong() * 1315423911L + 773L)

            // Nearby mid-rise building ring (24 neighboring apartment/warehouse structures outside compound perimeter)
            val midCount = 24
            for (i in 0 until midCount) {
                val ang = (i / midCount.toFloat()) * 6.283185f + rng.nextRange(-0.08f, 0.08f)
                val cosA = cos(ang); val sinA = sin(ang)
                val distR = max(envHalfW, envHalfD) + rng.nextRange(12.5f, 25.5f)
                val bx = envCx + cosA * distR
                val bz = envCz + sinA * distR
                val bw = rng.nextRange(7.5f, 14.5f)
                val bd = rng.nextRange(7.5f, 13.5f)
                val bh = rng.nextRange(10.5f, 22.0f)
                val targetMb = if (i % 2 == 0) midConcreteMb else midBrickMb
                targetMb.addBox(bx, bh * 0.5f - 0.3f, bz, bw, bh, bd, uvScale = 0.25f)
                targetMb.addBox(bx, bh + 0.1f, bz, bw + 0.35f, 0.45f, bd + 0.35f, uvScale = 0.5f)
                if (bh > 12f) {
                    midConcreteMb.addBox(bx + bw * 0.15f, bh + 0.65f, bz, 1.8f, 0.9f, 1.4f)
                }
                // Warm & cool lit apartment window strips facing compound
                val winMb = if (i % 3 == 0) warmWinMb else coolWinMb
                val levels = (bh / 3.4f).toInt().coerceIn(2, 5)
                val faceSignX = if (bx > envCx) -1f else 1f
                val faceSignZ = if (bz > envCz) -1f else 1f
                for (lv in 1..levels) {
                    val wy = lv * 3.1f + 0.4f
                    if ((lv + i) % 2 == 0) {
                        winMb.addBox(bx, wy, bz + faceSignZ * (bd * 0.5f + 0.06f), bw * 0.62f, 0.72f, 0.08f)
                    } else {
                        winMb.addBox(bx + faceSignX * (bw * 0.5f + 0.06f), wy, bz, 0.08f, 0.72f, bd * 0.62f)
                    }
                }
            }

            // Distant lit 360° high-rise city skyline silhouettes
            val skyCount = 36
            for (i in 0 until skyCount) {
                val ang = (i / skyCount.toFloat()) * 6.283185f + 0.09f
                val cosA = cos(ang); val sinA = sin(ang)
                val distR = max(envHalfW, envHalfD) + rng.nextRange(38f, 72f)
                val tx = envCx + cosA * distR
                val tz = envCz + sinA * distR
                val tw = rng.nextRange(6.5f, 12.0f)
                val td = rng.nextRange(6.5f, 12.0f)
                val th = rng.nextRange(24f, 54f)
                towerMb.addBox(tx, th * 0.5f - 0.5f, tz, tw, th, td, uvScale = 0.18f)
                val winMb = if (i % 2 == 0) coolWinMb else warmWinMb
                for (wyOff in floatArrayOf(th * 0.42f, th * 0.65f, th * 0.84f)) {
                    val faceSignZ = if (tz > envCz) -1f else 1f
                    val faceSignX = if (tx > envCx) -1f else 1f
                    winMb.addBox(tx, wyOff, tz + faceSignZ * (td * 0.5f + 0.08f), tw * 0.68f, 0.90f, 0.10f)
                    winMb.addBox(tx + faceSignX * (tw * 0.5f + 0.08f), wyOff, tz, 0.10f, 0.90f, td * 0.68f)
                }
            }

            if (!midConcreteMb.isEmpty) surroundingCityBatches.add(StaticBatchChunk(midConcreteMb.buildGlMesh(), SurfaceId.POURED_CONCRETE, 0xFF3A424D.toInt(), 0f, 0f, 0f, castsShadow = false))
            if (!midBrickMb.isEmpty) surroundingCityBatches.add(StaticBatchChunk(midBrickMb.buildGlMesh(), SurfaceId.BRICK, 0xFF453D3B.toInt(), 0f, 0f, 0f, castsShadow = false))
            if (!towerMb.isEmpty) surroundingCityBatches.add(StaticBatchChunk(towerMb.buildGlMesh(), SurfaceId.POURED_CONCRETE, 0xFF28303B.toInt(), 0f, 0f, 0f, castsShadow = false))
            if (!warmWinMb.isEmpty) surroundingCityBatches.add(StaticBatchChunk(warmWinMb.buildGlMesh(), null, 0xFFFFD8A0.toInt(), 0.52f, 0.36f, 0.16f, castsShadow = false))
            if (!coolWinMb.isEmpty) surroundingCityBatches.add(StaticBatchChunk(coolWinMb.buildGlMesh(), null, 0xFF9AC5F4.toInt(), 0.24f, 0.38f, 0.55f, castsShadow = false))
        }
    }

    private fun renderWorldGeometry(r: MissionRunner) {
        val visible = r.visibleRooms

        // 0. Surrounding urban ground apron, mid-rise apartment/warehouse facades & lit distant city skyline
        if (!activeShadowPass && !r.isHq && surroundingCityBatches.isNotEmpty()) {
            System.arraycopy(identityMatrix, 0, modelMatrix, 0, 16)
            for (chunk in surroundingCityBatches) {
                drawBoundMesh(chunk.mesh, chunk.colorHex, chunk.surface, chunk.emR, chunk.emG, chunk.emB)
            }
        }

        // 1. Batched per-room static architecture (modulating ceiling panel glow per roomLightsOn)
        for (roomId in visible) {
            val chunks = roomStaticBatches[roomId] ?: continue
            val roomLit = r.isRoomLightOn(roomId)
            System.arraycopy(identityMatrix, 0, modelMatrix, 0, 16)
            for (chunk in chunks) {
                if (activeShadowPass && !chunk.castsShadow) continue
                if (chunk.isCeilingPanel && !roomLit) {
                    drawBoundMesh(chunk.mesh, 0xFF1A2028.toInt(), chunk.surface, 0f, 0f, 0f)
                } else {
                    drawBoundMesh(chunk.mesh, chunk.colorHex, chunk.surface, chunk.emR, chunk.emG, chunk.emB)
                }
            }
        }

        // 2. Doors with architectural frames, outward-normal jambs, beveled door leaves, handles & tripwire traps
        for (door in r.built.doors) {
            if (door.def.roomA !in visible && door.def.roomB !in visible) continue
            val fy = door.def.floor * WorldBuilder.FLOOR_HEIGHT

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, door.def.x, fy, door.def.z)
            Matrix.rotateM(modelMatrix, 0, door.def.yawDeg, 0f, 1f, 0f)
            val isSteelDoor = door.def.surface == SurfaceId.PAINTED_STEEL || door.def.surface == SurfaceId.BRUSHED_STEEL
            val frameSurf = if (isSteelDoor) SurfaceId.PAINTED_STEEL else SurfaceId.WOOD_DOOR
            val frameTint = if (isSteelDoor) 0xFF424B57.toInt() else 0xFF4D3E33.toInt()
            drawBoundMesh(doorFrameMesh, frameTint, frameSurf)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, door.def.x, fy + 1.105f, door.def.z)
            Matrix.rotateM(modelMatrix, 0, door.def.yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, -0.575f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, door.openFraction * 90f, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, 0.575f, 0f, 0f)
            drawBoundMesh(doorLeafMesh, 0xFFFFFFFF.toInt(), door.def.surface)

            for (sideZ in floatArrayOf(-0.055f, 0.055f)) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, door.def.x, fy + 1.02f, door.def.z)
                Matrix.rotateM(modelMatrix, 0, door.def.yawDeg, 0f, 1f, 0f)
                Matrix.translateM(modelMatrix, 0, -0.575f, 0f, 0f)
                Matrix.rotateM(modelMatrix, 0, door.openFraction * 90f, 0f, 1f, 0f)
                Matrix.translateM(modelMatrix, 0, 0.98f, 0f, sideZ)
                Matrix.scaleM(modelMatrix, 0, 0.14f, 0.032f, 0.045f)
                drawBoundMesh(cubeMesh, 0xFFB8C0CA.toInt(), SurfaceId.BRUSHED_STEEL, metallicOverride = 0.90f)
            }

            if (door.tripwireActive && !activeShadowPass) {
                val wireEm = if (door.trapInspected) 0.55f else 0.14f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, door.def.x, fy + 0.34f, door.def.z)
                Matrix.rotateM(modelMatrix, 0, door.def.yawDeg, 0f, 1f, 0f)
                Matrix.translateM(modelMatrix, 0, 0f, 0f, 0.075f)
                Matrix.scaleM(modelMatrix, 0, 1.08f, 0.011f, 0.011f)
                drawBoundMesh(cubeMesh, 0xFFB8382E.toInt(), null, wireEm, wireEm * 0.25f, wireEm * 0.20f)

                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, door.def.x, fy + 0.34f, door.def.z)
                Matrix.rotateM(modelMatrix, 0, door.def.yawDeg, 0f, 1f, 0f)
                Matrix.translateM(modelMatrix, 0, -0.52f, 0f, 0.085f)
                drawBoundMesh(grenadeFragMesh, 0xFF3E4B3B.toInt(), SurfaceId.PAINTED_STEEL)
            }
        }

        // 3. Instanced props + flashing emergency cruiser lightbars / streetlamp bulbs / switch LEDs
        var shadowCount = 0
        val pulseFreq = if (reduceFlashing) 2.5f else 9.0f
        val strobeRedOn = sin(timeSec * pulseFreq) >= 0f
        for (roomId in visible) {
            val groups = roomPropGroups[roomId] ?: continue
            for (group in groups) {
                val isMultiPartVehicle = group.propType == "police_cruiser" ||
                    group.propType == "swat_bearcat" ||
                    group.propType == "car"

                if (isMultiPartVehicle) {
                    val vParts = vehiclePartsCache.getOrPut(group.propType) {
                        ProceduralMeshLibrary.buildVehicleMeshParts(group.propType)!!
                    }
                    for ((vIdx, prop) in group.items.withIndex()) {
                        val py = prop.floor * WorldBuilder.FLOOR_HEIGHT
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                        if (prop.yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)

                        val bodyHex = when (group.propType) {
                            "police_cruiser" -> 0xFF1A2433.toInt()
                            "swat_bearcat" -> 0xFF232931.toInt()
                            else -> intArrayOf(0xFF394656.toInt(), 0xFF563434.toInt(), 0xFF384B3E.toInt(), 0xFF4B4F55.toInt())[vIdx % 4]
                        }
                        val liveryHex = when (group.propType) {
                            "police_cruiser" -> 0xFFE5ECF4.toInt()
                            "swat_bearcat" -> 0xFF323A45.toInt()
                            else -> 0xFF282D34.toInt()
                        }
                        drawBoundMesh(vParts.bodyShell, bodyHex, SurfaceId.PAINTED_STEEL, metallicOverride = 0.42f)
                        drawBoundMesh(vParts.liveryTrim, liveryHex, SurfaceId.PAINTED_STEEL, metallicOverride = 0.25f)
                        drawBoundMesh(vParts.glassWindshield, 0xFF17222D.toInt(), SurfaceId.SAFETY_GLASS, metallicOverride = 0.12f)
                        drawBoundMesh(vParts.tiresRubber, 0xFF1A1D22.toInt(), SurfaceId.POLYMER, metallicOverride = 0.04f)
                        drawBoundMesh(vParts.alloyRimsAndSteel, 0xFF8C96A3.toInt(), SurfaceId.BRUSHED_STEEL, metallicOverride = 0.86f)
                        if (vParts.lightbarFrame.vertexCount > 0) {
                            drawBoundMesh(vParts.lightbarFrame, 0xFF5A6572.toInt(), SurfaceId.BRUSHED_STEEL, metallicOverride = 0.78f)
                        }

                        if (!activeShadowPass && group.propType == "police_cruiser") {
                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                            Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                            Matrix.translateM(modelMatrix, 0, -0.34f, 1.38f, -0.14f)
                            Matrix.scaleM(modelMatrix, 0, 0.48f, 0.10f, 0.22f)
                            drawBoundMesh(cubeMesh, 0xFFFF1E2D.toInt(), null, if (strobeRedOn) 1.35f else 0.10f, 0.08f, 0.12f)

                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                            Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                            Matrix.translateM(modelMatrix, 0, 0.34f, 1.38f, -0.14f)
                            Matrix.scaleM(modelMatrix, 0, 0.48f, 0.10f, 0.22f)
                            drawBoundMesh(cubeMesh, 0xFF1E7BFF.toInt(), null, 0.08f, if (!strobeRedOn) 0.48f else 0.06f, if (!strobeRedOn) 1.40f else 0.14f)

                            for (hx in floatArrayOf(-0.62f, 0.62f)) {
                                Matrix.setIdentityM(modelMatrix, 0)
                                Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                                Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                                Matrix.translateM(modelMatrix, 0, hx, 0.56f, 2.24f)
                                Matrix.scaleM(modelMatrix, 0, 0.22f, 0.12f, 0.04f)
                                drawBoundMesh(cubeMesh, 0xFFFFF4DC.toInt(), null, 0.85f, 0.80f, 0.65f)
                            }
                            for (tx in floatArrayOf(-0.66f, 0.66f)) {
                                Matrix.setIdentityM(modelMatrix, 0)
                                Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                                Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                                Matrix.translateM(modelMatrix, 0, tx, 0.58f, -2.23f)
                                Matrix.scaleM(modelMatrix, 0, 0.24f, 0.10f, 0.04f)
                                drawBoundMesh(cubeMesh, 0xFFD92626.toInt(), null, 0.72f, 0.10f, 0.10f)
                            }
                        } else if (!activeShadowPass && group.propType == "swat_bearcat") {
                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                            Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                            Matrix.translateM(modelMatrix, 0, -0.38f, 2.02f, 1.10f)
                            Matrix.scaleM(modelMatrix, 0, 0.52f, 0.09f, 0.18f)
                            drawBoundMesh(cubeMesh, 0xFFFF1E2D.toInt(), null, if (!strobeRedOn) 1.25f else 0.10f, 0.08f, 0.10f)

                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                            Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                            Matrix.translateM(modelMatrix, 0, 0.38f, 2.02f, 1.10f)
                            Matrix.scaleM(modelMatrix, 0, 0.52f, 0.09f, 0.18f)
                            drawBoundMesh(cubeMesh, 0xFF1E7BFF.toInt(), null, 0.08f, if (strobeRedOn) 0.44f else 0.06f, if (strobeRedOn) 1.32f else 0.14f)

                            for (hx in floatArrayOf(-0.74f, 0.74f)) {
                                Matrix.setIdentityM(modelMatrix, 0)
                                Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                                Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                                Matrix.translateM(modelMatrix, 0, hx, 0.88f, 2.86f)
                                Matrix.scaleM(modelMatrix, 0, 0.24f, 0.14f, 0.04f)
                                drawBoundMesh(cubeMesh, 0xFFFFF4DC.toInt(), null, 0.90f, 0.85f, 0.68f)
                            }
                        }
                    }
                    continue
                }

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

                if (!activeShadowPass) {
                    when (group.propType) {
                        "streetlamp" -> {
                            for (prop in group.items) {
                                val py = prop.floor * WorldBuilder.FLOOR_HEIGHT
                                Matrix.setIdentityM(modelMatrix, 0)
                                Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                                Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                                Matrix.translateM(modelMatrix, 0, 0.86f, 3.81f, 0f)
                                Matrix.scaleM(modelMatrix, 0, 0.30f, 0.045f, 0.18f)
                                drawBoundMesh(cubeMesh, 0xFFFFE4B5.toInt(), null, 1.05f, 0.78f, 0.42f)
                            }
                        }
                        "floodlight_tripod" -> {
                            for (prop in group.items) {
                                val py = prop.floor * WorldBuilder.FLOOR_HEIGHT
                                for (fx in floatArrayOf(-0.22f, 0.22f)) {
                                    Matrix.setIdentityM(modelMatrix, 0)
                                    Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                                    Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                                    Matrix.translateM(modelMatrix, 0, fx, 2.30f, 0.065f)
                                    Matrix.scaleM(modelMatrix, 0, 0.22f, 0.14f, 0.025f)
                                    drawBoundMesh(cubeMesh, 0xFFF2F6FF.toInt(), null, 1.15f, 1.12f, 1.02f)
                                }
                            }
                        }
                        "light_switch_box" -> {
                            for (prop in group.items) {
                                val py = prop.floor * WorldBuilder.FLOOR_HEIGHT
                                val isOn = r.isRoomLightOn(prop.roomId)
                                Matrix.setIdentityM(modelMatrix, 0)
                                Matrix.translateM(modelMatrix, 0, prop.x, py, prop.z)
                                Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                                Matrix.translateM(modelMatrix, 0, 0f, 1.40f, 0.032f)
                                Matrix.scaleM(modelMatrix, 0, 0.032f, 0.032f, 0.025f)
                                val ledCol = if (isOn) 0xFF39D98A.toInt() else 0xFFFFB020.toInt()
                                drawBoundMesh(cubeMesh, ledCol, null, if (isOn) 0.18f else 0.90f, if (isOn) 0.90f else 0.55f, 0.16f)
                            }
                        }
                    }
                }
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
            if ("hq_interrogation" in visible && hqDetainedSuspectCount > 0) {
                val breathDetain = if (reduceMotion) 0f else sin(timeSec * 1.5f) * 0.008f
                val detainProfile = CharacterVisualProfile(
                    skinHex = GearDB.skinTones[2],
                    eyeHex = GearDB.eyeColors[0],
                    hairHex = 0xFF1A1614.toInt(),
                    hairStyleMeshIdx = 2,
                    facialHairMeshIdx = 0,
                    headwearMode = HeadwearMode.OPEN_FACE,
                    goggleMode = GoggleMode.NONE,
                    torsoHex = 0xFF9E532E.toInt(),
                    pantsHex = 0xFF8B4726.toInt(),
                    vestHex = 0xFF9E532E.toInt(),
                    build = "standard",
                    heightCm = 179
                )
                drawCharacter(
                    x = -6.0f, y = 0.0f, z = -15.25f, yawDeg = 0f,
                    skinHex = detainProfile.skinHex,
                    uniformHex = detainProfile.torsoHex,
                    vestHex = detainProfile.vestHex,
                    helmetHex = 0xFF282D34.toInt(),
                    build = detainProfile.build, heightCm = detainProfile.heightCm,
                    hasHelmet = false, breathOffset = breathDetain,
                    handsUp = true, downed = false, armed = false,
                    hasArmoredVest = false, isSwat = false,
                    kneeling = true, phaseOffset = 0.6f,
                    visualProfile = detainProfile
                )
            }
        }

        // 5. Evidence items
        for (ev in r.remainingEvidence) {
            if (ev.roomId !in visible) continue
            drawBox(ev.x, ev.floor * WorldBuilder.FLOOR_HEIGHT + 0.82f, ev.z, 0.34f, 0.10f, 0.24f, 0f, 0xFFFFD060.toInt(), SurfaceId.OAK_VENEER, 0.26f, 0.18f, 0.03f)
        }

        // 6. World-space Squad, Suspects & Civilians with articulated 11-part GLB rig, unique faces & modular gear
        for ((mIdx, m) in r.squad.withIndex()) {
            if (r.isHq && m.floor != r.playerFloor) continue
            val breath = if (reduceMotion) 0f else sin(m.idlePhase) * 0.010f
            val mAp = r.squadAppearanceOverrides[m.profile.id]
            val mProf = ProceduralMeshLibrary.resolveRosterVisualProfile(m.profile, mAp)
            val mWep = CatalogDB.findWeapon(r.squadWeaponIds[m.profile.id] ?: "") ?: CatalogDB.primaries.first()
            drawCharacter(
                x = m.x, y = m.y, z = m.z, yawDeg = m.yawDeg,
                skinHex = mProf.skinHex, uniformHex = mProf.torsoHex, vestHex = mProf.vestHex, helmetHex = mProf.helmetHex,
                build = mProf.build, heightCm = mProf.heightCm,
                hasHelmet = mProf.headwearMode != HeadwearMode.TACTICAL_CAP && mProf.headwearMode != HeadwearMode.BALACLAVA_ONLY && mProf.headwearMode != HeadwearMode.OPEN_FACE,
                breathOffset = breath, handsUp = false, downed = m.damage.downed,
                armed = !r.isHq, injuries = m.damage, weaponDef = mWep,
                hasArmoredVest = (mAp?.torsoArmorId ?: "armor_medium_plate") != "armor_none",
                isSwat = true,
                hasBalaclava = mProf.headwearMode == HeadwearMode.HELMET_BALACLAVA || mProf.headwearMode == HeadwearMode.BALACLAVA_ONLY,
                moveSpeed = m.lastMoveSpeed,
                flinchBlend = (m.flinchTimer / 0.28f).coerceIn(0f, 1f),
                isAds = m.isAiming,
                phaseOffset = mIdx * 0.85f,
                visualProfile = mProf
            )
            if (shadowCount < maxInstancedCount) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, m.x, m.y, m.z)
                writeInstanceSlot(shadowCount++, 0.04f, 0.05f, 0.07f, 0.42f)
            }
        }
        for ((sIdx, s) in r.suspects.withIndex()) {
            if (s.roomId !in visible && s.floor != r.playerFloor) continue
            val sProf = ProceduralMeshLibrary.resolveSuspectVisualProfile(s.spawn, r.mission.id, sIdx)
            val sWep = CatalogDB.findWeapon(s.spawn.weaponId)
            val hasHelm = sProf.headwearMode == HeadwearMode.HELMET_ONLY ||
                sProf.headwearMode == HeadwearMode.HELMET_BALACLAVA ||
                sProf.headwearMode == HeadwearMode.HELMET_GAITER ||
                sProf.headwearMode == HeadwearMode.HELMET_FULL_VISOR
            val useMask = sProf.headwearMode == HeadwearMode.HELMET_BALACLAVA || sProf.headwearMode == HeadwearMode.BALACLAVA_ONLY
            drawCharacter(
                x = s.x, y = s.y, z = s.z, yawDeg = s.yawDeg,
                skinHex = sProf.skinHex, uniformHex = sProf.torsoHex, vestHex = sProf.vestHex, helmetHex = sProf.helmetHex,
                build = sProf.build, heightCm = sProf.heightCm, hasHelmet = hasHelm,
                breathOffset = 0f, handsUp = s.state == SuspectState.SURRENDERED, downed = s.damage.downed,
                armed = !s.weaponDropped, injuries = s.damage, weaponDef = sWep,
                hasArmoredVest = s.spawn.armored, isSwat = false,
                hasBalaclava = useMask, hasHoodie = !s.spawn.armored && !hasHelm,
                moveSpeed = s.lastMoveSpeed,
                isAds = s.state == SuspectState.ENGAGED && !s.weaponDropped,
                flinchBlend = (s.flinchTimer / 0.28f).coerceIn(0f, 1f),
                kneeling = s.cuffed,
                phaseOffset = sIdx * 1.15f,
                visualProfile = sProf
            )
            if (shadowCount < maxInstancedCount) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, s.x, s.y, s.z)
                writeInstanceSlot(shadowCount++, 0.04f, 0.05f, 0.07f, 0.42f)
            }
        }
        for ((cIdx, c) in r.civilians.withIndex()) {
            if (c.evacuated) continue
            if (c.roomId !in visible && c.floor != r.playerFloor) continue
            val cProf = ProceduralMeshLibrary.resolveCivilianVisualProfile(c.spawn, r.mission.id, cIdx)
            drawCharacter(
                x = c.x, y = c.y, z = c.z, yawDeg = c.yawDeg,
                skinHex = cProf.skinHex, uniformHex = cProf.torsoHex, vestHex = cProf.torsoHex, helmetHex = cProf.torsoHex,
                build = cProf.build, heightCm = cProf.heightCm, hasHelmet = false,
                breathOffset = 0f, handsUp = c.restrained, downed = c.damage.downed,
                armed = false, injuries = c.damage, hasArmoredVest = false, isSwat = false,
                moveSpeed = c.lastMoveSpeed,
                kneeling = c.restrained && c.isHostage,
                phaseOffset = cIdx * 0.95f,
                visualProfile = cProf
            )
            if (shadowCount < maxInstancedCount) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, c.x, c.y, c.z)
                writeInstanceSlot(shadowCount++, 0.04f, 0.05f, 0.07f, 0.40f)
            }
        }

        if (!activeShadowPass && shadowCount > 0) {
            drawInstancedBatch(contactShadowMesh, shadowCount, null)
        }

        if (activeShadowPass) return

        // 7. Instanced Ejected Brass Shell Casings
        var casingCount = 0
        for (c in r.shellCasings) {
            if (!c.active || c.floor != r.playerFloor) continue
            if (casingCount >= 32) break
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, c.x, c.y, c.z)
            Matrix.rotateM(modelMatrix, 0, c.yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
            writeInstanceSlot(casingCount++, 0.92f, 0.74f, 0.28f, 1.0f)
        }
        if (casingCount > 0) {
            drawInstancedBatch(shellCasingMesh, casingCount, SurfaceId.BRUSHED_STEEL)
        }

        // 8. Bullet tracers, grenades, VFX pools (fireball/smoke/spark/shockwave/debris/blood), gibs & decals
        for (g in r.grenades) {
            if (!g.active || g.detonated || g.floor != r.playerFloor) continue
            val gMesh = when (g.type) {
                "FRAG" -> grenadeFragMesh
                "BREACH" -> grenadeBreachMesh
                else -> grenadeFlashMesh
            }
            val gCol = when (g.type) {
                "FRAG" -> 0xFF3E4B3B.toInt()
                "BREACH" -> 0xFF3D444E.toInt()
                else -> 0xFF282E36.toInt()
            }
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, g.x, g.y, g.z)
            Matrix.rotateM(modelMatrix, 0, (timeSec * 140f) % 360f, 0f, 1f, 0f)
            drawBoundMesh(gMesh, gCol, SurfaceId.PAINTED_STEEL)
        }

        for (gib in r.detachedGibs) {
            if (!gib.active || gib.floor != r.playerFloor) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, gib.x, gib.y, gib.z)
            Matrix.rotateM(modelMatrix, 0, gib.yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, if (gib.settled) 90f else gib.pitchDeg, 1f, 0f, 0f)
            drawBoundMesh(if (gib.isArm) gibArmMesh else gibLegMesh, 0xFF701416.toInt(), SurfaceId.UNIFORM_FABRIC)
        }

        for (t in r.tracers) {
            if (!t.active) continue
            val dx = t.x1 - t.x0
            val dy = t.y1 - t.y0
            val dz = t.z1 - t.z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)
            val mx = (t.x0 + t.x1) * 0.5f
            val my = (t.y0 + t.y1) * 0.5f
            val mz = (t.z0 + t.z1) * 0.5f
            val tYaw = Math.toDegrees(atan2(-dx.toDouble(), -dz.toDouble())).toFloat()
            val tPitch = Math.toDegrees(atan2(dy.toDouble(), hypot(dx.toDouble(), dz.toDouble()))).toFloat()
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, mx, my, mz)
            Matrix.rotateM(modelMatrix, 0, tYaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, tPitch, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.025f, 0.025f, len.coerceAtMost(2.2f))
            drawBoundMesh(cubeMesh, 0xFFFFDF8A.toInt(), null, 0.98f, 0.75f, 0.25f)
        }

        for (p in r.fxParticles) {
            if (!p.active || p.floor != r.playerFloor) continue
            val u = (1f - (p.ttl / p.maxTtl.coerceAtLeast(0.05f))).coerceIn(0f, 1f)
            val sz = p.size + (p.endSize - p.size) * u
            when (p.kind) {
                com.example.combat.FxKind.FIREBALL -> drawBox(p.x, p.y, p.z, sz, sz, sz, timeSec * 120f, 0xFFFF8C24.toInt(), null, 1.35f * (1f - u), 0.52f * (1f - u), 0.10f)
                com.example.combat.FxKind.SMOKE -> {
                    GLES30.glDepthMask(false)
                    drawBox(p.x, p.y, p.z, sz, sz * 0.85f, sz, timeSec * 25f, 0x55363D46, null)
                    GLES30.glDepthMask(true)
                }
                com.example.combat.FxKind.SPARK -> drawBox(p.x, p.y, p.z, sz, sz, sz * 1.8f, 0f, 0xFFFFE082.toInt(), null, 1.4f, 0.95f, 0.35f)
                com.example.combat.FxKind.SHOCKWAVE -> {
                    GLES30.glDepthMask(false)
                    drawBox(p.x, p.y, p.z, sz, 0.03f, sz, 0f, 0x44FFD085, null, 0.45f * (1f - u), 0.32f * (1f - u), 0.15f)
                    GLES30.glDepthMask(true)
                }
                com.example.combat.FxKind.DEBRIS -> drawBox(p.x, p.y, p.z, sz, sz * 0.6f, sz, timeSec * 190f, 0xFF3E3A35.toInt(), SurfaceId.POURED_CONCRETE)
                com.example.combat.FxKind.BLOOD_SPURT -> drawBox(p.x, p.y, p.z, sz, sz, sz, 0f, 0xFF8A0E12.toInt(), null)
            }
        }
        for (p in r.bloodParticles) {
            if (!p.active || p.floor != r.playerFloor) continue
            val u = (1f - (p.ttl / p.maxTtl.coerceAtLeast(0.05f))).coerceIn(0f, 1f)
            val sz = p.size + (p.endSize - p.size) * u
            drawBox(p.x, p.y, p.z, sz, sz, sz, 0f, 0xFF9E1014.toInt(), null)
        }

        for (d in r.decals) {
            if (!d.active) continue
            if (d.kind == 2) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, d.x + d.nx * 0.015f, d.y + d.ny * 0.015f, d.z + d.nz * 0.015f)
                if (abs(d.ny) < 0.7f) {
                    val dYaw = Math.toDegrees(atan2(d.nx.toDouble(), d.nz.toDouble())).toFloat()
                    Matrix.rotateM(modelMatrix, 0, dYaw, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
                }
                Matrix.scaleM(modelMatrix, 0, 0.42f, 1f, 0.42f)
                drawCustomTexDisc(0xFFA81416.toInt(), textures.getBloodSplatterTex(), roughness = 0.08f)
            } else {
                val col = if (d.kind == 1) 0xFF15181C.toInt() else 0xFF22272E.toInt()
                drawBox(d.x, d.y + 0.012f, d.z, 0.14f, 0.02f, 0.14f, 0f, col)
            }
        }
    }

    private fun renderFirstPersonWeapon(
        r: MissionRunner,
        eyeX: Float, eyeY: Float, eyeZ: Float,
        yawDeg: Float, pitchDeg: Float,
        cantDeg: Float = 0f
    ) {
        // Dedicated close-range viewmodel nearPlane = 0.025f so foreground 1P forearms/wrists are NEVER clipped
        val aspect = fboWidth.toFloat() / fboHeight.toFloat().coerceAtLeast(1f)
        val viewmodelFov = lerp(60f, 58f, r.adsBlend)
        Matrix.perspectiveM(projMatrix, 0, viewmodelFov, aspect, 0.025f, 4.5f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uVpLoc, 1, false, vpMatrix, 0)

        val w = r.activeWeapon()
        val hasOptic = r.activeSlot == 0 && r.loadout.primaryAttachments.containsKey("optic")
        val hasSupp = r.activeSlot == 0 && r.loadout.primaryAttachments["muzzle"] == "ironwood_qs9"
        val hasGrip = r.activeSlot == 0 && r.loadout.primaryAttachments.containsKey("grip")
        val hasStock = r.activeSlot == 0 && r.loadout.primaryAttachments.containsKey("stock")
        val hasExt = r.activeSlot == 0 && r.loadout.primaryAttachments.containsKey("magazine")
        val hasLaser = (r.activeSlot == 0 && r.loadout.primaryAttachments.containsKey("laser")) || r.laserOn || ("corvane_ls5" in r.loadout.equipmentIds)
        val hasLight = (r.activeSlot == 0 && r.loadout.primaryAttachments.containsKey("light")) || r.lightOn || ("sallow_wl2" in r.loadout.equipmentIds)
        val tuning = r.loadout.weaponTunings[w.id] ?: WeaponTuning()
        val parts = getWeaponParts(w, hasOptic, hasLaser, hasLight, hasSupp, hasGrip, hasStock, hasExt, tuning)

        val isSidearm = w.weaponClass == WeaponClass.PISTOL || w.weaponClass == WeaponClass.REVOLVER || w.weaponClass == WeaponClass.CED
        val isBaton = w.weaponClass == WeaponClass.BATON
        val adsX = if (bodyCamEnabled) 0.115f * (1f - r.adsBlend * 0.65f) else 0.145f * (1f - r.adsBlend)
        val adsY = if (bodyCamEnabled) -0.105f * (1f - r.adsBlend * 0.28f) else -0.145f * (1f - r.adsBlend * 0.44f)
        val adsZ = (if (bodyCamEnabled) -0.44f else -0.39f) + r.adsBlend * 0.07f - tuning.stockPullOffset * 0.25f
        val recoilZ = if (r.muzzleFlashTimer > 0f) 0.030f else 0f
        val sprintDipY = if (r.isSprintingNow) -0.055f else 0f
        val sprintYaw = if (r.isSprintingNow) 22f else 0f

        val reloadFrac = if (r.reloadTimer > 0f) (1f - (r.reloadTimer / w.reloadSec.coerceAtLeast(0.4f))).coerceIn(0f, 1f) else 0f
        val reloadPhase = if (reloadFrac > 0f) sin(reloadFrac * 3.14159f) else 0f
        val reloadDipY = reloadPhase * -0.075f
        val reloadRoll = reloadPhase * 24f
        val swayOffsetX = if (reduceMotion) 0f else sin(timeSec * 2.1f) * (0.002f + r.fatigue * 0.006f) * (1f - r.adsBlend * 0.6f)
        val swayOffsetY = if (reduceMotion) 0f else cos(timeSec * 3.8f) * (0.0015f + r.fatigue * 0.005f) * (1f - r.adsBlend * 0.6f)

        val wx = adsX + swayOffsetX
        val wy = adsY + swayOffsetY + sprintDipY + reloadDipY
        val wz = adsZ + recoilZ

        fun pushWeaponBaseTransform() {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, cantDeg, 0f, 0f, 1f)
            Matrix.translateM(modelMatrix, 0, wx, wy, wz)
            if (sprintYaw != 0f) Matrix.rotateM(modelMatrix, 0, sprintYaw, 0f, 1f, 0f)
            if (reloadRoll != 0f) Matrix.rotateM(modelMatrix, 0, reloadRoll, 0f, 0f, 1f)
        }

        pushWeaponBaseTransform()
        drawWeaponPartsAtCurrentModel(parts, hasOptic, hasLaser || hasLight)

        if (hasOptic) {
            val oz = -0.015f + tuning.opticRailOffset.coerceIn(-0.05f, 0.05f)
            pushWeaponBaseTransform()
            Matrix.translateM(modelMatrix, 0, 0f, if (isSidearm) 0.070f else 0.092f, oz)
            Matrix.scaleM(modelMatrix, 0, 0.0045f, 0.0045f, 0.0045f)
            drawBoundMesh(cubeMesh, 0xFFFF4D38.toInt(), null, 0.95f, 0.25f, 0.12f)
        }

        val uniformCol = GearDB.uniforms.firstOrNull { it.id == r.appearance.uniformId }?.primaryColor ?: 0xFF233245.toInt()

        // Right firing hand + cuffed ripstop sleeve on pistol grip
        pushWeaponBaseTransform()
        Matrix.translateM(modelMatrix, 0, 0.006f, -0.036f, 0.068f)
        Matrix.rotateM(modelMatrix, 0, -14f, 1f, 0f, 0f)
        drawBoundMesh(fpRightHandMesh, 0xFF262B32.toInt(), SurfaceId.LEATHER_GLOVES, injuries = r.playerDamage)
        Matrix.translateM(modelMatrix, 0, 0.028f, -0.022f, 0.056f)
        Matrix.rotateM(modelMatrix, 0, -18f, 0f, 1f, 0f)
        drawBoundMesh(fpRightSleeveMesh, uniformCol, SurfaceId.UNIFORM_FABRIC, injuries = r.playerDamage)

        // Compact Left Support Hand + Watch + 40-degree Upward Ripstop Forearm into handguard underside
        // (+Z runs back/down toward elbow, so positive armPitchDeg lifts the forearm upward from bottom-center-left)
        val leftArmPose = ProceduralMeshLibrary.computeFirstPersonLeftArmPose(
            weaponClass = w.weaponClass,
            hasGrip = hasGrip,
            adsBlend = r.adsBlend,
            reloadFrac = reloadFrac
        )
        pushWeaponBaseTransform()
        Matrix.translateM(modelMatrix, 0, leftArmPose.handX, leftArmPose.handY, leftArmPose.handZ)
        Matrix.rotateM(modelMatrix, 0, leftArmPose.handYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, leftArmPose.handRollDeg, 0f, 0f, 1f)
        drawBoundMesh(fpLeftHandMesh, 0xFF262B32.toInt(), SurfaceId.LEATHER_GLOVES, injuries = r.playerDamage)
        Matrix.translateM(modelMatrix, 0, -0.008f, -0.012f, 0.026f)
        Matrix.rotateM(modelMatrix, 0, leftArmPose.armYawDeg - leftArmPose.handYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, leftArmPose.armPitchDeg, 1f, 0f, 0f)
        drawBoundMesh(fpWatchMesh, 0xFF1E242B.toInt(), SurfaceId.BRUSHED_STEEL)
        Matrix.translateM(modelMatrix, 0, -0.004f, -0.004f, 0.014f)
        drawBoundMesh(fpLeftSleeveMesh, uniformCol, SurfaceId.UNIFORM_FABRIC, injuries = r.playerDamage)

        if (r.muzzleFlashTimer > 0f) {
            val mz = -0.18f - w.barrelLengthM
            for (rot in floatArrayOf(0f, 45f)) {
                pushWeaponBaseTransform()
                Matrix.translateM(modelMatrix, 0, 0f, 0.034f, mz)
                Matrix.rotateM(modelMatrix, 0, rot, 0f, 0f, 1f)
                Matrix.scaleM(modelMatrix, 0, 0.14f, 0.035f, 0.035f)
                drawBoundMesh(cubeMesh, 0xFFFFDA85.toInt(), null, 0.98f, 0.72f, 0.25f)
            }
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)
}
