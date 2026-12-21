package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens

/**
 * CosmicSurfaceKit — shared share-matched surfaces (Gemini Canvas
 * "Cosmic Share-Matched Complete Kotlin Files").
 * Machined rectangles at 14dp, not pills; only the top gauge arc
 * and CTAs are fully rounded. AMOLED pure black underneath.
 */
val CosmicMachinedCorner: Dp = 14.dp

/** Brushed-metal glass face: vertical base, diagonal sheen, accent edge. */
fun Modifier.brushedMetalGlass(accentColor: Color, cornerRadius: Dp = CosmicMachinedCorner): Modifier = drawWithCache {
    val face = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color(0xFF232839).copy(alpha = 0.97f),
            0.45f to Color(0xFF12151F).copy(alpha = 0.96f),
            1f to Color(0xFF05070C).copy(alpha = 0.98f)
        )
    )
    val sheen = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.14f), Color.Transparent, accentColor.copy(alpha = 0.10f))
    )
    val edge = Brush.linearGradient(
        colorStops = arrayOf(
            0f to accentColor.copy(alpha = 0.90f),
            0.5f to accentColor.copy(alpha = 0.35f),
            1f to accentColor.copy(alpha = 0.90f)
        )
    )
    onDrawBehind {
        val r = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
        drawRoundRect(brush = face, cornerRadius = r)
        drawRoundRect(brush = sheen, cornerRadius = r)
        drawRoundRect(brush = edge, cornerRadius = r, style = Stroke(width = 1.5.dp.toPx()))
    }
}

/** Soft accent reflection pooled under a floating slab. */
fun Modifier.floorReflection(
    accentColor: Color,
    cornerRadius: Dp = 14.dp
): Modifier = this.drawWithCache {
    val h = 42.dp.toPx()
    val reflectionBrush = Brush.verticalGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.22f),
            Color.White.copy(alpha = 0.08f),
            Color.Transparent
        ),
        startY = size.height,
        endY = size.height + h
    )
    val r = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
    onDrawBehind {
        drawRoundRect(
            brush = reflectionBrush,
            topLeft = androidx.compose.ui.geometry.Offset(0f, size.height + 2.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(size.width, h),
            cornerRadius = r
        )
    }
}

/** "Automotive Intelligence" with cyan A / violet I, per the share. */
fun automotiveIntelText(): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(color = CosmicTokens.AccentCyan, fontWeight = FontWeight.Normal)) { append("A") }
    withStyle(SpanStyle(color = Color(0xFFCBD5E1), fontWeight = FontWeight.Normal)) { append("utomotive ") }
    withStyle(SpanStyle(color = CosmicTokens.AccentViolet, fontWeight = FontWeight.Normal)) { append("I") }
    withStyle(SpanStyle(color = Color(0xFFCBD5E1), fontWeight = FontWeight.Normal)) { append("ntelligence") }
}

/** 14dp machined action row used inside floating sheets. */
@Composable
fun CosmicActionRow(
    icon: ImageVector,
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicMachinedCorner))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(CosmicMachinedCorner))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = CosmicTokens.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, color = CosmicTokens.TextSecondary, fontSize = 12.sp)
            }
        }
    }
}

/** Fully-rounded CTA pill (CTAs are the rounded exception). */
@Composable
fun LivePillButton(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    onClick: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .then(
                if (filled) Modifier.background(accent)
                else Modifier.border(1.dp, accentColor.copy(alpha = 0.65f), CircleShape)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (filled) Color.Black else accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** Grabber for pull-down dismissal; no back arrow on floating sheets. */
@Composable
fun CosmicGrabber(accent: Color, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.75f))
        )
    }
}
