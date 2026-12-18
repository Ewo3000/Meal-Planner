package com.mealplanner.app.ui.match

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.OutdoorGrill
import androidx.compose.material.icons.rounded.RamenDining
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.RiceBowl
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.SwipeVote
import com.mealplanner.app.ui.common.CelebrationConfettiOverlay
import com.mealplanner.app.ui.common.CravingMatchBadge
import com.mealplanner.app.ui.common.DateFormatting
import com.mealplanner.app.ui.common.DishHeroBanner
import com.mealplanner.app.ui.common.DishThumbnail
import com.mealplanner.app.ui.common.PastelTagChip
import com.mealplanner.app.ui.common.PillFilterChip
import com.mealplanner.app.ui.common.dishSharedHeroSource
import com.mealplanner.app.ui.common.rememberDishAccentColor
import com.mealplanner.app.ui.cooking.CookingModeDialog
import com.mealplanner.app.ui.navigation.LocalFloatingHeaderPadding
import com.mealplanner.app.ui.navigation.LocalFloatingNavBarPadding
import com.mealplanner.app.ui.dishes.DishDetailBottomSheet
import com.mealplanner.app.ui.dishes.ScheduleDishBottomSheet
import com.mealplanner.app.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val OliveLikeColor = Color(0xFF566B43)
private val TerracottaPassColor = Color(0xFFC25E4A)
private val QuickMatchTags = listOf("Schnell", "High-Protein", "Wochenende", "Vegetarisch", "Meal-Prep")

