package com.mealplanner.app.ui.theme

import android.animation.ValueAnimator
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

data class AmbientGlowPalette(
    val baseColor: Color,
    val primaryGlow: Color,
    val tertiaryGlow: Color,
    val secondaryGlow: Color,
    val primaryAlpha: Float,
    val tertiaryAlpha: Float,
    val secondaryAlpha: Float
)

fun resolveAmbientGlowPalette(
    colorScheme: ColorScheme,
    isDark: Boolean
): AmbientGlowPalette = if (isDark) {
    AmbientGlowPalette(
        baseColor = colorScheme.background,
        primaryGlow = colorScheme.primary,
        tertiaryGlow = colorScheme.tertiary,
        secondaryGlow = colorScheme.secondary,
        primaryAlpha = 0.25f,
        tertiaryAlpha = 0.17f,
        secondaryAlpha = 0.12f
    )
} else {
    AmbientGlowPalette(
        baseColor = colorScheme.background,
        primaryGlow = colorScheme.primaryContainer,
        tertiaryGlow = colorScheme.tertiaryContainer,
        secondaryGlow = colorScheme.secondaryContainer,
        primaryAlpha = 0.56f,
        tertiaryAlpha = 0.44f,
        secondaryAlpha = 0.34f
    )
}

fun ambientDarkCardTopHighlightBorder(isDark: Boolean): BorderStroke? = if (isDark) {
    BorderStroke(
        width = 1.dp,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
        )
    )
} else {
    null
}

@Composable
fun AmbientThemeGlowBackground(
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val palette = resolveAmbientGlowPalette(
        colorScheme = MaterialTheme.colorScheme,
        isDark = isDark
    )

    val colorAnimSpec = remember { tween<Color>(durationMillis = 450) }
    val baseColor by animateColorAsState(palette.baseColor, colorAnimSpec, label = "AmbientBaseColor")
    val primaryGlow by animateColorAsState(palette.primaryGlow, colorAnimSpec, label = "AmbientPrimaryGlow")
    val tertiaryGlow by animateColorAsState(palette.tertiaryGlow, colorAnimSpec, label = "AmbientTertiaryGlow")
    val secondaryGlow by animateColorAsState(palette.secondaryGlow, colorAnimSpec, label = "AmbientSecondaryGlow")

    if (!enabled) {
        Box(modifier = modifier.background(baseColor))
        return
    }

    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val timeState: State<Float> = if (animatorsEnabled) {
        val infiniteTransition = rememberInfiniteTransition(label = "AmbientGlowTransition")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 20_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "AmbientGlowPhase"
        )
    } else {
        remember { mutableFloatStateOf(0.65f) }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslAmbientGlowCanvas(
            timeState = timeState,
            baseColor = baseColor,
            primaryGlow = primaryGlow,
            tertiaryGlow = tertiaryGlow,
            secondaryGlow = secondaryGlow,
            primaryAlpha = palette.primaryAlpha,
            tertiaryAlpha = palette.tertiaryAlpha,
            secondaryAlpha = palette.secondaryAlpha,
            modifier = modifier
        )
    } else {
        RadialFallbackAmbientGlowCanvas(
            timeState = timeState,
            baseColor = baseColor,
            primaryGlow = primaryGlow,
            tertiaryGlow = tertiaryGlow,
            secondaryGlow = secondaryGlow,
            primaryAlpha = palette.primaryAlpha,
            tertiaryAlpha = palette.tertiaryAlpha,
            secondaryAlpha = palette.secondaryAlpha,
            modifier = modifier
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslAmbientGlowCanvas(
    timeState: State<Float>,
    baseColor: Color,
    primaryGlow: Color,
    tertiaryGlow: Color,
    secondaryGlow: Color,
    primaryAlpha: Float,
    tertiaryAlpha: Float,
    secondaryAlpha: Float,
    modifier: Modifier = Modifier
) {
    val shader = remember { runCatching { RuntimeShader(AMBIENT_GLOW_AGSL) }.getOrNull() }
    if (shader == null) {
        RadialFallbackAmbientGlowCanvas(
            timeState = timeState,
            baseColor = baseColor,
            primaryGlow = primaryGlow,
            tertiaryGlow = tertiaryGlow,
            secondaryGlow = secondaryGlow,
            primaryAlpha = primaryAlpha,
            tertiaryAlpha = tertiaryAlpha,
            secondaryAlpha = secondaryAlpha,
            modifier = modifier
        )
        return
    }
    val brush = remember(shader) { ShaderBrush(shader) }

    Canvas(modifier = modifier) {
        val t = timeState.value
        shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
        shader.setFloatUniform("uTime", t)
        shader.setFloatUniform("uBaseColor", baseColor.red, baseColor.green, baseColor.blue, 1f)
        shader.setFloatUniform("uGlowPrimary", primaryGlow.red, primaryGlow.green, primaryGlow.blue, 1f)
        shader.setFloatUniform("uGlowTertiary", tertiaryGlow.red, tertiaryGlow.green, tertiaryGlow.blue, 1f)
        shader.setFloatUniform("uGlowSecondary", secondaryGlow.red, secondaryGlow.green, secondaryGlow.blue, 1f)
        shader.setFloatUniform("uPrimaryAlpha", primaryAlpha)
        shader.setFloatUniform("uTertiaryAlpha", tertiaryAlpha)
        shader.setFloatUniform("uSecondaryAlpha", secondaryAlpha)
        drawRect(brush = brush)
    }
}

@Composable
private fun RadialFallbackAmbientGlowCanvas(
    timeState: State<Float>,
    baseColor: Color,
    primaryGlow: Color,
    tertiaryGlow: Color,
    secondaryGlow: Color,
    primaryAlpha: Float,
    tertiaryAlpha: Float,
    secondaryAlpha: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawRect(color = baseColor)

        val t = timeState.value.toDouble()
        val w = size.width
        val h = size.height

        val p1Center = Offset(
            x = w * (0.28f + 0.14f * sin(t).toFloat()),
            y = h * (0.10f + 0.05f * cos(t).toFloat())
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = primaryAlpha), Color.Transparent),
                center = p1Center,
                radius = w * 0.84f
            ),
            radius = w * 0.84f,
            center = p1Center
        )

        val p2Center = Offset(
            x = w * (0.76f + 0.12f * cos(t + 1.1).toFloat()),
            y = h * (0.15f + 0.06f * sin(t * 2.0 + 0.5).toFloat())
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tertiaryGlow.copy(alpha = tertiaryAlpha), Color.Transparent),
                center = p2Center,
                radius = w * 0.74f
            ),
            radius = w * 0.74f,
            center = p2Center
        )

        val p3Center = Offset(
            x = w * (0.50f + 0.16f * sin(t + 2.4).toFloat()),
            y = h * (0.04f + 0.04f * cos(t * 2.0).toFloat())
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryGlow.copy(alpha = secondaryAlpha), Color.Transparent),
                center = p3Center,
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = p3Center
        )
    }
}

