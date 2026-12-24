package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Finger-tracked float: drags write the value synchronously in the
 * pointer callback (same frame as the touch event), instead of
 * launching a coroutine per move event whose snapTo could queue up,
 * read a stale value, and lose finger distance. Settle animations
 * (spring back / fling to target) still run through Animatable and
 * write into the same state; a generation counter makes a new drag
 * or snap instantly win over a still-running settle.
 */
class FingerFloat(initial: Float) {
    private val state = mutableFloatStateOf(initial)
    private var generation = 0

    val value: Float get() = state.floatValue

    fun snapTo(targetValue: Float) {
        generation++
        state.floatValue = targetValue
    }

    suspend fun animateTo(
        targetValue: Float,
        animationSpec: AnimationSpec<Float>,
        initialVelocity: Float = 0f
    ) {
        val gen = ++generation
        val anim = Animatable(state.floatValue)
        anim.animateTo(targetValue, animationSpec, initialVelocity) {
            if (gen == generation) state.floatValue = value
        }
        if (gen == generation) state.floatValue = targetValue
    }
}

/**
 * 1:1 finger drag with no lost distance.
 *
 * Stock detectHorizontal/VerticalDragGestures wait out the full
 * touch slop and throw that distance away, so the surface starts
 * moving late and then jumps to catch up. This detector starts
 * after a small axis-dominant threshold (taps and cross-axis
 * scrolls still win below it) and reports the TOTAL delta from
 * touch-down, so the surface is exactly under the finger from the
 * first frame it moves. Historical move samples feed the velocity
 * tracker so fling velocity matches the real finger speed.
 */
fun Modifier.cosmicFingerDrag(
    horizontal: Boolean,
    key: Any? = Unit,
    onDragStart: (Offset) -> Unit = {},
    onDrag: (totalDeltaPx: Float) -> Unit,
    onDragEnd: (velocityPxPerSec: Float) -> Unit = {},
    onDragCancel: () -> Unit = {},
    onTap: ((Offset) -> Unit)? = null
): Modifier = pointerInput(horizontal, key) {
    val startThreshold = 5.dp.toPx()
    awaitPointerEventScope {
        while (true) {
            val down = awaitPointerEvent(PointerEventPass.Initial).changes
                .firstOrNull { it.pressed && !it.previousPressed } ?: continue
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            var dragging = false
            var cancelled = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) { cancelled = true; break }
                if ((!change.pressed && change.previousPressed)) {
                    if (dragging) {
                        tracker.addPosition(change.uptimeMillis, change.position)
                        val v = tracker.calculateVelocity()
                        onDragEnd(if (horizontal) v.x else v.y)
                    } else if (onTap != null &&
                        (change.position - down.position).getDistance() <= startThreshold
                    ) {
                        onTap(change.position)
                    }
                    break
                }
                for (h in change.historical) tracker.addPosition(h.uptimeMillis, h.position)
                tracker.addPosition(change.uptimeMillis, change.position)
                val total = change.position - down.position
                if (!dragging) {
                    val main = if (horizontal) abs(total.x) else abs(total.y)
                    val cross = if (horizontal) abs(total.y) else abs(total.x)
                    // Axis-dominant + small threshold: a tap, a
                    // cross-axis scroll, or a child click still wins.
                    if (main > startThreshold && main > cross * 1.15f) {
                        dragging = true
                        onDragStart(down.position)
                    } else if (cross > startThreshold * 2.2f && cross > main) {
                        break // cross-axis gesture: not ours
                    }
                }
                if (dragging) {
                    change.consume()
                    onDrag(if (horizontal) total.x else total.y)
                }
            }
            if (dragging && cancelled) onDragCancel()
        }
    }
}

/**
 * Orbit/pinch with the same no-lost-distance rule: one finger
 * orbits 1:1 from touch-down after a small threshold, two fingers
 * pinch by their live distance ratio. Replaces
 * detectTransformGestures, which waits out touch slop before the
 * model starts moving.
 */
fun Modifier.cosmicFingerTransform(
    onTransform: (panDelta: Offset, zoomChange: Float) -> Unit
): Modifier = pointerInput(Unit) {
    val startThreshold = 5.dp.toPx()
    awaitPointerEventScope {
        while (true) {
            val down = awaitPointerEvent(PointerEventPass.Initial).changes
                .firstOrNull { it.pressed && !it.previousPressed } ?: continue
            var dragging = false
            var lastCentroid = down.position
            var lastSpan = 0f
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) break
                val centroid = pressed.fold(Offset.Zero) { acc, c -> acc + c.position } /
                    pressed.size.toFloat()
                val span = if (pressed.size >= 2) {
                    (pressed[0].position - pressed[1].position).getDistance()
                } else 0f
                if (!dragging) {
                    if ((centroid - down.position).getDistance() > startThreshold ||
                        (span > 0f && lastSpan > 0f && abs(span - lastSpan) > startThreshold)
                    ) {
                        dragging = true
                        // Report the full distance from touch-down so
                        // the model catches up to the finger at once.
                        onTransform(centroid - down.position, 1f)
                        lastCentroid = centroid
                        lastSpan = span
                    } else if (span > 0f && lastSpan == 0f) {
                        lastSpan = span
                    }
                } else {
                    pressed.forEach { it.consume() }
                    val zoom = if (span > 0f && lastSpan > 0f) span / lastSpan else 1f
                    onTransform(centroid - lastCentroid, zoom)
                    lastCentroid = centroid
                    if (span > 0f) lastSpan = span
                }
                if (event.changes.any { (!it.pressed && it.previousPressed) } && pressed.size <= 1) break
            }
        }
    }
}


/**
 * Chooses a carousel landing card from both the finger's release position
 * and its release velocity. Slow releases prioritize precision; faster
 * flicks project further and are capped to keep the carousel controllable.
 * Velocity is in physical px/s and stepPx is one card's spacing in px.
 */
internal fun resolveCarouselSettleTarget(
    position: Float,
    fingerVelocityPxPerSecond: Float,
    stepPx: Float
): Float {
    if (!stepPx.isFinite() || stepPx <= 0f || !fingerVelocityPxPerSecond.isFinite()) {
        return position.roundToInt().toFloat()
    }

    // Carousel position moves opposite the finger: a leftward flick advances.
    val cardsPerSecond = -fingerVelocityPxPerSecond / stepPx
    val speedInCards = kotlin.math.abs(cardsPerSecond)
    if (speedInCards < 0.75f) return position.roundToInt().toFloat()

    // Normalize by card spacing so the same gesture feels consistent on
    // dense phones, tablets, and foldables with different card dimensions.
    val projectionSeconds = if (speedInCards < 2.2f) 0.18f else 0.42f
    val projected = position + cardsPerSecond * projectionSeconds
    val nearest = position.roundToInt().toFloat()
    val direction = if (cardsPerSecond >= 0f) 1f else -1f
    val candidate = projected.roundToInt().toFloat()

    // Advance to the next card in the flick direction, not the card after
    // the already-crossed midpoint when the finger is near a boundary.
    val directionalMinimum = if (direction > 0f) kotlin.math.floor(position) + 1f
        else kotlin.math.ceil(position) - 1f
    val resolved = if (direction > 0f) maxOf(candidate, directionalMinimum)
        else minOf(candidate, directionalMinimum)

    // Cap a single flick at three cards; repeated flicks remain unrestricted.
    return resolved.coerceIn(nearest - 3f, nearest + 3f)
}
