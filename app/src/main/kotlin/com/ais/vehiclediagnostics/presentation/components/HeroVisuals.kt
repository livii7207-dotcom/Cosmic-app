package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors
import com.ais.vehiclediagnostics.presentation.theme.StatusGood
import com.ais.vehiclediagnostics.presentation.theme.StatusWarning

/**
 * HeroVisuals: big neon hero art drawn with Canvas (no external images,
 * works offline), in the style of Liv's concept: one large glowing
 * visual per screen. Deliberately NO hero car image — that waits until
 * the app can match the picture to the car actually looked up/connected.
 */
private val HeroViolet = Color(0xFF7C6CFF)
private val HeroCyan = Color(0xFF4DD8FF)
private val HeroBrush = Brush.linearGradient(listOf(HeroViolet, HeroCyan))

/** Neon engine outline with a soft glow and an orbit ring behind it. */
@Composable
fun EngineHero(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(170.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // Orbit ellipse behind the engine.
        rotate(-12f, Offset(cx, cy)) {
            drawOval(
                brush = Brush.linearGradient(
                    listOf(HeroViolet.copy(alpha = 0.55f), HeroCyan.copy(alpha = 0.55f))
                ),
                topLeft = Offset(cx - w * 0.42f, cy - h * 0.30f),
                size = Size(w * 0.84f, h * 0.60f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        // Glow dot on the orbit.
        drawCircle(HeroCyan, 4.dp.toPx(), Offset(cx + w * 0.38f, cy - h * 0.20f))
        drawCircle(HeroCyan.copy(alpha = 0.25f), 9.dp.toPx(), Offset(cx + w * 0.38f, cy - h * 0.20f))

        // Check-engine style outline, centered.
        val ew = w * 0.46f
        val eh = h * 0.52f
        val x0 = cx - ew / 2f
        val y0 = cy - eh / 2f
        fun p(fx: Float, fy: Float) = Offset(x0 + ew * fx, y0 + eh * fy)
        val engine = Path().apply {
            moveTo(p(0.06f, 0.30f).x, p(0.06f, 0.30f).y)
            lineTo(p(0.06f, 0.62f).x, p(0.06f, 0.62f).y)
            lineTo(p(0.18f, 0.62f).x, p(0.18f, 0.62f).y)
            lineTo(p(0.18f, 0.88f).x, p(0.18f, 0.88f).y)
            lineTo(p(0.82f, 0.88f).x, p(0.82f, 0.88f).y)
            lineTo(p(0.82f, 0.62f).x, p(0.82f, 0.62f).y)
            lineTo(p(0.94f, 0.62f).x, p(0.94f, 0.62f).y)
            lineTo(p(0.94f, 0.30f).x, p(0.94f, 0.30f).y)
            lineTo(p(0.74f, 0.30f).x, p(0.74f, 0.30f).y)
            lineTo(p(0.74f, 0.12f).x, p(0.74f, 0.12f).y)
            lineTo(p(0.40f, 0.12f).x, p(0.40f, 0.12f).y)
            lineTo(p(0.40f, 0.30f).x, p(0.40f, 0.30f).y)
            close()
        }
        // Glow passes, then the bright core stroke.
        drawPath(engine, HeroViolet.copy(alpha = 0.18f), style = Stroke(11.dp.toPx(), cap = StrokeCap.Round))
        drawPath(engine, HeroCyan.copy(alpha = 0.22f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(engine, HeroBrush, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        // Inner detail lines.
        drawLine(HeroCyan.copy(alpha = 0.7f), p(0.32f, 0.52f), p(0.68f, 0.52f), 2.5.dp.toPx(), StrokeCap.Round)
        drawLine(HeroViolet.copy(alpha = 0.7f), p(0.32f, 0.70f), p(0.56f, 0.70f), 2.5.dp.toPx(), StrokeCap.Round)
    }
}

/** Key fob with lock/unlock/trunk glyphs and violet/cyan orbit rings. */
@Composable
fun KeyFobHero(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(190.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // Orbit rings behind the fob.
        rotate(-18f, Offset(cx, cy)) {
            drawOval(
                brush = Brush.linearGradient(
                    listOf(HeroViolet.copy(alpha = 0.65f), HeroCyan.copy(alpha = 0.65f))
                ),
                topLeft = Offset(cx - w * 0.40f, cy - h * 0.26f),
                size = Size(w * 0.80f, h * 0.52f),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        rotate(14f, Offset(cx, cy)) {
            drawOval(
                color = HeroCyan.copy(alpha = 0.35f),
                topLeft = Offset(cx - w * 0.34f, cy - h * 0.34f),
                size = Size(w * 0.68f, h * 0.68f),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        drawCircle(HeroViolet, 4.dp.toPx(), Offset(cx - w * 0.36f, cy + h * 0.14f))
        drawCircle(HeroViolet.copy(alpha = 0.25f), 9.dp.toPx(), Offset(cx - w * 0.36f, cy + h * 0.14f))

        // Fob body: dark glass, gradient outline, soft glow.
        val fw = h * 0.42f
        val fh = h * 0.86f
        val fx = cx - fw / 2f
        val fy = cy - fh / 2f
        val corner = CornerRadius(fw * 0.34f, fw * 0.34f)
        drawRoundRect(
            HeroViolet.copy(alpha = 0.20f), Offset(fx, fy), Size(fw, fh), corner,
            style = Stroke(11.dp.toPx(), cap = StrokeCap.Round)
        )
        drawRoundRect(Color(0xFF0B0E1E), Offset(fx, fy), Size(fw, fh), corner)
        drawRoundRect(HeroBrush, Offset(fx, fy), Size(fw, fh), corner, style = Stroke(3.dp.toPx()))

        // Three button sections.
        val glyphStroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
        for (i in 0..2) {
            val by = fy + fh * (0.10f + i * 0.28f)
            if (i > 0) {
                drawLine(
                    HeroCyan.copy(alpha = 0.35f),
                    Offset(fx + fw * 0.18f, by - fh * 0.04f),
                    Offset(fx + fw * 0.82f, by - fh * 0.04f),
                    1.5.dp.toPx(), StrokeCap.Round
                )
            }
            val gx = cx
            val gy = by + fh * 0.10f
            when (i) {
                0, 1 -> {
                    // Padlock: shackle arc + body. Unlock (i=1) shackle sits open.
                    val shackleTop = gy - fh * 0.055f
                    drawArc(
                        if (i == 0) HeroCyan else HeroViolet, 180f, 180f, false,
                        Offset(gx - fw * 0.13f, shackleTop - fh * 0.045f + if (i == 1) -fh * 0.02f else 0f),
                        Size(fw * 0.26f, fh * 0.09f), style = glyphStroke
                    )
                    drawRoundRect(
                        if (i == 0) HeroCyan else HeroViolet,
                        Offset(gx - fw * 0.16f, gy - fh * 0.01f),
                        Size(fw * 0.32f, fh * 0.085f),
                        CornerRadius(3.dp.toPx(), 3.dp.toPx()), style = glyphStroke
                    )
                    drawCircle(Color.White, 2.5.dp.toPx(), Offset(gx, gy + fh * 0.032f))
                }
                else -> {
                    // Trunk: simple car silhouette line.
                    val car = Path().apply {
                        moveTo(gx - fw * 0.24f, gy + fh * 0.045f)
                        lineTo(gx - fw * 0.16f, gy - fh * 0.01f)
                        lineTo(gx - fw * 0.07f, gy - fh * 0.045f)
                        lineTo(gx + fw * 0.10f, gy - fh * 0.045f)
                        lineTo(gx + fw * 0.20f, gy - fh * 0.005f)
                        lineTo(gx + fw * 0.26f, gy + fh * 0.045f)
                    }
                    drawPath(car, HeroCyan, style = glyphStroke)
                    drawCircle(HeroCyan, 3.dp.toPx(), Offset(gx - fw * 0.14f, gy + fh * 0.055f), style = glyphStroke)
                    drawCircle(HeroCyan, 3.dp.toPx(), Offset(gx + fw * 0.15f, gy + fh * 0.055f), style = glyphStroke)
                }
            }
        }
    }
}

/** Honest checklist states — green only when the app actually knows. */
enum class CheckState { OK, PENDING, BLOCKED }

data class ChecklistItem(val label: String, val status: String, val state: CheckState)

@Composable
fun ReadinessChecklist(items: List<ChecklistItem>, modifier: Modifier = Modifier) {
    AISCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = when (item.state) {
                            CheckState.OK -> Icons.Default.CheckCircle
                            CheckState.PENDING -> Icons.Default.RadioButtonUnchecked
                            CheckState.BLOCKED -> Icons.Default.Warning
                        },
                        contentDescription = null,
                        tint = when (item.state) {
                            CheckState.OK -> StatusGood
                            CheckState.PENDING -> CosmicColors.textDim
                            CheckState.BLOCKED -> StatusWarning
                        },
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            item.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicColors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            item.status,
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )
                    }
                }
            }
        }
    }
}
