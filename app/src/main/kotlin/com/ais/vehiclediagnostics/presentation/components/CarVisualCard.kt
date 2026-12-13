package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors

/**
 * CarVisualCard: a small labeled diagram ORION can show under a reply
 * when it explains a part or system. Drawn with Canvas — no external
 * images, works offline. Detection is app-side keyword matching on
 * the reply text; max one card per message.
 */
enum class CarVisual(val title: String, val caption: String) {
    ENGINE("Engine", "The engine — fault codes point here first."),
    BATTERY("Battery", "12V battery — weak voltage causes many ghost faults."),
    BRAKES("Brakes", "Brake disc and caliper — pads squeeze the disc to stop."),
    TIRES("Tires", "Tire and wheel — check pressure and tread wear."),
    KEY_FOB("Key / fob", "Your key's chip must be registered to the car to start it."),
    OBD_PORT("OBD-II port", "The diagnostic port, usually under the dash by your knees."),
    COOLANT("Coolant / radiator", "Radiator and fan keep the engine from overheating."),
    ALTERNATOR("Alternator", "Charges the battery while the engine runs.")
}

object CarVisualDetector {
    // Most specific first, so "alternator not charging the battery"
    // shows the alternator, not the battery.
    private val rules: List<Pair<CarVisual, List<String>>> = listOf(
        CarVisual.ALTERNATOR to listOf("alternator"),
        CarVisual.OBD_PORT to listOf("obd-ii port", "obd port", "dlc", "diagnostic port"),
        CarVisual.KEY_FOB to listOf("key fob", "transponder", "immobilizer", "spare key", "program a key", "programming a key"),
        CarVisual.COOLANT to listOf("coolant", "radiator", "overheat", "thermostat"),
        CarVisual.BRAKES to listOf("brake", "caliper", "rotor"),
        CarVisual.TIRES to listOf("tire", "tyre", "tpms", "tread"),
        CarVisual.BATTERY to listOf("battery", "voltage", "jump start", "jump-start"),
        CarVisual.ENGINE to listOf("engine", "misfire", "spark plug", "catalytic", "p0")
    )

    fun detect(text: String): CarVisual? {
        val lower = text.lowercase()
        return rules.firstOrNull { (_, words) -> words.any { it in lower } }?.first
    }
}

private val VisualViolet = Color(0xFF7C6CFF)
private val VisualCyan = Color(0xFF4DD8FF)

/**
 * [big] is the voice-chat picture: one large, easy-to-understand
 * diagram filling the center of the screen, title + caption under
 * it. Same drawings as the chat card, just big.
 */
