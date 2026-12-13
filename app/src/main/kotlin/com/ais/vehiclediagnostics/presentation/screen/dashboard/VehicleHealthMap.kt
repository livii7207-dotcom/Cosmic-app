package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.theme.*

// ── Vehicle health map ────────────────────────────────────────────────────────
//
// A simple side-profile silhouette of the vehicle, with one marker per
// problem area. Marker colour comes only from real data already in the
// app — the health-card statuses and the DTC count — and every colour is
// paired with a plain-language label, never colour alone. No 3D model,
// no photo-realism, no neon, no invented readings: Tires stays grey
// ("Not reported") because standard OBD-II does not report pressure.

enum class VehicleBodyType(val label: String) {
    SEDAN("Sedan"),
    COUPE("Coupe"),
    TRUCK("Truck"),
    VAN("Van"),
    SUV("SUV")
}

/**
 * Picks the silhouette from the vehicle's make/model already on file.
 * Only well-known nameplates are matched; anything else defaults to a
 * sedan. This is a display choice only — it never affects diagnostics.
 */
fun bodyTypeFor(vehicle: VehicleInfo): VehicleBodyType {
    val text = "${vehicle.make} ${vehicle.model}".lowercase()
    return when {
        listOf(
            "sierra", "silverado", "f-150", "f-250", "f-350", "ram 1500", "ram 2500",
            "tacoma", "tundra", "titan", "frontier", "colorado", "canyon",
            "ridgeline", "ranger", "maverick", "gladiator"
        ).any { text.contains(it) } -> VehicleBodyType.TRUCK
        listOf(
            "transit", "sprinter", "express", "savana", "caravan", "odyssey",
            "sienna", "pacifica", "nv200", "promaster", "metris"
        ).any { text.contains(it) } -> VehicleBodyType.VAN
        listOf(
            "mustang", "challenger", "camaro", "corvette", "911",
            "supra", "miata", "mx-5", "brz"
        ).any { text.contains(it) } -> VehicleBodyType.COUPE
        listOf(
            "tahoe", "suburban", "escalade", "explorer", "expedition", "4runner",
            "wrangler", "grand cherokee", "rav4", "cr-v", "pilot", "highlander",
            "pathfinder", "terrain", "acadia", "traverse", "durango", "cherokee", "bronco"
        ).any { text.contains(it) } -> VehicleBodyType.SUV
        else -> VehicleBodyType.SEDAN
    }
}

data class AreaHealth(val area: String, val status: String, val color: Color)

