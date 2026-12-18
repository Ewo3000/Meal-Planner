package com.mealplanner.app.ui.planner

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.SlotRef
import com.mealplanner.app.domain.model.isWeekend
import com.mealplanner.app.domain.model.slotsForDay
import com.mealplanner.app.ui.common.DateFormatting
import com.mealplanner.app.ui.common.DishHeroBanner
import com.mealplanner.app.ui.common.DishImageLightboxDialog
import com.mealplanner.app.ui.common.DishMetaBadgesRow
import com.mealplanner.app.ui.common.DishStatusMiniIcons
import com.mealplanner.app.ui.navigation.LocalFloatingNavBarPadding
import com.mealplanner.app.ui.common.NestedIngredientsCard
import com.mealplanner.app.ui.common.PartnerInitialsPill
import com.mealplanner.app.ui.common.PastelTagChip
import com.mealplanner.app.ui.common.dishSharedHeroSource
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun DayPagerView(
    state: PlannerUiState,
    today: LocalDate,
    onSelectDayIndex: (Int) -> Unit,
    onOpenSmartAdd: (SlotRef) -> Unit,
    onClearSlot: (SlotRef) -> Unit,
    onDaySwapTap: (LocalDate) -> Unit,
    onUpdatePortionMultiplier: (SlotRef, Double) -> Unit = { _, _ -> },
    onStartCooking: (Dish, Double) -> Unit = { _, _ -> },
    onOpenDishDetail: (Dish, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val weekDates = state.weekDates
    val pagerState = rememberPagerState(
        initialPage = state.selectedDayIndex.coerceIn(0, 6),
        pageCount = { weekDates.size }
    )
    val scope = rememberCoroutineScope()
    var lightboxDish by remember { mutableStateOf<Dish?>(null) }

    LaunchedEffect(state.selectedDayIndex) {
        val target = state.selectedDayIndex.coerceIn(0, 6)
        if (pagerState.currentPage != target) {
            pagerState.animateScrollToPage(target)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                onSelectDayIndex(page)
            }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            weekDates.forEachIndexed { index, date ->
                val isSelected = pagerState.currentPage == index
                val isToday = date == today
                val isSwapSource = state.swapSourceDate == date

                Surface(
                    shape = CircleShape,
                    color = when {
                        isSwapSource -> MaterialTheme.colorScheme.primary
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        isToday -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (state.swapSourceDate != null) {
                                onDaySwapTap(date)
                            } else {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                        }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 7.dp)
                    ) {
                        Text(
                            text = DateFormatting.shortWeekday(date),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isSwapSource -> MaterialTheme.colorScheme.onPrimary
                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                isToday -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isSwapSource -> MaterialTheme.colorScheme.onPrimary
                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                isToday -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val date = weekDates[page]
            val dayPlan = state.dayPlans[date]
            val slots = date.slotsForDay()
            val isSwapSource = state.swapSourceDate == date
            val isInSwapMode = state.swapSourceDate != null

            val floatingBarBottom = LocalFloatingNavBarPadding.current
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp + floatingBarBottom),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = DateFormatting.fullWeekday(date),
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = if (date.isWeekend()) {
                                    "${DateFormatting.fullDate(date).substringAfter(", ")} · Wochenende"
                                } else {
                                    "${DateFormatting.fullDate(date).substringAfter(", ")} · Abendessen"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { onDaySwapTap(date) },
                            shape = CircleShape
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when {
                                    isSwapSource -> "Gewählt"
                                    isInSwapMode -> "Tauschen"
                                    else -> "Tauschen"
                                }
                            )
                        }
                    }
                }

                itemsIndexed(slots, key = { _, slot -> slot.name }) { index, slotType ->
                    val mealSlot = dayPlan?.slotFor(slotType)
                    val dish = mealSlot?.dishId?.let { state.dishesById[it] }
                    val slotRef = SlotRef(date, slotType)
                    val multiplier = mealSlot?.portionMultiplier ?: 1.0
                    val sharedHeroKey = dish?.let { "planner-day-${date}-${slotType.name}-${it.id}" }

                    DaySlotDetailCard(
                        slotType = slotType,
                        dish = dish,
                        sharedHeroKey = sharedHeroKey,
                        mealSlot = mealSlot,
                        pantryKeys = state.pantryKeys,
                        showMacros = state.showMacros,
                        highlightAsPrimary = index == 0 && dish != null,
                        onAddOrReplace = { onOpenSmartAdd(slotRef) },
                        onRemove = { onClearSlot(slotRef) },
                        onUpdatePortionMultiplier = { factor -> onUpdatePortionMultiplier(slotRef, factor) },
                        onStartCooking = {
                            if (dish != null) onStartCooking(dish, multiplier)
                        },
                        onEditDish = {
                            if (dish != null && sharedHeroKey != null) {
                                onOpenDishDetail(dish, sharedHeroKey)
                            }
                        },
                        onImageTap = {
                            if (dish != null && sharedHeroKey != null) {
                                onOpenDishDetail(dish, sharedHeroKey)
                            }
                        }
                    )
                }
            }
        }
    }

    lightboxDish?.let { dish ->
        DishImageLightboxDialog(
            dish = dish,
            onDismiss = { lightboxDish = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaySlotDetailCard(
    slotType: MealSlotType,
    dish: Dish?,
    sharedHeroKey: String?,
    mealSlot: MealSlot?,
    pantryKeys: Set<String>,
    showMacros: Boolean,
    highlightAsPrimary: Boolean,
    onAddOrReplace: () -> Unit,
    onRemove: () -> Unit,
    onUpdatePortionMultiplier: (Double) -> Unit,
    onStartCooking: () -> Unit,
    onEditDish: () -> Unit,
    onImageTap: () -> Unit
) {
    var ingredientsExpanded by remember(dish?.id) { mutableStateOf(dish != null) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (ingredientsExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "DaySlotChevron"
    )

    val containerColor = when {
        dish == null -> MaterialTheme.colorScheme.surfaceContainerLow
        highlightAsPrimary -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val primaryTextColor = if (highlightAsPrimary && dish != null) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryTextColor = if (highlightAsPrimary && dish != null) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)
                )
        ) {
            if (dish != null) {
                val isLeftover = mealSlot?.isLeftover == true
                val displayTitle = if (isLeftover) "Reste: ${dish.name}" else dish.name
                val multiplier = mealSlot?.portionMultiplier ?: 1.0

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(164.dp)
                        .clickable(onClick = onImageTap)
                ) {
                    DishHeroBanner(
                        imageBase64 = dish.imageBase64,
                        fallbackCategory = dish.fallbackCategory,
                        modifier = Modifier
                            .fillMaxSize()
                            .dishSharedHeroSource(
                                sharedKey = sharedHeroKey,
                                cornerRadius = 0.dp
                            )
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.78f)
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f)
                            ) {
                                Text(
                                    text = slotType.labelDe,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            mealSlot?.updatedByInitials?.let { initials ->
                                PartnerInitialsPill(initials = initials)
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onStartCooking)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Kochen",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .clickable { ingredientsExpanded = !ingredientsExpanded }
                            .padding(12.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                DishStatusMiniIcons(
                                    dish = dish,
                                    isLeftover = isLeftover,
                                    tint = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.45f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (ingredientsExpanded) "Zutaten zuklappen" else "Zutaten aufklappen",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(20.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (dish.tags.isNotEmpty() || dish.prepTimeMinutes != null || dish.proteinGrams != null || dish.cravedBy.isNotEmpty() || kotlin.math.abs(multiplier - 1.0) > 0.05) {
                        if (dish.tags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                dish.tags.take(4).forEach { tag ->
                                    PastelTagChip(tag = tag)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        DishMetaBadgesRow(
                            dish = dish,
                            portionMultiplier = multiplier,
                            showCalories = true,
                            showMacros = showMacros
                        )
                    }

                    if (ingredientsExpanded) {
                        NestedIngredientsCard(
                            dish = dish,
                            pantryKeys = pantryKeys,
                            onReplaceClick = onAddOrReplace,
                            onRemoveClick = onRemove,
                            portionMultiplier = multiplier,
                            onPortionMultiplierChange = onUpdatePortionMultiplier,
                            onStartCooking = onStartCooking,
                            onEditDish = onEditDish,
                            showMacros = showMacros
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAddOrReplace)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = slotType.labelDe,
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryTextColor.copy(alpha = 0.78f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Noch nichts geplant",
                            style = MaterialTheme.typography.bodyLarge,
                            color = secondaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Planen",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}
