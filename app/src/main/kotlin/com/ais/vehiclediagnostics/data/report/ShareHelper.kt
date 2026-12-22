package com.ais.vehiclediagnostics.data.report

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.ais.vehiclediagnostics.data.local.SavedReport
import java.io.File
import java.io.FileOutputStream
import com.ais.vehiclediagnostics.domain.model.DtcGuide
import com.ais.vehiclediagnostics.domain.model.EmissionsStatus
import com.ais.vehiclediagnostics.domain.model.ScanResult
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Share helpers. Everything here builds plain text (or a PDF of a
 * saved report) and hands it to the Android share sheet (or opens
 * Maps) — nothing is ever sent to a shop, a server or anyone else
 * by the app itself. The user picks the destination.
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

    /**
     * Share one saved scan report as a real PDF (PdfDocument),
     * written to app cache and handed out through FileProvider so
     * no storage permission is needed. Works fully offline: the
     * report is already saved on this phone. Returns false when
     * there is nothing to share or the PDF/share sheet couldn't
     * open, so the caller can say so plainly instead of crashing.
     */
    fun shareReportPdf(context: Context, report: SavedReport?): Boolean {
        if (report == null) return false
        return runCatching {
            val file = writeReportPdf(context, report)
            val uri = FileProvider.getUriForFile(
                context, context.packageName + ".fileprovider", file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Cosmic scan report — " +
                        report.vehicleLabel.ifBlank { "Saved vehicle" }
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share report PDF").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            ContextCompat.startActivity(context, chooser, null)
            true
        }.getOrDefault(false)
    }

    /** Plain lines for the PDF — only what the saved report holds. */
    private fun reportPdfLines(report: SavedReport): List<String> {
        val lines = mutableListOf<String>()
        lines += "Cosmic scan report"
        lines += "Saved: " + SimpleDateFormat(
            "MMM d, yyyy h:mm a", Locale.US
        ).format(Date(report.createdAt))
        if (report.vehicleLabel.isNotBlank()) {
            lines += "Vehicle: ${report.vehicleLabel}"
        }
        if (report.vin.isNotBlank()) lines += "VIN: ${report.vin}"
        lines += ""
        if (!report.codesRead) {
            lines += "Fault codes: not read in this saved report."
        } else if (report.codes.isEmpty()) {
            lines += "Fault codes: none found on this scan."
        } else {
            lines += "Fault codes (${report.codes.size}):"
            report.codes.forEach { code ->
                val guide = runCatching {
                    DtcGuide.explain(
                        com.ais.vehiclediagnostics.domain.model.DTC(code = code)
                    )
                }.getOrNull()
                lines += if (guide != null) "- $code: ${guide.plainEnglish}"
                    else "- $code"
            }
        }
        lines += ""
        lines += "Battery: " + (report.batteryVolts
            ?.takeIf { it.isFinite() && it > 0.0 }
            ?.let { "%.1f V".format(it) } ?: "not saved in this report")
        if (report.summary.isNotBlank()) {
            lines += ""
            lines += "Summary: ${report.summary}"
        }
        lines += ""
        lines += "This PDF only shows what was saved from the scan on " +
            "this phone. It is not a full mechanical inspection."
        lines += "Cosmic by Liv, built with Mimi."
        return lines
    }

    private fun writeReportPdf(context: Context, report: SavedReport): File {
        val dir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
        val safeId = report.id.filter { it.isLetterOrDigit() || it == '-' }
            .ifBlank { report.createdAt.toString() }
        val file = File(dir, "cosmic-scan-report-$safeId.pdf")

        val pageWidth = 595   // A4 at 72dpi
        val pageHeight = 842
        val margin = 48f
        val textWidth = (pageWidth - margin * 2).toInt()
        val titlePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 22f
            isFakeBoldText = true
        }
        val bodyPaint = android.text.TextPaint().apply {
            color = android.graphics.Color.BLACK
            textSize = 13f
        }
        val lines = reportPdfLines(report)
        val document = android.graphics.pdf.PdfDocument()
        try {
            var pageNumber = 1
            var page = document.startPage(
                android.graphics.pdf.PdfDocument.PageInfo
                    .Builder(pageWidth, pageHeight, pageNumber).create()
            )
            var y = margin + 22f
            lines.forEachIndexed { index, line ->
                val isTitle = index == 0
                val layout = android.text.StaticLayout.Builder
                    .obtain(line, 0, line.length, bodyPaint, textWidth)
                    .setLineSpacing(0f, 1.25f)
                    .build()
                val needed = if (isTitle) 34f
                    else layout.height.toFloat() + 4f
                if (y + needed > pageHeight - margin) {
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(
                        android.graphics.pdf.PdfDocument.PageInfo
                            .Builder(pageWidth, pageHeight, pageNumber).create()
                    )
                    y = margin
                }
                if (isTitle) {
                    page.canvas.drawText(line, margin, y, titlePaint)
                    y += needed
                } else if (line.isBlank()) {
                    y += 10f
                } else {
                    page.canvas.save()
                    page.canvas.translate(margin, y)
                    layout.draw(page.canvas)
                    page.canvas.restore()
                    y += needed
                }
            }
            document.finishPage(page)
            FileOutputStream(file).use { document.writeTo(it) }
        } finally {
            document.close()
        }
        return file
    }
}
