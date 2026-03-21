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
import androidx.compose.ui.draw.rotate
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

@Composable
fun AISCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (elevated) CardBackgroundElevated else CardBackground
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, DividerColor),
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SurfaceDark, BackgroundDark)
                )
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (onBackClick != null) {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.Default.ArrowBack, "Back", tint = TextPrimary)
                }
                Spacer(Modifier.width(8.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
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
    val valueColor = if (isAbnormal) StatusWarning else TextPrimary
    val borderColor = if (isAbnormal) StatusWarning.copy(alpha = 0.5f) else DividerColor

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isAbnormal) StatusWarning else AISBlue,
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
                color = TextSecondary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextDim,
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0D1F35)),
        border = androidx.compose.foundation.BorderStroke(1.dp, AISBlue.copy(alpha = 0.3f))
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
                        color = TextSecondary
                    )
                }
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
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
            .background(BorderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .clip(RoundedCornerShape(height / 2))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(barColor.copy(alpha = 0.7f), barColor)
                    )
                )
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
            tint = TextDim,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextDim,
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
