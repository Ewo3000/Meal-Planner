package com.mealplanner.app.ui.profile

import android.animation.ValueAnimator
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mealplanner.app.R
import com.mealplanner.app.domain.model.ChefStage
import com.mealplanner.app.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.launch

@DrawableRes
fun resolveChefAvatarRes(
    displayName: String?,
    email: String?,
    stage: Int
): Int {
    val clampedStage = stage.coerceIn(1, 6)
    val isJulia = (displayName?.contains("julia", ignoreCase = true) == true) ||
        (email?.contains("julia", ignoreCase = true) == true)

    return if (isJulia) {
        when (clampedStage) {
            1 -> R.drawable.avatar_julia_stage_1
            2 -> R.drawable.avatar_julia_stage_2
            3 -> R.drawable.avatar_julia_stage_3
            4 -> R.drawable.avatar_julia_stage_4
            5 -> R.drawable.avatar_julia_stage_5
            else -> R.drawable.avatar_julia_stage_6
        }
    } else {
        when (clampedStage) {
            1 -> R.drawable.avatar_ewald_stage_1
            2 -> R.drawable.avatar_ewald_stage_2
            3 -> R.drawable.avatar_ewald_stage_3
            4 -> R.drawable.avatar_ewald_stage_4
            5 -> R.drawable.avatar_ewald_stage_5
            else -> R.drawable.avatar_ewald_stage_6
        }
    }
}

fun chefStageAccentColor(stage: ChefStage): Color = when (stage) {
    ChefStage.STAGE_1 -> Color(0xFFCD7F32) // Bronze
    ChefStage.STAGE_2 -> Color(0xFF9AA7B5) // Silber
    ChefStage.STAGE_3 -> Color(0xFF6B8E6E) // Salbei-Grün
    ChefStage.STAGE_4 -> Color(0xFFD4AF37) // Gold
    ChefStage.STAGE_5 -> Color(0xFFE5C158) // Platin-Gold
    ChefStage.STAGE_6 -> Color(0xFFFFA726) // Sternekoch Fallback
}

private val RainbowRingColors = listOf(
    Color(0xFFFF6B6B),
    Color(0xFFFFD166),
    Color(0xFF06D6A0),
    Color(0xFF4EA8DE),
    Color(0xFF9B5DE5),
    Color(0xFFFF6B6B)
)

