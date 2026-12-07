package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import com.ais.vehiclediagnostics.domain.model.HealthScore
import com.ais.vehiclediagnostics.domain.model.LiveDataParameter
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.ErrorBanner
import com.ais.vehiclediagnostics.presentation.components.LoadingSpinner
import com.ais.vehiclediagnostics.presentation.theme.*

// ── Screen ────────────────────────────────────────────────────────────────────
//
// Clean home: one vehicle status at the top, four essential health cards,
// one clear primary action, plenty of spacing. Chat and detail screens live
// behind the bottom tabs and the quiet links below — not on this screen.

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scan = uiState.scanResult

    // Re-read the active car when coming back from My cars.
    LaunchedEffect(Unit) { viewModel.refreshActiveProfile() }

    // "All clear" only when the codes and the check-engine light were
    // actually read — a scan the car didn't answer is not a clean car.
    val (statusText, statusColor) = when {
        !uiState.isConnected -> "Not connected" to TextDim
        uiState.isLoading -> "Checking vehicle…" to TextSecondary
        scan == null -> "No scan yet" to TextSecondary
        !scan.dtcsRead || scan.milOn == null -> "Couldn't read codes" to StatusWarning
        scan.totalDTCs > 0 -> "${scan.totalDTCs} issue${if (scan.totalDTCs != 1) "s" else ""} found" to StatusWarning
        scan.milOn == true -> "Check-engine light is on" to StatusWarning
        else -> "All clear" to StatusGood
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // ── One clear vehicle status ────────────────────────────────────
            VehicleHeroCard(
                vehicleInfo = uiState.vehicleInfo,
                adapterCapability = uiState.adapterCapability,
                isConnected = uiState.isConnected,
                statusText = statusText,
                statusColor = statusColor,
                isLoading = uiState.isLoading,
                profileNickname = uiState.activeProfile?.nickname,
                onSwitchCar = { navController.navigate("vehicles") },
                onRefresh = viewModel::refreshScan
            )

            // ── Honest error state (was silently swallowed before) ─────────
            uiState.error?.let { error ->
                ErrorBanner(message = error, onRetry = viewModel::refreshScan)
            }

            // ── Health score — one number, one plain verdict, details
            // behind a single "See why" tap. ────────────────────────────
            HealthScoreCard(healthScore = uiState.healthScore)

            // ── Vehicle health map — silhouette coloured by real statuses ───
            VehicleHealthMap(
                vehicle = uiState.vehicleInfo,
                areas = areaStatuses(
                    voltage = uiState.liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value?.toFloat(),
                    fuelLevel = uiState.liveValues[PID.FUEL_LEVEL]?.value?.toFloat(),
                    coolantTemp = uiState.liveValues[PID.COOLANT_TEMP]?.value?.toFloat(),
                    // Null when the codes weren't read — never a 0 that
                    // would let the map call the engine "Normal".
                    dtcCount = uiState.scanResult?.takeIf { it.dtcsRead }?.totalDTCs
                )
            )

            // ── Four essential health cards — bento grid ────────────────────
            // Engine is the hero tile (larger, first, full width), then
            // Battery + Fuel side by side, then Tires full width.
            Text(
                "Vehicle health",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                EngineCard(
                    coolantTemp = uiState.liveValues[PID.COOLANT_TEMP],
                    engineLoad = uiState.liveValues[PID.ENGINE_LOAD],
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    BatteryCard(
                        value = uiState.liveValues[PID.CONTROL_MODULE_VOLTAGE],
                        modifier = Modifier.weight(1f)
                    )
                    FuelCard(
                        value = uiState.liveValues[PID.FUEL_LEVEL],
                        modifier = Modifier.weight(1f)
                    )
                }
                TireCard(modifier = Modifier.fillMaxWidth())
            }

            // ── One clear primary action — the expressive pill button ───────
            if (!uiState.isConnected) {
                Button(
                    onClick = { navController.navigate("connection") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AISBlue,
                        contentColor = Color(0xFF0B0E14)
                    )
                ) {
                    Text("Connect your adapter", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = { viewModel.refreshScan() },
                    enabled = !uiState.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AISBlue,
                        contentColor = Color(0xFF0B0E14),
                        disabledContainerColor = SurfaceVariant,
                        disabledContentColor = TextDim
                    )
                ) {
                    if (uiState.isLoading) {
                        LoadingSpinner(size = 18.dp, color = Color(0xFF0B0E14))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Run health scan", fontWeight = FontWeight.Bold)
                }
            }

            // ── Quiet links to detail screens ───────────────────────────────
            // Two short rows, wrapping if needed — nothing here is a big
            // button, so the home screen stays calm.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.Center
            ) {
                QuietLink("Buying a car?", onClick = { navController.navigate("prepurchase") })
                QuietLink("Trips", onClick = { navController.navigate("trips") })
                QuietLink("My cars", onClick = { navController.navigate("vehicles") })
                QuietLink("My keys", onClick = { navController.navigate("keyvault") })
                QuietLink("Security", onClick = { navController.navigate("security") })
                QuietLink("Emissions", onClick = { navController.navigate("emissions") })
                QuietLink("Settings", onClick = { navController.navigate("settings") })
            }

            Spacer(Modifier.height(80.dp))
        }
    }
}

