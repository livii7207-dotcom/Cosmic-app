package com.ais.vehiclediagnostics.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.R

// Bundled exact: orbitron_regular/semibold/bold.ttf +
// rajdhani_regular/medium/semibold.ttf in res/font (verified in repo).
// Orbitron ships no ExtraBold/Italic file: ExtraBold maps to the bold
// file. Italic is deliberately NOT mapped to the upright files —
// declaring them italic made Android believe a real italic face was
// present, so no slant was ever drawn (Liv: titles not italics).
// Leaving italic unmapped lets the text engine synthesize the
// automotive oblique slant from the ExtraBold face.
val OrbitronFamily = FontFamily(
    Font(R.font.orbitron_regular, FontWeight.Normal),
    Font(R.font.orbitron_semibold, FontWeight.SemiBold),
    Font(R.font.orbitron_bold, FontWeight.Bold),
    Font(R.font.orbitron_bold, FontWeight.ExtraBold),
)

val RajdhaniFamily = FontFamily(
    Font(R.font.rajdhani_regular, FontWeight.Normal),
    Font(R.font.rajdhani_medium, FontWeight.Medium),
    Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
)

val CosmicSansFamily: FontFamily = FontFamily.Default
val CosmicMonoFamily: FontFamily = FontFamily.Monospace

val CosmicCardTitleStyle = TextStyle(
    fontFamily = OrbitronFamily,
    fontWeight = FontWeight.ExtraBold,
    fontStyle = FontStyle.Italic,
    fontSize = 22.sp,
    lineHeight = 26.sp,
    letterSpacing = 0.6.sp
)

val CosmicMonoReadoutStyle = TextStyle(
    fontFamily = RajdhaniFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    lineHeight = 20.sp,
    fontFeatureSettings = "tnum"
)

// Cosmic typography: Orbitron is reserved for true hierarchy (screen and
// section headings); Rajdhani carries compact labels/readouts; the default
// sans remains on long-form body copy for comfortable reading.
private fun cosmicHeading(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(
        fontFamily = OrbitronFamily,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = 0.15.sp
    )

private fun cosmicLabel(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(
        fontFamily = RajdhaniFamily,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = 0.25.sp
    )

val AISTypography = Typography(
    displayLarge = cosmicHeading(42, 50, FontWeight.Bold),
    displayMedium = cosmicHeading(34, 42, FontWeight.Bold),
    displaySmall = cosmicHeading(29, 36, FontWeight.SemiBold),
    headlineLarge = cosmicHeading(25, 32, FontWeight.SemiBold),
    headlineMedium = cosmicHeading(21, 28, FontWeight.SemiBold),
    headlineSmall = cosmicHeading(18, 24, FontWeight.SemiBold),
    titleLarge = cosmicLabel(21, 27, FontWeight.SemiBold),
    titleMedium = cosmicLabel(18, 23, FontWeight.SemiBold),
    titleSmall = cosmicLabel(16, 20, FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = CosmicSansFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = CosmicSansFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = CosmicSansFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = cosmicLabel(16, 20),
    labelMedium = cosmicLabel(14, 18),
    labelSmall = cosmicLabel(12, 16, FontWeight.Medium),
)
