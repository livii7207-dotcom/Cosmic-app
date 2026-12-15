package com.ais.vehiclediagnostics.presentation.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    var BackgroundTop by mutableStateOf(Color(0xFF08080C))
    var BackgroundBottom by mutableStateOf(Color(0xFF0E0B1A))

    // Surfaces
    var SmokedGlass by mutableStateOf(Color(0xB80E121C))          // rgba(14,18,28,0.72)
    var SmokedGlassLight by mutableStateOf(Color(0xB8FFFFFF))     // light-theme glass
    var CardBorder by mutableStateOf(Color(0x14FFFFFF))           // white 8%
    var TopHighlight by mutableStateOf(Color(0x1FFFFFFF))         // white 12% hairline

    // Accent
    var AccentViolet by mutableStateOf(Color(0xFF8B7CFF))
    var AccentCyan by mutableStateOf(Color(0xFF4FD1FF))
    var AccentTint by mutableStateOf(Color(0xFFA99BFF))           // monochrome icon tint
    var Amber by mutableStateOf(Color(0xFFFBBF24))                // scan / faults

    // Semantic
    var Green by mutableStateOf(Color(0xFF34D399))
    var Red by mutableStateOf(Color(0xFFF87171))

    // Text
    var TextPrimary by mutableStateOf(Color(0xFFF5F5F7))
    var TextSecondary by mutableStateOf(Color(0x99F5F5F7))        // 60%
    var TextTertiary by mutableStateOf(Color(0x61F5F5F7))         // 38%

    /**
     * Flip every token between the dark and light palettes. Tokens are
     * snapshot state, so every screen reading them recomposes when the
     * user switches Appearance in Settings. (Before this, tokens were
     * hardcoded dark and the Light choice changed nothing on screen.)
     */
    fun applyTheme(dark: Boolean) {
        if (dark) {
            BackgroundTop = Color(0xFF08080C)
            BackgroundBottom = Color(0xFF0E0B1A)
            SmokedGlass = Color(0xB80E121C)
            CardBorder = Color(0x14FFFFFF)
            TopHighlight = Color(0x1FFFFFFF)
            AccentViolet = Color(0xFF8B7CFF)
            AccentCyan = Color(0xFF4FD1FF)
            AccentTint = Color(0xFFA99BFF)
            Amber = Color(0xFFFBBF24)
            Green = Color(0xFF34D399)
            Red = Color(0xFFF87171)
            TextPrimary = Color(0xFFF5F5F7)
            TextSecondary = Color(0x99F5F5F7)
            TextTertiary = Color(0x61F5F5F7)
        } else {
            BackgroundTop = Color(0xFFF5F5F7)
            BackgroundBottom = Color(0xFFE9E6F7)
            SmokedGlass = Color(0xB8FFFFFF)
            CardBorder = Color(0x1A000000)
            TopHighlight = Color(0x33000000)
            AccentViolet = Color(0xFF6D5DF6)
            AccentCyan = Color(0xFF0891B2)
            AccentTint = Color(0xFF5A48D6)
            Amber = Color(0xFFB45309)
            Green = Color(0xFF059669)
            Red = Color(0xFFDC2626)
            TextPrimary = Color(0xFF1D1D1F)
            TextSecondary = Color(0x991D1D1F)
            TextTertiary = Color(0x611D1D1F)
        }
    }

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
