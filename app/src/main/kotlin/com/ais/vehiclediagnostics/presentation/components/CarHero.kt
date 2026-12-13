package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * CarHero: the matching-car hero for the home screen. Liv's rule
 * (Dec 12, 2026): no generic hero car — this only appears once the
 * app actually knows the car (year + make from VIN decode or the
 * connected adapter), and the silhouette matches that car's body
 * style. Drawn with Canvas, neon violet->cyan like the concept art,
 * no external images so it works offline for any car.
 */
enum class CarBodyStyle(val label: String) {
    SEDAN("Sedan"),
    COUPE("Coupe"),
    HATCHBACK("Hatchback"),
    WAGON("Wagon"),
    SUV("SUV"),
    TRUCK("Pickup truck"),
    VAN("Van")
}

object CarBodyStyleClassifier {

    /**
     * Body style from make + model keywords. Model names are matched
     * on a compact form (lowercase, punctuation/spaces removed) so
     * "CR-V", "F-150" and "Model Y" all hit. Unknown cars default to
     * sedan — the most common shape, and the hero only shows when
     * year + make are known anyway.
     */
    fun classify(make: String, model: String, bodyClass: String = ""): CarBodyStyle {
        // vPIC BodyClass is authoritative when we have it
        // ("Pickup", "Sport Utility Vehicle (SUV)/Multi-Purpose
        // Vehicle (MPV)", "Sedan/Saloon", "Hatchback/Liftback/Notchback",
        // "Wagon", "Coupe", "Convertible/Cabriolet", "Van", "Minivan").
        val bc = bodyClass.lowercase()
        when {
            "pickup" in bc -> return CarBodyStyle.TRUCK
            "sport utility" in bc || "multi-purpose" in bc || "crossover" in bc ->
                return CarBodyStyle.SUV
            "minivan" in bc || bc.startsWith("van") -> return CarBodyStyle.VAN
            "hatchback" in bc || "liftback" in bc -> return CarBodyStyle.HATCHBACK
            "wagon" in bc -> return CarBodyStyle.WAGON
            "coupe" in bc || "convertible" in bc || "cabriolet" in bc ||
                "roadster" in bc -> return CarBodyStyle.COUPE
            "sedan" in bc || "saloon" in bc -> return CarBodyStyle.SEDAN
        }
        val mk = compact(make)
        val md = compact(model)
        if (md.isEmpty()) return makeFallback(mk)

        // Explicit body words in the model name win first
        // ("Civic Hatchback", "Mustang Convertible", ...).
        when {
            "hatchback" in md || md.endsWith("hatch") -> return CarBodyStyle.HATCHBACK
            "convertible" in md || "coupe" in md || "roadster" in md -> return CarBodyStyle.COUPE
            "wagon" in md || "avant" in md || "allroad" in md -> return CarBodyStyle.WAGON
            "minivan" in md || md.endsWith("van") -> return CarBodyStyle.VAN
            "pickup" in md || md.endsWith("truck") -> return CarBodyStyle.TRUCK
            "suv" in md || "crossover" in md -> return CarBodyStyle.SUV
            // Names that contain another model's keyword:
            // Mustang Mach-E is an SUV, Bolt EUV is not the Bolt hatch.
            "mache" in md || "bolteuv" in md -> return CarBodyStyle.SUV
        }

        // Short model codes matched exactly, so "TT" or "RX" can't
        // false-hit inside a longer name.
        exactStyles[md]?.let { return it }

        return when {
            // Van before truck: "Savana 1500" / "NV1500" are vans,
            // even though "1500" is a truck keyword.
            vanModels.any { it in md } -> CarBodyStyle.VAN
            truckModels.any { it in md } -> CarBodyStyle.TRUCK
            coupeModels.any { it in md } -> CarBodyStyle.COUPE
            hatchModels.any { it in md } -> CarBodyStyle.HATCHBACK
            wagonModels.any { it in md } -> CarBodyStyle.WAGON
            suvModels.any { it in md } || md.startsWith("cx") && mk == "mazda" ->
                CarBodyStyle.SUV
            else -> makeFallback(mk)
        }
    }

