package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens

// ── Module screen scaffold (Liv's mockups) ──────────────────────────────────
// Small back + title only (no header wasting space), starfield canvas,
// content, Ask ORION capsule pinned at the bottom. Minimal words.

@Composable
fun ModuleScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    onAskOrion: () -> Unit,
    orionHint: String = "Ask ORION anything…",
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicTokens.BackgroundGradient)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            var seed = 42L
            fun next(): Float {
                seed = seed * 6364136223846793005L + 1442695040888963407L
                return ((seed ushr 33) % 10000L) / 10000f
            }
            repeat(110) {
                drawCircle(
                    Color.White.copy(alpha = 0.08f + next() * 0.26f),
                    0.6f + next() * 1.3f,
                    Offset(next() * size.width, next() * size.height)
                )
            }
            val centre = Offset(size.width / 2f, size.height * 0.42f)
            listOf(0.44f, 0.62f, 0.82f).forEach { f ->
                drawCircle(
                    Color.White.copy(alpha = 0.04f),
                    size.width * f, centre, style = Stroke(width = 1f)
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = CosmicTokens.ScreenPadding)
        ) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CosmicTokens.SmokedGlass)
                        .border(1.dp, CosmicTokens.CardBorder, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = CosmicTokens.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        title,
                        color = CosmicTokens.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            color = CosmicTokens.TextTertiary,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }
            // Spring entrance: content rises + fades (shared-element
            // feel from the tapped cover-flow card). Reduce Motion
            // swaps to a plain crossfade via motionEnabled().
            var entered by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { entered = true }
            val motionOn = motionEnabled()
            AnimatedVisibility(
                visible = entered,
                enter = if (motionOn) {
                    fadeIn(tween(320)) + slideInVertically(
                        spring(dampingRatio = 0.82f, stiffness = 300f)
                    ) { it / 14 }
                } else {
                    fadeIn(tween(160))
                },
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    content = content
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CosmicTokens.SmokedGlass)
                    .border(1.5.dp, CosmicTokens.AccentGradient, RoundedCornerShape(50))
                    .clickable(onClick = onAskOrion)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = CosmicTokens.AccentTint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    orionHint,
                    color = CosmicTokens.TextSecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Voice",
                    tint = CosmicTokens.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** One slim glass status row — dot, title, short detail, chevron. */
@Composable
fun ModuleStatusRow(
    title: String,
    detail: String? = null,
    color: Color = CosmicTokens.AccentCyan,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = CosmicTokens.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (detail != null) {
                Text(
                    detail,
                    color = CosmicTokens.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onClick != null) {
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = CosmicTokens.TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Big ring with centre value — scan %, MPG, shield backing. */
@Composable
fun CosmicRing(
    fraction: Float,
    centerTop: String,
    centerBottom: String,
    colors: List<Color>,
    modifier: Modifier = Modifier.size(230.dp)
) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 140f),
        label = "ring_fraction"
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = size.width * 0.045f
            val inset = stroke
            drawArc(
                color = Color.White.copy(alpha = 0.08f),
                startAngle = -90f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(
                    size.width - inset * 2, size.height - inset * 2
                ),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(colors),
                startAngle = -90f,
                sweepAngle = 360f * animatedFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(
                    size.width - inset * 2, size.height - inset * 2
                ),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.width * 0.40f,
                center = center,
                style = Stroke(width = 1f)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                centerTop,
                color = CosmicTokens.TextPrimary,
                fontSize = 40.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                centerBottom,
                color = CosmicTokens.TextSecondary,
                fontSize = 13.sp,
                maxLines = 1
            )
        }
    }
}
