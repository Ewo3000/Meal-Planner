package com.mealplanner.app

import androidx.compose.ui.graphics.Color
import com.mealplanner.app.domain.model.AppPreferences
import com.mealplanner.app.ui.theme.AMBIENT_GLOW_AGSL
import com.mealplanner.app.ui.theme.FallbackDarkColorScheme
import com.mealplanner.app.ui.theme.FallbackLightColorScheme
import com.mealplanner.app.ui.theme.oledDarkColorScheme
import com.mealplanner.app.ui.theme.resolveAmbientGlowPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientGlowPaletteTest {

    @Test
    fun `ambient glow is enabled by default in AppPreferences`() {
        assertTrue(AppPreferences().ambientGlowEnabled)
    }

    @Test
    fun `light mode glow uses container colors with fresh alpha range`() {
        val palette = resolveAmbientGlowPalette(
            colorScheme = FallbackLightColorScheme,
            isDark = false
        )

        assertEquals(FallbackLightColorScheme.background, palette.baseColor)
        assertEquals(FallbackLightColorScheme.primaryContainer, palette.primaryGlow)
        assertEquals(FallbackLightColorScheme.tertiaryContainer, palette.tertiaryGlow)
        assertTrue(palette.primaryAlpha in 0.45f..0.65f)
        assertTrue(palette.tertiaryAlpha in 0.35f..0.50f)
    }

    @Test
    fun `dark mode glow uses primary and tertiary accents with subtle alpha range`() {
        val palette = resolveAmbientGlowPalette(
            colorScheme = FallbackDarkColorScheme,
            isDark = true
        )

        assertEquals(FallbackDarkColorScheme.background, palette.baseColor)
        assertEquals(FallbackDarkColorScheme.primary, palette.primaryGlow)
        assertEquals(FallbackDarkColorScheme.tertiary, palette.tertiaryGlow)
        assertTrue(palette.primaryAlpha in 0.22f..0.28f)
        assertTrue(palette.tertiaryAlpha in 0.14f..0.20f)
    }

    @Test
    fun `oled dark mode preserves true black base while keeping accent glow`() {
        val oledScheme = oledDarkColorScheme(FallbackDarkColorScheme)
        val palette = resolveAmbientGlowPalette(
            colorScheme = oledScheme,
            isDark = true
        )

        assertEquals(Color(0xFF000000), palette.baseColor)
        assertEquals(oledScheme.primary, palette.primaryGlow)
        assertEquals(oledScheme.tertiary, palette.tertiaryGlow)
    }

    @Test
    fun `agsl shader does not contain invalid numeric suffixes`() {
        val invalidSuffixRegex = Regex("\\b\\d+\\.\\d+[fhFH]\\b")
        assertTrue(
            "AGSL shader must not contain f/h numeric suffixes",
            !invalidSuffixRegex.containsMatchIn(AMBIENT_GLOW_AGSL)
        )
    }
}
