package com.mealplanner.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.mealplanner.app.domain.model.AppThemeMode

val LocalUseDynamicColor = compositionLocalOf { true }
val LocalIsDarkTheme = compositionLocalOf { false }

@Composable
fun isDarkThemeActive(themeMode: AppThemeMode): Boolean = when (themeMode) {
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    AppThemeMode.LIGHT -> false
    AppThemeMode.DARK_OLED -> true
}

@Composable
fun resolveAppHeaderColors(): Pair<Color, Color> {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val dynamicActive = LocalUseDynamicColor.current
    return if (dynamicActive) {
        if (isLight) {
            MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
        }
    } else {
        val bg = if (isLight) FoodHeaderLight else FoodHeaderDarkOled
        bg to Color.White
    }
}

@Composable
fun resolveDayPillColors(isToday: Boolean, isSwapSource: Boolean): Pair<Color, Color> {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val dynamicActive = LocalUseDynamicColor.current
    return if (dynamicActive) {
        when {
            isSwapSource || isToday -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        }
    } else {
        when {
            isSwapSource -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
            isToday -> (if (isLight) DayPillLight else DayPillDark) to Color.White
            else -> (if (isLight) DayPillLight.copy(alpha = 0.88f) else DayPillDark.copy(alpha = 0.9f)) to Color.White
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MealPlannerTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    useDynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = isDarkThemeActive(themeMode)
    val context = LocalContext.current
    val dynamicActive = useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseColorScheme = when {
        dynamicActive -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> FallbackDarkColorScheme
        else -> FallbackLightColorScheme
    }

    val resolvedColorScheme = if (themeMode == AppThemeMode.DARK_OLED) {
        oledDarkColorScheme(baseColorScheme)
    } else {
        baseColorScheme
    }

    CompositionLocalProvider(
        LocalUseDynamicColor provides dynamicActive,
        LocalIsDarkTheme provides isDark
    ) {
        MaterialExpressiveTheme(
            colorScheme = resolvedColorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = MealPlannerTypography,
            shapes = MealPlannerShapes,
            content = content
        )
    }
}
