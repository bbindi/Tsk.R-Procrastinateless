package com.brixavier.tskr.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.google.android.material.color.MaterialColors

// Fallback Seed & Semantic Base Tokens (harmonized with dynamic primary at runtime)
val PrimaryBlue = Color(0xFF33618D)
val CriticalPurple = Color(0xFF9C27B0)
val WarningOrange = Color(0xFFB86B14)
val SuccessGreen = Color(0xFF2E7D4F)
val SecondaryGray = Color(0xFF526070)

// Semantic Task Status Base Colors (harmonized toward theme primary via harmonizeWithTheme)
val StatusOverdueLight = Color(0xFFBA1A1A)
val StatusOverdueDark = Color(0xFFFFB4AB)

val StatusUpcomingLight = Color(0xFFB35F00)
val StatusUpcomingDark = Color(0xFFFFB86B)

val StatusCompletedLight = Color(0xFF2B6E46)
val StatusCompletedDark = Color(0xFF8CD6A6)

// Semantic Important Priority Badge Colors (harmonized crimson/coral urgency)
val ImportantBadgeContentLight = Color(0xFF93000A)
val ImportantBadgeContentDark = Color(0xFFFFB4AB)

/**
 * Harmonizes a semantic or custom accent color with the active Material You [primary]
 * using Material Color Utilities so custom colors feel cohesive across any wallpaper.
 */
fun harmonizeWithPrimary(color: Color, primary: Color): Color =
    Color(MaterialColors.harmonize(color.toArgb(), primary.toArgb()))

fun getStatusOverdueColor(isDark: Boolean): Color = if (isDark) StatusOverdueDark else StatusOverdueLight
fun getStatusOverdueColor(colorScheme: ColorScheme): Color = colorScheme.error

fun getStatusUpcomingColor(isDark: Boolean): Color = if (isDark) StatusUpcomingDark else StatusUpcomingLight
fun getStatusUpcomingColor(colorScheme: ColorScheme, isDark: Boolean): Color =
    harmonizeWithPrimary(getStatusUpcomingColor(isDark), colorScheme.primary)

fun getStatusCompletedColor(isDark: Boolean): Color = if (isDark) StatusCompletedDark else StatusCompletedLight
fun getStatusCompletedColor(colorScheme: ColorScheme, isDark: Boolean): Color =
    harmonizeWithPrimary(getStatusCompletedColor(isDark), colorScheme.primary)

fun getImportantBadgeContainerColor(isDark: Boolean): Color =
    getStatusOverdueColor(isDark).copy(alpha = if (isDark) 0.16f else 0.11f)
fun getImportantBadgeContentColor(isDark: Boolean): Color =
    if (isDark) ImportantBadgeContentDark else ImportantBadgeContentLight

// Fallback Theme Tokens (Android < 12) - Calm Slate & Blue M3 Palette
val DarkPrimary = Color(0xFF9ECAFF)
val DarkOnPrimary = Color(0xFF003258)
val DarkPrimaryContainer = Color(0xFF154974)
val DarkOnPrimaryContainer = Color(0xFFD1E4FF)

val DarkBackground = Color(0xFF111318)
val DarkOnBackground = Color(0xFFE2E2E9)
val DarkSurface = Color(0xFF111318)
val DarkOnSurface = Color(0xFFE2E2E9)
val DarkSurfaceVariant = Color(0xFF42474E)
val DarkOnSurfaceVariant = Color(0xFFC2C7CF)

val DarkOutline = Color(0xFF8C9199)
val DarkOutlineVariant = Color(0xFF42474E)
val DarkError = Color(0xFFFFB4AB)

val LightPrimary = Color(0xFF33618D)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightBackground = Color(0xFFF8F9FF)
val LightOnBackground = Color(0xFF191C20)
val LightSurface = Color(0xFFF8F9FF)
val LightOnSurface = Color(0xFF191C20)
val LightOutline = Color(0xFF73777F)
