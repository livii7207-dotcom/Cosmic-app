package com.ais.vehiclediagnostics.presentation.screen.security

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.security.HondaKeyGuide
import com.ais.vehiclediagnostics.data.security.KeyType
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import com.ais.vehiclediagnostics.domain.model.IgnitionState
import com.ais.vehiclediagnostics.domain.model.ImmobilizerState
import com.ais.vehiclediagnostics.domain.model.KeyCodeResult
import com.ais.vehiclediagnostics.domain.model.KeyPinState
import com.ais.vehiclediagnostics.domain.model.KeyRecognitionState
import com.ais.vehiclediagnostics.domain.model.SecurityIndicatorState
import com.ais.vehiclediagnostics.domain.model.SecurityStatus
import com.ais.vehiclediagnostics.domain.model.StartAuthorizationState
import com.ais.vehiclediagnostics.presentation.components.AdapterTierCard
import com.ais.vehiclediagnostics.presentation.components.BlankKeyGuidanceCard
import com.ais.vehiclediagnostics.presentation.components.ErrorBanner
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.components.ModuleStatusRow
import com.ais.vehiclediagnostics.presentation.components.rememberPressScaleModifier
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens

/**
 * Program a Key — Liv's mockup: one big fob, two status rows, one
 * clear start button. Minimal words on the surface; every honest
 * detail that used to be a paragraph on this screen (coverage,
 * Honda guide, one-time start, tile descriptions, DTCs, AI read)
 * lives behind the info / handshake taps, not deleted. All gates
 * stay where they were: coverage, payment, security wait and the
 * Full-tier fault-reset gate are enforced in the pay-per-key flow
 * and below exactly as before.
 */
