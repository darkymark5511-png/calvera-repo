package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.FireMode
import com.example.core.HudButtonLayout
import com.example.core.I18n
import com.example.core.SquadCommandType
import com.example.core.Stance
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.missions.TutorialStage
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.HudBackdrop
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.max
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
    "lean_l" to 64,
    "lean_r" to 64,
    "radio" to 64,
    "sprint" to 64,
    "cmd" to 64,
    "medkit" to 64,
    "tools" to 64,
    "swap" to 64,
    "grenade" to 64,
    "crouch" to 64,
    "ads" to 66,
    "fire" to 78,
    "reload" to 64
)

private val HudDarkGlass = HudBackdrop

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

    // Reserved bottom-right weapon/ammo panel zone so fire/reload never overlap ammo readout
    val ammoZoneLeft = widthPx - 208f * density
    val ammoZoneTop = heightPx - 94f * density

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

    repeat(42) {
        var moved = false
        // 1. Push out of bottom-right ammo readout box
        for (r in items) {
            val right = r.left + r.sizePx
            val bottom = r.top + r.sizePx
            if (right > ammoZoneLeft && bottom > ammoZoneTop) {
                val pushUp = bottom - ammoZoneTop
                val pushLeft = right - ammoZoneLeft
                if (pushUp <= pushLeft + 18f * density) {
                    r.top = (ammoZoneTop - r.sizePx - 6f * density).coerceAtLeast(marginPx)
                } else {
                    r.left = (ammoZoneLeft - r.sizePx - 6f * density).coerceAtLeast(marginPx)
                }
                moved = true
            }
        }
        // 2. Pairwise minimum spacing enforcement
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

@OptIn(ExperimentalLayoutApi::class)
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
                        try {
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
                                                val norm = clamped / maxStickRadius
                                                if (norm < 0.12f) {
                                                    engine.setMoveVector(0f, 0f)
                                                } else {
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
                                if (event.changes.none { it.pressed }) break
                            }
                        } finally {
                            stickActive = false
                            engine.setMoveVector(0f, 0f)
                            activePointers.clear()
                        }
                    }
                }
        ) {
            // Virtual thumbstick feedback ring
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseCenter = if (stickActive) stickCenter else Offset(widthPx * 0.13f, heightPx * 0.77f)
                val knobCenter = if (stickActive) stickKnob else baseCenter
                drawCircle(
                    color = BorderSlate.copy(alpha = if (stickActive) 0.72f else 0.35f),
                    radius = maxStickRadius,
                    center = baseCenter,
                    style = Stroke(width = 1.8.dp.toPx())
                )
                drawCircle(
                    color = AmberAccent.copy(alpha = if (stickActive) 0.85f else 0.42f),
                    radius = 20.dp.toPx(),
                    center = knobCenter
                )
            }
        }

        // Dynamic 3D-to-2D Objective Waypoints (clamped inside screen perimeter, faded on ADS)
        val waypointAlpha = (1f - hud.adsBlend * 0.78f).coerceIn(0.18f, 1f)
        val padPx = with(density) { 26.dp.toPx() }
        val topPadPx = with(density) { 46.dp.toPx() }
        val botPadPx = with(density) { 84.dp.toPx() }
        hud.objectiveMarkers.forEach { marker ->
            val mx = (marker.nx * widthPx).coerceIn(padPx, (widthPx - padPx).coerceAtLeast(padPx))
            val my = (marker.ny * heightPx).coerceIn(topPadPx, (heightPx - botPadPx).coerceAtLeast(topPadPx))
            Column(
                modifier = Modifier
                    .offset { IntOffset((mx - 20f).roundToInt(), (my - 18f).roundToInt()) }
                    .alpha(waypointAlpha)
                    .background(HudDarkGlass, RoundedCornerShape(8.dp))
                    .border(1.dp, AmberAccent.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.MapPin,
                        contentDescription = null,
                        tint = AmberAccent,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${marker.distanceM.roundToInt()}m",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextPrimary
                    )
                }
            }
        }

        // Crosshair / Reflex Optic Dot + Damage / Bleed Vignette
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            if (hud.adsBlend > 0.45f) {
                drawCircle(AmberAccent, radius = 2.8.dp.toPx(), center = Offset(cx, cy))
            } else {
                val gap = 7.dp.toPx()
                val arm = 5.5.dp.toPx()
                drawLine(TextPrimary.copy(alpha = 0.72f), Offset(cx - gap - arm, cy), Offset(cx - gap, cy), 1.5.dp.toPx())
                drawLine(TextPrimary.copy(alpha = 0.72f), Offset(cx + gap, cy), Offset(cx + gap + arm, cy), 1.5.dp.toPx())
                drawLine(TextPrimary.copy(alpha = 0.72f), Offset(cx, cy - gap - arm), Offset(cx, cy - gap), 1.5.dp.toPx())
                drawLine(TextPrimary.copy(alpha = 0.72f), Offset(cx, cy + gap), Offset(cx, cy + gap + arm), 1.5.dp.toPx())
            }
            if (hud.damageFlash > 0f || hud.bleed > 0.2f) {
                val alpha = max(hud.damageFlash * 0.34f, (hud.bleed * 0.05f).coerceAtMost(0.18f)).coerceIn(0f, 0.36f)
                drawRect(StatusRed.copy(alpha = alpha))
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
                            .background(HudDarkGlass, RoundedCornerShape(6.dp))
                            .border(1.dp, if (m.downed) StatusRed else BorderSlate, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(m.callsign, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        Box(modifier = Modifier.width(56.dp).height(3.dp).background(BorderSlate)) {
                            Box(
                                modifier = Modifier
                                    .width((56f * (m.hp / 100f)).coerceIn(0f, 56f).dp)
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
                        .background(HudDarkGlass, RoundedCornerShape(6.dp))
                        .border(1.dp, AmberAccent, RoundedCornerShape(6.dp))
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
                        .background(HudDarkGlass, RoundedCornerShape(6.dp))
                        .border(1.dp, AmberAccent, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Auto-tier notice or error toast banner top-center (cleared below top-left squad strip)
        if (state.noticeBanner.isNotEmpty() || state.errorToastKey.isNotEmpty()) {
            val msg = if (state.errorToastKey.isNotEmpty()) I18n.t(state.errorToastKey) else state.noticeBanner
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 60.dp)
                    .background(HudDarkGlass, RoundedCornerShape(6.dp))
                    .border(1.dp, AmberAccent, RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Killhouse Tutorial Live Checkpoint Strip
        if (hud.isTutorial) {
            val (stageKey, hintKey) = when (hud.tutorialStage) {
                TutorialStage.MOVEMENT_STANCE -> "tut_stage_move" to "tut_hint_move"
                TutorialStage.OPTICS_DARKNESS -> "tut_stage_optics" to "tut_hint_optics"
                TutorialStage.BREACH_AND_TRAP -> "tut_stage_breach" to "tut_hint_breach"
                TutorialStage.ROE_COMPLIANCE -> "tut_stage_compliance" to "tut_hint_compliance"
                TutorialStage.COMPLETE -> "tut_stage_done" to "tut_hint_done"
            }
            val topPad = if (state.noticeBanner.isNotEmpty() || state.errorToastKey.isNotEmpty()) 104.dp else 56.dp
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPad)
                    .widthIn(max = 460.dp)
                    .background(HudDarkGlass, RoundedCornerShape(6.dp))
                    .border(
                        1.dp,
                        if (hud.tutorialStage == TutorialStage.COMPLETE) StatusGreen else AmberAccent,
                        RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("hud_tutorial_banner"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = I18n.t(stageKey),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hud.tutorialStage == TutorialStage.COMPLETE) StatusGreen else AmberAccent
                )
                Text(
                    text = I18n.t(hintKey),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 2
                )
            }
        }

        // Minimap on demand
        if (state.showMinimap) {
            MinimapRenderer(
                runner = engine.activeRunner,
                playerFloor = hud.playerFloor,
                playerX = hud.playerX,
                playerZ = hud.playerZ,
                playerYawDeg = hud.playerYawDeg,
                unlockedIntelPerks = state.save.unlockedIntelPerks,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 74.dp, end = 14.dp)
            )
        }

        // Body Cam POV telemetry watermark when enabled
        if (state.save.options.bodyCamEnabled) {
            val mins = hud.elapsedSec / 60
            val secs = hud.elapsedSec % 60
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 92.dp)
                    .background(HudDarkGlass, RoundedCornerShape(4.dp))
                    .border(1.dp, StatusRed.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("hud_bodycam_watermark"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(StatusRed)
                )
                Text(
                    text = "${I18n.t("hud_bodycam_rec")}  %02d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextPrimary
                )
            }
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
                    .background(BgDark, RoundedCornerShape(6.dp))
                    .border(1.dp, StatusGreen, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        // Bottom-Left Health / Trauma / Medkit / Fatigue / Stance readout
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .background(HudDarkGlass, RoundedCornerShape(8.dp))
                .border(1.dp, if (hud.bleed > 0.1f) StatusRed else BorderSlate, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HP ${hud.hp.toInt()}/${hud.traumaCap.toInt()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hud.hp < 35f || hud.bleed > 0.1f) StatusRed else TextPrimary
                )
                Text("STM ${hud.stamina.toInt()}%", style = MaterialTheme.typography.labelSmall, color = AmberAccent)
                Text("MED ${hud.medkitsRemaining}", style = MaterialTheme.typography.labelSmall, color = StatusGreen)
                Text(hud.stance.name, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            if (hud.medkitProgress > 0f) {
                Box(modifier = Modifier.width(190.dp).height(4.dp).background(BgDark)) {
                    Box(
                        modifier = Modifier
                            .width((190f * hud.medkitProgress).coerceIn(4f, 190f).dp)
                            .height(4.dp)
                            .background(StatusGreen)
                    )
                }
            } else if (hud.fatigue > 18f) {
                Text(
                    text = I18n.tf("hud_fatigue", hud.fatigue),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (hud.fatigue > 65f) StatusRed else AmberAccent
                )
            }
        }

        // Bottom-Right Weapon / Ammo / Fire Mode / Battery (strictly bounded inside 196x82dp reserve)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .widthIn(min = 160.dp, max = 194.dp)
                .background(HudDarkGlass, RoundedCornerShape(8.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                .clickable { engine.activeRunner?.cycleFireMode() }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("hud_weapon_readout"),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = hud.weaponName,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val fmKey = when (hud.fireMode) {
                    FireMode.SEMI -> "fire_mode_semi"
                    FireMode.BURST -> "fire_mode_burst"
                    FireMode.AUTO -> "fire_mode_auto"
                }
                Text(
                    text = I18n.t(fmKey),
                    style = MaterialTheme.typography.labelSmall,
                    color = BgDark,
                    modifier = Modifier
                        .background(AmberAccent, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
                Text(
                    text = if (hud.reloading) "RLD" else "${hud.magAmmo} / ${hud.reserveAmmo}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (hud.magAmmo <= 3) StatusRed else TextPrimary
                )
            }
            Text(
                text = "GRN ${hud.grenadeCount} | BAT ${hud.batteryPct.toInt()}%",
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
                    delay(33L)
                    visibleChars++
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .background(BgDark.copy(alpha = state.save.options.subtitleOpacity), RoundedCornerShape(6.dp))
                    .border(1.dp, BorderSlate, RoundedCornerShape(6.dp))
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
                    .background(BgDark.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                    .border(1.dp, StatusRed, RoundedCornerShape(8.dp))
                    .padding(16.dp)
            ) {
                Text(I18n.tf("hud_downed", hud.downedTimerSec), style = MaterialTheme.typography.titleMedium, color = StatusRed)
            }
        }

        // Single Unified Contextual INTERACT Capsule (never duplicates into overlapping Door button)
        if (hud.promptKey.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 84.dp)
                    .background(HudDarkGlass, RoundedCornerShape(28.dp))
                    .border(1.5.dp, AmberAccent, RoundedCornerShape(28.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { engine.triggerInteract() }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("hud_interact_btn"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = LucideIcons.Hand,
                        contentDescription = I18n.t(hud.promptKey),
                        tint = AmberAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = I18n.t(hud.promptKey),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }
                if (hud.doorNearby) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (state.showDoorMenu) AmberAccent.copy(alpha = 0.28f) else BgDark)
                            .border(1.dp, AmberAccent.copy(alpha = 0.7f), CircleShape)
                            .clickable { engine.setShowDoorMenu(!state.showDoorMenu) }
                            .testTag("hud_door_menu_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = LucideIcons.SlidersHorizontal,
                            contentDescription = I18n.t("door_menu_title"),
                            tint = AmberAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Circular Lucide HUD Control Buttons (>= 64dp, >= 14dp spacing, tap-to-toggle for ADS/Lean/Sprint)
        PlacedHudIconButton(
            key = "pause",
            resolvedRects = resolvedRects,
            icon = LucideIcons.Pause,
            shortLabel = "",
            active = false,
            tag = "hud_pause_btn"
        ) { if (it) engine.togglePaused() }

        PlacedHudIconButton(
            key = "minimap",
            resolvedRects = resolvedRects,
            icon = LucideIcons.MapPin,
            shortLabel = I18n.t("hud_map"),
            active = state.showMinimap,
            tag = "hud_map_btn"
        ) { if (it) engine.setShowMinimap(!state.showMinimap) }

        PlacedHudIconButton(
            key = "lean_l",
            resolvedRects = resolvedRects,
            icon = LucideIcons.CornerUpLeft,
            shortLabel = I18n.t("hud_lean_l"),
            active = hud.leanDir == -1,
            tag = "hud_lean_l_btn"
        ) { if (it) engine.toggleLean(-1) }

        PlacedHudIconButton(
            key = "lean_r",
            resolvedRects = resolvedRects,
            icon = LucideIcons.CornerUpRight,
            shortLabel = I18n.t("hud_lean_r"),
            active = hud.leanDir == 1,
            tag = "hud_lean_r_btn"
        ) { if (it) engine.toggleLean(1) }

        PlacedHudIconButton(
            key = "radio",
            resolvedRects = resolvedRects,
            icon = LucideIcons.Radio,
            shortLabel = I18n.t("hud_radio"),
            active = state.showRadioMenu,
            tag = "hud_radio_btn"
        ) { if (it) engine.setShowRadioMenu(!state.showRadioMenu) }

        PlacedHudIconButton(
            key = "sprint",
            resolvedRects = resolvedRects,
            icon = LucideIcons.Zap,
            shortLabel = I18n.t("hud_sprint"),
            active = hud.sprinting,
            tag = "hud_sprint_btn"
        ) { if (it) engine.toggleSprinting() }

        PlacedHudIconButton(
            key = "cmd",
            resolvedRects = resolvedRects,
            icon = LucideIcons.Users,
            shortLabel = I18n.t("hud_cmd"),
            active = state.showRadialMenu,
            tag = "hud_cmd_btn"
        ) { if (it) engine.setShowRadialMenu(!state.showRadialMenu) }

        PlacedHudIconButton(
            key = "medkit",
            resolvedRects = resolvedRects,
            icon = LucideIcons.HeartPulse,
            shortLabel = "${hud.medkitsRemaining}",
            active = hud.medkitProgress > 0f,
            tag = "hud_medkit_btn"
        ) { if (it) engine.useMedkit() }

        PlacedHudIconButton(
            key = "tools",
            resolvedRects = resolvedRects,
            icon = LucideIcons.Flashlight,
            shortLabel = I18n.t("hud_tools"),
            active = state.showToolsDrawer,
            tag = "hud_tools_btn"
        ) { if (it) engine.setShowToolsDrawer(!state.showToolsDrawer) }

        PlacedHudIconButton(
            key = "swap",
            resolvedRects = resolvedRects,
            icon = LucideIcons.Repeat,
            shortLabel = I18n.t("hud_swap"),
            active = false,
            tag = "hud_swap_btn"
        ) { if (it) engine.activeRunner?.swapWeapon() }

        PlacedHudIconButton(
            key = "grenade",
            resolvedRects = resolvedRects,
            icon = LucideIcons.Bomb,
            shortLabel = "${hud.grenadeCount}",
            active = false,
            tag = "hud_grenade_btn"
        ) { if (it) engine.activeRunner?.throwGrenade() }

        PlacedHudIconButton(
            key = "crouch",
            resolvedRects = resolvedRects,
            icon = LucideIcons.ArrowDownToLine,
            shortLabel = I18n.t("hud_crouch"),
            active = hud.stance != Stance.STAND,
            tag = "hud_crouch_btn"
        ) {
            if (state.save.options.holdCrouch) {
                engine.activeRunner?.setCrouch(it)
            } else if (it) {
                engine.activeRunner?.toggleCrouch()
            }
        }

        PlacedHudIconButton(
            key = "ads",
            resolvedRects = resolvedRects,
            icon = LucideIcons.Target,
            shortLabel = I18n.t("hud_ads"),
            active = hud.adsActive || hud.adsBlend > 0.5f,
            tag = "hud_ads_btn"
        ) {
            if (state.save.options.holdAds) {
                engine.setAds(it)
            } else if (it) {
                engine.toggleAds()
            }
        }

        PlacedHudIconButton(
            key = "fire",
            resolvedRects = resolvedRects,
            icon = LucideIcons.Crosshair,
            shortLabel = I18n.t("hud_fire"),
            active = false,
            accent = true,
            tag = "hud_fire_btn"
        ) { engine.setFireHeld(it) }

        PlacedHudIconButton(
            key = "reload",
            resolvedRects = resolvedRects,
            icon = LucideIcons.RotateCw,
            shortLabel = I18n.t("hud_reload"),
            active = hud.reloading,
            tag = "hud_reload_btn"
        ) { if (it) engine.activeRunner?.startReload() }

        // Tools drawer (Light, Laser, NVG, Thermal, Body Cam, Expanded HUD) with full-screen outside-tap dismiss & auto-close
        if (state.showToolsDrawer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { engine.setShowToolsDrawer(false) }
                    .testTag("tools_drawer_scrim")
            ) {
                FlowRow(
                    maxItemsInEachRow = 3,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 92.dp)
                        .widthIn(max = 360.dp)
                        .background(BgDark.copy(alpha = 0.94f), RoundedCornerShape(8.dp))
                        .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                        .padding(8.dp)
                        .testTag("tools_drawer_panel"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolChip(I18n.t("hud_light"), hud.lightOn) {
                        engine.activeRunner?.let { it.lightOn = !it.lightOn }
                        engine.setShowToolsDrawer(false)
                    }
                    ToolChip(I18n.t("hud_laser"), hud.laserOn) {
                        engine.activeRunner?.let { it.laserOn = !it.laserOn }
                        engine.setShowToolsDrawer(false)
                    }
                    ToolChip(I18n.t("hud_nvg"), hud.nvgOn) {
                        engine.activeRunner?.let { it.nvgOn = !it.nvgOn; if (it.nvgOn) it.thermalOn = false }
                        engine.setShowToolsDrawer(false)
                    }
                    ToolChip(I18n.t("hud_thermal"), hud.thermalOn) {
                        engine.activeRunner?.let { it.thermalOn = !it.thermalOn; if (it.thermalOn) it.nvgOn = false }
                        engine.setShowToolsDrawer(false)
                    }
                    ToolChip(I18n.t("hud_bodycam"), state.save.options.bodyCamEnabled, tag = "hud_bodycam_toggle") {
                        engine.toggleBodyCam()
                        engine.setShowToolsDrawer(false)
                    }
                    ToolChip(I18n.t("hud_expanded"), state.expandedHud) {
                        engine.setExpandedHud(!state.expandedHud)
                        engine.setShowToolsDrawer(false)
                    }
                }
            }
        }

        if (state.showRadialMenu) {
            RadialCommandOverlay(
                onSelect = { engine.issueSquadCommand(it) },
                onClose = { engine.setShowRadialMenu(false) }
            )
        }

        if (state.showDoorMenu) {
            DoorContextOverlay(
                onAction = { engine.executeDoorAction(it) },
                onClose = { engine.setShowDoorMenu(false) }
            )
        }

        if (state.showRadioMenu) {
            RadioTocOverlay(
                onReport = { engine.reportToToc(it) },
                onClose = { engine.setShowRadioMenu(false) }
            )
        }
    }
}

@Composable
private fun PlacedHudIconButton(
    key: String,
    resolvedRects: Map<String, ResolvedHudButtonRect>,
    icon: ImageVector,
    shortLabel: String,
    active: Boolean,
    accent: Boolean = false,
    tag: String,
    onPressChange: (Boolean) -> Unit
) {
    val rect = resolvedRects[key] ?: return
    val xPx = rect.leftPx.roundToInt()
    val yPx = rect.topPx.roundToInt()
    val highlighted = active || accent
    val bg = if (active) AmberAccent.copy(alpha = 0.28f) else if (accent) Color(0xD618120B) else HudDarkGlass
    val borderCol = if (highlighted) AmberAccent else BorderSlate.copy(alpha = 0.78f)
    val contentCol = if (highlighted) AmberAccent else TextPrimary

    Box(
        modifier = Modifier
            .offset { IntOffset(xPx, yPx) }
            .size(rect.sizeDp.coerceAtLeast(64).dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, borderCol, CircleShape)
            .pointerInput(tag) {
                awaitEachGesture {
                    var isDown = false
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val anyPressed = ev.changes.any { it.pressed }
                            if (anyPressed && !isDown) {
                                isDown = true
                                onPressChange(true)
                            } else if (!anyPressed && isDown) {
                                isDown = false
                                onPressChange(false)
                            }
                            ev.changes.forEach { it.consume() }
                            if (!anyPressed) break
                        }
                    } finally {
                        if (isDown) onPressChange(false)
                    }
                }
            }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                imageVector = icon,
                contentDescription = shortLabel.ifEmpty { key },
                tint = contentCol,
                modifier = Modifier.size(if (shortLabel.isEmpty()) 24.dp else 22.dp)
            )
            if (shortLabel.isNotEmpty()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = contentCol,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ToolChip(label: String, active: Boolean, tag: String = "", onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (active) BgDark else TextPrimary,
        modifier = Modifier
            .background(if (active) AmberAccent else BgDark, RoundedCornerShape(6.dp))
            .border(1.dp, if (active) AmberAccent else BorderSlate, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .let { if (tag.isNotEmpty()) it.testTag(tag) else it }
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
                .background(BgDark, RoundedCornerShape(8.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                .padding(14.dp)
                .testTag("radial_cmd_menu"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(I18n.t("hud_cmd"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
            SquadCommandType.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { cmd ->
                        Box(
                            modifier = Modifier
                                .width(156.dp)
                                .border(1.dp, BorderSlate, RoundedCornerShape(6.dp))
                                .background(Color(0xFF151C24), RoundedCornerShape(6.dp))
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
                .background(BgDark, RoundedCornerShape(8.dp))
                .border(1.dp, AmberAccent, RoundedCornerShape(8.dp))
                .padding(14.dp)
                .testTag("door_context_menu"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(I18n.t("door_menu_title"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
            actions.forEach { (act, key) ->
                Box(
                    modifier = Modifier
                        .width(220.dp)
                        .border(1.dp, BorderSlate, RoundedCornerShape(6.dp))
                        .background(Color(0xFF151C24), RoundedCornerShape(6.dp))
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

@Composable
private fun RadioTocOverlay(
    onReport: (String) -> Unit,
    onClose: () -> Unit
) {
    val reports = listOf(
        "ARREST" to "radio_rep_arrest",
        "CIVILIAN" to "radio_rep_civ",
        "SUSPECT_DOWN" to "radio_rep_down",
        "STATUS" to "radio_rep_status"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark.copy(alpha = 0.68f))
            .clickable { onClose() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .background(BgDark, RoundedCornerShape(8.dp))
                .border(1.dp, AmberAccent, RoundedCornerShape(8.dp))
                .padding(14.dp)
                .testTag("radio_toc_menu"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(LucideIcons.Radio, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(18.dp))
                Text(I18n.t("radio_title"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
            }
            reports.forEach { (kind, key) ->
                Box(
                    modifier = Modifier
                        .width(260.dp)
                        .border(1.dp, BorderSlate, RoundedCornerShape(6.dp))
                        .background(Color(0xFF151C24), RoundedCornerShape(6.dp))
                        .clickable { onReport(kind) }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(I18n.t(key), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                }
            }
        }
    }
}
