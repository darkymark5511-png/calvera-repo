package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.FireMode
import com.example.core.I18n
import com.example.core.WeaponTuning
import com.example.data.CatalogDB
import com.example.data.WeaponCategory
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.render.ArmoryPreset
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ArmoryStudioOverlay(
    state: UiState,
    engine: GameEngine
) {
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        I18n.t("tab_primary"),
        I18n.t("tab_sidearm"),
        I18n.t("tab_non_lethal"),
        I18n.t("tab_grenades"),
        I18n.t("tab_equipment"),
        I18n.t("tab_attachments")
    )
    val cam = engine.glRenderer.armoryCam
    val equippedPrimary = CatalogDB.findWeapon(state.save.loadout.primaryId) ?: CatalogDB.primaries.first()
    val tuning = state.save.loadout.weaponTunings[equippedPrimary.id] ?: WeaponTuning()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left Catalog & Tuning Panel
        Column(
            modifier = Modifier
                .width(344.dp)
                .fillMaxHeight()
                .background(SurfaceDark.copy(alpha = 0.94f))
                .border(1.dp, BorderSlate)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(I18n.t("armory_title"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
                Text(I18n.tf("status_credits", state.save.credits), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
            }

            // Category Tabs + Tuning Button
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                tabs.chunked(3).forEachIndexed { rowIdx, rowTabs ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        rowTabs.forEachIndexed { colIdx, label ->
                            val idx = rowIdx * 3 + colIdx
                            val selected = activeTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (selected) AmberAccent else BgDark)
                                    .border(1.dp, if (selected) AmberAccent else BorderSlate)
                                    .clickable { activeTab = idx }
                                    .minimumInteractiveComponentSize()
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) BgDark else TextPrimary, maxLines = 1)
                            }
                        }
                    }
                }
                val tuningSelected = activeTab == 6
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (tuningSelected) AmberAccent else BgDark)
                        .border(1.dp, if (tuningSelected) AmberAccent else BorderSlate)
                        .clickable { activeTab = 6 }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 6.dp)
                        .testTag("armory_tuning_tab"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = LucideIcons.SlidersHorizontal,
                        contentDescription = null,
                        tint = if (tuningSelected) BgDark else AmberAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${I18n.t("armory_tune_btn")} — ${equippedPrimary.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (tuningSelected) BgDark else AmberAccent,
                        maxLines = 1
                    )
                }
            }

            if (state.errorToastKey.isNotEmpty()) {
                Text(
                    text = I18n.t(state.errorToastKey),
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusRed,
                    modifier = Modifier.fillMaxWidth().background(BgDark).border(1.dp, StatusRed).padding(6.dp)
                )
            }

            // Item List or Live Weapon Tuning Workbench
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (activeTab) {
                    0, 1, 2 -> {
                        val list = when (activeTab) {
                            0 -> CatalogDB.primaries
                            1 -> CatalogDB.sidearms
                            else -> CatalogDB.nonLethals
                        }
                        items(list, key = { it.id }) { w ->
                            val unlocked = engine.isItemUnlocked(w.id)
                            val equipped = when (w.category) {
                                WeaponCategory.PRIMARY -> state.save.loadout.primaryId == w.id
                                WeaponCategory.SIDEARM -> state.save.loadout.sidearmId == w.id
                                WeaponCategory.NON_LETHAL -> state.save.loadout.nonLethalId == w.id
                            }
                            CatalogItemRow(
                                title = w.name,
                                subtitle = "${w.manufacturer} | ${w.caliber} | ${w.weightKg} kg",
                                unlocked = unlocked,
                                equipped = equipped,
                                price = w.price,
                                onClick = {
                                    engine.buyOrEquipItem(w.id, w.price) { s ->
                                        val nextLoadout = when (w.category) {
                                            WeaponCategory.PRIMARY -> s.loadout.copy(primaryId = w.id)
                                            WeaponCategory.SIDEARM -> s.loadout.copy(sidearmId = w.id)
                                            WeaponCategory.NON_LETHAL -> s.loadout.copy(nonLethalId = w.id)
                                        }
                                        s.copy(loadout = nextLoadout)
                                    }
                                }
                            )
                        }
                    }
                    3 -> {
                        items(CatalogDB.grenades, key = { it.id }) { g ->
                            val unlocked = engine.isItemUnlocked(g.id)
                            val equipped = state.save.loadout.grenadeId == g.id
                            CatalogItemRow(
                                title = g.name,
                                subtitle = "${g.manufacturer} | ${g.radiusM}m | ${g.durationSec}s",
                                unlocked = unlocked,
                                equipped = equipped,
                                price = g.price,
                                onClick = {
                                    engine.buyOrEquipItem(g.id, g.price) { s ->
                                        s.copy(loadout = s.loadout.copy(grenadeId = g.id))
                                    }
                                }
                            )
                        }
                    }
                    4 -> {
                        items(CatalogDB.equipment, key = { it.id }) { eq ->
                            val unlocked = engine.isItemUnlocked(eq.id)
                            val equipped = eq.id in state.save.loadout.equipmentIds
                            CatalogItemRow(
                                title = eq.name,
                                subtitle = "${eq.manufacturer} | ${eq.weightKg} kg",
                                unlocked = unlocked,
                                equipped = equipped,
                                price = eq.price,
                                onClick = {
                                    engine.buyOrEquipItem(eq.id, eq.price) { s ->
                                        val list = s.loadout.equipmentIds.toMutableList()
                                        if (eq.id in list) list.remove(eq.id) else list.add(eq.id)
                                        s.copy(loadout = s.loadout.copy(equipmentIds = list))
                                    }
                                }
                            )
                        }
                    }
                    5 -> {
                        items(CatalogDB.attachments, key = { it.id }) { at ->
                            val unlocked = engine.isItemUnlocked(at.id)
                            val slotKey = at.slot.name.lowercase()
                            val equipped = state.save.loadout.primaryAttachments[slotKey] == at.id
                            val compat = CatalogDB.isAttachmentCompatible(state.save.loadout.primaryId, at.id)
                            CatalogItemRow(
                                title = at.name,
                                subtitle = "${at.slot.name} | ${if (compat) at.manufacturer else "Incompatible"}",
                                unlocked = unlocked,
                                equipped = equipped,
                                price = at.price,
                                onClick = { engine.equipPrimaryAttachment(at.id) }
                            )
                        }
                    }
                    6 -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BgDark)
                                    .border(1.dp, BorderSlate)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(I18n.t("tune_fire_mode"), style = MaterialTheme.typography.labelMedium, color = AmberAccent)
                                val currentMode = tuning.preferredFireMode ?: equippedPrimary.fireModes.first()
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    equippedPrimary.fireModes.forEach { fm ->
                                        val selected = currentMode == fm
                                        val labelKey = when (fm) {
                                            FireMode.SEMI -> "fire_mode_semi"
                                            FireMode.BURST -> "fire_mode_burst"
                                            FireMode.AUTO -> "fire_mode_auto"
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(if (selected) AmberAccent else SurfaceDark)
                                                .border(1.dp, if (selected) AmberAccent else BorderSlate)
                                                .clickable {
                                                    engine.updateWeaponTuning(equippedPrimary.id, tuning.copy(preferredFireMode = fm))
                                                }
                                                .minimumInteractiveComponentSize()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(I18n.t(labelKey), style = MaterialTheme.typography.labelSmall, color = if (selected) BgDark else TextPrimary)
                                        }
                                    }
                                }

                                TuningSlider(
                                    label = "${I18n.t("tune_rail_offset")}: ${"%+.1f".format(tuning.opticRailOffset * 100f)} cm",
                                    value = tuning.opticRailOffset,
                                    range = -0.05f..0.05f
                                ) { v ->
                                    engine.updateWeaponTuning(equippedPrimary.id, tuning.copy(opticRailOffset = v))
                                }

                                TuningSlider(
                                    label = "${I18n.t("tune_zoom_trim")}: ${"%.2fx".format(tuning.opticZoomTrim)}",
                                    value = tuning.opticZoomTrim,
                                    range = 0.85f..1.15f
                                ) { v ->
                                    engine.updateWeaponTuning(equippedPrimary.id, tuning.copy(opticZoomTrim = v))
                                }

                                TuningSlider(
                                    label = "${I18n.t("tune_stock_pull")}: ${"%+.1f".format(tuning.stockPullOffset * 100f)} cm",
                                    value = tuning.stockPullOffset,
                                    range = -0.04f..0.04f
                                ) { v ->
                                    engine.updateWeaponTuning(equippedPrimary.id, tuning.copy(stockPullOffset = v))
                                }

                                TuningSlider(
                                    label = "${I18n.t("tune_recoil_bias")}: ${(tuning.gasRecoilBias * 100f).toInt()}%",
                                    value = tuning.gasRecoilBias,
                                    range = 0.80f..1.20f
                                ) { v ->
                                    engine.updateWeaponTuning(equippedPrimary.id, tuning.copy(gasRecoilBias = v))
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SurfaceDark)
                                        .border(1.dp, BorderSlate)
                                        .clickable { engine.updateWeaponTuning(equippedPrimary.id, WeaponTuning()) }
                                        .minimumInteractiveComponentSize()
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(I18n.t("tune_reset"), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right 3D Turntable Gesture Area + Camera Presets + Stat Bars + Recoil Preview
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        if (zoomChange != 1f) {
                            cam.zoom = (cam.zoom * zoomChange).coerceIn(0.6f, 2.8f)
                            cam.panX = (cam.panX - pan.x * 0.001f).coerceIn(-0.4f, 0.4f)
                            cam.panY = (cam.panY + pan.y * 0.001f).coerceIn(-0.4f, 0.4f)
                        } else {
                            cam.velYaw = pan.x * 0.25f
                            cam.velPitch = pan.y * 0.20f
                            cam.yawDeg += pan.x * 0.35f
                            cam.pitchDeg = (cam.pitchDeg + pan.y * 0.25f).coerceIn(-65f, 65f)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { engine.setArmoryPreset(ArmoryPreset.FULL) })
                }
        ) {
            // Top Camera Presets & Close button
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ArmoryPreset.entries.forEach { preset ->
                    Box(
                        modifier = Modifier
                            .background(SurfaceDark.copy(alpha = 0.9f))
                            .border(1.dp, BorderSlate)
                            .clickable { engine.setArmoryPreset(preset) }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(I18n.t("preset_${preset.name.lowercase()}"), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
                Box(
                    modifier = Modifier
                        .background(AmberAccent)
                        .clickable { engine.closeStudioToHq() }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("armory_close_btn")
                ) {
                    Text(I18n.t("back"), style = MaterialTheme.typography.labelLarge, color = BgDark)
                }
            }

            // Bottom Weapon Stat Bars + Live Tuned Recoil Pattern Preview
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(SurfaceDark.copy(alpha = 0.92f))
                    .border(1.dp, BorderSlate)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(equippedPrimary.name, style = MaterialTheme.typography.titleMedium, color = AmberAccent)
                    StatBarRow(I18n.t("stat_damage"), equippedPrimary.damage / 110f, "${equippedPrimary.damage.toInt()}")
                    StatBarRow(I18n.t("stat_range"), equippedPrimary.effectiveRange / 240f, "${equippedPrimary.effectiveRange.toInt()}m")
                    StatBarRow(I18n.t("stat_rpm"), equippedPrimary.rpm / 900f, "${equippedPrimary.rpm}")
                    StatBarRow(
                        label = I18n.t("stat_control"),
                        fraction = (1.1f - equippedPrimary.recoilKick * tuning.gasRecoilBias).coerceIn(0.1f, 1f),
                        valueText = "${equippedPrimary.magSize}rd"
                    )
                }

                // Live Recoil Pattern Canvas reflecting WeaponTuning.gasRecoilBias
                val pattern = remember(equippedPrimary.id, tuning.gasRecoilBias) {
                    CatalogDB.recoilPattern(equippedPrimary.id, recoilMult = tuning.gasRecoilBias)
                }
                Canvas(
                    modifier = Modifier
                        .size(78.dp)
                        .background(BgDark)
                        .border(1.dp, BorderSlate)
                ) {
                    val cx = size.width * 0.5f
                    val by = size.height * 0.88f
                    pattern.forEachIndexed { idx, (rx, ry) ->
                        val px = cx + rx * 12f
                        val py = by - ry * 7f
                        drawCircle(
                            color = if (idx == 0) StatusGreen else AmberAccent,
                            radius = 2.5.dp.toPx(),
                            center = Offset(px.coerceIn(6f, size.width - 6f), py.coerceIn(6f, size.height - 6f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TuningSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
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
private fun CatalogItemRow(
    title: String,
    subtitle: String,
    unlocked: Boolean,
    equipped: Boolean,
    price: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (equipped) AmberAccent.copy(alpha = 0.14f) else BgDark)
            .border(1.dp, if (equipped) AmberAccent else BorderSlate)
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = when {
                equipped -> I18n.t("equipped")
                unlocked -> I18n.t("equip")
                else -> I18n.tf("buy", price)
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (equipped) AmberAccent else if (unlocked) StatusGreen else TextPrimary
        )
    }
}

@Composable
private fun StatBarRow(label: String, fraction: Float, valueText: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(38.dp))
        Box(modifier = Modifier.weight(1f).height(6.dp).background(BgDark).border(1.dp, BorderSlate)) {
            Box(modifier = Modifier.fillMaxWidth(fraction.coerceIn(0.05f, 1f)).fillMaxHeight().background(AmberAccent))
        }
        Text(valueText, style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.width(42.dp))
    }
}
