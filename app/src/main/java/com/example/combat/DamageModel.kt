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
    val debriefLineKey: String
)

class DamageTracker(
    var hp: Float = Constants.PLAYER_MAX_HP,
    var bleedPerSec: Float = 0f,
    var downed: Boolean = false,
    var downedTimer: Float = 0f,
    var flashTimer: Float = 0f,
    var gasTimer: Float = 0f,
    var stunTimer: Float = 0f
) {
    fun applyDamage(amount: Float, causesBleed: Boolean): Boolean {
        if (downed) return false
        hp = (hp - amount).coerceAtLeast(0f)
        if (causesBleed && amount > 12f) {
            bleedPerSec = (bleedPerSec + 1.4f).coerceAtMost(4.5f)
        }
        if (hp <= 0f) {
            downed = true
            downedTimer = Constants.DOWNED_DURATION_SEC
            bleedPerSec = 0f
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
            return downedTimer <= 0f
        }
        if (bleedPerSec > 0f) {
            hp = (hp - bleedPerSec * dt).coerceAtLeast(0f)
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

    fun revive(restoredHp: Float = 55f) {
        downed = false
        downedTimer = 0f
        bleedPerSec = 0f
        hp = restoredHp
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
