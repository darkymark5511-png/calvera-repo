package com.example.render

import android.opengl.GLES30
import com.example.core.QualityTier
import com.example.core.Rng
import com.example.data.SurfaceId
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class PbrTexturePack(
    val albedoTex: Int,
    val normalTex: Int,
    val armTex: Int,
    val isFullRes: Boolean = true
)

private class RawPbrBuffers(
    val albedo: ByteArray,
    val normal: ByteArray,
    val arm: ByteArray,
    val albedoSize: Int,
    val auxSize: Int
)

private class RawTexBuffer(
    val pixels: ByteArray,
    val size: Int
)

class ProceduralTextures {
    private val pbrCache = HashMap<String, PbrTexturePack>()
    private var skinPackCache: PbrTexturePack? = null
    private var bloodSplatterTexId: Int = 0
    private var bloodSplatterFullRes = false
    private var currentRes = 512

    // Background CPU pre-baking caches so GL Frame #1 never stalls > 1000ms on SurfaceSyncGroup
    private val rawPbrCache = ConcurrentHashMap<String, RawPbrBuffers>()
    @Volatile private var rawSkinCache: RawPbrBuffers? = null
    @Volatile private var rawSkinRes: Int = 0
    @Volatile private var rawBloodCache: RawTexBuffer? = null
    @Volatile private var activePrebakeRes: Int = 0
    private val prebakeGeneration = AtomicInteger(0)
    private val prebakeExecutor = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "CalveraTexPrebake").apply { isDaemon = true }
    }

    private var frameUploads = 0
    private var scratchBuf: ByteBuffer = ByteBuffer.allocateDirect(512 * 512 * 4).order(ByteOrder.nativeOrder())

    // Surfaces visible immediately on Main Menu & HQ baked first on worker threads
    private val prioritySurfaces = listOf(
        SurfaceId.POURED_CONCRETE,
        SurfaceId.PAINTED_STEEL,
        SurfaceId.BRUSHED_STEEL,
        SurfaceId.UNIFORM_FABRIC,
        SurfaceId.CORDURA,
        SurfaceId.POLYMER,
        SurfaceId.LEATHER_GLOVES,
        SurfaceId.SAFETY_GLASS,
        SurfaceId.CARPET,
        SurfaceId.CERAMIC_TILE,
        SurfaceId.PAINTED_DRYWALL,
        SurfaceId.DRYWALL_WAINSCOT,
        SurfaceId.WOOD_DOOR,
        SurfaceId.CEILING_PANEL
    )

    fun beginFrame() {
        frameUploads = 0
    }

    fun prewarmAsync(tier: QualityTier) {
        val targetRes = tier.textureSize.coerceIn(256, 1024)
        if (activePrebakeRes == targetRes) return
        beginPrebakeAsync(targetRes)
    }

    fun shutdown() {
        activePrebakeRes = 0
        prebakeGeneration.incrementAndGet()
        prebakeExecutor.shutdownNow()
    }

    fun setQualityTier(tier: QualityTier) {
        if (currentRes != tier.textureSize) {
            clear()
            currentRes = tier.textureSize
            beginPrebakeAsync(currentRes)
        }
    }

    @Synchronized
    private fun beginPrebakeAsync(targetRes: Int) {
        if (activePrebakeRes == targetRes) return
        activePrebakeRes = targetRes
        val gen = prebakeGeneration.incrementAndGet()
        val albedoSize = targetRes.coerceIn(256, 1024)
        val auxSize = (albedoSize / 2).coerceIn(64, 256)
        val skinSize = targetRes.coerceIn(256, 512)

        prebakeExecutor.execute {
            if (prebakeGeneration.get() != gen) return@execute
            if (rawSkinCache == null || rawSkinRes != skinSize) {
                rawSkinCache = createSkinPbrRaw(skinSize)
                rawSkinRes = skinSize
            }
            if (rawBloodCache == null) {
                rawBloodCache = createBloodSplatterRaw(256)
            }
            for (surface in prioritySurfaces) {
                if (prebakeGeneration.get() != gen) return@execute
                val key = "${surface.name}_$targetRes"
                if (!rawPbrCache.containsKey(key)) {
                    rawPbrCache[key] = createSurfacePbrRaw(surface, albedoSize, auxSize)
                }
            }
        }
        prebakeExecutor.execute {
            val remaining = SurfaceId.entries.filter { it !in prioritySurfaces }
            for (surface in remaining) {
                if (prebakeGeneration.get() != gen) return@execute
                val key = "${surface.name}_$targetRes"
                if (!rawPbrCache.containsKey(key)) {
                    rawPbrCache[key] = createSurfacePbrRaw(surface, albedoSize, auxSize)
                }
            }
        }
    }

    fun getTexture(surface: SurfaceId): Int = getPbrPack(surface).albedoTex

    fun getPbrPack(surface: SurfaceId): PbrTexturePack {
        val key = "${surface.name}_$currentRes"
        val existing = pbrCache[key]
        if (existing != null && existing.isFullRes) return existing

        val readyRaw = rawPbrCache[key]
        if (readyRaw != null && frameUploads < 2) {
            existing?.let { deletePack(it) }
            val pack = uploadPbrRaw(readyRaw, isFullRes = true)
            pbrCache[key] = pack
            frameUploads++
            return pack
        }

        if (existing != null) return existing

        // Instant 64x64 bootstrap (< 0.3ms) so Frame #1 finishes well within SurfaceSyncGroup 1000ms budget
        val fastRaw = createSurfacePbrRaw(surface, 64, 32)
        val fastPack = uploadPbrRaw(fastRaw, isFullRes = false)
        pbrCache[key] = fastPack
        return fastPack
    }

    fun getSkinPack(): PbrTexturePack {
        val existing = skinPackCache
        if (existing != null && existing.isFullRes) return existing

        val ready = rawSkinCache
        if (ready != null && frameUploads < 2) {
            existing?.let { deletePack(it) }
            val pack = uploadPbrRaw(ready, isFullRes = true)
            skinPackCache = pack
            frameUploads++
            return pack
        }

        if (existing != null) return existing

        val fastRaw = createSkinPbrRaw(64)
        val fastPack = uploadPbrRaw(fastRaw, isFullRes = false)
        skinPackCache = fastPack
        return fastPack
    }

    fun getBloodSplatterTex(): Int {
        if (bloodSplatterTexId != 0 && bloodSplatterFullRes) return bloodSplatterTexId
        val ready = rawBloodCache
        if (ready != null && frameUploads < 2) {
            if (bloodSplatterTexId != 0) {
                GLES30.glDeleteTextures(1, intArrayOf(bloodSplatterTexId), 0)
            }
            bloodSplatterTexId = uploadRgbaTexture(ready.pixels, ready.size, mipmap = true, clampEdge = true)
            bloodSplatterFullRes = true
            frameUploads++
            return bloodSplatterTexId
        }
        if (bloodSplatterTexId != 0) return bloodSplatterTexId
        val fastRaw = createBloodSplatterRaw(64)
        bloodSplatterTexId = uploadRgbaTexture(fastRaw.pixels, fastRaw.size, mipmap = true, clampEdge = true)
        bloodSplatterFullRes = false
        return bloodSplatterTexId
    }

    private fun deletePack(pack: PbrTexturePack) {
        GLES30.glDeleteTextures(3, intArrayOf(pack.albedoTex, pack.normalTex, pack.armTex), 0)
    }

    fun clear() {
        val ids = ArrayList<Int>(pbrCache.size * 3 + 4)
        pbrCache.values.forEach {
            ids.add(it.albedoTex)
            ids.add(it.normalTex)
            ids.add(it.armTex)
        }
        pbrCache.clear()
        skinPackCache?.let {
            ids.add(it.albedoTex)
            ids.add(it.normalTex)
            ids.add(it.armTex)
            skinPackCache = null
        }
        if (bloodSplatterTexId != 0) {
            ids.add(bloodSplatterTexId)
            bloodSplatterTexId = 0
            bloodSplatterFullRes = false
        }
        if (ids.isNotEmpty()) {
            val arr = ids.toIntArray()
            GLES30.glDeleteTextures(arr.size, arr, 0)
        }
    }

    private fun hashNoise(ix: Int, iy: Int, seed: Int): Float {
        var h = ix * 374761393 + iy * 668265263 + seed * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFF) / 255.0f
    }

    private fun smoothNoise(x: Float, y: Float, period: Int, seed: Int): Float {
        val x0 = x.toInt()
        val y0 = y.toInt()
        val fx = x - x0
        val fy = y - y0
        val u = fx * fx * (3f - 2f * fx)
        val v = fy * fy * (3f - 2f * fy)
        val ix0 = x0 % period
        val iy0 = y0 % period
        val ix1 = (ix0 + 1) % period
        val iy1 = (iy0 + 1) % period
        val n00 = hashNoise(ix0, iy0, seed)
        val n10 = hashNoise(ix1, iy0, seed)
        val n01 = hashNoise(ix0, iy1, seed)
        val n11 = hashNoise(ix1, iy1, seed)
        return (n00 * (1f - u) + n10 * u) * (1f - v) + (n01 * (1f - u) + n11 * u) * v
    }

    private fun fbmTileable(nx: Float, ny: Float, seed: Int, baseFreq: Int = 8): Float {
        val f1 = smoothNoise(nx * baseFreq, ny * baseFreq, baseFreq, seed)
        val f2 = smoothNoise(nx * (baseFreq * 2), ny * (baseFreq * 2), baseFreq * 2, seed + 19)
        val f3 = smoothNoise(nx * (baseFreq * 4), ny * (baseFreq * 4), baseFreq * 4, seed + 53)
        val f4 = smoothNoise(nx * (baseFreq * 8), ny * (baseFreq * 8), baseFreq * 8, seed + 101)
        return f1 * 0.48f + f2 * 0.28f + f3 * 0.16f + f4 * 0.08f
    }

    private fun createSurfacePbrRaw(surface: SurfaceId, size: Int, auxSize: Int): RawPbrBuffers {
        val albedoPixels = ByteArray(size * size * 4)
        val heightGrid = FloatArray(auxSize * auxSize)
        val grimeGrid = FloatArray(auxSize * auxSize)
        val roughGrid = FloatArray(auxSize * auxSize)

        val baseColor = surface.baseColorHex
        val br = (baseColor ushr 16) and 0xFF
        val bg = (baseColor ushr 8) and 0xFF
        val bb = baseColor and 0xFF
        val seed = Rng.hashString(surface.name).toInt()
        val tileStep = (size / 8).coerceAtLeast(8)
        val invSize = 1.0f / size.toFloat()
        val baseRough = surface.roughness
        val baseGrime = surface.grimeAmount
        val baseMetal = surface.metallic

        for (y in 0 until size) {
            val ny = y * invSize
            val gy = y / tileStep
            val ay = (y * auxSize) / size
            for (x in 0 until size) {
                val nx = x * invSize
                val idx = (y * size + x) * 4

                val macro = fbmTileable(nx, ny, seed, 6)
                val meso = smoothNoise(nx * 18f, ny * 18f, 18, seed + 37)
                val micro = hashNoise(x ushr 1, y ushr 1, seed + 97)
                val fine = macro * 0.56f + meso * 0.26f + micro * 0.18f

                var r = br.toFloat()
                var g = bg.toFloat()
                var b = bb.toFloat()
                var a = 255
                var hVal = fine
                var rVal = baseRough + (fine - 0.5f) * 0.18f
                var grime = (macro * 0.65f + meso * 0.20f + micro * 0.15f) * baseGrime

                when (surface) {
                    SurfaceId.CARPET -> {
                        val loop = if (((x + y) and 3) == 0 || ((x - y + 4096) and 3) == 0) 0.87f else 1.04f
                        val tuft = smoothNoise(nx * 32f, ny * 32f, 32, seed + 7)
                        val pat = (0.82f + fine * 0.22f + tuft * 0.08f) * loop
                        r = br * pat; g = bg * pat; b = bb * pat
                        hVal = 0.36f + loop * 0.26f + tuft * 0.24f
                    }
                    SurfaceId.CERAMIC_TILE, SurfaceId.SLATE_TILE -> {
                        val lx = x % tileStep
                        val ly = y % tileStep
                        val grout = lx < 3 || ly < 3
                        val bevel = lx == 3 || ly == 3 || lx == tileStep - 1 || ly == tileStep - 1
                        val tileVar = hashNoise(x / tileStep, gy, seed + 13)
                        val vein = sin((nx * 16f + ny * 10f + macro * 4.5f) * PI).toFloat() * 0.5f + 0.5f
                        val slateSwirl = if (surface == SurfaceId.SLATE_TILE) vein * 0.14f else vein * 0.05f
                        val pat = when {
                            grout -> 0.46f
                            bevel -> 1.12f
                            else -> 0.88f + fine * 0.14f + (tileVar - 0.5f) * 0.11f - slateSwirl
                        }
                        r = br * pat; g = bg * pat; b = bb * pat
                        hVal = when {
                            grout -> 0.08f
                            bevel -> 0.62f
                            else -> 0.78f + vein * 0.12f + micro * 0.08f
                        }
                        rVal = if (grout) 0.94f else (baseRough + (macro - 0.5f) * 0.15f - slateSwirl * 0.25f)
                        if (grout) grime = (grime + 0.40f).coerceAtMost(1f)
                    }
                    SurfaceId.WOOD_LAMINATE, SurfaceId.PARQUET, SurfaceId.OAK_VENEER, SurfaceId.WOOD_DOOR -> {
                        val plankEdge = if ((surface == SurfaceId.PARQUET || surface == SurfaceId.WOOD_LAMINATE) &&
                            (x % tileStep < 2 || y % (tileStep / 2).coerceAtLeast(4) < 1)
                        ) 0.64f else 1.0f
                        val doorRail = if (surface == SurfaceId.WOOD_DOOR &&
                            (abs(nx - 0.18f) < 0.025f || abs(nx - 0.82f) < 0.025f || abs(ny - 0.12f) < 0.02f || abs(ny - 0.88f) < 0.02f || abs(ny - 0.48f) < 0.02f)
                        ) 0.72f else 1.0f
                        val cathedral = sin((nx * 38f + macro * 6.5f + sin(ny * PI * 2.0).toFloat() * 1.4f) * PI).toFloat() * 0.5f + 0.5f
                        val pore = smoothNoise(nx * 48f, ny * 8f, 48, seed + 9)
                        val pat = (0.80f + cathedral * 0.18f + pore * 0.14f) * plankEdge * doorRail
                        r = br * pat; g = bg * pat; b = bb * pat
                        hVal = (0.42f + cathedral * 0.30f + pore * 0.20f) * (if (plankEdge < 1f || doorRail < 1f) 0.24f else 1f)
                        rVal = if (plankEdge < 1f || doorRail < 1f) 0.84f else (baseRough + (0.5f - cathedral) * 0.14f)
                    }
                    SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, SurfaceId.RUSTED_METAL, SurfaceId.CAR_BODY -> {
                        val brush = smoothNoise(nx * 4f, ny * 64f, 64, seed + 31)
                        val fineBrush = smoothNoise(nx * 12f, ny * 96f, 96, seed + 73)
                        val seam = if (x % (tileStep * 2) < 2 || y % (tileStep * 2) < 2) 0.70f else 1.0f
                        val rustPatch = if (surface == SurfaceId.RUSTED_METAL && macro > 0.53f) 1.20f else 1.0f
                        val pat = (0.83f + brush * 0.16f + fineBrush * 0.08f) * seam * rustPatch
                        r = br * pat
                        g = bg * pat * (if (rustPatch > 1f) 0.78f else 1f)
                        b = bb * pat * (if (rustPatch > 1f) 0.64f else 1f)
                        hVal = if (seam < 1f) 0.18f else (0.50f + brush * 0.30f + fineBrush * 0.15f)
                        rVal = if (surface == SurfaceId.RUSTED_METAL && macro > 0.50f) 0.90f else (baseRough + (0.5f - brush) * 0.18f)
                    }
                    SurfaceId.QUILTED_LEATHER -> {
                        val d1 = abs(((x + y) % 24) - 12)
                        val d2 = abs(((x - y + 2400) % 24) - 12)
                        val dist = minOf(d1, d2)
                        val seam = if (dist <= 1) 0.58f else 1.0f
                        val puff = (dist / 12f).coerceIn(0f, 1f)
                        val pebble = smoothNoise(nx * 40f, ny * 40f, 40, seed + 17)
                        val pat = (0.82f + puff * 0.18f + pebble * 0.06f) * seam
                        r = br * pat; g = bg * pat; b = bb * pat
                        hVal = if (dist <= 1) 0.10f else (0.44f + puff * 0.48f + pebble * 0.08f)
                        rVal = if (dist <= 1) 0.84f else (baseRough + (1f - puff) * 0.14f)
                    }
                    SurfaceId.PAINTED_DRYWALL, SurfaceId.DRYWALL_WAINSCOT -> {
                        val roller = smoothNoise(nx * 36f, ny * 36f, 36, seed + 29)
                        val panelLine = if (surface == SurfaceId.DRYWALL_WAINSCOT && (x % tileStep < 3)) 0.74f else 1.0f
                        val trimBand = if (surface == SurfaceId.DRYWALL_WAINSCOT && ny < 0.085f) 1.15f else 1.0f
                        val pat = (0.90f + fine * 0.08f + roller * 0.05f) * panelLine * trimBand
                        r = br * pat; g = bg * pat; b = bb * pat
                        hVal = if (panelLine < 1f) 0.16f else (0.58f + roller * 0.24f + fine * 0.14f)
                    }
                    SurfaceId.CEILING_PANEL -> {
                        val edgeX = minOf(nx, 1f - nx)
                        val edgeY = minOf(ny, 1f - ny)
                        val border = edgeX < 0.075f || edgeY < 0.075f
                        val perf = if (((x and 7) == 2) && ((y and 7) == 2)) 0.82f else 1.0f
                        if (border) {
                            r = 132f; g = 140f; b = 152f; hVal = 0.22f
                        } else {
                            val pat = (0.94f + macro * 0.06f) * perf
                            r = 242f * pat; g = 246f * pat; b = 252f * pat
                            hVal = 0.76f * perf
                        }
                    }
                    SurfaceId.UNIFORM_FABRIC -> {
                        val rip = if (((x and 7) == 0) || ((y and 7) == 0)) 0.82f else 1.0f
                        val weave = if (((x + y) and 1) == 0) 0.96f else 1.03f
                        val pat = (0.85f + fine * 0.14f) * rip * weave
                        val lum = 244f * pat
                        r = lum; g = lum; b = lum
                        hVal = 0.42f + (if (rip < 1f) 0.36f else 0.12f) + micro * 0.16f
                    }
                    SurfaceId.CORDURA -> {
                        val molle = if ((y % 16) in 0..2) 0.74f else 1.0f
                        val stitch = if ((y % 16) == 3 && (x % 6) < 2) 1.12f else 1.0f
                        val weave = if (((x + y) and 3) == 0) 0.88f else 1.02f
                        val lum = (212f + fine * 36f) * molle * weave * stitch
                        r = lum; g = lum; b = lum
                        hVal = if (molle < 1f) 0.18f else (0.52f + weave * 0.24f + micro * 0.16f)
                    }
                    SurfaceId.POLYMER -> {
                        val hexCell = (((x / 3) + (y / 3)) and 1)
                        val stipple = hashNoise(x ushr 1, y ushr 1, seed + 41)
                        val lum = 190f + stipple * 44f + hexCell * 12f
                        r = lum; g = lum; b = lum
                        hVal = 0.42f + stipple * 0.40f + hexCell * 0.14f
                    }
                    SurfaceId.LEATHER_GLOVES -> {
                        val seam = if ((y % 18) < 2) 0.72f else 1.0f
                        val grain = smoothNoise(nx * 36f, ny * 36f, 36, seed + 61)
                        val lum = (204f + grain * 36f) * seam
                        r = lum; g = lum; b = lum
                        hVal = if (seam < 1f) 0.16f else (0.52f + grain * 0.30f)
                    }
                    SurfaceId.UNIT_BANNER -> {
                        val edgeX = minOf(nx, 1f - nx)
                        val edgeY = minOf(ny, 1f - ny)
                        val cx = abs(nx - 0.5f)
                        val cy = ny - 0.45f
                        val inBorder = edgeX in 0.05f..0.09f || edgeY in 0.05f..0.09f
                        val inShield = cx < 0.22f * (1f - (cy + 0.20f).coerceIn(0f, 0.55f)) && cy in -0.22f..0.28f
                        val inChevron = cx < 0.14f && abs(cy - cx * 0.6f) < 0.032f
                        when {
                            inBorder || inChevron -> { r = 217f; g = 155f; b = 38f; hVal = 0.85f }
                            inShield -> { r = 34f; g = 58f; b = 94f; hVal = 0.62f }
                            else -> {
                                val pat = 0.90f + fine * 0.12f
                                r = br * pat; g = bg * pat; b = bb * pat
                            }
                        }
                    }
                    SurfaceId.FRAMED_MAP -> {
                        val border = nx < 0.06f || nx > 0.94f || ny < 0.06f || ny > 0.94f
                        val grid = (x % tileStep == 0) || (y % tileStep == 0)
                        val coast = nx * 0.7f + ny * 0.3f + macro * 0.12f
                        when {
                            border -> { r = 40f; g = 46f; b = 54f; hVal = 0.92f }
                            coast > 0.66f -> { r = 58f; g = 74f; b = 82f; hVal = 0.55f }
                            grid -> { r = 74f; g = 112f; b = 138f }
                            else -> { r = 28f; g = 58f; b = 84f }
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
                            rad > 0.46f -> { r = 36f; g = 42f; b = 50f; hVal = 0.90f }
                            rad > 0.42f -> { r = 148f; g = 158f; b = 170f; hVal = 0.95f }
                            hourHand || minHand || tick -> { r = 28f; g = 34f; b = 42f }
                            else -> { r = 232f; g = 236f; b = 242f }
                        }
                    }
                    SurfaceId.FOLIAGE -> {
                        val leaf = smoothNoise(nx * 24f, ny * 24f, 24, seed + 5)
                        val pat = 0.76f + fine * 0.32f + leaf * 0.14f
                        r = br * pat; g = bg * pat; b = bb * pat
                        hVal = fine * 0.6f + leaf * 0.4f
                    }
                    SurfaceId.BRICK -> {
                        val row = y / 16
                        val offset = if (row % 2 == 0) 0 else 16
                        val mortar = (y % 16 < 2) || ((x + offset) % 32 < 2)
                        val brickTint = 0.88f + hashNoise(row, (x + offset) / 32, seed + 19) * 0.24f
                        val pat = if (mortar) 1.18f else ((0.78f + fine * 0.28f) * brickTint)
                        r = br * pat; g = bg * pat; b = bb * pat
                        hVal = if (mortar) 0.12f else (0.68f + fine * 0.26f)
                        rVal = if (mortar) 0.94f else baseRough
                    }
                    SurfaceId.WET_ASPHALT, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO -> {
                        val puddle = smoothNoise(nx * 6f, ny * 6f, 6, seed + 55)
                        val expansionJoint = surface == SurfaceId.POURED_CONCRETE && (x % (tileStep * 4) < 2 || y % (tileStep * 4) < 2)
                        val crack = abs(macro - 0.5f) < 0.016f
                        val pat = when {
                            expansionJoint -> 0.72f
                            crack -> 0.60f
                            surface == SurfaceId.WET_ASPHALT && puddle > 0.62f -> 0.66f
                            else -> 0.84f + fine * 0.26f
                        }
                        r = br * pat; g = bg * pat; b = bb * pat
                        hVal = if (crack || expansionJoint) 0.08f else (0.50f + fine * 0.36f)
                        rVal = if (surface == SurfaceId.WET_ASPHALT && puddle > 0.62f) 0.08f else (baseRough + (fine - 0.5f) * 0.16f)
                    }
                    else -> {
                        val pat = 0.85f + fine * 0.24f
                        r = br * pat; g = bg * pat; b = bb * pat
                    }
                }

                if (surface == SurfaceId.SAFETY_GLASS) a = 120

                albedoPixels[idx] = r.toInt().coerceIn(0, 255).toByte()
                albedoPixels[idx + 1] = g.toInt().coerceIn(0, 255).toByte()
                albedoPixels[idx + 2] = b.toInt().coerceIn(0, 255).toByte()
                albedoPixels[idx + 3] = a.toByte()

                val ax = (x * auxSize) / size
                val aIdx = ay * auxSize + ax
                heightGrid[aIdx] = hVal.coerceIn(0f, 1f)
                roughGrid[aIdx] = rVal.coerceIn(0.06f, 0.98f)
                grimeGrid[aIdx] = grime.coerceIn(0f, 1f)
            }
        }

        val normalPixels = ByteArray(auxSize * auxSize * 4)
        val armPixels = ByteArray(auxSize * auxSize * 4)
        val strength = surface.normalStrength * 2.65f
        val metallicByte = (baseMetal.coerceIn(0f, 1f) * 255f).toInt().toByte()

        for (y in 0 until auxSize) {
            val ym = (y - 1 + auxSize) % auxSize
            val yp = (y + 1) % auxSize
            for (x in 0 until auxSize) {
                val xm = (x - 1 + auxSize) % auxSize
                val xp = (x + 1) % auxSize
                val idx = y * auxSize + x
                val pIdx = idx * 4

                val hL = heightGrid[y * auxSize + xm]
                val hR = heightGrid[y * auxSize + xp]
                val hD = heightGrid[ym * auxSize + x]
                val hU = heightGrid[yp * auxSize + x]
                val dx = (hL - hR) * strength
                val dy = (hD - hU) * strength
                val len = sqrt(dx * dx + dy * dy + 1f)
                val nx = ((dx / len) * 0.5f + 0.5f) * 255f
                val ny = ((dy / len) * 0.5f + 0.5f) * 255f
                val nz = ((1f / len) * 0.5f + 0.5f) * 255f
                normalPixels[pIdx] = nx.toInt().coerceIn(0, 255).toByte()
                normalPixels[pIdx + 1] = ny.toInt().coerceIn(0, 255).toByte()
                normalPixels[pIdx + 2] = nz.toInt().coerceIn(0, 255).toByte()
                normalPixels[pIdx + 3] = 255.toByte()

                val ao = (0.44f + heightGrid[idx] * 0.56f).coerceIn(0.35f, 1f)
                armPixels[pIdx] = (ao * 255f).toInt().coerceIn(0, 255).toByte()
                armPixels[pIdx + 1] = (roughGrid[idx] * 255f).toInt().coerceIn(0, 255).toByte()
                armPixels[pIdx + 2] = metallicByte
                armPixels[pIdx + 3] = (grimeGrid[idx] * 255f).toInt().coerceIn(0, 255).toByte()
            }
        }

        return RawPbrBuffers(albedoPixels, normalPixels, armPixels, size, auxSize)
    }

    private fun createSkinPbrRaw(size: Int): RawPbrBuffers {
        val albedo = ByteArray(size * size * 4)
        val normal = ByteArray(size * size * 4)
        val arm = ByteArray(size * size * 4)
        val hGrid = FloatArray(size * size)
        val seed = 918273
        val inv = 1f / size

        for (y in 0 until size) {
            val ny = y * inv
            for (x in 0 until size) {
                val nx = x * inv
                val idx = y * size + x
                val pIdx = idx * 4

                val macro = fbmTileable(nx, ny, seed, 6)
                val pore = hashNoise(x, y, seed + 17)
                val microVein = smoothNoise(nx * 14f, ny * 14f, 14, seed + 71)
                val blush = smoothNoise(nx * 4f, ny * 4f, 4, seed + 41)
                val r = (245f - (1f - pore) * 14f + blush * 12f).coerceIn(195f, 255f)
                val g = (231f - (1f - pore) * 18f - blush * 6f - (1f - microVein) * 5f).coerceIn(178f, 255f)
                val b = (222f - (1f - pore) * 20f - blush * 9f).coerceIn(168f, 255f)

                albedo[pIdx] = r.toInt().toByte()
                albedo[pIdx + 1] = g.toInt().toByte()
                albedo[pIdx + 2] = b.toInt().toByte()
                albedo[pIdx + 3] = 255.toByte()

                hGrid[idx] = (0.55f + macro * 0.25f - (1f - pore) * 0.24f).coerceIn(0f, 1f)
            }
        }

        for (y in 0 until size) {
            val ym = (y - 1 + size) % size
            val yp = (y + 1) % size
            for (x in 0 until size) {
                val xm = (x - 1 + size) % size
                val xp = (x + 1) % size
                val idx = y * size + x
                val pIdx = idx * 4
                val dx = (hGrid[y * size + xm] - hGrid[y * size + xp]) * 1.5f
                val dy = (hGrid[ym * size + x] - hGrid[yp * size + x]) * 1.5f
                val len = sqrt(dx * dx + dy * dy + 1f)
                normal[pIdx] = (((dx / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                normal[pIdx + 1] = (((dy / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                normal[pIdx + 2] = (((1f / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                normal[pIdx + 3] = 255.toByte()

                val ao = (0.70f + hGrid[idx] * 0.30f)
                val rough = 0.40f + (1f - hGrid[idx]) * 0.24f
                arm[pIdx] = (ao * 255f).toInt().coerceIn(0, 255).toByte()
                arm[pIdx + 1] = (rough * 255f).toInt().coerceIn(0, 255).toByte()
                arm[pIdx + 2] = 0
                arm[pIdx + 3] = 16
            }
        }

        return RawPbrBuffers(albedo, normal, arm, size, size)
    }

    private fun createBloodSplatterRaw(size: Int): RawTexBuffer {
        val pixels = ByteArray(size * size * 4)
        val inv = 1f / size
        val seed = 447711
        for (y in 0 until size) {
            val dy = y * inv - 0.5f
            for (x in 0 until size) {
                val dx = x * inv - 0.5f
                val idx = (y * size + x) * 4
                val rDist = sqrt(dx * dx + dy * dy)
                val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat()
                val rays = abs(sin(angle * 7.0)).toFloat() * 0.14f + abs(cos(angle * 11.0)).toFloat() * 0.08f
                val n = fbmTileable(x * inv, y * inv, seed, 8)
                val core = (1f - (rDist / (0.28f + rays + n * 0.18f))).coerceIn(0f, 1f)
                val droplet = if (rDist < 0.46f && n > 0.72f) 0.85f else 0f
                val alpha = ((core * 1.45f + droplet).coerceIn(0f, 1f) * 245f).toInt()
                val shade = 0.55f + core * 0.45f
                pixels[idx] = (145 * shade).toInt().coerceIn(0, 255).toByte()
                pixels[idx + 1] = (10 * shade).toInt().coerceIn(0, 255).toByte()
                pixels[idx + 2] = (12 * shade).toInt().coerceIn(0, 255).toByte()
                pixels[idx + 3] = alpha.toByte()
            }
        }
        return RawTexBuffer(pixels, size)
    }

    private fun uploadPbrRaw(raw: RawPbrBuffers, isFullRes: Boolean): PbrTexturePack {
        return PbrTexturePack(
            albedoTex = uploadRgbaTexture(raw.albedo, raw.albedoSize, mipmap = true),
            normalTex = uploadRgbaTexture(raw.normal, raw.auxSize, mipmap = true),
            armTex = uploadRgbaTexture(raw.arm, raw.auxSize, mipmap = false),
            isFullRes = isFullRes
        )
    }

    private fun uploadRgbaTexture(pixels: ByteArray, size: Int, mipmap: Boolean, clampEdge: Boolean = false): Int {
        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(
            GLES30.GL_TEXTURE_2D,
            GLES30.GL_TEXTURE_MIN_FILTER,
            if (mipmap) GLES30.GL_LINEAR_MIPMAP_LINEAR else GLES30.GL_LINEAR
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        val wrap = if (clampEdge) GLES30.GL_CLAMP_TO_EDGE else GLES30.GL_REPEAT
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)

        if (scratchBuf.capacity() < pixels.size) {
            scratchBuf = ByteBuffer.allocateDirect(pixels.size).order(ByteOrder.nativeOrder())
        }
        scratchBuf.clear()
        scratchBuf.put(pixels)
        scratchBuf.flip()
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA,
            size, size, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, scratchBuf
        )
        if (mipmap) GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        return texId
    }
}
