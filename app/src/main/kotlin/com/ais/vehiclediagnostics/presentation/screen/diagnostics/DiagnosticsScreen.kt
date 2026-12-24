package com.ais.vehiclediagnostics.presentation.screen.diagnostics

import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.ai.AIInsight
import com.ais.vehiclediagnostics.data.ai.InsightType
import com.ais.vehiclediagnostics.data.report.ShareHelper
import com.ais.vehiclediagnostics.domain.model.DTC
import com.ais.vehiclediagnostics.domain.model.DTCSeverity
import com.ais.vehiclediagnostics.domain.model.DTCSystem
import com.ais.vehiclediagnostics.domain.model.DtcGuide
import com.ais.vehiclediagnostics.domain.model.FreezeFrameStatus
import com.ais.vehiclediagnostics.domain.model.ScanResult
import com.ais.vehiclediagnostics.domain.model.Urgency
import com.ais.vehiclediagnostics.presentation.components.CosmicRing
import com.ais.vehiclediagnostics.presentation.components.GradientPrimaryButton
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.components.staggerIn
import com.ais.vehiclediagnostics.presentation.components.ModuleStatusRow
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import com.ais.vehiclediagnostics.presentation.components.pressClickable
import com.ais.vehiclediagnostics.presentation.components.CosmicButton
import com.ais.vehiclediagnostics.presentation.components.CosmicTextButton

// Scan screen (Liv's mockup): big ring, status rows, codes below.
// The ring only ever shows real state — there is no scan-progress feed,
// so while scanning it sweeps as an activity indicator with no % claim,
// before a scan it sits at an honest 0%, and 100% only once a result
// is actually in. Enhanced (ABS/airbag/body) codes are never read by
// the generic scan, so they are never shown as clear.

