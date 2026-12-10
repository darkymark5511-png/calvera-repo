package com.example.core

import com.example.combat.AabbBox
import com.example.combat.Ballistics
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Native C++20 JNI bridge with deterministic Kotlin mirror fallbacks.
 * Safely activates native acceleration when `libcalvera_native.so` is bundled
 * (NDK/CI builds) and transparently executes identical Kotlin kernels when running
 * under local JVM/Robolectric tests or NDK-absent builds.
 */
object NativeBridge {
    val isNativeActive: Boolean = runCatching {
        System.loadLibrary("calvera_native")
        true
    }.getOrDefault(false)

    private external fun nativeRayBoxesClosest(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float,
        boxesFlat: FloatArray,
        boxCount: Int
    ): Float

    private external fun nativeSphereSweepClearance(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float,
        radius: Float,
        boxesFlat: FloatArray,
        boxCount: Int
    ): Float

    private external fun nativeFbmGrid(
        width: Int,
        height: Int,
        scale: Float,
        seed: Int,
        octaves: Int,
        outValues: FloatArray
    )

    private external fun nativeProcessTinnitusLowpass(
        pcm: ShortArray,
        count: Int,
        strength: Float
    )

    private external fun nativeNormalizeHumanVertices(
        verticesFlat: FloatArray,
        vertexCount: Int
    )

    fun normalizeHumanVertices(verticesFlat: FloatArray, vertexCount: Int) {
        if (vertexCount <= 0 || verticesFlat.size < vertexCount * 8) return
        if (isNativeActive) {
            nativeNormalizeHumanVertices(verticesFlat, vertexCount)
        } else {
            kotlinNormalizeHumanVertices(verticesFlat, vertexCount)
        }
    }

    fun kotlinNormalizeHumanVertices(verticesFlat: FloatArray, vertexCount: Int) {
        if (vertexCount <= 0 || verticesFlat.size < vertexCount * 8) return
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        for (i in 0 until vertexCount) {
            val b = i * 8
            val px = verticesFlat[b]
            val py = verticesFlat[b + 1]
            val pz = verticesFlat[b + 2]
            if (px < minX) minX = px
            if (px > maxX) maxX = px
            if (py < minY) minY = py
            if (py > maxY) maxY = py
            if (pz < minZ) minZ = pz
            if (pz > maxZ) maxZ = pz
        }
        val rawH = max(maxY - minY, 1e-4f)
        val scale = 1.78f / rawH
        val cx = 0.5f * (minX + maxX)
        val cz = 0.5f * (minZ + maxZ)

        var footMinZ = Float.POSITIVE_INFINITY
        var footMaxZ = Float.NEGATIVE_INFINITY
        val footThreshY = minY + rawH * 0.12f
        for (i in 0 until vertexCount) {
            val b = i * 8
            if (verticesFlat[b + 1] <= footThreshY) {
                val pz = verticesFlat[b + 2] - cz
                if (pz < footMinZ) footMinZ = pz
                if (pz > footMaxZ) footMaxZ = pz
            }
        }
        val flipYaw180 = footMaxZ > (-footMinZ + 1e-4f)

        for (i in 0 until vertexCount) {
            val b = i * 8
            var x = (verticesFlat[b] - cx) * scale
            val y = (verticesFlat[b + 1] - minY) * scale
            var z = (verticesFlat[b + 2] - cz) * scale
            var nx = verticesFlat[b + 3]
            var ny = verticesFlat[b + 4]
            var nz = verticesFlat[b + 5]
            if (flipYaw180) {
                x = -x
                z = -z
                nx = -nx
                nz = -nz
            }
            val nLen = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            if (nLen > 1e-6f) {
                val inv = 1f / nLen
                nx *= inv
                ny *= inv
                nz *= inv
            } else {
                nx = 0f
                ny = 1f
                nz = 0f
            }
            verticesFlat[b] = x
            verticesFlat[b + 1] = y
            verticesFlat[b + 2] = z
            verticesFlat[b + 3] = nx
            verticesFlat[b + 4] = ny
            verticesFlat[b + 5] = nz
        }
    }

    fun packBoxesFlat(boxes: List<AabbBox>): FloatArray {
        val out = FloatArray(boxes.size * 6)
        for (i in boxes.indices) {
            val b = boxes[i]
            val base = i * 6
            out[base] = b.minX
            out[base + 1] = b.minY
            out[base + 2] = b.minZ
            out[base + 3] = b.maxX
            out[base + 4] = b.maxY
            out[base + 5] = b.maxZ
        }
        return out
    }

    fun rayBoxesClosest(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float,
        boxesFlat: FloatArray,
        boxCount: Int
    ): Float {
        if (maxDist <= 0f || boxCount <= 0 || boxesFlat.size < boxCount * 6) return maxDist
        if (isNativeActive) {
            return nativeRayBoxesClosest(ox, oy, oz, dx, dy, dz, maxDist, boxesFlat, boxCount)
        }
        return kotlinRayBoxesClosest(ox, oy, oz, dx, dy, dz, maxDist, boxesFlat, boxCount)
    }

    fun kotlinRayBoxesClosest(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float,
        boxesFlat: FloatArray,
        boxCount: Int
    ): Float {
        var closest = maxDist
        for (i in 0 until boxCount) {
            val base = i * 6
            val t = rayAabbRaw(
                ox, oy, oz, dx, dy, dz,
                boxesFlat[base], boxesFlat[base + 1], boxesFlat[base + 2],
                boxesFlat[base + 3], boxesFlat[base + 4], boxesFlat[base + 5],
                closest
            )
            if (t >= 0f && t < closest) closest = t
        }
        return closest
    }

