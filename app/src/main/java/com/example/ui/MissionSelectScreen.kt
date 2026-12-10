package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.I18n
import com.example.data.missions.MissionsIndex
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val DuskGlassBg = Color(0xD2080B10)
private val DuskItemBg = Color(0xBD0E131B)

@Composable
fun MissionSelectScreen(
    state: UiState,
    engine: GameEngine
) {
    val selectedMission = MissionsIndex.find(state.selectedMissionId) ?: MissionsIndex.all.first()
    val selectedUnlocked = engine.isMissionUnlocked(selectedMission.id)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080A0E))
    ) {
        // Full-bleed atmospheric misty dusk cityscape backdrop
        Image(
            painter = painterResource(id = R.drawable.img_mission_select_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle dark gradient vignette + dusk ambient horizon glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xE006080C),
                        0.45f to Color(0x9806080C),
                        1.0f to Color(0x5206080C)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x66080A0E),
                        0.55f to Color.Transparent,
                        1.0f to Color(0xCC06080C)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Header + Back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = I18n.t("mission_select_title"),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp, fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        modifier = Modifier.testTag("mission_select_title")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(modifier = Modifier.width(120.dp).height(2.dp).background(AmberAccent))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = I18n.t("mission_select_subtitle"),
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberAccent
                    )
                }

                Box(
                    modifier = Modifier
                        .background(DuskGlassBg, RoundedCornerShape(4.dp))
                        .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
                        .clickable { engine.closeStudioToHq() }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("mission_select_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(I18n.t("back"), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Main Split: Left Dark-Glass Mission List + Right Intel Preview & Proceed CTA
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 390.dp)
                        .weight(0.52f)
                        .fillMaxHeight()
                        .background(DuskGlassBg, RoundedCornerShape(6.dp))
                        .border(1.dp, BorderSlate.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item(key = MissionsIndex.tutorial.id) {
                        val tut = MissionsIndex.tutorial
                        val tutSelected = selectedMission.id == tut.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (tutSelected) AmberAccent.copy(alpha = 0.18f) else Color(0xBD121B26),
                                    RoundedCornerShape(4.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (tutSelected) AmberAccent else AmberAccent.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .clickable { engine.selectMissionInBriefing(tut.id) }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("mission_select_killhouse_btn"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(26.dp)
                                        .background(if (tutSelected) AmberAccent else AmberAccent.copy(alpha = 0.45f))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = I18n.t(tut.titleKey),
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = I18n.t(tut.locationKey),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = if (state.save.tutorialCompleted) I18n.t("tut_completed_badge") else I18n.t("tut_reward_badge"),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.save.tutorialCompleted) StatusGreen else AmberAccent
                            )
                        }
                    }

                    items(MissionsIndex.all, key = { it.id }) { m ->
                        val unlocked = engine.isMissionUnlocked(m.id)
                        val selected = m.id == selectedMission.id
                        val rank = state.save.missionRanks[m.id]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) AmberAccent.copy(alpha = 0.16f) else DuskItemBg,
                                    RoundedCornerShape(4.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) AmberAccent else BorderSlate.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .clickable { engine.selectMissionInBriefing(m.id) }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("mission_select_${m.id}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(26.dp)
                                        .background(if (selected) AmberAccent else Color.Transparent)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = I18n.t(m.titleKey),
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                        color = if (unlocked) TextPrimary else TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = I18n.t(m.locationKey),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) AmberAccent else TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    !unlocked -> I18n.t("locked")
                                    rank != null -> rank
                                    else -> I18n.t("unlocked")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    !unlocked -> StatusRed
                                    rank != null -> AmberAccent
                                    else -> StatusGreen
                                }
                            )
                        }
                    }
                }

                // Right Intel Card hovering cleanly over city dusk vista
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .widthIn(max = 420.dp)
                        .background(DuskGlassBg, RoundedCornerShape(6.dp))
                        .border(1.dp, BorderSlate.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = I18n.t(selectedMission.locationKey).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = I18n.t(selectedMission.titleKey),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = I18n.t(selectedMission.briefingKey),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "${I18n.t("briefing_objectives")}: ${selectedMission.objectives.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "${selectedMission.rooms.size} SECTORS",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    if (state.errorToastKey.isNotEmpty()) {
                        Text(
                            text = I18n.t(state.errorToastKey),
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusRed
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (selectedUnlocked) AmberAccent else BorderSlate,
                                RoundedCornerShape(4.dp)
                            )
                            .clickable(enabled = selectedUnlocked) {
                                engine.openBriefing(selectedMission.id)
                            }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("mission_select_briefing_btn"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = LucideIcons.Crosshair,
                            contentDescription = I18n.t("mission_proceed_briefing"),
                            tint = BgDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = I18n.t("mission_proceed_briefing"),
                            style = MaterialTheme.typography.labelLarge,
                            color = BgDark
                        )
                    }
                }
            }

            // Bottom centered Calvera Bay atmospheric footer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = I18n.t("mission_select_city_tag"),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.4.sp),
                    color = TextSecondary
                )
            }
        }
    }
}
