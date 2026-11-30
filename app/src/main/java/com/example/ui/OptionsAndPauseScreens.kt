package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.GameMode
import com.example.core.GameOptions
import com.example.core.GoreLevel
import com.example.core.I18n
import com.example.core.QualityTier
import com.example.firebase.AdminBootstrap
import com.example.game.CloudUiState
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun OptionsScreen(
    options: GameOptions,
    cloud: CloudUiState,
    onUpdate: (GameOptions) -> Unit,
    onOpenTouchEditor: () -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onClose: () -> Unit
) {
    var confirmSandbox by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark.copy(alpha = 0.92f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .background(SurfaceDark)
                .border(1.dp, BorderSlate)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(I18n.t("opt_title"), style = MaterialTheme.typography.headlineMedium, color = AmberAccent)
                Box(
                    modifier = Modifier
                        .background(AmberAccent)
                        .clickable { onClose() }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("options_close_btn")
                ) {
                    Text(I18n.t("close"), style = MaterialTheme.typography.labelLarge, color = BgDark)
                }
            }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    SectionLabel(I18n.t("opt_language"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            OptionChip(lang.label, options.language == lang, "opt_lang_${lang.code}") {
                                onUpdate(options.copy(language = lang))
                            }
                        }
                    }
                }
                item {
                    SectionLabel(I18n.t("opt_video"))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QualityTier.entries.forEach { tier ->
                            OptionChip(
                                label = tier.name,
                                selected = options.qualityTier == tier,
                                tag = "opt_tier_${tier.name.lowercase()}",
                                modifier = Modifier.weight(1f)
                            ) {
                                onUpdate(options.copy(qualityTier = tier))
                            }
                        }
                    }
                    ToggleRow(I18n.t("opt_auto_quality"), options.autoAdjustQuality) {
                        onUpdate(options.copy(autoAdjustQuality = it))
                    }
                    SliderRow("${I18n.t("opt_fov")}: ${options.fov.roundToInt()}", options.fov, 60f..95f) {
                        onUpdate(options.copy(fov = it))
                    }
                    ToggleRow(I18n.t("opt_bodycam"), options.bodyCamEnabled) {
                        onUpdate(options.copy(bodyCamEnabled = it))
                    }
                    ToggleRow(I18n.t("opt_motion_blur"), options.motionBlurEnabled) {
                        onUpdate(options.copy(motionBlurEnabled = it))
                    }
                    ToggleRow(I18n.t("opt_reduce_flash"), options.reduceFlashing) {
                        onUpdate(options.copy(reduceFlashing = it))
                    }
                    Text(I18n.t("opt_gore"), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GoreLevel.entries.forEach { level ->
                            OptionChip(
                                label = I18n.t("gore_${level.name.lowercase()}"),
                                selected = options.goreLevel == level,
                                tag = "opt_gore_${level.name.lowercase()}",
                                modifier = Modifier.weight(1f)
                            ) {
                                onUpdate(options.copy(goreLevel = level))
                            }
                        }
                    }
                }
                item {
                    SectionLabel(I18n.t("opt_audio"))
                    SliderRow("${I18n.t("opt_master_vol")}: ${(options.masterVol * 100).roundToInt()}%", options.masterVol, 0f..1f) {
                        onUpdate(options.copy(masterVol = it))
                    }
                    SliderRow("${I18n.t("opt_sfx_vol")}: ${(options.sfxVol * 100).roundToInt()}%", options.sfxVol, 0f..1f) {
                        onUpdate(options.copy(sfxVol = it))
                    }
                    SliderRow("${I18n.t("opt_amb_vol")}: ${(options.ambVol * 100).roundToInt()}%", options.ambVol, 0f..1f) {
                        onUpdate(options.copy(ambVol = it))
                    }
                    SliderRow("${I18n.t("opt_voice_vol")}: ${(options.voiceVol * 100).roundToInt()}%", options.voiceVol, 0f..1f) {
                        onUpdate(options.copy(voiceVol = it))
                    }
                    ToggleRow(I18n.t("opt_voice_toggle"), options.voiceEnabled) {
                        onUpdate(options.copy(voiceEnabled = it))
                    }
                    ToggleRow(I18n.t("opt_subtitles_toggle"), options.subtitlesEnabled) {
                        onUpdate(options.copy(subtitlesEnabled = it))
                    }
                }
                item {
                    SectionLabel(I18n.t("opt_controls"))
                    SliderRow("${I18n.t("opt_touch_sens")}: ${"%.2f".format(options.touchSens)}", options.touchSens, 0.4f..2.2f) {
                        onUpdate(options.copy(touchSens = it))
                    }
                    SliderRow("${I18n.t("opt_ads_mult")}: ${"%.2f".format(options.adsMult)}", options.adsMult, 0.25f..1.0f) {
                        onUpdate(options.copy(adsMult = it))
                    }
                    ToggleRow(I18n.t("opt_invert_y"), options.invertY) { onUpdate(options.copy(invertY = it)) }
                    ToggleRow(I18n.t("opt_hold_ads"), options.holdAds) { onUpdate(options.copy(holdAds = it)) }
                    ToggleRow(I18n.t("opt_hold_crouch"), options.holdCrouch) { onUpdate(options.copy(holdCrouch = it)) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BgDark)
                            .border(1.dp, AmberAccent)
                            .clickable { onOpenTouchEditor() }
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 10.dp)
                            .testTag("opt_touch_editor_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(I18n.t("opt_edit_hud"), style = MaterialTheme.typography.labelLarge, color = AmberAccent)
                    }
                }
                item {
                    SectionLabel(I18n.t("opt_access"))
                    SliderRow("${I18n.t("opt_sub_scale")}: ${(options.subtitleScale * 100).roundToInt()}%", options.subtitleScale, 0.8f..1.5f) {
                        onUpdate(options.copy(subtitleScale = it))
                    }
                    SliderRow("${I18n.t("opt_sub_opacity")}: ${(options.subtitleOpacity * 100).roundToInt()}%", options.subtitleOpacity, 0.3f..1.0f) {
                        onUpdate(options.copy(subtitleOpacity = it))
                    }
                    ToggleRow(I18n.t("opt_colorblind"), options.colorblindPalette) { onUpdate(options.copy(colorblindPalette = it)) }
                    ToggleRow(I18n.t("opt_reduce_motion"), options.reduceMotion) { onUpdate(options.copy(reduceMotion = it)) }
                }
                item {
                    SectionLabel(I18n.t("opt_sandbox"))
                    ToggleRow(I18n.t("opt_sandbox"), options.sandboxArsenal) { enabled ->
                        if (enabled && !options.sandboxArsenal) {
                            confirmSandbox = true
                        } else {
                            onUpdate(options.copy(sandboxArsenal = false))
                        }
                    }
                }
                item {
                    SectionLabel(I18n.t("opt_account"))
                    val online = cloud.isSignedIn && cloud.isOnline
                    val isAdmin = cloud.isSignedIn && (
                        cloud.profile?.isAdmin == true ||
                            AdminBootstrap.isBootstrappedAdminEmail(cloud.userEmail, cloud.emailVerified)
                        )
                    Text(
                        text = if (online) "${I18n.t("cloud_online_banner")} - ${cloud.userEmail}" else I18n.t("offline_mode_badge"),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (online) StatusGreen else AmberAccent
                    )
                    Text(
                        text = "${I18n.t("encrypted_save_badge")} | ${I18n.t("google_signin_admin_hint")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    if (!cloud.isSignedIn) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .background(AmberAccent)
                                .clickable(enabled = !cloud.isBusy) { onSignInGoogle() }
                                .minimumInteractiveComponentSize()
                                .padding(vertical = 10.dp)
                                .testTag("opt_google_signin_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(I18n.t("cloud_sign_in"), style = MaterialTheme.typography.labelMedium, color = BgDark)
                        }
                    } else {
                        if (isAdmin) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .background(AmberAccent)
                                    .clickable { onOpenAdminPanel() }
                                    .minimumInteractiveComponentSize()
                                    .padding(vertical = 10.dp)
                                    .testTag("opt_admin_panel_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(I18n.t("opt_admin_panel"), style = MaterialTheme.typography.labelMedium, color = BgDark)
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(BgDark)
                                    .border(1.dp, AmberAccent)
                                    .clickable(enabled = !cloud.isBusy) { onSyncNow() }
                                    .minimumInteractiveComponentSize()
                                    .padding(vertical = 10.dp)
                                    .testTag("opt_sync_now_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(I18n.t("cloud_sync_now"), style = MaterialTheme.typography.labelMedium, color = AmberAccent)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(BgDark)
                                    .border(1.dp, StatusRed)
                                    .clickable(enabled = !cloud.isBusy) { onSignOut() }
                                    .minimumInteractiveComponentSize()
                                    .padding(vertical = 10.dp)
                                    .testTag("opt_signout_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(I18n.t("cloud_sign_out"), style = MaterialTheme.typography.labelMedium, color = StatusRed)
                            }
                        }
                    }
                }
            }
        }

        if (confirmSandbox) {
            Box(
                modifier = Modifier.fillMaxSize().background(BgDark.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .background(SurfaceDark)
                        .border(1.dp, AmberAccent)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(I18n.t("opt_sandbox"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
                    Text(I18n.t("opt_sandbox_confirm"), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(AmberAccent)
                                .clickable {
                                    confirmSandbox = false
                                    onUpdate(options.copy(sandboxArsenal = true))
                                }
                                .minimumInteractiveComponentSize()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(I18n.t("confirm"), style = MaterialTheme.typography.labelMedium, color = BgDark)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(BgDark)
                                .border(1.dp, BorderSlate)
                                .clickable { confirmSandbox = false }
                                .minimumInteractiveComponentSize()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(I18n.t("cancel"), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PauseScreen(
    state: UiState,
    engine: GameEngine
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark.copy(alpha = 0.82f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .background(SurfaceDark)
                .border(1.dp, BorderSlate)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(I18n.t("pause_title"), style = MaterialTheme.typography.headlineMedium, color = AmberAccent)
            val isOnline = state.cloud.isSignedIn && state.cloud.isOnline
            val isAdmin = engine.isAdminActive()
            Text(
                text = buildString {
                    append(if (isOnline) I18n.t("cloud_online_banner") else I18n.t("offline_mode_badge"))
                    if (isAdmin) append(" | ${I18n.t("admin_badge")}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isOnline) StatusGreen else if (isAdmin) AmberAccent else TextSecondary
            )
            PauseBtn(I18n.t("resume"), "pause_resume_btn", accent = true) { engine.togglePaused() }
            PauseBtn(I18n.t("menu_options"), "pause_options_btn") { engine.setShowOptions(true) }
            PauseBtn(
                label = "${I18n.t("opt_bodycam")}: ${if (state.save.options.bodyCamEnabled) "ON" else "OFF"}",
                tag = "pause_bodycam_btn"
            ) { engine.toggleBodyCam() }
            if (state.mode == GameMode.MISSION) {
                PauseBtn(I18n.t("restart_mission"), "pause_restart_btn") { engine.launchSelectedMission() }
                PauseBtn(I18n.t("return_hq"), "pause_hq_btn") { engine.enterHq() }
            }
            PauseBtn(I18n.t("return_menu"), "pause_menu_btn") { engine.returnToMainMenu() }
        }
    }
}

@Composable
private fun PauseBtn(label: String, tag: String, accent: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (accent) AmberAccent else BgDark)
            .border(1.dp, if (accent) AmberAccent else BorderSlate)
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(vertical = 10.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (accent) BgDark else TextPrimary)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = AmberAccent)
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .background(if (selected) AmberAccent else BgDark)
            .border(1.dp, if (selected) AmberAccent else BorderSlate)
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) BgDark else TextPrimary, maxLines = 1)
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = AmberAccent, activeTrackColor = AmberAccent)
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}