@Composable
fun SecurityScreen(
    navController: NavController,
    viewModel: SecurityViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showImmoDialog by remember { mutableStateOf(false) }
    var showAntiTheftDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showHandshakeDialog by remember { mutableStateOf(false) }
    val isFullTier = state.adapterCapability.tier == AdapterTier.FULL
    val status = state.securityStatus

    // Short vehicle / connection line under the title.
    val vehicleName = state.vehicleInfo.displayName
    val subtitle = when {
        vehicleName != "Unknown Vehicle" -> vehicleName
        state.detectedOem != VehicleOem.GENERIC -> state.detectedOem.displayName
        state.scannedVin.isNotBlank() -> "VIN ${state.scannedVin.takeLast(6)}"
        else -> "Connect adapter or scan VIN"
    }

    // Honest coverage, one short line (full text behind the info tap).
    // Diagnostics work on any 1996+ car; OBD key programming is
    // listed but unvalidated for every brand (no proven profile).
    val modelYear = state.modelYear
    val coverageListed =
        state.seedKeySupport == OemSeedKeyCalculator.SeedKeySupport.LISTED_UNVALIDATED &&
            (modelYear == null || modelYear < 2020)
    val coverageLine = when {
        modelYear != null && modelYear >= 2020 ->
            "This $modelYear: check by VIN — may need a locksmith/dealer"
        coverageListed -> "Listed, unvalidated — OBD programming not proven yet; try Add a Key Yourself"
        else -> "Check by VIN — may need a locksmith/dealer"
    }
    val coverageColor = CosmicTokens.Amber

    // Immobilizer handshake — short detail, semantic colour.
    val (handshakeDetail, handshakeColor) = when {
        state.isLoading -> "Reading…" to CosmicTokens.AccentCyan
        status == null -> "Not read yet" to CosmicTokens.TextTertiary
        !status.isSupported -> "Not supported on this car / adapter" to CosmicTokens.TextTertiary
        status.startAuthorization == StartAuthorizationState.INHIBITED ->
            "Start inhibited" to CosmicTokens.Red
        status.keyRecognition == KeyRecognitionState.NOT_RECOGNIZED ->
            "Key not recognized" to CosmicTokens.Red
        status.immobilizerState == ImmobilizerState.ACTIVE ->
            "Immobilizer active" to CosmicTokens.Amber
        status.keyRecognition == KeyRecognitionState.LEARNING_MODE ->
            "Learning mode" to CosmicTokens.Amber
        status.canStart -> "Start allowed" to CosmicTokens.Green
        else -> "Status unknown" to CosmicTokens.TextTertiary
    }

    // Paired keys — the car does not report a count to this app, so
    // never invent one. Only what was actually read, plus the vault.
    val (pairedDetail, pairedColor) = when {
        status?.keyRecognition == KeyRecognitionState.RECOGNIZED ->
            "This key recognized · total unknown" to CosmicTokens.Green
        status?.keyRecognition == KeyRecognitionState.LEARNING_MODE ->
            "Learning mode · total unknown" to CosmicTokens.Amber
        else -> "Total unknown — see saved keys" to CosmicTokens.AccentCyan
    }

    ModuleScaffold(
        title = "Program a Key",
        subtitle = subtitle,
        onBack = { navController.popBackStack() },
        onAskOrion = { navController.navigate("assistant") },
        orionHint = "Ask ORION about keys…"
    ) {
        Spacer(Modifier.height(10.dp))
        KeyFobHero(ledColor = handshakeColor)

        // Coverage one-liner + info (full honesty text) + refresh.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(coverageColor)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                coverageLine,
                color = CosmicTokens.TextSecondary,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showInfoDialog = true }, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Default.Info, contentDescription = "Key coverage details",
                    tint = CosmicTokens.TextSecondary, modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = { viewModel.loadSecurityStatus() },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.Refresh, contentDescription = "Refresh",
                    tint = CosmicTokens.TextSecondary, modifier = Modifier.size(19.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        state.error?.let { error ->
            ErrorBanner(message = error, onRetry = { viewModel.loadSecurityStatus() })
            Spacer(Modifier.height(12.dp))
        }

        ModuleStatusRow(
            title = "Immobilizer Handshake",
            detail = handshakeDetail,
            color = handshakeColor,
            onClick = { showHandshakeDialog = true }
        )
        Spacer(Modifier.height(10.dp))
        ModuleStatusRow(
            title = "Paired Keys",
            detail = pairedDetail,
            color = pairedColor,
            onClick = { navController.navigate("keyvault") }
        )
        Spacer(Modifier.height(18.dp))

        // Clear start action — the existing pay-per-key flow, with its
        // coverage check, payment gate and security wait untouched.
        val haptics = LocalHapticFeedback.current
        val pressSource = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .then(rememberPressScaleModifier(pressSource))
                .clip(RoundedCornerShape(50))
                .background(CosmicTokens.AccentGradient)
                .clickable(interactionSource = pressSource, indication = null) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    navController.navigate("payperkey")
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.VpnKey, contentDescription = null,
                tint = Color(0xFF0B0E14), modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Program a key — $19.99",
                color = Color(0xFF0B0E14),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(12.dp))

        // Manufacturer-published onboard procedures: the car learns
        // the key itself, no adapter, guided steps + timers. Kept
        // clearly separate from OBD enrollment above, which is not
        // yet proven on a real car.
        ModuleStatusRow(
            title = "Add a Key Yourself",
            detail = "No adapter — GM · Ford · Chrysler · Mazda guides",
            color = CosmicTokens.Green,
            onClick = { navController.navigate("onboardkey") }
        )
        Spacer(Modifier.height(12.dp))
        AdapterTierCard(capability = state.adapterCapability)
        Spacer(Modifier.height(12.dp))
        BlankKeyGuidanceCard(oem = state.detectedOem)
        Spacer(Modifier.height(18.dp))

        ModuleStatusRow(
            title = "Vehicle VIN",
            detail = if (state.scannedVin.isNotBlank()) state.scannedVin
            else "Not scanned — tap to scan",
            color = if (state.scannedVin.isNotBlank()) CosmicTokens.Green
            else CosmicTokens.AccentCyan,
            onClick = { navController.navigate("vinscan") }
        )

        // ── Service actions (existing functions, same gates) ──────────
        Spacer(Modifier.height(22.dp))
        Text(
            "SERVICE",
            color = CosmicTokens.TextTertiary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.5.sp
        )
        Spacer(Modifier.height(10.dp))

        val faultResetDetail = when {
            state.isClearing -> "Working…"
            !isFullTier -> "Needs Full-tier adapter (e.g. OBDLink MX+)"
            else -> "Stored immobilizer faults"
        }
        ModuleStatusRow(
            title = "Clear Immobilizer Faults",
            detail = faultResetDetail,
            color = if (isFullTier) CosmicTokens.Amber else CosmicTokens.TextTertiary,
            onClick = if (isFullTier && !state.isClearing) {
                { showImmoDialog = true }
            } else null
        )
        state.clearImmoResult?.let { result ->
            Spacer(Modifier.height(10.dp))
            ResultBanner(result.success, result.message)
        }
        Spacer(Modifier.height(10.dp))
        ModuleStatusRow(
            title = "Reset Anti-Theft State",
            detail = if (state.isClearing) "Working…" else faultResetDetail
                .replace("Stored immobilizer faults", "Anti-theft reset routine"),
            color = if (isFullTier) CosmicTokens.Amber else CosmicTokens.TextTertiary,
            onClick = if (isFullTier && !state.isClearing) {
                { showAntiTheftDialog = true }
            } else null
        )
        state.clearAntiTheftResult?.let { result ->
            Spacer(Modifier.height(10.dp))
            ResultBanner(result.success, result.message)
        }
        Spacer(Modifier.height(10.dp))
        ModuleStatusRow(
            title = "Check Module Alignment",
            detail = if (state.isCheckingAlignment) "Checking…" else "Read-only check",
            color = CosmicTokens.AccentCyan,
            onClick = if (!state.isCheckingAlignment) {
                { viewModel.checkAlignment() }
            } else null
        )
        state.alignmentResult?.let { result ->
            Spacer(Modifier.height(10.dp))
            ResultBanner(result.startsWith("Modules aligned"), result)
        }
        Spacer(Modifier.height(10.dp))
        ModuleStatusRow(
            title = "Read Key Code (PIN/SKC)",
            detail = if (state.isReadingKeyCode) "Reading…" else "Read-only · UDS adapter",
            color = CosmicTokens.AccentCyan,
            onClick = if (!state.isReadingKeyCode) {
                { viewModel.readKeyCode() }
            } else null
        )
        state.keyCodeResult?.let { kc ->
            Spacer(Modifier.height(10.dp))
            KeyCodeResultCard(kc)
        }
        Spacer(Modifier.height(20.dp))
    }

    if (showInfoDialog) {
        KeyInfoDialog(
            detectedOem = state.detectedOem,
            modelYear = state.modelYear,
            scannedVin = state.scannedVin,
            onDismiss = { showInfoDialog = false }
        )
    }
    if (showHandshakeDialog) {
        HandshakeDialog(
            status = status,
            keyType = state.keyType,
            aiExplanation = state.aiExplanation,
            isAiLoading = state.isAiLoading,
            onDismiss = { showHandshakeDialog = false }
        )
    }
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

