package com.orion.desktop.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ORION color palette — identical to Android for brand consistency
val ORIONBlue = Color(0xFF00B4D8)
val ORIONBlueDark = Color(0xFF0096C7)
val ORIONTeal = Color(0xFF00F5D4)
val BackgroundDark = Color(0xFF080C10)
val SurfaceDark = Color(0xFF0D1117)
val SurfaceVariant = Color(0xFF161B22)
val CardBackground = Color(0xFF1A2030)
val CardElevated = Color(0xFF1E2738)
val StatusGood = Color(0xFF00E676)
val StatusWarning = Color(0xFFFFD60A)
val StatusCritical = Color(0xFFFF4444)
val StatusUnknown = Color(0xFF78909C)
val TextPrimary = Color(0xFFE8EAF0)
val TextSecondary = Color(0xFF8B95A8)
val TextDim = Color(0xFF4A5568)
val DividerColor = Color(0xFF1E2738)
val BorderColor = Color(0xFF2D3748)

private val ORIONDarkColorScheme = darkColorScheme(
    primary = ORIONBlue,
    onPrimary = Color(0xFF080C10),
    secondary = ORIONTeal,
    onSecondary = Color(0xFF080C10),
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = BorderColor,
    error = StatusCritical,
    onError = Color.White
)

@Composable
fun ORIONDesktopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ORIONDarkColorScheme,
        typography = Typography(
            headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, color = TextPrimary),
            headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, color = TextPrimary),
            titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = TextPrimary),
            titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 15.sp, color = TextPrimary),
            bodyLarge = TextStyle(fontSize = 15.sp, color = TextPrimary),
            bodyMedium = TextStyle(fontSize = 13.sp, color = TextSecondary),
            bodySmall = TextStyle(fontSize = 12.sp, color = TextSecondary),
            labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = TextSecondary)
        ),
        content = content
    )
}
