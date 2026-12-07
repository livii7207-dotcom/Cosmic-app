package com.ais.vehiclediagnostics.presentation.screen.emissions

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
import androidx.compose.ui.graphics.Color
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

@Composable
fun EmissionsScreen(
    navController: NavController,
    viewModel: EmissionsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AISTopBar(
                title = "Emissions & Readiness",
                subtitle = "OBD-II readiness monitors",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { viewModel.loadEmissionsStatus() }) {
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
                                color = TextSecondary)
                        }
                    }
                }

                state.emissionsStatus?.let { status ->
                    // Inspection readiness hero card
                    InspectionReadinessCard(status)

                    // Monitor progress
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Readiness Monitors",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary, fontWeight = FontWeight.SemiBold)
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
    val ready = status.isReadyForInspection
    val bgColor = if (ready) Color(0xFF001A10) else Color(0xFF1A0D00)
    val accentColor = if (ready) StatusGood else StatusWarning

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
                        if (ready) "INSPECTION READY" else "NOT READY",
                        style = MaterialTheme.typography.headlineSmall,
                        color = accentColor,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        MILChip(status.milOn)
                        Text(
                            "${status.dtcCount} DTC${if (status.dtcCount != 1) "s" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (status.dtcCount > 0) StatusWarning else StatusGood
                        )
                    }
                }
                Icon(
                    if (ready) Icons.Default.VerifiedUser else Icons.Default.GppBad,
                    null,
                    tint = accentColor,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
}

@Composable
private fun MILChip(milOn: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(if (milOn) StatusCritical else StatusGood)
        )
        Text(
            "MIL ${if (milOn) "ON" else "OFF"}",
            style = MaterialTheme.typography.labelSmall,
            color = if (milOn) StatusCritical else StatusGood,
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
                Color(0xFF001A10) else CardBackground
        ),
        border = BorderStroke(
            1.dp,
            if (monitor.isComplete) StatusGood.copy(alpha = 0.25f) else DividerColor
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
                color = if (monitor.isComplete) TextPrimary else TextSecondary
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (monitor.isComplete) "Complete" else "Incomplete",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (monitor.isComplete) StatusGood else TextDim,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    if (monitor.isComplete) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    null,
                    tint = if (monitor.isComplete) StatusGood else BorderColor,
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
                    color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${incompleteMonitors.size} monitor${if (incompleteMonitors.size != 1) "s" else ""} need " +
                            "a complete drive cycle: ${incompleteMonitors.take(4).joinToString { it.name }}. " +
                            "Drive at various speeds with several stop/start cycles to complete them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
