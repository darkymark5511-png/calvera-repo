package com.example.data

import com.example.core.FireMode

enum class WeaponCategory {
    PRIMARY,
    SIDEARM,
    NON_LETHAL
}

enum class WeaponClass {
    SMG,
    CARBINE,
    BATTLE_RIFLE,
    MARKSMAN,
    SHOTGUN,
    LMG,
    PISTOL,
    REVOLVER,
    CED,
    BATON,
    GEL_LAUNCHER
}

enum class AttachmentSlot {
    OPTIC,
    LASER,
    LIGHT,
    MUZZLE,
    GRIP,
    STOCK,
    MAGAZINE,
    SLING
}

data class WeaponDef(
    val id: String,
    val name: String,
    val manufacturer: String,
    val category: WeaponCategory,
    val weaponClass: WeaponClass,
    val caliber: String,
    val unlockMission: String,
    val price: Int,
    val damage: Float,
    val effectiveRange: Float,
    val rpm: Int,
    val magSize: Int,
    val reloadSec: Float,
    val weightKg: Float,
    val recoilKick: Float,
    val spreadDeg: Float,
    val fireModes: List<FireMode>,
    val isNonLethal: Boolean = false,
    val pellets: Int = 1,
    val barrelLengthM: Float = 0.28f
)

data class GrenadeDef(
    val id: String,
    val name: String,
    val manufacturer: String,
    val unlockMission: String,
    val price: Int,
    val radiusM: Float,
    val durationSec: Float,
    val weightKg: Float,
    val type: String
)

data class EquipmentDef(
    val id: String,
    val name: String,
    val manufacturer: String,
    val unlockMission: String,
    val price: Int,
    val weightKg: Float,
    val slotTag: String
)

data class AttachmentDef(
    val id: String,
    val name: String,
    val manufacturer: String,
    val slot: AttachmentSlot,
    val unlockMission: String,
    val price: Int,
    val weightKg: Float,
    val compatibleClasses: Set<WeaponClass>,
    val recoilMult: Float = 1.0f,
    val zoomFovMult: Float = 1.0f,
    val suppressed: Boolean = false,
    val extraMagRounds: Int = 0
)

