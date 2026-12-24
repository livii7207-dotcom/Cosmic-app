package com.ais.vehiclediagnostics.presentation.screen.security

import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.security.KeyType
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import com.ais.vehiclediagnostics.domain.model.IgnitionState
import com.ais.vehiclediagnostics.domain.model.ImmobilizerState
import com.ais.vehiclediagnostics.domain.model.KeyPinState
import com.ais.vehiclediagnostics.domain.model.KeyRecognitionState
import com.ais.vehiclediagnostics.domain.model.SecurityIndicatorState
import com.ais.vehiclediagnostics.domain.model.StartAuthorizationState
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.components.ModuleStatusRow
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import com.ais.vehiclediagnostics.presentation.components.pressClickable

/**
 * Dedicated pages for the three Program-a-Key service rows that used to
 * be greyed-out dead ends (or a dialog): Immobilizer Handshake, Clear
 * Immobilizer Faults and Reset Anti-Theft State.
 *
 * No simulations anywhere (Liv, 2026-12-15). Debug builds unlock
 * all three rows so nothing is a dead end, but without an adapter
 * each page explains the function and what can be done without
 * OBD2. With an adapter the real function runs. Release builds
 * keep the real gates: handshake reads the car, and the two service
 * actions need a Full-tier adapter.
 */

// ── Immobilizer Handshake ────────────────────────────────────────────