@Composable
fun MatchScreen(
    state: MatchUiState,
    celebrationEvents: SharedFlow<MatchCelebrationEvent>,
    nestedScrollConnection: NestedScrollConnection? = null,
    onSwipeDish: (Dish, SwipeVote) -> Unit,
    onUndoLastSwipe: () -> Unit,
    onResetSession: () -> Unit,
    onSwitchToMatches: () -> Unit,
    onSwitchToSwipe: () -> Unit,
    onSelectTag: (String?) -> Unit,
    onToggleHideScheduled: () -> Unit,
    onClearFilters: () -> Unit,
    onOpenScheduleDialog: (Dish) -> Unit,
    onCloseScheduleDialog: () -> Unit,
    onScheduleDishToSlot: (String, LocalDate, MealSlotType, Boolean, Double, Boolean) -> Unit,
    onOpenDetail: (Dish) -> Unit,
    onCloseDetail: () -> Unit,
    onOpenCooking: (Dish) -> Unit,
    onCloseCooking: () -> Unit,
    onEditDish: (Dish) -> Unit,
    onToggleDishCraving: (String) -> Unit,
    onAddDishIngredientsToShoppingList: (Dish, Double) -> Unit,
    onOpenDishDetail: ((Dish, String) -> Unit)? = null,
    handleCelebrationExternally: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var activeCelebration by remember { mutableStateOf<MatchCelebrationEvent?>(null) }
    var confettiTrigger by remember { mutableIntStateOf(0) }
    var cookingPortionMultiplier by remember { mutableStateOf(1.0) }

    LaunchedEffect(celebrationEvents, handleCelebrationExternally) {
        if (handleCelebrationExternally) return@LaunchedEffect
        celebrationEvents.collect { event ->
            activeCelebration = event
            confettiTrigger += 1
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (state.viewMode) {
            MatchViewMode.SWIPE -> {
                SwipeModeContent(
                    state = state,
                    onSwipeDish = onSwipeDish,
                    onUndoLastSwipe = onUndoLastSwipe,
                    onOpenDetail = { dish, sharedKey ->
                        if (onOpenDishDetail != null) {
                            onOpenDishDetail(dish, sharedKey)
                        } else {
                            onOpenDetail(dish)
                        }
                    },
                    onSwitchToMatches = onSwitchToMatches,
                    onRequestReset = { showResetConfirmDialog = true },
                    onSelectTag = onSelectTag,
                    onToggleHideScheduled = onToggleHideScheduled,
                    onClearFilters = onClearFilters
                )
            }

            MatchViewMode.MATCHES -> {
                MatchesModeContent(
                    state = state,
                    nestedScrollConnection = nestedScrollConnection,
                    onOpenScheduleDialog = onOpenScheduleDialog,
                    onOpenDetail = { dish, sharedKey ->
                        if (onOpenDishDetail != null) {
                            onOpenDishDetail(dish, sharedKey)
                        } else {
                            onOpenDetail(dish)
                        }
                    },
                    onRequestReset = { showResetConfirmDialog = true },
                    onSwitchToSwipe = onSwitchToSwipe
                )
            }
        }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Neue Runde starten?") },
            text = {
                Text("Alle bisherigen Swipes und Treffer dieser Runde werden zurückgesetzt, damit ihr frisch starten könnt.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        onResetSession()
                    }
                ) {
                    Text("Neu starten")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    activeCelebration?.let { celebration ->
        MatchCelebrationDialog(
            event = celebration,
            confettiTrigger = confettiTrigger,
            onScheduleNow = {
                val dish = celebration.dish
                activeCelebration = null
                onOpenScheduleDialog(dish)
            },
            onContinueSwiping = {
                activeCelebration = null
            }
        )
    }

    state.dishToSchedule?.let { dish ->
        ScheduleDishBottomSheet(
            dish = dish,
            weekStart = state.selectedWeekStart,
            dayPlans = state.dayPlans,
            dishesById = state.dishesById,
            onPickSlot = { date, slotType, cookForTwoDays, multiplier, isLeftover ->
                onScheduleDishToSlot(dish.id, date, slotType, cookForTwoDays, multiplier, isLeftover)
            },
            onDismiss = onCloseScheduleDialog
        )
    }

    state.detailDish?.let { detailDish ->
        DishDetailBottomSheet(
            dish = detailDish,
            pantryKeys = state.pantryKeys,
            onToggleCraving = { onToggleDishCraving(detailDish.id) },
            onStartCooking = { factor ->
                cookingPortionMultiplier = factor
                onCloseDetail()
                onOpenCooking(detailDish)
            },
            onEditClick = {
                onCloseDetail()
                onEditDish(detailDish)
            },
            onScheduleClick = {
                onCloseDetail()
                onOpenScheduleDialog(detailDish)
            },
            onAddIngredientsToShoppingList = { factor ->
                onCloseDetail()
                onAddDishIngredientsToShoppingList(detailDish, factor)
            },
            onDismiss = onCloseDetail
        )
    }

    state.cookingDish?.let { dish ->
        CookingModeDialog(
            dish = dish,
            initialPortionMultiplier = cookingPortionMultiplier,
            onEditDish = {
                cookingPortionMultiplier = 1.0
                onCloseCooking()
                onEditDish(dish)
            },
            onDismiss = {
                cookingPortionMultiplier = 1.0
                onCloseCooking()
            }
        )
    }
}

@Composable
private fun SwipeModeContent(
    state: MatchUiState,
    onSwipeDish: (Dish, SwipeVote) -> Unit,
    onUndoLastSwipe: () -> Unit,
    onOpenDetail: (Dish, String) -> Unit,
    onSwitchToMatches: () -> Unit,
    onRequestReset: () -> Unit,
    onSelectTag: (String?) -> Unit,
    onToggleHideScheduled: () -> Unit,
    onClearFilters: () -> Unit
) {
    val showFilterRow = state.showFilters || state.selectedTag != null || state.hideScheduledDishes
    val topDish = state.swipeDeck.firstOrNull()
    val nextDish = state.swipeDeck.getOrNull(1)
    val isDark = LocalIsDarkTheme.current

    // Dynamic Palette accent glow behind the active swipe card, smoothly transitioning per card
    val rawCardAccent = rememberDishAccentColor(
        dishId = topDish?.id,
        imageBase64 = topDish?.imageBase64,
        fallbackColor = MaterialTheme.colorScheme.primary
    )
    val animatedCardGlow by animateColorAsState(
        targetValue = if (topDish != null) rawCardAccent else Color.Transparent,
        animationSpec = tween(durationMillis = 520),
        label = "SwipeCardPaletteGlow"
    )

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var cardWidthPx by remember { mutableIntStateOf(1) }
    var isAnimatingOut by remember(topDish?.id) { mutableStateOf(false) }
    // -1 = NOPE threshold crossed, 0 = neutral, +1 = LIKE threshold crossed
    var thresholdDirection by remember(topDish?.id) { mutableIntStateOf(0) }
    val offsetX = remember(topDish?.id) { Animatable(0f) }
    val offsetY = remember(topDish?.id) { Animatable(0f) }

    fun triggerVoteAnimation(dish: Dish, vote: SwipeVote) {
        if (isAnimatingOut) return
        isAnimatingOut = true
        scope.launch {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            val targetX = if (vote == SwipeVote.LIKE) {
                (cardWidthPx.coerceAtLeast(600) * 1.45f)
            } else {
                -(cardWidthPx.coerceAtLeast(600) * 1.45f)
            }
            offsetX.animateTo(targetX, animationSpec = tween(durationMillis = 220))
            onSwipeDish(dish, vote)
        }
    }

    val floatingBarBottom = LocalFloatingNavBarPadding.current
    val headerTopPadding = LocalFloatingHeaderPadding.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                if (topDish != null) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedCardGlow.copy(alpha = if (isDark) 0.30f else 0.24f),
                                animatedCardGlow.copy(alpha = if (isDark) 0.12f else 0.09f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.45f),
                            radius = size.width * 0.88f
                        ),
                        radius = size.width * 0.88f,
                        center = Offset(size.width * 0.5f, size.height * 0.45f)
                    )
                }
            }
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = headerTopPadding + 2.dp,
                bottom = 12.dp + floatingBarBottom
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedVisibility(visible = showFilterRow) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item {
                    PillFilterChip(
                        selected = state.selectedTag == null && !state.hideScheduledDishes,
                        onClick = onClearFilters,
                        label = "Alle"
                    )
                }
                items(QuickMatchTags) { tag ->
                    PillFilterChip(
                        selected = state.selectedTag.equals(tag, ignoreCase = true),
                        onClick = { onSelectTag(tag) },
                        label = tag
                    )
                }
                item {
                    PillFilterChip(
                        selected = state.hideScheduledDishes,
                        onClick = onToggleHideScheduled,
                        label = "Geplante ausblenden"
                    )
                }
            }
        }

        if (topDish == null) {
            SwipeEmptyState(
                matchCount = state.matchedDishes.size,
                hasActiveFilters = state.selectedTag != null || state.hideScheduledDishes,
                onClearFilters = onClearFilters,
                onSwitchToMatches = onSwitchToMatches,
                onRequestReset = onRequestReset,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
            val thresholdPx = (cardWidthPx * 0.30f).coerceAtLeast(120f)
            val swipeProgress = (offsetX.value / thresholdPx).coerceIn(-1.5f, 1.5f)
            val nextCardScale = 0.94f + 0.06f * abs(swipeProgress).coerceIn(0f, 1f)
            val nextCardAlpha = 0.72f + 0.28f * abs(swipeProgress).coerceIn(0f, 1f)

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onSizeChanged { size ->
                        if (size.width > 0) cardWidthPx = size.width
                    }
            ) {
                if (nextDish != null) {
                    key(nextDish.id) {
                        SwipeDishCard(
                            dish = nextDish,
                            swipeProgress = 0f,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = nextCardScale
                                    scaleY = nextCardScale
                                    alpha = nextCardAlpha
                                }
                        )
                    }
                }

                key(topDish.id) {
                    val rotationDeg = (offsetX.value / cardWidthPx.coerceAtLeast(1)) * 12f
                    val topDishHeroKey = "match-swipe-${topDish.id}"
                    SwipeDishCard(
                        dish = topDish,
                        swipeProgress = swipeProgress,
                        thresholdCrossed = thresholdDirection != 0,
                        sharedHeroKey = topDishHeroKey,
                        modifier = Modifier
                            .fillMaxSize()
                            .offset {
                                IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt())
                            }
                            .graphicsLayer {
                                rotationZ = rotationDeg.coerceIn(-12f, 12f)
                            }
                            .pointerInput(topDish.id) {
                                detectDragGestures(
                                    onDragEnd = {
                                        if (isAnimatingOut) return@detectDragGestures
                                        val currentX = offsetX.value
                                        when {
                                            currentX >= thresholdPx -> triggerVoteAnimation(topDish, SwipeVote.LIKE)
                                            currentX <= -thresholdPx -> triggerVoteAnimation(topDish, SwipeVote.PASS)
                                            else -> {
                                                thresholdDirection = 0
                                                scope.launch {
                                                    launch {
                                                        offsetX.animateTo(
                                                            0f,
                                                            spring(
                                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                stiffness = Spring.StiffnessMedium
                                                            )
                                                        )
                                                    }
                                                    launch {
                                                        offsetY.animateTo(
                                                            0f,
                                                            spring(
                                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                stiffness = Spring.StiffnessMedium
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        if (isAnimatingOut) return@detectDragGestures
                                        thresholdDirection = 0
                                        scope.launch {
                                            launch { offsetX.animateTo(0f, spring()) }
                                            launch { offsetY.animateTo(0f, spring()) }
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        if (isAnimatingOut) return@detectDragGestures
                                        change.consume()
                                        scope.launch {
                                            val newX = offsetX.value + dragAmount.x
                                            val newY = offsetY.value + dragAmount.y * 0.35f
                                            offsetX.snapTo(newX)
                                            offsetY.snapTo(newY)
                                            val newDirection = when {
                                                newX >= thresholdPx -> 1
                                                newX <= -thresholdPx -> -1
                                                else -> 0
                                            }
                                            if (newDirection != thresholdDirection) {
                                                if (newDirection != 0) {
                                                    // Crisp haptic "snap" impulse when crossing Like/Nope threshold
                                                    haptic.performHapticFeedback(
                                                        HapticFeedbackType.GestureThresholdActivate
                                                    )
                                                } else {
                                                    // Subtle release tick when returning inside threshold
                                                    haptic.performHapticFeedback(
                                                        HapticFeedbackType.SegmentFrequentTick
                                                    )
                                                }
                                                thresholdDirection = newDirection
                                            }
                                        }
                                    }
                                )
                            }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = onUndoLastSwipe,
                    enabled = state.canUndo && !isAnimatingOut,
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Rückgängig"
                    )
                }

                FilledIconButton(
                    onClick = { triggerVoteAnimation(topDish, SwipeVote.PASS) },
                    enabled = !isAnimatingOut,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = TerracottaPassColor,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Nein",
                        modifier = Modifier.size(30.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = { onOpenDetail(topDish, "match-swipe-${topDish.id}") },
                    enabled = !isAnimatingOut,
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Rezeptdetails"
                    )
                }

                FilledIconButton(
                    onClick = { triggerVoteAnimation(topDish, SwipeVote.LIKE) },
                    enabled = !isAnimatingOut,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = OliveLikeColor,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Lust!",
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwipeDishCard(
    dish: Dish,
    swipeProgress: Float,
    thresholdCrossed: Boolean = false,
    sharedHeroKey: String? = null,
    modifier: Modifier = Modifier
) {
    val likeAlpha = swipeProgress.coerceIn(0f, 1f)
    val passAlpha = (-swipeProgress).coerceIn(0f, 1f)
    val stampSnapScale by animateFloatAsState(
        targetValue = if (thresholdCrossed) 1.08f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "SwipeStampSnapScale"
    )

    val metaParts = buildList {
        dish.prepTimeMinutes?.takeIf { it > 0 }?.let { add("⏱ $it Min.") }
        dish.proteinGrams?.takeIf { it > 0 }?.let { add("$it g P") }
        add("Zuletzt: ${DateFormatting.relativeLastEaten(dish.lastEatenDate)}")
    }

    val hasPhoto = !dish.imageBase64.isNullOrBlank()
    val isDark = LocalIsDarkTheme.current
    val placeholderTheme = remember(dish.id, dish.tags, dish.fallbackCategory, dish.name, isDark) {
        if (!hasPhoto) resolveMatchPlaceholderTheme(dish, isDark) else null
    }
    val titleColor = if (hasPhoto) Color.White else placeholderTheme!!.titleColor
    val metaColor = if (hasPhoto) Color.White.copy(alpha = 0.88f) else placeholderTheme!!.metaColor

    Card(
        shape = RoundedCornerShape(28.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (hasPhoto) {
                DishHeroBanner(
                    imageBase64 = dish.imageBase64,
                    fallbackCategory = dish.fallbackCategory,
                    modifier = Modifier
                        .fillMaxSize()
                        .dishSharedHeroSource(
                            sharedKey = sharedHeroKey,
                            cornerRadius = 28.dp
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.48f to Color.Transparent,
                                0.78f to Color.Black.copy(alpha = 0.56f),
                                1.0f to Color.Black.copy(alpha = 0.86f)
                            )
                        )
                )
            } else {
                MatchCategoryPlaceholderBackdrop(
                    theme = placeholderTheme!!,
                    modifier = Modifier
                        .fillMaxSize()
                        .dishSharedHeroSource(
                            sharedKey = sharedHeroKey,
                            cornerRadius = 28.dp
                        )
                )
            }

            if (likeAlpha > 0.05f) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = OliveLikeColor.copy(alpha = 0.90f),
                    border = BorderStroke(2.dp, Color.White),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(24.dp)
                        .graphicsLayer {
                            rotationZ = -12f
                            alpha = likeAlpha
                            scaleX = stampSnapScale
                            scaleY = stampSnapScale
                        }
                ) {
                    Text(
                        text = "LUST!",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            if (passAlpha > 0.05f) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TerracottaPassColor.copy(alpha = 0.90f),
                    border = BorderStroke(2.dp, Color.White),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(24.dp)
                        .graphicsLayer {
                            rotationZ = 12f
                            alpha = passAlpha
                            scaleX = stampSnapScale
                            scaleY = stampSnapScale
                        }
                ) {
                    Text(
                        text = "NEIN",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = dish.name,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = metaColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (dish.tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        dish.tags.take(3).forEach { tag ->
                            PastelTagChip(tag = tag)
                        }
                    }
                }
            }
        }
    }
}

private data class MatchPlaceholderTheme(
    val gradientStart: Color,
    val gradientMid: Color,
    val gradientEnd: Color,
    val accentGlow: Color,
    val emblemContainer: Color,
    val iconTint: Color,
    val badgeContainer: Color,
    val badgeContent: Color,
    val titleColor: Color,
    val metaColor: Color,
    val categoryLabel: String,
    val icon: ImageVector
)

private fun resolveMatchPlaceholderTheme(dish: Dish, isDark: Boolean): MatchPlaceholderTheme {
    val primaryTag = dish.tags.firstOrNull()?.trim().orEmpty()
    val tagKey = primaryTag.lowercase(Locale.GERMAN)
    val explicitCategory = DishCategory.fromKey(dish.fallbackCategory)
    val category = if (explicitCategory != DishCategory.DEFAULT) {
        explicitCategory
    } else {
        DishCategory.inferFrom(dish.name, dish.tags)
    }

    val (label, icon, family) = when {
        "schnell" in tagKey -> Triple("Schnelle Küche", Icons.Rounded.Bolt, "amber")
        "high-protein" in tagKey || "protein" in tagKey -> Triple("High-Protein", Icons.Rounded.FitnessCenter, "slate")
        "vegetarisch" in tagKey || "vegan" in tagKey -> Triple(primaryTag, Icons.Rounded.Eco, "sage")
        "wochenende" in tagKey -> Triple("Wochenende", Icons.Rounded.Weekend, "berry")
        "grill" in tagKey || "bbq" in tagKey -> Triple("Vom Grill", Icons.Rounded.OutdoorGrill, "terracotta")
        "meal-prep" in tagKey || "prep" in tagKey -> Triple("Meal-Prep", Icons.Rounded.RiceBowl, "plum")
        "one-pot" in tagKey -> Triple("One-Pot", Icons.Rounded.SoupKitchen, "terracotta")
        "low-carb" in tagKey -> Triple("Low-Carb", Icons.Rounded.Eco, "teal")
        "frühstück" in tagKey || "fruehstueck" in tagKey -> Triple("Frühstück", Icons.Rounded.BakeryDining, "berry")
        category == DishCategory.PASTA -> Triple("Pasta", Icons.Rounded.DinnerDining, "amber")
        category == DishCategory.BOWL -> Triple("Bowl", Icons.Rounded.RiceBowl, "sage")
        category == DishCategory.CURRY -> Triple("Curry", Icons.Rounded.SoupKitchen, "saffron")
        category == DishCategory.SALAT -> Triple("Salat", Icons.Rounded.Eco, "teal")
        category == DishCategory.SUPPE -> Triple("Suppe & Eintopf", Icons.Rounded.RamenDining, "terracotta")
        category == DishCategory.PFANNE -> Triple("Pfannengericht", Icons.Rounded.LocalFireDepartment, "plum")
        category == DishCategory.FRUEHSTUECK -> Triple("Frühstück", Icons.Rounded.BakeryDining, "berry")
        primaryTag.isNotEmpty() -> Triple(primaryTag, Icons.Rounded.Restaurant, "olive")
        else -> Triple("Rezeptidee", Icons.Rounded.Restaurant, "olive")
    }

    return if (isDark) {
        when (family) {
            "amber" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFF3A291C),
                gradientMid = Color(0xFF2B1F16),
                gradientEnd = Color(0xFF1D1510),
                accentGlow = Color(0xFFE5A464),
                emblemContainer = Color(0xFF4D3624),
                iconTint = Color(0xFFFFD4A8),
                badgeContainer = Color(0x33FFFFFF),
                badgeContent = Color(0xFFF5E6D8),
                titleColor = Color(0xFFFFF7F0),
                metaColor = Color(0xFFEAD7C5),
                categoryLabel = label,
                icon = icon
            )
            "slate" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFF1E2D3D),
                gradientMid = Color(0xFF182431),
                gradientEnd = Color(0xFF121A24),
                accentGlow = Color(0xFF7CB4E8),
                emblemContainer = Color(0xFF293E54),
                iconTint = Color(0xFFC2E0FF),
                badgeContainer = Color(0x33FFFFFF),
                badgeContent = Color(0xFFDCEBFA),
                titleColor = Color(0xFFF3F8FF),
                metaColor = Color(0xFFC9DBEE),
                categoryLabel = label,
                icon = icon
            )
            "sage" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFF213325),
                gradientMid = Color(0xFF1A281D),
                gradientEnd = Color(0xFF121C15),
                accentGlow = Color(0xFF8CC495),
                emblemContainer = Color(0xFF2C4531),
                iconTint = Color(0xFFC8EBC9),
                badgeContainer = Color(0x33FFFFFF),
                badgeContent = Color(0xFFDCF0DD),
                titleColor = Color(0xFFF3FAF4),
                metaColor = Color(0xFFCBE0CD),
                categoryLabel = label,
                icon = icon
            )
            "teal" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFF173330),
                gradientMid = Color(0xFF122826),
                gradientEnd = Color(0xFF0D1C1B),
                accentGlow = Color(0xFF70C9BE),
                emblemContainer = Color(0xFF204743),
                iconTint = Color(0xFFB5EDE6),
                badgeContainer = Color(0x33FFFFFF),
                badgeContent = Color(0xFFD7F2EF),
                titleColor = Color(0xFFF0FAF9),
                metaColor = Color(0xFFC0E2DE),
                categoryLabel = label,
                icon = icon
            )
            "berry" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFF3A2230),
                gradientMid = Color(0xFF2B1924),
                gradientEnd = Color(0xFF1E1219),
                accentGlow = Color(0xFFE08FB8),
                emblemContainer = Color(0xFF4F2E41),
                iconTint = Color(0xFFFFC9E3),
                badgeContainer = Color(0x33FFFFFF),
                badgeContent = Color(0xFFF7DCE9),
                titleColor = Color(0xFFFFF4F9),
                metaColor = Color(0xFFEACCDD),
                categoryLabel = label,
                icon = icon
            )
            "terracotta" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFF3D221E),
                gradientMid = Color(0xFF2E1A17),
                gradientEnd = Color(0xFF201210),
                accentGlow = Color(0xFFE38B78),
                emblemContainer = Color(0xFF542F29),
                iconTint = Color(0xFFFFC7BC),
                badgeContainer = Color(0x33FFFFFF),
                badgeContent = Color(0xFFF7DFDA),
                titleColor = Color(0xFFFFF5F3),
                metaColor = Color(0xFFEBD0CA),
                categoryLabel = label,
                icon = icon
            )
            "saffron" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFF3B2E17),
                gradientMid = Color(0xFF2C2211),
                gradientEnd = Color(0xFF1E170C),
                accentGlow = Color(0xFFE6BE67),
                emblemContainer = Color(0xFF523F1F),
                iconTint = Color(0xFFFFE2A8),
                badgeContainer = Color(0x33FFFFFF),
                badgeContent = Color(0xFFF7EBD2),
                titleColor = Color(0xFFFFFBF2),
                metaColor = Color(0xFFEADCC2),
                categoryLabel = label,
                icon = icon
            )
            "plum" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFF2D243E),
                gradientMid = Color(0xFF221B2F),
                gradientEnd = Color(0xFF171221),
                accentGlow = Color(0xFFB39CE8),
                emblemContainer = Color(0xFF3E3257),
                iconTint = Color(0xFFDDD1FF),
                badgeContainer = Color(0x33FFFFFF),
                badgeContent = Color(0xFFE8E1F7),
                titleColor = Color(0xFFF8F5FF),
                metaColor = Color(0xFFD5CCE8),
                categoryLabel = label,
                icon = icon
            )
            else -> MatchPlaceholderTheme(
                gradientStart = Color(0xFF2B3124),
                gradientMid = Color(0xFF21261C),
                gradientEnd = Color(0xFF171A13),
                accentGlow = Color(0xFFA9BD8E),
                emblemContainer = Color(0xFF3B4331),
                iconTint = Color(0xFFDCE8C8),
                badgeContainer = Color(0x33FFFFFF),
                badgeContent = Color(0xFFE6EED9),
                titleColor = Color(0xFFF8FAF4),
                metaColor = Color(0xFFD3DEC4),
                categoryLabel = label,
                icon = icon
            )
        }
    } else {
        when (family) {
            "amber" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFFFFF1E2),
                gradientMid = Color(0xFFF9E0C7),
                gradientEnd = Color(0xFFEFCEAE),
                accentGlow = Color(0xFFD48844),
                emblemContainer = Color(0xFFFFFAF5),
                iconTint = Color(0xFF8C4911),
                badgeContainer = Color(0x52FFFFFF),
                badgeContent = Color(0xFF5F3412),
                titleColor = Color(0xFF2D1909),
                metaColor = Color(0xFF5A371A),
                categoryLabel = label,
                icon = icon
            )
            "slate" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFFEAF3FC),
                gradientMid = Color(0xFFD5E6F7),
                gradientEnd = Color(0xFFC0D8F0),
                accentGlow = Color(0xFF4B83BA),
                emblemContainer = Color(0xFFF7FBFF),
                iconTint = Color(0xFF1B4B7A),
                badgeContainer = Color(0x52FFFFFF),
                badgeContent = Color(0xFF203E5E),
                titleColor = Color(0xFF102438),
                metaColor = Color(0xFF2C4A68),
                categoryLabel = label,
                icon = icon
            )
            "sage" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFFEDF6EA),
                gradientMid = Color(0xFFD9EBD4),
                gradientEnd = Color(0xFFC5DFBE),
                accentGlow = Color(0xFF578C5B),
                emblemContainer = Color(0xFFF7FCF6),
                iconTint = Color(0xFF285C2D),
                badgeContainer = Color(0x52FFFFFF),
                badgeContent = Color(0xFF244928),
                titleColor = Color(0xFF132A16),
                metaColor = Color(0xFF2F5133),
                categoryLabel = label,
                icon = icon
            )
            "teal" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFFE7F6F4),
                gradientMid = Color(0xFFD0EBE7),
                gradientEnd = Color(0xFFB8DFDA),
                accentGlow = Color(0xFF3A8F86),
                emblemContainer = Color(0xFFF5FCFB),
                iconTint = Color(0xFF155C55),
                badgeContainer = Color(0x52FFFFFF),
                badgeContent = Color(0xFF194B46),
                titleColor = Color(0xFF0E2B28),
                metaColor = Color(0xFF27524D),
                categoryLabel = label,
                icon = icon
            )
            "berry" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFFFCEEF5),
                gradientMid = Color(0xFFF4DCE8),
                gradientEnd = Color(0xFFEAC8DA),
                accentGlow = Color(0xFFB85C8A),
                emblemContainer = Color(0xFFFFF8FB),
                iconTint = Color(0xFF7D2853),
                badgeContainer = Color(0x52FFFFFF),
                badgeContent = Color(0xFF5C2340),
                titleColor = Color(0xFF301122),
                metaColor = Color(0xFF5E2B46),
                categoryLabel = label,
                icon = icon
            )
            "terracotta" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFFFDEEEB),
                gradientMid = Color(0xFFF6DAD4),
                gradientEnd = Color(0xFFEDC5BC),
                accentGlow = Color(0xFFC46452),
                emblemContainer = Color(0xFFFFF9F7),
                iconTint = Color(0xFF8A3022),
                badgeContainer = Color(0x52FFFFFF),
                badgeContent = Color(0xFF63271E),
                titleColor = Color(0xFF33140F),
                metaColor = Color(0xFF612F27),
                categoryLabel = label,
                icon = icon
            )
            "saffron" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFFFFF6E0),
                gradientMid = Color(0xFFF7E7BE),
                gradientEnd = Color(0xFFEDD69D),
                accentGlow = Color(0xFFC79634),
                emblemContainer = Color(0xFFFFFCF5),
                iconTint = Color(0xFF7D5308),
                badgeContainer = Color(0x52FFFFFF),
                badgeContent = Color(0xFF593E0D),
                titleColor = Color(0xFF2E2006),
                metaColor = Color(0xFF594218),
                categoryLabel = label,
                icon = icon
            )
            "plum" -> MatchPlaceholderTheme(
                gradientStart = Color(0xFFF2EEFA),
                gradientMid = Color(0xFFE3DAF5),
                gradientEnd = Color(0xFFD3C6ED),
                accentGlow = Color(0xFF7A61B8),
                emblemContainer = Color(0xFFFAF8FF),
                iconTint = Color(0xFF4B3480),
                badgeContainer = Color(0x52FFFFFF),
                badgeContent = Color(0xFF3B2B61),
                titleColor = Color(0xFF1F1636),
                metaColor = Color(0xFF423466),
                categoryLabel = label,
                icon = icon
            )
            else -> MatchPlaceholderTheme(
                gradientStart = Color(0xFFF1F4EA),
                gradientMid = Color(0xFFE2E8D6),
                gradientEnd = Color(0xFFD2DBC2),
                accentGlow = Color(0xFF75875A),
                emblemContainer = Color(0xFFFAFCF7),
                iconTint = Color(0xFF44542F),
                badgeContainer = Color(0x52FFFFFF),
                badgeContent = Color(0xFF3A462A),
                titleColor = Color(0xFF1F2616),
                metaColor = Color(0xFF455235),
                categoryLabel = label,
                icon = icon
            )
        }
    }
}

