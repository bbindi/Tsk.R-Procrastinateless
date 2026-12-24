package com.brixavier.tskr.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = DarkError,
    tertiary = StatusCompletedDark,
    tertiaryContainer = Color(0xFF005221),
    onTertiaryContainer = Color(0xFF85F8AA)
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1E4FF),
    onPrimaryContainer = Color(0xFF001D36),
    secondary = SecondaryGray,
    secondaryContainer = Color(0xFFE1E2EC),
    onSecondaryContainer = Color(0xFF191C23),
    tertiary = StatusCompletedLight,
    tertiaryContainer = Color(0xFFD7E8DE),
    onTertiaryContainer = Color(0xFF00210B),
    background = Color(0xFFFDFBFF),
    onBackground = Color(0xFF191C1E),
    surface = Color(0xFFFDFBFF),
    onSurface = Color(0xFF191C1E),
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF44474E),
    outline = Color(0xFF74777F),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

/**
 * Subtly moderates dark-mode surface, background, and outline saturation from dynamic
 * Material You schemes so colors stay cohesive on both standard devices and high-saturation
 * custom ROMs without stripping out dynamic color personality.
 */
private fun ColorScheme.softenDarkSurfaces(): ColorScheme {
    val neutralSlate = Color(0xFF121316)
    val neutralElevated = Color(0xFF1E2025)
    val neutralOutline = Color(0xFF474A52)
    val neutralOutlineVariant = Color(0xFF2E3138)
    return copy(
        background = lerp(background, neutralSlate, 0.28f),
        surface = lerp(surface, neutralSlate, 0.28f),
        surfaceDim = lerp(surfaceDim, neutralSlate, 0.28f),
        surfaceBright = lerp(surfaceBright, neutralElevated, 0.25f),
        surfaceContainerLowest = lerp(surfaceContainerLowest, neutralSlate, 0.30f),
        surfaceContainerLow = lerp(surfaceContainerLow, neutralSlate, 0.26f),
        surfaceContainer = lerp(surfaceContainer, neutralElevated, 0.26f),
        surfaceContainerHigh = lerp(surfaceContainerHigh, neutralElevated, 0.28f),
        surfaceContainerHighest = lerp(surfaceContainerHighest, neutralElevated, 0.28f),
        surfaceVariant = lerp(surfaceVariant, neutralElevated, 0.28f),
        outline = lerp(outline, neutralOutline, 0.25f),
        outlineVariant = lerp(outlineVariant, neutralOutlineVariant, 0.30f)
    )
}

/**
 * Custom Material 3 Theme for the Reminder App.
 * Supports Light, Dark, and System Theme modes with Material You dynamic colors on Android 12+.
 */
@Composable
fun ReminderAppTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context).softenDarkSurfaces()
            else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
