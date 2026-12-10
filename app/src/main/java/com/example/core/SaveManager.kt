package com.example.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class HudButtonLayout(
    val xNorm: Float,
    val yNorm: Float,
    val scale: Float = 1.0f
)

data class WeaponTuning(
    val opticRailOffset: Float = 0.0f,     // -0.05m..+0.05m along top rail
    val opticZoomTrim: Float = 1.0f,       // 0.85x..1.15x ADS zoom trim
    val stockPullOffset: Float = 0.0f,     // -0.04m..+0.04m stock extension
    val gasRecoilBias: Float = 1.0f,       // 0.80x..1.20x recoil vs cyclic stability
    val preferredFireMode: FireMode? = null
)

data class PlayerLoadout(
    val primaryId: String = "vantor_ks9",
    val sidearmId: String = "vantor_p9",
    val nonLethalId: String = "arcpulse_x2",
    val grenadeId: String = "halvard_f7",
    val equipmentIds: List<String> = listOf("corvane_ls5", "tamarack_wedge"),
    val primaryAttachments: Map<String, String> = mapOf("optic" to "quarrel_r1", "sling" to "tamarack_sling"),
    val sidearmAttachments: Map<String, String> = emptyMap(),
    val weaponTunings: Map<String, WeaponTuning> = emptyMap()
)

data class OperatorAppearance(
    val customName: String = "Jordan Mercer",
    val skinToneIdx: Int = 1,
    val hairIdx: Int = 1,
    val facialHairIdx: Int = 1,
    val eyeColorIdx: Int = 0,
    val bodyBuild: String = "standard",
    val heightCm: Int = 181,
    val uniformId: String = "uni_navy_tactical",
    val torsoArmorId: String = "armor_medium_plate",
    val helmetId: String = "helm_low_profile",
    val limbGuardId: String = "limb_none",
    val maskId: String = "mask_none",
    val accessoryIds: List<String> = listOf("acc_earpiece", "acc_cuffs", "acc_med_pouch")
)

data class GameOptions(
    val qualityTier: QualityTier = QualityTier.MEDIUM,
    val fov: Float = 75f,
    val reduceFlashing: Boolean = false,
    val motionBlurEnabled: Boolean = true,
    val masterVol: Float = 0.85f,
    val sfxVol: Float = 0.90f,
    val ambVol: Float = 0.65f,
    val voiceVol: Float = 0.90f,
    val voiceEnabled: Boolean = true,
    val subtitlesEnabled: Boolean = true,
    val lookSens: Float = 1.0f,
    val adsMult: Float = 0.55f,
    val touchSens: Float = 1.0f,
    val invertY: Boolean = false,
    val holdAds: Boolean = false,
    val holdCrouch: Boolean = false,
    val subtitleScale: Float = 1.0f,
    val subtitleOpacity: Float = 0.78f,
    val colorblindPalette: Boolean = false,
    val reduceMotion: Boolean = false,
    val language: AppLanguage = AppLanguage.EN,
    val sandboxArsenal: Boolean = false,
    val bodyCamEnabled: Boolean = false,
    val goreLevel: GoreLevel = GoreLevel.STANDARD,
    val autoAdjustQuality: Boolean = true
)

data class LocalScoreEntry(
    val id: String,
    val callsign: String,
    val missionId: String,
    val rank: String,
    val score: Int,
    val elapsedSec: Int,
    val roeMode: String,
    val isAdmin: Boolean = false
)

enum class IntelPerkType {
    THREAT_COUNT,
    TRIPWIRE_MAP,
    HOSTAGE_ROOMS,
    HVT_PATROL
}

enum class InterrogationApproach {
    CALM_RAPPORT,
    PRESENT_EVIDENCE,
    FIRM_PRESSURE,
    EMPATHIC_APPEAL
}

data class DetainedSuspect(
    val id: String,
    val name: String,
    val missionId: String,
    val suspectRole: String,
    val intelPerk: IntelPerkType,
    val interrogated: Boolean = false,
    val stress: Int = 22,
    val composure: Int = 65
)

