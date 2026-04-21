package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.*
import kotlin.math.*

enum class OrbState {
    IDLE,        // Gentle breathing blue portal
    THINKING,    // Fast bright pulse
    SPEAKING,    // Wave-like cyan
    ALERT,       // Red/orange warning
    SUCCESS,     // Green confirm
    LISTENING    // Purple/violet active
}

@Composable
fun AIOrb(
    state: OrbState = OrbState.IDLE,
    size: Dp = 64.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // ── State colour mapping ───────────────────────────────────────────────────
    val primaryColor = when (state) {
        OrbState.IDLE      -> Color(0xFF00E5FF)
        OrbState.THINKING  -> Color(0xFF7DF0FF)
        OrbState.SPEAKING  -> Color(0xFF3AD1FF)
        OrbState.ALERT     -> Color(0xFFFF4D4D)
        OrbState.SUCCESS   -> Color(0xFF00E676)
        OrbState.LISTENING -> Color(0xFF9D4CFF)
    }
    val coreColor = when (state) {
        OrbState.ALERT     -> Color(0xFFFF8C00)
        OrbState.LISTENING -> Color(0xFFBB86FC)
        else               -> Color(0xFF00B8D4)
    }

    val t = rememberInfiniteTransition(label = "orb")

    // ── Breathing scale ────────────────────────────────────────────────────────
    val breathScale by t.animateFloat(
        initialValue = 0.96f,
        targetValue  = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.IDLE      -> 3000
                    OrbState.THINKING  ->  500
                    OrbState.SPEAKING  ->  900
                    OrbState.ALERT     ->  450
                    OrbState.SUCCESS   -> 1800
                    OrbState.LISTENING ->  360
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    // ── Expanding pulse rings ─────────────────────────────────────────────────
    val pulseDur = when (state) {
        OrbState.THINKING, OrbState.ALERT, OrbState.LISTENING -> 1400
        else -> 2600
    }
    val pulse1 by t.animateFloat(0f, 1f,
        infiniteRepeatable(tween(pulseDur, LinearEasing), RepeatMode.Restart), "p1")
    val pulse2 by t.animateFloat(0f, 1f,
        infiniteRepeatable(tween(pulseDur, LinearEasing, delayMillis = pulseDur / 2), RepeatMode.Restart), "p2")

    // ── Particle orbit angle ──────────────────────────────────────────────────
    val partAngle by t.animateFloat(0f, 360f,
        infiniteRepeatable(tween(9000, LinearEasing), RepeatMode.Restart), "part")

    // ── Energy arcs spin ──────────────────────────────────────────────────────
    val arcSpin by t.animateFloat(0f, 360f,
        infiniteRepeatable(tween(4500, LinearEasing), RepeatMode.Restart), "arc")

    // ── Flicker for live energy feel ─────────────────────────────────────────
    val flicker by t.animateFloat(0.82f, 1.0f,
        infiniteRepeatable(tween(160, FastOutSlowInEasing), RepeatMode.Reverse), "flicker")

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size * 2.8f)
            .scale(breathScale)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx   = this.size.width  / 2f
            val cy   = this.size.height / 2f
            val c    = Offset(cx, cy)
            // R = the ring radius — exactly half the `size` dp param converted to px
            val R    = size.toPx() / 2f

            // ── 1. FAR AMBIENT GLOW ──────────────────────────────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(primaryColor.copy(0.14f), primaryColor.copy(0.04f), Color.Transparent),
                    center = c, radius = R * 2.6f
                ),
                radius = R * 2.6f, center = c
            )

            // ── 2. EXPANDING PULSE RINGS ─────────────────────────────────────
            val pr1 = R * (1.0f + pulse1 * 1.3f)
            drawCircle(primaryColor.copy((1f - pulse1) * 0.50f), pr1, c,
                style = Stroke(width = 2.2f))
            val pr2 = R * (1.0f + pulse2 * 1.3f)
            drawCircle(primaryColor.copy((1f - pulse2) * 0.50f), pr2, c,
                style = Stroke(width = 2.2f))

            // ── 3. OUTER SOFT GLOW RING ──────────────────────────────────────
            drawCircle(primaryColor.copy(0.07f), R * 1.10f, c,
                style = Stroke(width = R * 0.32f))
            drawCircle(primaryColor.copy(0.16f), R * 1.05f, c,
                style = Stroke(width = R * 0.16f))

            // ── 4. MAIN BRIGHT RING ──────────────────────────────────────────
            drawCircle(primaryColor.copy(0.92f * flicker), R, c,
                style = Stroke(width = R * 0.055f))
            // White inner edge
            drawCircle(Color.White.copy(0.60f * flicker), R * 0.958f, c,
                style = Stroke(width = R * 0.020f))
            // White outer edge
            drawCircle(Color.White.copy(0.28f * flicker), R * 1.024f, c,
                style = Stroke(width = R * 0.018f))

            // ── 5. ROTATING ENERGY SPARK ARCS (on the ring) ─────────────────
            val arcRad = R * 1.002f
            val arcTl  = Offset(cx - arcRad, cy - arcRad)
            val arcSz  = Size(arcRad * 2f, arcRad * 2f)
            for (i in 0..2) {
                val start = (arcSpin + i * 120f) % 360f
                drawArc(Color.White.copy(0.85f * flicker), start, 22f, false,
                    arcTl, arcSz, style = Stroke(width = R * 0.036f, cap = StrokeCap.Round))
                // Subtle colour arc behind the white
                drawArc(primaryColor.copy(0.55f), start - 2f, 28f, false,
                    arcTl, arcSz, style = Stroke(width = R * 0.065f, cap = StrokeCap.Round))
            }

            // ── 6. CENTER CORE GLOW ──────────────────────────────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(coreColor.copy(0.32f), coreColor.copy(0.12f), Color.Transparent),
                    center = c, radius = R * 0.80f
                ),
                radius = R * 0.80f, center = c
            )

            // ── 7. OUTER RING PARTICLES (18, rotating clockwise) ────────────
            for (i in 0 until 18) {
                val ang    = Math.toRadians(((i * 20f) + partAngle).toDouble())
                val rScale = 0.88f + (i % 5) * 0.060f      // vary radius
                val pR     = R * rScale
                val px     = cx + cos(ang).toFloat() * pR
                val py     = cy + sin(ang).toFloat() * pR
                val pSize  = R * (0.024f + (i % 4) * 0.011f)
                val alpha  = (0.55f + (i % 3) * 0.15f) * flicker

                drawCircle(primaryColor.copy(alpha * 0.38f), pSize * 3.8f, Offset(px, py))
                drawCircle(Color.White.copy(alpha),          pSize,         Offset(px, py))
            }

            // ── 8. INNER SCATTER PARTICLES (counter-rotating) ────────────────
            for (i in 0 until 10) {
                val ang   = Math.toRadians(((i * 36f + 18f) - partAngle * 0.45f).toDouble())
                val pR    = R * (0.20f + (i % 4) * 0.130f)
                val px    = cx + cos(ang).toFloat() * pR
                val py    = cy + sin(ang).toFloat() * pR
                val pSize = R * 0.018f
                val alpha = 0.42f * flicker

                drawCircle(primaryColor.copy(alpha * 0.40f), pSize * 3.2f, Offset(px, py))
                drawCircle(Color.White.copy(alpha),           pSize,         Offset(px, py))
            }

            // ── 9. EXTRA BRIGHT SPARKS on ring (stationary sparkle effect) ──
            for (i in 0..5) {
                val ang   = Math.toRadians(((i * 60f) + arcSpin * 0.35f).toDouble())
                val px    = cx + cos(ang).toFloat() * R
                val py    = cy + sin(ang).toFloat() * R
                val alpha = (0.45f + (i % 2) * 0.30f) * flicker

                drawCircle(Color.White.copy(alpha), R * 0.038f, Offset(px, py))
                drawCircle(primaryColor.copy(alpha * 0.5f), R * 0.075f, Offset(px, py))
            }
        }
    }
}

// ── Floating orb (header / hero variant) ──────────────────────────────────────
@Composable
fun FloatingAIOrb(
    state: OrbState,
    label: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        AIOrb(state = state, size = 56.dp, onClick = onClick)
        if (label != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = when (state) {
                    OrbState.IDLE      -> Color(0xFF00E5FF)
                    OrbState.THINKING  -> Color(0xFF7DF0FF)
                    OrbState.SPEAKING  -> Color(0xFF3AD1FF)
                    OrbState.ALERT     -> Color(0xFFFF4D4D)
                    OrbState.SUCCESS   -> Color(0xFF00E676)
                    OrbState.LISTENING -> Color(0xFF9D4CFF)
                },
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun MiniOrb(state: OrbState, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    AIOrb(state = state, size = size, modifier = modifier)
}
