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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.I18n
import com.example.firebase.AdminBootstrap
import com.example.game.CloudUiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LeaderboardModal(
    cloud: CloudUiState,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark.copy(alpha = 0.88f))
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = I18n.t("leaderboard_title"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = AmberAccent
                    )
                    Text(
                        text = I18n.t("leaderboard_admin_hidden"),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .background(AmberAccent)
                        .clickable { onClose() }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("leaderboard_close_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(I18n.t("close"), style = MaterialTheme.typography.labelLarge, color = BgDark)
                }
            }

            if (cloud.leaderboard.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(BgDark)
                        .border(1.dp, BorderSlate)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = I18n.t("leaderboard_offline_empty"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(cloud.leaderboard, key = { idx, item -> item.id.ifEmpty { "$idx" } }) { index, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BgDark)
                                .border(1.dp, if (index == 0) AmberAccent else BorderSlate)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (index < 3) AmberAccent else TextMuted
                                )
                                Column {
                                    Text(
                                        text = entry.callsign.ifBlank { "Mercer" },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${entry.missionId.uppercase()} | ${entry.roeMode} | ${entry.elapsedSec}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.rank,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (entry.rank == "S" || entry.rank == "A") StatusGreen else AmberAccent
                                )
                                Text(
                                    text = "${entry.score}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminAuthModal(
    hasAccount: Boolean,
    isBusy: Boolean,
    errorKey: String,
    onCreateAdmin: (String, String, String) -> Unit,
    onLoginAdmin: (String, String) -> Unit,
    onClose: () -> Unit
) {
    var username by remember(hasAccount) { mutableStateOf("") }
    var password by remember(hasAccount) { mutableStateOf("") }
    var confirm by remember(hasAccount) { mutableStateOf("") }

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
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .background(SurfaceDark)
                .border(1.dp, AmberAccent)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = I18n.t(if (hasAccount) "admin_login_title" else "admin_setup_title"),
                style = MaterialTheme.typography.headlineMedium,
                color = AmberAccent
            )
            if (!hasAccount) {
                Text(
                    text = I18n.t("admin_setup_desc"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            }

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(I18n.t("admin_username_label")) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AmberAccent,
                    unfocusedBorderColor = BorderSlate,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_auth_username_input")
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(I18n.t("admin_password_label")) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AmberAccent,
                    unfocusedBorderColor = BorderSlate,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_auth_password_input")
            )
            if (!hasAccount) {
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text(I18n.t("admin_passcode_confirm")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberAccent,
                        unfocusedBorderColor = BorderSlate,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_auth_confirm_input")
                )
            }

            if (errorKey.isNotEmpty()) {
                Text(
                    text = I18n.t(errorKey),
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusRed,
                    modifier = Modifier.testTag("admin_auth_error_text")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(BgDark)
                        .border(1.dp, BorderSlate)
                        .clickable { onClose() }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 12.dp)
                        .testTag("admin_auth_close_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(I18n.t("cancel"), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(AmberAccent)
                        .clickable(enabled = !isBusy) {
                            if (hasAccount) {
                                onLoginAdmin(username, password)
                            } else {
                                onCreateAdmin(username, password, confirm)
                            }
                        }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 12.dp)
                        .testTag("admin_auth_submit_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = I18n.t(if (hasAccount) "admin_login_submit" else "admin_passcode_save"),
                        style = MaterialTheme.typography.labelLarge,
                        color = BgDark
                    )
                }
            }
        }
    }
}

@Composable
fun AdminPasscodeSetupModal(
    email: String,
    isBusy: Boolean,
    onSavePasscode: (String) -> Unit
) {
    var passcode by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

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
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .background(SurfaceDark)
                .border(1.dp, AmberAccent)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = I18n.t("admin_passcode_title"),
                style = MaterialTheme.typography.headlineMedium,
                color = AmberAccent
            )
            if (email.isNotBlank()) {
                Text(
                    text = email,
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusGreen
                )
            }
            Text(
                text = I18n.t("admin_passcode_prompt"),
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )

            OutlinedTextField(
                value = passcode,
                onValueChange = { passcode = it; showError = false },
                label = { Text(I18n.t("admin_passcode_label")) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AmberAccent,
                    unfocusedBorderColor = BorderSlate,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_passcode_input")
            )
            OutlinedTextField(
                value = confirm,
                onValueChange = { confirm = it; showError = false },
                label = { Text(I18n.t("admin_passcode_confirm")) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AmberAccent,
                    unfocusedBorderColor = BorderSlate,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_passcode_confirm_input")
            )

            if (showError) {
                Text(
                    text = I18n.t("admin_passcode_err"),
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusRed
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AmberAccent)
                    .clickable(enabled = !isBusy) {
                        if (AdminBootstrap.isValidNewPasscode(passcode, confirm)) {
                            onSavePasscode(passcode)
                        } else {
                            showError = true
                        }
                    }
                    .minimumInteractiveComponentSize()
                    .padding(vertical = 12.dp)
                    .testTag("admin_passcode_submit_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(I18n.t("admin_passcode_save"), style = MaterialTheme.typography.labelLarge, color = BgDark)
            }
        }
    }
}