object CatalogDB {
    val primaries: List<WeaponDef> = listOf(
        WeaponDef("vantor_ks9", "Vantor KS-9 SMG", "Vantor", WeaponCategory.PRIMARY, WeaponClass.SMG, "9x19mm", "START", 0, 26f, 45f, 800, 30, 1.9f, 2.5f, 0.28f, 1.4f, listOf(FireMode.SEMI, FireMode.AUTO), barrelLengthM = 0.22f),
        WeaponDef("harlan_mx7", "Harlan MX-7 SMG", "Harlan", WeaponCategory.PRIMARY, WeaponClass.SMG, "4.6x30mm", "m02", 500, 29f, 55f, 850, 35, 2.0f, 2.4f, 0.25f, 1.2f, listOf(FireMode.SEMI, FireMode.BURST, FireMode.AUTO), barrelLengthM = 0.21f),
        WeaponDef("kestrel_mp45", "Kestrel MP-45 SMG", "Kestrel", WeaponCategory.PRIMARY, WeaponClass.SMG, ".45 ACP", "m02", 500, 32f, 48f, 740, 26, 2.0f, 2.6f, 0.30f, 1.35f, listOf(FireMode.SEMI, FireMode.BURST, FireMode.AUTO), barrelLengthM = 0.23f),
        WeaponDef("corvane_pm40", "Corvane PM-40 SMG", "Corvane", WeaponCategory.PRIMARY, WeaponClass.SMG, "10mm", "m05", 1500, 34f, 50f, 680, 30, 2.1f, 2.8f, 0.35f, 1.3f, listOf(FireMode.SEMI, FireMode.AUTO), barrelLengthM = 0.24f),
        WeaponDef("corvane_ar5", "Corvane AR-5 Carbine", "Corvane", WeaponCategory.PRIMARY, WeaponClass.CARBINE, "5.56x45mm", "m02", 500, 38f, 90f, 720, 30, 2.2f, 3.1f, 0.42f, 0.9f, listOf(FireMode.SEMI, FireMode.BURST, FireMode.AUTO), barrelLengthM = 0.34f),
        WeaponDef("aegis_mk18", "Aegis MK-18 CQB Carbine", "Aegis", WeaponCategory.PRIMARY, WeaponClass.CARBINE, "5.56x45mm", "m03", 500, 40f, 88f, 780, 30, 2.0f, 2.9f, 0.37f, 0.85f, listOf(FireMode.SEMI, FireMode.BURST, FireMode.AUTO), barrelLengthM = 0.27f),
        WeaponDef("ridgemont_rc16", "Ridgemont RC-16 Carbine", "Ridgemont", WeaponCategory.PRIMARY, WeaponClass.CARBINE, "5.56x45mm", "m04", 1500, 41f, 100f, 750, 30, 2.1f, 3.0f, 0.38f, 0.8f, listOf(FireMode.SEMI, FireMode.BURST, FireMode.AUTO), barrelLengthM = 0.36f),
        WeaponDef("halvard_hx556", "Halvard HX-556 Carbine", "Halvard", WeaponCategory.PRIMARY, WeaponClass.CARBINE, "5.56x45mm", "m05", 1500, 43f, 105f, 700, 30, 2.0f, 3.2f, 0.36f, 0.75f, listOf(FireMode.SEMI, FireMode.BURST, FireMode.AUTO), barrelLengthM = 0.37f),
        WeaponDef("vanguard_m4t", "Vanguard M4-T Tactical Carbine", "Vanguard", WeaponCategory.PRIMARY, WeaponClass.CARBINE, "5.56x45mm", "m06", 3500, 45f, 112f, 730, 30, 2.0f, 3.1f, 0.34f, 0.70f, listOf(FireMode.SEMI, FireMode.BURST, FireMode.AUTO), barrelLengthM = 0.38f),
        WeaponDef("brennock_b762", "Brennock B-762 Battle Rifle", "Brennock", WeaponCategory.PRIMARY, WeaponClass.BATTLE_RIFLE, "7.62x51mm", "m04", 1500, 58f, 130f, 540, 20, 2.5f, 4.1f, 0.68f, 0.7f, listOf(FireMode.SEMI, FireMode.BURST, FireMode.AUTO), barrelLengthM = 0.44f),
        WeaponDef("ridgemont_dm3", "Ridgemont DM-3 Marksman Rifle", "Ridgemont", WeaponCategory.PRIMARY, WeaponClass.MARKSMAN, "7.62x51mm", "m02", 500, 64f, 150f, 320, 15, 2.4f, 4.3f, 0.62f, 0.4f, listOf(FireMode.SEMI), barrelLengthM = 0.48f),
        WeaponDef("sallow_sp308", "Sallow SP-308 Bolt-Action", "Sallow Precision", WeaponCategory.PRIMARY, WeaponClass.MARKSMAN, ".308", "m06", 3500, 88f, 190f, 52, 5, 2.9f, 4.7f, 0.85f, 0.15f, listOf(FireMode.SEMI), barrelLengthM = 0.56f),
        WeaponDef("quarrel_q338", "Quarrel Works Q-338 Long-Range Rifle", "Quarrel Works", WeaponCategory.PRIMARY, WeaponClass.MARKSMAN, ".338", "m07", 3500, 105f, 240f, 44, 5, 3.1f, 5.4f, 0.96f, 0.10f, listOf(FireMode.SEMI), barrelLengthM = 0.62f),
        WeaponDef("brennan_bv12", "Brennan Vale BV-12 Pump Shotgun", "Brennan Vale", WeaponCategory.PRIMARY, WeaponClass.SHOTGUN, "12-Gauge", "m06", 3500, 22f, 30f, 75, 8, 2.8f, 3.6f, 0.90f, 4.2f, listOf(FireMode.SEMI), pellets = 8, barrelLengthM = 0.45f),
        WeaponDef("torque_12s", "Torque 12S Semi-Auto Shotgun", "Torque", WeaponCategory.PRIMARY, WeaponClass.SHOTGUN, "12-Gauge", "m03", 500, 19f, 28f, 220, 7, 2.6f, 3.8f, 0.84f, 4.6f, listOf(FireMode.SEMI), pellets = 8, barrelLengthM = 0.44f),
        WeaponDef("kodiak_m880", "Kodiak M880 Tactical Shotgun", "Kodiak", WeaponCategory.PRIMARY, WeaponClass.SHOTGUN, "12-Gauge", "m05", 1500, 21f, 32f, 110, 8, 2.5f, 3.5f, 0.86f, 3.8f, listOf(FireMode.SEMI), pellets = 8, barrelLengthM = 0.48f),
        WeaponDef("ironwood_iw12", "Ironwood IW-12 Breaching Shotgun", "Ironwood", WeaponCategory.PRIMARY, WeaponClass.SHOTGUN, "12-Gauge Breaching", "m04", 1500, 24f, 18f, 95, 5, 2.3f, 2.9f, 0.78f, 5.2f, listOf(FireMode.SEMI), pellets = 6, barrelLengthM = 0.30f),
        WeaponDef("hollow_hf5", "Hollow Forge HF-5 LMG", "Hollow Forge", WeaponCategory.PRIMARY, WeaponClass.LMG, "5.56x45mm", "m06", 3500, 42f, 120f, 760, 100, 4.1f, 6.2f, 0.52f, 1.35f, listOf(FireMode.AUTO), barrelLengthM = 0.46f)
    )

