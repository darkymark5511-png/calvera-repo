package com.example.data

enum class SurfaceId(
    val penetrationRetention: Float,
    val ricochetChance: Float,
    val baseColorHex: Int,
    val roughness: Float,
    val footstepSound: String
) {
    WET_ASPHALT(0.10f, 0.25f, 0xFF232830.toInt(), 0.28f, "WET"),
    CRACKED_STUCCO(0.32f, 0.12f, 0xFF9C9488.toInt(), 0.85f, "CONCRETE"),
    POURED_CONCRETE(0.10f, 0.35f, 0xFF6A7078.toInt(), 0.78f, "CONCRETE"),
    PAINTED_DRYWALL(0.80f, 0.02f, 0xFFCFD6DE.toInt(), 0.58f, "TILE"),
    DRYWALL_WAINSCOT(0.80f, 0.02f, 0xFF3A434E.toInt(), 0.52f, "TILE"),
    PLYWOOD(0.60f, 0.04f, 0xFF8C6B49.toInt(), 0.72f, "WOOD"),
    WOOD_DOOR(0.65f, 0.04f, 0xFF634832.toInt(), 0.56f, "WOOD"),
    WOOD_LAMINATE(0.60f, 0.05f, 0xFF7B593B.toInt(), 0.42f, "WOOD"),
    PARQUET(0.58f, 0.06f, 0xFF6E4E33.toInt(), 0.38f, "WOOD"),
    CARPET(0.65f, 0.00f, 0xFF3E4752.toInt(), 0.88f, "CARPET"),
    OAK_VENEER(0.62f, 0.05f, 0xFF8C663F.toInt(), 0.48f, "WOOD"),
    BRUSHED_STEEL(0.05f, 0.55f, 0xFF86909C.toInt(), 0.30f, "METAL"),
    PAINTED_STEEL(0.05f, 0.45f, 0xFF424E5C.toInt(), 0.42f, "METAL"),
    RUSTED_METAL(0.08f, 0.30f, 0xFF634638.toInt(), 0.80f, "METAL"),
    CERAMIC_TILE(0.38f, 0.18f, 0xFFB8C0C8.toInt(), 0.25f, "TILE"),
    SLATE_TILE(0.25f, 0.22f, 0xFF3E4956.toInt(), 0.22f, "TILE"),
    QUILTED_LEATHER(0.70f, 0.00f, 0xFF532B33.toInt(), 0.40f, "CARPET"),
    GLOSSY_LACQUER(0.55f, 0.12f, 0xFF28313C.toInt(), 0.16f, "TILE"),
    SAFETY_GLASS(0.70f, 0.08f, 0xFF87AFC4.toInt(), 0.08f, "TILE"),
    CAR_BODY(0.40f, 0.28f, 0xFF344557.toInt(), 0.30f, "METAL"),
    BRICK(0.30f, 0.22f, 0xFF7A4136.toInt(), 0.86f, "CONCRETE"),
    RUBBER(0.75f, 0.02f, 0xFF232830.toInt(), 0.68f, "CARPET"),
    POLYMER(0.60f, 0.05f, 0xFF2A3038.toInt(), 0.42f, "TILE"),
    CORDURA(0.85f, 0.00f, 0xFF323A43.toInt(), 0.85f, "CARPET"),
    UNIFORM_FABRIC(0.92f, 0.00f, 0xFF26364B.toInt(), 0.88f, "CARPET"),
    LEATHER_GLOVES(0.88f, 0.00f, 0xFF342924.toInt(), 0.55f, "CARPET"),
    UNIT_BANNER(0.90f, 0.00f, 0xFF1A2D4A.toInt(), 0.72f, "CARPET"),
    FRAMED_MAP(0.80f, 0.00f, 0xFF20384E.toInt(), 0.42f, "TILE"),
    WALL_CLOCK(0.70f, 0.05f, 0xFFD9DFE6.toInt(), 0.30f, "TILE"),
    FOLIAGE(0.92f, 0.00f, 0xFF2E5C3B.toInt(), 0.78f, "CARPET"),
    CEILING_PANEL(0.80f, 0.00f, 0xFFE8EEF5.toInt(), 0.35f, "TILE")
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