@Composable
fun DiagnosticsScreen(
    navController: NavController,
    viewModel: DiagnosticsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showClearDialog by remember { mutableStateOf(false) }
    var showModules by remember { mutableStateOf(false) }
    var showFullReport by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val result = state.scanResult
    val firstCode = result?.allDTCs?.firstOrNull()?.code
    val vehicleSubtitle = state.vehicleInfo
        .takeIf { it.year > 0 && it.make.isNotBlank() }?.displayName

    // Activity sweep while scanning — motion, not a progress claim.
    val sweep = rememberInfiniteTransition(label = "scanSweep")
    val sweepFraction by sweep.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanSweepFraction"
    )

    val scanDoneOuter = result != null && !state.isScanning
    Box(modifier = Modifier.fillMaxSize()) {
        ModuleScaffold(
            title = "Vehicle Scan",
            subtitle = vehicleSubtitle,
            // Scan Complete carries its own pill/title/subtitle (Liv's
            // image) — no duplicate "Vehicle Scan" header above it.
            showHeader = !scanDoneOuter,
            onBack = { navController.cardBack() },
            onAskOrion = { navController.cardNavigate("assistant") },
            orionHint = firstCode?.let { "Ask ORION about $it…" }
                ?: "Ask ORION anything…"
        ) {
            val scanDone = scanDoneOuter
            if (scanDone && result != null) {
                ScanCompleteSummary(
                    result = result,
                    vehicle = vehicleSubtitle,
                    readinessReady = state.emissionsStatus?.isReadyForInspection,
                    readinessRead = state.emissionsStatus?.monitorsRead == true,
                    batteryVolts = state.batteryVolts,
                    showFullReport = showFullReport,
                    onToggleReport = { showFullReport = !showFullReport },
                    onShare = {
                        val summary = ShareHelper.mechanicSummary(
                            vehicle = state.vehicleInfo, scan = result,
                            batteryVolts = state.batteryVolts, coolantTempC = null,
                            incompleteReadiness = state.emissionsStatus?.takeIf { it.monitorsRead }?.incompleteMonitors?.size
                        )
                        ShareHelper.shareText(context, "Share Health Card", summary)
                    }
                )
                Spacer(Modifier.height(14.dp))
            }
            if (!scanDone || showFullReport) {
            Spacer(Modifier.height(6.dp))

            // ── Big ring ────────────────────────────────────────────
            val ringFraction: Float
            val ringTop: String
            val ringBottom: String
            val ringColors: List<Color>
            when {
                state.isScanning -> {
                    ringFraction = sweepFraction
                    ringTop = "Scanning"
                    ringBottom = "reading codes"
                    ringColors = listOf(CosmicTokens.AccentViolet, CosmicTokens.AccentCyan)
                }
                result == null && !state.adapterConnected -> {
                    ringFraction = 0f
                    ringTop = "—"
                    ringBottom = "adapter needed"
                    ringColors = listOf(CosmicTokens.Amber, CosmicTokens.Amber)
                }
                result == null -> {
                    ringFraction = 0f
                    ringTop = "0%"
                    ringBottom = if (state.error != null) "scan failed" else "ready to scan"
                    ringColors = listOf(CosmicTokens.AccentViolet, CosmicTokens.AccentCyan)
                }
                result.totalDTCs > 0 -> {
                    ringFraction = 1f
                    ringTop = "100%"
                    ringBottom = "${result.totalDTCs} code" +
                        (if (result.totalDTCs != 1) "s" else "") + " found"
                    ringColors = if (result.hasCritical) {
                        listOf(CosmicTokens.Red, CosmicTokens.Amber)
                    } else {
                        listOf(CosmicTokens.Amber, CosmicTokens.AccentViolet)
                    }
                }
                !result.dtcsRead -> {
                    ringFraction = 1f
                    ringTop = "100%"
                    ringBottom = "codes not read"
                    ringColors = listOf(CosmicTokens.Amber, CosmicTokens.Amber)
                }
                else -> {
                    ringFraction = 1f
                    ringTop = "100%"
                    ringBottom = "no codes found"
                    ringColors = listOf(CosmicTokens.Green, CosmicTokens.AccentCyan)
                }
            }
            CosmicRing(
                fraction = ringFraction,
                centerTop = ringTop,
                centerBottom = ringBottom,
                colors = ringColors,
                modifier = Modifier
                    .size(238.dp)
                    .align(Alignment.CenterHorizontally)
            )

            Spacer(Modifier.height(18.dp))

            GradientPrimaryButton(
                onClick = { viewModel.performScan() },
                enabled = !state.isScanning && state.adapterConnected,
                modifier = Modifier.fillMaxWidth().height(60.dp)
            ) {
                Icon(
                    if (result == null) Icons.Default.PlayArrow else Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        state.isScanning -> "Scanning…"
                        !state.adapterConnected -> "Connect adapter to scan"
                        result == null -> "Run scan"
                        else -> "Scan again"
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
            }

            state.error?.let { error ->
                Spacer(Modifier.height(CosmicTokens.CardGap))
                GlassCard {
                    Text(
                        error,
                        color = CosmicTokens.TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Retry",
                        color = CosmicTokens.AccentCyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.pressClickable { viewModel.performScan() }
                    )
                }
            }

            if (result == null && !state.isScanning && state.error == null) {
                Spacer(Modifier.height(CosmicTokens.CardGap))
                ModuleStatusRow(
                    title = if (state.adapterConnected) "Ready" else "Adapter disconnected",
                    detail = if (state.adapterConnected) "No scan yet — tap Run scan"
                        else "Plug in the adapter, ignition on, connect it — then scan",
                    color = if (state.adapterConnected) CosmicTokens.AccentCyan else CosmicTokens.Amber
                )
            }
            if (result != null && !state.adapterConnected && !state.isScanning) {
                Spacer(Modifier.height(CosmicTokens.CardGap))
                ModuleStatusRow(
                    title = "Saved report",
                    detail = "Adapter disconnected — this is your last scan, not live",
                    color = CosmicTokens.Amber
                )
            }

            // Diagnose by Sound: no adapter needed — record the noise
            // and ORION listens, then shows the likely part in 3D.
            Spacer(Modifier.height(CosmicTokens.CardGap))
            ModuleStatusRow(
                title = "Diagnose by Sound",
                detail = "Record the noise — ORION listens and shows the part",
                color = CosmicTokens.Amber,
                onClick = { navController.cardNavigate("sounddiagnosis") }
            )

            }
            if (result != null && showFullReport) {
                Spacer(Modifier.height(CosmicTokens.CardGap))
                StatusRows(result)

                // Freeze frame: snapshot from when the fault set.
                result.freezeFrame?.let { ff ->
                    Spacer(Modifier.height(CosmicTokens.CardGap))
                    when (ff.status) {
                        FreezeFrameStatus.READ -> GlassCard {
                            Text("Freeze frame", color = CosmicTokens.TextPrimary,
                                fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text("When ${ff.dtc ?: "the fault"} set",
                                color = CosmicTokens.TextSecondary, fontSize = 12.sp)
                            ff.values.forEach { v ->
                                Spacer(Modifier.height(6.dp))
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(v.label, color = CosmicTokens.TextSecondary, fontSize = 13.sp)
                                    Text(v.value, color = CosmicTokens.TextPrimary,
                                        fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                            }
                            if (ff.values.isEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text("Car stored the code but reported no snapshot values.",
                                    color = CosmicTokens.TextSecondary, fontSize = 13.sp)
                            }
                        }
                        FreezeFrameStatus.NOT_STORED -> ModuleStatusRow(
                            title = "Freeze frame", detail = "None stored by the car",
                            color = CosmicTokens.TextTertiary)
                        FreezeFrameStatus.NOT_READ -> ModuleStatusRow(
                            title = "Freeze frame", detail = "Not read — car didn't answer",
                            color = CosmicTokens.Amber)
                    }
                }

                // Modules (multi-ECU discovery) — collapsed by default.
                Spacer(Modifier.height(CosmicTokens.CardGap))
                val discovered = state.discoveredEcus
                ModuleStatusRow(
                    title = "Modules",
                    detail = when {
                        state.isDiscovering -> "Checking…"
                        discovered != null ->
                            "${discovered.count { it.responded }} of ${discovered.size} answered"
                        else -> "Check which modules answer"
                    },
                    color = CosmicTokens.AccentCyan,
                    onClick = { showModules = !showModules }
                )
                AnimatedVisibility(visible = showModules) {
                    Column {
                        Spacer(Modifier.height(CosmicTokens.CardGap))
                        EcuDiscoveryCard(
                            discoveredEcus = state.discoveredEcus,
                            isDiscovering = state.isDiscovering,
                            discoveryError = state.discoveryError,
                            onDiscover = { viewModel.discoverEcus() }
                        )
                    }
                }

                // ORION's read on the scan, when it has one.
                state.aiInsights.take(2).forEach { insight ->
                    Spacer(Modifier.height(CosmicTokens.CardGap))
                    InsightCard(insight)
                }

                // ── Codes ───────────────────────────────────────────
                Spacer(Modifier.height(20.dp))
                DtcTabRow(
                    selectedTab = state.selectedTab,
                    storedCount = result.storedDTCs.size,
                    pendingCount = result.pendingDTCs.size,
                    permanentCount = result.permanentDTCs.size,
                    onTabSelected = viewModel::selectTab
                )
                Spacer(Modifier.height(CosmicTokens.CardGap))

                val dtcsToShow = when (state.selectedTab) {
                    DTCTabType.STORED -> result.storedDTCs
                    DTCTabType.PENDING -> result.pendingDTCs
                    DTCTabType.PERMANENT -> result.permanentDTCs
                }
                if (dtcsToShow.isEmpty()) {
                    // An empty tab means "no codes" only when that mode
                    // actually answered — otherwise say so.
                    val tabRead = when (state.selectedTab) {
                        DTCTabType.STORED -> result.storedDtcsRead
                        DTCTabType.PENDING -> result.pendingDtcsRead
                        DTCTabType.PERMANENT -> result.permanentDtcsRead
                    }
                    ModuleStatusRow(
                        title = if (tabRead) {
                            "No ${state.selectedTab.label.lowercase()} codes"
                        } else {
                            "Couldn't read ${state.selectedTab.label.lowercase()} codes"
                        },
                        detail = if (tabRead) null else "The car didn't answer — scan again",
                        color = if (tabRead) CosmicTokens.Green else CosmicTokens.Amber
                    )
                } else {
                    dtcsToShow.forEachIndexed { index, dtc ->
                        if (index > 0) Spacer(Modifier.height(CosmicTokens.CardGap))
                        DtcCard(dtc)
                    }
                }

                // Clear (stored + pending only; permanent codes can't
                // be cleared this way).
                if (result.storedDTCs.isNotEmpty() || result.pendingDTCs.isNotEmpty()) {
                    Spacer(Modifier.height(CosmicTokens.CardGap))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(50))
                            .background(CosmicTokens.Red.copy(alpha = 0.10f))
                            .border(
                                1.dp,
                                CosmicTokens.Red.copy(alpha = 0.45f),
                                RoundedCornerShape(50)
                            )
                            .pressClickable(enabled = !state.isClearing) {
                                showClearDialog = true
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.DeleteForever,
                            contentDescription = null,
                            tint = CosmicTokens.Red,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (state.isClearing) "Clearing…" else "Clear codes",
                            color = CosmicTokens.Red,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }
                }

                // Talk to a mechanic: shares a plain summary of this
                // scan; nothing is sent by the app — the user picks who
                // gets it in the share sheet. Shops opens Maps; the app
                // has no live shop data, so it never fakes a listing.
                Spacer(Modifier.height(CosmicTokens.CardGap))
                ModuleStatusRow(
                    title = "Talk to a mechanic",
                    detail = "Share this scan",
                    color = CosmicTokens.AccentCyan,
                    onClick = {
                        val summary = ShareHelper.mechanicSummary(
                            vehicle = state.vehicleInfo,
                            scan = result,
                            batteryVolts = null,
                            coolantTempC = null,
                            incompleteReadiness = null
                        )
                        ShareHelper.shareText(context, "Share with a mechanic", summary)
                    }
                )
                Spacer(Modifier.height(CosmicTokens.CardGap))
                ModuleStatusRow(
                    title = "Repair shops near me",
                    detail = "Opens Maps",
                    color = CosmicTokens.AccentCyan,
                    onClick = { ShareHelper.openAutoRepairMaps(context) }
                )
            }

            Spacer(Modifier.height(16.dp))
        }

        state.clearSuccess?.let { success ->
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 84.dp),
                containerColor = CosmicTokens.SmokedGlass,
                contentColor = if (success) CosmicTokens.Green else CosmicTokens.Red
            ) {
                Text(if (success) "Codes cleared" else "Couldn't clear codes")
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = Color(0xFF12141F),
            title = {
                Text(
                    "Clear fault codes?",
                    color = CosmicTokens.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    "This clears stored and pending codes, turns off the check " +
                        "engine light, and resets the emissions readiness monitors. " +
                        "Codes come back if the problem is still there.",
                    color = CosmicTokens.TextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                CosmicButton(
                    onClick = { showClearDialog = false; viewModel.clearDTCs() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CosmicTokens.Red,
                        contentColor = Color(0xFF1A0505)
                    )
                ) {
                    Text("Clear codes", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                CosmicTextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = CosmicTokens.TextSecondary)
                }
            }
        )
    }
}


@Composable
private fun ScanCompleteSummary(
    result: ScanResult, vehicle: String?, readinessReady: Boolean?, readinessRead: Boolean,
    batteryVolts: Double?, showFullReport: Boolean, onToggleReport: () -> Unit, onShare: () -> Unit
) {
    val clear = result.dtcsRead && result.totalDTCs == 0 && result.milOn != true
    val accent = when {
        result.hasCritical || (batteryVolts != null && batteryVolts in 0.1..11.79) -> Color(0xFFEF4444)
        !clear -> Color(0xFFF59E0B)
        else -> Color(0xFF10B981)
    }
    val payoffCtx = LocalContext.current
    val payoffHaptics = LocalHapticFeedback.current
    LaunchedEffect(clear) {
        if (clear) {
            payoffHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val am = payoffCtx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
            if (am.ringerMode == android.media.AudioManager.RINGER_MODE_NORMAL) runCatching {
                android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 45)
                    .startTone(android.media.ToneGenerator.TONE_PROP_ACK, 160)
            }
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.staggerIn(0).clip(CircleShape).background(accent.copy(alpha = 0.16f)).border(1.dp, accent.copy(alpha = 0.65f), CircleShape).padding(horizontal = 16.dp, vertical = 7.dp)) {
            Text(when { clear -> "✓  ALL CLEAR"; result.hasCritical -> "⚠  CRITICAL FAULT"; !result.dtcsRead -> "⚠  CODES NOT READ"; else -> "⚠  FAULTS FOUND" },
                color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text("Scan Complete", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, modifier = Modifier.staggerIn(1))
        Text(listOfNotNull(vehicle, "${result.totalDTCs} Fault Code${if (result.totalDTCs == 1) "" else "s"}").joinToString(" · "),
            color = Color(0xFFCBD5E1), fontSize = 14.sp)
        Spacer(Modifier.height(4.dp))
        // Engine hero with state underglow (emerald clear / amber
        // fault / red critical): Fit, no crop, no rectangular box —
        // edges fade into the slab.
        Box(Modifier.fillMaxWidth().height(198.dp), contentAlignment = Alignment.Center) {
            EngineHeroImage(Modifier.staggerIn(0).fillMaxWidth().height(198.dp))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.72f).height(30.dp)
                .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.55f), Color.Transparent))))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("Readiness", when { !readinessRead -> "Not read"; readinessReady == true -> "Ready"; else -> "Not ready" },
                if (readinessReady == true) accent else Color(0xFFF59E0B), Modifier.weight(1f).staggerIn(2))
            SummaryTile("Battery", if (batteryVolts != null && batteryVolts > 0) "${"%.1f".format(batteryVolts)}  V" else "—  V",
                if (batteryVolts != null && batteryVolts < 11.8) Color(0xFFEF4444) else accent, Modifier.weight(1f).staggerIn(3))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("Active DTCs", if (result.storedDtcsRead) "${result.storedDTCs.size}" else "—", accent, Modifier.weight(1f))
            SummaryTile("Pending", if (result.pendingDtcsRead) "${result.pendingDTCs.size}" else "—", accent, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(60.dp).staggerIn(4).clip(CircleShape)
            .background(Brush.linearGradient(listOf(accent, Color(0xFF14B8A6))))
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .pressClickable { onShare() },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("⤴  Share Health Card", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Text(if (showFullReport) "Hide full report ↑" else "View full report →",
            color = Color(0xFFCBD5E1), fontSize = 14.sp,
            modifier = Modifier.clip(CircleShape).pressClickable { onToggleReport() }.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

/** Engine art from assets, ContentScale.Fit (never cropped) with a
 *  radial edge-fade so no rectangular photo background/border shows
 *  against the slab. Missing asset = empty space, never a fake box. */
@Composable
private fun EngineHeroImage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bmp by produceState<android.graphics.Bitmap?>(null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val enc = context.assets.open("hero_scan_complete.b64")
                    .bufferedReader().use { it.readText() }
                val bytes = android.util.Base64.decode(enc, android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }
    Box(modifier) {
        bmp?.let { image ->
            Image(
                image.asImageBitmap(), null,
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        0.55f to Color.Transparent,
                        1f to Color(0xFF0A0E14)
                    )
                )
            )
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, dot: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.04f))
        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 11.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color(0xFFCBD5E1), fontSize = 13.sp)
            Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
        }
        Spacer(Modifier.height(4.dp))
        Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
    }
}

