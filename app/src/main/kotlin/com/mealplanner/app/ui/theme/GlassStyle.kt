package com.mealplanner.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint

data class GlassStyle(
    val containerColor: Color,
    val border: BorderStroke,
    val hazeStyle: HazeStyle
)

@Composable
fun resolveGlassNavBarStyle(): GlassStyle {
    val isDark = LocalIsDarkTheme.current
    val baseSurface = MaterialTheme.colorScheme.surfaceContainer
    val tintColor = baseSurface.copy(alpha = if (isDark) 0.52f else 0.58f)
    val fallbackColor = baseSurface.copy(alpha = if (isDark) 0.86f else 0.88f)
    return GlassStyle(
        containerColor = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.24f else 0.88f),
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.20f else 0.32f)
                )
            )
        ),
        hazeStyle = HazeStyle(
            backgroundColor = baseSurface,
            tint = HazeTint(tintColor),
            blurRadius = 24.dp,
            noiseFactor = if (isDark) 0.08f else 0.05f,
            fallbackTint = HazeTint(fallbackColor)
        )
    )
}

fun Modifier.topAlphaFadeMask(
    fadeStartPx: Float,
    fadeEndPx: Float
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        if (fadeEndPx > 1f && size.height > 0f) {
            val endY = fadeEndPx.coerceAtMost(size.height)
            val startFraction = (fadeStartPx / endY).coerceIn(0f, 0.95f)
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    startFraction to Color.Transparent,
                    1.0f to Color.Black,
                    startY = 0f,
                    endY = endY
                ),
                size = Size(size.width, endY),
                blendMode = BlendMode.DstIn
            )
        }
    }
