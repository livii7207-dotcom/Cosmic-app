package com.ais.vehiclediagnostics.data.report

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import com.ais.vehiclediagnostics.domain.model.DtcGuide
import com.ais.vehiclediagnostics.domain.model.EmissionsStatus
import com.ais.vehiclediagnostics.domain.model.ScanResult
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Share helpers. Everything here builds plain text and hands it to the
 * Android share sheet (or opens Maps) — nothing is ever sent to a shop,
 * a server or anyone else by the app itself.
 */
object ShareHelper {

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        // Guarded: no share target / non-activity context must not
        // crash the tap that asked to share.
        runCatching {
            val chooser = Intent.createChooser(intent, title).apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            ContextCompat.startActivity(context, chooser, null)
        }
    }

    /**
     * Opens Maps with "auto repair near me". No shop list is faked
     * in-app: the app has no live shop data, so Maps does the search.
     */
    fun openAutoRepairMaps(context: Context) {
        val mapsUri = Uri.parse("geo:0,0?q=auto+repair+near+me")
        val mapsIntent = Intent(Intent.ACTION_VIEW, mapsUri)
        val resolved = mapsIntent.resolveActivity(context.packageManager) != null
        if (resolved) {
            runCatching { context.startActivity(mapsIntent) }
        } else {
            // No Maps app — fall back to the browser search.
            runCatching {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/search/?api=1&query=auto+repair+near+me")
                    )
                )
            }
        }
    }

    private fun dateOf(timeMillis: Long): String =
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(timeMillis))

    /**
     * Short summary + quote request for a mechanic, built only from the
     * latest scan. The user chooses who to send it to in the share sheet.
     */
    fun mechanicSummary(
        vehicle: VehicleInfo,
        scan: ScanResult?,
        batteryVolts: Double?,
        coolantTempC: Double?,
        incompleteReadiness: Int?
    ): String {
        val out = StringBuilder()
        out.appendLine("Car help request — ${dateOf(System.currentTimeMillis())}")
        if (vehicle.displayName != "Unknown Vehicle") out.appendLine("Car: ${vehicle.displayName}")
        if (vehicle.hasVin) out.appendLine("VIN: ${vehicle.vin}")
        out.appendLine()
        if (scan == null) {
            out.appendLine("No scan has run yet — connect the adapter and run a health scan first.")
        } else if (!scan.dtcsRead) {
            out.appendLine("The fault codes couldn't be read on the last scan — try the scan again.")
            if (scan.milOn == true) out.appendLine("Note: the check-engine light was on.")
            else if (scan.milOn == null) out.appendLine("Note: the check-engine light state couldn't be read.")
        } else if (scan.totalDTCs == 0) {
            out.appendLine("No fault codes found on the last scan.")
            if (scan.milOn == true) out.appendLine("Note: the check-engine light was on.")
        } else {
            out.appendLine("Fault codes from my last scan:")
            scan.allDTCs.forEach { dtc ->
                val guide = DtcGuide.explain(dtc)
                out.appendLine("- ${dtc.code}: ${guide.urgency}")
            }
            out.appendLine()
        }
        batteryVolts?.let { out.appendLine("Battery: ${"%.1f".format(it)} V") }
        coolantTempC?.let { out.appendLine("Coolant: ${"%.0f".format(it)}°C") }
        incompleteReadiness?.let {
            if (it > 0) out.appendLine("$it emissions check${if (it != 1) "s" else ""} not finished yet.")
        }
        out.appendLine()
        out.appendLine("Hi — could you take a look at my car and give me a rough quote for what's needed? Happy to bring it in.")
        return out.toString().trimEnd()
    }

    /**
     * Pre-purchase report: what the car's computer reported at scan time,
     * in plain words, with red flags up front. Text only.
     */
    fun prePurchaseReport(
        vin: String,
        vehicle: VehicleInfo,
        scan: ScanResult?,
        emissions: EmissionsStatus?,
        batteryVolts: Double?,
        coolantTempC: Double?
    ): String {
        val out = StringBuilder()
        out.appendLine("Used-car check — ${dateOf(System.currentTimeMillis())}")
        if (vin.isNotBlank()) out.appendLine("VIN: $vin")
        if (vehicle.displayName != "Unknown Vehicle") out.appendLine("Car: ${vehicle.displayName}")
        out.appendLine()

        if (scan == null) {
            out.appendLine("No scan was run. Plug in the adapter and run the check to see fault codes, battery and readiness.")
            return out.toString().trimEnd()
        }

        // ── Red flags first ──
        val flags = mutableListOf<String>()
        if (scan.milOn == true) flags.add("Check-engine light is on")
        else if (scan.milOn == null) flags.add("Check-engine light: couldn't be read")
        if (!scan.dtcsRead) flags.add("Fault codes couldn't be read — this check is incomplete")
        if (scan.hasCritical) flags.add("Serious fault code present")
        if (scan.totalDTCs > 0) flags.add("${scan.totalDTCs} fault code${if (scan.totalDTCs != 1) "s" else ""} stored")
        if (batteryVolts != null && batteryVolts < 11.8) flags.add("Battery low (${"%.1f".format(batteryVolts)} V)")
        if (coolantTempC != null && coolantTempC > 110.0) flags.add("Engine overheating (${"%.0f".format(coolantTempC)}°C)")
        val incomplete = if (emissions?.monitorsRead == true) emissions.incompleteMonitors.size else 0
        if (incomplete > 0) flags.add("$incomplete emissions check${if (incomplete != 1) "s" else ""} not finished")

        if (flags.isEmpty()) {
            out.appendLine("No red flags on this scan.")
        } else {
            out.appendLine("Red flags:")
            flags.forEach { out.appendLine("- $it") }
        }
        out.appendLine()

        out.appendLine("Fault codes:")
        if (!scan.dtcsRead) {
            out.appendLine("Couldn't be read.")
        } else if (scan.totalDTCs == 0) {
            out.appendLine("None found.")
        } else {
            scan.allDTCs.forEach { dtc ->
                val guide = DtcGuide.explain(dtc)
                out.appendLine("- ${dtc.code}: ${guide.plainEnglish}")
            }
        }
        out.appendLine()

        out.appendLine("Battery: " + (batteryVolts?.let { "${"%.1f".format(it)} V" } ?: "not read"))
        out.appendLine("Coolant: " + (coolantTempC?.let { "${"%.0f".format(it)}°C" } ?: "not read"))
        out.appendLine(
            "Emissions checks: " + if (emissions == null || !emissions.monitorsRead) "not read"
            else "${emissions.completedMonitors} of ${emissions.totalMonitors} finished"
        )
        out.appendLine()
        out.appendLine("This report only shows what the car's computer reported at scan time. It is not a full mechanical inspection — have a mechanic look at the car before you buy it.")
        return out.toString().trimEnd()
    }
}
