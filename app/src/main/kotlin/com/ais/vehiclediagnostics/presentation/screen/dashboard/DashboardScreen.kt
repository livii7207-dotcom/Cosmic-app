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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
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
import com.ais.vehiclediagnostics.presentation.components.AIOrb
import com.ais.vehiclediagnostics.presentation.components.LoadingSpinner
import com.ais.vehiclediagnostics.presentation.components.OrbState
import com.ais.vehiclediagnostics.presentation.components.StatusBadge
import com.ais.vehiclediagnostics.presentation.theme.*

// ── Feature tile model ────────────────────────────────────────────────────────

private data class FeatureTile(
    val label: String,
    val sublabel: String,
    val icon: ImageVector,
    val route: String,
    val glowColor: Color,
    val borderColor: Color
)

private fun buildTiles(scanResult: ScanResult?): List<FeatureTile> {
    val dtcCount = scanResult?.totalDTCs ?: 0
    val paramCount = 32 // typical live-data parameter count
    return listOf(
        FeatureTile(
            label = "System Health",
            sublabel = if (dtcCount > 0) "$dtcCount Issues Detected" else "All Systems OK",
            icon = Icons.Default.Warning,
            route = "diagnostics",
            glowColor = if (dtcCount > 0) StatusCritical else StatusGood,
            borderColor = if (dtcCount > 0) GlowRed else GlowGreen
        ),
        FeatureTile(
            label = "Live Data",
            sublabel = "$paramCount Parameters",
            icon = Icons.Default.ShowChart,
            route = "livedata",
            glowColor = AISBlue,
            borderColor = GlowBlue
        ),
        FeatureTile(
            label = "Security",
            sublabel = "Immo & Keys",
            icon = Icons.Default.Lock,
            route = "security",
            glowColor = AISVioletLight,
            borderColor = GlowViolet
        ),
        FeatureTile(
            label = "Emissions",
            sublabel = "Readiness Tests",
            icon = Icons.Default.Air,
            route = "emissions",
            glowColor = AISTeal,
            borderColor = GlowCyan
        )
    )
}

// ── Screen ────────────────────────────────────────────────────────────────────

@Composable
fun DashboardScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tiles = buildTiles(uiState.scanResult)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF060D1A),
                        BackgroundDark,
                        Color(0xFF04080F)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ── Vehicle hero card ─────────────────────────────────────────────
            VehicleHeroCard(
                vehicleInfo = uiState.vehicleInfo,
                adapterCapability = uiState.adapterCapability,
                isLoading = uiState.isLoading,
                onRefresh = viewModel::refreshScan
            )

            Spacer(Modifier.height(20.dp))

            // ── Feature tile grid (2 × 2) ─────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                tiles.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEach { tile ->
                            FeatureTileCard(
                                tile = tile,
                                onClick = { navController.navigate(tile.route) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // ── Engage Agent button ───────────────────────────────────────────
            EngageAgentButton(onClick = { navController.navigate("assistant") })

            Spacer(Modifier.height(12.dp))

            // ── Tagline ───────────────────────────────────────────────────────
            Text(
                text = "Cosmic Auto Intelligence",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontStyle = FontStyle.Italic,
                    fontSize = 15.sp
                ),
                color = AISBlue.copy(alpha = 0.75f)
            )

            Spacer(Modifier.height(24.dp))

            // ── Orbital orb hero ──────────────────────────────────────────────
            val orbState = when {
                uiState.isLoading -> OrbState.THINKING
                (uiState.scanResult?.totalDTCs ?: 0) > 0 -> OrbState.ALERT
                else -> OrbState.IDLE
            }
            AIOrb(
                state = orbState,
                size = 72.dp
            )

            Spacer(Modifier.height(8.dp))

            // ── AI insight strip ──────────────────────────────────────────────
            if (uiState.aiSummary.isNotEmpty()) {
                AIInsightStrip(text = uiState.aiSummary)
                Spacer(Modifier.height(16.dp))
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

// ── Vehicle hero card ─────────────────────────────────────────────────────────

@Composable
private fun VehicleHeroCard(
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
                    colors = listOf(Color(0xFF0B1830), Color(0xFF060D1A))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, AISBlue.copy(alpha = 0.4f), Color.Transparent)
                ),
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
            )
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // Connection status
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(StatusGood)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Connected",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusGood,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(6.dp))

                // ORION branding
                Text(
                    "ORION",
                    style = MaterialTheme.typography.labelSmall,
                    color = AISBlue,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp
                )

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

                Spacer(Modifier.height(8.dp))

                // Adapter tier badge
                val tierColor = when (adapterCapability.tier) {
                    AdapterTier.BASIC -> StatusUnknown
                    AdapterTier.MID   -> AISBlue
                    AdapterTier.FULL  -> StatusGood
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

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Car icon
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.radialGradient(
                                listOf(AISBlue.copy(alpha = 0.15f), Color.Transparent)
                            )
                        )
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

                // Refresh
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

// ── Feature tile card ─────────────────────────────────────────────────────────

@Composable
private fun FeatureTileCard(
    tile: FeatureTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        tile.glowColor.copy(alpha = 0.08f),
                        CardBackground
                    )
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        tile.glowColor.copy(alpha = 0.6f),
                        tile.borderColor.copy(alpha = 0.25f)
                    )
                ),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Column {
            // Icon row
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(tile.glowColor.copy(alpha = 0.15f))
                        .border(1.dp, tile.glowColor.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        tile.icon, null,
                        tint = tile.glowColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                tile.label,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(4.dp))

            Text(
                tile.sublabel,
                style = MaterialTheme.typography.bodySmall,
                color = tile.glowColor.copy(alpha = 0.85f),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ── Engage Agent button ───────────────────────────────────────────────────────

@Composable
private fun EngageAgentButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(50.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        AISVioletDark.copy(alpha = 0.85f),
                        Color(0xFF0B2558).copy(alpha = 0.9f),
                        AISVioletDark.copy(alpha = 0.85f)
                    )
                )
            )
            .border(
                width = 2.dp,
                brush = Brush.horizontalGradient(
                    listOf(AISBlue.copy(alpha = 0.9f), AISVioletLight, AISBlue.copy(alpha = 0.9f))
                ),
                shape = RoundedCornerShape(50.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.AutoAwesome, null, tint = AISBlue, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "Talk to ORION",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
    }
}

// ── AI insight strip ──────────────────────────────────────────────────────────

@Composable
private fun AIInsightStrip(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackground)
            .border(1.dp, AISBlue.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                Icons.Default.Psychology, null,
                tint = AISBlue,
                modifier = Modifier.size(16.dp).padding(top = 2.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                lineHeight = 18.sp
            )
        }
    }
}