// ── Vehicle hero — one status, calm styling ───────────────────────────────────

@Composable
private fun VehicleHeroCard(
    vehicleInfo: VehicleInfo,
    adapterCapability: AdapterCapability,
    isConnected: Boolean,
    statusText: String,
    statusColor: Color,
    isLoading: Boolean,
    profileNickname: String?,
    onSwitchCar: () -> Unit,
    onRefresh: () -> Unit
) {
    AISCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // Real connection status — the old hero always said "Connected".
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = if (vehicleInfo.hasVin) vehicleInfo.displayName else "Vehicle Diagnostics",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )

                if (profileNickname != null) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = profileNickname,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        TextButton(
                            onClick = onSwitchCar,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("Switch car", color = AISBlue, fontSize = 12.sp)
                        }
                    }
                }

                if (vehicleInfo.hasVin) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = vehicleInfo.vin,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextDim,
                        letterSpacing = 1.sp
                    )
                }

                if (isConnected) {
                    Spacer(Modifier.height(8.dp))
                    val tierColor = when (adapterCapability.tier) {
                        AdapterTier.BASIC -> StatusUnknown
                        AdapterTier.MID -> AISBlue
                        AdapterTier.FULL -> StatusGood
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(tierColor.copy(alpha = 0.12f))
                            .border(1.dp, tierColor.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            adapterCapability.tier.name + " ADAPTER",
                            style = MaterialTheme.typography.labelSmall,
                            color = tierColor,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Vehicle visual — a true 3D car render needs a model asset;
                // the existing car icon is kept as the calm placeholder.
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceVariant)
                        .border(1.dp, DividerColor, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = TextDim,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(36.dp)
                ) {
                    if (isLoading) {
                        LoadingSpinner(size = 18.dp, color = TextSecondary)
                    } else {
                        Icon(Icons.Default.Refresh, "Refresh", tint = TextSecondary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

// ── Health-map statuses — same thresholds as the cards, so the map and
// the cards can never disagree. Colours come only from live readings and
// the DTC count; nothing is invented. ──────────────────────────────────────

private fun areaStatuses(
    voltage: Float?,
    fuelLevel: Float?,
    coolantTemp: Float?,
    /** Null when the fault codes weren't read — never a 0 that reads as "no codes". */
    dtcCount: Int?
): List<AreaHealth> {
    val engine = when {
        coolantTemp == null && dtcCount == null -> AreaHealth("Engine", "No data", TextDim)
        coolantTemp != null && coolantTemp > 110.0 -> AreaHealth("Engine", "Overheating", StatusCritical)
        dtcCount != null && dtcCount > 0 -> AreaHealth(
            "Engine",
            "Check — $dtcCount fault${if (dtcCount != 1) "s" else ""}",
            StatusWarning
        )
        dtcCount == null -> AreaHealth("Engine", "Codes not read", TextSecondary)
        coolantTemp != null && coolantTemp < 80.0 -> AreaHealth("Engine", "Warming up", TextSecondary)
        else -> AreaHealth("Engine", "Normal", StatusGood)
    }
    val battery = when {
        voltage == null -> AreaHealth("Battery", "No data", TextDim)
        voltage >= 12.4 -> AreaHealth("Battery", "Good", StatusGood)
        voltage >= 11.8 -> AreaHealth("Battery", "Monitor", StatusWarning)
        else -> AreaHealth("Battery", "Low", StatusCritical)
    }
    val fuel = when {
        fuelLevel == null -> AreaHealth("Fuel", "No data", TextDim)
        fuelLevel < 15.0 -> AreaHealth("Fuel", "Low", StatusWarning)
        else -> AreaHealth("Fuel", "OK", StatusGood)
    }
    // Standard OBD-II does not report tire pressure — always "Not reported".
    val tires = AreaHealth("Tires", "Not reported", TextDim)
    return listOf(engine, battery, fuel, tires)
}

@Composable
private fun QuietLink(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(label, color = TextSecondary)
    }
}

// ── Health score — one number, one verdict, details behind one tap ────────

@Composable
private fun HealthScoreCard(healthScore: HealthScore) {
    var showWhy by remember { mutableStateOf(false) }
    val score = healthScore.score
    val scoreColor = when {
        score == null -> TextDim
        score >= 90 -> StatusGood
        score >= 75 -> StatusGood
        score >= 50 -> StatusWarning
        else -> StatusCritical
    }

    AISCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "CAR HEALTH",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDim,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (score == null) "—" else "$score / 100",
                    fontSize = 30.sp,
                    color = if (score == null) TextDim else TextPrimary,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 34.sp
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(scoreColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        healthScore.verdict,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (score == null && healthScore.missing.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Couldn't read: ${healthScore.missing.joinToString(", ")}. Try the scan again.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            if (score != null && healthScore.deductions.isNotEmpty()) {
                TextButton(onClick = { showWhy = !showWhy }) {
                    Text(
                        if (showWhy) "Hide why" else "See why",
                        color = AISBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (showWhy) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = DividerColor)
            Spacer(Modifier.height(12.dp))
            Text(
                "What cost points (from the last scan):",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            healthScore.deductions.forEach { deduction ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        deduction.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "−${deduction.pointsLost}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (healthScore.deductions.isEmpty()) {
                Text(
                    "Nothing cost points — everything the car reported looked good.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

// ── Health cards ──────────────────────────────────────────────────────────────

@Composable
private fun HealthCard(
    icon: ImageVector,
    label: String,
    value: String,
    status: String,
    statusColor: Color,
    context: String,
    progress: Float? = null,
    modifier: Modifier = Modifier
) {
    // Bento health card: small uppercase muted label, one big number,
    // status as a word + dot (never colour alone), one short context line,
    // thin progress bar under Battery/Fuel only. Muted monochrome icon.
    AISCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = TextDim, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = TextDim,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            value,
            fontSize = 30.sp,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            lineHeight = 34.sp
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(status, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(Modifier.height(4.dp))
        Text(context, style = MaterialTheme.typography.bodySmall, color = TextDim)
        if (progress != null) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(DividerColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(statusColor)
                )
            }
        }
    }
}

@Composable
private fun BatteryCard(value: LiveDataParameter?, modifier: Modifier = Modifier) {
    val volts = value?.value
    val (display, status, color) = when {
        volts == null -> Triple("—", "Connect adapter to read", TextDim)
        volts >= 12.4 -> Triple("%.1f V".format(volts), "Good", StatusGood)
        volts >= 11.8 -> Triple("%.1f V".format(volts), "Monitor", StatusWarning)
        else -> Triple("%.1f V".format(volts), "Low — check battery", StatusCritical)
    }
    // Progress across a 11–13 V window; hidden until a reading exists.
    val progress = volts?.let { ((it - 11f) / 2f).toFloat().coerceIn(0f, 1f) }
    HealthCard(
        Icons.Default.BatteryChargingFull, "Battery", display, status, color,
        context = "Normal is 12.4–12.7 V", progress = progress, modifier = modifier
    )
}

@Composable
private fun FuelCard(value: LiveDataParameter?, modifier: Modifier = Modifier) {
    val level = value?.value
    val (display, status, color) = when {
        level == null -> Triple("—", "Connect adapter to read", TextDim)
        level < 15.0 -> Triple("%.0f%%".format(level), "Low fuel", StatusWarning)
        else -> Triple("%.0f%%".format(level), "OK", StatusGood)
    }
    val progress = level?.let { (it / 100f).toFloat().coerceIn(0f, 1f) }
    HealthCard(
        Icons.Default.LocalGasStation, "Fuel", display, status, color,
        context = "Refuel below 15%", progress = progress, modifier = modifier
    )
}

@Composable
private fun EngineCard(
    coolantTemp: LiveDataParameter?,
    engineLoad: LiveDataParameter?,
    modifier: Modifier = Modifier
) {
    val temp = coolantTemp?.value
    val load = engineLoad?.value
    val loadSuffix = load?.let { " · Load %.0f%%".format(it) } ?: ""
    val (display, status, color) = when {
        temp == null -> Triple("—", "Connect adapter to read", TextDim)
        temp in 80.0..110.0 -> Triple("%.0f°C".format(temp), "Normal$loadSuffix", StatusGood)
        temp < 80.0 -> Triple("%.0f°C".format(temp), "Warming up$loadSuffix", TextSecondary)
        else -> Triple("%.0f°C".format(temp), "Overheating — check now$loadSuffix", StatusCritical)
    }
    HealthCard(
        Icons.Default.Thermostat, "Engine", display, status, color,
        context = "Normal is 80–110 °C", modifier = modifier
    )
}

@Composable
private fun TireCard(modifier: Modifier = Modifier) {
    // Tire pressure is not readable over standard OBD-II — it needs
    // manufacturer-specific TPMS access the app does not have yet. The card
    // says so plainly instead of inventing a pressure reading.
    HealthCard(
        Icons.Default.Circle,
        "Tires",
        "—",
        "Not reported by OBD-II",
        TextDim,
        context = "Needs manufacturer TPMS access",
        modifier = modifier
    )
}
