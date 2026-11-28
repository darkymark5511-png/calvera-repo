package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.core.I18n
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
import kotlin.math.sin

@Composable
fun MinimapRenderer(
    runner: MissionRunner?,
    playerFloor: Int,
    playerX: Float,
    playerZ: Float,
    playerYawDeg: Float,
    modifier: Modifier = Modifier
) {
    if (runner == null) return
    val floorRooms = runner.mission.rooms.filter { it.floor == playerFloor }
    val floorDoors = runner.built.doors.filter { it.def.floor == playerFloor }

    Column(
        modifier = modifier
            .size(210.dp)
            .background(BgDark.copy(alpha = 0.92f))
            .border(1.dp, BorderSlate)
            .padding(8.dp)
    ) {
        Row {
            Text(
                text = "${I18n.t("hud_map")} F${playerFloor + 1}",
                style = MaterialTheme.typography.labelSmall,
                color = AmberAccent
            )
        }
        Box(modifier = Modifier.fillMaxSize().padding(top = 4.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val scale = (size.minDimension / 34f)
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                fun sx(wx: Float): Float = cx + wx * scale
                fun sy(wz: Float): Float = cy + wz * scale

                for (room in floorRooms) {
                    val x0 = sx(room.minX)
                    val y0 = sy(room.minZ)
                    val w = (room.maxX - room.minX) * scale
                    val h = (room.maxZ - room.minZ) * scale
                    val fill = if (!room.warrantAuthorized) StatusRed.copy(alpha = 0.16f) else Color(0xFF1A222C)
                    drawRect(fill, Offset(x0, y0), Size(w, h))
                    drawRect(BorderSlate, Offset(x0, y0), Size(w, h), style = Stroke(1.5f))
                }

                for (d in floorDoors) {
                    val col = when {
                        d.wedged -> AmberAccent
                        d.locked -> StatusRed
                        d.isOpen -> StatusGreen
                        else -> TextSecondary
                    }
                    drawCircle(col, radius = 3.5f, center = Offset(sx(d.def.x), sy(d.def.z)))
                }

                for (ev in runner.remainingEvidence) {
                    if (ev.floor == playerFloor) {
                        drawCircle(AmberAccent, radius = 3.5f, center = Offset(sx(ev.x), sy(ev.z)))
                    }
                }

                for (m in runner.squad) {
                    if (m.floor == playerFloor && !m.damage.downed) {
                        drawCircle(StatusBlue, radius = 4f, center = Offset(sx(m.x), sy(m.z)))
                    }
                }

                for (c in runner.civilians) {
                    if (c.floor == playerFloor && !c.evacuated && !c.damage.downed) {
                        drawCircle(StatusGreen, radius = 3.5f, center = Offset(sx(c.x), sy(c.z)))
                    }
                }

                // Player icon + heading line
                val px = sx(playerX)
                val py = sy(playerZ)
                val rad = Math.toRadians(playerYawDeg.toDouble())
                val fx = -sin(rad).toFloat() * 11f
                val fz = -cos(rad).toFloat() * 11f
                drawLine(TextPrimary, Offset(px, py), Offset(px + fx, py + fz), strokeWidth = 2f)
                drawCircle(AmberAccent, radius = 5f, center = Offset(px, py))
            }
        }
    }
}
