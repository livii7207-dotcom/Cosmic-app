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
import kotlin.math.cos
import kotlin.math.sin

/**
 * ORION diagram cards: rich, labeled, photo-style illustrations of the
 * part being explained (engine, battery, brakes, tire, key/fob, OBD-II
 * port, coolant/radiator, alternator). They are drawn in-app with
 * gradients, shading and part labels so they work offline with no
 * external image assets or licensing risk. Every card carries its
 * title plus an "Illustrated diagram" pill and an explicit note that
 * it is an illustration, never a scan or photo of the user's vehicle.
 * Detection is app-side keyword matching; max one card per message.
 */
data class VisualLabel(val text: String, val x: Float, val y: Float)

enum class CarVisual(
    val title: String,
    val caption: String,
    val labels: List<VisualLabel>
) {
    ENGINE(
        "Engine", "Fault codes usually point here first.",
        listOf(VisualLabel("Valve cover", 0.05f, 0.07f), VisualLabel("Intake", 0.72f, 0.07f), VisualLabel("Belt + pulley", 0.66f, 0.52f))
    ),
    BATTERY(
        "Battery", "Weak 12V voltage causes many ghost faults.",
        listOf(VisualLabel("+ terminal", 0.05f, 0.07f), VisualLabel("- terminal", 0.70f, 0.07f), VisualLabel("12V case", 0.40f, 0.58f))
    ),
    BRAKES(
        "Brakes", "The caliper squeezes pads against the disc to stop.",
        listOf(VisualLabel("Brake disc", 0.05f, 0.07f), VisualLabel("Caliper", 0.70f, 0.16f), VisualLabel("Hub", 0.36f, 0.60f))
    ),
    TIRES(
        "Tires", "Check pressure, tread depth and sidewall damage.",
        listOf(VisualLabel("Tread", 0.05f, 0.07f), VisualLabel("Alloy rim", 0.68f, 0.10f), VisualLabel("Valve stem", 0.66f, 0.55f))
    ),
    KEY_FOB(
        "Key / fob", "The key chip must be registered to the car to start it.",
        listOf(VisualLabel("Buttons", 0.62f, 0.14f), VisualLabel("Transponder chip", 0.04f, 0.30f), VisualLabel("Key blade", 0.60f, 0.58f))
    ),
    OBD_PORT(
        "OBD-II port", "The diagnostic port, usually under the dash by your knees.",
        listOf(VisualLabel("Under the dash", 0.04f, 0.07f), VisualLabel("16-pin port", 0.66f, 0.30f), VisualLabel("Adapter plug", 0.62f, 0.58f))
    ),
    COOLANT(
        "Coolant / radiator", "The radiator and fan keep the engine from overheating.",
        listOf(VisualLabel("Radiator", 0.05f, 0.07f), VisualLabel("Cooling fan", 0.40f, 0.07f), VisualLabel("Coolant tank", 0.66f, 0.52f))
    ),
    ALTERNATOR(
        "Alternator", "Charges the battery while the engine runs.",
        listOf(VisualLabel("Copper windings", 0.04f, 0.07f), VisualLabel("Pulley + belt", 0.64f, 0.07f), VisualLabel("Output post", 0.66f, 0.55f))
    )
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

private val Violet = Color(0xFF7C6CFF)
private val Cyan = Color(0xFF4DD8FF)
private val Teal = Color(0xFF2DD4BF)

@Composable
fun CarVisualCard(visual: CarVisual, modifier: Modifier = Modifier, big: Boolean = false, showCaption: Boolean = true) {
    val shape = RoundedCornerShape(if (big) 28.dp else 22.dp)
    BoxWithConstraints(
        modifier = modifier
            .then(
                if (big) Modifier.fillMaxWidth().height(300.dp)
                else Modifier.widthIn(max = 340.dp).fillMaxWidth().height(212.dp)
            )
            .clip(shape)
            .background(Color(0xFF0B0E1E))
            .border(1.dp, Brush.linearGradient(listOf(Violet.copy(alpha = 0.8f), Cyan.copy(alpha = 0.8f))), shape)
    ) {
        CarVisualScene(visual, Modifier.fillMaxSize())
        visual.labels.forEach { label ->
            Box(
                modifier = Modifier
                    .offset(x = maxWidth * label.x, y = maxHeight * label.y)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(1.dp, Cyan.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    label.text, color = Color.White,
                    fontSize = if (big) 11.sp else 9.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1
                )
            }
        }
if (showCaption) Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))
                    )
                )
                .padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    visual.title, color = Color.White,
                    fontSize = if (big) 24.sp else 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f), maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Teal.copy(alpha = 0.20f))
                        .border(1.dp, Teal.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        "Illustrated diagram", color = Teal,
                        fontSize = if (big) 11.sp else 10.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                visual.caption, color = Color.White.copy(alpha = 0.82f),
                fontSize = if (big) 14.sp else 12.sp, lineHeight = 16.sp, maxLines = 2
            )
            Text(
                "Illustration only - not a scan of your vehicle.",
                color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp, maxLines = 1
            )
        }
    }
}

