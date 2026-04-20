package com.ais.vehiclediagnostics

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.AISTheme
import kotlinx.coroutines.delay

@SuppressLint("CustomSplashScreen")
class SplashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AISTheme {
                SplashScreen {
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                }
            }
        }
    }
}

@Composable
private fun SplashScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(3200)
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "dance")

    val sway by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sway"
    )

    val bounce by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(275, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bounce"
    )

    val step by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "step"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080C10)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f + sway * 28f
            val cy = size.height / 2f - bounce * 18f - size.height * 0.05f
            val u = size.width / 8.5f
            drawHelloKittyRobber(cx, cy, u, step)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 64.dp)
        ) {
            Text(
                text = "COSMIC",
                color = Color(0xFF48CAE4),
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 6.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Vehicle Diagnostics",
                color = Color(0x99FFFFFF),
                fontSize = 13.sp
            )
        }
    }
}

private fun DrawScope.drawHelloKittyRobber(cx: Float, cy: Float, u: Float, step: Float) {
    val white = Color.White
    val black = Color.Black
    val pink = Color(0xFFFF99BB)
    val darkGray = Color(0xFF1C1C1C)
    val red = Color(0xFFDD0033)
    val bagColor = Color(0xFF2D2D2D)
    val whiskerColor = Color(0xFFAAAAAA)
    val lineStroke = (u * 0.045f).coerceAtLeast(1.5f)

    // Hello Kitty: nearly circular head (wide/flat = rat-like, round = correct)
    val headRx = 1.30f * u
    val headRy = 1.30f * u
    val headCy = cy

    val swingT = if (step < 0.5f) step * 2f else (1f - step) * 2f

    // ── HEAD ────────────────────────────────────────────────────────
    // Draw head FIRST so ears (drawn later) sit on top of it
    drawOval(
        color = white,
        topLeft = Offset(cx - headRx, headCy - headRy),
        size = Size(headRx * 2f, headRy * 2f)
    )

    // ── BEANIE HAT (drawn before ears so ears poke through) ─────────
    val beanieColor = Color(0xFF2A2A2A)
    val beanieBrimColor = Color(0xFF1A1A1A)
    val brimY = headCy - 0.54f * u
    val beanieDome = Path().apply {
        moveTo(cx - headRx * 1.06f, brimY)
        cubicTo(
            cx - headRx * 1.06f, headCy - headRy * 1.60f,
            cx + headRx * 1.06f, headCy - headRy * 1.60f,
            cx + headRx * 1.06f, brimY
        )
        close()
    }
    drawPath(beanieDome, beanieColor)
    drawRoundRect(
        color = beanieBrimColor,
        topLeft = Offset(cx - headRx * 1.17f, brimY - 0.09f * u),
        size = Size(headRx * 2.34f, 0.28f * u),
        cornerRadius = CornerRadius(0.11f * u)
    )

    // ── EARS — pointed cat-ear triangles ────────────────────────────
    val earLx    = cx - 0.62f * u
    val earRx    = cx + 0.62f * u
    val earHalfW = 0.38f * u
    val earBaseY = headCy - headRy + 0.18f * u
    val earTipY  = headCy - headRy - 0.72f * u

    val leftEar = Path().apply {
        moveTo(earLx - earHalfW, earBaseY); lineTo(earLx, earTipY); lineTo(earLx + earHalfW, earBaseY); close()
    }
    drawPath(leftEar, white)
    val leftInnerEar = Path().apply {
        moveTo(earLx - earHalfW * 0.55f, earBaseY - 0.06f * u); lineTo(earLx, earTipY + 0.18f * u); lineTo(earLx + earHalfW * 0.55f, earBaseY - 0.06f * u); close()
    }
    drawPath(leftInnerEar, pink)

    val rightEar = Path().apply {
        moveTo(earRx - earHalfW, earBaseY); lineTo(earRx, earTipY); lineTo(earRx + earHalfW, earBaseY); close()
    }
    drawPath(rightEar, white)
    val rightInnerEar = Path().apply {
        moveTo(earRx - earHalfW * 0.55f, earBaseY - 0.06f * u); lineTo(earRx, earTipY + 0.18f * u); lineTo(earRx + earHalfW * 0.55f, earBaseY - 0.06f * u); close()
    }
    drawPath(rightInnerEar, pink)

    // ── BOW (near tip of right ear) ──────────────────────────────────
    drawBow(earRx + 0.10f * u, earTipY + 0.20f * u, 0.36f * u, red)

    // ── BURGLAR MASK ────────────────────────────────────────────────
    val maskH = 0.52f * u
    val maskW = headRx * 1.84f
    val maskCy = headCy + 0.04f * u
    drawRoundRect(
        color = black,
        topLeft = Offset(cx - maskW / 2f, maskCy - maskH / 2f),
        size = Size(maskW, maskH),
        cornerRadius = CornerRadius(maskH * 0.45f)
    )

    // Eye holes
    val eyeR = 0.17f * u
    val eyeLx = cx - 0.50f * u
    val eyeRx = cx + 0.50f * u
    drawCircle(white, eyeR, Offset(eyeLx, maskCy))
    drawCircle(white, eyeR, Offset(eyeRx, maskCy))
    drawCircle(black, eyeR * 0.55f, Offset(eyeLx, maskCy))
    drawCircle(black, eyeR * 0.55f, Offset(eyeRx, maskCy))
    // Shine
    drawCircle(white, eyeR * 0.28f, Offset(eyeLx + eyeR * 0.3f, maskCy - eyeR * 0.3f))
    drawCircle(white, eyeR * 0.28f, Offset(eyeRx + eyeR * 0.3f, maskCy - eyeR * 0.3f))

    // ── NOSE ────────────────────────────────────────────────────────
    drawOval(
        color = pink,
        topLeft = Offset(cx - 0.13f * u, headCy + 0.50f * u),
        size = Size(0.26f * u, 0.17f * u)
    )

    // ── WHISKERS (3 per side, short horizontal lines) ────────────────
    val wX0 = 0.15f * u
    val wX1 = 1.22f * u
    val wY  = headCy + 0.52f * u
    drawLine(whiskerColor, Offset(cx - wX0, wY - 0.11f * u), Offset(cx - wX1, wY - 0.24f * u), lineStroke)
    drawLine(whiskerColor, Offset(cx - wX0, wY),              Offset(cx - wX1, wY),              lineStroke)
    drawLine(whiskerColor, Offset(cx - wX0, wY + 0.11f * u), Offset(cx - wX1, wY + 0.24f * u), lineStroke)
    drawLine(whiskerColor, Offset(cx + wX0, wY - 0.11f * u), Offset(cx + wX1, wY - 0.24f * u), lineStroke)
    drawLine(whiskerColor, Offset(cx + wX0, wY),              Offset(cx + wX1, wY),              lineStroke)
    drawLine(whiskerColor, Offset(cx + wX0, wY + 0.11f * u), Offset(cx + wX1, wY + 0.24f * u), lineStroke)

    // ── BODY (striped shirt) ────────────────────────────────────────
    val bodyTop = headCy + headRy * 0.82f
    val bodyH = 2.4f * u
    val bodyBottom = bodyTop + bodyH
    val bodyLeft = cx - 1.0f * u
    val bodyW = 2.0f * u
    val stripes = 5
    val sh = bodyH / stripes
    for (i in 0 until stripes) {
        drawRect(
            color = if (i % 2 == 0) white else black,
            topLeft = Offset(bodyLeft, bodyTop + i * sh),
            size = Size(bodyW, sh)
        )
    }

    // ── ARMS ────────────────────────────────────────────────────────
    val armW = 0.42f * u
    val armLen = 1.25f * u
    val armY = bodyTop + 0.55f * u
    val armSwing = (swingT - 0.5f) * 0.5f * u

    // Left arm (striped)
    val laY = armY + armSwing
    drawRect(white, topLeft = Offset(bodyLeft - armLen, laY), size = Size(armLen, armW))
    drawRect(black, topLeft = Offset(bodyLeft - armLen, laY), size = Size(armLen, armW * 0.3f))
    drawRect(black, topLeft = Offset(bodyLeft - armLen, laY + armW * 0.65f), size = Size(armLen, armW * 0.3f))

    // Right arm (striped, holding bag)
    val raX = cx + 1.0f * u
    val raY = armY - armSwing
    drawRect(white, topLeft = Offset(raX, raY), size = Size(armLen, armW))
    drawRect(black, topLeft = Offset(raX, raY), size = Size(armLen, armW * 0.3f))
    drawRect(black, topLeft = Offset(raX, raY + armW * 0.65f), size = Size(armLen, armW * 0.3f))

    // ── SWAG BAG ────────────────────────────────────────────────────
    val bagCx = raX + armLen + 0.55f * u
    val bagCy = raY + armW / 2f + 0.75f * u
    val bagR = 0.7f * u
    drawCircle(bagColor, bagR, Offset(bagCx, bagCy))
    drawCircle(Color(0xFF3A3A3A), 0.18f * u, Offset(bagCx, bagCy - bagR + 0.08f * u))

    // Dollar sign
    val dStroke = (u * 0.055f).coerceAtLeast(2f)
    val arcSize = Size(0.38f * u, 0.26f * u)
    drawLine(white, Offset(bagCx, bagCy - 0.42f * u), Offset(bagCx, bagCy + 0.42f * u), dStroke, StrokeCap.Round)
    drawArc(white, 0f, -180f, false,
        topLeft = Offset(bagCx - 0.19f * u, bagCy - 0.40f * u), size = arcSize,
        style = Stroke(width = dStroke))
    drawArc(white, 180f, -180f, false,
        topLeft = Offset(bagCx - 0.19f * u, bagCy + 0.10f * u), size = arcSize,
        style = Stroke(width = dStroke))

    // ── LEGS ────────────────────────────────────────────────────────
    val legW = 0.6f * u
    val legH = 1.7f * u
    val legSwing = (swingT - 0.5f) * 0.35f * u

    val llX = bodyLeft + 0.15f * u + legSwing
    drawRect(darkGray, topLeft = Offset(llX, bodyBottom), size = Size(legW, legH))
    drawOval(black,
        topLeft = Offset(llX - 0.12f * u, bodyBottom + legH - 0.22f * u),
        size = Size(legW + 0.38f * u, 0.46f * u))

    val rlX = cx + 0.25f * u - legSwing
    drawRect(darkGray, topLeft = Offset(rlX, bodyBottom), size = Size(legW, legH))
    drawOval(black,
        topLeft = Offset(rlX - 0.12f * u, bodyBottom + legH - 0.22f * u),
        size = Size(legW + 0.38f * u, 0.46f * u))
}

private fun DrawScope.drawBow(cx: Float, cy: Float, size: Float, color: Color) {
    val leftWing = Path().apply {
        moveTo(cx, cy)
        cubicTo(cx - size * 0.4f, cy - size * 0.9f, cx - size * 1.4f, cy - size * 0.4f, cx - size * 1.2f, cy)
        cubicTo(cx - size * 1.4f, cy + size * 0.4f, cx - size * 0.4f, cy + size * 0.7f, cx, cy)
        close()
    }
    drawPath(leftWing, color)

    val rightWing = Path().apply {
        moveTo(cx, cy)
        cubicTo(cx + size * 0.4f, cy - size * 0.9f, cx + size * 1.4f, cy - size * 0.4f, cx + size * 1.2f, cy)
        cubicTo(cx + size * 1.4f, cy + size * 0.4f, cx + size * 0.4f, cy + size * 0.7f, cx, cy)
        close()
    }
    drawPath(rightWing, color)

    drawCircle(Color(0xFFFF2255), size * 0.22f, Offset(cx, cy))
}
