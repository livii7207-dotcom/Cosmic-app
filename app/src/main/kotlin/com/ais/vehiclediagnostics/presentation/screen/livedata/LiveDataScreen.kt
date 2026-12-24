package com.ais.vehiclediagnostics.presentation.screen.livedata

import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.domain.model.LiveDataParameter
import com.ais.vehiclediagnostics.domain.model.PID
import androidx.compose.ui.graphics.Color
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.components.staggerIn
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlin.math.cos
import kotlin.math.sin
import com.ais.vehiclediagnostics.presentation.components.pressClickable
import com.ais.vehiclediagnostics.presentation.components.CosmicCheckbox

// Gemini handoff accent for this screen (emerald); amber abnormal and
// red redline states below are preserved where they carry meaning.
private val LiveEmerald = Color(0xFF10B981)

// Live Data (Liv's mockup): big RPM gauge, sensor rows with sparklines.
// Values are only ever real readings — a sensor the car hasn't answered
// (or that isn't selected) shows an honest dash, never a demo number.
// Sparkline history is kept per PID from the actual stream. No lazy
// lists inside the scaffold's scroll column (nested-scroll crash).

private val PinnedPids = listOf(
    PID.COOLANT_TEMP,
    PID.O2_VOLTAGE_B1S1,
    PID.CONTROL_MODULE_VOLTAGE
)

private fun shortLabel(pid: PID): String = when (pid) {
    PID.COOLANT_TEMP -> "Coolant"
    PID.O2_VOLTAGE_B1S1 -> "O2 sensor B1S1"
    PID.CONTROL_MODULE_VOLTAGE -> "Module voltage"
    PID.ENGINE_RPM -> "Engine RPM"
    else -> pid.displayName
}

