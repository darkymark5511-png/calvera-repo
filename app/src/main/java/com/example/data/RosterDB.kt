package com.example.data

import com.example.core.VoiceProfile

data class OperatorProfile(
    val id: String,
    val fullName: String,
    val callsign: String,
    val role: String,
    val abilityName: String,
    val abilityDesc: String,
    val voiceProfile: VoiceProfile,
    val skinToneIdx: Int,
    val defaultWeaponId: String,
    val baseAccuracy: Float,
    val baseSpeed: Float,
    val baseComposure: Float
)

object RosterDB {
    val operators: List<OperatorProfile> = listOf(
        OperatorProfile(
            id = "reyes",
            fullName = "Marcus Reyes",
            callsign = "Reyes",
            role = "Breacher",
            abilityName = "Rapid Door Entry",
            abilityDesc = "Breaches locked doors 40% faster and stuns adjacent suspects.",
            voiceProfile = VoiceProfile.LOW_MALE,
            skinToneIdx = 2,
            defaultWeaponId = "ironwood_iw12",
            baseAccuracy = 0.78f,
            baseSpeed = 0.84f,
            baseComposure = 0.88f
        ),
        OperatorProfile(
            id = "okafor",
            fullName = "Tom Okafor",
            callsign = "Okafor",
            role = "Point Man",
            abilityName = "Lead Stack Shield",
            abilityDesc = "Holds front door stacks with reduced suppression and fast snap aim.",
            voiceProfile = VoiceProfile.LOW_MALE,
            skinToneIdx = 4,
            defaultWeaponId = "corvane_ar5",
            baseAccuracy = 0.84f,
            baseSpeed = 0.86f,
            baseComposure = 0.85f
        ),
        OperatorProfile(
            id = "steven",
            fullName = "Jim Steven",
            callsign = "Steven",
            role = "Marksman",
            abilityName = "Overwatch Precision",
            abilityDesc = "Long-range threat callouts and higher single-shot accuracy.",
            voiceProfile = VoiceProfile.MID_MALE,
            skinToneIdx = 0,
            defaultWeaponId = "ridgemont_dm3",
            baseAccuracy = 0.94f,
            baseSpeed = 0.78f,
            baseComposure = 0.90f
        ),
        OperatorProfile(
            id = "whitfield",
            fullName = "Dana Whitfield",
            callsign = "Whitfield",
            role = "Medic",
            abilityName = "Trauma Stabilization",
            abilityDesc = "Revives downed operators in 8s and stabilizes bleeding civilians twice as fast.",
            voiceProfile = VoiceProfile.MID_FEMALE,
            skinToneIdx = 3,
            defaultWeaponId = "vantor_ks9",
            baseAccuracy = 0.76f,
            baseSpeed = 0.88f,
            baseComposure = 0.92f
        ),
        OperatorProfile(
            id = "wiper",
            fullName = "Simon \"Wiper\" Kowalczyk",
            callsign = "Wiper",
            role = "Technician",
            abilityName = "Bypass & Defusal",
            abilityDesc = "Bypasses keycard/master locks and disarms devices 50% faster.",
            voiceProfile = VoiceProfile.MID_MALE,
            skinToneIdx = 0,
            defaultWeaponId = "harlan_mx7",
            baseAccuracy = 0.79f,
            baseSpeed = 0.85f,
            baseComposure = 0.84f
        ),
        OperatorProfile(
            id = "carvajal",
            fullName = "Luis Carvajal",
            callsign = "Carvajal",
            role = "Negotiator",
            abilityName = "De-Escalation",
            abilityDesc = "Unlocks Empathic negotiation option and raises suspect surrender chance.",
            voiceProfile = VoiceProfile.MID_MALE,
            skinToneIdx = 2,
            defaultWeaponId = "vantor_ks9",
            baseAccuracy = 0.75f,
            baseSpeed = 0.83f,
            baseComposure = 0.95f
        ),
        OperatorProfile(
            id = "ellery",
            fullName = "Ruth Ellery",
            callsign = "Ellery",
            role = "Support Gunner",
            abilityName = "Suppressive Fire",
            abilityDesc = "Pins armed suspects behind cover and delays flanking movements.",
            voiceProfile = VoiceProfile.HIGH_FEMALE,
            skinToneIdx = 1,
            defaultWeaponId = "hollow_hf5",
            baseAccuracy = 0.80f,
            baseSpeed = 0.74f,
            baseComposure = 0.87f
        ),
        OperatorProfile(
            id = "cole",
            fullName = "Nathan Cole",
            callsign = "Cole",
            role = "Scout",
            abilityName = "Forward Recon",
            abilityDesc = "Marks nearby suspects through closed doors with faster crouch movement.",
            voiceProfile = VoiceProfile.MID_MALE,
            skinToneIdx = 1,
            defaultWeaponId = "ridgemont_rc16",
            baseAccuracy = 0.83f,
            baseSpeed = 0.94f,
            baseComposure = 0.82f
        )
    )

    fun find(id: String): OperatorProfile? = operators.firstOrNull { it.id == id }

    fun levelScale(level: Int): Float = 1.0f + ((level.coerceIn(1, 10) - 1) * 0.03f)
}
