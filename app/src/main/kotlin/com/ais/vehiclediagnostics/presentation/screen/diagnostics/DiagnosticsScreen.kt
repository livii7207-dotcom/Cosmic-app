package com.ais.vehiclediagnostics.presentation.screen.diagnostics

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.ai.AIInsight
import com.ais.vehiclediagnostics.data.ai.InsightType
import com.ais.vehiclediagnostics.data.report.ShareHelper
import com.ais.vehiclediagnostics.domain.model.*
import com.ais.vehiclediagnostics.presentation.components.*
import com.ais.vehiclediagnostics.presentation.theme.*

@Composable
fun DiagnosticsScreen(
    navController: NavController,
    viewModel: DiagnosticsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    var showClearDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AISTopBar(
                title = "Full Scan",
                subtitle = state.scanResult?.let {
                    "${it.totalDTCs} code${if (it.totalDTCs != 1) "s" else ""} found"
                } ?: "Scanning vehicle...",
                onBackClick = { navController.popBackStack() },
                actions = {
                    if (!state.isScanning) {
                        IconButton(onClick = { viewModel.performScan() }) {
                            Icon(Icons.Default.Refresh, "Rescan", tint = AISBlue)
                        }
                    }
                }
            )

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                state.error?.let { error ->
                    item {
                        ErrorBanner(message = error, onRetry = { viewModel.performScan() })
                    }
                }

                // AI Orb + status
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                "Diagnostic Report",
                                style = MaterialTheme.typography.headlineSmall,
                                color = CosmicColors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (state.isScanning) "Scanning modules..." else "Scan complete",
                                style = MaterialTheme.typography.bodySmall,
                                color = CosmicColors.textSecondary
                            )
                        }
                        MiniOrb(
                            state = if (state.isScanning) OrbState.THINKING else orbState,
                            size = 36.dp
                        )
                    }
                }

                // Neon engine hero (concept art) — no car image until it
                // can match the car actually connected.
                item { EngineHero() }

                if (!state.isScanning) {
                    item {
                        GradientPrimaryButton(
                            onClick = { viewModel.performScan() },
                            modifier = Modifier.fillMaxWidth().height(54.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Run Full Scan", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Scanning progress
                if (state.isScanning) {
                    item {
                        AISCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                LoadingSpinner(size = 24.dp)
                                Column {
                                    Text(
                                        "Scanning vehicle modules...",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CosmicColors.textPrimary
                                    )
                                    Text(
                                        "Reading stored, pending, and permanent DTCs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicColors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Health summary card
                state.scanResult?.let { result ->
                    item {
                        HealthSummaryCard(result)
                    }

                    // Multi-ECU discovery (Orion_2.pdf): PCM/ECM, TCM, ABS,
                    // SRS, BCM — one standard read-only probe each.
                    item {
                        EcuDiscoveryCard(
                            discoveredEcus = state.discoveredEcus,
                            isDiscovering = state.isDiscovering,
                            discoveryError = state.discoveryError,
                            onDiscover = { viewModel.discoverEcus() }
                        )
                    }

                    // AI insights
                    if (state.aiInsights.isNotEmpty()) {
                        item {
                            Text(
                                "A.I. Analysis",
                                style = MaterialTheme.typography.titleMedium,
                                color = CosmicColors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        items(state.aiInsights.take(2)) { insight ->
                            InsightCard(insight)
                        }
                    }

                    // DTC tabs
                    item {
                        DTCTabRow(
                            selectedTab = state.selectedTab,
                            storedCount = result.storedDTCs.size,
                            pendingCount = result.pendingDTCs.size,
                            permanentCount = result.permanentDTCs.size,
                            onTabSelected = viewModel::selectTab
                        )
                    }

                    // DTC list
                    val dtcsToShow = when (state.selectedTab) {
                        DTCTabType.STORED -> result.storedDTCs
                        DTCTabType.PENDING -> result.pendingDTCs
                        DTCTabType.PERMANENT -> result.permanentDTCs
                    }

                    if (dtcsToShow.isEmpty()) {
                        // An empty tab means "no codes" only when that
                        // mode actually answered — otherwise say so.
                        val tabRead = when (state.selectedTab) {
                            DTCTabType.STORED -> result.storedDtcsRead
                            DTCTabType.PENDING -> result.pendingDtcsRead
                            DTCTabType.PERMANENT -> result.permanentDtcsRead
                        }
                        item {
                            EmptyStateView(
                                icon = if (tabRead) Icons.Default.CheckCircle else Icons.Default.Warning,
                                title = if (tabRead) "No ${state.selectedTab.label} Codes"
                                    else "Couldn't read ${state.selectedTab.label.lowercase()} codes",
                                subtitle = if (tabRead) "No ${state.selectedTab.label.lowercase()} DTCs found"
                                    else "The car didn't answer — try the scan again"
                            )
                        }
                    } else {
                        items(dtcsToShow, key = { it.code }) { dtc ->
                            DTCCard(dtc)
                        }
                    }

                    // Clear DTCs button (not for permanent)
                    if (result.storedDTCs.isNotEmpty() || result.pendingDTCs.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { showClearDialog = true },
                                enabled = !state.isClearing,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StatusCritical.copy(alpha = 0.12f),
                                    contentColor = StatusCritical
                                ),
                                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (state.isClearing) {
                                    LoadingSpinner(size = 16.dp, color = StatusCritical)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Icon(Icons.Default.DeleteForever, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Clear Stored & Pending DTCs", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    // Talk to a mechanic: shares a plain summary of this
                    // scan + a quote request. Nothing is sent by the app —
                    // the user picks who gets it in the share sheet.
                    // "Find repair shops" opens Maps; the app has no live
                    // shop data, so it never fakes a shop listing.
                    item {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                val summary = ShareHelper.mechanicSummary(
                                    vehicle = state.vehicleInfo,
                                    scan = result,
                                    batteryVolts = null,
                                    coolantTempC = null,
                                    incompleteReadiness = null
                                )
                                ShareHelper.shareText(context, "Share with a mechanic", summary)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AISBlue,
                                contentColor = Color(0xFF0B0E14)
                            )
                        ) {
                            Icon(Icons.Default.Chat, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Talk to a mechanic", fontWeight = FontWeight.Bold)
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { ShareHelper.openAutoRepairMaps(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, AISBlue.copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Default.Place, null, tint = AISBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Find repair shops near me", color = AISBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }

        // Success/Error snackbar area
        state.clearSuccess?.let { success ->
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp),
                containerColor = if (success) StatusGoodDim else StatusCriticalDim,
                contentColor = if (success) StatusGood else StatusCritical
            ) {
                Text(if (success) "DTCs cleared successfully" else "Failed to clear DTCs")
            }
        }
    }

    // Clear confirmation dialog
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = CosmicColors.cardElevated,
            title = {
                Text("Clear Fault Codes", color = CosmicColors.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "This will clear all stored and pending DTCs and turn off the Check Engine light. " +
                            "The codes will return if the underlying issue persists.",
                    color = CosmicColors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { showClearDialog = false; viewModel.clearDTCs() },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCritical)
                ) {
                    Text("Clear Codes", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = CosmicColors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun EcuDiscoveryCard(
    discoveredEcus: List<com.ais.vehiclediagnostics.data.obd.VehicleDiscovery.EcuDiscoveryResult>?,
    isDiscovering: Boolean,
    discoveryError: String?,
    onDiscover: () -> Unit
) {
    AISCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                "ECU Discovery",
                style = MaterialTheme.typography.titleMedium,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Probes each module (PCM/ECM, TCM, ABS, SRS, BCM) with one standard read-only query. " +
                        "\"No response\" means the module did not answer Mode 01 — it may still exist and answer UDS.",
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onDiscover,
                enabled = !isDiscovering,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AISBlue.copy(alpha = 0.5f))
            ) {
                if (isDiscovering) {
                    LoadingSpinner(size = 16.dp, color = AISBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("Discovering ECUs...", fontWeight = FontWeight.SemiBold, color = AISBlue)
                } else {
                    Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp), tint = AISBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("Discover ECUs", fontWeight = FontWeight.SemiBold, color = AISBlue)
                }
            }
            discoveryError?.let { error ->
                Spacer(Modifier.height(8.dp))
                Text(error, style = MaterialTheme.typography.bodySmall, color = StatusCritical)
            }
            discoveredEcus?.let { results ->
                Spacer(Modifier.height(12.dp))
                results.forEach { result ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                result.ecu.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CosmicColors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                result.ecu.id,
                                style = MaterialTheme.typography.bodySmall,
                                color = CosmicColors.textSecondary
                            )
                        }
                        Text(
                            if (result.responded) "Responded" else "No response",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (result.responded) StatusGood else CosmicColors.textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthSummaryCard(result: ScanResult) {
    val (healthColor, healthBg, healthText) = when (result.overallHealth) {
        VehicleHealthLevel.GOOD -> Triple(StatusGood, StatusGoodDim, "ALL CLEAR")
        VehicleHealthLevel.MONITOR -> Triple(AISBlue, AISBlue.copy(alpha = 0.12f), "MONITORING")
        VehicleHealthLevel.ATTENTION -> Triple(StatusWarning, StatusWarningDim, "ATTENTION")
        VehicleHealthLevel.CRITICAL -> Triple(StatusCritical, StatusCriticalDim, "CRITICAL")
        VehicleHealthLevel.UNKNOWN -> Triple(CosmicColors.textSecondary, CosmicColors.card, "NOT READ")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = healthBg),
        border = BorderStroke(1.dp, healthColor.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    healthText,
                    style = MaterialTheme.typography.headlineMedium,
                    color = healthColor,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (result.dtcsRead) {
                        InfoChip("${result.storedDTCs.size} Stored", healthColor)
                        InfoChip("${result.pendingDTCs.size} Pending", CosmicColors.textSecondary)
                    } else {
                        InfoChip("Codes not read", CosmicColors.textSecondary)
                    }
                    if (result.milOn == true) InfoChip("MIL ON", StatusWarning)
                    else if (result.milOn == null) InfoChip("MIL not read", CosmicColors.textSecondary)
                }
            }
            HealthIndicator(result.overallHealth, size = 40.dp)
        }
    }
}

@Composable
private fun InfoChip(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun InsightCard(insight: AIInsight) {
    val (borderColor, iconColor) = when (insight.type) {
        InsightType.CRITICAL -> StatusCritical to StatusCritical
        InsightType.WARNING -> StatusWarning to StatusWarning
        InsightType.SUCCESS -> StatusGood to StatusGood
        InsightType.PATTERN -> AISTeal to AISTeal
        InsightType.AI_ANALYSIS -> AISBlue to AISBlue
        InsightType.INFO -> CosmicColors.textSecondary to CosmicColors.textSecondary
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CosmicColors.card),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(iconColor)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    insight.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = iconColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                insight.message,
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textPrimary,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
private fun DTCTabRow(
    selectedTab: DTCTabType,
    storedCount: Int,
    pendingCount: Int,
    permanentCount: Int,
    onTabSelected: (DTCTabType) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CosmicColors.surfaceVariant),
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        listOf(
            DTCTabType.STORED to storedCount,
            DTCTabType.PENDING to pendingCount,
            DTCTabType.PERMANENT to permanentCount
        ).forEach { (tab, count) ->
            val isSelected = selectedTab == tab
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) CosmicColors.cardElevated else Color.Transparent)
                    .clickable { onTabSelected(tab) }
                    .padding(vertical = 10.dp, horizontal = 8.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) CosmicColors.textPrimary else CosmicColors.textSecondary,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                    if (count > 0) {
                        Text(
                            "$count",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) AISBlue else CosmicColors.textDim,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DTCCard(dtc: DTC) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CosmicColors.card),
        border = BorderStroke(
            1.dp,
            when (dtc.severity) {
                DTCSeverity.CRITICAL -> StatusCritical.copy(alpha = 0.4f)
                DTCSeverity.HIGH -> StatusWarning.copy(alpha = 0.3f)
                else -> CosmicColors.divider
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // System color indicator
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when (dtc.system) {
                                    DTCSystem.POWERTRAIN -> AISBlue.copy(alpha = 0.15f)
                                    DTCSystem.CHASSIS -> StatusWarning.copy(alpha = 0.15f)
                                    DTCSystem.BODY -> AISTeal.copy(alpha = 0.15f)
                                    DTCSystem.NETWORK -> StatusCritical.copy(alpha = 0.15f)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            dtc.system.prefix,
                            style = MaterialTheme.typography.titleMedium,
                            color = when (dtc.system) {
                                DTCSystem.POWERTRAIN -> AISBlue
                                DTCSystem.CHASSIS -> StatusWarning
                                DTCSystem.BODY -> AISTeal
                                DTCSystem.NETWORK -> StatusCritical
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        Text(
                            dtc.code,
                            style = MaterialTheme.typography.titleSmall,
                            color = CosmicColors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            dtc.system.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = CosmicColors.textSecondary
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SeverityChip(dtc.severity)
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        null,
                        tint = CosmicColors.textDim,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = CosmicColors.divider, modifier = Modifier.padding(bottom = 12.dp))
                    // Plain-English help: what it means, how urgent it is,
                    // and a rough cost range — from the code's own system
                    // only, never a made-up repair for a specific code.
                    val guide = DtcGuide.explain(dtc)
                    Text(
                        guide.plainEnglish,
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        guide.urgency,
                        style = MaterialTheme.typography.bodySmall,
                        color = when (guide.urgencyLevel) {
                            Urgency.HIGH -> StatusCritical
                            Urgency.MEDIUM -> StatusWarning
                            Urgency.LOW -> StatusGood
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        guide.costEstimate,
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary
                    )
                    if (dtc.description.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            dtc.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textPrimary
                        )
                    }
                    if (dtc.aiExplanation.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        AIInsightCard(text = dtc.aiExplanation)
                    }
                    if (dtc.possibleCauses.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Possible Causes",
                            style = MaterialTheme.typography.labelMedium,
                            color = CosmicColors.textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        dtc.possibleCauses.forEach { cause ->
                            Row(modifier = Modifier.padding(top = 4.dp)) {
                                Text("•  ", color = AISBlue, style = MaterialTheme.typography.bodySmall)
                                Text(cause, style = MaterialTheme.typography.bodySmall, color = CosmicColors.textPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}
