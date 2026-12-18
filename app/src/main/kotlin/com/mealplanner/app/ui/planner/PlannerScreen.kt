package com.mealplanner.app.ui.planner

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mealplanner.app.domain.model.AppUpdateUiState
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.SlotRef
import com.mealplanner.app.domain.model.isWeekend
import com.mealplanner.app.domain.model.slotsForDay
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.ui.common.CelebrationConfettiOverlay
import com.mealplanner.app.ui.common.DateFormatting
import com.mealplanner.app.ui.common.DishMetaBadgesRow
import com.mealplanner.app.ui.common.DishStatusMiniIcons
import com.mealplanner.app.ui.common.DishThumbnail
import com.mealplanner.app.ui.common.NestedIngredientsCard
import com.mealplanner.app.ui.common.PartnerInitialsPill
import com.mealplanner.app.ui.common.PastelTagChip
import com.mealplanner.app.ui.common.collapsingHeader
import com.mealplanner.app.ui.common.dishSharedHeroSource
import com.mealplanner.app.ui.cooking.CookingModeDialog
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import com.mealplanner.app.ui.navigation.LocalFloatingHeaderPadding
import com.mealplanner.app.ui.navigation.LocalFloatingNavBarPadding
import com.mealplanner.app.ui.dishes.DishDetailBottomSheet
import com.mealplanner.app.ui.dishes.DishEditorBottomSheet
import com.mealplanner.app.ui.theme.resolveDayPillColors
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun PlannerScreen(
    state: PlannerUiState,
    filteredSmartAddDishes: List<Dish>,
    headerContent: (@Composable () -> Unit)? = null,
    headerCollapsedFraction: Float = 0f,
    onWeekHeaderMeasured: (Int) -> Unit = {},
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToToday: () -> Unit,
    onSelectDayIndex: (Int) -> Unit,
    onToggleSlotAccordion: (SlotRef) -> Unit,
    onDaySwapTap: (LocalDate) -> Unit,
    onCancelSwap: () -> Unit,
    onOpenSmartAdd: (SlotRef) -> Unit,
    onCloseSmartAdd: () -> Unit,
    onSmartAddQueryChange: (String) -> Unit,
    onSmartAddToggleTag: (String) -> Unit,
    onSmartAddToggleSort: () -> Unit,
    onSmartAddPortionMultiplierChange: (Double) -> Unit,
    onToggleDishCraving: (Dish) -> Unit,
    onAddDishIngredientsToShoppingList: (Dish, Double) -> Unit = { _, _ -> },
    onAssignDish: (Dish, Boolean, Double, Boolean) -> Unit,
    onCreateAndAssignDish: (
        String,
        List<IngredientItem>,
        List<String>,
        String?,
        String,
        Int?,
        Int?,
        Int?,
        String?,
        String,
        Boolean,
        Double,
        Boolean
    ) -> Unit,
    onClearSlot: (SlotRef) -> Unit,
    onUpdateSlotPortionMultiplier: (SlotRef, Double) -> Unit,
    onOpenMagicWeek: () -> Unit,
    onCloseMagicWeek: () -> Unit,
    onToggleMagicIncludeLeftovers: (Boolean) -> Unit,
    onToggleMagicWeekTag: (String) -> Unit = {},
    onRerollMagicSlot: (SlotRef) -> Unit,
    onRerollAllMagicWeek: () -> Unit,
    onApplyMagicWeek: () -> Unit,
    onCopyToNextWeek: () -> Unit,
    onCopyFromPreviousWeek: () -> Unit,
    onStartCooking: (Dish, Double) -> Unit,
    onCloseCooking: () -> Unit,
    onOpenEditDish: (Dish) -> Unit,
    onCloseEditDish: () -> Unit,
    onSaveEditedDish: (
        id: String?,
        name: String,
        ingredients: List<IngredientItem>,
        tags: List<String>,
        imageBase64: String?,
        fallbackCategory: String,
        prepTimeMinutes: Int?,
        kcal: Int?,
        proteinGrams: Int?,
        recipeUrl: String?,
        instructions: String
    ) -> Unit,
    onDeleteEditedDish: (String) -> Unit,
    onOpenDishDetail: ((Dish, String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    val isCurrentWeek = state.selectedWeekStart == today.startOfWeekMonday()
    val haptic = LocalHapticFeedback.current
    val floatingBarBottom = LocalFloatingNavBarPadding.current
    var viewingDishId by remember { mutableStateOf<String?>(null) }
    val plannedDaysCount = remember(state.weekDates, state.dayPlans) {
        state.weekDates.count { date ->
            val plan = state.dayPlans[date]
            date.slotsForDay().any { plan?.slotFor(it) != null }
        }
    }
    var confettiTrigger by remember { mutableIntStateOf(0) }
    var weekCelebrationInitialized by remember { mutableStateOf(state.dayPlans.isNotEmpty() || state.dishes.isNotEmpty()) }
    var prevWeekStartForConfetti by remember { mutableStateOf(state.selectedWeekStart) }
    var prevPlannedDaysCount by remember { mutableIntStateOf(plannedDaysCount) }

    LaunchedEffect(state.selectedWeekStart, plannedDaysCount, state.dayPlans.isNotEmpty(), state.dishes.isNotEmpty()) {
        if (!weekCelebrationInitialized) {
            if (state.dayPlans.isNotEmpty() || state.dishes.isNotEmpty()) {
                weekCelebrationInitialized = true
                prevWeekStartForConfetti = state.selectedWeekStart
                prevPlannedDaysCount = plannedDaysCount
            }
            return@LaunchedEffect
        }
        if (state.selectedWeekStart != prevWeekStartForConfetti) {
            prevWeekStartForConfetti = state.selectedWeekStart
            prevPlannedDaysCount = plannedDaysCount
            return@LaunchedEffect
        }
        if (prevPlannedDaysCount < 7 && plannedDaysCount == 7) {
            confettiTrigger += 1
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        prevPlannedDaysCount = plannedDaysCount
    }
    val handleDaySwapTap: (LocalDate) -> Unit = { targetDate ->
        if (state.swapSourceDate != null && state.swapSourceDate != targetDate) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        onDaySwapTap(targetDate)
    }

    val headerTopPadding = LocalFloatingHeaderPadding.current
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = state.viewMode,
            label = "PlannerViewModeTransition",
            modifier = Modifier.fillMaxSize()
        ) { mode ->
            when (mode) {
                PlannerViewMode.WEEK -> WeekOverviewContent(
                    state = state,
                    today = today,
                    isCurrentWeek = isCurrentWeek,
                    headerContent = headerContent,
                    statusBarTopPadding = statusBarTopPadding,
                    headerTopPadding = headerTopPadding,
                    onPreviousWeek = onPreviousWeek,
                    onNextWeek = onNextWeek,
                    onJumpToToday = onJumpToToday,
                    onOpenMagicWeek = onOpenMagicWeek,
                    onCopyToNextWeek = onCopyToNextWeek,
                    onCopyFromPreviousWeek = onCopyFromPreviousWeek,
                    onCancelSwap = onCancelSwap,
                    onToggleSlotAccordion = onToggleSlotAccordion,
                    onDaySwapTap = handleDaySwapTap,
                    onOpenSmartAdd = onOpenSmartAdd,
                    onClearSlot = onClearSlot,
                    onUpdateSlotPortionMultiplier = onUpdateSlotPortionMultiplier,
                    onStartCooking = onStartCooking,
                    onOpenDishDetail = { dish, sharedKey ->
                        if (onOpenDishDetail != null) {
                            onOpenDishDetail(dish, sharedKey)
                        } else {
                            viewingDishId = dish.id
                        }
                    }
                )

                PlannerViewMode.DAY -> Column(modifier = Modifier.fillMaxSize()) {
                    if (headerContent != null) {
                        Spacer(modifier = Modifier.height(statusBarTopPadding))
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            headerContent()
                        }
                    } else {
                        Spacer(modifier = Modifier.height(headerTopPadding))
                    }
                    WeekHeaderBar(
                        weekStart = state.selectedWeekStart,
                        showTodayButton = !isCurrentWeek,
                        onPreviousWeek = onPreviousWeek,
                        onNextWeek = onNextWeek,
                        onJumpToToday = onJumpToToday
                    )
                    AnimatedVisibility(visible = state.swapSourceDate != null) {
                        state.swapSourceDate?.let { sourceDate ->
                            SwapModeBanner(
                                sourceDate = sourceDate,
                                onCancel = onCancelSwap
                            )
                        }
                    }
                    DayPagerView(
                        state = state,
                        today = today,
                        onSelectDayIndex = onSelectDayIndex,
                        onOpenSmartAdd = onOpenSmartAdd,
                        onClearSlot = onClearSlot,
                        onDaySwapTap = handleDaySwapTap,
                        onUpdatePortionMultiplier = onUpdateSlotPortionMultiplier,
                        onStartCooking = onStartCooking,
                        onOpenDishDetail = { dish, sharedKey ->
                            if (onOpenDishDetail != null) {
                                onOpenDishDetail(dish, sharedKey)
                            } else {
                                viewingDishId = dish.id
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        CelebrationConfettiOverlay(triggerCount = confettiTrigger)
    }

    state.activeSmartAddSlot?.let { slotRef ->
        SmartAddBottomSheet(
            slotRef = slotRef,
            query = state.smartAddQuery,
            selectedTags = state.smartAddSelectedTags,
            sortOrder = state.smartAddSortOrder,
            portionMultiplier = state.smartAddPortionMultiplier,
            availableTags = state.availableTags,
            filteredDishes = filteredSmartAddDishes,
            onQueryChange = onSmartAddQueryChange,
            onToggleTag = onSmartAddToggleTag,
            onToggleSortOrder = onSmartAddToggleSort,
            onPortionMultiplierChange = onSmartAddPortionMultiplierChange,
            onToggleCraving = onToggleDishCraving,
            onSelectDish = onAssignDish,
            onCreateAndAssignDish = onCreateAndAssignDish,
            onDismiss = onCloseSmartAdd
        )
    }

    state.magicWeekProposals?.let { proposals ->
        MagicWeekBottomSheet(
            weekStart = state.selectedWeekStart,
            proposals = proposals,
            includeLeftovers = state.magicWeekIncludeLeftovers,
            availableTags = state.availableTags,
            selectedTags = state.magicWeekSelectedTags,
            onToggleTag = onToggleMagicWeekTag,
            onToggleIncludeLeftovers = onToggleMagicIncludeLeftovers,
            onRerollSlot = onRerollMagicSlot,
            onRerollAll = onRerollAllMagicWeek,
            onApply = onApplyMagicWeek,
            onDismiss = onCloseMagicWeek
        )
    }

    state.cookingSession?.let { (dish, multiplier) ->
        CookingModeDialog(
            dish = dish,
            initialPortionMultiplier = multiplier,
            onEditDish = { onOpenEditDish(dish) },
            onDismiss = onCloseCooking
        )
    }

    viewingDishId?.let { state.dishesById[it] }?.let { viewingDish ->
        DishDetailBottomSheet(
            dish = viewingDish,
            pantryKeys = state.pantryKeys,
            onToggleCraving = { onToggleDishCraving(viewingDish) },
            onStartCooking = { factor ->
                viewingDishId = null
                onStartCooking(viewingDish, factor)
            },
            onEditClick = {
                viewingDishId = null
                onOpenEditDish(viewingDish)
            },
            onScheduleClick = null,
            onAddIngredientsToShoppingList = { factor ->
                viewingDishId = null
                onAddDishIngredientsToShoppingList(viewingDish, factor)
            },
            onDismiss = { viewingDishId = null }
        )
    }

    state.editingDish?.let { dish ->
        DishEditorBottomSheet(
            existingDish = dish,
            onSave = onSaveEditedDish,
            onDelete = onDeleteEditedDish,
            onDismiss = onCloseEditDish
        )
    }
}

@Composable
private fun WeekHeaderBar(
    weekStart: LocalDate,
    showTodayButton: Boolean,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToToday: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onPreviousWeek, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Vorherige Woche")
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = DateFormatting.weekRangeLabel(weekStart),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (showTodayButton) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onJumpToToday)
                ) {
                    Text(
                        text = "Heute",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        IconButton(onClick = onNextWeek, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Nächste Woche")
        }
    }
}

@Composable
private fun WeekSummaryActionsRow(
    state: PlannerUiState,
    onOpenMagicWeek: () -> Unit,
    onCopyToNextWeek: () -> Unit,
    onCopyFromPreviousWeek: () -> Unit
) {
    val plannedDaysCount = state.weekDates.count { date ->
        val plan = state.dayPlans[date]
        date.slotsForDay().any { plan?.slotFor(it) != null }
    }
    val avgPrepText = state.averagePrepTimeMinutes?.let { " · Ø ${it}m" }.orEmpty()
    var showCopyMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$plannedDaysCount/7 Tage geplant$avgPrepText",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenMagicWeek)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Magic",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Box {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showCopyMenu = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Woche kopieren",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Kopieren",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                DropdownMenu(
                    expanded = showCopyMenu,
                    onDismissRequest = { showCopyMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("In nächste Woche kopieren") },
                        onClick = {
                            showCopyMenu = false
                            onCopyToNextWeek()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Aus Vorwoche übernehmen") },
                        onClick = {
                            showCopyMenu = false
                            onCopyFromPreviousWeek()
                        }
                    )
                }
            }
        }
        }

        if (state.showMacros && (state.averageProteinGrams != null || state.averageKcal != null)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.averageProteinGrams?.let { avgProtein ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "Ø $avgProtein g Protein",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                state.averageKcal?.let { avgKcal ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "Ø $avgKcal kcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwapModeBanner(
    sourceDate: LocalDate,
    onCancel: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = CircleShape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${DateFormatting.shortDayWithDate(sourceDate)} gewählt — Ziel-Tag antippen",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onCancel) {
                Text("Abbrechen")
            }
        }
    }
}

@Composable
private fun rememberPartnerDeltaFlash(partnerUpdateTimestamp: Long?): Boolean {
    var isFlashing by remember { mutableStateOf(false) }
    LaunchedEffect(partnerUpdateTimestamp) {
        if (partnerUpdateTimestamp != null && partnerUpdateTimestamp > 0L) {
            isFlashing = true
            delay(2200)
            isFlashing = false
        }
    }
    return isFlashing
}

@Composable
private fun WeekOverviewContent(
    state: PlannerUiState,
    today: LocalDate,
    isCurrentWeek: Boolean,
    headerContent: (@Composable () -> Unit)?,
    statusBarTopPadding: androidx.compose.ui.unit.Dp,
    headerTopPadding: androidx.compose.ui.unit.Dp,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToToday: () -> Unit,
    onOpenMagicWeek: () -> Unit,
    onCopyToNextWeek: () -> Unit,
    onCopyFromPreviousWeek: () -> Unit,
    onCancelSwap: () -> Unit,
    onToggleSlotAccordion: (SlotRef) -> Unit,
    onDaySwapTap: (LocalDate) -> Unit,
    onOpenSmartAdd: (SlotRef) -> Unit,
    onClearSlot: (SlotRef) -> Unit,
    onUpdateSlotPortionMultiplier: (SlotRef, Double) -> Unit,
    onStartCooking: (Dish, Double) -> Unit,
    onOpenDishDetail: (Dish, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val floatingBarBottom = LocalFloatingNavBarPadding.current
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = if (headerContent != null) statusBarTopPadding else 4.dp + headerTopPadding,
            bottom = 24.dp + floatingBarBottom
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (headerContent != null) {
            item(key = "planner-app-header") {
                headerContent()
            }
        }
        item(key = "week-header-bar") {
            WeekHeaderBar(
                weekStart = state.selectedWeekStart,
                showTodayButton = !isCurrentWeek,
                onPreviousWeek = onPreviousWeek,
                onNextWeek = onNextWeek,
                onJumpToToday = onJumpToToday
            )
        }
        item(key = "week-summary-actions") {
            WeekSummaryActionsRow(
                state = state,
                onOpenMagicWeek = onOpenMagicWeek,
                onCopyToNextWeek = onCopyToNextWeek,
                onCopyFromPreviousWeek = onCopyFromPreviousWeek
            )
        }
        if (state.swapSourceDate != null) {
            item(key = "swap-mode-banner") {
                SwapModeBanner(
                    sourceDate = state.swapSourceDate,
                    onCancel = onCancelSwap
                )
            }
        }
        items(state.weekDates, key = { it.toString() }) { date ->
            val dayPlan = state.dayPlans[date]
            val isToday = date == today
            val isPastDay = isCurrentWeek && date.isBefore(today)
            val isSwapSource = state.swapSourceDate == date
            val isInSwapMode = state.swapSourceDate != null
            val partnerUpdateTimestamp = state.partnerUpdatedDates[date]

            if (date.isWeekend()) {
                WeekendMultiSlotCard(
                    date = date,
                    dayPlan = dayPlan,
                    dishesById = state.dishesById,
                    pantryKeys = state.pantryKeys,
                    expandedSlots = state.expandedSlots,
                    showMacros = state.showMacros,
                    isToday = isToday,
                    isPastDay = isPastDay,
                    isSwapSource = isSwapSource,
                    isInSwapMode = isInSwapMode,
                    partnerUpdateTimestamp = partnerUpdateTimestamp,
                    onSwapTap = { onDaySwapTap(date) },
                    onToggleSlot = onToggleSlotAccordion,
                    onOpenSmartAdd = onOpenSmartAdd,
                    onClearSlot = onClearSlot,
                    onUpdateSlotPortionMultiplier = onUpdateSlotPortionMultiplier,
                    onStartCooking = onStartCooking,
                    onOpenDishDetail = onOpenDishDetail,
                    modifier = Modifier.animateItem()
                )
            } else {
                val slotRef = SlotRef(date, MealSlotType.DINNER)
                val mealSlot = dayPlan?.slots?.get(MealSlotType.DINNER)
                val dish = mealSlot?.dishId?.let { state.dishesById[it] }
                val isExpanded = slotRef in state.expandedSlots
                val multiplier = mealSlot?.portionMultiplier ?: 1.0
                val sharedHeroKey = dish?.let { "planner-week-${date}-DINNER-${it.id}" }

                WeekdayCompactCard(
                    date = date,
                    dish = dish,
                    sharedHeroKey = sharedHeroKey,
                    mealSlot = mealSlot,
                    pantryKeys = state.pantryKeys,
                    showMacros = state.showMacros,
                    isExpanded = isExpanded,
                    isToday = isToday,
                    isPastDay = isPastDay,
                    isSwapSource = isSwapSource,
                    isInSwapMode = isInSwapMode,
                    partnerUpdateTimestamp = partnerUpdateTimestamp,
                    onCardTap = {
                        when {
                            isInSwapMode -> onDaySwapTap(date)
                            dish != null -> onToggleSlotAccordion(slotRef)
                            else -> onOpenSmartAdd(slotRef)
                        }
                    },
                    onSwapTap = { onDaySwapTap(date) },
                    onQuickAddTap = { onOpenSmartAdd(slotRef) },
                    onClearSlot = { onClearSlot(slotRef) },
                    onUpdatePortionMultiplier = { factor -> onUpdateSlotPortionMultiplier(slotRef, factor) },
                    onStartCooking = { if (dish != null) onStartCooking(dish, multiplier) },
                    onEditDish = {
                        if (dish != null && sharedHeroKey != null) {
                            onOpenDishDetail(dish, sharedHeroKey)
                        }
                    },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun WeekdayPillBadge(
    date: LocalDate,
    isToday: Boolean,
    isSwapSource: Boolean
) {
    val (pillColor, pillTextColor) = resolveDayPillColors(
        isToday = isToday,
        isSwapSource = isSwapSource
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = pillColor,
        modifier = Modifier.width(42.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 6.dp)
        ) {
            Text(
                text = DateFormatting.shortWeekday(date),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = pillTextColor
            )
            Text(
                text = "${date.dayOfMonth}.",
                style = MaterialTheme.typography.labelSmall,
                color = pillTextColor.copy(alpha = 0.85f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekdayCompactCard(
    date: LocalDate,
    dish: Dish?,
    sharedHeroKey: String?,
    mealSlot: MealSlot?,
    pantryKeys: Set<String>,
    showMacros: Boolean,
    isExpanded: Boolean,
    isToday: Boolean,
    isPastDay: Boolean,
    isSwapSource: Boolean,
    isInSwapMode: Boolean,
    partnerUpdateTimestamp: Long?,
    onCardTap: () -> Unit,
    onSwapTap: () -> Unit,
    onQuickAddTap: () -> Unit,
    onClearSlot: () -> Unit,
    onUpdatePortionMultiplier: (Double) -> Unit,
    onStartCooking: () -> Unit,
    onEditDish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPartnerFlashing = rememberPartnerDeltaFlash(partnerUpdateTimestamp)
    var showCardMenu by remember { mutableStateOf(false) }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "WeekdayChevronRotation"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isSwapSource -> MaterialTheme.colorScheme.primaryContainer
            isPartnerFlashing -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
            isInSwapMode -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            isExpanded -> MaterialTheme.colorScheme.surfaceContainerHigh
            isToday -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "WeekdayCardContainer"
    )

    val cardBorder = when {
        isSwapSource -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        isPartnerFlashing -> BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary)
        isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else -> null
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        border = cardBorder,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isPastDay && !isToday && !isSwapSource) 0.6f else 1f)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onCardTap)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WeekdayPillBadge(
                    date = date,
                    isToday = isToday,
                    isSwapSource = isSwapSource
                )

                Spacer(modifier = Modifier.width(10.dp))

                if (dish != null) {
                    DishThumbnail(
                        imageBase64 = dish.imageBase64,
                        fallbackCategory = dish.fallbackCategory,
                        size = 68.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .dishSharedHeroSource(
                                sharedKey = sharedHeroKey,
                                cornerRadius = 14.dp
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isInSwapMode, onClick = onEditDish)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (dish != null) {
                        val isLeftover = mealSlot?.isLeftover == true
                        val displayTitle = if (isLeftover) "Reste: ${dish.name}" else dish.name
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtleMeta = remember(dish.prepTimeMinutes, dish.proteinGrams, showMacros) {
                            listOfNotNull(
                                dish.prepTimeMinutes?.let { "⏱ $it Min." },
                                if (showMacros) dish.proteinGrams?.let { "${it}g Protein" } else null
                            ).joinToString(" · ")
                        }
                        if (subtleMeta.isNotEmpty()) {
                            Text(
                                text = subtleMeta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = "Abendessen planen",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                if (!isInSwapMode) {
                    if (dish != null) {
                        Box {
                            IconButton(
                                onClick = { showCardMenu = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Optionen",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showCardMenu,
                                onDismissRequest = { showCardMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Tag tauschen") },
                                    onClick = {
                                        showCardMenu = false
                                        onSwapTap()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Rezept ansehen") },
                                    onClick = {
                                        showCardMenu = false
                                        onEditDish()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Gericht ändern") },
                                    onClick = {
                                        showCardMenu = false
                                        onQuickAddTap()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Entfernen") },
                                    onClick = {
                                        showCardMenu = false
                                        onClearSlot()
                                    }
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Zutaten einklappen" else "Zutaten ausklappen",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(chevronRotation)
                        )
                    } else {
                        IconButton(
                            onClick = onQuickAddTap,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Abendessen hinzufügen",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (dish != null && isExpanded && !isInSwapMode) {
                NestedIngredientsCard(
                    dish = dish,
                    pantryKeys = pantryKeys,
                    onReplaceClick = onQuickAddTap,
                    onRemoveClick = onClearSlot,
                    portionMultiplier = mealSlot?.portionMultiplier ?: 1.0,
                    onPortionMultiplierChange = onUpdatePortionMultiplier,
                    onStartCooking = onStartCooking,
                    onEditDish = onEditDish,
                    onSwapDay = onSwapTap,
                    showMacros = showMacros
                )
            }
        }
    }
}

@Composable
private fun WeekendMultiSlotCard(
    date: LocalDate,
    dayPlan: DayPlan?,
    dishesById: Map<String, Dish>,
    pantryKeys: Set<String>,
    expandedSlots: Set<SlotRef>,
    showMacros: Boolean,
    isToday: Boolean,
    isPastDay: Boolean,
    isSwapSource: Boolean,
    isInSwapMode: Boolean,
    partnerUpdateTimestamp: Long?,
    onSwapTap: () -> Unit,
    onToggleSlot: (SlotRef) -> Unit,
    onOpenSmartAdd: (SlotRef) -> Unit,
    onClearSlot: (SlotRef) -> Unit,
    onUpdateSlotPortionMultiplier: (SlotRef, Double) -> Unit,
    onStartCooking: (Dish, Double) -> Unit,
    onOpenDishDetail: (Dish, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val slots = listOf(MealSlotType.BREAKFAST, MealSlotType.LUNCH, MealSlotType.DINNER)
    val hasAnyPlanned = slots.any { dayPlan?.slots?.get(it) != null }
    val isPartnerFlashing = rememberPartnerDeltaFlash(partnerUpdateTimestamp)
    var showWeekendMenu by remember { mutableStateOf(false) }

    val containerColor by animateColorAsState(
        targetValue = when {
            isSwapSource -> MaterialTheme.colorScheme.primaryContainer
            isPartnerFlashing -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
            isInSwapMode -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            isToday -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        label = "WeekendCardContainer"
    )

    val cardBorder = when {
        isSwapSource -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        isPartnerFlashing -> BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary)
        isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else -> null
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        border = cardBorder,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isPastDay && !isToday && !isSwapSource) 0.6f else 1f)
            .clip(RoundedCornerShape(24.dp))
            .then(
                if (isInSwapMode) Modifier.clickable(onClick = onSwapTap) else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)
                )
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.width(42.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WeekdayPillBadge(
                    date = date,
                    isToday = isToday,
                    isSwapSource = isSwapSource
                )
                if (!isInSwapMode) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Box {
                        IconButton(
                            onClick = { showWeekendMenu = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Wochenend-Optionen",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showWeekendMenu,
                            onDismissRequest = { showWeekendMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Tag tauschen") },
                                onClick = {
                                    showWeekendMenu = false
                                    onSwapTap()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            if (!hasAnyPlanned) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slots.forEach { slotType ->
                        val slotRef = SlotRef(date, slotType)
                        val (pillBg, pillFg) = weekendSlotColors(slotType)
                        val pillLabel = when (slotType) {
                            MealSlotType.BREAKFAST -> "Früh-\nstück"
                            MealSlotType.LUNCH -> "Mittag"
                            MealSlotType.DINNER -> "Abend"
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = pillBg,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    if (isInSwapMode) onSwapTap() else onOpenSmartAdd(slotRef)
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = pillLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillFg,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slots.forEach { slotType ->
                        val slotRef = SlotRef(date, slotType)
                        val mealSlot = dayPlan?.slotFor(slotType)
                        val dish = mealSlot?.dishId?.let { dishesById[it] }
                        val isExpanded = slotRef in expandedSlots
                        val sharedHeroKey = dish?.let { "planner-week-${date}-${slotType.name}-${it.id}" }

                        WeekendPlannedSlotPill(
                            slotType = slotType,
                            dish = dish,
                            sharedHeroKey = sharedHeroKey,
                            mealSlot = mealSlot,
                            pantryKeys = pantryKeys,
                            showMacros = showMacros,
                            isExpanded = isExpanded,
                            isInSwapMode = isInSwapMode,
                            onClick = {
                                when {
                                    isInSwapMode -> onSwapTap()
                                    dish != null -> onToggleSlot(slotRef)
                                    else -> onOpenSmartAdd(slotRef)
                                }
                            },
                            onSwapTap = onSwapTap,
                            onReplaceClick = { onOpenSmartAdd(slotRef) },
                            onRemoveClick = { onClearSlot(slotRef) },
                            onUpdatePortionMultiplier = { factor -> onUpdateSlotPortionMultiplier(slotRef, factor) },
                            onStartCooking = {
                                if (dish != null) onStartCooking(dish, mealSlot?.portionMultiplier ?: 1.0)
                            },
                            onEditDish = {
                                if (dish != null && sharedHeroKey != null) {
                                    onOpenDishDetail(dish, sharedHeroKey)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekendPlannedSlotPill(
    slotType: MealSlotType,
    dish: Dish?,
    sharedHeroKey: String?,
    mealSlot: MealSlot?,
    pantryKeys: Set<String>,
    showMacros: Boolean,
    isExpanded: Boolean,
    isInSwapMode: Boolean,
    onClick: () -> Unit,
    onSwapTap: () -> Unit,
    onReplaceClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onUpdatePortionMultiplier: (Double) -> Unit,
    onStartCooking: () -> Unit,
    onEditDish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "WeekendSlotChevron"
    )
    val (badgeBg, badgeFg) = weekendSlotColors(slotType)
    val slotShortLabel = when (slotType) {
        MealSlotType.BREAKFAST -> "Frühstück"
        MealSlotType.LUNCH -> "Mittag"
        MealSlotType.DINNER -> "Abend"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isExpanded) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dish != null) {
                    DishThumbnail(
                        imageBase64 = dish.imageBase64,
                        fallbackCategory = dish.fallbackCategory,
                        size = 56.dp,
                        cornerRadius = 12.dp,
                        modifier = Modifier
                            .dishSharedHeroSource(
                                sharedKey = sharedHeroKey,
                                cornerRadius = 12.dp
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isInSwapMode, onClick = onEditDish)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = badgeBg
                    ) {
                        Text(
                            text = slotShortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (dish != null) {
                        val displayTitle = if (mealSlot?.isLeftover == true) "Reste: ${dish.name}" else dish.name
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtleMeta = remember(dish.prepTimeMinutes, dish.proteinGrams, showMacros) {
                            listOfNotNull(
                                dish.prepTimeMinutes?.let { "⏱ $it Min." },
                                if (showMacros) dish.proteinGrams?.let { "${it}g Protein" } else null
                            ).joinToString(" · ")
                        }
                        if (subtleMeta.isNotEmpty()) {
                            Text(
                                text = subtleMeta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = "+ Hinzufügen",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (dish != null && !isInSwapMode) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Einklappen" else "Ausklappen",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            if (dish != null && isExpanded && !isInSwapMode) {
                NestedIngredientsCard(
                    dish = dish,
                    pantryKeys = pantryKeys,
                    onReplaceClick = onReplaceClick,
                    onRemoveClick = onRemoveClick,
                    portionMultiplier = mealSlot?.portionMultiplier ?: 1.0,
                    onPortionMultiplierChange = onUpdatePortionMultiplier,
                    onStartCooking = onStartCooking,
                    onEditDish = onEditDish,
                    onSwapDay = onSwapTap,
                    showMacros = showMacros
                )
            }
        }
    }
}

@Composable
private fun weekendSlotColors(slotType: MealSlotType): Pair<Color, Color> = when (slotType) {
    MealSlotType.BREAKFAST ->
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    MealSlotType.LUNCH ->
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    MealSlotType.DINNER ->
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
}