@Composable
private fun MatchCategoryPlaceholderBackdrop(
    theme: MatchPlaceholderTheme,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                brush = Brush.verticalGradient(
                    0.0f to theme.gradientStart,
                    0.55f to theme.gradientMid,
                    1.0f to theme.gradientEnd
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            theme.accentGlow.copy(alpha = 0.28f),
                            theme.accentGlow.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.38f),
                        radius = size.minDimension * 0.52f
                    ),
                    radius = size.minDimension * 0.52f,
                    center = Offset(size.width * 0.5f, size.height * 0.38f)
                )
            }
    ) {
        // Subtle top row: category pill & quiet "Noch ohne Foto" indicator
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = theme.badgeContainer
            ) {
                Text(
                    text = theme.categoryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = theme.badgeContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = theme.badgeContainer
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HideImage,
                        contentDescription = null,
                        tint = theme.badgeContent.copy(alpha = 0.8f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Noch ohne Foto",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.badgeContent.copy(alpha = 0.88f)
                    )
                }
            }
        }

        // Centered calm category emblem positioned in the upper-middle stage
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-40).dp)
        ) {
            Surface(
                shape = CircleShape,
                color = theme.emblemContainer,
                shadowElevation = 2.dp,
                border = BorderStroke(1.5.dp, theme.accentGlow.copy(alpha = 0.32f)),
                modifier = Modifier.size(104.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = theme.icon,
                        contentDescription = theme.categoryLabel,
                        tint = theme.iconTint,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SwipeEmptyState(
    matchCount: Int,
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit,
    onSwitchToMatches: () -> Unit,
    onRequestReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.RestaurantMenu,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Alles durchgesehen!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (hasActiveFilters) {
                "Keine weiteren Gerichte für den aktuellen Filter."
            } else {
                "Du hast alle Gerichte in dieser Runde bewertet."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        if (hasActiveFilters) {
            FilledTonalButton(onClick = onClearFilters) {
                Text("Filter zurücksetzen")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Button(onClick = onSwitchToMatches) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Matches ansehen ($matchCount)")
        }

        Spacer(modifier = Modifier.height(8.dp))

        FilledTonalButton(onClick = onRequestReset) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Neue Runde starten")
        }
    }
}

@Composable
private fun MatchesModeContent(
    state: MatchUiState,
    nestedScrollConnection: NestedScrollConnection? = null,
    onOpenScheduleDialog: (Dish) -> Unit,
    onOpenDetail: (Dish, String) -> Unit,
    onRequestReset: () -> Unit,
    onSwitchToSwipe: () -> Unit
) {
    var waitingExpanded by remember { mutableStateOf(false) }
    val floatingBarBottom = LocalFloatingNavBarPadding.current
    val headerTopPadding = LocalFloatingHeaderPadding.current

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp + headerTopPadding,
            bottom = 24.dp + floatingBarBottom
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (nestedScrollConnection != null) {
                    Modifier.nestedScroll(nestedScrollConnection)
                } else {
                    Modifier
                }
            )
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Eure Treffer diese Runde",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${state.matchedDishes.size} gemeinsame Favoriten",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = onRequestReset) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Neue Runde")
                }
            }
        }

        if (state.matchedDishes.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Noch keine gemeinsamen Treffer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Swipt beide auf „Lust!“, um hier gemeinsame Gerichte zum Einplanen zu sammeln.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        FilledTonalButton(onClick = onSwitchToSwipe) {
                            Text("Jetzt swipen")
                        }
                    }
                }
            }
        } else {
            items(state.matchedDishes, key = { it.id }) { dish ->
                val matchInitials = state.votesByUid.entries
                    .filter { (_, votes) -> votes[dish.id] == SwipeVote.LIKE }
                    .mapNotNull { (uid, _) -> state.participantInitials[uid] }
                val sharedHeroKey = "match-list-${dish.id}"
                MatchedDishCard(
                    dish = dish,
                    sharedHeroKey = sharedHeroKey,
                    matchInitials = matchInitials,
                    onScheduleClick = { onOpenScheduleDialog(dish) },
                    onDetailClick = { onOpenDetail(dish, sharedHeroKey) }
                )
            }
        }

        if (state.waitingForPartnerDishes.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { waitingExpanded = !waitingExpanded }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HourglassEmpty,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Warten auf Partner (${state.waitingForPartnerDishes.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = if (waitingExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null
                        )
                    }
                }
            }

            if (waitingExpanded) {
                items(state.waitingForPartnerDishes, key = { "waiting_${it.id}" }) { dish ->
                    val waitingHeroKey = "match-waiting-${dish.id}"
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenDetail(dish, waitingHeroKey) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DishThumbnail(
                                imageBase64 = dish.imageBase64,
                                fallbackCategory = dish.fallbackCategory,
                                size = 48.dp,
                                cornerRadius = 12.dp,
                                modifier = Modifier.dishSharedHeroSource(
                                    sharedKey = waitingHeroKey,
                                    cornerRadius = 12.dp
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dish.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = DateFormatting.relativeLastEaten(dish.lastEatenDate),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchedDishCard(
    dish: Dish,
    sharedHeroKey: String,
    matchInitials: List<String>,
    onScheduleClick: () -> Unit,
    onDetailClick: () -> Unit
) {
    val metaParts = buildList {
        dish.prepTimeMinutes?.takeIf { it > 0 }?.let { add("⏱ $it Min.") }
        dish.proteinGrams?.takeIf { it > 0 }?.let { add("$it g P") }
        add(DateFormatting.relativeLastEaten(dish.lastEatenDate))
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onDetailClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DishThumbnail(
                imageBase64 = dish.imageBase64,
                fallbackCategory = dish.fallbackCategory,
                size = 64.dp,
                cornerRadius = 16.dp,
                modifier = Modifier.dishSharedHeroSource(
                    sharedKey = sharedHeroKey,
                    cornerRadius = 16.dp
                )
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CravingMatchBadge(initials = matchInitials)
                Text(
                    text = dish.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onScheduleClick,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Einplanen")
            }
        }
    }
}

@Composable
private fun MatchCelebrationDialog(
    event: MatchCelebrationEvent,
    confettiTrigger: Int,
    onScheduleNow: () -> Unit,
    onContinueSwiping: () -> Unit
) {
    Dialog(onDismissRequest = onContinueSwiping) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CravingMatchBadge(initials = event.participantInitials)

                    Text(
                        text = "Es ist ein Match!",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(20.dp))
                    ) {
                        DishHeroBanner(
                            imageBase64 = event.dish.imageBase64,
                            fallbackCategory = event.dish.fallbackCategory,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Text(
                        text = event.dish.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Button(
                        onClick = onScheduleNow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Direkt einplanen")
                    }

                    TextButton(
                        onClick = onContinueSwiping,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Weiter swipen")
                    }
                }
            }

            CelebrationConfettiOverlay(
                triggerCount = confettiTrigger,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}
