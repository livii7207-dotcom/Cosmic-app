package com.ais.vehiclediagnostics.presentation.screen.emissions

import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.domain.model.EmissionsStatus
import com.ais.vehiclediagnostics.domain.model.ReadinessMonitor
import com.ais.vehiclediagnostics.presentation.components.*
import com.ais.vehiclediagnostics.presentation.theme.*
import com.ais.vehiclediagnostics.presentation.components.CosmicIconButton

@Composable
fun EmissionsScreen(
    navController: NavController,
    viewModel: EmissionsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AISTopBar(
                title = "Emissions & Readiness",
                subtitle = "OBD-II readiness monitors",
                onBackClick = { navController.cardBack() },
                actions = {
                    CosmicIconButton(onClick = { viewModel.loadEmissionsStatus() }) {
                        Icon(Icons.Default.Refresh, "Refresh", tint = AISBlue)
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                state.error?.let { error ->
                    ErrorBanner(message = error, onRetry = { viewModel.loadEmissionsStatus() })
                }

                if (state.isLoading) {
                    AISCard {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LoadingSpinner(size = 24.dp)
                            Text("Reading emissions data...", style = MaterialTheme.typography.bodyMedium,
                                color = CosmicColors.textSecondary)
                        }
                    }
                }

                state.emissionsStatus?.let { status ->
                    // Inspection readiness hero card
                    InspectionReadinessCard(status)

                    if (!status.monitorsRead) {
                        // The car didn't answer the readiness request —
                        // don't show "0/0 complete" as if it were read.
                        AISCard {
                            Text(
                                "Couldn't read the readiness monitors — try again.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CosmicColors.textSecondary
                            )
                        }
                    } else {
                        // Monitor progress
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Readiness Monitors",
                                style = MaterialTheme.typography.titleMedium,
                                color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${status.completedMonitors}/${status.totalMonitors} Complete",
                                style = MaterialTheme.typography.labelMedium,
                                color = AISBlue
                            )
                        }

                        // Monitor progress bar
                        val fraction = if (status.totalMonitors > 0)
                            status.completedMonitors.toFloat() / status.totalMonitors else 0f
                        GaugeBar(
                            value = fraction,
                            minValue = 0f,
                            maxValue = 1f,
                            normalMin = 0.8f,
                            normalMax = 1f,
                            height = 10.dp
                        )

                        // Monitors list
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            status.readinessMonitors.forEach { monitor ->
                                MonitorRow(monitor)
                            }
                        }
                    }

                    // AI Explanation
                    AIInsightCard(
                        text = if (state.aiExplanation.isEmpty() && !state.isAiLoading)
                            "AI analysis of your readiness monitors will appear here."
                        else state.aiExplanation,
                        isLoading = state.isAiLoading
                    )

                    // Drive cycle tip
                    if (status.incompleteMonitors.isNotEmpty()) {
                        DriveCycleTipCard(status.incompleteMonitors)
                    }
                }

                Spacer(Modifier.height(80.dp))
            }
        }
    }
}

@Composable
private fun InspectionReadinessCard(status: EmissionsStatus) {
    // Null means the car didn't answer — never guess ready or not ready.
    val ready = status.isReadyForInspection
    val bgColor = when (ready) {
        true -> StatusGood.copy(alpha = 0.10f)
        false -> StatusWarning.copy(alpha = 0.12f)
        null -> CosmicColors.card
    }
    val accentColor = when (ready) {
        true -> StatusGood
        false -> StatusWarning
        null -> CosmicColors.textSecondary
    }
    val title = when (ready) {
        true -> "INSPECTION READY"
        false -> "NOT READY"
        null -> "NOT READ YET"
    }
    val icon = when (ready) {
        true -> Icons.Default.VerifiedUser
        false -> Icons.Default.GppBad
        null -> Icons.Default.HelpOutline
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = accentColor,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        MILChip(status.milOn)
                        Text(
                            status.dtcCount?.let {
                                "$it DTC${if (it != 1) "s" else ""}"
                            } ?: "DTCs not read",
                            style = MaterialTheme.typography.labelSmall,
                            color = if ((status.dtcCount ?: 0) > 0) StatusWarning else StatusGood
                        )
                    }
                }
                Icon(
                    icon,
                    null,
                    tint = accentColor,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
}

@Composable
private fun MILChip(milOn: Boolean?) {
    // Null = the car didn't answer — show that, never "OFF".
    val (dotColor, label, textColor) = when (milOn) {
        true -> Triple(StatusCritical, "MIL ON", StatusCritical)
        false -> Triple(StatusGood, "MIL OFF", StatusGood)
        null -> Triple(CosmicColors.textDim, "MIL not read", CosmicColors.textSecondary)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(dotColor)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun MonitorRow(monitor: ReadinessMonitor) {
    if (!monitor.isSupported) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (monitor.isComplete)
                StatusGood.copy(alpha = 0.10f) else CosmicColors.card
        ),
        border = BorderStroke(
            1.dp,
            if (monitor.isComplete) StatusGood.copy(alpha = 0.25f) else CosmicColors.divider
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                monitor.name,
                style = MaterialTheme.typography.bodyMedium,
                color = if (monitor.isComplete) CosmicColors.textPrimary else CosmicColors.textSecondary
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (monitor.isComplete) "Complete" else "Incomplete",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (monitor.isComplete) StatusGood else CosmicColors.textDim,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    if (monitor.isComplete) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    null,
                    tint = if (monitor.isComplete) StatusGood else CosmicColors.border,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun DriveCycleTipCard(incompleteMonitors: List<ReadinessMonitor>) {
    AISCard {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.DirectionsCar, null, tint = AISBlue, modifier = Modifier.size(18.dp))
            Column {
                Text("Drive Cycle Required",
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${incompleteMonitors.size} monitor${if (incompleteMonitors.size != 1) "s" else ""} need " +
                            "a complete drive cycle: ${incompleteMonitors.take(4).joinToString { it.name }}. " +
                            "Drive at various speeds with several stop/start cycles to complete them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
