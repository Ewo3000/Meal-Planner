package com.mealplanner.app.ui.navigation

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import java.time.LocalDateTime
import java.util.Locale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealplanner.app.IncomingNavigationRequest
import com.mealplanner.app.di.AppContainer
import com.mealplanner.app.domain.model.ChefStage
import com.mealplanner.app.domain.model.ChefStatFields
import com.mealplanner.app.domain.model.ChefXpRewards
import com.mealplanner.app.ui.common.LocalActiveHeroKey
import com.mealplanner.app.ui.common.LocalSharedTransitionScope
import com.mealplanner.app.ui.common.collapsingHeader
import com.mealplanner.app.ui.cooking.LocalOnCookingSessionCompleted
import com.mealplanner.app.ui.profile.ChefCelebrationOverlay
import com.mealplanner.app.ui.profile.ChefMiniAvatar
import com.mealplanner.app.ui.profile.ChefProfileBottomSheet
import com.mealplanner.app.ui.profile.ChefProfileViewModel
import com.mealplanner.app.ui.profile.ChefRewardEvent
import com.mealplanner.app.ui.profile.XpGainFloatingPill
import com.mealplanner.app.ui.dishes.DishDetailOverlay
import com.mealplanner.app.ui.dishes.DishesScreen
import com.mealplanner.app.ui.dishes.DishesViewModel
import com.mealplanner.app.ui.match.MatchCelebrationEvent
import com.mealplanner.app.ui.match.MatchCelebrationFullscreenOverlay
import com.mealplanner.app.ui.match.MatchScreen
import com.mealplanner.app.ui.match.MatchViewMode
import com.mealplanner.app.ui.match.MatchViewModel
import com.mealplanner.app.ui.planner.PlannerEvent
import com.mealplanner.app.ui.planner.PlannerScreen
import com.mealplanner.app.ui.planner.PlannerViewModel
import com.mealplanner.app.ui.planner.PlannerViewMode
import com.mealplanner.app.ui.settings.SettingsScreen
import com.mealplanner.app.ui.settings.SettingsViewModel
import com.mealplanner.app.ui.shopping.ShoppingEvent
import com.mealplanner.app.ui.shopping.ShoppingScreen
import com.mealplanner.app.ui.shopping.ShoppingViewMode
import com.mealplanner.app.ui.shopping.ShoppingViewModel
import com.mealplanner.app.ui.theme.AmbientThemeGlowBackground
import com.mealplanner.app.ui.theme.LocalIsDarkTheme
import com.mealplanner.app.ui.theme.resolveGlassNavBarStyle
import com.mealplanner.app.ui.theme.topAlphaFadeMask
import com.mealplanner.app.domain.model.AppUpdateUiState
import com.mealplanner.app.ui.update.AppUpdateViewModel
import com.mealplanner.app.ui.update.UpdateAvailableBanner
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

private enum class DishDetailSource {
    PLANNER,
    DISHES,
    MATCH
}

private data class ActiveDishDetail(
    val dishId: String,
    val sharedElementKey: String,
    val source: DishDetailSource,
    val sessionId: Long = System.nanoTime()
)

val LocalFloatingNavBarPadding = compositionLocalOf { 0.dp }
val LocalFloatingHeaderPadding = compositionLocalOf { 0.dp }

