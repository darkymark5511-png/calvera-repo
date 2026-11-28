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
    val credentialManager = remember(context) { CredentialManager.create(context) }

    BackHandler(
        enabled = state.mode != GameMode.MAIN_MENU ||
            state.showOptions ||
            state.showCredits ||
            state.showTouchEditor ||
            state.cloud.showLeaderboard ||
            state.cloud.showAdminPanel ||
            state.cloud.showAdminAuthModal
    ) {
        when {
            state.cloud.showAdminAuthModal -> engine.openAdminAuthModal(false)
            state.cloud.showAdminPanel -> engine.openAdminPanel(false)
            state.cloud.showLeaderboard -> engine.openLeaderboard(false)
            state.showTouchEditor -> engine.setShowTouchEditor(false)
            state.showOptions -> engine.setShowOptions(false)
            state.showCredits -> engine.setShowCredits(false)
            state.mode == GameMode.ARMORY_STUDIO || state.mode == GameMode.OPERATOR_STUDIO || state.mode == GameMode.BRIEFING -> engine.closeStudioToHq()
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
                    setRenderer(engine.glRenderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        when (state.mode) {
            GameMode.MAIN_MENU -> MainMenuOverlay(
                state = state,
                onContinue = { engine.continueCareer() },
                onNewCareer = { engine.newCareer() },
                onEnterHq = { engine.enterHq() },
                onOpenLeaderboard = { engine.openLeaderboard(true) },
                onOpenOptions = { engine.setShowOptions(true) },
                onOpenCredits = { engine.setShowCredits(true) },
                onCloseCredits = { engine.setShowCredits(false) },
                onOpenAdminAuth = { engine.openAdminAuthModal(true) },
                onOpenAdminPanel = { engine.openAdminPanel(true) },
                onLogoutAdmin = { engine.logoutLocalAdmin() },
                onSwitchLang = { engine.switchLanguage(it) },
                onQuit = onQuitApp
            )
            GameMode.HQ, GameMode.MISSION -> MultiTouchHud(state = state, engine = engine)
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

        if (state.paused && (state.mode == GameMode.HQ || state.mode == GameMode.MISSION)) {
            PauseScreen(state = state, engine = engine)
        }

        if (state.showOptions) {
            OptionsScreen(
                options = state.save.options,
                cloud = state.cloud,
                onUpdate = { engine.updateOptions(it) },
                onOpenTouchEditor = { engine.setShowTouchEditor(true) },
                onOpenAdminAuth = { engine.openAdminAuthModal(true) },
                onLogoutAdmin = { engine.logoutLocalAdmin() },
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

        if (state.cloud.showAdminAuthModal) {
            AdminAuthModal(
                hasAccount = state.cloud.hasLocalAdminAccount,
                isBusy = state.cloud.isBusy,
                errorKey = state.cloud.adminAuthErrorKey,
                onCreateAdmin = { user, pass, confirm -> engine.createLocalAdmin(user, pass, confirm) },
                onLoginAdmin = { user, pass -> engine.loginLocalAdmin(user, pass) },
                onClose = { engine.openAdminAuthModal(false) }
            )
        }

        if (state.cloud.showAdminPanel && (state.cloud.localAdminSignedIn || state.cloud.profile?.isAdmin == true)) {
            AdminPanelModal(
                fullArsenal = (state.cloud.localAdminSignedIn && state.save.localAdminFullArsenal) || (state.cloud.profile?.adminFullArsenal == true),
                cloud = state.cloud,
                onToggleFullArsenal = { engine.toggleAdminFullArsenal(it) },
                onResetProgress = { engine.adminResetUserProgress(it) },
                onDeleteScore = { engine.adminDeleteScore(it) },
                onRefresh = { engine.refreshAdminData() },
                onLogout = { engine.logoutLocalAdmin() },
                onClose = { engine.openAdminPanel(false) }
            )
        }

        if (state.cloud.profile?.isAdmin == true && state.cloud.profile?.mustChangePassword == true) {
            AdminPasscodeSetupModal(
                email = state.cloud.userEmail,
                isBusy = state.cloud.isBusy,
                onSavePasscode = { engine.completeAdminPasscodeSetup(it) }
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
        Key.Q -> engine.setLean(if (isDown) -1 else 0)
        Key.E -> engine.setLean(if (isDown) 1 else 0)
        Key.C, Key.CtrlLeft -> if (isDown && native.repeatCount == 0) engine.activeRunner?.toggleCrouch()
        Key.Z -> if (isDown && native.repeatCount == 0) engine.activeRunner?.toggleProne()
        Key.R -> if (isDown && native.repeatCount == 0) engine.activeRunner?.startReload()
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
