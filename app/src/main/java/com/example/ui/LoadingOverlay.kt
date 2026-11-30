package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.I18n
import com.example.game.UiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

private val LoadingDeepBg = Color(0xFF080B10)
private val LoadingPanelBg = Color(0xFF0E131B)

@Composable
fun LoadingOverlay(state: UiState) {
    val prog = state.loading.progress.coerceIn(0.05f, 1f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LoadingDeepBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 28.dp, vertical = 22.dp)
            .testTag("loading_overlay")
    ) {
        // Center Unit Crest & Title
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 560.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Canvas(modifier = Modifier.size(64.dp)) {
                val w = size.width
                val h = size.height
                val shield = Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    lineTo(w * 0.88f, h * 0.22f)
                    lineTo(w * 0.82f, h * 0.64f)
                    lineTo(w * 0.50f, h * 0.92f)
                    lineTo(w * 0.18f, h * 0.64f)
                    lineTo(w * 0.12f, h * 0.22f)
                    close()
                }
                drawPath(shield, color = LoadingPanelBg)
                drawPath(shield, color = AmberAccent, style = Stroke(width = 2.4.dp.toPx()))
                drawLine(
                    color = AmberAccent,
                    start = Offset(w * 0.30f, h * 0.44f),
                    end = Offset(w * 0.70f, h * 0.44f),
                    strokeWidth = 2.dp.toPx()
                )
                drawLine(
                    color = AmberAccent.copy(alpha = 0.75f),
                    start = Offset(w * 0.50f, h * 0.28f),
                    end = Offset(w * 0.50f, h * 0.72f),
                    strokeWidth = 2.dp.toPx()
                )
            }

            Text(
                text = I18n.t("app_title"),
                style = MaterialTheme.typography.displayMedium,
                color = TextPrimary
            )
            Text(
                text = I18n.t("unit_crest"),
                style = MaterialTheme.typography.labelMedium,
                color = AmberAccent
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = I18n.t(state.loading.briefingKey),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier
                    .background(LoadingPanelBg, RoundedCornerShape(4.dp))
                    .border(1.dp, BorderSlate, RoundedCornerShape(4.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }

        // Bottom Stage Telemetry & Progress Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = I18n.t("load_title"),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Text(
                    text = "${I18n.t(state.loading.stageKey)}  ${(prog * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberAccent
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(LoadingPanelBg, RoundedCornerShape(2.dp))
                    .border(1.dp, BorderSlate, RoundedCornerShape(2.dp))
                    .testTag("loading_progress_bar")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(prog)
                        .fillMaxHeight()
                        .background(AmberAccent, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}
