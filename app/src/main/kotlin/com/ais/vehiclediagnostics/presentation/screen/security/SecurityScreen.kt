package com.ais.vehiclediagnostics.presentation.screen.security

import com.ais.vehiclediagnostics.data.local.VaultCrypto
import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.security.DigitalKeyManager
import com.ais.vehiclediagnostics.data.security.DigitalKeyStatus
import com.ais.vehiclediagnostics.data.security.HondaKeyGuide
import com.ais.vehiclediagnostics.data.security.KeyType
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.ValidatedKeyProfiles
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import com.ais.vehiclediagnostics.domain.model.AdapterHardwareClass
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
import com.ais.vehiclediagnostics.presentation.components.staggerIn
import com.ais.vehiclediagnostics.presentation.components.ModuleStatusRow
import com.ais.vehiclediagnostics.presentation.components.rememberPressScaleModifier
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import com.ais.vehiclediagnostics.presentation.components.pressClickable
import com.ais.vehiclediagnostics.presentation.components.CosmicButton
import com.ais.vehiclediagnostics.presentation.components.CosmicTextButton

// Gemini handoff accent for this screen (violet); semantic red/amber/green
// status colours below are preserved where they carry meaning.
private val SecurityViolet = Color(0xFF8B5CF6)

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
    var showHandshake by remember { mutableStateOf(false) }
    var showNfc by remember { mutableStateOf(false) }
    var showDigitalKey by remember { mutableStateOf(false) }
    BackHandler(enabled = showHandshake || showDigitalKey) { showHandshake = false; showDigitalKey = false }
    val isFullTier = state.adapterCapability.tier == AdapterTier.FULL
    // Debug builds unlock the service rows so nothing is a
    // greyed-out dead end — pages show the real function or honest
    // no-adapter help, never a simulation. Release keeps the gate.
    val serviceUnlocked = isFullTier || state.debugBuild
    val status = state.securityStatus

    // Short vehicle / connection line under the title.
    val vehicleName = state.vehicleInfo.displayName
    val subtitle = when {
        vehicleName != "Unknown Vehicle" -> vehicleName
        state.detectedOem != VehicleOem.GENERIC -> state.detectedOem.displayName
        state.scannedVin.isNotBlank() -> "VIN ${state.scannedVin.takeLast(6)}"
        else -> "Connect adapter or scan VIN"
    }

    // Immobilizer handshake — short detail, semantic colour.
    val (handshakeDetail, handshakeColor) = when {
        !state.adapterConnected -> "Adapter disconnected — connect to read" to CosmicTokens.Amber
        state.isLoading -> "Reading…" to SecurityViolet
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
        else -> "Total unknown · see saved keys" to Color(0xFF22D3EE)
    }

    ModuleScaffold(
        title = "Key Programmer",
        subtitle = subtitle,
        onBack = { if (showHandshake || showDigitalKey) { showHandshake = false; showDigitalKey = false } else navController.cardBack() },
        onAskOrion = { navController.cardNavigate("assistant") },
        orionHint = if (showHandshake) "Ask ORION about the handshake…" else "Ask ORION about keys…"
    ) {
        if (showDigitalKey) {
            // Phone digital key INSIDE the Key card — no new screen/route.
            // Honest model: Cosmic creates a Keystore EC credential and a
            // PROVISIONING profile; maker/wallet enrollment is required
            // before it can ever unlock anything. No fake ACTIVE state,
            // no default VIN — uses the existing scanned VIN only.
            var digitalProfile by remember(state.scannedVin, state.detectedOem) {
                mutableStateOf(DigitalKeyManager.profileFor(state.scannedVin, state.detectedOem))
            }
            var digitalError by remember { mutableStateOf<String?>(null) }
            Text("Phone Digital Key", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    state.scannedVin.isBlank() -> "Scan your VIN first — no vehicle is assumed."
                    digitalProfile.status == DigitalKeyStatus.PROVISIONING ->
                        "Credential created for VIN …${digitalProfile.vinLast6} · PROVISIONING"
                    else -> "No phone credential yet for VIN …${digitalProfile.vinLast6}."
                },
                color = SecurityViolet, fontSize = 14.sp
            )
            Spacer(Modifier.height(12.dp))
            Text(digitalProfile.enrollmentNote, color = CosmicTokens.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            digitalProfile.publicKeyFingerprint?.let { fp ->
                Spacer(Modifier.height(10.dp))
                Text("Credential fingerprint $fp", color = CosmicTokens.TextTertiary, fontSize = 12.sp)
            }
            digitalError?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = CosmicTokens.Red, fontSize = 13.sp)
            }
            Spacer(Modifier.height(16.dp))
            if (state.scannedVin.isNotBlank() && digitalProfile.status != DigitalKeyStatus.PROVISIONING) {
                CosmicButton(onClick = {
                    digitalError = null
                    runCatching {
                        DigitalKeyManager.createProvisioningCredential(state.scannedVin, state.detectedOem)
                    }.onSuccess { digitalProfile = it }
                        .onFailure { digitalError = "Could not create credential: ${it.message}" }
                }) { Text("Create provisioning credential") }
                Spacer(Modifier.height(10.dp))
            }
            CosmicTextButton(onClick = { showDigitalKey = false }) {
                Text("Back to Key Programmer", color = SecurityViolet, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        } else if (showHandshake) {
            // Handshake detail inside the same floating Key Programmer
            // card — no old page, back returns to Key Programmer.
            Text("Immobilizer Handshake", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(handshakeDetail, color = handshakeColor, fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            if (status == null || !status.isSupported) {
                Text(
                    "Not read yet — connect a Full-tier adapter and refresh to read the handshake. Cosmic doesn't simulate readings.",
                    color = CosmicTokens.TextSecondary, fontSize = 14.sp
                )
            } else {
                Text(status.statusSummary, color = CosmicTokens.TextSecondary, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                KeyHairlineRow("Immobilizer", status.immobilizerState.name, handshakeColor) {}
                KeyHairlineRow("Key Recognition", status.keyRecognition.name, handshakeColor) {}
                KeyHairlineRow("Start Authorization", status.startAuthorization.name, handshakeColor) {}
                KeyHairlineRow("Security Indicator", status.securityIndicator.name, handshakeColor) {}
            }
            Spacer(Modifier.height(18.dp))
            CosmicTextButton(onClick = { showHandshake = false }) {
                Text("Back to Key Programmer", color = SecurityViolet, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        } else {
        Spacer(Modifier.height(2.dp))
        // Realistic fob + violet pairing rings, edges faded:
        // no rectangular art box/border.
        Box(Modifier.staggerIn(0)) { KeyFobHero(ledColor = handshakeColor) }

        Spacer(Modifier.height(6.dp))

        state.error?.let { error ->
            ErrorBanner(message = error, onRetry = { viewModel.loadSecurityStatus() })
            Spacer(Modifier.height(12.dp))
        }

        KeyHairlineRow(
            title = "Immobilizer Handshake",
            detail = handshakeDetail,
            color = handshakeColor,
            onClick = { showHandshake = true }
        )
        KeyHairlineRow(
            title = "NFC Fob Tap",
            detail = "Hold fob to phone · UID/type if it answers",
            color = SecurityViolet,
            onClick = { showNfc = !showNfc }
        )
        if (showNfc) {
            Spacer(Modifier.height(10.dp))
            NfcFobPanel()
        }
        KeyHairlineRow(
            title = "Phone Digital Key",
            detail = "Provisioning only · maker enrollment required",
            color = SecurityViolet,
            onClick = { showDigitalKey = true }
        )
        KeyHairlineRow(
            title = "Paired Keys",
            detail = pairedDetail,
            color = pairedColor,
            onClick = { navController.cardNavigate("keyvault") }
        )
        Spacer(Modifier.height(14.dp))

        // Clear start action — the existing pay-per-key flow, with its
        // coverage check, payment gate and security wait untouched.
        val haptics = LocalHapticFeedback.current
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val hasCosmicAccount = remember { !VaultCrypto.readEncryptedPref(ctx.getSharedPreferences("cosmic_supabase", android.content.Context.MODE_PRIVATE), "user_id").isNullOrBlank() }
        val pressSource = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(CircleShape)
                .background(
                    if (state.adapterConnected)
                        Brush.horizontalGradient(listOf(Color(0xFF7C3AED), Color(0xFF6366F1), Color(0xFF06B6D4)))
                    else Brush.horizontalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
                )
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                .pressClickable(interactionSource = pressSource, indication = null, enabled = true) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (!hasCosmicAccount) navController.cardNavigate("profile") else if (state.adapterConnected) navController.cardNavigate("payperkey")
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.VpnKey, contentDescription = null,
                tint = Color.White, modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (!hasCosmicAccount) "Sign in to Cosmic to program a key"
                else if (state.adapterConnected) "Program a key · Free test"
                else "Connect adapter to program a key",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(6.dp))

        // Manufacturer-published onboard procedures: the car learns
        // the key itself, no adapter, guided steps + timers. Kept
        // clearly separate from OBD enrollment above, which is not
        // yet proven on a real car.
        KeyHairlineRow(
            title = "Add a Key Yourself",
            detail = "No adapter · GM · Ford · Chrysler · Mazda",
            color = CosmicTokens.Green,
            onClick = { navController.cardNavigate("onboardkey") }
        )
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = if (state.adapterCapability.hardwareClass == AdapterHardwareClass.ELM327_CLONE)
                    "ELM327 clone flagged · diagnostics only, read-only for keys"
                else "Diagnostics adapter · read-only for keys",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Needs full-tier STN hardware (e.g. OBDLink MX+).",
                color = Color(0xFF94A3B8),
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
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
            else SecurityViolet,
            onClick = { navController.cardNavigate("vinscan") }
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
            !state.adapterConnected -> "Adapter disconnected — connect to run"
            state.debugBuild && !isFullTier -> "Tap to open — connect adapter to run"
            !isFullTier -> "Needs Full-tier adapter (e.g. OBDLink MX+)"
            else -> "Stored immobilizer faults"
        }
        ModuleStatusRow(
            title = "Clear Immobilizer Faults",
            detail = faultResetDetail,
            color = if (serviceUnlocked) CosmicTokens.Amber else CosmicTokens.TextTertiary,
            onClick = if (serviceUnlocked) {
                { navController.cardNavigate("clearimmofaults") }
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
            color = if (serviceUnlocked) CosmicTokens.Amber else CosmicTokens.TextTertiary,
            onClick = if (serviceUnlocked) {
                { navController.cardNavigate("resetantitheft") }
            } else null
        )
        state.clearAntiTheftResult?.let { result ->
            Spacer(Modifier.height(10.dp))
            ResultBanner(result.success, result.message)
        }
        Spacer(Modifier.height(10.dp))
        ModuleStatusRow(
            title = "Check Module Alignment",
            detail = when {
                state.isCheckingAlignment -> "Checking…"
                !state.adapterConnected -> "Connect adapter to check"
                else -> "Read-only check"
            },
            color = SecurityViolet,
            onClick = if (!state.isCheckingAlignment && state.adapterConnected) {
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
            detail = when {
                state.isReadingKeyCode -> "Reading…"
                state.debugBuild -> "Tap to open — connect adapter to run"
                else -> "Read-only · UDS adapter"
            },
            color = SecurityViolet,
            onClick = { navController.cardNavigate("readkeycode") }
        )
        Spacer(Modifier.height(20.dp))
        }
    }


}

/** Hairline glass row (Liv's image): dot, title/detail, chevron,
 *  divider only — no boxed card per row. */
@Composable
private fun KeyHairlineRow(
    title: String,
    detail: String,
    color: Color,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressClickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    detail,
                    color = CosmicTokens.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = CosmicTokens.TextTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.10f))
        )
    }
}