enum class AppDestination(
    val title: String,
    val navLabel: String,
    val icon: ImageVector?
) {
    PLANNER("Wochenplan", "Planer", Icons.Rounded.CalendarMonth),
    SHOPPING("Einkaufsliste", "Einkauf", Icons.Rounded.ShoppingCart),
    MATCH("Match", "Match", Icons.Rounded.Favorite),
    DISHES("Gerichte", "Gerichte", Icons.Rounded.RestaurantMenu),
    SETTINGS("Einstellungen", "Einstellungen", null)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MealPlannerApp(
    container: AppContainer,
    incomingNavigationRequest: IncomingNavigationRequest? = null,
    onConsumeNavigationRequest: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.PLANNER) }
    LaunchedEffect(currentDestination) {
        if (currentDestination == AppDestination.PLANNER || currentDestination == AppDestination.SHOPPING) {
            container.mealRepository.processPastMealConsumption()
        }
    }
    var lastPrimaryTab by rememberSaveable { mutableStateOf(AppDestination.PLANNER) }
    var focusShoppingManualTrigger by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    val plannerViewModel: PlannerViewModel = viewModel(
        factory = PlannerViewModel.factory(container)
    )
    val shoppingViewModel: ShoppingViewModel = viewModel(
        factory = ShoppingViewModel.factory(container)
    )
    val matchViewModel: MatchViewModel = viewModel(
        factory = MatchViewModel.factory(container)
    )
    val dishesViewModel: DishesViewModel = viewModel(
        factory = DishesViewModel.factory(container)
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(container)
    )
    val appUpdateViewModel: AppUpdateViewModel = viewModel(
        factory = AppUpdateViewModel.factory(container)
    )
    val chefProfileViewModel: ChefProfileViewModel = viewModel(
        factory = ChefProfileViewModel.factory(container)
    )

    val plannerState by plannerViewModel.uiState.collectAsStateWithLifecycle()
    val shoppingState by shoppingViewModel.uiState.collectAsStateWithLifecycle()
    val matchState by matchViewModel.uiState.collectAsStateWithLifecycle()
    val dishesState by dishesViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
    val chefProfileState by chefProfileViewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, appUpdateViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                appUpdateViewModel.checkForUpdatesOnAppStart()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(incomingNavigationRequest?.id) {
        val req = incomingNavigationRequest ?: return@LaunchedEffect
        req.targetTab?.let { tab ->
            currentDestination = tab
            if (tab != AppDestination.SETTINGS) {
                lastPrimaryTab = tab
            }
            if (tab == AppDestination.MATCH) {
                matchViewModel.setViewMode(MatchViewMode.SWIPE)
            }
        }
        if (req.focusShoppingManualInput) {
            currentDestination = AppDestination.SHOPPING
            lastPrimaryTab = AppDestination.SHOPPING
            focusShoppingManualTrigger += 1
        }
        if (req.sharedRecipeJson != null) {
            currentDestination = AppDestination.DISHES
            lastPrimaryTab = AppDestination.DISHES
            dishesViewModel.openImportFromJson(req.sharedRecipeJson)
        } else if (req.sharedRecipeUrl != null || req.sharedRecipeText != null) {
            currentDestination = AppDestination.DISHES
            lastPrimaryTab = AppDestination.DISHES
            dishesViewModel.openImportFromShare(
                url = req.sharedRecipeUrl,
                text = req.sharedRecipeText
            )
        }
        onConsumeNavigationRequest(req.id)
    }

    LaunchedEffect(plannerViewModel) {
        plannerViewModel.events.collect { event ->
            when (event) {
                is PlannerEvent.SwapCompleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Rückgängig",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        plannerViewModel.undoSwap(
                            firstPlan = event.previousFirstPlan,
                            secondPlan = event.previousSecondPlan
                        )
                    }
                }
                is PlannerEvent.SlotCleared -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Rückgängig",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        plannerViewModel.undoSlotClear(event.previousPlan)
                    }
                }
                is PlannerEvent.Message -> {
                    snackbarHostState.showSnackbar(
                        message = event.text,
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    LaunchedEffect(shoppingViewModel) {
        shoppingViewModel.events.collect { event ->
            when (event) {
                is ShoppingEvent.Cleared -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Rückgängig",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        shoppingViewModel.undoClearChecked(
                            weekStart = event.weekStart,
                            previousCheckedKeys = event.previousCheckedKeys,
                            previousManualItems = event.previousManualItems
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(settingsViewModel) {
        settingsViewModel.messages.collect { text ->
            snackbarHostState.showSnackbar(message = text, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(dishesViewModel) {
        dishesViewModel.events.collect { event ->
            when (event) {
                is com.mealplanner.app.ui.dishes.DishesEvent.IngredientsAddedToShoppingList -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Rückgängig",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        dishesViewModel.undoAddDishIngredients(
                            weekStart = event.weekStart,
                            previousCheckedKeys = event.previousCheckedKeys,
                            previousManualItems = event.previousManualItems
                        )
                    }
                }
            }
        }
    }

    if (currentDestination == AppDestination.SETTINGS) {
        BackHandler {
            currentDestination = lastPrimaryTab
        }
    }

    val headerContentColor = MaterialTheme.colorScheme.onBackground
    val currentUser by container.authRepository.currentUser.collectAsStateWithLifecycle(
        initialValue = container.authRepository.getCurrentUserSnapshot()
    )
    val myChefProfile = chefProfileState.myProfile
    val partnerChefProfile = chefProfileState.partnerProfile
    val myChefProgression = chefProfileState.progression

    var showChefProfileSheet by remember { mutableStateOf(false) }
    var xpPulseTrigger by remember { mutableIntStateOf(0) }
    var lastXpGainDelta by remember { mutableIntStateOf(0) }
    var activeLevelUpEvent by remember { mutableStateOf<ChefRewardEvent.LevelUp?>(null) }
    var activeDetail by remember { mutableStateOf<ActiveDishDetail?>(null) }
    var lastShownDetail by remember { mutableStateOf<ActiveDishDetail?>(null) }
    var submittedShoppingSessionId by remember { mutableStateOf(-1L) }
    if (activeDetail != null) {
        lastShownDetail = activeDetail
    }
    var activeMatchCelebration by remember { mutableStateOf<MatchCelebrationEvent?>(null) }
    var lastShownMatchCelebration by remember { mutableStateOf<MatchCelebrationEvent?>(null) }
    if (activeMatchCelebration != null) {
        lastShownMatchCelebration = activeMatchCelebration
    }
    var matchConfettiTrigger by remember { mutableIntStateOf(0) }
    val appScope = rememberCoroutineScope()
    val hazeState = rememberHazeState()

    val partnerChefStage = remember(partnerChefProfile, myChefProfile) {
        partnerChefProfile?.let {
            container.chefProgressionUseCase.evaluate(it, myChefProfile).stage
        } ?: ChefStage.STAGE_1
    }

    LaunchedEffect(matchViewModel) {
        matchViewModel.celebrationEvents.collect { event ->
            activeMatchCelebration = event
            matchConfettiTrigger += 1
        }
    }

    BackHandler(enabled = activeDetail != null) {
        activeDetail = null
    }

    LaunchedEffect(chefProfileViewModel) {
        chefProfileViewModel.rewardEvents.collect { event ->
            when (event) {
                is ChefRewardEvent.XpGained -> {
                    lastXpGainDelta = event.delta
                    xpPulseTrigger += 1
                }
                is ChefRewardEvent.LevelUp -> {
                    activeLevelUpEvent = event
                }
            }
        }
    }
    val plannerGreeting = remember(currentUser?.displayName, currentUser?.email, currentDestination) {
        if (currentDestination == AppDestination.PLANNER) {
            buildPersonalGreeting(
                displayName = currentUser?.displayName,
                email = currentUser?.email,
                now = LocalDateTime.now()
            )
        } else {
            null
        }
    }

    var coloredHeaderHeightPx by remember { mutableIntStateOf(0) }

    val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val floatingNavBarBottomClearance = if (currentDestination != AppDestination.SETTINGS) {
        navBarInsetBottom + 80.dp
    } else {
        0.dp
    }

    val density = LocalDensity.current
    val statusBarHeightDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val statusBarHeightPx = with(density) { statusBarHeightDp.toPx() }
    val floatingHeaderTopClearance = statusBarHeightDp + if (coloredHeaderHeightPx > 0) {
        with(density) { coloredHeaderHeightPx.toDp() }
    } else {
        64.dp
    }

    val usesInlineHeader = currentDestination == AppDestination.DISHES ||
        currentDestination == AppDestination.PLANNER ||
        currentDestination == AppDestination.SHOPPING
    val showUpdateBanner = currentDestination != AppDestination.SETTINGS && (
        updateState is AppUpdateUiState.Available ||
            updateState is AppUpdateUiState.Downloading ||
            updateState is AppUpdateUiState.ReadyToInstall ||
            (updateState is AppUpdateUiState.Error &&
                (updateState as AppUpdateUiState.Error).info != null)
        )

    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalSharedTransitionScope provides this,
            LocalActiveHeroKey provides activeDetail?.sharedElementKey
        ) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Backdrop content captured by Haze for true live glassmorphism behind FloatingBottomNavigationBar
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
        ) {
            AmbientThemeGlowBackground(
                enabled = settingsState.preferences.ambientGlowEnabled,
                modifier = Modifier.fillMaxSize()
            )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = floatingNavBarBottomClearance)
            )
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            // Ebene 2: Scrollender Inhalt füllt den gesamten Screen (inkl. Statusbar & Header) mit sanfter Alpha-Ausblendung oben
            val fadeStartPx = (statusBarHeightPx + coloredHeaderHeightPx - with(density) { 12.dp.toPx() })
                .coerceAtLeast(0f)
            val fadeEndPx = statusBarHeightPx + coloredHeaderHeightPx + with(density) { 4.dp.toPx() }
            AnimatedContent(
                targetState = currentDestination,
                label = "AppDestinationTransition",
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (usesInlineHeader) {
                            Modifier
                        } else {
                            Modifier.topAlphaFadeMask(
                                fadeStartPx = fadeStartPx,
                                fadeEndPx = fadeEndPx
                            )
                        }
                    )
            ) { destination ->
                CompositionLocalProvider(
                    LocalFloatingNavBarPadding provides floatingNavBarBottomClearance,
                    LocalFloatingHeaderPadding provides floatingHeaderTopClearance,
                    LocalOnCookingSessionCompleted provides {
                        appScope.launch {
                            container.mealRepository.awardChefProgress(
                                xpDelta = ChefXpRewards.COOKING_SESSION_COMPLETED,
                                statField = ChefStatFields.COOKING_SESSIONS_COMPLETED
                            )
                        }
                    }
                ) {
                    when (destination) {
                        AppDestination.PLANNER -> {
                            val filteredDishes = remember(
                                plannerState.dishes,
                                plannerState.smartAddQuery,
                                plannerState.smartAddSelectedTags,
                                plannerState.smartAddSortOrder
                            ) {
                                plannerViewModel.filteredSmartAddDishes(plannerState)
                            }
                            PlannerScreen(
                                state = plannerState,
                                filteredSmartAddDishes = filteredDishes,
                                headerContent = {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 44.dp)
                                                .padding(top = 8.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = AppDestination.PLANNER.title,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = headerContentColor
                                                )
                                                if (!plannerGreeting.isNullOrBlank()) {
                                                    Text(
                                                        text = plannerGreeting,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    lastPrimaryTab = AppDestination.PLANNER
                                                    currentDestination = AppDestination.SETTINGS
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Settings,
                                                    contentDescription = "Einstellungen",
                                                    tint = headerContentColor
                                                )
                                            }
                                            ChefMiniAvatar(
                                                displayName = myChefProfile.displayName,
                                                email = myChefProfile.email,
                                                stage = myChefProgression.stage,
                                                level = myChefProgression.level,
                                                progress = myChefProgression.levelProgress,
                                                size = 42.dp,
                                                pulseTrigger = xpPulseTrigger,
                                                onClick = { showChefProfileSheet = true }
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        HeaderSegmentedToggle(
                                            firstLabel = "Woche",
                                            secondLabel = "Tag",
                                            isFirstSelected = plannerState.viewMode == PlannerViewMode.WEEK,
                                            onSelectFirst = { plannerViewModel.setViewMode(PlannerViewMode.WEEK) },
                                            onSelectSecond = { plannerViewModel.setViewMode(PlannerViewMode.DAY) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        AnimatedVisibility(visible = showUpdateBanner) {
                                            UpdateAvailableBanner(
                                                updateState = updateState,
                                                onStartUpdate = { appUpdateViewModel.startUpdate(context) },
                                                onOpenUnknownSourcesSettings = {
                                                    appUpdateViewModel.openUnknownSourcesSettings(context)
                                                },
                                                onDismiss = appUpdateViewModel::dismissBanner,
                                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                            )
                                        }
                                    }
                                },
                                onPreviousWeek = plannerViewModel::previousWeek,
                                onNextWeek = plannerViewModel::nextWeek,
                                onJumpToToday = plannerViewModel::jumpToToday,
                                onSelectDayIndex = plannerViewModel::selectDayIndex,
                                onToggleSlotAccordion = plannerViewModel::toggleSlotAccordion,
                                onDaySwapTap = plannerViewModel::onDaySwapTap,
                                onCancelSwap = plannerViewModel::cancelSwap,
                                onOpenSmartAdd = plannerViewModel::openSmartAdd,
                                onCloseSmartAdd = plannerViewModel::closeSmartAdd,
                                onSmartAddQueryChange = plannerViewModel::updateSmartAddQuery,
                                onSmartAddToggleTag = plannerViewModel::toggleSmartAddTag,
                                onSmartAddToggleSort = plannerViewModel::toggleSmartAddSortOrder,
                                onSmartAddPortionMultiplierChange = plannerViewModel::setSmartAddPortionMultiplier,
                                onToggleDishCraving = { dish -> plannerViewModel.toggleDishCraving(dish.id) },
                                onAddDishIngredientsToShoppingList = dishesViewModel::addDishIngredientsToShoppingList,
                                onAssignDish = { dish, cookForTwoDays, multiplier, isLeftover ->
                                    plannerViewModel.assignDishToActiveSlot(
                                        dishId = dish.id,
                                        cookForTwoDays = cookForTwoDays,
                                        portionMultiplier = multiplier,
                                        isLeftover = isLeftover
                                    )
                                },
                                onCreateAndAssignDish = plannerViewModel::createAndAssignDishToActiveSlot,
                                onClearSlot = plannerViewModel::clearSlot,
                                onUpdateSlotPortionMultiplier = plannerViewModel::updateSlotPortionMultiplier,
                                onOpenMagicWeek = plannerViewModel::openMagicWeek,
                                onCloseMagicWeek = plannerViewModel::closeMagicWeek,
                                onToggleMagicIncludeLeftovers = plannerViewModel::toggleMagicIncludeLeftovers,
                                onToggleMagicWeekTag = plannerViewModel::toggleMagicWeekTag,
                                onRerollMagicSlot = plannerViewModel::rerollMagicSlot,
                                onRerollAllMagicWeek = plannerViewModel::rerollAllMagicWeek,
                                onApplyMagicWeek = plannerViewModel::applyMagicWeek,
                                onCopyToNextWeek = plannerViewModel::copyToNextWeek,
                                onCopyFromPreviousWeek = plannerViewModel::copyFromPreviousWeek,
                                onStartCooking = plannerViewModel::openCooking,
                                onCloseCooking = plannerViewModel::closeCooking,
                                onOpenEditDish = plannerViewModel::openEditDish,
                                onCloseEditDish = plannerViewModel::closeEditDish,
                                onSaveEditedDish = plannerViewModel::saveEditedDish,
                                onDeleteEditedDish = plannerViewModel::deleteEditedDish,
                                onOpenDishDetail = { dish, sharedKey ->
                                    activeDetail = ActiveDishDetail(
                                        dishId = dish.id,
                                        sharedElementKey = sharedKey,
                                        source = DishDetailSource.PLANNER
                                    )
                                }
                            )
                        }

                        AppDestination.SHOPPING -> ShoppingScreen(
                            state = shoppingState,
                            headerContent = {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 44.dp)
                                            .padding(top = 8.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = AppDestination.SHOPPING.title,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = headerContentColor,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                lastPrimaryTab = AppDestination.SHOPPING
                                                currentDestination = AppDestination.SETTINGS
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Settings,
                                                contentDescription = "Einstellungen",
                                                tint = headerContentColor
                                            )
                                        }
                                        ChefMiniAvatar(
                                            displayName = myChefProfile.displayName,
                                            email = myChefProfile.email,
                                            stage = myChefProgression.stage,
                                            level = myChefProgression.level,
                                            progress = myChefProgression.levelProgress,
                                            size = 42.dp,
                                            pulseTrigger = xpPulseTrigger,
                                            onClick = { showChefProfileSheet = true }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    HeaderSegmentedToggle(
                                        firstLabel = "Liste",
                                        secondLabel = if (shoppingState.pantryInventory.isNotEmpty()) {
                                            "Vorrat (${shoppingState.pantryInventory.size})"
                                        } else {
                                            "Vorrat"
                                        },
                                        isFirstSelected = shoppingState.viewMode == ShoppingViewMode.LIST,
                                        onSelectFirst = { shoppingViewModel.setViewMode(ShoppingViewMode.LIST) },
                                        onSelectSecond = { shoppingViewModel.setViewMode(ShoppingViewMode.PANTRY) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    AnimatedVisibility(visible = showUpdateBanner) {
                                        UpdateAvailableBanner(
                                            updateState = updateState,
                                            onStartUpdate = { appUpdateViewModel.startUpdate(context) },
                                            onOpenUnknownSourcesSettings = {
                                                appUpdateViewModel.openUnknownSourcesSettings(context)
                                            },
                                            onDismiss = appUpdateViewModel::dismissBanner,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                        )
                                    }
                                }
                            },
                            focusManualInputTrigger = focusShoppingManualTrigger,
                            onPreviousWeek = shoppingViewModel::previousWeek,
                            onNextWeek = shoppingViewModel::nextWeek,
                            onJumpToToday = shoppingViewModel::jumpToCurrentWeek,
                            onToggleHidePantry = shoppingViewModel::toggleHidePantryItems,
                            onUpdateCategoryOrder = shoppingViewModel::updateCategoryOrder,
                            onToggleItemChecked = shoppingViewModel::toggleItemChecked,
                            onToggleItemAtHome = shoppingViewModel::toggleItemAtHome,
                            onUpsertPantryItem = shoppingViewModel::upsertPantryItem,
                            onAdjustPantryQuantity = shoppingViewModel::adjustPantryItemQuantity,
                            onRemovePantryItem = shoppingViewModel::removePantryItem,
                            onAddSmartManualInput = shoppingViewModel::addSmartManualInput,
                            onAddQuickExtra = shoppingViewModel::addQuickExtra,
                            onAddCustomQuickChip = shoppingViewModel::addCustomQuickAddChip,
                            onRemoveCustomQuickChip = shoppingViewModel::removeCustomQuickAddChip,
                            onRemoveManualItem = shoppingViewModel::removeManualItem,
                            onClearChecked = shoppingViewModel::clearChecked,
                            onShareList = shoppingViewModel::formatShareText
                        )

                        AppDestination.MATCH -> MatchScreen(
                            state = matchState,
                            celebrationEvents = matchViewModel.celebrationEvents,
                            onSwipeDish = matchViewModel::swipeDish,
                            onUndoLastSwipe = matchViewModel::undoLastSwipe,
                            onResetSession = matchViewModel::resetSession,
                            onSwitchToMatches = { matchViewModel.setViewMode(MatchViewMode.MATCHES) },
                            onSwitchToSwipe = { matchViewModel.setViewMode(MatchViewMode.SWIPE) },
                            onSelectTag = matchViewModel::selectTag,
                            onToggleHideScheduled = matchViewModel::toggleHideScheduledDishes,
                            onClearFilters = matchViewModel::clearFilters,
                            onOpenScheduleDialog = matchViewModel::openScheduleDialog,
                            onCloseScheduleDialog = matchViewModel::closeScheduleDialog,
                            onScheduleDishToSlot = matchViewModel::scheduleDishToSlot,
                            onOpenDetail = matchViewModel::openDetail,
                            onCloseDetail = matchViewModel::closeDetail,
                            onOpenCooking = matchViewModel::openCooking,
                            onCloseCooking = matchViewModel::closeCooking,
                            onEditDish = { dish ->
                                currentDestination = AppDestination.DISHES
                                lastPrimaryTab = AppDestination.DISHES
                                dishesViewModel.openDishEditor(dish)
                            },
                            onToggleDishCraving = matchViewModel::toggleDishCraving,
                            onAddDishIngredientsToShoppingList = matchViewModel::addDishIngredientsToShoppingList,
                            onOpenDishDetail = { dish, sharedKey ->
                                activeDetail = ActiveDishDetail(
                                    dishId = dish.id,
                                    sharedElementKey = sharedKey,
                                    source = DishDetailSource.MATCH
                                )
                            },
                            handleCelebrationExternally = true
                        )

                        AppDestination.DISHES -> DishesScreen(
                            state = dishesState,
                            headerContent = {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 44.dp)
                                            .padding(top = 8.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = AppDestination.DISHES.title,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = headerContentColor,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                lastPrimaryTab = AppDestination.DISHES
                                                currentDestination = AppDestination.SETTINGS
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Settings,
                                                contentDescription = "Einstellungen",
                                                tint = headerContentColor
                                            )
                                        }
                                        ChefMiniAvatar(
                                            displayName = myChefProfile.displayName,
                                            email = myChefProfile.email,
                                            stage = myChefProgression.stage,
                                            level = myChefProgression.level,
                                            progress = myChefProgression.levelProgress,
                                            size = 42.dp,
                                            pulseTrigger = xpPulseTrigger,
                                            onClick = { showChefProfileSheet = true }
                                        )
                                    }
                                    AnimatedVisibility(visible = showUpdateBanner) {
                                        UpdateAvailableBanner(
                                            updateState = updateState,
                                            onStartUpdate = { appUpdateViewModel.startUpdate(context) },
                                            onOpenUnknownSourcesSettings = {
                                                appUpdateViewModel.openUnknownSourcesSettings(context)
                                            },
                                            onDismiss = appUpdateViewModel::dismissBanner,
                                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                                        )
                                    }
                                }
                            },
                            onQueryChange = dishesViewModel::updateQuery,
                            onToggleTag = dishesViewModel::toggleTag,
                            onToggleSortOrder = dishesViewModel::toggleSortOrder,
                            onToggleFridgeMatchMode = dishesViewModel::toggleFridgeMatchMode,
                            onToggleFridgeIngredient = dishesViewModel::toggleFridgeIngredient,
                            onAddCustomFridgeIngredients = dishesViewModel::addCustomFridgeIngredients,
                            onToggleIncludePantryInFridge = dishesViewModel::toggleIncludePantryInFridge,
                            onClearFridgeIngredients = dishesViewModel::clearFridgeIngredients,
                            onRequestAiFridgeSuggestions = dishesViewModel::requestAiFridgeSuggestions,
                            onAdoptSuggestedRecipe = dishesViewModel::openSuggestedRecipeInEditor,
                            onScheduleSuggestedRecipe = dishesViewModel::scheduleSuggestedRecipeDirectly,
                            onOpenUrlImportEditor = dishesViewModel::openUrlImportEditor,
                            onToggleDishCraving = dishesViewModel::toggleDishCraving,
                            onAddDishIngredientsToShoppingList = dishesViewModel::addDishIngredientsToShoppingList,
                            onOpenNewDish = dishesViewModel::openNewDishEditor,
                            onOpenEditDish = dishesViewModel::openDishEditor,
                            onCloseEditor = dishesViewModel::closeDishEditor,
                            onSaveDish = dishesViewModel::saveDish,
                            onDeleteDish = dishesViewModel::deleteDish,
                            onOpenScheduleDialog = dishesViewModel::openScheduleDialog,
                            onCloseScheduleDialog = dishesViewModel::closeScheduleDialog,
                            onScheduleDishToSlot = dishesViewModel::scheduleDishToSlot,
                            onOpenCooking = dishesViewModel::openCooking,
                            onCloseCooking = dishesViewModel::closeCooking,
                            onOpenDishDetail = { dish, sharedKey ->
                                activeDetail = ActiveDishDetail(
                                    dishId = dish.id,
                                    sharedElementKey = sharedKey,
                                    source = DishDetailSource.DISHES
                                )
                            }
                        )

                        AppDestination.SETTINGS -> SettingsScreen(
                            state = settingsState,
                            updateState = updateState,
                            onSelectThemeMode = settingsViewModel::setThemeMode,
                            onToggleDynamicColor = settingsViewModel::setUseDynamicColor,
                            onToggleAmbientGlow = settingsViewModel::setAmbientGlowEnabled,
                            onToggleShowMacros = settingsViewModel::setShowMacros,
                            onToggleReminders = { enabled ->
                                settingsViewModel.setRemindersEnabled(context, enabled)
                            },
                            onSelectReminderTime = { hour, minute ->
                                settingsViewModel.setDailyReminderTime(context, hour, minute)
                            },
                            onToggleWeeklyPlanningReminder = { enabled ->
                                settingsViewModel.setWeeklyPlanningReminderEnabled(context, enabled)
                            },
                            onSelectWeeklyPlanningReminderTime = { hour, minute ->
                                settingsViewModel.setWeeklyPlanningReminderTime(context, hour, minute)
                            },
                            onImportSampleDishes = settingsViewModel::importSampleDishes,
                            onCheckForUpdates = appUpdateViewModel::checkForUpdatesManually,
                            onStartUpdate = { appUpdateViewModel.startUpdate(context) },
                            onOpenUnknownSourcesSettings = {
                                appUpdateViewModel.openUnknownSourcesSettings(context)
                            },
                            onSignOutClick = { settingsViewModel.signOut(context) }
                        )
                    }
                }
            }

            // Ebene 3: Schwebender transparenter App-Header obenauf (nicht im Gerichte-Tab, dort scrollt er mit)
            if (!usesInlineHeader) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .align(Alignment.TopCenter)
                        .onSizeChanged { size ->
                            if (coloredHeaderHeightPx != size.height) {
                                coloredHeaderHeightPx = size.height
                            }
                        }
                ) {
                    ColoredAppHeader(
                        title = currentDestination.title,
                        subtitle = plannerGreeting,
                        headerContentColor = headerContentColor,
                        showBack = currentDestination == AppDestination.SETTINGS,
                        showSettings = currentDestination != AppDestination.SETTINGS,
                        showPlannerSegmented = currentDestination == AppDestination.PLANNER,
                        viewMode = plannerState.viewMode,
                        showShoppingSegmented = currentDestination == AppDestination.SHOPPING,
                        shoppingViewMode = shoppingState.viewMode,
                        pantryCount = shoppingState.pantryInventory.size,
                        showMatchSegmented = currentDestination == AppDestination.MATCH,
                        matchViewMode = matchState.viewMode,
                        matchCount = matchState.matchedDishes.size,
                        hasActiveMatchFilters = matchState.selectedTag != null || matchState.hideScheduledDishes,
                        onToggleMatchFilters = matchViewModel::toggleFilters,
                        onBackClick = { currentDestination = lastPrimaryTab },
                        onSettingsClick = {
                            lastPrimaryTab = currentDestination
                            currentDestination = AppDestination.SETTINGS
                        },
                        chefAvatarContent = {
                            if (currentDestination != AppDestination.SETTINGS) {
                                ChefMiniAvatar(
                                    displayName = myChefProfile.displayName,
                                    email = myChefProfile.email,
                                    stage = myChefProgression.stage,
                                    level = myChefProgression.level,
                                    progress = myChefProgression.levelProgress,
                                    size = 42.dp,
                                    pulseTrigger = xpPulseTrigger,
                                    onClick = { showChefProfileSheet = true }
                                )
                            }
                        },
                        onViewModeChange = plannerViewModel::setViewMode,
                        onShoppingViewModeChange = shoppingViewModel::setViewMode,
                        onMatchViewModeChange = matchViewModel::setViewMode
                    )

                    AnimatedVisibility(visible = showUpdateBanner) {
                        UpdateAvailableBanner(
                            updateState = updateState,
                            onStartUpdate = { appUpdateViewModel.startUpdate(context) },
                            onOpenUnknownSourcesSettings = {
                                appUpdateViewModel.openUnknownSourcesSettings(context)
                            },
                            onDismiss = appUpdateViewModel::dismissBanner,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
                        )
                    }
                }
            }
        }

        if (showChefProfileSheet) {
            ChefProfileBottomSheet(
                myProfile = myChefProfile,
                partnerProfile = partnerChefProfile,
                progression = myChefProgression,
                progressionUseCase = container.chefProgressionUseCase,
                duoWeekStreak = chefProfileState.duoWeekStreak,
                sharedMatchesCount = chefProfileState.sharedMatchesCount,
                sharedCookedCount = chefProfileState.sharedCookedCount,
                onDismiss = { showChefProfileSheet = false }
            )
        }
    }
        } // end hazeSource Box

    if (currentDestination != AppDestination.SETTINGS) {
        XpGainFloatingPill(
            delta = lastXpGainDelta,
            triggerId = xpPulseTrigger,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 50.dp, end = 12.dp)
        )
    }

    AnimatedVisibility(
        visible = currentDestination != AppDestination.SETTINGS && activeDetail == null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        FloatingBottomNavigationBar(
            currentDestination = currentDestination,
            shoppingOpenCount = shoppingState.openCount,
            matchCount = matchState.matchedDishes.size,
            hazeState = hazeState,
            onSelectDestination = { destination ->
                currentDestination = destination
                lastPrimaryTab = destination
            }
        )
    }

    // Fullscreen Dish Detail overlay inside SharedTransitionLayout for seamless Hero transitions
    AnimatedVisibility(
        visible = activeDetail != null,
        enter = fadeIn(animationSpec = tween(durationMillis = 240)),
        exit = fadeOut(animationSpec = tween(durationMillis = 220)),
        modifier = Modifier.fillMaxSize()
    ) {
        val detail = activeDetail ?: lastShownDetail
        val detailDish = detail?.let { req ->
            dishesState.dishesById[req.dishId]
                ?: plannerState.dishesById[req.dishId]
                ?: matchState.dishesById[req.dishId]
        }
        if (detail != null && detailDish != null) {
            val pantryKeys = when (detail.source) {
                DishDetailSource.PLANNER -> plannerState.pantryKeys
                DishDetailSource.DISHES -> dishesState.pantryKeys
                DishDetailSource.MATCH -> matchState.pantryKeys
            }
            DishDetailOverlay(
                dish = detailDish,
                sharedElementKey = detail.sharedElementKey,
                animatedVisibilityScope = this@AnimatedVisibility,
                pantryKeys = pantryKeys,
                onToggleCraving = {
                    when (detail.source) {
                        DishDetailSource.PLANNER -> plannerViewModel.toggleDishCraving(detailDish.id)
                        DishDetailSource.DISHES -> dishesViewModel.toggleDishCraving(detailDish.id)
                        DishDetailSource.MATCH -> matchViewModel.toggleDishCraving(detailDish.id)
                    }
                },
                onStartCooking = { factor ->
                    if (activeDetail == null) return@DishDetailOverlay
                    activeDetail = null
                    when (detail.source) {
                        DishDetailSource.PLANNER -> plannerViewModel.openCooking(detailDish, factor)
                        DishDetailSource.DISHES -> dishesViewModel.openCooking(detailDish)
                        DishDetailSource.MATCH -> matchViewModel.openCooking(detailDish)
                    }
                },
                onEditClick = {
                    if (activeDetail == null) return@DishDetailOverlay
                    activeDetail = null
                    when (detail.source) {
                        DishDetailSource.PLANNER -> plannerViewModel.openEditDish(detailDish)
                        DishDetailSource.DISHES -> dishesViewModel.openDishEditor(detailDish)
                        DishDetailSource.MATCH -> {
                            currentDestination = AppDestination.DISHES
                            lastPrimaryTab = AppDestination.DISHES
                            dishesViewModel.openDishEditor(detailDish)
                        }
                    }
                },
                onScheduleClick = when (detail.source) {
                    DishDetailSource.PLANNER -> null
                    DishDetailSource.DISHES -> {
                        {
                            if (activeDetail != null) {
                                activeDetail = null
                                dishesViewModel.openScheduleDialog(detailDish)
                            }
                        }
                    }
                    DishDetailSource.MATCH -> {
                        {
                            if (activeDetail != null) {
                                activeDetail = null
                                matchViewModel.openScheduleDialog(detailDish)
                            }
                        }
                    }
                },
                onAddIngredientsToShoppingList = { factor ->
                    if (activeDetail == null || submittedShoppingSessionId == detail.sessionId) {
                        return@DishDetailOverlay
                    }
                    submittedShoppingSessionId = detail.sessionId
                    activeDetail = null
                    when (detail.source) {
                        DishDetailSource.PLANNER -> dishesViewModel.addDishIngredientsToShoppingList(detailDish, factor)
                        DishDetailSource.DISHES -> dishesViewModel.addDishIngredientsToShoppingList(detailDish, factor)
                        DishDetailSource.MATCH -> matchViewModel.addDishIngredientsToShoppingList(detailDish, factor)
                    }
                },
                onDismiss = { activeDetail = null }
            )
        }
    }

    // Fullscreen "It's a Match!" overlay covering the entire screen including header & navbar
    AnimatedVisibility(
        visible = activeMatchCelebration != null,
        enter = fadeIn(animationSpec = tween(durationMillis = 220)),
        exit = fadeOut(animationSpec = tween(durationMillis = 200)),
        modifier = Modifier.fillMaxSize()
    ) {
        val celebration = activeMatchCelebration ?: lastShownMatchCelebration
        if (celebration != null) {
            MatchCelebrationFullscreenOverlay(
                event = celebration,
                confettiTrigger = matchConfettiTrigger,
                myProfile = myChefProfile,
                myStage = myChefProgression.stage,
                partnerProfile = partnerChefProfile,
                partnerStage = partnerChefStage,
                onScheduleForThisWeek = {
                    val dish = celebration.dish
                    activeMatchCelebration = null
                    matchViewModel.openScheduleDialog(dish)
                },
                onContinueSwiping = {
                    activeMatchCelebration = null
                }
            )
        }
    }

    activeLevelUpEvent?.let { levelUpEvent ->
        ChefCelebrationOverlay(
            event = levelUpEvent,
            displayName = myChefProfile.displayName,
            email = myChefProfile.email,
            onDismiss = { activeLevelUpEvent = null }
        )
    }
    }
        }
    }
}

