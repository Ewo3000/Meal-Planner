package com.mealplanner.app.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt

fun Modifier.collapsingHeader(
    collapsedFraction: Float,
    onFullHeightMeasured: (Int) -> Unit
): Modifier = this
    .clipToBounds()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        onFullHeightMeasured(placeable.height)
        val fraction = collapsedFraction.coerceIn(0f, 1f)
        val visibleHeight = (placeable.height * (1f - fraction)).roundToInt().coerceAtLeast(0)
        layout(placeable.width, visibleHeight) {
            if (visibleHeight > 0) {
                placeable.placeRelative(0, visibleHeight - placeable.height)
            }
        }
    }