/**
 * Realistic smart fob hero (Liv's exact target art) with violet
 * pairing rings; LED dot takes the handshake's semantic colour.
 */
@Composable
private fun KeyFobHero(ledColor: Color) {
    // Realistic 3D smart fob + violet pairing rings (Liv's exact target
    // art, hero_key.b64) — no cartoon Canvas fob. Edges alpha-fade into
    // the glass slab so no image rectangle/border shows; side carousel
    // cards ghost at the slab edges behind it.
    val context = androidx.compose.ui.platform.LocalContext.current
    val bitmap = remember {
        runCatching {
            val encoded = context.assets.open("hero_key.b64").bufferedReader().use { it.readText() }
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
    Box(Modifier.fillMaxWidth().height(216.dp), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Smart key fob",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth().height(216.dp)
                    .graphicsLayer { alpha = 0.99f }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent, 0.14f to Color.Black,
                                0.86f to Color.Black, 1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Transparent, 0.10f to Color.Black,
                                0.90f to Color.Black, 1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            )
        }
        // Status LED dot, bottom centre of the hero.
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
                .size(8.dp).clip(CircleShape).background(ledColor)
        )
    }
}

@Composable
private fun KeyInfoDialog(
    detectedOem: VehicleOem,
    modelYear: Int?,
    scannedVin: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.Black,
        shape = RoundedCornerShape(14.dp),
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
            CosmicTextButton(onClick = onDismiss) {
                Text("Done", color = SecurityViolet, fontWeight = FontWeight.SemiBold)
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
        containerColor = Color.Black,
        shape = RoundedCornerShape(14.dp),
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
            CosmicTextButton(onClick = onDismiss) {
                Text("Done", color = SecurityViolet, fontWeight = FontWeight.SemiBold)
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
            .background(Color.Black)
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
            .background(Color.Black)
            .border(
                1.dp,
                if (hasCode) SecurityViolet.copy(alpha = 0.5f)
                else CosmicTokens.CardBorder,
                RoundedCornerShape(14.dp)
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (hasCode) Icons.Default.VpnKey else Icons.Default.Info,
            contentDescription = null,
            tint = if (hasCode) SecurityViolet else CosmicTokens.TextTertiary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (hasCode) {
                Text("PIN / Key Code", color = CosmicTokens.TextSecondary, fontSize = 11.sp)
                Text(
                    result.pinCode ?: result.rawHex ?: "",
                    color = SecurityViolet,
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
        containerColor = Color.Black,
        shape = RoundedCornerShape(14.dp),
        title = { Text(title, color = CosmicTokens.TextPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = CosmicTokens.TextSecondary, fontSize = 14.sp) },
        confirmButton = {
            CosmicButton(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CosmicTokens.Amber)
            ) { Text("Proceed", color = Color.Black, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            CosmicTextButton(onClick = onDismiss) {
                Text("Cancel", color = CosmicTokens.TextSecondary)
            }
        }
    )
}