/**
 * Large realistic fob (~200dp): glossy tapered body, chrome edge,
 * lock / unlock / trunk buttons, key ring, concentric pairing
 * rings behind. The LED takes the handshake's semantic colour.
 * Drawn with Canvas — no external images, works offline.
 */
@Composable
private fun KeyFobHero(ledColor: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(212.dp)
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val centre = Offset(cx, cy)

        // Concentric pairing rings.
        val ringColors = listOf(
            CosmicTokens.AccentViolet.copy(alpha = 0.55f),
            CosmicTokens.AccentCyan.copy(alpha = 0.35f),
            Color.White.copy(alpha = 0.10f)
        )
        listOf(0.30f, 0.40f, 0.50f).forEachIndexed { i, f ->
            drawCircle(
                color = ringColors[i],
                radius = size.height * f,
                center = centre,
                style = Stroke(width = if (i == 0) 2.dp.toPx() else 1.2.dp.toPx())
            )
        }
        // Pairing arc + orbiting dot on the inner ring.
        drawArc(
            brush = Brush.sweepGradient(
                listOf(CosmicTokens.AccentViolet, CosmicTokens.AccentCyan, CosmicTokens.AccentViolet)
            ),
            startAngle = -70f, sweepAngle = 130f, useCenter = false,
            topLeft = Offset(cx - size.height * 0.30f, cy - size.height * 0.30f),
            size = Size(size.height * 0.60f, size.height * 0.60f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        val dotCentre = Offset(cx + size.height * 0.255f, cy - size.height * 0.16f)
        drawCircle(CosmicTokens.AccentCyan.copy(alpha = 0.25f), 9.dp.toPx(), dotCentre)
        drawCircle(CosmicTokens.AccentCyan, 3.5.dp.toPx(), dotCentre)

        // Soft shadow under the fob.
        drawOval(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(cx - 34.dp.toPx(), cy + 78.dp.toPx()),
            size = Size(68.dp.toPx(), 14.dp.toPx())
        )

        // Fob body geometry: tapered, wider at the top.
        val fw = 86.dp.toPx()
        val fh = 168.dp.toPx()
        val fx = cx - fw / 2f
        val fy = cy - fh / 2f + 6.dp.toPx()
        val body = Path().apply {
            moveTo(fx + fw * 0.22f, fy)
            cubicTo(
                fx + fw * 0.05f, fy + fh * 0.02f,
                fx, fy + fh * 0.10f,
                fx + fw * 0.02f, fy + fh * 0.24f
            )
            cubicTo(
                fx + fw * 0.05f, fy + fh * 0.55f,
                fx + fw * 0.10f, fy + fh * 0.82f,
                fx + fw * 0.24f, fy + fh * 0.95f
            )
            cubicTo(
                fx + fw * 0.34f, fy + fh * 1.01f,
                fx + fw * 0.66f, fy + fh * 1.01f,
                fx + fw * 0.76f, fy + fh * 0.95f
            )
            cubicTo(
                fx + fw * 0.90f, fy + fh * 0.82f,
                fx + fw * 0.95f, fy + fh * 0.55f,
                fx + fw * 0.98f, fy + fh * 0.24f
            )
            cubicTo(
                fx + fw, fy + fh * 0.10f,
                fx + fw * 0.95f, fy + fh * 0.02f,
                fx + fw * 0.78f, fy
            )
            cubicTo(
                fx + fw * 0.64f, fy - fh * 0.02f,
                fx + fw * 0.36f, fy - fh * 0.02f,
                fx + fw * 0.22f, fy
            )
            close()
        }

        // Key ring loop above the body (behind it).
        drawCircle(
            brush = Brush.linearGradient(
                listOf(Color(0xFFF2F4F8), Color(0xFF8A93A3), Color(0xFFE8ECF2))
            ),
            radius = 17.dp.toPx(),
            center = Offset(cx, fy - 10.dp.toPx()),
            style = Stroke(width = 4.dp.toPx())
        )

        // Glossy body fill.
        drawPath(
            body,
            brush = Brush.verticalGradient(
                listOf(Color(0xFF343B4A), Color(0xFF161A24), Color(0xFF090B10)),
                startY = fy, endY = fy + fh
            )
        )
        // Chrome edge + inner hairline.
        drawPath(
            body,
            brush = Brush.linearGradient(
                listOf(
                    Color(0xFFF5F7FA), Color(0xFF7E8798),
                    Color(0xFFE9EDF4), Color(0xFF5C6472)
                ),
                start = Offset(fx, fy), end = Offset(fx + fw, fy + fh)
            ),
            style = Stroke(width = 2.6.dp.toPx())
        )
        clipPath(body) {
            // Diagonal gloss sweep.
            rotate(-24f, centre) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.13f),
                            Color.Transparent
                        ),
                        startX = cx - fw * 0.55f, endX = cx + fw * 0.05f
                    ),
                    topLeft = Offset(cx - fw * 0.55f, fy - fh * 0.2f),
                    size = Size(fw * 0.6f, fh * 1.4f)
                )
            }
            // Left-edge highlight.
            drawLine(
                Color.White.copy(alpha = 0.28f),
                Offset(fx + fw * 0.07f, fy + fh * 0.16f),
                Offset(fx + fw * 0.13f, fy + fh * 0.78f),
                strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round
            )
        }

        // LED — semantic handshake colour.
        drawCircle(ledColor.copy(alpha = 0.28f), 7.dp.toPx(), Offset(cx, fy + fh * 0.085f))
        drawCircle(ledColor, 3.dp.toPx(), Offset(cx, fy + fh * 0.085f))

        // Three recessed buttons with chrome hairlines and glyphs.
        val glyphStroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        for (i in 0..2) {
            val bw = fw * 0.62f
            val bh = fh * 0.185f
            val bx = cx - bw / 2f
            val by = fy + fh * (0.155f + i * 0.225f)
            val corner = CornerRadius(bh * 0.34f, bh * 0.34f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF272E3D), Color(0xFF11151F)),
                    startY = by, endY = by + bh
                ),
                topLeft = Offset(bx, by), size = Size(bw, bh), cornerRadius = corner
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    listOf(Color(0xFFD8DEE8), Color(0xFF6B7382)),
                    start = Offset(bx, by), end = Offset(bx + bw, by + bh)
                ),
                topLeft = Offset(bx, by), size = Size(bw, bh), cornerRadius = corner,
                style = Stroke(width = 1.1.dp.toPx())
            )
            // Button top gloss.
            drawLine(
                Color.White.copy(alpha = 0.22f),
                Offset(bx + bw * 0.16f, by + 2.5.dp.toPx()),
                Offset(bx + bw * 0.84f, by + 2.5.dp.toPx()),
                strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round
            )
            val gx = cx
            val gy = by + bh / 2f
            val glyph = Color(0xFFE8ECF4)
            when (i) {
                0, 1 -> {
                    // Padlock; unlock (i = 1) shackle sits open.
                    val open = if (i == 1) -fh * 0.018f else 0f
                    drawArc(
                        glyph, 180f, 180f, false,
                        Offset(gx - fw * 0.115f, gy - fh * 0.052f + open),
                        Size(fw * 0.23f, fh * 0.075f), style = glyphStroke
                    )
                    drawRoundRect(
                        glyph,
                        Offset(gx - fw * 0.14f, gy - fh * 0.012f),
                        Size(fw * 0.28f, fh * 0.068f),
                        CornerRadius(3.dp.toPx(), 3.dp.toPx()), style = glyphStroke
                    )
                    drawCircle(glyph, 2.2.dp.toPx(), Offset(gx, gy + fh * 0.022f))
                }
                else -> {
                    // Trunk: car silhouette.
                    val car = Path().apply {
                        moveTo(gx - fw * 0.21f, gy + fh * 0.030f)
                        lineTo(gx - fw * 0.14f, gy - fh * 0.012f)
                        lineTo(gx - fw * 0.06f, gy - fh * 0.042f)
                        lineTo(gx + fw * 0.09f, gy - fh * 0.042f)
                        lineTo(gx + fw * 0.18f, gy - fh * 0.008f)
                        lineTo(gx + fw * 0.23f, gy + fh * 0.030f)
                    }
                    drawPath(car, glyph, style = glyphStroke)
                    drawCircle(glyph, 2.6.dp.toPx(), Offset(gx - fw * 0.12f, gy + fh * 0.042f), style = glyphStroke)
                    drawCircle(glyph, 2.6.dp.toPx(), Offset(gx + fw * 0.13f, gy + fh * 0.042f), style = glyphStroke)
                }
            }
        }

        // Small chrome badge dot near the base.
        drawCircle(
            brush = Brush.linearGradient(listOf(Color(0xFFF2F4F8), Color(0xFF8A93A3))),
            radius = 3.2.dp.toPx(),
            center = Offset(cx, fy + fh * 0.905f)
        )
    }
}

