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
import com.example.combat.DetachedGib
import com.example.combat.FxKind
import com.example.combat.FxParticle
import com.example.combat.ImpactDecal
import com.example.combat.RoeEventLog
import com.example.combat.ScoringModel
import com.example.core.AudioSynth
import com.example.core.CommandStatus
import com.example.core.Constants
import com.example.core.FireMode
import com.example.core.GoreLevel
import com.example.core.HitZone
import com.example.core.NativeBridge
import com.example.core.OperatorAppearance
import com.example.core.PlayerLoadout
import com.example.core.Rng
import com.example.core.RoeMode
import com.example.core.SoundEffectId
import com.example.core.SquadCommandType
import com.example.core.Stance
import com.example.core.SuspectState
import com.example.core.VoiceProfile
import com.example.core.WeaponTuning
import com.example.data.CatalogDB
import com.example.data.GearDB
import com.example.data.RosterDB
import com.example.data.WeaponDef
import com.example.data.missions.EvidenceSpawnDef
import com.example.data.missions.MissionData
import com.example.data.missions.PropPlacement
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
    var ttlSec: Float = 4.2f
)

data class ActiveObjective3D(
    val id: String,
    val kind: String,
    val labelKey: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val floor: Int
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

data class LeanCameraPose(
    val camX: Float,
    val camY: Float,
    val camZ: Float,
    val rollDeg: Float,
    val clampedOffsetM: Float,
    val weaponCantDeg: Float
)

data class LaserHitResult(
    val endX: Float,
    val endY: Float,
    val endZ: Float,
    val hitDist: Float,
    val hitActor: Boolean
)

enum class TutorialStage {
    MOVEMENT_STANCE,
    OPTICS_DARKNESS,
    BREACH_AND_TRAP,
    ROE_COMPLIANCE,
    COMPLETE
}

class MissionRunner(
    val built: BuiltWorld,
    val roeMode: RoeMode,
    val loadout: PlayerLoadout,
    val appearance: OperatorAppearance,
    squadIds: List<String>,
    operatorLevels: Map<String, Int>,
    val crowdDensity: Float,
    var goreLevel: GoreLevel = GoreLevel.STANDARD,
    val squadWeaponIds: Map<String, String> = emptyMap(),
    val squadAppearanceOverrides: Map<String, OperatorAppearance> = emptyMap()
) {
    val mission: MissionData = built.mission
    val isHq: Boolean = mission.id == "hq"
    val isTutorial: Boolean = mission.id == "tutorial_killhouse"
    val ruleState = RuleModuleState(mission.ruleModule)
    private val rng = Rng(Rng.hashString(mission.id) + 101L)
    val wallBoxesFlat: FloatArray = NativeBridge.packBoxesFlat(built.wallBoxes)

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
    var fatigue: Float = 0f
    var isSprintingNow: Boolean = false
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
    var activeFireMode: FireMode = loadout.weaponTunings[slotWeapons[0].id]?.preferredFireMode
        ?.takeIf { it in slotWeapons[0].fireModes }
        ?: slotWeapons[0].fireModes.first()
    var fireCooldown: Float = 0f
    var burstQueueRemaining: Int = 0
    var burstTimerSec: Float = 0f
    var reloadTimer: Float = 0f
    var muzzleFlashTimer: Float = 0f
    var grenadeCount: Int = 3
    var medkitsRemaining: Int = 2
    var medkitProgressSec: Float = 0f
    var medkitTargetId: String = ""
    var lightOn: Boolean = false
    var laserOn: Boolean = "corvane_ls5" in loadout.equipmentIds
    var nvgOn: Boolean = false
    var thermalOn: Boolean = false
    var equipmentBattery: Float = 100f
    val tocReportsLogged = HashSet<String>()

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
    val bloodParticles = Array(64) { FxParticle() }
    val fxParticles = Array(96) { FxParticle() }
    val detachedGibs = Array(16) { DetachedGib() }
    var flashLightTimer: Float = 0f
    var flashLightX: Float = 0f
    var flashLightY: Float = 0f
    var flashLightZ: Float = 0f
    var flashLightOrange: Boolean = false
    var cameraConcussionShake: Float = 0f
    var tinnitusTimer: Float = 0f
    private var tracerCursor = 0
    private var decalCursor = 0
    private var casingCursor = 0
    private var bloodCursor = 0
    private var fxCursor = 0
    private var gibCursor = 0
    private var nextCmdId = 1

    // Simulation counters
    var elapsedSec: Float = 0f
    var visibleRooms: Set<String> = emptySet()
    val roomLightsOn = HashMap<String, Boolean>()
    var currentPromptKey: String = ""
    var nearbyDoor: DoorInteractable? = null
    var nearbyLightProp: PropPlacement? = null
    var nearbyHqStation: HqStation? = null
    var missionEnded: Boolean = false
    var debriefSummary: DebriefSummary? = null

    private val weightKg = GearDB.computeTotalWeightKg(loadout, appearance)
    private val weightSpeedMult = GearDB.speedMultiplierForWeight(weightKg)
    private val weightStamMult = GearDB.staminaMultiplierForWeight(weightKg)
    private var losRoundRobinIdx = 0
    private var pathQueriesThisTick = 0
    private var stepAudioTimer = 0f
    private var breathingAudioTimer = 0f
    private var heartbeatTimer = 0f
    private var operatorDownedCount = 0
    private var civilianCasualties = 0
    var extraScoreDelta = 0
        private set
    private var lastPromptRefresh = 0f
    private var stairCooldown = 0f
    private var visualFloorY = mission.playerSpawnFloor * WorldBuilder.FLOOR_HEIGHT

    // Interactive Killhouse Tutorial live checkpoint tracking
    var tutorialStage: TutorialStage = TutorialStage.MOVEMENT_STANCE
    var tutMoved: Boolean = false
    var tutCrouched: Boolean = false
    var tutLeaned: Boolean = false
    var tutOpticsReady: Boolean = false
    var tutTrapCleared: Boolean = false
    var tutBreachIssued: Boolean = false
    var tutShouted: Boolean = false
    var tutCuffed: Boolean = false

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
                val (sx, sz) = findClearSquadSpawn(playerX, playerZ, playerFloor, idx)
                squad.add(
                    SquadMemberRuntime(
                        profile = profile,
                        level = lvl,
                        x = sx,
                        z = sz,
                        floor = playerFloor,
                        stationedInHq = false,
                        homeYawDeg = 0f
                    ).apply { idlePhase = idx * 0.7f }
                )
            }
        }
        for (r in mission.rooms) {
            roomLightsOn[r.id] = r.defaultLightOn
        }
        if (mission.ruleModule == RuleModuleType.BOMB_TIMER) {
            ruleState.bombCorrectWire = rng.nextInt(3)
        }
        visibleRooms = built.portalCuller.computeVisibleRooms(playerFloor, playerX, playerZ)
    }

    fun isRoomLightOn(roomId: String): Boolean = roomLightsOn[roomId] ?: true

    fun isPosLitByRoom(floor: Int, x: Float, z: Float): Boolean {
        val room = built.portalCuller.findRoomAt(floor, x, z) ?: return true
        return isRoomLightOn(room.id)
    }

    private fun findClearSquadSpawn(baseX: Float, baseZ: Float, floor: Int, idx: Int): Pair<Float, Float> {
        val wedge = when (idx % 3) {
            0 -> -1.35f to 1.75f
            1 -> 1.35f to 1.75f
            else -> 0f to 2.55f
        }
        val candidates = ArrayList<Pair<Float, Float>>(20)
        candidates.add((baseX + wedge.first) to (baseZ + wedge.second))
        val radii = floatArrayOf(0.55f, 1.15f, 1.75f)
        for (rad in radii) {
            for (step in 0 until 8) {
                val ang = step * 0.785398f + idx * 0.5f
                candidates.add((baseX + wedge.first + cos(ang) * rad) to (baseZ + wedge.second + sin(ang) * rad))
            }
        }
        for ((cx, cz) in candidates) {
            if (!collidesCircleWorld(cx, cz, floor, 0.34f) &&
                built.portalCuller.findRoomAt(floor, cx, cz) != null
            ) {
                return cx to cz
            }
        }
        val fallbackX = baseX + (idx - 1) * 1.15f
        val fallbackZ = baseZ + 1.35f
        if (!collidesCircleWorld(fallbackX, fallbackZ, floor, 0.30f)) {
            return fallbackX to fallbackZ
        }
        return baseX to baseZ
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
        stepParticlesAndGibs(dt)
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

        if (isTutorial) {
            stepTutorial(inputs)
        }

        if (!isHq) {
            checkMissionCompletion()
        }
    }

    private fun stepTutorial(inputs: PlayerInputs) {
        if (abs(inputs.moveForward) > 0.15f || abs(inputs.moveRight) > 0.15f) tutMoved = true
        if (playerStance == Stance.CROUCH) tutCrouched = true
        if (abs(playerLean) > 0.35f || inputs.leanDir != 0) tutLeaned = true
        if (lightOn || laserOn || nvgOn || thermalOn || isRoomLightOn("optics_bay")) tutOpticsReady = true
        val breachDoor = built.doors.firstOrNull { it.def.id == "d_kh_breach" }
        if (breachDoor == null || !breachDoor.tripwireActive) tutTrapCleared = true
        if (suspects.any { it.cuffed }) tutCuffed = true

        when (tutorialStage) {
            TutorialStage.MOVEMENT_STANCE -> {
                if (tutMoved && tutCrouched && tutLeaned) {
                    tutorialStage = TutorialStage.OPTICS_DARKNESS
                    AudioSynth.playSfx(SoundEffectId.UI_CLICK)
                    addSubtitle("spk_caldwell", "", "tut_hint_optics", 4.5f)
                }
            }
            TutorialStage.OPTICS_DARKNESS -> {
                if (tutOpticsReady && (isRoomLightOn("optics_bay") || lightOn || nvgOn || thermalOn)) {
                    tutorialStage = TutorialStage.BREACH_AND_TRAP
                    AudioSynth.playSfx(SoundEffectId.UI_CLICK)
                    addSubtitle("spk_caldwell", "", "tut_hint_breach", 4.5f)
                }
            }
            TutorialStage.BREACH_AND_TRAP -> {
                if (tutTrapCleared && (tutBreachIssued || breachDoor?.isOpen == true)) {
                    tutorialStage = TutorialStage.ROE_COMPLIANCE
                    AudioSynth.playSfx(SoundEffectId.UI_CLICK)
                    addSubtitle("spk_caldwell", "", "tut_hint_compliance", 4.5f)
                }
            }
            TutorialStage.ROE_COMPLIANCE -> {
                val suspectsHandled = suspects.all { !it.isActiveThreat() }
                val hostageHandled = civilians.filter { it.isHostage }.all { !it.restrained }
                if ((tutShouted || tutCuffed) && suspectsHandled && hostageHandled) {
                    tutorialStage = TutorialStage.COMPLETE
                    AudioSynth.playSfx(SoundEffectId.ZIP_CUFF)
                }
            }
            TutorialStage.COMPLETE -> Unit
        }
    }

    private fun stepPlayer(dt: Float, inputs: PlayerInputs) {
        if (flashBlindTimer > 0f) flashBlindTimer = (flashBlindTimer - dt).coerceAtLeast(0f)
        if (tinnitusTimer > 0f) tinnitusTimer = (tinnitusTimer - dt).coerceAtLeast(0f)
        if (flashLightTimer > 0f) flashLightTimer = (flashLightTimer - dt).coerceAtLeast(0f)
        if (cameraConcussionShake > 0f) cameraConcussionShake = (cameraConcussionShake - dt * 1.4f).coerceAtLeast(0f)
        if (damageFlashTimer > 0f) damageFlashTimer = (damageFlashTimer - dt).coerceAtLeast(0f)
        if (muzzleFlashTimer > 0f) muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (fireCooldown > 0f) fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
        if (reloadTimer > 0f) {
            reloadTimer = (reloadTimer - dt).coerceAtLeast(0f)
            if (reloadTimer == 0f) finishReload()
        }
        if (burstQueueRemaining > 0 && reloadTimer <= 0f && !playerDamage.downed) {
            burstTimerSec -= dt
            if (burstTimerSec <= 0f) {
                burstQueueRemaining--
                fireCooldown = 0f
                firePlayerWeapon(fromBurstQueue = true)
            }
        }

        if (medkitProgressSec > 0f && !playerDamage.downed) {
            val treatDur = if (hasWhitfield) 1.55f else 2.35f
            medkitProgressSec += dt
            if (medkitProgressSec >= treatDur) {
                medkitProgressSec = 0f
                medkitsRemaining = (medkitsRemaining - 1).coerceAtLeast(0)
                if (medkitTargetId == "SELF" || medkitTargetId.isEmpty()) {
                    playerDamage.treatWithMedkit(48f)
                } else {
                    val m = squad.firstOrNull { it.profile.id == medkitTargetId }
                    if (m != null) {
                        if (m.damage.downed) m.damage.revive(65f) else m.damage.treatWithMedkit(50f)
                    }
                }
                val subKey = if (medkitTargetId == "SELF" || medkitTargetId.isEmpty()) "line_medkit_self" else "line_medkit_mate"
                medkitTargetId = ""
                AudioSynth.playSfx(SoundEffectId.ZIP_CUFF)
                addSubtitle("spk_caldwell", "", subKey)
            }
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

        val targetAds = if (inputs.ads && reloadTimer <= 0f && medkitProgressSec <= 0f) 1f else 0f
        adsBlend += (targetAds - adsBlend) * (dt * 12f).coerceAtMost(1f)

        val targetLean = inputs.leanDir.toFloat()
        playerLean += (targetLean - playerLean) * (dt * 10f).coerceAtMost(1f)

        val downed = playerDamage.step(dt)
        if (playerDamage.downed) {
            medkitProgressSec = 0f
            burstQueueRemaining = 0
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

        // Movement, stamina & tactical fatigue
        val moving = abs(inputs.moveForward) > 0.1f || abs(inputs.moveRight) > 0.1f
        val canSprint = inputs.sprinting && stamina > 5f && playerStance == Stance.STAND && !inputs.ads && medkitProgressSec <= 0f
        isSprintingNow = canSprint && moving
        if (isSprintingNow) {
            inputs.leanDir = 0
            stamina = (stamina - dt * 18f / weightStamMult).coerceAtLeast(0f)
            fatigue = (fatigue + dt * 0.10f * (weightKg / 14f).coerceIn(0.8f, 1.45f)).coerceAtMost(1f)
        } else {
            val stamCap = (100f - fatigue * 28f).coerceIn(45f, 100f)
            stamina = (stamina + dt * 14f * weightStamMult).coerceAtMost(stamCap)
            val recoverRate = if (moving) 0.025f else 0.065f
            fatigue = (fatigue - dt * recoverRate).coerceAtLeast(0f)
        }
        if (fatigue > 0.58f) {
            breathingAudioTimer -= dt
            if (breathingAudioTimer <= 0f) {
                breathingAudioTimer = 2.1f
                AudioSynth.playSfx(SoundEffectId.HEAVY_BREATHING)
            }
        }

        val fatigueSpeedMult = 1f - fatigue * 0.14f
        val speed = Constants.PLAYER_BASE_SPEED *
            playerStance.speedMult *
            weightSpeedMult *
            fatigueSpeedMult *
            (if (canSprint) Constants.PLAYER_SPRINT_MULT else 1f) *
            (if (inputs.ads) 0.72f else 1f) *
            (if (medkitProgressSec > 0f) 0.45f else 1f) *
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
                    stepAudioTimer = if (isSprintingNow) 0.34f else 0.50f
                    playFootstepForFloor(isSprintingNow)
                    if (isSprintingNow && rng.nextFloat() < 0.35f) AudioSynth.playSfx(SoundEffectId.VEST_RATTLE)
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

        // Stair floor transition (single-floor transition + cooldown prevents skipping Floor 2)
        if (stairCooldown > 0f) stairCooldown = (stairCooldown - dt).coerceAtLeast(0f)
        if (stairCooldown <= 0f && mag > 0.20f) {
            for (st in mission.stairs) {
                if (abs(playerX - st.x) < st.width * 0.72f && abs(playerZ - st.z) < st.length * 0.62f) {
                    if (playerFloor == st.fromFloor && moveZ > 0.12f && playerZ >= st.z - 0.35f) {
                        playerFloor = st.toFloor
                        playerZ = (st.z + st.length * 0.42f).coerceAtLeast(playerZ)
                        stairCooldown = 1.0f
                        break
                    } else if (playerFloor == st.toFloor && moveZ < -0.12f && playerZ <= st.z + 0.35f) {
                        playerFloor = st.fromFloor
                        playerZ = (st.z - st.length * 0.42f).coerceAtMost(playerZ)
                        stairCooldown = 1.0f
                        break
                    }
                }
            }
        }
        val targetFloorY = playerFloor * WorldBuilder.FLOOR_HEIGHT
        visualFloorY += (targetFloorY - visualFloorY) * (dt * 10f).coerceAtMost(1f)
        if (abs(targetFloorY - visualFloorY) < 0.01f) visualFloorY = targetFloorY
        playerY = visualFloorY + hopOffsetY
    }

    private fun collidesPlayer(nx: Float, nz: Float): Boolean =
        collidesCircleWorld(nx, nz, playerFloor, 0.28f)

    private fun collidesCircleWorld(nx: Float, nz: Float, floor: Int, r: Float): Boolean {
        val py0 = floor * WorldBuilder.FLOOR_HEIGHT + 0.15f
        val py1 = py0 + 1.6f
        for (box in built.wallBoxes) {
            if (py1 < box.minY || py0 > box.maxY) continue
            if (nx + r > box.minX && nx - r < box.maxX && nz + r > box.minZ && nz - r < box.maxZ) {
                return true
            }
        }
        for (door in built.doors) {
            if (door.def.floor == floor && !door.isOpen) {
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
            fatigue = (fatigue + 0.06f).coerceAtMost(1f)
            AudioSynth.playSfx(SoundEffectId.VEST_RATTLE)
        }
    }

    fun toggleCrouch() {
        playerStance = if (playerStance == Stance.CROUCH) Stance.STAND else Stance.CROUCH
        AudioSynth.playSfx(SoundEffectId.VEST_RATTLE)
    }

    fun setCrouch(crouching: Boolean) {
        val next = if (crouching) Stance.CROUCH else Stance.STAND
        if (playerStance != next) {
            playerStance = next
            AudioSynth.playSfx(SoundEffectId.VEST_RATTLE)
        }
    }

    fun toggleProne() {
        playerStance = if (playerStance == Stance.PRONE) Stance.STAND else Stance.PRONE
    }

    fun swapWeapon() {
        activeSlot = (activeSlot + 1) % slotWeapons.size
        val w = activeWeapon()
        activeFireMode = loadout.weaponTunings[w.id]?.preferredFireMode?.takeIf { it in w.fireModes } ?: w.fireModes.first()
        burstQueueRemaining = 0
        reloadTimer = 0f
        AudioSynth.playSfx(SoundEffectId.UI_CLICK)
    }

    fun cycleFireMode() {
        val modes = activeWeapon().fireModes
        val idx = (modes.indexOf(activeFireMode) + 1) % modes.size
        activeFireMode = modes[idx]
        burstQueueRemaining = 0
        AudioSynth.playSfx(SoundEffectId.UI_CLICK)
    }

    fun startMedkit(): Boolean {
        if (playerDamage.downed || medkitsRemaining <= 0 || medkitProgressSec > 0f) return false
        val nearbyMate = squad.firstOrNull {
            !it.profile.id.isEmpty() && it.floor == playerFloor &&
                (it.damage.downed || it.damage.bleedPerSec > 0f || it.damage.hp < it.damage.traumaCap - 5f) &&
                dist2D(playerX, playerZ, it.x, it.z) < 2.6f
        }
        val needsSelf = playerDamage.bleedPerSec > 0f || playerDamage.hp < playerDamage.traumaCap - 2f
        if (nearbyMate == null && !needsSelf) return false
        medkitTargetId = nearbyMate?.profile?.id ?: "SELF"
        medkitProgressSec = 0.01f
        burstQueueRemaining = 0
        AudioSynth.playSfx(SoundEffectId.MEDKIT_BANDAGE)
        return true
    }

    fun reportToToc(kind: String) {
        AudioSynth.playSfx(SoundEffectId.RADIO_MIC_CLICK)
        val key = "${kind}_${playerFloor}"
        if (tocReportsLogged.add(key)) {
            extraScoreDelta += 35
        }
        val ackKey = when (kind) {
            "ARREST" -> "line_toc_ack_arrest"
            "CIVILIAN" -> "line_toc_ack_civ"
            "SUSPECT_DOWN" -> "line_toc_ack_down"
            else -> "line_toc_ack_status"
        }
        addSubtitle("spk_toc", "", ackKey, 4.2f)
        AudioSynth.playSfx(SoundEffectId.RADIO_SQUELCH)
    }

    fun startReload() {
        if (reloadTimer > 0f) return
        val w = activeWeapon()
        val maxMag = w.magSize + if (activeSlot == 0) extraMag else 0
        if (magAmmo[activeSlot] >= maxMag || reserveAmmo[activeSlot] <= 0) return
        burstQueueRemaining = 0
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

    fun firePlayerWeapon(fromBurstQueue: Boolean = false) {
        if (playerDamage.downed || reloadTimer > 0f || fireCooldown > 0f) return
        val w = activeWeapon()
        if (magAmmo[activeSlot] <= 0) {
            burstQueueRemaining = 0
            startReload()
            return
        }
        magAmmo[activeSlot]--
        val cycleSec = 60f / w.rpm.toFloat()
        fireCooldown = cycleSec
        muzzleFlashTimer = 0.04f

        if (activeFireMode == FireMode.BURST && !fromBurstQueue) {
            burstQueueRemaining = (magAmmo[activeSlot]).coerceAtMost(2)
            burstTimerSec = (cycleSec * 0.85f).coerceAtLeast(0.055f)
        } else if (fromBurstQueue && burstQueueRemaining > 0) {
            burstTimerSec = (cycleSec * 0.85f).coerceAtLeast(0.055f)
        }

        val tuning = loadout.weaponTunings[w.id] ?: WeaponTuning()
        val muzzleAttach = if (activeSlot == 0) CatalogDB.findAttachment(loadout.primaryAttachments["muzzle"] ?: "") else null
        val gripAttach = if (activeSlot == 0) CatalogDB.findAttachment(loadout.primaryAttachments["grip"] ?: "") else null
        val stockAttach = if (activeSlot == 0) CatalogDB.findAttachment(loadout.primaryAttachments["stock"] ?: "") else null
        val suppressed = muzzleAttach?.suppressed == true
        val recoilMult = (muzzleAttach?.recoilMult ?: 1f) * (gripAttach?.recoilMult ?: 1f) * (stockAttach?.recoilMult ?: 1f) * tuning.gasRecoilBias.coerceIn(0.8f, 1.2f)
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
                bestSuspect.flinchTimer = 0.26f
                bestSuspect.morale -= 38f
                if (lethalRisk) bestSuspect.damage.applyDamage(55f, true, bestZone)
                bestSuspect.trySurrender(flanked = true, carvajalBonus = hasCarvajal)
                if (bestSuspect.state == SuspectState.SURRENDERED) addSubtitle("spk_unknown_m", bestSuspect.spawn.displayName, "line_suspect_surrender")
            } else {
                val wasSurrendered = bestSuspect.state == SuspectState.SURRENDERED
                val prot = if (bestSuspect.spawn.armored && bestZone == HitZone.TORSO) 45f else 0f
                val dmg = Ballistics.computeDamage(w.damage, dist, w.effectiveRange, penFactor, bestZone, prot)
                val wentDown = bestSuspect.damage.applyDamage(dmg, true, bestZone)
                bestSuspect.flinchTimer = 0.28f
                bestSuspect.addSuppression(28f)
                bestSuspect.addAwareness(60f, playerX, playerZ)
                if (wasSurrendered) {
                    logRoeViolation("Shot surrendered suspect", Constants.PENALTY_SURRENDERED_SHOT)
                } else if (roeMode == RoeMode.NON_LETHAL) {
                    logRoeViolation("Lethal fire under Non-Lethal ROE", Constants.PENALTY_ROE_VIOLATION)
                } else if (roeMode == RoeMode.DYNAMIC && bestSuspect.state == SuspectState.CALM) {
                    logRoeViolation("Unauthorized shot before threat escalation", Constants.PENALTY_ROE_VIOLATION)
                }
                if (wentDown) {
                    bestSuspect.state = SuspectState.DOWN
                    bestSuspect.weaponDropped = true
                }
                val hitX = ox + dx * dist
                val hitY = oy + dy * dist
                val hitZ = oz + dz * dist
                if (goreLevel != GoreLevel.OFF) {
                    spawnBloodBurst(hitX, hitY, hitZ, dx, dy, dz, bestSuspect.floor, intense = wentDown || bestZone == HitZone.HEAD)
                    spawnDecal(bestSuspect.x, bestSuspect.y + 0.012f, bestSuspect.z, 0f, 1f, 0f, 2)
                    if (wallHit != null && wallHit.distance < bestT + 2.4f) {
                        spawnDecal(wallHit.hitX, wallHit.hitY, wallHit.hitZ, -dx, 0f, -dz, 2)
                    }
                    AudioSynth.playSfx(SoundEffectId.BLOOD_SPLATTER, dist)
                    if (wentDown && (w.pellets > 1 || w.damage >= 55f || bestZone == HitZone.HEAD || goreLevel == GoreLevel.BRUTAL)) {
                        maybeSeverSuspectLimb(bestSuspect, bestZone, dx, dz, dist)
                    }
                }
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
                val died = c.damage.applyDamage(dmg, true, hit.second)
                civilianCasualties++
                if (died) {
                    logRoeViolation("Civilian killed", Constants.PENALTY_CIVILIAN_KILLED)
                    if (civilianCasualties >= 2 || c.isHostage) finishMission(false)
                } else {
                    logRoeViolation("Civilian injured", if (c.isHostage) Constants.PENALTY_HOSTAGE_INJURED else Constants.PENALTY_CIVILIAN_INJURED)
                }
                spawnDecal(c.x, c.y + 0.012f, c.z, 0f, 1f, 0f, 2)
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
        val pitchRad = Math.toRadians(playerPitchDeg.toDouble())
        val throwFwd = cos(pitchRad).toFloat().coerceAtLeast(0.35f)
        g.active = true
        g.type = def.type
        g.x = playerX - sin(yawRad).toFloat() * 0.35f
        g.y = playerY + playerStance.eyeHeight - 0.12f
        g.z = playerZ - cos(yawRad).toFloat() * 0.35f
        g.vx = -sin(yawRad).toFloat() * 10.5f * throwFwd
        g.vy = 2.6f + sin(pitchRad).toFloat() * 4.5f
        g.vz = -cos(yawRad).toFloat() * 10.5f * throwFwd
        g.floor = playerFloor
        g.fuseTimer = if (def.type == "BREACH") 1.15f else 1.55f
        g.effectTimer = def.durationSec
        g.detonated = false
        g.radiusM = def.radiusM
        AudioSynth.playSfx(SoundEffectId.GRENADE_PIN)
    }

    private fun stepGrenades(dt: Float) {
        val doorBoxes = Ballistics.closedDoorBoxes(built.doors)
        for (g in grenades) {
            if (!g.active) continue
            if (!g.detonated) {
                val nextX = g.x + g.vx * dt
                val nextZ = g.z + g.vz * dt
                var hitWallX = false
                var hitWallZ = false
                val gy0 = g.y - 0.06f
                val gy1 = g.y + 0.06f
                for (box in built.wallBoxes) {
                    if (gy1 < box.minY || gy0 > box.maxY) continue
                    if (nextX + 0.07f > box.minX && nextX - 0.07f < box.maxX && g.z + 0.07f > box.minZ && g.z - 0.07f < box.maxZ) hitWallX = true
                    if (g.x + 0.07f > box.minX && g.x - 0.07f < box.maxX && nextZ + 0.07f > box.minZ && nextZ - 0.07f < box.maxZ) hitWallZ = true
                }
                for (box in doorBoxes) {
                    if (gy1 < box.minY || gy0 > box.maxY) continue
                    if (nextX + 0.07f > box.minX && nextX - 0.07f < box.maxX && g.z + 0.07f > box.minZ && g.z - 0.07f < box.maxZ) hitWallX = true
                    if (g.x + 0.07f > box.minX && g.x - 0.07f < box.maxX && nextZ + 0.07f > box.minZ && nextZ - 0.07f < box.maxZ) hitWallZ = true
                }
                if ((hitWallX || hitWallZ) && g.type == "BREACH") {
                    g.vx = 0f
                    g.vz = 0f
                    g.vy = g.vy.coerceAtMost(0f)
                } else {
                    if (hitWallX) {
                        g.vx = -g.vx * 0.45f
                        AudioSynth.playSfx(SoundEffectId.GRENADE_BOUNCE, dist2D(playerX, playerZ, g.x, g.z))
                    } else {
                        g.x = nextX
                    }
                    if (hitWallZ) {
                        g.vz = -g.vz * 0.45f
                        if (!hitWallX) AudioSynth.playSfx(SoundEffectId.GRENADE_BOUNCE, dist2D(playerX, playerZ, g.x, g.z))
                    } else {
                        g.z = nextZ
                    }
                }

                g.y += g.vy * dt
                g.vy -= 12f * dt
                val floorY = g.floor * WorldBuilder.FLOOR_HEIGHT + 0.07f
                if (g.y < floorY) {
                    val impactVy = abs(g.vy)
                    g.y = floorY
                    g.vy = if (impactVy > 0.8f) impactVy * 0.36f else 0f
                    g.vx *= 0.62f
                    g.vz *= 0.62f
                    if (impactVy > 0.85f) {
                        AudioSynth.playSfx(SoundEffectId.GRENADE_BOUNCE, dist2D(playerX, playerZ, g.x, g.z))
                    }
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
        val playerDist = dist2D(playerX, playerZ, g.x, g.z)
        when (g.type) {
            "FLASH" -> {
                AudioSynth.playSfx(SoundEffectId.FLASHBANG, playerDist * 0.35f)
                addSubtitle("spk_caldwell", "", "line_flash_out")
                flashLightTimer = 0.28f
                flashLightX = g.x
                flashLightY = g.y + 0.35f
                flashLightZ = g.z
                flashLightOrange = false
                spawnExplosionFx(g.x, g.y + 0.18f, g.z, g.floor, isFlash = true)

                for (s in suspects) {
                    val d = dist2D(s.x, s.z, g.x, g.z)
                    if (s.floor == g.floor && d <= g.radiusM &&
                        PerceptionSystem.hasLineOfSight(g.x, g.y + 0.3f, g.z, s.x, s.y + 1.4f, s.z, built.wallBoxes)
                    ) {
                        val atten = (1f - d / g.radiusM).coerceIn(0.35f, 1f)
                        s.damage.flashTimer = 5.0f * atten + 1.5f
                        s.morale -= 55f * atten
                        s.weaponDropped = true
                        s.updateStateFromMeters()
                        s.trySurrender(flanked = true, carvajalBonus = hasCarvajal)
                    }
                }
                if (playerFloor == g.floor && playerDist <= g.radiusM &&
                    PerceptionSystem.hasLineOfSight(g.x, g.y + 0.3f, g.z, playerX, playerY + 1.4f, playerZ, built.wallBoxes)
                ) {
                    val yawRad = Math.toRadians(playerYawDeg.toDouble())
                    val fwdX = -sin(yawRad).toFloat()
                    val fwdZ = -cos(yawRad).toFloat()
                    val toGx = (g.x - playerX) / playerDist.coerceAtLeast(0.1f)
                    val toGz = (g.z - playerZ) / playerDist.coerceAtLeast(0.1f)
                    val lookDot = (fwdX * toGx + fwdZ * toGz).coerceIn(-1f, 1f)
                    val lookFactor = 0.35f + 0.65f * ((lookDot + 1f) * 0.5f)
                    val distFactor = (1f - playerDist / g.radiusM).coerceIn(0.25f, 1f)
                    val goggleMult = if (GearDB.hasAntiFlashGoggles(appearance)) 0.45f else 1.0f
                    val scale = (lookFactor * distFactor * goggleMult).coerceIn(0.18f, 1f)
                    flashBlindTimer = (3.8f * scale).coerceIn(0.6f, 4.0f)
                    tinnitusTimer = (3.5f * scale).coerceIn(0.8f, 3.6f)
                    cameraConcussionShake = (0.28f * scale)
                    AudioSynth.playSfx(SoundEffectId.TINNITUS, 0f, scale)
                }
            }
            "FRAG", "BREACH" -> {
                val isBreach = g.type == "BREACH"
                AudioSynth.playSfx(SoundEffectId.EXPLOSION_FRAG, playerDist * 0.45f)
                if (isBreach) AudioSynth.playSfx(SoundEffectId.DOOR_BREACH, playerDist * 0.5f)
                flashLightTimer = 0.38f
                flashLightX = g.x
                flashLightY = g.y + 0.42f
                flashLightZ = g.z
                flashLightOrange = true
                spawnExplosionFx(g.x, g.y + 0.22f, g.z, g.floor, isFlash = false)
                if (playerFloor == g.floor && playerDist < 11f) {
                    cameraConcussionShake = ((1f - playerDist / 11f) * 0.55f).coerceIn(0.08f, 0.55f)
                    if (playerDist < g.radiusM && PerceptionSystem.hasLineOfSight(g.x, g.y + 0.3f, g.z, playerX, playerY + 1.2f, playerZ, built.wallBoxes)) {
                        val atten = (1f - playerDist / g.radiusM).coerceIn(0.12f, 1f)
                        val prot = GearDB.protectionForZone(appearance, HitZone.TORSO)
                        val selfDmg = Ballistics.computeDamage(78f * atten, playerDist, g.radiusM, 1f, HitZone.TORSO, prot)
                        if (selfDmg > 2f) {
                            playerDamage.applyDamage(selfDmg, true, HitZone.TORSO)
                            damageFlashTimer = 0.65f
                            tinnitusTimer = 2.2f * atten
                            AudioSynth.playSfx(SoundEffectId.TINNITUS, 0f, atten * 0.8f)
                        }
                    }
                }
                val doorRadius = if (isBreach) 3.2f else 2.2f
                for (door in built.doors) {
                    if (door.def.floor == g.floor && dist2D(g.x, g.z, door.def.x, door.def.z) <= doorRadius) {
                        if (door.tripwireActive) door.disarmTrap()
                        door.breach(1.6f, built.navGrid)
                    }
                }
                val baseBlastDmg = if (isBreach) 95f else 145f
                for (s in suspects) {
                    val d = dist2D(s.x, s.z, g.x, g.z)
                    if (s.floor == g.floor && d <= g.radiusM &&
                        PerceptionSystem.hasLineOfSight(g.x, g.y + 0.35f, g.z, s.x, s.y + 1.1f, s.z, built.wallBoxes)
                    ) {
                        val atten = (1f - d / g.radiusM).coerceIn(0.18f, 1f)
                        val dmg = baseBlastDmg * atten
                        val down = s.damage.applyDamage(dmg, true, HitZone.TORSO)
                        s.flinchTimer = 0.34f
                        s.addSuppression(65f)
                        if (down || s.damage.downed) {
                            s.state = SuspectState.DOWN
                            s.weaponDropped = true
                        }
                        if (goreLevel != GoreLevel.OFF) {
                            val bdx = (s.x - g.x) / d.coerceAtLeast(0.1f)
                            val bdz = (s.z - g.z) / d.coerceAtLeast(0.1f)
                            spawnBloodBurst(s.x, s.y + 1.0f, s.z, bdx, 0.3f, bdz, s.floor, intense = true)
                            spawnDecal(s.x, s.y + 0.014f, s.z, 0f, 1f, 0f, 2)
                            if (down || goreLevel == GoreLevel.BRUTAL) {
                                maybeSeverSuspectLimb(s, HitZone.LEGS, bdx, bdz, d)
                            }
                        }
                    }
                }
                for (c in civilians) {
                    val d = dist2D(c.x, c.z, g.x, g.z)
                    if (!c.damage.downed && c.floor == g.floor && d <= g.radiusM &&
                        PerceptionSystem.hasLineOfSight(g.x, g.y + 0.35f, g.z, c.x, c.y + 1.1f, c.z, built.wallBoxes)
                    ) {
                        val atten = (1f - d / g.radiusM).coerceIn(0.15f, 1f)
                        val died = c.damage.applyDamage(baseBlastDmg * atten, true, HitZone.TORSO)
                        civilianCasualties++
                        if (died) {
                            logRoeViolation("Civilian killed by explosive", Constants.PENALTY_CIVILIAN_KILLED)
                        } else {
                            logRoeViolation("Civilian injured by explosive", Constants.PENALTY_CIVILIAN_INJURED)
                        }
                    }
                }
            }
            "STUN" -> {
                AudioSynth.playSfx(SoundEffectId.DOOR_BREACH, playerDist * 0.5f)
                spawnExplosionFx(g.x, g.y + 0.15f, g.z, g.floor, isFlash = true)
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
            val prevX = s.x
            val prevZ = s.z
            if (s.flinchTimer > 0f) s.flinchTimer = (s.flinchTimer - dt).coerceAtLeast(0f)
            if (s.suppression > 0f) s.suppression = (s.suppression - dt * 12f).coerceAtLeast(0f)
            if (s.ambushCooldown > 0f) s.ambushCooldown = (s.ambushCooldown - dt).coerceAtLeast(0f)

            if (s.damage.step(dt)) {
                s.state = SuspectState.DOWN
                s.weaponDropped = true
                s.lastMoveSpeed = 0f
                s.isAiming = false
                continue
            }
            if (!s.isActiveThreat()) {
                s.lastMoveSpeed = 0f
                s.isAiming = false
                continue
            }

            s.updateStateFromMeters()
            if (s.state == SuspectState.PANICKED) {
                if (s.damage.flashTimer > 0f || s.damage.gasTimer > 0f) {
                    s.weaponDropped = true
                }
                s.trySurrender(flanked = false, carvajalBonus = hasCarvajal)
                s.lastMoveSpeed = 0f
                s.isAiming = false
                continue
            }

            if (s.lastKnownTimer > 0f) s.lastKnownTimer = (s.lastKnownTimer - dt).coerceAtLeast(0f)

            if (raycastsUsed < Constants.AI_RAYCAST_BUDGET_PER_TICK && s.floor == playerFloor) {
                val effectiveRoomEnergy = if (room != null && isRoomLightOn(room.id)) {
                    room.lightEnergy
                } else if (room?.isOutdoor == true) {
                    0.16f
                } else {
                    0.05f
                }
                val (inCone, dist) = PerceptionSystem.canSeeTarget(
                    s.x, s.y + 1.55f, s.z, s.yawDeg,
                    playerX, playerY + playerStance.eyeHeight, playerZ,
                    room?.isOutdoor == true, effectiveRoomEnergy,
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

                if (lightOn && dist < 20f && s.awareness < 30f) {
                    s.addAwareness(32f * dt, playerX, playerZ)
                }
                if (laserOn && dist < 24f && inCone) {
                    s.addAwareness(10f * dt, playerX, playerZ)
                }
            }

            // Cover seeking when suppressed or wounded
            if (s.state == SuspectState.ENGAGED || s.state == SuspectState.ALERT) {
                if (s.suppression > 35f || s.damage.hp < 65f) {
                    val tx = s.spawn.x + s.flankDir * 1.45f
                    val tz = s.spawn.z + (if (s.spawn.z > playerZ) 0.9f else -0.9f)
                    val dx = tx - s.x
                    val dz = tz - s.z
                    val d = sqrt(dx * dx + dz * dz)
                    if (d > 0.25f) {
                        val stepX = s.x + (dx / d) * 2.2f * dt
                        val stepZ = s.z + (dz / d) * 2.2f * dt
                        if (built.navGrid.isWalkableWorld(s.floor, stepX, s.z)) s.x = stepX
                        if (built.navGrid.isWalkableWorld(s.floor, s.x, stepZ)) s.z = stepZ
                    }
                }
            }

            s.isAiming = s.state == SuspectState.ENGAGED || s.state == SuspectState.ALERT

            if (s.state == SuspectState.ENGAGED) {
                s.facePoint(playerX, playerZ)
                s.fireCooldown -= dt
                if (s.fireCooldown <= 0f && s.floor == playerFloor &&
                    PerceptionSystem.hasLineOfSight(s.x, s.y + 1.5f, s.z, playerX, playerY + 1.4f, playerZ, built.wallBoxes)
                ) {
                    val suppPenalty = (s.suppression / 100f) * 0.55f
                    s.fireCooldown = rng.nextRange(0.55f, 1.25f) + suppPenalty
                    val w = CatalogDB.findWeapon(s.spawn.weaponId) ?: CatalogDB.sidearms.first()
                    val dist = dist2D(s.x, s.z, playerX, playerZ)
                    AudioSynth.playSfx(SoundEffectId.SHOT_SIDEARM, dist)
                    val hitChance = ((0.55f - dist * 0.015f) * (1f - suppPenalty)).coerceIn(0.08f, 0.65f)
                    if (rng.nextFloat() < hitChance) {
                        val hitZone = when {
                            rng.nextFloat() < 0.14f -> HitZone.ARMS
                            rng.nextFloat() < 0.28f -> HitZone.LEGS
                            else -> HitZone.TORSO
                        }
                        val prot = GearDB.protectionForZone(appearance, hitZone)
                        val simScale = if (isTutorial) 0.25f else 1.0f
                        val dmg = Ballistics.computeDamage(w.damage * 0.55f * simScale, dist, w.effectiveRange, 1f, hitZone, prot)
                        playerDamage.applyDamage(dmg, !isTutorial, hitZone)
                        if (isTutorial && playerDamage.hp < 35f) {
                            playerDamage.hp = 35f
                            playerDamage.downed = false
                        }
                        damageFlashTimer = 0.5f
                        lastDamageAngleDeg = s.yawDeg
                    }
                }
            } else if (s.state == SuspectState.CALM) {
                s.x += s.patrolDir * 0.45f * dt
                if (abs(s.x - s.spawn.x) > 1.6f) s.patrolDir = -s.patrolDir
            }
            s.lastMoveSpeed = dist2D(prevX, prevZ, s.x, s.z) / dt.coerceAtLeast(0.001f)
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
            val prevX = member.x
            val prevZ = member.z
            member.idlePhase += dt * 1.4f
            if (member.flinchTimer > 0f) member.flinchTimer = (member.flinchTimer - dt).coerceAtLeast(0f)
            if (member.damage.step(dt)) {
                operatorDownedCount++
                logRoeViolation("${member.profile.callsign} downed", Constants.PENALTY_OPERATOR_DOWNED)
                member.lastMoveSpeed = 0f
                member.isAiming = false
                continue
            }
            if (member.damage.downed) {
                member.lastMoveSpeed = 0f
                member.isAiming = false
                continue
            }

            // Revive player if downed
            if (playerDamage.downed) {
                member.isAiming = false
                member.moveToward(playerX, playerZ, playerFloor, 3.6f, dt)
                member.lastMoveSpeed = dist2D(prevX, prevZ, member.x, member.z) / dt.coerceAtLeast(0.001f)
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
                        targetSuspect.flinchTimer = 0.24f
                        targetSuspect.trySurrender(flanked = true, carvajalBonus = hasCarvajal)
                    } else {
                        val dmg = 28f * member.profile.baseAccuracy * lvlMult
                        val down = targetSuspect.damage.applyDamage(dmg, true, HitZone.TORSO)
                        targetSuspect.flinchTimer = 0.26f
                        targetSuspect.addSuppression(20f)
                        if (down) {
                            targetSuspect.state = SuspectState.DOWN
                            targetSuspect.weaponDropped = true
                        }
                        AudioSynth.playSfx(SoundEffectId.SHOT_SMG, dist2D(playerX, playerZ, member.x, member.z))
                        spawnTracer(member.x, member.y + 1.45f, member.z, targetSuspect.x, targetSuspect.y + 1.35f, targetSuspect.z)
                    }
                }
            }

            if (activeCmd != null) {
                executeMemberCommand(member, idx, activeCmd, dt)
            } else {
                member.tacticMode = "FOLLOW"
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
            member.isAiming = targetSuspect != null || member.tacticMode == "PIE_DOOR" || member.tacticMode == "HOLD_SECTOR"
            member.lastMoveSpeed = dist2D(prevX, prevZ, member.x, member.z) / dt.coerceAtLeast(0.001f)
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
            SquadCommandType.HOLD_POSITION -> {
                member.tacticMode = "HOLD_SECTOR"
                member.sectorYawDeg = squadAnchorYawDeg + (idx - 1) * 35f
                member.yawDeg = member.sectorYawDeg
            }
            SquadCommandType.BREACH_AND_CLEAR, SquadCommandType.FLASHBANG_AND_ENTER, SquadCommandType.GAS_AND_ENTER, SquadCommandType.CLEAR_ROOM -> {
                val door = built.doors.firstOrNull { it.def.id == cmd.doorId } ?: nearbyDoor
                if (door != null) {
                    val sideSign = if (idx % 2 == 0) -1f else 1f
                    val stackX = door.def.x + sideSign * (0.78f + (idx / 2) * 0.35f)
                    val stackZ = door.def.z + (if (playerZ >= door.def.z) 1.05f else -1.05f)
                    if (!door.isOpen) {
                        member.tacticMode = "STACK_UP"
                        member.moveToward(stackX, stackZ, door.def.floor, 3.9f, dt)
                    } else {
                        member.tacticMode = "PIE_DOOR"
                        val sweepX = door.def.x + (idx - 1) * 0.85f
                        val sweepZ = door.def.z + (if (playerZ >= door.def.z) -1.6f else 1.6f)
                        member.moveToward(sweepX, sweepZ, door.def.floor, 3.2f, dt)
                    }
                    if (idx == 0 && cmd.timerSec > 1.15f && !door.isOpen) {
                        if (door.tripwireActive) {
                            if (door.trapInspected) {
                                door.disarmTrap()
                                addSubtitle(member.profile.callsign, member.profile.callsign, "line_trap_disarmed")
                            } else {
                                triggerDoorTripwire(door)
                            }
                        }
                        door.breach(if (member.profile.id == "reyes") 1.4f else 1.0f, built.navGrid)
                        AudioSynth.playSfx(SoundEffectId.DOOR_BREACH)
                        AudioSynth.playSfx(SoundEffectId.COMPLIANCE_SHOUT)
                        if (cmd.type == SquadCommandType.FLASHBANG_AND_ENTER) {
                            addSubtitle(member.profile.callsign, member.profile.callsign, "line_flash_out")
                            for (s in suspects) {
                                if (s.floor == door.def.floor && dist2D(door.def.x, door.def.z, s.x, s.z) < 7.5f) {
                                    s.damage.flashTimer = 4.5f
                                    s.morale -= 40f
                                    s.updateStateFromMeters()
                                }
                            }
                        } else if (cmd.type == SquadCommandType.GAS_AND_ENTER) {
                            addSubtitle(member.profile.callsign, member.profile.callsign, "line_gas_out")
                            for (s in suspects) {
                                if (s.floor == door.def.floor && dist2D(door.def.x, door.def.z, s.x, s.z) < 7.5f) {
                                    s.damage.gasTimer = 4.5f
                                    s.morale -= 32f
                                    s.updateStateFromMeters()
                                }
                            }
                        }
                        cmd.status = CommandStatus.DONE
                    }
                } else {
                    followMemberPath(member, cmd.targetX + (idx - 1) * 0.9f, cmd.targetZ, cmd.targetFloor, 3.8f, dt)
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
            val prevX = c.x
            val prevZ = c.z
            if (c.damage.step(dt)) {
                civilianCasualties++
                logRoeViolation("Civilian bled out", Constants.PENALTY_CIVILIAN_KILLED)
                c.lastMoveSpeed = 0f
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
            c.lastMoveSpeed = dist2D(prevX, prevZ, c.x, c.z) / dt.coerceAtLeast(0.001f)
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
            s.ttlSec -= dt
            if (s.ttlSec <= 0f) it.remove()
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
            SquadCommandType.BREACH_AND_CLEAR, SquadCommandType.FLASHBANG_AND_ENTER, SquadCommandType.GAS_AND_ENTER, SquadCommandType.CLEAR_ROOM -> {
                tutBreachIssued = true
                addSubtitle(squad.firstOrNull()?.profile?.callsign ?: "Reyes", squad.firstOrNull()?.profile?.callsign ?: "Reyes", "line_stack_door")
            }
            else -> Unit
        }
    }

    fun shoutCompliance() {
        tutShouted = true
        AudioSynth.playSfx(SoundEffectId.COMPLIANCE_SHOUT)
        emitNoise("SHOUT", playerX, playerZ, playerFloor, 1f)
        if (mission.ruleModule == RuleModuleType.WITNESS_TRUST) {
            ruleState.witnessTrust = (ruleState.witnessTrust + 18f).coerceAtMost(100f)
        }
        for (s in suspects) {
            if (s.floor == playerFloor && dist2D(playerX, playerZ, s.x, s.z) < 12f) {
                if (isTutorial && s.spawn.id == "kh_s1") {
                    s.morale = 10f
                }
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

        // Switch or Door
        val lightDist = nearbyLightProp?.let { dist2D(playerX, playerZ, it.x, it.z) } ?: Float.MAX_VALUE
        val doorDist = nearbyDoor?.let { dist2D(playerX, playerZ, it.def.x, it.def.z) } ?: Float.MAX_VALUE

        nearbyDoor?.let { d ->
            if (d.tripwireActive && d.trapInspected) {
                d.disarmTrap()
                AudioSynth.playSfx(SoundEffectId.ZIP_CUFF)
                addSubtitle("spk_caldwell", "", "line_trap_disarmed")
                updateContextualPrompt()
                return null
            }
        }

        if (nearbyLightProp != null && (nearbyDoor == null || lightDist <= doorDist)) {
            val lp = nearbyLightProp!!
            val nextOn = !(roomLightsOn[lp.roomId] ?: true)
            roomLightsOn[lp.roomId] = nextOn
            AudioSynth.playSfx(SoundEffectId.UI_CLICK)
            return null
        }

        nearbyDoor?.let { d ->
            if (mission.ruleModule == RuleModuleType.NEGOTIATION && d.barricaded && !ruleState.negotiationCompleted) {
                ruleState.negotiationActive = true
                return "NEGOTIATION_MODAL"
            }
            val wasOpen = d.isOpen
            val errKey = d.toggleNormal(ruleState.hasMasterKey, hasWiper, built.navGrid)
            if (errKey.isNotEmpty()) {
                addSubtitle("spk_caldwell", "", errKey)
            } else {
                AudioSynth.playSfx(SoundEffectId.DOOR_OPEN)
                if (!wasOpen && d.isOpen && d.tripwireActive) {
                    triggerDoorTripwire(d)
                }
            }
            return null
        }
        return null
    }

    fun executeDoorAction(action: String) {
        val d = nearbyDoor ?: return
        when (action) {
            "BREACH" -> {
                tutBreachIssued = true
                val hadTrap = d.tripwireActive
                d.breach(navGrid = built.navGrid)
                AudioSynth.playSfx(SoundEffectId.DOOR_BREACH)
                emitNoise("BREACH", d.def.x, d.def.z, d.def.floor, 1f)
                if (hadTrap) triggerDoorTripwire(d)
            }
            "OPEN_SLOWLY" -> {
                if (d.tripwireActive && !d.trapInspected) {
                    d.trapInspected = true
                    addSubtitle("spk_caldwell", "", "line_trap_spotted")
                }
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
                if (poleCamDoor != null && d.tripwireActive && !d.trapInspected) {
                    d.trapInspected = true
                    addSubtitle("spk_caldwell", "", "line_trap_spotted")
                }
            }
        }
    }

    private fun triggerDoorTripwire(door: DoorInteractable) {
        if (!door.tripwireActive) return
        door.disarmTrap()
        val dx = door.def.x
        val dy = door.def.floor * WorldBuilder.FLOOR_HEIGHT + 0.55f
        val dz = door.def.z
        val playerDist = dist2D(playerX, playerZ, dx, dz)
        AudioSynth.playSfx(SoundEffectId.EXPLOSION_FRAG, playerDist * 0.45f)
        flashLightTimer = 0.38f
        flashLightX = dx
        flashLightY = dy + 0.25f
        flashLightZ = dz
        flashLightOrange = true
        spawnExplosionFx(dx, dy - 0.15f, dz, door.def.floor, isFlash = false)
        spawnDecal(dx, door.def.floor * WorldBuilder.FLOOR_HEIGHT + 0.02f, dz, 0f, 1f, 0f, 1)
        addSubtitle("spk_caldwell", "", "line_trap_triggered")
        emitNoise("BREACH", dx, dz, door.def.floor, 1.3f)

        val blastRadius = 4.6f
        if (playerFloor == door.def.floor && playerDist <= blastRadius) {
            val atten = (1f - playerDist / blastRadius).coerceIn(0.25f, 1f)
            val prot = GearDB.protectionForZone(appearance, HitZone.TORSO)
            val dmg = Ballistics.computeDamage(82f * atten, playerDist, blastRadius, 1f, HitZone.TORSO, prot)
            playerDamage.applyDamage(dmg.coerceAtLeast(18f * atten), true, HitZone.TORSO)
            damageFlashTimer = 0.72f
            tinnitusTimer = 2.6f * atten
            cameraConcussionShake = (0.55f * atten).coerceAtLeast(0.15f)
            AudioSynth.playSfx(SoundEffectId.TINNITUS, 0f, atten * 0.85f)
        }
        for (m in squad) {
            val d = dist2D(m.x, m.z, dx, dz)
            if (m.floor == door.def.floor && d <= blastRadius && !m.damage.downed) {
                val atten = (1f - d / blastRadius).coerceIn(0.2f, 1f)
                m.damage.applyDamage(56f * atten, true, HitZone.TORSO)
                m.flinchTimer = 0.34f
            }
        }
        for (s in suspects) {
            val d = dist2D(s.x, s.z, dx, dz)
            if (s.floor == door.def.floor && d <= blastRadius && !s.damage.downed) {
                val atten = (1f - d / blastRadius).coerceIn(0.2f, 1f)
                val down = s.damage.applyDamage(95f * atten, true, HitZone.TORSO)
                s.flinchTimer = 0.34f
                if (down) {
                    s.state = SuspectState.DOWN
                    s.weaponDropped = true
                }
            }
        }
    }

    private fun updateContextualPrompt() {
        nearbyDoor = built.doors.firstOrNull {
            it.def.floor == playerFloor && dist2D(playerX, playerZ, it.def.x, it.def.z) < Constants.INTERACT_RANGE_M
        }
        nearbyLightProp = mission.props.filter {
            it.propType == "light_switch_box" && it.floor == playerFloor &&
                dist2D(playerX, playerZ, it.x, it.z) < Constants.INTERACT_RANGE_M
        }.minByOrNull { dist2D(playerX, playerZ, it.x, it.z) }

        nearbyDoor?.let { d ->
            if (d.tripwireActive && !d.trapInspected) {
                val distToDoor = dist2D(playerX, playerZ, d.def.x, d.def.z)
                if (playerStance == Stance.CROUCH || adsBlend > 0.35f || distToDoor < 1.45f) {
                    d.trapInspected = true
                    addSubtitle("spk_caldwell", "", "line_trap_spotted")
                }
            }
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
            nearbyDoor?.let { it.tripwireActive && it.trapInspected } == true -> "prompt_interact_trap_disarm"
            nearbyLightProp != null && (nearbyDoor == null || dist2D(playerX, playerZ, nearbyLightProp!!.x, nearbyLightProp!!.z) <= dist2D(playerX, playerZ, nearbyDoor!!.def.x, nearbyDoor!!.def.z)) -> "prompt_interact_light"
            nearbyDoor != null -> "prompt_interact_door"
            else -> ""
        }
    }

    private fun checkMissionCompletion() {
        if (isTutorial && tutorialStage != TutorialStage.COMPLETE) return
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

        val arrestedList = suspects.filter { it.cuffed || it.state == SuspectState.SURRENDERED }
        val arrested = arrestedList.size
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
        val credits = if (isTutorial) 0 else if (passing) mission.baseRewardCredits + (score / 10).coerceAtLeast(0) else 150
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
            debriefLineKey = lineKey,
            arrestedSuspectDetails = arrestedList.map { it.spawn.id to it.spawn.displayName }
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

    fun getActiveObjectives(): List<ActiveObjective3D> {
        if (isHq) return emptyList()
        val list = ArrayList<ActiveObjective3D>(6)
        for (ev in remainingEvidence) {
            if (list.size >= 4) break
            list.add(ActiveObjective3D("ev_${ev.id}", "EVIDENCE", "obj_evidence_tag", ev.x, ev.floor * WorldBuilder.FLOOR_HEIGHT + 1.0f, ev.z, ev.floor))
        }
        for (c in civilians) {
            if (list.size >= 6) break
            if (c.isHostage && c.restrained && !c.damage.downed) {
                list.add(ActiveObjective3D("host_${c.spawn.id}", "HOSTAGE", "obj_hostage_tag", c.x, c.y + 1.75f, c.z, c.floor))
            } else if ((c.isKeyholder && c.hasMasterKey) || c.isBleeding) {
                list.add(ActiveObjective3D("vip_${c.spawn.id}", "VIP", "obj_vip_tag", c.x, c.y + 1.75f, c.z, c.floor))
            }
        }
        if (mission.ruleModule == RuleModuleType.BOMB_TIMER && !ruleState.bombDisarmed) {
            list.add(ActiveObjective3D("bomb_main", "BOMB", "obj_bomb_tag", 6f, 1.0f, -6f, 0))
        }
        val activeThreats = suspects.filter { it.isActiveThreat() }
        if (activeThreats.size in 1..3 && list.size < 6) {
            for (s in activeThreats) {
                if (list.size >= 6) break
                list.add(ActiveObjective3D("thr_${s.spawn.id}", "THREAT", "obj_threat_tag", s.x, s.y + 1.85f, s.z, s.floor))
            }
        }
        return list
    }

    private fun playFootstepForFloor(sprinting: Boolean) {
        val room = built.portalCuller.findRoomAt(playerFloor, playerX, playerZ)
        val surfaceSound = room?.floorSurface?.footstepSound ?: "TILE"
        AudioSynth.playFootstep(surfaceSound, playerStance, sprinting, 0f)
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

    private fun spawnFxParticle(
        pool: Array<FxParticle>,
        kind: FxKind,
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        size: Float, endSize: Float,
        floor: Int, ttl: Float,
        isBloodPool: Boolean
    ) {
        val p = if (isBloodPool) {
            pool[bloodCursor++ % pool.size]
        } else {
            pool[fxCursor++ % pool.size]
        }
        p.active = true
        p.kind = kind
        p.x = x; p.y = y; p.z = z
        p.vx = vx; p.vy = vy; p.vz = vz
        p.size = size
        p.endSize = endSize
        p.floor = floor
        p.ttl = ttl
        p.maxTtl = ttl.coerceAtLeast(0.05f)
    }

    private fun spawnExplosionFx(x: Float, y: Float, z: Float, floor: Int, isFlash: Boolean) {
        spawnFxParticle(fxParticles, FxKind.SHOCKWAVE, x, y + 0.05f, z, 0f, 0f, 0f, 0.35f, if (isFlash) 4.2f else 5.8f, floor, 0.28f, false)
        val sparkCount = if (isFlash) 12 else 18
        for (i in 0 until sparkCount) {
            val ang = rng.nextRange(0f, 6.283f)
            val spd = rng.nextRange(2.5f, 8.5f)
            spawnFxParticle(
                fxParticles, FxKind.SPARK, x, y, z,
                cos(ang) * spd, rng.nextRange(1.2f, 5.4f), sin(ang) * spd,
                0.06f, 0.02f, floor, rng.nextRange(0.25f, 0.55f), false
            )
        }
        if (!isFlash) {
            for (i in 0 until 8) {
                val ang = rng.nextRange(0f, 6.283f)
                val spd = rng.nextRange(0.6f, 2.8f)
                spawnFxParticle(
                    fxParticles, FxKind.FIREBALL, x, y, z,
                    cos(ang) * spd, rng.nextRange(0.8f, 2.6f), sin(ang) * spd,
                    0.35f, 1.35f, floor, rng.nextRange(0.22f, 0.45f), false
                )
            }
            for (i in 0 until 10) {
                val ang = rng.nextRange(0f, 6.283f)
                val spd = rng.nextRange(0.4f, 1.8f)
                spawnFxParticle(
                    fxParticles, FxKind.SMOKE, x, y + 0.1f, z,
                    cos(ang) * spd, rng.nextRange(0.7f, 1.9f), sin(ang) * spd,
                    0.45f, 2.2f, floor, rng.nextRange(1.2f, 2.4f), false
                )
            }
            for (i in 0 until 6) {
                val ang = rng.nextRange(0f, 6.283f)
                val spd = rng.nextRange(2.2f, 6.0f)
                spawnFxParticle(
                    fxParticles, FxKind.DEBRIS, x, y + 0.1f, z,
                    cos(ang) * spd, rng.nextRange(2.5f, 5.8f), sin(ang) * spd,
                    0.09f, 0.09f, floor, rng.nextRange(0.9f, 1.6f), false
                )
            }
        }
    }

    private fun spawnBloodBurst(x: Float, y: Float, z: Float, dx: Float, dy: Float, dz: Float, floor: Int, intense: Boolean) {
        if (goreLevel == GoreLevel.OFF) return
        val count = when (goreLevel) {
            GoreLevel.OFF -> 0
            GoreLevel.STANDARD -> if (intense) 8 else 5
            GoreLevel.BRUTAL -> if (intense) 16 else 10
        }
        for (i in 0 until count) {
            val spread = rng.nextRange(-0.9f, 0.9f)
            val spd = rng.nextRange(1.2f, if (intense) 4.4f else 2.8f)
            spawnFxParticle(
                bloodParticles, FxKind.BLOOD_SPURT,
                x, y, z,
                (dx + spread * 0.55f) * spd,
                (dy + rng.nextRange(0.2f, 0.9f)) * spd * 0.65f,
                (dz + rng.nextRange(-0.9f, 0.9f) * 0.55f) * spd,
                0.045f, 0.08f, floor, rng.nextRange(0.35f, 0.85f), true
            )
        }
    }

    private fun maybeSeverSuspectLimb(s: SuspectRuntime, zone: HitZone, dx: Float, dz: Float, dist: Float) {
        if (goreLevel == GoreLevel.OFF) return
        val chance = if (goreLevel == GoreLevel.BRUTAL) 0.78f else 0.42f
        if (rng.nextFloat() > chance) return
        val isArm: Boolean
        when (zone) {
            HitZone.ARMS, HitZone.HEAD, HitZone.NECK -> {
                if (!s.damage.rightArmSevered) {
                    s.damage.rightArmSevered = true
                    isArm = true
                } else if (!s.damage.leftArmSevered) {
                    s.damage.leftArmSevered = true
                    isArm = true
                } else return
            }
            HitZone.LEGS -> {
                if (!s.damage.leftLegSevered) {
                    s.damage.leftLegSevered = true
                    isArm = false
                } else if (!s.damage.rightLegSevered) {
                    s.damage.rightLegSevered = true
                    isArm = false
                } else return
            }
            HitZone.TORSO -> {
                if (!s.damage.leftArmSevered) {
                    s.damage.leftArmSevered = true
                    isArm = true
                } else return
            }
        }
        val gib = detachedGibs[gibCursor++ % detachedGibs.size]
        gib.active = true
        gib.isArm = isArm
        gib.x = s.x
        gib.y = s.y + (if (isArm) 1.25f else 0.45f)
        gib.z = s.z
        gib.vx = dx * rng.nextRange(1.8f, 3.8f) + rng.nextRange(-1.2f, 1.2f)
        gib.vy = rng.nextRange(1.8f, 4.2f)
        gib.vz = dz * rng.nextRange(1.8f, 3.8f) + rng.nextRange(-1.2f, 1.2f)
        gib.yawDeg = rng.nextRange(0f, 360f)
        gib.pitchDeg = rng.nextRange(-45f, 45f)
        gib.floor = s.floor
        gib.ttl = 12f
        gib.settled = false
        AudioSynth.playSfx(SoundEffectId.LIMB_IMPACT, dist)
    }

    private fun stepParticlesAndGibs(dt: Float) {
        stepParticlePool(fxParticles, dt, gravity = 9.5f, drag = 1.6f)
        stepParticlePool(bloodParticles, dt, gravity = 11.0f, drag = 0.8f)
        for (g in detachedGibs) {
            if (!g.active) continue
            g.ttl -= dt
            if (g.ttl <= 0f) {
                g.active = false
                continue
            }
            if (!g.settled) {
                g.x += g.vx * dt
                g.z += g.vz * dt
                g.y += g.vy * dt
                g.vy -= 11.5f * dt
                g.yawDeg = (g.yawDeg + 220f * dt) % 360f
                val floorY = g.floor * WorldBuilder.FLOOR_HEIGHT + 0.055f
                if (g.y <= floorY) {
                    g.y = floorY
                    if (abs(g.vy) > 1.0f) {
                        g.vy = -g.vy * 0.25f
                        g.vx *= 0.45f
                        g.vz *= 0.45f
                    } else {
                        g.vy = 0f; g.vx = 0f; g.vz = 0f; g.settled = true
                        spawnDecal(g.x, floorY - 0.04f, g.z, 0f, 1f, 0f, 2)
                    }
                }
            }
        }
    }

    private fun stepParticlePool(pool: Array<FxParticle>, dt: Float, gravity: Float, drag: Float) {
        for (p in pool) {
            if (!p.active) continue
            p.ttl -= dt
            if (p.ttl <= 0f) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            when (p.kind) {
                FxKind.BLOOD_SPURT, FxKind.SPARK, FxKind.DEBRIS -> {
                    p.vy -= gravity * dt
                    p.vx *= (1f - drag * dt).coerceAtLeast(0.4f)
                    p.vz *= (1f - drag * dt).coerceAtLeast(0.4f)
                    val fy = p.floor * WorldBuilder.FLOOR_HEIGHT + 0.02f
                    if (p.y < fy) {
                        p.y = fy
                        p.vy = -p.vy * 0.22f
                        p.vx *= 0.4f
                        p.vz *= 0.4f
                        if (p.kind == FxKind.BLOOD_SPURT && abs(p.vy) < 0.4f) {
                            spawnDecal(p.x, fy, p.z, 0f, 1f, 0f, 2)
                            p.active = false
                        }
                    }
                }
                FxKind.SMOKE, FxKind.FIREBALL -> {
                    p.vx *= (1f - 1.5f * dt).coerceAtLeast(0.5f)
                    p.vz *= (1f - 1.5f * dt).coerceAtLeast(0.5f)
                }
                FxKind.SHOCKWAVE -> Unit
            }
        }
    }

    fun computeLeaningCamera(): LeanCameraPose {
        val eyeY = playerY + playerStance.eyeHeight
        if (abs(playerLean) < 0.01f) {
            return LeanCameraPose(playerX, eyeY, playerZ, 0f, 0f, 0f)
        }
        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val rightX = cos(yawRad).toFloat()
        val rightZ = -sin(yawRad).toFloat()
        val dirSign = if (playerLean > 0f) 1f else -1f
        val desiredDist = abs(playerLean) * 0.32f
        val wallClear = NativeBridge.sphereSweepClearance(
            playerX, eyeY, playerZ,
            rightX * dirSign, 0f, rightZ * dirSign,
            desiredDist, 0.22f,
            wallBoxesFlat, built.wallBoxes.size
        )
        val doorBoxes = Ballistics.closedDoorBoxes(built.doors)
        var finalDist = wallClear.coerceIn(0f, desiredDist)
        if (doorBoxes.isNotEmpty()) {
            val doorFlat = NativeBridge.packBoxesFlat(doorBoxes)
            val doorClear = NativeBridge.sphereSweepClearance(
                playerX, eyeY, playerZ,
                rightX * dirSign, 0f, rightZ * dirSign,
                finalDist, 0.22f,
                doorFlat, doorBoxes.size
            )
            finalDist = minOf(finalDist, doorClear)
        }
        val signedOffset = dirSign * finalDist
        val leanRatio = (signedOffset / 0.32f).coerceIn(-1f, 1f)
        val camDrop = abs(leanRatio) * 0.045f
        return LeanCameraPose(
            camX = playerX + rightX * signedOffset,
            camY = eyeY - camDrop,
            camZ = playerZ + rightZ * signedOffset,
            rollDeg = -leanRatio * 14f,
            clampedOffsetM = signedOffset,
            weaponCantDeg = -leanRatio * 10f
        )
    }

    fun raycastLaser(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, maxDist: Float = 45f): LaserHitResult {
        var bestT = NativeBridge.rayBoxesClosest(ox, oy, oz, dx, dy, dz, maxDist, wallBoxesFlat, built.wallBoxes.size)
        val doorBoxes = Ballistics.closedDoorBoxes(built.doors)
        if (doorBoxes.isNotEmpty()) {
            val doorFlat = NativeBridge.packBoxesFlat(doorBoxes)
            val dtDoor = NativeBridge.rayBoxesClosest(ox, oy, oz, dx, dy, dz, bestT, doorFlat, doorBoxes.size)
            if (dtDoor < bestT) bestT = dtDoor
        }
        var hitActor = false
        for (s in suspects) {
            if (s.damage.downed) continue
            val h = Ballistics.rayIntersectCylinder(ox, oy, oz, dx, dy, dz, s.x, s.y, s.z, 0.34f, 1.72f, bestT)
            if (h != null && h.first < bestT) {
                bestT = h.first
                hitActor = true
            }
        }
        for (c in civilians) {
            if (c.damage.downed) continue
            val h = Ballistics.rayIntersectCylinder(ox, oy, oz, dx, dy, dz, c.x, c.y, c.z, 0.32f, 1.68f, bestT)
            if (h != null && h.first < bestT) {
                bestT = h.first
                hitActor = true
            }
        }
        return LaserHitResult(
            endX = ox + dx * bestT,
            endY = oy + dy * bestT,
            endZ = oz + dz * bestT,
            hitDist = bestT,
            hitActor = hitActor
        )
    }

    private fun dist2D(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = bx - ax
        val dz = bz - az
        return sqrt(dx * dx + dz * dz)
    }
}
