package com.ais.vehiclediagnostics.presentation.theme

import androidx.compose.ui.graphics.Color

// ── Design Bible canonical tokens (Section 32.1) ─────────────────────────────
// color-anchor-bg:      #030305
// color-surface-muted:  #1A1C1F
// color-electric-cyan:  #00E5FF
// color-violet-pulse:   #7A4CFF
// color-neon-blue:      #3AD1FF
// color-amber-warning:  #FFB84D
// color-alert-critical: #FF4D4D

// ── Primary brand palette ──────────────────────────────────────────────────────
val AISBlue        = Color(0xFF00E5FF)  // Electric Cyan  — primary identity accent
val AISBlueDark    = Color(0xFF009DB5)  // Darker cyan
val AISBlueLight   = Color(0xFF7DF0FF)  // Pale cyan
val AISTeal        = Color(0xFF00D4B8)  // Teal
val NeonBlue       = Color(0xFF3AD1FF)  // Neon Blue accent
val AISViolet      = Color(0xFF7A4CFF)  // Violet Pulse   — secondary identity accent
val AISVioletLight = Color(0xFFA78BFA)  // Soft violet
val AISVioletDark  = Color(0xFF4C1D95)  // Near-indigo

// ── Backgrounds — interstellar dark ───────────────────────────────────────────
val BackgroundDark         = Color(0xFF030305)  // Anchor BG   — near-black space
val SurfaceDark            = Color(0xFF09111F)  // Deep navy
val SurfaceVariant         = Color(0xFF1A1C1F)  // Surface Muted
val CardBackground         = Color(0xFF0D1628)  // Card navy
val CardBackgroundElevated = Color(0xFF112040)  // Elevated card

// ── Status / alert scale ──────────────────────────────────────────────────────
val StatusGood        = Color(0xFF00E676)
val StatusGoodDim     = Color(0xFF003320)
val StatusWarning     = Color(0xFFFFB84D)  // Amber Warning
val StatusWarningDim  = Color(0xFF3D2F00)
val StatusCritical    = Color(0xFFFF4D4D)  // Alert Critical
val StatusCriticalDim = Color(0xFF3D0000)
val StatusInfo        = Color(0xFF00E5FF)
val StatusUnknown     = Color(0xFF546E7A)

// ── Text ──────────────────────────────────────────────────────────────────────
val TextPrimary   = Color(0xFFEEF2FF)
val TextSecondary = Color(0xFF94A3B8)
val TextDim       = Color(0xFF475569)
val TextOnAccent  = Color(0xFF030305)

// ── Gauge / chart ─────────────────────────────────────────────────────────────
val GaugeRed    = Color(0xFFFF4D4D)
val GaugeOrange = Color(0xFFFF8C00)
val GaugeYellow = Color(0xFFFFB84D)
val GaugeGreen  = Color(0xFF00E676)
val GaugeBlue   = Color(0xFF00E5FF)

// ── Glow borders (neon edge language) ────────────────────────────────────────
val GlowBlue   = Color(0xFF1A6FD4)
val GlowViolet = Color(0xFF6D28D9)
val GlowRed    = Color(0xFFBF1010)
val GlowCyan   = Color(0xFF0E7490)
val GlowGreen  = Color(0xFF065F3C)

// ── Structural ────────────────────────────────────────────────────────────────
val DividerColor = Color(0xFF0F2040)
val BorderColor  = Color(0xFF1E3A5F)
