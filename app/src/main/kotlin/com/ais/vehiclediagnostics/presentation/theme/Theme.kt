package com.ais.vehiclediagnostics.presentation.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val AIS_DarkColorScheme = darkColorScheme(
    primary = AISBlue,
    onPrimary = CosmicDarkPalette.onAccent,
    primaryContainer = Color(0xFF2A2350),
    onPrimaryContainer = AISBlueLight,
    secondary = AISViolet,
    onSecondary = CosmicDarkPalette.textPrimary,
    secondaryContainer = Color(0xFF1E1B33),
    onSecondaryContainer = AISBlueLight,
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF0B0E14),
    background = CosmicDarkPalette.background,
    onBackground = CosmicDarkPalette.textPrimary,
    surface = CosmicDarkPalette.surface,
    onSurface = CosmicDarkPalette.textPrimary,
    surfaceVariant = CosmicDarkPalette.surfaceVariant,
    onSurfaceVariant = CosmicDarkPalette.textSecondary,
    surfaceTint = AISBlue,
    outline = CosmicDarkPalette.border,
    outlineVariant = CosmicDarkPalette.divider,
    error = StatusCritical,
    onError = Color(0xFFFFFFFF),
    errorContainer = StatusCriticalDim,
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = CosmicDarkPalette.textPrimary,
    inverseOnSurface = CosmicDarkPalette.background,
    inversePrimary = AISBlueDark,
    scrim = Color(0xFF000000)
)

private val AIS_LightColorScheme = lightColorScheme(
    primary = AISBlue,
    onPrimary = CosmicLightPalette.onAccent,
    primaryContainer = Color(0xFFE4E1FF),
    onPrimaryContainer = AISBlueDark,
    secondary = AISBlueDark,
    onSecondary = CosmicLightPalette.onAccent,
    secondaryContainer = Color(0xFFEFEAFD),
    onSecondaryContainer = AISBlueDark,
    tertiary = Color(0xFF0E7490),
    onTertiary = Color(0xFFFFFFFF),
    background = CosmicLightPalette.background,
    onBackground = CosmicLightPalette.textPrimary,
    surface = CosmicLightPalette.surface,
    onSurface = CosmicLightPalette.textPrimary,
    surfaceVariant = CosmicLightPalette.surfaceVariant,
    onSurfaceVariant = CosmicLightPalette.textSecondary,
    surfaceTint = AISBlue,
    outline = CosmicLightPalette.border,
    outlineVariant = CosmicLightPalette.divider,
    error = Color(0xFFD92D20),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF7A271A),
    inverseSurface = CosmicLightPalette.textPrimary,
    inverseOnSurface = CosmicLightPalette.background,
    inversePrimary = AISBlue,
    scrim = Color(0xFF000000)
)

/**
 * App theme. Dark is the default (Liv asked for darker-ish); the user can
 * switch to light in Settings → Appearance. The choice is stored in
 * LocalStore and observed by MainActivity, which passes it in here.
 */
@Composable
fun AISTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    // Screens draw with CosmicTokens — flip those too, or Light does nothing.
    CosmicTokens.applyTheme(darkTheme)
    val colorScheme = if (darkTheme) AIS_DarkColorScheme else AIS_LightColorScheme
    val palette = if (darkTheme) CosmicDarkPalette else CosmicLightPalette
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalCosmicPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AISTypography,
            content = content
        )
    }
}
