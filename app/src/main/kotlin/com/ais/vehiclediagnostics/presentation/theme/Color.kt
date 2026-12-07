package com.ais.vehiclediagnostics.presentation.theme

import androidx.compose.ui.graphics.Color

// ── Cosmic "Quiet Chrome" Theme ──────────────────────────────────────────────
// Dark-first, quiet chrome (2026 UI polish): near-black background, cards one
// step lighter, 1px low-contrast borders, no drop shadows, no gradients on
// cards. One Cosmic accent (electric violet); colour is used only for
// status — green healthy / amber check / red fault — never as decoration.
// color-anchor-bg:      #0B0E14 (Near black)
// color-primary-accent: #7C6CFF (Electric violet)
// color-secondary:      #4DD8FF (Cyan — reserved for the app-icon key stroke)
// color-surface:        #12151F (One step lighter than background)

// ── Primary brand palette ──────────────────────────────────────────────────────
val AISBlue        = Color(0xFF7C6CFF)  // Electric violet — the one Cosmic accent
val AISBlueDark    = Color(0xFF5A48D6)  // Dark violet
val AISBlueLight   = Color(0xFFA79BFF)  // Light violet
val AISTeal        = Color(0xFF4DD8FF)  // Cyan — icon key stroke only, not UI chrome
val NeonBlue       = Color(0xFF4DD8FF)  // Cyan (kept for legacy references)
val AISViolet      = Color(0xFFA79BFF)  // Light violet
val AISVioletLight = Color(0xFFC9C2FF)  // Light violet accent
val AISVioletDark  = Color(0xFF3D2E7A)  // Dark violet

// ── Backgrounds — quiet dark ─────────────────────────────────────────────────
val BackgroundDark         = Color(0xFF0B0E14)  // Near black
val SurfaceDark            = Color(0xFF12151F)  // One step lighter than background
val SurfaceVariant         = Color(0xFF1A1F2E)  // Muted surface
val CardBackground         = Color(0xFF12151F)  // Card dark
val CardBackgroundElevated = Color(0xFF1A1F2E)  // Elevated card

// ── Status / alert scale — colour is for status only ────────────────────────
val StatusGood        = Color(0xFF34D399)
val StatusGoodDim     = Color(0xFF0B2E22)
val StatusWarning     = Color(0xFFF5B544)  // Amber
val StatusWarningDim  = Color(0xFF33260A)
val StatusCritical    = Color(0xFFF87171)  // Red
val StatusCriticalDim = Color(0xFF3D1414)
val StatusInfo        = Color(0xFF7C6CFF)  // Violet accent
val StatusUnknown     = Color(0xFF6B7280)

// ── Text ──────────────────────────────────────────────────────────────────────
val TextPrimary   = Color(0xFFF5F6FA) // Near white
val TextSecondary = Color(0xFF9AA3B2) // Muted grey-blue
val TextDim       = Color(0xFF6B7280) // Muted grey
val TextOnAccent  = Color(0xFF0B0E14)

// ── Gauge / chart ─────────────────────────────────────────────────────────────
val GaugeRed    = Color(0xFFF87171)
val GaugeOrange = Color(0xFFF5B544)
val GaugeYellow = Color(0xFFF5B544)
val GaugeGreen  = Color(0xFF34D399)
val GaugeBlue   = Color(0xFF7C6CFF)

// ── Glow borders (legacy — no longer used by cards; kept for references) ────
val GlowBlue   = Color(0xFF7C6CFF)
val GlowViolet = Color(0xFFA79BFF)
val GlowRed    = Color(0xFFF87171)
val GlowCyan   = Color(0xFF4DD8FF)
val GlowGreen  = Color(0xFF34D399)

// ── Structural — 1px low-contrast borders ────────────────────────────────────
val DividerColor = Color(0xFF232838)
val BorderColor  = Color(0xFF2A3042)

// ── Chat bubbles ───────────────────────────────────────────────────────────────
val ChatUserBubble      = Color(0xFF7C6CFF)  // Violet accent for user messages
val ChatAssistantBubble = Color(0xFF1A1F2E)  // Quiet surface for assistant messages
val ChatUserText        = Color(0xFF0B0E14)  // Dark text on bright bubble
val ChatAssistantText   = Color(0xFFF5F6FA)  // Light text on dark bubble
