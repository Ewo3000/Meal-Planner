package com.mealplanner.app.ui.common

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.palette.graphics.Palette
import com.mealplanner.app.data.media.DishImageProcessor
import com.mealplanner.app.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DishPaletteColors(
    val lightAccentArgb: Int?,
    val darkAccentArgb: Int?
) {
    fun accentFor(isDark: Boolean): Color? {
        val argb = if (isDark) darkAccentArgb else lightAccentArgb
        return argb?.let { Color(it) }
    }
}

object DishPaletteExtractor {

    private const val CACHE_CAPACITY = 96
    private val paletteCache = LruCache<String, DishPaletteColors>(CACHE_CAPACITY)

    fun buildCacheKey(dishId: String?, imageBase64: String): String {
        val idPart = dishId?.takeIf { it.isNotBlank() } ?: "anon"
        return "${idPart}_${imageBase64.length}_${imageBase64.hashCode()}"
    }

    fun getCachedPalette(dishId: String?, imageBase64: String?): DishPaletteColors? {
        if (imageBase64.isNullOrBlank()) return null
        return paletteCache.get(buildCacheKey(dishId, imageBase64))
    }

    suspend fun extractPaletteAsync(
        dishId: String?,
        imageBase64: String?
    ): DishPaletteColors? {
        if (imageBase64.isNullOrBlank()) return null
        val key = buildCacheKey(dishId, imageBase64)
        paletteCache.get(key)?.let { return it }

        val imageBitmap = DishImageProcessor.decodeBase64ToImageBitmapAsync(imageBase64)
            ?: return null

        return withContext(Dispatchers.Default) {
            paletteCache.get(key)?.let { return@withContext it }
            runCatching {
                val androidBitmap = imageBitmap.asAndroidBitmap()
                val paletteBitmap = if (androidBitmap.config == Bitmap.Config.HARDWARE) {
                    androidBitmap.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    androidBitmap
                }
                try {
                    val palette = Palette.from(paletteBitmap)
                        .maximumColorCount(12)
                        .resizeBitmapArea(112 * 112)
                        .generate()
                    val extracted = DishPaletteColors(
                        lightAccentArgb = selectPaletteSwatchArgb(
                            lightVibrant = palette.lightVibrantSwatch?.rgb,
                            vibrant = palette.vibrantSwatch?.rgb,
                            lightMuted = palette.lightMutedSwatch?.rgb,
                            muted = palette.mutedSwatch?.rgb,
                            darkVibrant = palette.darkVibrantSwatch?.rgb,
                            dominant = palette.dominantSwatch?.rgb,
                            isDark = false
                        ),
                        darkAccentArgb = selectPaletteSwatchArgb(
                            lightVibrant = palette.lightVibrantSwatch?.rgb,
                            vibrant = palette.vibrantSwatch?.rgb,
                            lightMuted = palette.lightMutedSwatch?.rgb,
                            muted = palette.mutedSwatch?.rgb,
                            darkVibrant = palette.darkVibrantSwatch?.rgb,
                            dominant = palette.dominantSwatch?.rgb,
                            isDark = true
                        )
                    )
                    paletteCache.put(key, extracted)
                    extracted
                } finally {
                    if (paletteBitmap !== androidBitmap && !paletteBitmap.isRecycled) {
                        paletteBitmap.recycle()
                    }
                }
            }.getOrNull()
        }
    }

    internal fun clearCacheForTest() {
        paletteCache.evictAll()
    }
}

/**
 * Pure swatch priority selector for Light vs Dark mode so dish accents remain soft and legible.
 */
fun selectPaletteSwatchArgb(
    lightVibrant: Int?,
    vibrant: Int?,
    lightMuted: Int?,
    muted: Int?,
    darkVibrant: Int?,
    dominant: Int?,
    isDark: Boolean
): Int? = if (isDark) {
    vibrant ?: darkVibrant ?: muted ?: dominant ?: lightVibrant ?: lightMuted
} else {
    lightVibrant ?: vibrant ?: lightMuted ?: muted ?: dominant ?: darkVibrant
}

/**
 * Softens a raw extracted swatch toward the active theme accent so the ambient glow stays subtle.
 */
fun resolveDishGlowColor(
    extractedAccent: Color?,
    fallbackColor: Color,
    isDark: Boolean
): Color {
    val base = extractedAccent ?: return fallbackColor
    return if (isDark) {
        lerp(base, fallbackColor, 0.16f)
    } else {
        lerp(base, fallbackColor, 0.22f)
    }
}

@Composable
fun rememberDishAccentColor(
    dishId: String?,
    imageBase64: String?,
    fallbackColor: Color = MaterialTheme.colorScheme.primary
): Color {
    val isDark = LocalIsDarkTheme.current
    val cachedPalette = remember(dishId, imageBase64) {
        DishPaletteExtractor.getCachedPalette(dishId, imageBase64)
    }
    val extractedPalette by produceState(
        initialValue = cachedPalette,
        key1 = dishId,
        key2 = imageBase64
    ) {
        if (value == null && !imageBase64.isNullOrBlank()) {
            value = DishPaletteExtractor.extractPaletteAsync(dishId, imageBase64)
        }
    }
    return remember(extractedPalette, fallbackColor, isDark) {
        resolveDishGlowColor(
            extractedAccent = extractedPalette?.accentFor(isDark),
            fallbackColor = fallbackColor,
            isDark = isDark
        )
    }
}