@Composable
private fun ColoredAppHeader(
    title: String,
    subtitle: String? = null,
    headerContentColor: Color,
    showBack: Boolean,
    showSettings: Boolean,
    showPlannerSegmented: Boolean,
    viewMode: PlannerViewMode,
    showShoppingSegmented: Boolean = false,
    shoppingViewMode: ShoppingViewMode = ShoppingViewMode.LIST,
    pantryCount: Int = 0,
    showMatchSegmented: Boolean = false,
    matchViewMode: MatchViewMode = MatchViewMode.SWIPE,
    matchCount: Int = 0,
    hasActiveMatchFilters: Boolean = false,
    onToggleMatchFilters: () -> Unit = {},
    onBackClick: () -> Unit,
    onSettingsClick: () -> Unit,
    chefAvatarContent: @Composable () -> Unit = {},
    onViewModeChange: (PlannerViewMode) -> Unit,
    onShoppingViewModeChange: (ShoppingViewMode) -> Unit = {},
    onMatchViewModeChange: (MatchViewMode) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBack) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Zurück",
                        tint = headerContentColor
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = headerContentColor
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showMatchSegmented && matchViewMode == MatchViewMode.SWIPE) {
                IconButton(onClick = onToggleMatchFilters) {
                    if (hasActiveMatchFilters) {
                        BadgedBox(badge = { Badge() }) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Filter",
                                tint = headerContentColor
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Filter",
                            tint = headerContentColor
                        )
                    }
                }
            }

            if (showSettings) {
                IconButton(onClick = onSettingsClick) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Einstellungen",
                        tint = headerContentColor
                    )
                }
            }

            chefAvatarContent()
        }

        if (showPlannerSegmented) {
            Spacer(modifier = Modifier.height(8.dp))
            HeaderSegmentedToggle(
                firstLabel = "Woche",
                secondLabel = "Tag",
                isFirstSelected = viewMode == PlannerViewMode.WEEK,
                onSelectFirst = { onViewModeChange(PlannerViewMode.WEEK) },
                onSelectSecond = { onViewModeChange(PlannerViewMode.DAY) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp)
            )
        } else if (showShoppingSegmented) {
            Spacer(modifier = Modifier.height(8.dp))
            HeaderSegmentedToggle(
                firstLabel = "Liste",
                secondLabel = if (pantryCount > 0) "Vorrat ($pantryCount)" else "Vorrat",
                isFirstSelected = shoppingViewMode == ShoppingViewMode.LIST,
                onSelectFirst = { onShoppingViewModeChange(ShoppingViewMode.LIST) },
                onSelectSecond = { onShoppingViewModeChange(ShoppingViewMode.PANTRY) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp)
            )
        } else if (showMatchSegmented) {
            Spacer(modifier = Modifier.height(8.dp))
            HeaderSegmentedToggle(
                firstLabel = "Swipen",
                secondLabel = "Matches ($matchCount)",
                isFirstSelected = matchViewMode == MatchViewMode.SWIPE,
                onSelectFirst = { onMatchViewModeChange(MatchViewMode.SWIPE) },
                onSelectSecond = { onMatchViewModeChange(MatchViewMode.MATCHES) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp)
            )
        }
    }
}