internal const val AMBIENT_GLOW_AGSL = """
    uniform float2 uResolution;
    uniform float uTime;
    uniform float4 uBaseColor;
    uniform float4 uGlowPrimary;
    uniform float4 uGlowTertiary;
    uniform float4 uGlowSecondary;
    uniform float uPrimaryAlpha;
    uniform float uTertiaryAlpha;
    uniform float uSecondaryAlpha;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / uResolution;
        float aspect = uResolution.x / max(uResolution.y, 1.0);

        float2 p1 = float2(0.28 + 0.14 * sin(uTime), 0.10 + 0.05 * cos(uTime));
        float2 p2 = float2(0.76 + 0.12 * cos(uTime + 1.1), 0.15 + 0.06 * sin(uTime * 2.0 + 0.5));
        float2 p3 = float2(0.50 + 0.16 * sin(uTime + 2.4), 0.04 + 0.04 * cos(uTime * 2.0));

        float2 d1 = (uv - p1) * float2(aspect, 1.0);
        float2 d2 = (uv - p2) * float2(aspect, 1.0);
        float2 d3 = (uv - p3) * float2(aspect, 1.0);

        float breath = 0.92 + 0.08 * sin(uTime);
        float g1 = exp(-dot(d1, d1) * 4.2) * uPrimaryAlpha * breath;
        float g2 = exp(-dot(d2, d2) * 5.0) * uTertiaryAlpha * (1.0 - 0.08 * cos(uTime));
        float g3 = exp(-dot(d3, d3) * 5.6) * uSecondaryAlpha;

        float verticalMask = 1.0 - smoothstep(0.0, 0.47, uv.y);
        verticalMask = verticalMask * verticalMask;

        float3 color = uBaseColor.rgb;
        color = mix(color, uGlowPrimary.rgb, clamp(g1 * verticalMask, 0.0, 1.0));
        color = mix(color, uGlowTertiary.rgb, clamp(g2 * verticalMask, 0.0, 1.0));
        color = mix(color, uGlowSecondary.rgb, clamp(g3 * verticalMask, 0.0, 1.0));

        return half4(half3(color), 1.0);
    }
"""