@Composable
fun ChefMiniAvatar(
    displayName: String?,
    email: String?,
    stage: ChefStage,
    level: Int,
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    pulseTrigger: Int = 0,
    onClick: (() -> Unit)? = null
) {
    val avatarRes = remember(displayName, email, stage) {
        resolveChefAvatarRes(displayName = displayName, email = email, stage = stage.stageNumber)
    }
    val clampedProgress = progress.coerceIn(0f, 1f)
    val accentColor = chefStageAccentColor(stage)
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)

    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = tween(
            durationMillis = if (animatorsEnabled) 650 else 0,
            easing = FastOutSlowInEasing
        ),
        label = "ChefMiniAvatarProgress"
    )
    val pulseScale = remember { Animatable(1f) }
    LaunchedEffect(pulseTrigger) {
        if (pulseTrigger > 0 && animatorsEnabled) {
            pulseScale.snapTo(1f)
            pulseScale.animateTo(
                targetValue = 1.15f,
                animationSpec = spring(dampingRatio = 0.5f)
            )
            pulseScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.5f)
            )
        }
    }
    val rainbowRotation = if (stage == ChefStage.STAGE_6 && animatorsEnabled) {
        val transition = rememberInfiniteTransition(label = "ChefStage6Rainbow")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ChefStage6RainbowAngle"
        )
        angle
    } else {
        0f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pulseScale.value
                scaleY = pulseScale.value
            }
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Image(
                painter = painterResource(id = avatarRes),
                contentDescription = displayName ?: "Koch-Avatar",
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.28f
                        scaleY = 1.28f
                        transformOrigin = TransformOrigin(0.5f, 0.22f)
                    }
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 2.6.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = androidx.compose.ui.geometry.Size(
                width = this.size.width - strokeWidth,
                height = this.size.height - strokeWidth
            )
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            val sweep = animatedProgress * 360f
            if (sweep > 0f) {
                if (stage == ChefStage.STAGE_6) {
                    rotate(degrees = rainbowRotation) {
                        drawArc(
                            brush = Brush.sweepGradient(RainbowRingColors),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                } else {
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = accentColor,
            shadowElevation = 1.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 3.dp)
        ) {
            Text(
                text = "Lvl $level",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 10.sp
                ),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
fun ChefCrestHero(
    displayName: String?,
    email: String?,
    stage: ChefStage,
    celebrationTrigger: Int = 0,
    interactive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val avatarRes = remember(displayName, email, stage) {
        resolveChefAvatarRes(displayName = displayName, email = email, stage = stage.stageNumber)
    }
    val isDark = LocalIsDarkTheme.current
    val accentColor = chefStageAccentColor(stage)
    val haptic = LocalHapticFeedback.current
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }

    var tapTrigger by remember { mutableIntStateOf(0) }
    val combinedTrigger = tapTrigger + celebrationTrigger

    val bounceScale = remember { Animatable(1f) }
    val shineProgress = remember { Animatable(-1f) }

    LaunchedEffect(combinedTrigger) {
        if (combinedTrigger <= 0 || !animatorsEnabled) {
            bounceScale.snapTo(1f)
            shineProgress.snapTo(-1f)
            return@LaunchedEffect
        }
        launch {
            bounceScale.snapTo(1f)
            bounceScale.animateTo(
                targetValue = 0.93f,
                animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing)
            )
            bounceScale.animateTo(
                targetValue = 1.06f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            bounceScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            shineProgress.snapTo(-0.45f)
            shineProgress.animateTo(
                targetValue = 1.45f,
                animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing)
            )
            shineProgress.snapTo(-1f)
        }
    }

    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow
    val ringBorder = remember(stage, accentColor) {
        if (stage == ChefStage.STAGE_6) {
            BorderStroke(
                width = 3.dp,
                brush = Brush.sweepGradient(RainbowRingColors)
            )
        } else {
            BorderStroke(
                width = 3.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentColor,
                        accentColor.copy(alpha = 0.65f),
                        accentColor
                    )
                )
            )
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(surfaceBg)
            .drawBehind {
                // Soft radial accent glow matching the active theme surface (no harsh white box)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isDark) 0.30f else 0.22f),
                            accentColor.copy(alpha = if (isDark) 0.10f else 0.07f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.46f),
                        radius = size.minDimension * 0.68f
                    ),
                    radius = size.minDimension * 0.68f,
                    center = Offset(size.width * 0.5f, size.height * 0.46f)
                )
            }
            .then(
                if (interactive) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        tapTrigger += 1
                    }
                } else {
                    Modifier
                }
            )
            .padding(top = 18.dp, bottom = 22.dp, start = 16.dp, end = 16.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = bounceScale.value
                scaleY = bounceScale.value
            }
        ) {
            // Circular medallion embedding the crest seamlessly without white corners
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = ringBorder,
                shadowElevation = if (isDark) 8.dp else 4.dp,
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .size(192.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .clip(CircleShape)
                        .drawWithContent {
                            drawContent()
                            val sweep = shineProgress.value
                            if (sweep > -0.5f && sweep < 1.5f) {
                                val startX = size.width * (sweep - 0.35f)
                                val endX = size.width * (sweep + 0.35f)
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.52f),
                                            Color.Transparent
                                        ),
                                        start = Offset(startX, 0f),
                                        end = Offset(endX, size.height)
                                    )
                                )
                            }
                        }
                ) {
                    Image(
                        painter = painterResource(id = avatarRes),
                        contentDescription = stage.title,
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(horizontalBias = 0f, verticalBias = -0.48f),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.06f
                                scaleY = 1.06f
                                transformOrigin = TransformOrigin(0.5f, 0.44f)
                            }
                    )
                }
            }

            // Crisp themed Stage Title pill overlapping the bottom of the circular crest
            Surface(
                shape = CircleShape,
                color = accentColor,
                shadowElevation = 4.dp,
                border = BorderStroke(
                    width = 1.5.dp,
                    color = surfaceBg
                ),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    if (stage.stageNumber >= 4) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = stage.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun XpGainFloatingPill(
    delta: Int,
    triggerId: Int,
    modifier: Modifier = Modifier
) {
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val alphaAnim = remember { Animatable(0f) }
    val offsetYAnim = remember { Animatable(0f) }

    LaunchedEffect(triggerId) {
        if (triggerId <= 0 || delta <= 0) return@LaunchedEffect
        if (!animatorsEnabled) {
            alphaAnim.snapTo(0f)
            return@LaunchedEffect
        }
        alphaAnim.snapTo(1f)
        offsetYAnim.snapTo(0f)
        launch {
            offsetYAnim.animateTo(
                targetValue = -42f,
                animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing)
            )
        }
        alphaAnim.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing)
        )
    }

    if (alphaAnim.value <= 0.01f || delta <= 0) return

    Surface(
        shape = CircleShape,
        color = Color(0xFF5D7A4C),
        shadowElevation = 3.dp,
        modifier = modifier.graphicsLayer {
            alpha = alphaAnim.value
            translationY = offsetYAnim.value
        }
    ) {
        Text(
            text = "+$delta EP",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFFF3C4),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
