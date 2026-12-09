package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.local.VehicleProfile
import com.ais.vehiclediagnostics.domain.model.HealthScore
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.domain.model.ScanResult
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.ErrorBanner
import com.ais.vehiclediagnostics.presentation.components.Pressable
import com.ais.vehiclediagnostics.presentation.components.motionEnabled
import com.ais.vehiclediagnostics.presentation.components.orionSheenBrush
import com.ais.vehiclediagnostics.presentation.components.rememberAnimatedScore
import com.ais.vehiclediagnostics.presentation.components.staggeredEntrance
import com.ais.vehiclediagnostics.presentation.theme.*

// ── Home feed, reference layout ──────────────────────────────────────────────
//
// Matches the reference home Liv sent: COSMIC header with connection pill,
// ORION pill and avatar; an Ask ORION bar; one health card with the score
// ring and plain-English detail lines; then the four big cards in order —
// Scan My Car (primary, gradient), Program a Spare Key, Check a Car Before
// Buying, My Cars — then the smaller tools. No bottom nav, no car map, no
// car graphic at all: the health card is just the ring + status + detail
// lines. Every line on this screen comes from a real scan/reading; a value
// the car didn't report shows as "not read", never as a made-up number.
// The "Quick scan · 45s" chip is label copy from the reference — the scan
// takes as long as it takes, nothing in code promises 45 seconds.
//
// Scrolling is a single LazyColumn — no nested scrollables — so it stays
// smooth like a long Apple settings page.