@Composable
fun AdminPanelModal(
    fullArsenal: Boolean,
    cloud: CloudUiState,
    onToggleFullArsenal: (Boolean) -> Unit,
    onResetProgress: (String) -> Unit,
    onDeleteScore: (String) -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
    onClose: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark.copy(alpha = 0.90f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .background(SurfaceDark)
                .border(1.dp, AmberAccent)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = I18n.t("admin_badge"),
                        style = MaterialTheme.typography.labelMedium,
                        color = BgDark,
                        modifier = Modifier
                            .background(AmberAccent)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text(
                        text = I18n.t("admin_panel_title"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .background(BgDark)
                            .border(1.dp, StatusRed)
                            .clickable(enabled = !cloud.isBusy) { onLogout() }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("admin_panel_logout_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(I18n.t("admin_logout_btn"), style = MaterialTheme.typography.labelMedium, color = StatusRed)
                    }
                    Box(
                        modifier = Modifier
                            .background(BgDark)
                            .border(1.dp, BorderSlate)
                            .clickable(enabled = !cloud.isBusy) { onRefresh() }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("admin_refresh_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(I18n.t("admin_refresh"), style = MaterialTheme.typography.labelMedium, color = AmberAccent)
                    }
                    Box(
                        modifier = Modifier
                            .background(AmberAccent)
                            .clickable { onClose() }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("admin_panel_close_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(I18n.t("close"), style = MaterialTheme.typography.labelLarge, color = BgDark)
                    }
                }
            }

            // Admin Full Arsenal toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgDark)
                    .border(1.dp, BorderSlate)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = I18n.t("admin_full_arsenal"),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Switch(
                    checked = fullArsenal,
                    onCheckedChange = onToggleFullArsenal,
                    modifier = Modifier.testTag("admin_full_arsenal_switch")
                )
            }

            if (cloud.adminActionStatus.isNotEmpty()) {
                Text(
                    text = cloud.adminActionStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusGreen
                )
            }

            // Tabs: USERS / SCORES
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AdminTabBtn(
                    label = "${I18n.t("admin_users_tab")} (${cloud.adminUsers.size})",
                    selected = activeTab == 0,
                    tag = "admin_users_tab_btn",
                    modifier = Modifier.weight(1f)
                ) { activeTab = 0 }
                AdminTabBtn(
                    label = "${I18n.t("admin_scores_tab")} (${cloud.adminScores.size})",
                    selected = activeTab == 1,
                    tag = "admin_scores_tab_btn",
                    modifier = Modifier.weight(1f)
                ) { activeTab = 1 }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (activeTab == 0) {
                    items(cloud.adminUsers, key = { it.id.ifEmpty { it.userId } }) { user ->
                        val targetUid = user.id.ifEmpty { user.userId }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BgDark)
                                .border(1.dp, BorderSlate)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = user.callsign.ifBlank { user.displayName },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary
                                    )
                                    if (user.isAdmin) {
                                        Text(
                                            text = I18n.t("admin_badge"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberAccent
                                        )
                                    }
                                }
                                Text(
                                    text = "${user.email} | $targetUid",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(SurfaceDark)
                                    .border(1.dp, StatusRed)
                                    .clickable { onResetProgress(targetUid) }
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("admin_reset_$targetUid"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(I18n.t("admin_reset_progress"), style = MaterialTheme.typography.labelSmall, color = StatusRed)
                            }
                        }
                    }
                } else {
                    items(cloud.adminScores, key = { it.id }) { score ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BgDark)
                                .border(1.dp, BorderSlate)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${score.callsign} | ${score.missionId.uppercase()} | ${score.rank} (${score.score})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (score.isAdmin) AmberAccent else TextPrimary
                                )
                                Text(
                                    text = "${score.roeMode} | ${score.elapsedSec}s | admin=${score.isAdmin}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(SurfaceDark)
                                    .border(1.dp, StatusRed)
                                    .clickable { onDeleteScore(score.id) }
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("admin_del_${score.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(I18n.t("admin_delete_score"), style = MaterialTheme.typography.labelSmall, color = StatusRed)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminTabBtn(
    label: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .background(if (selected) AmberAccent else BgDark)
            .border(1.dp, if (selected) AmberAccent else BorderSlate)
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(vertical = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) BgDark else TextPrimary)
    }
}
