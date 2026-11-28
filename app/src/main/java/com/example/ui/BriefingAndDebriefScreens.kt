package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AudioSynth
import com.example.core.I18n
import com.example.core.RoeMode
import com.example.core.VoiceProfile
import com.example.data.GearDB
import com.example.data.RosterDB
import com.example.data.missions.MissionsIndex
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.missions.NegotiationOption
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
fun BriefingScreen(
    state: UiState,
    engine: GameEngine
) {
    val mission = MissionsIndex.find(state.selectedMissionId) ?: MissionsIndex.all.first()
    val weightKg = GearDB.computeTotalWeightKg(state.save.loadout, state.save.appearance)

    LaunchedEffect(mission.id) {
        AudioSynth.playVoiceLine(mission.briefingKey, VoiceProfile.CALDWELL_RADIO)
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark.copy(alpha = 0.96f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left: Mission List (M01 - M10)
        Column(
            modifier = Modifier
                .width(235.dp)
                .fillMaxHeight()
                .background(SurfaceDark)
                .border(1.dp, BorderSlate)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(I18n.t("briefing_title"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(MissionsIndex.all, key = { it.id }) { m ->
                    val unlocked = engine.isMissionUnlocked(m.id)
                    val selected = m.id == mission.id
                    val rank = state.save.missionRanks[m.id] ?: "-"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (selected) AmberAccent.copy(alpha = 0.16f) else BgDark)
                            .border(1.dp, if (selected) AmberAccent else BorderSlate)
                            .clickable { engine.selectMissionInBriefing(m.id) }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("briefing_mission_${m.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = I18n.t(m.titleKey),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unlocked) TextPrimary else TextMuted,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (unlocked) rank else I18n.t("locked"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unlocked) AmberAccent else StatusRed
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgDark)
                    .border(1.dp, BorderSlate)
                    .clickable { engine.closeStudioToHq() }
                    .minimumInteractiveComponentSize()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(I18n.t("back"), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
            }
        }

        // Center: Intel, Tactical Floorplan Overlay, Objectives, ROE
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(SurfaceDark)
                .border(1.dp, BorderSlate)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(I18n.t(mission.titleKey), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text(I18n.t(mission.locationKey), style = MaterialTheme.typography.labelSmall, color = AmberAccent)
            Text(I18n.t(mission.briefingKey), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

            // Floorplan & Objectives
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(BgDark)
                        .border(1.dp, BorderSlate)
                ) {
                    val scale = size.minDimension / 34f
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    mission.rooms.filter { it.floor == 0 }.forEach { rm ->
                        val x0 = cx + rm.minX * scale
                        val y0 = cy + rm.minZ * scale
                        val w = (rm.maxX - rm.minX) * scale
                        val h = (rm.maxZ - rm.minZ) * scale
                        drawRect(SurfaceDark, Offset(x0, y0), Size(w, h))
                        drawRect(BorderSlate, Offset(x0, y0), Size(w, h), style = Stroke(1.5f))
                    }
                    drawCircle(AmberAccent, radius = 5f, center = Offset(cx + mission.playerSpawnX * scale, cy + mission.playerSpawnZ * scale))
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(I18n.t("briefing_objectives"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
                    mission.objectives.forEach { obj ->
                        Text("- ${I18n.t(obj.descKey)}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
            }

            // ROE Selector
            Text(I18n.t("briefing_roe"), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                RoeMode.entries.forEach { roe ->
                    val sel = state.selectedRoe == roe
                    val key = "roe_${roe.name.lowercase()}"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (sel) AmberAccent else BgDark)
                            .border(1.dp, if (sel) AmberAccent else BorderSlate)
                            .clickable { engine.setRoeMode(roe) }
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(I18n.t(key), style = MaterialTheme.typography.labelSmall, color = if (sel) BgDark else TextPrimary)
                    }
                }
            }
        }

        // Right: 3-Operator Squad Picker + Weight Check + Deploy
        Column(
            modifier = Modifier
                .width(260.dp)
                .fillMaxHeight()
                .background(SurfaceDark)
                .border(1.dp, BorderSlate)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(I18n.t("briefing_squad"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(RosterDB.operators, key = { it.id }) { op ->
                    val sel = op.id in state.save.selectedSquadIds
                    val lvl = state.save.operatorLevels[op.id] ?: 1
                    val inj = state.save.operatorInjuryDays[op.id] ?: 0
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (sel) AmberAccent.copy(alpha = 0.16f) else BgDark)
                            .border(1.dp, if (sel) AmberAccent else BorderSlate)
                            .clickable { engine.toggleSquadMember(op.id) }
                            .minimumInteractiveComponentSize()
                            .padding(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(op.fullName, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            Text("L$lvl${if (inj > 0) " INJ" else ""}", style = MaterialTheme.typography.labelSmall, color = if (inj > 0) StatusRed else AmberAccent)
                        }
                        Text("${op.role} | ${op.abilityName}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }

            Text(
                text = "Load: %.1f / 28.0 kg".format(weightKg),
                style = MaterialTheme.typography.labelSmall,
                color = if (weightKg > 28f) StatusRed else StatusGreen
            )
            if (state.errorToastKey.isNotEmpty()) {
                Text(I18n.t(state.errorToastKey), style = MaterialTheme.typography.labelSmall, color = StatusRed)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AmberAccent)
                    .clickable { engine.launchSelectedMission() }
                    .minimumInteractiveComponentSize()
                    .padding(vertical = 10.dp)
                    .testTag("briefing_deploy_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(I18n.t("launch_mission"), style = MaterialTheme.typography.labelLarge, color = BgDark)
            }
        }
    }
}

@Composable
fun DebriefScreen(
    state: UiState,
    engine: GameEngine
) {
    val d = state.debrief ?: return
    LaunchedEffect(d.missionId, d.rank) {
        AudioSynth.playVoiceLine(d.debriefLineKey, VoiceProfile.CALDWELL_RADIO)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .background(SurfaceDark)
                .border(1.dp, BorderSlate)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(I18n.t("debrief_title"), style = MaterialTheme.typography.headlineMedium, color = AmberAccent)
                Text("${I18n.t("debrief_rank")}: ${d.rank}", style = MaterialTheme.typography.displayLarge, color = if (d.missionSuccess) StatusGreen else StatusRed)
            }

            Text(I18n.t(d.debriefLineKey), style = MaterialTheme.typography.bodyLarge, color = TextPrimary)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DebriefStatBox(I18n.t("debrief_score"), "${d.totalScore}", Modifier.weight(1f))
                DebriefStatBox(I18n.t("debrief_time"), "${d.elapsedSec}s", Modifier.weight(1f))
                DebriefStatBox(I18n.t("debrief_credits"), "+${d.creditsEarned}", Modifier.weight(1f))
                DebriefStatBox(I18n.t("debrief_xp"), "+${d.xpEarned}", Modifier.weight(1f))
            }

            Text(
                text = "Arrested: ${d.suspectsArrested} | Neutralized: ${d.suspectsNeutralized} | Hostages: ${d.hostagesRescued} | Evidence: ${d.evidenceCollected} | Civilian Casualties: ${d.civilianCasualties}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )

            if (d.events.isNotEmpty()) {
                Text(I18n.t("debrief_roe_log"), style = MaterialTheme.typography.labelMedium, color = AmberAccent)
                LazyColumn(modifier = Modifier.height(80.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(d.events) { ev ->
                        Text("[${ev.timestampSec}s] ${ev.description} (${ev.scoreDelta})", style = MaterialTheme.typography.labelSmall, color = StatusRed)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(AmberAccent)
                        .clickable { engine.enterHq() }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 10.dp)
                        .testTag("debrief_hq_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(I18n.t("return_hq"), style = MaterialTheme.typography.labelLarge, color = BgDark)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(BgDark)
                        .border(1.dp, BorderSlate)
                        .clickable { engine.returnToMainMenu() }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 10.dp)
                        .testTag("debrief_menu_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(I18n.t("return_menu"), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun DebriefStatBox(label: String, value: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .background(BgDark)
            .border(1.dp, BorderSlate)
            .padding(8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    }
}

@Composable
fun NegotiationModal(
    round: Int,
    hasCarvajal: Boolean,
    onSelect: (NegotiationOption) -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(BgDark.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .background(SurfaceDark)
                .border(1.dp, AmberAccent)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("${I18n.t("neg_title")} (${round + 1}/3)", style = MaterialTheme.typography.titleMedium, color = AmberAccent)
            NegBtn(I18n.t("neg_calm")) { onSelect(NegotiationOption.CALM) }
            NegBtn(I18n.t("neg_firm")) { onSelect(NegotiationOption.FIRM) }
            NegBtn(I18n.t("neg_silent")) { onSelect(NegotiationOption.SILENT) }
            if (hasCarvajal) {
                NegBtn(I18n.t("neg_empathic")) { onSelect(NegotiationOption.EMPATHIC) }
            }
        }
    }
}

@Composable
fun BombModal(
    timerSec: Int,
    onCutWire: (Int) -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(BgDark.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .background(SurfaceDark)
                .border(1.dp, StatusRed)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("${I18n.t("bomb_title")} (${timerSec}s)", style = MaterialTheme.typography.titleMedium, color = StatusRed)
            NegBtn(I18n.t("bomb_cut_amber")) { onCutWire(0) }
            NegBtn(I18n.t("bomb_cut_slate")) { onCutWire(1) }
            NegBtn(I18n.t("bomb_cut_white")) { onCutWire(2) }
        }
    }
}

@Composable
private fun NegBtn(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgDark)
            .border(1.dp, BorderSlate)
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
    }
}