data class SaveData(
    val careerDay: Int = 1,
    val credits: Int = 400,
    val unlockedItems: Set<String> = defaultStartItems(),
    val unlockedMissions: Set<String> = setOf("m01"),
    val missionRanks: Map<String, String> = emptyMap(),
    val operatorLevels: Map<String, Int> = defaultOperatorLevels(),
    val operatorXp: Map<String, Int> = defaultOperatorXp(),
    val operatorInjuryDays: Map<String, Int> = emptyMap(),
    val selectedSquadIds: List<String> = listOf("reyes", "okafor", "whitfield"),
    val squadWeaponIds: Map<String, String> = emptyMap(),
    val squadAppearanceOverrides: Map<String, OperatorAppearance> = emptyMap(),
    val loadout: PlayerLoadout = PlayerLoadout(),
    val appearance: OperatorAppearance = OperatorAppearance(),
    val options: GameOptions = GameOptions(),
    val localScores: List<LocalScoreEntry> = emptyList(),
    val tutorialCompleted: Boolean = false,
    val detainedSuspects: List<DetainedSuspect> = defaultDetainedSuspects(),
    val unlockedIntelPerks: Set<IntelPerkType> = emptySet()
) {
    companion object {
        fun defaultDetainedSuspects(): List<DetainedSuspect> = listOf(
            DetainedSuspect(
                id = "marcus_vance",
                name = "Marcus Vance",
                missionId = "m01",
                suspectRole = "Dock Crew Courier",
                intelPerk = IntelPerkType.THREAT_COUNT,
                interrogated = false,
                stress = 22,
                composure = 65
            )
        )

        fun defaultStartItems(): Set<String> = setOf(
            "vantor_ks9", "vantor_p9", "arcpulse_x2", "tamarack_24",
            "halvard_f7", "corvane_ls5", "tamarack_wedge",
            "quarrel_r1", "tamarack_sling",
            "uni_navy_tactical", "uni_slate_urban",
            "armor_light", "armor_medium_plate", "helm_low_profile",
            "limb_none", "mask_none", "acc_earpiece", "acc_cuffs", "acc_med_pouch"
        )

        fun defaultOperatorLevels(): Map<String, Int> = mapOf(
            "reyes" to 1, "okafor" to 1, "steven" to 1, "whitfield" to 1,
            "wiper" to 1, "carvajal" to 1, "ellery" to 1, "cole" to 1
        )

        fun defaultOperatorXp(): Map<String, Int> = defaultOperatorLevels().mapValues { 0 }
    }
}

object DefaultHudLayout {
    fun create(): Map<String, HudButtonLayout> = mapOf(
        "pause" to HudButtonLayout(0.92f, 0.11f, 1.0f),
        "minimap" to HudButtonLayout(0.79f, 0.11f, 1.0f),
        "lean_l" to HudButtonLayout(0.06f, 0.29f, 1.0f),
        "lean_r" to HudButtonLayout(0.19f, 0.29f, 1.0f),
        "radio" to HudButtonLayout(0.06f, 0.52f, 1.0f),
        "sprint" to HudButtonLayout(0.19f, 0.52f, 1.0f),
        "cmd" to HudButtonLayout(0.32f, 0.52f, 1.0f),
        "medkit" to HudButtonLayout(0.32f, 0.75f, 1.0f),
        "tools" to HudButtonLayout(0.66f, 0.34f, 1.0f),
        "swap" to HudButtonLayout(0.79f, 0.34f, 1.0f),
        "grenade" to HudButtonLayout(0.92f, 0.34f, 1.0f),
        "crouch" to HudButtonLayout(0.64f, 0.58f, 1.0f),
        "ads" to HudButtonLayout(0.77f, 0.58f, 1.0f),
        "fire" to HudButtonLayout(0.91f, 0.62f, 1.15f),
        "reload" to HudButtonLayout(0.61f, 0.83f, 1.0f)
    )
}

