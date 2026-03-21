package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiObjects
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import com.ais.vehiclediagnostics.domain.model.ScanResult
import com.ais.vehiclediagnostics.domain.model.VehicleHealthLevel
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import com.ais.vehiclediagnostics.presentation.components.AIInsightCard
import com.ais.vehiclediagnostics.presentation.components.AdapterTierBadge
import com.ais.vehiclediagnostics.presentation.components.HealthIndicator
import com.ais.vehiclediagnostics.presentation.components.LoadingSpinner
import com.ais.vehiclediagnostics.presentation.components.StatusBadge
import com.ais.vehiclediagnostics.presentation.theme.AISBlue
import com.ais.vehiclediagnostics.presentation.theme.AISTeal
import com.ais.vehiclediagnostics.presentation.theme.BackgroundDark
import com.ais.vehiclediagnostics.presentation.theme.BorderColor
import com.ais.vehiclediagnostics.presentation.theme.CardBackground
import com.ais.vehiclediagnostics.presentation.theme.CardBackgroundElevated
import com.ais.vehiclediagnostics.presentation.theme.DividerColor
import com.ais.vehiclediagnostics.presentation.theme.StatusCritical
import com.ais.vehiclediagnostics.presentation.theme.StatusCriticalDim
import com.ais.vehiclediagnostics.presentation.theme.StatusGood
import com.ais.vehiclediagnostics.presentation.theme.StatusGoodDim
import com.ais.vehiclediagnostics.presentation.theme.StatusUnknown
import com.ais.vehiclediagnostics.presentation.theme.StatusWarning
import com.ais.vehiclediagnostics.presentation.theme.StatusWarningDim
import com.ais.vehiclediagnostics.presentation.theme.SurfaceDark
import com.ais.vehiclediagnostics.presentation.theme.TextDim
import com.ais.vehiclediagnostics.presentation.theme.TextPrimary
import com.ais.vehiclediagnostics.presentation.theme.TextSecondary

// ---------------------------------------------------------------------------
// Navigation tile model
// ---------------------------------------------------------------------------

private data class NavTile(
    val label: String,
    val icon: ImageVector,
    val route: String,
    val accentColor: Color
)

private val navTiles = listOf(
    NavTile("Full Scan",    Icons.Default.Analytics,  "diagnostics", AISBlue),
    NavTile("Live Data",    Icons.Default.ShowChart,   "livedata",    AISTeal),
    NavTile("Security",     Icons.Default.Lock,        "security",    StatusWarning),
    NavTile("Emissions",    Icons.Default.Speed,       "emissions",   StatusGood),
    NavTile("AI Assistant", Icons.Default.SmartToy,    "assistant",   Color(0xFFCFBCFF))
)

// ---------------------------------------------------------------------------
// Screen entry point
// ---------------------------------------------------------------------------

