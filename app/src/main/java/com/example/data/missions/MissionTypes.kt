package com.example.data.missions

import com.example.data.SurfaceId

enum class MissionCategory {
    SEARCH_CLEAR,
    HOSTAGE_RESCUE,
    BARRICADE,
    ROBBERY,
    WARRANT_SEARCH,
    BOMB_DISPOSAL,
    CROWD_CLEAR,
    WITNESS_EXTRACT,
    MULTI_DECK,
    HIGH_VALUE_TARGET
}

enum class LightingMode {
    NIGHT,
    RAIN_DARK,
    EVENING,
    DUSK
}

enum class RuleModuleType {
    NONE,
    NEGOTIATION,
    BACKUP_TIMER,
    WARRANT_BOUNDARY,
    BOMB_TIMER,
    CROWD_PANIC,
    WITNESS_TRUST,
    ESCAPE_HELI
}

data class RoomDef(
    val id: String,
    val label: String,
    val floor: Int,
    val minX: Float,
    val minZ: Float,
    val maxX: Float,
    val maxZ: Float,
    val floorSurface: SurfaceId,
    val wallSurface: SurfaceId,
    val lightColorHex: Int = 0xFFFFD9A8.toInt(),
    val lightEnergy: Float = 0.72f,
    val isOutdoor: Boolean = false,
    val warrantAuthorized: Boolean = true,
    val connectedRoomIds: List<String> = emptyList(),
    val defaultLightOn: Boolean = true
)

data class DoorDef(
    val id: String,
    val roomA: String,
    val roomB: String,
    val floor: Int,
    val x: Float,
    val z: Float,
    val yawDeg: Float,
    val surface: SurfaceId = SurfaceId.WOOD_DOOR,
    val locked: Boolean = false,
    val barricaded: Boolean = false,
    val requiresMasterKey: Boolean = false,
    val hasTripwireTrap: Boolean = false
)

data class StairDef(
    val id: String,
    val fromFloor: Int,
    val toFloor: Int,
    val x: Float,
    val z: Float,
    val width: Float = 2.0f,
    val length: Float = 4.0f
)

data class PropPlacement(
    val propType: String,
    val roomId: String,
    val floor: Int,
    val x: Float,
    val z: Float,
    val yawDeg: Float = 0f,
    val surface: SurfaceId = SurfaceId.OAK_VENEER
)

data class ActorSpawnDef(
    val id: String,
    val displayName: String,
    val roleType: String, // SUSPECT, CIVILIAN, HOSTAGE, BLEEDING_CIV, WITNESS, KEYHOLDER
    val roomId: String,
    val floor: Int,
    val x: Float,
    val z: Float,
    val yawDeg: Float = 0f,
    val weaponId: String = "vantor_p9",
    val armored: Boolean = false,
    val isHvt: Boolean = false,
    val isLookout: Boolean = false,
    val isBomber: Boolean = false
)

data class EvidenceSpawnDef(
    val id: String,
    val label: String,
    val roomId: String,
    val floor: Int,
    val x: Float,
    val z: Float
)

data class ObjectiveDef(
    val id: String,
    val descKey: String,
    val type: String, // CLEAR_SUSPECTS, EVIDENCE, RESCUE_HOSTAGES, NEGOTIATE, TREAT, WARRANT, BOMB, WITNESS, EVACUATE, INTERCEPT
    val targetCount: Int
)

data class MissionData(
    val id: String,
    val orderIndex: Int,
    val titleKey: String,
    val locationKey: String,
    val briefingKey: String,
    val debriefGoodKey: String,
    val debriefBadKey: String,
    val category: MissionCategory,
    val lighting: LightingMode,
    val floors: Int,
    val mapPinX: Float,
    val mapPinY: Float,
    val playerSpawnRoom: String,
    val playerSpawnFloor: Int,
    val playerSpawnX: Float,
    val playerSpawnZ: Float,
    val ruleModule: RuleModuleType,
    val parTimeSec: Int,
    val baseRewardCredits: Int,
    val rooms: List<RoomDef>,
    val doors: List<DoorDef>,
    val stairs: List<StairDef>,
    val props: List<PropPlacement>,
    val actors: List<ActorSpawnDef>,
    val evidence: List<EvidenceSpawnDef>,
    val objectives: List<ObjectiveDef>
)
