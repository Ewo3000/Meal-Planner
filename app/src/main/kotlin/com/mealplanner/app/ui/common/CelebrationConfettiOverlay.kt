package com.mealplanner.app.ui.common

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val startXFraction: Float,
    val startYFraction: Float,
    val velocityX: Float,
    val velocityY: Float,
    val gravity: Float,
    val sizeDp: Float,
    val isCircle: Boolean,
    val rotationStart: Float,
    val rotationSpeed: Float,
    val colorIndex: Int
)

@Composable
fun CelebrationConfettiOverlay(
    triggerCount: Int,
    modifier: Modifier = Modifier
) {
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    if (!animatorsEnabled || triggerCount <= 0) return

    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primaryContainer
    )

    val progress = remember { Animatable(0f) }
    var particles by remember { mutableStateOf<List<ConfettiParticle>>(emptyList()) }

    LaunchedEffect(triggerCount) {
        val rng = Random(triggerCount * 997 + System.currentTimeMillis().toInt())
        particles = List(28) {
            val angle = rng.nextDouble(-PI * 0.88, -PI * 0.12)
            val speed = rng.nextFloat() * 0.42f + 0.24f
            ConfettiParticle(
                startXFraction = 0.5f + (rng.nextFloat() - 0.5f) * 0.24f,
                startYFraction = 0.24f + (rng.nextFloat() - 0.5f) * 0.06f,
                velocityX = (cos(angle) * speed).toFloat(),
                velocityY = (sin(angle) * speed).toFloat(),
                gravity = 0.72f + rng.nextFloat() * 0.35f,
                sizeDp = 5f + rng.nextFloat() * 5f,
                isCircle = rng.nextBoolean(),
                rotationStart = rng.nextFloat() * 360f,
                rotationSpeed = (rng.nextFloat() - 0.5f) * 540f,
                colorIndex = it % colors.size
            )
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1100, easing = LinearEasing)
        )
        particles = emptyList()
    }

    if (particles.isEmpty()) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = progress.value
        val alpha = if (t < 0.7f) 1f else ((1f - t) / 0.3f).coerceIn(0f, 1f)
        val w = size.width
        val h = size.height

        particles.forEach { p ->
            val px = (p.startXFraction + p.velocityX * t) * w
            val py = (p.startYFraction + p.velocityY * t + 0.5f * p.gravity * t * t) * h
            val particleSize = p.sizeDp.dp.toPx()
            val color: Color = colors[p.colorIndex].copy(alpha = alpha)

            if (p.isCircle) {
                drawCircle(
                    color = color,
                    radius = particleSize * 0.5f,
                    center = Offset(px, py)
                )
            } else {
                val angle = p.rotationStart + p.rotationSpeed * t
                rotate(degrees = angle, pivot = Offset(px, py)) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(px - particleSize * 0.5f, py - particleSize * 0.3f),
                        size = Size(particleSize, particleSize * 0.6f),
                        cornerRadius = CornerRadius(particleSize * 0.2f, particleSize * 0.2f)
                    )
                }
            }
        }
    }
}