@Composable
fun CarVisualCard(visual: CarVisual, modifier: Modifier = Modifier, big: Boolean = false) {
    val shape = RoundedCornerShape(if (big) 28.dp else 16.dp)
    if (big) {
        Column(
            modifier = modifier
                .clip(shape)
                .background(CosmicColors.cardElevated.copy(alpha = 0.92f))
                .border(1.5.dp, Brush.linearGradient(listOf(VisualViolet, VisualCyan)), shape)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CarVisualDrawing(visual, Modifier.size(220.dp))
            Spacer(Modifier.height(16.dp))
            Text(
                visual.title, color = CosmicColors.textPrimary,
                fontSize = 24.sp, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                visual.caption, color = CosmicColors.textSecondary,
                fontSize = 16.sp, lineHeight = 22.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        return
    }
    Row(
        modifier = modifier
            .widthIn(max = 300.dp)
            .clip(shape)
            .background(CosmicColors.cardElevated.copy(alpha = 0.92f))
            .border(1.dp, Brush.linearGradient(listOf(VisualViolet, VisualCyan)), shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CarVisualDrawing(visual, Modifier.size(72.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                visual.title,
                color = CosmicColors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(3.dp))
            Text(
                visual.caption,
                color = CosmicColors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun CarVisualDrawing(visual: CarVisual, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = VisualViolet) =
                drawLine(color, Offset(w * x1, h * y1), Offset(w * x2, h * y2), stroke.width, StrokeCap.Round)
            fun circle(cx: Float, cy: Float, r: Float, color: Color = VisualCyan) =
                drawCircle(color, w * r, Offset(w * cx, h * cy), style = stroke)
            fun rect(x: Float, y: Float, rw: Float, rh: Float, color: Color = VisualViolet, corner: Float = 0.04f) =
                drawRoundRect(
                    color, Offset(w * x, h * y), Size(w * rw, h * rh),
                    CornerRadius(w * corner, w * corner), style = stroke
                )

            when (visual) {
                CarVisual.ENGINE -> {
                    rect(0.18f, 0.38f, 0.58f, 0.42f)
                    rect(0.30f, 0.24f, 0.34f, 0.14f, VisualCyan)
                    line(0.76f, 0.50f, 0.88f, 0.50f, VisualCyan)
                    line(0.30f, 0.80f, 0.30f, 0.90f); line(0.64f, 0.80f, 0.64f, 0.90f)
                    circle(0.47f, 0.59f, 0.10f)
                }
                CarVisual.BATTERY -> {
                    rect(0.14f, 0.34f, 0.72f, 0.48f)
                    rect(0.24f, 0.24f, 0.14f, 0.10f, VisualCyan)
                    rect(0.62f, 0.24f, 0.14f, 0.10f, VisualCyan)
                    val bolt = Path().apply {
                        moveTo(w * 0.54f, h * 0.42f); lineTo(w * 0.42f, h * 0.60f)
                        lineTo(w * 0.52f, h * 0.60f); lineTo(w * 0.44f, h * 0.76f)
                        lineTo(w * 0.62f, h * 0.54f); lineTo(w * 0.52f, h * 0.54f); close()
                    }
                    drawPath(bolt, VisualCyan)
                }
                CarVisual.BRAKES -> {
                    circle(0.46f, 0.50f, 0.34f)
                    circle(0.46f, 0.50f, 0.13f, VisualViolet)
                    drawArc(
                        VisualViolet, -60f, 120f, false,
                        Offset(w * 0.12f, h * 0.16f), Size(w * 0.68f, h * 0.68f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                CarVisual.TIRES -> {
                    circle(0.50f, 0.50f, 0.38f, VisualViolet)
                    circle(0.50f, 0.50f, 0.20f)
                    circle(0.50f, 0.50f, 0.05f, VisualViolet)
                    for (a in listOf(0f, 72f, 144f, 216f, 288f)) {
                        val rad = Math.toRadians(a.toDouble())
                        line(
                            0.50f, 0.50f,
                            0.50f + (0.19f * Math.cos(rad)).toFloat(),
                            0.50f + (0.19f * Math.sin(rad)).toFloat(), VisualCyan
                        )
                    }
                }
                CarVisual.KEY_FOB -> {
                    rect(0.32f, 0.12f, 0.36f, 0.76f, VisualViolet, 0.12f)
                    circle(0.50f, 0.32f, 0.07f)
                    circle(0.50f, 0.52f, 0.07f)
                    line(0.42f, 0.72f, 0.58f, 0.72f, VisualCyan)
                }
                CarVisual.OBD_PORT -> {
                    val trap = Path().apply {
                        moveTo(w * 0.16f, h * 0.30f); lineTo(w * 0.84f, h * 0.30f)
                        lineTo(w * 0.74f, h * 0.72f); lineTo(w * 0.26f, h * 0.72f); close()
                    }
                    drawPath(trap, VisualViolet, style = stroke)
                    for (i in 0..3) {
                        val x = 0.34f + i * 0.11f
                        line(x, 0.44f, x, 0.56f, VisualCyan)
                    }
                }
                CarVisual.COOLANT -> {
                    rect(0.14f, 0.20f, 0.72f, 0.60f)
                    for (i in 1..3) line(0.14f + i * 0.18f, 0.20f, 0.14f + i * 0.18f, 0.80f, VisualCyan)
                    circle(0.50f, 0.50f, 0.16f, VisualViolet)
                }
                CarVisual.ALTERNATOR -> {
                    circle(0.44f, 0.54f, 0.30f)
                    circle(0.44f, 0.54f, 0.10f, VisualViolet)
                    circle(0.80f, 0.28f, 0.12f, VisualViolet)
                    line(0.62f, 0.36f, 0.72f, 0.34f, VisualCyan)
                    line(0.60f, 0.72f, 0.74f, 0.40f, VisualCyan)
                }
            }
        }
}