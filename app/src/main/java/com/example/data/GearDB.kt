package com.example.data

import com.example.core.HitZone
import com.example.core.OperatorAppearance
import com.example.core.PlayerLoadout

data class UniformDef(val id: String, val name: String, val primaryColor: Int, val accentColor: Int, val weightKg: Float)

data class ArmorDef(
    val id: String,
    val name: String,
    val slot: String,
    val weightKg: Float,
    val zoneProtection: Map<HitZone, Float>,
    val hasShield: Boolean = false
)

data class MaskDef(val id: String, val name: String, val blocksGas: Boolean, val weightKg: Float)
data class AccessoryDef(val id: String, val name: String, val weightKg: Float, val tag: String)

object GearDB {
    val skinTones: List<Int> = listOf(
        0xFFF1C9A8.toInt(),
        0xFFD9A57C.toInt(),
        0xFFB97E56.toInt(),
        0xFF8C5A3C.toInt(),
        0xFF66402B.toInt(),
        0xFF472C1E.toInt()
    )

    val hairStyles: List<String> = listOf(
        "Buzz", "Short Crop", "Fade", "Side Part", "Low Bun", "High Bun", "Curly Crop", "Shaved"
    )

    val facialHairs: List<String> = listOf(
        "Clean Shaven", "Stubble", "Short Beard", "Goatee", "Mustache", "Full Beard"
    )

    val eyeColors: List<Int> = listOf(
        0xFF3E2B1E.toInt(),
        0xFF2D4B63.toInt(),
        0xFF3B5A3A.toInt(),
        0xFF5D4629.toInt(),
        0xFF4C535A.toInt()
    )

    val bodyBuilds: List<String> = listOf("lean", "standard", "heavy")

    val uniforms: List<UniformDef> = listOf(
        UniformDef("uni_navy_tactical", "Calvera Navy Tactical", 0xFF1F2B3D.toInt(), 0xFF334357.toInt(), 1.6f),
        UniformDef("uni_slate_urban", "Slate Urban Ripstop", 0xFF333B44.toInt(), 0xFF4C5662.toInt(), 1.6f),
        UniformDef("uni_charcoal_night", "Charcoal Night Ops", 0xFF1A1E24.toInt(), 0xFF2E353F.toInt(), 1.5f),
        UniformDef("uni_olive_harbor", "Harbor Olive BDU", 0xFF2F3A2F.toInt(), 0xFF465445.toInt(), 1.7f),
        UniformDef("uni_sand_marina", "Sandstone Response", 0xFF5D5346.toInt(), 0xFF7A6D5D.toInt(), 1.6f),
        UniformDef("uni_rain_shell", "Coastal Foul-Weather", 0xFF22303A.toInt(), 0xFFD99B26.toInt(), 1.9f)
    )

    val torsoArmors: List<ArmorDef> = listOf(
        ArmorDef("armor_light", "Light Concealed Vest", "TORSO", 2.2f, mapOf(HitZone.TORSO to 28f)),
        ArmorDef("armor_medium_plate", "Medium Plate Carrier", "TORSO", 4.8f, mapOf(HitZone.TORSO to 52f)),
        ArmorDef("armor_heavy_plate", "Heavy Plate Carrier", "TORSO", 7.6f, mapOf(HitZone.TORSO to 74f, HitZone.NECK to 25f)),
        ArmorDef("armor_shield", "Ballistic Shield + Carrier", "TORSO", 11.5f, mapOf(HitZone.TORSO to 82f, HitZone.ARMS to 55f, HitZone.HEAD to 40f), hasShield = true)
    )

    val helmets: List<ArmorDef> = listOf(
        ArmorDef("helm_none", "Headset Cap Only", "HEAD", 0.3f, emptyMap()),
        ArmorDef("helm_low_profile", "Low-Profile Helmet", "HEAD", 1.2f, mapOf(HitZone.HEAD to 45f)),
        ArmorDef("helm_full_face", "Full-Face Visor Helmet", "HEAD", 2.1f, mapOf(HitZone.HEAD to 72f, HitZone.NECK to 20f))
    )

    val limbGuards: List<ArmorDef> = listOf(
        ArmorDef("limb_none", "Standard Pads", "LIMB", 0.3f, emptyMap()),
        ArmorDef("limb_arm_thigh", "Arm & Thigh Guards", "LIMB", 1.8f, mapOf(HitZone.ARMS to 35f, HitZone.LEGS to 35f)),
        ArmorDef("limb_full_neck", "Arm, Thigh & Neck Collar", "LIMB", 2.6f, mapOf(HitZone.ARMS to 42f, HitZone.LEGS to 42f, HitZone.NECK to 45f))
    )

