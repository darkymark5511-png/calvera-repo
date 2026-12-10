package com.example.core

enum class QualityTier(
    val renderScale: Float,
    val shadowMapSize: Int,
    val ssaoEnabled: Boolean,
    val textureSize: Int,
    val maxDynamicLightsPerRoom: Int,
    val renderDistance: Float,
    val crowdDensity: Float
) {
    LOW(0.65f, 512, true, 256, 1, 55f, 0.50f),
    MEDIUM(0.80f, 1024, true, 512, 2, 85f, 0.75f),
    HIGH(1.00f, 1536, true, 1024, 3, 130f, 1.00f),
    ULTRA(1.00f, 1536, true, 1024, 3, 145f, 1.00f)
}

enum class GoreLevel {
    OFF,
    STANDARD,
    BRUTAL
}

enum class GameMode {
    LOADING,
    MAIN_MENU,
    MISSION_SELECT,
    HQ,
    BRIEFING,
    MISSION,
    DEBRIEF,
    ARMORY_STUDIO,
    OPERATOR_STUDIO
}

enum class RoeMode {
    LETHAL,
    NON_LETHAL,
    DYNAMIC
}

enum class HitZone(val multiplier: Float) {
    HEAD(2.5f),
    NECK(2.0f),
    TORSO(1.0f),
    ARMS(0.6f),
    LEGS(0.65f)
}

enum class Stance(val eyeHeight: Float, val speedMult: Float, val noiseMult: Float) {
    STAND(1.75f, 1.00f, 1.00f),
    CROUCH(1.10f, 0.62f, 0.45f),
    PRONE(0.45f, 0.32f, 0.20f)
}

enum class SuspectState {
    CALM,
    SUSPICIOUS,
    ALERT,
    ENGAGED,
    PANICKED,
    SURRENDERED,
    DOWN
}

enum class SquadCommandType {
    MOVE_TO_POINT,
    HOLD_POSITION,
    FOLLOW_ME,
    REGROUP,
    CLEAR_ROOM,
    CLEAR_FLOOR,
    BREACH_AND_CLEAR,
    OPEN_SLOWLY,
    FLASHBANG_AND_ENTER,
    GAS_AND_ENTER,
    ZIP_CUFF_SUSPECT,
    EVACUATE_CIVILIANS,
    FALL_BACK,
    CALL_OUT,
    TREAT_CASUALTY
}

enum class CommandStatus {
    PENDING,
    IN_PROGRESS,
    DONE,
    FAILED,
    CANCELLED
}

enum class FireMode {
    SEMI,
    AUTO,
    BURST
}

object Constants {
    const val APP_VERSION = "0.9.4"
    const val PHYSICS_HZ = 60
    const val FIXED_DT = 1f / 60f
    const val HUD_THROTTLE_SEC = 0.1f

    const val PLAYER_BASE_SPEED = 4.2f
    const val PLAYER_SPRINT_MULT = 1.42f
    const val PLAYER_MAX_HP = 100f
    const val DOWNED_DURATION_SEC = 30f
    const val TREAT_MEDIC_SEC = 8f
    const val TREAT_STANDARD_SEC = 15f
    const val FREE_HOSTAGE_SEC = 1.5f
    const val FREE_HOSTAGE_KNIFE_SEC = 0.6f

    const val INTERACT_RANGE_M = 2.5f
    const val AI_RAYCAST_BUDGET_PER_TICK = 8
    const val AI_PATH_BUDGET_PER_TICK = 2
    const val NAV_CELL_SIZE = 0.5f

    const val SCORE_EVIDENCE = 150
    const val SCORE_SUSPECT_ARRESTED = 250
    const val SCORE_SUSPECT_NEUTRALIZED = 120
    const val SCORE_HOSTAGE_RESCUED = 300
    const val SCORE_TIME_MAX = 400
    const val SCORE_NON_LETHAL_BONUS = 100

    const val PENALTY_CIVILIAN_INJURED = -300
    const val PENALTY_CIVILIAN_KILLED = -700
    const val PENALTY_HOSTAGE_INJURED = -400
    const val PENALTY_SURRENDERED_SHOT = -400
    const val PENALTY_ROE_VIOLATION = -250
    const val PENALTY_OPERATOR_DOWNED = -250
    const val PENALTY_WARRANT_VIOLATION = -500

    const val BODYCAM_MULT = 1.10f

    const val RANK_S_THRESHOLD = 0.90f
    const val RANK_A_THRESHOLD = 0.75f
    const val RANK_B_THRESHOLD = 0.60f
    const val RANK_C_THRESHOLD = 0.40f

    val FORBIDDEN_TERMS = listOf(
        "ALPHA", "BRAVO", "CHARLIE", "DELTA", "ECHO",
        "FOXTROT", "GOLF", "HOTEL", "INDIA", "JULIET",
        "KILO", "LIMA", "MIKE", "NOVEMBER", "OSCAR",
        "PAPA", "QUEBEC", "ROMEO", "SIERRA", "TANGO",
        "UNIFORM", "VICTOR_PHONETIC", "WHISKEY", "XRAY", "YANKEE", "ZULU",
        "TEAM 1", "UNIT A", "OPERATOR ONE", "SUSPECT 1"
    )
}
