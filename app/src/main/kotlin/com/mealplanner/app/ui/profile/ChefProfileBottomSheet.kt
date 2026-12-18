package com.mealplanner.app.ui.profile

import android.animation.ValueAnimator
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mealplanner.app.domain.model.ChefBadge
import com.mealplanner.app.domain.model.ChefProfile
import com.mealplanner.app.domain.model.ChefProgressionSnapshot
import com.mealplanner.app.domain.usecase.ChefProgressionUseCase
import com.mealplanner.app.ui.theme.LocalIsDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChefProfileBottomSheet(
    myProfile: ChefProfile,
    partnerProfile: ChefProfile?,
    progression: ChefProgressionSnapshot,
    progressionUseCase: ChefProgressionUseCase,
    duoWeekStreak: Int = 0,
    sharedMatchesCount: Int = myProfile.matchesCount + (partnerProfile?.matchesCount ?: 0),
    sharedCookedCount: Int = myProfile.cookingSessionsCompletedCount +
        (partnerProfile?.cookingSessionsCompletedCount ?: 0),
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedBadge by remember { mutableStateOf<ChefBadge?>(null) }
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    var progressVisible by remember { mutableStateOf(!animatorsEnabled) }
    LaunchedEffect(Unit) {
        progressVisible = true
    }
    val animatedLevelProgress by animateFloatAsState(
        targetValue = if (progressVisible) progression.levelProgress.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(
            durationMillis = if (animatorsEnabled) 720 else 0,
            easing = FastOutSlowInEasing
        ),
        label = "ChefProfileXpProgress"
    )
    val partnerSnapshot = remember(partnerProfile, myProfile) {
        partnerProfile?.let { progressionUseCase.evaluate(it, myProfile) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            // 1. Hauptbühne: Euer gemeinsames Duo-Team & 3 Kern-Kennzahlen
            DuoTeamHeroStage(
                myProfile = myProfile,
                myProgression = progression,
                partnerProfile = partnerProfile,
                partnerProgression = partnerSnapshot,
                duoWeekStreak = duoWeekStreak,
                sharedMatchesCount = sharedMatchesCount,
                sharedCookedCount = sharedCookedCount
            )

            // 2. Sekundärer Bereich: Dein Solo-Fortschritt & Einzel-Avatare
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Dein Fortschritt",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ChefMiniAvatar(
                                displayName = myProfile.displayName,
                                email = myProfile.email,
                                stage = progression.stage,
                                level = progression.level,
                                progress = progression.levelProgress,
                                size = 54.dp
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = resolveChefDisplayName(myProfile),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = progression.stage.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = chefStageAccentColor(progression.stage)
                            ) {
                                Text(
                                    text = "Lvl ${progression.level}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { animatedLevelProgress },
                            color = chefStageAccentColor(progression.stage),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )

                        Text(
                            text = "${progression.xpIntoCurrentLevel} / ${progression.xpPerLevel} EP · Noch ${progression.xpToNextLevel} EP bis Lvl ${progression.level + 1}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val previewText = progression.nextStage?.let { next ->
                            val delta = progression.levelsUntilNextStage ?: 0
                            if (delta <= 1) {
                                "Nächste Stufe: ${next.title} (ab Lvl ${next.minLevel})"
                            } else {
                                "Nächste Stufe: ${next.title} (in $delta Leveln)"
                            }
                        } ?: "Höchste Stufe erreicht · ${progression.stage.title}"

                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Einzel-Avatare im Duo-Überblick
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        DuoMemberColumn(
                            profile = myProfile,
                            progression = progression,
                            isCurrentUser = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (partnerProfile != null && partnerSnapshot != null) {
                            DuoMemberColumn(
                                profile = partnerProfile,
                                progression = partnerSnapshot,
                                isCurrentUser = false,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "Partner noch nicht aktiv",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Deine Abzeichen (4-spaltiges Grid)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Deine Abzeichen",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    progression.badges.chunked(4).forEach { rowBadges ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowBadges.forEach { badge ->
                                ChefBadgeTile(
                                    badge = badge,
                                    onClick = {
                                        selectedBadge = if (selectedBadge?.id == badge.id) null else badge
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                selectedBadge?.let { badge ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${badge.title}: ${badge.description} (${badge.progressCurrent}/${badge.progressTarget})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // 4. Persönliche Statistik (kompakt)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Deine Statistik",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ChefStatCard(
                        label = "Gerettete Reste",
                        value = myProfile.leftoversSavedCount,
                        modifier = Modifier.weight(1f)
                    )
                    ChefStatCard(
                        label = "Geplante Mahlzeiten",
                        value = myProfile.mealsPlannedCount,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DuoTeamHeroStage(
    myProfile: ChefProfile,
    myProgression: ChefProgressionSnapshot,
    partnerProfile: ChefProfile?,
    partnerProgression: ChefProgressionSnapshot?,
    duoWeekStreak: Int,
    sharedMatchesCount: Int,
    sharedCookedCount: Int,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val myName = resolveChefDisplayName(myProfile)
    val partnerName = partnerProfile?.let { resolveChefDisplayName(it) }
    val duoNamesLabel = if (partnerName != null) {
        "$myName & $partnerName"
    } else {
        "$myName · Duo bereit"
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = if (isDark) 0.24f else 0.16f),
                                primaryColor.copy(alpha = if (isDark) 0.08f else 0.05f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.28f),
                            radius = size.width * 0.72f
                        ),
                        radius = size.width * 0.72f,
                        center = Offset(size.width * 0.5f, size.height * 0.28f)
                    )
                }
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Euer Duo-Team",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = duoNamesLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ChefMiniAvatar(
                    displayName = myProfile.displayName,
                    email = myProfile.email,
                    stage = myProgression.stage,
                    level = myProgression.level,
                    progress = myProgression.levelProgress,
                    size = 68.dp
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (partnerProfile != null && partnerProgression != null) {
                    ChefMiniAvatar(
                        displayName = partnerProfile.displayName,
                        email = partnerProfile.email,
                        stage = partnerProgression.stage,
                        level = partnerProgression.level,
                        progress = partnerProgression.levelProgress,
                        size = 68.dp
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(68.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = "Partner",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            // 3 prominente gemeinsame Kennzahlen
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DuoKpiTile(
                    icon = Icons.Rounded.LocalFireDepartment,
                    value = duoWeekStreak.toString(),
                    unitLabel = if (duoWeekStreak == 1) "Woche" else "Wochen",
                    caption = "Duo-Streak",
                    highlighted = duoWeekStreak > 0,
                    modifier = Modifier.weight(1f)
                )
                DuoKpiTile(
                    icon = Icons.Rounded.Favorite,
                    value = sharedMatchesCount.toString(),
                    unitLabel = null,
                    caption = "Gemeinsame Matches",
                    highlighted = false,
                    modifier = Modifier.weight(1f)
                )
                DuoKpiTile(
                    icon = Icons.Rounded.Restaurant,
                    value = sharedCookedCount.toString(),
                    unitLabel = null,
                    caption = "Zusammen gekocht",
                    highlighted = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DuoKpiTile(
    icon: ImageVector,
    value: String,
    unitLabel: String?,
    caption: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    val containerColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val iconTint = if (highlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val valueColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val captionColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = if (unitLabel != null) "$value $unitLabel" else value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = captionColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DuoMemberColumn(
    profile: ChefProfile,
    progression: ChefProgressionSnapshot,
    isCurrentUser: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        ChefMiniAvatar(
            displayName = profile.displayName,
            email = profile.email,
            stage = progression.stage,
            level = progression.level,
            progress = progression.levelProgress,
            size = 54.dp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (isCurrentUser) "${resolveChefDisplayName(profile)} (Du)" else resolveChefDisplayName(profile),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Lvl ${progression.level} · ${progression.stage.title}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChefBadgeTile(
    badge: ChefBadge,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (badge.isUnlocked) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = if (badge.isUnlocked) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = if (badge.isUnlocked) badgeIconFor(badge.id) else Icons.Rounded.Lock,
                contentDescription = badge.title,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = badge.title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!badge.isUnlocked) {
                Text(
                    text = "${badge.progressCurrent}/${badge.progressTarget}",
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun ChefStatCard(
    label: String,
    value: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun resolveChefDisplayName(profile: ChefProfile): String {
    val cleanName = profile.displayName.trim()
    if (cleanName.isNotEmpty()) {
        return cleanName.split(Regex("\\s+")).firstOrNull().orEmpty().ifEmpty { cleanName }
    }
    val emailPrefix = profile.email.trim().substringBefore('@').trim()
    if (emailPrefix.isNotEmpty()) {
        return emailPrefix.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
        }
    }
    return "Koch"
}

private fun badgeIconFor(badgeId: String): ImageVector = when (badgeId) {
    ChefProgressionUseCase.BADGE_MATCH_MAKER -> Icons.Rounded.Favorite
    ChefProgressionUseCase.BADGE_LEFTOVER_HERO -> Icons.Rounded.Eco
    ChefProgressionUseCase.BADGE_WEEK_PLANNER -> Icons.Rounded.CalendarMonth
    ChefProgressionUseCase.BADGE_DUO_TEAM -> Icons.Rounded.Group
    ChefProgressionUseCase.BADGE_PANTRY_PRO -> Icons.Rounded.Inventory2
    ChefProgressionUseCase.BADGE_KITCHEN_PRO -> Icons.Rounded.Restaurant
    ChefProgressionUseCase.BADGE_RECIPE_COLLECTOR -> Icons.Rounded.MenuBook
    ChefProgressionUseCase.BADGE_STAR_CHEF -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.AutoAwesome
}