@Composable
fun DashboardScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scan = uiState.scanResult
    val healthScore = uiState.healthScore

    // Home entrance: cards fade + slide up in a short staggered sequence
    // (see staggeredEntrance — whole sequence lands in under ~600ms).
    // Reduced motion skips it entirely. The flag flips true on the first
    // frame, so items already on screen never re-animate on scroll.
    val motionOn = motionEnabled()
    var entered by remember { mutableStateOf(false) }

    // Re-read the active car when coming back from My cars.
    LaunchedEffect(Unit) {
        viewModel.refreshActiveProfile()
        entered = true
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── Header: COSMIC, connection pill, ORION pill, avatar ─────────
        item {
            Box(Modifier.fillMaxWidth().staggeredEntrance(entered, 0, motionOn)) {
                HomeHeader(
                    isConnected = uiState.isConnected,
                    vehicleInfo = uiState.vehicleInfo,
                    onConnectionClick = { navController.navigate("connection") },
                    onOrionClick = { navController.navigate("assistant") },
                    onAvatarClick = { navController.navigate("settings") }
                )
            }
        }

        // ── Ask ORION bar — opens AI chat ───────────────────────────────
        item {
            Box(Modifier.fillMaxWidth().staggeredEntrance(entered, 1, motionOn)) {
                AskOrionBar(onClick = { navController.navigate("assistant") })
            }
        }

        // ── Honest error state (was silently swallowed before) ─────────
        uiState.error?.let { error ->
            item { ErrorBanner(message = error, onRetry = viewModel::refreshScan) }
        }

        // ── Health card: score ring + status + detail lines ────────────
        item {
            Box(Modifier.fillMaxWidth().staggeredEntrance(entered, 2, motionOn)) {
                HealthRingCard(
                    healthScore = healthScore,
                    scan = scan,
                    batteryVolts = uiState.liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value,
                    emissionsReady = uiState.emissionsStatus?.isReadyForInspection,
                    emissionsRead = uiState.emissionsStatus?.monitorsRead == true,
                    isLoading = uiState.isLoading
                )
            }
        }

        // ── Scan My Car — the primary action, gradient treatment ───────
        item {
            Box(Modifier.fillMaxWidth().staggeredEntrance(entered, 3, motionOn)) {
                PrimaryScanCard(
                    isConnected = uiState.isConnected,
                    onClick = {
                        navController.navigate(if (uiState.isConnected) "diagnostics" else "connection")
                    }
                )
            }
        }

        // ── Program a Spare Key ────────────────────────────────────────
        item {
            Box(Modifier.fillMaxWidth().staggeredEntrance(entered, 4, motionOn)) {
                HomeActionCard(
                    icon = Icons.Default.VpnKey,
                    title = "Program a Spare Key",
                    subtitle = "Add or program physical key or push-to-start fob",
                    chips = listOf("\$19.99 · No subscription"),
                    onClick = { navController.navigate("security") }
                )
            }
        }

        // ── Check a Car Before Buying ──────────────────────────────────
        item {
            Box(Modifier.fillMaxWidth().staggeredEntrance(entered, 5, motionOn)) {
                HomeActionCard(
                    icon = Icons.Default.FactCheck,
                    title = "Check a Car Before Buying",
                    subtitle = "Pre-purchase inspection, VIN history & red flags",
                    chips = listOf("Used-car check"),
                    onClick = { navController.navigate("prepurchase") }
                )
            }
        }

        // ── My Cars ────────────────────────────────────────────────────
        item {
            Box(Modifier.fillMaxWidth().staggeredEntrance(entered, 6, motionOn)) {
                MyCarsCard(
                    profiles = uiState.profiles,
                    onClick = { navController.navigate("vehicles") }
                )
            }
        }

        // ── More tools — smaller cards, two across ──────────────────────
        item {
            Text(
                "More",
                style = MaterialTheme.typography.titleMedium,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MiniActionCard(
                    icon = Icons.Default.Map,
                    title = "Trips",
                    onClick = { navController.navigate("trips") },
                    modifier = Modifier.weight(1f)
                )
                MiniActionCard(
                    icon = Icons.Default.Key,
                    title = "My saved keys",
                    onClick = { navController.navigate("keyvault") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MiniActionCard(
                    icon = Icons.Default.QrCodeScanner,
                    title = "Scan VIN",
                    onClick = { navController.navigate("vinscan") },
                    modifier = Modifier.weight(1f)
                )
                MiniActionCard(
                    icon = Icons.Default.Speed,
                    title = "Live data",
                    onClick = { navController.navigate("livedata") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MiniActionCard(
                    icon = Icons.Default.Eco,
                    title = "Emissions",
                    onClick = { navController.navigate("emissions") },
                    modifier = Modifier.weight(1f)
                )
                MiniActionCard(
                    icon = Icons.Default.Settings,
                    title = "Settings",
                    onClick = { navController.navigate("settings") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Breathing room at the end so the last card never sits
        // against the bottom edge.
        item { Spacer(Modifier.height(16.dp)) }
    }
}

// ── Header — COSMIC wordmark, connection pill, ORION pill, avatar ───────────

@Composable
private fun HomeHeader(
    isConnected: Boolean,
    vehicleInfo: VehicleInfo,
    onConnectionClick: () -> Unit,
    onOrionClick: () -> Unit,
    onAvatarClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "COSMIC",
                fontSize = 28.sp,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(6.dp))
            // Real connection state — the old hero always said "Connected".
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(CosmicColors.surfaceVariant)
                    .border(1.dp, CosmicColors.divider, RoundedCornerShape(20.dp))
                    .clickable(onClick = onConnectionClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isConnected) StatusGood else CosmicColors.textDim)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isConnected) {
                        "Connected · ${vehicleInfo.displayName}"
                    } else if (vehicleInfo.hasVin) {
                        "Not connected · ${vehicleInfo.displayName}"
                    } else {
                        "Not connected"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = CosmicColors.textSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // ORION pill — opens AI chat.
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(CosmicColors.surfaceVariant)
                .border(1.dp, CosmicColors.divider, RoundedCornerShape(20.dp))
                .clickable(onClick = onOrionClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = AISBlue,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "ORION",
                style = MaterialTheme.typography.labelMedium,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }

        Spacer(Modifier.width(10.dp))

        // Avatar placeholder — opens Settings. No user photo is stored in
        // the app, so this is a plain person icon, not a fake face.
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(CosmicColors.surfaceVariant)
                .border(1.dp, CosmicColors.divider, CircleShape)
                .clickable(onClick = onAvatarClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Person,
                contentDescription = "Settings",
                tint = CosmicColors.textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

// ── Ask ORION bar — tap anywhere to open AI chat ────────────────────────────
// The gradient border carries a very slow, subtle sheen (one pass every
// ~4.2s, same hues, only the bright centre drifts). Quiet on purpose —
// it never flashes. Reduced motion shows the static gradient instead.

@Composable
private fun AskOrionBar(onClick: () -> Unit) {
    val motionOn = motionEnabled()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val borderBrush = orionSheenBrush(widthPx, motionOn)
        Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CosmicColors.card)
                    .border(1.5.dp, borderBrush, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = AISBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Ask ORION anything...",
                            style = MaterialTheme.typography.titleMedium,
                            color = CosmicColors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Tap or say \"Hey Orion\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )
                    }
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = "Voice input",
                        tint = CosmicColors.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

// ── Health card — score ring + status + plain-English detail lines ──────────

@Composable
private fun HealthRingCard(
    healthScore: HealthScore,
    scan: ScanResult?,
    batteryVolts: Double?,
    emissionsReady: Boolean?,
    emissionsRead: Boolean,
    isLoading: Boolean
) {
    var showWhy by remember { mutableStateOf(false) }
    val score = healthScore.score
    val scoreColor = when {
        score == null -> CosmicColors.textDim
        score >= 90 -> StatusGood
        score >= 75 -> StatusGood
        score >= 50 -> StatusWarning
        else -> StatusCritical
    }

    // Detail line 1 — modules scanned and fault codes, only from a scan
    // the car actually answered. Never a 0 that would call an unread car
    // clean.
    val codesLine = when {
        scan == null -> "No scan yet — connect your adapter and scan"
        !scan.dtcsRead -> "Fault codes couldn't be read"
        scan.modulesScanned.isNotEmpty() ->
            "All ${scan.modulesScanned.size} modules scanned · " +
                "${scan.totalDTCs} fault code${if (scan.totalDTCs != 1) "s" else ""}"
        else -> "${scan.totalDTCs} fault code${if (scan.totalDTCs != 1) "s" else ""}"
    }

    // Detail line 2 — battery and emissions, each honest about "not read".
    val batteryPart = when {
        batteryVolts == null -> "Battery: not read"
        batteryVolts >= 12.4 -> "Battery: %.1fV (Good)".format(batteryVolts)
        batteryVolts >= 11.8 -> "Battery: %.1fV (Monitor)".format(batteryVolts)
        else -> "Battery: %.1fV (Low)".format(batteryVolts)
    }
    val emissionsPart = when {
        !emissionsRead -> "Emissions: not read"
        emissionsReady == true -> "Emissions: Ready"
        else -> "Emissions: Not ready"
    }

    AISCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Score ring — a 270° arc with the number in the middle.
            ScoreRing(
                score = score,
                scoreColor = scoreColor,
                modifier = Modifier.size(120.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(scoreColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isLoading && score == null) "Checking vehicle…"
                        else healthScore.verdict,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (score == null && healthScore.missing.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Couldn't read: ${healthScore.missing.joinToString(", ")}. Try the scan again.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary
                    )
                }
                if (score != null && healthScore.deductions.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = { showWhy = !showWhy },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            if (showWhy) "Hide why" else "See why",
                            color = AISBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = CosmicColors.divider)
        Spacer(Modifier.height(12.dp))
        Text(
            codesLine,
            style = MaterialTheme.typography.bodyMedium,
            color = CosmicColors.textSecondary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "$batteryPart · $emissionsPart",
            style = MaterialTheme.typography.bodyMedium,
            color = CosmicColors.textSecondary
        )

        if (showWhy && score != null) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = CosmicColors.divider)
            Spacer(Modifier.height(12.dp))
            Text(
                "What cost points (from the last scan):",
                style = MaterialTheme.typography.labelMedium,
                color = CosmicColors.textSecondary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            if (healthScore.deductions.isEmpty()) {
                Text(
                    "Nothing cost points — everything the car reported looked good.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
            } else {
                healthScore.deductions.forEach { deduction ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            deduction.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "−${deduction.pointsLost}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusWarning,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

// ── Score ring — 270° progress arc, number + label in the middle ────────────
// The ring sweeps in on a soft spring and the number counts up whenever
// the score changes (first load, or a new scan). Reduced motion snaps
// straight to the final values.

@Composable
private fun ScoreRing(
    score: Int?,
    scoreColor: Color,
    modifier: Modifier = Modifier
) {
    val trackColor = CosmicColors.divider
    val (ringFraction, animatedScore) = rememberAnimatedScore(score, motionEnabled())
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (score != null) {
                drawArc(
                    color = scoreColor,
                    startAngle = 135f,
                    sweepAngle = 270f * ringFraction,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (score == null) "—" else animatedScore.toString(),
                fontSize = 40.sp,
                color = if (score == null) CosmicColors.textDim else CosmicColors.textPrimary,
                fontWeight = FontWeight.Bold,
                lineHeight = 44.sp
            )
            Text(
                "HEALTH SCORE",
                fontSize = 9.sp,
                color = CosmicColors.textDim,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ── Primary card — Scan My Car, gradient treatment ──────────────────────────

@Composable
private fun PrimaryScanCard(
    isConnected: Boolean,
    onClick: () -> Unit
) {
    val gradient = Brush.horizontalGradient(listOf(AISBlue, Color(0xFF4DD8FF)))
    // The primary action: spring press-scale plus a small haptic tick.
    Pressable(onClick = onClick, haptic = true, modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            AISBlue.copy(alpha = 0.16f),
                            Color(0xFF4DD8FF).copy(alpha = 0.16f)
                        )
                    )
                )
                .border(1.5.dp, gradient, RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(AISBlue.copy(alpha = 0.18f))
                    .border(1.dp, AISBlue.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = AISBlue,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Scan My Car",
                    style = MaterialTheme.typography.titleLarge,
                    color = CosmicColors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (isConnected) "Run a full live diagnostic scan & code check"
                    else "Connect your adapter, then run a full scan",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                HomeChip("Quick scan · 45s")
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = CosmicColors.textDim,
                modifier = Modifier.size(22.dp)
            )
        }
        }
    }
}

// ── Big home action card — one job, one tap, full width ─────────────────────

@Composable
private fun HomeActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    chips: List<String> = emptyList(),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Spring press-scale on tap; the ripple stays.
    Pressable(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        AISCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AISBlue.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = AISBlue, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = CosmicColors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary
                    )
                    if (chips.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            chips.forEach { HomeChip(it) }
                        }
                    }
                }
                Icon(
                    Icons.Default.ChevronRight,
                    null,
                    tint = CosmicColors.textDim,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

// ── My Cars — big card with one chip per car ────────────────────────────────

@Composable
private fun MyCarsCard(
    profiles: List<VehicleProfile>,
    onClick: () -> Unit
) {
    val chips = profiles.take(3).map { profile ->
        val name = profile.nickname.ifBlank { profile.carDescription }
            .ifBlank { "Car" }
        if (profile.lastDtcCount >= 0) {
            "$name · ${profile.lastDtcCount} code${if (profile.lastDtcCount != 1) "s" else ""}"
        } else {
            "$name · not scanned"
        }
    }
    HomeActionCard(
        icon = Icons.Default.DirectionsCar,
        title = "My Cars",
        subtitle = if (profiles.isEmpty()) {
            "Add your cars and switch between them"
        } else {
            "Manage ${profiles.size} vehicle${if (profiles.size != 1) "s" else ""} in your garage"
        },
        chips = chips,
        onClick = onClick
    )
}

// ── Small chip — rounded outline, quiet text ────────────────────────────────

@Composable
private fun HomeChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, CosmicColors.divider, RoundedCornerShape(20.dp))
            .background(CosmicColors.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = CosmicColors.textSecondary,
            fontWeight = FontWeight.SemiBold
        )
    }
}

// ── Small home action card — half width, icon + label ───────────────────────

@Composable
private fun MiniActionCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Spring press-scale on tap; the ripple stays.
    Pressable(onClick = onClick, modifier = modifier) {
        AISCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Icon(icon, null, tint = AISBlue, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(10.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
