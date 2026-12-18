package com.mealplanner.app.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mealplanner.app.ui.theme.resolveAppHeaderColors
import kotlinx.coroutines.launch

object StartupSplashState {
    var hasPlayed: Boolean = false
}

@Composable
fun StartupSplashOverlay(
    modifier: Modifier = Modifier
) {
    val (headerColor, headerContentColor) = resolveAppHeaderColors()
    val density = LocalDensity.current
    val slideOffsetPx = with(density) { 10.dp.toPx() }

    val ringScale = remember { Animatable(0.72f) }
    val ringAlpha = remember { Animatable(0.7f) }
    val iconRotation = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleTranslationY = remember { Animatable(slideOffsetPx) }

    LaunchedEffect(Unit) {
        launch {
            ringScale.animateTo(
                targetValue = 1.35f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            ringAlpha.animateTo(
                targetValue = 0.15f,
                animationSpec = tween(durationMillis = 500)
            )
        }
        launch {
            iconRotation.animateTo(
                targetValue = -12f,
                animationSpec = tween(durationMillis = 150)
            )
            iconRotation.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            titleAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320)
            )
        }
        launch {
            titleTranslationY.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 320)
            )
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(headerColor)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .graphicsLayer {
                            scaleX = ringScale.value
                            scaleY = ringScale.value
                            alpha = ringAlpha.value
                        }
                        .border(
                            width = 2.dp,
                            color = headerContentColor,
                            shape = CircleShape
                        )
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(84.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.RestaurantMenu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    rotationZ = iconRotation.value
                                }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "MealPlanner",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = headerContentColor,
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleTranslationY.value
                }
            )
        }
    }
}
