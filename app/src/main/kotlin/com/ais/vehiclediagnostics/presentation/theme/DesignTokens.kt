package com.ais.vehiclediagnostics.presentation.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ── Cosmic design tokens (Liv-approved redesign, Dec 12, 2026) ─────────────
// Calm near-black canvas, smoked-glass surfaces, one violet→cyan accent
// gradient plus amber for scan/faults. Colour means something: green =
// healthy/connected, amber = warning/fault, red = critical. No per-card
// neon borders — glow is reserved for the one hero element per screen.

object CosmicTokens {
    // Canvas
    val BackgroundTop = Color(0xFF08080C)
    val BackgroundBottom = Color(0xFF0E0B1A)

    // Surfaces
    val SmokedGlass = Color(0xB80E121C)          // rgba(14,18,28,0.72)
    val SmokedGlassLight = Color(0xB8FFFFFF)     // light-theme glass
    val CardBorder = Color(0x14FFFFFF)           // white 8%
    val TopHighlight = Color(0x1FFFFFFF)         // white 12% hairline

    // Accent
    val AccentViolet = Color(0xFF8B7CFF)
    val AccentCyan = Color(0xFF4FD1FF)
    val AccentTint = Color(0xFFA99BFF)           // monochrome icon tint
    val Amber = Color(0xFFFBBF24)                // scan / faults

    // Semantic
    val Green = Color(0xFF34D399)
    val Red = Color(0xFFF87171)

    // Text
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0x99F5F5F7)        // 60%
    val TextTertiary = Color(0x61F5F5F7)         // 38%

    // Shape & spacing (8pt grid)
    val ScreenPadding = 20.dp
    val CardGap = 12.dp
    val CardPadding = 16.dp
    val Corner = 22.dp                           // squircle-ish continuous

    val AccentGradient: Brush
        get() = Brush.horizontalGradient(listOf(AccentViolet, AccentCyan))

    val BackgroundGradient: Brush
        get() = Brush.verticalGradient(listOf(BackgroundTop, BackgroundBottom))

    // Type — at most two weights per screen (semibold + regular).
    val ScreenTitle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
    val CardTitle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    val HeroTitle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    val Subtitle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal)

    /** Telemetry numbers: tabular figures so live values never jitter. */
    val TelemetryValue = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    )
    val TelemetryLabel = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp
    )
}
