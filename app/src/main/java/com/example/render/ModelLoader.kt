package com.example.render

import android.content.res.AssetManager
import android.opengl.GLES30
import android.opengl.Matrix
import com.example.core.NativeBridge
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class RawGlbGeometry(
    val interleavedVertices: FloatArray,
    val vertexCount: Int
)

enum class HumanPartId {
    HEAD_NECK,
    UPPER_TORSO,
    PELVIS,
    LEFT_UPPER_ARM,
    LEFT_FOREARM,
    LEFT_HAND,
    RIGHT_UPPER_ARM,
    RIGHT_FOREARM,
    RIGHT_HAND,
    LEFT_THIGH,
    LEFT_CALF,
    LEFT_BOOT,
    RIGHT_THIGH,
    RIGHT_CALF,
    RIGHT_BOOT
}

data class RawHumanPart(
    val partId: HumanPartId,
    val interleavedVertices: FloatArray,
    val vertexCount: Int,
    val pivotX: Float,
    val pivotY: Float,
    val pivotZ: Float
)

data class RawHumanRig(
    val parts: Map<HumanPartId, RawHumanPart>,
    val leftShoulderPivot: Triple<Float, Float, Float>,
    val rightShoulderPivot: Triple<Float, Float, Float>,
    val leftUpperArmLen: Float,
    val leftForearmLen: Float,
    val rightUpperArmLen: Float,
    val rightForearmLen: Float,
    val leftHipPivot: Triple<Float, Float, Float>,
    val rightHipPivot: Triple<Float, Float, Float>,
    val leftThighLen: Float,
    val leftCalfLen: Float,
    val rightThighLen: Float,
    val rightCalfLen: Float,
    val headPivot: Triple<Float, Float, Float>,
    val spinePivot: Triple<Float, Float, Float>,
    val pelvisPivot: Triple<Float, Float, Float>,
    val leftArmBindAngleDeg: Float,
    val rightArmBindAngleDeg: Float,
    val headFaceFrontZ: Float = 0.110f,
    val headEyeLevelY: Float = 1.646f,
    val headCrownY: Float = 1.772f
)

class HumanRigMeshes(
    val meshes: Map<HumanPartId, GlMesh>,
    val rigMeta: RawHumanRig
) {
    fun meshFor(partId: HumanPartId): GlMesh? = meshes[partId]

    fun release() {
        meshes.values.forEach { it.release() }
    }
}

/**
 * Self-contained glTF 2.0 binary (.glb) parser with node transform baking,
 * 1.78m human height / Y=0.0f grounding / -Z facing normalization via NativeBridge,
 * and adaptive vertex-region slicing into articulated anatomical body parts.
 */
object ModelLoader {
    private const val GLB_MAGIC = 0x46546C67 // "glTF"
    private const val CHUNK_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_BIN = 0x004E4942 // "BIN\0"

    fun loadNormalizedHumanMesh(
        assetManager: AssetManager?,
        assetPath: String = "models/human_base.glb"
    ): GlMesh? {
        if (assetManager == null) return null
        val bytes = runCatching {
            assetManager.open(assetPath).use { it.readBytes() }
        }.getOrNull() ?: return null
        val raw = parseGlbToNormalizedRaw(bytes) ?: return null
        return uploadInterleavedMesh(raw.interleavedVertices, raw.vertexCount)
    }

    fun loadSlicedHumanRig(
        assetManager: AssetManager?,
        assetPath: String = "models/human_base.glb"
    ): HumanRigMeshes? {
        if (assetManager == null) return null
        val bytes = runCatching {
            assetManager.open(assetPath).use { it.readBytes() }
        }.getOrNull() ?: return null
        val raw = parseGlbToNormalizedRaw(bytes) ?: return null
        val rig = sliceNormalizedHumanRig(raw) ?: return null
        val uploaded = HashMap<HumanPartId, GlMesh>(rig.parts.size)
        for ((id, part) in rig.parts) {
            if (part.vertexCount >= 3) {
                uploaded[id] = uploadInterleavedMesh(part.interleavedVertices, part.vertexCount)
            }
        }
        if (uploaded.isEmpty()) return null
        return HumanRigMeshes(uploaded, rig)
    }

