package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.HudButtonLayout
import com.example.core.I18n
import com.example.core.SquadCommandType
import com.example.core.Stance
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.HudBackdrop
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ResolvedHudButtonRect(
    val key: String,
    val leftPx: Float,
    val topPx: Float,
    val sizePx: Float,
    val sizeDp: Int
)

val DEFAULT_HUD_BASE_SIZES_DP: Map<String, Int> = mapOf(
    "pause" to 64,
    "minimap" to 64,
    "fire" to 78,
    "ads" to 66,
    "reload" to 64,
    "crouch" to 64,
    "hop" to 64,
    "lean_l" to 64,
    "lean_r" to 64,
    "sprint" to 64,
    "swap" to 64,
    "grenade" to 64,
    "tools" to 64,
    "cmd" to 66
)

fun resolvePlacedButtons(
    layout: Map<String, HudButtonLayout>,
    widthPx: Float,
    heightPx: Float,
    density: Float,
    baseSizesDp: Map<String, Int> = DEFAULT_HUD_BASE_SIZES_DP,
    minSpacingDp: Float = 14f,
    minSizeDp: Int = 64
): Map<String, ResolvedHudButtonRect> {
    if (widthPx <= 0f || heightPx <= 0f || density <= 0f) return emptyMap()
    val marginPx = 6f * density
    val minSpacingPx = minSpacingDp * density

    data class MutableRect(
        val key: String,
        var left: Float,
        var top: Float,
        val sizePx: Float,
        val sizeDp: Int
    )

    val items = baseSizesDp.entries.mapNotNull { (key, baseDp) ->
        val entry = layout[key] ?: return@mapNotNull null
        val sizeDp = (baseDp * entry.scale).roundToInt().coerceAtLeast(minSizeDp)
        val btnPx = sizeDp * density
        val maxL = (widthPx - btnPx - marginPx).coerceAtLeast(marginPx)
        val maxT = (heightPx - btnPx - marginPx).coerceAtLeast(marginPx)
        val left = (entry.xNorm * widthPx - btnPx * 0.5f).coerceIn(marginPx, maxL)
        val top = (entry.yNorm * heightPx - btnPx * 0.5f).coerceIn(marginPx, maxT)
        MutableRect(key, left, top, btnPx, sizeDp)
    }

    repeat(36) {
        var moved = false
        for (i in items.indices) {
            for (j in i + 1 until items.size) {
                val a = items[i]
                val b = items[j]
                val gapX = max(b.left - (a.left + a.sizePx), a.left - (b.left + b.sizePx))
                val gapY = max(b.top - (a.top + a.sizePx), a.top - (b.top + b.sizePx))
                if (gapX < minSpacingPx && gapY < minSpacingPx) {
                    val needX = minSpacingPx - gapX
                    val needY = minSpacingPx - gapY
                    if (needY <= needX) {
                        val cyA = a.top + a.sizePx * 0.5f
                        val cyB = b.top + b.sizePx * 0.5f
                        val dir = if (cyA <= cyB) -1f else 1f
                        val push = needY * 0.52f
                        a.top += dir * push
                        b.top -= dir * push
                    } else {
                        val cxA = a.left + a.sizePx * 0.5f
                        val cxB = b.left + b.sizePx * 0.5f
                        val dir = if (cxA <= cxB) -1f else 1f
                        val push = needX * 0.52f
                        a.left += dir * push
                        b.left -= dir * push
                    }
                    a.left = a.left.coerceIn(marginPx, (widthPx - a.sizePx - marginPx).coerceAtLeast(marginPx))
                    a.top = a.top.coerceIn(marginPx, (heightPx - a.sizePx - marginPx).coerceAtLeast(marginPx))
                    b.left = b.left.coerceIn(marginPx, (widthPx - b.sizePx - marginPx).coerceAtLeast(marginPx))
                    b.top = b.top.coerceIn(marginPx, (heightPx - b.sizePx - marginPx).coerceAtLeast(marginPx))
                    moved = true
                }
            }
        }
        if (!moved) return@repeat
    }

    val result = LinkedHashMap<String, ResolvedHudButtonRect>(items.size)
    for (r in items) {
        result[r.key] = ResolvedHudButtonRect(
            key = r.key,
            leftPx = r.left,
            topPx = r.top,
            sizePx = r.sizePx,
            sizeDp = r.sizeDp
        )
    }
    return result
}

