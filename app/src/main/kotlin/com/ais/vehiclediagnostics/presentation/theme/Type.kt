package com.ais.vehiclediagnostics.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.R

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

val AISTypography = Typography(
    displayLarge  = TextStyle(fontFamily = OrbitronFamily, fontWeight = FontWeight.Bold,     fontSize = 57.sp, lineHeight = 64.sp,  letterSpacing = (-0.25).sp, color = TextPrimary),
    displayMedium = TextStyle(fontFamily = OrbitronFamily, fontWeight = FontWeight.Bold,     fontSize = 45.sp, lineHeight = 52.sp,  color = TextPrimary),
    headlineLarge  = TextStyle(fontFamily = OrbitronFamily, fontWeight = FontWeight.Bold,    fontSize = 32.sp, lineHeight = 40.sp,  color = TextPrimary),
    headlineMedium = TextStyle(fontFamily = OrbitronFamily, fontWeight = FontWeight.SemiBold,fontSize = 24.sp, lineHeight = 32.sp,  color = TextPrimary),
    headlineSmall  = TextStyle(fontFamily = OrbitronFamily, fontWeight = FontWeight.SemiBold,fontSize = 20.sp, lineHeight = 28.sp,  color = TextPrimary),
    titleLarge  = TextStyle(fontFamily = OrbitronFamily,  fontWeight = FontWeight.SemiBold,  fontSize = 18.sp, lineHeight = 28.sp,  color = TextPrimary),
    titleMedium = TextStyle(fontFamily = RajdhaniFamily,  fontWeight = FontWeight.Medium,    fontSize = 16.sp, lineHeight = 24.sp,  letterSpacing = 0.15.sp, color = TextPrimary),
    titleSmall  = TextStyle(fontFamily = RajdhaniFamily,  fontWeight = FontWeight.Medium,    fontSize = 14.sp, lineHeight = 20.sp,  letterSpacing = 0.1.sp,  color = TextPrimary),
    bodyLarge   = TextStyle(fontFamily = RajdhaniFamily,  fontWeight = FontWeight.Normal,    fontSize = 16.sp, lineHeight = 24.sp,  color = TextPrimary),
    bodyMedium  = TextStyle(fontFamily = RajdhaniFamily,  fontWeight = FontWeight.Normal,    fontSize = 14.sp, lineHeight = 20.sp,  color = TextSecondary),
    bodySmall   = TextStyle(fontFamily = RajdhaniFamily,  fontWeight = FontWeight.Normal,    fontSize = 12.sp, lineHeight = 16.sp,  color = TextSecondary),
    labelLarge  = TextStyle(fontFamily = OrbitronFamily,  fontWeight = FontWeight.SemiBold,  fontSize = 14.sp, lineHeight = 20.sp,  letterSpacing = 0.1.sp,  color = TextPrimary),
    labelMedium = TextStyle(fontFamily = RajdhaniFamily,  fontWeight = FontWeight.Medium,    fontSize = 12.sp, lineHeight = 16.sp,  letterSpacing = 0.5.sp,  color = TextSecondary),
    labelSmall  = TextStyle(fontFamily = RajdhaniFamily,  fontWeight = FontWeight.Medium,    fontSize = 11.sp, lineHeight = 16.sp,  letterSpacing = 0.5.sp,  color = TextDim),
)