    private fun makeFallback(make: String): CarBodyStyle = when (make) {
        "jeep", "landrover", "rangerover", "hummer", "gmc" -> CarBodyStyle.SUV
        "ram" -> CarBodyStyle.TRUCK
        "mini", "smart" -> CarBodyStyle.HATCHBACK
        else -> CarBodyStyle.SEDAN
    }

    private fun compact(s: String): String =
        s.lowercase().filter { it.isLetterOrDigit() }

    private val exactStyles: Map<String, CarBodyStyle> = mapOf(
        // Coupes / roadsters
        "tt" to CarBodyStyle.COUPE, "z" to CarBodyStyle.COUPE,
        "rc" to CarBodyStyle.COUPE, "lc" to CarBodyStyle.COUPE,
        "911" to CarBodyStyle.COUPE, "718" to CarBodyStyle.COUPE,
        "86" to CarBodyStyle.COUPE,
        // SUVs by code
        "x1" to CarBodyStyle.SUV, "x2" to CarBodyStyle.SUV,
        "x3" to CarBodyStyle.SUV, "x4" to CarBodyStyle.SUV,
        "x5" to CarBodyStyle.SUV, "x6" to CarBodyStyle.SUV,
        "x7" to CarBodyStyle.SUV, "ix" to CarBodyStyle.SUV,
        "q3" to CarBodyStyle.SUV, "q5" to CarBodyStyle.SUV,
        "q7" to CarBodyStyle.SUV, "q8" to CarBodyStyle.SUV,
        "rx" to CarBodyStyle.SUV, "nx" to CarBodyStyle.SUV,
        "ux" to CarBodyStyle.SUV, "gx" to CarBodyStyle.SUV,
        "lx" to CarBodyStyle.SUV, "rz" to CarBodyStyle.SUV,
        "gla" to CarBodyStyle.SUV, "glb" to CarBodyStyle.SUV,
        "glc" to CarBodyStyle.SUV, "gle" to CarBodyStyle.SUV,
        "gls" to CarBodyStyle.SUV, "eqb" to CarBodyStyle.SUV,
        "id4" to CarBodyStyle.SUV, "idbuzz" to CarBodyStyle.VAN,
        "ev9" to CarBodyStyle.SUV, "ioniq5" to CarBodyStyle.SUV,
        "modelx" to CarBodyStyle.SUV, "modely" to CarBodyStyle.SUV,
        "v60" to CarBodyStyle.WAGON, "v90" to CarBodyStyle.WAGON
    )

    private val truckModels = listOf(
        "silverado", "sierra", "f150", "f250", "f350", "f450",
        "tacoma", "tundra", "titan", "frontier", "colorado", "canyon",
        "ranger", "maverick", "ridgeline", "gladiator", "avalanche",
        "dakota", "cybertruck", "lightning", "raptor", "1500", "2500",
        "3500", "pickup"
    )

    private val vanModels = listOf(
        "odyssey", "sienna", "caravan", "pacifica", "towncountry",
        "quest", "sedona", "carnival", "transit", "sprinter",
        "promaster", "express", "savana", "econoline", "metris",
        "nv200", "nv1500", "nv2500", "nv3500", "proace", "voyager"
    )

    private val coupeModels = listOf(
        "mustang", "camaro", "challenger", "corvette", "brz", "gr86",
        "supra", "370z", "350z", "400z", "miata", "mx5", "boxster",
        "cayman", "tiburon", "genesiscoupe",
        "frs", "z4", "slk", "slc", "amggt", "ftype",
        "eclipse", "celica", "prelude", "integra", "rsx", "s2000",
        "solstice", "crossfire"
    )

    private val hatchModels = listOf(
        "prius", "fit", "golf", "gti", "rabbit", "beetle", "leaf",
        "boltev", "spark", "sonic", "mirage", "yaris", "matrix",
        "vibe", "caliber", "forte5", "elantragt", "i3", "ev6", "veloster",
        "ioniq", "cooper", "countryman", "clubman", "xb", "xd",
        "versanote", "rio5", "fiesta",
        "focus", "mazda2", "swift", "aveo", "xrs"
    )