@Composable
private fun CarVisualScene(visual: CarVisual, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        fun p(x: Float, y: Float) = Offset(w * x, h * y)
        fun rr(x: Float, y: Float, rw: Float, rh: Float, r: Float, color: Color) =
            drawRoundRect(color, p(x, y), Size(w * rw, h * rh), CornerRadius(w * r, w * r))
        fun rrb(x: Float, y: Float, rw: Float, rh: Float, r: Float, brush: Brush) =
            drawRoundRect(brush, p(x, y), Size(w * rw, h * rh), CornerRadius(w * r, w * r))
        fun circ(cx: Float, cy: Float, r: Float, color: Color) =
            drawCircle(color, h * r, p(cx, cy))
        fun circb(cx: Float, cy: Float, r: Float, brush: Brush) =
            drawCircle(brush, h * r, p(cx, cy))
        fun ring(cx: Float, cy: Float, r: Float, color: Color, width: Float) =
            drawCircle(color, h * r, p(cx, cy), style = Stroke(h * width))
        fun ell(cx: Float, cy: Float, rw: Float, rh: Float, color: Color) =
            drawOval(color, p(cx - rw / 2f, cy - rh / 2f), Size(w * rw, h * rh))
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, width: Float) =
            drawLine(color, p(x1, y1), p(x2, y2), h * width, StrokeCap.Round)
        fun poly(color: Color, pts: List<Pair<Float, Float>>) {
            val path = Path()
            pts.forEachIndexed { i, pt ->
                if (i == 0) path.moveTo(w * pt.first, h * pt.second)
                else path.lineTo(w * pt.first, h * pt.second)
            }
            path.close()
            drawPath(path, color)
        }
        fun curve(color: Color, width: Float, pts: List<Pair<Float, Float>>) {
            val path = Path()
            path.moveTo(w * pts[0].first, h * pts[0].second)
            for (i in 1 until pts.size - 1) {
                path.quadraticBezierTo(
                    w * pts[i].first, h * pts[i].second,
                    w * pts[i + 1].first, h * pts[i + 1].second
                )
            }
            drawPath(path, color, style = Stroke(h * width, cap = StrokeCap.Round))
        }
        fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float, color: Color, width: Float) =
            drawArc(
                color, start, sweep, false,
                Offset(w * cx - h * r, h * cy - h * r), Size(h * r * 2f, h * r * 2f),
                style = Stroke(h * width, cap = StrokeCap.Round)
            )
        fun bolt(cx: Float, cy: Float, r: Float) {
            circ(cx, cy, r, Color(0xFFD7DEE8))
            circ(cx, cy, r * 0.45f, Color(0xFF39424F))
        }
        fun vgrad(colors: List<Color>, y1: Float, y2: Float) =
            Brush.verticalGradient(colors, startY = h * y1, endY = h * y2)
        fun metal(x1: Float, x2: Float) = Brush.horizontalGradient(
            listOf(Color(0xFF59636F), Color(0xFFC9D3DF), Color(0xFF6B7684), Color(0xFFAEB9C6)),
            startX = w * x1, endX = w * x2
        )

        // Photo-style backdrop: dark garage wall, glow, floor, shadow.
        drawRect(vgrad(listOf(Color(0xFF1B2140), Color(0xFF0B0E1E), Color(0xFF05060F)), 0f, 1f), p(0f, 0f), size)
        drawCircle(
            Brush.radialGradient(
                listOf(Violet.copy(alpha = 0.42f), Cyan.copy(alpha = 0.14f), Color.Transparent),
                center = p(0.5f, 0.42f), radius = h * 0.62f
            ), h * 0.62f, p(0.5f, 0.42f)
        )
        drawRect(vgrad(listOf(Color(0xFF141A30), Color(0xFF05060F)), 0.76f, 1f), p(0f, 0.76f), Size(w, h * 0.24f))
        line(0.03f, 0.76f, 0.97f, 0.76f, Cyan.copy(alpha = 0.22f), 0.006f)
        for (i in 0..26) {
            val sx = ((i * 37) % 100) / 100f
            val sy = ((i * 53) % 62) / 100f + 0.04f
            circ(sx, sy, 0.006f, Color.White.copy(alpha = 0.20f))
        }
        ell(0.5f, 0.79f, 0.66f, 0.09f, Color.Black.copy(alpha = 0.55f))

        when (visual) {
            CarVisual.ENGINE -> {
                curve(Color(0xFF232936), 0.055f, listOf(0.70f to 0.34f, 0.84f to 0.26f, 0.90f to 0.20f))
                rrb(0.78f, 0.13f, 0.17f, 0.17f, 0.03f, vgrad(listOf(Color(0xFF39424F), Color(0xFF141922)), 0.13f, 0.30f))
                line(0.81f, 0.19f, 0.92f, 0.19f, Cyan.copy(alpha = 0.6f), 0.012f)
                rrb(0.18f, 0.36f, 0.54f, 0.40f, 0.04f, metal(0.18f, 0.72f))
                rrb(0.18f, 0.36f, 0.54f, 0.40f, 0.04f, vgrad(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)), 0.36f, 0.76f))
                for (i in 0..3) line(0.24f + i * 0.12f, 0.46f, 0.24f + i * 0.12f, 0.68f, Color(0xFF39424F).copy(alpha = 0.7f), 0.014f)
                rrb(0.22f, 0.21f, 0.46f, 0.17f, 0.05f, vgrad(listOf(Color(0xFF9FB2C8), Color(0xFF46536A)), 0.21f, 0.38f))
                for (i in 0..5) line(0.27f + i * 0.07f, 0.24f, 0.27f + i * 0.07f, 0.35f, Color.White.copy(alpha = 0.35f), 0.010f)
                circ(0.33f, 0.205f, 0.035f, Color(0xFF141922)); ring(0.33f, 0.205f, 0.035f, Color(0xFFFFC94D), 0.012f)
                curve(Color(0xFF8A5A33), 0.035f, listOf(0.20f to 0.48f, 0.10f to 0.58f, 0.13f to 0.74f))
                curve(Color(0xFF232936), 0.040f, listOf(0.62f to 0.40f, 0.76f to 0.46f, 0.80f to 0.56f))
                poly(Color(0xFF232936), listOf(0.26f to 0.76f, 0.64f to 0.76f, 0.58f to 0.84f, 0.32f to 0.84f))
                line(0.74f, 0.55f, 0.60f, 0.72f, Color(0xFF0D1017), 0.045f)
                circb(0.79f, 0.63f, 0.115f, Brush.radialGradient(listOf(Color(0xFFD7DEE8), Color(0xFF39424F)), center = p(0.79f, 0.63f), radius = h * 0.115f))
                ring(0.79f, 0.63f, 0.085f, Color(0xFF141922), 0.020f); bolt(0.79f, 0.63f, 0.030f)
                circ(0.58f, 0.73f, 0.055f, Color(0xFF39424F)); bolt(0.58f, 0.73f, 0.020f)
                line(0.66f, 0.30f, 0.70f, 0.16f, Color(0xFFFFC94D), 0.016f); circ(0.705f, 0.15f, 0.022f, Color(0xFFFFC94D))
                bolt(0.24f, 0.42f, 0.018f); bolt(0.66f, 0.42f, 0.018f); bolt(0.24f, 0.70f, 0.018f); bolt(0.66f, 0.70f, 0.018f)
            }
            CarVisual.BATTERY -> {
                curve(Color(0xFFB3261E), 0.045f, listOf(0.27f to 0.24f, 0.12f to 0.16f, 0.03f to 0.30f))
                curve(Color(0xFF141922), 0.045f, listOf(0.73f to 0.24f, 0.88f to 0.16f, 0.97f to 0.30f))
                poly(Color(0xFF2A3140), listOf(0.18f to 0.36f, 0.27f to 0.24f, 0.91f to 0.24f, 0.82f to 0.36f))
                poly(Color(0xFF11151F), listOf(0.82f to 0.36f, 0.91f to 0.24f, 0.91f to 0.66f, 0.82f to 0.78f))
                rrb(0.18f, 0.36f, 0.64f, 0.42f, 0.03f, vgrad(listOf(Color(0xFF39424F), Color(0xFF0D1017)), 0.36f, 0.78f))
                for (i in 0..5) rr(0.34f + i * 0.06f, 0.27f, 0.045f, 0.055f, 0.012f, Color(0xFF141922))
                rr(0.22f, 0.20f, 0.10f, 0.10f, 0.02f, Color(0xFFB3261E)); circ(0.27f, 0.22f, 0.032f, Color(0xFFD7DEE8))
                line(0.245f, 0.22f, 0.295f, 0.22f, Color.White, 0.014f); line(0.27f, 0.195f, 0.27f, 0.245f, Color.White, 0.014f)
                rr(0.68f, 0.20f, 0.10f, 0.10f, 0.02f, Color(0xFF141922)); circ(0.73f, 0.22f, 0.032f, Color(0xFFD7DEE8))
                line(0.705f, 0.22f, 0.755f, 0.22f, Color.White, 0.014f)
                rrb(0.33f, 0.47f, 0.34f, 0.22f, 0.02f, vgrad(listOf(Color(0xFFF4E9C8), Color(0xFFD9C98F)), 0.47f, 0.69f))
                rr(0.33f, 0.47f, 0.34f, 0.055f, 0.02f, Color(0xFFB3261E))
                poly(Color(0xFFFFC94D), listOf(0.52f to 0.54f, 0.46f to 0.63f, 0.51f to 0.63f, 0.47f to 0.68f, 0.56f to 0.58f, 0.51f to 0.58f))
                line(0.36f, 0.65f, 0.44f, 0.65f, Color(0xFF39424F), 0.012f)
                line(0.57f, 0.65f, 0.64f, 0.65f, Color(0xFF39424F), 0.012f)
                rr(0.16f, 0.74f, 0.68f, 0.045f, 0.015f, Color(0xFF59636F))
            }
            CarVisual.BRAKES -> {
                arc(0.46f, 0.48f, 0.40f, 95f, 170f, Color(0xFF0D1017), 0.11f)
                circb(0.46f, 0.48f, 0.355f, Brush.radialGradient(listOf(Color(0xFFF0F4F8), Color(0xFF9AA7B5), Color(0xFF59636F)), center = p(0.46f, 0.48f), radius = h * 0.355f))
                ring(0.46f, 0.48f, 0.30f, Color(0xFF6B7684), 0.012f)
                ring(0.46f, 0.48f, 0.21f, Color(0xFF6B7684), 0.010f)
                for (i in 0 until 18) {
                    val a = i * 20.0 * Math.PI / 180.0
                    drawCircle(Color(0xFF39424F), h * 0.014f, Offset(w * 0.46f + (cos(a) * h * 0.26f).toFloat(), h * 0.48f + (sin(a) * h * 0.26f).toFloat()))
                }
                circb(0.46f, 0.48f, 0.145f, Brush.radialGradient(listOf(Color(0xFFD7DEE8), Color(0xFF59636F)), center = p(0.46f, 0.48f), radius = h * 0.145f))
                for (i in 0 until 5) {
                    val a = i * 72.0 * Math.PI / 180.0
                    drawCircle(Color(0xFF141922), h * 0.026f, Offset(w * 0.46f + (cos(a) * h * 0.085f).toFloat(), h * 0.48f + (sin(a) * h * 0.085f).toFloat()))
                }
                bolt(0.46f, 0.48f, 0.034f)
                arc(0.46f, 0.48f, 0.315f, -68f, 128f, Color(0xFFB3261E), 0.125f)
                arc(0.46f, 0.48f, 0.315f, -68f, 128f, Color(0xFFE0524D).copy(alpha = 0.55f), 0.045f)
                bolt(0.66f, 0.24f, 0.024f); bolt(0.72f, 0.46f, 0.024f); bolt(0.66f, 0.68f, 0.024f)
                curve(Color(0xFF141922), 0.028f, listOf(0.68f to 0.20f, 0.84f to 0.12f, 0.95f to 0.22f))
            }
            CarVisual.TIRES -> {
                circb(0.5f, 0.48f, 0.405f, Brush.radialGradient(listOf(Color(0xFF2A3140), Color(0xFF05070B)), center = p(0.5f, 0.48f), radius = h * 0.405f))
                for (i in 0 until 36) {
                    val a = i * 10.0 * Math.PI / 180.0
                    drawLine(
                        Color(0xFF39424F),
                        Offset(w * 0.5f + (cos(a) * h * 0.345f).toFloat(), h * 0.48f + (sin(a) * h * 0.345f).toFloat()),
                        Offset(w * 0.5f + (cos(a) * h * 0.40f).toFloat(), h * 0.48f + (sin(a) * h * 0.40f).toFloat()),
                        h * 0.022f, StrokeCap.Round
                    )
                }
                ring(0.5f, 0.48f, 0.325f, Color(0xFF39424F), 0.010f)
                circb(0.5f, 0.48f, 0.245f, Brush.radialGradient(listOf(Color(0xFFF0F4F8), Color(0xFF8B97A6)), center = p(0.5f, 0.48f), radius = h * 0.245f))
                circ(0.5f, 0.48f, 0.205f, Color(0xFF141922))
                for (i in 0 until 5) {
                    val a = (i * 72.0 - 90.0) * Math.PI / 180.0
                    drawLine(
                        Color(0xFFC9D3DF), p(0.5f, 0.48f),
                        Offset(w * 0.5f + (cos(a) * h * 0.20f).toFloat(), h * 0.48f + (sin(a) * h * 0.20f).toFloat()),
                        h * 0.075f, StrokeCap.Round
                    )
                }
                circb(0.5f, 0.48f, 0.075f, Brush.radialGradient(listOf(Color(0xFFD7DEE8), Color(0xFF59636F)), center = p(0.5f, 0.48f), radius = h * 0.075f))
                for (i in 0 until 5) {
                    val a = i * 72.0 * Math.PI / 180.0
                    drawCircle(Color(0xFF39424F), h * 0.016f, Offset(w * 0.5f + (cos(a) * h * 0.045f).toFloat(), h * 0.48f + (sin(a) * h * 0.045f).toFloat()))
                }
                arc(0.5f, 0.48f, 0.285f, 140f, 70f, Color.White.copy(alpha = 0.28f), 0.018f)
                line(0.665f, 0.60f, 0.70f, 0.65f, Color(0xFFD7DEE8), 0.018f); circ(0.705f, 0.655f, 0.018f, Color(0xFFFFC94D))
            }
            CarVisual.KEY_FOB -> {
                ring(0.5f, 0.13f, 0.075f, Color(0xFFC9D3DF), 0.018f)
                poly(Color(0xFF2B1B69), listOf(0.30f to 0.30f, 0.40f to 0.24f, 0.34f to 0.72f, 0.24f to 0.76f))
                rrb(0.37f, 0.17f, 0.27f, 0.50f, 0.09f, vgrad(listOf(Color(0xFF39424F), Color(0xFF0D1017)), 0.17f, 0.67f))
                rr(0.37f, 0.17f, 0.27f, 0.50f, 0.09f, Color.Transparent)
                line(0.41f, 0.21f, 0.41f, 0.62f, Color.White.copy(alpha = 0.22f), 0.012f)
                for (i in 0..2) {
                    rrb(0.435f, 0.24f + i * 0.13f, 0.14f, 0.095f, 0.04f, vgrad(listOf(Color(0xFF59636F), Color(0xFF232936)), 0.24f, 0.62f))
                }
                arc(0.505f, 0.285f, 0.030f, 180f, 180f, Color.White, 0.014f)
                rr(0.485f, 0.285f, 0.04f, 0.035f, 0.008f, Color.White)
                arc(0.505f, 0.415f, 0.030f, 180f, 140f, Cyan, 0.014f)
                rr(0.485f, 0.415f, 0.04f, 0.035f, 0.008f, Cyan)
                poly(Color(0xFFE0524D), listOf(0.505f to 0.525f, 0.535f to 0.575f, 0.475f to 0.575f))
                circ(0.585f, 0.205f, 0.014f, Color(0xFFE0524D))
                poly(Color(0xFFC9D3DF), listOf(0.47f to 0.67f, 0.54f to 0.67f, 0.54f to 0.86f, 0.50f to 0.90f, 0.47f to 0.86f))
                line(0.54f, 0.74f, 0.50f, 0.74f, Color(0xFF59636F), 0.014f)
                line(0.54f, 0.80f, 0.50f, 0.80f, Color(0xFF59636F), 0.014f)
                rr(0.20f, 0.44f, 0.10f, 0.07f, 0.015f, Color(0xFF123B2A))
                line(0.215f, 0.475f, 0.285f, 0.475f, Teal, 0.010f)
            }
            CarVisual.OBD_PORT -> {
                rrb(0.05f, 0.16f, 0.90f, 0.62f, 0.06f, vgrad(listOf(Color(0xFF2A3140), Color(0xFF0D1017)), 0.16f, 0.78f))
                line(0.08f, 0.26f, 0.92f, 0.26f, Color.White.copy(alpha = 0.14f), 0.010f)
                line(0.08f, 0.68f, 0.92f, 0.68f, Color.Black.copy(alpha = 0.6f), 0.012f)
                rr(0.10f, 0.34f, 0.14f, 0.24f, 0.03f, Color(0xFF141922))
                circ(0.17f, 0.46f, 0.035f, Color(0xFF39424F))
                poly(Color(0xFF59636F), listOf(0.31f to 0.32f, 0.69f to 0.32f, 0.63f to 0.58f, 0.37f to 0.58f))
                poly(Color(0xFF05070B), listOf(0.345f to 0.36f, 0.655f to 0.36f, 0.61f to 0.54f, 0.39f to 0.54f))
                for (row in 0..1) {
                    for (i in 0..7) {
                        rr(0.385f + i * 0.033f, 0.405f + row * 0.075f, 0.018f, 0.045f, 0.004f, Color(0xFFFFC94D))
                    }
                }
                poly(Violet, listOf(0.40f to 0.58f, 0.60f to 0.58f, 0.57f to 0.72f, 0.43f to 0.72f))
                circ(0.5f, 0.66f, 0.020f, Teal)
                curve(Color(0xFF141922), 0.035f, listOf(0.5f to 0.72f, 0.62f to 0.82f, 0.82f to 0.84f))
                bolt(0.10f, 0.21f, 0.016f); bolt(0.90f, 0.21f, 0.016f)
            }
            CarVisual.COOLANT -> {
                curve(Color(0xFF141922), 0.055f, listOf(0.62f to 0.30f, 0.74f to 0.24f, 0.84f to 0.28f))
                curve(Color(0xFF141922), 0.050f, listOf(0.62f to 0.68f, 0.76f to 0.74f, 0.88f to 0.70f))
                rrb(0.09f, 0.22f, 0.57f, 0.54f, 0.03f, metal(0.09f, 0.66f))
                rr(0.13f, 0.26f, 0.49f, 0.46f, 0.02f, Color(0xFF232936))
                for (i in 0..12) line(0.15f + i * 0.038f, 0.27f, 0.15f + i * 0.038f, 0.71f, Color(0xFF59636F).copy(alpha = 0.75f), 0.008f)
                for (i in 0..7) line(0.14f, 0.29f + i * 0.06f, 0.61f, 0.29f + i * 0.06f, Color(0xFF39424F).copy(alpha = 0.8f), 0.007f)
                ring(0.375f, 0.49f, 0.205f, Color(0xFF0D1017), 0.035f)
                for (i in 0 until 7) {
                    val a = i * 51.4 * Math.PI / 180.0
                    drawLine(
                        Color(0xFF9AA7B5), p(0.375f, 0.49f),
                        Offset(w * 0.375f + (cos(a) * h * 0.185f).toFloat(), h * 0.49f + (sin(a) * h * 0.185f).toFloat()),
                        h * 0.055f, StrokeCap.Round
                    )
                }
                circb(0.375f, 0.49f, 0.070f, Brush.radialGradient(listOf(Color(0xFFD7DEE8), Color(0xFF39424F)), center = p(0.375f, 0.49f), radius = h * 0.07f))
                rrb(0.74f, 0.30f, 0.16f, 0.38f, 0.05f, vgrad(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.16f)), 0.30f, 0.68f))
                rr(0.755f, 0.50f, 0.13f, 0.165f, 0.04f, Color(0xFFFF7BAC).copy(alpha = 0.85f))
                rr(0.775f, 0.235f, 0.09f, 0.07f, 0.02f, Color(0xFF141922))
                line(0.76f, 0.42f, 0.82f, 0.42f, Color.White.copy(alpha = 0.8f), 0.010f)
                line(0.76f, 0.50f, 0.84f, 0.50f, Color.White.copy(alpha = 0.8f), 0.010f)
            }
            CarVisual.ALTERNATOR -> {
                line(0.62f, 0.24f, 0.74f, 0.20f, Color(0xFF0D1017), 0.045f)
                line(0.64f, 0.58f, 0.76f, 0.42f, Color(0xFF0D1017), 0.045f)
                rr(0.14f, 0.18f, 0.10f, 0.14f, 0.03f, Color(0xFF59636F))
                rr(0.14f, 0.68f, 0.10f, 0.14f, 0.03f, Color(0xFF59636F))
                circb(0.42f, 0.50f, 0.325f, Brush.radialGradient(listOf(Color(0xFFF0F4F8), Color(0xFF8B97A6), Color(0xFF39424F)), center = p(0.42f, 0.50f), radius = h * 0.325f))
                for (i in 0 until 24) {
                    val a = i * 15.0 * Math.PI / 180.0
                    drawLine(
                        Color(0xFF59636F),
                        Offset(w * 0.42f + (cos(a) * h * 0.24f).toFloat(), h * 0.50f + (sin(a) * h * 0.24f).toFloat()),
                        Offset(w * 0.42f + (cos(a) * h * 0.315f).toFloat(), h * 0.50f + (sin(a) * h * 0.315f).toFloat()),
                        h * 0.016f, StrokeCap.Round
                    )
                }
                ring(0.42f, 0.50f, 0.225f, Color(0xFF39424F), 0.018f)
                for (i in 0 until 12) {
                    val a = i * 30.0 * Math.PI / 180.0
                    drawCircle(Color(0xFFC97B3D), h * 0.030f, Offset(w * 0.42f + (cos(a) * h * 0.165f).toFloat(), h * 0.50f + (sin(a) * h * 0.165f).toFloat()))
                }
                circb(0.42f, 0.50f, 0.105f, Brush.radialGradient(listOf(Color(0xFFD7DEE8), Color(0xFF59636F)), center = p(0.42f, 0.50f), radius = h * 0.105f))
                bolt(0.42f, 0.50f, 0.034f)
                circb(0.79f, 0.30f, 0.145f, Brush.radialGradient(listOf(Color(0xFF59636F), Color(0xFF0D1017)), center = p(0.79f, 0.30f), radius = h * 0.145f))
                ring(0.79f, 0.30f, 0.115f, Color(0xFF9AA7B5), 0.014f)
                ring(0.79f, 0.30f, 0.082f, Color(0xFF9AA7B5), 0.012f)
                bolt(0.79f, 0.30f, 0.030f)
                rr(0.68f, 0.60f, 0.07f, 0.10f, 0.02f, Color(0xFFB3261E))
                circ(0.715f, 0.60f, 0.028f, Color(0xFFFFC94D))
                curve(Color(0xFFB3261E), 0.032f, listOf(0.715f to 0.64f, 0.84f to 0.72f, 0.96f to 0.68f))
                bolt(0.19f, 0.25f, 0.022f); bolt(0.19f, 0.75f, 0.022f)
            }
        }
        // Soft top light, like a photo taken under a work lamp.
        drawRect(
            vgrad(listOf(Color.White.copy(alpha = 0.13f), Color.Transparent), 0f, 0.42f),
            p(0f, 0f), Size(w, h * 0.42f)
        )
    }
}