    val sidearms: List<WeaponDef> = listOf(
        WeaponDef("vantor_p9", "Vantor P-9", "Vantor", WeaponCategory.SIDEARM, WeaponClass.PISTOL, "9x19mm", "START", 0, 24f, 35f, 380, 15, 1.5f, 0.85f, 0.24f, 1.5f, listOf(FireMode.SEMI), barrelLengthM = 0.14f),
        WeaponDef("valkyrie_sp22", "Valkyrie SP-22", "Valkyrie", WeaponCategory.SIDEARM, WeaponClass.PISTOL, "9x19mm", "m02", 500, 26f, 36f, 400, 18, 1.45f, 0.88f, 0.22f, 1.35f, listOf(FireMode.SEMI), barrelLengthM = 0.145f),
        WeaponDef("halvard_h40", "Halvard H-40", "Halvard", WeaponCategory.SIDEARM, WeaponClass.PISTOL, ".40", "m03", 500, 30f, 38f, 340, 13, 1.6f, 0.92f, 0.30f, 1.4f, listOf(FireMode.SEMI), barrelLengthM = 0.15f),
        WeaponDef("ironside_45", "Ironside 45", "Ironside", WeaponCategory.SIDEARM, WeaponClass.PISTOL, ".45", "m04", 1500, 35f, 35f, 300, 8, 1.6f, 1.05f, 0.36f, 1.3f, listOf(FireMode.SEMI), barrelLengthM = 0.15f),
        WeaponDef("brennock_p45", "Brennock P45 Tactical", "Brennock", WeaponCategory.SIDEARM, WeaponClass.PISTOL, ".45 ACP", "m05", 1500, 38f, 40f, 310, 12, 1.55f, 1.02f, 0.34f, 1.25f, listOf(FireMode.SEMI), barrelLengthM = 0.155f),
        WeaponDef("marshal_r6", "Marshal R-6 Revolver", "Marshal", WeaponCategory.SIDEARM, WeaponClass.REVOLVER, ".357", "m05", 1500, 44f, 45f, 210, 6, 2.2f, 1.15f, 0.46f, 1.1f, listOf(FireMode.SEMI), barrelLengthM = 0.16f)
    )

    val nonLethals: List<WeaponDef> = listOf(
        WeaponDef("arcpulse_x2", "Arc-Pulse X2 CED", "Arc-Pulse", WeaponCategory.NON_LETHAL, WeaponClass.CED, "Conductive Dart", "START", 0, 2f, 9f, 60, 2, 1.8f, 0.45f, 0.08f, 0.8f, listOf(FireMode.SEMI), isNonLethal = true, barrelLengthM = 0.16f),
        WeaponDef("tamarack_24", "Tamarack 24 Baton", "Tamarack", WeaponCategory.NON_LETHAL, WeaponClass.BATON, "Impact", "START", 0, 8f, 2.1f, 90, 1, 0.1f, 0.55f, 0.12f, 0.2f, listOf(FireMode.SEMI), isNonLethal = true, barrelLengthM = 0.55f),
        WeaponDef("brennock_ll12", "Brennock LL-12 Beanbag Shotgun", "Brennock", WeaponCategory.NON_LETHAL, WeaponClass.SHOTGUN, "12-Gauge Beanbag", "m02", 500, 12f, 24f, 75, 6, 2.4f, 3.2f, 0.52f, 1.8f, listOf(FireMode.SEMI), isNonLethal = true, barrelLengthM = 0.42f),
        WeaponDef("sallow_gl4", "Sallow GL-4 Gel Launcher", "Sallow Precision", WeaponCategory.NON_LETHAL, WeaponClass.GEL_LAUNCHER, "Irritant Gel", "m04", 1500, 4f, 22f, 120, 4, 2.3f, 2.6f, 0.34f, 2.0f, listOf(FireMode.SEMI), isNonLethal = true, barrelLengthM = 0.35f)
    )

