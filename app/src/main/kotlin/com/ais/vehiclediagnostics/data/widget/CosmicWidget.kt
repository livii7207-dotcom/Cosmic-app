package com.ais.vehiclediagnostics.data.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ais.vehiclediagnostics.MainActivity
import com.ais.vehiclediagnostics.data.local.LocalStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home-screen glance: the last REAL saved reading (active garage
 * profile's battery volts + DTC count from its last scan, or the
 * newest saved report). It is labelled saved with its date — a
 * widget can never claim live vehicle data it is not reading.
 * Updated after every scan (LocalStore.updateProfileHealth /
 * addReport call [CosmicWidgetUpdater]).
 */
class CosmicWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = LocalStore(context.applicationContext)
        val profile = runCatching { store.getActiveProfile() }.getOrNull()
        val report = runCatching { store.getReports().firstOrNull() }.getOrNull()
        val vehicle = profile?.let {
            listOf(it.year, it.carDescription).filter { s -> s.isNotBlank() }
                .joinToString(" ").ifBlank { it.nickname }
        }?.ifBlank { null } ?: report?.vehicleLabel?.ifBlank { null } ?: "Cosmic"
        val volts = profile?.lastBatteryVolts?.takeIf { it > 0 }
        val dtcs = when {
            profile != null && profile.lastDtcCount >= 0 -> profile.lastDtcCount
            report != null && report.codesRead -> report.codes.distinct().size
            else -> null
        }
        val savedAt = when {
            profile != null && profile.lastCheckedAt > 0 -> profile.lastCheckedAt
            report != null -> report.createdAt
            else -> 0L
        }
        val theme = context.getSharedPreferences("cosmic_widget", Context.MODE_PRIVATE)
            .getString("theme", "black") ?: "black"
        provideContent {
            GlanceTheme {
                CosmicWidgetContent(vehicle, volts, dtcs, savedAt, theme)
            }
        }
    }
}

@Composable
private fun CosmicWidgetContent(vehicle: String, volts: Double?, dtcs: Int?, savedAt: Long, theme: String = "black") {
    // Widget themes (Settings > Appearance): black / violet / amber.
    val bg = when (theme) {
        "violet" -> Color(0xFF17102B)
        "amber" -> Color(0xFF241806)
        else -> Color(0xFF080A0E)
    }
    val accent = when (theme) {
        "violet" -> Color(0xFFA78BFA)
        "amber" -> Color(0xFFF59E0B)
        else -> Color(0xFF22D3EE)
    }
    val openScan = actionStartActivity<MainActivity>(
        actionParametersOf(ActionParameters.Key<String>(MainActivity.EXTRA_PAYOFF) to "scan")
    )
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bg)
            .cornerRadius(16.dp)
            .clickable(openScan)
            .padding(14.dp)
    ) {
        Text(
            "COSMIC",
            style = TextStyle(
                color = ColorProvider(accent),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(GlanceModifier.height(2.dp))
        Text(
            vehicle,
            style = TextStyle(color = ColorProvider(Color.White), fontSize = 16.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(8.dp))
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    volts?.let { "%.1fV".format(it) } ?: "—V",
                    style = TextStyle(
                        color = ColorProvider(
                            if (volts != null && volts < 12.2) Color(0xFFF59E0B) else Color(0xFF10B981)
                        ),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text("Battery", style = TextStyle(color = ColorProvider(Color(0xFF94A3B8)), fontSize = 11.sp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    dtcs?.toString() ?: "—",
                    style = TextStyle(
                        color = ColorProvider(
                            if ((dtcs ?: 0) > 0) Color(0xFFF59E0B) else Color(0xFF10B981)
                        ),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text("DTCs", style = TextStyle(color = ColorProvider(Color(0xFF94A3B8)), fontSize = 11.sp))
            }
        }
        Spacer(GlanceModifier.height(6.dp))
        Text(
            if (savedAt > 0)
                "Saved ${SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(savedAt))} · tap to scan"
            else "No scan saved yet · tap to scan",
            style = TextStyle(color = ColorProvider(Color(0xFF64748B)), fontSize = 11.sp),
            maxLines = 1
        )
    }
}

class CosmicWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CosmicWidget()
}

object CosmicWidgetUpdater {
    /** Refresh every placed widget after a real scan saves new data. */
    suspend fun updateAll(context: Context) {
        runCatching {
            val manager = GlanceAppWidgetManager(context.applicationContext)
            val ids = manager.getGlanceIds(CosmicWidget::class.java)
            ids.forEach { CosmicWidget().update(context.applicationContext, it) }
        }
    }
}