/** Status rows under the ring — only claims the scan actually supports. */
@Composable
private fun StatusRows(result: ScanResult) {
    val powertrain = result.allDTCs.filter { it.system == DTCSystem.POWERTRAIN }
    ModuleStatusRow(
        title = "Powertrain",
        detail = when {
            powertrain.isNotEmpty() ->
                "${powertrain.size} code${if (powertrain.size != 1) "s" else ""}" +
                    " · ${powertrain.first().code}"
            result.dtcsRead -> "No codes"
            else -> "Codes not read"
        },
        color = when {
            powertrain.any { it.severity == DTCSeverity.CRITICAL } -> CosmicTokens.Red
            powertrain.isNotEmpty() -> CosmicTokens.Amber
            result.dtcsRead -> CosmicTokens.Green
            else -> CosmicTokens.Amber
        }
    )

    // Any non-powertrain codes the generic read did return get their
    // own honest row; systems with none are never claimed clear.
    result.allDTCs
        .filter { it.system != DTCSystem.POWERTRAIN }
        .groupBy { it.system }
        .forEach { (system, codes) ->
            Spacer(Modifier.height(CosmicTokens.CardGap))
            ModuleStatusRow(
                title = system.description,
                detail = "${codes.size} code${if (codes.size != 1) "s" else ""}" +
                    " · ${codes.first().code}",
                color = if (codes.any { it.severity == DTCSeverity.CRITICAL }) {
                    CosmicTokens.Red
                } else {
                    CosmicTokens.Amber
                }
            )
        }

    Spacer(Modifier.height(CosmicTokens.CardGap))
    ModuleStatusRow(
        title = "Check engine light",
        detail = when (result.milOn) {
            true -> "On"
            false -> "Off"
            null -> "Not read"
        },
        color = when (result.milOn) {
            true -> CosmicTokens.Amber
            false -> CosmicTokens.Green
            null -> CosmicTokens.TextTertiary
        }
    )

    Spacer(Modifier.height(CosmicTokens.CardGap))
    ModuleStatusRow(
        title = "ABS · Airbag · Body",
        detail = "Enhanced codes not read",
        color = CosmicTokens.TextTertiary
    )
}

