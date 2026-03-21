package com.ais.vehiclediagnostics.presentation.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val AIS_DarkColorScheme = darkColorScheme(
    primary = AISBlue,
    onPrimary = TextOnAccent,
    primaryContainer = Color(0xFF00496B),
    onPrimaryContainer = AISBlueLight,
    secondary = AISTeal,
    onSecondary = TextOnAccent,
    secondaryContainer = Color(0xFF005144),
    onSecondaryContainer = Color(0xFF70F7DC),
    tertiary = Color(0xFFCFBCFF),
    onTertiary = Color(0xFF381E72),
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceTint = AISBlue,
    outline = BorderColor,
    outlineVariant = DividerColor,
    error = StatusCritical,
    onError = Color(0xFFFFFFFF),
    errorContainer = StatusCriticalDim,
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = TextPrimary,
    inverseOnSurface = BackgroundDark,
    inversePrimary = AISBlueDark,
    scrim = Color(0xFF000000)
)

@Composable
fun AISTheme(content: @Composable () -> Unit) {
    val colorScheme = AIS_DarkColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AISTypography,
        content = content
    )
}
