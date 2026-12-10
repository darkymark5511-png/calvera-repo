package com.example.world

import com.example.data.SurfaceId
import com.example.data.missions.DoorDef

class DoorInteractable(
    val def: DoorDef
) {
    var openFraction: Float = 0f
    var targetOpenFraction: Float = 0f
    var locked: Boolean = def.locked
    var barricaded: Boolean = def.barricaded
    var wedged: Boolean = false
    var requiresMasterKey: Boolean = def.requiresMasterKey
    var tripwireActive: Boolean = def.hasTripwireTrap
    var trapInspected: Boolean = false
    var breachHealth: Float = if (def.surface == SurfaceId.BRUSHED_STEEL || def.surface == SurfaceId.PAINTED_STEEL) 120f else 60f

    val isOpen: Boolean get() = openFraction > 0.22f

    fun disarmTrap() {
        tripwireActive = false
        trapInspected = true
    }

    fun toggleNormal(hasMasterKey: Boolean, hasWiper: Boolean, navGrid: NavGrid? = null): String {
        if (wedged) return "line_door_wedged"
        if (barricaded) return "line_door_locked"
        if (locked) {
            if (requiresMasterKey && (hasMasterKey || hasWiper)) {
                locked = false
            } else if (!requiresMasterKey && hasWiper) {
                locked = false
            } else {
                return "line_door_locked"
            }
        }
        targetOpenFraction = if (targetOpenFraction > 0.4f) 0f else 1.0f
        navGrid?.setDoorState(def, isOpen, locked, barricaded, wedged)
        return ""
    }

    fun openSlowly(navGrid: NavGrid? = null) {
        if (wedged || locked || barricaded) return
        targetOpenFraction = 0.38f
        navGrid?.setDoorState(def, isOpen, locked, barricaded, wedged)
    }

    fun breach(speedBonus: Float = 1f, navGrid: NavGrid? = null) {
        wedged = false
        locked = false
        barricaded = false
        breachHealth = 0f
        targetOpenFraction = 1.0f
        openFraction = (openFraction + 0.45f * speedBonus).coerceAtMost(1.0f)
        navGrid?.setDoorState(def, isOpen, locked, barricaded, wedged)
    }

    fun wedge(navGrid: NavGrid? = null) {
        wedged = true
        targetOpenFraction = 0f
        navGrid?.setDoorState(def, isOpen, locked, barricaded, wedged)
    }

    fun step(dt: Float, navGrid: NavGrid?): Boolean {
        val prevOpen = isOpen
        val diff = targetOpenFraction - openFraction
        if (kotlin.math.abs(diff) > 0.005f) {
            val rate = if (targetOpenFraction < 0.5f) 1.8f else 3.2f
            openFraction += diff.coerceIn(-rate * dt, rate * dt)
        } else {
            openFraction = targetOpenFraction
        }
        val nowOpen = isOpen
        if (prevOpen != nowOpen) {
            navGrid?.setDoorState(def, nowOpen, locked, barricaded, wedged)
            return true
        }
        return false
    }

    fun currentYawDeg(): Float = def.yawDeg + openFraction * 90f
}
