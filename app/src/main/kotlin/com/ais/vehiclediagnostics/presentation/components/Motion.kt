package com.ais.vehiclediagnostics.presentation.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.ais.vehiclediagnostics.presentation.theme.AISBlue
import kotlinx.coroutines.launch

// ── Premium motion ───────────────────────────────────────────────────────────
// One shared motion language for the whole app: springy presses, soft
// staggered entrances, an animated score ring and a quiet sheen on the
// Ask ORION bar. Everything here is cheap — alpha, translation and scale
// on the GPU — no blur or shadow animation, so the smooth 60fps scrolling
// Liv asked for is untouched. Nothing here adds a visual element: it only
// moves what already exists.
//
// Reduced motion: motionEnabled() reads the system animator-duration
// scale. When the user (or developer options) turns animations off, the
// entrances and ring snap to their end state and the sheen goes static
// instead of animating.

/**
 * True unless the system animator-duration scale is 0 (animations off).
 * Read once per composition; the value does not change while the app runs.
 */
@Composable
fun motionEnabled(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) != 0f
    }
}

/**
 * A restrained moving specular highlight for existing glass surfaces.
 * It adds light, not a new UI element; it is clipped by the caller's existing card shape.
 * The sweep uses a single draw pass and stops when system motion is disabled.
 */
@Composable
fun Modifier.cosmicGlassSheen(
    accentColor: Color,
    intensity: Float = 0.24f,
    enabled: Boolean = true
): Modifier {
    if (!enabled || !motionEnabled()) return this
    val transition = rememberInfiniteTransition(label = "cosmic_glass_sheen")
    val phase by transition.animateFloat(
        initialValue = -0.55f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cosmic_glass_sheen_phase"
    )
    val alpha = intensity.coerceIn(0f, 0.55f)
    return this.drawWithCache {
        val band = size.width * 0.30f
        val startX = size.width * phase
        val sheen = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = alpha * 0.42f),
                accentColor.copy(alpha = alpha * 0.22f),
                Color.Transparent
            ),
            start = Offset(startX, 0f),
            end = Offset(startX + band, size.height)
        )
        onDrawWithContent {
            drawContent()
            drawRect(brush = sheen, blendMode = BlendMode.Screen)
        }
    }
}

/**
 * Pressable: a tap target with a subtle spring press-scale (shrinks to
 * 0.97 while pressed, springs back on release) and optional haptic
 * feedback on the tap. Keeps the normal ripple and accessibility of
 * clickable — the scale is layered on top, not a replacement.
 *
 * Use for the big cards and primary actions. [haptic] is for the
 * primary actions only (scan, program key) — small, tasteful, not buzzy.
 */
@Composable
fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    haptic: Boolean = false,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = pressScale(interactionSource)
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    if (haptic) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onClick()
                }
            )
    ) { content() }
}

/**
 * Press-scale for a Material3 Button, which already owns its own
 * interaction source. Remember one [MutableInteractionSource], pass it to
 * the Button's interactionSource parameter, and apply the returned
 * modifier to the Button:
 *
 *     val pressSource = remember { MutableInteractionSource() }
 *     Button(
 *         interactionSource = pressSource,
 *         modifier = Modifier.then(rememberPressScaleModifier(pressSource)),
 *         ...
 *     )
 */
@Composable
fun rememberPressScaleModifier(
    interactionSource: MutableInteractionSource
): Modifier {
    val scale = pressScale(interactionSource)
    return Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
}

/** The one press animation: spring shrink to 0.97, back on release. */
@Composable
internal fun pressScale(interactionSource: MutableInteractionSource): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val enabled = motionEnabled()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "press_scale"
    )
    return scale
}

@Composable
fun Modifier.pressClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    interactionSource: MutableInteractionSource? = null,
    onClick: () -> Unit
): Modifier = pressClickable(enabled, onClickLabel, role, interactionSource, LocalIndication.current, onClick)

@Composable
fun Modifier.pressClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    interactionSource: MutableInteractionSource? = null,
    indication: Indication?,
    onClick: () -> Unit
): Modifier {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val scale = pressScale(source)
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(
            interactionSource = source,
            indication = indication,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onClick = onClick
        )
}

/**
 * Staggered home entrance: the item fades in and slides up 28px.
 * [index] staggers the start by 45ms per card, so the whole sequence
 * lands in under ~600ms (last card: 6 × 45ms + 300ms = 570ms). When
 * [visible] is already true — e.g. the item scrolls back into view —
 * there is nothing to animate, so nothing replays on scroll. When
 * [enabled] is false (reduced motion), this is a no-op and the item is
 * simply shown.
 */
@Composable
fun Modifier.staggeredEntrance(
    visible: Boolean,
    index: Int,
    enabled: Boolean
): Modifier {
    if (!enabled) return this
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = 300,
            delayMillis = index * 45,
            easing = FastOutSlowInEasing
        ),
        label = "entrance_alpha_$index"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 28f,
        animationSpec = tween(
            durationMillis = 300,
            delayMillis = index * 45,
            easing = FastOutSlowInEasing
        ),
        label = "entrance_offset_$index"
    )
    return this.graphicsLayer {
        this.alpha = alpha
        translationY = offsetY
    }
}

/**
 * Animated health score: the ring sweeps in on a soft spring and the
 * number counts up over ~650ms whenever [score] changes (first load,
 * or a new scan). Returns (ring fraction 0–1, displayed number).
 * When [enabled] is false the values snap straight to the target.
 * When [score] is null both values are 0 — the caller shows "—".
 */
@Composable
fun rememberAnimatedScore(score: Int?, enabled: Boolean): Pair<Float, Int> {
    val ringProgress = remember { Animatable(0f) }
    val numberProgress = remember { Animatable(0f) }
    LaunchedEffect(score) {
        val targetFraction = (score ?: 0) / 100f
        val targetNumber = (score ?: 0).toFloat()
        if (enabled) {
            launch {
                ringProgress.animateTo(
                    targetFraction,
                    spring(dampingRatio = 0.85f, stiffness = 140f)
                )
            }
            launch {
                numberProgress.animateTo(
                    targetNumber,
                    tween(durationMillis = 650, easing = FastOutSlowInEasing)
                )
            }
        } else {
            ringProgress.snapTo(targetFraction)
            numberProgress.snapTo(targetNumber)
        }
    }
    return ringProgress.value to numberProgress.value.toInt()
}

/**
 * The Ask ORION bar's border brush: the same violet-to-cyan gradient as
 * the static bar, but with its bright cyan centre drifting slowly
 * left-to-right across the bar (one pass every ~4.2s). Quiet on
 * purpose — the hues never change, only the highlight moves. When
 * [enabled] is false the static gradient is returned and nothing ticks.
 * [widthPx] is the bar's width in pixels (from BoxWithConstraints).
 */
@Composable
fun orionSheenBrush(widthPx: Float, enabled: Boolean): Brush {
    val staticBrush = Brush.horizontalGradient(listOf(AISBlue, Color(0xFF4DD8FF)))
    val infiniteTransition = rememberInfiniteTransition(label = "orion_sheen")
    val position by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen_position"
    )
    if (!enabled) return staticBrush
    val bandStart = (position * 3f - 1f) * widthPx
    return Brush.linearGradient(
        colors = listOf(AISBlue, Color(0xFF4DD8FF), AISBlue),
        start = Offset(bandStart, 0f),
        end = Offset(bandStart + widthPx, 0f)
    )
}