    val grenades: List<GrenadeDef> = listOf(
        GrenadeDef("halvard_f7", "Halvard F-7 Flashbang", "Halvard", "START", 0, 7.0f, 5.0f, 0.45f, "FLASH"),
        GrenadeDef("m67_frag", "M67 Frag Grenade", "Halvard", "m02", 600, 6.5f, 2.5f, 0.42f, "FRAG"),
        GrenadeDef("breach_charge", "C4 Breaching Charge", "Ironwood", "m03", 700, 4.2f, 1.2f, 0.65f, "BREACH"),
        GrenadeDef("ridgemont_s4", "Ridgemont S-4 Stun", "Ridgemont", "m03", 500, 4.0f, 4.0f, 0.48f, "STUN"),
        GrenadeDef("corvane_ig2", "Corvane IG-2 Irritant Gas", "Corvane", "m04", 1500, 6.0f, 16.0f, 0.52f, "GAS"),
        GrenadeDef("brennock_s2", "Brennock S-2 Smoke", "Brennock", "m06", 3500, 6.5f, 25.0f, 0.50f, "SMOKE")
    )

    val equipment: List<EquipmentDef> = listOf(
        EquipmentDef("vantor_nv180", "Vantor NV-180 NVG", "Vantor", "m02", 500, 0.65f, "HEAD_OPTIC"),
        EquipmentDef("sallow_wl2", "Sallow WL-2 Weapon Light", "Sallow Precision", "m02", 500, 0.18f, "LIGHT"),
        EquipmentDef("ironwood_hl1", "Ironwood HL-1 Helmet Light", "Ironwood", "m04", 1500, 0.22f, "HELMET_LIGHT"),
        EquipmentDef("corvane_ls5", "Corvane LS-5 Laser Sight", "Corvane", "START", 0, 0.15f, "LASER"),
        EquipmentDef("tamarack_wedge", "Tamarack Door Wedge", "Tamarack", "START", 0, 0.35f, "WEDGE"),
        EquipmentDef("halvard_b9", "Halvard B-9 Breaching Tool", "Halvard", "m03", 500, 2.40f, "BREACH"),
        EquipmentDef("ridgemont_pc3", "Ridgemont PC-3 Pole Camera", "Ridgemont", "m05", 1500, 1.15f, "POLECAM"),
        EquipmentDef("brennock_th6", "Brennock TH-6 Thermal Monocular", "Brennock", "m06", 3500, 0.58f, "THERMAL")
    )

    private val longGunClasses = setOf(
        WeaponClass.SMG, WeaponClass.CARBINE, WeaponClass.BATTLE_RIFLE,
        WeaponClass.MARKSMAN, WeaponClass.SHOTGUN, WeaponClass.LMG
    )
    private val muzzleClasses = setOf(
        WeaponClass.SMG, WeaponClass.CARBINE, WeaponClass.BATTLE_RIFLE,
        WeaponClass.MARKSMAN, WeaponClass.PISTOL
    )
    private val opticClasses = longGunClasses + WeaponClass.PISTOL

    val attachments: List<AttachmentDef> = listOf(
        AttachmentDef("quarrel_r1", "Quarrel R-1 Red Dot", "Quarrel Works", AttachmentSlot.OPTIC, "START", 0, 0.14f, opticClasses, zoomFovMult = 0.88f),
        AttachmentDef("harlan_2x", "Harlan 2x Scope", "Harlan", AttachmentSlot.OPTIC, "m02", 500, 0.28f, longGunClasses, zoomFovMult = 0.56f),
        AttachmentDef("vantor_4x", "Vantor 4x Scope", "Vantor", AttachmentSlot.OPTIC, "m05", 1500, 0.42f, setOf(WeaponClass.CARBINE, WeaponClass.BATTLE_RIFLE, WeaponClass.MARKSMAN, WeaponClass.LMG), zoomFovMult = 0.34f),
        AttachmentDef("ironwood_qs9", "Ironwood QS-9 Suppressor", "Ironwood", AttachmentSlot.MUZZLE, "m03", 500, 0.34f, muzzleClasses, recoilMult = 0.88f, suppressed = true),
        AttachmentDef("halvard_mb2", "Halvard MB-2 Muzzle Brake", "Halvard", AttachmentSlot.MUZZLE, "m04", 1500, 0.16f, longGunClasses, recoilMult = 0.76f, suppressed = false),
        AttachmentDef("corvane_vg1", "Corvane VG-1 Vertical Grip", "Corvane", AttachmentSlot.GRIP, "m06", 3500, 0.18f, longGunClasses, recoilMult = 0.82f),
        AttachmentDef("corvane_peq15", "Corvane LS-5 Rail Laser", "Corvane", AttachmentSlot.LASER, "START", 0, 0.14f, opticClasses, recoilMult = 0.96f),
        AttachmentDef("sallow_m600v", "Sallow M600V Scout Light", "Sallow Precision", AttachmentSlot.LIGHT, "m02", 400, 0.18f, longGunClasses + WeaponClass.PISTOL),
        AttachmentDef("ridgemont_fs3", "Ridgemont FS-3 Folding Stock", "Ridgemont", AttachmentSlot.STOCK, "m06", 3500, 0.25f, setOf(WeaponClass.SMG, WeaponClass.CARBINE, WeaponClass.SHOTGUN), recoilMult = 0.86f),
        AttachmentDef("harlan_45mag", "Harlan 45-Round Mag", "Harlan", AttachmentSlot.MAGAZINE, "m05", 1500, 0.30f, setOf(WeaponClass.SMG, WeaponClass.CARBINE), extraMagRounds = 15),
        AttachmentDef("tamarack_sling", "Tamarack Single-Point Sling", "Tamarack", AttachmentSlot.SLING, "START", 0, 0.12f, longGunClasses + WeaponClass.GEL_LAUNCHER, recoilMult = 0.96f)
    )

