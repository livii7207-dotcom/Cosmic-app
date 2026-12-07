package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

@Composable
fun DashboardScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dtcCount = uiState.scanResult?.totalDTCs ?: 0

    val (statusText, statusColor) = when {
        !uiState.isConnected -> "Not connected" to TextDim
        dtcCount > 0 -> "$dtcCount issue${if (dtcCount != 1) "s" else ""} found" to StatusWarning
        uiState.isLoading -> "Checking vehicle…" to TextSecondary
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
                onRefresh = viewModel::refreshScan
            )

            // ── Honest error state (was silently swallowed before) ─────────
            uiState.error?.let { error ->
                ErrorBanner(message = error, onRetry = viewModel::refreshScan)
            }

            // ── Four essential health cards ────────────────────────────────
            Text(
                "Vehicle health",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BatteryCard(
                        value = uiState.liveValues[PID.CONTROL_MODULE_VOLTAGE],
                        modifier = Modifier.weight(1f)
                    )
                    FuelCard(
                        value = uiState.liveValues[PID.FUEL_LEVEL],
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EngineCard(
                        coolantTemp = uiState.liveValues[PID.COOLANT_TEMP],
                        engineLoad = uiState.liveValues[PID.ENGINE_LOAD],
                        modifier = Modifier.weight(1f)
                    )
                    TireCard(modifier = Modifier.weight(1f))
                }
            }

            // ── One clear primary action ────────────────────────────────────
            if (!uiState.isConnected) {
                Button(
                    onClick = { navController.navigate("connection") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AISBlue,
                        contentColor = Color(0xFF080C10)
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
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AISBlue,
                        contentColor = Color(0xFF080C10),
                        disabledContainerColor = SurfaceVariant,
                        disabledContentColor = TextDim
                    )
                ) {
                    if (uiState.isLoading) {
                        LoadingSpinner(size = 18.dp, color = Color(0xFF080C10))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Run health scan", fontWeight = FontWeight.Bold)
                }
            }

            // ── Quiet links to detail screens ───────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { navController.navigate("security") }) {
                    Text("Security", color = TextSecondary)
                }
                Text("·", color = TextDim)
                TextButton(onClick = { navController.navigate("emissions") }) {
                    Text("Emissions", color = TextSecondary)
                }
                Text("·", color = TextDim)
                TextButton(onClick = { navController.navigate("settings") }) {
                    Text("Settings", color = TextSecondary)
                }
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(AISBlue.copy(alpha = 0.08f))
                        .border(1.dp, AISBlue.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = AISBlue.copy(alpha = 0.8f),
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(36.dp)
                ) {
                    if (isLoading) {
                        LoadingSpinner(size = 18.dp, color = AISBlue)
                    } else {
                        Icon(Icons.Default.Refresh, "Refresh", tint = AISBlue, modifier = Modifier.size(20.dp))
                    }
                }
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
    modifier: Modifier = Modifier
) {
    AISCard(modifier = modifier) {
        Icon(icon, null, tint = AISBlue, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(10.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(status, style = MaterialTheme.typography.bodySmall, color = statusColor)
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
    HealthCard(Icons.Default.BatteryChargingFull, "Battery", display, status, color, modifier)
}

@Composable
private fun FuelCard(value: LiveDataParameter?, modifier: Modifier = Modifier) {
    val level = value?.value
    val (display, status, color) = when {
        level == null -> Triple("—", "Connect adapter to read", TextDim)
        level < 15.0 -> Triple("%.0f%%".format(level), "Low fuel", StatusWarning)
        else -> Triple("%.0f%%".format(level), "OK", StatusGood)
    }
    HealthCard(Icons.Default.LocalGasStation, "Fuel", display, status, color, modifier)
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
    HealthCard(Icons.Default.Thermostat, "Engine", display, status, color, modifier)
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
        "Not readable via standard OBD-II",
        TextDim,
        modifier
    )
}