@Composable
private fun HeaderSegmentedToggle(
    firstLabel: String,
    secondLabel: String,
    isFirstSelected: Boolean,
    onSelectFirst: () -> Unit,
    onSelectSecond: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.72f else 0.78f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            HeaderSegmentOption(
                label = firstLabel,
                selected = isFirstSelected,
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.onPrimary,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onSelectFirst,
                modifier = Modifier.weight(1f)
            )
            HeaderSegmentOption(
                label = secondLabel,
                selected = !isFirstSelected,
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.onPrimary,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onSelectSecond,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HeaderSegmentOption(
    label: String,
    selected: Boolean,
    selectedContainerColor: Color,
    selectedTextColor: Color,
    unselectedTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) selectedContainerColor else Color.Transparent,
        label = "HeaderSegmentBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) selectedTextColor else unselectedTextColor,
        label = "HeaderSegmentText"
    )

    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 36.dp)
                .padding(horizontal = 16.dp, vertical = 7.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        }
    }
}

fun buildPersonalGreeting(
    displayName: String?,
    email: String?,
    now: LocalDateTime = LocalDateTime.now()
): String {
    val firstName = displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?.split(Regex("\\s+"))
        ?.firstOrNull { it.isNotEmpty() }
        ?: email?.trim()?.substringBefore('@')?.trim()?.takeIf { it.isNotEmpty() }
            ?.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.GERMAN) else ch.toString()
            }

    val totalMinutes = now.hour * 60 + now.minute
    val slotIndex = when (totalMinutes) {
        in 300..659 -> 0    // 05:00 - 10:59
        in 660..869 -> 1    // 11:00 - 14:29
        in 870..1049 -> 2   // 14:30 - 17:29
        in 1050..1319 -> 3  // 17:30 - 21:59
        else -> 4           // 22:00 - 04:59
    }

    val variants = if (firstName != null) {
        when (slotIndex) {
            0 -> listOf(
                "Guten Morgen, $firstName",
                "Startklar für den Tag, $firstName?",
                "Kaffee & Wochenplan, $firstName?"
            )
            1 -> listOf(
                "Was kochen wir heute zu Mittag, $firstName?",
                "Mahlzeit, $firstName!",
                "Schon Hunger, $firstName?"
            )
            2 -> listOf(
                "Hallo $firstName, was gibt’s heute Abend?",
                "Schönen Nachmittag, $firstName",
                "Bereit fürs Abendessen, $firstName?"
            )
            3 -> listOf(
                "Guten Abend, $firstName",
                "Ab an den Herd, $firstName?",
                "Lass es dir schmecken, $firstName"
            )
            else -> listOf(
                "Noch wach, $firstName?",
                "Später Snack-Check, $firstName?",
                "Planen für morgen, $firstName?"
            )
        }
    } else {
        when (slotIndex) {
            0 -> listOf("Guten Morgen", "Startklar für den Tag?", "Kaffee & Wochenplan?")
            1 -> listOf("Was kochen wir heute zu Mittag?", "Mahlzeit!", "Schon Hunger?")
            2 -> listOf("Was gibt’s heute Abend?", "Schönen Nachmittag", "Bereit fürs Abendessen?")
            3 -> listOf("Guten Abend", "Ab an den Herd?", "Lass es dir schmecken")
            else -> listOf("Noch wach?", "Später Snack-Check?", "Planen für morgen?")
        }
    }

    return variants[(now.dayOfYear + slotIndex) % variants.size]
}