    /**
     * Converts normalized -Z-forward RawGlbGeometry into +Z-forward local rig space (matching
     * all tactical accessories/armor/helmets) and slices triangles into articulated body parts
     * with measured pivots and straightened canonical -Y limb segments so there is ZERO A/T-pose.
     */
    fun sliceNormalizedHumanRig(raw: RawGlbGeometry): RawHumanRig? {
        if (raw.vertexCount < 3 || raw.interleavedVertices.size < raw.vertexCount * 8) return null
        val triCount = raw.vertexCount / 3
        if (triCount <= 0) return null

        // Copy & rotate 180° around Y (x -> -x, z -> -z, nx -> -nx, nz -> -nz) to match +Z forward rig
        val vPlusZ = FloatArray(raw.vertexCount * 8)
        for (i in 0 until raw.vertexCount) {
            val b = i * 8
            vPlusZ[b] = -raw.interleavedVertices[b]
            vPlusZ[b + 1] = raw.interleavedVertices[b + 1]
            vPlusZ[b + 2] = -raw.interleavedVertices[b + 2]
            vPlusZ[b + 3] = -raw.interleavedVertices[b + 3]
            vPlusZ[b + 4] = raw.interleavedVertices[b + 4]
            vPlusZ[b + 5] = -raw.interleavedVertices[b + 5]
            vPlusZ[b + 6] = raw.interleavedVertices[b + 6]
            vPlusZ[b + 7] = raw.interleavedVertices[b + 7]
        }

        // Helper: is a point (x, y) in the outward arm region vs torso/hips
        fun armThreshX(y: Float): Float {
            val drop = (1.36f - y).coerceIn(0f, 0.36f) / 0.36f
            return 0.180f + drop * 0.065f
        }

        // First pass: find shoulder pivots, hand tips, hip/knee/ankle pivots from arm/leg vertex distributions
        var lShX = 0.188f; var lShY = 1.40f; var lShZ = -0.02f; var lShScore = Float.MAX_VALUE
        var rShX = -0.188f; var rShY = 1.40f; var rShZ = -0.02f; var rShScore = Float.MAX_VALUE
        var lTipX = 0.56f; var lTipY = 0.86f; var lTipZ = -0.06f; var lTipScore = -Float.MAX_VALUE
        var rTipX = -0.56f; var rTipY = 0.86f; var rTipZ = -0.06f; var rTipScore = -Float.MAX_VALUE

        for (i in 0 until raw.vertexCount) {
            val b = i * 8
            val x = vPlusZ[b]
            val y = vPlusZ[b + 1]
            val z = vPlusZ[b + 2]
            if (y in 0.72f..1.465f && abs(x) > armThreshX(y)) {
                if (x > 0f) {
                    val shDist = abs(y - 1.41f) + abs(x - 0.19f) * 1.4f
                    if (shDist < lShScore) { lShScore = shDist; lShX = x; lShY = y; lShZ = z }
                    val tipDist = hypot(x - 0.19f, y - 1.41f)
                    if (tipDist > lTipScore) { lTipScore = tipDist; lTipX = x; lTipY = y; lTipZ = z }
                } else {
                    val shDist = abs(y - 1.41f) + abs(x + 0.19f) * 1.4f
                    if (shDist < rShScore) { rShScore = shDist; rShX = x; rShY = y; rShZ = z }
                    val tipDist = hypot(x + 0.19f, y - 1.41f)
                    if (tipDist > rTipScore) { rTipScore = tipDist; rTipX = x; rTipY = y; rTipZ = z }
                }
            }
        }
        // Keep symmetric clean shoulder Y/X
        val shXMag = ((abs(lShX) + abs(rShX)) * 0.5f).coerceIn(0.17f, 0.23f)
        val shYAvg = ((lShY + rShY) * 0.5f).coerceIn(1.34f, 1.44f)
        val shZAvg = ((lShZ + rShZ) * 0.5f).coerceIn(-0.06f, 0.04f)
        lShX = shXMag; lShY = shYAvg; lShZ = shZAvg
        rShX = -shXMag; rShY = shYAvg; rShZ = shZAvg

        val lReach = hypot(lTipX - lShX, lTipY - lShY).coerceIn(0.45f, 0.85f)
        val rReach = hypot(rTipX - rShX, rTipY - rShY).coerceIn(0.45f, 0.85f)

        val lArmBindDeg = Math.toDegrees(atan2((lTipX - lShX).toDouble(), -(lTipY - lShY).toDouble())).toFloat()
        val rArmBindDeg = Math.toDegrees(atan2((rTipX - rShX).toDouble(), -(rTipY - rShY).toDouble())).toFloat()

        // Elbow & wrist pivots interpolated along measured arm axis
        val lElbowT = 0.43f
        val lWristT = 0.78f
        val lElX = lShX + (lTipX - lShX) * lElbowT
        val lElY = lShY + (lTipY - lShY) * lElbowT
        val lElZ = lShZ + (lTipZ - lShZ) * lElbowT
        val lWrX = lShX + (lTipX - lShX) * lWristT
        val lWrY = lShY + (lTipY - lShY) * lWristT
        val lWrZ = lShZ + (lTipZ - lShZ) * lWristT

        val rElbowT = 0.43f
        val rWristT = 0.78f
        val rElX = rShX + (rTipX - rShX) * rElbowT
        val rElY = rShY + (rTipY - rShY) * rElbowT
        val rElZ = rShZ + (rTipZ - rShZ) * rElbowT
        val rWrX = rShX + (rTipX - rShX) * rWristT
        val rWrY = rShY + (rTipY - rShY) * rWristT
        val rWrZ = rShZ + (rTipZ - rShZ) * rWristT

        val lUpperLen = hypot(lElX - lShX, lElY - lShY).coerceIn(0.20f, 0.36f)
        val lForeLen = hypot(lWrX - lElX, lWrY - lElY).coerceIn(0.18f, 0.34f)
        val rUpperLen = hypot(rElX - rShX, rElY - rShY).coerceIn(0.20f, 0.36f)
        val rForeLen = hypot(rWrX - rElX, rWrY - rElY).coerceIn(0.18f, 0.34f)

        // Leg pivots (hip -> knee -> ankle) measured from leg centroids
        var lHipXSum = 0f; var lHipCnt = 0
        var rHipXSum = 0f; var rHipCnt = 0
        var lKneeXSum = 0f; var lKneeCnt = 0
        var rKneeXSum = 0f; var rKneeCnt = 0
        var lAnkXSum = 0f; var lAnkCnt = 0
        var rAnkXSum = 0f; var rAnkCnt = 0
        for (i in 0 until raw.vertexCount) {
            val b = i * 8
            val x = vPlusZ[b]
            val y = vPlusZ[b + 1]
            if (abs(x) <= 0.28f) {
                when {
                    y in 0.76f..0.90f -> if (x >= 0f) { lHipXSum += x; lHipCnt++ } else { rHipXSum += x; rHipCnt++ }
                    y in 0.44f..0.55f -> if (x >= 0f) { lKneeXSum += x; lKneeCnt++ } else { rKneeXSum += x; rKneeCnt++ }
                    y in 0.08f..0.16f -> if (x >= 0f) { lAnkXSum += x; lAnkCnt++ } else { rAnkXSum += x; rAnkCnt++ }
                }
            }
        }
        val lHipX = if (lHipCnt > 0) (lHipXSum / lHipCnt).coerceIn(0.06f, 0.15f) else 0.10f
        val rHipX = if (rHipCnt > 0) (rHipXSum / rHipCnt).coerceIn(-0.15f, -0.06f) else -0.10f
        val lHipY = 0.87f; val rHipY = 0.87f
        val lKneeX = if (lKneeCnt > 0) (lKneeXSum / lKneeCnt).coerceIn(0.06f, 0.18f) else lHipX
        val rKneeX = if (rKneeCnt > 0) (rKneeXSum / rKneeCnt).coerceIn(-0.18f, -0.06f) else rHipX
        val lKneeY = 0.49f; val rKneeY = 0.49f
        val lAnkX = if (lAnkCnt > 0) (lAnkXSum / lAnkCnt).coerceIn(0.06f, 0.20f) else lKneeX
        val rAnkX = if (rAnkCnt > 0) (rAnkXSum / rAnkCnt).coerceIn(-0.20f, -0.06f) else rKneeX
        val lAnkY = 0.115f; val rAnkY = 0.115f

        val lThighLen = hypot(lKneeX - lHipX, lKneeY - lHipY).coerceIn(0.30f, 0.48f)
        val lCalfLen = hypot(lAnkX - lKneeX, lAnkY - lKneeY).coerceIn(0.30f, 0.48f)
        val rThighLen = hypot(rKneeX - rHipX, rKneeY - rHipY).coerceIn(0.30f, 0.48f)
        val rCalfLen = hypot(rAnkX - rKneeX, rAnkY - rKneeY).coerceIn(0.30f, 0.48f)

        val lThighBindZ = -Math.toDegrees(atan2((lKneeX - lHipX).toDouble(), -(lKneeY - lHipY).toDouble())).toFloat()
        val rThighBindZ = -Math.toDegrees(atan2((rKneeX - rHipX).toDouble(), -(rKneeY - rHipY).toDouble())).toFloat()
        val lCalfBindZ = -Math.toDegrees(atan2((lAnkX - lKneeX).toDouble(), -(lAnkY - lKneeY).toDouble())).toFloat()
        val rCalfBindZ = -Math.toDegrees(atan2((rAnkX - rKneeX).toDouble(), -(rAnkY - rKneeY).toDouble())).toFloat()

        // Cancel A-pose abduction at slicing time so every arm segment hangs straight along -Y
        val lArmCancelZ = -lArmBindDeg
        val rArmCancelZ = -rArmBindDeg

        val headPivot = Triple(0f, 1.46f, 0f)
        val spinePivot = Triple(0f, 1.00f, 0f)
        val pelvisPivot = Triple(0f, 0.89f, 0f)

        var maxHeadZ = -1f
        var maxHeadY = 1.72f
        var frontZSum = 0f; var frontZCnt = 0
        for (i in 0 until raw.vertexCount) {
            val b = i * 8
            val vx = vPlusZ[b]; val vy = vPlusZ[b + 1]; val vz = vPlusZ[b + 2]
            if (vy >= 1.50f) {
                if (vy > maxHeadY) maxHeadY = vy
                if (vz > maxHeadZ) maxHeadZ = vz
                if (vy in 1.60f..1.68f && abs(vx) < 0.065f && vz > 0.04f) {
                    frontZSum += vz; frontZCnt++
                }
            }
        }
        val measuredFaceFrontZ = if (frontZCnt > 0) (frontZSum / frontZCnt).coerceIn(0.080f, 0.132f) else maxHeadZ.coerceIn(0.088f, 0.130f)
        val measuredCrownY = maxHeadY.coerceIn(1.73f, 1.81f)
        val measuredEyeY = (measuredCrownY - 0.126f).coerceIn(1.615f, 1.675f)

        val buckets = HashMap<HumanPartId, ArrayList<Float>>(15)
        for (pid in HumanPartId.entries) buckets[pid] = ArrayList(512)

        for (t in 0 until triCount) {
            val b0 = (t * 3) * 8
            val b1 = (t * 3 + 1) * 8
            val b2 = (t * 3 + 2) * 8
            val cx = (vPlusZ[b0] + vPlusZ[b1] + vPlusZ[b2]) / 3f
            val cy = (vPlusZ[b0 + 1] + vPlusZ[b1 + 1] + vPlusZ[b2 + 1]) / 3f

            val pid = when {
                cy >= 1.485f || (cy >= 1.455f && abs(cx) < 0.135f) -> HumanPartId.HEAD_NECK
                cy >= 0.72f && abs(cx) > armThreshX(cy) -> {
                    if (cx >= 0f) {
                        val reachT = hypot(cx - lShX, cy - lShY) / lReach
                        when {
                            reachT < lElbowT -> HumanPartId.LEFT_UPPER_ARM
                            reachT < lWristT -> HumanPartId.LEFT_FOREARM
                            else -> HumanPartId.LEFT_HAND
                        }
                    } else {
                        val reachT = hypot(cx - rShX, cy - rShY) / rReach
                        when {
                            reachT < rElbowT -> HumanPartId.RIGHT_UPPER_ARM
                            reachT < rWristT -> HumanPartId.RIGHT_FOREARM
                            else -> HumanPartId.RIGHT_HAND
                        }
                    }
                }
                cy >= 1.005f -> HumanPartId.UPPER_TORSO
                cy >= 0.86f -> HumanPartId.PELVIS
                cy >= 0.49f -> if (cx >= 0f) HumanPartId.LEFT_THIGH else HumanPartId.RIGHT_THIGH
                cy >= 0.115f -> if (cx >= 0f) HumanPartId.LEFT_CALF else HumanPartId.RIGHT_CALF
                else -> if (cx >= 0f) HumanPartId.LEFT_BOOT else HumanPartId.RIGHT_BOOT
            }

            val (px, py, pz, rotZDeg) = when (pid) {
                HumanPartId.HEAD_NECK -> Quad(headPivot.first, headPivot.second, headPivot.third, 0f)
                HumanPartId.UPPER_TORSO -> Quad(spinePivot.first, spinePivot.second, spinePivot.third, 0f)
                HumanPartId.PELVIS -> Quad(pelvisPivot.first, pelvisPivot.second, pelvisPivot.third, 0f)
                HumanPartId.LEFT_UPPER_ARM -> Quad(lShX, lShY, lShZ, lArmCancelZ)
                HumanPartId.LEFT_FOREARM -> Quad(lElX, lElY, lElZ, lArmCancelZ)
                HumanPartId.LEFT_HAND -> Quad(lWrX, lWrY, lWrZ, lArmCancelZ)
                HumanPartId.RIGHT_UPPER_ARM -> Quad(rShX, rShY, rShZ, rArmCancelZ)
                HumanPartId.RIGHT_FOREARM -> Quad(rElX, rElY, rElZ, rArmCancelZ)
                HumanPartId.RIGHT_HAND -> Quad(rWrX, rWrY, rWrZ, rArmCancelZ)
                HumanPartId.LEFT_THIGH -> Quad(lHipX, lHipY, 0f, lThighBindZ)
                HumanPartId.LEFT_CALF -> Quad(lKneeX, lKneeY, 0f, lCalfBindZ)
                HumanPartId.LEFT_BOOT -> Quad(lAnkX, lAnkY, 0f, 0f)
                HumanPartId.RIGHT_THIGH -> Quad(rHipX, rHipY, 0f, rThighBindZ)
                HumanPartId.RIGHT_CALF -> Quad(rKneeX, rKneeY, 0f, rCalfBindZ)
                HumanPartId.RIGHT_BOOT -> Quad(rAnkX, rAnkY, 0f, 0f)
            }

            val rad = Math.toRadians(rotZDeg.toDouble())
            val cosZ = cos(rad).toFloat()
            val sinZ = sin(rad).toFloat()
            val dest = buckets[pid]!!
            for (k in 0..2) {
                val b = (t * 3 + k) * 8
                val lx = vPlusZ[b] - px
                val ly = vPlusZ[b + 1] - py
                val lz = vPlusZ[b + 2] - pz
                val nx = vPlusZ[b + 3]
                val ny = vPlusZ[b + 4]
                val nz = vPlusZ[b + 5]
                if (abs(rotZDeg) > 0.01f) {
                    dest.add(lx * cosZ - ly * sinZ)
                    dest.add(lx * sinZ + ly * cosZ)
                    dest.add(lz)
                    dest.add(nx * cosZ - ny * sinZ)
                    dest.add(nx * sinZ + ny * cosZ)
                    dest.add(nz)
                } else {
                    dest.add(lx); dest.add(ly); dest.add(lz)
                    dest.add(nx); dest.add(ny); dest.add(nz)
                }
                dest.add(vPlusZ[b + 6])
                dest.add(vPlusZ[b + 7])
            }
        }

        val partMap = HashMap<HumanPartId, RawHumanPart>(15)
        for ((pid, floats) in buckets) {
            val arr = FloatArray(floats.size)
            for (i in floats.indices) arr[i] = floats[i]
            val (px, py, pz, _) = when (pid) {
                HumanPartId.HEAD_NECK -> Quad(headPivot.first, headPivot.second, headPivot.third, 0f)
                HumanPartId.UPPER_TORSO -> Quad(spinePivot.first, spinePivot.second, spinePivot.third, 0f)
                HumanPartId.PELVIS -> Quad(pelvisPivot.first, pelvisPivot.second, pelvisPivot.third, 0f)
                HumanPartId.LEFT_UPPER_ARM -> Quad(lShX, lShY, lShZ, 0f)
                HumanPartId.LEFT_FOREARM -> Quad(lElX, lElY, lElZ, 0f)
                HumanPartId.LEFT_HAND -> Quad(lWrX, lWrY, lWrZ, 0f)
                HumanPartId.RIGHT_UPPER_ARM -> Quad(rShX, rShY, rShZ, 0f)
                HumanPartId.RIGHT_FOREARM -> Quad(rElX, rElY, rElZ, 0f)
                HumanPartId.RIGHT_HAND -> Quad(rWrX, rWrY, rWrZ, 0f)
                HumanPartId.LEFT_THIGH -> Quad(lHipX, lHipY, 0f, 0f)
                HumanPartId.LEFT_CALF -> Quad(lKneeX, lKneeY, 0f, 0f)
                HumanPartId.LEFT_BOOT -> Quad(lAnkX, lAnkY, 0f, 0f)
                HumanPartId.RIGHT_THIGH -> Quad(rHipX, rHipY, 0f, 0f)
                HumanPartId.RIGHT_CALF -> Quad(rKneeX, rKneeY, 0f, 0f)
                HumanPartId.RIGHT_BOOT -> Quad(rAnkX, rAnkY, 0f, 0f)
            }
            partMap[pid] = RawHumanPart(pid, arr, arr.size / 8, px, py, pz)
        }

        return RawHumanRig(
            parts = partMap,
            leftShoulderPivot = Triple(lShX, lShY, lShZ),
            rightShoulderPivot = Triple(rShX, rShY, rShZ),
            leftUpperArmLen = lUpperLen,
            leftForearmLen = lForeLen,
            rightUpperArmLen = rUpperLen,
            rightForearmLen = rForeLen,
            leftHipPivot = Triple(lHipX, lHipY, 0f),
            rightHipPivot = Triple(rHipX, rHipY, 0f),
            leftThighLen = lThighLen,
            leftCalfLen = lCalfLen,
            rightThighLen = rThighLen,
            rightCalfLen = rCalfLen,
            headPivot = headPivot,
            spinePivot = spinePivot,
            pelvisPivot = pelvisPivot,
            leftArmBindAngleDeg = lArmBindDeg,
            rightArmBindAngleDeg = rArmBindDeg,
            headFaceFrontZ = measuredFaceFrontZ,
            headEyeLevelY = measuredEyeY,
            headCrownY = measuredCrownY
        )
    }

