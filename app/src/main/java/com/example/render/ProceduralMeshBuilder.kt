package com.example.render

import android.opengl.GLES30
import com.example.core.OperatorAppearance
import com.example.core.VoiceProfile
import com.example.data.GearDB
import com.example.data.OperatorProfile
import com.example.data.WeaponClass
import com.example.data.missions.ActorSpawnDef
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GlMesh(
    val vao: Int,
    val vbo: Int,
    val vertexCount: Int
) {
    fun draw() {
        if (vertexCount <= 0) return
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        GLES30.glDeleteBuffers(1, intArrayOf(vbo), 0)
    }
}

class InstancedGlMesh(
    val vao: Int,
    val vbo: Int,
    val ebo: Int,
    val instanceVbo: Int,
    val indexCount: Int,
    val maxInstances: Int
) {
    fun drawInstanced(instanceCount: Int, data: FloatArray, buffer: FloatBuffer) {
        if (instanceCount <= 0 || indexCount <= 0) return
        val count = instanceCount.coerceAtMost(maxInstances)
        val floatCount = count * 20
        buffer.clear()
        buffer.put(data, 0, floatCount)
        buffer.flip()

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, floatCount * 4, buffer)
        GLES30.glDrawElementsInstanced(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0, count)
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        GLES30.glDeleteBuffers(3, intArrayOf(vbo, ebo, instanceVbo), 0)
    }
}

data class WeaponViewParts(
    val receiverGunmetal: GlMesh,
    val steelBarrelAndBolt: GlMesh,
    val polymerFurniture: GlMesh,
    val opticHousing: GlMesh,
    val railAccessories: GlMesh
) {
    fun release() {
        receiverGunmetal.release()
        steelBarrelAndBolt.release()
        polymerFurniture.release()
        opticHousing.release()
        railAccessories.release()
    }
}

data class VehicleMeshParts(
    val bodyShell: GlMesh,
    val liveryTrim: GlMesh,
    val glassWindshield: GlMesh,
    val tiresRubber: GlMesh,
    val alloyRimsAndSteel: GlMesh,
    val lightbarFrame: GlMesh
) {
    fun release() {
        bodyShell.release()
        liveryTrim.release()
        glassWindshield.release()
        tiresRubber.release()
        alloyRimsAndSteel.release()
        lightbarFrame.release()
    }
}

enum class HeadwearMode {
    OPEN_FACE,
    HELMET_ONLY,
    HELMET_BALACLAVA,
    HELMET_GAITER,
    HELMET_FULL_VISOR,
    TACTICAL_CAP,
    BALACLAVA_ONLY,
    LOWER_GAITER_ONLY
}

enum class GoggleMode {
    NONE,
    OVER_EYES_CLEAR,
    OVER_EYES_TINTED,
    ON_HELMET_FOREHEAD
}

data class CharacterVisualProfile(
    val skinHex: Int,
    val eyeHex: Int,
    val hairHex: Int,
    val hairStyleMeshIdx: Int,     // -1 = shaved/none, 0..4 = ProceduralMeshLibrary hair style
    val facialHairMeshIdx: Int,    // -1 = clean shaven, 0..3 = ProceduralMeshLibrary facial hair
    val headwearMode: HeadwearMode,
    val goggleMode: GoggleMode,
    val goggleTintHex: Int = 0xFF9AC5DC.toInt(),
    val headgearHex: Int = 0xFF21262D.toInt(),
    val helmetHex: Int = 0xFF242B35.toInt(),
    val torsoHex: Int = 0xFF333B44.toInt(),
    val pantsHex: Int = 0xFF262D36.toInt(),
    val vestHex: Int = 0xFF2A313C.toInt(),
    val build: String = "standard",
    val heightCm: Int = 180
)

class MeshBuilder {
    // Interleaved: pos(3), normal(3), uv(2) = 8 floats per vertex
    private val data = ArrayList<Float>(1024)
    private val indices = ArrayList<Int>(1536)

    val isEmpty: Boolean get() = data.isEmpty()

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, uvScale: Float = 1f) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, sx * uvScale, sy * uvScale)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, sx * uvScale, sy * uvScale)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, sz * uvScale, sy * uvScale)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, sz * uvScale, sy * uvScale)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, sx * uvScale, sz * uvScale)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, sx * uvScale, sz * uvScale)
    }

    fun addChamferedBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        chamfer: Float = 0.02f
    ) {
        addChamferedBeamZ(cx, cy, cz - sz * 0.5f, cz + sz * 0.5f, sx * 0.5f, sy * 0.5f, chamfer)
    }

    fun addAngledBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        pitchDeg: Float,
        uvScale: Float = 1f
    ) {
        val rad = Math.toRadians(pitchDeg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f

        fun tx(lx: Float, ly: Float, lz: Float): Triple<Float, Float, Float> {
            val ry = ly * c - lz * s
            val rz = ly * s + lz * c
            return Triple(cx + lx, cy + ry, cz + rz)
        }
        fun tn(nx: Float, ny: Float, nz: Float): Triple<Float, Float, Float> {
            val ry = ny * c - nz * s
            val rz = ny * s + nz * c
            return Triple(nx, ry, rz)
        }
        fun q(
            p0: Triple<Float, Float, Float>, p1: Triple<Float, Float, Float>,
            p2: Triple<Float, Float, Float>, p3: Triple<Float, Float, Float>,
            n: Triple<Float, Float, Float>, u: Float, v: Float
        ) {
            addQuad(
                p0.first, p0.second, p0.third, p1.first, p1.second, p1.third,
                p2.first, p2.second, p2.third, p3.first, p3.second, p3.third,
                n.first, n.second, n.third, u, v
            )
        }
        val v001 = tx(-hx, -hy, hz); val v101 = tx(hx, -hy, hz); val v111 = tx(hx, hy, hz); val v011 = tx(-hx, hy, hz)
        val v000 = tx(-hx, -hy, -hz); val v100 = tx(hx, -hy, -hz); val v110 = tx(hx, hy, -hz); val v010 = tx(-hx, hy, -hz)

        q(v001, v101, v111, v011, tn(0f, 0f, 1f), sx * uvScale, sy * uvScale)
        q(v100, v000, v010, v110, tn(0f, 0f, -1f), sx * uvScale, sy * uvScale)
        q(v101, v100, v110, v111, tn(1f, 0f, 0f), sz * uvScale, sy * uvScale)
        q(v000, v001, v011, v010, tn(-1f, 0f, 0f), sz * uvScale, sy * uvScale)
        q(v011, v111, v110, v010, tn(0f, 1f, 0f), sx * uvScale, sz * uvScale)
        q(v000, v100, v101, v001, tn(0f, -1f, 0f), sx * uvScale, sz * uvScale)
    }

    fun addChamferedBeamZ(cx: Float, cy: Float, zStart: Float, zEnd: Float, halfW: Float, halfH: Float, chamfer: Float) {
        val z0 = minOf(zStart, zEnd)
        val z1 = maxOf(zStart, zEnd)
        val len = (z1 - z0).coerceAtLeast(0.002f)
        val ch = chamfer.coerceIn(0.0008f, minOf(halfW, halfH) * 0.45f)
        val pts = arrayOf(
            (cx - halfW + ch) to (cy - halfH),
            (cx + halfW - ch) to (cy - halfH),
            (cx + halfW) to (cy - halfH + ch),
            (cx + halfW) to (cy + halfH - ch),
            (cx + halfW - ch) to (cy + halfH),
            (cx - halfW + ch) to (cy + halfH),
            (cx - halfW) to (cy + halfH - ch),
            (cx - halfW) to (cy - halfH + ch)
        )
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            val ex = b.first - a.first
            val ey = b.second - a.second
            val nLen = sqrt(ex * ex + ey * ey).coerceAtLeast(1e-5f)
            val nx = ey / nLen
            val ny = -ex / nLen
            addQuad(a.first, a.second, z0, b.first, b.second, z0, b.first, b.second, z1, a.first, a.second, z1, nx, ny, 0f, len * 2f, 0.25f)
            addTri(cx, cy, z1, a.first, a.second, z1, b.first, b.second, z1, 0f, 0f, 1f)
            addTri(cx, cy, z0, b.first, b.second, z0, a.first, a.second, z0, 0f, 0f, -1f)
        }
    }

    fun addCylinderZ(cx: Float, cy: Float, zStart: Float, zEnd: Float, radius: Float, segments: Int = 12) {
        val z0 = minOf(zStart, zEnd)
        val z1 = maxOf(zStart, zEnd)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2.0 * Math.PI)
            val a1 = ((i + 1).toFloat() / segments) * (2.0 * Math.PI)
            val x0 = cx + cos(a0).toFloat() * radius
            val y0 = cy + sin(a0).toFloat() * radius
            val x1 = cx + cos(a1).toFloat() * radius
            val y1 = cy + sin(a1).toFloat() * radius
            val nx = cos((a0 + a1) * 0.5).toFloat()
            val ny = sin((a0 + a1) * 0.5).toFloat()
            addQuad(x0, y0, z0, x1, y1, z0, x1, y1, z1, x0, y0, z1, nx, ny, 0f, 1f, 1f)
            addTri(cx, cy, z1, x0, y0, z1, x1, y1, z1, 0f, 0f, 1f)
            addTri(cx, cy, z0, x1, y1, z0, x0, y0, z0, 0f, 0f, -1f)
        }
    }

    fun addConeShellZ(zNear: Float, zFar: Float, rNear: Float, rFar: Float, segments: Int = 12) {
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2.0 * Math.PI)
            val a1 = ((i + 1).toFloat() / segments) * (2.0 * Math.PI)
            val cx0 = cos(a0).toFloat(); val cy0 = sin(a0).toFloat()
            val cx1 = cos(a1).toFloat(); val cy1 = sin(a1).toFloat()
            val nx = cos((a0 + a1) * 0.5).toFloat()
            val ny = sin((a0 + a1) * 0.5).toFloat()
            addQuad(
                cx0 * rNear, cy0 * rNear, zNear,
                cx1 * rNear, cy1 * rNear, zNear,
                cx1 * rFar, cy1 * rFar, zFar,
                cx0 * rFar, cy0 * rFar, zFar,
                nx, ny, 0.2f,
                1f, 1f
            )
        }
    }

    fun addCylinderX(xStart: Float, xEnd: Float, cy: Float, cz: Float, radius: Float, segments: Int = 12) {
        val x0 = minOf(xStart, xEnd)
        val x1 = maxOf(xStart, xEnd)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2.0 * Math.PI)
            val a1 = ((i + 1).toFloat() / segments) * (2.0 * Math.PI)
            val y0 = cy + cos(a0).toFloat() * radius
            val z0 = cz + sin(a0).toFloat() * radius
            val y1 = cy + cos(a1).toFloat() * radius
            val z1 = cz + sin(a1).toFloat() * radius
            val ny = cos((a0 + a1) * 0.5).toFloat()
            val nz = sin((a0 + a1) * 0.5).toFloat()
            addQuad(x0, y0, z0, x0, y1, z1, x1, y1, z1, x1, y0, z0, 0f, ny, nz, 1f, 1f)
            addTri(x1, cy, cz, x1, y0, z0, x1, y1, z1, 1f, 0f, 0f)
            addTri(x0, cy, cz, x0, y1, z1, x0, y0, z0, -1f, 0f, 0f)
        }
    }

    fun addCylinder(cx: Float, yBottom: Float, cz: Float, radius: Float, height: Float, segments: Int = 12) {
        addTaperedCylinder(cx, yBottom, cz, radius, radius, height, segments)
    }

    fun addTaperedCylinder(
        cx: Float, yBottom: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int = 12
    ) {
        val yTop = yBottom + height
        val dr = radiusTop - radiusBottom
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2.0 * Math.PI)
            val a1 = ((i + 1).toFloat() / segments) * (2.0 * Math.PI)
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()

            val bx0 = cx + c0 * radiusBottom; val bz0 = cz + s0 * radiusBottom
            val bx1 = cx + c1 * radiusBottom; val bz1 = cz + s1 * radiusBottom
            val tx0 = cx + c0 * radiusTop; val tz0 = cz + s0 * radiusTop
            val tx1 = cx + c1 * radiusTop; val tz1 = cz + s1 * radiusTop

            val mid = (a0 + a1) * 0.5
            val rawNx = cos(mid).toFloat() * height
            val rawNy = -dr
            val rawNz = sin(mid).toFloat() * height
            val nLen = sqrt(rawNx * rawNx + rawNy * rawNy + rawNz * rawNz).coerceAtLeast(1e-5f)

            addQuad(
                bx1, yBottom, bz1, bx0, yBottom, bz0,
                tx0, yTop, tz0, tx1, yTop, tz1,
                rawNx / nLen, rawNy / nLen, rawNz / nLen, 1f, 1f
            )
            addTri(cx, yTop, cz, tx1, yTop, tz1, tx0, yTop, tz0, 0f, 1f, 0f)
            addTri(cx, yBottom, cz, bx0, yBottom, bz0, bx1, yBottom, bz1, 0f, -1f, 0f)
        }
    }

    fun addDisc(cx: Float, y: Float, cz: Float, radius: Float, segments: Int = 12) {
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2.0 * Math.PI)
            val a1 = ((i + 1).toFloat() / segments) * (2.0 * Math.PI)
            val x0 = cx + cos(a0).toFloat() * radius
            val z0 = cz + sin(a0).toFloat() * radius
            val x1 = cx + cos(a1).toFloat() * radius
            val z1 = cz + sin(a1).toFloat() * radius
            addTri(cx, y, cz, x1, y, z1, x0, y, z0, 0f, 1f, 0f)
        }
    }

    fun addSphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, rings: Int = 6, sectors: Int = 10) {
        for (r in 0 until rings) {
            val t0 = Math.PI * r / rings - Math.PI * 0.5
            val t1 = Math.PI * (r + 1) / rings - Math.PI * 0.5
            for (s in 0 until sectors) {
                val p0 = 2.0 * Math.PI * s / sectors
                val p1 = 2.0 * Math.PI * (s + 1) / sectors

                val x00 = cx + (cos(t0) * cos(p0)).toFloat() * rx
                val y00 = cy + sin(t0).toFloat() * ry
                val z00 = cz + (cos(t0) * sin(p0)).toFloat() * rz

                val x10 = cx + (cos(t0) * cos(p1)).toFloat() * rx
                val y10 = y00
                val z10 = cz + (cos(t0) * sin(p1)).toFloat() * rz

                val x11 = cx + (cos(t1) * cos(p1)).toFloat() * rx
                val y11 = cy + sin(t1).toFloat() * ry
                val z11 = cz + (cos(t1) * sin(p1)).toFloat() * rz

                val x01 = cx + (cos(t1) * cos(p0)).toFloat() * rx
                val y01 = y11
                val z01 = cz + (cos(t1) * sin(p0)).toFloat() * rz

                val nx = (cos((t0 + t1) * 0.5) * cos((p0 + p1) * 0.5)).toFloat()
                val ny = sin((t0 + t1) * 0.5).toFloat()
                val nz = (cos((t0 + t1) * 0.5) * sin((p0 + p1) * 0.5)).toFloat()

                if (r == 0) {
                    addTri(x00, y00, z00, x01, y01, z01, x11, y11, z11, nx, ny, nz)
                } else if (r == rings - 1) {
                    addTri(x00, y00, z00, x11, y11, z11, x10, y10, z10, nx, ny, nz)
                } else {
                    addQuad(x00, y00, z00, x01, y01, z01, x11, y11, z11, x10, y10, z10, nx, ny, nz, 1f, 1f)
                }
            }
        }
    }

    private fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        uMax: Float, vMax: Float
    ) {
        val baseIdx = data.size / 8
        addVert(x0, y0, z0, nx, ny, nz, 0f, 0f)
        addVert(x1, y1, z1, nx, ny, nz, uMax, 0f)
        addVert(x2, y2, z2, nx, ny, nz, uMax, vMax)
        addVert(x3, y3, z3, nx, ny, nz, 0f, vMax)
        indices.add(baseIdx); indices.add(baseIdx + 1); indices.add(baseIdx + 2)
        indices.add(baseIdx); indices.add(baseIdx + 2); indices.add(baseIdx + 3)
    }

    private fun addTri(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        val baseIdx = data.size / 8
        addVert(x0, y0, z0, nx, ny, nz, 0f, 0f)
        addVert(x1, y1, z1, nx, ny, nz, 1f, 0f)
        addVert(x2, y2, z2, nx, ny, nz, 0.5f, 1f)
        indices.add(baseIdx); indices.add(baseIdx + 1); indices.add(baseIdx + 2)
    }

    private fun addVert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
        data.add(x); data.add(y); data.add(z)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(u); data.add(v)
    }

    internal fun buildRawMeshData(): Pair<FloatArray, IntArray> = data.toFloatArray() to indices.toIntArray()

    fun buildGlMesh(): GlMesh {
        val arr = FloatArray(indices.size * 8)
        for (i in indices.indices) {
            val vBase = indices[i] * 8
            val outBase = i * 8
            for (k in 0 until 8) arr[outBase + k] = data[vBase + k]
        }
        val buf: FloatBuffer = ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(arr)
        buf.position(0)

        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)

        GLES30.glBindVertexArray(vaos[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, arr.size * 4, buf, GLES30.GL_STATIC_DRAW)

        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)

        GLES30.glBindVertexArray(0)
        return GlMesh(vaos[0], vbos[0], indices.size)
    }

    fun buildInstancedMesh(maxInstances: Int = 64): InstancedGlMesh {
        val vArr = data.toFloatArray()
        val iArr = indices.toIntArray()

        val vBuf: FloatBuffer = ByteBuffer.allocateDirect(vArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vBuf.put(vArr).position(0)
        val iBuf: IntBuffer = ByteBuffer.allocateDirect(iArr.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer()
        iBuf.put(iArr).position(0)

        val vaos = IntArray(1)
        val bufs = IntArray(3)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(3, bufs, 0)

        GLES30.glBindVertexArray(vaos[0])

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vArr.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, bufs[1])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, iArr.size * 4, iBuf, GLES30.GL_STATIC_DRAW)

        val vStride = 8 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, vStride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, vStride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, vStride, 6 * 4)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[2])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, maxInstances * 20 * 4, null, GLES30.GL_DYNAMIC_DRAW)
        val instStride = 20 * 4
        for (col in 0 until 4) {
            val loc = 3 + col
            GLES30.glEnableVertexAttribArray(loc)
            GLES30.glVertexAttribPointer(loc, 4, GLES30.GL_FLOAT, false, instStride, col * 16)
            GLES30.glVertexAttribDivisor(loc, 1)
        }
        GLES30.glEnableVertexAttribArray(7)
        GLES30.glVertexAttribPointer(7, 4, GLES30.GL_FLOAT, false, instStride, 64)
        GLES30.glVertexAttribDivisor(7, 1)

        GLES30.glBindVertexArray(0)
        return InstancedGlMesh(vaos[0], bufs[0], bufs[1], bufs[2], iArr.size, maxInstances)
    }
}

