package com.mealplanner.app.ui.profile

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mealplanner.app.domain.model.ChefStage
import com.mealplanner.app.ui.common.CelebrationConfettiOverlay
import kotlinx.coroutines.delay

@Composable
fun ChefCelebrationOverlay(
    event: ChefRewardEvent.LevelUp,
    displayName: String?,
    email: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val isStageEvolution = event.newStage.stageNumber > event.oldStage.stageNumber

    var displayedStage by remember(event) {
        mutableStateOf(if (isStageEvolution) event.oldStage else event.newStage)
    }
    var confettiTrigger by remember(event) { mutableIntStateOf(1) }
    var shineTrigger by remember(event) { mutableIntStateOf(1) }
    val glowAlpha = remember(event) { Animatable(0f) }
    val entryScale = remember(event) { Animatable(if (animatorsEnabled) 0.85f else 1f) }
    val rankBadgeScale = remember(event) { Animatable(if (animatorsEnabled) 0.72f else 1f) }

    LaunchedEffect(event) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        if (animatorsEnabled) {
            entryScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            rankBadgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.55f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        if (isStageEvolution) {
            delay(650L)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (animatorsEnabled) {
                glowAlpha.animateTo(1f, animationSpec = tween(260, easing = FastOutSlowInEasing))
            }
            displayedStage = event.newStage
            confettiTrigger += 1
            shineTrigger += 1
            if (animatorsEnabled) {
                rankBadgeScale.snapTo(0.75f)
                rankBadgeScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.50f,
                        stiffness = Spring.StiffnessMedium
                    )
                )
                glowAlpha.animateTo(0f, animationSpec = tween(650, easing = FastOutSlowInEasing))
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(24.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = entryScale.value
                    scaleY = entryScale.value
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Text(
                    text = if (isStageEvolution) "Neue Stufe erreicht!" else "Level Up!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (glowAlpha.value > 0.01f) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                        ) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFFD166).copy(alpha = 0.55f * glowAlpha.value),
                                        Color(0xFFFFA726).copy(alpha = 0.25f * glowAlpha.value),
                                        Color.Transparent
                                    )
                                ),
                                radius = size.minDimension * 0.55f
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = displayedStage,
                        transitionSpec = {
                            (scaleIn(
                                initialScale = 0.78f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) + fadeIn(tween(260))) togetherWith fadeOut(tween(180))
                        },
                        label = "ChefStageEvolutionCrest"
                    ) { stageToShow ->
                        ChefCrestHero(
                            displayName = displayName,
                            email = email,
                            stage = stageToShow,
                            celebrationTrigger = shineTrigger
                        )
                    }
                }

                val activeAccent = chefStageAccentColor(displayedStage)
                Surface(
                    shape = CircleShape,
                    color = activeAccent
                ) {
                    Text(
                        text = "Lvl ${event.oldLevel} → Lvl ${event.newLevel}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                // Clear highlighted unlock banner for newly reached stage / rank title
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = activeAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = rankBadgeScale.value
                            scaleY = rankBadgeScale.value
                        }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = activeAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isStageEvolution) {
                                    "Stufe ${displayedStage.stageNumber} freigeschaltet"
                                } else {
                                    "Aktueller Rang"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = activeAccent
                            )
                        }
                        Text(
                            text = if (displayedStage == event.newStage) event.rankTitle else displayedStage.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Weiter",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        CelebrationConfettiOverlay(triggerCount = confettiTrigger)
    }
}
