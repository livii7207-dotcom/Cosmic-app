package com.ais.vehiclediagnostics.presentation.components

import kotlinx.coroutines.launch

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import com.ais.vehiclediagnostics.presentation.theme.RajdhaniFamily
import kotlin.math.abs

/**
 * Exact lightweight non-bold "Automotive Intelligence" wordmark:
 * brighter cyan 'A', light silver 'utomotive ', brighter violet 'I', light silver 'ntelligence'.
 */
fun automotiveIntelligenceLabel(): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(color = Color(0xFF22D3EE), fontWeight = FontWeight.Normal)) { append("A") }
    withStyle(SpanStyle(color = Color(0xFFCBD5E1), fontWeight = FontWeight.Normal)) { append("utomotive ") }
    withStyle(SpanStyle(color = Color(0xFFA78BFA), fontWeight = FontWeight.Normal)) { append("I") }
    withStyle(SpanStyle(color = Color(0xFFCBD5E1), fontWeight = FontWeight.Normal)) { append("ntelligence") }
}

/**
 * Heavy machined brushed metal-glass surface with horizontal metallic grain,
 * diagonal liquid sheen, and glowing accent-tinted specular bevel rim.
 */
fun Modifier.brushedMetalGlass(
    accentColor: Color,
    cornerRadius: Dp = 14.dp,
    // <1 = more transparent smoked glass (floating slab: carousel behind
    // shows through, blurred). 1 = home-card density.
    translucency: Float = 1f,
    // Liv: home cards tint their glass to their icon image's own
    // background color, so the icon rectangle disappears into the card.
    // Null keeps the standard graphite glass everywhere else.
    baseTint: Color? = null
): Modifier = this.drawWithCache {
    val r = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
    val baseFill = if (baseTint != null) Brush.linearGradient(
        colors = listOf(
            lerp(baseTint, Color.White, 0.14f).copy(alpha = 1f * translucency),
            baseTint.copy(alpha = 1f * translucency),
            lerp(baseTint, Color.Black, 0.38f).copy(alpha = 1f * translucency)
        ),
        start = Offset.Zero,
        end = Offset(size.width, size.height)
    ) else Brush.linearGradient(
        colors = listOf(
            Color(0xFF141821).copy(alpha = 0.72f * translucency),
            Color(0xFF0A0D13).copy(alpha = 0.78f * translucency),
            Color(0xFF05070B).copy(alpha = 0.84f * translucency)
        ),
        start = Offset.Zero,
        end = Offset(size.width, size.height)
    )
    val diagonalSheen = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.11f),
            Color.Transparent,
            accentColor.copy(alpha = 0.09f),
            Color.Transparent
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height * 0.85f)
    )
    // Sharp intentional rim (Profile target): crisp accent-to-white
    // bevel visible on every edge, not fading out bottom-right.
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.95f),
            Color.White.copy(alpha = 0.70f),
            accentColor.copy(alpha = 0.60f),
            Color.White.copy(alpha = 0.45f)
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height)
    )
    val grainStep = 3.dp.toPx()
    val strokePx = 1.5.dp.toPx()

    onDrawBehind {
        drawRoundRect(brush = baseFill, cornerRadius = r)
        var y = grainStep
        var idx = 0
        while (y < size.height) {
            val alpha = if (idx % 3 == 0) 0.075f else 0.035f
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(1f, y),
                end = Offset(size.width - 1f, y),
                strokeWidth = 0.8f
            )
            y += grainStep
            idx++
        }
        drawRoundRect(brush = diagonalSheen, cornerRadius = r)
        // Soft accent halo just outside the crisp rim.
        drawRoundRect(
            color = accentColor.copy(alpha = 0.32f),
            cornerRadius = r,
            style = Stroke(width = 3.5.dp.toPx())
        )
        drawRoundRect(
            brush = rimBrush,
            cornerRadius = r,
            style = Stroke(width = strokePx)
        )
        // Inner top highlight + bottom shade (glass recipe, no extra glow).
        drawLine(Color.White.copy(alpha = 0.20f), Offset(cornerRadius.toPx(), 1.5f), Offset(size.width - cornerRadius.toPx(), 1.5f), 1f, StrokeCap.Round)
        drawLine(Color.Black.copy(alpha = 0.35f), Offset(cornerRadius.toPx(), size.height - 1.5f), Offset(size.width - cornerRadius.toPx(), size.height - 1.5f), 1f, StrokeCap.Round)
    }
}


