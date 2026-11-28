package com.example.render

import android.opengl.GLES30
import com.example.core.QualityTier
import com.example.core.Rng
import com.example.data.SurfaceId
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

class ProceduralTextures {
    private val textureCache = HashMap<String, Int>()
    private var currentRes = 512

    fun setQualityTier(tier: QualityTier) {
        if (currentRes != tier.textureSize) {
            clear()
            currentRes = tier.textureSize
        }
    }

    fun getTexture(surface: SurfaceId): Int {
        val key = "${surface.name}_$currentRes"
        textureCache[key]?.let { return it }
        // Tier-matched procedural texture resolution: LOW=256, MEDIUM=512, HIGH=1024
        val size = currentRes.coerceIn(256, 1024)
        val texId = createSurfaceTexture(surface, size)
        textureCache[key] = texId
        return texId
    }

    fun clear() {
        if (textureCache.isNotEmpty()) {
            val ids = textureCache.values.toIntArray()
            GLES30.glDeleteTextures(ids.size, ids, 0)
            textureCache.clear()
        }
    }

    private fun fastNoise(ix: Int, iy: Int, seed: Int): Float {
        var h = ix * 374761393 + iy * 668265263 + seed * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFF) / 255.0f
    }

    private fun createSurfaceTexture(surface: SurfaceId, size: Int): Int {
        val pixels = ByteArray(size * size * 4)
        val baseColor = surface.baseColorHex
        val br = (baseColor ushr 16) and 0xFF
        val bg = (baseColor ushr 8) and 0xFF
        val bb = baseColor and 0xFF
        val seed = Rng.hashString(surface.name).toInt()
        val tileStep = (size / 8).coerceAtLeast(16)
        val invSize = 1.0f / size.toFloat()

        for (y in 0 until size) {
            val ny = y * invSize
            val gy = y / tileStep
            for (x in 0 until size) {
                val nx = x * invSize
                val idx = (y * size + x) * 4

                val n1 = fastNoise(x ushr 2, y ushr 2, seed)
                val n2 = fastNoise(x ushr 4, y ushr 4, seed + 17)
                val grain = n1 * 0.45f + n2 * 0.55f

                var r = br
                var g = bg
                var b = bb
                var a = 255

                when (surface) {
                    SurfaceId.CARPET -> {
                        val weave = if (((x + y) and 3) == 0) 0.90f else 1.04f
                        val pat = (0.88f + grain * 0.22f) * weave
                        r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                    }
                    SurfaceId.CERAMIC_TILE, SurfaceId.SLATE_TILE -> {
                        val lx = x % tileStep
                        val ly = y % tileStep
                        val grout = lx < 2 || ly < 2
                        val bevel = lx == 2 || ly == 2
                        val pat = when {
                            grout -> 0.58f
                            bevel -> 1.14f
                            else -> 0.92f + grain * 0.16f + fastNoise(x / tileStep, gy, seed) * 0.08f
                        }
                        r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                    }
                    SurfaceId.WOOD_LAMINATE, SurfaceId.PARQUET, SurfaceId.OAK_VENEER, SurfaceId.WOOD_DOOR -> {
                        val streak = fastNoise(x ushr 1, y ushr 5, seed + 9)
                        val pat = 0.82f + streak * 0.28f + grain * 0.08f
                        r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                    }
                    SurfaceId.QUILTED_LEATHER -> {
                        val d1 = abs(((x + y) % 24) - 12)
                        val d2 = abs(((x - y + 2400) % 24) - 12)
                        val seam = if (d1 <= 1 || d2 <= 1) 0.68f else 1.0f
                        val pat = (0.90f + grain * 0.14f) * seam
                        r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                    }
                    SurfaceId.PAINTED_DRYWALL, SurfaceId.DRYWALL_WAINSCOT -> {
                        val panelLine = if (surface == SurfaceId.DRYWALL_WAINSCOT && (x % tileStep < 2)) 0.82f else 1.0f
                        val pat = (0.95f + grain * 0.08f) * panelLine
                        r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                    }
                    SurfaceId.CEILING_PANEL -> {
                        val lx = x % tileStep
                        val ly = y % tileStep
                        val border = lx < 2 || ly < 2
                        val pat = if (border) 0.72f else (0.96f + grain * 0.04f)
                        r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                    }
                    SurfaceId.UNIT_BANNER -> {
                        // Deep tactical navy field with amber gold border stripes & central chevron shield
                        val edgeX = minOf(nx, 1f - nx)
                        val edgeY = minOf(ny, 1f - ny)
                        val cx = abs(nx - 0.5f)
                        val cy = ny - 0.45f
                        val inBorder = edgeX in 0.05f..0.09f || edgeY in 0.05f..0.09f
                        val inShield = cx < 0.22f * (1f - (cy + 0.20f).coerceIn(0f, 0.55f)) && cy in -0.22f..0.28f
                        val inChevron = cx < 0.14f && abs(cy - cx * 0.6f) < 0.032f
                        when {
                            inBorder || inChevron -> { r = 217; g = 155; b = 38 }
                            inShield -> { r = 34; g = 58; b = 94 }
                            else -> {
                                val pat = 0.92f + grain * 0.10f
                                r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                            }
                        }
                    }
                    SurfaceId.FRAMED_MAP -> {
                        val border = nx < 0.06f || nx > 0.94f || ny < 0.06f || ny > 0.94f
                        val grid = (x % tileStep == 0) || (y % tileStep == 0)
                        val coast = nx * 0.7f + ny * 0.3f + grain * 0.08f
                        when {
                            border -> { r = 40; g = 46; b = 54 }
                            coast > 0.66f -> { r = 58; g = 74; b = 82 }
                            grid -> { r = 74; g = 112; b = 138 }
                            else -> { r = 28; g = 58; b = 84 }
                        }
                    }
                    SurfaceId.WALL_CLOCK -> {
                        val dx = nx - 0.5f
                        val dy = ny - 0.5f
                        val rad = sqrt(dx * dx + dy * dy)
                        val hourHand = abs(dx) < 0.02f && dy in -0.24f..0.02f
                        val minHand = abs(dy) < 0.018f && dx in -0.02f..0.30f
                        val tick = rad in 0.36f..0.41f && (abs(dx) < 0.025f || abs(dy) < 0.025f)
                        when {
                            rad > 0.46f -> { r = 36; g = 42; b = 50 }
                            rad > 0.42f -> { r = 148; g = 158; b = 170 }
                            hourHand || minHand || tick -> { r = 28; g = 34; b = 42 }
                            else -> { r = 232; g = 236; b = 242 }
                        }
                    }
                    SurfaceId.FOLIAGE -> {
                        val pat = 0.78f + grain * 0.38f
                        r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                    }
                    SurfaceId.BRICK -> {
                        val row = y / 16
                        val offset = if (row % 2 == 0) 0 else 16
                        val mortar = (y % 16 < 2) || ((x + offset) % 32 < 2)
                        val pat = if (mortar) 1.25f else (0.84f + grain * 0.24f)
                        r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                    }
                    SurfaceId.WET_ASPHALT -> {
                        val puddle = fastNoise(x ushr 5, y ushr 5, seed + 55)
                        val pat = if (puddle > 0.65f) 0.72f else (0.86f + grain * 0.20f)
                        r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                    }
                    else -> {
                        val pat = 0.88f + grain * 0.22f
                        r = (br * pat).toInt(); g = (bg * pat).toInt(); b = (bb * pat).toInt()
                    }
                }

                if (surface == SurfaceId.SAFETY_GLASS) a = 120

                pixels[idx] = r.coerceIn(0, 255).toByte()
                pixels[idx + 1] = g.coerceIn(0, 255).toByte()
                pixels[idx + 2] = b.coerceIn(0, 255).toByte()
                pixels[idx + 3] = a.toByte()
            }
        }

        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)

        val buf = ByteBuffer.allocateDirect(pixels.size).order(ByteOrder.nativeOrder())
        buf.put(pixels)
        buf.position(0)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA,
            size, size, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf
        )
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        return texId
    }
}