@Composable
fun MultiTouchHud(
    state: UiState,
    engine: GameEngine
) {
    val hud = state.hud
    val density = LocalDensity.current
    val layout = state.hudLayout
    val activePointers = remember { mutableStateMapOf<Long, String>() }
    var stickCenter by remember { mutableStateOf(Offset.Zero) }
    var stickKnob by remember { mutableStateOf(Offset.Zero) }
    var stickActive by remember { mutableStateOf(false) }
    var radialDragIdx by remember { mutableStateOf<Int?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val maxStickRadius = with(density) { 58.dp.toPx() }
        val resolvedRects = remember(layout, widthPx, heightPx, density.density) {
            resolvePlacedButtons(layout, widthPx, heightPx, density.density)
        }

        // Multi-touch background layer: left half = thumb joystick, right half = look drag
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(widthPx, heightPx) {
                    awaitEachGesture {
                        while (true) {
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                val pid = change.id.value
                                if (change.pressed && !change.previousPressed) {
                                    if (change.position.x < widthPx * 0.45f && !stickActive) {
                                        activePointers[pid] = "STICK"
                                        stickActive = true
                                        stickCenter = change.position
                                        stickKnob = change.position
                                    } else {
                                        activePointers[pid] = "LOOK"
                                    }
                                } else if (change.pressed) {
                                    when (activePointers[pid]) {
                                        "STICK" -> {
                                            val dx = change.position.x - stickCenter.x
                                            val dy = change.position.y - stickCenter.y
                                            val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
                                            val clamped = dist.coerceAtMost(maxStickRadius)
                                            stickKnob = Offset(
                                                stickCenter.x + (dx / dist) * clamped,
                                                stickCenter.y + (dy / dist) * clamped
                                            )
                                            val norm = (clamped / maxStickRadius)
                                            if (norm < 0.12f) {
                                                engine.setMoveVector(0f, 0f)
                                            } else {
                                                // CRITICAL: Screen Y grows downward, so negate Y so UP moves FORWARD
                                                val forward = -(dy / dist) * norm
                                                val right = (dx / dist) * norm
                                                engine.setMoveVector(forward, right)
                                            }
                                            change.consume()
                                        }
                                        "LOOK" -> {
                                            val delta = change.position - change.previousPosition
                                            engine.addLookDelta(-delta.x * 0.18f, -delta.y * 0.14f)
                                            change.consume()
                                        }
                                    }
                                } else if (!change.pressed && change.previousPressed) {
                                    if (activePointers[pid] == "STICK") {
                                        stickActive = false
                                        engine.setMoveVector(0f, 0f)
                                    }
                                    activePointers.remove(pid)
                                }
                            }
                        }
                    }
                }
        ) {
            // Virtual thumbstick feedback ring
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseCenter = if (stickActive) stickCenter else Offset(widthPx * 0.14f, heightPx * 0.76f)
                val knobCenter = if (stickActive) stickKnob else baseCenter
                drawCircle(
                    color = BorderSlate.copy(alpha = if (stickActive) 0.75f else 0.42f),
                    radius = maxStickRadius,
                    center = baseCenter,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = AmberAccent.copy(alpha = if (stickActive) 0.85f else 0.45f),
                    radius = 22.dp.toPx(),
                    center = knobCenter
                )
            }
        }

        // Crosshair / Reflex Optic Dot
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            if (hud.adsBlend > 0.45f) {
                drawCircle(AmberAccent, radius = 3.dp.toPx(), center = Offset(cx, cy))
            } else {
                val gap = 7.dp.toPx()
                val arm = 6.dp.toPx()
                drawLine(TextPrimary.copy(alpha = 0.7f), Offset(cx - gap - arm, cy), Offset(cx - gap, cy), 1.5.dp.toPx())
                drawLine(TextPrimary.copy(alpha = 0.7f), Offset(cx + gap, cy), Offset(cx + gap + arm, cy), 1.5.dp.toPx())
                drawLine(TextPrimary.copy(alpha = 0.7f), Offset(cx, cy - gap - arm), Offset(cx, cy - gap), 1.5.dp.toPx())
                drawLine(TextPrimary.copy(alpha = 0.7f), Offset(cx, cy + gap), Offset(cx, cy + gap + arm), 1.5.dp.toPx())
            }
            if (hud.damageFlash > 0f) {
                drawRect(StatusRed.copy(alpha = (hud.damageFlash * 0.35f).coerceIn(0f, 0.35f)))
            }
        }

        // Top-Left Squad Strip & Active Command
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                hud.squad.forEach { m ->
                    Column(
                        modifier = Modifier
                            .background(HudBackdrop)
                            .border(1.dp, if (m.downed) StatusRed else BorderSlate)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(m.callsign, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        Box(modifier = Modifier.width(56.dp).height(3.dp).background(BorderSlate)) {
                            Box(
                                modifier = Modifier
                                    .width((56f * (m.hp / 100f)).dp)
                                    .height(3.dp)
                                    .background(if (m.hp < 35f) StatusRed else StatusGreen)
                            )
                        }
                    }
                }
            }
            hud.activeCommand?.let { cmd ->
                val cmdKey = "cmd_${cmd.type.name.lowercase()}"
                val statusKey = "cmd_status_${cmd.status.name.lowercase()}"
                Row(
                    modifier = Modifier
                        .background(HudBackdrop)
                        .border(1.dp, AmberAccent)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(I18n.t(cmdKey), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    Text(I18n.t(statusKey), style = MaterialTheme.typography.labelSmall, color = AmberAccent)
                }
            }
            if (hud.ruleStatusText.isNotEmpty()) {
                Text(
                    text = hud.ruleStatusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberAccent,
                    modifier = Modifier
                        .background(HudBackdrop)
                        .border(1.dp, AmberAccent)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Auto-tier notice or error toast banner top-center
        if (state.noticeBanner.isNotEmpty() || state.errorToastKey.isNotEmpty()) {
            val msg = if (state.errorToastKey.isNotEmpty()) I18n.t(state.errorToastKey) else state.noticeBanner
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .background(HudBackdrop)
                    .border(1.dp, AmberAccent)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Minimap on demand
        if (state.showMinimap) {
            MinimapRenderer(
                runner = engine.activeRunner,
                playerFloor = hud.playerFloor,
                playerX = hud.playerX,
                playerZ = hud.playerZ,
                playerYawDeg = hud.playerYawDeg,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 68.dp, end = 14.dp)
            )
        }

        // Live Pole Camera PiP frame indicator
        if (hud.poleCamActive) {
            Text(
                text = I18n.t("hud_polecam"),
                style = MaterialTheme.typography.labelSmall,
                color = StatusGreen,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 220.dp)
                    .background(BgDark)
                    .border(1.dp, StatusGreen)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        // Bottom-Left Stance & Stamina readout
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .background(HudBackdrop)
                .border(1.dp, BorderSlate)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("HP ${hud.hp.toInt()}", style = MaterialTheme.typography.labelMedium, color = if (hud.hp < 35f) StatusRed else TextPrimary)
            Text("STM ${hud.stamina.toInt()}%", style = MaterialTheme.typography.labelSmall, color = AmberAccent)
            Text(hud.stance.name, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }

        // Bottom-Right Weapon / Ammo / Fire Mode / Battery
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .background(HudBackdrop)
                .border(1.dp, BorderSlate)
                .clickable { engine.activeRunner?.cycleFireMode() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(hud.weaponName, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                text = if (hud.reloading) "RLD" else "${hud.magAmmo} / ${hud.reserveAmmo}",
                style = MaterialTheme.typography.titleMedium,
                color = if (hud.magAmmo <= 3) StatusRed else TextPrimary
            )
            Text(
                text = "${hud.fireMode.name} | GRN ${hud.grenadeCount} | BAT ${hud.batteryPct.toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = AmberAccent
            )
        }

        // Typewriter Subtitles Bottom-Center (30 chars/sec, max 3 lines)
        if (state.save.options.subtitlesEnabled && hud.subtitles.isNotEmpty()) {
            val latest = hud.subtitles.last()
            val fullLine = I18n.t(latest.lineKey)
            val speaker = if (latest.speakerLiteral.isNotEmpty()) latest.speakerLiteral else I18n.t(latest.speakerKey)
            var visibleChars by remember(latest.lineKey) { mutableStateOf(0) }
            LaunchedEffect(latest.lineKey) {
                visibleChars = 0
                while (visibleChars < fullLine.length) {
                    delay(33L) // ~30 chars/sec
                    visibleChars++
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .background(BgDark.copy(alpha = state.save.options.subtitleOpacity))
                    .border(1.dp, BorderSlate)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                hud.subtitles.dropLast(1).forEach { prev ->
                    val sp = if (prev.speakerLiteral.isNotEmpty()) prev.speakerLiteral else I18n.t(prev.speakerKey)
                    Text(
                        text = "$sp: ${I18n.t(prev.lineKey)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
                Text(
                    text = "$speaker: ${fullLine.take(visibleChars)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    maxLines = 2
                )
            }
        }

        // Downed Alert
        if (hud.downed) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(BgDark.copy(alpha = 0.9f))
                    .border(1.dp, StatusRed)
                    .padding(16.dp)
            ) {
                Text(I18n.tf("hud_downed", hud.downedTimerSec), style = MaterialTheme.typography.titleMedium, color = StatusRed)
            }
        }

        // Contextual INTERACT prompt (2.5m) + Door Menu trigger
        if (hud.promptKey.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 64.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HudActionButton(
                    label = I18n.t(hud.promptKey),
                    sizeDp = 64,
                    wide = true,
                    accent = true,
                    tag = "hud_interact_btn",
                    onPressChange = { if (it) engine.triggerInteract() }
                )
                if (hud.doorNearby) {
                    HudActionButton(
                        label = I18n.t("door_menu_title"),
                        sizeDp = 64,
                        wide = true,
                        accent = false,
                        tag = "hud_door_menu_btn",
                        onPressChange = { if (it) engine.setShowDoorMenu(!state.showDoorMenu) }
                    )
                }
            }
        }

        // Spread-out Tactical Action Buttons (>= 64dp, >= 14dp spacing, customizable positions)
        PlacedHudButton("pause", resolvedRects, I18n.t("hud_pause"), false, "hud_pause_btn") {
            if (it) engine.togglePaused()
        }
        PlacedHudButton("minimap", resolvedRects, I18n.t("hud_map"), state.showMinimap, "hud_map_btn") {
            if (it) engine.setShowMinimap(!state.showMinimap)
        }
        PlacedHudButton("fire", resolvedRects, I18n.t("hud_fire"), false, "hud_fire_btn", accent = true) {
            engine.setFireHeld(it)
        }
        PlacedHudButton("ads", resolvedRects, I18n.t("hud_ads"), hud.adsBlend > 0.5f, "hud_ads_btn") {
            if (state.save.options.holdAds) {
                engine.setAds(it)
            } else if (it) {
                engine.setAds(!engine.inputs.ads)
            }
        }
        PlacedHudButton("reload", resolvedRects, I18n.t("hud_reload"), hud.reloading, "hud_reload_btn") {
            if (it) engine.activeRunner?.startReload()
        }
        PlacedHudButton("crouch", resolvedRects, I18n.t("hud_crouch"), hud.stance != Stance.STAND, "hud_crouch_btn") {
            if (it) engine.activeRunner?.toggleCrouch()
        }
        PlacedHudButton("hop", resolvedRects, I18n.t("hud_hop"), false, "hud_hop_btn") {
            if (it) engine.activeRunner?.triggerHop()
        }
        PlacedHudButton("lean_l", resolvedRects, I18n.t("hud_lean_l"), engine.inputs.leanDir == -1, "hud_lean_l_btn") {
            engine.setLean(if (it) -1 else 0)
        }
        PlacedHudButton("lean_r", resolvedRects, I18n.t("hud_lean_r"), engine.inputs.leanDir == 1, "hud_lean_r_btn") {
            engine.setLean(if (it) 1 else 0)
        }
        PlacedHudButton("sprint", resolvedRects, I18n.t("hud_sprint"), engine.inputs.sprinting, "hud_sprint_btn") {
            engine.setSprinting(it)
        }
        PlacedHudButton("swap", resolvedRects, I18n.t("hud_swap"), false, "hud_swap_btn") {
            if (it) engine.activeRunner?.swapWeapon()
        }
        PlacedHudButton("grenade", resolvedRects, I18n.t("hud_grenade"), false, "hud_grenade_btn") {
            if (it) engine.activeRunner?.throwGrenade()
        }
        PlacedHudButton("tools", resolvedRects, I18n.t("hud_tools"), state.showToolsDrawer, "hud_tools_btn") {
            if (it) engine.setShowToolsDrawer(!state.showToolsDrawer)
        }
        PlacedHudButton("cmd", resolvedRects, I18n.t("hud_cmd"), state.showRadialMenu, "hud_cmd_btn") {
            if (it) engine.setShowRadialMenu(!state.showRadialMenu)
        }

        // Tools drawer (Light, Laser, NVG, Thermal, Expanded HUD)
        if (state.showToolsDrawer) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 90.dp)
                    .background(BgDark.copy(alpha = 0.94f))
                    .border(1.dp, BorderSlate)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolChip(I18n.t("hud_light"), hud.lightOn) {
                    engine.activeRunner?.let { it.lightOn = !it.lightOn }
                }
                ToolChip(I18n.t("hud_laser"), hud.laserOn) {
                    engine.activeRunner?.let { it.laserOn = !it.laserOn }
                }
                ToolChip(I18n.t("hud_nvg"), hud.nvgOn) {
                    engine.activeRunner?.let { it.nvgOn = !it.nvgOn; if (it.nvgOn) it.thermalOn = false }
                }
                ToolChip(I18n.t("hud_thermal"), hud.thermalOn) {
                    engine.activeRunner?.let { it.thermalOn = !it.thermalOn; if (it.thermalOn) it.nvgOn = false }
                }
                ToolChip(I18n.t("hud_expanded"), state.expandedHud) {
                    engine.setExpandedHud(!state.expandedHud)
                }
            }
        }

        // Radial Command Menu overlay
        if (state.showRadialMenu) {
            RadialCommandOverlay(
                onSelect = { engine.issueSquadCommand(it) },
                onClose = { engine.setShowRadialMenu(false) }
            )
        }

        // Door Context Menu overlay
        if (state.showDoorMenu) {
            DoorContextOverlay(
                onAction = { engine.executeDoorAction(it) },
                onClose = { engine.setShowDoorMenu(false) }
            )
        }
    }
}

