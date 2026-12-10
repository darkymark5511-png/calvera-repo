package com.example.render

import com.example.data.WeaponClass
import kotlin.math.cos
import kotlin.math.sin

enum class CharacterAnimState {
    CIVILIAN_IDLE,
    TACTICAL_READY,
    WALK_STRIDE,
    SPRINT_LOW_READY,
    ADS_AIM,
    HIT_FLINCH,
    SURRENDER_HANDS_UP,
    KNEEL_RESTRAINED,
    DOWNED
}

data class CharacterPoseInput(
    val timeSec: Float = 0f,
    val phaseOffset: Float = 0f,
    val moveSpeed: Float = 0f,
    val isSprinting: Boolean = false,
    val isAds: Boolean = false,
    val flinchBlend: Float = 0f,
    val handsUp: Boolean = false,
    val kneeling: Boolean = false,
    val downed: Boolean = false,
    val armed: Boolean = true,
    val isSwat: Boolean = true,
    val weaponClass: WeaponClass = WeaponClass.CARBINE,
    val breathOffset: Float = 0f
)

data class JointEuler(
    val pitchX: Float = 0f,
    val yawY: Float = 0f,
    val rollZ: Float = 0f
)

data class CharacterPoseTransforms(
    val state: CharacterAnimState,
    val pelvisOffsetY: Float,
    val downedPitchDeg: Float,
    val pelvisYawY: Float,
    val torso: JointEuler,
    val head: JointEuler,
    val leftUpperArm: JointEuler,
    val leftForearm: JointEuler,
    val rightUpperArm: JointEuler,
    val rightForearm: JointEuler,
    val leftThigh: JointEuler,
    val leftCalf: JointEuler,
    val rightThigh: JointEuler,
    val rightCalf: JointEuler,
    val weaponLocalX: Float,
    val weaponLocalY: Float,
    val weaponLocalZ: Float,
    val weaponPitchX: Float,
    val weaponYawY: Float
)

/**
 * Real-time procedural hierarchical pose solver for 11-part articulated human rigs
 * (canonical +Z forward, limbs hanging along -Y from joint pivots). Eliminates all
 * static A/T-poses across tactical ready, locomotion, ADS, surrender, kneeling & downed states.
 */
object CharacterAnimator {

