package com.example.ai

import com.example.combat.DamageTracker
import com.example.core.CommandStatus
import com.example.core.SquadCommandType
import com.example.core.SuspectState
import com.example.data.OperatorProfile
import com.example.data.missions.ActorSpawnDef
import kotlin.math.atan2
import kotlin.math.sqrt

data class QueuedCommand(
    val id: Int,
    val type: SquadCommandType,
    var status: CommandStatus,
    val targetX: Float,
    val targetZ: Float,
    val targetFloor: Int,
    val doorId: String = "",
    var timerSec: Float = 0f
)

class SuspectRuntime(val spawn: ActorSpawnDef) {
    var x: Float = spawn.x
    var y: Float = spawn.floor * 3.2f
    var z: Float = spawn.z
    var floor: Int = spawn.floor
    var yawDeg: Float = spawn.yawDeg
    var roomId: String = spawn.roomId

    var awareness: Float = 0f
    var morale: Float = if (spawn.armored) 88f else 66f
    var suppression: Float = 0f
    var state: SuspectState = SuspectState.CALM
    var cuffed: Boolean = false
    var weaponDropped: Boolean = false
    var fakeSurrenderArmed: Boolean = false
    var ambushCooldown: Float = 0f
    var fireCooldown: Float = 0f
    var lastKnownPlayerX: Float = x
    var lastKnownPlayerZ: Float = z
    var lastKnownTimer: Float = 0f
    var patrolDir: Float = 1f
    var coverOffsetX: Float = 0f
    var coverOffsetZ: Float = 0f
    var flankDir: Float = if ((spawn.x.toInt() + spawn.z.toInt()) % 2 == 0) 1f else -1f
    var lastMoveSpeed: Float = 0f
    var flinchTimer: Float = 0f
    var isAiming: Boolean = false
    val damage = DamageTracker(hp = 100f)

    fun isActiveThreat(): Boolean =
        !cuffed && state != SuspectState.SURRENDERED && state != SuspectState.DOWN && !damage.downed

    fun addSuppression(amount: Float) {
        if (!isActiveThreat()) return
        suppression = (suppression + amount).coerceIn(0f, 100f)
        morale = (morale - amount * 0.18f).coerceAtLeast(10f)
    }

    fun addAwareness(delta: Float, px: Float, pz: Float) {
        if (state == SuspectState.SURRENDERED || state == SuspectState.DOWN || damage.downed) return
        awareness = (awareness + delta).coerceIn(0f, 100f)
        if (delta > 0f) {
            lastKnownPlayerX = px
            lastKnownPlayerZ = pz
            lastKnownTimer = 20f
        }
        updateStateFromMeters()
    }

    fun updateStateFromMeters() {
        if (damage.downed) {
            state = SuspectState.DOWN
            return
        }
        if (cuffed || state == SuspectState.SURRENDERED) return
        if (damage.flashTimer > 0f || damage.gasTimer > 0f || damage.stunTimer > 0f) {
            state = SuspectState.PANICKED
            return
        }
        state = when {
            awareness >= 75f -> SuspectState.ENGAGED
            awareness >= 50f -> SuspectState.ALERT
            awareness >= 25f -> SuspectState.SUSPICIOUS
            else -> SuspectState.CALM
        }
    }

    fun trySurrender(flanked: Boolean, carvajalBonus: Boolean): Boolean {
        if (!isActiveThreat()) return false
        val threshold = 48f + (if (flanked) 24f else 0f) + (if (carvajalBonus) 16f else 0f) + (suppression * 0.12f)
        if (damage.hp < 45f || damage.flashTimer > 0f || damage.gasTimer > 0f || morale < threshold) {
            state = SuspectState.SURRENDERED
            weaponDropped = true
            return true
        }
        return false
    }

    fun facePoint(tx: Float, tz: Float) {
        yawDeg = Math.toDegrees(atan2(-(tx - x).toDouble(), -(tz - z).toDouble())).toFloat()
    }
}

class SquadMemberRuntime(
    val profile: OperatorProfile,
    val level: Int,
    var x: Float,
    var z: Float,
    var floor: Int,
    val stationedInHq: Boolean = false,
    val homeYawDeg: Float = 0f
) {
    var y: Float = floor * 3.2f
    var yawDeg: Float = homeYawDeg
    var idlePhase: Float = 0f
    var fireCooldown: Float = 0f
    var reviveProgress: Float = 0f
    var currentCalloutKey: String = ""
    var tacticMode: String = "FOLLOW"
    var sectorYawDeg: Float = homeYawDeg
    var shoutCooldown: Float = 0f
    var pieTimer: Float = 0f
    var lastMoveSpeed: Float = 0f
    var flinchTimer: Float = 0f
    var isAiming: Boolean = false
    val damage = DamageTracker(hp = 100f)
    var path: List<Triple<Int, Float, Float>> = emptyList()
    var pathIdx: Int = 0

    fun moveToward(tx: Float, tz: Float, tf: Int, speed: Float, dt: Float) {
        if (damage.downed) return
        if (floor != tf) {
            floor = tf
            y = floor * 3.2f
        }
        val dx = tx - x
        val dz = tz - z
        val dist = sqrt(dx * dx + dz * dz)
        if (dist > 0.25f) {
            val step = (speed * dt).coerceAtMost(dist)
            x += (dx / dist) * step
            z += (dz / dist) * step
            yawDeg = Math.toDegrees(atan2(-dx.toDouble(), -dz.toDouble())).toFloat()
        }
    }
}

class CivilianRuntime(val spawn: ActorSpawnDef) {
    var x: Float = spawn.x
    var y: Float = spawn.floor * 3.2f
    var z: Float = spawn.z
    var floor: Int = spawn.floor
    var yawDeg: Float = spawn.yawDeg
    var roomId: String = spawn.roomId
    val isHostage: Boolean = spawn.roleType == "HOSTAGE"
    val isWitness: Boolean = spawn.roleType == "WITNESS"
    val isKeyholder: Boolean = spawn.roleType == "KEYHOLDER"
    var isBleeding: Boolean = spawn.roleType == "BLEEDING_CIV"
    var rescued: Boolean = false
    var evacuated: Boolean = false
    var restrained: Boolean = spawn.roleType == "HOSTAGE"
    var hasMasterKey: Boolean = spawn.roleType == "KEYHOLDER"
    var trustMeter: Float = if (spawn.roleType == "WITNESS") 45f else 100f
    var freeProgress: Float = 0f
    var panicked: Boolean = false
    var lastMoveSpeed: Float = 0f
    val damage = DamageTracker(hp = if (isBleeding) 68f else 100f, bleedPerSec = if (isBleeding) 0.9f else 0f)
}