@Composable
private fun PlacedHudButton(
    key: String,
    resolvedRects: Map<String, ResolvedHudButtonRect>,
    label: String,
    active: Boolean,
    tag: String,
    accent: Boolean = false,
    onPressChange: (Boolean) -> Unit
) {
    val rect = resolvedRects[key] ?: return
    val xPx = rect.leftPx.roundToInt()
    val yPx = rect.topPx.roundToInt()

    Box(modifier = Modifier.offset { IntOffset(xPx, yPx) }) {
        HudActionButton(label, rect.sizeDp, false, active || accent, tag, onPressChange)
    }
}

@Composable
private fun HudActionButton(
    label: String,
    sizeDp: Int,
    wide: Boolean,
    accent: Boolean,
    tag: String,
    onPressChange: (Boolean) -> Unit
) {
    val bg = if (accent) AmberAccent.copy(alpha = 0.24f) else HudBackdrop
    val borderCol = if (accent) AmberAccent else BorderSlate
    Box(
        modifier = Modifier
            .then(if (wide) Modifier.height(sizeDp.coerceAtLeast(64).dp) else Modifier.size(sizeDp.coerceAtLeast(64).dp))
            .background(bg)
            .border(1.dp, borderCol)
            .pointerInput(tag) {
                awaitEachGesture {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val anyPressed = ev.changes.any { it.pressed }
                        val justPressed = ev.changes.any { it.pressed && !it.previousPressed }
                        val justReleased = ev.changes.any { !it.pressed && it.previousPressed }
                        if (justPressed) onPressChange(true)
                        else if (justReleased && !anyPressed) onPressChange(false)
                        ev.changes.forEach { it.consume() }
                        if (!anyPressed) break
                    }
                }
            }
            .padding(horizontal = if (wide) 14.dp else 4.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (accent) AmberAccent else TextPrimary
        )
    }
}