    fun sphereSweepClearance(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float,
        radius: Float,
        boxesFlat: FloatArray,
        boxCount: Int
    ): Float {
        if (maxDist <= 0f) return 0f
        if (boxCount <= 0 || boxesFlat.size < boxCount * 6) return maxDist
        if (isNativeActive) {
            return nativeSphereSweepClearance(ox, oy, oz, dx, dy, dz, maxDist, radius, boxesFlat, boxCount)
        }
        return kotlinSphereSweepClearance(ox, oy, oz, dx, dy, dz, maxDist, radius, boxesFlat, boxCount)
    }

    fun kotlinSphereSweepClearance(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float,
        radius: Float,
        boxesFlat: FloatArray,
        boxCount: Int
    ): Float {
        val r = radius.coerceAtLeast(0f)
        var closest = maxDist
        for (i in 0 until boxCount) {
            val base = i * 6
            val t = rayAabbRaw(
                ox, oy, oz, dx, dy, dz,
                boxesFlat[base] - r, boxesFlat[base + 1] - r, boxesFlat[base + 2] - r,
                boxesFlat[base + 3] + r, boxesFlat[base + 4] + r, boxesFlat[base + 5] + r,
                closest
            )
            if (t >= 0f && t < closest) closest = t
        }
        return (closest - 0.02f).coerceAtLeast(0f)
    }

    fun fbmGrid(width: Int, height: Int, scale: Float, seed: Int, octaves: Int = 4): FloatArray {
        val out = FloatArray((width * height).coerceAtLeast(0))
        if (width <= 0 || height <= 0) return out
        if (isNativeActive) {
            nativeFbmGrid(width, height, scale, seed, octaves, out)
        } else {
            kotlinFbmGrid(width, height, scale, seed, octaves, out)
        }
        return out
    }

    fun kotlinFbmGrid(width: Int, height: Int, scale: Float, seed: Int, octaves: Int, out: FloatArray) {
        val oct = octaves.coerceIn(1, 6)
        val invW = 1f / width.toFloat()
        val invH = 1f / height.toFloat()
        for (y in 0 until height) {
            val ny = y * invH * scale
            for (x in 0 until width) {
                val nx = x * invW * scale
                var amp = 0.5f
                var freq = 1f
                var sum = 0f
                var norm = 0f
                for (o in 0 until oct) {
                    sum += valueNoise2D(nx * freq, ny * freq, seed + o * 97) * amp
                    norm += amp
                    amp *= 0.5f
                    freq *= 2.03f
                }
                out[y * width + x] = if (norm > 0f) sum / norm else 0f
            }
        }
    }

    fun processTinnitusLowpass(pcm: ShortArray, strength: Float) {
        if (pcm.size <= 1) return
        if (isNativeActive) {
            nativeProcessTinnitusLowpass(pcm, pcm.size, strength)
        } else {
            kotlinProcessTinnitusLowpass(pcm, pcm.size, strength)
        }
    }

    fun kotlinProcessTinnitusLowpass(pcm: ShortArray, count: Int, strength: Float) {
        val n = min(pcm.size, count)
        if (n <= 1) return
        val alpha = (1.0f - strength * 0.85f).coerceIn(0.08f, 1.0f)
        var prev = pcm[0].toFloat()
        for (i in 1 until n) {
            val cur = pcm[i].toFloat()
            prev += alpha * (cur - prev)
            pcm[i] = prev.toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun rayAabbRaw(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        maxDist: Float
    ): Float {
        var tmin = 0f
        var tmax = maxDist

        if (kotlin.math.abs(dx) < 1e-6f) {
            if (ox < minX || ox > maxX) return -1f
        } else {
            val inv = 1f / dx
            var t1 = (minX - ox) * inv
            var t2 = (maxX - ox) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tmin = max(tmin, t1)
            tmax = min(tmax, t2)
            if (tmin > tmax) return -1f
        }

        if (kotlin.math.abs(dy) < 1e-6f) {
            if (oy < minY || oy > maxY) return -1f
        } else {
            val inv = 1f / dy
            var t1 = (minY - oy) * inv
            var t2 = (maxY - oy) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tmin = max(tmin, t1)
            tmax = min(tmax, t2)
            if (tmin > tmax) return -1f
        }

        if (kotlin.math.abs(dz) < 1e-6f) {
            if (oz < minZ || oz > maxZ) return -1f
        } else {
            val inv = 1f / dz
            var t1 = (minZ - oz) * inv
            var t2 = (maxZ - oz) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tmin = max(tmin, t1)
            tmax = min(tmax, t2)
            if (tmin > tmax) return -1f
        }
        return tmin
    }

    private fun hash2D(ix: Int, iy: Int, seed: Int): Float {
        var h = (ix.toLong() * 374761393L + iy.toLong() * 668265263L + seed.toLong() * 1442695041L) and 0xFFFFFFFFL
        h = ((h xor (h ushr 13)) * 1274126177L) and 0xFFFFFFFFL
        h = (h xor (h ushr 16)) and 0xFFFFFFFFL
        return (h and 0x00FFFFFFL).toFloat() / 16777216.0f
    }

    private fun valueNoise2D(x: Float, y: Float, seed: Int): Float {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = x - ix.toFloat()
        val fy = y - iy.toFloat()
        val ux = fx * fx * (3f - 2f * fx)
        val uy = fy * fy * (3f - 2f * fy)
        val n00 = hash2D(ix, iy, seed)
        val n10 = hash2D(ix + 1, iy, seed)
        val n01 = hash2D(ix, iy + 1, seed)
        val n11 = hash2D(ix + 1, iy + 1, seed)
        val nx0 = n00 + (n10 - n00) * ux
        val nx1 = n01 + (n11 - n01) * ux
        return nx0 + (nx1 - nx0) * uy
    }
}