@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(18.dp))
            .padding(CosmicTokens.CardPadding)
    ) {
        content()
    }
}

@Composable
private fun EcuDiscoveryCard(
    discoveredEcus: List<com.ais.vehiclediagnostics.data.obd.VehicleDiscovery.EcuDiscoveryResult>?,
    isDiscovering: Boolean,
    discoveryError: String?,
    onDiscover: () -> Unit
) {
    GlassCard {
        Text(
            "One read-only probe per module. \"No response\" only means it " +
                "didn't answer this query — the module may still be there.",
            color = CosmicTokens.TextSecondary,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(50))
                .border(1.dp, CosmicTokens.AccentCyan.copy(alpha = 0.5f), RoundedCornerShape(50))
                .pressClickable(enabled = !isDiscovering, onClick = onDiscover),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (isDiscovering) "Checking modules…" else "Check modules",
                color = CosmicTokens.AccentCyan,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
        }
        discoveryError?.let { error ->
            Spacer(Modifier.height(8.dp))
            Text(error, color = CosmicTokens.Red, fontSize = 13.sp)
        }
        discoveredEcus?.forEach { ecuResult ->
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (ecuResult.responded) CosmicTokens.Green
                            else CosmicTokens.TextTertiary
                        )
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        ecuResult.ecu.name,
                        color = CosmicTokens.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        ecuResult.ecu.id,
                        color = CosmicTokens.TextTertiary,
                        fontSize = 12.sp
                    )
                }
                Text(
                    if (ecuResult.responded) "Answered" else "No response",
                    color = if (ecuResult.responded) CosmicTokens.Green
                    else CosmicTokens.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun InsightCard(insight: AIInsight) {
    val color = when (insight.type) {
        InsightType.CRITICAL -> CosmicTokens.Red
        InsightType.WARNING -> CosmicTokens.Amber
        InsightType.SUCCESS -> CosmicTokens.Green
        InsightType.PATTERN -> CosmicTokens.AccentCyan
        InsightType.AI_ANALYSIS -> CosmicTokens.AccentViolet
        InsightType.INFO -> CosmicTokens.TextSecondary
    }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                insight.title,
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            insight.message,
            color = CosmicTokens.TextPrimary,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
    }
}