@Composable
private fun ToolChip(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (active) BgDark else TextPrimary,
        modifier = Modifier
            .background(if (active) AmberAccent else BgDark)
            .border(1.dp, if (active) AmberAccent else BorderSlate)
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 12.dp)
    )
}

@Composable
private fun RadialCommandOverlay(
    onSelect: (SquadCommandType) -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark.copy(alpha = 0.72f))
            .clickable { onClose() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .background(BgDark)
                .border(1.dp, BorderSlate)
                .padding(14.dp)
                .testTag("radial_cmd_menu"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(I18n.t("hud_cmd"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
            val cmds = SquadCommandType.entries
            cmds.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { cmd ->
                        Box(
                            modifier = Modifier
                                .width(156.dp)
                                .border(1.dp, BorderSlate)
                                .background(Color(0xFF151C24))
                                .clickable { onSelect(cmd) }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = I18n.t("cmd_${cmd.name.lowercase()}"),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DoorContextOverlay(
    onAction: (String) -> Unit,
    onClose: () -> Unit
) {
    val actions = listOf(
        "BREACH" to "door_breach",
        "OPEN_SLOWLY" to "door_open_slowly",
        "FLASH" to "door_flash",
        "GAS" to "door_gas",
        "CLEAR" to "door_clear",
        "WEDGE" to "door_wedge",
        "POLECAM" to "door_polecam"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark.copy(alpha = 0.65f))
            .clickable { onClose() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .background(BgDark)
                .border(1.dp, AmberAccent)
                .padding(14.dp)
                .testTag("door_context_menu"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(I18n.t("door_menu_title"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
            actions.forEach { (act, key) ->
                Box(
                    modifier = Modifier
                        .width(220.dp)
                        .border(1.dp, BorderSlate)
                        .background(Color(0xFF151C24))
                        .clickable { onAction(act) }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(I18n.t(key), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                }
            }
        }
    }
}
