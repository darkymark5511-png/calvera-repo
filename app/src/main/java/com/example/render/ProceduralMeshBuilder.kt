package com.example.render

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.cos
import kotlin.math.sin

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

        // Front (+Z)
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, sx * uvScale, sy * uvScale)
        // Back (-Z)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, sx * uvScale, sy * uvScale)
        // Right (+X)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, sz * uvScale, sy * uvScale)
        // Left (-X)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, sz * uvScale, sy * uvScale)
        // Top (+Y) - outward normal strictly (0, 1, 0)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, sx * uvScale, sz * uvScale)
        // Bottom (-Y) - outward normal strictly (0, -1, 0)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, sx * uvScale, sz * uvScale)
    }

    fun addCylinder(cx: Float, yBottom: Float, cz: Float, radius: Float, height: Float, segments: Int = 12) {
        val yTop = yBottom + height
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2.0 * Math.PI)
            val a1 = ((i + 1).toFloat() / segments) * (2.0 * Math.PI)
            val x0 = cx + cos(a0).toFloat() * radius
            val z0 = cz + sin(a0).toFloat() * radius
            val x1 = cx + cos(a1).toFloat() * radius
            val z1 = cz + sin(a1).toFloat() * radius
            val nx = cos((a0 + a1) * 0.5).toFloat()
            val nz = sin((a0 + a1) * 0.5).toFloat()
            addQuad(x0, yBottom, z0, x1, yBottom, z1, x1, yTop, z1, x0, yTop, z0, nx, 0f, nz, 1f, 1f)
            // Caps
            addTri(cx, yTop, cz, x0, yTop, z0, x1, yTop, z1, 0f, 1f, 0f)
            addTri(cx, yBottom, cz, x1, yBottom, z1, x0, yBottom, z0, 0f, -1f, 0f)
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
                addQuad(x00, y00, z00, x10, y10, z10, x11, y11, z11, x01, y01, z01, nx, ny, nz, 1f, 1f)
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

    fun buildGlMesh(): GlMesh {
        // Expand indexed vertices into direct draw arrays for single-draw compatibility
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
        val bufs = IntArray(3) // 0=vbo, 1=ebo, 2=instanceVbo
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

        // Instance buffer: mat4 (4 x vec4) + vec4 color = 20 floats = 80 bytes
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

    fun buildContactShadowMesh(maxInstances: Int = 96): InstancedGlMesh =
        MeshBuilder().apply { addDisc(0f, 0.014f, 0f, 0.42f, 14) }.buildInstancedMesh(maxInstances)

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

    private fun populatePropGeometry(b: MeshBuilder, propType: String) {
        when (propType) {
            "reception_desk" -> {
                b.addBox(0f, 0.42f, 0f, 2.2f, 0.78f, 0.78f)
                b.addBox(0f, 0.84f, 0f, 2.3f, 0.07f, 0.86f)
                b.addBox(0f, 1.02f, 0.28f, 2.25f, 0.28f, 0.20f)
                b.addBox(0f, 0.04f, 0.04f, 2.1f, 0.08f, 0.70f)
            }
            "briefing_table" -> {
                b.addBox(0f, 0.76f, 0f, 2.30f, 0.09f, 1.38f)
                b.addBox(0f, 0.70f, 0f, 2.15f, 0.05f, 1.24f)
                b.addBox(-0.72f, 0.35f, 0f, 0.22f, 0.68f, 0.82f)
                b.addBox(0.72f, 0.35f, 0f, 0.22f, 0.68f, 0.82f)
            }
            "monitors_dual" -> {
                b.addBox(-0.34f, 1.12f, 0.05f, 0.62f, 0.38f, 0.04f)
                b.addBox(0.34f, 1.12f, 0.05f, 0.62f, 0.38f, 0.04f)
                b.addBox(0f, 0.92f, -0.02f, 0.14f, 0.32f, 0.06f)
                b.addBox(0f, 0.84f, -0.02f, 0.42f, 0.03f, 0.22f)
            }
            "coffee_table" -> {
                b.addBox(0f, 0.45f, 0f, 1.18f, 0.06f, 0.66f)
                b.addBox(0f, 0.18f, 0f, 1.05f, 0.04f, 0.54f)
                b.addBox(-0.50f, 0.22f, -0.25f, 0.06f, 0.42f, 0.06f)
                b.addBox(0.50f, 0.22f, -0.25f, 0.06f, 0.42f, 0.06f)
                b.addBox(-0.50f, 0.22f, 0.25f, 0.06f, 0.42f, 0.06f)
                b.addBox(0.50f, 0.22f, 0.25f, 0.06f, 0.42f, 0.06f)
            }
            "potted_plant" -> {
                b.addCylinder(0f, 0f, 0f, 0.24f, 0.42f, 10)
                b.addCylinder(0f, 0.42f, 0f, 0.045f, 0.48f, 6)
                b.addSphere(0f, 1.05f, 0f, 0.34f, 0.36f, 0.34f, 5, 8)
                b.addSphere(-0.18f, 0.88f, 0.12f, 0.20f, 0.22f, 0.20f, 4, 6)
                b.addSphere(0.18f, 0.92f, -0.10f, 0.22f, 0.24f, 0.22f, 4, 6)
            }
            "flagpole" -> {
                b.addCylinder(0f, 0f, 0f, 0.22f, 0.08f, 10)
                b.addCylinder(0f, 0.08f, 0f, 0.03f, 2.35f, 8)
                b.addSphere(0f, 2.46f, 0f, 0.055f, 0.055f, 0.055f, 4, 6)
                b.addBox(0.28f, 1.92f, 0f, 0.56f, 0.72f, 0.04f, uvScale = 1f)
            }
            "unit_banner" -> {
                b.addBox(0f, 2.52f, 0f, 1.18f, 0.05f, 0.05f)
                b.addBox(0f, 1.78f, 0f, 1.02f, 1.44f, 0.03f, uvScale = 0.85f)
            }
            "wall_clock" -> {
                b.addBox(0f, 2.25f, 0f, 0.44f, 0.44f, 0.06f, uvScale = 2.2f)
            }
            "framed_map" -> {
                b.addBox(0f, 1.72f, 0f, 1.48f, 0.96f, 0.05f, uvScale = 0.75f)
            }
            "sofa" -> {
                b.addBox(0f, 0.25f, 0f, 1.85f, 0.34f, 0.82f)
                b.addBox(-0.42f, 0.44f, 0.04f, 0.82f, 0.12f, 0.72f)
                b.addBox(0.42f, 0.44f, 0.04f, 0.82f, 0.12f, 0.72f)
                b.addBox(0f, 0.65f, -0.32f, 1.85f, 0.58f, 0.18f)
                b.addBox(-0.84f, 0.46f, 0f, 0.18f, 0.48f, 0.82f)
                b.addBox(0.84f, 0.46f, 0f, 0.18f, 0.48f, 0.82f)
            }
            "armchair", "office_chair", "chairs" -> {
                b.addBox(0f, 0.45f, 0f, 0.54f, 0.08f, 0.54f)
                b.addBox(0f, 0.78f, -0.24f, 0.52f, 0.58f, 0.08f)
                b.addBox(-0.26f, 0.58f, 0f, 0.05f, 0.18f, 0.36f)
                b.addBox(0.26f, 0.58f, 0f, 0.05f, 0.18f, 0.36f)
                b.addCylinder(0f, 0f, 0f, 0.045f, 0.44f, 8)
                b.addBox(0f, 0.03f, 0f, 0.48f, 0.04f, 0.06f)
                b.addBox(0f, 0.03f, 0f, 0.06f, 0.04f, 0.48f)
            }
            "desk", "tables", "bar_counter", "kitchen_counter", "dj_booth" -> {
                b.addBox(0f, 0.74f, 0f, 1.65f, 0.08f, 0.88f)
                b.addBox(-0.74f, 0.36f, 0f, 0.10f, 0.72f, 0.76f)
                b.addBox(0.74f, 0.36f, 0f, 0.10f, 0.72f, 0.76f)
                b.addBox(0f, 0.48f, -0.34f, 1.44f, 0.44f, 0.05f)
            }
            "bed" -> {
                b.addBox(0f, 0.28f, 0f, 1.35f, 0.36f, 1.95f)
                b.addBox(0f, 0.68f, -0.92f, 1.38f, 0.70f, 0.10f)
                b.addBox(0f, 0.50f, -0.68f, 0.90f, 0.12f, 0.35f)
            }
            "racks", "shelves", "lockers", "wardrobes", "filing_cabinet" -> {
                b.addBox(-0.8f, 1.02f, 0f, 0.08f, 2.04f, 0.72f)
                b.addBox(0.8f, 1.02f, 0f, 0.08f, 2.04f, 0.72f)
                b.addBox(0f, 1.02f, -0.33f, 1.6f, 2.04f, 0.06f)
                b.addBox(0f, 0.55f, 0f, 1.6f, 0.06f, 0.70f)
                b.addBox(0f, 1.25f, 0f, 1.6f, 0.06f, 0.70f)
                b.addBox(0f, 1.98f, 0f, 1.66f, 0.08f, 0.74f)
            }
            "car" -> {
                b.addBox(0f, 0.55f, 0f, 1.85f, 0.55f, 4.1f)
                b.addBox(0f, 1.08f, -0.15f, 1.55f, 0.52f, 2.1f)
                b.addCylinder(-0.88f, 0.0f, 1.25f, 0.32f, 0.22f, 10)
                b.addCylinder(0.88f, 0.0f, 1.25f, 0.32f, 0.22f, 10)
            }
            "container" -> {
                b.addBox(0f, 1.25f, 0f, 2.4f, 2.5f, 4.2f)
            }
            "barrels" -> {
                b.addCylinder(0f, 0f, 0f, 0.32f, 0.92f, 12)
            }
            "monitors", "tv" -> {
                b.addBox(0f, 1.05f, 0f, 1.1f, 0.62f, 0.06f)
                b.addBox(0f, 0.76f, 0f, 0.20f, 0.16f, 0.20f)
            }
            else -> {
                b.addBox(0f, 0.36f, 0f, 0.95f, 0.72f, 0.95f)
            }
        }
    }

    fun buildPropMesh(propType: String): GlMesh = MeshBuilder().apply { populatePropGeometry(this, propType) }.buildGlMesh()

    fun buildInstancedPropMesh(propType: String, maxInstances: Int = 64): InstancedGlMesh =
        MeshBuilder().apply { populatePropGeometry(this, propType) }.buildInstancedMesh(maxInstances)

    fun buildHumanHeadMesh(): GlMesh {
        val b = MeshBuilder()
        b.addSphere(0f, 1.64f, 0f, 0.105f, 0.125f, 0.115f, 7, 12)
        b.addBox(0f, 1.56f, 0.03f, 0.12f, 0.09f, 0.11f)
        b.addBox(0f, 1.67f, 0.095f, 0.14f, 0.025f, 0.035f)
        b.addBox(0f, 1.63f, 0.11f, 0.026f, 0.05f, 0.03f)
        b.addBox(-0.105f, 1.63f, 0f, 0.02f, 0.05f, 0.03f)
        b.addBox(0.105f, 1.63f, 0f, 0.02f, 0.05f, 0.03f)
        return b.buildGlMesh()
    }

    fun buildHumanTorsoMesh(buildType: String): GlMesh {
        val wScale = when (buildType) {
            "lean" -> 0.88f
            "heavy" -> 1.15f
            else -> 1.0f
        }
        val b = MeshBuilder()
        b.addBox(0f, 1.18f, 0f, 0.42f * wScale, 0.48f, 0.24f * wScale)
        b.addBox(0f, 0.88f, 0f, 0.34f * wScale, 0.18f, 0.21f * wScale)
        b.addCylinder(0f, 1.42f, 0f, 0.055f, 0.12f, 10)
        return b.buildGlMesh()
    }

    fun buildLimbSegment(radius: Float, length: Float): GlMesh {
        val b = MeshBuilder()
        b.addCylinder(0f, 0f, 0f, radius, length, 10)
        return b.buildGlMesh()
    }

    fun buildWeaponViewMesh(barrelLengthM: Float, hasOptic: Boolean, hasSuppressor: Boolean, hasGrip: Boolean, hasExtendedMag: Boolean): GlMesh {
        val b = MeshBuilder()
        b.addBox(0f, 0.02f, 0f, 0.044f, 0.068f, 0.24f)
        b.addCylinder(0f, 0.025f, -0.12f - barrelLengthM * 0.5f, 0.012f, 0.02f, 8)
        b.addBox(0f, 0.03f, -0.12f - barrelLengthM * 0.5f, 0.022f, 0.022f, barrelLengthM)
        b.addBox(0f, -0.05f, 0.06f, 0.034f, 0.10f, 0.045f)
        val magH = if (hasExtendedMag) 0.18f else 0.12f
        b.addBox(0f, -0.04f - magH * 0.5f, -0.03f, 0.028f, magH, 0.048f)
        b.addBox(0f, 0.01f, 0.20f, 0.036f, 0.09f, 0.18f)
        if (hasOptic) {
            b.addBox(0f, 0.075f, 0.0f, 0.038f, 0.038f, 0.075f)
        }
        if (hasSuppressor) {
            b.addBox(0f, 0.03f, -0.18f - barrelLengthM, 0.038f, 0.038f, 0.16f)
        }
        if (hasGrip) {
            b.addBox(0f, -0.045f, -0.14f, 0.028f, 0.085f, 0.028f)
        }
        return b.buildGlMesh()
    }
}
