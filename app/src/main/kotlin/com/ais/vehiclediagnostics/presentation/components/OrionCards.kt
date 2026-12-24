package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.data.ai.OrionAction
import com.ais.vehiclediagnostics.data.ai.OrionCard
import com.ais.vehiclediagnostics.data.ai.OrionCardKind
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors

private fun severityColor(severity: String): Color = when (severity.uppercase()) {
    "CRITICAL" -> Color(0xFFE5484D)
    "HIGH" -> Color(0xFFF76B15)
    "MEDIUM" -> Color(0xFFFFB224)
    "LOW" -> Color(0xFF4DD8FF)
    "OK" -> Color(0xFF2DD4BF)
    else -> Color(0xFF7C6CFF)
}

private fun kindLabel(kind: OrionCardKind): String = when (kind) {
    OrionCardKind.STATUS -> "ORION IS WORKING"
    OrionCardKind.FAULT -> "FAULT"
    OrionCardKind.LIVE -> "LIVE DATA"
    OrionCardKind.RESULT -> "RESULT"
    OrionCardKind.RECOMMENDATION -> "RECOMMENDED NEXT"
    OrionCardKind.CONFIRM -> "NEEDS YOUR OK"
    OrionCardKind.SIMULATION -> "SIMULATION — NO COMMANDS SENT TO THE CAR"
}

/**
 * One structured card in chat: what ORION is doing / found, with
 * rows of real values and, for live sensors, a waveform drawn from
 * the actual samples (static draw — no per-frame work, no lag).
 */
@Composable
fun OrionCardView(card: OrionCard, modifier: Modifier = Modifier) {
    val accent = severityColor(card.severity)
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CosmicColors.surface.copy(alpha = 0.72f))
            .border(1.dp, accent.copy(alpha = 0.55f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(accent)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                kindLabel(card.kind),
                color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            card.title, color = CosmicColors.textPrimary,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp
        )
        if (card.body.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                card.body, color = CosmicColors.textDim,
                fontSize = 13.sp, lineHeight = 18.sp
            )
        }
        if (card.series.size >= 2) {
            Spacer(Modifier.height(8.dp))
            WaveformCanvas(card.series, accent)
            if (card.seriesLabel.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(card.seriesLabel, color = CosmicColors.textDim, fontSize = 11.sp)
            }
        }
        card.rows.forEach { row ->
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    row.label, color = CosmicColors.textDim, fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    row.value, color = CosmicColors.textPrimary, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun WaveformCanvas(series: List<Float>, accent: Color) {
    Canvas(
        Modifier.fillMaxWidth().height(64.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0B0E1E).copy(alpha = 0.85f))
    ) {
        val min = series.min()
        val max = series.max()
        val range = (max - min).takeIf { it > 0.0001f } ?: 1f
        val padX = 10f
        val padY = 10f
        val w = size.width - padX * 2
        val h = size.height - padY * 2
        // Faint mid gridline.
        drawLine(
            Color.White.copy(alpha = 0.12f),
            Offset(padX, size.height / 2f), Offset(size.width - padX, size.height / 2f), 1f
        )
        val path = Path()
        series.forEachIndexed { i, v ->
            val x = padX + w * i / (series.size - 1).coerceAtLeast(1)
            val y = padY + h * (1f - (v - min) / range)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, accent, style = Stroke(width = 3f))
        series.forEachIndexed { i, v ->
            val x = padX + w * i / (series.size - 1).coerceAtLeast(1)
            val y = padY + h * (1f - (v - min) / range)
            drawCircle(accent, radius = 3.5f, center = Offset(x, y))
        }
    }
}

/** Working action buttons under an ORION message. */
@Composable
fun OrionActionRow(
    actions: List<OrionAction>,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (actions.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { action ->
                    val accent = if (action.destructive) Color(0xFFE5484D) else Color(0xFF2DD4BF)
                    Box(
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .pressClickable { onAction(action.id) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            action.label, color = CosmicColors.textPrimary,
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