    private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)

    fun parseGlbToNormalizedRaw(glbBytes: ByteArray): RawGlbGeometry? {
        if (glbBytes.size < 20) return null
        val buf = ByteBuffer.wrap(glbBytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.getInt(0)
        val version = buf.getInt(4)
        val totalLen = buf.getInt(8)
        if (magic != GLB_MAGIC || version != 2 || totalLen > glbBytes.size) return null

        var jsonText: String? = null
        var binOffset = -1
        var binLength = 0
        var pos = 12
        while (pos + 8 <= totalLen) {
            val chunkLen = buf.getInt(pos)
            val chunkType = buf.getInt(pos + 4)
            val dataStart = pos + 8
            if (chunkLen < 0 || dataStart + chunkLen > totalLen) break
            when (chunkType) {
                CHUNK_JSON -> {
                    jsonText = String(glbBytes, dataStart, chunkLen, Charsets.UTF_8)
                }
                CHUNK_BIN -> {
                    binOffset = dataStart
                    binLength = chunkLen
                }
            }
            pos = dataStart + chunkLen
        }
        val jsonStr = jsonText ?: return null
        if (binOffset < 0 || binLength <= 0) return null

        val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return null
        val accessors = root.optJSONArray("accessors") ?: return null
        val bufferViews = root.optJSONArray("bufferViews") ?: return null
        val meshes = root.optJSONArray("meshes") ?: return null
        val nodes = root.optJSONArray("nodes")

        val worldMeshes = ArrayList<Pair<Int, FloatArray>>()
        if (nodes != null && nodes.length() > 0) {
            val scenes = root.optJSONArray("scenes")
            val defaultScene = root.optInt("scene", 0)
            val rootNodes = ArrayList<Int>()
            if (scenes != null && defaultScene in 0 until scenes.length()) {
                val scNodes = scenes.getJSONObject(defaultScene).optJSONArray("nodes")
                if (scNodes != null) {
                    for (i in 0 until scNodes.length()) rootNodes.add(scNodes.getInt(i))
                }
            }
            if (rootNodes.isEmpty()) {
                for (i in 0 until nodes.length()) rootNodes.add(i)
            }
            val idMat = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
            val visited = HashSet<Int>()
            for (rIdx in rootNodes) {
                if (rIdx !in visited) {
                    collectNodeMeshes(nodes, rIdx, idMat, visited, worldMeshes)
                }
            }
        }
        if (worldMeshes.isEmpty()) {
            val idMat = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
            for (m in 0 until meshes.length()) worldMeshes.add(m to idMat)
        }

        val outFloats = ArrayList<Float>(16384)
        for ((meshIdx, worldMat) in worldMeshes) {
            if (meshIdx !in 0 until meshes.length()) continue
            val meshObj = meshes.getJSONObject(meshIdx)
            val primitives = meshObj.optJSONArray("primitives") ?: continue
            val normMat = extractNormalMatrix3(worldMat)

            for (p in 0 until primitives.length()) {
                val prim = primitives.getJSONObject(p)
                val mode = prim.optInt("mode", 4)
                if (mode != 4) continue // TRIANGLES only
                val attrs = prim.optJSONObject("attributes") ?: continue
                if (!attrs.has("POSITION")) continue

                val posAcc = accessors.optJSONObject(attrs.getInt("POSITION")) ?: continue
                val positions = readVec3Accessor(posAcc, bufferViews, buf, binOffset, binLength) ?: continue
                val count = positions.size / 3

                val normals = if (attrs.has("NORMAL")) {
                    val normAcc = accessors.optJSONObject(attrs.getInt("NORMAL"))
                    if (normAcc != null) readVec3Accessor(normAcc, bufferViews, buf, binOffset, binLength) else null
                } else null

                val uvs = if (attrs.has("TEXCOORD_0")) {
                    val uvAcc = accessors.optJSONObject(attrs.getInt("TEXCOORD_0"))
                    if (uvAcc != null) readVec2Accessor(uvAcc, bufferViews, buf, binOffset, binLength) else null
                } else null

                val idxList: IntArray = if (prim.has("indices")) {
                    val idxAcc = accessors.optJSONObject(prim.getInt("indices")) ?: continue
                    readIndexAccessor(idxAcc, bufferViews, buf, binOffset, binLength) ?: continue
                } else {
                    IntArray(count) { it }
                }

                val triCount = idxList.size / 3
                for (t in 0 until triCount) {
                    val i0 = idxList[t * 3]
                    val i1 = idxList[t * 3 + 1]
                    val i2 = idxList[t * 3 + 2]
                    if (i0 < 0 || i0 >= count || i1 < 0 || i1 >= count || i2 < 0 || i2 >= count) continue

                    val p0 = transformPos(worldMat, positions, i0)
                    val p1 = transformPos(worldMat, positions, i1)
                    val p2 = transformPos(worldMat, positions, i2)

                    val faceNormal = computeFaceNormal(p0, p1, p2)
                    val triIdx = intArrayOf(i0, i1, i2)
                    val triPos = arrayOf(p0, p1, p2)
                    for (k in 0..2) {
                        val vi = triIdx[k]
                        val tp = triPos[k]
                        outFloats.add(tp[0])
                        outFloats.add(tp[1])
                        outFloats.add(tp[2])
                        if (normals != null && vi * 3 + 2 < normals.size) {
                            val tn = transformNormal(normMat, normals[vi * 3], normals[vi * 3 + 1], normals[vi * 3 + 2])
                            outFloats.add(tn[0])
                            outFloats.add(tn[1])
                            outFloats.add(tn[2])
                        } else {
                            outFloats.add(faceNormal[0])
                            outFloats.add(faceNormal[1])
                            outFloats.add(faceNormal[2])
                        }
                        if (uvs != null && vi * 2 + 1 < uvs.size) {
                            outFloats.add(uvs[vi * 2])
                            outFloats.add(uvs[vi * 2 + 1])
                        } else {
                            outFloats.add((tp[0] + 0.5f).coerceIn(0f, 1f))
                            outFloats.add((tp[1] * 0.55f).coerceIn(0f, 1f))
                        }
                    }
                }
            }
        }

        val vertexCount = outFloats.size / 8
        if (vertexCount < 3) return null
        val flat = FloatArray(outFloats.size)
        for (i in outFloats.indices) flat[i] = outFloats[i]
        NativeBridge.normalizeHumanVertices(flat, vertexCount)
        return RawGlbGeometry(flat, vertexCount)
    }

    private fun collectNodeMeshes(
        nodes: org.json.JSONArray,
        nodeIdx: Int,
        parentMat: FloatArray,
        visited: MutableSet<Int>,
        out: MutableList<Pair<Int, FloatArray>>
    ) {
        if (nodeIdx !in 0 until nodes.length() || !visited.add(nodeIdx)) return
        val node = nodes.getJSONObject(nodeIdx)
        val localMat = FloatArray(16)
        val matArr = node.optJSONArray("matrix")
        if (matArr != null && matArr.length() == 16) {
            for (i in 0 until 16) localMat[i] = matArr.getDouble(i).toFloat()
        } else {
            Matrix.setIdentityM(localMat, 0)
            val t = node.optJSONArray("translation")
            if (t != null && t.length() >= 3) {
                Matrix.translateM(localMat, 0, t.getDouble(0).toFloat(), t.getDouble(1).toFloat(), t.getDouble(2).toFloat())
            }
            val r = node.optJSONArray("rotation")
            if (r != null && r.length() >= 4) {
                val qMat = quatToMat4(
                    r.getDouble(0).toFloat(),
                    r.getDouble(1).toFloat(),
                    r.getDouble(2).toFloat(),
                    r.getDouble(3).toFloat()
                )
                val mul = FloatArray(16)
                Matrix.multiplyMM(mul, 0, localMat, 0, qMat, 0)
                System.arraycopy(mul, 0, localMat, 0, 16)
            }
            val s = node.optJSONArray("scale")
            if (s != null && s.length() >= 3) {
                Matrix.scaleM(localMat, 0, s.getDouble(0).toFloat(), s.getDouble(1).toFloat(), s.getDouble(2).toFloat())
            }
        }

        val worldMat = FloatArray(16)
        Matrix.multiplyMM(worldMat, 0, parentMat, 0, localMat, 0)

        if (node.has("mesh")) {
            out.add(node.getInt("mesh") to worldMat)
        }
        val children = node.optJSONArray("children")
        if (children != null) {
            for (c in 0 until children.length()) {
                collectNodeMeshes(nodes, children.getInt(c), worldMat, visited, out)
            }
        }
    }

    private fun quatToMat4(qx: Float, qy: Float, qz: Float, qw: Float): FloatArray {
        val xx = qx * qx; val yy = qy * qy; val zz = qz * qz
        val xy = qx * qy; val xz = qx * qz; val yz = qy * qz
        val wx = qw * qx; val wy = qw * qy; val wz = qw * qz
        return floatArrayOf(
            1f - 2f * (yy + zz), 2f * (xy + wz), 2f * (xz - wy), 0f,
            2f * (xy - wz), 1f - 2f * (xx + zz), 2f * (yz + wx), 0f,
            2f * (xz + wy), 2f * (yz - wx), 1f - 2f * (xx + yy), 0f,
            0f, 0f, 0f, 1f
        )
    }

    private fun extractNormalMatrix3(m: FloatArray): FloatArray {
        val inv = FloatArray(16)
        return if (Matrix.invertM(inv, 0, m, 0)) {
            floatArrayOf(
                inv[0], inv[4], inv[8],
                inv[1], inv[5], inv[9],
                inv[2], inv[6], inv[10]
            )
        } else {
            floatArrayOf(m[0], m[1], m[2], m[4], m[5], m[6], m[8], m[9], m[10])
        }
    }

    private fun transformPos(m: FloatArray, positions: FloatArray, vi: Int): FloatArray {
        val x = positions[vi * 3]
        val y = positions[vi * 3 + 1]
        val z = positions[vi * 3 + 2]
        return floatArrayOf(
            m[0] * x + m[4] * y + m[8] * z + m[12],
            m[1] * x + m[5] * y + m[9] * z + m[13],
            m[2] * x + m[6] * y + m[10] * z + m[14]
        )
    }

    private fun transformNormal(nm: FloatArray, nx: Float, ny: Float, nz: Float): FloatArray {
        val x = nm[0] * nx + nm[3] * ny + nm[6] * nz
        val y = nm[1] * nx + nm[4] * ny + nm[7] * nz
        val z = nm[2] * nx + nm[5] * ny + nm[8] * nz
        val l = sqrt(x * x + y * y + z * z)
        return if (l > 1e-6f) floatArrayOf(x / l, y / l, z / l) else floatArrayOf(0f, 1f, 0f)
    }

    private fun computeFaceNormal(p0: FloatArray, p1: FloatArray, p2: FloatArray): FloatArray {
        val ux = p1[0] - p0[0]; val uy = p1[1] - p0[1]; val uz = p1[2] - p0[2]
        val vx = p2[0] - p0[0]; val vy = p2[1] - p0[1]; val vz = p2[2] - p0[2]
        val nx = uy * vz - uz * vy
        val ny = uz * vx - ux * vz
        val nz = ux * vy - uy * vx
        val l = sqrt(nx * nx + ny * ny + nz * nz)
        return if (l > 1e-6f) floatArrayOf(nx / l, ny / l, nz / l) else floatArrayOf(0f, 1f, 0f)
    }

    private fun readVec3Accessor(
        acc: JSONObject,
        bufferViews: org.json.JSONArray,
        buf: ByteBuffer,
        binOffset: Int,
        binLength: Int
    ): FloatArray? {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx !in 0 until bufferViews.length()) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        if (count <= 0) return null
        val compType = acc.optInt("componentType", 5126)
        if (compType != 5126) return null
        val stride = bv.optInt("byteStride", 12).coerceAtLeast(12)
        val start = binOffset + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        if (start < binOffset || start + (count - 1) * stride + 12 > binOffset + binLength) return null
        val out = FloatArray(count * 3)
        for (i in 0 until count) {
            val o = start + i * stride
            out[i * 3] = buf.getFloat(o)
            out[i * 3 + 1] = buf.getFloat(o + 4)
            out[i * 3 + 2] = buf.getFloat(o + 8)
        }
        return out
    }

    private fun readVec2Accessor(
        acc: JSONObject,
        bufferViews: org.json.JSONArray,
        buf: ByteBuffer,
        binOffset: Int,
        binLength: Int
    ): FloatArray? {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx !in 0 until bufferViews.length()) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        if (count <= 0) return null
        val compType = acc.optInt("componentType", 5126)
        val elemBytes = when (compType) {
            5126 -> 8
            5123 -> 4
            5121 -> 2
            else -> return null
        }
        val stride = bv.optInt("byteStride", elemBytes).coerceAtLeast(elemBytes)
        val start = binOffset + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        if (start < binOffset || start + (count - 1) * stride + elemBytes > binOffset + binLength) return null
        val out = FloatArray(count * 2)
        for (i in 0 until count) {
            val o = start + i * stride
            when (compType) {
                5126 -> {
                    out[i * 2] = buf.getFloat(o)
                    out[i * 2 + 1] = buf.getFloat(o + 4)
                }
                5123 -> {
                    out[i * 2] = (buf.getShort(o).toInt() and 0xFFFF) / 65535f
                    out[i * 2 + 1] = (buf.getShort(o + 2).toInt() and 0xFFFF) / 65535f
                }
                5121 -> {
                    out[i * 2] = (buf.get(o).toInt() and 0xFF) / 255f
                    out[i * 2 + 1] = (buf.get(o + 1).toInt() and 0xFF) / 255f
                }
            }
        }
        return out
    }

    private fun readIndexAccessor(
        acc: JSONObject,
        bufferViews: org.json.JSONArray,
        buf: ByteBuffer,
        binOffset: Int,
        binLength: Int
    ): IntArray? {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx !in 0 until bufferViews.length()) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        if (count <= 0) return null
        val compType = acc.optInt("componentType", 5123)
        val elemBytes = when (compType) {
            5121 -> 1
            5123 -> 2
            5125 -> 4
            else -> return null
        }
        val stride = bv.optInt("byteStride", elemBytes).coerceAtLeast(elemBytes)
        val start = binOffset + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        if (start < binOffset || start + (count - 1) * stride + elemBytes > binOffset + binLength) return null
        val out = IntArray(count)
        for (i in 0 until count) {
            val o = start + i * stride
            out[i] = when (compType) {
                5121 -> buf.get(o).toInt() and 0xFF
                5123 -> buf.getShort(o).toInt() and 0xFFFF
                else -> buf.getInt(o)
            }
        }
        return out
    }

    private fun uploadInterleavedMesh(verticesFlat: FloatArray, vertexCount: Int): GlMesh {
        val vaoArr = IntArray(1)
        val vboArr = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(1, vboArr, 0)
        val vao = vaoArr[0]
        val vbo = vboArr[0]

        val fb = ByteBuffer.allocateDirect(verticesFlat.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(verticesFlat)
        fb.position(0)

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verticesFlat.size * 4, fb, GLES30.GL_STATIC_DRAW)

        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)

        GLES30.glBindVertexArray(0)
        return GlMesh(vao, vbo, vertexCount)
    }
}
