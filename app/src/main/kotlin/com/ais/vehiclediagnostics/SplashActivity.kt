package com.ais.vehiclediagnostics

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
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
        enableEdgeToEdge()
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
        delay(3000)
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "orion")

    val sway by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sway"
    )

    val bounce by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bounce"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF030305)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f + sway * 18f
            val cy = size.height / 2f - bounce * 12f - size.height * 0.06f
            val u  = size.width / 6.5f
            drawOrionCharacter(cx, cy, u)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 64.dp)
        ) {
            Text(
                text = "COSMIC",
                color = Color(0xFF00E5FF),
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 6.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Powered by ORION",
                color = Color(0x99FFFFFF),
                fontSize = 13.sp
            )
        }
    }
}

// ── ORION character: southern blonde woman, cowboy hat, headlight top ──────────

private fun DrawScope.drawOrionCharacter(cx: Float, cy: Float, u: Float) {
    val skin       = Color(0xFFF5C9A0)
    val hairGold   = Color(0xFFFFD54F)
    val hairShadow = Color(0xFFFFAB00)
    val hatBrown   = Color(0xFF8D5524)
    val hatDark    = Color(0xFF6D3A1A)
    val hatBand    = Color(0xFF3D1E08)
    val chromeDark = Color(0xFF90A4AE)
    val chrome     = Color(0xFFCFD8DC)
    val lensAmber  = Color(0xFFFFF176)
    val eyeDark    = Color(0xFF1A0A00)
    val irisGreen  = Color(0xFF7CB342)
    val lipColor   = Color(0xFFE91E63)
    val lsw        = (u * 0.042f).coerceAtLeast(1.5f)

    val fRx = 0.90f * u
    val fRy = 1.05f * u

    // ── BACK HAIR (drawn first — behind everything) ──────────────────
    val hairL = Path().apply {
        moveTo(cx - 0.65f * u, cy - 0.75f * u)
        cubicTo(
            cx - 1.55f * u, cy - 0.20f * u,
            cx - 1.80f * u, cy + 1.00f * u,
            cx - 1.45f * u, cy + 2.45f * u
        )
        cubicTo(
            cx - 1.20f * u, cy + 2.85f * u,
            cx - 0.75f * u, cy + 2.95f * u,
            cx - 0.45f * u, cy + 2.60f * u
        )
        cubicTo(
            cx - 0.56f * u, cy + 1.72f * u,
            cx - 0.62f * u, cy + 0.65f * u,
            cx - 0.78f * u, cy + 0.04f * u
        )
        close()
    }
    drawPath(hairL, hairGold)

    val hairR = Path().apply {
        moveTo(cx + 0.65f * u, cy - 0.75f * u)
        cubicTo(
            cx + 1.55f * u, cy - 0.20f * u,
            cx + 1.80f * u, cy + 1.00f * u,
            cx + 1.45f * u, cy + 2.45f * u
        )
        cubicTo(
            cx + 1.20f * u, cy + 2.85f * u,
            cx + 0.75f * u, cy + 2.95f * u,
            cx + 0.45f * u, cy + 2.60f * u
        )
        cubicTo(
            cx + 0.56f * u, cy + 1.72f * u,
            cx + 0.62f * u, cy + 0.65f * u,
            cx + 0.78f * u, cy + 0.04f * u
        )
        close()
    }
    drawPath(hairR, hairGold)

    // Hair depth lines
    drawLine(hairShadow.copy(alpha = 0.38f),
        Offset(cx - 1.28f * u, cy + 0.25f * u), Offset(cx - 1.00f * u, cy + 2.15f * u),
        lsw, StrokeCap.Round)
    drawLine(hairShadow.copy(alpha = 0.38f),
        Offset(cx + 1.28f * u, cy + 0.25f * u), Offset(cx + 1.00f * u, cy + 2.15f * u),
        lsw, StrokeCap.Round)

    // ── FACE ────────────────────────────────────────────────────────
    drawOval(skin,
        topLeft = Offset(cx - fRx, cy - fRy),
        size = Size(fRx * 2f, fRy * 2f))

    // Subtle jaw shading
    drawOval(skin.copy(alpha = 0.30f),
        topLeft = Offset(cx - fRx * 0.80f, cy + fRy * 0.35f),
        size = Size(fRx * 1.60f, fRy * 0.70f))

    // ── COWBOY HAT ──────────────────────────────────────────────────
    val brimY = cy - fRy + 0.06f * u

    // Crown
    val crown = Path().apply {
        moveTo(cx - 0.82f * u, brimY)
        lineTo(cx - 0.72f * u, brimY - 1.38f * u)
        cubicTo(
            cx - 0.50f * u, brimY - 1.55f * u,
            cx + 0.50f * u, brimY - 1.55f * u,
            cx + 0.72f * u, brimY - 1.38f * u
        )
        lineTo(cx + 0.82f * u, brimY)
        close()
    }
    drawPath(crown, hatBrown)

    // Classic cowboy hat dip (pinch crease at top)
    val dip = Path().apply {
        moveTo(cx - 0.50f * u, brimY - 1.38f * u)
        cubicTo(
            cx - 0.18f * u, brimY - 1.62f * u,
            cx + 0.18f * u, brimY - 1.62f * u,
            cx + 0.50f * u, brimY - 1.38f * u
        )
    }
    drawPath(dip, hatDark.copy(alpha = 0.55f), style = Stroke(width = lsw))

    // Hat band
    drawRect(hatBand,
        topLeft = Offset(cx - 0.84f * u, brimY - 0.42f * u),
        size = Size(1.68f * u, 0.26f * u))

    // Brim underside (dark oval, wider)
    drawOval(hatDark,
        topLeft = Offset(cx - 1.62f * u, brimY - 0.22f * u),
        size = Size(3.24f * u, 0.46f * u))
    // Brim top face (lighter)
    drawOval(hatBrown,
        topLeft = Offset(cx - 1.55f * u, brimY - 0.16f * u),
        size = Size(3.10f * u, 0.34f * u))

    // ── BANGS — blonde hair at forehead under hat ───────────────────
    val bangs = Path().apply {
        moveTo(cx - fRx * 0.92f, cy - fRy * 0.64f)
        cubicTo(
            cx - 0.44f * u, cy - fRy * 1.10f,
            cx + 0.44f * u, cy - fRy * 1.10f,
            cx + fRx * 0.92f, cy - fRy * 0.64f
        )
        cubicTo(
            cx + 0.56f * u, cy - fRy * 0.48f,
            cx + 0.20f * u, cy - fRy * 0.42f,
            cx, cy - fRy * 0.44f
        )
        cubicTo(
            cx - 0.20f * u, cy - fRy * 0.42f,
            cx - 0.56f * u, cy - fRy * 0.48f,
            cx - fRx * 0.92f, cy - fRy * 0.64f
        )
        close()
    }
    drawPath(bangs, hairGold)

    // ── EYES ────────────────────────────────────────────────────────
    val eLx = cx - 0.36f * u
    val eRx = cx + 0.36f * u
    val eY  = cy - 0.10f * u
    val eW  = 0.24f * u
    val eH  = 0.15f * u

    drawOval(Color.White,
        topLeft = Offset(eLx - eW, eY - eH), size = Size(eW * 2f, eH * 2f))
    drawOval(Color.White,
        topLeft = Offset(eRx - eW, eY - eH), size = Size(eW * 2f, eH * 2f))
    drawCircle(irisGreen, eW * 0.72f, Offset(eLx, eY))
    drawCircle(irisGreen, eW * 0.72f, Offset(eRx, eY))
    drawCircle(eyeDark, eW * 0.46f, Offset(eLx, eY))
    drawCircle(eyeDark, eW * 0.46f, Offset(eRx, eY))
    // Shine
    drawCircle(Color.White, eW * 0.20f, Offset(eLx + eW * 0.26f, eY - eH * 0.40f))
    drawCircle(Color.White, eW * 0.20f, Offset(eRx + eW * 0.26f, eY - eH * 0.40f))
    // Upper lash line
    drawLine(eyeDark,
        Offset(eLx - eW, eY - eH * 0.72f), Offset(eLx + eW * 1.12f, eY - eH * 0.82f),
        lsw, StrokeCap.Round)
    drawLine(eyeDark,
        Offset(eRx - eW * 1.12f, eY - eH * 0.82f), Offset(eRx + eW, eY - eH * 0.72f),
        lsw, StrokeCap.Round)

    // ── NOSE ────────────────────────────────────────────────────────
    drawCircle(Color(0xFFD4956A), 0.055f * u, Offset(cx - 0.09f * u, cy + 0.30f * u))
    drawCircle(Color(0xFFD4956A), 0.055f * u, Offset(cx + 0.09f * u, cy + 0.30f * u))

    // ── LIPS ────────────────────────────────────────────────────────
    val lips = Path().apply {
        moveTo(cx - 0.22f * u, cy + 0.58f * u)
        cubicTo(
            cx - 0.10f * u, cy + 0.47f * u,
            cx + 0.10f * u, cy + 0.47f * u,
            cx + 0.22f * u, cy + 0.58f * u
        )
        cubicTo(
            cx + 0.14f * u, cy + 0.72f * u,
            cx - 0.14f * u, cy + 0.72f * u,
            cx - 0.22f * u, cy + 0.58f * u
        )
        close()
    }
    drawPath(lips, lipColor)

    // ── NECK ────────────────────────────────────────────────────────
    drawRect(skin.copy(alpha = 0.88f),
        topLeft = Offset(cx - 0.20f * u, cy + fRy - 0.14f * u),
        size = Size(0.40f * u, 0.44f * u))

    // ── HEADLIGHT BIKINI TOP ─────────────────────────────────────────
    val chY  = cy + fRy + 0.36f * u
    val hlW  = 0.70f * u
    val hlH  = 0.44f * u
    val gap  = 0.10f * u
    val hlLx = cx - gap / 2f - hlW
    val hlRx = cx + gap / 2f

    // Outer glow halo (behind everything)
    drawOval(Color(0x38FFE57F),
        topLeft = Offset(hlLx - 0.16f * u, chY - 0.14f * u),
        size = Size(hlW + 0.32f * u, hlH + 0.28f * u))
    drawOval(Color(0x38FFE57F),
        topLeft = Offset(hlRx - 0.16f * u, chY - 0.14f * u),
        size = Size(hlW + 0.32f * u, hlH + 0.28f * u))

    // Chrome outer bezel
    drawOval(chromeDark,
        topLeft = Offset(hlLx - 0.09f * u, chY - 0.09f * u),
        size = Size(hlW + 0.18f * u, hlH + 0.18f * u))
    drawOval(chromeDark,
        topLeft = Offset(hlRx - 0.09f * u, chY - 0.09f * u),
        size = Size(hlW + 0.18f * u, hlH + 0.18f * u))

    // Amber lens
    drawOval(lensAmber, topLeft = Offset(hlLx, chY), size = Size(hlW, hlH))
    drawOval(lensAmber, topLeft = Offset(hlRx, chY), size = Size(hlW, hlH))

    // Inner white reflector (the actual bulb)
    drawOval(Color.White,
        topLeft = Offset(hlLx + hlW * 0.22f, chY + hlH * 0.19f),
        size = Size(hlW * 0.52f, hlH * 0.56f))
    drawOval(Color.White,
        topLeft = Offset(hlRx + hlW * 0.22f, chY + hlH * 0.19f),
        size = Size(hlW * 0.52f, hlH * 0.56f))

    // Chrome inner ring outline
    drawOval(chrome.copy(alpha = 0.65f),
        topLeft = Offset(hlLx + 0.04f * u, chY + 0.04f * u),
        size = Size(hlW - 0.08f * u, hlH - 0.08f * u),
        style = Stroke(width = lsw * 0.55f))
    drawOval(chrome.copy(alpha = 0.65f),
        topLeft = Offset(hlRx + 0.04f * u, chY + 0.04f * u),
        size = Size(hlW - 0.08f * u, hlH - 0.08f * u),
        style = Stroke(width = lsw * 0.55f))
}