    val masks: List<MaskDef> = listOf(
        MaskDef("mask_none", "Open Face", false, 0.0f),
        MaskDef("mask_balaclava", "Mesh Balaclava", false, 0.1f),
        MaskDef("mask_half_wrap", "Lower Face Wrap", false, 0.1f),
        MaskDef("mask_gaiter", "Slate Neck Gaiter", false, 0.1f),
        MaskDef("mask_fr4_resp", "FR-4 Respirator", true, 0.7f),
        MaskDef("mask_visor_seal", "Sealed Tactical Hood", true, 0.8f)
    )

    val accessories: List<AccessoryDef> = listOf(
        AccessoryDef("acc_earpiece", "Comms Earpiece", 0.15f, "COMMS"),
        AccessoryDef("acc_goggles", "Ballistic Goggles", 0.20f, "EYEPRO"),
        AccessoryDef("acc_med_pouch", "Med Pouch", 0.55f, "MED"),
        AccessoryDef("acc_cuffs", "Dual Zip Cuffs", 0.25f, "CUFFS"),
        AccessoryDef("acc_body_cam", "Chest Body Cam", 0.18f, "BODYCAM"),
        AccessoryDef("acc_knife", "Tactical Knife", 0.30f, "KNIFE"),
        AccessoryDef("acc_tm1_thermal", "TM-1 Thermal Clip", 0.45f, "THERMAL"),
        AccessoryDef("acc_hydro_pack", "Assault Hydration Pack", 1.40f, "PACK")
    )

    fun computeTotalWeightKg(loadout: PlayerLoadout, appearance: OperatorAppearance): Float {
        var total = 0f
        total += CatalogDB.findWeapon(loadout.primaryId)?.weightKg ?: 0f
        total += CatalogDB.findWeapon(loadout.sidearmId)?.weightKg ?: 0f
        total += CatalogDB.findWeapon(loadout.nonLethalId)?.weightKg ?: 0f
        total += (CatalogDB.findGrenade(loadout.grenadeId)?.weightKg ?: 0f) * 2f
        loadout.equipmentIds.forEach { total += CatalogDB.findEquipment(it)?.weightKg ?: 0f }
        loadout.primaryAttachments.values.forEach { total += CatalogDB.findAttachment(it)?.weightKg ?: 0f }
        loadout.sidearmAttachments.values.forEach { total += CatalogDB.findAttachment(it)?.weightKg ?: 0f }
        total += uniforms.firstOrNull { it.id == appearance.uniformId }?.weightKg ?: 1.6f
        total += torsoArmors.firstOrNull { it.id == appearance.torsoArmorId }?.weightKg ?: 4.8f
        total += helmets.firstOrNull { it.id == appearance.helmetId }?.weightKg ?: 1.2f
        total += limbGuards.firstOrNull { it.id == appearance.limbGuardId }?.weightKg ?: 0.3f
        total += masks.firstOrNull { it.id == appearance.maskId }?.weightKg ?: 0f
        appearance.accessoryIds.forEach { id ->
            total += accessories.firstOrNull { it.id == id }?.weightKg ?: 0f
        }
        return total
    }

    fun speedMultiplierForWeight(weightKg: Float): Float =
        (1.08f - (weightKg * 0.015f)).coerceIn(0.68f, 1.05f)

    fun staminaMultiplierForWeight(weightKg: Float): Float =
        (1.10f - (weightKg * 0.018f)).coerceIn(0.60f, 1.05f)

    fun protectionForZone(appearance: OperatorAppearance, zone: HitZone): Float {
        var pct = 0f
        pct += torsoArmors.firstOrNull { it.id == appearance.torsoArmorId }?.zoneProtection?.get(zone) ?: 0f
        pct += helmets.firstOrNull { it.id == appearance.helmetId }?.zoneProtection?.get(zone) ?: 0f
        pct += limbGuards.firstOrNull { it.id == appearance.limbGuardId }?.zoneProtection?.get(zone) ?: 0f
        return pct.coerceIn(0f, 95f)
    }

    fun hasBodyCam(appearance: OperatorAppearance): Boolean =
        "acc_body_cam" in appearance.accessoryIds

    fun hasTacticalKnife(appearance: OperatorAppearance): Boolean =
        "acc_knife" in appearance.accessoryIds

    fun hasGasRespirator(appearance: OperatorAppearance): Boolean =
        masks.firstOrNull { it.id == appearance.maskId }?.blocksGas == true

    fun hasAntiFlashGoggles(appearance: OperatorAppearance): Boolean =
        "acc_goggles" in appearance.accessoryIds ||
            appearance.maskId == "mask_visor_seal" ||
            appearance.helmetId == "helm_full_face"
}
