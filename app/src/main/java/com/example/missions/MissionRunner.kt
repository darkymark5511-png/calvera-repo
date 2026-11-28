package com.example.missions

import com.example.ai.CivilianRuntime
import com.example.ai.PerceptionSystem
import com.example.ai.QueuedCommand
import com.example.ai.SquadMemberRuntime
import com.example.ai.SuspectRuntime
import com.example.combat.ActiveGrenade
import com.example.combat.Ballistics
import com.example.combat.BulletTracer
import com.example.combat.DamageTracker
import com.example.combat.DebriefSummary
import com.example.combat.ImpactDecal
import com.example.combat.RoeEventLog
import com.example.combat.ScoringModel
import com.example.core.AudioSynth
import com.example.core.CommandStatus
import com.example.core.Constants
import com.example.core.FireMode
import com.example.core.HitZone
import com.example.core.OperatorAppearance
import com.example.core.PlayerLoadout
import com.example.core.Rng
import com.example.core.RoeMode
import com.example.core.SoundEffectId
import com.example.core.SquadCommandType
import com.example.core.Stance
import com.example.core.SuspectState
import com.example.core.VoiceProfile
import com.example.data.CatalogDB
import com.example.data.GearDB
import com.example.data.RosterDB
import com.example.data.WeaponDef
import com.example.data.missions.EvidenceSpawnDef
import com.example.data.missions.MissionData
import com.example.data.missions.RuleModuleType
import com.example.world.BuiltWorld
import com.example.world.DoorInteractable
import com.example.world.HqStation
import com.example.world.WorldBuilder
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class ShellCasing(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var floor: Int = 0,
    var yawDeg: Float = 0f,
    var ttl: Float = 0f
)

data class SubtitleEntry(
    val speakerKey: String,
    val speakerLiteral: String = "",
    val lineKey: String,
    val ttlSec: Float = 4.2f
)

data class PlayerInputs(
    var moveForward: Float = 0f,
    var moveRight: Float = 0f,
    var yawDelta: Float = 0f,
    var pitchDelta: Float = 0f,
    var sprinting: Boolean = false,
    var ads: Boolean = false,
    var leanDir: Int = 0 // -1, 0, +1
)