/**
 * AI chat pill surface (Liv): smoked brushed metal-glass, translucent so
 * stars/carousel show through, with a glowing cyan -> violet border.
 * Chain BEFORE `.clip(...)` so the outer glow halo is not clipped away.
 * [glowBoost] > 1 while listening.
 */
fun Modifier.metalGlassPill(glowBoost: Float = 1f): Modifier = this.drawWithCache {
    val cyan = Color(0xFF38BDF8)
    val violet = Color(0xFF8B5CF6)
    val r = CornerRadius(size.height / 2f, size.height / 2f)
    val pillPath = Path().apply {
        addRoundRect(RoundRect(Rect(Offset.Zero, size), r))
    }
    // Smoked graphite metal-glass: translucent, lighter top-left.
    val baseFill = Brush.linearGradient(
        colors = listOf(
            Color(0xFF1C222E).copy(alpha = 0.32f),
            Color(0xFF0C1018).copy(alpha = 0.40f),
            Color(0xFF05070B).copy(alpha = 0.48f)
        ),
        start = Offset.Zero,
        end = Offset(size.width, size.height)
    )
    val diagonalSheen = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.24f),
            Color.Transparent,
            cyan.copy(alpha = 0.16f),
            violet.copy(alpha = 0.18f),
            Color.Transparent
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height)
    )
    val topGlass = Brush.verticalGradient(
        colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
        startY = 0f,
        endY = size.height * 0.55f
    )
    fun glowBrush(alpha: Float) = Brush.horizontalGradient(
        colors = listOf(
            cyan.copy(alpha = (alpha * glowBoost).coerceAtMost(1f)),
            Color.White.copy(alpha = (alpha * 0.45f * glowBoost).coerceAtMost(1f)),
            violet.copy(alpha = (alpha * glowBoost).coerceAtMost(1f))
        )
    )
    val rimBrush = Brush.horizontalGradient(
        colors = listOf(
            cyan.copy(alpha = 0.98f),
            Color.White.copy(alpha = 0.60f),
            violet.copy(alpha = 0.98f)
        )
    )
    val grainStep = 3.dp.toPx()

    onDrawBehind {
        // Glowing border halo: layered strokes fading outward,
        // cyan on the left melting into violet on the right.
        drawRoundRect(brush = glowBrush(0.16f), cornerRadius = r, style = Stroke(width = 10.dp.toPx()))
        drawRoundRect(brush = glowBrush(0.26f), cornerRadius = r, style = Stroke(width = 6.dp.toPx()))
        drawRoundRect(brush = glowBrush(0.40f), cornerRadius = r, style = Stroke(width = 3.5.dp.toPx()))
        // Metal-glass body.
        drawRoundRect(brush = baseFill, cornerRadius = r)
        clipPath(pillPath) {
            // Brushed-metal grain.
            var y = grainStep
            var idx = 0
            while (y < size.height) {
                val alpha = if (idx % 3 == 0) 0.050f else 0.022f
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 0.8f
                )
                y += grainStep
                idx++
            }
            drawRect(brush = diagonalSheen)
            drawRect(brush = topGlass)
        }
        // Crisp glowing rim + inner glass hairline.
        drawRoundRect(brush = rimBrush, cornerRadius = r, style = Stroke(width = 2.dp.toPx()))
        drawRoundRect(
            color = Color.White.copy(alpha = 0.20f),
            topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
            size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
            cornerRadius = CornerRadius(r.x - 1.5.dp.toPx(), r.y - 1.5.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

/**
 * Glossy obsidian floor reflection rendered immediately beneath a card slab.
 * Chain BEFORE `.clip(...)` so the reflection extends outside the card bounds.
 */
fun Modifier.floorReflection(
    accentColor: Color,
    cornerRadius: Dp = 14.dp
): Modifier = this.drawWithCache {
    val h = 96.dp.toPx()
    val reflectionBrush = Brush.verticalGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.34f),
            Color.White.copy(alpha = 0.16f),
            Color.Transparent
        ),
        startY = size.height,
        endY = size.height + h
    )
    val r = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
    val gap = 2.dp.toPx()
    onDrawBehind {
        drawRoundRect(
            brush = reflectionBrush,
            topLeft = Offset(size.width * 0.03f, size.height + gap),
            size = Size(size.width * 0.94f, h),
            cornerRadius = r
        )
    }
}

/**
 * Rectangular machined floating slab (14.dp corners) with top grabber pull-down
 * to dismiss. Intentionally omits any back arrow button.
 */