    private val wagonModels = listOf(
        "outback", "sportwagen", "tourx", "v60", "v90", "estate",
        "sportcombi", "magnum", "flex"
    )

    private val suvModels = listOf(
        "crv", "pilot", "passport", "hrv", "rav4", "highlander",
        "4runner", "sequoia", "landcruiser", "corollacross", "venza",
        "escape", "explorer", "expedition", "edge", "bronco",
        "equinox", "traverse", "tahoe", "suburban", "blazer",
        "trailblazer", "trax", "acadia", "terrain", "yukon", "envoy",
        "enclave", "encore", "envision", "envista", "wrangler",
        "grandcherokee", "cherokee", "compass", "renegade", "wagoneer",
        "patriot", "liberty", "nitro", "durango", "journey", "rogue",
        "murano", "pathfinder", "armada", "xterra", "kicks", "juke",
        "santafe", "tucson", "palisade", "kona", "venue", "sorento",
        "telluride", "sportage", "seltos", "soul", "niro",
        "forester", "crosstrek", "ascent", "solterra", "tribeca",
        "tiguan", "atlas", "taos", "touareg", "id4", "mache",
        "mdx", "rdx", "zdx", "xc40", "xc60", "xc90", "qx",
        "escalade", "xt4", "xt5", "xt6", "lyriq", "corsair",
        "nautilus", "aviator", "navigator", "mkc", "mkx", "mkt",
        "cayenne", "macan", "defender", "discovery", "evoque",
        "velar", "fpace", "epace", "ipace", "gv70", "gv80", "gv60",
        "modelx", "modely", "bolteuv", "equinoxev",
        "blazerev", "hummer"
    )
}

private val HeroViolet = Color(0xFF7C6CFF)
private val HeroBlue = Color(0xFF3E9BFF)
private val HeroCyan = Color(0xFF4DD8FF)
private val HeroPink = Color(0xFFFF4DA6)

/**
 * Hero card for the known car. Caller decides visibility — render
 * this only when year > 0 and make is known, never as a placeholder.
 */