@Composable
fun ImmobilizerHandshakeScreen(
    navController: NavController,
    viewModel: SecurityViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val status = state.securityStatus

    ModuleScaffold(
        title = "Immobilizer Handshake",
        subtitle = when {
            state.isLoading -> "Reading…"
            status?.isSupported == true -> status.statusSummary
            else -> "Not read yet"
        },
        onBack = { navController.cardBack() },
        onAskOrion = { navController.cardNavigate("assistant") },
        orionHint = "Ask ORION about the handshake…"
    ) {
        Spacer(Modifier.height(10.dp))
        if (!state.adapterConnected) {
            DebugBanner(
                "No adapter connected, so there's no handshake to read yet — " +
                    "Cosmic doesn't simulate readings. Without OBD2 you can " +
                    "still check: does the security light flash with the key in? " +
                    "Does the spare key work? Is the fob battery fresh? Ask " +
                    "ORION and it'll walk through the symptoms with you."
            )
            Spacer(Modifier.height(12.dp))
        }
        when {
            state.isLoading && status == null -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = CosmicTokens.AccentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Reading security status…",
                        color = CosmicTokens.TextSecondary, fontSize = 14.sp
                    )
                }
            }
            status == null || !status.isSupported -> {
                InfoCard(
                    "Security status not supported on this car / adapter. " +
                        "A Full-tier adapter (e.g. OBDLink MX+) and a UDS-compatible " +
                        "vehicle are required to read the handshake."
                )
                Spacer(Modifier.height(12.dp))
                ServiceButton("Connect adapter") { navController.cardNavigate("connection") }
            }
            else -> {
                ModuleStatusRow(
                    title = "Immobilizer",
                    detail = when (status.immobilizerState) {
                        ImmobilizerState.ACTIVE -> "Active — start is blocked"
                        ImmobilizerState.INACTIVE -> "Inactive"
                        ImmobilizerState.UNKNOWN -> "Unknown"
                        ImmobilizerState.NOT_SUPPORTED -> "Not supported"
                    },
                    color = if (status.immobilizerState == ImmobilizerState.ACTIVE)
                        CosmicTokens.Amber else CosmicTokens.Green
                )
                Spacer(Modifier.height(10.dp))
                ModuleStatusRow(
                    title = "Key Recognition",
                    detail = when (status.keyRecognition) {
                        KeyRecognitionState.RECOGNIZED -> "This key is recognized"
                        KeyRecognitionState.NOT_RECOGNIZED -> "Key not recognized"
                        KeyRecognitionState.LEARNING_MODE -> "Learning mode"
                        KeyRecognitionState.UNKNOWN -> "Unknown"
                    },
                    color = when (status.keyRecognition) {
                        KeyRecognitionState.RECOGNIZED -> CosmicTokens.Green
                        KeyRecognitionState.NOT_RECOGNIZED -> CosmicTokens.Red
                        else -> CosmicTokens.Amber
                    }
                )
                Spacer(Modifier.height(10.dp))
                ModuleStatusRow(
                    title = "Start Authorization",
                    detail = when (status.startAuthorization) {
                        StartAuthorizationState.ALLOWED -> "Start allowed"
                        StartAuthorizationState.INHIBITED -> "Start inhibited"
                        StartAuthorizationState.UNKNOWN -> "Unknown"
                    },
                    color = when (status.startAuthorization) {
                        StartAuthorizationState.ALLOWED -> CosmicTokens.Green
                        StartAuthorizationState.INHIBITED -> CosmicTokens.Red
                        else -> CosmicTokens.Amber
                    }
                )
                Spacer(Modifier.height(10.dp))
                ModuleStatusRow(
                    title = "Ignition",
                    detail = when (status.ignitionState) {
                        IgnitionState.OFF -> "OFF"
                        IgnitionState.ACCESSORY -> "ACC (Accessory)"
                        IgnitionState.ON -> "ON / RUN"
                        IgnitionState.START -> "START (Cranking)"
                        IgnitionState.UNKNOWN -> "Unknown"
                    },
                    color = CosmicTokens.AccentCyan
                )
                Spacer(Modifier.height(10.dp))
                ModuleStatusRow(
                    title = "Key in Cylinder",
                    detail = when (status.keyPinState) {
                        KeyPinState.PRESENT -> "Key present"
                        KeyPinState.NOT_PRESENT -> "No key detected"
                        KeyPinState.UNKNOWN -> "Unknown"
                    },
                    color = CosmicTokens.AccentCyan
                )
                Spacer(Modifier.height(10.dp))
                ModuleStatusRow(
                    title = "Security Indicator",
                    detail = when (status.securityIndicator) {
                        SecurityIndicatorState.OFF -> "Off"
                        SecurityIndicatorState.ON_SOLID -> "Solid on"
                        SecurityIndicatorState.FLASHING_SLOW -> "Flashing (slow)"
                        SecurityIndicatorState.FLASHING_FAST -> "Flashing (fast)"
                        SecurityIndicatorState.UNKNOWN -> "Unknown"
                    },
                    color = CosmicTokens.AccentCyan
                )
                Spacer(Modifier.height(10.dp))
                ModuleStatusRow(
                    title = "Key Type",
                    detail = when (state.keyType) {
                        KeyType.TRANSPONDER -> "Transponder key"
                        KeyType.PUSH_START -> "Push-to-start smart fob"
                        KeyType.UNKNOWN -> "Unknown"
                    },
                    color = CosmicTokens.AccentCyan
                )
                Spacer(Modifier.height(10.dp))
                ModuleStatusRow(
                    title = "Security Fault Codes",
                    detail = if (status.immoDTCs.isEmpty()) "None read"
                    else status.immoDTCs.joinToString(", "),
                    color = if (status.immoDTCs.isEmpty()) CosmicTokens.Green
                    else CosmicTokens.Amber,
                    onClick = if (status.immoDTCs.isNotEmpty()) {
                        { navController.cardNavigate("clearimmofaults") }
                    } else null
                )
                if (state.aiExplanation.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    InfoCard(state.aiExplanation)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        ServiceButton(
            label = if (state.isLoading) "Reading…" else "Refresh reading",
            enabled = !state.isLoading
        ) { viewModel.loadSecurityStatus() }
        Spacer(Modifier.height(20.dp))
    }
}

// ── Clear Immobilizer Faults ─────────────────────────────────────────

