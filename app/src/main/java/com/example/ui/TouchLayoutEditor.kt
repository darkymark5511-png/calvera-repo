package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.DefaultHudLayout
import com.example.core.HudButtonLayout
import com.example.core.I18n
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgDark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import kotlin.math.roundToInt

@Composable
fun TouchLayoutEditor(
    initialLayout: Map<String, HudButtonLayout>,
    onSave: (Map<String, HudButtonLayout>) -> Unit,
    onClose: () -> Unit
) {
    var draft by remember { mutableStateOf(initialLayout.toMutableMap()) }
    var selectedKey by remember { mutableStateOf("fire") }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark.copy(alpha = 0.92f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        draft.forEach { (key, item) ->
            val sizeDp = (64 * item.scale).roundToInt()
            val btnPx = with(density) { sizeDp.dp.toPx() }
            val xPx = (item.xNorm * widthPx - btnPx * 0.5f).roundToInt()
            val yPx = (item.yNorm * heightPx - btnPx * 0.5f).roundToInt()
            val isSelected = selectedKey == key

            Box(
                modifier = Modifier
                    .offset { IntOffset(xPx, yPx) }
                    .size(sizeDp.dp)
                    .background(if (isSelected) AmberAccent.copy(alpha = 0.35f) else SurfaceDark)
                    .border(1.dp, if (isSelected) AmberAccent else BorderSlate)
                    .pointerInput(key, widthPx, heightPx) {
                        detectDragGestures(
                            onDragStart = { selectedKey = key },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val cur = draft[key] ?: item
                                val nextMap = draft.toMutableMap()
                                nextMap[key] = cur.copy(
                                    xNorm = (cur.xNorm + dragAmount.x / widthPx).coerceIn(0.05f, 0.95f),
                                    yNorm = (cur.yNorm + dragAmount.y / heightPx).coerceIn(0.08f, 0.92f)
                                )
                                draft = nextMap
                            }
                        )
                    }
                    .clickable { selectedKey = key },
                contentAlignment = Alignment.Center
            ) {
                Text(key.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(12.dp)
                .background(SurfaceDark)
                .border(1.dp, BorderSlate)
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(I18n.t("touch_editor_title"), style = MaterialTheme.typography.titleMedium, color = AmberAccent)
            val currentScale = draft[selectedKey]?.scale ?: 1.0f
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${I18n.t("touch_editor_scale")} (${(currentScale * 100).roundToInt()}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
                Slider(
                    value = currentScale,
                    onValueChange = { s ->
                        val nextMap = draft.toMutableMap()
                        val cur = nextMap[selectedKey] ?: HudButtonLayout(0.5f, 0.5f, 1.0f)
                        nextMap[selectedKey] = cur.copy(scale = s)
                        draft = nextMap
                    },
                    valueRange = 0.70f..1.30f,
                    modifier = Modifier.width(180.dp),
                    colors = SliderDefaults.colors(thumbColor = AmberAccent, activeTrackColor = AmberAccent)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorBtn(I18n.t("reset"), "touch_editor_reset") {
                    draft = DefaultHudLayout.create().toMutableMap()
                }
                EditorBtn(I18n.t("save"), "touch_editor_save") {
                    onSave(draft)
                    onClose()
                }
                EditorBtn(I18n.t("close"), "touch_editor_close") {
                    onClose()
                }
            }
        }
    }
}

@Composable
private fun EditorBtn(label: String, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .border(1.dp, BorderSlate)
            .background(BgDark)
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
    }
}
