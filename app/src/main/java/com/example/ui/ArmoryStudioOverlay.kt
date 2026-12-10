package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.FireMode
import com.example.core.I18n
import com.example.core.WeaponTuning
import com.example.data.AttachmentSlot
import com.example.data.CatalogDB
import com.example.data.GearDB
import com.example.data.RosterDB
import com.example.data.WeaponCategory
import com.example.data.WeaponClass
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.render.ArmoryPreset
import com.example.render.OperatorPreset
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val StudioPanelBg = Color(0xDC080A0E)
private val StudioItemBg = Color(0xFF10141B)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArmoryStudioOverlay(
    state: UiState,
    engine: GameEngine
) {
    val targetId = state.armoryTargetId
    val targetPrimaryId = engine.targetPrimaryWeaponId(state.save, targetId)
    val targetAp = engine.targetAppearance(state.save, targetId)

    LaunchedEffect(targetId) {
        engine.glRenderer.armoryInspectWeaponId = targetPrimaryId
    }

    // Loadout left groups: 0=WEAPONS, 1=ARMOR & MUNITIONS, 2=HEADWEAR
    var activeGroup by remember { mutableIntStateOf(0) }
    var showTuning by remember { mutableStateOf(false) }
    var activeAttachGroup by remember { mutableIntStateOf(-1) }

    val inspectedWeaponId = engine.glRenderer.armoryInspectWeaponId ?: targetPrimaryId
    val inspectedWeapon = CatalogDB.findWeapon(inspectedWeaponId)
        ?: CatalogDB.findWeapon(targetPrimaryId)
        ?: CatalogDB.primaries.first()
    val equippedPrimary = CatalogDB.findWeapon(targetPrimaryId) ?: CatalogDB.primaries.first()
    val tuning = state.save.loadout.weaponTunings[inspectedWeapon.id] ?: WeaponTuning()
    val inspectOp = state.armoryInspectOperator

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // TOP UNIFIED HEADER STRIP: [LOADOUT | CUSTOMIZATION] + Squad Target Chips + Presets + Back
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanelBg, RoundedCornerShape(6.dp))
                .border(1.dp, BorderSlate.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Mode Tabs: LOADOUT | CUSTOMIZATION
            Row(
                modifier = Modifier
                    .background(StudioItemBg, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
            ) {
                TopTabChip(
                    label = I18n.t("armory_tab_loadout"),
                    selected = state.armoryTab == 0,
                    tag = "armory_tab_loadout",
                    onClick = { engine.setArmoryTab(0) }
                )
                TopTabChip(
                    label = I18n.t("armory_tab_customization"),
                    selected = state.armoryTab == 1,
                    tag = "armory_tab_customization",
                    onClick = { engine.setArmoryTab(1) }
                )
            }

            // Squad Target Selector (SELF + Squadmates) + Presets
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TargetChip(
                    label = I18n.t("armory_target_self"),
                    selected = targetId == "SELF",
                    tag = "armory_target_SELF",
                    onClick = { engine.setArmoryTarget("SELF") }
                )
                state.save.selectedSquadIds.forEach { sqId ->
                    val callsign = RosterDB.find(sqId)?.callsign?.uppercase() ?: sqId.uppercase()
                    TargetChip(
                        label = callsign,
                        selected = targetId == sqId,
                        tag = "armory_target_$sqId",
                        onClick = { engine.setArmoryTarget(sqId) }
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${I18n.t("armory_presets_lbl")}:",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextMuted
                )
                listOf("CQB", "STEALTH", "HEAVY").forEach { presetName ->
                    val pKey = "armory_preset_${presetName.lowercase()}"
                    Box(
                        modifier = Modifier
                            .background(StudioItemBg, RoundedCornerShape(4.dp))
                            .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
                            .clickable { engine.applyArmoryPreset(presetName) }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("armory_preset_${presetName.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(I18n.t(pKey), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = AmberAccent)
                    }
                }
            }

            Text(
                text = I18n.tf("status_credits", state.save.credits),
                style = MaterialTheme.typography.labelMedium,
                color = AmberAccent
            )

            Box(
                modifier = Modifier
                    .background(AmberAccent, RoundedCornerShape(4.dp))
                    .clickable { engine.closeStudioToHq() }
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("armory_close_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(I18n.t("back"), style = MaterialTheme.typography.labelLarge, color = BgDark)
            }
        }

        // MAIN 3-COLUMN STUDIO BODY (28% / 44% / 28%)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT COLUMN (28%): Equipment & Gear OR Operator Customization
            Column(
                modifier = Modifier
                    .weight(0.28f)
                    .fillMaxHeight()
                    .background(StudioPanelBg, RoundedCornerShape(6.dp))
                    .border(1.dp, BorderSlate.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.errorToastKey.isNotEmpty()) {
                    Text(
                        text = I18n.t(state.errorToastKey),
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusRed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BgDark, RoundedCornerShape(4.dp))
                            .border(1.dp, StatusRed, RoundedCornerShape(4.dp))
                            .padding(6.dp)
                    )
                }

                if (state.armoryTab == 0) {
                    // Clean 3-button section tabs: WEAPONS | ARMOR & MUNITIONS | HEADWEAR
                    val groups = listOf(
                        I18n.t("armory_grp_weapons"),
                        I18n.t("armory_grp_armor"),
                        I18n.t("armory_grp_headwear")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        groups.forEachIndexed { idx, label ->
                            val selected = activeGroup == idx
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) AmberAccent else StudioItemBg, RoundedCornerShape(4.dp))
                                    .border(1.dp, if (selected) AmberAccent else BorderSlate, RoundedCornerShape(4.dp))
                                    .clickable { activeGroup = idx }
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("armory_group_btn_$idx"),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                    color = if (selected) BgDark else TextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when (activeGroup) {
                            0 -> {
                                items(CatalogDB.primaries, key = { it.id }) { w ->
                                    val unlocked = engine.isItemUnlocked(w.id)
                                    val equipped = targetPrimaryId == w.id
                                    CatalogItemRow(
                                        title = w.name,
                                        subtitle = "${w.caliber} | ${w.weightKg} kg",
                                        weaponClass = w.weaponClass,
                                        unlocked = unlocked,
                                        equipped = equipped,
                                        price = w.price,
                                        onClick = {
                                            engine.glRenderer.armoryInspectWeaponId = w.id
                                            engine.equipTargetWeapon(w)
                                        }
                                    )
                                }
                                if (targetId == "SELF") {
                                    items(CatalogDB.sidearms, key = { it.id }) { w ->
                                        val unlocked = engine.isItemUnlocked(w.id)
                                        val equipped = state.save.loadout.sidearmId == w.id
                                        CatalogItemRow(
                                            title = w.name,
                                            subtitle = "${w.caliber} | ${w.weightKg} kg",
                                            weaponClass = w.weaponClass,
                                            unlocked = unlocked,
                                            equipped = equipped,
                                            price = w.price,
                                            onClick = {
                                                engine.glRenderer.armoryInspectWeaponId = w.id
                                                engine.equipTargetWeapon(w)
                                            }
                                        )
                                    }
                                    items(CatalogDB.nonLethals, key = { it.id }) { w ->
                                        val unlocked = engine.isItemUnlocked(w.id)
                                        val equipped = state.save.loadout.nonLethalId == w.id
                                        CatalogItemRow(
                                            title = w.name,
                                            subtitle = "${w.caliber} | ${w.weightKg} kg",
                                            weaponClass = w.weaponClass,
                                            unlocked = unlocked,
                                            equipped = equipped,
                                            price = w.price,
                                            onClick = {
                                                engine.glRenderer.armoryInspectWeaponId = w.id
                                                engine.equipTargetWeapon(w)
                                            }
                                        )
                                    }
                                }
                            }
                            1 -> {
                                if (targetId == "SELF") {
                                    items(CatalogDB.equipment, key = { it.id }) { eq ->
                                        val unlocked = engine.isItemUnlocked(eq.id)
                                        val equipped = eq.id in state.save.loadout.equipmentIds
                                        CatalogItemRow(
                                            title = eq.name,
                                            subtitle = "${eq.manufacturer} | ${eq.weightKg} kg",
                                            weaponClass = null,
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
                                    items(CatalogDB.grenades, key = { it.id }) { g ->
                                        val unlocked = engine.isItemUnlocked(g.id)
                                        val equipped = state.save.loadout.grenadeId == g.id
                                        CatalogItemRow(
                                            title = g.name,
                                            subtitle = "${g.type} | ${g.radiusM}m | ${g.durationSec}s",
                                            weaponClass = null,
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
                                items(GearDB.torsoArmors, key = { it.id }) { armor ->
                                    val equipped = targetAp.torsoArmorId == armor.id
                                    CatalogItemRow(
                                        title = armor.name,
                                        subtitle = "${armor.slot} | ${armor.weightKg} kg",
                                        weaponClass = null,
                                        unlocked = true,
                                        equipped = equipped,
                                        price = 0,
                                        onClick = {
                                            engine.setArmoryInspectOperator(true)
                                            engine.updateTargetAppearance { it.copy(torsoArmorId = armor.id) }
                                        }
                                    )
                                }
                                items(GearDB.limbGuards, key = { it.id }) { limb ->
                                    val equipped = targetAp.limbGuardId == limb.id
                                    CatalogItemRow(
                                        title = limb.name,
                                        subtitle = "${limb.slot} | ${limb.weightKg} kg",
                                        weaponClass = null,
                                        unlocked = true,
                                        equipped = equipped,
                                        price = 0,
                                        onClick = {
                                            engine.setArmoryInspectOperator(true)
                                            engine.updateTargetAppearance { it.copy(limbGuardId = limb.id) }
                                        }
                                    )
                                }
                            }
                            else -> {
                                items(GearDB.helmets, key = { it.id }) { helm ->
                                    val equipped = targetAp.helmetId == helm.id
                                    CatalogItemRow(
                                        title = helm.name,
                                        subtitle = "${helm.slot} | ${helm.weightKg} kg",
                                        weaponClass = null,
                                        unlocked = true,
                                        equipped = equipped,
                                        price = 0,
                                        onClick = {
                                            engine.setArmoryInspectOperator(true)
                                            engine.updateTargetAppearance { it.copy(helmetId = helm.id) }
                                        }
                                    )
                                }
                                items(GearDB.masks, key = { it.id }) { mask ->
                                    val equipped = targetAp.maskId == mask.id
                                    CatalogItemRow(
                                        title = mask.name,
                                        subtitle = if (mask.blocksGas) "Gas Seal | ${mask.weightKg} kg" else "${mask.weightKg} kg",
                                        weaponClass = null,
                                        unlocked = true,
                                        equipped = equipped,
                                        price = 0,
                                        onClick = {
                                            engine.setArmoryInspectOperator(true)
                                            engine.updateTargetAppearance { it.copy(maskId = mask.id) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // CUSTOMIZATION TAB: Looks, Skin Tone, Body Build, Hair/Beard, Uniform & Accessories
                    val weightKg = GearDB.computeTotalWeightKg(state.save.loadout, targetAp)
                    val speedPct = GearDB.speedMultiplierForWeight(weightKg) * 100f
                    val stamPct = GearDB.staminaMultiplierForWeight(weightKg) * 100f

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (targetId == "SELF") {
                            item {
                                Text(I18n.t("op_name_label"), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                OutlinedTextField(
                                    value = targetAp.customName,
                                    onValueChange = { txt -> engine.updateTargetAppearance { it.copy(customName = txt.take(28)) } },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        item {
                            Text("SKIN TONE", style = MaterialTheme.typography.labelSmall, color = AmberAccent)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GearDB.skinTones.forEachIndexed { idx, argb ->
                                    val selected = (targetAp.skinToneIdx % GearDB.skinTones.size) == idx
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .background(Color(argb), CircleShape)
                                            .border(if (selected) 2.dp else 1.dp, if (selected) AmberAccent else BorderSlate, CircleShape)
                                            .clickable {
                                                engine.setArmoryInspectOperator(true)
                                                engine.updateTargetAppearance { it.copy(skinToneIdx = idx) }
                                            }
                                            .testTag("armory_skin_swatch_$idx")
                                    )
                                }
                            }
                        }
                        item {
                            CycleCompactRow("HAIRSTYLE", GearDB.hairStyles[targetAp.hairIdx % GearDB.hairStyles.size]) {
                                engine.setArmoryInspectOperator(true)
                                engine.updateTargetAppearance { it.copy(hairIdx = (it.hairIdx + 1) % GearDB.hairStyles.size) }
                            }
                        }
                        item {
                            CycleCompactRow("FACIAL HAIR", GearDB.facialHairs[targetAp.facialHairIdx % GearDB.facialHairs.size]) {
                                engine.setArmoryInspectOperator(true)
                                engine.updateTargetAppearance { it.copy(facialHairIdx = (it.facialHairIdx + 1) % GearDB.facialHairs.size) }
                            }
                        }
                        item {
                            CycleCompactRow("BODY BUILD", targetAp.bodyBuild.uppercase()) {
                                engine.setArmoryInspectOperator(true)
                                val nextIdx = (GearDB.bodyBuilds.indexOf(targetAp.bodyBuild) + 1) % GearDB.bodyBuilds.size
                                engine.updateTargetAppearance { it.copy(bodyBuild = GearDB.bodyBuilds[nextIdx]) }
                            }
                        }
                        item {
                            Text("HEIGHT: ${targetAp.heightCm} CM", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Slider(
                                value = targetAp.heightCm.toFloat(),
                                onValueChange = { h -> engine.updateTargetAppearance { it.copy(heightCm = h.toInt()) } },
                                valueRange = 172f..196f,
                                colors = SliderDefaults.colors(thumbColor = AmberAccent, activeTrackColor = AmberAccent)
                            )
                        }
                        item {
                            Text(I18n.t("op_uniform").uppercase(), style = MaterialTheme.typography.labelSmall, color = AmberAccent)
                        }
                        items(GearDB.uniforms, key = { it.id }) { uni ->
                            CatalogItemRow(
                                title = uni.name,
                                subtitle = "${uni.weightKg} kg",
                                weaponClass = null,
                                unlocked = true,
                                equipped = targetAp.uniformId == uni.id,
                                price = 0,
                                onClick = {
                                    engine.setArmoryInspectOperator(true)
                                    engine.updateTargetAppearance { it.copy(uniformId = uni.id) }
                                }
                            )
                        }
                        item {
                            Text(I18n.t("op_accessories").uppercase(), style = MaterialTheme.typography.labelSmall, color = AmberAccent)
                        }
                        items(GearDB.accessories, key = { it.id }) { acc ->
                            val active = acc.id in targetAp.accessoryIds
                            CatalogItemRow(
                                title = acc.name,
                                subtitle = "${acc.tag} | ${acc.weightKg} kg",
                                weaponClass = null,
                                unlocked = true,
                                equipped = active,
                                price = 0,
                                onClick = {
                                    engine.setArmoryInspectOperator(true)
                                    engine.updateTargetAppearance { cur ->
                                        val next = cur.accessoryIds.toMutableList()
                                        if (acc.id in next) next.remove(acc.id) else next.add(acc.id)
                                        cur.copy(accessoryIds = next)
                                    }
                                }
                            )
                        }
                    }

                    Text(
                        text = I18n.tf("op_weight_readout", weightKg, speedPct, stamPct),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (weightKg > 28f) StatusRed else StatusGreen
                    )
                }
            }

            // CENTER COLUMN (44%): Completely Unobstructed 3D Turntable + Bottom View/Preset Bar
            Box(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight()
                    .pointerInput(inspectOp) {
                        detectTransformGestures { _, pan, zoomChange, _ ->
                            val cam = if (inspectOp) engine.glRenderer.operatorCam else engine.glRenderer.armoryCam
                            if (zoomChange != 1f) {
                                cam.zoom = (cam.zoom * zoomChange).coerceIn(0.6f, 3.0f)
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
                    .pointerInput(inspectOp) {
                        detectTapGestures(onDoubleTap = {
                            if (inspectOp) engine.setOperatorPreset(OperatorPreset.FULL_BODY)
                            else engine.setArmoryPreset(ArmoryPreset.FULL)
                        })
                    }
            ) {
                // Bottom floating View Toggle (OPERATOR / WEAPON) + Camera Presets
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = I18n.t("armory_drag_hint"),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextMuted
                    )

                    Row(
                        modifier = Modifier
                            .background(StudioPanelBg, RoundedCornerShape(4.dp))
                            .border(1.dp, BorderSlate, RoundedCornerShape(4.dp)),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .background(if (inspectOp) AmberAccent else Color.Transparent)
                                .clickable { engine.setArmoryInspectOperator(true) }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("armory_view_operator_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(I18n.t("armory_view_operator"), style = MaterialTheme.typography.labelSmall, color = if (inspectOp) BgDark else TextPrimary)
                        }
                        Box(
                            modifier = Modifier
                                .background(if (!inspectOp) AmberAccent else Color.Transparent)
                                .clickable { engine.setArmoryInspectOperator(false) }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("armory_view_weapon_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(I18n.t("armory_view_weapon"), style = MaterialTheme.typography.labelSmall, color = if (!inspectOp) BgDark else TextPrimary)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (inspectOp) {
                            OperatorPreset.entries.forEach { preset ->
                                val key = when (preset) {
                                    OperatorPreset.FULL_BODY -> "preset_body"
                                    OperatorPreset.HEAD -> "preset_head"
                                    OperatorPreset.FACE -> "preset_face"
                                    OperatorPreset.TORSO -> "preset_torso"
                                    OperatorPreset.LEGS -> "preset_legs"
                                    OperatorPreset.WEAPON -> "preset_weapon"
                                }
                                PresetPill(I18n.t(key)) { engine.setOperatorPreset(preset) }
                            }
                        } else {
                            ArmoryPreset.entries.forEach { preset ->
                                PresetPill(I18n.t("preset_${preset.name.lowercase()}")) {
                                    engine.setArmoryPreset(preset)
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT COLUMN (28%): Class Label, Bold Name, Description, Telemetry & Attachments / Tuning
            Column(
                modifier = Modifier
                    .weight(0.28f)
                    .fillMaxHeight()
                    .background(StudioPanelBg, RoundedCornerShape(6.dp))
                    .border(1.dp, BorderSlate.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = I18n.t(CatalogDB.weaponClassLabelKey(inspectedWeapon.weaponClass)),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.1.sp),
                            color = TextSecondary,
                            maxLines = 1
                        )
                        Text(
                            text = inspectedWeapon.name.uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = AmberAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${inspectedWeapon.caliber} | ${inspectedWeapon.weightKg} kg",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        modifier = Modifier
                            .background(if (showTuning) AmberAccent else StudioItemBg, RoundedCornerShape(4.dp))
                            .border(1.dp, if (showTuning) AmberAccent else BorderSlate, RoundedCornerShape(4.dp))
                            .clickable { showTuning = !showTuning }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("armory_tuning_tab"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.SlidersHorizontal,
                            contentDescription = I18n.t("armory_tune_btn"),
                            tint = if (showTuning) BgDark else AmberAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = I18n.t("armory_tune_btn"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showTuning) BgDark else AmberAccent
                        )
                    }
                }

                Text(
                    text = I18n.t(CatalogDB.weaponDescriptionKey(inspectedWeapon.weaponClass)),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = TextSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )

                if (showTuning) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(I18n.t("tune_fire_mode"), style = MaterialTheme.typography.labelMedium, color = AmberAccent)
                        val currentMode = tuning.preferredFireMode ?: inspectedWeapon.fireModes.first()
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            inspectedWeapon.fireModes.forEach { fm ->
                                val selected = currentMode == fm
                                val labelKey = when (fm) {
                                    FireMode.SEMI -> "fire_mode_semi"
                                    FireMode.BURST -> "fire_mode_burst"
                                    FireMode.AUTO -> "fire_mode_auto"
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(if (selected) AmberAccent else StudioItemBg, RoundedCornerShape(4.dp))
                                        .border(1.dp, if (selected) AmberAccent else BorderSlate, RoundedCornerShape(4.dp))
                                        .clickable {
                                            engine.updateWeaponTuning(inspectedWeapon.id, tuning.copy(preferredFireMode = fm))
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
                        ) { v -> engine.updateWeaponTuning(inspectedWeapon.id, tuning.copy(opticRailOffset = v)) }

                        TuningSlider(
                            label = "${I18n.t("tune_zoom_trim")}: ${"%.2fx".format(tuning.opticZoomTrim)}",
                            value = tuning.opticZoomTrim,
                            range = 0.85f..1.15f
                        ) { v -> engine.updateWeaponTuning(inspectedWeapon.id, tuning.copy(opticZoomTrim = v)) }

                        TuningSlider(
                            label = "${I18n.t("tune_stock_pull")}: ${"%+.1f".format(tuning.stockPullOffset * 100f)} cm",
                            value = tuning.stockPullOffset,
                            range = -0.04f..0.04f
                        ) { v -> engine.updateWeaponTuning(inspectedWeapon.id, tuning.copy(stockPullOffset = v)) }

                        TuningSlider(
                            label = "${I18n.t("tune_recoil_bias")}: ${(tuning.gasRecoilBias * 100f).toInt()}%",
                            value = tuning.gasRecoilBias,
                            range = 0.80f..1.20f
                        ) { v -> engine.updateWeaponTuning(inspectedWeapon.id, tuning.copy(gasRecoilBias = v)) }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioItemBg, RoundedCornerShape(4.dp))
                                .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
                                .clickable { engine.updateWeaponTuning(inspectedWeapon.id, WeaponTuning()) }
                                .minimumInteractiveComponentSize()
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(I18n.t("tune_reset"), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                } else {
                    // Compact Telemetry Bars + Recoil Plot
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            StatBarRow(I18n.t("stat_damage"), inspectedWeapon.damage / 110f, "${inspectedWeapon.damage.toInt()}")
                            StatBarRow(I18n.t("stat_range"), inspectedWeapon.effectiveRange / 240f, "${inspectedWeapon.effectiveRange.toInt()}m")
                            StatBarRow(I18n.t("stat_rpm"), inspectedWeapon.rpm / 900f, "${inspectedWeapon.rpm}")
                            StatBarRow(
                                label = I18n.t("stat_control"),
                                fraction = (1.1f - inspectedWeapon.recoilKick * tuning.gasRecoilBias).coerceIn(0.1f, 1f),
                                valueText = "${inspectedWeapon.magSize}rd"
                            )
                        }

                        val pattern = remember(inspectedWeapon.id, tuning.gasRecoilBias) {
                            CatalogDB.recoilPattern(inspectedWeapon.id, recoilMult = tuning.gasRecoilBias)
                        }
                        Canvas(
                            modifier = Modifier
                                .size(58.dp)
                                .background(BgDark, RoundedCornerShape(4.dp))
                                .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
                        ) {
                            val cx = size.width * 0.5f
                            val by = size.height * 0.88f
                            pattern.forEachIndexed { idx, (rx, ry) ->
                                val px = cx + rx * 9f
                                val py = by - ry * 5.2f
                                drawCircle(
                                    color = if (idx == 0) StatusGreen else AmberAccent,
                                    radius = 2.dp.toPx(),
                                    center = Offset(px.coerceIn(4f, size.width - 4f), py.coerceIn(4f, size.height - 4f))
                                )
                            }
                        }
                    }

                    Text(
                        text = I18n.t("armory_attachments_hdr"),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                        color = AmberAccent
                    )

                    val slotGroups = listOf(
                        0 to (I18n.t("armory_slot_optic") to setOf(AttachmentSlot.OPTIC)),
                        1 to (I18n.t("armory_slot_muzzle") to setOf(AttachmentSlot.MUZZLE)),
                        2 to (I18n.t("armory_slot_underbarrel") to setOf(AttachmentSlot.GRIP, AttachmentSlot.MAGAZINE, AttachmentSlot.STOCK, AttachmentSlot.SLING)),
                        3 to (I18n.t("armory_slot_side_rail") to setOf(AttachmentSlot.LASER, AttachmentSlot.LIGHT))
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        maxItemsInEachRow = 2
                    ) {
                        slotGroups.forEach { (idx, meta) ->
                            val (slotLabel, allowedSlots) = meta
                            val selected = activeAttachGroup == idx
                            val mountedNames = allowedSlots.mapNotNull { slot ->
                                val id = state.save.loadout.primaryAttachments[slot.name.lowercase()]
                                id?.let { CatalogDB.findAttachment(it)?.name }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (selected) AmberAccent.copy(alpha = 0.18f) else StudioItemBg, RoundedCornerShape(4.dp))
                                    .border(1.dp, if (selected) AmberAccent else BorderSlate, RoundedCornerShape(4.dp))
                                    .clickable {
                                        activeAttachGroup = if (selected) -1 else idx
                                        engine.glRenderer.armoryInspectWeaponId = equippedPrimary.id
                                        engine.setArmoryInspectOperator(false)
                                    }
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("armory_slot_btn_$idx")
                            ) {
                                Text(slotLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = AmberAccent, maxLines = 1)
                                Text(
                                    text = mountedNames.firstOrNull() ?: I18n.t("armory_empty_slot"),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (mountedNames.isNotEmpty()) TextPrimary else TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    val filteredAttachments = remember(activeAttachGroup, equippedPrimary.id) {
                        if (activeAttachGroup < 0) {
                            CatalogDB.attachments.filter { CatalogDB.isAttachmentCompatible(equippedPrimary.id, it.id) }
                        } else {
                            val slots = slotGroups[activeAttachGroup].second.second
                            CatalogDB.attachments.filter {
                                it.slot in slots && CatalogDB.isAttachmentCompatible(equippedPrimary.id, it.id)
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredAttachments, key = { it.id }) { at ->
                            val unlocked = engine.isItemUnlocked(at.id)
                            val slotKey = at.slot.name.lowercase()
                            val equipped = state.save.loadout.primaryAttachments[slotKey] == at.id
                            CatalogItemRow(
                                title = at.name,
                                subtitle = "${at.slot.name} | ${at.manufacturer}",
                                weaponClass = null,
                                unlocked = unlocked,
                                equipped = equipped,
                                price = at.price,
                                onClick = {
                                    if (targetId != "SELF") {
                                        engine.setArmoryTarget("SELF")
                                    }
                                    engine.glRenderer.armoryInspectWeaponId = state.save.loadout.primaryId
                                    engine.setArmoryInspectOperator(false)
                                    engine.equipPrimaryAttachment(at.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopTabChip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(if (selected) AmberAccent else Color.Transparent, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) BgDark else TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun TargetChip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(if (selected) AmberAccent.copy(alpha = 0.22f) else StudioItemBg, RoundedCornerShape(4.dp))
            .border(1.dp, if (selected) AmberAccent else BorderSlate, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) AmberAccent else TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun CycleCompactRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioItemBg, RoundedCornerShape(4.dp))
            .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelSmall, color = AmberAccent)
    }
}

@Composable
private fun PresetPill(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(StudioPanelBg, RoundedCornerShape(4.dp))
            .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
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
    weaponClass: WeaponClass?,
    unlocked: Boolean,
    equipped: Boolean,
    price: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (equipped) AmberAccent.copy(alpha = 0.14f) else StudioItemBg, RoundedCornerShape(4.dp))
            .border(1.dp, if (equipped) AmberAccent else BorderSlate, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (weaponClass != null) {
            WeaponSilhouetteIcon(weaponClass = weaponClass, tint = if (equipped) AmberAccent else TextSecondary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            text = when {
                equipped -> I18n.t("equipped")
                unlocked -> I18n.t("equip")
                else -> I18n.tf("buy", price)
            },
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (equipped) AmberAccent else if (unlocked) StatusGreen else TextPrimary
        )
    }
}

@Composable
private fun WeaponSilhouetteIcon(weaponClass: WeaponClass, tint: Color) {
    Canvas(modifier = Modifier.size(width = 34.dp, height = 20.dp)) {
        val w = size.width
        val h = size.height
        val p = Path()
        when (weaponClass) {
            WeaponClass.PISTOL, WeaponClass.REVOLVER, WeaponClass.CED -> {
                p.moveTo(w * 0.18f, h * 0.25f)
                p.lineTo(w * 0.85f, h * 0.25f)
                p.lineTo(w * 0.85f, h * 0.45f)
                p.lineTo(w * 0.44f, h * 0.45f)
                p.lineTo(w * 0.34f, h * 0.88f)
                p.lineTo(w * 0.16f, h * 0.88f)
                p.close()
            }
            WeaponClass.SHOTGUN, WeaponClass.MARKSMAN, WeaponClass.BATTLE_RIFLE -> {
                p.moveTo(w * 0.05f, h * 0.38f)
                p.lineTo(w * 0.95f, h * 0.34f)
                p.lineTo(w * 0.95f, h * 0.46f)
                p.lineTo(w * 0.48f, h * 0.50f)
                p.lineTo(w * 0.44f, h * 0.78f)
                p.lineTo(w * 0.34f, h * 0.78f)
                p.lineTo(w * 0.32f, h * 0.54f)
                p.lineTo(w * 0.05f, h * 0.66f)
                p.close()
            }
            else -> {
                p.moveTo(w * 0.08f, h * 0.32f)
                p.lineTo(w * 0.88f, h * 0.32f)
                p.lineTo(w * 0.88f, h * 0.46f)
                p.lineTo(w * 0.56f, h * 0.48f)
                p.lineTo(w * 0.50f, h * 0.86f)
                p.lineTo(w * 0.40f, h * 0.86f)
                p.lineTo(w * 0.42f, h * 0.52f)
                p.lineTo(w * 0.28f, h * 0.54f)
                p.lineTo(w * 0.24f, h * 0.80f)
                p.lineTo(w * 0.15f, h * 0.80f)
                p.lineTo(w * 0.08f, h * 0.56f)
                p.close()
            }
        }
        drawPath(p, color = tint, style = Stroke(width = 1.4.dp.toPx()))
    }
}

@Composable
private fun StatBarRow(label: String, fraction: Float, valueText: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextSecondary, modifier = Modifier.width(34.dp))
        Box(modifier = Modifier.weight(1f).height(5.dp).background(BgDark).border(1.dp, BorderSlate)) {
            Box(modifier = Modifier.fillMaxWidth(fraction.coerceIn(0.05f, 1f)).fillMaxHeight().background(AmberAccent))
        }
        Text(valueText, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextPrimary, modifier = Modifier.width(38.dp))
    }
}
