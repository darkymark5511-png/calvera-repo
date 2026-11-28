package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.I18n
import com.example.data.GearDB
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.render.OperatorPreset
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun OperatorStudioOverlay(
    state: UiState,
    engine: GameEngine
) {
    val ap = state.save.appearance
    val cam = engine.glRenderer.operatorCam
    var tabIdx by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        I18n.t("op_looks"),
        I18n.t("op_uniform"),
        I18n.t("op_armor_torso"),
        I18n.t("op_mask"),
        I18n.t("op_accessories")
    )

    val weightKg = GearDB.computeTotalWeightKg(state.save.loadout, ap)
    val speedPct = GearDB.speedMultiplierForWeight(weightKg) * 100f
    val stamPct = GearDB.staminaMultiplierForWeight(weightKg) * 100f

    Row(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .width(350.dp)
                .fillMaxHeight()
                .background(SurfaceDark.copy(alpha = 0.94f))
                .border(1.dp, BorderSlate)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(I18n.t("operator_title"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { idx, label ->
                    val sel = tabIdx == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (sel) AmberAccent else BgDark)
                            .border(1.dp, if (sel) AmberAccent else BorderSlate)
                            .clickable { tabIdx = idx }
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (sel) BgDark else TextPrimary, maxLines = 1)
                    }
                }
            }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (tabIdx) {
                    0 -> {
                        item {
                            Text(I18n.t("op_name_label"), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            OutlinedTextField(
                                value = ap.customName,
                                onValueChange = { txt -> engine.updateAppearance { it.copy(customName = txt.take(28)) } },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            CycleRow("Skin Tone", "${ap.skinToneIdx + 1} / ${GearDB.skinTones.size}") {
                                engine.updateAppearance { it.copy(skinToneIdx = (it.skinToneIdx + 1) % GearDB.skinTones.size) }
                            }
                        }
                        item {
                            CycleRow("Hairstyle", GearDB.hairStyles[ap.hairIdx % GearDB.hairStyles.size]) {
                                engine.updateAppearance { it.copy(hairIdx = (it.hairIdx + 1) % GearDB.hairStyles.size) }
                            }
                        }
                        item {
                            CycleRow("Facial Hair", GearDB.facialHairs[ap.facialHairIdx % GearDB.facialHairs.size]) {
                                engine.updateAppearance { it.copy(facialHairIdx = (it.facialHairIdx + 1) % GearDB.facialHairs.size) }
                            }
                        }
                        item {
                            CycleRow("Body Build", ap.bodyBuild.uppercase()) {
                                val nextIdx = (GearDB.bodyBuilds.indexOf(ap.bodyBuild) + 1) % GearDB.bodyBuilds.size
                                engine.updateAppearance { it.copy(bodyBuild = GearDB.bodyBuilds[nextIdx]) }
                            }
                        }
                        item {
                            Text("Height: ${ap.heightCm} cm", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            Slider(
                                value = ap.heightCm.toFloat(),
                                onValueChange = { h -> engine.updateAppearance { it.copy(heightCm = h.toInt()) } },
                                valueRange = 172f..196f,
                                colors = SliderDefaults.colors(thumbColor = AmberAccent, activeTrackColor = AmberAccent)
                            )
                        }
                    }
                    1 -> {
                        items(GearDB.uniforms, key = { it.id }) { u ->
                            GearSelectRow(u.name, "${u.weightKg} kg", ap.uniformId == u.id) {
                                engine.updateAppearance { it.copy(uniformId = u.id) }
                            }
                        }
                    }
                    2 -> {
                        items(GearDB.torsoArmors, key = { it.id }) { a ->
                            GearSelectRow(a.name, "${a.weightKg} kg", ap.torsoArmorId == a.id) {
                                engine.updateAppearance { it.copy(torsoArmorId = a.id) }
                            }
                        }
                        items(GearDB.helmets, key = { it.id }) { h ->
                            GearSelectRow(h.name, "${h.weightKg} kg", ap.helmetId == h.id) {
                                engine.updateAppearance { it.copy(helmetId = h.id) }
                            }
                        }
                        items(GearDB.limbGuards, key = { it.id }) { l ->
                            GearSelectRow(l.name, "${l.weightKg} kg", ap.limbGuardId == l.id) {
                                engine.updateAppearance { it.copy(limbGuardId = l.id) }
                            }
                        }
                    }
                    3 -> {
                        items(GearDB.masks, key = { it.id }) { m ->
                            val gasNote = if (m.blocksGas) "Gas Seal" else "Standard"
                            GearSelectRow(m.name, "$gasNote | ${m.weightKg} kg", ap.maskId == m.id) {
                                engine.updateAppearance { it.copy(maskId = m.id) }
                            }
                        }
                    }
                    4 -> {
                        items(GearDB.accessories, key = { it.id }) { acc ->
                            val active = acc.id in ap.accessoryIds
                            GearSelectRow(acc.name, "${acc.weightKg} kg", active) {
                                engine.updateAppearance { cur ->
                                    val next = cur.accessoryIds.toMutableList()
                                    if (acc.id in next) next.remove(acc.id) else next.add(acc.id)
                                    cur.copy(accessoryIds = next)
                                }
                            }
                        }
                    }
                }
            }

            // Weight & Speed/Stamina Impact
            Text(
                text = I18n.tf("op_weight_readout", weightKg, speedPct, stamPct),
                style = MaterialTheme.typography.labelSmall,
                color = if (weightKg > 28f) StatusRed else StatusGreen,
                modifier = Modifier.fillMaxWidth().background(BgDark).border(1.dp, BorderSlate).padding(8.dp)
            )
        }

        // Right 3D Operator Turntable
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        if (zoomChange != 1f) {
                            cam.zoom = (cam.zoom * zoomChange).coerceIn(0.6f, 3.0f)
                        } else {
                            cam.velYaw = pan.x * 0.25f
                            cam.velPitch = pan.y * 0.20f
                            cam.yawDeg += pan.x * 0.35f
                            cam.pitchDeg = (cam.pitchDeg + pan.y * 0.25f).coerceIn(-55f, 55f)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { engine.setOperatorPreset(OperatorPreset.FULL_BODY) })
                }
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OperatorPreset.entries.forEach { preset ->
                    val key = when (preset) {
                        OperatorPreset.FULL_BODY -> "preset_body"
                        OperatorPreset.HEAD -> "preset_head"
                        OperatorPreset.FACE -> "preset_face"
                        OperatorPreset.TORSO -> "preset_torso"
                        OperatorPreset.LEGS -> "preset_legs"
                        OperatorPreset.WEAPON -> "preset_weapon"
                    }
                    Box(
                        modifier = Modifier
                            .background(SurfaceDark.copy(alpha = 0.9f))
                            .border(1.dp, BorderSlate)
                            .clickable { engine.setOperatorPreset(preset) }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(I18n.t(key), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
                Box(
                    modifier = Modifier
                        .background(AmberAccent)
                        .clickable { engine.closeStudioToHq() }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("operator_close_btn")
                ) {
                    Text(I18n.t("back"), style = MaterialTheme.typography.labelLarge, color = BgDark)
                }
            }
        }
    }
}

@Composable
private fun CycleRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgDark)
            .border(1.dp, BorderSlate)
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = AmberAccent)
    }
}

@Composable
private fun GearSelectRow(title: String, meta: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) AmberAccent.copy(alpha = 0.14f) else BgDark)
            .border(1.dp, if (selected) AmberAccent else BorderSlate)
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        Text(meta, style = MaterialTheme.typography.labelSmall, color = if (selected) AmberAccent else TextSecondary)
    }
}