@Composable
fun SpatialFloatingCard(
    accentColor: Color,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val dragY = remember { FingerFloat(0f) }
    var dragStartY by remember { mutableStateOf(0f) }
    val scope = rememberCoroutineScope()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 0.dp, vertical = 6.dp)
            .graphicsLayer { translationY = dragY.value.coerceAtLeast(0f) }
            .clip(RoundedCornerShape(14.dp))
            .brushedMetalGlass(accentColor = accentColor, cornerRadius = 14.dp, translucency = 0.78f)
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        // Grabber strip: full-width swipe-down handle on EVERY expanded
        // page. Slab follows the finger 1:1, springs back if released
        // early, dismisses past the threshold. Own gesture area so page
        // scrolling inside never steals it.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .cosmicFingerDrag(
                    horizontal = false,
                    onDragStart = { dragStartY = dragY.value },
                    onDrag = { totalPx ->
                        dragY.snapTo((dragStartY + totalPx).coerceAtLeast(0f))
                    },
                    onDragEnd = {
                        if (dragY.value > 150f) {
                            onDismiss()
                            scope.launch {
                                kotlinx.coroutines.delay(450)
                                dragY.snapTo(0f)
                            }
                        } else {
                            scope.launch { dragY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
                        }
                    },
                    onDragCancel = {
                        scope.launch { dragY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
                    }
                )
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.width(52.dp).height(5.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.45f))
            )
        }
        Spacer(Modifier.height(4.dp))
        content()
    }
}

/**
 * Full edge-to-edge glowing curved hairline gauge arc + calibrated micro-ticks,
 * paired with an AnimatedContent cross-fade 3-stat strip keyed on [hudKey]
 * (snapped module index) so status labels NEVER collide or double-render mid-swipe.
 */
