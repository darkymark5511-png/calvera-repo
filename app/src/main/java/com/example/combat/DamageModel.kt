package com.example.combat

import com.example.core.Constants
import com.example.core.RoeMode

data class RoeEventLog(
    val timestampSec: Int,
    val description: String,
    val scoreDelta: Int,
    val isViolation: Boolean
)

data class DebriefSummary(
    val missionId: String,
    val missionSuccess: Boolean,
    val rank: String,
    val totalScore: Int,
    val maxPossibleScore: Int,
    val elapsedSec: Int,
    val creditsEarned: Int,
    val xpEarned: Int,
    val roeMode: RoeMode,
    val bodyCamActive: Boolean,
    val suspectsArrested: Int,
    val suspectsNeutralized: Int,
    val hostagesRescued: Int,
    val evidenceCollected: Int,
    val civilianCasualties: Int,
    val operatorDownedCount: Int,
    val events: List<RoeEventLog>,
    val debriefLineKey: String,
    val arrestedSuspectDetails: List<Pair<String, String>> = emptyList()
)

class DamageTracker(
    var hp: Float = Constants.PLAYER_MAX_HP,
    var bleedPerSec: Float = 0f,
    var downed: Boolean = false,
    var downedTimer: Float = 0f,
    var flashTimer: Float = 0f,
    var gasTimer: Float = 0f,
    var stunTimer: Float = 0f,
    var headWound: Float = 0f,
    var torsoWound: Float = 0f,
    var armWound: Float = 0f,
    var legWound: Float = 0f,
    var bloodPoolRadius: Float = 0f,
    var traumaCap: Float = Constants.PLAYER_MAX_HP,
    var leftArmSevered: Boolean = false,
    var rightArmSevered: Boolean = false,
    var leftLegSevered: Boolean = false,
    var rightLegSevered: Boolean = false
) {
    fun applyDamage(
        amount: Float,
        causesBleed: Boolean,
        zone: com.example.core.HitZone = com.example.core.HitZone.TORSO
    ): Boolean {
        if (downed) {
            bloodPoolRadius = (bloodPoolRadius + 0.14f).coerceAtMost(0.95f)
            return false
        }
        hp = (hp - amount).coerceAtLeast(0f)
        val severity = (amount / 34f).coerceIn(0.18f, 0.75f)
        when (zone) {
            com.example.core.HitZone.HEAD, com.example.core.HitZone.NECK ->
                headWound = (headWound + severity).coerceAtMost(1f)
            com.example.core.HitZone.TORSO ->
                torsoWound = (torsoWound + severity).coerceAtMost(1f)
            com.example.core.HitZone.ARMS ->
                armWound = (armWound + severity).coerceAtMost(1f)
            com.example.core.HitZone.LEGS ->
                legWound = (legWound + severity).coerceAtMost(1f)
        }
        traumaCap = (traumaCap - amount * 0.22f).coerceIn(58f, Constants.PLAYER_MAX_HP)
        if (causesBleed && amount > 10f) {
            bleedPerSec = (bleedPerSec + 1.45f).coerceAtMost(4.8f)
            bloodPoolRadius = (bloodPoolRadius + 0.10f).coerceAtMost(0.95f)
        }
        if (hp <= 0f) {
            downed = true
            downedTimer = Constants.DOWNED_DURATION_SEC
            bleedPerSec = 0f
            bloodPoolRadius = (bloodPoolRadius + 0.22f).coerceAtMost(0.95f)
            return true
        }
        return false
    }

    fun step(dt: Float): Boolean {
        if (flashTimer > 0f) flashTimer = (flashTimer - dt).coerceAtLeast(0f)
        if (gasTimer > 0f) gasTimer = (gasTimer - dt).coerceAtLeast(0f)
        if (stunTimer > 0f) stunTimer = (stunTimer - dt).coerceAtLeast(0f)
        if (downed) {
            downedTimer = (downedTimer - dt).coerceAtLeast(0f)
            if (bloodPoolRadius > 0.05f && bloodPoolRadius < 0.92f) {
                bloodPoolRadius = (bloodPoolRadius + dt * 0.055f).coerceAtMost(0.92f)
            }
            return downedTimer <= 0f
        }
        if (bleedPerSec > 0f) {
            hp = (hp - bleedPerSec * dt).coerceAtLeast(0f)
            bloodPoolRadius = (bloodPoolRadius + dt * 0.04f).coerceAtMost(0.85f)
            if (hp <= 0f) {
                downed = true
                downedTimer = Constants.DOWNED_DURATION_SEC
                bleedPerSec = 0f
            }
        }
        return false
    }

    fun stopBleed() {
        bleedPerSec = 0f
    }

    fun treatWithMedkit(healAmount: Float = 45f) {
        bleedPerSec = 0f
        armWound = (armWound * 0.45f).coerceAtLeast(0f)
        legWound = (legWound * 0.45f).coerceAtLeast(0f)
        traumaCap = (traumaCap + 12f).coerceAtMost(Constants.PLAYER_MAX_HP)
        hp = (hp + healAmount).coerceAtMost(traumaCap)
    }

    fun revive(restoredHp: Float = 55f) {
        downed = false
        downedTimer = 0f
        bleedPerSec = 0f
        hp = restoredHp.coerceAtMost(traumaCap)
    }
}

object ScoringModel {
    fun computeRank(score: Int, maxPossible: Int, missionSuccess: Boolean): String {
        if (!missionSuccess) return "F"
        if (maxPossible <= 0) return "C"
        val ratio = score.toFloat() / maxPossible.toFloat()
        return when {
            ratio >= Constants.RANK_S_THRESHOLD -> "S"
            ratio >= Constants.RANK_A_THRESHOLD -> "A"
            ratio >= Constants.RANK_B_THRESHOLD -> "B"
            ratio >= Constants.RANK_C_THRESHOLD -> "C"
            else -> "F"
        }
    }

    fun isRankPassing(rank: String): Boolean = rank == "S" || rank == "A" || rank == "B" || rank == "C"
}
