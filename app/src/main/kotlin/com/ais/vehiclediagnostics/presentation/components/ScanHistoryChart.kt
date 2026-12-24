package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.data.local.SavedReport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ChartMuted = Color(0xFF94A3B8)
private val ChartSilver = Color(0xFFCBD5E1)
private val DtcColor = Color(0xFFF59E0B)
private val VoltsColor = Color(0xFF7DD3FC)

private data class HistoryPoint(val at: Long, val value: Double)

/**
 * Scan-history graphs from saved reports only — real data, drawn
 * with Canvas inside the card that hosts it (no new screen).
 *
 * Series follow the most recent scan's vehicle when that report
 * has a VIN, so two cars' histories never mix into one line.
 * DTC points come only from reports where codes were actually
 * read; battery points only from reports that saved real volts
 * (older reports have none and are never backfilled). Fewer than
 * two points is stated plainly instead of drawing a fake trend.
 */
@Composable
fun ScanHistoryChart(reports: List<SavedReport>, modifier: Modifier = Modifier) {
    val scanReports = remember(reports) {
        reports.filter { it.codesRead && it.createdAt > 0L }
            .sortedBy { it.createdAt }
    }
    val latestVin = scanReports.lastOrNull()?.vin?.trim()?.uppercase().orEmpty()
    val series = remember(scanReports, latestVin) {
        if (latestVin.isBlank()) scanReports
        else scanReports.filter { it.vin.trim().uppercase() == latestVin }
    }
    val dtcPoints = remember(series) {
        series.map { HistoryPoint(it.createdAt, it.codes.size.toDouble()) }
    }
    val voltPoints = remember(series) {
        series.mapNotNull { report ->
            report.batteryVolts?.takeIf { it.isFinite() && it > 0.0 }
                ?.let { HistoryPoint(report.createdAt, it) }
        }
    }

    Column(modifier = modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        if (series.isEmpty()) {
            Text(
                "No saved scans yet. Run a Vehicle Scan with the adapter " +
                    "connected and the saved report will start this history.",
                color = ChartMuted, fontSize = 14.sp
            )
            return@Column
        }
        val label = series.last().vehicleLabel.ifBlank { "Saved vehicle" }
        Text(
            "Scan history · $label" +
                if (latestVin.isNotBlank()) " · VIN …${latestVin.takeLast(6)}" else "",
            color = ChartSilver, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))
        HistorySeries(
            title = "Fault codes (DTC count)",
            points = dtcPoints,
            color = DtcColor,
            formatValue = { it.toInt().toString() },
            emptyText = "No saved scan with codes read yet."
        )
        Spacer(Modifier.height(14.dp))
        HistorySeries(
            title = "Battery volts",
            points = voltPoints,
            color = VoltsColor,
            formatValue = { "%.1f V".format(it) },
            emptyText = "Battery volts weren't saved in these reports yet. " +
                "New scans save the real volts and will add points here."
        )
    }
}

@Composable
private fun HistorySeries(
    title: String,
    points: List<HistoryPoint>,
    color: Color,
    formatValue: (Double) -> String,
    emptyText: String
) {
    Text(title, color = ChartSilver, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    if (points.isEmpty()) {
        Text(emptyText, color = ChartMuted, fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp))
        return
    }
    val minValue = points.minOf { it.value }
    val maxValue = points.maxOf { it.value }
    Row(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Text(
            "Latest ${formatValue(points.last().value)} · " +
                "${points.size} saved scan${if (points.size != 1) "s" else ""}",
            color = ChartMuted, fontSize = 12.sp
        )
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .padding(top = 6.dp)
            .drawWithCache {
                // Precompute the chart's geometry once per data/size change,
                // rather than allocating a Path and point offsets in each draw.
                val padX = 10f
                val padTop = 10f
                val padBottom = 10f
                val plotW = (size.width - padX * 2).coerceAtLeast(1f)
                val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                val firstAt = points.first().at
                val spanMs = (points.last().at - firstAt).coerceAtLeast(1L).toDouble()
                val range = (maxValue - minValue).takeIf { it > 0.0 } ?: 1.0
                val low = minValue - range * 0.15
                val high = maxValue + range * 0.15
                val offsets = points.map { point ->
                    val x = if (points.size == 1) padX + plotW / 2f
                        else padX + ((point.at - firstAt).toDouble() / spanMs * plotW).toFloat()
                    val y = padTop + ((high - point.value) / (high - low) * plotH).toFloat()
                    Offset(x, y)
                }
                val linePath = Path().apply {
                    offsets.forEachIndexed { index, offset ->
                        if (index == 0) moveTo(offset.x, offset.y)
                        else lineTo(offset.x, offset.y)
                    }
                }
                onDrawBehind {
                    // Baseline + top gridline, quiet behind the real line.
                    drawLine(
                        color = Color.White.copy(alpha = 0.18f),
                        start = Offset(padX, padTop + plotH),
                        end = Offset(padX + plotW, padTop + plotH),
                        strokeWidth = 1.5f
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(padX, padTop),
                        end = Offset(padX + plotW, padTop),
                        strokeWidth = 1f
                    )
                    if (points.size > 1) {
                        drawPath(path = linePath, color = color, style = Stroke(width = 3f))
                    }
                    offsets.forEach { offset ->
                        drawCircle(color = color, radius = 5f, center = offset)
                        drawCircle(color = Color.White, radius = 2f, center = offset)
                    }
                }
            }
    ) {}

    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            historyDate(points.first().at),
            color = ChartMuted, fontSize = 11.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            if (points.size == 1) "One saved scan — scan again to see a trend"
            else historyDate(points.last().at),
            color = ChartMuted, fontSize = 11.sp
        )
    }
    Text(
        "Low ${formatValue(minValue)} · High ${formatValue(maxValue)}",
        color = ChartMuted, fontSize = 11.sp,
        modifier = Modifier.padding(top = 2.dp)
    )
}

private fun historyDate(at: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(at))
