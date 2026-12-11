package com.ais.vehiclediagnostics.presentation.screen.security

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.*
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.domain.model.*
import com.ais.vehiclediagnostics.presentation.components.*
import com.ais.vehiclediagnostics.presentation.theme.*

@Composable
fun SecurityScreen(
    navController: NavController,
    viewModel: SecurityViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    var showImmoDialog by remember { mutableStateOf(false) }
    var showAntiTheftDialog by remember { mutableStateOf(false) }
    val isFullTier = state.adapterCapability.tier == AdapterTier.FULL

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AISTopBar(
                title = "Security Status",
                subtitle = "Read-only monitoring",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { viewModel.loadSecurityStatus() }) {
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
                // Header with orb
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            "Anti-Theft & Immobilizer",
                            style = MaterialTheme.typography.headlineSmall,
                            color = CosmicColors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Diagnostic read — informational only",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        OemDetectionBadge(oem = state.detectedOem)
                    }
                    MiniOrb(state = if (state.isLoading) OrbState.THINKING else orbState, size = 36.dp)
                }

                // Honest key-programming support for the detected vehicle.
                // Diagnostics work on any 1996+ car, but key programming
                // only has real algorithms for six OEM groups on older
                // cars (mostly pre-2018). 2020+ cars and unvalidated
                // brands (Honda, Nissan, Hyundai/Kia, Mercedes, Tesla…)
                // are "check by VIN — may need a locksmith/dealer",
                // never a promise the app can program the key.
                val modelYear = state.modelYear
                val keyCoverageText = when {
                    modelYear != null && modelYear >= 2020 ->
                        "Key programming: check by VIN — this is a $modelYear " +
                            "and may need a locksmith/dealer"
                    state.seedKeySupport == OemSeedKeyCalculator.SeedKeySupport.SUPPORTED ->
                        "Key programming: supported for this brand (pre-2018 Level-1)"
                    else ->
                        "Key programming: check by VIN — may need a locksmith/dealer"
                }
                Text(
                    text = keyCoverageText,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        modelYear != null && modelYear >= 2020 -> StatusWarning
                        state.seedKeySupport == OemSeedKeyCalculator.SeedKeySupport.SUPPORTED -> StatusGood
                        else -> StatusWarning
                    }
                )

                KeyCoverageCard()

                // Scanned VIN + entry point to the camera scan
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (state.scannedVin.isNotBlank()) "Scanned VIN: ${state.scannedVin}" else "No VIN scanned yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.scannedVin.isNotBlank()) CosmicColors.textSecondary else CosmicColors.textDim,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { navController.navigate("vinscan") },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (state.scannedVin.isNotBlank()) "Change / rescan" else "Scan VIN",
                            color = AISBlue, fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Key vault: photos and notes for your keys, on this phone only.
                OutlinedButton(
                    onClick = { navController.navigate("keyvault") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AISBlue.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Default.VpnKey, null, tint = AISBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("My saved keys", color = AISBlue, fontWeight = FontWeight.SemiBold)
                }

                state.error?.let { error ->
                    ErrorBanner(message = error, onRetry = { viewModel.loadSecurityStatus() })
                }

                if (state.isLoading) {
                    AISCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LoadingSpinner(size = 24.dp)
                            Text("Reading security module...", style = MaterialTheme.typography.bodyMedium, color = CosmicColors.textSecondary)
                        }
                    }
                }

                state.securityStatus?.let { status ->
                    if (!status.isSupported) {
                        UnsupportedCard()
                    } else {
                        // Status overview card
                        SecurityOverviewCard(status)

                        // Individual status tiles
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SecurityStatusTile(
                                icon = Icons.Default.Lock,
                                label = "Immobilizer",
                                value = when (status.immobilizerState) {
                                    ImmobilizerState.ACTIVE -> "Active"
                                    ImmobilizerState.INACTIVE -> "Inactive"
                                    ImmobilizerState.UNKNOWN -> "Unknown"
                                    ImmobilizerState.NOT_SUPPORTED -> "Not Supported"
                                },
                                statusColor = when (status.immobilizerState) {
                                    ImmobilizerState.ACTIVE -> StatusWarning
                                    ImmobilizerState.INACTIVE -> StatusGood
                                    else -> StatusUnknown
                                },
                                description = "Controls whether engine start is permitted"
                            )
                            SecurityStatusTile(
                                icon = Icons.Default.Key,
                                label = "Key Recognition",
                                value = when (status.keyRecognition) {
                                    KeyRecognitionState.RECOGNIZED -> "Recognized"
                                    KeyRecognitionState.NOT_RECOGNIZED -> "Not Recognized"
                                    KeyRecognitionState.LEARNING_MODE -> "Learning Mode"
                                    KeyRecognitionState.UNKNOWN -> "Unknown"
                                },
                                statusColor = when (status.keyRecognition) {
                                    KeyRecognitionState.RECOGNIZED -> StatusGood
                                    KeyRecognitionState.NOT_RECOGNIZED -> StatusCritical
                                    KeyRecognitionState.LEARNING_MODE -> StatusWarning
                                    else -> StatusUnknown
                                },
                                description = "Whether the transponder key is being read"
                            )
                            SecurityStatusTile(
                                icon = if (status.canStart) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                label = "Start Authorization",
                                value = when (status.startAuthorization) {
                                    StartAuthorizationState.ALLOWED -> "Allowed"
                                    StartAuthorizationState.INHIBITED -> "Inhibited"
                                    StartAuthorizationState.UNKNOWN -> "Unknown"
                                },
                                statusColor = when (status.startAuthorization) {
                                    StartAuthorizationState.ALLOWED -> StatusGood
                                    StartAuthorizationState.INHIBITED -> StatusCritical
                                    else -> StatusUnknown
                                },
                                description = "Whether the ECU is allowing engine start"
                            )
                            SecurityStatusTile(
                                icon = Icons.Default.Lightbulb,
                                label = "Security Indicator",
                                value = when (status.securityIndicator) {
                                    SecurityIndicatorState.OFF -> "Off"
                                    SecurityIndicatorState.ON_SOLID -> "Solid On"
                                    SecurityIndicatorState.FLASHING_SLOW -> "Flashing (Slow)"
                                    SecurityIndicatorState.FLASHING_FAST -> "Flashing (Fast)"
                                    SecurityIndicatorState.UNKNOWN -> "Unknown"
                                },
                                statusColor = when (status.securityIndicator) {
                                    SecurityIndicatorState.OFF -> StatusGood
                                    SecurityIndicatorState.ON_SOLID -> StatusWarning
                                    SecurityIndicatorState.FLASHING_SLOW -> StatusWarning
                                    SecurityIndicatorState.FLASHING_FAST -> StatusCritical
                                    else -> StatusUnknown
                                },
                                description = "Dashboard security/theft-deterrent indicator state"
                            )
                            SecurityStatusTile(
                                icon = Icons.Default.PowerSettingsNew,
                                label = "Ignition Pin",
                                value = when (status.ignitionState) {
                                    IgnitionState.OFF -> "OFF"
                                    IgnitionState.ACCESSORY -> "ACC (Accessory)"
                                    IgnitionState.ON -> "ON / RUN"
                                    IgnitionState.START -> "START (Cranking)"
                                    IgnitionState.UNKNOWN -> "Unknown"
                                },
                                statusColor = when (status.ignitionState) {
                                    IgnitionState.ON, IgnitionState.START -> StatusGood
                                    IgnitionState.ACCESSORY -> StatusWarning
                                    IgnitionState.OFF -> StatusUnknown
                                    else -> StatusUnknown
                                },
                                description = "Ignition switch position read from BCM via CAN bus"
                            )
                            SecurityStatusTile(
                                icon = Icons.Default.VpnKey,
                                label = "Key Pin",
                                value = when (status.keyPinState) {
                                    KeyPinState.PRESENT -> "Key Present"
                                    KeyPinState.NOT_PRESENT -> "No Key"
                                    KeyPinState.UNKNOWN -> "Unknown"
                                },
                                statusColor = when (status.keyPinState) {
                                    KeyPinState.PRESENT -> StatusGood
                                    KeyPinState.NOT_PRESENT -> StatusWarning
                                    else -> StatusUnknown
                                },
                                description = "Physical key-in-ignition cylinder switch (BCM)"
                            )
                            SecurityStatusTile(
                                icon = Icons.Default.Key,
                                label = "Key Type",
                                value = when (state.keyType) {
                                    com.ais.vehiclediagnostics.data.security.KeyType.TRANSPONDER -> "Transponder key"
                                    com.ais.vehiclediagnostics.data.security.KeyType.PUSH_START -> "Push-to-start smart fob"
                                    com.ais.vehiclediagnostics.data.security.KeyType.UNKNOWN -> "Unknown"
                                },
                                statusColor = when (state.keyType) {
                                    com.ais.vehiclediagnostics.data.security.KeyType.UNKNOWN -> StatusUnknown
                                    else -> StatusGood
                                },
                                description = "Detected from key pin + ignition: a push-start car has no key cylinder, " +
                                    "so ignition can be on with no key in the switch. Pick the key type " +
                                    "when programming — the picker wins over this guess."
                            )
                        }

                        // Immobilizer DTCs
                        if (status.immoDTCs.isNotEmpty()) {
                            AISCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.BugReport, null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Security-Related DTCs",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CosmicColors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                status.immoDTCs.forEach { code ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("•", color = StatusWarning, style = MaterialTheme.typography.bodySmall)
                                        Text(code, style = MaterialTheme.typography.bodySmall,
                                            color = CosmicColors.textPrimary, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }

                        // AI Explanation
                        AIInsightCard(
                            text = if (state.aiExplanation.isEmpty() && !state.isAiLoading)
                                "Tap refresh to get an AI analysis of your security status."
                            else state.aiExplanation,
                            isLoading = state.isAiLoading
                        )

                        // Clear buttons — Full tier only
                        Text(
                            "Fault Reset",
                            style = MaterialTheme.typography.titleMedium,
                            color = CosmicColors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Clears stored immobilizer faults and anti-theft status. " +
                                    "Requires Full-tier adapter. Does not bypass security systems.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )

                        if (!isFullTier) {
                            AISCard {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Default.Lock, null, tint = CosmicColors.textDim, modifier = Modifier.size(16.dp))
                                    Text(
                                        "Full-tier adapter required (e.g. OBDLink MX+)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicColors.textDim
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { showImmoDialog = true },
                            enabled = isFullTier && !state.isClearing,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusWarningDim,
                                contentColor = StatusWarning,
                                disabledContainerColor = CosmicColors.surfaceVariant,
                                disabledContentColor = CosmicColors.textDim
                            ),
                            border = BorderStroke(1.dp, if (isFullTier) StatusWarning.copy(alpha = 0.5f) else CosmicColors.border)
                        ) {
                            Icon(Icons.Default.LockReset, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Clear Immobilizer Faults", fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = { showAntiTheftDialog = true },
                            enabled = isFullTier && !state.isClearing,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusWarning.copy(alpha = 0.12f),
                                contentColor = StatusWarning,
                                disabledContainerColor = CosmicColors.surfaceVariant,
                                disabledContentColor = CosmicColors.textDim
                            ),
                            border = BorderStroke(1.dp, if (isFullTier) StatusWarning.copy(alpha = 0.4f) else CosmicColors.border)
                        ) {
                            if (state.isClearing) {
                                LoadingSpinner(size = 16.dp, color = StatusWarning)
                                Spacer(Modifier.width(8.dp))
                            } else {
                                Icon(Icons.Default.Security, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Reset Anti-Theft State", fontWeight = FontWeight.SemiBold)
                        }

                        // Result messages
                        state.clearImmoResult?.let { result ->
                            ResultBanner(result.success, result.message)
                        }
                        state.clearAntiTheftResult?.let { result ->
                            ResultBanner(result.success, result.message)
                        }

                        // Module alignment check — read-only, never changes the car.
                        Button(
                            onClick = { viewModel.checkAlignment() },
                            enabled = !state.isCheckingAlignment,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AISBlue.copy(alpha = 0.10f),
                                contentColor = AISBlue,
                                disabledContainerColor = CosmicColors.surfaceVariant,
                                disabledContentColor = CosmicColors.textDim
                            ),
                            border = BorderStroke(1.dp, AISBlue.copy(alpha = 0.5f))
                        ) {
                            if (state.isCheckingAlignment) {
                                LoadingSpinner(size = 16.dp, color = AISBlue)
                                Spacer(Modifier.width(8.dp))
                                Text("Checking alignment...", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(Icons.Default.CompareArrows, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Check Module Alignment", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        state.alignmentResult?.let { result ->
                            ResultBanner(result.startsWith("Modules aligned"), result)
                        }

                        // Key Code reader
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Transponder Key Code",
                            style = MaterialTheme.typography.titleMedium,
                            color = CosmicColors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Reads the PIN/SKC stored in the ECU used for key programming. " +
                                    "Read-only — requires UDS-capable adapter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )
                        Button(
                            onClick = { viewModel.readKeyCode() },
                            enabled = !state.isReadingKeyCode,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AISBlue.copy(alpha = 0.10f),
                                contentColor = AISBlue,
                                disabledContainerColor = CosmicColors.surfaceVariant,
                                disabledContentColor = CosmicColors.textDim
                            ),
                            border = BorderStroke(1.dp, AISBlue.copy(alpha = 0.5f))
                        ) {
                            if (state.isReadingKeyCode) {
                                LoadingSpinner(size = 16.dp, color = AISBlue)
                                Spacer(Modifier.width(8.dp))
                                Text("Reading key code...", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(Icons.Default.VpnKey, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Read Key Code (PIN/SKC)", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        state.keyCodeResult?.let { kc ->
                            KeyCodeResultCard(kc)
                        }

                        Spacer(Modifier.height(8.dp))
                        // Primary action on this screen: expressive pill button.
                        // Spring press-scale + a small haptic tick on tap.
                        val haptics = LocalHapticFeedback.current
                        val programKeyPressSource = remember { MutableInteractionSource() }
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                navController.navigate("payperkey")
                            },
                            interactionSource = programKeyPressSource,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .then(rememberPressScaleModifier(programKeyPressSource)),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AISBlue,
                                contentColor = Color(0xFF0B0E14)
                            )
                        ) {
                            Icon(Icons.Default.VpnKey, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Program a key — \$19.99", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // One-Time Start — camera VIN scan result lands here.
                OneTimeStartCard(
                    scannedVin = state.scannedVin,
                    detectedOem = state.detectedOem,
                    onScanVin = { navController.navigate("vinscan") }
                )

                // Emergency Key Mode
                EmergencyKeyModeCard(
                    isActive = state.isEmergencyKeyActive,
                    onStart = { viewModel.startEmergencyKeyMode() },
                    onStop = { viewModel.stopEmergencyKeyMode() }
                )

                Spacer(Modifier.height(80.dp))
            }
        }
    }

    // Confirmation dialogs
    if (showImmoDialog) {
        ClearConfirmDialog(
            title = "Clear Immobilizer Faults",
            message = "This will clear stored immobilizer DTCs and reset the security module fault state. " +
                    "The vehicle must be accessible and the ignition on. Proceed?",
            onConfirm = { showImmoDialog = false; viewModel.clearImmobilizerFaults() },
            onDismiss = { showImmoDialog = false }
        )
    }
    if (showAntiTheftDialog) {
        ClearConfirmDialog(
            title = "Reset Anti-Theft State",
            message = "This will run the anti-theft reset routine via UDS and clear security-related fault codes. " +
                    "Cycle the ignition after completion. Proceed?",
            onConfirm = { showAntiTheftDialog = false; viewModel.clearAntiTheft() },
            onDismiss = { showAntiTheftDialog = false }
        )
    }
    // Orion workflow warnings: shown after the ViewModel builds the
    // anti-theft context. Nothing is reset until the user confirms here.
    state.confirmationWarnings?.let { warnings ->
        ClearConfirmDialog(
            title = "Before the anti-theft reset — read this",
            message = warnings.joinToString("\n\n"),
            onConfirm = { viewModel.confirmAntiTheftReset() },
            onDismiss = { viewModel.dismissConfirmation() }
        )
    }
}

@Composable
private fun SecurityOverviewCard(status: SecurityStatus) {
    val canStart = status.canStart
    val bgColor = if (canStart) StatusGood.copy(alpha = 0.10f)
    else StatusCritical.copy(alpha = 0.10f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(
                1.dp,
                if (canStart) StatusGood.copy(alpha = 0.3f) else StatusCritical.copy(alpha = 0.3f),
                RoundedCornerShape(20.dp)
            )
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(
                    if (canStart) "SYSTEM OK" else "ATTENTION REQUIRED",
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (canStart) StatusGood else StatusCritical,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    status.statusSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background((if (canStart) StatusGood else StatusCritical).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (canStart) Icons.Default.CheckCircle else Icons.Default.Warning,
                    null,
                    tint = if (canStart) StatusGood else StatusCritical,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun SecurityStatusTile(
    icon: ImageVector,
    label: String,
    value: String,
    statusColor: Color,
    description: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CosmicColors.card),
        border = BorderStroke(1.dp, CosmicColors.divider)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(statusColor.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = statusColor, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = CosmicColors.textSecondary)
                Text(value, style = MaterialTheme.typography.titleSmall, color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.labelSmall, color = CosmicColors.textDim)
            }
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
        }
    }
}

@Composable
private fun UnsupportedCard() {
    AISCard {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Icon(Icons.Default.Info, null, tint = CosmicColors.textDim, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(12.dp))
            Text("Security Status Not Supported", style = MaterialTheme.typography.titleMedium,
                color = CosmicColors.textSecondary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "This vehicle or adapter does not support security module diagnostics. " +
                        "A Full-tier adapter and UDS-compatible vehicle are required.",
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textDim,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun ResultBanner(success: Boolean, message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (success) StatusGoodDim else StatusCriticalDim)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            if (success) Icons.Default.CheckCircle else Icons.Default.Error,
            null,
            tint = if (success) StatusGood else StatusCritical,
            modifier = Modifier.size(18.dp)
        )
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = if (success) StatusGood else StatusCritical
        )
    }
}

@Composable
private fun KeyCodeResultCard(result: KeyCodeResult) {
    val hasCode = result.rawHex != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (hasCode) AISBlue.copy(alpha = 0.10f) else CosmicColors.surfaceVariant)
            .border(1.dp, if (hasCode) AISBlue.copy(alpha = 0.5f) else CosmicColors.divider, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            if (hasCode) Icons.Default.VpnKey else Icons.Default.Info,
            null,
            tint = if (hasCode) AISBlue else CosmicColors.textDim,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            if (hasCode) {
                Text("PIN / Key Code", style = MaterialTheme.typography.labelSmall, color = CosmicColors.textSecondary)
                Text(
                    result.pinCode ?: result.rawHex ?: "",
                    style = MaterialTheme.typography.titleMedium,
                    color = AISBlue,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text("Raw: ${result.rawHex}", style = MaterialTheme.typography.labelSmall, color = CosmicColors.textDim)
            } else {
                Text(result.message, style = MaterialTheme.typography.bodySmall, color = CosmicColors.textSecondary)
            }
        }
    }
}

@Composable
private fun OemDetectionBadge(oem: VehicleOem) {
    val (label, color) = when (oem) {
        VehicleOem.GENERIC -> "OEM: Detecting..." to CosmicColors.textDim
        else               -> "OEM: ${oem.displayName}" to AISBlue
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontFamily = RajdhaniFamily,
            fontSize = 11.sp,
            color = color,
            letterSpacing = 0.5.sp
        )
    }
}

/**
 * OneTimeStartCard: What the camera VIN scan unlocks for a one-time start.
 *
 * Honest by design — no code or procedure is shown unless it actually
 * exists in the app or is verified for the vehicle:
 * - No VIN scanned yet: prompt to scan.
 * - Honda detected: the app has NO verified Honda brake-pedal one-time
 *   start code procedure, so it shows no code and no steps. A guessed
 *   code could lock the car out. The working one-time start path today is
 *   Emergency Key Mode (TesterPresent keepalive, adapter connected).
 * - Other OEM: the Honda flow doesn't apply; Emergency Key Mode is the
 *   available one-time start option.
 */
@Composable
private fun OneTimeStartCard(
    scannedVin: String,
    detectedOem: VehicleOem,
    onScanVin: () -> Unit
) {
    AISCard(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AISBlue.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Key, null, tint = AISBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "One-Time Start",
                style = MaterialTheme.typography.titleSmall,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(8.dp))
        when {
            scannedVin.isBlank() -> {
                Text(
                    "Scan your VIN first — the app needs to know the vehicle before " +
                        "it can show one-time start options.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onScanVin,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Scan VIN", color = AISBlue, fontWeight = FontWeight.SemiBold)
                }
            }
            detectedOem == VehicleOem.HONDA -> {
                Text(
                    "This VIN is a Honda / Acura. The app does not have a verified " +
                        "Honda brake-pedal one-time start code procedure yet, so it " +
                        "cannot show a code for this vehicle — never enter a guessed code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "What works today: Emergency Key Mode below holds the immobilizer " +
                        "open with the OBD adapter connected (TesterPresent keepalive). " +
                        "Use that to start once without a working key.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "To add the brake-pedal code entry, the verified procedure for " +
                        "this model and year is still needed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textDim
                )
            }
            else -> {
                Text(
                    "This VIN is a ${detectedOem.displayName}, so the Honda one-time " +
                        "start flow doesn't apply. Emergency Key Mode below is the " +
                        "available one-time start option.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun EmergencyKeyModeCard(
    isActive: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "ekey_pulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 0.4f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pa"
    )

    val bgColor = if (isActive) StatusGood.copy(alpha = 0.10f)
    else CosmicColors.surfaceVariant

    val borderColor = if (isActive) StatusGood.copy(alpha = 0.5f) else CosmicColors.border

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Key, null, tint = if (isActive) StatusGood else CosmicColors.textDim, modifier = Modifier.size(18.dp))
                    Text(
                        "Emergency Key Mode",
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = if (isActive) StatusGood else CosmicColors.textPrimary,
                        letterSpacing = 0.5.sp
                    )
                }
                if (isActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(StatusGood.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(StatusGood.copy(alpha = pulseAlpha))
                        )
                        Text(
                            "KEY ACTIVE",
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            color = StatusGood,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            Text(
                "Sends TesterPresent (UDS 0x3E) keepalive every 1.5s to hold the immobilizer open. " +
                        "Useful for lost or failed transponder keys. OBD adapter must stay plugged in.",
                fontFamily = RajdhaniFamily,
                fontSize = 12.sp,
                color = CosmicColors.textDim,
                lineHeight = 17.sp
            )

            if (isActive) {
                Text(
                    "⚠ OBD adapter must remain connected",
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = StatusWarning.copy(alpha = pulseAlpha)
                )
            }

            Button(
                onClick = if (isActive) onStop else onStart,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isActive) StatusCriticalDim else StatusGood.copy(alpha = 0.12f),
                    contentColor = if (isActive) StatusCritical else StatusGood
                ),
                border = BorderStroke(1.dp, if (isActive) StatusCritical.copy(0.5f) else StatusGood.copy(0.4f))
            ) {
                Icon(
                    if (isActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                    null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (isActive) "Stop Emergency Key Mode" else "Start Emergency Key Mode",
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun ClearConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicColors.cardElevated,
        title = { Text(title, color = CosmicColors.textPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = CosmicColors.textSecondary, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = StatusWarning)
            ) { Text("Proceed", color = Color.Black, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = CosmicColors.textSecondary) }
        }
    )
}
