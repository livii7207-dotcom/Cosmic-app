package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.materialIcon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.domain.model.HealthScore
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.domain.model.ScanResult
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.CarHeroCard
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
// ORION pill and avatar; an Ask ORION bar; one slim health status row
// (small dot + plain words, score only as small "Health 92/100" text —
// no ring, no giant number); then the three big cards in order — Scan My
// Car (primary, gradient), Program a Spare Key, Check a Car Before
// Buying — then the smaller tools. No My Cars card (Liv: not needed),
// no bottom nav, no car map. The car hero appears only once the app
// knows the car (year + make from VIN/connection) and matches its
// body style — never a generic placeholder car (Liv, Dec 12, 2026). Every line on this
// screen comes from a real scan/reading; a value the car didn't report
// shows as "not read", never as a made-up number.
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

    // Keep the stored active profile fresh after a scan.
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
        item(key = "header") {
            Box(Modifier.fillMaxWidth().animateItem().staggeredEntrance(entered, 0, motionOn)) {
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
        item(key = "ask-orion") {
            Box(Modifier.fillMaxWidth().animateItem().staggeredEntrance(entered, 1, motionOn)) {
                AskOrionBar(onClick = { navController.navigate("assistant") })
            }
        }

        // ── Matching car hero — only once the app knows the car ────────
        // Year + make known (VIN decode / connected adapter): show the
        // silhouette for that car's body style. Unknown car: nothing,
        // no placeholder.
        if (uiState.vehicleInfo.year > 0 && uiState.vehicleInfo.make.isNotBlank()) {
            item(key = "car-hero") {
                Box(Modifier.fillMaxWidth().animateItem().staggeredEntrance(entered, 2, motionOn)) {
                    CarHeroCard(vehicleInfo = uiState.vehicleInfo)
                }
            }
        }

        // ── Honest error state (was silently swallowed before) ─────────
        uiState.error?.let { error ->
            item { ErrorBanner(message = error, onRetry = viewModel::refreshScan) }
        }

        // ── Health status row — small dot + plain words, no ring ──────────
        item(key = "health") {
            Box(Modifier.fillMaxWidth().animateItem().staggeredEntrance(entered, 2, motionOn)) {
                HealthStatusRow(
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
        item(key = "scan") {
            Box(Modifier.fillMaxWidth().animateItem().staggeredEntrance(entered, 3, motionOn)) {
                PrimaryScanCard(
                    isConnected = uiState.isConnected,
                    onClick = {
                        navController.navigate(if (uiState.isConnected) "diagnostics" else "connection")
                    }
                )
            }
        }

        // ── Program a Spare Key ────────────────────────────────────────
        item(key = "program-key") {
            Box(Modifier.fillMaxWidth().animateItem().staggeredEntrance(entered, 4, motionOn)) {
                HomeActionCard(
                    icon = CarKeyFobIcon,
                    title = "Program a Spare Key",
                    colors = listOf(Color(0xFF7C6CFF), Color(0xFFC44DFF), Color(0xFFFF4DA6)),
                    subtitle = "Add or program physical key or push-to-start fob",
                    chips = listOf("\$19.99 · No subscription"),
                    onClick = { navController.navigate("security") }
                )
            }
        }

        // ── Check a Car Before Buying ──────────────────────────────────
        item(key = "used-car") {
            Box(Modifier.fillMaxWidth().animateItem().staggeredEntrance(entered, 5, motionOn)) {
                HomeActionCard(
                    icon = Icons.Default.FactCheck,
                    title = "Check a Car Before Buying",
                    colors = listOf(Color(0xFF00A86B), Color(0xFF00B8A9), Color(0xFF2EE6A8)),
                    subtitle = "Pre-purchase inspection, VIN history & red flags",
                    chips = listOf("Used-car check"),
                    onClick = { navController.navigate("prepurchase") }
                )
            }
        }

        // ── More tools — smaller cards, two across ──────────────────────
        item(key = "more-label") {
            Text(
                "More",
                style = MaterialTheme.typography.titleMedium,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        }
        item(key = "more-row-1") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.animateItem().staggeredEntrance(entered, 6, motionOn)
            ) {
                MiniActionCard(
                    icon = Icons.Default.Map,
                    title = "Trips",
                    colors = listOf(Color(0xFFFF7A18), Color(0xFFFF9E2C), Color(0xFFFFC24D)),
                    onClick = { navController.navigate("trips") },
                    modifier = Modifier.weight(1f)
                )
                MiniActionCard(
                    icon = CarKeyFobIcon,
                    title = "My saved keys",
                    colors = listOf(Color(0xFFD98E00), Color(0xFFF2B705), Color(0xFFFFD34D)),
                    onClick = { navController.navigate("keyvault") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "more-row-2") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.animateItem().staggeredEntrance(entered, 7, motionOn)
            ) {
                MiniActionCard(
                    icon = Icons.Default.QrCodeScanner,
                    title = "Scan VIN",
                    colors = listOf(Color(0xFF3E9BFF), Color(0xFF5B6CFF), Color(0xFF7C6CFF)),
                    onClick = { navController.navigate("vinscan") },
                    modifier = Modifier.weight(1f)
                )
                MiniActionCard(
                    icon = Icons.Default.Speed,
                    title = "Live data",
                    colors = listOf(Color(0xFF16A34A), Color(0xFF65A30D), Color(0xFFA3E635)),
                    onClick = { navController.navigate("livedata") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "more-row-3") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.animateItem().staggeredEntrance(entered, 8, motionOn)
            ) {
                MiniActionCard(
                    icon = Icons.Default.Eco,
                    title = "Emissions",
                    colors = listOf(Color(0xFF0D9488), Color(0xFF14B8A6), Color(0xFF5EEAD4)),
                    onClick = { navController.navigate("emissions") },
                    modifier = Modifier.weight(1f)
                )
                MiniActionCard(
                    icon = Icons.Default.Settings,
                    title = "Settings",
                    colors = listOf(Color(0xFF64748B), Color(0xFF7C6CFF), Color(0xFFA78BFA)),
                    onClick = { navController.navigate("settings") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Breathing room at the end so the last card never sits
        // against the bottom edge.
        item(key = "bottom-spacer") { Spacer(Modifier.height(16.dp)) }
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
            Text(
                "Automotive Intelligence",
                fontSize = 12.sp,
                color = CosmicColors.textSecondary,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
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
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF7C6CFF), Color(0xFF4DD8FF))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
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
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF7C6CFF).copy(alpha = 0.35f),
                            Color(0xFF4DD8FF).copy(alpha = 0.35f)
                        )
                    )
                )
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(Color(0xFF7C6CFF), Color(0xFF4DD8FF))),
                    CircleShape
                )
                .clickable(onClick = onAvatarClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Person,
                contentDescription = "Settings",
                tint = CosmicColors.textPrimary,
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
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                CosmicColors.card.copy(alpha = 0.94f),
                                AISBlue.copy(alpha = 0.14f)
                            )
                        )
                    )
                    .border(1.5.dp, borderBrush, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GradientIconTile(
                        icon = Icons.Default.AutoAwesome,
                        tileSize = 42.dp,
                        iconSize = 24.dp,
                        corner = 21.dp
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

// ── Health status row — small dot + plain words, no ring, no big number ─────
// Liv: the big 92-in-a-circle doesn't make sense and the card doesn't
// need to be so prominent. This is one quiet row: a status dot, the
// verdict in plain words, the facts on a second line, and the score
// only as small "Health 92/100" text on the right (it counts up gently
// when a new scan lands, reusing rememberAnimatedScore — no ring sweep).
// Tapping "See why" still opens the same points breakdown as before.

@Composable
private fun HealthStatusRow(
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
    // Small count-up only — the ring is gone.
    val (_, animatedScore) = rememberAnimatedScore(score, motionEnabled())

    // One facts line, each part honest about "not read". Never a 0 that
    // would call an unread car clean.
    val codesPart = when {
        scan == null -> null
        !scan.dtcsRead -> "Fault codes couldn't be read"
        scan.totalDTCs == 1 -> "1 fault code"
        else -> "${scan.totalDTCs} fault codes"
    }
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
    val details = if (scan == null) {
        "No scan yet — connect your adapter and scan"
    } else {
        listOf(codesPart, batteryPart, emissionsPart).joinToString(" · ")
    }

    AISCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = scoreColor.copy(alpha = 0.7f),
                            spotColor = scoreColor.copy(alpha = 0.7f)
                        )
                        .clip(CircleShape)
                        .background(scoreColor)
                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isLoading && score == null) "Checking vehicle…"
                    else healthScore.verdict,
                    style = MaterialTheme.typography.titleMedium,
                    color = CosmicColors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (score != null) {
                    Text(
                        "Health $animatedScore/100",
                        style = MaterialTheme.typography.labelMedium,
                        color = scoreColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                details,
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textSecondary,
                modifier = Modifier.padding(start = 18.dp)
            )
            if (score != null) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(CosmicColors.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((animatedScore / 100f).coerceIn(0f, 1f))
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF7C6CFF), Color(0xFF4DD8FF))
                                )
                            )
                    )
                }
            }
            if (score == null && healthScore.missing.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Couldn't read: ${healthScore.missing.joinToString(", ")}. Try the scan again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary,
                    modifier = Modifier.padding(start = 18.dp)
                )
            }
            if (score != null && healthScore.deductions.isNotEmpty()) {
                TextButton(
                    onClick = { showWhy = !showWhy },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.padding(start = 18.dp)
                ) {
                    Text(
                        if (showWhy) "Hide why" else "See why",
                        color = AISBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (showWhy && score != null) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = CosmicColors.divider)
                Spacer(Modifier.height(8.dp))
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
}

// ── Car key fob icon ─────────────────────────────────────────────────────────
// A rounded remote with a padlock and a button — never a house key. Drawn
// as one vector so it tints like any other icon: the black paint below
// becomes whatever tint the Icon call passes in, transparent stays
// transparent. Body is a stroked outline; padlock body and top button
// are filled.
//
// NOTE: this uses the ImageVector.Builder.path() DSL — fill/stroke params
// live on the path() call — with plain PathBuilder commands
// (moveTo/lineTo/arcTo). The old helper extension takes only alpha
// params, and PathBuilder has no round-rect/oval helpers, so mixing
// those APIs is what broke build #49. Do not reintroduce them here.

private var _carKeyFobIcon: ImageVector? = null

val CarKeyFobIcon: ImageVector
    get() {
        if (_carKeyFobIcon != null) return _carKeyFobIcon!!
        _carKeyFobIcon = materialIcon(name = "CarKeyFob") {
            // Fob body — stroked rounded rectangle (6.5, 2) to (17.5, 22),
            // corner radius 3.5, drawn with lines + quarter-circle arcs.
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10f, 2f)
                lineTo(14f, 2f)
                arcTo(3.5f, 3.5f, 0f, false, true, 17.5f, 5.5f)
                lineTo(17.5f, 18.5f)
                arcTo(3.5f, 3.5f, 0f, false, true, 14f, 22f)
                lineTo(10f, 22f)
                arcTo(3.5f, 3.5f, 0f, false, true, 6.5f, 18.5f)
                lineTo(6.5f, 5.5f)
                arcTo(3.5f, 3.5f, 0f, false, true, 10f, 2f)
                close()
            }
            // Top button — small filled circle, centre (12, 6.8), r 1.4.
            path(fill = SolidColor(Color.Black)) {
                moveTo(10.6f, 6.8f)
                arcTo(1.4f, 1.4f, 0f, false, true, 13.4f, 6.8f)
                arcTo(1.4f, 1.4f, 0f, false, true, 10.6f, 6.8f)
                close()
            }
            // Padlock shackle — stroked half-arc above the lock body,
            // from (10.2, 13.0) over the top to (13.8, 13.0).
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(10.2f, 13f)
                arcTo(1.8f, 1.7f, 0f, false, true, 13.8f, 13f)
            }
            // Padlock body — filled rounded rectangle (9.6, 12.6) to
            // (14.4, 17), corner radius 1.
            path(fill = SolidColor(Color.Black)) {
                moveTo(10.6f, 12.6f)
                lineTo(13.4f, 12.6f)
                arcTo(1f, 1f, 0f, false, true, 14.4f, 13.6f)
                lineTo(14.4f, 16f)
                arcTo(1f, 1f, 0f, false, true, 13.4f, 17f)
                lineTo(10.6f, 17f)
                arcTo(1f, 1f, 0f, false, true, 9.6f, 16f)
                lineTo(9.6f, 13.6f)
                arcTo(1f, 1f, 0f, false, true, 10.6f, 12.6f)
                close()
            }
        }
        return _carKeyFobIcon!!
    }


