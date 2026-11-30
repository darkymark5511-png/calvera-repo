package com.example.game

import android.content.Context
import androidx.credentials.CredentialManager
import com.example.ai.QueuedCommand
import com.example.combat.DebriefSummary
import com.example.core.AppLanguage
import com.example.core.AudioSynth
import com.example.core.Constants
import com.example.core.DefaultHudLayout
import com.example.core.FireMode
import com.example.core.GameMode
import com.example.core.GameOptions
import com.example.core.GoreLevel
import com.example.core.HudButtonLayout
import com.example.core.I18n
import com.example.core.LocalScoreEntry
import com.example.core.OperatorAppearance
import com.example.core.PlayerLoadout
import com.example.core.QualityTier
import com.example.core.RoeMode
import com.example.core.SaveData
import com.example.core.SaveManager
import com.example.core.SoundEffectId
import com.example.core.SquadCommandType
import com.example.core.Stance
import com.example.core.WeaponTuning
import com.example.data.CatalogDB
import com.example.data.GearDB
import com.example.data.missions.MissionsIndex
import com.example.firebase.AdminBootstrap
import com.example.firebase.FirebaseRepository
import com.example.firebase.MissionScoreDoc
import com.example.firebase.UserProfileDoc
import com.example.missions.MissionRunner
import com.example.missions.NegotiationOption
import com.example.missions.PlayerInputs
import com.example.missions.SubtitleEntry
import com.example.render.ArmoryPreset
import com.example.render.ObjectiveMarker2D
import com.example.render.OperatorPreset
import com.example.render.TacticalGLRenderer
import com.example.world.WorldBuilder
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class SquadHudMember(
    val id: String,
    val callsign: String,
    val hp: Float,
    val downed: Boolean
)

data class HudSnapshot(
    val hp: Float = 100f,
    val traumaCap: Float = 100f,
    val bleed: Float = 0f,
    val downed: Boolean = false,
    val downedTimerSec: Int = 0,
    val stamina: Float = 100f,
    val fatigue: Float = 0f,
    val stance: Stance = Stance.STAND,
    val weaponName: String = "",
    val magAmmo: Int = 30,
    val reserveAmmo: Int = 120,
    val fireMode: FireMode = FireMode.SEMI,
    val reloading: Boolean = false,
    val grenadeCount: Int = 3,
    val medkitsRemaining: Int = 2,
    val medkitProgress: Float = 0f,
    val batteryPct: Float = 100f,
    val lightOn: Boolean = false,
    val laserOn: Boolean = false,
    val nvgOn: Boolean = false,
    val thermalOn: Boolean = false,
    val adsBlend: Float = 0f,
    val adsActive: Boolean = false,
    val leanDir: Int = 0,
    val sprinting: Boolean = false,
    val promptKey: String = "",
    val doorNearby: Boolean = false,
    val poleCamActive: Boolean = false,
    val flashBlind: Float = 0f,
    val damageFlash: Float = 0f,
    val damageAngleDeg: Float = 0f,
    val squad: List<SquadHudMember> = emptyList(),
    val activeCommand: QueuedCommand? = null,
    val subtitles: List<SubtitleEntry> = emptyList(),
    val objectiveMarkers: List<ObjectiveMarker2D> = emptyList(),
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerFloor: Int = 0,
    val playerYawDeg: Float = 0f,
    val elapsedSec: Int = 0,
    val ruleStatusText: String = "",
    val negotiationOpen: Boolean = false,
    val negotiationRound: Int = 0,
    val bombOpen: Boolean = false,
    val bombTimerSec: Int = 360
)

data class CloudUiState(
    val isOnline: Boolean = false,
    val isSignedIn: Boolean = false,
    val isBusy: Boolean = false,
    val userEmail: String = "",
    val emailVerified: Boolean = false,
    val adminFullArsenalOverride: Boolean = false,
    val profile: UserProfileDoc? = null,
    val leaderboard: List<MissionScoreDoc> = emptyList(),
    val adminUsers: List<UserProfileDoc> = emptyList(),
    val adminScores: List<MissionScoreDoc> = emptyList(),
    val showLeaderboard: Boolean = false,
    val showAdminPanel: Boolean = false,
    val adminActionStatus: String = ""
)

data class LoadingState(
    val active: Boolean = false,
    val stageKey: String = "load_shaders",
    val progress: Float = 0f,
    val briefingKey: String = "load_brief_1",
    val targetMode: GameMode = GameMode.MAIN_MENU
)

data class UiState(
    val mode: GameMode = GameMode.MAIN_MENU,
    val loading: LoadingState = LoadingState(),
    val paused: Boolean = false,
    val showOptions: Boolean = false,
    val showCredits: Boolean = false,
    val showTouchEditor: Boolean = false,
    val showMinimap: Boolean = false,
    val expandedHud: Boolean = false,
    val showRadialMenu: Boolean = false,
    val showDoorMenu: Boolean = false,
    val showRadioMenu: Boolean = false,
    val showToolsDrawer: Boolean = false,
    val selectedMissionId: String = "m01",
    val selectedRoe: RoeMode = RoeMode.DYNAMIC,
    val save: SaveData = SaveData(),
    val hasSave: Boolean = false,
    val hudLayout: Map<String, HudButtonLayout> = DefaultHudLayout.create(),
    val hud: HudSnapshot = HudSnapshot(),
    val debrief: DebriefSummary? = null,
    val errorToastKey: String = "",
    val noticeBanner: String = "",
    val activeStudioId: String = "armory",
    val armoryInspectOperator: Boolean = false,
    val cloud: CloudUiState = CloudUiState()
)

