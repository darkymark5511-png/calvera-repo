package com.example.ai

import com.example.combat.AabbBox
import com.example.combat.Ballistics
import com.example.core.Stance
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object PerceptionSystem {
    // 120 deg FOV -> half angle 60 deg -> cos(60 deg) = 0.5f
    private const val FOV_COS = 0.5f

    fun hasLineOfSight(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        walls: List<AabbBox>
    ): Boolean {
        val dx = bx - ax
        val dy = by - ay
        val dz = bz - az
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        if (dist < 0.05f) return true
        val inv = 1f / dist
        val ndx = dx * inv
        val ndy = dy * inv
        val ndz = dz * inv
        for (i in walls.indices) {
            val t = Ballistics.rayIntersectAabb(ax, ay, az, ndx, ndy, ndz, walls[i], dist - 0.1f)
            if (t >= 0f) return false
        }
        return true
    }

    fun canSeeTarget(
        observerX: Float, observerY: Float, observerZ: Float,
        observerYawDeg: Float,
        targetX: Float, targetY: Float, targetZ: Float,
        isOutdoor: Boolean,
        roomLightEnergy: Float,
        targetStance: Stance,
        smokeActive: Boolean
    ): Pair<Boolean, Float> {
        val dx = targetX - observerX
        val dy = targetY - observerY
        val dz = targetZ - observerZ
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        val baseRange = if (isOutdoor) 35f else 25f
        val lightScale = (0.45f + 0.55f * roomLightEnergy).coerceIn(0.35f, 1.0f)
        val stanceScale = when (targetStance) {
            Stance.STAND -> 1.0f
            Stance.CROUCH -> 0.72f
            Stance.PRONE -> 0.48f
        }
        val smokeScale = if (smokeActive) 0.25f else 1.0f
        val maxRange = baseRange * lightScale * stanceScale * smokeScale
        if (dist > maxRange || dist < 0.05f) return false to dist

        val rad = Math.toRadians(observerYawDeg.toDouble())
        val fwdX = -sin(rad).toFloat()
        val fwdZ = -cos(rad).toFloat()
        val horizDist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
        val dot = (dx / horizDist) * fwdX + (dz / horizDist) * fwdZ
        return (dot >= FOV_COS) to dist
    }

    fun hearingGainForEvent(eventType: String, distanceM: Float): Float {
        val maxDist = when (eventType) {
            "GUNSHOT" -> 60f
            "BREACH" -> 40f
            "SUPPRESSED" -> 20f
            "SHOUT" -> 12f
            "FOOTSTEP" -> 8f
            else -> 0f
        }
        if (distanceM > maxDist || maxDist <= 0f) return 0f
        val falloff = 1f - (distanceM / maxDist)
        return when (eventType) {
            "GUNSHOT", "BREACH" -> 80f * falloff
            "SUPPRESSED", "SHOUT" -> 45f * falloff
            else -> 22f * falloff
        }
    }
}
