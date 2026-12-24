package com.ais.vehiclediagnostics.presentation.screen.prepurchase

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.report.ShareHelper
import com.ais.vehiclediagnostics.domain.model.DTCSeverity
import com.ais.vehiclediagnostics.domain.model.DtcGuide
import com.ais.vehiclediagnostics.presentation.components.CosmicRing
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.components.ModuleStatusRow
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import com.ais.vehiclediagnostics.presentation.components.pressClickable

/**
 * Pre-Purchase: check a car before you pay. Ring + check rows, minimal
 * words, honest wording — every row says only what was actually read
 * from the car's computer or decoded from the VIN. Cosmic does not
 * verify title, odometer, value, or stolen status; the NICB row hands
 * off to the free NICB VINCheck lookup for stolen/salvage.
 *
 * Flow: VIN (type or camera scan) → "Check this car" with the adapter
 * plugged into the car being bought → rows + shareable report.
 */
@Composable
fun PrePurchaseScreen(
    navController: NavController,
    viewModel: PrePurchaseViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    state.reportToShare?.let { report ->
        LaunchedEffect(report) {
            ShareHelper.shareText(context, "Share report", report)
            viewModel.reportShared()
        }
    }

    val scan = state.scanResult
    val checks: List<Check> = if (scan == null) emptyList() else buildList {
        // Check-engine light — null means the car didn't answer, never "off".
        when (scan.milOn) {
            true -> add(Check(RowState.BAD, "Check-engine light is on", "The car is reporting a fault"))
            false -> add(Check(RowState.OK, "Check-engine light off", "As reported by the car"))
            null -> add(Check(RowState.WARN, "Check-engine light", "Couldn't be read"))
        }
        // Fault codes — an unread mode is "not read", not "no codes".
        when {
            !scan.dtcsRead -> add(
                Check(RowState.WARN, "Fault codes", "Couldn't be read — run the check again")
            )
            scan.totalDTCs == 0 -> add(
                Check(RowState.OK, "No fault codes found", "Stored & pending codes checked")
            )
            scan.hasCritical -> add(
                Check(
                    RowState.BAD,
                    "${scan.totalDTCs} fault code${if (scan.totalDTCs != 1) "s" else ""} — one serious",
                    "See codes below"
                )
            )
            else -> add(
                Check(
                    RowState.WARN,
                    "${scan.totalDTCs} fault code${if (scan.totalDTCs != 1) "s" else ""} stored",
                    "See codes below"
                )
            )
        }
        // Battery voltage as read (control module voltage).
        val volts = state.batteryVolts
        when {
            volts == null -> add(Check(RowState.WARN, "Battery", "Voltage not read"))
            volts < 11.8 -> add(
                Check(RowState.WARN, "Battery low", "${"%.1f".format(volts)} V")
            )
            else -> add(Check(RowState.OK, "Battery", "${"%.1f".format(volts)} V"))
        }
        // Coolant temperature as read.
        val temp = state.coolantTempC
        when {
            temp == null -> add(Check(RowState.WARN, "Engine temperature", "Not read"))
            temp > 110.0 -> add(
                Check(RowState.BAD, "Engine overheating", "${"%.0f".format(temp)}°C")
            )
            else -> add(
                Check(RowState.OK, "Engine temperature", "${"%.0f".format(temp)}°C")
            )
        }
        // Emissions readiness monitors.
        val emissions = state.emissions?.takeIf { it.monitorsRead }
        when {
            emissions == null -> add(
                Check(RowState.WARN, "Emissions checks", "Couldn't be read")
            )
            emissions.incompleteMonitors.isNotEmpty() -> add(
                Check(
                    RowState.WARN,
                    "${emissions.incompleteMonitors.size} emissions check" +
                        "${if (emissions.incompleteMonitors.size != 1) "s" else ""} not finished",
                    "${emissions.completedMonitors} of ${emissions.totalMonitors} finished — " +
                        "can mean codes were recently cleared"
                )
            )
            else -> add(
                Check(
                    RowState.OK, "Emissions checks finished",
                    "${emissions.completedMonitors} of ${emissions.totalMonitors} finished"
                )
            )
        }
    }
    val clearCount = checks.count { it.state == RowState.OK }
    val flagCount = checks.count { it.state == RowState.WARN || it.state == RowState.BAD }
    val hasBad = checks.any { it.state == RowState.BAD }

    ModuleScaffold(
        title = "Pre-Purchase",
        subtitle = "Check it before you pay",
        onBack = { navController.popBackStack() },
        onAskOrion = { navController.navigate("assistant") },
        orionHint = "Ask ORION about this car…"
    ) {
        // ── Ring hero: red-flag count from the actual scan ──────────
        Spacer(Modifier.height(8.dp))
        CosmicRing(
            fraction = when {
                scan == null -> 0f
                clearCount + flagCount == 0 -> 0f
                else -> clearCount.toFloat() / (clearCount + flagCount)
            },
            centerTop = when {
                scan == null -> "—"
                flagCount == 0 -> "0"
                else -> "$flagCount"
            },
            centerBottom = when {
                scan == null -> "not checked yet"
                flagCount == 0 -> "red flags on this scan"
                flagCount == 1 -> "red flag — see below"
                else -> "red flags — see below"
            },
            colors = when {
                scan == null -> listOf(CosmicTokens.AccentViolet, CosmicTokens.AccentCyan)
                hasBad -> listOf(CosmicTokens.Red, CosmicTokens.Amber)
                flagCount > 0 -> listOf(CosmicTokens.Amber, CosmicTokens.Green)
                else -> listOf(CosmicTokens.Green, CosmicTokens.AccentCyan)
            },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(210.dp)
        )
        Spacer(Modifier.height(16.dp))

        // ── Which car: VIN entry + camera scan ──────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CosmicTokens.Corner))
                .background(CosmicTokens.SmokedGlass)
                .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(CosmicTokens.Corner))
                .padding(CosmicTokens.CardPadding)
        ) {
            Text(
                "Which car?",
                color = CosmicTokens.TextPrimary,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = state.vin,
                onValueChange = { viewModel.updateVin(it) },
                label = { Text("VIN (17 characters)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = CosmicTokens.TextPrimary,
                    unfocusedTextColor = CosmicTokens.TextPrimary,
                    cursorColor = CosmicTokens.AccentCyan,
                    focusedBorderColor = CosmicTokens.AccentCyan,
                    unfocusedBorderColor = CosmicTokens.CardBorder,
                    focusedLabelColor = CosmicTokens.TextSecondary,
                    unfocusedLabelColor = CosmicTokens.TextTertiary,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            GhostButton("Scan VIN with camera", icon = Icons.Default.CameraAlt) {
                navController.navigate("vinscan")
            }
        }

        // Decoded identity — only rows the VIN database answered.
        if (state.vehicleInfo.make.isNotBlank()) {
            val info = state.vehicleInfo
            Spacer(Modifier.height(12.dp))
            val name = info.displayName.takeIf { it != "Unknown Vehicle" }
                ?: listOf(info.make, info.model, info.trim)
                    .filter { it.isNotBlank() }.joinToString(" ")
            val extras = listOf(
                info.bodyClass,
                listOf(
                    info.engineDisplacement,
                    if (info.engineCylinders.isNotBlank()) "${info.engineCylinders} cyl" else "",
                    info.fuelType
                ).filter { it.isNotBlank() }.joinToString(" "),
                info.driveType,
                info.transmission,
                if (info.doors.isNotBlank()) "${info.doors} doors" else "",
                info.brakeSystem,
                if (info.gvwr.isNotBlank()) "GVWR ${info.gvwr}" else "",
                listOf(info.plantCity, info.plantCountry)
                    .filter { it.isNotBlank() }.joinToString(", ")
                    .takeIf { it.isNotBlank() }?.let { "Built in $it" } ?: ""
            ).filter { it.isNotBlank() }.joinToString(" · ")
            CheckRow(
                Check(
                    RowState.OK, name,
                    extras.ifBlank { "Decoded from VIN · NHTSA" }
                )
            )
        }

        // Stolen/salvage is NOT checked in Cosmic — NICB handoff.
        Spacer(Modifier.height(12.dp))
        ModuleStatusRow(
            title = "Stolen / salvage check",
            detail = "Free at NICB VINCheck — VIN copied for you",
            color = CosmicTokens.AccentCyan,
            onClick = {
                openNicbVinCheck(
                    context,
                    state.vin.ifBlank { state.vehicleInfo.vin }
                )
            }
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Title, odometer & value aren't checked here. " +
                "In person: VIN plate, door sticker & title must match.",
            color = CosmicTokens.TextTertiary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        )

        state.error?.let { error ->
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CosmicTokens.SmokedGlass)
                    .border(1.dp, CosmicTokens.Red.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .pressClickable { viewModel.runCheck() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Error, null,
                    tint = CosmicTokens.Red, modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Check didn't finish",
                        color = CosmicTokens.TextPrimary,
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "$error — tap to retry",
                        color = CosmicTokens.TextSecondary, fontSize = 12.sp
                    )
                }
            }
        }

        // ── The one big action ──────────────────────────────────────
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(50))
                .then(
                    if (state.isChecking) Modifier.background(CosmicTokens.SmokedGlass)
                    else Modifier.background(CosmicTokens.AccentGradient)
                )
                .then(
                    if (state.isChecking) Modifier.border(
                        1.dp, CosmicTokens.CardBorder, RoundedCornerShape(50)
                    ) else Modifier
                )
                .pressClickable(enabled = !state.isChecking) { viewModel.runCheck() },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.isChecking) {
                CircularProgressIndicator(
                    color = CosmicTokens.AccentCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "Checking…",
                    color = CosmicTokens.TextPrimary,
                    fontSize = 16.sp, fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    "Check this car",
                    color = Color(0xFF0B0E14),
                    fontSize = 16.sp, fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Plug the adapter into the car you're buying first.",
            color = CosmicTokens.TextTertiary, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        // ── Results: check rows + codes + share ─────────────────────
        if (scan != null) {
            Spacer(Modifier.height(16.dp))
            checks.forEachIndexed { index, check ->
                if (index > 0) Spacer(Modifier.height(10.dp))
                CheckRow(check)
            }

            if (scan.allDTCs.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CosmicTokens.Corner))
                        .background(CosmicTokens.SmokedGlass)
                        .border(
                            1.dp, CosmicTokens.CardBorder,
                            RoundedCornerShape(CosmicTokens.Corner)
                        )
                        .padding(CosmicTokens.CardPadding)
                ) {
                    Text(
                        "Fault codes",
                        color = CosmicTokens.TextPrimary,
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                    )
                    scan.allDTCs.take(5).forEach { dtc ->
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 5.dp)
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        when (dtc.severity) {
                                            DTCSeverity.CRITICAL, DTCSeverity.HIGH ->
                                                CosmicTokens.Red
                                            DTCSeverity.MEDIUM -> CosmicTokens.Amber
                                            else -> CosmicTokens.TextTertiary
                                        }
                                    )
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "${dtc.code} — ${DtcGuide.explain(dtc).plainEnglish}",
                                color = CosmicTokens.TextPrimary, fontSize = 13.sp
                            )
                        }
                    }
                    if (scan.totalDTCs > 5) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "…and ${scan.totalDTCs - 5} more — see the full report.",
                            color = CosmicTokens.TextTertiary, fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "Only what the car's computer reported — not a full inspection. " +
                    "Have a mechanic look before you buy.",
                color = CosmicTokens.TextTertiary, fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )
            Spacer(Modifier.height(14.dp))
            GhostButton("Share report", icon = Icons.Default.Share) {
                viewModel.shareReport()
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

// ── Small shared pieces (smoked glass, semantic colour) ─────────────────────

private enum class RowState { OK, WARN, BAD, INFO }

private data class Check(val state: RowState, val title: String, val detail: String? = null)

@Composable
private fun CheckRow(check: Check) {
    val (icon, color) = when (check.state) {
        RowState.OK -> Icons.Default.CheckCircle to CosmicTokens.Green
        RowState.WARN -> Icons.Default.WarningAmber to CosmicTokens.Amber
        RowState.BAD -> Icons.Default.Error to CosmicTokens.Red
        RowState.INFO -> Icons.Default.Info to CosmicTokens.AccentCyan
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                check.title,
                color = CosmicTokens.TextPrimary,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (check.detail != null) {
                Text(
                    check.detail,
                    color = CosmicTokens.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GhostButton(text: String, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(50))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(50))
            .pressClickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = CosmicTokens.AccentCyan, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text, color = CosmicTokens.TextPrimary,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * NICB VINCheck handoff: there is no free stolen-vehicle API, so Cosmic
 * does not verify this itself. Copy the VIN (the site has a captcha and
 * can't be prefilled reliably) and open the free public lookup. It
 * covers reported-stolen/not-recovered and insurer salvage/total-loss
 * reports — not title brands or odometer problems.
 */
private fun openNicbVinCheck(context: Context, vin: String) {
    if (vin.isNotBlank()) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("VIN", vin))
        Toast.makeText(context, "VIN copied — paste it into VINCheck", Toast.LENGTH_LONG).show()
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.nicb.org/vincheck")))
    } catch (_: Exception) {
        Toast.makeText(
            context, "Couldn't open the browser — go to nicb.org/vincheck", Toast.LENGTH_LONG
        ).show()
    }
}