@Composable
private fun DtcTabRow(
    selectedTab: DTCTabType,
    storedCount: Int,
    pendingCount: Int,
    permanentCount: Int,
    onTabSelected: (DTCTabType) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(50))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isSelected) Color.White.copy(alpha = 0.10f)
                        else Color.Transparent
                    )
                    .pressClickable { onTabSelected(tab) }
                    .padding(vertical = 9.dp)
            ) {
                Text(
                    if (count > 0) "${tab.label} · $count" else tab.label,
                    color = if (isSelected) CosmicTokens.TextPrimary
                    else CosmicTokens.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DtcCard(dtc: DTC) {
    var expanded by remember(dtc.code, dtc.type) { mutableStateOf(false) }
    val severityColor = when (dtc.severity) {
        DTCSeverity.CRITICAL -> CosmicTokens.Red
        DTCSeverity.HIGH, DTCSeverity.MEDIUM -> CosmicTokens.Amber
        DTCSeverity.LOW -> CosmicTokens.AccentCyan
        DTCSeverity.UNKNOWN -> CosmicTokens.TextTertiary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(18.dp))
            .pressClickable { expanded = !expanded }
            .padding(CosmicTokens.CardPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(severityColor)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    dtc.code,
                    color = CosmicTokens.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    dtc.system.description,
                    color = CosmicTokens.TextSecondary,
                    fontSize = 12.sp
                )
            }
            Text(
                dtc.severity.name.lowercase().replaceFirstChar { it.uppercase() },
                color = severityColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = CosmicTokens.TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                HorizontalDivider(color = CosmicTokens.CardBorder)
                Spacer(Modifier.height(12.dp))
                // Plain-English help from the code's own system only —
                // never a made-up repair for a specific code.
                val guide = DtcGuide.explain(dtc)
                Text(
                    guide.plainEnglish,
                    color = CosmicTokens.TextPrimary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    guide.urgency,
                    color = when (guide.urgencyLevel) {
                        Urgency.HIGH -> CosmicTokens.Red
                        Urgency.MEDIUM -> CosmicTokens.Amber
                        Urgency.LOW -> CosmicTokens.Green
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    guide.costEstimate,
                    color = CosmicTokens.TextSecondary,
                    fontSize = 13.sp
                )
                if (dtc.description.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        dtc.description,
                        color = CosmicTokens.TextPrimary,
                        fontSize = 13.sp
                    )
                }
                if (dtc.aiExplanation.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        dtc.aiExplanation,
                        color = CosmicTokens.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
                if (dtc.possibleCauses.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Possible causes",
                        color = CosmicTokens.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    dtc.possibleCauses.forEach { cause ->
                        Row(modifier = Modifier.padding(top = 4.dp)) {
                            Text("•  ", color = CosmicTokens.AccentCyan, fontSize = 13.sp)
                            Text(
                                cause,
                                color = CosmicTokens.TextPrimary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