class GameEngine(
    filesDir: File,
    @Volatile var firebaseRepo: FirebaseRepository? = null
) {
    val saveManager = SaveManager(filesDir)
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()
    private val cloudScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var profileJob: Job? = null
    private var leaderboardJob: Job? = null
    private var transitionJob: Job? = null
    private var studioReturnMode: GameMode = GameMode.HQ

    val inputs = PlayerInputs()
    @Volatile private var fireHeld = false
    @Volatile private var simRunning = false
    private var simThread: Thread? = null

    var activeRunner: MissionRunner? = null
        private set

    val glRenderer = TacticalGLRenderer { steppedTier ->
        val cur = _uiState.value
        if (cur.save.options.autoAdjustQuality && (cur.mode == GameMode.MISSION || cur.mode == GameMode.HQ)) {
            updateOptions(cur.save.options.copy(qualityTier = steppedTier))
            _uiState.update {
                it.copy(noticeBanner = I18n.tf("hud_auto_tier", steppedTier.name))
            }
        }
    }

    init {
        val loaded = saveManager.loadCareer()
        val hudLayout = saveManager.loadHudLayout()
        I18n.setLanguage(loaded.options.language)
        AudioSynth.updateSettings(loaded.options)
        glRenderer.qualityTier = loaded.options.qualityTier
        glRenderer.autoAdjustQuality = loaded.options.autoAdjustQuality
        glRenderer.bodyCamEnabled = loaded.options.bodyCamEnabled
        glRenderer.prewarmTextures()
        glRenderer.fovDeg = loaded.options.fov
        glRenderer.reduceMotion = loaded.options.reduceMotion
        glRenderer.reduceFlashing = loaded.options.reduceFlashing
        glRenderer.motionBlurEnabled = loaded.options.motionBlurEnabled && !loaded.options.reduceMotion
        glRenderer.previewLoadout = loaded.loadout
        glRenderer.previewAppearance = loaded.appearance
        glRenderer.previewTuning = loaded.loadout.weaponTunings[loaded.loadout.primaryId] ?: WeaponTuning()
        _uiState.value = UiState(
            mode = GameMode.LOADING,
            loading = LoadingState(
                active = true,
                stageKey = "load_shaders",
                progress = 0.15f,
                briefingKey = "load_brief_1",
                targetMode = GameMode.MAIN_MENU
            ),
            save = loaded,
            hasSave = saveManager.hasSaveFile(),
            hudLayout = hudLayout,
            cloud = CloudUiState(
                leaderboard = localPublicLeaderboard(loaded.localScores)
            )
        )
        startStagedLoadingTransition(GameMode.MAIN_MENU, "load_brief_1", durationMs = 750L)
        startSimLoop()
    }

    private fun startSimLoop() {
        if (simRunning) return
        simRunning = true
        simThread = Thread {
            var accumulator = 0f
            var hudThrottle = 0f
            var lastNs = System.nanoTime()
            while (simRunning) {
                val now = System.nanoTime()
                val frameDt = ((now - lastNs) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                lastNs = now

                val st = _uiState.value
                val r = activeRunner
                val shouldTick = (st.mode == GameMode.HQ || st.mode == GameMode.MISSION) &&
                    !st.paused && !st.showOptions && !st.showTouchEditor &&
                    !(r?.ruleState?.negotiationActive == true) &&
                    !(r?.ruleState?.bombModalOpen == true)

                if (shouldTick && r != null) {
                    accumulator += frameDt
                    while (accumulator >= Constants.FIXED_DT) {
                        if (fireHeld && r.activeFireMode == FireMode.AUTO) {
                            r.firePlayerWeapon()
                        }
                        r.step(Constants.FIXED_DT, inputs)
                        inputs.yawDelta = 0f
                        inputs.pitchDelta = 0f
                        accumulator -= Constants.FIXED_DT
                    }
                    hudThrottle += frameDt
                    if (hudThrottle >= Constants.HUD_THROTTLE_SEC) {
                        hudThrottle = 0f
                        publishHudSnapshot(r)
                    }
                    if (r.missionEnded && r.debriefSummary != null && st.mode == GameMode.MISSION) {
                        handleMissionFinished(r.debriefSummary!!)
                    }
                } else {
                    accumulator = 0f
                }

                try { Thread.sleep(8L) } catch (_: InterruptedException) { break }
            }
        }.apply {
            isDaemon = true
            name = "CalveraSim60Hz"
            start()
        }
    }

    fun shutdown() {
        simRunning = false
        simThread?.interrupt()
        transitionJob?.cancel()
        glRenderer.shutdown()
        profileJob?.cancel()
        leaderboardJob?.cancel()
        cloudScope.cancel()
    }

    fun startStagedLoadingTransition(
        targetMode: GameMode,
        briefingKey: String = "load_brief_1",
        durationMs: Long = 650L
    ) {
        transitionJob?.cancel()
        glRenderer.mode = GameMode.LOADING
        val stages = listOf(
            "load_shaders" to 0.22f,
            "load_pbr" to 0.52f,
            "load_geometry" to 0.80f,
            "load_unit" to 0.96f
        )
        _uiState.update {
            it.copy(
                mode = GameMode.LOADING,
                loading = LoadingState(
                    active = true,
                    stageKey = stages.first().first,
                    progress = stages.first().second,
                    briefingKey = briefingKey,
                    targetMode = targetMode
                )
            )
        }
        val stepDelay = (durationMs / stages.size).coerceAtLeast(80L)
        transitionJob = cloudScope.launch {
            for ((stageKey, prog) in stages) {
                _uiState.update { st ->
                    if (st.mode != GameMode.LOADING) return@launch
                    st.copy(
                        loading = st.loading.copy(
                            stageKey = stageKey,
                            progress = prog
                        )
                    )
                }
                if (stageKey == "load_pbr") {
                    glRenderer.prewarmTextures()
                }
                kotlinx.coroutines.delay(stepDelay)
            }
            completePendingTransition()
        }
    }

    fun completePendingTransition() {
        transitionJob?.cancel()
        val target = _uiState.value.loading.targetMode
        glRenderer.mode = target
        _uiState.update {
            it.copy(
                mode = target,
                loading = it.loading.copy(active = false, progress = 1f)
            )
        }
    }

    private fun resetTacticalInputStates() {
        fireHeld = false
        inputs.moveForward = 0f
        inputs.moveRight = 0f
        inputs.yawDelta = 0f
        inputs.pitchDelta = 0f
        inputs.ads = false
        inputs.sprinting = false
        inputs.leanDir = 0
    }

    private fun publishHudSnapshot(r: MissionRunner) {
        val ruleText = when {
            r.mission.ruleModule.name == "BOMB_TIMER" && !r.ruleState.bombDisarmed ->
                "DEVICE %02d:%02d".format(r.ruleState.bombTimerSec.toInt() / 60, r.ruleState.bombTimerSec.toInt() % 60)
            r.mission.ruleModule.name == "BACKUP_TIMER" && !r.ruleState.backupCalled ->
                "LOOKOUT %ds".format(r.ruleState.backupTimerSec.toInt())
            r.mission.ruleModule.name == "WITNESS_TRUST" ->
                "TRUST %.0f%%".format(r.ruleState.witnessTrust)
            r.mission.ruleModule.name == "ESCAPE_HELI" ->
                "ROOF HELI %ds".format(r.ruleState.heliEscapeTimerSec.toInt())
            else -> ""
        }
        val medDur = if (r.hasWhitfield) 1.55f else 2.35f
        val snap = HudSnapshot(
            hp = r.playerDamage.hp,
            traumaCap = r.playerDamage.traumaCap,
            bleed = r.playerDamage.bleedPerSec,
            downed = r.playerDamage.downed,
            downedTimerSec = r.playerDamage.downedTimer.toInt(),
            stamina = r.stamina,
            fatigue = r.fatigue,
            stance = r.playerStance,
            weaponName = r.activeWeapon().name,
            magAmmo = r.magAmmo[r.activeSlot],
            reserveAmmo = r.reserveAmmo[r.activeSlot],
            fireMode = r.activeFireMode,
            reloading = r.reloadTimer > 0f,
            grenadeCount = r.grenadeCount,
            medkitsRemaining = r.medkitsRemaining,
            medkitProgress = if (r.medkitProgressSec > 0f) (r.medkitProgressSec / medDur).coerceIn(0f, 1f) else 0f,
            batteryPct = r.equipmentBattery,
            lightOn = r.lightOn,
            laserOn = r.laserOn,
            nvgOn = r.nvgOn,
            thermalOn = r.thermalOn,
            adsBlend = r.adsBlend,
            adsActive = inputs.ads,
            leanDir = inputs.leanDir,
            sprinting = inputs.sprinting,
            promptKey = r.currentPromptKey,
            doorNearby = r.nearbyDoor != null,
            poleCamActive = r.poleCamDoor != null,
            flashBlind = r.flashBlindTimer,
            damageFlash = r.damageFlashTimer,
            damageAngleDeg = r.lastDamageAngleDeg,
            squad = r.squad.map { SquadHudMember(it.profile.id, it.profile.callsign, it.damage.hp, it.damage.downed) },
            activeCommand = r.commandQueue.firstOrNull(),
            subtitles = r.subtitles.toList(),
            objectiveMarkers = glRenderer.latestObjectiveMarkers,
            playerX = r.playerX,
            playerZ = r.playerZ,
            playerFloor = r.playerFloor,
            playerYawDeg = r.playerYawDeg,
            elapsedSec = r.elapsedSec.toInt(),
            ruleStatusText = ruleText,
            negotiationOpen = r.ruleState.negotiationActive,
            negotiationRound = r.ruleState.negotiationRound,
            bombOpen = r.ruleState.bombModalOpen,
            bombTimerSec = r.ruleState.bombTimerSec.toInt()
        )
        _uiState.update { it.copy(hud = snap) }
    }

    private fun handleMissionFinished(summary: DebriefSummary) {
        resetTacticalInputStates()
        val current = _uiState.value.save
        val newRanks = current.missionRanks.toMutableMap()
        newRanks[summary.missionId] = summary.rank
        val unlockedMissions = current.unlockedMissions.toMutableSet()
        if (summary.missionSuccess) {
            MissionsIndex.nextMissionId(summary.missionId)?.let { unlockedMissions.add(it) }
        }
        val newXp = current.operatorXp.toMutableMap()
        val newLvls = current.operatorLevels.toMutableMap()
        val newInjuries = current.operatorInjuryDays.toMutableMap()
        current.selectedSquadIds.forEach { opId ->
            val totalXp = (newXp[opId] ?: 0) + summary.xpEarned
            newXp[opId] = totalXp
            newLvls[opId] = (1 + totalXp / 250).coerceIn(1, 10)
        }
        newInjuries.keys.toList().forEach { k ->
            val rem = (newInjuries[k] ?: 0) - 1
            if (rem <= 0) newInjuries.remove(k) else newInjuries[k] = rem
        }
        activeRunner?.squad?.filter { it.damage.downed }?.forEach {
            newInjuries[it.profile.id] = 2
        }

        val stBefore = _uiState.value
        val isAdminUser = isAdminActive()
        val callsign = stBefore.cloud.profile?.callsign?.ifBlank { current.appearance.customName }
            ?: current.appearance.customName
        val localEntry = LocalScoreEntry(
            id = "loc_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            callsign = callsign,
            missionId = summary.missionId,
            rank = summary.rank,
            score = summary.totalScore,
            elapsedSec = summary.elapsedSec,
            roeMode = stBefore.selectedRoe.name,
            isAdmin = isAdminUser
        )
        val updatedLocalScores = (current.localScores + localEntry)
            .sortedByDescending { it.score }
            .take(50)

        val updatedSave = current.copy(
            careerDay = current.careerDay + 1,
            credits = current.credits + summary.creditsEarned,
            unlockedMissions = unlockedMissions,
            missionRanks = newRanks,
            operatorXp = newXp,
            operatorLevels = newLvls,
            operatorInjuryDays = newInjuries,
            localScores = updatedLocalScores
        )
        saveManager.saveCareer(updatedSave)
        glRenderer.mode = GameMode.DEBRIEF
        _uiState.update {
            val nextLeaderboard = if (it.cloud.isSignedIn && it.cloud.isOnline) {
                it.cloud.leaderboard
            } else {
                localPublicLeaderboard(updatedLocalScores)
            }
            it.copy(
                mode = GameMode.DEBRIEF,
                save = updatedSave,
                hasSave = true,
                debrief = summary,
                showRadialMenu = false,
                showDoorMenu = false,
                showRadioMenu = false,
                showMinimap = false,
                cloud = it.cloud.copy(leaderboard = nextLeaderboard)
            )
        }
        val repo = firebaseRepo
        if (repo != null && stBefore.cloud.isSignedIn) {
            cloudScope.launch {
                repo.syncProgressToCloud(updatedSave)
                repo.submitMissionScore(
                    callsign = callsign,
                    missionId = summary.missionId,
                    rank = summary.rank,
                    score = summary.totalScore,
                    elapsedSec = summary.elapsedSec,
                    roeMode = stBefore.selectedRoe.name,
                    isAdmin = isAdminUser
                )
            }
        }
    }

    fun onAppPaused() {
        val mode = _uiState.value.mode
        if (mode == GameMode.MISSION || mode == GameMode.HQ) {
            _uiState.value = _uiState.value.copy(paused = true)
        }
    }

    fun enterHq(withLoadingScreen: Boolean = true) {
        resetTacticalInputStates()
        val save = _uiState.value.save
        val built = WorldBuilder.build(WorldBuilder.createHqMissionData())
        val r = MissionRunner(
            built = built,
            roeMode = RoeMode.NON_LETHAL,
            loadout = save.loadout,
            appearance = save.appearance,
            squadIds = save.selectedSquadIds,
            operatorLevels = save.operatorLevels,
            crowdDensity = 1f,
            goreLevel = save.options.goreLevel
        )
        activeRunner = r
        glRenderer.runner = r
        _uiState.update {
            it.copy(
                paused = false,
                showCredits = false,
                showOptions = false,
                showRadioMenu = false,
                showToolsDrawer = false,
                debrief = null
            )
        }
        publishHudSnapshot(r)
        if (withLoadingScreen) {
            startStagedLoadingTransition(GameMode.HQ, "load_brief_2", durationMs = 560L)
        } else {
            glRenderer.mode = GameMode.HQ
            _uiState.update { it.copy(mode = GameMode.HQ, loading = LoadingState(active = false, progress = 1f, targetMode = GameMode.HQ)) }
        }
    }

    fun newCareer() {
        val cur = _uiState.value.save
        val fresh = SaveData(
            options = cur.options,
            localScores = cur.localScores
        )
        saveManager.saveCareer(fresh)
        _uiState.value = _uiState.value.copy(save = fresh, hasSave = true)
        enterHq()
    }

    fun continueCareer() {
        enterHq()
    }

    fun openBriefing(missionId: String = _uiState.value.selectedMissionId) {
        _uiState.value = _uiState.value.copy(
            mode = GameMode.BRIEFING,
            selectedMissionId = missionId,
            paused = false,
            errorToastKey = ""
        )
    }

    fun isAdminActive(): Boolean {
        val c = _uiState.value.cloud
        return c.isSignedIn && (
            c.profile?.isAdmin == true ||
                AdminBootstrap.isBootstrappedAdminEmail(c.userEmail, c.emailVerified)
            )
    }

    fun isAdminFullArsenalActive(): Boolean {
        if (!isAdminActive()) return false
        val c = _uiState.value.cloud
        return c.adminFullArsenalOverride || c.profile?.adminFullArsenal == true
    }

    fun isMissionUnlocked(missionId: String): Boolean {
        val st = _uiState.value
        return st.save.options.sandboxArsenal ||
            isAdminFullArsenalActive() ||
            missionId in st.save.unlockedMissions
    }

    fun selectMissionInBriefing(missionId: String) {
        if (!isMissionUnlocked(missionId)) {
            _uiState.update { it.copy(errorToastKey = "err_mission_locked") }
            return
        }
        _uiState.update { it.copy(selectedMissionId = missionId, errorToastKey = "") }
    }

    fun setRoeMode(roe: RoeMode) {
        _uiState.update { it.copy(selectedRoe = roe) }
    }

    fun toggleSquadMember(opId: String) {
        val current = _uiState.value.save.selectedSquadIds.toMutableList()
        if (opId in current) {
            current.remove(opId)
        } else if (current.size < 3) {
            current.add(opId)
        } else {
            current.removeAt(0)
            current.add(opId)
        }
        val updated = _uiState.value.save.copy(selectedSquadIds = current)
        saveManager.saveCareer(updated)
        _uiState.update { it.copy(save = updated, errorToastKey = "") }
        pushSaveIfSignedIn(updated)
    }

    fun launchSelectedMission(withLoadingScreen: Boolean = true) {
        val st = _uiState.value
        val save = st.save
        if (save.selectedSquadIds.size != 3) {
            _uiState.update { it.copy(errorToastKey = "err_squad_count") }
            return
        }
        if (!isMissionUnlocked(st.selectedMissionId)) {
            _uiState.update { it.copy(errorToastKey = "err_mission_locked") }
            return
        }
        val weight = GearDB.computeTotalWeightKg(save.loadout, save.appearance)
        if (weight > 28.0f) {
            _uiState.update { it.copy(errorToastKey = "err_overweight") }
            return
        }
        resetTacticalInputStates()
        val mission = MissionsIndex.find(st.selectedMissionId) ?: MissionsIndex.all.first()
        val built = WorldBuilder.build(mission)
        val r = MissionRunner(
            built = built,
            roeMode = st.selectedRoe,
            loadout = save.loadout,
            appearance = save.appearance,
            squadIds = save.selectedSquadIds,
            operatorLevels = save.operatorLevels,
            crowdDensity = save.options.qualityTier.crowdDensity,
            goreLevel = save.options.goreLevel
        )
        activeRunner = r
        glRenderer.runner = r
        _uiState.update {
            it.copy(
                paused = false,
                errorToastKey = "",
                debrief = null,
                showMinimap = false,
                showRadioMenu = false,
                showToolsDrawer = false
            )
        }
        publishHudSnapshot(r)
        val briefTips = listOf("load_brief_1", "load_brief_2", "load_brief_3", "load_brief_4")
        val tip = briefTips[(MissionsIndex.all.indexOfFirst { it.id == mission.id }.coerceAtLeast(0)) % briefTips.size]
        if (withLoadingScreen) {
            startStagedLoadingTransition(GameMode.MISSION, tip, durationMs = 640L)
        } else {
            glRenderer.mode = GameMode.MISSION
            _uiState.update { it.copy(mode = GameMode.MISSION, loading = LoadingState(active = false, progress = 1f, targetMode = GameMode.MISSION)) }
        }
    }

    fun openArmoryStudio(fromMainMenu: Boolean = false) {
        studioReturnMode = if (fromMainMenu) GameMode.MAIN_MENU else GameMode.HQ
        val lo = _uiState.value.save.loadout
        glRenderer.previewLoadout = lo
        glRenderer.previewAppearance = _uiState.value.save.appearance
        glRenderer.previewTuning = lo.weaponTunings[lo.primaryId] ?: WeaponTuning()
        glRenderer.armoryInspectOperator = false
        glRenderer.mode = GameMode.ARMORY_STUDIO
        _uiState.value = _uiState.value.copy(
            mode = GameMode.ARMORY_STUDIO,
            paused = false,
            armoryInspectOperator = false
        )
    }

    fun setArmoryInspectOperator(inspectOperator: Boolean) {
        glRenderer.armoryInspectOperator = inspectOperator
        _uiState.update { it.copy(armoryInspectOperator = inspectOperator) }
    }

    fun openOperatorStudio() {
        studioReturnMode = GameMode.HQ
        glRenderer.previewAppearance = _uiState.value.save.appearance
        glRenderer.mode = GameMode.OPERATOR_STUDIO
        _uiState.value = _uiState.value.copy(mode = GameMode.OPERATOR_STUDIO, paused = false)
    }

    fun closeStudioToHq() {
        if (studioReturnMode == GameMode.MAIN_MENU) {
            returnToMainMenu()
            return
        }
        if (activeRunner == null) {
            enterHq()
        } else {
            glRenderer.mode = GameMode.HQ
            _uiState.value = _uiState.value.copy(mode = GameMode.HQ, errorToastKey = "")
        }
    }

    fun setArmoryPreset(preset: ArmoryPreset) {
        when (preset) {
            ArmoryPreset.FULL -> glRenderer.armoryCam.animateTo(32f, 12f, 1.0f, 0f, 0f)
            ArmoryPreset.MUZZLE -> glRenderer.armoryCam.animateTo(68f, 8f, 1.65f, -0.22f, 0.03f)
            ArmoryPreset.RECEIVER -> glRenderer.armoryCam.animateTo(90f, 6f, 1.75f, 0f, 0.02f)
            ArmoryPreset.OPTIC -> glRenderer.armoryCam.animateTo(55f, 22f, 1.85f, 0f, 0.08f)
            ArmoryPreset.MAGAZINE -> glRenderer.armoryCam.animateTo(75f, -15f, 1.65f, -0.02f, -0.10f)
        }
    }

    fun setOperatorPreset(preset: OperatorPreset) {
        when (preset) {
            OperatorPreset.FULL_BODY -> glRenderer.operatorCam.animateTo(18f, 10f, 1.0f, 0f, 0f)
            OperatorPreset.HEAD -> glRenderer.operatorCam.animateTo(22f, 14f, 2.3f, 0f, 0.65f)
            OperatorPreset.FACE -> glRenderer.operatorCam.animateTo(0f, 5f, 2.7f, 0f, 0.68f)
            OperatorPreset.TORSO -> glRenderer.operatorCam.animateTo(26f, 10f, 1.7f, 0f, 0.25f)
            OperatorPreset.LEGS -> glRenderer.operatorCam.animateTo(30f, -8f, 1.6f, 0f, -0.45f)
            OperatorPreset.WEAPON -> glRenderer.operatorCam.animateTo(-38f, 12f, 1.85f, 0.1f, 0.2f)
        }
    }

    fun isItemUnlocked(itemId: String): Boolean {
        val st = _uiState.value
        return st.save.options.sandboxArsenal ||
            isAdminFullArsenalActive() ||
            itemId in st.save.unlockedItems
    }

    fun buyOrEquipItem(itemId: String, price: Int, onEquip: (SaveData) -> SaveData) {
        val save = _uiState.value.save
        if (!isItemUnlocked(itemId)) {
            if (save.credits < price) {
                _uiState.update { it.copy(errorToastKey = "err_insufficient_credits") }
                return
            }
            val bought = save.copy(credits = save.credits - price, unlockedItems = save.unlockedItems + itemId)
            val equipped = onEquip(bought)
            commitSaveAndPreviews(equipped)
        } else {
            commitSaveAndPreviews(onEquip(save))
        }
    }

    fun equipPrimaryAttachment(attachId: String) {
        val attach = CatalogDB.findAttachment(attachId) ?: return
        val save = _uiState.value.save
        if (!CatalogDB.isAttachmentCompatible(save.loadout.primaryId, attachId)) {
            _uiState.update { it.copy(errorToastKey = "err_incompatible_attach") }
            return
        }
        buyOrEquipItem(attachId, attach.price) { s ->
            val map = s.loadout.primaryAttachments.toMutableMap()
            val slotKey = attach.slot.name.lowercase()
            if (map[slotKey] == attachId) map.remove(slotKey) else map[slotKey] = attachId
            s.copy(loadout = s.loadout.copy(primaryAttachments = map))
        }
    }

    fun updateWeaponTuning(weaponId: String, tuning: WeaponTuning) {
        val save = _uiState.value.save
        val nextMap = save.loadout.weaponTunings.toMutableMap()
        nextMap[weaponId] = tuning.copy(
            opticRailOffset = tuning.opticRailOffset.coerceIn(-0.05f, 0.05f),
            opticZoomTrim = tuning.opticZoomTrim.coerceIn(0.85f, 1.15f),
            stockPullOffset = tuning.stockPullOffset.coerceIn(-0.04f, 0.04f),
            gasRecoilBias = tuning.gasRecoilBias.coerceIn(0.80f, 1.20f)
        )
        val updated = save.copy(loadout = save.loadout.copy(weaponTunings = nextMap))
        commitSaveAndPreviews(updated)
    }

    fun updateAppearance(transform: (OperatorAppearance) -> OperatorAppearance) {
        val save = _uiState.value.save
        val updated = save.copy(appearance = transform(save.appearance))
        commitSaveAndPreviews(updated)
    }

    private fun commitSaveAndPreviews(updated: SaveData) {
        saveManager.saveCareer(updated)
        glRenderer.previewLoadout = updated.loadout
        glRenderer.previewAppearance = updated.appearance
        glRenderer.previewTuning = updated.loadout.weaponTunings[updated.loadout.primaryId] ?: WeaponTuning()
        _uiState.update { it.copy(save = updated, hasSave = true, errorToastKey = "") }
        pushSaveIfSignedIn(updated)
    }

    fun updateOptions(newOpts: GameOptions) {
        val prevTier = _uiState.value.save.options.qualityTier
        I18n.setLanguage(newOpts.language)
        AudioSynth.updateSettings(newOpts)
        glRenderer.qualityTier = newOpts.qualityTier
        glRenderer.autoAdjustQuality = newOpts.autoAdjustQuality
        glRenderer.bodyCamEnabled = newOpts.bodyCamEnabled
        if (newOpts.qualityTier != prevTier) {
            glRenderer.prewarmTextures()
        }
        glRenderer.fovDeg = newOpts.fov
        glRenderer.reduceMotion = newOpts.reduceMotion
        glRenderer.reduceFlashing = newOpts.reduceFlashing
        glRenderer.motionBlurEnabled = newOpts.motionBlurEnabled && !newOpts.reduceMotion
        activeRunner?.goreLevel = newOpts.goreLevel
        val updated = _uiState.value.save.copy(options = newOpts)
        saveManager.saveCareer(updated)
        _uiState.update { it.copy(save = updated) }
    }

    fun setGoreLevel(level: GoreLevel) {
        updateOptions(_uiState.value.save.options.copy(goreLevel = level))
    }

    fun setAutoAdjustQuality(enabled: Boolean) {
        updateOptions(_uiState.value.save.options.copy(autoAdjustQuality = enabled))
    }

    fun toggleBodyCam() {
        val cur = _uiState.value.save.options
        updateOptions(cur.copy(bodyCamEnabled = !cur.bodyCamEnabled))
    }

    fun switchLanguage(lang: AppLanguage) {
        updateOptions(_uiState.value.save.options.copy(language = lang))
    }

    // HUD & Input Actions (ADS / Lean / Sprint support tap-to-toggle + hold options cleanly)
    fun setFireHeld(held: Boolean) {
        fireHeld = held
        if (held) activeRunner?.firePlayerWeapon()
    }

    fun setAds(ads: Boolean) { inputs.ads = ads }
    fun toggleAds() { inputs.ads = !inputs.ads }
    fun setSprinting(spr: Boolean) {
        inputs.sprinting = spr
        if (spr) inputs.leanDir = 0
    }
    fun toggleSprinting() {
        inputs.sprinting = !inputs.sprinting
        if (inputs.sprinting) inputs.leanDir = 0
    }
    fun setLean(dir: Int) {
        inputs.leanDir = dir
        if (dir != 0) inputs.sprinting = false
    }
    fun toggleLean(dir: Int) {
        inputs.leanDir = if (inputs.leanDir == dir) 0 else dir
        if (inputs.leanDir != 0) inputs.sprinting = false
    }
    fun setMoveVector(fwd: Float, right: Float) { inputs.moveForward = fwd; inputs.moveRight = right }
    fun addLookDelta(dyaw: Float, dpitch: Float) {
        val opt = _uiState.value.save.options
        val scale = opt.touchSens * opt.lookSens * (if (inputs.ads) opt.adsMult else 1f)
        inputs.yawDelta += dyaw * scale
        inputs.pitchDelta += (if (opt.invertY) -dpitch else dpitch) * scale
    }

    fun useMedkit() {
        val r = activeRunner ?: return
        r.startMedkit()
        publishHudSnapshot(r)
    }

    fun setShowRadioMenu(v: Boolean) {
        _uiState.update { it.copy(showRadioMenu = v, showRadialMenu = false, showDoorMenu = false) }
    }

    fun reportToToc(kind: String) {
        val r = activeRunner ?: return
        r.reportToToc(kind)
        _uiState.update { it.copy(showRadioMenu = false) }
        publishHudSnapshot(r)
    }

    fun triggerInteract() {
        val r = activeRunner ?: return
        if (r.nearbyDoor != null && _uiState.value.hud.promptKey == "prompt_interact_door" && !_uiState.value.showDoorMenu) {
            val action = r.interactNearest()
            if (action == null) {
                publishHudSnapshot(r)
                return
            }
            when (action) {
                "BRIEFING" -> openBriefing()
                "ARMORY" -> openArmoryStudio()
                "LOCKERS", "ROSTER" -> openOperatorStudio()
                else -> publishHudSnapshot(r)
            }
            return
        }
        val action = r.interactNearest() ?: run {
            publishHudSnapshot(r)
            return
        }
        when (action) {
            "BRIEFING" -> openBriefing()
            "ARMORY" -> openArmoryStudio()
            "LOCKERS", "ROSTER" -> openOperatorStudio()
            else -> publishHudSnapshot(r)
        }
    }

    fun submitNegotiationChoice(opt: NegotiationOption) {
        val r = activeRunner ?: return
        val (_, good) = r.ruleState.applyNegotiationChoice(opt, r.hasCarvajal)
        if (r.ruleState.negotiationCompleted) {
            r.built.doors.filter { it.barricaded }.forEach { it.barricaded = false; it.locked = false }
            if (good) {
                r.suspects.firstOrNull()?.trySurrender(flanked = true, carvajalBonus = true)
            }
        }
        publishHudSnapshot(r)
    }

    fun cutBombWire(wireIdx: Int) {
        val r = activeRunner ?: return
        r.ruleState.bombModalOpen = false
        if (wireIdx == r.ruleState.bombCorrectWire || r.hasWiper) {
            r.ruleState.bombDisarmed = true
            AudioSynth.playSfx(SoundEffectId.ZIP_CUFF)
        } else {
            r.ruleState.bombTimerSec = (r.ruleState.bombTimerSec - 120f).coerceAtLeast(1f)
            AudioSynth.playSfx(SoundEffectId.DOOR_BREACH)
        }
        publishHudSnapshot(r)
    }

    fun issueSquadCommand(cmd: SquadCommandType) {
        activeRunner?.issueCommand(cmd)
        _uiState.value = _uiState.value.copy(showRadialMenu = false)
    }

    fun executeDoorAction(action: String) {
        activeRunner?.executeDoorAction(action)
        _uiState.value = _uiState.value.copy(showDoorMenu = false)
        activeRunner?.let { publishHudSnapshot(it) }
    }

    fun togglePaused() { _uiState.update { it.copy(paused = !it.paused) } }
    fun setShowOptions(v: Boolean) { _uiState.update { it.copy(showOptions = v) } }
    fun setShowCredits(v: Boolean) { _uiState.update { it.copy(showCredits = v) } }
    fun setShowMinimap(v: Boolean) { _uiState.update { it.copy(showMinimap = v) } }
    fun setExpandedHud(v: Boolean) { _uiState.update { it.copy(expandedHud = v) } }
    fun setShowRadialMenu(v: Boolean) { _uiState.update { it.copy(showRadialMenu = v, showRadioMenu = false) } }
    fun setShowDoorMenu(v: Boolean) { _uiState.update { it.copy(showDoorMenu = v, showRadioMenu = false) } }
    fun setShowToolsDrawer(v: Boolean) { _uiState.update { it.copy(showToolsDrawer = v) } }
    fun setShowTouchEditor(v: Boolean) { _uiState.update { it.copy(showTouchEditor = v) } }
    fun clearErrorToast() { _uiState.update { it.copy(errorToastKey = "", noticeBanner = "") } }

    fun updateHudLayout(newLayout: Map<String, HudButtonLayout>) {
        saveManager.saveHudLayout(newLayout)
        _uiState.update { it.copy(hudLayout = newLayout) }
    }

    fun returnToMainMenu() {
        resetTacticalInputStates()
        activeRunner = null
        glRenderer.runner = null
        glRenderer.mode = GameMode.MAIN_MENU
        _uiState.update { it.copy(mode = GameMode.MAIN_MENU, paused = false, showRadioMenu = false, debrief = null) }
    }

    // Cloud Sync, Leaderboard & Google OAuth Admin
    private fun LocalScoreEntry.toScoreDoc(): MissionScoreDoc = MissionScoreDoc(
        id = id,
        userId = "local_player",
        callsign = callsign,
        missionId = missionId,
        rank = rank,
        score = score.toLong(),
        elapsedSec = elapsedSec.toLong(),
        roeMode = roeMode,
        isAdmin = isAdmin
    )

    private fun localPublicLeaderboard(scores: List<LocalScoreEntry>): List<MissionScoreDoc> =
        scores.filter { !it.isAdmin }
            .sortedByDescending { it.score }
            .take(30)
            .map { it.toScoreDoc() }

    private fun pushSaveIfSignedIn(updated: SaveData) {
        val repo = firebaseRepo ?: return
        if (!_uiState.value.cloud.isSignedIn) return
        cloudScope.launch {
            repo.syncProgressToCloud(updated)
        }
    }

    fun initCloudServicesAsync(appContext: Context) {
        cloudScope.launch {
            if (firebaseRepo == null) {
                firebaseRepo = runCatching { FirebaseRepository(appContext) }.getOrNull()
            }
            val cm = runCatching { CredentialManager.create(appContext) }.getOrNull()
            if (cm != null) {
                attemptStartupSignIn(appContext, cm)
            }
        }
    }

    fun attemptStartupSignIn(context: Context, credentialManager: CredentialManager) {
        val repo = firebaseRepo ?: return
        repo.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = cloudScope,
            onAuthSuccess = { user -> onFirebaseAuthenticated(user) },
            onUnauthenticated = {
                _uiState.update {
                    it.copy(cloud = it.cloud.copy(isOnline = false, isSignedIn = false, isBusy = false, emailVerified = false))
                }
            }
        )
    }

    fun signInWithGoogle(context: Context, credentialManager: CredentialManager) {
        val repo = firebaseRepo
            ?: runCatching { FirebaseRepository(context.applicationContext) }.getOrNull()?.also { firebaseRepo = it }
            ?: return
        _uiState.update { it.copy(cloud = it.cloud.copy(isBusy = true)) }
        repo.signInWithGoogleInteractive(
            context = context,
            credentialManager = credentialManager,
            scope = cloudScope,
            onAuthSuccess = { user -> onFirebaseAuthenticated(user) },
            onAuthError = { msg ->
                _uiState.update {
                    it.copy(
                        cloud = it.cloud.copy(isBusy = false),
                        noticeBanner = msg
                    )
                }
            },
            onAuthCancelled = {
                _uiState.update { it.copy(cloud = it.cloud.copy(isBusy = false)) }
            }
        )
    }

    fun signOut(credentialManager: CredentialManager) {
        val repo = firebaseRepo ?: return
        profileJob?.cancel()
        leaderboardJob?.cancel()
        repo.signOut(credentialManager, cloudScope) {
            _uiState.update { st ->
                st.copy(
                    cloud = CloudUiState(
                        showLeaderboard = st.cloud.showLeaderboard,
                        leaderboard = localPublicLeaderboard(st.save.localScores)
                    )
                )
            }
        }
    }

    private fun onFirebaseAuthenticated(user: FirebaseUser) {
        val repo = firebaseRepo ?: return
        profileJob?.cancel()
        leaderboardJob?.cancel()
        cloudScope.launch {
            val localSave = _uiState.value.save
            val profileRes = repo.ensureUserProfile(user, localSave.appearance.customName)
            val profile = profileRes.getOrNull()

            profileJob = cloudScope.launch {
                repo.observeUserProfile(user.uid)
                    .catch { }
                    .collect { observed ->
                        _uiState.update { st ->
                            st.copy(
                                cloud = st.cloud.copy(
                                    profile = observed ?: st.cloud.profile,
                                    adminFullArsenalOverride = observed?.adminFullArsenal ?: st.cloud.adminFullArsenalOverride
                                )
                            )
                        }
                    }
            }

            leaderboardJob = cloudScope.launch {
                repo.observePublicLeaderboard()
                    .catch { }
                    .collect { scores ->
                        _uiState.update { st ->
                            st.copy(cloud = st.cloud.copy(leaderboard = scores))
                        }
                    }
            }

            val cloudSaveRes = repo.loadProgressFromCloud(localSave)
            val cloudSave = cloudSaveRes.getOrNull()
            if (cloudSave != null) {
                val merged = if (localSave.careerDay > cloudSave.careerDay) {
                    localSave.copy(
                        unlockedItems = localSave.unlockedItems + cloudSave.unlockedItems,
                        unlockedMissions = localSave.unlockedMissions + cloudSave.unlockedMissions
                    )
                } else {
                    cloudSave.copy(
                        unlockedItems = cloudSave.unlockedItems + localSave.unlockedItems,
                        unlockedMissions = cloudSave.unlockedMissions + localSave.unlockedMissions,
                        options = localSave.options,
                        localScores = localSave.localScores
                    )
                }
                saveManager.saveCareer(merged)
                glRenderer.previewLoadout = merged.loadout
                glRenderer.previewAppearance = merged.appearance
                glRenderer.previewTuning = merged.loadout.weaponTunings[merged.loadout.primaryId] ?: WeaponTuning()
                _uiState.update { st ->
                    st.copy(save = merged, hasSave = true)
                }
                if (localSave.careerDay > cloudSave.careerDay) {
                    repo.syncProgressToCloud(merged)
                }
            } else {
                repo.syncProgressToCloud(localSave)
            }

            _uiState.update { st ->
                st.copy(
                    cloud = st.cloud.copy(
                        isOnline = profileRes.isSuccess,
                        isSignedIn = true,
                        isBusy = false,
                        userEmail = user.email ?: "",
                        emailVerified = user.isEmailVerified,
                        adminFullArsenalOverride = profile?.adminFullArsenal ?: false,
                        profile = profile ?: st.cloud.profile
                    )
                )
            }
        }
    }

    fun syncNow() {
        val repo = firebaseRepo ?: return
        if (!_uiState.value.cloud.isSignedIn) return
        _uiState.update { it.copy(cloud = it.cloud.copy(isBusy = true)) }
        cloudScope.launch {
            val res = repo.syncProgressToCloud(_uiState.value.save)
            _uiState.update { st ->
                st.copy(
                    cloud = st.cloud.copy(isBusy = false, isOnline = res.isSuccess),
                    noticeBanner = if (res.isSuccess) I18n.t("cloud_online_banner") else I18n.t("cloud_offline_banner")
                )
            }
        }
    }

    fun openLeaderboard(show: Boolean) {
        _uiState.update { st ->
            val nextBoard = if (st.cloud.isSignedIn && st.cloud.isOnline) {
                st.cloud.leaderboard
            } else {
                localPublicLeaderboard(st.save.localScores)
            }
            st.copy(cloud = st.cloud.copy(showLeaderboard = show, leaderboard = nextBoard))
        }
    }

    fun openAdminPanel(show: Boolean) {
        if (show && !isAdminActive()) return
        _uiState.update { it.copy(cloud = it.cloud.copy(showAdminPanel = show, adminActionStatus = "")) }
        if (show) refreshAdminData()
    }

    fun refreshAdminData() {
        if (!isAdminActive()) return
        val cur = _uiState.value
        val repo = firebaseRepo ?: return
        _uiState.update { it.copy(cloud = it.cloud.copy(isBusy = true)) }
        cloudScope.launch {
            val users = repo.adminFetchAllUsers().getOrDefault(emptyList())
            val scores = repo.adminFetchAllScores().getOrDefault(emptyList())
            _uiState.update { st ->
                val mergedScores = (st.save.localScores.map { it.toScoreDoc() } + scores)
                    .distinctBy { it.id }
                    .sortedByDescending { it.score }
                st.copy(cloud = st.cloud.copy(isBusy = false, adminUsers = users, adminScores = mergedScores))
            }
        }
    }

    fun toggleAdminFullArsenal(enabled: Boolean) {
        if (!isAdminActive()) return
        _uiState.update { st ->
            val curProfile = st.cloud.profile
            st.copy(
                cloud = st.cloud.copy(
                    adminFullArsenalOverride = enabled,
                    profile = curProfile?.copy(adminFullArsenal = enabled),
                    adminActionStatus = I18n.t("admin_action_done")
                )
            )
        }
        val repo = firebaseRepo ?: return
        cloudScope.launch {
            repo.setAdminFullArsenal(enabled)
        }
    }

    fun adminResetUserProgress(targetUid: String) {
        if (!isAdminActive()) return
        val repo = firebaseRepo ?: return
        cloudScope.launch {
            val res = repo.adminResetPlayerProgress(targetUid)
            if (res.isSuccess) {
                _uiState.update { st ->
                    st.copy(cloud = st.cloud.copy(adminActionStatus = I18n.t("admin_action_done")))
                }
                refreshAdminData()
            }
        }
    }

    fun adminDeleteScore(scoreId: String) {
        if (!isAdminActive()) return
        val cur = _uiState.value
        val updatedScores = cur.save.localScores.filterNot { it.id == scoreId }
        val updatedSave = cur.save.copy(localScores = updatedScores)
        saveManager.saveCareer(updatedSave)
        _uiState.update { st ->
            st.copy(
                save = updatedSave,
                cloud = st.cloud.copy(
                    adminScores = st.cloud.adminScores.filterNot { it.id == scoreId },
                    leaderboard = if (st.cloud.isSignedIn && st.cloud.isOnline) {
                        st.cloud.leaderboard.filterNot { it.id == scoreId }
                    } else {
                        localPublicLeaderboard(updatedScores)
                    },
                    adminActionStatus = I18n.t("admin_action_done")
                )
            )
        }
        val repo = firebaseRepo
        if (repo != null && cur.cloud.isSignedIn) {
            cloudScope.launch {
                repo.adminDeleteScore(scoreId)
            }
        }
    }
}
