package com.mealplanner.app.ui.planner

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mealplanner.app.domain.model.SlotRef
import com.mealplanner.app.domain.usecase.MagicSlotProposal
import com.mealplanner.app.ui.common.DateFormatting
import com.mealplanner.app.ui.common.DishMetaBadgesRow
import com.mealplanner.app.ui.common.DishThumbnail
import com.mealplanner.app.ui.common.PillFilterChip
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private val magicWeekPriorityTags = listOf(
    "Schnell",
    "High-Protein",
    "Vegetarisch",
    "Low-Carb",
    "One-Pot"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MagicWeekBottomSheet(
    weekStart: LocalDate,
    proposals: List<MagicSlotProposal>,
    includeLeftovers: Boolean,
    availableTags: List<String> = emptyList(),
    selectedTags: Set<String> = emptySet(),
    onToggleTag: (String) -> Unit = {},
    onToggleIncludeLeftovers: (Boolean) -> Unit,
    onRerollSlot: (SlotRef) -> Unit,
    onRerollAll: () -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    var rerollGeneration by remember { mutableIntStateOf(0) }
    val diceRotation by animateFloatAsState(
        targetValue = rerollGeneration * 360f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "MagicWeekDiceSpin"
    )
    val filterTags = remember(availableTags) {
        (magicWeekPriorityTags + availableTags)
            .distinctBy { it.lowercase() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Magic Week",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = DateFormatting.weekRangeLabel(weekStart),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Schließen")
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleIncludeLeftovers(!includeLeftovers) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Meal-Prep & Reste einplanen",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Plant geeignete Gerichte automatisch für 2 Tage",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = includeLeftovers,
                        onCheckedChange = onToggleIncludeLeftovers
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(filterTags, key = { "magic-tag-${it.lowercase()}" }) { tag ->
                    val selected = selectedTags.any { it.equals(tag, ignoreCase = true) }
                    PillFilterChip(
                        selected = selected,
                        onClick = { onToggleTag(tag) },
                        label = tag
                    )
                }
            }

            if (proposals.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (selectedTags.isNotEmpty()) {
                            "Keine Gerichte passen zu den ausgewählten Tag-Filtern."
                        } else {
                            "Alle Slots dieser Woche sind bereits geplant (oder es gibt noch keine Gerichte in deiner Datenbank)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = proposals,
                        key = { _, it -> "${it.slotRef.date}_${it.slotRef.slotType.name}" }
                    ) { index, proposal ->
                        val revealAlpha = remember(proposal.slotRef) { Animatable(1f) }
                        val revealOffsetY = remember(proposal.slotRef) { Animatable(0f) }

                        LaunchedEffect(rerollGeneration) {
                            if (rerollGeneration > 0 && animatorsEnabled) {
                                revealAlpha.snapTo(0f)
                                revealOffsetY.snapTo(20f)
                                delay((index.coerceAtMost(7)) * 42L)
                                launch {
                                    revealAlpha.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                                    )
                                }
                                revealOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            } else {
                                revealAlpha.snapTo(1f)
                                revealOffsetY.snapTo(0f)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = revealAlpha.value
                                    translationY = revealOffsetY.value
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedContent(
                                    targetState = proposal,
                                    contentKey = { "${it.dish.id}_${it.cookForTwoDays}" },
                                    transitionSpec = {
                                        (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 4 }) togetherWith
                                            (fadeOut(tween(130)) + slideOutVertically(tween(150)) { -it / 4 })
                                    },
                                    label = "MagicWeekProposalSlot",
                                    modifier = Modifier.weight(1f)
                                ) { animatedProposal ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        DishThumbnail(
                                            imageBase64 = animatedProposal.dish.imageBase64,
                                            fallbackCategory = animatedProposal.dish.fallbackCategory,
                                            size = 46.dp,
                                            cornerRadius = 12.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${DateFormatting.shortDayWithDate(animatedProposal.slotRef.date)} · ${animatedProposal.slotRef.slotType.shortLabelDe}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = animatedProposal.dish.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (animatedProposal.cookForTwoDays) {
                                                Text(
                                                    text = "Inkl. Reste am Folgetag",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                            DishMetaBadgesRow(dish = animatedProposal.dish)
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        onRerollSlot(proposal.slotRef)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Neu würfeln"
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            rerollGeneration += 1
                            onRerollAll()
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = diceRotation }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Neu würfeln")
                    }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onApply()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Woche übernehmen (${proposals.size})")
                    }
                }
            }
        }
    }
}
