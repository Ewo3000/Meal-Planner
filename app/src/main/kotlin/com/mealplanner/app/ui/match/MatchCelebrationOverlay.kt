package com.mealplanner.app.ui.match

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mealplanner.app.domain.model.ChefProfile
import com.mealplanner.app.domain.model.ChefStage
import com.mealplanner.app.ui.common.CelebrationConfettiOverlay
import com.mealplanner.app.ui.common.DishHeroBanner
import com.mealplanner.app.ui.common.rememberDishAccentColor
import com.mealplanner.app.ui.profile.chefStageAccentColor
import com.mealplanner.app.ui.profile.resolveChefAvatarRes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MatchCelebrationFullscreenOverlay(
    event: MatchCelebrationEvent,
    confettiTrigger: Int,
    myProfile: ChefProfile,
    myStage: ChefStage,
    partnerProfile: ChefProfile?,
    partnerStage: ChefStage,
    onScheduleForThisWeek: () -> Unit,
    onContinueSwiping: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onContinueSwiping)

    val haptic = LocalHapticFeedback.current
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }

    val dishAccent = rememberDishAccentColor(
        dishId = event.dish.id,
        imageBase64 = event.dish.imageBase64,
        fallbackColor = Color(0xFFD67A68)
    )
    val animatedGlow by animateColorAsState(
        targetValue = dishAccent,
        animationSpec = tween(420),
        label = "MatchOverlayGlow"
    )

    // Spring convergence of both partner avatars toward each other + dish card + heart badge
    val avatarApproach = remember(event.dish.id, confettiTrigger) {
        Animatable(if (animatorsEnabled) 1f else 0f)
    }
    val cardScale = remember(event.dish.id, confettiTrigger) {
        Animatable(if (animatorsEnabled) 0.80f else 1f)
    }
    val heartScale = remember(event.dish.id, confettiTrigger) {
        Animatable(if (animatorsEnabled) 0f else 1f)
    }
    val contentAlpha = remember(event.dish.id, confettiTrigger) {
        Animatable(if (animatorsEnabled) 0f else 1f)
    }

    LaunchedEffect(event.dish.id, confettiTrigger) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        if (!animatorsEnabled) {
            avatarApproach.snapTo(0f)
            cardScale.snapTo(1f)
            heartScale.snapTo(1f)
            contentAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        launch {
            contentAlpha.animateTo(1f, animationSpec = tween(260))
        }
        launch {
            cardScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            delay(70)
            avatarApproach.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            delay(200)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            heartScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.48f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    // Fallback partner identity so both partner avatars always appear cleanly
    val myIsJulia = (myProfile.displayName.contains("julia", ignoreCase = true)) ||
        (myProfile.email.contains("julia", ignoreCase = true))
    val resolvedPartnerName = partnerProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: if (myIsJulia) "Ewald" else "Julia"
    val resolvedPartnerEmail = partnerProfile?.email?.takeIf { it.isNotBlank() }

    val myAvatarRes = remember(myProfile.displayName, myProfile.email, myStage) {
        resolveChefAvatarRes(myProfile.displayName, myProfile.email, myStage.stageNumber)
    }
    val partnerAvatarRes = remember(resolvedPartnerName, resolvedPartnerEmail, partnerStage) {
        resolveChefAvatarRes(resolvedPartnerName, resolvedPartnerEmail, partnerStage.stageNumber)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xE6101214))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animatedGlow.copy(alpha = 0.42f),
                            animatedGlow.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                        radius = size.maxDimension * 0.62f
                    )
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 420.dp)
                .graphicsLayer { alpha = contentAlpha.value }
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFD67A68).copy(alpha = 0.24f),
                border = BorderStroke(1.dp, Color(0xFFFFCFC6).copy(alpha = 0.45f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color(0xFFFFB4A8),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (event.participantInitials.isNotEmpty()) {
                            event.participantInitials.joinToString(" & ")
                        } else {
                            "Gemeinsamer Favorit"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFFE5E0)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "It’s a Match!",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Ihr habt beide Lust auf dieses Gericht",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Both partner avatars springing toward each other with heart badge in center
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
            ) {
                val spreadPx = 76.dp
                MatchPartnerAvatarCircle(
                    avatarRes = myAvatarRes,
                    ringColor = chefStageAccentColor(myStage),
                    contentDescription = myProfile.displayName.ifBlank { "Du" },
                    modifier = Modifier
                        .offset(x = -34.dp - (spreadPx * avatarApproach.value))
                        .graphicsLayer {
                            rotationZ = -14f * avatarApproach.value
                            alpha = (1f - avatarApproach.value * 0.75f).coerceIn(0f, 1f)
                        }
                )

                MatchPartnerAvatarCircle(
                    avatarRes = partnerAvatarRes,
                    ringColor = chefStageAccentColor(partnerStage),
                    contentDescription = resolvedPartnerName,
                    modifier = Modifier
                        .offset(x = 34.dp + (spreadPx * avatarApproach.value))
                        .graphicsLayer {
                            rotationZ = 14f * avatarApproach.value
                            alpha = (1f - avatarApproach.value * 0.75f).coerceIn(0f, 1f)
                        }
                )

                Surface(
                    shape = CircleShape,
                    color = Color(0xFFD67A68),
                    border = BorderStroke(2.5.dp, Color.White),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer {
                            scaleX = heartScale.value
                            scaleY = heartScale.value
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Centerpiece Dish Hero Photo Card
            Surface(
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 16.dp,
                border = BorderStroke(
                    width = 1.5.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.42f),
                            animatedGlow.copy(alpha = 0.55f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(226.dp)
                    .graphicsLayer {
                        scaleX = cardScale.value
                        scaleY = cardScale.value
                    }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    DishHeroBanner(
                        imageBase64 = event.dish.imageBase64,
                        fallbackCategory = event.dish.fallbackCategory,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.55f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.78f)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = event.dish.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val quickInfo = buildList {
                            event.dish.prepTimeMinutes?.takeIf { it > 0 }?.let { add("⏱ $it Min.") }
                            event.dish.proteinGrams?.takeIf { it > 0 }?.let { add("${it}g Protein") }
                        }.joinToString(" · ")
                        if (quickInfo.isNotEmpty()) {
                            Text(
                                text = quickInfo,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onScheduleForThisWeek()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Für diese Woche einplanen",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onContinueSwiping()
                },
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "Weiter swipen",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        CelebrationConfettiOverlay(
            triggerCount = confettiTrigger,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun MatchPartnerAvatarCircle(
    avatarRes: Int,
    ringColor: Color,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(3.dp, ringColor),
        shadowElevation = 10.dp,
        modifier = modifier.size(82.dp)
    ) {
        Image(
            painter = painterResource(id = avatarRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .clip(CircleShape)
                .graphicsLayer {
                    scaleX = 1.24f
                    scaleY = 1.24f
                    transformOrigin = TransformOrigin(0.5f, 0.24f)
                }
        )
    }
}
