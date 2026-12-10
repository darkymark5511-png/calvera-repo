package com.example.ui

import android.opengl.GLSurfaceView
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.GameMode
import com.example.game.GameEngine

@Composable
fun CalveraApp(
    engine: GameEngine,
    onQuitApp: () -> Unit
) {
    val state by engine.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val credentialManager by remember(context) {
        lazy(LazyThreadSafetyMode.NONE) { CredentialManager.create(context) }
    }

    BackHandler(
        enabled = (state.mode != GameMode.MAIN_MENU && state.mode != GameMode.LOADING) ||
            state.showOptions ||
            state.showCredits ||
            state.showTouchEditor ||
            state.showInterrogationModal ||
            state.cloud.showLeaderboard ||
            state.cloud.showAdminPanel
    ) {
        when {
            state.cloud.showAdminPanel -> engine.openAdminPanel(false)
            state.cloud.showLeaderboard -> engine.openLeaderboard(false)
            state.showInterrogationModal -> engine.closeInterrogationModal()
            state.showTouchEditor -> engine.setShowTouchEditor(false)
            state.showOptions -> engine.setShowOptions(false)
            state.showCredits -> engine.setShowCredits(false)
            state.mode == GameMode.BRIEFING -> engine.returnFromBriefing()
            state.mode == GameMode.ARMORY_STUDIO || state.mode == GameMode.OPERATOR_STUDIO || state.mode == GameMode.MISSION_SELECT -> engine.closeStudioToHq()
            state.mode == GameMode.HQ || state.mode == GameMode.MISSION -> engine.togglePaused()
            state.mode == GameMode.DEBRIEF -> engine.enterHq()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                handleDesktopKeyEvent(ev.nativeKeyEvent, ev.type == KeyEventType.KeyDown, ev.key, engine, state.mode)
            }
    ) {
        // Real-time OpenGL ES 3.0 3D Surface
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    preserveEGLContextOnPause = true
                    setRenderer(engine.glRenderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        when (state.mode) {
            GameMode.LOADING -> LoadingOverlay(state = state)
            GameMode.MAIN_MENU -> MainMenuOverlay(
                state = state,
                onContinue = { engine.continueCareer() },
                onOpenMissionSelect = { engine.openMissionSelect(fromMainMenu = true) },
                onLaunchTutorial = { engine.launchTutorial() },
                onNewCareer = { engine.newCareer() },
                onEnterHq = { engine.enterHq() },
                onOpenArmory = { engine.openArmoryStudio(fromMainMenu = true) },
                onOpenLeaderboard = { engine.openLeaderboard(true) },
                onOpenOptions = { engine.setShowOptions(true) },
                onOpenCredits = { engine.setShowCredits(true) },
                onCloseCredits = { engine.setShowCredits(false) },
                onSignInGoogle = { engine.signInWithGoogle(context, credentialManager) },
                onSignOutGoogle = { engine.signOut(credentialManager) },
                onOpenAdminPanel = { engine.openAdminPanel(true) },
                onSwitchLang = { engine.switchLanguage(it) },
                onQuit = onQuitApp
            )
            GameMode.HQ, GameMode.MISSION -> MultiTouchHud(state = state, engine = engine)
            GameMode.MISSION_SELECT -> MissionSelectScreen(state = state, engine = engine)
            GameMode.ARMORY_STUDIO -> ArmoryStudioOverlay(state = state, engine = engine)
            GameMode.OPERATOR_STUDIO -> OperatorStudioOverlay(state = state, engine = engine)
            GameMode.BRIEFING -> BriefingScreen(state = state, engine = engine)
            GameMode.DEBRIEF -> DebriefScreen(state = state, engine = engine)
        }

        if (state.hud.negotiationOpen) {
            NegotiationModal(
                round = state.hud.negotiationRound,
                hasCarvajal = engine.activeRunner?.hasCarvajal == true,
                onSelect = { engine.submitNegotiationChoice(it) }
            )
        }
        if (state.hud.bombOpen) {
            BombModal(
                timerSec = state.hud.bombTimerSec,
                onCutWire = { engine.cutBombWire(it) }
            )
        }
        if (state.showInterrogationModal) {
            InterrogationModal(
                state = state,
                engine = engine
            )
        }

        if (state.paused && (state.mode == GameMode.HQ || state.mode == GameMode.MISSION)) {
            PauseScreen(state = state, engine = engine)
        }

        if (state.showOptions) {
            OptionsScreen(
                options = state.save.options,
                cloud = state.cloud,
                onUpdate = { engine.updateOptions(it) },
                onOpenTouchEditor = { engine.setShowTouchEditor(true) },
                onSignInGoogle = { engine.signInWithGoogle(context, credentialManager) },
                onSignOut = { engine.signOut(credentialManager) },
                onSyncNow = { engine.syncNow() },
                onOpenAdminPanel = { engine.openAdminPanel(true) },
                onClose = { engine.setShowOptions(false) }
            )
        }

        if (state.showTouchEditor) {
            TouchLayoutEditor(
                initialLayout = state.hudLayout,
                onSave = { engine.updateHudLayout(it) },
                onClose = { engine.setShowTouchEditor(false) }
            )
        }

        if (state.cloud.showLeaderboard) {
            LeaderboardModal(
                cloud = state.cloud,
                onClose = { engine.openLeaderboard(false) }
            )
        }

        if (state.cloud.showAdminPanel && engine.isAdminActive()) {
            AdminPanelModal(
                fullArsenal = engine.isAdminFullArsenalActive(),
                cloud = state.cloud,
                onToggleFullArsenal = { engine.toggleAdminFullArsenal(it) },
                onResetProgress = { engine.adminResetUserProgress(it) },
                onDeleteScore = { engine.adminDeleteScore(it) },
                onRefresh = { engine.refreshAdminData() },
                onLogout = {
                    engine.signOut(credentialManager)
                    engine.openAdminPanel(false)
                },
                onClose = { engine.openAdminPanel(false) }
            )
        }
    }
}

private fun handleDesktopKeyEvent(
    native: KeyEvent,
    isDown: Boolean,
    key: Key,
    engine: GameEngine,
    mode: GameMode
): Boolean {
    if (mode != GameMode.HQ && mode != GameMode.MISSION) return false
    when (key) {
        Key.W -> engine.inputs.moveForward = if (isDown) 1f else 0f
        Key.S -> engine.inputs.moveForward = if (isDown) -1f else 0f
        Key.A -> engine.inputs.moveRight = if (isDown) -1f else 0f
        Key.D -> engine.inputs.moveRight = if (isDown) 1f else 0f
        Key.Q -> if (isDown && native.repeatCount == 0) engine.toggleLean(-1)
        Key.E -> if (isDown && native.repeatCount == 0) engine.toggleLean(1)
        Key.ShiftLeft -> if (isDown && native.repeatCount == 0) engine.toggleSprinting()
        Key.C, Key.CtrlLeft -> if (isDown && native.repeatCount == 0) engine.activeRunner?.toggleCrouch()
        Key.Z -> if (isDown && native.repeatCount == 0) engine.activeRunner?.toggleProne()
        Key.R -> if (isDown && native.repeatCount == 0) engine.activeRunner?.startReload()
        Key.H -> if (isDown && native.repeatCount == 0) engine.useMedkit()
        Key.B -> if (isDown && native.repeatCount == 0) engine.setShowRadioMenu(!engine.uiState.value.showRadioMenu)
        Key.F -> if (isDown && native.repeatCount == 0) engine.triggerInteract()
        Key.G -> if (isDown && native.repeatCount == 0) engine.activeRunner?.throwGrenade()
        Key.N -> if (isDown && native.repeatCount == 0) engine.activeRunner?.let { it.nvgOn = !it.nvgOn }
        Key.L -> if (isDown && native.repeatCount == 0) engine.activeRunner?.let { it.lightOn = !it.lightOn }
        Key.V -> if (isDown && native.repeatCount == 0) engine.activeRunner?.let { it.laserOn = !it.laserOn }
        Key.Tab -> if (isDown && native.repeatCount == 0) engine.setShowRadialMenu(!engine.uiState.value.showRadialMenu)
        Key.X -> if (isDown && native.repeatCount == 0) engine.setShowDoorMenu(!engine.uiState.value.showDoorMenu)
        Key.M -> if (isDown && native.repeatCount == 0) engine.setShowMinimap(!engine.uiState.value.showMinimap)
        Key.Escape -> if (isDown && native.repeatCount == 0) engine.togglePaused()
        else -> return false
    }
    return true
}