@Composable
fun DashboardScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .verticalScroll(rememberScrollState())
    ) {
        DashboardTopBar(
            vehicleInfo = uiState.vehicleInfo,
            adapterCapability = uiState.adapterCapability,
            isLoading = uiState.isLoading,
            onRefresh = viewModel::refreshScan
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // 1. Vehicle Health hero card
            VehicleHealthHeroCard(
                scanResult = uiState.scanResult,
                isLoading = uiState.isLoading
            )

            // 2. AI Summary card
            AIInsightCard(
                text = uiState.aiSummary.ifEmpty {
                    if (uiState.isLoading) "" else "Run a scan to receive an AI-generated health summary."
                },
                isLoading = uiState.isLoading && uiState.aiSummary.isEmpty()
            )

            // 3. Quick Stats 2×2 grid
            QuickStatsGrid(scanResult = uiState.scanResult)

            // 4. Navigation tiles 2-column grid
            NavigationTilesGrid(navController = navController)

            // 5. Adapter info card
            AdapterInfoCard(adapterCapability = uiState.adapterCapability)

            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Top bar
// ---------------------------------------------------------------------------

@Composable
private fun DashboardTopBar(
    vehicleInfo: VehicleInfo,
    adapterCapability: AdapterCapability,
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SurfaceDark, BackgroundDark)
                )
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ORION",
                    style = MaterialTheme.typography.labelSmall,
                    color = AISBlue,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp
                )
                Text(
                    text = if (vehicleInfo.hasVin) vehicleInfo.displayName else "Connected",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                if (vehicleInfo.hasVin) {
                    Text(
                        text = "VIN: ${vehicleInfo.vin}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextDim
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                AdapterTierBadge(tier = adapterCapability.tier)
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onRefresh) {
                    if (isLoading) {
                        LoadingSpinner(size = 20.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh scan",
                            tint = AISBlue
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Vehicle Health Hero Card
// ---------------------------------------------------------------------------

@Composable
private fun VehicleHealthHeroCard(
    scanResult: ScanResult?,
    isLoading: Boolean
) {
    val healthLevel = scanResult?.overallHealth ?: VehicleHealthLevel.GOOD

    val healthColor = when (healthLevel) {
        VehicleHealthLevel.GOOD      -> StatusGood
        VehicleHealthLevel.MONITOR   -> AISBlue
        VehicleHealthLevel.ATTENTION -> StatusWarning
        VehicleHealthLevel.CRITICAL  -> StatusCritical
    }
    val healthDimColor = when (healthLevel) {
        VehicleHealthLevel.GOOD      -> StatusGoodDim
        VehicleHealthLevel.MONITOR   -> Color(0xFF0D1F35)
        VehicleHealthLevel.ATTENTION -> StatusWarningDim
        VehicleHealthLevel.CRITICAL  -> StatusCriticalDim
    }
    val healthText = when (healthLevel) {
        VehicleHealthLevel.GOOD      -> "GOOD"
        VehicleHealthLevel.MONITOR   -> "MONITOR"
        VehicleHealthLevel.ATTENTION -> "ATTENTION"
        VehicleHealthLevel.CRITICAL  -> "CRITICAL"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackgroundElevated),
        border = androidx.compose.foundation.BorderStroke(1.dp, healthColor.copy(alpha = 0.3f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(healthDimColor.copy(alpha = 0.4f), Color.Transparent),
                        radius = 600f
                    )
                )
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Colored circle health indicator
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(healthDimColor)
                        .border(2.dp, healthColor.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DirectionsCar,
                        contentDescription = "Vehicle health",
                        tint = healthColor,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "VEHICLE HEALTH",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.height(4.dp))

                // Health level text — show scanning state during first load
                if (isLoading && scanResult == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LoadingSpinner(size = 24.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "SCANNING...",
                            style = MaterialTheme.typography.headlineMedium,
                            color = AISBlue,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )
                    }
                } else {
                    Text(
                        text = healthText,
                        style = MaterialTheme.typography.headlineMedium,
                        color = healthColor,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                }

                Spacer(Modifier.height(16.dp))

                // DTC count badge, MIL status badge, pulsing health dot
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dtcCount = scanResult?.totalDTCs ?: 0
                    StatusBadge(
                        text = "$dtcCount DTC${if (dtcCount != 1) "s" else ""}",
                        color = if (dtcCount > 0) StatusWarning else StatusGood
                    )

                    val milOn = scanResult?.milOn ?: false
                    StatusBadge(
                        text = if (milOn) "MIL ON" else "MIL OFF",
                        color = if (milOn) StatusCritical else StatusGood
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HealthIndicator(level = healthLevel, size = 10.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = healthText,
                            style = MaterialTheme.typography.labelSmall,
                            color = healthColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Quick Stats 2×2 grid
// ---------------------------------------------------------------------------

@Composable
private fun QuickStatsGrid(scanResult: ScanResult?) {
    val totalDTCs   = scanResult?.totalDTCs        ?: 0
    val storedDTCs  = scanResult?.storedDTCs?.size ?: 0
    val pendingDTCs = scanResult?.pendingDTCs?.size ?: 0
    val milOn       = scanResult?.milOn             ?: false

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "QUICK STATS",
            style = MaterialTheme.typography.labelSmall,
            color = TextDim,
            letterSpacing = 2.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickStatCard(
                label = "Total DTCs",
                value = totalDTCs.toString(),
                valueColor = if (totalDTCs > 0) StatusWarning else StatusGood,
                modifier = Modifier.weight(1f)
            )
            QuickStatCard(
                label = "Stored",
                value = storedDTCs.toString(),
                valueColor = if (storedDTCs > 0) StatusWarning else TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickStatCard(
                label = "Pending",
                value = pendingDTCs.toString(),
                valueColor = if (pendingDTCs > 0) AISBlue else TextPrimary,
                modifier = Modifier.weight(1f)
            )
            QuickStatCard(
                label = "MIL Status",
                value = if (milOn) "ON" else "OFF",
                valueColor = if (milOn) StatusCritical else StatusGood,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickStatCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = androidx.compose.foundation.BorderStroke(1.dp, DividerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = valueColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Navigation Tiles 2-column grid
// ---------------------------------------------------------------------------

@Composable
private fun NavigationTilesGrid(navController: NavController) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "DIAGNOSTICS",
            style = MaterialTheme.typography.labelSmall,
            color = TextDim,
            letterSpacing = 2.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        navTiles.chunked(2).forEach { rowTiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowTiles.forEach { tile ->
                    NavTileCard(
                        tile = tile,
                        onClick = { navController.navigate(tile.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
                // Fill the empty slot in an odd-count row
                if (rowTiles.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun NavTileCard(
    tile: NavTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = androidx.compose.foundation.BorderStroke(1.dp, tile.accentColor.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Accent color strip at the top
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                tile.accentColor.copy(alpha = 0.8f),
                                tile.accentColor.copy(alpha = 0.2f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(tile.accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = tile.label,
                        tint = tile.accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = tile.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Adapter Info Card
// ---------------------------------------------------------------------------

@Composable
private fun AdapterInfoCard(adapterCapability: AdapterCapability) {
    val tierColor = when (adapterCapability.tier) {
        AdapterTier.BASIC -> StatusUnknown
        AdapterTier.MID   -> AISBlue
        AdapterTier.FULL  -> StatusGood
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = androidx.compose.foundation.BorderStroke(1.dp, DividerColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.EmojiObjects,
                    contentDescription = "Adapter",
                    tint = AISBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "ADAPTER INFO",
                    style = MaterialTheme.typography.labelSmall,
                    color = AISBlue,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = adapterCapability.adapterName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (adapterCapability.firmwareVersion.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "FW: ${adapterCapability.firmwareVersion}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextDim
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                AdapterTierBadge(tier = adapterCapability.tier)
            }

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(DividerColor)
            )

            Spacer(Modifier.height(10.dp))

            // Capability chips row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdapterCapabilityChip(
                    label = "ISO-TP",
                    enabled = adapterCapability.supportsIsoTp,
                    modifier = Modifier.weight(1f)
                )
                AdapterCapabilityChip(
                    label = "UDS",
                    enabled = adapterCapability.supportsUds,
                    modifier = Modifier.weight(1f)
                )
                AdapterCapabilityChip(
                    label = "Multi-ECU",
                    enabled = adapterCapability.supportsMultiModule,
                    modifier = Modifier.weight(1f)
                )
                AdapterCapabilityChip(
                    label = "Fast LD",
                    enabled = adapterCapability.supportsFastLiveData,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Protocol: ",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = adapterCapability.maxProtocol.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = tierColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun AdapterCapabilityChip(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val chipColor = if (enabled) StatusGood else BorderColor
    val textColor = if (enabled) StatusGood else TextDim

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(chipColor.copy(alpha = 0.08f))
            .border(1.dp, chipColor.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = textColor,
            fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center
        )
    }
}
