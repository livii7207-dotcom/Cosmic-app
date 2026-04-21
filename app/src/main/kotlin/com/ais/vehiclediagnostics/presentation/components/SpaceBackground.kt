package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import kotlin.math.*
import kotlin.random.Random

private data class Star(val x: Float, val y: Float, val radius: Float, val phase: Float)

@Composable
fun SpaceBackground(modifier: Modifier = Modifier) {
    val stars = remember {
        List(140) {
            Star(
                x      = Random.nextFloat(),
                y      = Random.nextFloat(),
                radius = 0.4f + Random.nextFloat() * 1.2f,
                phase  = Random.nextFloat()
            )
        }
    }

    val t = rememberInfiniteTransition(label = "space")
    val twinkle by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart),
        label = "twinkle"
    )
    // Slow nebula drift
    val nebulaDrift by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
        label = "nebula"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // ── Nebula 1 — violet/indigo top-left ─────────────────────────────
        val n1x = w * (0.18f + sin(nebulaDrift * 2 * PI.toFloat()) * 0.04f)
        val n1y = h * (0.20f + cos(nebulaDrift * 2 * PI.toFloat()) * 0.03f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x427A4CFF), Color(0x22402090), Color.Transparent),
                center = Offset(n1x, n1y), radius = w * 0.65f
            ),
            radius = w * 0.65f, center = Offset(n1x, n1y)
        )

        // ── Nebula 2 — electric cyan right-center ────────────────────────
        val n2x = w * (0.82f + cos(nebulaDrift * 2 * PI.toFloat()) * 0.04f)
        val n2y = h * (0.50f + sin(nebulaDrift * 2 * PI.toFloat()) * 0.05f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x3800E5FF), Color(0x1800A8CC), Color.Transparent),
                center = Offset(n2x, n2y), radius = w * 0.55f
            ),
            radius = w * 0.55f, center = Offset(n2x, n2y)
        )

        // ── Nebula 3 — deep cyan bottom-center ─────────────────────────
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x2C0099BB), Color(0x14004488), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.85f), radius = w * 0.55f
            ),
            radius = w * 0.55f, center = Offset(w * 0.5f, h * 0.85f)
        )

        // ── Stars ──────────────────────────────────────────────────────
        stars.forEach { star ->
            val cycle = ((twinkle + star.phase) % 1f)
            val brightness = (0.5f + 0.5f * sin(cycle * 2 * PI.toFloat())).coerceIn(0f, 1f)
            val alpha = 0.35f + brightness * 0.65f
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = star.radius * (0.8f + brightness * 0.4f),
                center = Offset(star.x * w, star.y * h)
            )
            // Soft glow halo on brighter/larger stars
            if (star.radius > 1.0f && brightness > 0.6f) {
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.3f),
                    radius = star.radius * 3.5f,
                    center = Offset(star.x * w, star.y * h)
                )
            }
        }
    }
}
