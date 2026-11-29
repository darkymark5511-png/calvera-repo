package com.example.data

enum class SurfaceId(
    val penetrationRetention: Float,
    val ricochetChance: Float,
    val baseColorHex: Int,
    val roughness: Float,
    val footstepSound: String,
    val metallic: Float = 0.0f,
    val normalStrength: Float = 1.0f,
    val grimeAmount: Float = 0.25f,
    val uvRepeat: Float = 1.0f
) {
    WET_ASPHALT(0.10f, 0.25f, 0xFF232830.toInt(), 0.26f, "WET", 0.04f, 1.25f, 0.45f, 1.6f),
    CRACKED_STUCCO(0.32f, 0.12f, 0xFF9C9488.toInt(), 0.86f, "CONCRETE", 0.0f, 1.35f, 0.36f, 1.4f),
    POURED_CONCRETE(0.10f, 0.35f, 0xFF6A7078.toInt(), 0.78f, "CONCRETE", 0.02f, 1.20f, 0.34f, 1.5f),
    PAINTED_DRYWALL(0.80f, 0.02f, 0xFFCFD6DE.toInt(), 0.60f, "TILE", 0.0f, 0.65f, 0.16f, 1.4f),
    DRYWALL_WAINSCOT(0.80f, 0.02f, 0xFF3A434E.toInt(), 0.50f, "TILE", 0.03f, 0.90f, 0.24f, 1.2f),
    PLYWOOD(0.60f, 0.04f, 0xFF8C6B49.toInt(), 0.74f, "WOOD", 0.0f, 1.10f, 0.32f, 1.3f),
    WOOD_DOOR(0.65f, 0.04f, 0xFF634832.toInt(), 0.52f, "WOOD", 0.0f, 1.05f, 0.22f, 1.0f),
    WOOD_LAMINATE(0.60f, 0.05f, 0xFF7B593B.toInt(), 0.40f, "WOOD", 0.0f, 0.85f, 0.14f, 1.5f),
    PARQUET(0.58f, 0.06f, 0xFF6E4E33.toInt(), 0.36f, "WOOD", 0.0f, 0.95f, 0.15f, 1.8f),
    CARPET(0.65f, 0.00f, 0xFF3E4752.toInt(), 0.90f, "CARPET", 0.0f, 1.05f, 0.20f, 2.2f),
    OAK_VENEER(0.62f, 0.05f, 0xFF8C663F.toInt(), 0.46f, "WOOD", 0.0f, 0.90f, 0.16f, 1.2f),
    BRUSHED_STEEL(0.05f, 0.55f, 0xFF86909C.toInt(), 0.28f, "METAL", 0.86f, 0.80f, 0.14f, 1.4f),
    PAINTED_STEEL(0.05f, 0.45f, 0xFF424E5C.toInt(), 0.40f, "METAL", 0.52f, 0.75f, 0.22f, 1.2f),
    RUSTED_METAL(0.08f, 0.30f, 0xFF634638.toInt(), 0.82f, "METAL", 0.38f, 1.40f, 0.55f, 1.5f),
    CERAMIC_TILE(0.38f, 0.18f, 0xFFB8C0C8.toInt(), 0.24f, "TILE", 0.02f, 1.10f, 0.18f, 2.0f),
    SLATE_TILE(0.25f, 0.22f, 0xFF3E4956.toInt(), 0.22f, "TILE", 0.04f, 1.15f, 0.20f, 1.8f),
    QUILTED_LEATHER(0.70f, 0.00f, 0xFF532B33.toInt(), 0.38f, "CARPET", 0.0f, 1.00f, 0.16f, 1.6f),
    GLOSSY_LACQUER(0.55f, 0.12f, 0xFF28313C.toInt(), 0.16f, "TILE", 0.10f, 0.35f, 0.08f, 1.0f),
    SAFETY_GLASS(0.70f, 0.08f, 0xFF87AFC4.toInt(), 0.08f, "TILE", 0.12f, 0.20f, 0.04f, 1.0f),
    CAR_BODY(0.40f, 0.28f, 0xFF344557.toInt(), 0.26f, "METAL", 0.72f, 0.45f, 0.14f, 1.0f),
    BRICK(0.30f, 0.22f, 0xFF7A4136.toInt(), 0.86f, "CONCRETE", 0.0f, 1.45f, 0.38f, 1.8f),
    RUBBER(0.75f, 0.02f, 0xFF232830.toInt(), 0.68f, "CARPET", 0.0f, 0.70f, 0.22f, 1.5f),
    POLYMER(0.60f, 0.05f, 0xFF2A3038.toInt(), 0.42f, "TILE", 0.04f, 0.80f, 0.12f, 1.8f),
    CORDURA(0.85f, 0.00f, 0xFF323A43.toInt(), 0.85f, "CARPET", 0.0f, 1.10f, 0.18f, 2.4f),
    UNIFORM_FABRIC(0.92f, 0.00f, 0xFF26364B.toInt(), 0.88f, "CARPET", 0.0f, 1.05f, 0.16f, 2.4f),
    LEATHER_GLOVES(0.88f, 0.00f, 0xFF342924.toInt(), 0.52f, "CARPET", 0.02f, 0.90f, 0.18f, 2.0f),
    UNIT_BANNER(0.90f, 0.00f, 0xFF1A2D4A.toInt(), 0.72f, "CARPET", 0.0f, 0.75f, 0.10f, 1.0f),
    FRAMED_MAP(0.80f, 0.00f, 0xFF20384E.toInt(), 0.42f, "TILE", 0.0f, 0.40f, 0.06f, 1.0f),
    WALL_CLOCK(0.70f, 0.05f, 0xFFD9DFE6.toInt(), 0.30f, "TILE", 0.08f, 0.35f, 0.04f, 1.0f),
    FOLIAGE(0.92f, 0.00f, 0xFF2E5C3B.toInt(), 0.78f, "CARPET", 0.0f, 1.05f, 0.14f, 1.6f),
    CEILING_PANEL(0.80f, 0.00f, 0xFFE8EEF5.toInt(), 0.42f, "TILE", 0.0f, 0.85f, 0.14f, 2.0f)
}

object MaterialsDB {
    fun get(id: SurfaceId): SurfaceId = id

    fun penetrationFactor(surface: SurfaceId): Float = surface.penetrationRetention

    fun canRicochet(surface: SurfaceId): Boolean =
        surface == SurfaceId.POURED_CONCRETE ||
            surface == SurfaceId.BRUSHED_STEEL ||
            surface == SurfaceId.PAINTED_STEEL ||
            surface == SurfaceId.RUSTED_METAL
}