@Composable
fun SlimOrbitalGaugeArc(
    hudKey: Any,
    accentColor: Color,
    stats: Triple<String, String, String>,
    carouselProgress: Float = 0f,
    snappedIndex: Int = 0,
    moduleCount: Int = 6,
    pulse: Boolean = false,
    sweepFraction: Float? = null,
    alertDot: Boolean = false,
    breathe: Boolean = false,
    onTap: (() -> Unit)? = null,
    slim: Float = 0f,
    modifier: Modifier = Modifier
) {
    // slim 0 = stretched deep arc (home); 1 = slimmer arc (AI chat open,
    // frees vertical space so the chat slab is taller).
    val slimF = slim.coerceIn(0f, 1f)
    val pulseAlpha by rememberInfiniteTransition(label = "arc_pulse").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable<Float>(
            animation = tween<Float>(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arc_pulse_a"
    )
    val accent by animateColorAsState(accentColor, spring(dampingRatio = 0.82f, stiffness = 260f), label = "arc_accent")
    Column(
        modifier = modifier.fillMaxWidth().then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Deep gauge arc matching Liv's reference: peak ~5.5% from screen top,
        // ends ~17% down at the edges, dots inside the arc under the peak,
        // HUD strip directly below (~15.5%). 92dp canvas, not a flat 34dp line.
        Box(modifier = Modifier.fillMaxWidth().height(76.dp + (50.dp - 76.dp) * slimF)) {
        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val w = size.width
            val h = size.height
            val startY = h * 0.96f
            // Quadratic midpoint y = (startY + controlY) / 2 ~= 9dp: tall deep curve.
            val controlY = -h * 0.76f

            val arcPath = Path().apply {
                moveTo(0f, startY)
                quadraticTo(w * 0.5f, controlY, w, startY)
            }

            // Wide soft ambient halo
            drawPath(
                path = arcPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        accent.copy(alpha = 0.34f * if (pulse) pulseAlpha else if (breathe) 0.72f + 0.28f * pulseAlpha else 1f),
                        accent.copy(alpha = 0.55f * if (pulse) pulseAlpha else 1f),
                        accent.copy(alpha = 0.34f),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = (16.dp + (10.dp - 16.dp) * slimF).toPx(), cap = StrokeCap.Round)
            )

            // Crisp metallic glowing curved hairline
            drawPath(
                path = arcPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.10f),
                        accent.copy(alpha = 0.92f),
                        androidx.compose.ui.graphics.lerp(accent, Color.White, 0.38f),
                        accent.copy(alpha = 0.92f),
                        accent.copy(alpha = 0.10f)
                    )
                ),
                style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Calibrated micro-ticks distributed smoothly across the curve
            val frac = carouselProgress - kotlin.math.round(carouselProgress)
            val needleT = (0.5f + frac * 0.36f).coerceIn(0.18f, 0.82f)
            val tickCount = 31
            for (i in 0 until tickCount) {
                val t = i.toFloat() / (tickCount - 1)
                val inv = 1f - t
                val x = 2f * inv * t * (w * 0.5f) + t * t * w
                val y = inv * inv * startY + 2f * inv * t * controlY + t * t * startY
                val major = i % 5 == 0
                val nearNeedle = abs(t - needleT) < 0.035f
                val tickLen = (if (nearNeedle) 16.dp else if (major) 13.dp else 8.dp).toPx() * (1f - 0.38f * slimF)
                val edgeFade = (1f - abs(t - 0.5f) * 1.65f).coerceIn(0.12f, 1f)
                drawLine(
                    color = (if (major || nearNeedle) accent else Color.White)
                        .copy(alpha = edgeFade * if (nearNeedle) 1f else if (major) 0.90f else 0.42f),
                    start = Offset(x, y + 3.dp.toPx()),
                    end = Offset(x, y + 3.dp.toPx() + tickLen),
                    strokeWidth = if (major) 2.4.dp.toPx() else 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Live sweep: bright segment from arc start to current value.
            sweepFraction?.let { sf ->
                val endT = (0.18f + sf.coerceIn(0f, 1f) * 0.64f)
                val sweep = Path()
                var i = 0
                while (i <= 40) {
                    val t = 0.18f + (endT - 0.18f) * i / 40f
                    val inv = 1f - t
                    val x = 2f * inv * t * (w * 0.5f) + t * t * w
                    val y = inv * inv * startY + 2f * inv * t * controlY + t * t * startY
                    if (i == 0) sweep.moveTo(x, y) else sweep.lineTo(x, y)
                    i++
                }
                drawPath(sweep, accent.copy(alpha = 0.95f), style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round))
                // Bright endpoint gives the live sweep a precise instrument-like finish.
                val endInv = 1f - endT
                val endX = 2f * endInv * endT * (w * 0.5f) + endT * endT * w
                val endY = endInv * endInv * startY + 2f * endInv * endT * controlY + endT * endT * startY
                drawCircle(accent.copy(alpha = 0.20f), 8.dp.toPx(), Offset(endX, endY))
                drawCircle(Color.White.copy(alpha = 0.92f), 2.2.dp.toPx(), Offset(endX, endY))
            }
            // Needle triangle moves with carousel progress along arc.
            val peakX = 2f * (1f - needleT) * needleT * (w * 0.5f) + needleT * needleT * w
            val peakY = (1f - needleT) * (1f - needleT) * startY + 2f * (1f - needleT) * needleT * controlY + needleT * needleT * startY
            val tri = Path().apply {
                moveTo(peakX, peakY - 2.dp.toPx())
                lineTo(peakX - 4.5.dp.toPx(), peakY - 8.dp.toPx())
                lineTo(peakX + 4.5.dp.toPx(), peakY - 8.dp.toPx())
                close()
            }
            drawCircle(accent.copy(alpha = 0.24f), 10.dp.toPx(), Offset(peakX, peakY - 5.dp.toPx()))
            drawPath(path = tri, color = accent)
            drawCircle(Color.White.copy(alpha = 0.88f), 1.5.dp.toPx(), Offset(peakX, peakY - 5.dp.toPx()))
            if (alertDot) {
                drawCircle(Color(0xFFEF4444), radius = 4.dp.toPx(), center = Offset(peakX + 10.dp.toPx(), peakY - 6.dp.toPx()))
                drawCircle(Color.White, radius = 1.4.dp.toPx(), center = Offset(peakX + 10.dp.toPx(), peakY - 6.dp.toPx()))
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 34.dp + (22.dp - 34.dp) * slimF)
        ) {
            repeat(3) { i -> val activeDot = ((snappedIndex % moduleCount) + moduleCount) % moduleCount % 3; Box(Modifier.size(if (i == activeDot) 8.dp else 7.dp).clip(CircleShape).background(if (i == activeDot) accent else Color.White.copy(alpha = 0.35f))) }
        }
        }
        AnimatedContent(
            targetState = Pair(hudKey, stats),
            transitionSpec = { if (initialState.first != targetState.first) fadeIn(tween(180)) togetherWith fadeOut(tween(120)) else fadeIn(tween(0)) togetherWith fadeOut(tween(0)) },
            label = "hud_stats_fade",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) { (_, currentStats) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${currentStats.first} | ${currentStats.second} | ${currentStats.third}",
                    color = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.55f),
                    fontFamily = RajdhaniFamily,
                    fontSize = (17f - 1.5f * slimF).sp,
                    fontWeight = FontWeight.SemiBold,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    letterSpacing = (1.15f - 0.4f * slimF).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Single reusable liquid-glass "Automotive Intelligence" capsule bar.
 * Used at the bottom of Home/floating cards AND inside the ORION chat sheet
 * (never shown twice simultaneously).
 */