/**
 * Full honesty text behind the info tap: coverage paragraphs (same
 * wording as KeyCoverageCard), the Honda guide, one-time start, and
 * what the service actions do. Nothing here was deleted in the
 * restyle — it moved off the surface.
 */
@Composable
private fun KeyInfoDialog(
    detectedOem: VehicleOem,
    modelYear: Int?,
    scannedVin: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141826),
        title = {
            Text(
                "Which cars can it program a key for?",
                color = CosmicTokens.TextPrimary, fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                InfoText(
                    "Diagnostics work on any 1996+ car (OBD-II). Key programming " +
                        "is in development for older cars — mostly pre-2018 — for GM, Ford, " +
                        "Stellantis (Chrysler / Dodge / Ram / Jeep), Toyota / Lexus, " +
                        "VW / Audi, and BMW / Mini."
                )
                InfoText(
                    "Mazda support is coming. Honda needs a credentialed " +
                        "locksmith (Cosmic identifies your key type), and " +
                        "Mercedes keys use specialist infrared hardware. For " +
                        "2020+ cars and other brands, check by VIN — you may " +
                        "need a locksmith or dealer."
                )
                if (detectedOem == VehicleOem.HONDA) {
                    val guide = HondaKeyGuide.guideForModelYear(modelYear)
                    InfoHeading("Your Honda key")
                    InfoText(guide.chipEra)
                    InfoText(guide.blankGuidance)
                    InfoText(guide.addKeyNote)
                    InfoText(guide.allKeysLostNote)
                }
                InfoHeading("One-Time Start")
                when {
                    scannedVin.isBlank() -> InfoText(
                        "Scan your VIN first — the app needs to know the vehicle before " +
                            "it can show one-time start options."
                    )
                    detectedOem == VehicleOem.HONDA -> {
                        InfoText(
                            "This VIN is a Honda / Acura. The app does not have a verified " +
                                "Honda brake-pedal one-time start code procedure yet, so it " +
                                "cannot show a code for this vehicle — never enter a guessed code."
                        )
                        InfoText(
                            "There is no app trick that starts a Honda without a registered " +
                                "key — a diagnostic keep-alive cannot substitute for the " +
                                "transponder handshake. A credentialed locksmith can program " +
                                "a key; bring every key you want to keep working."
                        )
                        InfoText(
                            "To add the brake-pedal code entry, the verified procedure for " +
                                "this model and year is still needed."
                        )
                    }
                    else -> InfoText(
                        "This VIN is a ${detectedOem.displayName}, so the Honda one-time " +
                            "start flow doesn't apply to this vehicle."
                    )
                }
                InfoHeading("Service actions")
                InfoText(
                    "Fault reset clears stored immobilizer faults and anti-theft " +
                        "status. It requires a Full-tier adapter and does not bypass " +
                        "security systems. Module alignment is a read-only check — it " +
                        "never changes the car. Reading the key code reads the PIN/SKC " +
                        "stored in the ECU used for key programming; it is read-only " +
                        "and requires a UDS-capable adapter. This screen is a " +
                        "diagnostic read — informational only."
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = CosmicTokens.AccentTint, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun InfoHeading(text: String) {
    Spacer(Modifier.height(14.dp))
    Text(
        text, color = CosmicTokens.TextPrimary,
        fontSize = 14.sp, fontWeight = FontWeight.SemiBold
    )
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun InfoText(text: String) {
    Text(text, color = CosmicTokens.TextSecondary, fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
}

/** Every security reading, behind the handshake row tap. */
@Composable
private fun HandshakeDialog(
    status: SecurityStatus?,
    keyType: KeyType,
    aiExplanation: String,
    isAiLoading: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141826),
        title = {
            Text(
                "Immobilizer Handshake",
                color = CosmicTokens.TextPrimary, fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                when {
                    status == null -> InfoText("Not read yet — connect the adapter and refresh.")
                    !status.isSupported -> InfoText(
                        "Security status not supported. This vehicle or adapter does " +
                            "not support security module diagnostics. A Full-tier " +
                            "adapter and UDS-compatible vehicle are required."
                    )
                    else -> {
                        InfoText(status.statusSummary)
                        DetailRow(
                            "Immobilizer", when (status.immobilizerState) {
                                ImmobilizerState.ACTIVE -> "Active"
                                ImmobilizerState.INACTIVE -> "Inactive"
                                ImmobilizerState.UNKNOWN -> "Unknown"
                                ImmobilizerState.NOT_SUPPORTED -> "Not Supported"
                            },
                            "Controls whether engine start is permitted"
                        )
                        DetailRow(
                            "Key Recognition", when (status.keyRecognition) {
                                KeyRecognitionState.RECOGNIZED -> "Recognized"
                                KeyRecognitionState.NOT_RECOGNIZED -> "Not Recognized"
                                KeyRecognitionState.LEARNING_MODE -> "Learning Mode"
                                KeyRecognitionState.UNKNOWN -> "Unknown"
                            },
                            "Whether the transponder key is being read"
                        )
                        DetailRow(
                            "Start Authorization", when (status.startAuthorization) {
                                StartAuthorizationState.ALLOWED -> "Allowed"
                                StartAuthorizationState.INHIBITED -> "Inhibited"
                                StartAuthorizationState.UNKNOWN -> "Unknown"
                            },
                            "Whether the ECU is allowing engine start"
                        )
                        DetailRow(
                            "Security Indicator", when (status.securityIndicator) {
                                SecurityIndicatorState.OFF -> "Off"
                                SecurityIndicatorState.ON_SOLID -> "Solid On"
                                SecurityIndicatorState.FLASHING_SLOW -> "Flashing (Slow)"
                                SecurityIndicatorState.FLASHING_FAST -> "Flashing (Fast)"
                                SecurityIndicatorState.UNKNOWN -> "Unknown"
                            },
                            "Dashboard security/theft-deterrent indicator state"
                        )
                        DetailRow(
                            "Ignition Pin", when (status.ignitionState) {
                                IgnitionState.OFF -> "OFF"
                                IgnitionState.ACCESSORY -> "ACC (Accessory)"
                                IgnitionState.ON -> "ON / RUN"
                                IgnitionState.START -> "START (Cranking)"
                                IgnitionState.UNKNOWN -> "Unknown"
                            },
                            "Ignition switch position read from BCM via CAN bus"
                        )
                        DetailRow(
                            "Key Pin", when (status.keyPinState) {
                                KeyPinState.PRESENT -> "Key Present"
                                KeyPinState.NOT_PRESENT -> "No Key"
                                KeyPinState.UNKNOWN -> "Unknown"
                            },
                            "Physical key-in-ignition cylinder switch (BCM)"
                        )
                        DetailRow(
                            "Key Type", when (keyType) {
                                KeyType.TRANSPONDER -> "Transponder key"
                                KeyType.PUSH_START -> "Push-to-start smart fob"
                                KeyType.UNKNOWN -> "Unknown"
                            },
                            "Detected from key pin + ignition: a push-start car has no key " +
                                "cylinder, so ignition can be on with no key in the switch. " +
                                "Pick the key type when programming — the picker wins over this guess."
                        )
                        if (status.immoDTCs.isNotEmpty()) {
                            InfoHeading("Security-Related DTCs")
                            status.immoDTCs.forEach { code -> InfoText("•  $code") }
                        }
                        InfoHeading("ORION read")
                        InfoText(
                            when {
                                isAiLoading -> "Reading…"
                                aiExplanation.isEmpty() ->
                                    "Tap refresh to get an AI analysis of your security status."
                                else -> aiExplanation
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = CosmicTokens.AccentTint, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String, description: String) {
    Spacer(Modifier.height(8.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            label, color = CosmicTokens.TextSecondary, fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            value, color = CosmicTokens.TextPrimary, fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
    Text(description, color = CosmicTokens.TextTertiary, fontSize = 11.sp)
}

@Composable
private fun ResultBanner(success: Boolean, message: String) {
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
private fun KeyCodeResultCard(result: KeyCodeResult) {
    val hasCode = result.rawHex != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(
                1.dp,
                if (hasCode) CosmicTokens.AccentCyan.copy(alpha = 0.5f)
                else CosmicTokens.CardBorder,
                RoundedCornerShape(14.dp)
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (hasCode) Icons.Default.VpnKey else Icons.Default.Info,
            contentDescription = null,
            tint = if (hasCode) CosmicTokens.AccentCyan else CosmicTokens.TextTertiary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (hasCode) {
                Text("PIN / Key Code", color = CosmicTokens.TextSecondary, fontSize = 11.sp)
                Text(
                    result.pinCode ?: result.rawHex ?: "",
                    color = CosmicTokens.AccentCyan,
                    fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
                )
                Text(
                    "Raw: ${result.rawHex}",
                    color = CosmicTokens.TextTertiary, fontSize = 11.sp
                )
            } else {
                Text(result.message, color = CosmicTokens.TextSecondary, fontSize = 13.sp)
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
        containerColor = Color(0xFF141826),
        title = { Text(title, color = CosmicTokens.TextPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = CosmicTokens.TextSecondary, fontSize = 14.sp) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CosmicTokens.Amber)
            ) { Text("Proceed", color = Color.Black, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CosmicTokens.TextSecondary)
            }
        }
    )
}