    val allWeapons: List<WeaponDef> = primaries + sidearms + nonLethals

    fun findWeapon(id: String): WeaponDef? = allWeapons.firstOrNull { it.id == id }
    fun findGrenade(id: String): GrenadeDef? = grenades.firstOrNull { it.id == id }
    fun findEquipment(id: String): EquipmentDef? = equipment.firstOrNull { it.id == id }
    fun findAttachment(id: String): AttachmentDef? = attachments.firstOrNull { it.id == id }

    fun isAttachmentCompatible(weaponId: String, attachmentId: String): Boolean {
        val weapon = findWeapon(weaponId) ?: return false
        val attach = findAttachment(attachmentId) ?: return false
        return weapon.weaponClass in attach.compatibleClasses
    }

    fun recoilPattern(weaponId: String, seedOffset: Int = 0, recoilMult: Float = 1.0f): List<Pair<Float, Float>> {
        val w = findWeapon(weaponId) ?: return emptyList()
        val rng = com.example.core.Rng(com.example.core.Rng.hashString(w.id) + seedOffset)
        val count = w.magSize.coerceIn(5, 16)
        val out = ArrayList<Pair<Float, Float>>(count)
        var x = 0f
        var y = 0f
        val kick = w.recoilKick * recoilMult.coerceIn(0.6f, 1.4f)
        for (i in 0 until count) {
            val drift = rng.nextRange(-0.45f, 0.45f) * kick
            x = (x + drift).coerceIn(-2.2f, 2.2f)
            y += kick * rng.nextRange(0.75f, 1.25f)
            out.add(x to y)
        }
        return out
    }

    fun weaponClassLabelKey(wc: WeaponClass): String = when (wc) {
        WeaponClass.SMG -> "wclass_smg"
        WeaponClass.CARBINE -> "wclass_carbine"
        WeaponClass.BATTLE_RIFLE -> "wclass_battle_rifle"
        WeaponClass.MARKSMAN -> "wclass_marksman"
        WeaponClass.SHOTGUN -> "wclass_shotgun"
        WeaponClass.LMG -> "wclass_lmg"
        WeaponClass.PISTOL -> "wclass_pistol"
        WeaponClass.REVOLVER -> "wclass_revolver"
        WeaponClass.CED -> "wclass_ced"
        WeaponClass.BATON -> "wclass_baton"
        WeaponClass.GEL_LAUNCHER -> "wclass_gel"
    }

    fun weaponDescriptionKey(wc: WeaponClass): String = when (wc) {
        WeaponClass.SMG -> "wdesc_smg"
        WeaponClass.CARBINE -> "wdesc_carbine"
        WeaponClass.BATTLE_RIFLE -> "wdesc_battle_rifle"
        WeaponClass.MARKSMAN -> "wdesc_marksman"
        WeaponClass.SHOTGUN -> "wdesc_shotgun"
        WeaponClass.LMG -> "wdesc_lmg"
        WeaponClass.PISTOL -> "wdesc_pistol"
        WeaponClass.REVOLVER -> "wdesc_revolver"
        WeaponClass.CED -> "wdesc_ced"
        WeaponClass.BATON -> "wdesc_baton"
        WeaponClass.GEL_LAUNCHER -> "wdesc_gel"
    }
}
