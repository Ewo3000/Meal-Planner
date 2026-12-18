package com.mealplanner.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.ui.graphics.Color

val FoodHeaderLight = Color(0xFF7CB342)
val FoodHeaderDarkOled = Color(0xFF1B3320)
val DayPillLight = Color(0xFF7CB342)
val DayPillDark = Color(0xFF2E5A36)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val FallbackLightColorScheme: ColorScheme = expressiveLightColorScheme().copy(
    primary = Color(0xFF566B43),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCBD8B6),
    onPrimaryContainer = Color(0xFF1B2611),
    secondary = Color(0xFF6B6D4E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD7DAB9),
    onSecondaryContainer = Color(0xFF232512),
    tertiary = Color(0xFF6F5B7A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDDD0E6),
    onTertiaryContainer = Color(0xFF291A33),
    background = Color(0xFFFAF8F0),
    onBackground = Color(0xFF1C1D18),
    surface = Color(0xFFFAF8F0),
    onSurface = Color(0xFF1C1D18),
    onSurfaceVariant = Color(0xFF55584E),
    outlineVariant = Color(0xFFD3D2C4),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0EFE4),
    surfaceContainer = Color(0xFFE8E6D8),
    surfaceContainerHigh = Color(0xFFDDDCC9),
    surfaceContainerHighest = Color(0xFFD3D2BE)
)

val FallbackDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFBDD4B0),
    onPrimary = Color(0xFF1A2B16),
    primaryContainer = Color(0xFF2B3B2B),
    onPrimaryContainer = Color(0xFFD6EBD0),
    secondary = Color(0xFFBDC4AF),
    onSecondary = Color(0xFF23281C),
    secondaryContainer = Color(0xFF2E342A),
    onSecondaryContainer = Color(0xFFDADFD0),
    tertiary = Color(0xFFCEBEE0),
    onTertiary = Color(0xFF2A1D36),
    tertiaryContainer = Color(0xFF382F40),
    onTertiaryContainer = Color(0xFFE7DCF2),
    background = Color(0xFF0B0D0C),
    onBackground = Color(0xFFE5E8E3),
    surface = Color(0xFF0B0D0C),
    onSurface = Color(0xFFE5E8E3),
    onSurfaceVariant = Color(0xFFA7ADA7),
    outlineVariant = Color(0xFF2C312E),
    surfaceContainerLowest = Color(0xFF070908),
    surfaceContainerLow = Color(0xFF141716),
    surfaceContainer = Color(0xFF191D1B),
    surfaceContainerHigh = Color(0xFF1E2220),
    surfaceContainerHighest = Color(0xFF262B29)
)

/**
 * Overlays true OLED black background & deep charcoal card containers
 * while preserving the active Material You / Dynamic Color accent palette.
 */
fun oledDarkColorScheme(base: ColorScheme): ColorScheme = base.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF262B29),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF141716),
    surfaceContainer = Color(0xFF191D1B),
    surfaceContainerHigh = Color(0xFF1E2220),
    surfaceContainerHighest = Color(0xFF262B29),
    outlineVariant = Color(0xFF262B29)
)
