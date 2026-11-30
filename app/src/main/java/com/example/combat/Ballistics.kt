package com.example.combat

import com.example.core.HitZone
import com.example.data.MaterialsDB
import com.example.data.SurfaceId
import com.example.data.WeaponClass
import com.example.data.WeaponDef
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class AabbBox(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
    val surface: SurfaceId,
    val tag: String = ""
)

data class BulletHitResult(
    val hitX: Float,
    val hitY: Float,
    val hitZ: Float,
    val distance: Float,
    val surface: SurfaceId,
    val ricochet: Boolean,
    val remainingEnergy: Float
)

data class ActiveGrenade(
    var active: Boolean = false,
    var type: String = "FLASH",
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var floor: Int = 0,
    var fuseTimer: Float = 2.0f,
    var effectTimer: Float = 0f,
    var detonated: Boolean = false,
    var radiusM: Float = 7.0f
)

data class BulletTracer(
    var active: Boolean = false,
    var x0: Float = 0f,
    var y0: Float = 0f,
    var z0: Float = 0f,
    var x1: Float = 0f,
    var y1: Float = 0f,
    var z1: Float = 0f,
    var ttl: Float = 0f
)

data class ImpactDecal(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var nx: Float = 0f,
    var ny: Float = 1f,
    var nz: Float = 0f,
    var kind: Int = 0 // 0 = bullet hole, 1 = scorch, 2 = blood spot
)

enum class FxKind {
    FIREBALL,
    SMOKE,
    SPARK,
    SHOCKWAVE,
    DEBRIS,
    BLOOD_SPURT
}

data class FxParticle(
    var active: Boolean = false,
    var kind: FxKind = FxKind.SPARK,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var size: Float = 0.08f,
    var endSize: Float = 0.25f,
    var floor: Int = 0,
    var ttl: Float = 0f,
    var maxTtl: Float = 1f
)

data class DetachedGib(
    var active: Boolean = false,
    var isArm: Boolean = true,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var yawDeg: Float = 0f,
    var pitchDeg: Float = 0f,
    var floor: Int = 0,
    var ttl: Float = 0f,
    var settled: Boolean = false
)

object Ballistics {
    fun closedDoorBoxes(doors: List<com.example.world.DoorInteractable>): List<AabbBox> {
        val list = ArrayList<AabbBox>(doors.size)
        for (d in doors) {
            if (d.isOpen) continue
            val fy = d.def.floor * 3.2f
            val rot = kotlin.math.abs(d.def.yawDeg % 180f)
            val hx = if (rot in 45f..135f) 0.06f else 0.59f
            val hz = if (rot in 45f..135f) 0.59f else 0.06f
            list.add(AabbBox(d.def.x - hx, fy, d.def.z - hz, d.def.x + hx, fy + 2.22f, d.def.z + hz, d.def.surface, "door_${d.def.id}"))
        }
        return list
    }
    fun computeDamage(
        baseDamage: Float,
        distanceM: Float,
        effectiveRangeM: Float,
        penetrationFactor: Float,
        zone: HitZone,
        protectionPct: Float
    ): Float {
        val rangeFalloff = if (effectiveRangeM <= 0.0f) {
            1.0f
        } else {
            val ratio = (distanceM / effectiveRangeM).coerceAtLeast(0f)
            (1.0f - (ratio - 1.0f).coerceAtLeast(0f) * 0.45f).coerceIn(0.25f, 1.0f)
        }
        val clampedProt = protectionPct.coerceIn(0f, 95f)
        val armorMult = 1.0f - clampedProt / 100.0f
        return max(0.0f, baseDamage * rangeFalloff * penetrationFactor.coerceIn(0f, 1f) * zone.multiplier * armorMult)
    }