@Composable
fun ClearImmobilizerFaultsScreen(
    navController: NavController,
    viewModel: SecurityViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isFullTier = state.adapterCapability.tier == AdapterTier.FULL
    val unlocked = isFullTier || state.debugBuild

    ModuleScaffold(
        title = "Clear Immobilizer Faults",
        subtitle = when {
            state.adapterConnected -> "Adapter connected — runs for real"
            state.debugBuild -> "Connect adapter to run for real"
            else -> "Stored immobilizer faults"
        },
        onBack = { navController.cardBack() },
        onAskOrion = { navController.cardNavigate("assistant") },
        orionHint = "Ask ORION about immobilizer faults…"
    ) {
        Spacer(Modifier.height(10.dp))
        InfoCard(
            "Clears stored immobilizer fault codes and resets the security " +
                "module fault state. This is a diagnostic fault reset — it does " +
                "not program keys and does not bypass the immobilizer. The " +
                "vehicle must be accessible with the ignition on."
        )
        Spacer(Modifier.height(12.dp))
        if (!state.adapterConnected) {
            DebugBanner(
                "No adapter connected, so Clear Codes can't run yet — no " +
                    "simulation. Without OBD2: check the fob battery, try the " +
                    "spare key, note the security-light pattern, and ask ORION " +
                    "what it means. Connect your adapter and Clear Codes runs " +
                    "the real function on the car."
            )
            Spacer(Modifier.height(12.dp))
        }
        PreconditionRow(
            label = "Adapter",
            value = when {
                isFullTier -> "Full-tier — ${state.adapterCapability.adapterName}"
                state.adapterConnected ->
                    "Connected — ${state.adapterCapability.adapterName} (Full-tier needed)"
                state.debugBuild -> "Not connected (needs Full-tier, e.g. OBDLink MX+)"
                else -> "Needs Full-tier adapter (e.g. OBDLink MX+)"
            },
            ok = unlocked
        )
        PreconditionRow(
            label = "Vehicle VIN",
            value = state.scannedVin.ifBlank {
                state.vehicleInfo.vin.ifBlank { "Not scanned yet" }
            },
            ok = state.scannedVin.isNotBlank() || state.vehicleInfo.vin.isNotBlank()
        )
        PreconditionRow(
            label = "Ignition",
            value = when (state.securityStatus?.ignitionState) {
                IgnitionState.ON, IgnitionState.START -> "ON"
                IgnitionState.ACCESSORY -> "ACC — turn to ON"
                IgnitionState.OFF -> "OFF — turn ignition on"
                else -> "Unknown — connect adapter to read"
            },
            ok = state.securityStatus?.ignitionState == IgnitionState.ON
        )
        Spacer(Modifier.height(16.dp))
        if (state.isClearing) {
            RunningRow(state.serviceStep ?: "Working…")
            Spacer(Modifier.height(12.dp))
        }
        state.clearImmoResult?.let { result ->
            ServiceResultBanner(result.success, result.message)
            Spacer(Modifier.height(12.dp))
        }
        ServiceButton(
            label = if (state.isClearing) "Clearing…" else "Clear Codes",
            enabled = unlocked && !state.isClearing
        ) { viewModel.clearImmobilizerFaults() }
        if (!unlocked) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Connect a Full-tier adapter to enable this in a release build.",
                color = CosmicTokens.TextTertiary, fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

// ── Reset Anti-Theft State ───────────────────────────────────────────

@Composable
fun ResetAntiTheftScreen(
    navController: NavController,
    viewModel: SecurityViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isFullTier = state.adapterCapability.tier == AdapterTier.FULL
    val unlocked = isFullTier || state.debugBuild
    val warnings = state.confirmationWarnings

    ModuleScaffold(
        title = "Reset Anti-Theft State",
        subtitle = when {
            state.adapterConnected -> "Adapter connected — runs for real"
            state.debugBuild -> "Connect adapter to run for real"
            else -> "Anti-theft reset routine"
        },
        onBack = { navController.cardBack() },
        onAskOrion = { navController.cardNavigate("assistant") },
        orionHint = "Ask ORION about anti-theft reset…"
    ) {
        Spacer(Modifier.height(10.dp))
        InfoCard(
            "Runs the anti-theft reset routine and clears security-related " +
                "fault codes, then verifies start authorization. It does not " +
                "erase registered keys. Cycle the ignition after completion " +
                "and re-check the vehicle before driving."
        )
        Spacer(Modifier.height(12.dp))
        if (!state.adapterConnected) {
            DebugBanner(
                "No adapter connected, so the reset can't run yet — no " +
                    "simulation. Without OBD2: try the spare key, check the " +
                    "fob battery, and ask ORION to walk through the security-" +
                    "light pattern. Connect your adapter and Reset Theft " +
                    "State runs the real function."
            )
            Spacer(Modifier.height(12.dp))
        }
        PreconditionRow(
            label = "Adapter",
            value = when {
                isFullTier -> "Full-tier — ${state.adapterCapability.adapterName}"
                state.debugBuild -> "Not connected (needs Full-tier, e.g. OBDLink MX+)"
                else -> "Needs Full-tier adapter (e.g. OBDLink MX+)"
            },
            ok = unlocked
        )
        PreconditionRow(
            label = "Vehicle VIN",
            value = state.scannedVin.ifBlank {
                state.vehicleInfo.vin.ifBlank { "Not scanned yet" }
            },
            ok = state.scannedVin.isNotBlank() || state.vehicleInfo.vin.isNotBlank()
        )
        Spacer(Modifier.height(16.dp))

        if (warnings != null) {
            // Mandatory workflow warnings, inline on the page: nothing
            // runs until the technician confirms here.
            Text(
                "Before the anti-theft reset — read this",
                color = CosmicTokens.Amber, fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            warnings.forEach { warning ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Icon(
                        Icons.Default.WarningAmber, contentDescription = null,
                        tint = CosmicTokens.Amber, modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        warning, color = CosmicTokens.TextSecondary, fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            ServiceButton(
                label = "I understand — Reset Theft State",
                enabled = !state.isClearing
            ) { viewModel.confirmAntiTheftReset() }
            Spacer(Modifier.height(10.dp))
            ServiceButton(label = "Cancel", enabled = !state.isClearing, secondary = true) {
                viewModel.dismissConfirmation()
            }
        } else {
            if (state.isClearing) {
                RunningRow(state.serviceStep ?: "Working…")
                Spacer(Modifier.height(12.dp))
            }
            state.clearAntiTheftResult?.let { result ->
                ServiceResultBanner(result.success, result.message)
                Spacer(Modifier.height(12.dp))
            }
            ServiceButton(
                label = if (state.isClearing) "Working…" else "Reset Theft State",
                enabled = unlocked && !state.isClearing
            ) { viewModel.clearAntiTheft() }
            if (!unlocked) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Connect a Full-tier adapter to enable this in a release build.",
                    color = CosmicTokens.TextTertiary, fontSize = 12.sp
                )
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}


// ── Read Key Code (PIN/SKC) ──────────────────────────────────────────

@Composable
fun ReadKeyCodeScreen(
    navController: NavController,
    viewModel: SecurityViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val result = state.keyCodeResult

    // Read-only, so start the read as soon as the page opens — tapping
    // the row should actually do the function, not land on a dead page.
    LaunchedEffect(Unit) {
        if (state.keyCodeResult == null && !state.isReadingKeyCode) {
            viewModel.readKeyCode()
        }
    }

    ModuleScaffold(
        title = "Read Key Code (PIN/SKC)",
        subtitle = if (!state.adapterConnected) "Connect adapter — no sample codes"
        else "Read-only · UDS adapter",
        onBack = { navController.cardBack() },
        onAskOrion = { navController.cardNavigate("assistant") },
        orionHint = "Ask ORION about key codes…"
    ) {
        Spacer(Modifier.height(10.dp))
        InfoCard(
            "Reads the vehicle's transponder key code (PIN/SKC) over UDS. " +
                "This is read-only — nothing is written to the car. The code " +
                "is what a programmer needs before a new key can be learned; " +
                "keep it private, anyone with it and the car can make a key."
        )
        Spacer(Modifier.height(12.dp))
        if (!state.adapterConnected) {
            DebugBanner(
                "No adapter connected. Cosmic never shows a sample PIN — " +
                    "a code only appears if it's really read from your car " +
                    "on a validated profile. Without OBD2, ORION can explain " +
                    "what a key code is, whether your car likely exposes one, " +
                    "and what a locksmith would need."
            )
            Spacer(Modifier.height(12.dp))
        }
        PreconditionRow(
            label = "Adapter",
            value = when {
                state.adapterCapability.supportsUds ->
                    "UDS — ${state.adapterCapability.adapterName}"
                state.debugBuild -> "Not connected (needs a UDS adapter)"
                else -> "Needs a UDS-capable adapter"
            },
            ok = state.adapterCapability.supportsUds
        )
        PreconditionRow(
            label = "Vehicle VIN",
            value = state.scannedVin.ifBlank {
                state.vehicleInfo.vin.ifBlank { "Not scanned yet" }
            },
            ok = state.scannedVin.isNotBlank() || state.vehicleInfo.vin.isNotBlank()
        )
        PreconditionRow(
            label = "Ignition",
            value = when (state.securityStatus?.ignitionState) {
                IgnitionState.ON, IgnitionState.START -> "ON"
                IgnitionState.ACCESSORY -> "ACC — turn to ON"
                IgnitionState.OFF -> "OFF — turn ignition on"
                else -> "Unknown — connect adapter to read"
            },
            ok = state.securityStatus?.ignitionState == IgnitionState.ON
        )
        Spacer(Modifier.height(16.dp))

        if (state.isReadingKeyCode) {
            RunningRow(state.serviceStep ?: "Reading key code…")
            Spacer(Modifier.height(12.dp))
        }

        if (result != null && !state.isReadingKeyCode) {
            if (result.rawHex != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CosmicTokens.SmokedGlass)
                        .border(
                            1.dp, CosmicTokens.AccentCyan.copy(alpha = 0.5f),
                            RoundedCornerShape(16.dp)
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.VpnKey, contentDescription = null,
                        tint = CosmicTokens.AccentCyan, modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "PIN / KEY CODE",
                            color = CosmicTokens.TextSecondary, fontSize = 11.sp
                        )
                        Text(
                            result.pinCode ?: result.rawHex,
                            color = CosmicTokens.AccentCyan, fontSize = 26.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 3.sp
                        )
                        Text(
                            "Raw: ${result.rawHex}",
                            color = CosmicTokens.TextTertiary, fontSize = 11.sp
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                ServiceResultBanner(true, result.message)
                Spacer(Modifier.height(12.dp))
                ServiceButton(label = "Copy code", secondary = true) {
                    clipboard.setText(AnnotatedString(result.pinCode ?: result.rawHex))
                }
                Spacer(Modifier.height(10.dp))
            } else {
                ServiceResultBanner(false, result.message)
                Spacer(Modifier.height(12.dp))
            }
        }

        ServiceButton(
            label = when {
                state.isReadingKeyCode -> "Reading…"
                result != null -> "Read again"
                state.debugBuild -> "Read key code"
                else -> "Read key code"
            },
            enabled = !state.isReadingKeyCode
        ) { viewModel.readKeyCode() }
        Spacer(Modifier.height(20.dp))
    }
}

// ── Shared pieces ────────────────────────────────────────────────────

@Composable
private fun DebugBanner(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.AccentCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(CosmicTokens.AccentCyan)
        )
        Spacer(Modifier.width(10.dp))
        Text(text, color = CosmicTokens.TextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun InfoCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(text, color = CosmicTokens.TextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun PreconditionRow(label: String, value: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (ok) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
            contentDescription = null,
            tint = if (ok) CosmicTokens.Green else CosmicTokens.Amber,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            label, color = CosmicTokens.TextPrimary, fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.width(96.dp)
        )
        Text(value, color = CosmicTokens.TextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun RunningRow(step: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            color = CosmicTokens.AccentCyan, modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(step, color = CosmicTokens.TextSecondary, fontSize = 14.sp)
    }
}

@Composable
private fun ServiceResultBanner(success: Boolean, message: String) {
    val color = if (success) CosmicTokens.Green else CosmicTokens.Red
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (success) Icons.Default.CheckCircle else Icons.Default.Error,
            contentDescription = null, tint = color, modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(message, color = color, fontSize = 13.sp)
    }
}

@Composable
private fun ServiceButton(
    label: String,
    enabled: Boolean = true,
    secondary: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(50))
            .background(
                when {
                    !enabled -> CosmicTokens.SmokedGlass
                    secondary -> CosmicTokens.SmokedGlass
                    else -> CosmicTokens.AccentCyan
                }
            )
            .border(
                1.dp,
                if (secondary || !enabled) CosmicTokens.CardBorder
                else CosmicTokens.AccentCyan,
                RoundedCornerShape(50)
            )
            .then(if (enabled) Modifier.pressClickable(onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (label.startsWith("Refresh")) {
            Icon(
                Icons.Default.Refresh, contentDescription = null,
                tint = if (enabled) Color(0xFF0B0E14) else CosmicTokens.TextTertiary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            label,
            color = when {
                !enabled -> CosmicTokens.TextTertiary
                secondary -> CosmicTokens.TextPrimary
                else -> Color(0xFF0B0E14)
            },
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