class SaveManager(private val baseDir: File) {
    private val encryptedSaveFile: File get() = File(baseDir, "save.dat")
    private val legacyPlainSaveFile: File get() = File(baseDir, "save.json")
    private val hudFile: File get() = File(baseDir, "hud_layout.json")

    fun saveCareer(data: SaveData) {
        if (!baseDir.exists()) baseDir.mkdirs()
        val root = JSONObject().apply {
            put("careerDay", data.careerDay)
            put("credits", data.credits)
            put("unlockedItems", JSONArray(data.unlockedItems.toList()))
            put("unlockedMissions", JSONArray(data.unlockedMissions.toList()))
            put("missionRanks", JSONObject(data.missionRanks))
            put("operatorLevels", JSONObject(data.operatorLevels))
            put("operatorXp", JSONObject(data.operatorXp))
            put("operatorInjuryDays", JSONObject(data.operatorInjuryDays))
            put("selectedSquadIds", JSONArray(data.selectedSquadIds))
            put("squadWeaponIds", JSONObject(data.squadWeaponIds))
            put("squadAppearanceOverrides", JSONObject().apply {
                data.squadAppearanceOverrides.forEach { (opId, ap) ->
                    put(opId, JSONObject().apply {
                        put("customName", ap.customName)
                        put("skinToneIdx", ap.skinToneIdx)
                        put("hairIdx", ap.hairIdx)
                        put("facialHairIdx", ap.facialHairIdx)
                        put("eyeColorIdx", ap.eyeColorIdx)
                        put("bodyBuild", ap.bodyBuild)
                        put("heightCm", ap.heightCm)
                        put("uniformId", ap.uniformId)
                        put("torsoArmorId", ap.torsoArmorId)
                        put("helmetId", ap.helmetId)
                        put("limbGuardId", ap.limbGuardId)
                        put("maskId", ap.maskId)
                        put("accessoryIds", JSONArray(ap.accessoryIds))
                    })
                }
            })
            put("loadout", JSONObject().apply {
                put("primaryId", data.loadout.primaryId)
                put("sidearmId", data.loadout.sidearmId)
                put("nonLethalId", data.loadout.nonLethalId)
                put("grenadeId", data.loadout.grenadeId)
                put("equipmentIds", JSONArray(data.loadout.equipmentIds))
                put("primaryAttachments", JSONObject(data.loadout.primaryAttachments))
                put("sidearmAttachments", JSONObject(data.loadout.sidearmAttachments))
                put("weaponTunings", JSONObject().apply {
                    data.loadout.weaponTunings.forEach { (wId, tune) ->
                        put(wId, JSONObject().apply {
                            put("opticRailOffset", tune.opticRailOffset.toDouble())
                            put("opticZoomTrim", tune.opticZoomTrim.toDouble())
                            put("stockPullOffset", tune.stockPullOffset.toDouble())
                            put("gasRecoilBias", tune.gasRecoilBias.toDouble())
                            if (tune.preferredFireMode != null) {
                                put("preferredFireMode", tune.preferredFireMode.name)
                            }
                        })
                    }
                })
            })
            put("appearance", JSONObject().apply {
                put("customName", data.appearance.customName)
                put("skinToneIdx", data.appearance.skinToneIdx)
                put("hairIdx", data.appearance.hairIdx)
                put("facialHairIdx", data.appearance.facialHairIdx)
                put("eyeColorIdx", data.appearance.eyeColorIdx)
                put("bodyBuild", data.appearance.bodyBuild)
                put("heightCm", data.appearance.heightCm)
                put("uniformId", data.appearance.uniformId)
                put("torsoArmorId", data.appearance.torsoArmorId)
                put("helmetId", data.appearance.helmetId)
                put("limbGuardId", data.appearance.limbGuardId)
                put("maskId", data.appearance.maskId)
                put("accessoryIds", JSONArray(data.appearance.accessoryIds))
            })
            put("options", JSONObject().apply {
                put("qualityTier", data.options.qualityTier.name)
                put("fov", data.options.fov.toDouble())
                put("reduceFlashing", data.options.reduceFlashing)
                put("motionBlurEnabled", data.options.motionBlurEnabled)
                put("masterVol", data.options.masterVol.toDouble())
                put("sfxVol", data.options.sfxVol.toDouble())
                put("ambVol", data.options.ambVol.toDouble())
                put("voiceVol", data.options.voiceVol.toDouble())
                put("voiceEnabled", data.options.voiceEnabled)
                put("subtitlesEnabled", data.options.subtitlesEnabled)
                put("lookSens", data.options.lookSens.toDouble())
                put("adsMult", data.options.adsMult.toDouble())
                put("touchSens", data.options.touchSens.toDouble())
                put("invertY", data.options.invertY)
                put("holdAds", data.options.holdAds)
                put("holdCrouch", data.options.holdCrouch)
                put("subtitleScale", data.options.subtitleScale.toDouble())
                put("subtitleOpacity", data.options.subtitleOpacity.toDouble())
                put("colorblindPalette", data.options.colorblindPalette)
                put("reduceMotion", data.options.reduceMotion)
                put("language", data.options.language.name)
                put("sandboxArsenal", data.options.sandboxArsenal)
                put("bodyCamEnabled", data.options.bodyCamEnabled)
                put("goreLevel", data.options.goreLevel.name)
                put("autoAdjustQuality", data.options.autoAdjustQuality)
            })
            put("localScores", JSONArray().apply {
                data.localScores.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("callsign", s.callsign)
                        put("missionId", s.missionId)
                        put("rank", s.rank)
                        put("score", s.score)
                        put("elapsedSec", s.elapsedSec)
                        put("roeMode", s.roeMode)
                        put("isAdmin", s.isAdmin)
                    })
                }
            })
            put("tutorialCompleted", data.tutorialCompleted)
            put("unlockedIntelPerks", JSONArray(data.unlockedIntelPerks.map { it.name }))
            put("detainedSuspects", JSONArray().apply {
                data.detainedSuspects.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("name", d.name)
                        put("missionId", d.missionId)
                        put("suspectRole", d.suspectRole)
                        put("intelPerk", d.intelPerk.name)
                        put("interrogated", d.interrogated)
                        put("stress", d.stress)
                        put("composure", d.composure)
                    })
                }
            })
        }
        val cipherBytes = SaveCrypto.encryptString(root.toString(), baseDir)
        encryptedSaveFile.writeBytes(cipherBytes)
        if (legacyPlainSaveFile.exists()) {
            legacyPlainSaveFile.delete()
        }
    }

    fun loadCareer(): SaveData {
        val rawJson: String? = when {
            encryptedSaveFile.exists() -> SaveCrypto.decryptString(encryptedSaveFile.readBytes(), baseDir)
            legacyPlainSaveFile.exists() -> runCatching { legacyPlainSaveFile.readText() }.getOrNull()
            else -> null
        }
        if (rawJson.isNullOrBlank()) return SaveData()
        return try {
            val root = JSONObject(rawJson)
            val lObj = root.optJSONObject("loadout")
            val aObj = root.optJSONObject("appearance")
            val oObj = root.optJSONObject("options")
            val parsed = SaveData(
                careerDay = root.optInt("careerDay", 1),
                credits = root.optInt("credits", 400),
                unlockedItems = jsonArrayToSet(root.optJSONArray("unlockedItems"), SaveData.defaultStartItems()),
                unlockedMissions = jsonArrayToSet(root.optJSONArray("unlockedMissions"), setOf("m01")),
                missionRanks = jsonObjectToStringMap(root.optJSONObject("missionRanks")),
                operatorLevels = jsonObjectToIntMap(root.optJSONObject("operatorLevels"), SaveData.defaultOperatorLevels()),
                operatorXp = jsonObjectToIntMap(root.optJSONObject("operatorXp"), SaveData.defaultOperatorXp()),
                operatorInjuryDays = jsonObjectToIntMap(root.optJSONObject("operatorInjuryDays"), emptyMap()),
                selectedSquadIds = jsonArrayToList(root.optJSONArray("selectedSquadIds"), listOf("reyes", "okafor", "whitfield")),
                squadWeaponIds = jsonObjectToStringMap(root.optJSONObject("squadWeaponIds")),
                squadAppearanceOverrides = parseAppearanceOverrides(root.optJSONObject("squadAppearanceOverrides")),
                loadout = if (lObj == null) PlayerLoadout() else PlayerLoadout(
                    primaryId = lObj.optString("primaryId", "vantor_ks9"),
                    sidearmId = lObj.optString("sidearmId", "vantor_p9"),
                    nonLethalId = lObj.optString("nonLethalId", "arcpulse_x2"),
                    grenadeId = lObj.optString("grenadeId", "halvard_f7"),
                    equipmentIds = jsonArrayToList(lObj.optJSONArray("equipmentIds"), listOf("corvane_ls5", "tamarack_wedge")),
                    primaryAttachments = jsonObjectToStringMap(lObj.optJSONObject("primaryAttachments")),
                    sidearmAttachments = jsonObjectToStringMap(lObj.optJSONObject("sidearmAttachments")),
                    weaponTunings = parseWeaponTunings(lObj.optJSONObject("weaponTunings"))
                ),
                appearance = if (aObj == null) OperatorAppearance() else OperatorAppearance(
                    customName = aObj.optString("customName", "Jordan Mercer"),
                    skinToneIdx = aObj.optInt("skinToneIdx", 1),
                    hairIdx = aObj.optInt("hairIdx", 1),
                    facialHairIdx = aObj.optInt("facialHairIdx", 1),
                    eyeColorIdx = aObj.optInt("eyeColorIdx", 0),
                    bodyBuild = aObj.optString("bodyBuild", "standard"),
                    heightCm = aObj.optInt("heightCm", 181),
                    uniformId = aObj.optString("uniformId", "uni_navy_tactical"),
                    torsoArmorId = aObj.optString("torsoArmorId", "armor_medium_plate"),
                    helmetId = aObj.optString("helmetId", "helm_low_profile"),
                    limbGuardId = aObj.optString("limbGuardId", "limb_none"),
                    maskId = aObj.optString("maskId", "mask_none"),
                    accessoryIds = jsonArrayToList(aObj.optJSONArray("accessoryIds"), listOf("acc_earpiece", "acc_cuffs", "acc_med_pouch"))
                ),
                options = if (oObj == null) GameOptions() else GameOptions(
                    qualityTier = runCatching { QualityTier.valueOf(oObj.optString("qualityTier", "MEDIUM")) }.getOrDefault(QualityTier.MEDIUM),
                    fov = oObj.optDouble("fov", 75.0).toFloat(),
                    reduceFlashing = oObj.optBoolean("reduceFlashing", false),
                    motionBlurEnabled = oObj.optBoolean("motionBlurEnabled", true),
                    masterVol = oObj.optDouble("masterVol", 0.85).toFloat(),
                    sfxVol = oObj.optDouble("sfxVol", 0.90).toFloat(),
                    ambVol = oObj.optDouble("ambVol", 0.65).toFloat(),
                    voiceVol = oObj.optDouble("voiceVol", 0.90).toFloat(),
                    voiceEnabled = oObj.optBoolean("voiceEnabled", true),
                    subtitlesEnabled = oObj.optBoolean("subtitlesEnabled", true),
                    lookSens = oObj.optDouble("lookSens", 1.0).toFloat(),
                    adsMult = oObj.optDouble("adsMult", 0.55).toFloat(),
                    touchSens = oObj.optDouble("touchSens", 1.0).toFloat(),
                    invertY = oObj.optBoolean("invertY", false),
                    holdAds = oObj.optBoolean("holdAds", false),
                    holdCrouch = oObj.optBoolean("holdCrouch", false),
                    subtitleScale = oObj.optDouble("subtitleScale", 1.0).toFloat(),
                    subtitleOpacity = oObj.optDouble("subtitleOpacity", 0.78).toFloat(),
                    colorblindPalette = oObj.optBoolean("colorblindPalette", false),
                    reduceMotion = oObj.optBoolean("reduceMotion", false),
                    language = runCatching { AppLanguage.valueOf(oObj.optString("language", "EN")) }.getOrDefault(AppLanguage.EN),
                    sandboxArsenal = oObj.optBoolean("sandboxArsenal", false),
                    bodyCamEnabled = oObj.optBoolean("bodyCamEnabled", false),
                    goreLevel = runCatching { GoreLevel.valueOf(oObj.optString("goreLevel", "STANDARD")) }.getOrDefault(GoreLevel.STANDARD),
                    autoAdjustQuality = oObj.optBoolean("autoAdjustQuality", true)
                ),
                localScores = parseLocalScores(root.optJSONArray("localScores")),
                tutorialCompleted = root.optBoolean("tutorialCompleted", false),
                detainedSuspects = parseDetainedSuspects(root.optJSONArray("detainedSuspects")),
                unlockedIntelPerks = parseIntelPerks(root.optJSONArray("unlockedIntelPerks"))
            )
            // Migrate legacy plain JSON into encrypted storage automatically
            if (!encryptedSaveFile.exists() && legacyPlainSaveFile.exists()) {
                saveCareer(parsed)
            }
            parsed
        } catch (_: Exception) {
            SaveData()
        }
    }

    private fun parseWeaponTunings(obj: JSONObject?): Map<String, WeaponTuning> {
        if (obj == null) return emptyMap()
        val map = LinkedHashMap<String, WeaponTuning>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val wId = keys.next()
            val item = obj.optJSONObject(wId) ?: continue
            val fmRaw = item.optString("preferredFireMode", "")
            val fm = if (fmRaw.isBlank()) null else runCatching { FireMode.valueOf(fmRaw) }.getOrNull()
            map[wId] = WeaponTuning(
                opticRailOffset = item.optDouble("opticRailOffset", 0.0).toFloat().coerceIn(-0.05f, 0.05f),
                opticZoomTrim = item.optDouble("opticZoomTrim", 1.0).toFloat().coerceIn(0.85f, 1.15f),
                stockPullOffset = item.optDouble("stockPullOffset", 0.0).toFloat().coerceIn(-0.04f, 0.04f),
                gasRecoilBias = item.optDouble("gasRecoilBias", 1.0).toFloat().coerceIn(0.80f, 1.20f),
                preferredFireMode = fm
            )
        }
        return map
    }

    private fun parseAppearanceOverrides(obj: JSONObject?): Map<String, OperatorAppearance> {
        if (obj == null) return emptyMap()
        val map = LinkedHashMap<String, OperatorAppearance>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val opId = keys.next()
            val aObj = obj.optJSONObject(opId) ?: continue
            map[opId] = OperatorAppearance(
                customName = aObj.optString("customName", opId),
                skinToneIdx = aObj.optInt("skinToneIdx", 1),
                hairIdx = aObj.optInt("hairIdx", 1),
                facialHairIdx = aObj.optInt("facialHairIdx", 1),
                eyeColorIdx = aObj.optInt("eyeColorIdx", 0),
                bodyBuild = aObj.optString("bodyBuild", "standard"),
                heightCm = aObj.optInt("heightCm", 181),
                uniformId = aObj.optString("uniformId", "uni_navy_tactical"),
                torsoArmorId = aObj.optString("torsoArmorId", "armor_medium_plate"),
                helmetId = aObj.optString("helmetId", "helm_low_profile"),
                limbGuardId = aObj.optString("limbGuardId", "limb_none"),
                maskId = aObj.optString("maskId", "mask_none"),
                accessoryIds = jsonArrayToList(aObj.optJSONArray("accessoryIds"), listOf("acc_earpiece", "acc_cuffs"))
            )
        }
        return map
    }

    private fun parseLocalScores(arr: JSONArray?): List<LocalScoreEntry> {
        if (arr == null) return emptyList()
        val list = ArrayList<LocalScoreEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(
                LocalScoreEntry(
                    id = obj.optString("id", "local_$i"),
                    callsign = obj.optString("callsign", "Mercer"),
                    missionId = obj.optString("missionId", "m01"),
                    rank = obj.optString("rank", "C"),
                    score = obj.optInt("score", 0),
                    elapsedSec = obj.optInt("elapsedSec", 0),
                    roeMode = obj.optString("roeMode", "DYNAMIC"),
                    isAdmin = obj.optBoolean("isAdmin", false)
                )
            )
        }
        return list
    }

    private fun parseDetainedSuspects(arr: JSONArray?): List<DetainedSuspect> {
        if (arr == null) return SaveData.defaultDetainedSuspects()
        val list = ArrayList<DetainedSuspect>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val perk = runCatching { IntelPerkType.valueOf(obj.optString("intelPerk", "THREAT_COUNT")) }
                .getOrDefault(IntelPerkType.THREAT_COUNT)
            list.add(
                DetainedSuspect(
                    id = obj.optString("id", "det_$i"),
                    name = obj.optString("name", "Detained Suspect"),
                    missionId = obj.optString("missionId", "m01"),
                    suspectRole = obj.optString("suspectRole", "Crew Member"),
                    intelPerk = perk,
                    interrogated = obj.optBoolean("interrogated", false),
                    stress = obj.optInt("stress", 22).coerceIn(0, 100),
                    composure = obj.optInt("composure", 65).coerceIn(0, 100)
                )
            )
        }
        return if (list.isEmpty()) SaveData.defaultDetainedSuspects() else list
    }

    private fun parseIntelPerks(arr: JSONArray?): Set<IntelPerkType> {
        if (arr == null) return emptySet()
        val set = LinkedHashSet<IntelPerkType>()
        for (i in 0 until arr.length()) {
            runCatching { IntelPerkType.valueOf(arr.optString(i)) }.getOrNull()?.let { set.add(it) }
        }
        return set
    }

    fun hasSaveFile(): Boolean = encryptedSaveFile.exists() || legacyPlainSaveFile.exists()

    fun saveHudLayout(layout: Map<String, HudButtonLayout>) {
        if (!baseDir.exists()) baseDir.mkdirs()
        val obj = JSONObject()
        layout.forEach { (k, v) ->
            obj.put(k, JSONObject().apply {
                put("x", v.xNorm.toDouble())
                put("y", v.yNorm.toDouble())
                put("scale", v.scale.toDouble())
            })
        }
        hudFile.writeText(obj.toString(2))
    }

    fun loadHudLayout(): Map<String, HudButtonLayout> {
        val defaults = DefaultHudLayout.create().toMutableMap()
        if (!hudFile.exists()) return defaults
        return try {
            val obj = JSONObject(hudFile.readText())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val item = obj.optJSONObject(key) ?: continue
                defaults[key] = HudButtonLayout(
                    xNorm = item.optDouble("x", 0.5).toFloat().coerceIn(0.04f, 0.96f),
                    yNorm = item.optDouble("y", 0.5).toFloat().coerceIn(0.06f, 0.92f),
                    scale = item.optDouble("scale", 1.0).toFloat().coerceIn(0.70f, 1.30f)
                )
            }
            defaults
        } catch (_: Exception) {
            defaults
        }
    }

    private fun jsonArrayToSet(arr: JSONArray?, fallback: Set<String>): Set<String> {
        if (arr == null) return fallback
        val set = LinkedHashSet<String>()
        for (i in 0 until arr.length()) set.add(arr.optString(i))
        return if (set.isEmpty()) fallback else set
    }

    private fun jsonArrayToList(arr: JSONArray?, fallback: List<String>): List<String> {
        if (arr == null) return fallback
        val list = ArrayList<String>()
        for (i in 0 until arr.length()) list.add(arr.optString(i))
        return list
    }

    private fun jsonObjectToStringMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val map = LinkedHashMap<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.optString(k)
        }
        return map
    }

    private fun jsonObjectToIntMap(obj: JSONObject?, fallback: Map<String, Int>): Map<String, Int> {
        if (obj == null) return fallback
        val map = LinkedHashMap<String, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.optInt(k)
        }
        return if (map.isEmpty()) fallback else map
    }
}