@Composable
fun AutomotiveIntelCapsule(
    onClick: () -> Unit,
    onMicClick: () -> Unit,
    onPlusClick: (() -> Unit)? = null,
    onSwipeUp: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val label = automotiveIntelligenceLabel()

    var swipeFired by remember { mutableStateOf(false) }
    val swipeModifier = if (onSwipeUp != null) {
        Modifier.cosmicFingerDrag(
            horizontal = false,
            onDragStart = { swipeFired = false },
            onDrag = { totalPx ->
                if (totalPx < -28f && !swipeFired) {
                    swipeFired = true
                    onSwipeUp()
                }
            }
        )
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .metalGlassPill()
            .clip(CircleShape)
            .then(swipeModifier)
            .pressClickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Liv: left + menu pulls up existing sparkle functions.
        Box(
            modifier = Modifier.size(36.dp).clip(CircleShape)
                .pressClickable { (onPlusClick ?: onClick)() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Functions menu",
                tint = Color(0xFF22D3EE),
                modifier = Modifier.size(26.dp).graphicsLayer { shadowElevation = 16f; ambientShadowColor = Color(0xFF22D3EE); spotShadowColor = Color(0xFF8B5CF6) }
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            fontSize = 20.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .pressClickable(onClick = onMicClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = "Voice prompt",
                tint = Color(0xFFA78BFA),
                modifier = Modifier.size(22.dp).graphicsLayer { shadowElevation = 12f; ambientShadowColor = Color(0xFF8B5CF6); spotShadowColor = Color(0xFF22D3EE) }
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(46.dp)
                .metalGlassPill()
                .clip(CircleShape)
                .pressClickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Send,
                contentDescription = "Ask ORION",
                tint = Color(0xFFFFFFFF),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

// Compatibility aliases for existing callers (exact file above unchanged).
fun automotiveIntelText(): AnnotatedString = automotiveIntelligenceLabel()
val CosmicMachinedCorner: Dp = 14.dp
@Composable
fun CosmicActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, accent: Color, modifier: Modifier = Modifier, subtitle: String? = null, onClick: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha=0.05f)).border(1.dp, accent.copy(alpha=0.28f), RoundedCornerShape(14.dp)).pressClickable(onClick=onClick).padding(14.dp,12.dp), verticalAlignment=Alignment.CenterVertically) {
        Icon(icon,null,tint=accent,modifier=Modifier.size(20.dp)); Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) { Text(title,color=CosmicTokens.TextPrimary,fontSize=14.sp,fontWeight=FontWeight.SemiBold); if(subtitle!=null) Text(subtitle,color=CosmicTokens.TextSecondary,fontSize=12.sp) }
    }
}
@Composable
fun LivePillButton(label: String, accent: Color, modifier: Modifier = Modifier, filled: Boolean = true, onClick: () -> Unit = {}) {
    Box(modifier.height(48.dp).clip(CircleShape).then(if(filled) Modifier.background(accent) else Modifier.border(1.dp,accent.copy(alpha=0.65f),CircleShape)).pressClickable(onClick=onClick).padding(horizontal=18.dp),contentAlignment=Alignment.Center){Text(label,color=if(filled)Color.Black else accent,fontSize=14.sp,fontWeight=FontWeight.Bold,maxLines=1)}
}
@Composable
fun CosmicGrabber(accent: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(48.dp).clickable(onClick={}),contentAlignment=Alignment.Center){Box(Modifier.width(42.dp).height(4.dp).clip(CircleShape).background(accent.copy(alpha=0.75f)))}
}

/** Staggered fade/slide entrance for floating-page sections. */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(index * 70L); shown = true }
    val p by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.82f, stiffness = 300f), label = "stagger$index")
    return this.graphicsLayer { alpha = p; translationY = (1f - p) * 42f; scaleX = 0.97f + 0.03f * p; scaleY = 0.97f + 0.03f * p }
}

/** IRL hero art cropped from Liv's exact target images (assets/<name>.b64). */
@Composable
fun FloatingHero(asset: String, accent: Color, modifier: Modifier = Modifier, height: Dp = 218.dp) {
    val context = LocalContext.current
    val bmp by produceState<android.graphics.Bitmap?>(null, asset) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val enc = context.assets.open("$asset.b64").bufferedReader().use { it.readText() }
                val bytes = android.util.Base64.decode(enc, android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }
    val image = bmp
    Box(modifier.fillMaxWidth().height(height)) {
        if (image != null) Image(image.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}