@Composable
fun CarHeroCard(vehicleInfo: VehicleInfo, modifier: Modifier = Modifier) {
    val style = CarBodyStyleClassifier.classify(vehicleInfo.make, vehicleInfo.model, vehicleInfo.bodyClass)
    val shape = RoundedCornerShape(24.dp)
    val wheelFill = CosmicColors.background
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        CosmicColors.cardElevated.copy(alpha = 0.96f),
                        CosmicColors.card.copy(alpha = 0.94f)
                    )
                )
            )
            .border(
                1.dp,
                Brush.horizontalGradient(
                    listOf(
                        HeroViolet.copy(alpha = 0.55f),
                        HeroBlue.copy(alpha = 0.35f),
                        HeroCyan.copy(alpha = 0.45f)
                    )
                ),
                shape
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                drawCarHero(style, wheelFill)
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = vehicleInfo.displayName.trim(),
                        color = CosmicColors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = style.label,
                        color = CosmicColors.textSecondary,
                        fontSize = 12.sp
                    )
                }
                if (vehicleInfo.vin.isNotBlank()) {
                    Text(
                        text = "VIN •••${vehicleInfo.vin.takeLast(6)}",
                        color = CosmicColors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

// ── Silhouette drawing ──────────────────────────────────────────────────────
// Normalized coordinates: x 0..1 left(rear)..right(front), y 0..1 top..bottom.

private fun DrawScope.drawCarHero(style: CarBodyStyle, wheelFill: Color) {
    val w = size.width
    val h = size.height
    fun pt(x: Float, y: Float) = Offset(w * x, h * y)

    val gradient = Brush.horizontalGradient(listOf(HeroViolet, HeroBlue, HeroCyan))
    val fillBrush = Brush.verticalGradient(
        listOf(
            HeroViolet.copy(alpha = 0.40f),
            HeroBlue.copy(alpha = 0.24f),
            HeroCyan.copy(alpha = 0.10f)
        )
    )

    // Orbit rings behind the car.
    drawOval(
        brush = Brush.horizontalGradient(
            listOf(HeroViolet.copy(alpha = 0.35f), HeroCyan.copy(alpha = 0.35f))
        ),
        topLeft = pt(0.03f, 0.10f),
        size = Size(w * 0.94f, h * 0.72f),
        style = Stroke(width = 1.6.dp.toPx())
    )
    drawOval(
        brush = Brush.horizontalGradient(
            listOf(HeroCyan.copy(alpha = 0.16f), HeroViolet.copy(alpha = 0.16f))
        ),
        topLeft = pt(0.10f, 0.18f),
        size = Size(w * 0.80f, h * 0.56f),
        style = Stroke(width = 1.2.dp.toPx())
    )
    // Orbit dot.
    drawCircle(HeroCyan, radius = 3.dp.toPx(), center = pt(0.90f, 0.24f))
    drawCircle(HeroCyan.copy(alpha = 0.30f), radius = 6.dp.toPx(), center = pt(0.90f, 0.24f))

    // Ground glow.
    drawOval(
        color = HeroCyan.copy(alpha = 0.10f),
        topLeft = pt(0.08f, 0.83f),
        size = Size(w * 0.84f, h * 0.12f)
    )
    drawOval(
        color = HeroViolet.copy(alpha = 0.12f),
        topLeft = pt(0.16f, 0.855f),
        size = Size(w * 0.68f, h * 0.08f)
    )
    drawLine(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, HeroCyan.copy(alpha = 0.65f), Color.Transparent)
        ),
        start = pt(0.04f, 0.885f),
        end = pt(0.96f, 0.885f),
        strokeWidth = 1.6.dp.toPx(),
        cap = StrokeCap.Round
    )

    val spec = bodySpec(style, w, h)

    // Body: glow pass, fill, then crisp neon outline.
    drawPath(
        spec.body, gradient,
        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        alpha = 0.20f
    )
    drawPath(spec.body, fillBrush)
    drawPath(
        spec.body, gradient,
        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Glass.
    spec.windows.forEach { window ->
        drawPath(window, HeroCyan.copy(alpha = 0.16f))
        drawPath(
            window, HeroCyan.copy(alpha = 0.55f),
            style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
        )
    }

    // Detail lines (doors, bed, sliding-door track, roof rail...).
    spec.details.forEach { (from, to) ->
        drawLine(
            HeroCyan.copy(alpha = 0.40f), from, to,
            strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round
        )
    }

    // Lights: cyan headlight at the nose, pink taillight at the tail.
    drawOval(
        HeroCyan,
        topLeft = pt(spec.headlightX - 0.016f, spec.headlightY - 0.022f),
        size = Size(w * 0.034f, h * 0.045f)
    )
    drawOval(
        HeroPink,
        topLeft = pt(spec.taillightX - 0.012f, spec.taillightY - 0.022f),
        size = Size(w * 0.026f, h * 0.045f)
    )

    // Wheels on top of the body bottom.
    spec.wheels.forEach { (cx, cy) ->
        drawWheel(pt(cx, cy), spec.wheelRadius * h, wheelFill)
    }
}

private fun DrawScope.drawWheel(center: Offset, radius: Float, fill: Color) {
    drawCircle(fill, radius, center)
    drawCircle(
        brush = Brush.linearGradient(listOf(HeroViolet, HeroCyan)),
        radius = radius,
        center = center,
        style = Stroke(width = 2.4.dp.toPx())
    )
    drawCircle(
        HeroCyan.copy(alpha = 0.55f),
        radius = radius * 0.58f,
        center = center,
        style = Stroke(width = 1.4.dp.toPx())
    )
    for (i in 0 until 5) {
        val angle = Math.toRadians((i * 72 - 90).toDouble())
        drawLine(
            HeroCyan.copy(alpha = 0.70f),
            center,
            Offset(
                center.x + (radius * 0.55f * cos(angle)).toFloat(),
                center.y + (radius * 0.55f * sin(angle)).toFloat()
            ),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
    drawCircle(HeroCyan, radius = radius * 0.14f, center = center)
}

private class BodySpec(
    val body: Path,
    val windows: List<Path>,
    val details: List<Pair<Offset, Offset>>,
    val wheels: List<Pair<Float, Float>>,
    val wheelRadius: Float,
    val headlightX: Float,
    val headlightY: Float,
    val taillightX: Float,
    val taillightY: Float
)

private fun bodySpec(style: CarBodyStyle, w: Float, h: Float): BodySpec {
    fun p(x: Float, y: Float) = Offset(w * x, h * y)
    fun path(block: Path.() -> Unit): Path = Path().apply(block)
    fun Path.move(x: Float, y: Float) = moveTo(w * x, h * y)
    fun Path.line(x: Float, y: Float) = lineTo(w * x, h * y)
    fun Path.curve(
        x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float
    ) = cubicTo(w * x1, h * y1, w * x2, h * y2, w * x3, h * y3)

    return when (style) {
        CarBodyStyle.SEDAN -> BodySpec(
            body = path {
                move(0.055f, 0.70f)
                curve(0.05f, 0.58f, 0.06f, 0.52f, 0.10f, 0.50f)
                line(0.20f, 0.47f)
                curve(0.26f, 0.36f, 0.32f, 0.29f, 0.40f, 0.275f)
                line(0.56f, 0.265f)
                curve(0.65f, 0.27f, 0.72f, 0.36f, 0.78f, 0.45f)
                curve(0.86f, 0.47f, 0.92f, 0.50f, 0.945f, 0.56f)
                curve(0.96f, 0.62f, 0.955f, 0.68f, 0.94f, 0.72f)
                line(0.06f, 0.72f)
                close()
            },
            windows = listOf(
                path {
                    move(0.30f, 0.44f)
                    curve(0.35f, 0.35f, 0.40f, 0.325f, 0.46f, 0.32f)
                    line(0.47f, 0.44f); close()
                },
                path {
                    move(0.50f, 0.32f); line(0.56f, 0.32f)
                    curve(0.63f, 0.33f, 0.69f, 0.39f, 0.73f, 0.44f)
                    line(0.50f, 0.44f); close()
                }
            ),
            details = listOf(
                p(0.485f, 0.46f) to p(0.485f, 0.70f),
                p(0.42f, 0.50f) to p(0.46f, 0.50f),
                p(0.55f, 0.50f) to p(0.59f, 0.50f)
            ),
            wheels = listOf(0.22f to 0.72f, 0.78f to 0.72f),
            wheelRadius = 0.145f,
            headlightX = 0.92f, headlightY = 0.57f,
            taillightX = 0.072f, taillightY = 0.545f
        )

        CarBodyStyle.COUPE -> BodySpec(
            body = path {
                move(0.05f, 0.70f)
                curve(0.045f, 0.56f, 0.07f, 0.50f, 0.14f, 0.475f)
                curve(0.24f, 0.40f, 0.34f, 0.30f, 0.46f, 0.27f)
                curve(0.58f, 0.25f, 0.66f, 0.34f, 0.73f, 0.44f)
                curve(0.83f, 0.46f, 0.92f, 0.50f, 0.95f, 0.57f)
                curve(0.965f, 0.64f, 0.95f, 0.70f, 0.93f, 0.72f)
                line(0.06f, 0.72f)
                close()
            },
            windows = listOf(
                path {
                    move(0.30f, 0.43f)
                    curve(0.38f, 0.34f, 0.45f, 0.315f, 0.52f, 0.31f)
                    curve(0.60f, 0.32f, 0.66f, 0.38f, 0.70f, 0.43f)
                    close()
                }
            ),
            details = listOf(
                p(0.52f, 0.46f) to p(0.52f, 0.70f),
                p(0.56f, 0.50f) to p(0.60f, 0.50f)
            ),
            wheels = listOf(0.21f to 0.72f, 0.79f to 0.72f),
            wheelRadius = 0.15f,
            headlightX = 0.925f, headlightY = 0.575f,
            taillightX = 0.068f, taillightY = 0.53f
        )

        CarBodyStyle.HATCHBACK -> BodySpec(
            body = path {
                move(0.07f, 0.71f)
                curve(0.06f, 0.55f, 0.07f, 0.42f, 0.10f, 0.36f)
                curve(0.12f, 0.30f, 0.18f, 0.27f, 0.26f, 0.265f)
                line(0.54f, 0.26f)
                curve(0.64f, 0.27f, 0.71f, 0.36f, 0.77f, 0.45f)
                curve(0.86f, 0.47f, 0.92f, 0.51f, 0.945f, 0.57f)
                curve(0.96f, 0.64f, 0.95f, 0.70f, 0.935f, 0.72f)
                line(0.075f, 0.72f)
                close()
            },
            windows = listOf(
                path {
                    move(0.17f, 0.43f)
                    curve(0.18f, 0.36f, 0.21f, 0.325f, 0.27f, 0.32f)
                    line(0.44f, 0.32f); line(0.44f, 0.43f); close()
                },
                path {
                    move(0.475f, 0.32f); line(0.54f, 0.32f)
                    curve(0.61f, 0.33f, 0.67f, 0.39f, 0.71f, 0.43f)
                    line(0.475f, 0.43f); close()
                }
            ),
            details = listOf(
                p(0.46f, 0.46f) to p(0.46f, 0.70f),
                p(0.52f, 0.50f) to p(0.56f, 0.50f)
            ),
            wheels = listOf(0.22f to 0.72f, 0.78f to 0.72f),
            wheelRadius = 0.145f,
            headlightX = 0.92f, headlightY = 0.575f,
            taillightX = 0.082f, taillightY = 0.42f
        )

        CarBodyStyle.WAGON -> BodySpec(
            body = path {
                move(0.065f, 0.71f)
                curve(0.06f, 0.52f, 0.07f, 0.42f, 0.11f, 0.36f)
                curve(0.15f, 0.29f, 0.22f, 0.265f, 0.30f, 0.26f)
                line(0.56f, 0.26f)
                curve(0.65f, 0.27f, 0.72f, 0.36f, 0.78f, 0.45f)
                curve(0.86f, 0.47f, 0.92f, 0.50f, 0.945f, 0.56f)
                curve(0.96f, 0.62f, 0.955f, 0.68f, 0.94f, 0.72f)
                line(0.07f, 0.72f)
                close()
            },
            windows = listOf(
                path {
                    move(0.16f, 0.43f)
                    curve(0.18f, 0.36f, 0.22f, 0.325f, 0.29f, 0.32f)
                    line(0.36f, 0.32f); line(0.36f, 0.43f); close()
                },
                path {
                    move(0.39f, 0.32f); line(0.50f, 0.32f)
                    line(0.50f, 0.43f); line(0.39f, 0.43f); close()
                },
                path {
                    move(0.53f, 0.32f); line(0.56f, 0.32f)
                    curve(0.63f, 0.33f, 0.69f, 0.39f, 0.73f, 0.43f)
                    line(0.53f, 0.43f); close()
                }
            ),
            details = listOf(
                p(0.515f, 0.46f) to p(0.515f, 0.70f),
                p(0.56f, 0.50f) to p(0.60f, 0.50f)
            ),
            wheels = listOf(0.21f to 0.72f, 0.79f to 0.72f),
            wheelRadius = 0.145f,
            headlightX = 0.92f, headlightY = 0.57f,
            taillightX = 0.078f, taillightY = 0.45f
        )

        CarBodyStyle.SUV -> BodySpec(
            body = path {
                move(0.07f, 0.66f)
                curve(0.06f, 0.48f, 0.065f, 0.30f, 0.09f, 0.22f)
                curve(0.11f, 0.17f, 0.17f, 0.15f, 0.25f, 0.15f)
                line(0.60f, 0.15f)
                curve(0.70f, 0.16f, 0.78f, 0.28f, 0.83f, 0.40f)
                curve(0.90f, 0.43f, 0.945f, 0.48f, 0.955f, 0.55f)
                curve(0.96f, 0.62f, 0.95f, 0.66f, 0.935f, 0.68f)
                line(0.075f, 0.68f)
                close()
            },
            windows = listOf(
                path {
                    move(0.16f, 0.38f)
                    curve(0.165f, 0.28f, 0.18f, 0.22f, 0.24f, 0.21f)
                    line(0.40f, 0.21f); line(0.40f, 0.38f); close()
                },
                path {
                    move(0.43f, 0.21f); line(0.59f, 0.21f)
                    curve(0.66f, 0.22f, 0.72f, 0.30f, 0.76f, 0.38f)
                    line(0.43f, 0.38f); close()
                }
            ),
            details = listOf(
                p(0.20f, 0.125f) to p(0.58f, 0.125f),
                p(0.415f, 0.42f) to p(0.415f, 0.66f),
                p(0.48f, 0.46f) to p(0.52f, 0.46f)
            ),
            wheels = listOf(0.23f to 0.70f, 0.77f to 0.70f),
            wheelRadius = 0.165f,
            headlightX = 0.925f, headlightY = 0.53f,
            taillightX = 0.082f, taillightY = 0.34f
        )

        CarBodyStyle.TRUCK -> BodySpec(
            body = path {
                move(0.05f, 0.68f)
                line(0.05f, 0.44f)
                line(0.40f, 0.42f)
                curve(0.43f, 0.32f, 0.44f, 0.22f, 0.47f, 0.19f)
                line(0.62f, 0.18f)
                curve(0.70f, 0.19f, 0.76f, 0.30f, 0.80f, 0.41f)
                curve(0.88f, 0.43f, 0.93f, 0.47f, 0.95f, 0.54f)
                curve(0.96f, 0.61f, 0.95f, 0.66f, 0.935f, 0.68f)
                line(0.06f, 0.68f)
                close()
            },
            windows = listOf(
                path {
                    move(0.485f, 0.39f)
                    curve(0.49f, 0.30f, 0.50f, 0.25f, 0.53f, 0.24f)
                    line(0.615f, 0.24f)
                    curve(0.67f, 0.25f, 0.72f, 0.32f, 0.75f, 0.39f)
                    close()
                }
            ),
            details = listOf(
                p(0.08f, 0.48f) to p(0.39f, 0.47f),
                p(0.455f, 0.42f) to p(0.455f, 0.66f),
                p(0.50f, 0.46f) to p(0.54f, 0.46f)
            ),
            wheels = listOf(0.20f to 0.69f, 0.78f to 0.69f),
            wheelRadius = 0.16f,
            headlightX = 0.922f, headlightY = 0.53f,
            taillightX = 0.062f, taillightY = 0.52f
        )

        CarBodyStyle.VAN -> BodySpec(
            body = path {
                move(0.07f, 0.68f)
                curve(0.06f, 0.45f, 0.065f, 0.25f, 0.10f, 0.19f)
                curve(0.13f, 0.155f, 0.20f, 0.15f, 0.28f, 0.15f)
                line(0.60f, 0.15f)
                curve(0.72f, 0.17f, 0.84f, 0.34f, 0.915f, 0.50f)
                curve(0.95f, 0.56f, 0.955f, 0.63f, 0.94f, 0.68f)
                line(0.075f, 0.68f)
                close()
            },
            windows = listOf(
                path {
                    move(0.16f, 0.37f)
                    curve(0.165f, 0.27f, 0.19f, 0.22f, 0.26f, 0.21f)
                    line(0.42f, 0.21f); line(0.42f, 0.37f); close()
                },
                path {
                    move(0.45f, 0.21f); line(0.59f, 0.21f)
                    curve(0.68f, 0.23f, 0.77f, 0.32f, 0.83f, 0.42f)
                    line(0.45f, 0.42f); close()
                }
            ),
            details = listOf(
                p(0.14f, 0.48f) to p(0.52f, 0.48f),
                p(0.435f, 0.44f) to p(0.435f, 0.66f),
                p(0.50f, 0.50f) to p(0.54f, 0.50f)
            ),
            wheels = listOf(0.22f to 0.70f, 0.78f to 0.70f),
            wheelRadius = 0.15f,
            headlightX = 0.905f, headlightY = 0.55f,
            taillightX = 0.082f, taillightY = 0.36f
        )
    }
}
