package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.*
import kotlin.math.*

enum class OrbState {
    IDLE,        // Idle Reverie  — gentle breathing
    THINKING,    // Focused Scan  — energetic pulse
    SPEAKING,    // Resolute voice — wave-like
    ALERT,       // Calibrated Alert — elevated glow
    SUCCESS,     // Resolute Confidence — calm
    LISTENING    // Mic active — red pulse, fast
}

// ── Tilt / scale constants for the orbital ring ───────────────────────────────
private const val RING_TILT_DEG = 22f
private const val RING_Y_SCALE  = 0.32f

// Pre-compute screen-space position of an orbital point (same transform as the ring).
// angDeg: angle around the orbit (0 = right, 90 = bottom-in-transform-space = "in front")
// ringR:  orbit radius in the transform's x-axis
// Returns: (dx, dy) relative to the canvas centre, already in screen-space.
private fun orbitalScreenOffset(angDeg: Float, ringR: Float): Offset {
    val angRad = angDeg.toDouble() * PI / 180.0
    val rawX   = cos(angRad).toFloat() * ringR
    val rawY   = sin(angRad).toFloat() * ringR * RING_Y_SCALE    // y-scale
    val tiltR  = RING_TILT_DEG.toDouble() * PI / 180.0
    val screenX = (rawX * cos(tiltR) - rawY * sin(tiltR)).toFloat()
    val screenY = (rawX * sin(tiltR) + rawY * cos(tiltR)).toFloat()
    return Offset(screenX, screenY)
}

