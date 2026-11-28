package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.Constants
import com.example.core.I18n
import com.example.game.UiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MainMenuOverlay(
    state: UiState,
    onContinue: () -> Unit,
    onNewCareer: () -> Unit,
    onEnterHq: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenCredits: () -> Unit,
    onCloseCredits: () -> Unit,
    onOpenAdminAuth: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onLogoutAdmin: () -> Unit,
    onSwitchLang: (AppLanguage) -> Unit,
    onQuit: () -> Unit
) {
    val isAdmin = state.cloud.localAdminSignedIn || state.cloud.profile?.isAdmin == true
    var selectedIdx by remember { mutableIntStateOf(if (state.hasSave) 0 else 1) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        // Top-left logo with split amber underline
        Column(modifier = Modifier.align(Alignment.TopStart)) {
            Text(
                text = I18n.t("app_title"),
                style = MaterialTheme.typography.displayLarge,
                color = TextPrimary,
                modifier = Modifier.testTag("main_menu_title")
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.width(126.dp).height(2.dp).background(AmberAccent))
                Spacer(modifier = Modifier.width(14.dp))
                Box(modifier = Modifier.width(86.dp).height(2.dp).background(AmberAccent))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = I18n.t("unit_crest"),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        // Top-right status + cloud status + quick language switch
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "v${Constants.APP_VERSION}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Text(
                    text = I18n.tf("status_day", state.save.careerDay),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier
                        .background(BgDark.copy(alpha = 0.8f))
                        .border(1.dp, BorderSlate)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Text(
                    text = I18n.tf("status_credits", state.save.credits),
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberAccent,
                    modifier = Modifier
                        .background(BgDark.copy(alpha = 0.8f))
                        .border(1.dp, BorderSlate)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                if (state.save.options.sandboxArsenal) {
                    Text(
                        text = I18n.t("status_sandbox"),
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberAccent,
                        modifier = Modifier
                            .background(BgDark.copy(alpha = 0.8f))
                            .border(1.dp, AmberAccent)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                if (isAdmin) {
                    Text(
                        text = I18n.t("admin_badge"),
                        style = MaterialTheme.typography.labelSmall,
                        color = BgDark,
                        modifier = Modifier
                            .background(AmberAccent)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("menu_admin_badge")
                    )
                }
                Row(
                    modifier = Modifier
                        .background(BgDark.copy(alpha = 0.85f))
                        .border(1.dp, BorderSlate)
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        .background(BgDark.copy(alpha = 0.85f))
                        .border(1.dp, if (online) StatusGreen else BorderSlate)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("menu_cloud_status")
                )
                if (!isAdmin) {
                    Box(
                        modifier = Modifier
                            .background(AmberAccent)
                            .clickable(enabled = !state.cloud.isBusy) { onOpenAdminAuth() }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("menu_admin_auth_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = I18n.t(if (state.cloud.hasLocalAdminAccount) "admin_login_btn" else "admin_setup_btn"),
                            style = MaterialTheme.typography.labelSmall,
                            color = BgDark
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .background(AmberAccent)
                            .clickable { onOpenAdminPanel() }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("menu_admin_panel_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(I18n.t("opt_admin_panel"), style = MaterialTheme.typography.labelSmall, color = BgDark)
                    }
                    Box(
                        modifier = Modifier
                            .background(BgDark.copy(alpha = 0.88f))
                            .border(1.dp, BorderSlate)
                            .clickable { onLogoutAdmin() }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("menu_admin_logout_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(I18n.t("admin_logout_btn"), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
            }
        }

        // Lower-left plain uppercase menu with 2px left amber indicator
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 12.dp),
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
                label = I18n.t("menu_new_career"),
                selected = selectedIdx == 1,
                enabled = true,
                tag = "menu_new_career_btn",
                onClick = { selectedIdx = 1; onNewCareer() }
            )
            MenuRowItem(
                label = I18n.t("menu_enter_hq"),
                selected = selectedIdx == 2,
                enabled = true,
                tag = "menu_enter_hq_btn",
                onClick = { selectedIdx = 2; onEnterHq() }
            )
            MenuRowItem(
                label = I18n.t("menu_leaderboard"),
                selected = selectedIdx == 3,
                enabled = true,
                tag = "menu_leaderboard_btn",
                onClick = { selectedIdx = 3; onOpenLeaderboard() }
            )
            Spacer(modifier = Modifier.height(14.dp))
            MenuRowItem(
                label = I18n.t("menu_options"),
                selected = selectedIdx == 4,
                enabled = true,
                tag = "menu_options_btn",
                onClick = { selectedIdx = 4; onOpenOptions() }
            )
            MenuRowItem(
                label = I18n.t("menu_credits"),
                selected = selectedIdx == 5,
                enabled = true,
                tag = "menu_credits_btn",
                onClick = { selectedIdx = 5; onOpenCredits() }
            )
            MenuRowItem(
                label = I18n.t("menu_quit"),
                selected = selectedIdx == 6,
                enabled = true,
                tag = "menu_quit_btn",
                onClick = { selectedIdx = 6; onQuit() }
            )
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
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(20.dp)
                .background(if (selected && enabled) AmberAccent else Color.Transparent)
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
    }
}
