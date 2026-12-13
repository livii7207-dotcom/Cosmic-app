package com.ais.vehiclediagnostics.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.R

// Display fonts from the original build — kept defined so older references
// still compile. New screens use the system font (FontFamily.Default) for
// the clean, Apple-like look; the sci-fi display fonts are no longer used
// for headings or body text.
val OrbitronFamily = FontFamily(
    Font(R.font.orbitron_regular,  FontWeight.Normal),
    Font(R.font.orbitron_semibold, FontWeight.SemiBold),
    Font(R.font.orbitron_bold,     FontWeight.Bold),
)

val RajdhaniFamily = FontFamily(
    Font(R.font.rajdhani_regular,  FontWeight.Normal),
    Font(R.font.rajdhani_medium,   FontWeight.Medium),
    Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
)

// Clean minimal type scale: system sans, no hardcoded colours — text
// inherits the theme's onBackground / onSurface so dark and light both
// read correctly. Sizes stay close to the Material defaults.
// Weights are deliberately heavy across the board (Liv, Dec 2026: keep
// the system font, just make it bolder) — headings extra-bold, body
// medium instead of regular, labels semibold/bold. No custom font
// files are used anywhere here.
val AISTypography = Typography(
    displayLarge  = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 57.sp, lineHeight = 64.sp,  letterSpacing = (-0.25).sp),
    displayMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 45.sp, lineHeight = 52.sp),
    headlineLarge  = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold,      fontSize = 24.sp, lineHeight = 32.sp),
    headlineSmall  = TextStyle(fontWeight = FontWeight.Bold,      fontSize = 20.sp, lineHeight = 28.sp),
    titleLarge  = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold,      fontSize = 16.sp, lineHeight = 24.sp,  letterSpacing = 0.15.sp),
    titleSmall  = TextStyle(fontWeight = FontWeight.SemiBold,  fontSize = 14.sp, lineHeight = 20.sp,  letterSpacing = 0.1.sp),
    bodyLarge   = TextStyle(fontWeight = FontWeight.Medium,    fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium  = TextStyle(fontWeight = FontWeight.Medium,    fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall   = TextStyle(fontWeight = FontWeight.Medium,    fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge  = TextStyle(fontWeight = FontWeight.Bold,      fontSize = 14.sp, lineHeight = 20.sp,  letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold,  fontSize = 12.sp, lineHeight = 16.sp,  letterSpacing = 0.5.sp),
    labelSmall  = TextStyle(fontWeight = FontWeight.SemiBold,  fontSize = 11.sp, lineHeight = 16.sp,  letterSpacing = 0.5.sp),
)
