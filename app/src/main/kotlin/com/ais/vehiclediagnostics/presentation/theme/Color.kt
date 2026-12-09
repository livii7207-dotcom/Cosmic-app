package com.ais.vehiclediagnostics.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── Cosmic theme palettes ─────────────────────────────────────────────────────
// Clean minimal, Apple-like. One quiet accent (electric violet #7C6CFF);
// colour is used only for status — green healthy / amber check / red fault —
// never as decoration. Dark is the default; light is an option in Settings.
//
// Dark:  near-black background, cards one step lighter, 1px low-contrast
//        borders, no shadows, no glow, no gradients on cards.
// Light: soft off-white background (#F5F5F7), white cards, hairline borders.

// ── Primary brand palette (same in both themes) ─────────────────────────────
val AISBlue        = Color(0xFF7C6CFF)  // Electric violet — the one Cosmic accent
val AISBlueDark    = Color(0xFF5A48D6)  // Dark violet
val AISBlueLight   = Color(0xFFA79BFF)  // Light violet
val AISTeal        = Color(0xFF4DD8FF)  // Cyan — icon key stroke only, not UI chrome
val NeonBlue       = Color(0xFF4DD8FF)  // Cyan (kept for legacy references)
val AISViolet      = Color(0xFFA79BFF)  // Light violet
val AISVioletLight = Color(0xFFC9C2FF)  // Light violet accent
val AISVioletDark  = Color(0xFF3D2E7A)  // Dark violet

// ── Status / alert scale — colour is for status only (same both themes) ────
val StatusGood        = Color(0xFF34D399)
val StatusGoodDim     = Color(0xFF0B2E22)
val StatusWarning     = Color(0xFFF5B544)  // Amber
val StatusWarningDim  = Color(0xFF33260A)
val StatusCritical    = Color(0xFFF87171)  // Red
val StatusCriticalDim = Color(0xFF3D1414)
val StatusInfo        = Color(0xFF7C6CFF)  // Violet accent
val StatusUnknown     = Color(0xFF6B7280)

// ── Gauge / chart ─────────────────────────────────────────────────────────────
val GaugeRed    = Color(0xFFF87171)
val GaugeOrange = Color(0xFFF5B544)
val GaugeYellow = Color(0xFFF5B544)
val GaugeGreen  = Color(0xFF34D399)
val GaugeBlue   = Color(0xFF7C6CFF)

// ── Glow colours (legacy — no longer used; kept for references) ─────────────
val GlowBlue   = Color(0xFF7C6CFF)
val GlowViolet = Color(0xFFA79BFF)
val GlowRed    = Color(0xFFF87171)
val GlowCyan   = Color(0xFF4DD8FF)
val GlowGreen  = Color(0xFF34D399)

// ── Theme-aware palette ───────────────────────────────────────────────────────
// Screens read these through `CosmicColors` (a @Composable accessor backed
// by a CompositionLocal) so the whole app follows the dark / light choice
// in Settings. Never read a palette colour outside a @Composable.
data class CosmicPalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val card: Color,
    val cardElevated: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textDim: Color,
    val divider: Color,
    val border: Color,
    val chatAssistantBubble: Color,
    val onAccent: Color
)

val CosmicDarkPalette = CosmicPalette(
    background = Color(0xFF0B0E14),          // Near black
    surface = Color(0xFF12151F),             // One step lighter than background
    surfaceVariant = Color(0xFF1A1F2E),      // Muted surface
    card = Color(0xFF12151F),
    cardElevated = Color(0xFF1A1F2E),
    textPrimary = Color(0xFFF5F6FA),         // Near white
    textSecondary = Color(0xFF9AA3B2),       // Muted grey-blue
    textDim = Color(0xFF6B7280),             // Muted grey
    divider = Color(0xFF232838),
    border = Color(0xFF2A3042),
    chatAssistantBubble = Color(0xFF1A1F2E),
    onAccent = Color(0xFF0B0E14)
)

val CosmicLightPalette = CosmicPalette(
    background = Color(0xFFF5F5F7),          // Apple-like soft off-white
    surface = Color(0xFFFFFFFF),             // White
    surfaceVariant = Color(0xFFF0F0F3),      // Light grey surface
    card = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF1D1D1F),         // Near black
    textSecondary = Color(0xFF6E6E73),       // Muted grey
    textDim = Color(0xFF8E8E93),             // Light grey
    divider = Color(0xFFE5E5EA),
    border = Color(0xFFD1D1D6),
    chatAssistantBubble = Color(0xFFF0F0F3),
    onAccent = Color(0xFFFFFFFF)
)

val LocalCosmicPalette = staticCompositionLocalOf { CosmicDarkPalette }

/** The current theme palette. Use inside @Composable functions only. */
val CosmicColors: CosmicPalette
    @Composable get() = LocalCosmicPalette.current

// ── Legacy dark aliases ───────────────────────────────────────────────────────
// Kept so older references still compile. New code must use CosmicColors.
val BackgroundDark         = CosmicDarkPalette.background
val SurfaceDark            = CosmicDarkPalette.surface
val SurfaceVariant         = CosmicDarkPalette.surfaceVariant
val CardBackground         = CosmicDarkPalette.card
val CardBackgroundElevated = CosmicDarkPalette.cardElevated
val TextPrimary            = CosmicDarkPalette.textPrimary
val TextSecondary          = CosmicDarkPalette.textSecondary
val TextDim                = CosmicDarkPalette.textDim
val TextOnAccent           = CosmicDarkPalette.onAccent
val DividerColor           = CosmicDarkPalette.divider
val BorderColor            = CosmicDarkPalette.border

// ── Chat bubbles ───────────────────────────────────────────────────────────────
val ChatUserBubble      = Color(0xFF7C6CFF)  // Violet accent for user messages
val ChatAssistantBubble = CosmicDarkPalette.chatAssistantBubble
val ChatUserText        = Color(0xFFFFFFFF)  // White text on the violet bubble
val ChatAssistantText   = CosmicDarkPalette.textPrimary
