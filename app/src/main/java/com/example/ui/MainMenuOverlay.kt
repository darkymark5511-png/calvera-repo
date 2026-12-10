package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.Constants
import com.example.core.I18n
import com.example.firebase.AdminBootstrap
import com.example.game.UiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainMenuOverlay(
    state: UiState,
    onContinue: () -> Unit,
    onOpenMissionSelect: () -> Unit,
    onLaunchTutorial: () -> Unit,
    onNewCareer: () -> Unit,
    onEnterHq: () -> Unit,
    onOpenArmory: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenCredits: () -> Unit,
    onCloseCredits: () -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onSwitchLang: (AppLanguage) -> Unit,
    onQuit: () -> Unit
) {
    val isAdmin = state.cloud.isSignedIn && (
        state.cloud.profile?.isAdmin == true ||
            AdminBootstrap.isBootstrappedAdminEmail(state.cloud.userEmail, state.cloud.emailVerified)
        )
    var selectedIdx by remember { mutableIntStateOf(if (state.hasSave) 0 else 1) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    0.0f to Color(0xD905080D),
                    0.36f to Color(0x7005080D),
                    0.66f to Color.Transparent
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Responsive Header Row: prevents Left Crest and Right Status from overlapping
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Top-left logo crest (constrained max width <= 46%)
                Column(modifier = Modifier.weight(0.46f).padding(end = 12.dp)) {
                    Text(
                        text = I18n.t("app_title"),
                        style = MaterialTheme.typography.displayLarge,
                        color = TextPrimary,
                        maxLines = 2,
                        modifier = Modifier.testTag("main_menu_title")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.width(110.dp).height(2.dp).background(AmberAccent))
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.width(70.dp).height(2.dp).background(AmberAccent))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = I18n.t("unit_crest"),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 2
                    )
                }

                // Top-right status + encrypted vault badge + Google OAuth + Language
                Column(
                    modifier = Modifier.weight(0.54f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "v${Constants.APP_VERSION}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Text(
                            text = I18n.tf("status_day", state.save.careerDay),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            modifier = Modifier
                                .background(BgDark.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                                .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Text(
                            text = I18n.tf("status_credits", state.save.credits),
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberAccent,
                            modifier = Modifier
                                .background(BgDark.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                                .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        if (state.save.options.sandboxArsenal) {
                            Text(
                                text = I18n.t("status_sandbox"),
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberAccent,
                                modifier = Modifier
                                    .background(BgDark.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                                    .border(1.dp, AmberAccent, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                        if (isAdmin) {
                            Text(
                                text = I18n.t("admin_badge"),
                                style = MaterialTheme.typography.labelSmall,
                                color = BgDark,
                                modifier = Modifier
                                    .background(AmberAccent, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("menu_admin_badge")
                            )
                        }
                        Row(
                            modifier = Modifier
                                .background(BgDark.copy(alpha = 0.88f), RoundedCornerShape(4.dp))
                                .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                val active = state.save.options.language == lang
                                Text(
                                    text = lang.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) BgDark else TextSecondary,
                                    modifier = Modifier
                                        .background(if (active) AmberAccent else Color.Transparent)
                                        .clickable { onSwitchLang(lang) }
                                        .minimumInteractiveComponentSize()
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("lang_${lang.code}")
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val online = state.cloud.isSignedIn && state.cloud.isOnline
                        Text(
                            text = if (online) {
                                "${I18n.t("cloud_online_banner")} (${state.cloud.userEmail.ifBlank { state.cloud.profile?.callsign ?: "" }})"
                            } else {
                                I18n.t("offline_mode_badge")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (online) StatusGreen else AmberAccent,
                            modifier = Modifier
                                .background(BgDark.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                                .border(1.dp, if (online) StatusGreen else BorderSlate, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("menu_cloud_status")
                        )

                        if (!state.cloud.isSignedIn) {
                            Row(
                                modifier = Modifier
                                    .background(AmberAccent, RoundedCornerShape(4.dp))
                                    .clickable(enabled = !state.cloud.isBusy) { onSignInGoogle() }
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("menu_google_signin_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(LucideIcons.UserCheck, contentDescription = null, tint = BgDark, modifier = Modifier.size(16.dp))
                                Text(I18n.t("cloud_sign_in"), style = MaterialTheme.typography.labelSmall, color = BgDark)
                            }
                        } else {
                            if (isAdmin) {
                                Row(
                                    modifier = Modifier
                                        .background(AmberAccent, RoundedCornerShape(4.dp))
                                        .clickable { onOpenAdminPanel() }
                                        .minimumInteractiveComponentSize()
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("menu_admin_panel_btn"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(LucideIcons.ShieldAlert, contentDescription = null, tint = BgDark, modifier = Modifier.size(16.dp))
                                    Text(I18n.t("opt_admin_panel"), style = MaterialTheme.typography.labelSmall, color = BgDark)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .background(BgDark.copy(alpha = 0.88f), RoundedCornerShape(4.dp))
                                    .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
                                    .clickable(enabled = !state.cloud.isBusy) { onSignOutGoogle() }
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("menu_signout_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(I18n.t("cloud_sign_out"), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            }
                        }
                    }
                }
            }

            // Lower-left scrollable tactical menu (prevents vertical cutoff on small phones)
            Column(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                MenuRowItem(
                    label = I18n.t("menu_continue"),
                    selected = selectedIdx == 0,
                    enabled = state.hasSave,
                    tag = "menu_continue_btn",
                    onClick = { selectedIdx = 0; onContinue() }
                )
                MenuRowItem(
                    label = I18n.t("menu_missions"),
                    selected = selectedIdx == 1,
                    enabled = true,
                    tag = "menu_missions_btn",
                    onClick = { selectedIdx = 1; onOpenMissionSelect() }
                )
                MenuRowItem(
                    label = I18n.t("menu_killhouse"),
                    selected = selectedIdx == 9,
                    enabled = true,
                    tag = "menu_killhouse_btn",
                    badge = if (state.save.tutorialCompleted) I18n.t("tut_completed_badge") else I18n.t("tut_reward_badge"),
                    badgePositive = state.save.tutorialCompleted,
                    onClick = { selectedIdx = 9; onLaunchTutorial() }
                )
                MenuRowItem(
                    label = I18n.t("menu_new_career"),
                    selected = selectedIdx == 2,
                    enabled = true,
                    tag = "menu_new_career_btn",
                    onClick = { selectedIdx = 2; onNewCareer() }
                )
                MenuRowItem(
                    label = I18n.t("menu_enter_hq"),
                    selected = selectedIdx == 3,
                    enabled = true,
                    tag = "menu_enter_hq_btn",
                    onClick = { selectedIdx = 3; onEnterHq() }
                )
                MenuRowItem(
                    label = I18n.t("menu_loadout"),
                    selected = selectedIdx == 4,
                    enabled = true,
                    tag = "menu_loadout_btn",
                    onClick = { selectedIdx = 4; onOpenArmory() }
                )
                MenuRowItem(
                    label = I18n.t("menu_leaderboard"),
                    selected = selectedIdx == 5,
                    enabled = true,
                    tag = "menu_leaderboard_btn",
                    onClick = { selectedIdx = 5; onOpenLeaderboard() }
                )
                Spacer(modifier = Modifier.height(10.dp))
                MenuRowItem(
                    label = I18n.t("menu_options"),
                    selected = selectedIdx == 6,
                    enabled = true,
                    tag = "menu_options_btn",
                    onClick = { selectedIdx = 6; onOpenOptions() }
                )
                MenuRowItem(
                    label = I18n.t("menu_credits"),
                    selected = selectedIdx == 7,
                    enabled = true,
                    tag = "menu_credits_btn",
                    onClick = { selectedIdx = 7; onOpenCredits() }
                )
                MenuRowItem(
                    label = I18n.t("menu_quit"),
                    selected = selectedIdx == 8,
                    enabled = true,
                    tag = "menu_quit_btn",
                    onClick = { selectedIdx = 8; onQuit() }
                )
            }
        }

        if (state.showCredits) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgDark.copy(alpha = 0.80f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .background(SurfaceDark)
                        .border(1.dp, BorderSlate)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = I18n.t("menu_credits"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = AmberAccent
                    )
                    Text(
                        text = I18n.t("credits_body"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderSlate)
                            .background(BgDark)
                            .clickable { onCloseCredits() }
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(I18n.t("close"), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRowItem(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    tag: String,
    badge: String? = null,
    badgePositive: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .background(
                if (selected && enabled) AmberAccent.copy(alpha = 0.14f) else Color.Transparent,
                RoundedCornerShape(4.dp)
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 3.dp, horizontal = 6.dp)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(22.dp)
                .background(if (selected && enabled) AmberAccent else Color.Transparent, RoundedCornerShape(2.dp))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.headlineMedium,
            color = when {
                !enabled -> TextMuted
                selected -> TextPrimary
                else -> TextSecondary
            }
        )
        if (!badge.isNullOrEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = if (badgePositive) StatusGreen else AmberAccent,
                modifier = Modifier
                    .background(BgDark.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                    .border(1.dp, if (badgePositive) StatusGreen else AmberAccent, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