    fun solvePose(input: CharacterPoseInput): CharacterPoseTransforms {
        val t = input.timeSec + input.phaseOffset
        val moving = input.moveSpeed > 0.12f
        val state = when {
            input.downed -> CharacterAnimState.DOWNED
            input.handsUp && input.kneeling -> CharacterAnimState.KNEEL_RESTRAINED
            input.handsUp -> CharacterAnimState.SURRENDER_HANDS_UP
            input.flinchBlend > 0.12f -> CharacterAnimState.HIT_FLINCH
            input.isSprinting && moving -> CharacterAnimState.SPRINT_LOW_READY
            input.isAds && input.armed -> CharacterAnimState.ADS_AIM
            moving -> CharacterAnimState.WALK_STRIDE
            input.armed -> CharacterAnimState.TACTICAL_READY
            else -> CharacterAnimState.CIVILIAN_IDLE
        }

        if (state == CharacterAnimState.DOWNED) {
            return CharacterPoseTransforms(
                state = state,
                pelvisOffsetY = 0.14f,
                downedPitchDeg = 86f,
                pelvisYawY = 0f,
                torso = JointEuler(4f, 0f, 0f),
                head = JointEuler(-8f, 12f, 0f),
                leftUpperArm = JointEuler(-14f, 0f, 24f),
                leftForearm = JointEuler(-28f, 0f, -8f),
                rightUpperArm = JointEuler(-10f, 0f, -22f),
                rightForearm = JointEuler(-22f, 0f, 10f),
                leftThigh = JointEuler(6f, 0f, 8f),
                leftCalf = JointEuler(16f, 0f, 0f),
                rightThigh = JointEuler(-4f, 0f, -7f),
                rightCalf = JointEuler(12f, 0f, 0f),
                weaponLocalX = 0.08f,
                weaponLocalY = 1.15f,
                weaponLocalZ = 0.24f,
                weaponPitchX = 0f,
                weaponYawY = 0f
            )
        }

        val walkRate = if (input.isSprinting) 9.8f else 6.4f
        val walkAmp = if (!moving) 0f else if (input.isSprinting) 34f else (input.moveSpeed / 3.2f).coerceIn(0.35f, 1.0f) * 24f
        val stridePhase = t * walkRate
        val lStride = sin(stridePhase) * walkAmp
        val rStride = -lStride
        val lKneeFlex = ((-sin(stridePhase)).coerceAtLeast(0f)) * (walkAmp * 1.45f)
        val rKneeFlex = ((sin(stridePhase)).coerceAtLeast(0f)) * (walkAmp * 1.45f)
        val walkBobY = if (moving) kotlin.math.abs(sin(stridePhase)) * 0.025f else 0f

        val breath = input.breathOffset
        val idleScanYaw = sin(t * 0.75f) * 7f
        val flinchBack = input.flinchBlend * 18f

        // Legs (negative pitchX swings thigh forward +Z; positive pitchX flexes calf backward at knee)
        val (lThigh, lCalf, rThigh, rCalf, kneeDropY) = if (state == CharacterAnimState.KNEEL_RESTRAINED) {
            LegPack(
                JointEuler(-78f, 0f, 5f),
                JointEuler(108f, 0f, 0f),
                JointEuler(-78f, 0f, -5f),
                JointEuler(108f, 0f, 0f),
                -0.36f
            )
        } else if (moving) {
            LegPack(
                JointEuler(-lStride, 0f, 2f),
                JointEuler(lKneeFlex, 0f, 0f),
                JointEuler(-rStride, 0f, -2f),
                JointEuler(rKneeFlex, 0f, 0f),
                walkBobY
            )
        } else if (input.armed) {
            // Athletic tactical stance: slight knee soften & combat weight forward
            LegPack(
                JointEuler(-7f, 0f, 4f),
                JointEuler(12f, 0f, 0f),
                JointEuler(5f, 0f, -4f),
                JointEuler(10f, 0f, 0f),
                0f
            )
        } else {
            LegPack(
                JointEuler(-2f, 0f, 2.5f),
                JointEuler(4f, 0f, 0f),
                JointEuler(2f, 0f, -2.5f),
                JointEuler(4f, 0f, 0f),
                0f
            )
        }

        // Upper body & arms
        return when (state) {
            CharacterAnimState.SURRENDER_HANDS_UP,
            CharacterAnimState.KNEEL_RESTRAINED -> {
                val tremor = sin(t * 4.5f) * 2.5f
                CharacterPoseTransforms(
                    state = state,
                    pelvisOffsetY = breath + kneeDropY,
                    downedPitchDeg = 0f,
                    pelvisYawY = 0f,
                    torso = JointEuler(-4f + flinchBack * 0.4f, 0f, 0f),
                    head = JointEuler(-6f, idleScanYaw * 0.6f, 0f),
                    leftUpperArm = JointEuler(-146f + tremor, 0f, 18f),
                    leftForearm = JointEuler(-22f, 0f, -14f),
                    rightUpperArm = JointEuler(-146f - tremor, 0f, -18f),
                    rightForearm = JointEuler(-22f, 0f, 14f),
                    leftThigh = lThigh,
                    leftCalf = lCalf,
                    rightThigh = rThigh,
                    rightCalf = rCalf,
                    weaponLocalX = 0f,
                    weaponLocalY = 0f,
                    weaponLocalZ = 0f,
                    weaponPitchX = 0f,
                    weaponYawY = 0f
                )
            }

            CharacterAnimState.TACTICAL_READY,
            CharacterAnimState.ADS_AIM,
            CharacterAnimState.WALK_STRIDE,
            CharacterAnimState.SPRINT_LOW_READY,
            CharacterAnimState.HIT_FLINCH -> {
                if (!input.armed) {
                    // Civilian walking or casual standing (natural gentle elbow bend, zero A-pose)
                    val armSwing = if (moving) lStride * 0.72f else sin(t * 1.1f) * 2.5f
                    CharacterPoseTransforms(
                        state = state,
                        pelvisOffsetY = breath + kneeDropY,
                        downedPitchDeg = 0f,
                        pelvisYawY = 0f,
                        torso = JointEuler(3f - flinchBack, 0f, 0f),
                        head = JointEuler(-flinchBack * 0.8f, idleScanYaw, 0f),
                        leftUpperArm = JointEuler(-8f + armSwing, 0f, -6f),
                        leftForearm = JointEuler(-18f - kotlin.math.abs(armSwing) * 0.25f, 0f, 0f),
                        rightUpperArm = JointEuler(-8f - armSwing, 0f, 6f),
                        rightForearm = JointEuler(-18f - kotlin.math.abs(armSwing) * 0.25f, 0f, 0f),
                        leftThigh = lThigh,
                        leftCalf = lCalf,
                        rightThigh = rThigh,
                        rightCalf = rCalf,
                        weaponLocalX = 0f,
                        weaponLocalY = 0f,
                        weaponLocalZ = 0f,
                        weaponPitchX = 0f,
                        weaponYawY = 0f
                    )
                } else {
                    val isSidearm = input.weaponClass == WeaponClass.PISTOL ||
                        input.weaponClass == WeaponClass.REVOLVER ||
                        input.weaponClass == WeaponClass.CED
                    val adsLift = if (state == CharacterAnimState.ADS_AIM) -10f else 0f
                    val lowReadyDip = if (state == CharacterAnimState.SPRINT_LOW_READY) 16f else 0f
                    val sway = sin(t * 1.9f) * 1.6f
                    val torsoLean = if (state == CharacterAnimState.ADS_AIM) 7f else 5f

                    if (isSidearm) {
                        // Two-handed tactical handgun draw/ready
                        CharacterPoseTransforms(
                            state = state,
                            pelvisOffsetY = breath + kneeDropY,
                            downedPitchDeg = 0f,
                            pelvisYawY = -6f,
                            torso = JointEuler(torsoLean - flinchBack, 6f, 0f),
                            head = JointEuler(3f - flinchBack, idleScanYaw * 0.45f, 0f),
                            leftUpperArm = JointEuler(-56f + adsLift + lowReadyDip + sway, 0f, -20f),
                            leftForearm = JointEuler(-38f + adsLift * 0.5f, 0f, -24f),
                            rightUpperArm = JointEuler(-58f + adsLift + lowReadyDip - sway, 0f, 16f),
                            rightForearm = JointEuler(-32f + adsLift * 0.5f, 0f, 12f),
                            leftThigh = lThigh,
                            leftCalf = lCalf,
                            rightThigh = rThigh,
                            rightCalf = rCalf,
                            weaponLocalX = 0.01f,
                            weaponLocalY = 1.32f + breath - adsLift * 0.005f - lowReadyDip * 0.005f,
                            weaponLocalZ = 0.42f,
                            weaponPitchX = if (lowReadyDip > 0f) 24f else 0f,
                            weaponYawY = 0f
                        )
                    } else {
                        // Rifle / SMG / Shotgun low-ready & shouldered tactical stance
                        CharacterPoseTransforms(
                            state = state,
                            pelvisOffsetY = breath + kneeDropY,
                            downedPitchDeg = 0f,
                            pelvisYawY = -10f,
                            torso = JointEuler(torsoLean - flinchBack, 10f, 0f),
                            head = JointEuler(4f - flinchBack, -6f + idleScanYaw * 0.45f, 0f),
                            leftUpperArm = JointEuler(-48f + adsLift + lowReadyDip + sway, 0f, -16f),
                            leftForearm = JointEuler(-56f + adsLift * 0.5f, 0f, -28f),
                            rightUpperArm = JointEuler(-28f + adsLift + lowReadyDip - sway, 0f, 10f),
                            rightForearm = JointEuler(-76f + adsLift * 0.4f, 0f, 14f),
                            leftThigh = lThigh,
                            leftCalf = lCalf,
                            rightThigh = rThigh,
                            rightCalf = rCalf,
                            weaponLocalX = -0.02f,
                            weaponLocalY = 1.24f + breath - adsLift * 0.005f - lowReadyDip * 0.005f,
                            weaponLocalZ = 0.30f,
                            weaponPitchX = if (lowReadyDip > 0f) 18f else 6f,
                            weaponYawY = 18f
                        )
                    }
                }
            }

            CharacterAnimState.CIVILIAN_IDLE -> {
                val sway = sin(t * 1.15f) * 2.2f
                CharacterPoseTransforms(
                    state = state,
                    pelvisOffsetY = breath,
                    downedPitchDeg = 0f,
                    pelvisYawY = 0f,
                    torso = JointEuler(2f, 0f, 0f),
                    head = JointEuler(0f, idleScanYaw, 0f),
                    leftUpperArm = JointEuler(-6f + sway, 0f, -5f),
                    leftForearm = JointEuler(-16f, 0f, 0f),
                    rightUpperArm = JointEuler(-6f - sway, 0f, 5f),
                    rightForearm = JointEuler(-16f, 0f, 0f),
                    leftThigh = lThigh,
                    leftCalf = lCalf,
                    rightThigh = rThigh,
                    rightCalf = rCalf,
                    weaponLocalX = 0f,
                    weaponLocalY = 0f,
                    weaponLocalZ = 0f,
                    weaponPitchX = 0f,
                    weaponYawY = 0f
                )
            }
        }
    }

    private data class LegPack(
        val lThigh: JointEuler,
        val lCalf: JointEuler,
        val rThigh: JointEuler,
        val rCalf: JointEuler,
        val dropY: Float
    )
}
