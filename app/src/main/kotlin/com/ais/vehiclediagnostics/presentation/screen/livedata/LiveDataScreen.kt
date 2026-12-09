package com.ais.vehiclediagnostics.presentation.screen.livedata

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.domain.model.LiveDataParameter
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.presentation.components.*
import com.ais.vehiclediagnostics.presentation.theme.*
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiveDataScreen(
    navController: NavController,
    viewModel: LiveDataViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    var showPIDSelector by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AISTopBar(
                title = "Live Data",
                subtitle = if (state.isStreaming) "● Streaming" else "Paused",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { showPIDSelector = true }) {
                        Icon(Icons.Default.Tune, "Select PIDs", tint = AISBlue)
                    }
                    IconButton(
                        onClick = {
                            if (state.isStreaming) viewModel.stopStreaming()
                            else viewModel.startStreaming()
                        }
                    ) {
                        Icon(
                            if (state.isStreaming) Icons.Default.Pause else Icons.Default.PlayArrow,
                            null,
                            tint = if (state.isStreaming) StatusGood else CosmicColors.textSecondary
                        )
                    }
                }
            )

            // Display mode selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiveDataDisplayMode.entries.forEach { mode ->
                    val isSelected = state.displayMode == mode
                    val icon = when (mode) {
                        LiveDataDisplayMode.GAUGES -> Icons.Default.Speed
                        LiveDataDisplayMode.LIST -> Icons.Default.List
                        LiveDataDisplayMode.GRAPH -> Icons.Default.ShowChart
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.setDisplayMode(mode) },
                        label = { Text(mode.name.take(1) + mode.name.drop(1).lowercase()) },
                        leadingIcon = { Icon(icon, null, modifier = Modifier.size(14.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AISBlue.copy(alpha = 0.2f),
                            selectedLabelColor = AISBlue
                        )
                    )
                }

                Spacer(Modifier.weight(1f))
                MiniOrb(state = if (state.isStreaming) OrbState.THINKING else orbState, size = 28.dp)
            }

            // Main content
            when (state.displayMode) {
                LiveDataDisplayMode.GAUGES -> GaugesView(state.activeParameters)
                LiveDataDisplayMode.LIST -> ListView(state.activeParameters)
                LiveDataDisplayMode.GRAPH -> GraphView(state.activeParameters)
            }
        }
    }

    // PID selector bottom sheet
    if (showPIDSelector) {
        PIDSelectorSheet(
            selectedPIDs = state.selectedPIDs,
            onToggle = viewModel::togglePID,
            onDismiss = { showPIDSelector = false }
        )
    }
}

@Composable
private fun GaugesView(parameters: Map<PID, LiveDataParameter>) {
    if (parameters.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyStateView(
                icon = Icons.Default.Speed,
                title = "No Data Yet",
                subtitle = "Waiting for vehicle data..."
            )
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(parameters.values.toList()) { param ->
            CircularGaugeCard(param)
        }
    }
}

@Composable
private fun CircularGaugeCard(param: LiveDataParameter) {
    val valueColor = if (param.isAbnormal) StatusWarning else AISBlue
    val fraction = ((param.value - param.pid.minValue) /
            (param.pid.maxValue - param.pid.minValue)).coerceIn(0.0, 1.0).toFloat()
    // Hoisted: CosmicColors cannot be read inside the Canvas draw scope.
    val trackColor = CosmicColors.surfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (param.isAbnormal) StatusWarning.copy(alpha = 0.12f) else CosmicColors.card
        ),
        border = BorderStroke(
            1.dp,
            if (param.isAbnormal) StatusWarning.copy(alpha = 0.4f) else CosmicColors.divider
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Arc gauge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(80.dp)
            ) {
                androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
                    val strokeWidth = 8.dp.toPx()
                    val radius = (size.minDimension - strokeWidth) / 2
                    val center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
                    val startAngle = 135f
                    val sweepAngle = 270f

                    // Background track
                    drawArc(
                        color = trackColor,
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        style = Stroke(strokeWidth, cap = StrokeCap.Round)
                    )

                    // Value arc
                    val arcColor = when {
                        fraction > 0.85f -> StatusCritical
                        fraction > 0.70f -> StatusWarning
                        param.isAbnormal -> StatusWarning
                        else -> valueColor
                    }
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(arcColor.copy(alpha = 0.5f), arcColor),
                            center = center
                        ),
                        startAngle = startAngle,
                        sweepAngle = sweepAngle * fraction,
                        useCenter = false,
                        style = Stroke(strokeWidth, cap = StrokeCap.Round)
                    )
                }

                // Value text
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = param.formattedValue,
                        style = MaterialTheme.typography.titleMedium,
                        color = valueColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = param.unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = CosmicColors.textDim,
                        fontSize = 9.sp
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = param.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = CosmicColors.textSecondary,
                fontSize = 10.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            if (param.isAbnormal) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "⚠ ABNORMAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusWarning,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ListView(parameters: Map<PID, LiveDataParameter>) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(parameters.values.toList()) { param ->
            ListDataRow(param)
        }
    }
}

@Composable
private fun ListDataRow(param: LiveDataParameter) {
    val fraction = ((param.value - param.pid.minValue) /
            (param.pid.maxValue - param.pid.minValue)).coerceIn(0.0, 1.0).toFloat()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (param.isAbnormal) StatusWarning.copy(alpha = 0.12f) else CosmicColors.card
        ),
        border = BorderStroke(
            1.dp,
            if (param.isAbnormal) StatusWarning.copy(alpha = 0.3f) else CosmicColors.divider
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    param.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.textSecondary
                )
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        param.formattedValue,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (param.isAbnormal) StatusWarning else CosmicColors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        param.unit,
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textDim,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            GaugeBar(
                value = param.value.toFloat(),
                minValue = param.pid.minValue.toFloat(),
                maxValue = param.pid.maxValue.toFloat(),
                normalMin = param.pid.normalMin.toFloat(),
                normalMax = param.pid.normalMax.toFloat()
            )
        }
    }
}

@Composable
private fun GraphView(parameters: Map<PID, LiveDataParameter>) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        EmptyStateView(
            icon = Icons.Default.ShowChart,
            title = "Graph Mode",
            subtitle = "Real-time charts available in v2.0. Use List mode to see all values."
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PIDSelectorSheet(
    selectedPIDs: Set<PID>,
    onToggle: (PID) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CosmicColors.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .size(40.dp, 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(CosmicColors.border)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                "Select Parameters",
                style = MaterialTheme.typography.titleLarge,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(PID.entries) { pid ->
                    val isSelected = pid in selectedPIDs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(pid) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                pid.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) CosmicColors.textPrimary else CosmicColors.textSecondary
                            )
                            Text(
                                "${pid.unit} • Mode ${pid.mode} PID ${pid.code}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CosmicColors.textDim
                            )
                        }
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onToggle(pid) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = AISBlue,
                                uncheckedColor = CosmicColors.border
                            )
                        )
                    }
                    HorizontalDivider(color = CosmicColors.divider)
                }
            }
        }
    }
}
