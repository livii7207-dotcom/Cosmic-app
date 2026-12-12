package com.ais.vehiclediagnostics.presentation.screen.prepurchase

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.report.ShareHelper
import com.ais.vehiclediagnostics.domain.model.DtcGuide
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.components.ErrorBanner
import com.ais.vehiclediagnostics.presentation.components.LoadingSpinner
import com.ais.vehiclediagnostics.presentation.theme.*

/**
 * Pre-purchase check — one clear action per step, plain English.
 * 1. VIN (type it or scan it with the camera).
 * 2. One big button: "Check this car" (plug the adapter into the car
 *    you're buying first).
 * 3. A short report with red flags up front, and one "Share report"
 *    button. Text only.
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
    val flags = mutableListOf<String>()
    if (scan != null) {
        if (scan.milOn == true) flags.add("Check-engine light is on")
        else if (scan.milOn == null) flags.add("Check-engine light: couldn't be read")
        if (!scan.dtcsRead) flags.add("Fault codes couldn't be read — try the check again")
        if (scan.hasCritical) flags.add("Serious fault code present")
        if (scan.totalDTCs > 0) flags.add("${scan.totalDTCs} fault code${if (scan.totalDTCs != 1) "s" else ""} stored")
        val volts = state.batteryVolts
        if (volts != null && volts < 11.8) flags.add("Battery low (${"%.1f".format(volts)} V)")
        val temp = state.coolantTempC
        if (temp != null && temp > 110.0) flags.add("Engine overheating (${"%.0f".format(temp)}°C)")
        val incomplete = state.emissions?.takeIf { it.monitorsRead }?.incompleteMonitors?.size ?: 0
        if (incomplete > 0) flags.add("$incomplete emissions check${if (incomplete != 1) "s" else ""} not finished")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AISTopBar(
            title = "Buying a car?",
            subtitle = "Check it before you pay",
            onBackClick = { navController.popBackStack() }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Which car?",
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Type the VIN, or scan it with the camera.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.vin,
                    onValueChange = { viewModel.updateVin(it) },
                    label = { Text("VIN (17 characters)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CosmicColors.textPrimary,
                        unfocusedTextColor = CosmicColors.textPrimary,
                        focusedLabelColor = CosmicColors.textSecondary,
                        unfocusedLabelColor = CosmicColors.textDim
                    )
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { navController.navigate("vinscan") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = ButtonDefaults.outlinedButtonBorder.copy(
                        brush = androidx.compose.ui.graphics.SolidColor(AISBlue.copy(alpha = 0.5f))
                    )
                ) {
                    Icon(Icons.Default.CameraAlt, null, tint = AISBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Scan VIN with camera", color = AISBlue, fontWeight = FontWeight.SemiBold)
                }
            }

            // Decoded VIN details (NHTSA vPIC) — appears as soon as a
            // scanned/typed VIN decodes, no adapter needed. Only rows
            // the database actually answered are shown.
            if (state.vehicleInfo.make.isNotBlank()) {
                val info = state.vehicleInfo
                AISCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        info.displayName.trim(),
                        style = MaterialTheme.typography.titleSmall,
                        color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                    )
                    val rows = listOf(
                        "Body" to info.bodyClass,
                        "Engine" to listOf(info.engineDisplacement,
                            if (info.engineCylinders.isNotBlank())
                                "${info.engineCylinders} cyl" else "",
                            info.fuelType).filter { it.isNotBlank() }
                            .joinToString(" · "),
                        "Drive" to info.driveType,
                        "Transmission" to info.transmission,
                        "Doors" to info.doors,
                        "Brakes" to info.brakeSystem,
                        "Built in" to listOf(info.plantCity, info.plantCountry)
                            .filter { it.isNotBlank() }.joinToString(", "),
                        "GVWR" to info.gvwr
                    ).filter { it.second.isNotBlank() }
                    rows.forEach { (label, value) ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "$label: $value",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )
                    }
                }
            }

            // Stolen / salvage check. There is no free stolen-vehicle
            // API, so Cosmic does NOT verify this itself — it hands the
            // VIN to NICB VINCheck, the free public lookup run by the
            // insurance industry. The site has a captcha and can't be
            // prefilled reliably, so we copy the VIN and open it.
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Check if it's stolen / title problems",
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Free check through NICB VINCheck (the insurance " +
                        "industry lookup). It covers vehicles reported " +
                        "stolen and not recovered, and salvage / total-loss " +
                        "reports from insurers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "What it doesn't cover: not every theft gets reported, " +
                        "and it won't show title brands (salvage/flood " +
                        "titles) or odometer problems — that's a paid " +
                        "NMVTIS title-history report. Cosmic itself can't " +
                        "verify stolen status.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        val vin = state.vin.ifBlank { state.vehicleInfo.vin }
                        if (vin.isNotBlank()) {
                            val clipboard = context.getSystemService(
                                Context.CLIPBOARD_SERVICE
                            ) as ClipboardManager
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText("VIN", vin)
                            )
                            Toast.makeText(
                                context,
                                "VIN copied — paste it into VINCheck",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        try {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://www.nicb.org/vincheck")
                                )
                            )
                        } catch (_: Exception) {
                            Toast.makeText(
                                context,
                                "Couldn't open the browser — go to nicb.org/vincheck",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = ButtonDefaults.outlinedButtonBorder.copy(
                        brush = androidx.compose.ui.graphics.SolidColor(AISBlue.copy(alpha = 0.5f))
                    )
                ) {
                    Text(
                        "Open NICB VINCheck (free)",
                        color = AISBlue, fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Red flags in person: VIN plate looks tampered with, " +
                        "scratches or new rivets around it, VIN on the dash " +
                        "doesn't match the door sticker or the title, seller " +
                        "won't show ID or the title isn't in their name.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textDim
                )
            }

            state.error?.let { error ->
                ErrorBanner(message = error, onRetry = { viewModel.runCheck() })
            }

            Button(
                onClick = { viewModel.runCheck() },
                enabled = !state.isChecking,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AISBlue,
                    contentColor = Color(0xFF0B0E14)
                )
            ) {
                if (state.isChecking) {
                    LoadingSpinner(size = 18.dp, color = Color(0xFF0B0E14))
                    Spacer(Modifier.width(8.dp))
                    Text("Checking…", fontWeight = FontWeight.Bold)
                } else {
                    Text("Check this car", fontWeight = FontWeight.Bold)
                }
            }
            Text(
                "Plug the adapter into the car you're buying first.",
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textDim,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            if (scan != null) {
                AISCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "What we found",
                        style = MaterialTheme.typography.titleSmall,
                        color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    if (flags.isEmpty()) {
                        Text(
                            "No red flags on this scan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusGood, fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        flags.forEach { flag ->
                            Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                Text("•  ", color = StatusWarning, style = MaterialTheme.typography.bodyMedium)
                                Text(flag, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.textPrimary)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Fault codes: " + when {
                            !scan.dtcsRead -> "couldn't be read"
                            scan.totalDTCs == 0 -> "none found"
                            else -> "${scan.totalDTCs} found"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary
                    )
                    scan.allDTCs.take(5).forEach { dtc ->
                        val guide = DtcGuide.explain(dtc)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${dtc.code} — ${guide.plainEnglish}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textPrimary
                        )
                    }
                    if (scan.totalDTCs > 5) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "…and ${scan.totalDTCs - 5} more — see the full report.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textDim
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Battery: " + (state.batteryVolts?.let { "${"%.1f".format(it)} V" } ?: "not read"),
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary
                    )
                    Text(
                        "Emissions checks: " + (state.emissions?.takeIf { it.monitorsRead }?.let {
                            "${it.completedMonitors} of ${it.totalMonitors} finished"
                        } ?: "not read"),
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "This only shows what the car's computer reported. It is not a full inspection — have a mechanic look at the car before you buy it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textDim
                    )
                }

                Button(
                    onClick = { viewModel.shareReport() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AISBlue,
                        contentColor = Color(0xFF0B0E14)
                    )
                ) {
                    Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share report", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(80.dp))
        }
    }
}