@Composable
fun VehicleHealthMap(
    vehicle: VehicleInfo,
    areas: List<AreaHealth>,
    modifier: Modifier = Modifier
) {
    val bodyType = bodyTypeFor(vehicle)
    val byArea = areas.associateBy { it.area }
    // Palette colours hoisted out of the Canvas draw scope: CosmicColors is
    // a @Composable accessor and cannot be read inside DrawScope.
    val mapDim = CosmicColors.textDim
    val mapSurfaceVariant = CosmicColors.surfaceVariant
    val mapDivider = CosmicColors.divider
    val mapBackground = CosmicColors.background
    val mapCard = CosmicColors.card

    AISCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Health map",
                style = MaterialTheme.typography.titleMedium,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                bodyType.label,
                style = MaterialTheme.typography.labelSmall,
                color = CosmicColors.textDim,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            val scale = size.width / 300f
            val yOffset = (size.height - 110f * scale) / 2f
            withTransform({
                translate(left = 0f, top = yOffset)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                // Quiet tint at each problem area, in that area's status
                // colour — kept faint so the map stays calm.
                val tints = listOf(
                    Offset(252f, 52f) to (byArea["Engine"]?.color ?: mapDim),
                    Offset(224f, 30f) to (byArea["Battery"]?.color ?: mapDim),
                    Offset(50f, 30f) to (byArea["Fuel"]?.color ?: mapDim),
                    Offset(150f, 100f) to (byArea["Tires"]?.color ?: mapDim)
                )
                tints.forEach { (center, color) ->
                    drawCircle(color.copy(alpha = 0.10f), radius = 26f, center = center)
                }

                // Body silhouette — flat, muted, one low-contrast outline.
                val body = bodyPath(bodyType)
                drawPath(body, color = mapSurfaceVariant)
                drawPath(body, color = mapDivider, style = Stroke(width = 1.5f))

                // Wheels.
                listOf(72f, 228f).forEach { cx ->
                    drawCircle(mapBackground, radius = 13f, center = Offset(cx, 88f))
                    drawCircle(mapDivider, radius = 13f, center = Offset(cx, 88f), style = Stroke(width = 1.5f))
                    drawCircle(mapDim, radius = 4f, center = Offset(cx, 88f))
                }

                // Status markers: solid dot + card-coloured ring, one per area.
                val markers = listOf(
                    Offset(252f, 52f) to (byArea["Engine"]?.color ?: mapDim),
                    Offset(224f, 30f) to (byArea["Battery"]?.color ?: mapDim),
                    Offset(50f, 30f) to (byArea["Fuel"]?.color ?: mapDim),
                    Offset(150f, 100f) to (byArea["Tires"]?.color ?: mapDim)
                )
                markers.forEach { (center, color) ->
                    drawCircle(color, radius = 7f, center = center)
                    drawCircle(mapCard, radius = 7f, center = center, style = Stroke(width = 2f))
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Legend — every colour paired with its word, so the map never
        // relies on colour alone.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            areas.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { area ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(area.color)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${area.area} · ${area.status}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CosmicColors.textSecondary
                            )
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Side-profile silhouette in a 300 × 110 box, ground line at y = 88. */
private fun bodyPath(bodyType: VehicleBodyType): Path = Path().apply {
    when (bodyType) {
        VehicleBodyType.SEDAN -> {
            moveTo(18f, 88f)
            lineTo(20f, 72f)
            cubicTo(22f, 64f, 24f, 64f, 34f, 62f)
            lineTo(72f, 58f)
            cubicTo(92f, 42f, 100f, 38f, 122f, 38f)
            lineTo(182f, 38f)
            cubicTo(212f, 42f, 220f, 50f, 230f, 58f)
            lineTo(266f, 62f)
            cubicTo(282f, 64f, 284f, 66f, 284f, 74f)
            lineTo(284f, 84f)
            cubicTo(284f, 88f, 282f, 88f, 278f, 88f)
            close()
        }
        VehicleBodyType.COUPE -> {
            moveTo(18f, 88f)
            lineTo(20f, 72f)
            cubicTo(22f, 64f, 24f, 64f, 34f, 62f)
            lineTo(78f, 56f)
            cubicTo(100f, 40f, 110f, 38f, 130f, 38f)
            lineTo(185f, 38f)
            cubicTo(215f, 40f, 225f, 48f, 235f, 58f)
            lineTo(266f, 62f)
            cubicTo(282f, 64f, 284f, 66f, 284f, 74f)
            lineTo(284f, 84f)
            cubicTo(284f, 88f, 282f, 88f, 278f, 88f)
            close()
        }
        VehicleBodyType.TRUCK -> {
            moveTo(18f, 88f)
            lineTo(20f, 68f)
            lineTo(58f, 64f)
            lineTo(68f, 42f)
            lineTo(118f, 38f)
            lineTo(130f, 62f)
            lineTo(282f, 62f)
            lineTo(284f, 66f)
            lineTo(284f, 88f)
            close()
        }
        VehicleBodyType.VAN -> {
            moveTo(18f, 88f)
            lineTo(20f, 52f)
            cubicTo(22f, 40f, 24f, 38f, 36f, 38f)
            lineTo(258f, 38f)
            cubicTo(280f, 40f, 282f, 44f, 282f, 54f)
            lineTo(284f, 88f)
            close()
        }
        VehicleBodyType.SUV -> {
            moveTo(18f, 88f)
            lineTo(20f, 64f)
            lineTo(52f, 60f)
            cubicTo(66f, 38f, 80f, 36f, 102f, 36f)
            lineTo(208f, 36f)
            cubicTo(240f, 38f, 248f, 46f, 258f, 56f)
            lineTo(278f, 60f)
            cubicTo(284f, 64f, 284f, 66f, 284f, 74f)
            lineTo(284f, 84f)
            cubicTo(284f, 88f, 282f, 88f, 278f, 88f)
            close()
        }
    }
}