    fun nonLethalStunSeconds(weapon: WeaponDef, distanceM: Float, heavyArmor: Boolean): Pair<Float, Boolean> {
        return when (weapon.weaponClass) {
            WeaponClass.CED -> (if (heavyArmor) 2.0f else 5.0f) to false
            WeaponClass.BATON -> 3.0f to false
            WeaponClass.SHOTGUN -> 4.0f to (distanceM < 5.0f) // beanbag lethal risk under 5m
            WeaponClass.GEL_LAUNCHER -> 4.5f to false
            else -> 0f to false
        }
    }

    fun rayIntersectAabb(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        box: AabbBox,
        maxDist: Float
    ): Float {
        var tmin = 0f
        var tmax = maxDist

        if (kotlin.math.abs(dx) < 1e-6f) {
            if (ox < box.minX || ox > box.maxX) return -1f
        } else {
            val inv = 1f / dx
            var t1 = (box.minX - ox) * inv
            var t2 = (box.maxX - ox) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tmin = max(tmin, t1)
            tmax = min(tmax, t2)
            if (tmin > tmax) return -1f
        }

        if (kotlin.math.abs(dy) < 1e-6f) {
            if (oy < box.minY || oy > box.maxY) return -1f
        } else {
            val inv = 1f / dy
            var t1 = (box.minY - oy) * inv
            var t2 = (box.maxY - oy) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tmin = max(tmin, t1)
            tmax = min(tmax, t2)
            if (tmin > tmax) return -1f
        }

        if (kotlin.math.abs(dz) < 1e-6f) {
            if (oz < box.minZ || oz > box.maxZ) return -1f
        } else {
            val inv = 1f / dz
            var t1 = (box.minZ - oz) * inv
            var t2 = (box.maxZ - oz) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tmin = max(tmin, t1)
            tmax = min(tmax, t2)
            if (tmin > tmax) return -1f
        }
        return tmin
    }

    fun rayIntersectCylinder(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        cx: Float, baseY: Float, cz: Float,
        radius: Float, height: Float,
        maxDist: Float
    ): Pair<Float, HitZone>? {
        val a = dx * dx + dz * dz
        if (a < 1e-6f) return null
        val fx = ox - cx
        val fz = oz - cz
        val b = 2f * (fx * dx + fz * dz)
        val c = fx * fx + fz * fz - radius * radius
        val disc = b * b - 4f * a * c
        if (disc < 0f) return null
        val t = (-b - sqrt(disc)) / (2f * a)
        if (t < 0f || t > maxDist) return null
        val hitY = oy + dy * t
        if (hitY < baseY || hitY > baseY + height) return null
        val rel = (hitY - baseY) / height
        val zone = when {
            rel >= 0.87f -> HitZone.HEAD
            rel >= 0.80f -> HitZone.NECK
            rel >= 0.45f -> HitZone.TORSO
            rel >= 0.35f -> HitZone.ARMS
            else -> HitZone.LEGS
        }
        return t to zone
    }

    fun tracePenetration(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        walls: List<AabbBox>,
        maxDist: Float
    ): Pair<Float, BulletHitResult?> {
        var energy = 1.0f
        var closestStop = maxDist
        var lastHit: BulletHitResult? = null
        // Gather up to 3 wall intersections sorted by distance
        var firstT = maxDist
        var firstBox: AabbBox? = null
        for (i in walls.indices) {
            val box = walls[i]
            val t = rayIntersectAabb(ox, oy, oz, dx, dy, dz, box, maxDist)
            if (t >= 0f && t < firstT) {
                firstT = t
                firstBox = box
            }
        }
        if (firstBox != null) {
            val retention = MaterialsDB.penetrationFactor(firstBox.surface)
            val ricochet = MaterialsDB.canRicochet(firstBox.surface) && retention <= 0.12f
            lastHit = BulletHitResult(
                hitX = ox + dx * firstT,
                hitY = oy + dy * firstT,
                hitZ = oz + dz * firstT,
                distance = firstT,
                surface = firstBox.surface,
                ricochet = ricochet,
                remainingEnergy = retention
            )
            energy *= retention
            if (energy < 0.15f) {
                closestStop = firstT
            }
        }
        return energy to (lastHit?.copy(distance = closestStop))
    }
}
