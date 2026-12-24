package com.ais.vehiclediagnostics.presentation.screen.legal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.components.CosmicBackdrop
import com.ais.vehiclediagnostics.presentation.components.brushedMetalGlass
import com.ais.vehiclediagnostics.presentation.components.floorReflection
import com.ais.vehiclediagnostics.presentation.components.motionEnabled
import com.ais.vehiclediagnostics.presentation.components.staggerIn
import com.ais.vehiclediagnostics.presentation.theme.CosmicCardTitleStyle
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlin.math.cos
import kotlin.math.sin
import com.ais.vehiclediagnostics.presentation.components.pressClickable

/**
 * LegalFirstRunScreen: shown once, before the app can be used.
 *
 * Minimal by design (Liv): short plain summary on one screen, full
 * text behind one link, one accept button. Nothing else.
 */
@Composable
fun LegalFirstRunScreen(onAgreed: () -> Unit) {
    var showFullText by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // AMOLED pure black under the existing star backdrop.
            .background(Color.Black)
    ) {
        CosmicBackdrop(motionOn = motionEnabled())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(42.dp)) {
                val arcW = size.width * 1.18f; val arcH = size.height * 3.2f
                drawArc(color = CosmicTokens.AccentCyan.copy(alpha=0.85f), startAngle=202f, sweepAngle=136f, useCenter=false,
                    topLeft=Offset((size.width-arcW)/2f, 2f), size=Size(arcW,arcH), style=Stroke(width=2f,cap=StrokeCap.Round))
                for (i in 0..30) {
                    val a=Math.toRadians(202.0+i*(136.0/30)); val cx=size.width/2f; val cy=2f+arcH/2f
                    val r1=arcW/2f-7f; val r2=arcW/2f+if(i%5==0)4f else 0f
                    drawLine(CosmicTokens.AccentCyan.copy(alpha=0.45f),
                        Offset(cx+(r1*cos(a)).toFloat(), cy+(r1*sin(a)*(arcH/arcW)).toFloat()),
                        Offset(cx+(r2*cos(a)).toFloat(), cy+(r2*sin(a)*(arcH/arcW)).toFloat()), strokeWidth=1f)
                }
            }
            MiniTachEmblem(modifier = Modifier.size(78.dp).staggerIn(0))
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Before you start",
                style = CosmicCardTitleStyle.copy(fontSize = 30.sp, lineHeight = 34.sp, color = Color.White), modifier = Modifier.staggerIn(1)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "The short version before your first scan.",
                color = CosmicTokens.TextSecondary, fontSize = 14.sp
            )
            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggerIn(2).floorReflection(CosmicTokens.AccentCyan)
                            .clip(RoundedCornerShape(14.dp))
                            .brushedMetalGlass(CosmicTokens.AccentCyan, 14.dp)
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LegalContent.summaryPoints.forEachIndexed { index, rawPoint ->
                            // Key programming is a free test in this
                            // build: no credit, no charge. Never show
                            // the old $19.99 credit wording here.
                            val point = if (rawPoint.contains("19.99")) {
                                "Key programming is a free test in this build — no credit is used and no card is charged. Real payments aren't live yet."
                            } else rawPoint
                            if (index > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(Color.White.copy(alpha = 0.10f))
                                )
                            }
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(CosmicTokens.Green),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Check, null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    point,
                                    color = CosmicTokens.TextPrimary,
                                    fontSize = 15.sp, lineHeight = 21.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    FloorReflection()
                }

                Text(
                    if (showFullText) "Hide full terms" else "Read the full terms →",
                    color = CosmicTokens.AccentCyan,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .pressClickable { showFullText = !showFullText }
                        .padding(vertical = 6.dp)
                )

                if (showFullText) {
                    LegalContent.sections.forEach { section ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CosmicTokens.SmokedGlass)
                                .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(14.dp))
                                .padding(18.dp)
                        ) {
                            Text(
                                if (section.title.contains("19.99"))
                                    "Key programming — free test"
                                else section.title,
                                color = CosmicTokens.TextPrimary,
                                fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (section.body.contains("19.99"))
                                    "Key programming is a free test in this build. No credit is needed or used, and no card is charged. Real payments are not connected yet."
                                else section.body,
                                color = CosmicTokens.TextSecondary,
                                fontSize = 13.sp, lineHeight = 19.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier.staggerIn(3)
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(CircleShape)
                    .background(CosmicTokens.AccentGradient)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    .pressClickable(onClick = onAgreed),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "I understand and agree",
                    color = Color.White,
                    fontSize = 16.sp, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Mini tachometer emblem (Gemini placeholder; no such composable
 * existed in the app copies, so it is drawn here on Canvas):
 * ticked dial arc, needle, hub. Decorative only.
 */
@Composable
private fun MiniTachEmblem(modifier: Modifier = Modifier) {
    val dial = CosmicTokens.AccentCyan
    val needle = CosmicTokens.Green
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.055f
        val inset = stroke * 1.6f
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        // Dial arc: 240 degrees, opening at the bottom.
        drawArc(
            color = dial.copy(alpha = 0.85f),
            startAngle = 150f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        // Ticks around the dial.
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rOuter = size.minDimension / 2f - inset
        val rInner = rOuter - size.minDimension * 0.13f
        for (i in 0..8) {
            val angle = Math.toRadians(150.0 + i * 30.0)
            drawLine(
                color = dial.copy(alpha = 0.65f),
                start = Offset(
                    cx + (rInner * cos(angle)).toFloat(),
                    cy + (rInner * sin(angle)).toFloat()
                ),
                end = Offset(
                    cx + (rOuter * cos(angle)).toFloat(),
                    cy + (rOuter * sin(angle)).toFloat()
                ),
                strokeWidth = stroke * 0.7f,
                cap = StrokeCap.Round
            )
        }
        // Needle resting low-left, hub dot.
        val needleAngle = Math.toRadians(205.0)
        drawLine(
            color = needle,
            start = Offset(cx, cy),
            end = Offset(
                cx + (rInner * 0.92f * cos(needleAngle)).toFloat(),
                cy + (rInner * 0.92f * sin(needleAngle)).toFloat()
            ),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawCircle(color = needle, radius = stroke * 1.15f, center = Offset(cx, cy))
    }
}

/** Floor reflection: the glass card's sheen fading into the black floor. */
@Composable
private fun FloorReflection() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .padding(horizontal = 10.dp)
            .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.03f),
                        Color.Transparent
                    )
                )
            )
    )
}