object ProceduralMeshLibrary {
    fun buildUnitCube(): GlMesh = MeshBuilder().apply { addBox(0f, 0f, 0f, 1f, 1f, 1f) }.buildGlMesh()

    fun buildFloorDiscMesh(): GlMesh = MeshBuilder().apply { addDisc(0f, 0.008f, 0f, 0.5f, 16) }.buildGlMesh()

    fun buildContactShadowMesh(maxInstances: Int = 96): InstancedGlMesh =
        MeshBuilder().apply { addDisc(0f, 0.014f, 0f, 0.44f, 16) }.buildInstancedMesh(maxInstances)

    fun buildShellCasingMesh(maxInstances: Int = 32): InstancedGlMesh =
        MeshBuilder().apply { addCylinder(0f, 0f, 0f, 0.008f, 0.032f, 8) }.buildInstancedMesh(maxInstances)

    fun buildFullscreenQuad(): GlMesh {
        val quadData = floatArrayOf(
            -1f, -1f, 0f, 0f,
            1f, -1f, 1f, 0f,
            1f, 1f, 1f, 1f,
            -1f, -1f, 0f, 0f,
            1f, 1f, 1f, 1f,
            -1f, 1f, 0f, 1f
        )
        val buf = ByteBuffer.allocateDirect(quadData.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(quadData).position(0)
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        GLES30.glBindVertexArray(vaos[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, quadData.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 4 * 4, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 4 * 4, 2 * 4)
        GLES30.glBindVertexArray(0)
        return GlMesh(vaos[0], vbos[0], 6)
    }

    internal fun populatePropGeometry(b: MeshBuilder, propType: String) {
        when (propType) {
            "reception_desk" -> {
                b.addChamferedBox(0f, 0.43f, 0f, 2.20f, 0.78f, 0.78f, 0.03f)
                b.addChamferedBox(0f, 0.84f, 0f, 2.32f, 0.07f, 0.88f, 0.018f)
                b.addChamferedBox(0f, 1.03f, 0.28f, 2.26f, 0.30f, 0.20f, 0.02f)
                b.addBox(0f, 0.04f, 0.04f, 2.08f, 0.08f, 0.68f)
                // Slatted acoustic front accents
                for (sx in -4..4) {
                    b.addBox(sx * 0.22f, 0.44f, 0.40f, 0.045f, 0.66f, 0.025f)
                }
            }
            "briefing_table" -> {
                b.addChamferedBox(0f, 0.76f, 0f, 2.32f, 0.09f, 1.40f, 0.028f)
                b.addChamferedBox(0f, 0.69f, 0f, 2.12f, 0.05f, 1.20f, 0.015f)
                b.addCylinder(-0.74f, 0f, -0.35f, 0.08f, 0.70f, 10)
                b.addCylinder(0.74f, 0f, -0.35f, 0.08f, 0.70f, 10)
                b.addCylinder(-0.74f, 0f, 0.35f, 0.08f, 0.70f, 10)
                b.addCylinder(0.74f, 0f, 0.35f, 0.08f, 0.70f, 10)
                b.addChamferedBox(0f, 0.14f, 0f, 1.56f, 0.06f, 0.16f, 0.015f)
            }
            "monitors_dual" -> {
                b.addChamferedBox(-0.34f, 1.12f, 0.05f, 0.62f, 0.38f, 0.036f, 0.008f)
                b.addChamferedBox(0.34f, 1.12f, 0.05f, 0.62f, 0.38f, 0.036f, 0.008f)
                b.addCylinder(0f, 0.85f, -0.02f, 0.035f, 0.34f, 8)
                b.addChamferedBox(0f, 0.98f, 0.01f, 0.68f, 0.035f, 0.035f, 0.008f)
                b.addChamferedBox(0f, 0.84f, -0.02f, 0.42f, 0.03f, 0.22f, 0.008f)
            }
            "coffee_table" -> {
                b.addChamferedBox(0f, 0.45f, 0f, 1.18f, 0.06f, 0.66f, 0.02f)
                b.addChamferedBox(0f, 0.18f, 0f, 1.04f, 0.04f, 0.54f, 0.012f)
                for (lx in floatArrayOf(-0.48f, 0.48f)) {
                    for (lz in floatArrayOf(-0.24f, 0.24f)) {
                        b.addTaperedCylinder(lx, 0f, lz, 0.022f, 0.035f, 0.43f, 8)
                    }
                }
            }
            "potted_plant" -> {
                b.addTaperedCylinder(0f, 0f, 0f, 0.18f, 0.26f, 0.44f, 12)
                b.addCylinder(0f, 0.42f, 0f, 0.27f, 0.04f, 12)
                b.addTaperedCylinder(0f, 0.44f, 0f, 0.052f, 0.030f, 0.54f, 8)
                b.addSphere(0f, 1.06f, 0f, 0.35f, 0.34f, 0.35f, 6, 10)
                b.addSphere(-0.18f, 0.90f, 0.14f, 0.22f, 0.22f, 0.22f, 5, 8)
                b.addSphere(0.19f, 0.94f, -0.11f, 0.23f, 0.23f, 0.23f, 5, 8)
            }
            "flagpole" -> {
                b.addTaperedCylinder(0f, 0f, 0f, 0.24f, 0.16f, 0.10f, 12)
                b.addCylinder(0f, 0.10f, 0f, 0.028f, 2.34f, 10)
                b.addSphere(0f, 2.47f, 0f, 0.055f, 0.065f, 0.055f, 5, 8)
                b.addAngledBox(0.28f, 1.92f, 0f, 0.54f, 0.72f, 0.035f, 3f, uvScale = 1f)
            }
            "unit_banner" -> {
                b.addCylinderX(-0.59f, 0.59f, 2.52f, 0f, 0.025f, 8)
                b.addChamferedBox(0f, 1.78f, 0f, 1.04f, 1.44f, 0.028f, 0.008f)
            }
            "wall_clock" -> {
                b.addCylinderZ(0f, 2.25f, -0.025f, 0.035f, 0.23f, 18)
                b.addCylinderZ(0f, 2.25f, 0.035f, 0.055f, 0.21f, 18)
            }
            "framed_map" -> {
                b.addChamferedBox(0f, 1.72f, 0f, 1.50f, 0.98f, 0.045f, 0.015f)
            }
            "sofa" -> {
                b.addChamferedBox(0f, 0.22f, 0f, 1.88f, 0.26f, 0.84f, 0.04f)
                b.addChamferedBox(-0.43f, 0.42f, 0.04f, 0.82f, 0.14f, 0.72f, 0.035f)
                b.addChamferedBox(0.43f, 0.42f, 0.04f, 0.82f, 0.14f, 0.72f, 0.035f)
                b.addAngledBox(0f, 0.66f, -0.31f, 1.84f, 0.56f, 0.20f, -8f)
                b.addChamferedBox(-0.85f, 0.46f, 0f, 0.18f, 0.46f, 0.84f, 0.04f)
                b.addChamferedBox(0.85f, 0.46f, 0f, 0.18f, 0.46f, 0.84f, 0.04f)
                for (lx in floatArrayOf(-0.82f, 0.82f)) {
                    for (lz in floatArrayOf(-0.32f, 0.32f)) {
                        b.addTaperedCylinder(lx, 0f, lz, 0.025f, 0.035f, 0.10f, 8)
                    }
                }
            }
            "armchair", "office_chair", "chairs" -> {
                b.addChamferedBox(0f, 0.45f, 0f, 0.54f, 0.09f, 0.54f, 0.025f)
                b.addAngledBox(0f, 0.79f, -0.24f, 0.50f, 0.58f, 0.08f, -6f)
                b.addChamferedBox(-0.27f, 0.59f, 0f, 0.055f, 0.18f, 0.36f, 0.015f)
                b.addChamferedBox(0.27f, 0.59f, 0f, 0.055f, 0.18f, 0.36f, 0.015f)
                b.addCylinder(0f, 0.05f, 0f, 0.040f, 0.40f, 10)
                b.addCylinder(0f, 0.02f, 0f, 0.26f, 0.04f, 10)
            }
            "desk", "tables", "bar_counter", "kitchen_counter", "dj_booth" -> {
                b.addChamferedBox(0f, 0.74f, 0f, 1.66f, 0.08f, 0.88f, 0.02f)
                b.addChamferedBox(-0.74f, 0.36f, 0f, 0.10f, 0.72f, 0.76f, 0.018f)
                b.addChamferedBox(0.74f, 0.36f, 0f, 0.10f, 0.72f, 0.76f, 0.018f)
                b.addBox(0f, 0.48f, -0.34f, 1.44f, 0.44f, 0.05f)
            }
            "bed" -> {
                b.addChamferedBox(0f, 0.26f, 0f, 1.38f, 0.34f, 1.98f, 0.05f)
                b.addChamferedBox(0f, 0.68f, -0.92f, 1.40f, 0.70f, 0.10f, 0.02f)
                b.addChamferedBox(-0.32f, 0.49f, -0.68f, 0.52f, 0.12f, 0.36f, 0.04f)
                b.addChamferedBox(0.32f, 0.49f, -0.68f, 0.52f, 0.12f, 0.36f, 0.04f)
            }
            "racks", "shelves", "lockers", "wardrobes", "filing_cabinet" -> {
                b.addChamferedBox(-0.78f, 1.02f, 0f, 0.08f, 2.04f, 0.72f, 0.015f)
                b.addChamferedBox(0.78f, 1.02f, 0f, 0.08f, 2.04f, 0.72f, 0.015f)
                b.addBox(0f, 1.02f, -0.33f, 1.56f, 2.04f, 0.06f)
                b.addBox(0f, 0.55f, 0f, 1.56f, 0.06f, 0.70f)
                b.addBox(0f, 1.25f, 0f, 1.56f, 0.06f, 0.70f)
                b.addChamferedBox(0f, 1.98f, 0f, 1.66f, 0.08f, 0.76f, 0.018f)
            }
            "interrogation_table" -> {
                b.addChamferedBox(0f, 0.75f, 0f, 1.38f, 0.06f, 0.92f, 0.015f)
                b.addChamferedBox(0f, 0.70f, 0f, 1.24f, 0.04f, 0.78f, 0.010f)
                b.addCylinder(0f, 0.78f, 0.08f, 0.032f, 0.05f, 10)
                b.addCylinderX(-0.08f, 0.08f, 0.80f, 0.08f, 0.014f, 8)
                for (lx in floatArrayOf(-0.56f, 0.56f)) {
                    for (lz in floatArrayOf(-0.34f, 0.34f)) {
                        b.addCylinder(lx, 0f, lz, 0.032f, 0.72f, 10)
                    }
                }
            }
            "metal_chair" -> {
                b.addChamferedBox(0f, 0.44f, 0f, 0.46f, 0.045f, 0.44f, 0.012f)
                b.addAngledBox(0f, 0.68f, -0.20f, 0.44f, 0.40f, 0.038f, -7f)
                for (lx in floatArrayOf(-0.19f, 0.19f)) {
                    for (lz in floatArrayOf(-0.18f, 0.18f)) {
                        b.addCylinder(lx, 0f, lz, 0.018f, 0.43f, 8)
                    }
                }
            }
            "car" -> {
                populateVehicleGeometry(b, "car")
            }
            "container" -> {
                b.addChamferedBox(0f, 1.25f, 0f, 2.4f, 2.5f, 4.2f, 0.05f)
                for (rz in -5..5) {
                    b.addBox(-1.21f, 1.25f, rz * 0.35f, 0.04f, 2.24f, 0.12f)
                    b.addBox(1.21f, 1.25f, rz * 0.35f, 0.04f, 2.24f, 0.12f)
                }
            }
            "barrels" -> {
                b.addCylinder(0f, 0f, 0f, 0.31f, 0.92f, 16)
                b.addCylinder(0f, 0.28f, 0f, 0.335f, 0.04f, 16)
                b.addCylinder(0f, 0.62f, 0f, 0.335f, 0.04f, 16)
                b.addCylinder(0f, 0.90f, 0f, 0.325f, 0.03f, 16)
            }
            "monitors", "tv" -> {
                b.addChamferedBox(0f, 1.05f, 0f, 1.12f, 0.64f, 0.055f, 0.012f)
                b.addCylinder(0f, 0.72f, -0.02f, 0.06f, 0.18f, 8)
                b.addChamferedBox(0f, 0.72f, 0f, 0.34f, 0.03f, 0.22f, 0.008f)
            }
            "police_cruiser" -> {
                populateVehicleGeometry(b, "police_cruiser")
            }
            "swat_bearcat" -> {
                populateVehicleGeometry(b, "swat_bearcat")
            }
            "streetlamp" -> {
                b.addCylinder(0f, 0f, 0f, 0.16f, 0.42f, 10)
                b.addTaperedCylinder(0f, 0.42f, 0f, 0.08f, 0.052f, 3.55f, 10)
                b.addAngledBox(0.45f, 3.92f, 0f, 0.96f, 0.075f, 0.075f, 0f)
                b.addChamferedBox(0.86f, 3.88f, 0f, 0.36f, 0.10f, 0.22f, 0.02f)
            }
            "tree" -> {
                b.addTaperedCylinder(0f, 0f, 0f, 0.20f, 0.13f, 1.95f, 10)
                b.addSphere(0f, 2.55f, 0f, 1.12f, 1.05f, 1.12f, 6, 10)
                b.addSphere(-0.56f, 2.25f, 0.42f, 0.72f, 0.68f, 0.72f, 5, 8)
                b.addSphere(0.58f, 2.30f, -0.38f, 0.76f, 0.72f, 0.76f, 5, 8)
            }
            "barrier" -> {
                b.addChamferedBox(0f, 0.14f, 0f, 2.20f, 0.28f, 0.62f, 0.03f)
                b.addChamferedBox(0f, 0.56f, 0f, 2.18f, 0.60f, 0.34f, 0.04f)
            }
            "fence_panel" -> {
                b.addCylinder(-1.35f, 0f, 0f, 0.045f, 2.15f, 8)
                b.addCylinder(1.35f, 0f, 0f, 0.045f, 2.15f, 8)
                b.addBox(0f, 2.08f, 0f, 2.72f, 0.05f, 0.05f)
                b.addBox(0f, 1.08f, 0f, 2.72f, 0.04f, 0.04f)
                b.addBox(0f, 0.14f, 0f, 2.72f, 0.05f, 0.05f)
                for (px in -4..4) {
                    b.addBox(px * 0.28f, 1.10f, 0f, 0.022f, 1.92f, 0.022f)
                }
            }
            "light_switch_box" -> {
                b.addChamferedBox(0f, 1.32f, 0f, 0.16f, 0.24f, 0.05f, 0.008f)
                b.addChamferedBox(0f, 1.32f, 0.032f, 0.055f, 0.09f, 0.028f, 0.005f)
            }
            "server_rack" -> {
                b.addChamferedBox(0f, 1.05f, 0f, 0.84f, 2.10f, 0.92f, 0.025f)
                for (ry in 0..4) {
                    b.addChamferedBox(0f, 0.34f + ry * 0.36f, 0.45f, 0.72f, 0.24f, 0.04f, 0.006f)
                }
            }
            "hesco_bastion" -> {
                // Multi-cell HESCO gabion barrier with steel weld-mesh ribs & compacted sand fill crown
                for (cx in floatArrayOf(-0.56f, 0.56f)) {
                    b.addChamferedBox(cx, 0.66f, 0f, 1.04f, 1.32f, 1.02f, 0.045f)
                    b.addChamferedBox(cx, 1.34f, 0f, 0.94f, 0.12f, 0.92f, 0.035f)
                }
                for (px in floatArrayOf(-1.08f, -0.56f, 0f, 0.56f, 1.08f)) {
                    b.addBox(px, 0.70f, 0.525f, 0.032f, 1.38f, 0.028f)
                    b.addBox(px, 0.70f, -0.525f, 0.032f, 1.38f, 0.028f)
                }
                b.addBox(0f, 1.32f, 0.525f, 2.20f, 0.04f, 0.03f)
                b.addBox(0f, 1.32f, -0.525f, 2.20f, 0.04f, 0.03f)
            }
            "sandbag_wall" -> {
                // Staggered 3-course defensive sandbag parapet
                for (row in 0..2) {
                    val ry = 0.14f + row * 0.26f
                    val count = 4 - (row % 2)
                    val span = (count - 1) * 0.44f
                    for (k in 0 until count) {
                        val bx = -span * 0.5f + k * 0.44f
                        b.addChamferedBox(bx, ry, (row % 2 - 0.5f) * 0.04f, 0.42f, 0.25f, 0.36f, 0.055f)
                    }
                }
            }
            "range_barricade" -> {
                // Shoot-house CQB shooting port barricade with side wings and bracing base skids
                b.addChamferedBox(-0.56f, 0.96f, 0f, 0.38f, 1.92f, 0.09f, 0.015f)
                b.addChamferedBox(0.56f, 0.96f, 0f, 0.38f, 1.92f, 0.09f, 0.015f)
                b.addChamferedBox(0f, 0.44f, 0f, 0.76f, 0.88f, 0.09f, 0.015f)
                b.addChamferedBox(0f, 1.68f, 0f, 0.76f, 0.48f, 0.09f, 0.015f)
                b.addChamferedBox(-0.58f, 0.05f, 0f, 0.14f, 0.10f, 0.78f, 0.015f)
                b.addChamferedBox(0.58f, 0.05f, 0f, 0.14f, 0.10f, 0.78f, 0.015f)
            }
            "floodlight_tripod" -> {
                // Telescoping tripod worklight with three splayed legs & twin housing yoke
                for (a in intArrayOf(0, 120, 240)) {
                    val rad = Math.toRadians(a.toDouble())
                    val lx = kotlin.math.sin(rad).toFloat() * 0.28f
                    val lz = kotlin.math.cos(rad).toFloat() * 0.28f
                    b.addAngledBox(lx, 0.42f, lz, 0.045f, 0.92f, 0.045f, if (lz >= 0) -24f else 24f)
                }
                b.addCylinder(0f, 0.68f, 0f, 0.032f, 1.48f, 8)
                b.addChamferedBox(0f, 2.18f, 0f, 0.62f, 0.05f, 0.06f, 0.01f)
                b.addChamferedBox(-0.22f, 2.30f, 0f, 0.26f, 0.20f, 0.12f, 0.015f)
                b.addChamferedBox(0.22f, 2.30f, 0f, 0.26f, 0.20f, 0.12f, 0.015f)
            }
            else -> {
                b.addChamferedBox(0f, 0.36f, 0f, 0.95f, 0.72f, 0.95f, 0.035f)
            }
        }
    }

    fun populateSteelRoofTrussGeometry(b: MeshBuilder, spanX: Float, zPos: Float, bottomY: Float, trussHeight: Float) {
        val half = spanX * 0.5f
        val topY = bottomY + trussHeight
        // Lower tension chord & upper pitched chords
        b.addChamferedBox(0f, bottomY + 0.07f, zPos, spanX - 0.10f, 0.14f, 0.14f, 0.015f)
        b.addChamferedBox(0f, topY - 0.07f, zPos, spanX, 0.16f, 0.16f, 0.015f)
        // Vertical end stanchions & Warren web struts
        val bays = 6
        val step = (spanX - 0.30f) / bays
        for (i in 0..bays) {
            val vx = -half + 0.15f + i * step
            b.addBox(vx, (bottomY + topY) * 0.5f, zPos, 0.09f, trussHeight - 0.06f, 0.09f)
            if (i < bays) {
                val mx = vx + step * 0.5f
                val slopeDeg = Math.toDegrees(kotlin.math.atan2(step.toDouble(), trussHeight.toDouble())).toFloat()
                b.addAngledBox(mx, (bottomY + topY) * 0.5f, zPos, 0.07f, kotlin.math.hypot(step, trussHeight) * 0.94f, 0.07f, if (i % 2 == 0) slopeDeg else -slopeDeg)
            }
        }
    }

    fun buildPropMesh(propType: String): GlMesh = MeshBuilder().apply { populatePropGeometry(this, propType) }.buildGlMesh()

    fun buildInstancedPropMesh(propType: String, maxInstances: Int = 64): InstancedGlMesh =
        MeshBuilder().apply { populatePropGeometry(this, propType) }.buildInstancedMesh(maxInstances)

    private fun populateVehicleGeometry(b: MeshBuilder, propType: String) {
        populateVehicleParts(
            body = b,
            livery = b,
            glass = b,
            tires = b,
            steel = b,
            lightbar = b,
            propType = propType
        )
    }

    fun buildVehicleMeshParts(propType: String): VehicleMeshParts? {
        if (propType != "police_cruiser" && propType != "swat_bearcat" && propType != "car") return null
        val body = MeshBuilder()
        val livery = MeshBuilder()
        val glass = MeshBuilder()
        val tires = MeshBuilder()
        val steel = MeshBuilder()
        val lightbar = MeshBuilder()
        populateVehicleParts(body, livery, glass, tires, steel, lightbar, propType)
        return VehicleMeshParts(
            bodyShell = body.buildGlMesh(),
            liveryTrim = livery.buildGlMesh(),
            glassWindshield = glass.buildGlMesh(),
            tiresRubber = tires.buildGlMesh(),
            alloyRimsAndSteel = steel.buildGlMesh(),
            lightbarFrame = lightbar.buildGlMesh()
        )
    }

    private fun populateVehicleParts(
        body: MeshBuilder,
        livery: MeshBuilder,
        glass: MeshBuilder,
        tires: MeshBuilder,
        steel: MeshBuilder,
        lightbar: MeshBuilder,
        propType: String
    ) {
        when (propType) {
            "swat_bearcat" -> {
                // Sloped armored troop hull + stepped nose hood + turret roof cap
                body.addChamferedBox(0f, 1.06f, -0.35f, 2.24f, 1.18f, 4.08f, 0.06f)
                body.addAngledBox(0f, 0.92f, 2.15f, 2.08f, 0.74f, 1.36f, -6f)
                body.addChamferedBox(0f, 1.78f, -0.35f, 2.04f, 0.40f, 3.42f, 0.05f)
                body.addAngledBox(0f, 1.46f, 1.48f, 1.98f, 0.58f, 0.56f, 26f)
                // Flared armored wheel arches
                for (wx in floatArrayOf(-1.12f, 1.12f)) {
                    for (wz in floatArrayOf(1.88f, -1.52f)) {
                        body.addChamferedBox(wx, 0.88f, wz, 0.24f, 0.22f, 1.08f, 0.04f)
                    }
                }
                // Tactical side armor skirts & rear double troop door trim
                livery.addChamferedBox(-1.14f, 1.10f, -0.35f, 0.06f, 0.72f, 2.52f, 0.015f)
                livery.addChamferedBox(1.14f, 1.10f, -0.35f, 0.06f, 0.72f, 2.52f, 0.015f)
                livery.addChamferedBox(-0.46f, 1.12f, -2.40f, 0.86f, 1.10f, 0.06f, 0.015f)
                livery.addChamferedBox(0.46f, 1.12f, -2.40f, 0.86f, 1.10f, 0.06f, 0.015f)
                // Armored ballistic split windshield + wipers + armored viewport slits
                glass.addAngledBox(-0.46f, 1.48f, 1.54f, 0.80f, 0.44f, 0.06f, 26f)
                glass.addAngledBox(0.46f, 1.48f, 1.54f, 0.80f, 0.44f, 0.06f, 26f)
                glass.addChamferedBox(-1.15f, 1.48f, 0.48f, 0.04f, 0.24f, 0.62f, 0.008f)
                glass.addChamferedBox(1.15f, 1.48f, 0.48f, 0.04f, 0.24f, 0.62f, 0.008f)
                glass.addChamferedBox(-1.15f, 1.48f, -0.68f, 0.04f, 0.20f, 0.46f, 0.008f)
                glass.addChamferedBox(1.15f, 1.48f, -0.68f, 0.04f, 0.20f, 0.46f, 0.008f)
                // Heavy steel bullbar ram, side mirrors, running boards, roof hatch collar & 8-lug hubs
                steel.addChamferedBox(0f, 0.56f, 2.90f, 2.18f, 0.30f, 0.20f, 0.03f)
                steel.addChamferedBox(0f, 0.94f, 2.94f, 1.24f, 0.36f, 0.10f, 0.02f)
                steel.addChamferedBox(-1.24f, 0.46f, -0.10f, 0.20f, 0.08f, 2.65f, 0.015f)
                steel.addChamferedBox(1.24f, 0.46f, -0.10f, 0.20f, 0.08f, 2.65f, 0.015f)
                steel.addChamferedBox(-1.26f, 1.38f, 1.22f, 0.14f, 0.24f, 0.10f, 0.015f)
                steel.addChamferedBox(1.26f, 1.38f, 1.22f, 0.14f, 0.24f, 0.10f, 0.015f)
                steel.addCylinder(0f, 1.98f, -0.30f, 0.50f, 0.14f, 16)
                lightbar.addChamferedBox(0f, 1.99f, 1.10f, 1.42f, 0.08f, 0.20f, 0.015f)
                for (wx in floatArrayOf(-1.12f, 1.12f)) {
                    val xOut = if (wx < 0f) wx - 0.165f else wx + 0.165f
                    val xIn = if (wx < 0f) wx + 0.15f else wx - 0.15f
                    for (wz in floatArrayOf(1.88f, -1.52f)) {
                        tires.addCylinderX(wx - 0.16f, wx + 0.16f, 0.46f, wz, 0.46f, 16)
                        steel.addCylinderX(minOf(xIn, xOut), maxOf(xIn, xOut), 0.46f, wz, 0.26f, 12)
                    }
                }
            }
            "police_cruiser" -> {
                // Sculpted cruiser lower chassis + sloped hood + trunk deck + fenders + roof pillars
                body.addChamferedBox(0f, 0.52f, 0.02f, 1.88f, 0.44f, 4.44f, 0.07f)
                body.addAngledBox(0f, 0.72f, 1.48f, 1.76f, 0.14f, 1.24f, -4f)
                body.addChamferedBox(0f, 0.76f, -1.62f, 1.74f, 0.16f, 0.96f, 0.04f)
                body.addChamferedBox(0f, 1.06f, -0.22f, 1.54f, 0.42f, 1.54f, 0.06f)
                body.addAngledBox(0f, 0.95f, 0.72f, 1.50f, 0.38f, 0.62f, 34f)
                body.addAngledBox(0f, 0.94f, -1.16f, 1.48f, 0.36f, 0.52f, -30f)
                for (wx in floatArrayOf(-0.92f, 0.92f)) {
                    for (wz in floatArrayOf(1.34f, -1.34f)) {
                        body.addChamferedBox(wx, 0.68f, wz, 0.14f, 0.16f, 0.84f, 0.025f)
                    }
                }
                // Crisp white/silver two-tone cruiser doors & roof cap
                livery.addChamferedBox(-0.95f, 0.56f, -0.18f, 0.04f, 0.38f, 1.86f, 0.01f)
                livery.addChamferedBox(0.95f, 0.56f, -0.18f, 0.04f, 0.38f, 1.86f, 0.01f)
                livery.addChamferedBox(0f, 1.28f, -0.22f, 1.42f, 0.04f, 1.38f, 0.01f)
                // Recessed dark tinted windshield, side windows, rear glass + dash & wipers
                glass.addAngledBox(0f, 0.98f, 0.76f, 1.38f, 0.32f, 0.05f, 34f)
                glass.addAngledBox(0f, 0.96f, -1.20f, 1.36f, 0.30f, 0.05f, -30f)
                glass.addChamferedBox(-0.78f, 1.04f, -0.20f, 0.04f, 0.28f, 1.34f, 0.01f)
                glass.addChamferedBox(0.78f, 1.04f, -0.20f, 0.04f, 0.28f, 1.34f, 0.01f)
                // Front & rear dark bumpers, side mirrors, 4 treaded rubber tires
                tires.addChamferedBox(0f, 0.32f, 2.22f, 1.84f, 0.20f, 0.12f, 0.025f)
                tires.addChamferedBox(0f, 0.32f, -2.22f, 1.84f, 0.20f, 0.12f, 0.025f)
                tires.addChamferedBox(-1.02f, 0.84f, 0.56f, 0.14f, 0.10f, 0.08f, 0.015f)
                tires.addChamferedBox(1.02f, 0.84f, 0.56f, 0.14f, 0.10f, 0.08f, 0.015f)
                // Steel police push-bar, door handles, chrome grille bars & multi-spoke alloy hubs
                steel.addChamferedBox(0f, 0.54f, 2.28f, 1.08f, 0.44f, 0.09f, 0.02f)
                steel.addChamferedBox(-0.48f, 0.54f, 2.26f, 0.07f, 0.44f, 0.14f, 0.015f)
                steel.addChamferedBox(0.48f, 0.54f, 2.26f, 0.07f, 0.44f, 0.14f, 0.015f)
                steel.addChamferedBox(0f, 0.52f, 2.23f, 0.72f, 0.18f, 0.04f, 0.008f)
                lightbar.addChamferedBox(0f, 1.34f, -0.14f, 1.24f, 0.07f, 0.24f, 0.015f)
                for (wx in floatArrayOf(-0.92f, 0.92f)) {
                    val xOut = if (wx < 0f) wx - 0.125f else wx + 0.125f
                    val xIn = if (wx < 0f) wx + 0.11f else wx - 0.11f
                    for (wz in floatArrayOf(1.34f, -1.34f)) {
                        tires.addCylinderX(wx - 0.12f, wx + 0.12f, 0.33f, wz, 0.33f, 16)
                        steel.addCylinderX(minOf(xIn, xOut), maxOf(xIn, xOut), 0.33f, wz, 0.20f, 12)
                    }
                }
            }
            else -> {
                // Detailed civilian sedan
                body.addChamferedBox(0f, 0.52f, 0f, 1.86f, 0.44f, 4.18f, 0.07f)
                body.addAngledBox(0f, 0.70f, 1.38f, 1.72f, 0.14f, 1.16f, -4f)
                body.addChamferedBox(0f, 1.04f, -0.20f, 1.52f, 0.42f, 1.56f, 0.06f)
                body.addAngledBox(0f, 0.94f, 0.70f, 1.48f, 0.38f, 0.60f, 34f)
                body.addAngledBox(0f, 0.92f, -1.14f, 1.48f, 0.36f, 0.50f, -30f)
                livery.addChamferedBox(-0.94f, 0.56f, -0.18f, 0.03f, 0.08f, 2.20f, 0.008f)
                livery.addChamferedBox(0.94f, 0.56f, -0.18f, 0.03f, 0.08f, 2.20f, 0.008f)
                glass.addAngledBox(0f, 0.96f, 0.74f, 1.36f, 0.30f, 0.05f, 34f)
                glass.addAngledBox(0f, 0.94f, -1.18f, 1.36f, 0.28f, 0.05f, -30f)
                glass.addChamferedBox(-0.77f, 1.02f, -0.20f, 0.04f, 0.26f, 1.34f, 0.01f)
                glass.addChamferedBox(0.77f, 1.02f, -0.20f, 0.04f, 0.26f, 1.34f, 0.01f)
                tires.addChamferedBox(0f, 0.32f, 2.09f, 1.78f, 0.18f, 0.10f, 0.025f)
                tires.addChamferedBox(0f, 0.32f, -2.09f, 1.78f, 0.18f, 0.10f, 0.025f)
                tires.addChamferedBox(-1.00f, 0.82f, 0.52f, 0.13f, 0.09f, 0.07f, 0.015f)
                tires.addChamferedBox(1.00f, 0.82f, 0.52f, 0.13f, 0.09f, 0.07f, 0.015f)
                steel.addChamferedBox(0f, 0.50f, 2.10f, 0.74f, 0.16f, 0.04f, 0.008f)
                for (wx in floatArrayOf(-0.90f, 0.90f)) {
                    val xOut = if (wx < 0f) wx - 0.125f else wx + 0.125f
                    val xIn = if (wx < 0f) wx + 0.11f else wx - 0.11f
                    for (wz in floatArrayOf(1.26f, -1.26f)) {
                        tires.addCylinderX(wx - 0.12f, wx + 0.12f, 0.33f, wz, 0.33f, 16)
                        steel.addCylinderX(minOf(xIn, xOut), maxOf(xIn, xOut), 0.33f, wz, 0.20f, 12)
                    }
                }
            }
        }
    }

    fun populateMercChestRigGeometry(b: MeshBuilder) {
        // Split-front angled tactical rig + 4 individual mag pouches + shoulder H-harness
        b.addAngledBox(-0.078f, 1.15f, 0.122f, 0.145f, 0.20f, 0.036f, 5f)
        b.addAngledBox(0.078f, 1.15f, 0.122f, 0.145f, 0.20f, 0.036f, 5f)
        for (px in floatArrayOf(-0.105f, -0.035f, 0.035f, 0.105f)) {
            b.addChamferedBox(px, 1.13f, 0.156f, 0.056f, 0.145f, 0.034f, 0.007f)
            b.addChamferedBox(px, 1.195f, 0.158f, 0.058f, 0.024f, 0.038f, 0.004f)
        }
        b.addChamferedBox(-0.11f, 1.36f, 0.01f, 0.050f, 0.026f, 0.22f, 0.007f)
        b.addChamferedBox(0.11f, 1.36f, 0.01f, 0.050f, 0.026f, 0.22f, 0.007f)
        b.addChamferedBox(0f, 1.16f, -0.112f, 0.24f, 0.07f, 0.030f, 0.007f)
    }

    fun buildMercChestRigMesh(): GlMesh =
        MeshBuilder().apply { populateMercChestRigGeometry(this) }.buildGlMesh()

    fun populateBalaclavaMaskGeometry(b: MeshBuilder) {
        // Open-eye tactical balaclava leaving a crisp oval window [y=1.624..1.682] open for eyes, irises, and brows
        // Crown & top forehead hood (above eye slot)
        b.addSphere(0f, 1.716f, -0.008f, 0.105f, 0.068f, 0.114f, 6, 12)
        b.addChamferedBox(0f, 1.688f, 0.088f, 0.136f, 0.022f, 0.044f, 0.007f)
        // Rear cranium & temporal cheek panels framing the eyes cleanly
        b.addSphere(0f, 1.646f, -0.056f, 0.105f, 0.102f, 0.068f, 6, 12)
        b.addChamferedBox(-0.088f, 1.652f, 0.028f, 0.032f, 0.072f, 0.112f, 0.010f)
        b.addChamferedBox(0.088f, 1.652f, 0.028f, 0.032f, 0.072f, 0.112f, 0.010f)
        // Lower nose-bridge, cheek, mouth & chin wrap + ribbed neck collar
        b.addChamferedBox(0f, 1.582f, 0.088f, 0.146f, 0.074f, 0.056f, 0.016f)
        b.addAngledBox(0f, 1.616f, 0.112f, 0.044f, 0.026f, 0.028f, -14f)
        b.addTaperedCylinder(0f, 1.455f, -0.004f, 0.070f, 0.086f, 0.145f, 12)
    }

    fun buildBalaclavaMaskMesh(): GlMesh =
        MeshBuilder().apply { populateBalaclavaMaskGeometry(this) }.buildGlMesh()

    fun populateLowerGaiterGeometry(b: MeshBuilder) {
        // Half-face breathable neck gaiter pulled over chin & nose tip while leaving forehead/hair/eyes exposed
        b.addTaperedCylinder(0f, 1.445f, -0.002f, 0.074f, 0.092f, 0.140f, 12)
        b.addChamferedBox(0f, 1.582f, 0.072f, 0.156f, 0.078f, 0.082f, 0.020f)
        b.addAngledBox(0f, 1.615f, 0.112f, 0.048f, 0.028f, 0.030f, -12f)
    }

    fun buildLowerGaiterMesh(): GlMesh =
        MeshBuilder().apply { populateLowerGaiterGeometry(this) }.buildGlMesh()

    fun populateTacticalCapGeometry(b: MeshBuilder) {
        // Structured 6-panel operator baseball/patrol cap with curved front visor brim
        b.addSphere(0f, 1.706f, -0.008f, 0.108f, 0.068f, 0.116f, 6, 12)
        b.addCylinder(0f, 1.770f, -0.008f, 0.012f, 0.008f, 8)
        b.addAngledBox(0f, 1.682f, 0.146f, 0.142f, 0.012f, 0.092f, 8f)
    }

    fun buildTacticalCapMesh(): GlMesh =
        MeshBuilder().apply { populateTacticalCapGeometry(this) }.buildGlMesh()

    fun populateEyeScleraGeometry(b: MeshBuilder) {
        // Sculpted left & right eye sclera ovals protruding flush cleanly on the upper cheek orbit
        b.addSphere(-0.035f, 1.646f, 0.097f, 0.015f, 0.009f, 0.009f, 4, 8)
        b.addSphere(0.035f, 1.646f, 0.097f, 0.015f, 0.009f, 0.009f, 4, 8)
    }

    fun buildEyeScleraMesh(): GlMesh =
        MeshBuilder().apply { populateEyeScleraGeometry(this) }.buildGlMesh()

    fun populateEyeIrisGeometry(b: MeshBuilder) {
        // Twin colored irises centered inside each sclera
        b.addSphere(-0.035f, 1.646f, 0.1035f, 0.0075f, 0.0075f, 0.0055f, 4, 8)
        b.addSphere(0.035f, 1.646f, 0.1035f, 0.0075f, 0.0075f, 0.0055f, 4, 8)
    }

    fun buildEyeIrisMesh(): GlMesh =
        MeshBuilder().apply { populateEyeIrisGeometry(this) }.buildGlMesh()

    fun populateEyePupilAndLidsGeometry(b: MeshBuilder) {
        // Dark pupils + subtle upper eyelash crease rims
        b.addSphere(-0.035f, 1.646f, 0.1072f, 0.0038f, 0.0038f, 0.0035f, 4, 6)
        b.addSphere(0.035f, 1.646f, 0.1072f, 0.0038f, 0.0038f, 0.0035f, 4, 6)
        b.addChamferedBox(-0.035f, 1.655f, 0.099f, 0.031f, 0.005f, 0.012f, 0.0015f)
        b.addChamferedBox(0.035f, 1.655f, 0.099f, 0.031f, 0.005f, 0.012f, 0.0015f)
    }

    fun buildEyePupilAndLidsMesh(): GlMesh =
        MeshBuilder().apply { populateEyePupilAndLidsGeometry(this) }.buildGlMesh()

    fun populateEyebrowGeometry(b: MeshBuilder) {
        // Sculpted slightly furrowed brows sitting naturally along the supraorbital ridge
        b.addAngledBox(-0.037f, 1.666f, 0.103f, 0.034f, 0.0075f, 0.011f, -5f)
        b.addAngledBox(0.037f, 1.666f, 0.103f, 0.034f, 0.0075f, 0.011f, -5f)
    }

    fun buildEyebrowMesh(): GlMesh =
        MeshBuilder().apply { populateEyebrowGeometry(this) }.buildGlMesh()

    fun populateFacialHairGeometry(b: MeshBuilder, styleIdx: Int) {
        when (styleIdx.coerceIn(0, 3)) {
            0 -> {
                // Stubble / heavy 5-o'clock shadow jawline & chin relief
                b.addChamferedBox(0f, 1.548f, 0.068f, 0.120f, 0.036f, 0.056f, 0.012f)
                b.addChamferedBox(0f, 1.584f, 0.102f, 0.048f, 0.010f, 0.014f, 0.003f)
            }
            1 -> {
                // Sculpted goatee + mustache
                b.addChamferedBox(0f, 1.545f, 0.094f, 0.052f, 0.046f, 0.026f, 0.009f)
                b.addChamferedBox(0f, 1.584f, 0.103f, 0.052f, 0.013f, 0.016f, 0.004f)
            }
            2 -> {
                // Prominent tactical chevron mustache
                b.addAngledBox(-0.018f, 1.584f, 0.104f, 0.034f, 0.015f, 0.018f, -10f)
                b.addAngledBox(0.018f, 1.584f, 0.104f, 0.034f, 0.015f, 0.018f, -10f)
            }
            else -> {
                // Full rugged beard + jawline cheeks + sideburns + mustache
                b.addChamferedBox(0f, 1.536f, 0.072f, 0.126f, 0.066f, 0.068f, 0.016f)
                b.addChamferedBox(0f, 1.585f, 0.103f, 0.062f, 0.015f, 0.020f, 0.004f)
                b.addChamferedBox(-0.088f, 1.586f, 0.024f, 0.024f, 0.070f, 0.058f, 0.008f)
                b.addChamferedBox(0.088f, 1.586f, 0.024f, 0.024f, 0.070f, 0.058f, 0.008f)
            }
        }
    }

    fun buildFacialHairMesh(styleIdx: Int): GlMesh =
        MeshBuilder().apply { populateFacialHairGeometry(this, styleIdx) }.buildGlMesh()

    fun populateHairStyleGeometry(b: MeshBuilder, styleIdx: Int) {
        when (styleIdx.coerceIn(0, 4)) {
            0 -> {
                // Buzz / Close tactical crop
                b.addSphere(0f, 1.692f, -0.018f, 0.104f, 0.076f, 0.114f, 6, 12)
                b.addSphere(0f, 1.662f, -0.046f, 0.102f, 0.066f, 0.086f, 5, 10)
            }
            1 -> {
                // Swept side-part crop with subtle volume crest
                b.addSphere(0f, 1.696f, -0.014f, 0.108f, 0.082f, 0.118f, 6, 12)
                b.addAngledBox(0.018f, 1.758f, 0.018f, 0.118f, 0.036f, 0.125f, -6f)
                b.addSphere(0f, 1.656f, -0.048f, 0.103f, 0.068f, 0.088f, 5, 10)
            }
            2 -> {
                // High-and-tight military fade (clipped sides, textured top ridge)
                b.addChamferedBox(0f, 1.748f, -0.004f, 0.116f, 0.046f, 0.168f, 0.018f)
                b.addSphere(0f, 1.688f, -0.038f, 0.098f, 0.066f, 0.094f, 5, 10)
            }
            3 -> {
                // Tactical pulled-back cap + rear low bun
                b.addSphere(0f, 1.690f, -0.018f, 0.106f, 0.078f, 0.116f, 6, 12)
                b.addSphere(0f, 1.632f, -0.145f, 0.042f, 0.042f, 0.044f, 5, 10)
            }
            else -> {
                // Textured curly crop crown
                b.addSphere(0f, 1.704f, -0.012f, 0.114f, 0.088f, 0.122f, 6, 12)
                b.addSphere(-0.048f, 1.742f, 0.025f, 0.056f, 0.042f, 0.058f, 4, 8)
                b.addSphere(0.048f, 1.742f, 0.025f, 0.056f, 0.042f, 0.058f, 4, 8)
                b.addSphere(0f, 1.662f, -0.052f, 0.106f, 0.072f, 0.088f, 5, 10)
            }
        }
    }

    fun buildHairStyleMesh(styleIdx: Int): GlMesh =
        MeshBuilder().apply { populateHairStyleGeometry(this, styleIdx) }.buildGlMesh()

    fun populateHelmetChinStrapGeometry(b: MeshBuilder) {
        // Y-yoke retention straps hugging temples down under chin
        b.addChamferedBox(-0.098f, 1.580f, 0.016f, 0.012f, 0.118f, 0.018f, 0.003f)
        b.addChamferedBox(0.098f, 1.580f, 0.016f, 0.012f, 0.118f, 0.018f, 0.003f)
        b.addChamferedBox(0f, 1.518f, 0.052f, 0.082f, 0.022f, 0.042f, 0.006f)
    }

    fun buildHelmetChinStrapMesh(): GlMesh =
        MeshBuilder().apply { populateHelmetChinStrapGeometry(this) }.buildGlMesh()

    fun populateGoggleFrameGeometry(b: MeshBuilder) {
        // Sculpted polymer ballistic goggle housing + brow vent + elastic head retention strap
        b.addChamferedBox(-0.042f, 1.652f, 0.108f, 0.068f, 0.044f, 0.024f, 0.006f)
        b.addChamferedBox(0.042f, 1.652f, 0.108f, 0.068f, 0.044f, 0.024f, 0.006f)
        b.addChamferedBox(0f, 1.656f, 0.112f, 0.028f, 0.020f, 0.018f, 0.005f)
        b.addChamferedBox(-0.104f, 1.654f, 0.016f, 0.014f, 0.024f, 0.152f, 0.004f)
        b.addChamferedBox(0.104f, 1.654f, 0.016f, 0.014f, 0.024f, 0.152f, 0.004f)
    }

    fun buildGoggleFrameMesh(): GlMesh =
        MeshBuilder().apply { populateGoggleFrameGeometry(this) }.buildGlMesh()

    fun populateCommsHeadsetGeometry(b: MeshBuilder) {
        b.addChamferedBox(0f, 1.775f, 0f, 0.22f, 0.022f, 0.032f, 0.006f)
        b.addSphere(-0.116f, 1.630f, -0.005f, 0.028f, 0.048f, 0.038f, 4, 8)
        b.addSphere(0.116f, 1.630f, -0.005f, 0.028f, 0.048f, 0.038f, 4, 8)
        b.addAngledBox(-0.082f, 1.572f, 0.072f, 0.012f, 0.012f, 0.095f, 12f)
    }

    fun buildCommsHeadsetMesh(): GlMesh =
        MeshBuilder().apply { populateCommsHeadsetGeometry(this) }.buildGlMesh()

    fun populateNvgMountGeometry(b: MeshBuilder) {
        b.addChamferedBox(0f, 1.712f, 0.132f, 0.048f, 0.044f, 0.032f, 0.005f)
        b.addChamferedBox(0f, 1.695f, 0.158f, 0.104f, 0.020f, 0.024f, 0.004f)
        b.addCylinderZ(-0.034f, 1.688f, 0.148f, 0.215f, 0.016f, 10)
        b.addCylinderZ(0.034f, 1.688f, 0.148f, 0.215f, 0.016f, 10)
    }

    fun buildNvgMountMesh(): GlMesh =
        MeshBuilder().apply { populateNvgMountGeometry(this) }.buildGlMesh()

    /**
     * Architectural doorway jambs, lintel, raised stops, threshold sill, and 3 hinge knuckles
     * spanning the shared wall thickness cleanly without Z-fighting.
     */
    fun buildDoorFrameMesh(openingWidth: Float = 1.18f, openingHeight: Float = 2.22f, wallDepth: Float = 0.296f): GlMesh {
        val b = MeshBuilder()
        val postW = 0.068f
        val leftX = -(openingWidth * 0.5f + postW * 0.5f)
        val rightX = +(openingWidth * 0.5f + postW * 0.5f)
        b.addChamferedBox(leftX, openingHeight * 0.5f, 0f, postW, openingHeight, wallDepth, 0.008f)
        b.addChamferedBox(rightX, openingHeight * 0.5f, 0f, postW, openingHeight, wallDepth, 0.008f)
        b.addChamferedBox(0f, openingHeight + postW * 0.5f, 0f, openingWidth + postW * 2.1f, postW, wallDepth + 0.014f, 0.008f)
        // Raised stop trim & metallic threshold plate
        b.addBox(leftX + postW * 0.30f, openingHeight * 0.5f, 0.015f, 0.024f, openingHeight, 0.055f, uvScale = 1f)
        b.addBox(rightX - postW * 0.30f, openingHeight * 0.5f, 0.015f, 0.024f, openingHeight, 0.055f, uvScale = 1f)
        b.addChamferedBox(0f, 0.010f, 0f, openingWidth + 0.02f, 0.020f, wallDepth * 0.92f, 0.004f)
        // 3 hinge barrels on left jamb
        for (hy in floatArrayOf(0.32f, 1.12f, 1.92f)) {
            b.addCylinder(leftX + postW * 0.45f, hy - 0.045f, 0.042f, 0.014f, 0.09f, 8)
        }
        return b.buildGlMesh()
    }

    fun buildDoorLeafMesh(width: Float = 1.15f, height: Float = 2.20f, thick: Float = 0.075f): GlMesh {
        val b = MeshBuilder()
        b.addChamferedBox(0f, 0f, 0f, width, height, thick, 0.008f)
        // Upper & lower recessed bevel rails on both faces
        b.addChamferedBox(0f, 0.48f, 0f, width * 0.72f, 0.78f, thick + 0.010f, 0.004f)
        b.addChamferedBox(0f, -0.52f, 0f, width * 0.72f, 0.72f, thick + 0.010f, 0.004f)
        return b.buildGlMesh()
    }

    fun buildHumanHeadMesh(): GlMesh {
        val b = MeshBuilder()
        // Cranium dome + cheekbones + tapered jaw/chin + brow ridge + sculpted nose + lips + neck + ears
        b.addSphere(0f, 1.650f, -0.006f, 0.102f, 0.122f, 0.112f, 8, 14)
        b.addTaperedCylinder(0f, 1.515f, 0.004f, 0.074f, 0.092f, 0.105f, 12)
        b.addChamferedBeamZ(0f, 1.565f, -0.03f, 0.096f, 0.056f, 0.036f, 0.016f)
        // Cheekbones & supraorbital brow ridge
        b.addChamferedBox(0f, 1.670f, 0.094f, 0.132f, 0.022f, 0.032f, 0.007f)
        b.addSphere(-0.042f, 1.615f, 0.088f, 0.028f, 0.020f, 0.022f, 4, 8)
        b.addSphere(0.042f, 1.615f, 0.088f, 0.028f, 0.020f, 0.022f, 4, 8)
        // Nose bridge + tip + nostrils + lips
        b.addAngledBox(0f, 1.624f, 0.114f, 0.022f, 0.046f, 0.026f, -16f)
        b.addSphere(0f, 1.602f, 0.122f, 0.014f, 0.011f, 0.012f, 4, 6)
        b.addChamferedBox(0f, 1.572f, 0.104f, 0.042f, 0.012f, 0.016f, 0.004f)
        // Sculpted ears + anatomical neck
        b.addSphere(-0.102f, 1.630f, -0.005f, 0.014f, 0.032f, 0.022f, 4, 8)
        b.addSphere(0.102f, 1.630f, -0.005f, 0.014f, 0.032f, 0.022f, 4, 8)
        b.addTaperedCylinder(0f, 1.43f, -0.004f, 0.062f, 0.054f, 0.11f, 10)
        return b.buildGlMesh()
    }

    fun buildHumanTorsoMesh(buildType: String): GlMesh {
        val wScale = when (buildType) {
            "lean" -> 0.88f
            "heavy" -> 1.15f
            else -> 1.0f
        }
        val b = MeshBuilder()
        // Tapered V-torso (ribcage -> chest -> shoulders -> hips + deltoid caps)
        b.addTaperedCylinder(0f, 0.94f, 0f, 0.155f * wScale, 0.215f * wScale, 0.45f, 12)
        b.addChamferedBeamZ(0f, 1.24f, -0.115f * wScale, 0.118f * wScale, 0.205f * wScale, 0.165f, 0.055f)
        b.addChamferedBeamZ(0f, 1.40f, -0.105f * wScale, 0.105f * wScale, 0.232f * wScale, 0.050f, 0.025f)
        // Shoulder deltoid joints
        b.addSphere(-0.235f * wScale, 1.38f, 0f, 0.068f, 0.068f, 0.068f, 5, 8)
        b.addSphere(0.235f * wScale, 1.38f, 0f, 0.068f, 0.068f, 0.068f, 5, 8)
        // Pelvis & tactical utility belt line
        b.addChamferedBox(0f, 0.91f, 0f, 0.34f * wScale, 0.14f, 0.22f * wScale, 0.035f)
        b.addTaperedCylinder(0f, 1.42f, 0f, 0.062f, 0.054f, 0.12f, 10)
        return b.buildGlMesh()
    }

    fun buildPlateCarrierMesh(buildType: String): GlMesh {
        val wScale = when (buildType) {
            "lean" -> 0.90f
            "heavy" -> 1.14f
            else -> 1.0f
        }
        val b = MeshBuilder()
        // Contoured shooter-cut front & rear SAPI plate shells hugging the chest tightly
        b.addAngledBox(0f, 1.25f, 0.110f * wScale, 0.24f * wScale, 0.21f, 0.034f, 9f)
        b.addChamferedBox(0f, 1.10f, 0.116f * wScale, 0.28f * wScale, 0.14f, 0.038f, 0.012f)
        b.addAngledBox(0f, 1.24f, -0.110f * wScale, 0.25f * wScale, 0.26f, 0.036f, -6f)
        b.addChamferedBox(0f, 1.10f, -0.112f * wScale, 0.28f * wScale, 0.12f, 0.034f, 0.010f)
        // Slim contoured shoulder pads + MOLLE rib cummerbunds
        b.addChamferedBox(-0.115f * wScale, 1.405f, 0f, 0.068f, 0.030f, 0.22f * wScale, 0.009f)
        b.addChamferedBox(0.115f * wScale, 1.405f, 0f, 0.068f, 0.030f, 0.22f * wScale, 0.009f)
        b.addChamferedBox(-0.175f * wScale, 1.11f, 0f, 0.028f, 0.14f, 0.22f * wScale, 0.008f)
        b.addChamferedBox(0.175f * wScale, 1.11f, 0f, 0.028f, 0.14f, 0.22f * wScale, 0.008f)
        // 3 sculpted rifle magazine pouches with top retention flaps
        for (px in floatArrayOf(-0.084f, 0f, 0.084f)) {
            b.addChamferedBox(px * wScale, 1.10f, 0.146f * wScale, 0.068f, 0.135f, 0.032f, 0.007f)
            b.addChamferedBox(px * wScale, 1.16f, 0.148f * wScale, 0.070f, 0.022f, 0.036f, 0.004f)
        }
        // Upper chest admin pouch + morale patch + PRC-152 radio with whip antenna + PTT
        b.addChamferedBox(0f, 1.28f, 0.134f * wScale, 0.15f, 0.075f, 0.024f, 0.005f)
        b.addChamferedBox(-0.122f * wScale, 1.25f, 0.132f * wScale, 0.044f, 0.105f, 0.032f, 0.006f)
        b.addCylinder(-0.134f * wScale, 1.30f, 0.132f * wScale, 0.0045f, 0.16f, 6)
        b.addChamferedBox(-0.105f * wScale, 1.35f, 0.120f * wScale, 0.032f, 0.042f, 0.020f, 0.004f)
        // Rear assault hydration pack
        b.addChamferedBox(0f, 1.22f, -0.145f * wScale, 0.20f * wScale, 0.26f, 0.046f, 0.014f)
        // Tactical battle belt + drop-leg holster on right thigh
        b.addChamferedBox(0f, 0.94f, 0f, 0.36f * wScale, 0.062f, 0.24f * wScale, 0.014f)
        b.addChamferedBox(-0.195f * wScale, 0.80f, 0.01f, 0.042f, 0.14f, 0.088f, 0.008f)
        return b.buildGlMesh()
    }

    fun buildHelmetMesh(): GlMesh {
        val b = MeshBuilder()
        // High-cut ballistic dome + rear nape + NVG shroud + side ARC rails + earpro cups
        b.addSphere(0f, 1.675f, -0.012f, 0.122f, 0.112f, 0.132f, 7, 14)
        b.addChamferedBox(0f, 1.645f, -0.095f, 0.21f, 0.09f, 0.075f, 0.018f)
        b.addChamferedBox(0f, 1.710f, 0.115f, 0.046f, 0.048f, 0.022f, 0.005f) // NVG shroud
        b.addChamferedBox(-0.122f, 1.655f, 0.01f, 0.018f, 0.032f, 0.14f, 0.004f)
        b.addChamferedBox(0.122f, 1.655f, 0.01f, 0.018f, 0.032f, 0.14f, 0.004f)
        b.addSphere(-0.118f, 1.630f, -0.005f, 0.024f, 0.044f, 0.036f, 4, 8)
        b.addSphere(0.118f, 1.630f, -0.005f, 0.024f, 0.044f, 0.036f, 4, 8)
        return b.buildGlMesh()
    }

    fun populateLimbSegmentGeometry(b: MeshBuilder, radius: Float, length: Float, radiusTop: Float = radius * 1.15f) {
        b.addTaperedCylinder(0f, 0f, 0f, radius, radiusTop, length, 14)
        b.addSphere(0f, 0f, 0f, radius * 0.98f, radius * 0.92f, radius * 0.98f, 5, 10)
        b.addSphere(0f, length, 0f, radiusTop * 0.98f, radiusTop * 0.92f, radiusTop * 0.98f, 5, 10)
    }

    fun buildLimbSegment(radius: Float, length: Float, radiusTop: Float = radius * 1.15f): GlMesh =
        MeshBuilder().apply { populateLimbSegmentGeometry(this, radius, length, radiusTop) }.buildGlMesh()

    fun populateDownwardLimbSegmentGeometry(b: MeshBuilder, radiusTop: Float, radiusBottom: Float, length: Float) {
        b.addTaperedCylinder(0f, -length, 0f, radiusBottom, radiusTop, length, 14)
        b.addSphere(0f, 0f, 0f, radiusTop * 0.98f, radiusTop * 0.92f, radiusTop * 0.98f, 5, 10)
        b.addSphere(0f, -length, 0f, radiusBottom * 0.98f, radiusBottom * 0.92f, radiusBottom * 0.98f, 5, 10)
    }

    fun buildDownwardLimbSegment(radiusTop: Float, radiusBottom: Float, length: Float): GlMesh =
        MeshBuilder().apply { populateDownwardLimbSegmentGeometry(this, radiusTop, radiusBottom, length) }.buildGlMesh()

    fun populateThirdPersonHandGeometry(b: MeshBuilder) {
        b.addChamferedBox(0f, -0.036f, 0.008f, 0.068f, 0.072f, 0.036f, 0.012f)
        b.addSphere(0f, -0.074f, 0.012f, 0.034f, 0.022f, 0.020f, 4, 8)
    }

    fun buildThirdPersonHandMesh(): GlMesh =
        MeshBuilder().apply { populateThirdPersonHandGeometry(this) }.buildGlMesh()

    fun populateHairCapGeometry(b: MeshBuilder) {
        populateHairStyleGeometry(b, 0)
    }

    fun buildHairCapMesh(): GlMesh =
        MeshBuilder().apply { populateHairCapGeometry(this) }.buildGlMesh()

    fun populateHoodieCollarGeometry(b: MeshBuilder) {
        b.addTaperedCylinder(0f, 1.44f, -0.022f, 0.125f, 0.112f, 0.11f, 12)
        b.addSphere(0f, 1.49f, -0.092f, 0.112f, 0.068f, 0.082f, 5, 10)
    }

    fun buildHoodieCollarMesh(): GlMesh =
        MeshBuilder().apply { populateHoodieCollarGeometry(this) }.buildGlMesh()

    fun populateTacticalGogglesGeometry(b: MeshBuilder) {
        // Curved dual-lens ballistic polycarbonate eye shield seated flush inside goggle frame
        b.addChamferedBox(-0.042f, 1.652f, 0.118f, 0.056f, 0.032f, 0.010f, 0.004f)
        b.addChamferedBox(0.042f, 1.652f, 0.118f, 0.056f, 0.032f, 0.010f, 0.004f)
    }

    fun buildTacticalGogglesMesh(): GlMesh =
        MeshBuilder().apply { populateTacticalGogglesGeometry(this) }.buildGlMesh()

    fun buildBootMesh(): GlMesh {
        val b = MeshBuilder()
        b.addTaperedCylinder(0f, 0.04f, -0.02f, 0.056f, 0.052f, 0.12f, 14)
        b.addChamferedBox(0f, 0.048f, 0.035f, 0.106f, 0.088f, 0.22f, 0.024f)
        b.addChamferedBox(0f, 0.012f, 0.035f, 0.112f, 0.024f, 0.23f, 0.005f)
        return b.buildGlMesh()
    }

    data class MagSocketSpec(
        val socketY: Float,
        val socketZ: Float,
        val magTopY: Float,
        val magBottomY: Float,
        val magMaxZ: Float,
        val upperRecMinY: Float,
        val trigGuardMinZ: Float
    )

    fun computeMagSocketSpec(weaponClass: WeaponClass, hasExtendedMag: Boolean): MagSocketSpec {
        return when (weaponClass) {
            WeaponClass.SMG -> {
                val lowerLen = if (hasExtendedMag) 0.122f else 0.072f
                val upperLen = 0.062f
                val socketY = -0.020f
                val socketZ = -0.048f
                val upperPitchRad = Math.toRadians(4.0)
                val lowerPitchRad = Math.toRadians(15.0)
                val jointY = socketY - upperLen * cos(upperPitchRad).toFloat()
                val bottomY = jointY - lowerLen * cos(lowerPitchRad).toFloat()
                val magMaxZ = socketZ + 0.017f * cos(upperPitchRad).toFloat() + (upperLen * 0.5f) * sin(upperPitchRad).toFloat()
                MagSocketSpec(
                    socketY = socketY,
                    socketZ = socketZ,
                    magTopY = socketY,
                    magBottomY = bottomY,
                    magMaxZ = magMaxZ,
                    upperRecMinY = 0.015f,
                    trigGuardMinZ = -0.015f
                )
            }
            WeaponClass.PISTOL -> {
                val extH = if (hasExtendedMag) 0.042f else 0.008f
                MagSocketSpec(
                    socketY = -0.096f,
                    socketZ = 0.073f,
                    magTopY = -0.092f,
                    magBottomY = -0.098f - extH,
                    magMaxZ = 0.096f,
                    upperRecMinY = 0.018f,
                    trigGuardMinZ = 0.098f
                )
            }
            else -> {
                val isHeavy = weaponClass == WeaponClass.BATTLE_RIFLE || weaponClass == WeaponClass.MARKSMAN
                val upperLen = 0.064f
                val lowerLen = if (hasExtendedMag) 0.122f else if (isHeavy) 0.060f else 0.072f
                val socketY = -0.026f
                val socketZ = -0.050f
                val upperPitchDeg = if (isHeavy) 3.0 else 4.0
                val lowerPitchDeg = if (isHeavy) 6.0 else 13.0
                val upperRad = Math.toRadians(upperPitchDeg)
                val lowerRad = Math.toRadians(lowerPitchDeg)
                val jointY = socketY - upperLen * cos(upperRad).toFloat()
                val bottomY = jointY - lowerLen * cos(lowerRad).toFloat()
                val halfD = 0.025f
                val magMaxZ = socketZ + halfD * cos(upperRad).toFloat() + (upperLen * 0.5f) * sin(upperRad).toFloat()
                MagSocketSpec(
                    socketY = socketY,
                    socketZ = socketZ,
                    magTopY = socketY,
                    magBottomY = bottomY,
                    magMaxZ = magMaxZ,
                    upperRecMinY = 0.014f,
                    trigGuardMinZ = -0.010f
                )
            }
        }
    }

    /**
     * Multi-part realistic tactical firearm assembly differentiated per WeaponClass and attachments.
     */
    fun buildWeaponViewParts(
        weaponClass: WeaponClass,
        barrelLengthM: Float,
        hasOptic: Boolean,
        hasLaser: Boolean,
        hasLight: Boolean,
        hasSuppressor: Boolean,
        hasGrip: Boolean,
        hasStockAttach: Boolean,
        hasExtendedMag: Boolean,
        opticRailOffset: Float = 0f,
        stockPullOffset: Float = 0f
    ): WeaponViewParts {
        val recv = MeshBuilder()
        val steel = MeshBuilder()
        val poly = MeshBuilder()
        val optic = MeshBuilder()
        val acc = MeshBuilder()

        val oz = -0.015f + opticRailOffset.coerceIn(-0.05f, 0.05f)
        val pull = stockPullOffset.coerceIn(-0.04f, 0.04f)

        when (weaponClass) {
            WeaponClass.PISTOL -> {
                // Chamfered slide with cocking serrations + exposed steel barrel hood & crown
                recv.addChamferedBeamZ(0f, 0.036f, -0.145f, 0.085f, 0.0165f, 0.0175f, 0.0045f)
                for (sz in floatArrayOf(0.052f, 0.062f, 0.072f, -0.108f, -0.118f)) {
                    recv.addBox(0f, 0.036f, sz, 0.035f, 0.022f, 0.004f)
                }
                poly.addChamferedBox(0f, 0.013f, -0.030f, 0.030f, 0.020f, 0.185f, 0.004f)
                poly.addAngledBox(0f, -0.046f, 0.058f, 0.028f, 0.106f, 0.042f, -18f)
                poly.addBox(0f, -0.096f, 0.073f, 0.033f, 0.012f, 0.046f)
                if (hasExtendedMag) {
                    poly.addAngledBox(0f, -0.116f, 0.080f, 0.026f, 0.040f, 0.038f, -18f)
                    steel.addBox(0f, -0.136f, 0.086f, 0.030f, 0.010f, 0.042f)
                }
                // Undercut trigger guard + trigger + beaver tail
                poly.addBox(0f, -0.012f, 0.014f, 0.013f, 0.006f, 0.042f)
                poly.addBox(0f, 0.001f, -0.004f, 0.013f, 0.022f, 0.006f)
                steel.addCylinderZ(0f, 0.036f, -0.162f, 0.020f, 0.0085f, 10)
                steel.addBox(0.012f, 0.039f, -0.024f, 0.006f, 0.013f, 0.042f)
                // Iron sights
                steel.addBox(0f, 0.056f, 0.072f, 0.018f, 0.007f, 0.010f)
                steel.addBox(0f, 0.056f, -0.132f, 0.004f, 0.007f, 0.010f)
                if (hasSuppressor) {
                    steel.addCylinderZ(0f, 0.036f, -0.320f, -0.158f, 0.017f, 12)
                }
                if (hasLight) {
                    acc.addCylinderZ(0f, 0.004f, -0.155f, -0.085f, 0.013f, 10)
                    acc.addBox(0f, 0.012f, -0.115f, 0.022f, 0.014f, 0.036f)
                }
                if (hasOptic) {
                    val pOz = -0.005f + opticRailOffset.coerceIn(-0.03f, 0.03f)
                    optic.addBox(0f, 0.057f, pOz, 0.026f, 0.007f, 0.042f)
                    optic.addBox(-0.011f, 0.070f, pOz, 0.004f, 0.020f, 0.036f)
                    optic.addBox(0.011f, 0.070f, pOz, 0.004f, 0.020f, 0.036f)
                    optic.addBox(0f, 0.079f, pOz, 0.026f, 0.004f, 0.036f)
                }
            }

            WeaponClass.REVOLVER -> {
                // Ribbed underlug barrel + rotating 6-chamber fluted cylinder + hammer + swept grip
                recv.addChamferedBeamZ(0f, 0.026f, -0.045f, 0.065f, 0.015f, 0.024f, 0.004f)
                recv.addChamferedBeamZ(0f, 0.040f, -0.185f, -0.040f, 0.011f, 0.016f, 0.003f)
                steel.addCylinderZ(0f, 0.044f, -0.192f, 0.010f, 0.009f, 12)
                // Fluted 6-shot cylinder
                steel.addCylinderZ(0f, 0.026f, -0.038f, 0.018f, 0.021f, 12)
                for (cIdx in 0 until 6) {
                    val ang = Math.toRadians(cIdx * 60.0)
                    steel.addCylinderZ(cos(ang).toFloat() * 0.016f, 0.026f + sin(ang).toFloat() * 0.016f, -0.039f, 0.019f, 0.007f, 6)
                }
                steel.addAngledBox(0f, 0.046f, 0.068f, 0.008f, 0.018f, 0.014f, -35f) // hammer spur
                poly.addAngledBox(0f, -0.042f, 0.062f, 0.027f, 0.100f, 0.040f, -24f)
                poly.addBox(0f, -0.012f, 0.010f, 0.012f, 0.006f, 0.044f)
            }

            WeaponClass.CED -> {
                recv.addChamferedBeamZ(0f, 0.030f, -0.125f, 0.075f, 0.018f, 0.022f, 0.006f)
                poly.addBox(0f, 0.028f, -0.135f, 0.034f, 0.038f, 0.030f) // Twin dart bay
                poly.addAngledBox(0f, -0.042f, 0.056f, 0.028f, 0.098f, 0.040f, -18f)
                steel.addBox(0f, 0.054f, -0.04f, 0.016f, 0.006f, 0.055f)
            }

            WeaponClass.BATON -> {
                poly.addCylinderZ(0f, 0.020f, -0.06f, 0.14f, 0.016f, 12)
                steel.addCylinderZ(0f, 0.020f, -0.07f, -0.06f, 0.022f, 12)
                steel.addCylinderZ(0f, 0.020f, -0.28f, -0.07f, 0.012f, 10)
                steel.addCylinderZ(0f, 0.020f, -0.48f, -0.28f, 0.009f, 10)
            }

            WeaponClass.SMG -> {
                // Compact beveled SMG upper + flared polymer lower + railed handguard + PDW collapsible stock + stick mag
                val hgLen = (barrelLengthM * 0.62f).coerceIn(0.10f, 0.18f)
                val muzzleZ = -0.105f - barrelLengthM
                recv.addChamferedBeamZ(0f, 0.036f, -0.105f, 0.095f, 0.021f, 0.021f, 0.006f)
                poly.addChamferedBeamZ(0f, 0.008f, -0.085f, 0.090f, 0.020f, 0.017f, 0.005f)
                recv.addChamferedBeamZ(0f, 0.030f, -0.105f - hgLen, -0.105f, 0.020f, 0.022f, 0.006f)
                // Side cocking handle
                steel.addBox(-0.026f, 0.044f, -0.115f - hgLen * 0.5f, 0.016f, 0.008f, 0.010f)
                steel.addCylinderZ(0f, 0.034f, muzzleZ, -0.100f, 0.010f, 12)
                steel.addCylinderZ(0f, 0.034f, muzzleZ - 0.028f, muzzleZ + 0.004f, 0.013f, 10)
                steel.addBox(0.016f, 0.036f, -0.010f, 0.007f, 0.016f, 0.052f)
                // Picatinny top rail
                var rz = 0.080f
                val rEnd = -0.095f - hgLen * 0.85f
                while (rz > rEnd) {
                    steel.addBox(0f, 0.059f, rz, 0.022f, 0.008f, 0.013f)
                    rz -= 0.022f
                }
                if (hasSuppressor) steel.addCylinderZ(0f, 0.034f, muzzleZ - 0.165f, muzzleZ - 0.012f, 0.019f, 14)

                // Flared SMG magwell collar + properly seated curved stick mag (strictly ahead of trigger guard)
                poly.addAngledBox(0f, -0.052f, 0.058f, 0.030f, 0.102f, 0.040f, -20f)
                poly.addBox(0f, -0.022f, 0.010f, 0.015f, 0.006f, 0.050f)
                poly.addChamferedBox(0f, -0.010f, -0.048f, 0.032f, 0.028f, 0.046f, 0.004f)
                val smgSock = computeMagSocketSpec(WeaponClass.SMG, hasExtendedMag)
                val smgUpperLen = 0.062f
                val smgLowerLen = if (hasExtendedMag) 0.122f else 0.072f
                val uRad = Math.toRadians(4.0)
                val lRad = Math.toRadians(15.0)
                val uCy = smgSock.socketY - (smgUpperLen * 0.5f) * cos(uRad).toFloat()
                val uCz = smgSock.socketZ - (smgUpperLen * 0.5f) * sin(uRad).toFloat()
                val jY = smgSock.socketY - smgUpperLen * cos(uRad).toFloat()
                val jZ = smgSock.socketZ - smgUpperLen * sin(uRad).toFloat()
                val lCy = jY - (smgLowerLen * 0.5f) * cos(lRad).toFloat()
                val lCz = jZ - (smgLowerLen * 0.5f) * sin(lRad).toFloat()
                poly.addAngledBox(0f, uCy, uCz, 0.021f, smgUpperLen, 0.034f, 4f)
                poly.addAngledBox(0f, lCy, lCz, 0.021f, smgLowerLen, 0.034f, 15f)
                val baseY = jY - smgLowerLen * cos(lRad).toFloat()
                val baseZ = jZ - smgLowerLen * sin(lRad).toFloat()
                steel.addAngledBox(0f, baseY - 0.003f, baseZ - 0.001f, 0.024f, 0.010f, 0.038f, 15f)

                // Twin steel PDW telescoping stock struts + rubberized buttpad
                steel.addCylinderZ(-0.022f, 0.024f, 0.085f, 0.255f + pull, 0.0055f, 8)
                steel.addCylinderZ(0.022f, 0.024f, 0.085f, 0.255f + pull, 0.0055f, 8)
                poly.addChamferedBox(0f, 0.006f, 0.265f + pull, 0.048f, 0.105f, 0.026f, 0.006f)
                if (hasStockAttach) {
                    poly.addAngledBox(0f, 0.036f, 0.195f + pull, 0.032f, 0.022f, 0.115f, 4f)
                }
            }

            WeaponClass.SHOTGUN -> {
                // Machined alloy shotgun receiver + barrel + full underbarrel magazine tube + ribbed pump forend + side shell saddle
                val muzzleZ = -0.115f - barrelLengthM
                val tubeZ = muzzleZ + 0.05f
                recv.addChamferedBeamZ(0f, 0.034f, -0.115f, 0.105f, 0.024f, 0.028f, 0.009f)
                steel.addCylinderZ(0f, 0.044f, muzzleZ, -0.110f, 0.0135f, 14) // 12ga barrel
                steel.addCylinderZ(0f, 0.016f, tubeZ, -0.110f, 0.012f, 12)     // underbarrel mag tube
                steel.addBox(0f, 0.028f, tubeZ + 0.04f, 0.028f, 0.042f, 0.018f) // barrel clamp
                steel.addBox(0.019f, 0.036f, -0.010f, 0.007f, 0.018f, 0.066f) // ejection port
                // Ribbed pump forend
                poly.addChamferedBeamZ(0f, 0.016f, -0.31f, -0.15f, 0.022f, 0.022f, 0.007f)
                for (rib in 0..4) {
                    poly.addBox(0f, 0.015f, -0.17f - rib * 0.028f, 0.048f, 0.036f, 0.010f)
                }
                // Side saddle + red shells on left receiver
                poly.addBox(-0.026f, 0.030f, -0.015f, 0.008f, 0.036f, 0.11f)
                for (sh in -1..2) {
                    acc.addCylinder(-0.028f, 0.012f, -0.025f + sh * 0.025f, 0.0085f, 0.042f, 8)
                }
                // Shotgun tactical stock & pistol grip
                poly.addAngledBox(0f, -0.050f, 0.072f, 0.032f, 0.104f, 0.042f, -24f)
                poly.addAngledBox(0f, 0.010f, 0.215f + pull, 0.036f, 0.068f, 0.185f, 10f)
                poly.addBox(0f, -0.014f, 0.305f + pull, 0.040f, 0.122f, 0.024f)
                if (hasOptic) steel.addBox(0f, 0.064f, -0.01f, 0.022f, 0.008f, 0.12f)
            }

            WeaponClass.LMG -> {
                // Heavy LMG feed-tray receiver + perforated barrel shroud + box mag + folded bipod + carry handle
                val hgLen = (barrelLengthM * 0.68f).coerceIn(0.20f, 0.32f)
                val muzzleZ = -0.135f - barrelLengthM
                recv.addChamferedBeamZ(0f, 0.036f, -0.135f, 0.120f, 0.032f, 0.030f, 0.008f)
                recv.addChamferedBeamZ(0f, 0.028f, -0.135f - hgLen, -0.135f, 0.028f, 0.027f, 0.007f)
                // Perforated cooling slots
                for (slot in 0..4) {
                    steel.addBox(0f, 0.034f, -0.17f - slot * 0.046f, 0.060f, 0.014f, 0.020f)
                }
                steel.addCylinderZ(0f, 0.038f, muzzleZ, -0.130f, 0.013f, 12)
                steel.addCylinderZ(0f, 0.018f, -0.135f - hgLen * 0.85f, -0.135f, 0.008f, 10)
                steel.addCylinderZ(0f, 0.038f, muzzleZ - 0.048f, muzzleZ + 0.004f, 0.017f, 10)
                // Carry handle bar + folded bipod legs
                steel.addAngledBox(0.024f, 0.072f, -0.18f, 0.014f, 0.018f, 0.13f, 0f)
                steel.addCylinderZ(-0.028f, -0.012f, -0.135f - hgLen - 0.04f, -0.145f - hgLen + 0.18f, 0.0075f, 8)
                steel.addCylinderZ(0.028f, -0.012f, -0.135f - hgLen - 0.04f, -0.145f - hgLen + 0.18f, 0.0075f, 8)
                // 100rd polymer box magazine + heavy clubfoot stock
                poly.addChamferedBox(0f, -0.066f, -0.020f, 0.088f, 0.132f, 0.095f, 0.012f)
                poly.addAngledBox(0f, -0.056f, 0.074f, 0.034f, 0.108f, 0.044f, -20f)
                poly.addChamferedBox(0f, 0.015f, 0.235f + pull, 0.044f, 0.088f, 0.190f, 0.010f)
                var rz = 0.095f
                while (rz > -0.125f) {
                    steel.addBox(0f, 0.068f, rz, 0.024f, 0.008f, 0.014f)
                    rz -= 0.024f
                }
            }

            else -> {
                // CARBINE, BATTLE_RIFLE, MARKSMAN, GEL_LAUNCHER
                val isHeavyRifle = weaponClass == WeaponClass.BATTLE_RIFLE || weaponClass == WeaponClass.MARKSMAN
                val recHalfW = if (isHeavyRifle) 0.025f else 0.023f
                val hgLen = (barrelLengthM * 0.66f).coerceIn(0.14f, 0.34f)
                val muzzleZ = -0.125f - barrelLengthM

                recv.addChamferedBeamZ(0f, 0.036f, -0.125f, 0.115f, recHalfW, 0.022f, 0.007f)
                recv.addChamferedBeamZ(0f, 0.006f, -0.095f, 0.105f, recHalfW - 0.002f, 0.018f, 0.005f)
                recv.addChamferedBox(0f, -0.016f, -0.050f, 0.038f, 0.034f, 0.062f, 0.005f)
                recv.addCylinderZ(0.023f, 0.032f, 0.030f, 0.068f, 0.006f, 8) // Forward assist
                recv.addChamferedBeamZ(0f, 0.032f, -0.125f - hgLen, -0.125f, 0.022f, 0.024f, 0.007f)

                // Segmented Picatinny rail
                var rz = 0.095f
                val rEnd = -0.115f - hgLen * 0.90f
                while (rz > rEnd) {
                    steel.addBox(0f, 0.061f, rz, 0.024f, 0.009f, 0.014f)
                    rz -= 0.024f
                }

                // Heavy match/carbine barrel, gas block, flash hider / muzzle brake, bolt & T-handle
                val barrelRad = if (weaponClass == WeaponClass.GEL_LAUNCHER) 0.019f else if (isHeavyRifle) 0.0125f else 0.0108f
                steel.addCylinderZ(0f, 0.034f, muzzleZ, -0.120f, barrelRad, 12)
                steel.addCylinderZ(0f, 0.048f, -0.125f - hgLen * 0.72f, -0.125f, 0.0052f, 8)
                steel.addCylinderZ(0f, 0.034f, muzzleZ - 0.044f, muzzleZ + 0.004f, barrelRad + 0.0035f, 10)
                steel.addBox(0.018f, 0.036f, -0.018f, 0.008f, 0.018f, 0.068f)
                steel.addBox(0f, 0.052f, 0.124f, 0.042f, 0.012f, 0.018f)
                if (hasSuppressor) steel.addCylinderZ(0f, 0.034f, muzzleZ - 0.180f, muzzleZ - 0.015f, 0.020f, 14)

                // Grip + flush magwell-seated STANAG or straight 7.62 magazine (strictly ahead of trigger guard)
                poly.addAngledBox(0f, -0.054f, 0.068f, 0.032f, 0.106f, 0.042f, -21f)
                poly.addBox(0f, -0.025f, 0.018f, 0.016f, 0.007f, 0.056f)
                val rSock = computeMagSocketSpec(weaponClass, hasExtendedMag)
                val uLen = 0.064f
                val lLen = if (hasExtendedMag) 0.122f else if (isHeavyRifle) 0.060f else 0.072f
                val uDeg = if (isHeavyRifle) 3f else 4f
                val lDeg = if (isHeavyRifle) 6f else 13f
                val uRad = Math.toRadians(uDeg.toDouble())
                val lRad = Math.toRadians(lDeg.toDouble())
                val uCy = rSock.socketY - (uLen * 0.5f) * cos(uRad).toFloat()
                val uCz = rSock.socketZ - (uLen * 0.5f) * sin(uRad).toFloat()
                val jY = rSock.socketY - uLen * cos(uRad).toFloat()
                val jZ = rSock.socketZ - uLen * sin(uRad).toFloat()
                val lCy = jY - (lLen * 0.5f) * cos(lRad).toFloat()
                val lCz = jZ - (lLen * 0.5f) * sin(lRad).toFloat()
                poly.addAngledBox(0f, uCy, uCz, 0.026f, uLen, 0.050f, uDeg)
                poly.addAngledBox(0f, lCy, lCz, 0.026f, lLen, 0.050f, lDeg)
                val baseY = jY - lLen * cos(lRad).toFloat()
                val baseZ = jZ - lLen * sin(lRad).toFloat()
                steel.addAngledBox(0f, baseY - 0.003f, baseZ - 0.001f, 0.029f, 0.010f, 0.054f, lDeg)

                // Buffer tube + SOPMOD / precision stock
                steel.addCylinderZ(0f, 0.030f, 0.112f, 0.255f, 0.016f, 10)
                val cheekH = if (weaponClass == WeaponClass.MARKSMAN) 0.028f else 0.018f
                poly.addAngledBox(0f, 0.022f, 0.235f + pull, 0.038f, 0.058f, 0.155f, 6f)
                poly.addBox(0f, -0.004f, 0.308f + pull, 0.042f, 0.118f, 0.024f)
                poly.addBox(0f, 0.052f, 0.230f + pull, 0.044f, cheekH, 0.112f)

                if (weaponClass == WeaponClass.MARKSMAN) {
                    // Folded precision bipod legs
                    steel.addCylinderZ(-0.024f, -0.002f, muzzleZ + 0.08f, -0.125f - hgLen + 0.12f, 0.0065f, 8)
                    steel.addCylinderZ(0.024f, -0.002f, muzzleZ + 0.08f, -0.125f - hgLen + 0.12f, 0.0065f, 8)
                }
            }
        }

        // Common long-gun rail optics, PEQ laser box, tactical weapon light, vertical grip
        val isCompactSidearm = weaponClass == WeaponClass.PISTOL || weaponClass == WeaponClass.REVOLVER ||
            weaponClass == WeaponClass.CED || weaponClass == WeaponClass.BATON
        if (!isCompactSidearm) {
            if (hasGrip) {
                poly.addAngledBox(0f, -0.036f, -0.205f, 0.028f, 0.088f, 0.030f, -8f)
            }
            if (hasOptic) {
                optic.addChamferedBox(0f, 0.072f, oz, 0.034f, 0.014f, 0.076f, 0.004f)
                optic.addBox(-0.016f, 0.092f, oz, 0.006f, 0.034f, 0.064f)
                optic.addBox(0.016f, 0.092f, oz, 0.006f, 0.034f, 0.064f)
                optic.addBox(0f, 0.108f, oz, 0.038f, 0.006f, 0.064f)
                if (weaponClass == WeaponClass.MARKSMAN || weaponClass == WeaponClass.BATTLE_RIFLE) {
                    optic.addCylinderZ(0f, 0.094f, oz - 0.075f, oz + 0.070f, 0.016f, 12)
                }
            }
            if (hasLaser) {
                acc.addChamferedBox(0f, 0.066f, -0.22f, 0.044f, 0.022f, 0.072f, 0.005f)
            }
            if (hasLight) {
                acc.addCylinderZ(0.030f, 0.032f, -0.285f, -0.180f, 0.012f, 10)
                acc.addBox(0.020f, 0.032f, -0.22f, 0.016f, 0.016f, 0.036f)
            }
        }

        return WeaponViewParts(
            receiverGunmetal = recv.buildGlMesh(),
            steelBarrelAndBolt = steel.buildGlMesh(),
            polymerFurniture = poly.buildGlMesh(),
            opticHousing = optic.buildGlMesh(),
            railAccessories = acc.buildGlMesh()
        )
    }

    fun buildWeaponViewMesh(barrelLengthM: Float, hasOptic: Boolean, hasSuppressor: Boolean, hasGrip: Boolean, hasExtendedMag: Boolean): GlMesh {
        val b = MeshBuilder()
        b.addChamferedBeamZ(0f, 0.032f, -0.125f, 0.115f, 0.023f, 0.028f, 0.007f)
        val hgLen = (barrelLengthM * 0.65f).coerceIn(0.12f, 0.28f)
        b.addChamferedBeamZ(0f, 0.032f, -0.125f - hgLen, -0.125f, 0.022f, 0.024f, 0.007f)
        b.addCylinderZ(0f, 0.034f, -0.125f - barrelLengthM, -0.120f, 0.011f, 12)
        b.addAngledBox(0f, -0.052f, 0.068f, 0.032f, 0.105f, 0.042f, -20f)
        val magH = if (hasExtendedMag) 0.185f else 0.125f
        b.addAngledBox(0f, -0.042f - magH * 0.5f, -0.035f, 0.028f, magH, 0.052f, 12f)
        b.addBox(0f, 0.015f, 0.205f, 0.036f, 0.088f, 0.185f)
        if (hasOptic) {
            b.addBox(0f, 0.072f, 0.0f, 0.038f, 0.014f, 0.080f)
            b.addBox(0f, 0.108f, 0.0f, 0.038f, 0.006f, 0.068f)
        }
        if (hasSuppressor) b.addCylinderZ(0f, 0.034f, -0.29f - barrelLengthM, -0.13f - barrelLengthM, 0.019f, 12)
        if (hasGrip) b.addAngledBox(0f, -0.048f, -0.17f, 0.028f, 0.090f, 0.028f, -8f)
        return b.buildGlMesh()
    }

    data class FirstPersonLeftArmPose(
        val handX: Float,
        val handY: Float,
        val handZ: Float,
        val handYawDeg: Float,
        val handRollDeg: Float,
        val armYawDeg: Float,
        val armPitchDeg: Float
    )

    fun computeFirstPersonLeftArmPose(
        weaponClass: WeaponClass,
        hasGrip: Boolean,
        adsBlend: Float,
        reloadFrac: Float
    ): FirstPersonLeftArmPose {
        val isSidearm = weaponClass == WeaponClass.PISTOL || weaponClass == WeaponClass.REVOLVER || weaponClass == WeaponClass.CED
        val isBaton = weaponClass == WeaponClass.BATON
        val yawMix = adsBlend.coerceIn(0f, 1f)
        return when {
            isBaton -> FirstPersonLeftArmPose(
                handX = -0.15f, handY = -0.07f, handZ = 0.05f,
                handYawDeg = -20f, handRollDeg = 14f,
                armYawDeg = -24f, armPitchDeg = 42f
            )
            reloadFrac > 0.02f -> {
                val (rx, ry, rz, ryaw) = when {
                    reloadFrac < 0.33f -> {
                        val u = reloadFrac / 0.33f
                        floatArrayOf(
                            -0.020f + (-0.036f - -0.020f) * u,
                            -0.028f + (-0.112f - -0.028f) * u,
                            -0.165f + (-0.052f - -0.165f) * u,
                            -20f + (-24f - -20f) * u
                        )
                    }
                    reloadFrac < 0.67f -> {
                        val u = (reloadFrac - 0.33f) / 0.34f
                        floatArrayOf(-0.036f, -0.120f + kotlin.math.sin(u * 3.14159f) * 0.040f, -0.045f, -24f)
                    }
                    else -> {
                        val u = (reloadFrac - 0.67f) / 0.33f
                        floatArrayOf(
                            -0.036f + (-0.020f - -0.036f) * u,
                            -0.080f + (-0.028f - -0.080f) * u,
                            -0.045f + (-0.165f - -0.045f) * u,
                            -24f + (-20f - -24f) * u
                        )
                    }
                }
                FirstPersonLeftArmPose(
                    handX = rx, handY = ry, handZ = rz,
                    handYawDeg = ryaw, handRollDeg = 16f,
                    armYawDeg = ryaw - 4f, armPitchDeg = 41f
                )
            }
            isSidearm -> FirstPersonLeftArmPose(
                handX = -0.024f, handY = -0.054f, handZ = 0.024f,
                handYawDeg = -18f, handRollDeg = 18f,
                armYawDeg = -26f + yawMix * 5f, armPitchDeg = 40f
            )
            weaponClass == WeaponClass.SHOTGUN -> FirstPersonLeftArmPose(
                handX = -0.020f, handY = -0.026f, handZ = -0.185f,
                handYawDeg = -16f, handRollDeg = 14f,
                armYawDeg = -25f + yawMix * 6f, armPitchDeg = 40f
            )
            else -> FirstPersonLeftArmPose(
                handX = -0.020f,
                handY = if (hasGrip) -0.042f else -0.025f,
                handZ = -0.162f,
                handYawDeg = -16f,
                handRollDeg = 14f,
                armYawDeg = -26f + yawMix * 6f,
                armPitchDeg = 40f
            )
        }
    }

    fun populateFirstPersonArmSleeveGeometry(b: MeshBuilder, isLeft: Boolean) {
        val xSign = if (isLeft) -1f else 1f
        if (isLeft) {
            // Compact anatomical tactical forearm (~0.18m sleeve cuff + rolled ripstop cuff fold + lower elbow taper)
            b.addCylinderZ(0f, 0f, -0.010f, 0.175f, 0.041f, 14)
            b.addCylinderZ(xSign * 0.004f, -0.003f, 0.145f, 0.195f, 0.049f, 14) // Rolled ripstop cuff fold
            b.addChamferedBox(xSign * 0.008f, -0.036f, 0.165f, 0.058f, 0.026f, 0.068f, 0.007f) // Cuff Velcro tab
            b.addCylinderZ(xSign * 0.008f, -0.006f, 0.185f, 0.340f, 0.051f, 12) // Lower forearm offscreen continuity
        } else {
            b.addCylinderZ(0f, 0f, -0.015f, 0.22f, 0.046f, 12)
            b.addCylinderZ(xSign * 0.010f, -0.005f, 0.20f, 0.27f, 0.056f, 12)
            b.addCylinderZ(xSign * 0.016f, -0.010f, 0.25f, 0.44f, 0.058f, 12)
            b.addCylinderZ(0f, 0f, -0.026f, 0.020f, 0.050f, 12)
            b.addChamferedBox(xSign * 0.010f, -0.042f, 0.22f, 0.068f, 0.032f, 0.082f, 0.008f)
        }
    }

    fun buildFirstPersonArmSleeveMesh(isLeft: Boolean): GlMesh =
        MeshBuilder().apply { populateFirstPersonArmSleeveGeometry(this, isLeft) }.buildGlMesh()

    fun populateFirstPersonGlovedHandGeometry(b: MeshBuilder, isLeft: Boolean) {
        if (isLeft) {
            // Left support glove cupping bottom & left cheek of handguard/foregrip
            b.addChamferedBox(-0.016f, -0.002f, -0.008f, 0.034f, 0.064f, 0.084f, 0.010f) // Left knuckle/palm cheek
            b.addChamferedBox(0.004f, -0.024f, -0.014f, 0.058f, 0.024f, 0.076f, 0.008f)  // Palm cradle under rail
            b.addChamferedBox(-0.028f, 0.008f, -0.020f, 0.016f, 0.036f, 0.048f, 0.005f) // Armored knuckle guard
            // Thumb wrapping upward/forward along left upper edge of M-LOK rail
            b.addAngledBox(-0.014f, 0.034f, -0.042f, 0.022f, 0.020f, 0.054f, -12f)
            // Four articulated gloved fingers wrapping under & up the right side of the forend
            for (f in 0 until 4) {
                val fz = -0.004f - f * 0.017f
                b.addAngledBox(0.028f, -0.018f, fz, 0.034f, 0.016f, 0.014f, 18f)
                b.addAngledBox(0.042f, 0.006f, fz, 0.018f, 0.034f, 0.013f, -8f)
            }
        } else {
            b.addChamferedBox(0f, 0f, 0f, 0.076f, 0.038f, 0.086f, 0.011f)
            b.addChamferedBox(0f, 0.021f, -0.022f, 0.070f, 0.013f, 0.028f, 0.004f)
            b.addAngledBox(-0.044f, 0.012f, -0.034f, 0.021f, 0.022f, 0.054f, -14f)
            for (f in 0 until 4) {
                val fx = -0.027f + f * 0.018f
                b.addAngledBox(fx, -0.012f, -0.058f, 0.014f, 0.018f, 0.044f, 36f)
                b.addAngledBox(fx, -0.036f, -0.068f, 0.013f, 0.016f, 0.036f, 76f)
            }
        }
    }

    fun buildFirstPersonGlovedHandMesh(isLeft: Boolean): GlMesh =
        MeshBuilder().apply { populateFirstPersonGlovedHandGeometry(this, isLeft) }.buildGlMesh()

    fun populateTacticalWatchGeometry(b: MeshBuilder) {
        b.addCylinderZ(0f, 0f, -0.012f, 0.012f, 0.045f, 12)
        b.addChamferedBox(0f, 0.044f, 0f, 0.036f, 0.012f, 0.038f, 0.004f)
    }

    fun buildTacticalWatchMesh(): GlMesh =
        MeshBuilder().apply { populateTacticalWatchGeometry(this) }.buildGlMesh()

    fun populateGrenadeGeometry(b: MeshBuilder, type: String) {
        when (type) {
            "FRAG" -> {
                b.addSphere(0f, 0f, 0f, 0.044f, 0.052f, 0.044f, 6, 10)
                b.addCylinder(0f, 0.044f, 0f, 0.016f, 0.026f, 8)
                b.addChamferedBox(0.020f, 0.028f, 0f, 0.012f, 0.055f, 0.016f, 0.003f)
            }
            "BREACH" -> {
                b.addChamferedBox(0f, 0f, 0f, 0.14f, 0.042f, 0.095f, 0.008f)
                b.addCylinder(0f, 0.022f, 0f, 0.014f, 0.028f, 8)
            }
            else -> {
                b.addCylinder(0f, -0.055f, 0f, 0.028f, 0.115f, 10)
                b.addCylinder(0f, 0.055f, 0f, 0.018f, 0.022f, 8)
                b.addChamferedBox(0.024f, 0.020f, 0f, 0.010f, 0.068f, 0.016f, 0.003f)
            }
        }
    }

    fun buildGrenadeMesh(type: String): GlMesh =
        MeshBuilder().apply { populateGrenadeGeometry(this, type) }.buildGlMesh()

    fun populateGibGeometry(b: MeshBuilder, isArm: Boolean) {
        val r = if (isArm) 0.048f else 0.068f
        val len = if (isArm) 0.34f else 0.44f
        b.addTaperedCylinder(0f, 0f, 0f, r * 0.85f, r, len, 10)
        b.addSphere(0f, len, 0f, r * 0.95f, 0.03f, r * 0.95f, 4, 8)
    }

    fun buildGibMesh(isArm: Boolean): GlMesh =
        MeshBuilder().apply { populateGibGeometry(this, isArm) }.buildGlMesh()

    fun populateWoundStumpCapGeometry(b: MeshBuilder) {
        b.addSphere(0f, 0f, 0f, 0.056f, 0.040f, 0.056f, 5, 8)
    }

    fun buildWoundStumpCapMesh(): GlMesh =
        MeshBuilder().apply { populateWoundStumpCapGeometry(this) }.buildGlMesh()

    fun buildVolumetricConeMesh(): GlMesh =
        MeshBuilder().apply { addConeShellZ(0f, -1f, 0.03f, 0.36f, 12) }.buildGlMesh()

    val hairPalette: IntArray = intArrayOf(
        0xFF1A1614.toInt(), // Jet black
        0xFF3A271D.toInt(), // Espresso brown
        0xFF5A3E28.toInt(), // Chestnut brown
        0xFF28272B.toInt(), // Charcoal slate
        0xFF6B5335.toInt(), // Dark sandy blonde
        0xFF746E66.toInt(), // Salt & pepper steel
        0xFF4C261B.toInt()  // Dark auburn
    )

    private fun fnvHash32(seed: String, mix: Int = 0): Int {
        var h = (0x811C9DC5.toInt()) xor mix
        for (ch in seed) {
            h = h xor ch.code
            h *= 0x01000193
        }
        return h ushr 1
    }

    fun isLikelyFemaleName(name: String): Boolean {
        val n = name.lowercase()
        return n.contains("female") || n.contains("woman") ||
            n.contains("whitfield") || n.contains("ellery") ||
            n.contains("priya") || n.contains("elena") ||
            n.contains("clara") || n.contains("renee") ||
            n.contains("maria") || n.contains("sonia") ||
            n.contains("nurse") || n.contains("waitress") ||
            n.contains("hostess") || n.contains("daughter")
    }

    fun hairIdxToMeshIdx(hairIdx: Int): Int = when (hairIdx.mod(8)) {
        0 -> 0 // Buzz
        1 -> 0 // Short Crop
        2 -> 2 // Fade
        3 -> 1 // Side Part
        4, 5 -> 3 // Low / High Bun
        6 -> 4 // Curly Crop
        else -> -1 // Shaved
    }

    fun facialHairIdxToMeshIdx(facialHairIdx: Int): Int = when (facialHairIdx.mod(6)) {
        0 -> -1 // Clean shaven
        1 -> 0  // Stubble
        2 -> 3  // Short Beard
        3 -> 1  // Goatee
        4 -> 2  // Mustache
        else -> 3 // Full Beard
    }

    fun resolveAppearanceVisualProfile(
        ap: OperatorAppearance,
        seedHint: String = ap.customName,
        isFemale: Boolean = isLikelyFemaleName(ap.customName)
    ): CharacterVisualProfile {
        val skin = GearDB.skinTones[ap.skinToneIdx.mod(GearDB.skinTones.size)]
        val eye = GearDB.eyeColors[ap.eyeColorIdx.mod(GearDB.eyeColors.size)]
        val hHash = fnvHash32(seedHint, 17)
        val hairCol = hairPalette[hHash % hairPalette.size]
        val hairMesh = hairIdxToMeshIdx(ap.hairIdx)
        val rawBeard = facialHairIdxToMeshIdx(ap.facialHairIdx)
        val facialHair = if (isFemale) -1 else rawBeard

        val fullVisor = ap.helmetId == "helm_full_face" || ap.maskId == "mask_visor_seal"
        val hasHelmet = ap.helmetId != "helm_none"
        val headwear = when {
            fullVisor -> HeadwearMode.HELMET_FULL_VISOR
            hasHelmet && ap.maskId == "mask_balaclava" -> HeadwearMode.HELMET_BALACLAVA
            hasHelmet && (ap.maskId == "mask_half_wrap" || ap.maskId == "mask_gaiter" || ap.maskId == "mask_fr4_resp") -> HeadwearMode.HELMET_GAITER
            hasHelmet -> HeadwearMode.HELMET_ONLY
            ap.maskId == "mask_balaclava" -> HeadwearMode.BALACLAVA_ONLY
            ap.maskId == "mask_half_wrap" || ap.maskId == "mask_gaiter" || ap.maskId == "mask_fr4_resp" -> HeadwearMode.LOWER_GAITER_ONLY
            else -> HeadwearMode.TACTICAL_CAP
        }
        val goggles = when {
            fullVisor -> GoggleMode.NONE
            "acc_goggles" in ap.accessoryIds ->
                if (ap.maskId == "mask_balaclava") GoggleMode.OVER_EYES_TINTED else GoggleMode.OVER_EYES_CLEAR
            hasHelmet -> GoggleMode.ON_HELMET_FOREHEAD
            else -> GoggleMode.NONE
        }
        val maskHex = when (ap.maskId) {
            "mask_gaiter" -> 0xFF39424D.toInt()
            "mask_half_wrap" -> 0xFF283028.toInt()
            "mask_fr4_resp" -> 0xFF1B1F24.toInt()
            else -> 0xFF1F242B.toInt()
        }
        val uni = GearDB.uniforms.firstOrNull { it.id == ap.uniformId }?.primaryColor ?: 0xFF223146.toInt()
        return CharacterVisualProfile(
            skinHex = skin,
            eyeHex = eye,
            hairHex = hairCol,
            hairStyleMeshIdx = hairMesh,
            facialHairMeshIdx = facialHair,
            headwearMode = headwear,
            goggleMode = goggles,
            goggleTintHex = if (goggles == GoggleMode.OVER_EYES_TINTED) 0xFF324150.toInt() else 0xFF9AC5DC.toInt(),
            headgearHex = maskHex,
            helmetHex = 0xFF242B35.toInt(),
            torsoHex = uni,
            pantsHex = 0xFF1D2838.toInt(),
            vestHex = 0xFF2A313C.toInt(),
            build = ap.bodyBuild,
            heightCm = ap.heightCm
        )
    }

    fun resolveRosterVisualProfile(profile: OperatorProfile, overrideAp: OperatorAppearance?): CharacterVisualProfile {
        val isFem = profile.voiceProfile == VoiceProfile.MID_FEMALE || profile.voiceProfile == VoiceProfile.HIGH_FEMALE
        if (overrideAp != null) {
            return resolveAppearanceVisualProfile(overrideAp, profile.id, isFem)
        }
        val (hairIdx, beardIdx, eyeIdx, headwear, goggles, helmetHex, build, ht) = when (profile.id) {
            "reyes" -> SquadPreset(2, 3, 0, HeadwearMode.HELMET_GAITER, GoggleMode.OVER_EYES_CLEAR, 0xFF252D38.toInt(), "standard", 182)
            "okafor" -> SquadPreset(0, 5, 0, HeadwearMode.HELMET_ONLY, GoggleMode.ON_HELMET_FOREHEAD, 0xFF222831.toInt(), "heavy", 186)
            "steven" -> SquadPreset(3, 1, 1, HeadwearMode.TACTICAL_CAP, GoggleMode.OVER_EYES_TINTED, 0xFF2B322C.toInt(), "lean", 180)
            "whitfield" -> SquadPreset(4, 0, 2, HeadwearMode.HELMET_ONLY, GoggleMode.ON_HELMET_FOREHEAD, 0xFF26303D.toInt(), "lean", 173)
            "wiper" -> SquadPreset(7, 4, 4, HeadwearMode.HELMET_BALACLAVA, GoggleMode.OVER_EYES_CLEAR, 0xFF20252C.toInt(), "standard", 178)
            "carvajal" -> SquadPreset(1, 3, 3, HeadwearMode.HELMET_ONLY, GoggleMode.ON_HELMET_FOREHEAD, 0xFF2A3039.toInt(), "standard", 179)
            "ellery" -> SquadPreset(5, 0, 1, HeadwearMode.HELMET_GAITER, GoggleMode.ON_HELMET_FOREHEAD, 0xFF242B35.toInt(), "heavy", 176)
            else -> SquadPreset(6, 0, 2, HeadwearMode.BALACLAVA_ONLY, GoggleMode.OVER_EYES_TINTED, 0xFF282F38.toInt(), "lean", 177)
        }
        val hairCols = intArrayOf(0xFF1B1613.toInt(), 0xFF181412.toInt(), 0xFF5A3E28.toInt(), 0xFF3A271D.toInt(), 0xFF746E66.toInt(), 0xFF28272B.toInt(), 0xFF4C261B.toInt(), 0xFF6B5335.toInt())
        val hIdx = RosterDB_indexHint(profile.id) % hairCols.size
        return CharacterVisualProfile(
            skinHex = GearDB.skinTones[profile.skinToneIdx.coerceIn(0, GearDB.skinTones.lastIndex)],
            eyeHex = GearDB.eyeColors[eyeIdx % GearDB.eyeColors.size],
            hairHex = hairCols[hIdx],
            hairStyleMeshIdx = hairIdxToMeshIdx(hairIdx),
            facialHairMeshIdx = if (isFem) -1 else facialHairIdxToMeshIdx(beardIdx),
            headwearMode = headwear,
            goggleMode = goggles,
            goggleTintHex = if (goggles == GoggleMode.OVER_EYES_TINTED) 0xFF334452.toInt() else 0xFF9EC7DD.toInt(),
            headgearHex = when (headwear) {
                HeadwearMode.HELMET_GAITER -> 0xFF2E3742.toInt()
                HeadwearMode.BALACLAVA_ONLY -> 0xFF222831.toInt()
                else -> 0xFF1F242B.toInt()
            },
            helmetHex = helmetHex,
            torsoHex = 0xFF243349.toInt(),
            pantsHex = 0xFF1F2C3F.toInt(),
            vestHex = 0xFF2D3642.toInt(),
            build = build,
            heightCm = ht
        )
    }

    private data class SquadPreset(
        val hairIdx: Int,
        val beardIdx: Int,
        val eyeIdx: Int,
        val headwear: HeadwearMode,
        val goggles: GoggleMode,
        val helmetHex: Int,
        val build: String,
        val heightCm: Int
    )

    private fun RosterDB_indexHint(id: String): Int = when (id) {
        "reyes" -> 0
        "okafor" -> 1
        "steven" -> 2
        "whitfield" -> 3
        "wiper" -> 4
        "carvajal" -> 5
        "ellery" -> 6
        else -> 7
    }

    fun resolveSuspectVisualProfile(
        spawn: ActorSpawnDef,
        missionId: String,
        sIdx: Int
    ): CharacterVisualProfile {
        val key = "$missionId|${spawn.id}|${spawn.displayName}|$sIdx"
        val h1 = fnvHash32(key, 101)
        val h2 = fnvHash32(key, 0x9E3779B9.toInt())
        val h3 = fnvHash32(key, 0x45D9F3B)
        val isFem = isLikelyFemaleName(spawn.displayName)
        val skin = GearDB.skinTones[(h1 + sIdx) % GearDB.skinTones.size]
        val eye = GearDB.eyeColors[(h2 + sIdx) % GearDB.eyeColors.size]
        val hairCol = hairPalette[(h3 + sIdx) % hairPalette.size]

        val rawHair = if (isFem) {
            val femStyles = intArrayOf(1, 3, 3, 4, 2)
            femStyles[h2 % femStyles.size]
        } else {
            val maleStyles = intArrayOf(-1, 0, 1, 2, 3, 4)
            maleStyles[h2 % maleStyles.size]
        }
        val facialHair = if (isFem) -1 else {
            val fh = intArrayOf(-1, 0, 1, 2, 3)
            fh[(h3 ushr 3) % fh.size]
        }
        val headwear = if (spawn.armored) {
            when ((h1 ushr 4) % 4) {
                0 -> HeadwearMode.HELMET_BALACLAVA
                1 -> HeadwearMode.BALACLAVA_ONLY
                2 -> HeadwearMode.HELMET_GAITER
                else -> HeadwearMode.LOWER_GAITER_ONLY
            }
        } else {
            when ((h1 ushr 4) % 5) {
                0, 1 -> HeadwearMode.OPEN_FACE
                2 -> HeadwearMode.TACTICAL_CAP
                3 -> HeadwearMode.LOWER_GAITER_ONLY
                else -> HeadwearMode.BALACLAVA_ONLY
            }
        }
        val goggles = when (headwear) {
            HeadwearMode.HELMET_BALACLAVA, HeadwearMode.HELMET_GAITER -> when ((h2 ushr 5) % 3) {
                0 -> GoggleMode.OVER_EYES_TINTED
                1 -> GoggleMode.OVER_EYES_CLEAR
                else -> GoggleMode.ON_HELMET_FOREHEAD
            }
            HeadwearMode.BALACLAVA_ONLY -> if ((h2 ushr 6) % 3 == 0) GoggleMode.OVER_EYES_TINTED else GoggleMode.NONE
            HeadwearMode.LOWER_GAITER_ONLY, HeadwearMode.TACTICAL_CAP ->
                if ((h2 ushr 7) % 4 == 0) GoggleMode.OVER_EYES_TINTED else GoggleMode.NONE
            else -> GoggleMode.NONE
        }
        val streetShirts = intArrayOf(
            0xFF7B3832.toInt(), // Burgundy flannel
            0xFF394F41.toInt(), // Olive field jacket
            0xFF5E4E3D.toInt(), // Tan workwear coat
            0xFF323944.toInt(), // Charcoal hoodie
            0xFF5A372F.toInt(), // Rust bomber jacket
            0xFF2D3C4E.toInt(), // Navy street parka
            0xFF4B473D.toInt()  // Earth tactical fleece
        )
        val suspectPants = intArrayOf(
            0xFF262E3A.toInt(), // Dark denim
            0xFF2F3338.toInt(), // Charcoal cargo
            0xFF3D3830.toInt(), // Field tan pants
            0xFF222830.toInt()  // Black BDU trousers
        )
        val maskPalette = intArrayOf(
            0xFF1F242B.toInt(), // Charcoal knit
            0xFF273129.toInt(), // Olive drab wrap
            0xFF2D2528.toInt(), // Muted burgundy gaiter
            0xFF252D38.toInt()  // Dark slate wrap
        )
        val build = when {
            spawn.armored && (h3 % 2 == 0) -> "heavy"
            isFem -> "lean"
            (h3 % 5 == 0) -> "heavy"
            (h3 % 5 == 1) -> "lean"
            else -> "standard"
        }
        val heightCm = (if (isFem) 169 else 174) + (h2 % 14)
        return CharacterVisualProfile(
            skinHex = skin,
            eyeHex = eye,
            hairHex = hairCol,
            hairStyleMeshIdx = rawHair,
            facialHairMeshIdx = facialHair,
            headwearMode = headwear,
            goggleMode = goggles,
            goggleTintHex = if ((h1 ushr 8) % 2 == 0) 0xFF343E4B.toInt() else 0xFF7B5B32.toInt(),
            headgearHex = maskPalette[(h2 ushr 3) % maskPalette.size],
            helmetHex = 0xFF2B313A.toInt(),
            torsoHex = if (spawn.armored) 0xFF3B434E.toInt() else streetShirts[(h1 ushr 2) % streetShirts.size],
            pantsHex = suspectPants[(h3 ushr 2) % suspectPants.size],
            vestHex = if (spawn.armored) 0xFF2B313A.toInt() else 0xFF3E3A30.toInt(),
            build = build,
            heightCm = heightCm
        )
    }

    fun resolveCivilianVisualProfile(
        spawn: ActorSpawnDef,
        missionId: String,
        cIdx: Int
    ): CharacterVisualProfile {
        val key = "$missionId|${spawn.id}|${spawn.displayName}|$cIdx"
        val h1 = fnvHash32(key, 313)
        val h2 = fnvHash32(key, 0x517CC1B7)
        val h3 = fnvHash32(key, 0x27D4EB2D)
        val isFem = isLikelyFemaleName(spawn.displayName)
        val skin = GearDB.skinTones[(h1 + cIdx) % GearDB.skinTones.size]
        val eye = GearDB.eyeColors[(h2 + cIdx) % GearDB.eyeColors.size]
        val hairCol = hairPalette[(h3 + cIdx) % hairPalette.size]
        val hairStyle = if (isFem) {
            intArrayOf(1, 3, 3, 4)[h2 % 4]
        } else {
            intArrayOf(0, 1, 2, 4, -1)[h2 % 5]
        }
        val facialHair = if (isFem) -1 else intArrayOf(-1, -1, 0, 1, 2)[h3 % 5]
        val civShirts = intArrayOf(
            0xFF4F6F90.toInt(), 0xFF7D8896.toInt(), 0xFF7B6756.toInt(),
            0xFF5A6D5C.toInt(), 0xFF8C6658.toInt(), 0xFF495464.toInt(), 0xFF6B5C70.toInt()
        )
        val civPants = intArrayOf(0xFF2E3B4D.toInt(), 0xFF3B3630.toInt(), 0xFF2A2F37.toInt())
        val isCapWorker = !isFem && (spawn.displayName.contains("dock", ignoreCase = true) ||
            spawn.displayName.contains("guard", ignoreCase = true) ||
            ((h1 ushr 5) % 6 == 0))
        return CharacterVisualProfile(
            skinHex = skin,
            eyeHex = eye,
            hairHex = hairCol,
            hairStyleMeshIdx = hairStyle,
            facialHairMeshIdx = facialHair,
            headwearMode = if (isCapWorker) HeadwearMode.TACTICAL_CAP else HeadwearMode.OPEN_FACE,
            goggleMode = GoggleMode.NONE,
            headgearHex = 0xFF314054.toInt(),
            torsoHex = if (spawn.roleType == "HOSTAGE") 0xFF527292.toInt() else civShirts[(h1 ushr 2) % civShirts.size],
            pantsHex = civPants[(h2 ushr 2) % civPants.size],
            build = if (isFem) "lean" else "standard",
            heightCm = if (isFem) 168 + (h2 % 8) else 174 + (h2 % 12)
        )
    }
}