@Composable
private fun FloatingBottomNavigationBar(
    currentDestination: AppDestination,
    shoppingOpenCount: Int,
    matchCount: Int,
    hazeState: HazeState,
    onSelectDestination: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryTabs = remember {
        listOf(
            AppDestination.PLANNER,
            AppDestination.SHOPPING,
            AppDestination.MATCH,
            AppDestination.DISHES
        )
    }
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }

    val navGlass = resolveGlassNavBarStyle()

    // Backdrop-blur container: blurs ONLY the content behind the pill via Haze,
    // leaving icons & labels completely sharp on top.
    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.28f)
            )
            .clip(CircleShape)
            .hazeEffect(state = hazeState, style = navGlass.hazeStyle)
            .border(navGlass.border, CircleShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            primaryTabs.forEach { destination ->
                val selected = currentDestination == destination
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val pressScale by animateFloatAsState(
                    targetValue = if (animatorsEnabled && isPressed) 0.90f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessHigh
                    ),
                    label = "NavPressScale_${destination.name}"
                )
                val popScale = remember { Animatable(1f) }
                val swingRotation = remember { Animatable(0f) }
                var wasSelected by remember { mutableStateOf(selected) }

                LaunchedEffect(selected) {
                    if (selected && !wasSelected && animatorsEnabled) {
                        launch {
                            popScale.snapTo(1f)
                            popScale.animateTo(1.18f, animationSpec = tween(durationMillis = 90))
                            popScale.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                        launch {
                            swingRotation.snapTo(0f)
                            swingRotation.animateTo(-14f, animationSpec = tween(durationMillis = 80))
                            swingRotation.animateTo(9f, animationSpec = tween(durationMillis = 95))
                            swingRotation.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    } else if (!animatorsEnabled) {
                        popScale.snapTo(1f)
                        swingRotation.snapTo(0f)
                    }
                    wasSelected = selected
                }

                val pillColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        Color.Transparent
                    },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "NavPillColor_${destination.name}"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "NavContentColor_${destination.name}"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(pillColor)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectDestination(destination) }
                        )
                        .padding(horizontal = 4.dp)
                ) {
                    val iconVector = destination.icon ?: Icons.Rounded.CalendarMonth
                    Box(
                        modifier = Modifier.graphicsLayer {
                            val combinedScale = pressScale * popScale.value
                            scaleX = combinedScale
                            scaleY = combinedScale
                            rotationZ = swingRotation.value
                        }
                    ) {
                        val badgeCount = when (destination) {
                            AppDestination.SHOPPING -> shoppingOpenCount
                            AppDestination.MATCH -> matchCount
                            else -> 0
                        }
                        if (badgeCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge {
                                        Text(badgeCount.toString())
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = iconVector,
                                    contentDescription = destination.navLabel,
                                    tint = contentColor
                                )
                            }
                        } else {
                            Icon(
                                imageVector = iconVector,
                                contentDescription = destination.navLabel,
                                tint = contentColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = destination.navLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