class MissionRunner(
    val built: BuiltWorld,
    val roeMode: RoeMode,
    val loadout: PlayerLoadout,
    val appearance: OperatorAppearance,
    squadIds: List<String>,
    operatorLevels: Map<String, Int>,
    val crowdDensity: Float
) {
    val mission: MissionData = built.mission
    val isHq: Boolean = mission.id == "hq"
    val ruleState = RuleModuleState(mission.ruleModule)
    private val rng = Rng(Rng.hashString(mission.id) + 101L)

    // Player runtime
    var playerX: Float = mission.playerSpawnX
    var playerY: Float = mission.playerSpawnFloor * WorldBuilder.FLOOR_HEIGHT
    var playerZ: Float = mission.playerSpawnZ
    var playerFloor: Int = mission.playerSpawnFloor
    var playerYawDeg: Float = 0f
    var squadAnchorYawDeg: Float = 0f
    var playerPitchDeg: Float = 0f
    var playerStance: Stance = Stance.STAND
    var playerLean: Float = 0f
    var stamina: Float = 100f
    var adsBlend: Float = 0f
    var hopVelY: Float = 0f
    var hopOffsetY: Float = 0f
    var recoilPitchOffset: Float = 0f
    var headBobPhase: Float = 0f
    var flashBlindTimer: Float = 0f
    var damageFlashTimer: Float = 0f
    var lastDamageAngleDeg: Float = 0f
    val playerDamage = DamageTracker(hp = Constants.PLAYER_MAX_HP)

    // Equipped weapons & ammo
    var activeSlot: Int = 0 // 0=primary, 1=sidearm, 2=nonLethal
    private val slotWeapons = listOf(
        CatalogDB.findWeapon(loadout.primaryId) ?: CatalogDB.primaries.first(),
        CatalogDB.findWeapon(loadout.sidearmId) ?: CatalogDB.sidearms.first(),
        CatalogDB.findWeapon(loadout.nonLethalId) ?: CatalogDB.nonLethals.first()
    )
    private val extraMag = CatalogDB.findAttachment(loadout.primaryAttachments["magazine"] ?: "")?.extraMagRounds ?: 0
    val magAmmo = intArrayOf(slotWeapons[0].magSize + extraMag, slotWeapons[1].magSize, slotWeapons[2].magSize)
    val reserveAmmo = intArrayOf((slotWeapons[0].magSize + extraMag) * 4, slotWeapons[1].magSize * 4, slotWeapons[2].magSize * 5)
    var activeFireMode: FireMode = slotWeapons[0].fireModes.first()
    var fireCooldown: Float = 0f
    var reloadTimer: Float = 0f
    var muzzleFlashTimer: Float = 0f
    var grenadeCount: Int = 3
    var lightOn: Boolean = false
    var laserOn: Boolean = "corvane_ls5" in loadout.equipmentIds
    var nvgOn: Boolean = false
    var thermalOn: Boolean = false
    var equipmentBattery: Float = 100f

    // Polecam live state
    var poleCamDoor: DoorInteractable? = null

    // Entities
    val suspects = ArrayList<SuspectRuntime>()
    val civilians = ArrayList<CivilianRuntime>()
    val squad = ArrayList<SquadMemberRuntime>()
    val collectedEvidence = HashSet<String>()
    val remainingEvidence = ArrayList<EvidenceSpawnDef>()
    val commandQueue = ArrayList<QueuedCommand>()
    val roeLog = ArrayList<RoeEventLog>()
    val subtitles = ArrayList<SubtitleEntry>()

    // Pre-allocated pools
    val tracers = Array(24) { BulletTracer() }
    val decals = Array(48) { ImpactDecal() }
    val shellCasings = Array(32) { ShellCasing() }
    val grenades = Array(8) { ActiveGrenade() }
    private var tracerCursor = 0
    private var decalCursor = 0
    private var casingCursor = 0
    private var nextCmdId = 1

    // Simulation counters
    var elapsedSec: Float = 0f
    var visibleRooms: Set<String> = emptySet()
    var currentPromptKey: String = ""
    var nearbyDoor: DoorInteractable? = null
    var nearbyHqStation: HqStation? = null
    var missionEnded: Boolean = false
    var debriefSummary: DebriefSummary? = null

    private val weightKg = GearDB.computeTotalWeightKg(loadout, appearance)
    private val weightSpeedMult = GearDB.speedMultiplierForWeight(weightKg)
    private val weightStamMult = GearDB.staminaMultiplierForWeight(weightKg)
    private var losRoundRobinIdx = 0
    private var pathQueriesThisTick = 0
    private var stepAudioTimer = 0f
    private var heartbeatTimer = 0f
    private var operatorDownedCount = 0
    private var civilianCasualties = 0
    private var extraScoreDelta = 0
    private var lastPromptRefresh = 0f

    val hasWiper: Boolean = "wiper" in squadIds
    val hasCarvajal: Boolean = "carvajal" in squadIds
    val hasWhitfield: Boolean = "whitfield" in squadIds
    val hasCole: Boolean = "cole" in squadIds

    init {
        remainingEvidence.addAll(mission.evidence)
        var civSpawned = 0
        val civTargetCap = (mission.actors.count { it.roleType == "CIVILIAN" } * crowdDensity).toInt().coerceAtLeast(1)
        for (actor in mission.actors) {
            when (actor.roleType) {
                "SUSPECT" -> suspects.add(SuspectRuntime(actor))
                "CIVILIAN" -> {
                    if (civSpawned < civTargetCap || mission.actors.count { it.roleType == "CIVILIAN" } <= 4) {
                        civilians.add(CivilianRuntime(actor))
                        civSpawned++
                    }
                }
                else -> civilians.add(CivilianRuntime(actor))
            }
        }
        if (isHq) {
            // All 8 operators stationed cleanly across HQ 3 floors (never chasing player)
            val hqPosts = listOf(
                Triple(-2.3f, -3.0f, 0 to 160f), // reyes - Floor 1 Briefing
                Triple(2.3f, -3.0f, 0 to 200f),  // okafor - Floor 1 Briefing
                Triple(-3.0f, 2.2f, 0 to 20f),   // steven - Floor 1 Lobby
                Triple(5.5f, 3.8f, 1 to 250f),   // whitfield - Floor 2 Lockers
                Triple(-3.2f, 6.2f, 1 to 180f),  // wiper - Floor 2 Armory
                Triple(5.8f, -2.5f, 1 to 270f),  // carvajal - Floor 2 Lockers
                Triple(-2.8f, 4.8f, 2 to 120f),  // ellery - Floor 3 Roster
                Triple(2.8f, 4.8f, 2 to 240f)    // cole - Floor 3 Roster
            )
            RosterDB.operators.forEachIndexed { idx, profile ->
                val post = hqPosts.getOrElse(idx) { Triple(0f, 4f, 2 to 0f) }
                val lvl = operatorLevels[profile.id] ?: 1
                squad.add(
                    SquadMemberRuntime(
                        profile = profile,
                        level = lvl,
                        x = post.first,
                        z = post.second,
                        floor = post.third.first,
                        stationedInHq = true,
                        homeYawDeg = post.third.second
                    ).apply { idlePhase = idx * 0.85f }
                )
            }
        } else {
            squadIds.take(3).forEachIndexed { idx, opId ->
                val profile = RosterDB.find(opId) ?: RosterDB.operators[idx]
                val lvl = operatorLevels[opId] ?: 1
                val offsetX = (idx - 1) * 1.15f
                squad.add(
                    SquadMemberRuntime(
                        profile = profile,
                        level = lvl,
                        x = playerX + offsetX,
                        z = playerZ + 1.35f,
                        floor = playerFloor,
                        stationedInHq = false,
                        homeYawDeg = 0f
                    ).apply { idlePhase = idx * 0.7f }
                )
            }
        }
        if (mission.ruleModule == RuleModuleType.BOMB_TIMER) {
            ruleState.bombCorrectWire = rng.nextInt(3)
        }
        visibleRooms = built.portalCuller.computeVisibleRooms(playerFloor, playerX, playerZ)
    }

    fun activeWeapon(): WeaponDef = slotWeapons[activeSlot]

    fun step(dt: Float, inputs: PlayerInputs) {
        if (missionEnded) return
        elapsedSec += dt
        pathQueriesThisTick = 0
        AudioSynth.stepTimers(dt)

        stepPlayer(dt, inputs)
        stepDoorsAndStairs(dt)
        stepGrenades(dt)
        stepTracers(dt)
        stepShellCasings(dt)
        stepSuspects(dt)
        stepSquad(dt)
        stepCivilians(dt)
        stepRuleModules(dt)
        stepSubtitles(dt)
        stepRangeTargets(dt)

        visibleRooms = built.portalCuller.computeVisibleRooms(playerFloor, playerX, playerZ)

        lastPromptRefresh += dt
        if (lastPromptRefresh >= 0.08f) {
            lastPromptRefresh = 0f
            updateContextualPrompt()
        }

        if (!isHq) {
            checkMissionCompletion()
        }
    }

    private fun stepPlayer(dt: Float, inputs: PlayerInputs) {
        if (flashBlindTimer > 0f) flashBlindTimer = (flashBlindTimer - dt).coerceAtLeast(0f)
        if (damageFlashTimer > 0f) damageFlashTimer = (damageFlashTimer - dt).coerceAtLeast(0f)
        if (muzzleFlashTimer > 0f) muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (fireCooldown > 0f) fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
        if (reloadTimer > 0f) {
            reloadTimer = (reloadTimer - dt).coerceAtLeast(0f)
            if (reloadTimer == 0f) finishReload()
        }

        if (nvgOn || thermalOn || lightOn) {
            equipmentBattery = (equipmentBattery - dt * 0.45f).coerceAtLeast(0f)
            if (equipmentBattery <= 0f) {
                nvgOn = false; thermalOn = false; lightOn = false
            }
        }

        playerYawDeg = (playerYawDeg + inputs.yawDelta) % 360f
        playerPitchDeg = (playerPitchDeg + inputs.pitchDelta).coerceIn(-82f, 82f)
        recoilPitchOffset = (recoilPitchOffset - dt * 16f).coerceAtLeast(0f)

        val targetAds = if (inputs.ads && reloadTimer <= 0f) 1f else 0f
        adsBlend += (targetAds - adsBlend) * (dt * 12f).coerceAtMost(1f)

        val targetLean = inputs.leanDir.toFloat()
        playerLean += (targetLean - playerLean) * (dt * 10f).coerceAtMost(1f)

        val downed = playerDamage.step(dt)
        if (playerDamage.downed) {
            if (downed || squad.all { it.damage.downed }) {
                finishMission(false)
            }
            return
        }

        if (playerDamage.hp < 35f) {
            heartbeatTimer -= dt
            if (heartbeatTimer <= 0f) {
                heartbeatTimer = 1.15f
                AudioSynth.playSfx(SoundEffectId.HEARTBEAT)
            }
        }

        // Movement
        val canSprint = inputs.sprinting && stamina > 5f && playerStance == Stance.STAND && !inputs.ads
        if (canSprint && (kotlin.math.abs(inputs.moveForward) > 0.1f || kotlin.math.abs(inputs.moveRight) > 0.1f)) {
            stamina = (stamina - dt * 18f / weightStamMult).coerceAtLeast(0f)
        } else {
            stamina = (stamina + dt * 14f * weightStamMult).coerceAtMost(100f)
        }

        val speed = Constants.PLAYER_BASE_SPEED *
            playerStance.speedMult *
            weightSpeedMult *
            (if (canSprint) Constants.PLAYER_SPRINT_MULT else 1f) *
            (if (inputs.ads) 0.72f else 1f) *
            (if (playerDamage.stunTimer > 0f) 0.45f else 1f)

        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val fwdX = -sin(yawRad).toFloat()
        val fwdZ = -cos(yawRad).toFloat()
        val rightX = cos(yawRad).toFloat()
        val rightZ = -sin(yawRad).toFloat()

        var moveX = (fwdX * inputs.moveForward + rightX * inputs.moveRight)
        var moveZ = (fwdZ * inputs.moveForward + rightZ * inputs.moveRight)
        val mag = sqrt(moveX * moveX + moveZ * moveZ)
        if (mag > 1f) { moveX /= mag; moveZ /= mag }

        val nextX = playerX + moveX * speed * dt
        val nextZ = playerZ + moveZ * speed * dt
        if (!collidesPlayer(nextX, playerZ)) playerX = nextX
        if (!collidesPlayer(playerX, nextZ)) playerZ = nextZ

        if (mag > 0.15f) {
            squadAnchorYawDeg = Math.toDegrees(atan2(-moveX.toDouble(), -moveZ.toDouble())).toFloat()
            if (hopOffsetY <= 0.02f) {
                headBobPhase += dt * speed * 2.3f
                stepAudioTimer -= dt
                if (stepAudioTimer <= 0f) {
                    stepAudioTimer = if (canSprint) 0.34f else 0.50f
                    playFootstepForFloor()
                    emitNoise("FOOTSTEP", playerX, playerZ, playerFloor, 1.0f * playerStance.noiseMult)
                }
            }
        }

        // Hop physics
        if (hopOffsetY > 0f || hopVelY > 0f) {
            hopOffsetY += hopVelY * dt
            hopVelY -= 16f * dt
            if (hopOffsetY <= 0f) {
                hopOffsetY = 0f
                hopVelY = 0f
            }
        }

        // Stair floor transition
        for (st in mission.stairs) {
            if (abs(playerX - st.x) < st.width * 0.7f && abs(playerZ - st.z) < st.length * 0.6f) {
                if (playerFloor == st.fromFloor && inputs.moveForward > 0.3f && playerZ < st.z) {
                    playerFloor = st.toFloor
                } else if (playerFloor == st.toFloor && inputs.moveForward > 0.3f && playerZ > st.z) {
                    playerFloor = st.fromFloor
                }
            }
        }
        playerY = playerFloor * WorldBuilder.FLOOR_HEIGHT + hopOffsetY
    }

    private fun collidesPlayer(nx: Float, nz: Float): Boolean {
        val r = 0.28f
        val py0 = playerFloor * WorldBuilder.FLOOR_HEIGHT + 0.15f
        val py1 = py0 + 1.6f
        for (box in built.wallBoxes) {
            if (py1 < box.minY || py0 > box.maxY) continue
            if (nx + r > box.minX && nx - r < box.maxX && nz + r > box.minZ && nz - r < box.maxZ) {
                return true
            }
        }
        for (door in built.doors) {
            if (door.def.floor == playerFloor && !door.isOpen) {
                val rot = abs(door.def.yawDeg % 180f)
                val hx = if (rot in 45f..135f) 0.26f else 0.62f
                val hz = if (rot in 45f..135f) 0.62f else 0.26f
                if (abs(nx - door.def.x) < hx + r * 0.5f && abs(nz - door.def.z) < hz + r * 0.5f) {
                    return true
                }
            }
        }
        return false
    }

    fun triggerHop() {
        if (hopOffsetY <= 0.01f && playerStance == Stance.STAND) {
            hopVelY = 4.2f
        }
    }

    fun toggleCrouch() {
        playerStance = if (playerStance == Stance.CROUCH) Stance.STAND else Stance.CROUCH
    }

    fun toggleProne() {
        playerStance = if (playerStance == Stance.PRONE) Stance.STAND else Stance.PRONE
    }

    fun swapWeapon() {
        activeSlot = (activeSlot + 1) % slotWeapons.size
        activeFireMode = activeWeapon().fireModes.first()
        reloadTimer = 0f
        AudioSynth.playSfx(SoundEffectId.UI_CLICK)
    }

    fun cycleFireMode() {
        val modes = activeWeapon().fireModes
        val idx = (modes.indexOf(activeFireMode) + 1) % modes.size
        activeFireMode = modes[idx]
        AudioSynth.playSfx(SoundEffectId.UI_CLICK)
    }

    fun startReload() {
        if (reloadTimer > 0f) return
        val w = activeWeapon()
        val maxMag = w.magSize + if (activeSlot == 0) extraMag else 0
        if (magAmmo[activeSlot] >= maxMag || reserveAmmo[activeSlot] <= 0) return
        reloadTimer = w.reloadSec
        AudioSynth.playSfx(SoundEffectId.RELOAD_MAG)
    }

    private fun finishReload() {
        val w = activeWeapon()
        val maxMag = w.magSize + if (activeSlot == 0) extraMag else 0
        val needed = maxMag - magAmmo[activeSlot]
        val take = needed.coerceAtMost(reserveAmmo[activeSlot])
        magAmmo[activeSlot] += take
        reserveAmmo[activeSlot] -= take
        AudioSynth.playSfx(SoundEffectId.BOLT_RACK)
    }

    fun firePlayerWeapon() {
        if (playerDamage.downed || reloadTimer > 0f || fireCooldown > 0f) return
        val w = activeWeapon()
        if (magAmmo[activeSlot] <= 0) {
            startReload()
            return
        }
        magAmmo[activeSlot]--
        fireCooldown = 60f / w.rpm.toFloat()
        muzzleFlashTimer = 0.04f

        val muzzleAttach = if (activeSlot == 0) CatalogDB.findAttachment(loadout.primaryAttachments["muzzle"] ?: "") else null
        val gripAttach = if (activeSlot == 0) CatalogDB.findAttachment(loadout.primaryAttachments["grip"] ?: "") else null
        val stockAttach = if (activeSlot == 0) CatalogDB.findAttachment(loadout.primaryAttachments["stock"] ?: "") else null
        val suppressed = muzzleAttach?.suppressed == true
        val recoilMult = (muzzleAttach?.recoilMult ?: 1f) * (gripAttach?.recoilMult ?: 1f) * (stockAttach?.recoilMult ?: 1f)
        recoilPitchOffset = (recoilPitchOffset + w.recoilKick * 3.8f * recoilMult).coerceAtMost(9f)

        val sfx = when {
            suppressed -> SoundEffectId.SHOT_SUPPRESSED
            w.pellets > 1 -> SoundEffectId.SHOT_SHOTGUN
            activeSlot == 1 -> SoundEffectId.SHOT_SIDEARM
            w.damage > 45f -> SoundEffectId.SHOT_RIFLE
            else -> SoundEffectId.SHOT_SMG
        }
        AudioSynth.playSfx(sfx)
        emitNoise(if (suppressed) "SUPPRESSED" else "GUNSHOT", playerX, playerZ, playerFloor, 1f)

        // Witness trust drop on nearby gunfire (M8)
        if (mission.ruleModule == RuleModuleType.WITNESS_TRUST && !suppressed) {
            val wit = civilians.firstOrNull { it.isWitness }
            if (wit != null && dist2D(playerX, playerZ, wit.x, wit.z) < 16f) {
                ruleState.witnessTrust = (ruleState.witnessTrust - 14f).coerceAtLeast(0f)
            }
        }

        val eyeY = playerY + playerStance.eyeHeight
        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val pitchRad = Math.toRadians((playerPitchDeg + recoilPitchOffset).toDouble())
        val baseDx = (-sin(yawRad) * cos(pitchRad)).toFloat()
        val baseDy = sin(pitchRad).toFloat()
        val baseDz = (-cos(yawRad) * cos(pitchRad)).toFloat()

        for (p in 0 until w.pellets) {
            val spreadRad = Math.toRadians((w.spreadDeg * (if (adsBlend > 0.5f) 0.45f else 1f)).toDouble()).toFloat()
            val dx = baseDx + rng.nextRange(-spreadRad, spreadRad)
            val dy = baseDy + rng.nextRange(-spreadRad, spreadRad)
            val dz = baseDz + rng.nextRange(-spreadRad, spreadRad)
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
            castPlayerRay(playerX, eyeY, playerZ, dx / len, dy / len, dz / len, w)
        }
        spawnShellCasing()
    }

    private fun castPlayerRay(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, w: WeaponDef) {
        val maxDist = 120f
        val (penEnergy, wallHit) = Ballistics.tracePenetration(ox, oy, oz, dx, dy, dz, built.wallBoxes, maxDist)
        var endDist = wallHit?.distance ?: maxDist

        // Check HQ firing range targets
        if (isHq) {
            for (rt in built.rangeTargets) {
                if (rt.hitDownTimer > 0f) continue
                val hit = Ballistics.rayIntersectCylinder(ox, oy, oz, dx, dy, dz, rt.x, playerFloor * WorldBuilder.FLOOR_HEIGHT, rt.z, 0.35f, 1.7f, endDist)
                if (hit != null) {
                    rt.hitDownTimer = 4.0f
                    rt.hits++
                    endDist = hit.first
                    AudioSynth.playSfx(SoundEffectId.UI_CLICK)
                }
            }
        }

        // Check suspects
        var bestSuspect: SuspectRuntime? = null
        var bestT = endDist
        var bestZone = HitZone.TORSO
        for (s in suspects) {
            if (s.damage.downed) continue
            val hit = Ballistics.rayIntersectCylinder(ox, oy, oz, dx, dy, dz, s.x, s.y, s.z, 0.36f, 1.75f, bestT)
            if (hit != null) {
                bestT = hit.first
                bestZone = hit.second
                bestSuspect = s
            }
        }

        if (bestSuspect != null) {
            val dist = bestT
            val throughWall = wallHit != null && wallHit.distance < dist
            val penFactor = if (throughWall) penEnergy else 1.0f
            if (w.isNonLethal) {
                val (stunSec, lethalRisk) = Ballistics.nonLethalStunSeconds(w, dist, bestSuspect.spawn.armored)
                bestSuspect.damage.stunTimer = stunSec
                bestSuspect.morale -= 38f
                if (lethalRisk) bestSuspect.damage.applyDamage(55f, true)
                bestSuspect.trySurrender(flanked = true, carvajalBonus = hasCarvajal)
                if (bestSuspect.state == SuspectState.SURRENDERED) addSubtitle("spk_unknown_m", bestSuspect.spawn.displayName, "line_suspect_surrender")
            } else {
                val wasSurrendered = bestSuspect.state == SuspectState.SURRENDERED
                val prot = if (bestSuspect.spawn.armored && bestZone == HitZone.TORSO) 45f else 0f
                val dmg = Ballistics.computeDamage(w.damage, dist, w.effectiveRange, penFactor, bestZone, prot)
                val wentDown = bestSuspect.damage.applyDamage(dmg, true)
                bestSuspect.addAwareness(60f, playerX, playerZ)
                if (wasSurrendered) {
                    logRoeViolation("Shot surrendered suspect", Constants.PENALTY_SURRENDERED_SHOT)
                } else if (roeMode == RoeMode.NON_LETHAL) {
                    logRoeViolation("Lethal fire under Non-Lethal ROE", Constants.PENALTY_ROE_VIOLATION)
                } else if (roeMode == RoeMode.DYNAMIC && bestSuspect.state == SuspectState.CALM) {
                    logRoeViolation("Unauthorized shot before threat escalation", Constants.PENALTY_ROE_VIOLATION)
                }
                if (wentDown) bestSuspect.state = SuspectState.DOWN
                spawnDecal(ox + dx * dist, oy + dy * dist, oz + dz * dist, 0f, 1f, 0f, 2)
            }
            spawnTracer(ox, oy - 0.08f, oz, ox + dx * dist, oy + dy * dist, oz + dz * dist)
            return
        }

        // Check civilians
        for (c in civilians) {
            if (c.damage.downed) continue
            val hit = Ballistics.rayIntersectCylinder(ox, oy, oz, dx, dy, dz, c.x, c.y, c.z, 0.34f, 1.7f, endDist)
            if (hit != null && !w.isNonLethal) {
                val dmg = Ballistics.computeDamage(w.damage, hit.first, w.effectiveRange, 1f, hit.second, 0f)
                val died = c.damage.applyDamage(dmg, true)
                civilianCasualties++
                if (died) {
                    logRoeViolation("Civilian killed", Constants.PENALTY_CIVILIAN_KILLED)
                    if (civilianCasualties >= 2 || c.isHostage) finishMission(false)
                } else {
                    logRoeViolation("Civilian injured", if (c.isHostage) Constants.PENALTY_HOSTAGE_INJURED else Constants.PENALTY_CIVILIAN_INJURED)
                }
                spawnDecal(ox + dx * hit.first, oy + dy * hit.first, oz + dz * hit.first, 0f, 1f, 0f, 2)
                spawnTracer(ox, oy - 0.08f, oz, ox + dx * hit.first, oy + dy * hit.first, oz + dz * hit.first)
                return
            }
        }

        if (wallHit != null) {
            spawnDecal(wallHit.hitX, wallHit.hitY, wallHit.hitZ, 0f, 1f, 0f, 0)
        }
        spawnTracer(ox, oy - 0.08f, oz, ox + dx * endDist, oy + dy * endDist, oz + dz * endDist)
    }

    fun throwGrenade() {
        if (grenadeCount <= 0) return
        grenadeCount--
        val def = CatalogDB.findGrenade(loadout.grenadeId) ?: CatalogDB.grenades.first()
        val g = grenades.firstOrNull { !it.active } ?: grenades[0]
        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        g.active = true
        g.type = def.type
        g.x = playerX
        g.y = playerY + 1.4f
        g.z = playerZ
        g.vx = -sin(yawRad).toFloat() * 9.5f
        g.vy = 3.2f
        g.vz = -cos(yawRad).toFloat() * 9.5f
        g.floor = playerFloor
        g.fuseTimer = 1.4f
        g.effectTimer = def.durationSec
        g.detonated = false
        g.radiusM = def.radiusM
        AudioSynth.playSfx(SoundEffectId.GRENADE_PIN)
    }

    private fun stepGrenades(dt: Float) {
        for (g in grenades) {
            if (!g.active) continue
            if (!g.detonated) {
                g.x += g.vx * dt
                g.z += g.vz * dt
                g.y += g.vy * dt
                g.vy -= 12f * dt
                val floorY = g.floor * WorldBuilder.FLOOR_HEIGHT + 0.1f
                if (g.y < floorY) {
                    g.y = floorY
                    g.vy = -g.vy * 0.35f
                    g.vx *= 0.6f
                    g.vz *= 0.6f
                }
                g.fuseTimer -= dt
                if (g.fuseTimer <= 0f) detonateGrenade(g)
            } else {
                g.effectTimer -= dt
                if (g.type == "GAS") {
                    for (s in suspects) {
                        if (s.floor == g.floor && dist2D(s.x, s.z, g.x, g.z) <= g.radiusM) {
                            s.damage.gasTimer = 2.0f
                            s.morale -= 18f * dt
                            s.updateStateFromMeters()
                        }
                    }
                    if (!GearDB.hasGasRespirator(appearance) && dist2D(playerX, playerZ, g.x, g.z) <= g.radiusM) {
                        playerDamage.gasTimer = 1.5f
                    }
                }
                if (g.effectTimer <= 0f) g.active = false
            }
        }
    }

    private fun detonateGrenade(g: ActiveGrenade) {
        g.detonated = true
        when (g.type) {
            "FLASH" -> {
                AudioSynth.playSfx(SoundEffectId.FLASHBANG)
                addSubtitle("spk_caldwell", "", "line_flash_out")
                for (s in suspects) {
                    if (s.floor == g.floor && dist2D(s.x, s.z, g.x, g.z) <= g.radiusM &&
                        PerceptionSystem.hasLineOfSight(g.x, g.y + 0.3f, g.z, s.x, s.y + 1.4f, s.z, built.wallBoxes)
                    ) {
                        s.damage.flashTimer = 5.0f
                        s.morale -= 45f
                        s.updateStateFromMeters()
                    }
                }
                if (playerFloor == g.floor && dist2D(playerX, playerZ, g.x, g.z) <= g.radiusM &&
                    PerceptionSystem.hasLineOfSight(g.x, g.y + 0.3f, g.z, playerX, playerY + 1.4f, playerZ, built.wallBoxes)
                ) {
                    flashBlindTimer = 3.5f
                }
            }
            "STUN" -> {
                AudioSynth.playSfx(SoundEffectId.DOOR_BREACH)
                for (s in suspects) {
                    if (s.floor == g.floor && dist2D(s.x, s.z, g.x, g.z) <= g.radiusM) {
                        s.damage.stunTimer = 4.0f
                        s.morale -= 35f
                        s.updateStateFromMeters()
                    }
                }
            }
            "GAS" -> {
                AudioSynth.playSfx(SoundEffectId.GAS_HISS)
                addSubtitle("spk_caldwell", "", "line_gas_out")
            }
            "SMOKE" -> {
                AudioSynth.playSfx(SoundEffectId.GAS_HISS)
            }
        }
        spawnDecal(g.x, g.floor * WorldBuilder.FLOOR_HEIGHT + 0.02f, g.z, 0f, 1f, 0f, 1)
    }

    private fun stepSuspects(dt: Float) {
        val activeSmoke = grenades.any { it.active && it.detonated && it.type == "SMOKE" }
        val room = built.portalCuller.findRoomAt(playerFloor, playerX, playerZ)
        var raycastsUsed = 0

        for (i in suspects.indices) {
            val s = suspects[(i + losRoundRobinIdx) % suspects.size]
            if (s.damage.step(dt)) {
                s.state = SuspectState.DOWN
                continue
            }
            if (!s.isActiveThreat()) continue

            s.updateStateFromMeters()
            if (s.state == SuspectState.PANICKED) {
                s.trySurrender(flanked = false, carvajalBonus = hasCarvajal)
                continue
            }

            if (s.lastKnownTimer > 0f) s.lastKnownTimer = (s.lastKnownTimer - dt).coerceAtLeast(0f)

            // Perception capped at 8 LOS checks per physics tick
            if (raycastsUsed < Constants.AI_RAYCAST_BUDGET_PER_TICK && s.floor == playerFloor) {
                val (inCone, dist) = PerceptionSystem.canSeeTarget(
                    s.x, s.y + 1.55f, s.z, s.yawDeg,
                    playerX, playerY + playerStance.eyeHeight, playerZ,
                    room?.isOutdoor == true, room?.lightEnergy ?: 0.7f,
                    playerStance, activeSmoke
                )
                var sawPlayer = false
                if (inCone) {
                    raycastsUsed++
                    sawPlayer = PerceptionSystem.hasLineOfSight(s.x, s.y + 1.55f, s.z, playerX, playerY + 1.4f, playerZ, built.wallBoxes)
                }
                if (sawPlayer) {
                    val gain = (52f * (1f - dist / 35f).coerceAtLeast(0.25f)) * dt
                    s.addAwareness(gain, playerX, playerZ)
                } else {
                    s.addAwareness(-4.0f * dt, playerX, playerZ)
                }

                // Flashlight & laser awareness cues
                if (lightOn && dist < 20f && s.awareness < 30f) {
                    s.addAwareness(32f * dt, playerX, playerZ)
                }
                if (laserOn && dist < 24f && inCone) {
                    s.addAwareness(10f * dt, playerX, playerZ)
                }
            }

            // Engagement / patrol behavior
            if (s.state == SuspectState.ENGAGED) {
                s.facePoint(playerX, playerZ)
                s.fireCooldown -= dt
                if (s.fireCooldown <= 0f && s.floor == playerFloor &&
                    PerceptionSystem.hasLineOfSight(s.x, s.y + 1.5f, s.z, playerX, playerY + 1.4f, playerZ, built.wallBoxes)
                ) {
                    s.fireCooldown = rng.nextRange(0.55f, 1.25f)
                    val w = CatalogDB.findWeapon(s.spawn.weaponId) ?: CatalogDB.sidearms.first()
                    val dist = dist2D(s.x, s.z, playerX, playerZ)
                    AudioSynth.playSfx(SoundEffectId.SHOT_SIDEARM, dist)
                    val hitChance = (0.55f - dist * 0.015f).coerceIn(0.12f, 0.65f)
                    if (rng.nextFloat() < hitChance) {
                        val prot = GearDB.protectionForZone(appearance, HitZone.TORSO)
                        val dmg = Ballistics.computeDamage(w.damage * 0.55f, dist, w.effectiveRange, 1f, HitZone.TORSO, prot)
                        playerDamage.applyDamage(dmg, true)
                        damageFlashTimer = 0.5f
                        lastDamageAngleDeg = s.yawDeg
                    }
                }
            } else if (s.state == SuspectState.CALM) {
                s.x += s.patrolDir * 0.45f * dt
                if (kotlin.math.abs(s.x - s.spawn.x) > 1.6f) s.patrolDir = -s.patrolDir
            }
        }
        if (suspects.isNotEmpty()) {
            losRoundRobinIdx = (losRoundRobinIdx + 1) % suspects.size
        }
    }

    private fun stepSquad(dt: Float) {
        // Inside HQ, all 8 operators stay stationed cleanly at their assigned 3-floor posts (zero following)
        if (isHq) {
            for (member in squad) {
                member.idlePhase += dt * 1.4f
                member.yawDeg = member.homeYawDeg
            }
            return
        }

        val activeCmd = commandQueue.firstOrNull { it.status == CommandStatus.IN_PROGRESS || it.status == CommandStatus.PENDING }
        if (activeCmd != null && activeCmd.status == CommandStatus.PENDING) {
            activeCmd.status = CommandStatus.IN_PROGRESS
            activeCmd.timerSec = 0f
        }

        for ((idx, member) in squad.withIndex()) {
            member.idlePhase += dt * 1.4f
            if (member.damage.step(dt)) {
                operatorDownedCount++
                logRoeViolation("${member.profile.callsign} downed", Constants.PENALTY_OPERATOR_DOWNED)
                continue
            }
            if (member.damage.downed) continue

            // Revive player if downed
            if (playerDamage.downed) {
                member.moveToward(playerX, playerZ, playerFloor, 3.6f, dt)
                if (dist2D(member.x, member.z, playerX, playerZ) < 1.8f) {
                    val needed = if (member.profile.id == "whitfield") Constants.TREAT_MEDIC_SEC else Constants.TREAT_STANDARD_SEC
                    member.reviveProgress += dt
                    if (member.reviveProgress >= needed) {
                        member.reviveProgress = 0f
                        playerDamage.revive()
                        addSubtitle(member.profile.callsign, member.profile.callsign, "line_treating_casualty")
                    }
                }
                continue
            }

            // Engage visible hostile suspects automatically
            val targetSuspect = suspects.firstOrNull {
                it.isActiveThreat() && it.floor == member.floor &&
                    (it.state == SuspectState.ENGAGED || it.state == SuspectState.ALERT) &&
                    dist2D(member.x, member.z, it.x, it.z) < 22f &&
                    PerceptionSystem.hasLineOfSight(member.x, member.y + 1.5f, member.z, it.x, it.y + 1.4f, it.z, built.wallBoxes)
            }
            if (targetSuspect != null) {
                member.fireCooldown -= dt
                if (member.fireCooldown <= 0f) {
                    member.fireCooldown = 0.65f
                    val lvlMult = RosterDB.levelScale(member.level)
                    if (roeMode == RoeMode.NON_LETHAL) {
                        targetSuspect.damage.stunTimer = 4.0f
                        targetSuspect.trySurrender(flanked = true, carvajalBonus = hasCarvajal)
                    } else {
                        val dmg = 28f * member.profile.baseAccuracy * lvlMult
                        val down = targetSuspect.damage.applyDamage(dmg, true)
                        if (down) targetSuspect.state = SuspectState.DOWN
                        AudioSynth.playSfx(SoundEffectId.SHOT_SMG, dist2D(playerX, playerZ, member.x, member.z))
                        spawnTracer(member.x, member.y + 1.45f, member.z, targetSuspect.x, targetSuspect.y + 1.35f, targetSuspect.z)
                    }
                }
            }

            // Follow active command or world-space movement-anchored formation (decoupled from camera yaw)
            if (activeCmd != null) {
                executeMemberCommand(member, idx, activeCmd, dt)
            } else {
                val angle = Math.toRadians((squadAnchorYawDeg + 140f + idx * 40f).toDouble())
                val fx = playerX + sin(angle).toFloat() * 1.9f
                val fz = playerZ + cos(angle).toFloat() * 1.9f
                if (pathQueriesThisTick < Constants.AI_PATH_BUDGET_PER_TICK && dist2D(member.x, member.z, fx, fz) > 2.2f) {
                    pathQueriesThisTick++
                    member.path = built.navGrid.findPath(member.floor, member.x, member.z, playerFloor, fx, fz)
                    member.pathIdx = 0
                }
                followMemberPath(member, fx, fz, playerFloor, 3.6f, dt)
            }
        }

        if (activeCmd != null) {
            activeCmd.timerSec += dt
            if (activeCmd.timerSec > 4.2f && activeCmd.type != SquadCommandType.HOLD_POSITION) {
                activeCmd.status = CommandStatus.DONE
            }
        }
    }

    private fun executeMemberCommand(member: SquadMemberRuntime, idx: Int, cmd: QueuedCommand, dt: Float) {
        when (cmd.type) {
            SquadCommandType.HOLD_POSITION -> Unit
            SquadCommandType.BREACH_AND_CLEAR, SquadCommandType.FLASHBANG_AND_ENTER, SquadCommandType.GAS_AND_ENTER -> {
                val door = built.doors.firstOrNull { it.def.id == cmd.doorId } ?: nearbyDoor
                if (door != null) {
                    member.moveToward(door.def.x + (idx - 1) * 0.7f, door.def.z + 1.0f, door.def.floor, 4.0f, dt)
                    if (idx == 0 && cmd.timerSec > 1.2f && !door.isOpen) {
                        door.breach(if (member.profile.id == "reyes") 1.4f else 1.0f, built.navGrid)
                        AudioSynth.playSfx(SoundEffectId.DOOR_BREACH)
                        if (cmd.type == SquadCommandType.FLASHBANG_AND_ENTER) {
                            addSubtitle(member.profile.callsign, member.profile.callsign, "line_flash_out")
                        }
                        cmd.status = CommandStatus.DONE
                    }
                }
            }
            SquadCommandType.ZIP_CUFF_SUSPECT -> {
                val surrendered = suspects.firstOrNull { it.state == SuspectState.SURRENDERED && !it.cuffed }
                if (surrendered != null) {
                    member.moveToward(surrendered.x, surrendered.z, surrendered.floor, 4.0f, dt)
                    if (dist2D(member.x, member.z, surrendered.x, surrendered.z) < 1.5f) {
                        surrendered.cuffed = true
                        AudioSynth.playSfx(SoundEffectId.ZIP_CUFF)
                        addSubtitle(member.profile.callsign, member.profile.callsign, "line_suspect_cuffed")
                        cmd.status = CommandStatus.DONE
                    }
                } else {
                    cmd.status = CommandStatus.DONE
                }
            }
            SquadCommandType.EVACUATE_CIVILIANS -> {
                val civ = civilians.firstOrNull { !it.evacuated && !it.restrained && !it.damage.downed }
                if (civ != null) {
                    member.moveToward(civ.x, civ.z, civ.floor, 3.8f, dt)
                    if (dist2D(member.x, member.z, civ.x, civ.z) < 1.8f) {
                        civ.evacuated = true
                        addSubtitle("spk_civilian", "", "line_civilian_evac")
                        cmd.status = CommandStatus.DONE
                    }
                } else {
                    cmd.status = CommandStatus.DONE
                }
            }
            SquadCommandType.TREAT_CASUALTY -> {
                val bleed = civilians.firstOrNull { it.isBleeding && !it.damage.downed }
                if (bleed != null) {
                    member.moveToward(bleed.x, bleed.z, bleed.floor, 4.2f, dt)
                    if (dist2D(member.x, member.z, bleed.x, bleed.z) < 1.6f) {
                        bleed.damage.stopBleed()
                        bleed.isBleeding = false
                        addSubtitle(member.profile.callsign, member.profile.callsign, "line_treating_casualty")
                        cmd.status = CommandStatus.DONE
                    }
                } else {
                    cmd.status = CommandStatus.DONE
                }
            }
            else -> {
                followMemberPath(member, cmd.targetX + (idx - 1) * 0.9f, cmd.targetZ, cmd.targetFloor, 3.8f, dt)
            }
        }
    }

    private fun followMemberPath(member: SquadMemberRuntime, tx: Float, tz: Float, tf: Int, speed: Float, dt: Float) {
        if (member.path.isNotEmpty() && member.pathIdx < member.path.size) {
            val wp = member.path[member.pathIdx]
            member.moveToward(wp.second, wp.third, wp.first, speed, dt)
            if (dist2D(member.x, member.z, wp.second, wp.third) < 0.45f) member.pathIdx++
        } else {
            member.moveToward(tx, tz, tf, speed, dt)
        }
    }

    private fun stepCivilians(dt: Float) {
        for (c in civilians) {
            if (c.damage.step(dt)) {
                civilianCasualties++
                logRoeViolation("Civilian bled out", Constants.PENALTY_CIVILIAN_KILLED)
                continue
            }
            if (c.isHostage && !c.restrained && !c.rescued) {
                // Follow player behind cover
                val dist = dist2D(c.x, c.z, playerX, playerZ)
                if (dist > 2.2f) {
                    val dx = playerX - c.x
                    val dz = playerZ - c.z
                    c.x += (dx / dist) * 2.8f * dt
                    c.z += (dz / dist) * 2.8f * dt
                    c.floor = playerFloor
                    c.y = c.floor * WorldBuilder.FLOOR_HEIGHT
                }
                if (c.roomId == mission.playerSpawnRoom || dist2D(c.x, c.z, mission.playerSpawnX, mission.playerSpawnZ) < 5f) {
                    c.rescued = true
                }
            }
            if (c.isWitness && !ruleState.witnessAtGate) {
                if (ruleState.witnessTrust >= 60f && dist2D(c.x, c.z, playerX, playerZ) < 12f) {
                    val dist = dist2D(c.x, c.z, playerX, playerZ)
                    if (dist > 2.1f) {
                        c.x += ((playerX - c.x) / dist) * 2.6f * dt
                        c.z += ((playerZ - c.z) / dist) * 2.6f * dt
                        c.floor = playerFloor
                        c.y = c.floor * WorldBuilder.FLOOR_HEIGHT
                    }
                    if (dist2D(c.x, c.z, mission.playerSpawnX, mission.playerSpawnZ) < 5f) {
                        ruleState.witnessAtGate = true
                    }
                }
            }
        }
    }

    private fun stepRuleModules(dt: Float) {
        when (mission.ruleModule) {
            RuleModuleType.BACKUP_TIMER -> {
                val lookout = suspects.firstOrNull { it.spawn.isLookout }
                if (lookout != null && lookout.isActiveThreat() && !ruleState.backupCalled) {
                    ruleState.backupTimerSec = (ruleState.backupTimerSec - dt).coerceAtLeast(0f)
                    if (ruleState.backupTimerSec <= 0f) {
                        ruleState.backupCalled = true
                        extraScoreDelta -= 200
                    }
                }
            }
            RuleModuleType.WARRANT_BOUNDARY -> {
                val room = built.portalCuller.findRoomAt(playerFloor, playerX, playerZ)
                if (room != null && !room.warrantAuthorized && room.id !in ruleState.violatedRooms) {
                    ruleState.violatedRooms.add(room.id)
                    logRoeViolation("Warrant boundary violated (${room.label})", Constants.PENALTY_WARRANT_VIOLATION)
                    addSubtitle("spk_caldwell", "", "line_warrant_warn", 5.0f)
                    AudioSynth.playVoiceLine("line_warrant_warn", VoiceProfile.CALDWELL_RADIO)
                }
            }
            RuleModuleType.BOMB_TIMER -> {
                if (!ruleState.bombDisarmed) {
                    ruleState.bombTimerSec = (ruleState.bombTimerSec - dt).coerceAtLeast(0f)
                    if (ruleState.bombTimerSec <= 0f) finishMission(false)
                }
            }
            RuleModuleType.ESCAPE_HELI -> {
                val hvt = suspects.firstOrNull { it.spawn.isHvt }
                if (hvt != null && hvt.isActiveThreat() && !ruleState.hvtEscaped) {
                    ruleState.heliEscapeTimerSec = (ruleState.heliEscapeTimerSec - dt).coerceAtLeast(0f)
                    if (ruleState.heliEscapeTimerSec <= 0f) {
                        ruleState.hvtEscaped = true
                        finishMission(false)
                    }
                }
            }
            else -> Unit
        }
    }

    private fun stepDoorsAndStairs(dt: Float) {
        for (d in built.doors) d.step(dt, built.navGrid)
    }

    private fun stepTracers(dt: Float) {
        for (t in tracers) {
            if (t.active) {
                t.ttl -= dt
                if (t.ttl <= 0f) t.active = false
            }
        }
    }

    private fun stepShellCasings(dt: Float) {
        for (c in shellCasings) {
            if (!c.active) continue
            c.ttl -= dt
            if (c.ttl <= 0f) {
                c.active = false
                continue
            }
            val floorY = c.floor * WorldBuilder.FLOOR_HEIGHT + 0.015f
            if (c.y > floorY || c.vy > 0f) {
                c.x += c.vx * dt
                c.z += c.vz * dt
                c.y += c.vy * dt
                c.vy -= 10.5f * dt
                c.yawDeg = (c.yawDeg + 380f * dt) % 360f
                if (c.y <= floorY) {
                    c.y = floorY
                    c.vy = -c.vy * 0.25f
                    c.vx *= 0.45f
                    c.vz *= 0.45f
                    if (abs(c.vy) < 0.3f) { c.vy = 0f; c.vx = 0f; c.vz = 0f }
                }
            }
        }
    }

    private fun stepSubtitles(dt: Float) {
        val it = subtitles.iterator()
        while (it.hasNext()) {
            val s = it.next()
            val rem = s.ttlSec - dt
            if (rem <= 0f) it.remove()
        }
    }

    private fun stepRangeTargets(dt: Float) {
        for (rt in built.rangeTargets) {
            if (rt.hitDownTimer > 0f) rt.hitDownTimer = (rt.hitDownTimer - dt).coerceAtLeast(0f)
        }
    }

    fun issueCommand(type: SquadCommandType, doorId: String = "") {
        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val tx = playerX - sin(yawRad).toFloat() * 4.0f
        val tz = playerZ - cos(yawRad).toFloat() * 4.0f
        commandQueue.add(0, QueuedCommand(nextCmdId++, type, CommandStatus.PENDING, tx, tz, playerFloor, doorId))
        if (commandQueue.size > 4) commandQueue.removeAt(commandQueue.lastIndex)

        when (type) {
            SquadCommandType.CALL_OUT -> shoutCompliance()
            SquadCommandType.REGROUP, SquadCommandType.FOLLOW_ME -> addSubtitle(squad.firstOrNull()?.profile?.callsign ?: "Reyes", squad.firstOrNull()?.profile?.callsign ?: "Reyes", "line_copy_moving")
            SquadCommandType.BREACH_AND_CLEAR -> addSubtitle(squad.firstOrNull()?.profile?.callsign ?: "Reyes", squad.firstOrNull()?.profile?.callsign ?: "Reyes", "line_stack_door")
            else -> Unit
        }
    }

    fun shoutCompliance() {
        emitNoise("SHOUT", playerX, playerZ, playerFloor, 1f)
        if (mission.ruleModule == RuleModuleType.WITNESS_TRUST) {
            ruleState.witnessTrust = (ruleState.witnessTrust + 18f).coerceAtMost(100f)
        }
        for (s in suspects) {
            if (s.floor == playerFloor && dist2D(playerX, playerZ, s.x, s.z) < 12f) {
                val flanked = squad.any { !it.damage.downed && dist2D(it.x, it.z, s.x, s.z) < 10f }
                if (s.trySurrender(flanked, hasCarvajal)) {
                    addSubtitle("spk_unknown_m", s.spawn.displayName, "line_suspect_surrender")
                }
            }
        }
    }

    fun interactNearest(): String? {
        if (isHq) {
            nearbyHqStation?.let { st ->
                if (st.actionType == "RANGE_RESET") {
                    built.rangeTargets.forEach { it.hitDownTimer = 0f }
                    AudioSynth.playSfx(SoundEffectId.UI_CLICK)
                    return null
                }
                return st.actionType
            }
        }

        // Evidence
        val ev = remainingEvidence.firstOrNull { it.floor == playerFloor && dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M }
        if (ev != null) {
            remainingEvidence.remove(ev)
            collectedEvidence.add(ev.id)
            AudioSynth.playSfx(SoundEffectId.ZIP_CUFF)
            return null
        }

        // Surrendered suspect cuff
        val sur = suspects.firstOrNull { it.floor == playerFloor && it.state == SuspectState.SURRENDERED && !it.cuffed && dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M }
        if (sur != null) {
            sur.cuffed = true
            AudioSynth.playSfx(SoundEffectId.ZIP_CUFF)
            addSubtitle("spk_caldwell", "", "line_suspect_cuffed")
            return null
        }

        // Civilians: hostage free, bleeding treat, keyholder key, witness calm
        val civ = civilians.firstOrNull { it.floor == playerFloor && dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M }
        if (civ != null) {
            if (civ.isHostage && civ.restrained) {
                civ.restrained = false
                civ.rescued = true
                AudioSynth.playSfx(SoundEffectId.ZIP_CUFF)
                addSubtitle("spk_hostage", civ.spawn.displayName, "line_hostage_free")
                return null
            }
            if (civ.isBleeding) {
                civ.isBleeding = false
                civ.damage.stopBleed()
                AudioSynth.playSfx(SoundEffectId.ZIP_CUFF)
                return null
            }
            if (civ.isKeyholder && civ.hasMasterKey) {
                civ.hasMasterKey = false
                ruleState.hasMasterKey = true
                AudioSynth.playSfx(SoundEffectId.UI_CLICK)
                return null
            }
            if (civ.isWitness) {
                ruleState.witnessTrust = (ruleState.witnessTrust + 28f).coerceAtMost(100f)
                return null
            }
        }

        // M6 Bomb pallet
        if (mission.ruleModule == RuleModuleType.BOMB_TIMER && !ruleState.bombDisarmed &&
            playerFloor == 0 && dist2D(playerX, playerZ, 6f, -6f) < 3.0f
        ) {
            ruleState.bombModalOpen = true
            return "BOMB_MODAL"
        }

        // Door
        nearbyDoor?.let { d ->
            if (mission.ruleModule == RuleModuleType.NEGOTIATION && d.barricaded && !ruleState.negotiationCompleted) {
                ruleState.negotiationActive = true
                return "NEGOTIATION_MODAL"
            }
            val errKey = d.toggleNormal(ruleState.hasMasterKey, hasWiper, built.navGrid)
            if (errKey.isNotEmpty()) {
                addSubtitle("spk_caldwell", "", errKey)
            } else {
                AudioSynth.playSfx(SoundEffectId.DOOR_OPEN)
            }
            return null
        }
        return null
    }

    fun executeDoorAction(action: String) {
        val d = nearbyDoor ?: return
        when (action) {
            "BREACH" -> {
                d.breach(navGrid = built.navGrid)
                AudioSynth.playSfx(SoundEffectId.DOOR_BREACH)
                emitNoise("BREACH", d.def.x, d.def.z, d.def.floor, 1f)
            }
            "OPEN_SLOWLY" -> {
                d.openSlowly(built.navGrid)
                AudioSynth.playSfx(SoundEffectId.DOOR_OPEN)
            }
            "FLASH" -> issueCommand(SquadCommandType.FLASHBANG_AND_ENTER, d.def.id)
            "GAS" -> issueCommand(SquadCommandType.GAS_AND_ENTER, d.def.id)
            "CLEAR" -> issueCommand(SquadCommandType.CLEAR_ROOM, d.def.id)
            "WEDGE" -> {
                d.wedge(built.navGrid)
                AudioSynth.playSfx(SoundEffectId.UI_CLICK)
            }
            "POLECAM" -> {
                poleCamDoor = if (poleCamDoor == d) null else d
            }
        }
    }

    private fun updateContextualPrompt() {
        nearbyDoor = built.doors.firstOrNull {
            it.def.floor == playerFloor && dist2D(playerX, playerZ, it.def.x, it.def.z) < Constants.INTERACT_RANGE_M
        }
        nearbyHqStation = if (isHq) {
            built.hqStations.firstOrNull {
                it.floor == playerFloor && dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M + 0.6f
            }
        } else null

        currentPromptKey = when {
            nearbyHqStation != null -> nearbyHqStation!!.promptKey
            remainingEvidence.any { it.floor == playerFloor && dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M } -> "prompt_interact_evidence"
            suspects.any { it.floor == playerFloor && it.state == SuspectState.SURRENDERED && !it.cuffed && dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M } -> "prompt_interact_cuff"
            civilians.any { it.floor == playerFloor && it.isHostage && it.restrained && dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M } -> "prompt_interact_hostage"
            civilians.any { it.floor == playerFloor && it.isBleeding && dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M } -> "prompt_interact_treat"
            civilians.any { it.floor == playerFloor && it.isKeyholder && it.hasMasterKey && dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M } -> "prompt_interact_key"
            civilians.any { it.floor == playerFloor && it.isWitness && dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M } -> "prompt_interact_witness"
            mission.ruleModule == RuleModuleType.BOMB_TIMER && !ruleState.bombDisarmed && playerFloor == 0 && dist2D(playerX, playerZ, 6f, -6f) < 3.0f -> "prompt_interact_bomb"
            nearbyDoor != null -> "prompt_interact_door"
            else -> ""
        }
    }

    private fun checkMissionCompletion() {
        val allSuspectsHandled = suspects.all { !it.isActiveThreat() }
        val allEvidence = remainingEvidence.isEmpty()
        val allHostages = civilians.filter { it.isHostage }.all { !it.restrained }
        val bombDone = mission.ruleModule != RuleModuleType.BOMB_TIMER || ruleState.bombDisarmed
        val witnessDone = mission.ruleModule != RuleModuleType.WITNESS_TRUST || ruleState.witnessAtGate
        if (allSuspectsHandled && allEvidence && allHostages && bombDone && witnessDone) {
            finishMission(true)
        }
    }

    fun finishMission(success: Boolean) {
        if (missionEnded) return
        missionEnded = true

        val arrested = suspects.count { it.cuffed || it.state == SuspectState.SURRENDERED }
        val neutralized = suspects.count { it.state == SuspectState.DOWN }
        val hostagesSaved = civilians.count { it.isHostage && !it.restrained && !it.damage.downed }
        val evCount = collectedEvidence.size
        val timeBonus = if (success) ((mission.parTimeSec - elapsedSec).coerceAtLeast(0f) * 1.5f).toInt().coerceAtMost(Constants.SCORE_TIME_MAX) else 0
        val nlBonus = if (roeMode == RoeMode.NON_LETHAL && arrested == suspects.size) Constants.SCORE_NON_LETHAL_BONUS else 0

        var score = arrested * Constants.SCORE_SUSPECT_ARRESTED +
            neutralized * Constants.SCORE_SUSPECT_NEUTRALIZED +
            evCount * Constants.SCORE_EVIDENCE +
            hostagesSaved * Constants.SCORE_HOSTAGE_RESCUED +
            timeBonus + nlBonus + extraScoreDelta

        if (GearDB.hasBodyCam(appearance) && score > 0) {
            score = (score * Constants.BODYCAM_MULT).toInt()
        }

        val maxPossible = (suspects.size * Constants.SCORE_SUSPECT_ARRESTED +
            mission.evidence.size * Constants.SCORE_EVIDENCE +
            civilians.count { it.isHostage } * Constants.SCORE_HOSTAGE_RESCUED +
            Constants.SCORE_TIME_MAX).coerceAtLeast(400)

        val rank = ScoringModel.computeRank(score, maxPossible, success)
        val passing = ScoringModel.isRankPassing(rank)
        val credits = if (passing) mission.baseRewardCredits + (score / 10).coerceAtLeast(0) else 150
        val xp = if (passing) 120 + score / 15 else 35
        val lineKey = if (passing) mission.debriefGoodKey else mission.debriefBadKey

        debriefSummary = DebriefSummary(
            missionId = mission.id,
            missionSuccess = passing,
            rank = rank,
            totalScore = score,
            maxPossibleScore = maxPossible,
            elapsedSec = elapsedSec.toInt(),
            creditsEarned = credits,
            xpEarned = xp,
            roeMode = roeMode,
            bodyCamActive = GearDB.hasBodyCam(appearance),
            suspectsArrested = arrested,
            suspectsNeutralized = neutralized,
            hostagesRescued = hostagesSaved,
            evidenceCollected = evCount,
            civilianCasualties = civilianCasualties,
            operatorDownedCount = operatorDownedCount,
            events = roeLog.toList(),
            debriefLineKey = lineKey
        )
    }

    private fun logRoeViolation(desc: String, penalty: Int) {
        extraScoreDelta += penalty
        roeLog.add(RoeEventLog(elapsedSec.toInt(), desc, penalty, true))
        addSubtitle("spk_caldwell", "", "line_roe_warn", 4.0f)
        AudioSynth.playVoiceLine("line_roe_warn", VoiceProfile.CALDWELL_RADIO)
    }

    fun addSubtitle(speakerKey: String, speakerLiteral: String, lineKey: String, ttl: Float = 4.0f) {
        subtitles.add(SubtitleEntry(speakerKey, speakerLiteral, lineKey, ttl))
        if (subtitles.size > 3) subtitles.removeAt(0)
        val prof = if (speakerKey == "spk_caldwell") VoiceProfile.CALDWELL_RADIO else VoiceProfile.MID_MALE
        AudioSynth.playVoiceLine(lineKey, prof)
    }

    private fun emitNoise(kind: String, nx: Float, nz: Float, nFloor: Int, scale: Float) {
        for (s in suspects) {
            if (s.floor != nFloor) continue
            val d = dist2D(nx, nz, s.x, s.z)
            val gain = PerceptionSystem.hearingGainForEvent(kind, d) * scale
            if (gain > 0f) s.addAwareness(gain, nx, nz)
        }
    }

    private fun playFootstepForFloor() {
        val room = built.portalCuller.findRoomAt(playerFloor, playerX, playerZ)
        val sfx = when (room?.floorSurface?.footstepSound) {
            "CARPET" -> SoundEffectId.FOOTSTEP_CARPET
            "WOOD" -> SoundEffectId.FOOTSTEP_WOOD
            "METAL" -> SoundEffectId.FOOTSTEP_METAL
            "WET" -> SoundEffectId.FOOTSTEP_WET
            "CONCRETE" -> SoundEffectId.FOOTSTEP_CONCRETE
            else -> SoundEffectId.FOOTSTEP_TILE
        }
        AudioSynth.playSfx(sfx)
    }

    private fun spawnShellCasing() {
        val c = shellCasings[casingCursor % shellCasings.size]
        casingCursor++
        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val rightX = cos(yawRad).toFloat()
        val rightZ = -sin(yawRad).toFloat()
        c.active = true
        c.x = playerX + rightX * 0.24f
        c.y = playerY + playerStance.eyeHeight - 0.16f
        c.z = playerZ + rightZ * 0.24f
        c.vx = rightX * (1.2f + rng.nextRange(0f, 0.7f))
        c.vy = 1.1f + rng.nextRange(0f, 0.5f)
        c.vz = rightZ * (1.2f + rng.nextRange(0f, 0.7f))
        c.floor = playerFloor
        c.yawDeg = rng.nextRange(0f, 360f)
        c.ttl = 8.0f
    }

    private fun spawnTracer(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
        val t = tracers[tracerCursor % tracers.size]
        tracerCursor++
        t.active = true; t.x0 = x0; t.y0 = y0; t.z0 = z0; t.x1 = x1; t.y1 = y1; t.z1 = z1; t.ttl = 0.08f
    }

    private fun spawnDecal(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, kind: Int) {
        val d = decals[decalCursor % decals.size]
        decalCursor++
        d.active = true; d.x = x; d.y = y; d.z = z; d.nx = nx; d.ny = ny; d.nz = nz; d.kind = kind
    }

    private fun dist2D(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = bx - ax
        val dz = bz - az
        return sqrt(dx * dx + dz * dz)
    }
}