@Composable
fun LiveDataScreen(
    navController: NavController,
    viewModel: LiveDataViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPidSelector by remember { mutableStateOf(false) }
    val keepCtx = LocalContext.current
    DisposableEffect(state.isStreaming) {
        val act = keepCtx as? android.app.Activity
        if (state.isStreaming) act?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { act?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Real history per PID, fed by each stream emission.
    val history = remember { mutableStateMapOf<PID, List<Float>>() }
    LaunchedEffect(state.activeParameters) {
        state.activeParameters.forEach { (pid, param) ->
            val previous = history[pid].orEmpty()
            history[pid] = (previous + param.value.toFloat()).takeLast(60)
        }
    }

    ModuleScaffold(
        title = "Live Data",
        subtitle = when { !state.adapterConnected -> "Adapter disconnected · no live readings"; state.isStreaming -> "Streaming · OBD-II PIDs"; else -> "Paused · OBD-II PIDs" },
        onBack = { navController.cardBack() },
        onAskOrion = { navController.cardNavigate("assistant") },
        orionHint = "Ask ORION anything…"
    ) {
        Spacer(Modifier.height(2.dp))

        // OBD data logging: record the real stream, export CSV.
        val logContext = LocalContext.current
        val logExportLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/csv")
        ) { uri ->
            val csv = viewModel.logCsv()
            if (uri != null && csv != null) {
                runCatching {
                    logContext.contentResolver.openOutputStream(uri)?.use {
                        it.write(csv.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 34.dp)
        ) {
            ControlPill(
                icon = if (state.isLogging) Icons.Default.Pause else Icons.Default.PlayArrow,
                label = if (state.isLogging) {
                    androidx.compose.ui.res.stringResource(
                        com.ais.vehiclediagnostics.R.string.obd_log_stop
                    ) + " · " + state.logSampleCount
                } else {
                    androidx.compose.ui.res.stringResource(
                        com.ais.vehiclediagnostics.R.string.obd_log_record
                    )
                },
                color = if (state.isLogging) Color(0xFFEF4444) else LiveEmerald,
                onClick = {
                    if (state.isLogging) viewModel.stopLogging()
                    else viewModel.startLogging()
                },
                modifier = Modifier.weight(1f)
            )
            if (!state.isLogging && state.logSampleCount > 0) {
                ControlPill(
                    icon = Icons.Default.List,
                    label = androidx.compose.ui.res.stringResource(
                        com.ais.vehiclediagnostics.R.string.obd_log_export
                    ),
                    color = Color(0xFF22D3EE),
                    onClick = { logExportLauncher.launch("cosmic-obd-log.csv") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(CosmicTokens.CardGap))

        when (state.displayMode) {
            LiveDataDisplayMode.GAUGES -> {
                // Tach dial is the hero — always shown; needle parked
                // and readout dashed until a real RPM reading lands.
                RpmGauge(
                    param = state.activeParameters[PID.ENGINE_RPM],
                    modifier = Modifier
                        .staggerIn(0)
                        .widthIn(max = 236.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .align(Alignment.CenterHorizontally)
                )
                Spacer(Modifier.height(10.dp))
                ControlsRow(
                    isStreaming = state.isStreaming,
                    onToggleStreaming = {
                        if (state.isStreaming) viewModel.stopStreaming()
                        else viewModel.startStreaming()
                    },
                    onSelectPids = { showPidSelector = true }
                )
                Spacer(Modifier.height(CosmicTokens.CardGap))
                ModeRow(state.displayMode, viewModel::setDisplayMode)
                Spacer(Modifier.height(CosmicTokens.CardGap))

                // Coolant / O2 / voltage always have a row (dash when
                // unread); every other selected sensor follows.
                val rowPids = PinnedPids + PID.entries.filter {
                    it in state.selectedPIDs &&
                        it != PID.ENGINE_RPM &&
                        it !in PinnedPids
                }
                rowPids.forEachIndexed { index, pid ->
                    if (index > 0) Spacer(Modifier.height(CosmicTokens.CardGap))
                    SensorRow(
                        pid = pid,
                        param = state.activeParameters[pid],
                        isSelected = pid in state.selectedPIDs,
                        history = history[pid].orEmpty(),
                        onAdd = { viewModel.togglePID(pid) }
                    )
                }
            }

            LiveDataDisplayMode.LIST -> {
                ControlsRow(
                    isStreaming = state.isStreaming,
                    onToggleStreaming = {
                        if (state.isStreaming) viewModel.stopStreaming()
                        else viewModel.startStreaming()
                    },
                    onSelectPids = { showPidSelector = true }
                )
                Spacer(Modifier.height(CosmicTokens.CardGap))
                ModeRow(state.displayMode, viewModel::setDisplayMode)
                Spacer(Modifier.height(CosmicTokens.CardGap))
                val rowPids = PID.entries.filter { it in state.selectedPIDs }
                if (rowPids.isEmpty()) {
                    EmptySensorsRow { showPidSelector = true }
                } else {
                    rowPids.forEachIndexed { index, pid ->
                        if (index > 0) Spacer(Modifier.height(CosmicTokens.CardGap))
                        SensorRow(
                            pid = pid,
                            param = state.activeParameters[pid],
                            isSelected = true,
                            history = history[pid].orEmpty(),
                            onAdd = {}
                        )
                    }
                }
            }

            LiveDataDisplayMode.GRAPH -> {
                ControlsRow(
                    isStreaming = state.isStreaming,
                    onToggleStreaming = {
                        if (state.isStreaming) viewModel.stopStreaming()
                        else viewModel.startStreaming()
                    },
                    onSelectPids = { showPidSelector = true }
                )
                Spacer(Modifier.height(CosmicTokens.CardGap))
                ModeRow(state.displayMode, viewModel::setDisplayMode)
                Spacer(Modifier.height(CosmicTokens.CardGap))
                val rowPids = PID.entries.filter { it in state.selectedPIDs }
                if (rowPids.isEmpty()) {
                    EmptySensorsRow { showPidSelector = true }
                } else {
                    rowPids.forEachIndexed { index, pid ->
                        if (index > 0) Spacer(Modifier.height(CosmicTokens.CardGap))
                        GraphCard(
                            pid = pid,
                            param = state.activeParameters[pid],
                            history = history[pid].orEmpty()
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showPidSelector) {
        PidSelectorSheet(
            selectedPids = state.selectedPIDs,
            onToggle = viewModel::togglePID,
            onDismiss = { showPidSelector = false }
        )
    }
}

// ── RPM gauge ────────────────────────────────────────────────────────────────

@Composable
private fun RpmGauge(param: LiveDataParameter?, modifier: Modifier = Modifier) {
    val maxRpm = PID.ENGINE_RPM.maxValue.toFloat()      // 8000
    val redline = PID.ENGINE_RPM.normalMax.toFloat()     // 6500
    val rpm = param?.value?.toFloat()
    val targetFraction = ((rpm ?: 0f) / maxRpm).coerceIn(0f, 1f)
    val fraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 300),
        label = "rpmNeedle"
    )
    val overRedline = (rpm ?: 0f) > redline
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(
        color = LiveEmerald,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centre = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 10.dp.toPx()
            // Dial face + rim (no rectangular art box).
            drawCircle(Color(0xFF0B1114), radius + 8.dp.toPx(), centre)
            drawCircle(
                color = Color(0xFF9AA7B4).copy(alpha = 0.55f),
                radius = radius + 8.dp.toPx(), center = centre,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = LiveEmerald.copy(alpha = 0.35f),
                radius = radius + 11.dp.toPx(), center = centre,
                style = Stroke(width = 1.dp.toPx())
            )
            val startAngle = 135f
            val sweep = 270f
            fun angleFor(f: Float) = Math.toRadians((startAngle + sweep * f).toDouble())
            fun pointAt(r: Float, f: Float): Offset {
                val a = angleFor(f)
                return Offset(
                    centre.x + r * cos(a).toFloat(),
                    centre.y + r * sin(a).toFloat()
                )
            }

            // Track
            drawArc(
                color = Color.White.copy(alpha = 0.08f),
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(centre.x - radius, centre.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )
            // Redline zone
            drawArc(
                color = CosmicTokens.Red.copy(alpha = 0.55f),
                startAngle = startAngle + sweep * (redline / maxRpm),
                sweepAngle = sweep * (1f - redline / maxRpm),
                useCenter = false,
                topLeft = Offset(centre.x - radius, centre.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )
            // Soft halo under the live value arc adds depth without a
            // blur RenderEffect; the crisp foreground stroke stays sharp.
            if (fraction > 0f) {
                val arcColor = if (overRedline) CosmicTokens.Red else LiveEmerald
                drawArc(
                    color = arcColor.copy(alpha = 0.20f),
                    startAngle = startAngle,
                    sweepAngle = sweep * fraction,
                    useCenter = false,
                    topLeft = Offset(centre.x - radius, centre.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = arcColor,
                    startAngle = startAngle,
                    sweepAngle = sweep * fraction,
                    useCenter = false,
                    topLeft = Offset(centre.x - radius, centre.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Ticks: minor every 500, major + label every 1000 (×1000 rpm)
            for (i in 0..16) {
                val f = i / 16f
                val major = i % 2 == 0
                val tickColor = when {
                    f * maxRpm >= redline -> CosmicTokens.Red.copy(alpha = 0.8f)
                    major -> LiveEmerald
                    else -> LiveEmerald.copy(alpha = 0.45f)
                }
                drawLine(
                    color = tickColor,
                    start = pointAt(radius - if (major) 22.dp.toPx() else 16.dp.toPx(), f),
                    end = pointAt(radius - 8.dp.toPx(), f),
                    strokeWidth = if (major) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                if (major) {
                    val label = "${i / 2}"
                    val layout = textMeasurer.measure(label, labelStyle)
                    val labelCentre = pointAt(radius - 38.dp.toPx(), f)
                    drawText(
                        layout,
                        topLeft = Offset(
                            labelCentre.x - layout.size.width / 2f,
                            labelCentre.y - layout.size.height / 2f
                        )
                    )
                }
            }

            // Needle + hub (parked at 0 when there's no reading)
            drawLine(
                color = if (param == null) CosmicTokens.TextTertiary
                else LiveEmerald,
                start = pointAt(radius * 0.18f, fraction),
                end = pointAt(radius - 26.dp.toPx(), fraction),
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = LiveEmerald,
                radius = 9.dp.toPx(),
                center = centre
            )
            drawCircle(
                color = Color.Black,
                radius = 4.dp.toPx(),
                center = centre
            )
        }

        // Centre digital readout — tabular so it never jitters.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = 44.dp)
        ) {
            Text(
                text = param?.formattedValue ?: "—",
                style = CosmicTokens.TelemetryValue.copy(
                    fontSize = 32.sp,
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                ),
                color = if (overRedline) CosmicTokens.Red else CosmicTokens.TextPrimary,
                maxLines = 1
            )
            Text(
                text = if (param == null) "rpm · no data" else "rpm",
                color = CosmicTokens.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

// ── Sensor rows + sparklines ─────────────────────────────────────────────────

@Composable
private fun SensorRow(
    pid: PID,
    param: LiveDataParameter?,
    isSelected: Boolean,
    history: List<Float>,
    onAdd: () -> Unit
) {
    val abnormal = param?.isAbnormal == true
    val accent = when {
        param == null -> CosmicTokens.TextTertiary
        abnormal -> CosmicTokens.Amber
        else -> LiveEmerald
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .then(
                if (!isSelected) Modifier.pressClickable(onClick = onAdd)
                else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                shortLabel(pid),
                color = CosmicTokens.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                when {
                    param != null && abnormal -> "Outside normal range"
                    param != null -> "Normal range"
                    isSelected -> "Waiting for data…"
                    else -> "Tap to add"
                },
                color = if (abnormal) CosmicTokens.Amber else CosmicTokens.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
        Text(
            param?.let { "${it.formattedValue}  ${pid.unit}" } ?: "—",
            style = CosmicTokens.TelemetryValue.copy(
                fontSize = 20.sp,
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum"
            ),
            color = if (abnormal) CosmicTokens.Amber else CosmicTokens.TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun GraphCard(pid: PID, param: LiveDataParameter?, history: List<Float>) {
    val abnormal = param?.isAbnormal == true
    val accent = when {
        param == null -> CosmicTokens.TextTertiary
        abnormal -> CosmicTokens.Amber
        else -> LiveEmerald
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black)
            .border(1.dp, LiveEmerald.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(CosmicTokens.CardPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                shortLabel(pid),
                color = CosmicTokens.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                param?.let { "${it.formattedValue} ${pid.unit}" } ?: "—",
                style = CosmicTokens.TelemetryValue.copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                ),
                color = if (abnormal) CosmicTokens.Amber else CosmicTokens.TextPrimary,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(10.dp))
        if (history.size >= 2) {
            Sparkline(
                history = history,
                color = accent,
                modifier = Modifier.fillMaxWidth().height(72.dp)
            )
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Low ${pid.formatValue((history.minOrNull() ?: 0f).toDouble())}",
                    style = CosmicTokens.TelemetryValue.copy(
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum"
                    ),
                    color = CosmicTokens.TextTertiary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "High ${pid.formatValue((history.maxOrNull() ?: 0f).toDouble())}",
                    style = CosmicTokens.TelemetryValue.copy(
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum"
                    ),
                    color = CosmicTokens.TextTertiary
                )
            }
        } else {
            Text(
                "Waiting for data…",
                color = CosmicTokens.TextSecondary,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun Sparkline(history: List<Float>, color: Color, modifier: Modifier = Modifier) {
    // Cache the geometry for the current size + history snapshot. This keeps
    // Path/Offset allocation out of repeated draw passes while the same frame
    // is being rendered; a new sample or size naturally rebuilds the cache.
    Canvas(
        modifier = modifier.drawWithCache {
            val values = history
            val path = Path()
            val min = values.minOrNull()
            val max = values.maxOrNull()
            val padY = size.height * 0.12f
            val range = if (min != null && max != null) {
                (max - min).takeIf { it > 0.0001f } ?: 1f
            } else 1f
            fun point(index: Int, value: Float): Offset {
                val x = if (values.size == 1) size.width / 2f
                    else size.width * index / (values.size - 1)
                val y = if (min == null || max == null || max == min) size.height / 2f
                    else size.height - padY - (size.height - padY * 2) * ((value - min) / range)
                return Offset(x, y)
            }
            if (values.size > 1 && min != null && max != null) {
                values.forEachIndexed { index, value ->
                    val p = point(index, value)
                    if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
            }
            val latest = values.lastOrNull()?.let { point(values.lastIndex, it) }
            val single = values.singleOrNull()?.let { point(0, it) }
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            val dotRadius = 2.5.dp.toPx()
            onDrawBehind {
                if (values.isEmpty()) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.10f),
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                } else if (values.size == 1 && single != null) {
                    drawCircle(color, radius = dotRadius, center = single)
                } else {
                    drawPath(path, color = color, style = stroke)
                    latest?.let { drawCircle(color, radius = dotRadius, center = it) }
                }
            }
        }
    ) {}
}

// ── Controls ─────────────────────────────────────────────────────────────────

@Composable
private fun ControlsRow(
    isStreaming: Boolean,
    onToggleStreaming: () -> Unit,
    onSelectPids: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 34.dp)
    ) {
        ControlPill(
            icon = if (isStreaming) Icons.Default.Pause else Icons.Default.PlayArrow,
            label = if (isStreaming) "Pause" else "Resume",
            color = LiveEmerald,
            onClick = onToggleStreaming,
            modifier = Modifier.weight(1f)
        )
        ControlPill(
            icon = Icons.Default.Tune,
            label = "Sensors",
            color = Color(0xFF22D3EE),
            onClick = onSelectPids,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ControlPill(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
            .pressClickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            color = color,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ModeRow(
    displayMode: LiveDataDisplayMode,
    onModeSelected: (LiveDataDisplayMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .padding(3.dp)
    ) {
        LiveDataDisplayMode.entries.forEach { mode ->
            val isSelected = displayMode == mode
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) LiveEmerald.copy(alpha = 0.22f) else Color.Transparent)
                    .border(
                        width = if (isSelected) 1.dp else 0.dp,
                        color = if (isSelected) LiveEmerald else Color.Transparent,
                        shape = CircleShape
                    )
                    .pressClickable { onModeSelected(mode) }
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    mode.name.lowercase().replaceFirstChar { it.uppercase() },
                    color = if (isSelected) Color(0xFFD1FAE5) else Color(0xFF94A3B8),
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun EmptySensorsRow(onSelectPids: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black)
            .border(1.dp, LiveEmerald.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .pressClickable(onClick = onSelectPids)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "No sensors selected",
                color = CosmicTokens.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Tap to pick sensors",
                color = CosmicTokens.TextSecondary,
                fontSize = 12.sp
            )
        }
        Icon(
            Icons.Default.Tune,
            contentDescription = null,
            tint = LiveEmerald,
            modifier = Modifier.size(20.dp)
        )
    }
}

// ── PID selector ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PidSelectorSheet(
    selectedPids: Set<PID>,
    onToggle: (PID) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.Black,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .size(40.dp, 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.20f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CosmicTokens.ScreenPadding)
                .padding(bottom = 32.dp)
        ) {
            Text(
                "Sensors",
                color = CosmicTokens.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            // Plain scrolling column — no lazy list to nest anywhere.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                PID.entries.forEach { pid ->
                    val isSelected = pid in selectedPids
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressClickable { onToggle(pid) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                pid.displayName,
                                color = if (isSelected) CosmicTokens.TextPrimary
                                else CosmicTokens.TextSecondary,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold
                                else FontWeight.Normal
                            )
                            Text(
                                "${pid.unit} · Mode ${pid.mode} PID ${pid.code}",
                                color = CosmicTokens.TextTertiary,
                                fontSize = 12.sp
                            )
                        }
                        CosmicCheckbox(
                            checked = isSelected,
                            onCheckedChange = { onToggle(pid) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = LiveEmerald,
                                uncheckedColor = CosmicTokens.TextTertiary,
                                checkmarkColor = Color.Black
                            )
                        )
                    }
                    HorizontalDivider(color = CosmicTokens.CardBorder)
                }
            }
        }
    }
}
