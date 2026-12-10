package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.I18n
import com.example.core.IntelPerkType
import com.example.data.missions.LightingMode
import com.example.missions.MissionRunner
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun MinimapRenderer(
    runner: MissionRunner?,
    playerFloor: Int,
    playerX: Float,
    playerZ: Float,
    playerYawDeg: Float,
    unlockedIntelPerks: Set<IntelPerkType> = emptySet(),
    modifier: Modifier = Modifier
) {
    if (runner == null) return

    val availableFloors = remember(runner.mission.id) {
        runner.mission.rooms.map { it.floor }.distinct().sorted().ifEmpty { listOf(0) }
    }
    var selectedFloor by remember(runner.mission.id) { mutableIntStateOf(playerFloor) }
    var zoom by remember(runner.mission.id) { mutableFloatStateOf(1.0f) }
    var panOffset by remember(runner.mission.id) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(playerFloor) {
        selectedFloor = playerFloor
    }

    val floorRooms = runner.mission.rooms.filter { it.floor == selectedFloor }
    val floorDoors = runner.built.doors.filter { it.def.floor == selectedFloor }
    val floorStairs = runner.mission.stairs.filter { it.fromFloor == selectedFloor || it.toFloor == selectedFloor }
    val textMeasurer = rememberTextMeasurer()
    val roomLabelStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 7.5.sp,
        lineHeight = 8.sp,
        color = TextSecondary.copy(alpha = 0.85f)
    )

    Column(
        modifier = modifier
            .width(228.dp)
            .height(216.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(BgDark.copy(alpha = 0.93f))
            .border(1.dp, BorderSlate, RoundedCornerShape(6.dp))
            .padding(7.dp)
            .testTag("minimap_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = I18n.t("hud_map"),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = AmberAccent
                )
                for (f in availableFloors) {
                    val active = selectedFloor == f
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (active) AmberAccent.copy(alpha = 0.25f) else Color(0xFF1A222C))
                            .border(
                                1.dp,
                                if (active) AmberAccent else BorderSlate,
                                RoundedCornerShape(3.dp)
                            )
                            .clickable { selectedFloor = f }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                            .testTag("minimap_floor_$f")
                    ) {
                        Text(
                            text = I18n.tf("map_floor_fmt", f + 1),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = if (active) AmberAccent else TextSecondary
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF1A222C))
                    .border(1.dp, BorderSlate, RoundedCornerShape(3.dp))
                    .clickable {
                        zoom = 1.0f
                        panOffset = Offset.Zero
                        selectedFloor = playerFloor
                    }
                    .padding(horizontal = 5.dp, vertical = 2.dp)
                    .testTag("minimap_reset_btn")
            ) {
                Text(
                    text = I18n.t("map_reset"),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = TextPrimary
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 4.dp)
                .clipToBounds()
                .pointerInput(runner.mission.id) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val nextZoom = (zoom * gestureZoom).coerceIn(1.0f, 3.5f)
                        zoom = nextZoom
                        val maxPan = 90f * nextZoom
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-maxPan, maxPan),
                            y = (panOffset.y + pan.y).coerceIn(-maxPan, maxPan)
                        )
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minWorldX = (floorRooms.minOfOrNull { it.minX } ?: -14f) - 1.5f
                val maxWorldX = (floorRooms.maxOfOrNull { it.maxX } ?: 14f) + 1.5f
                val minWorldZ = (floorRooms.minOfOrNull { it.minZ } ?: -14f) - 1.5f
                val maxWorldZ = (floorRooms.maxOfOrNull { it.maxZ } ?: 14f) + 1.5f
                val spanX = (maxWorldX - minWorldX).coerceAtLeast(10f)
                val spanZ = (maxWorldZ - minWorldZ).coerceAtLeast(10f)
                val worldCenterX = (minWorldX + maxWorldX) * 0.5f
                val worldCenterZ = (minWorldZ + maxWorldZ) * 0.5f

                val baseScale = min(size.width / spanX, size.height / spanZ)
                val effScale = baseScale * zoom
                val cx = size.width * 0.5f + panOffset.x
                val cy = size.height * 0.5f + panOffset.y
                fun sx(wx: Float): Float = cx + (wx - worldCenterX) * effScale
                fun sy(wz: Float): Float = cy + (wz - worldCenterZ) * effScale

                val isNight = runner.mission.lighting == LightingMode.NIGHT

                for (room in floorRooms) {
                    val x0 = sx(room.minX)
                    val y0 = sy(room.minZ)
                    val w = (room.maxX - room.minX) * effScale
                    val h = (room.maxZ - room.minZ) * effScale
                    val lit = runner.isRoomLightOn(room.id)
                    val fill = when {
                        !room.warrantAuthorized -> StatusRed.copy(alpha = 0.18f)
                        room.isOutdoor -> Color(0xFF131B24)
                        isNight && lit -> Color(0xFF282E34)
                        isNight -> Color(0xFF11161D)
                        else -> Color(0xFF1B232D)
                    }
                    drawRect(fill, Offset(x0, y0), Size(w, h))
                    drawRect(
                        if (room.isOutdoor) BorderSlate.copy(alpha = 0.55f) else BorderSlate,
                        Offset(x0, y0),
                        Size(w, h),
                        style = Stroke(1.3f)
                    )

                    if (w > 26f && h > 14f) {
                        val measured = textMeasurer.measure(
                            text = room.label,
                            style = roomLabelStyle,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                        if (measured.size.width <= w - 4f) {
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(x0 + 3f, y0 + 2f)
                            )
                        }
                    }
                }

                // Stairwells (stepped architectural icon)
                for (st in floorStairs) {
                    val stX = sx(st.x)
                    val stY = sy(st.z)
                    val boxW = (st.width * effScale).coerceAtLeast(10f)
                    val boxH = (st.length * effScale * 0.55f).coerceAtLeast(8f)
                    drawRect(
                        color = Color(0xFF223447),
                        topLeft = Offset(stX - boxW * 0.5f, stY - boxH * 0.5f),
                        size = Size(boxW, boxH)
                    )
                    drawRect(
                        color = StatusBlue.copy(alpha = 0.85f),
                        topLeft = Offset(stX - boxW * 0.5f, stY - boxH * 0.5f),
                        size = Size(boxW, boxH),
                        style = Stroke(1.1f)
                    )
                    for (t in 1..3) {
                        val ty = stY - boxH * 0.5f + boxH * (t / 4f)
                        drawLine(
                            color = TextSecondary.copy(alpha = 0.7f),
                            start = Offset(stX - boxW * 0.42f, ty),
                            end = Offset(stX + boxW * 0.42f, ty),
                            strokeWidth = 1f
                        )
                    }
                }

                // Unlocked Interrogation Intel overlays (Hostage sectors & HVT sector)
                if (IntelPerkType.HOSTAGE_ROOMS in unlockedIntelPerks) {
                    val hostageRoomIds = runner.mission.actors
                        .filter { it.floor == selectedFloor && (it.roleType == "HOSTAGE" || it.roleType == "WITNESS") }
                        .map { it.roomId }
                        .toSet()
                    for (rm in floorRooms) {
                        if (rm.id in hostageRoomIds) {
                            drawRect(
                                color = StatusGreen.copy(alpha = 0.72f),
                                topLeft = Offset(sx(rm.minX) + 2f, sy(rm.minZ) + 2f),
                                size = Size(((rm.maxX - rm.minX) * effScale - 4f).coerceAtLeast(2f), ((rm.maxZ - rm.minZ) * effScale - 4f).coerceAtLeast(2f)),
                                style = Stroke(1.6f)
                            )
                        }
                    }
                }
                if (IntelPerkType.HVT_PATROL in unlockedIntelPerks) {
                    runner.mission.actors
                        .filter { it.floor == selectedFloor && it.isHvt }
                        .forEach { hvt ->
                            val hx = sx(hvt.x)
                            val hy = sy(hvt.z)
                            drawCircle(StatusRed, radius = 6.5f, center = Offset(hx, hy), style = Stroke(1.6f))
                            drawCircle(AmberAccent, radius = 2.4f, center = Offset(hx, hy))
                        }
                }

                // Doors & discovered (or intel-revealed) doorway tripwire traps
                val revealAllTraps = IntelPerkType.TRIPWIRE_MAP in unlockedIntelPerks
                for (d in floorDoors) {
                    val dx = sx(d.def.x)
                    val dy = sy(d.def.z)
                    val col = when {
                        d.wedged -> AmberAccent
                        d.locked -> StatusRed
                        d.isOpen -> StatusGreen
                        else -> TextSecondary
                    }
                    drawCircle(col, radius = 3.2f, center = Offset(dx, dy))
                    if (d.tripwireActive && (d.trapInspected || revealAllTraps)) {
                        val r = 5.5f
                        val trapDiamond = Path().apply {
                            moveTo(dx, dy - r)
                            lineTo(dx + r, dy)
                            lineTo(dx, dy + r)
                            lineTo(dx - r, dy)
                            close()
                        }
                        drawPath(trapDiamond, color = StatusRed)
                        drawPath(trapDiamond, color = AmberAccent, style = Stroke(1.2f))
                    }
                }

                // Uncollected evidence (amber square icons)
                for (ev in runner.remainingEvidence) {
                    if (ev.floor == selectedFloor) {
                        val ex = sx(ev.x)
                        val ey = sy(ev.z)
                        drawRect(AmberAccent, Offset(ex - 2.8f, ey - 2.8f), Size(5.6f, 5.6f))
                    }
                }

                // Active SWAT squadmates
                for (m in runner.squad) {
                    if (m.floor == selectedFloor && !m.damage.downed) {
                        drawCircle(StatusBlue, radius = 3.6f, center = Offset(sx(m.x), sy(m.z)))
                    }
                }

                // Civilians / rescued contacts
                for (c in runner.civilians) {
                    if (c.floor == selectedFloor && !c.evacuated && !c.damage.downed) {
                        drawCircle(StatusGreen, radius = 3.1f, center = Offset(sx(c.x), sy(c.z)))
                    }
                }

                // Player icon + directional FOV cone (only on player's current floor)
                if (selectedFloor == playerFloor) {
                    val px = sx(playerX)
                    val py = sy(playerZ)
                    val rad = Math.toRadians(playerYawDeg.toDouble())
                    val fwdX = -sin(rad).toFloat()
                    val fwdZ = -cos(rad).toFloat()
                    val fovHalf = 0.46f
                    val coneLen = 18f
                    val leftX = fwdX * cos(fovHalf) - fwdZ * sin(fovHalf)
                    val leftZ = fwdX * sin(fovHalf) + fwdZ * cos(fovHalf)
                    val rightX = fwdX * cos(-fovHalf) - fwdZ * sin(-fovHalf)
                    val rightZ = fwdX * sin(-fovHalf) + fwdZ * cos(-fovHalf)

                    val fovPath = Path().apply {
                        moveTo(px, py)
                        lineTo(px + leftX * coneLen, py + leftZ * coneLen)
                        lineTo(px + rightX * coneLen, py + rightZ * coneLen)
                        close()
                    }
                    drawPath(fovPath, color = AmberAccent.copy(alpha = 0.22f))
                    drawLine(
                        color = TextPrimary,
                        start = Offset(px, py),
                        end = Offset(px + fwdX * 10f, py + fwdZ * 10f),
                        strokeWidth = 1.8f
                    )
                    drawCircle(AmberAccent, radius = 4.4f, center = Offset(px, py))
                }
            }
        }

        // Compact legend strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LegendDot(StatusBlue, "SQD")
            LegendDot(StatusGreen, "CIV")
            LegendDot(AmberAccent, "EVD")
            LegendDot(StatusRed, I18n.t("map_legend_trap"))
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            color = TextSecondary
        )
    }
}
