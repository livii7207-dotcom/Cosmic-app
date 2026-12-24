package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.domain.model.DTCSeverity
import com.ais.vehiclediagnostics.domain.model.VehicleHealthLevel
import com.ais.vehiclediagnostics.presentation.theme.*

// ── Glassy card ─────────────────────────────────────────────────────────────
// Slightly translucent surface, 24dp corners, subtle violet-to-cyan
// gradient border. Inspiration-level neon, kept quiet.
@Composable
fun AISCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = (if (elevated) CosmicColors.cardElevated else CosmicColors.card)
                .copy(alpha = 0.94f)
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    Color(0xFF7C6CFF).copy(alpha = 0.35f),
                    CosmicColors.divider,
                    Color(0xFF4DD8FF).copy(alpha = 0.25f)
                )
            )
        ),
        content = { Column(modifier = Modifier.padding(16.dp), content = content) }
    )
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.15f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun SeverityChip(severity: DTCSeverity) {
    val (color, text) = when (severity) {
        DTCSeverity.CRITICAL -> StatusCritical to "CRITICAL"
        DTCSeverity.HIGH -> StatusWarning to "HIGH"
        DTCSeverity.MEDIUM -> AISBlue to "MEDIUM"
        DTCSeverity.LOW -> StatusGood to "LOW"
        DTCSeverity.UNKNOWN -> StatusUnknown to "UNKNOWN"
    }
    StatusBadge(text = text, color = color)
}

@Composable
fun HealthIndicator(
    level: VehicleHealthLevel,
    modifier: Modifier = Modifier,
    size: Dp = 12.dp
) {
    val color = when (level) {
        VehicleHealthLevel.GOOD -> StatusGood
        VehicleHealthLevel.MONITOR -> AISBlue
        VehicleHealthLevel.ATTENTION -> StatusWarning
        VehicleHealthLevel.CRITICAL -> StatusCritical
        VehicleHealthLevel.UNKNOWN -> CosmicColors.textDim
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (level == VehicleHealthLevel.CRITICAL) 0.2f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha))
    )
}

@Composable
fun LoadingSpinner(
    modifier: Modifier = Modifier,
    color: Color = AISBlue,
    size: Dp = 48.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "spinner")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing)
        ),
        label = "rotation"
    )

    CircularProgressIndicator(
        modifier = modifier
            .size(size)
            .rotate(rotation),
        color = color,
        strokeWidth = 2.dp
    )
}

@Composable
fun AISTopBar(
    title: String,
    subtitle: String? = null,
    onBackClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    // Hoisted: CosmicColors cannot be read inside drawBehind (DrawScope).
    val divider = CosmicColors.divider
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(CosmicColors.background)
            .drawBehind {
                drawLine(
                    color = divider,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (onBackClick != null) {
                CosmicIconButton(onClick = onBackClick) {
                    Icon(Icons.Default.ArrowBack, "Back", tint = AISBlue)
                }
                Spacer(Modifier.width(8.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    letterSpacing = 1.sp,
                    color = CosmicColors.textPrimary
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            Row(content = actions)
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    unit: String,
    icon: ImageVector,
    isAbnormal: Boolean = false,
    modifier: Modifier = Modifier
) {
    val valueColor = if (isAbnormal) StatusWarning else CosmicColors.textPrimary
    val borderColor = if (isAbnormal) StatusWarning.copy(alpha = 0.5f) else CosmicColors.divider

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CosmicColors.card),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isAbnormal) StatusWarning else CosmicColors.textDim,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp),
                color = valueColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = CosmicColors.textSecondary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = CosmicColors.textDim,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun AIInsightCard(
    text: String,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CosmicColors.card),
        border = androidx.compose.foundation.BorderStroke(1.dp, CosmicColors.divider)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(AISBlue)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "A.I. Insight",
                    style = MaterialTheme.typography.labelMedium,
                    color = AISBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(10.dp))
            if (isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LoadingSpinner(size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Analyzing...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.textSecondary
                    )
                }
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.textPrimary,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

@Composable
fun GaugeBar(
    value: Float,
    minValue: Float,
    maxValue: Float,
    normalMin: Float,
    normalMax: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp
) {
    val fraction = ((value - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)
    val isNormal = value in normalMin..normalMax
    val barColor = when {
        value < normalMin * 0.8f || value > normalMax * 1.1f -> StatusCritical
        !isNormal -> StatusWarning
        else -> StatusGood
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(CosmicColors.divider)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .clip(RoundedCornerShape(height / 2))
                .background(barColor)
        )
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CosmicColors.textDim,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = CosmicColors.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = CosmicColors.textDim,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun AdapterTierBadge(tier: com.ais.vehiclediagnostics.domain.model.AdapterTier) {
    val (label, color) = when (tier) {
        com.ais.vehiclediagnostics.domain.model.AdapterTier.BASIC -> "BASIC" to StatusUnknown
        com.ais.vehiclediagnostics.domain.model.AdapterTier.MID -> "MID" to AISBlue
        com.ais.vehiclediagnostics.domain.model.AdapterTier.FULL -> "FULL" to StatusGood
    }
    StatusBadge(text = label, color = color)
}

/**
 * ErrorBanner: Shows a ViewModel error where the user can see it, with an
 * optional retry. Several screens stored an `error` in state that no UI
 * ever displayed, so failed scans looked like a blank screen.
 */
@Composable
fun ErrorBanner(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    AISCard(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, StatusCritical.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Error, null,
                tint = StatusCritical, modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                Spacer(Modifier.width(8.dp))
                CosmicOutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("Retry", color = AISBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * GradientPrimaryButton: the concept-art primary action — violet-to-cyan
 * gradient pill with white content. Disabled state falls back to a flat
 * surface so it never looks tappable when it isn't.
 */
@Composable
fun GradientPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: androidx.compose.foundation.interaction.MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(50)
    CosmicButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = CosmicColors.textDim
        ),
        modifier = modifier
            .clip(shape)
            .background(
                if (enabled) Brush.horizontalGradient(
                    listOf(Color(0xFF7C6CFF), Color(0xFF4DD8FF))
                ) else Brush.horizontalGradient(
                    listOf(CosmicColors.surfaceVariant, CosmicColors.surfaceVariant)
                )
            ),
        content = content
    )
}
