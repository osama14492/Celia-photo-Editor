package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val CeliaDarkColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = AmberGoldDark,
    primaryContainer = AmberGoldContainer,
    onPrimaryContainer = AmberGoldOnContainer,
    secondary = RoseCopper,
    onSecondary = Color(0xFF2E0D14),
    secondaryContainer = RoseCopperContainer,
    onSecondaryContainer = RoseCopperOnContainer,
    tertiary = StudioSuccess,
    background = DarkStudioBackground,
    onBackground = StudioIvory,
    surface = DarkStudioSurface,
    onSurface = StudioIvory,
    surfaceVariant = DarkStudioSurfaceVariant,
    onSurfaceVariant = StudioSlate,
    surfaceContainerHigh = DarkStudioSurfaceHigh,
    outline = DarkStudioOutline,
    error = StudioError,
    onError = Color(0xFF280505)
)

private val CeliaLightColorScheme = lightColorScheme(
    primary = LightAmberPrimary,
    onPrimary = Color.White,
    primaryContainer = LightAmberContainer,
    onPrimaryContainer = LightAmberOnContainer,
    secondary = Color(0xFFB0435A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9DF),
    onSecondaryContainer = Color(0xFF3E0816),
    tertiary = Color(0xFF1B8A4B),
    background = LightStudioBackground,
    onBackground = LightStudioInk,
    surface = LightStudioSurface,
    onSurface = LightStudioInk,
    surfaceVariant = LightStudioSurfaceVariant,
    onSurfaceVariant = LightStudioMuted,
    surfaceContainerHigh = Color(0xFFE4DFD4),
    outline = LightStudioOutline,
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

val CeliaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class StudioThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

@Composable
fun CeliaPhotoEditorTheme(
    themeMode: StudioThemeMode = StudioThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        StudioThemeMode.DARK -> true
        StudioThemeMode.LIGHT -> false
        StudioThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDarkTheme) CeliaDarkColorScheme else CeliaLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDarkTheme
                    isAppearanceLightNavigationBars = !useDarkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CeliaTypography,
        shapes = CeliaShapes,
        content = content
    )
}