// ── AIOrb ─────────────────────────────────────────────────────────────────────
@Composable
fun AIOrb(
    state: OrbState = OrbState.IDLE,
    size: Dp = 64.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val t = rememberInfiniteTransition(label = "orb")

    // ── Breathing (Design Bible §1.5.3: 0.99→1.01 at 3.2s for Idle) ──────────
    val breathScale by t.animateFloat(
        initialValue = 0.99f,
        targetValue  = when (state) {
            OrbState.IDLE      -> 1.01f
            OrbState.THINKING  -> 1.07f
            OrbState.SPEAKING  -> 1.05f
            OrbState.ALERT     -> 1.09f
            OrbState.SUCCESS   -> 1.02f
            OrbState.LISTENING -> 1.12f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.IDLE      -> 3200
                    OrbState.THINKING  ->  600
                    OrbState.SPEAKING  ->  900
                    OrbState.ALERT     ->  500
                    OrbState.SUCCESS   -> 1800
                    OrbState.LISTENING ->  350
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    // ── Aura expansion pulse ───────────────────────────────────────────────────
    val auraDuration = if (state == OrbState.LISTENING) 900 else 2600
    val auraMaxScale = if (state == OrbState.LISTENING) 3.2f else 2.3f
    val auraMaxAlpha = if (state == OrbState.LISTENING) 0.65f else 0.42f
    val auraAlpha by t.animateFloat(auraMaxAlpha, 0f,
        infiniteRepeatable(tween(auraDuration, easing = LinearEasing), RepeatMode.Restart), "auraA")
    val auraScale by t.animateFloat(1f, auraMaxScale,
        infiniteRepeatable(tween(auraDuration, easing = LinearEasing), RepeatMode.Restart), "auraS")

    // ── Second pulse ring (LISTENING / SPEAKING only) ─────────────────────────
    val aura2Alpha by t.animateFloat(if (state == OrbState.LISTENING) 0.45f else 0.22f, 0f,
        infiniteRepeatable(tween(auraDuration, easing = LinearEasing, delayMillis = auraDuration / 2), RepeatMode.Restart), "aura2A")
    val aura2Scale by t.animateFloat(1f, auraMaxScale,
        infiniteRepeatable(tween(auraDuration, easing = LinearEasing, delayMillis = auraDuration / 2), RepeatMode.Restart), "aura2S")

    // ── Plasma time — drives all three blob orbits ─────────────────────────────
    // Design Bible §3.5.2: multi-octave noise with curl; approximated via 3 orbiting blobs
    val plasmaT by t.animateFloat(0f, 1f,
        infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), "plasma")

    // ── Orbital ring highlight sweep ───────────────────────────────────────────
    val ringHL by t.animateFloat(0f, 360f,
        infiniteRepeatable(tween(3500, easing = LinearEasing), RepeatMode.Restart), "ringHL")

    // ── Particle orbit ─────────────────────────────────────────────────────────
    val partPhase by t.animateFloat(0f, 360f,
        infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), "part")

    // ── State colour mapping ───────────────────────────────────────────────────
    val orbColor = when (state) {
        OrbState.IDLE      -> AISBlue
        OrbState.THINKING  -> AISBlueLight
        OrbState.SPEAKING  -> AISTeal
        OrbState.ALERT     -> StatusCritical
        OrbState.SUCCESS   -> StatusGood
        OrbState.LISTENING -> Color(0xFFFF3355)
    }
    val ringColor = when (state) {
        OrbState.IDLE      -> AISVioletLight
        OrbState.THINKING  -> NeonBlue
        OrbState.SPEAKING  -> AISTeal
        OrbState.ALERT     -> Color(0xFFFF8C69)
        OrbState.SUCCESS   -> Color(0xFF69FFAB)
        OrbState.LISTENING -> Color(0xFFFF6680)
    }

    // ── Layout ─────────────────────────────────────────────────────────────────
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size * 3.2f)
    ) {

        // ══════════════════════════════════════════════════════════════════════
        // LAYER 1  —  Aura · Chromatic aberration · Back ring arc · Back particles
        // ══════════════════════════════════════════════════════════════════════
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = this.size.width  / 2f
            val cy = this.size.height / 2f
            val c  = Offset(cx, cy)
            val baseR  = size.toPx() / 2f
            val ringR  = baseR * 1.55f
            val strokeW = (baseR * 0.085f).coerceAtLeast(3f)

            // Ambient volumetric glow (Design Bible §2.4.3)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(orbColor.copy(alpha = 0.16f), Color.Transparent),
                    center = c, radius = baseR * 2.6f
                ),
                radius = baseR * 2.6f, center = c
            )

            // Expanding aura ring (Design Bible §1.5.3 Shockwave / Breathing)
            drawCircle(
                color = orbColor.copy(alpha = auraAlpha * 0.45f),
                radius = baseR * auraScale, center = c,
                style = Stroke(width = if (state == OrbState.LISTENING) 2.5f else 1.5f)
            )
            // Second offset pulse ring
            drawCircle(
                color = orbColor.copy(alpha = aura2Alpha * 0.30f),
                radius = baseR * aura2Scale, center = c,
                style = Stroke(width = 1.5f)
            )

            // Chromatic aberration fringe — Design Bible §3.5.5, orb-chromatic-amount 0.025
            // Cyan channel offset left-up, magenta channel offset right-down
            val caR = baseR + 2f
            drawCircle(
                color = Color(0xFF00FFFF).copy(alpha = 0.11f),
                radius = caR, center = Offset(cx - 1.8f, cy - 0.9f),
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = Color(0xFFFF00FF).copy(alpha = 0.07f),
                radius = caR, center = Offset(cx + 1.8f, cy + 0.9f),
                style = Stroke(width = 3f)
            )

            // ── Back half of orbital ring (0° → 180°, behind sphere) ──────────
            withTransform({
                rotate(degrees = RING_TILT_DEG, pivot = c)
                scale(scaleX = 1f, scaleY = RING_Y_SCALE, pivot = c)
            }) {
                val tl = Offset(cx - ringR, cy - ringR)
                val sz = Size(ringR * 2f, ringR * 2f)
                drawArc(color = ringColor.copy(alpha = 0.07f),   0f, 180f, false, tl, sz, style = Stroke(width = strokeW * 2.5f, cap = StrokeCap.Round))
                drawArc(color = ringColor.copy(alpha = 0.18f),   0f, 180f, false, tl, sz, style = Stroke(width = strokeW,         cap = StrokeCap.Round))
            }

            // ── Back particles (angDeg 0–180 = back half of orbit) ────────────
            // Drawn in screen-space so they stay perfect circles.
            for (i in 0 until 6) {
                val angDeg = (partPhase + i * 60f) % 360f
                if (angDeg < 180f) {          // back half
                    val off = orbitalScreenOffset(angDeg, ringR)
                    val pos = Offset(cx + off.x, cy + off.y)
                    drawCircle(color = ringColor.copy(alpha = 0.10f), radius = 1.3f, center = pos)
                }
            }
        }

        // ══════════════════════════════════════════════════════════════════════
        // LAYER 2  —  Sphere (clipped to circle) with plasma noise layer
        // Design Bible §3.2, §3.5.1-2, §3.5.4
        // ══════════════════════════════════════════════════════════════════════
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .scale(breathScale)
                .clip(CircleShape)
                // Rim glow — Design Bible §3.5.6: thin neon edge
                .border(
                    width = 1.5.dp,
                    brush = Brush.sweepGradient(listOf(orbColor, orbColor.copy(alpha = 0.2f), orbColor)),
                    shape = CircleShape
                )
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        ) {
            // All Canvas content is automatically clipped to the circle.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = this.size.width  / 2f
                val cy = this.size.height / 2f
                val c  = Offset(cx, cy)
                val r  = this.size.minDimension / 2f

                // ── Base sphere gradient (Core Sphere layer) ─────────────────
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(orbColor.copy(0.95f), orbColor.copy(0.60f), orbColor.copy(0.18f)),
                        center = c
                    ),
                    radius = r, center = c
                )

                // ── Plasma blob 1 — large, slow (≈ low-frequency octave) ──────
                val b1 = (plasmaT * 2.0 * PI).toFloat()
                val b1x = cx + cos(b1) * (r * 0.30f)
                val b1y = cy + sin(b1) * (r * 0.22f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(0.44f), orbColor.copy(0.13f), Color.Transparent),
                        center = Offset(b1x, b1y), radius = r * 0.58f
                    ),
                    radius = r * 0.58f, center = Offset(b1x, b1y)
                )

                // ── Plasma blob 2 — medium, opposite direction (2nd octave) ───
                val b2 = (-plasmaT * 0.7f * 2.0 * PI + 2.094).toFloat() // +120°
                val b2x = cx + cos(b2) * (r * 0.22f)
                val b2y = cy + sin(b2) * (r * 0.17f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(orbColor.copy(0.52f), Color.Transparent),
                        center = Offset(b2x, b2y), radius = r * 0.42f
                    ),
                    radius = r * 0.42f, center = Offset(b2x, b2y)
                )

                // ── Plasma blob 3 — small, fast highlight (3rd octave) ─────────
                val b3 = (plasmaT * 1.3f * 2.0 * PI + 4.189).toFloat() // +240°
                val b3x = cx + cos(b3) * (r * 0.14f)
                val b3y = cy + sin(b3) * (r * 0.10f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(0.68f), Color.Transparent),
                        center = Offset(b3x, b3y), radius = r * 0.28f
                    ),
                    radius = r * 0.28f, center = Offset(b3x, b3y)
                )

                // ── Specular highlight (top-left, simulates key light) ─────────
                // Design Bible §2.4.2: key light top-left
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(0.80f), orbColor.copy(0.38f), Color.Transparent),
                        center = Offset(cx - r * 0.18f, cy - r * 0.18f),
                        radius = r * 0.36f
                    ),
                    radius = r * 0.36f,
                    center = Offset(cx - r * 0.18f, cy - r * 0.18f)
                )
            }
        }

        // ══════════════════════════════════════════════════════════════════════
        // LAYER 3  —  Front ring arc · Front particles
        // ══════════════════════════════════════════════════════════════════════
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = this.size.width  / 2f
            val cy = this.size.height / 2f
            val c  = Offset(cx, cy)
            val baseR  = size.toPx() / 2f
            val ringR  = baseR * 1.55f
            val strokeW = (baseR * 0.085f).coerceAtLeast(3f)

            // ── Front half of orbital ring (180° → 360°, in front of sphere) ──
            withTransform({
                rotate(degrees = RING_TILT_DEG, pivot = c)
                scale(scaleX = 1f, scaleY = RING_Y_SCALE, pivot = c)
            }) {
                val tl = Offset(cx - ringR, cy - ringR)
                val sz = Size(ringR * 2f, ringR * 2f)
                // Glow pass
                drawArc(color = ringColor.copy(alpha = 0.22f), 180f, 180f, false, tl, sz, style = Stroke(width = strokeW * 2.8f, cap = StrokeCap.Round))
                // Bright arc
                drawArc(color = ringColor.copy(alpha = 0.85f), 180f, 180f, false, tl, sz, style = Stroke(width = strokeW,        cap = StrokeCap.Round))
                // Travelling specular highlight
                val spotStart = 185f + ringHL % 180f
                drawArc(color = Color.White.copy(alpha = 0.72f), spotStart, 28f, false, tl, sz, style = Stroke(width = strokeW * 0.55f, cap = StrokeCap.Round))
            }

            // ── Front particles (angDeg 180–360 = front half) ────────────────
            // Screen-space circles for consistent size regardless of transform.
            for (i in 0 until 6) {
                val angDeg = (partPhase + i * 60f) % 360f
                if (angDeg >= 180f) {         // front half
                    val off = orbitalScreenOffset(angDeg, ringR)
                    val pos = Offset(cx + off.x, cy + off.y)

                    // Depth factor: 1.0 at angDeg=270 (directly in front), 0 at 180/360
                    val angRad = angDeg.toDouble() * PI / 180.0
                    val depth  = (-sin(angRad)).toFloat().coerceIn(0f, 1f)
                    val alpha  = 0.28f + 0.52f * depth
                    val pSize  = 1.4f + 2.6f * depth

                    // Soft glow halo
                    drawCircle(color = ringColor.copy(alpha = alpha * 0.32f), radius = pSize * 2.8f, center = pos)
                    // Particle core
                    drawCircle(color = ringColor.copy(alpha = alpha),          radius = pSize,        center = pos)
                }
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
                    OrbState.IDLE      -> AISBlue
                    OrbState.THINKING  -> AISBlueLight
                    OrbState.SPEAKING  -> AISTeal
                    OrbState.ALERT     -> StatusCritical
                    OrbState.SUCCESS   -> StatusGood
                    OrbState.LISTENING -> Color(0xFFFF3355)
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
