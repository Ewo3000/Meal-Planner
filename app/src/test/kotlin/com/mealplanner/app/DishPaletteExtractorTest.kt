package com.mealplanner.app

import androidx.compose.ui.graphics.Color
import com.mealplanner.app.ui.common.DishPaletteColors
import com.mealplanner.app.ui.common.DishPaletteExtractor
import com.mealplanner.app.ui.common.resolveDishGlowColor
import com.mealplanner.app.ui.common.selectPaletteSwatchArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DishPaletteExtractorTest {

    @Test
    fun `selectPaletteSwatchArgb prioritizes vibrant swatches for dark mode and soft light swatches for light mode`() {
        val lightVibrant = 0xFFFFD8A8.toInt()
        val vibrant = 0xFFE67E22.toInt()
        val lightMuted = 0xFFE5D4C0.toInt()
        val muted = 0xFF9C7A5B.toInt()
        val darkVibrant = 0xFF8C3B0B.toInt()
        val dominant = 0xFF555555.toInt()

        assertEquals(
            lightVibrant,
            selectPaletteSwatchArgb(
                lightVibrant = lightVibrant,
                vibrant = vibrant,
                lightMuted = lightMuted,
                muted = muted,
                darkVibrant = darkVibrant,
                dominant = dominant,
                isDark = false
            )
        )
        assertEquals(
            vibrant,
            selectPaletteSwatchArgb(
                lightVibrant = lightVibrant,
                vibrant = vibrant,
                lightMuted = lightMuted,
                muted = muted,
                darkVibrant = darkVibrant,
                dominant = dominant,
                isDark = true
            )
        )
    }

    @Test
    fun `selectPaletteSwatchArgb falls back through remaining swatches when preferred ones are missing`() {
        val dominant = 0xFF336699.toInt()
        assertEquals(
            dominant,
            selectPaletteSwatchArgb(
                lightVibrant = null,
                vibrant = null,
                lightMuted = null,
                muted = null,
                darkVibrant = null,
                dominant = dominant,
                isDark = true
            )
        )
        assertNull(
            selectPaletteSwatchArgb(
                lightVibrant = null,
                vibrant = null,
                lightMuted = null,
                muted = null,
                darkVibrant = null,
                dominant = null,
                isDark = false
            )
        )
    }

    @Test
    fun `resolveDishGlowColor returns theme fallback when no palette color is extracted`() {
        val fallback = Color(0xFF4C6B43)
        assertEquals(
            fallback,
            resolveDishGlowColor(extractedAccent = null, fallbackColor = fallback, isDark = false)
        )
        assertEquals(
            fallback,
            resolveDishGlowColor(extractedAccent = null, fallbackColor = fallback, isDark = true)
        )
    }

    @Test
    fun `DishPaletteColors maps light and dark accent colors cleanly`() {
        val palette = DishPaletteColors(
            lightAccentArgb = 0xFFFFCC80.toInt(),
            darkAccentArgb = 0xFFE65100.toInt()
        )
        assertEquals(Color(0xFFFFCC80), palette.accentFor(isDark = false))
        assertEquals(Color(0xFFE65100), palette.accentFor(isDark = true))
    }

    @Test
    fun `buildCacheKey distinguishes dishes and updated image payloads`() {
        val keyA1 = DishPaletteExtractor.buildCacheKey("dish-1", "img_payload_v1")
        val keyA2 = DishPaletteExtractor.buildCacheKey("dish-1", "img_payload_v2_longer")
        val keyB1 = DishPaletteExtractor.buildCacheKey("dish-2", "img_payload_v1")

        assertNotEquals(keyA1, keyA2)
        assertNotEquals(keyA1, keyB1)
    }
}