// ── Gradient icon tile — concept-art style ──────────────────────────────────
// Rich gradient fill, soft colored glow, white glyph, subtle top inner
// highlight. Liv: icons should stand out and be easy to see, less boring,
// and each card gets its OWN colors — one shared violet-to-cyan for
// everything blended into the background. Default palette is the brand
// violet-to-cyan (Ask ORION orb); every card passes its own.

@Composable
private fun GradientIconTile(
    icon: ImageVector,
    tileSize: androidx.compose.ui.unit.Dp = 60.dp,
    iconSize: androidx.compose.ui.unit.Dp = 30.dp,
    corner: androidx.compose.ui.unit.Dp = 18.dp,
    colors: List<Color> = listOf(Color(0xFF7C6CFF), Color(0xFF3E9BFF), Color(0xFF4DD8FF))
) {
    Box(
        modifier = Modifier
            .size(tileSize)
            .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(corner),
                ambientColor = colors.first().copy(alpha = 0.55f),
                spotColor = colors.last().copy(alpha = 0.55f)
            )
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(colors))
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center
    ) {
        // Inner highlight — light catching the top of the tile.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.55f)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
        )
        Icon(
            icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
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
                .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(20.dp),
                    ambientColor = Color(0xFF7C6CFF).copy(alpha = 0.45f),
                    spotColor = Color(0xFF4DD8FF).copy(alpha = 0.45f)
                )
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            AISBlue.copy(alpha = 0.22f),
                            Color(0xFF4DD8FF).copy(alpha = 0.18f)
                        )
                    )
                )
                .border(2.dp, gradient, RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradientIconTile(
                icon = Icons.Default.QrCodeScanner,
                tileSize = 64.dp,
                iconSize = 34.dp,
                corner = 20.dp,
                colors = listOf(Color(0xFF2E7CFF), Color(0xFF00C2FF), Color(0xFF4DD8FF))
            )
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
    colors: List<Color> = listOf(Color(0xFF7C6CFF), Color(0xFF3E9BFF), Color(0xFF4DD8FF)),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Spring press-scale on tap; the ripple stays.
    Pressable(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        AISCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GradientIconTile(icon = icon, tileSize = 60.dp, iconSize = 32.dp, colors = colors)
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
    colors: List<Color> = listOf(Color(0xFF7C6CFF), Color(0xFF3E9BFF), Color(0xFF4DD8FF)),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Spring press-scale on tap; the ripple stays.
    Pressable(onClick = onClick, modifier = modifier) {
        AISCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                GradientIconTile(icon = icon, tileSize = 48.dp, iconSize = 26.dp, corner = 15.dp, colors = colors)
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
