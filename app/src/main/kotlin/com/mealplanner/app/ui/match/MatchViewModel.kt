package com.mealplanner.app.ui.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mealplanner.app.di.AppContainer
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.SwipeSession
import com.mealplanner.app.domain.model.SwipeVote
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.domain.repository.AuthRepository
import com.mealplanner.app.domain.repository.MealRepository
import com.mealplanner.app.domain.usecase.MatchDeckUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class MatchViewMode {
    SWIPE,
    MATCHES
}

data class MatchCelebrationEvent(
    val dish: Dish,
    val participantInitials: List<String>
)

private data class MatchFilterState(
    val selectedTag: String? = null,
    val hideScheduledDishes: Boolean = false,
    val showFilters: Boolean = false
)

private data class MatchModalState(
    val dishToSchedule: Dish? = null,
    val detailDish: Dish? = null,
    val cookingDish: Dish? = null
)

data class MatchUiState(
    val viewMode: MatchViewMode = MatchViewMode.SWIPE,
    val swipeDeck: List<Dish> = emptyList(),
    val matchedDishes: List<Dish> = emptyList(),
    val waitingForPartnerDishes: List<Dish> = emptyList(),
    val dishesById: Map<String, Dish> = emptyMap(),
    val dayPlans: Map<LocalDate, DayPlan> = emptyMap(),
    val pantryKeys: Set<String> = emptySet(),
    val selectedWeekStart: LocalDate = LocalDate.now().startOfWeekMonday(),
    val selectedTag: String? = null,
    val hideScheduledDishes: Boolean = false,
    val showFilters: Boolean = false,
    val canUndo: Boolean = false,
    val participantInitials: Map<String, String> = emptyMap(),
    val votesByUid: Map<String, Map<String, SwipeVote>> = emptyMap(),
    val dishToSchedule: Dish? = null,
    val detailDish: Dish? = null,
    val cookingDish: Dish? = null
)

class MatchViewModel(
    private val repository: MealRepository,
    private val authRepository: AuthRepository,
    private val matchDeckUseCase: MatchDeckUseCase,
    weekFlow: StateFlow<LocalDate>
) : ViewModel() {

    private val viewMode = MutableStateFlow(MatchViewMode.SWIPE)
    private val filterState = MutableStateFlow(MatchFilterState())
    private val modalState = MutableStateFlow(MatchModalState())
    private val lastSwipedDishId = MutableStateFlow<String?>(null)
    private var lastKnownSessionId: String? = null
    private var latestSession: SwipeSession = SwipeSession()

    private val _celebrationEvents = MutableSharedFlow<MatchCelebrationEvent>(extraBufferCapacity = 1)
    val celebrationEvents: SharedFlow<MatchCelebrationEvent> = _celebrationEvents.asSharedFlow()

    private val repoDataFlow = combine(
        repository.dishes,
        repository.dayPlans,
        repository.swipeSession,
        repository.pantryIngredientKeys,
        authRepository.currentUser
    ) { dishes, dayPlans, session, pantryKeys, currentUser ->
        RepoSnapshot(
            dishes = dishes,
            dayPlans = dayPlans,
            session = session,
            pantryKeys = pantryKeys,
            currentUserId = currentUser?.uid
        )
    }

    private val localUiFlow = combine(
        viewMode,
        filterState,
        modalState,
        lastSwipedDishId,
        weekFlow
    ) { mode, filters, modals, undoDishId, weekStart ->
        LocalUiSnapshot(
            viewMode = mode,
            filters = filters,
            modals = modals,
            undoDishId = undoDishId,
            selectedWeekStart = weekStart
        )
    }

    val uiState: StateFlow<MatchUiState> = combine(
        repoDataFlow,
        localUiFlow
    ) { repo, local ->
        latestSession = repo.session
        if (lastKnownSessionId != null && lastKnownSessionId != repo.session.sessionId) {
            lastSwipedDishId.value = null
        }
        lastKnownSessionId = repo.session.sessionId

        val deckResult = matchDeckUseCase(
            dishes = repo.dishes,
            dayPlans = repo.dayPlans,
            swipeSession = repo.session,
            currentUserId = repo.currentUserId,
            selectedTag = local.filters.selectedTag,
            hideScheduledDishes = local.filters.hideScheduledDishes
        )

        val dishesById = repo.dishes.associateBy { it.id }

        MatchUiState(
            viewMode = local.viewMode,
            swipeDeck = deckResult.swipeDeck,
            matchedDishes = deckResult.matchedDishes,
            waitingForPartnerDishes = deckResult.waitingForPartnerDishes,
            dishesById = dishesById,
            dayPlans = repo.dayPlans,
            pantryKeys = repo.pantryKeys,
            selectedWeekStart = local.selectedWeekStart,
            selectedTag = local.filters.selectedTag,
            hideScheduledDishes = local.filters.hideScheduledDishes,
            showFilters = local.filters.showFilters,
            canUndo = local.undoDishId != null,
            participantInitials = repo.session.participantInitials,
            votesByUid = repo.session.votes,
            dishToSchedule = local.modals.dishToSchedule,
            detailDish = local.modals.detailDish?.let { dishesById[it.id] ?: it },
            cookingDish = local.modals.cookingDish?.let { dishesById[it.id] ?: it }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MatchUiState()
    )

    fun setViewMode(mode: MatchViewMode) {
        viewMode.value = mode
    }

    fun toggleFilters() {
        filterState.value = filterState.value.copy(showFilters = !filterState.value.showFilters)
    }

    fun selectTag(tag: String?) {
        filterState.value = filterState.value.copy(
            selectedTag = if (filterState.value.selectedTag == tag) null else tag
        )
    }

    fun toggleHideScheduledDishes() {
        filterState.value = filterState.value.copy(
            hideScheduledDishes = !filterState.value.hideScheduledDishes
        )
    }

    fun clearFilters() {
        filterState.value = filterState.value.copy(
            selectedTag = null,
            hideScheduledDishes = false
        )
    }

    fun swipeDish(dish: Dish, vote: SwipeVote) {
        val currentUser = authRepository.getCurrentUserSnapshot()
        val myUid = currentUser?.uid
        lastSwipedDishId.value = dish.id

        if (vote == SwipeVote.LIKE && matchDeckUseCase.isPartnerLiked(latestSession, dish.id, myUid)) {
            val partnerInitials = latestSession.votes.entries
                .filter { (uid, votes) -> uid != myUid && votes[dish.id] == SwipeVote.LIKE }
                .mapNotNull { (uid, _) -> latestSession.participantInitials[uid] }
            val allInitials = (listOfNotNull(currentUser?.initials()) + partnerInitials).distinct()
            _celebrationEvents.tryEmit(MatchCelebrationEvent(dish = dish, participantInitials = allInitials))
        }

        viewModelScope.launch {
            repository.recordSwipeVote(dish.id, vote)
        }
    }

    fun undoLastSwipe() {
        val dishId = lastSwipedDishId.value ?: return
        lastSwipedDishId.value = null
        viewModelScope.launch {
            repository.undoSwipeVote(dishId)
        }
    }

    fun resetSession() {
        lastSwipedDishId.value = null
        viewModelScope.launch {
            repository.resetSwipeSession()
        }
    }

    fun openScheduleDialog(dish: Dish) {
        modalState.value = modalState.value.copy(dishToSchedule = dish)
    }

    fun closeScheduleDialog() {
        modalState.value = modalState.value.copy(dishToSchedule = null)
    }

    fun scheduleDishToSlot(
        dishId: String,
        date: LocalDate,
        slotType: MealSlotType,
        cookForTwoDays: Boolean = false,
        portionMultiplier: Double = 1.0,
        isLeftover: Boolean = false
    ) {
        closeScheduleDialog()
        viewModelScope.launch {
            repository.assignDishToSlot(
                date = date,
                slot = slotType,
                dishId = dishId,
                cookForTwoDays = cookForTwoDays && !isLeftover,
                portionMultiplier = portionMultiplier,
                isLeftover = isLeftover
            )
        }
    }

    fun openDetail(dish: Dish) {
        modalState.value = modalState.value.copy(detailDish = dish)
    }

    fun closeDetail() {
        modalState.value = modalState.value.copy(detailDish = null)
    }

    fun openCooking(dish: Dish) {
        modalState.value = modalState.value.copy(cookingDish = dish)
    }

    fun closeCooking() {
        modalState.value = modalState.value.copy(cookingDish = null)
    }

    fun toggleDishCraving(dishId: String) {
        viewModelScope.launch {
            repository.toggleDishCraving(dishId)
        }
    }

    fun addDishIngredientsToShoppingList(dish: Dish, portionMultiplier: Double = 1.0) {
        viewModelScope.launch {
            repository.addDishIngredientsToShoppingList(dish, portionMultiplier)
        }
    }

    private data class RepoSnapshot(
        val dishes: List<Dish>,
        val dayPlans: Map<LocalDate, DayPlan>,
        val session: SwipeSession,
        val pantryKeys: Set<String>,
        val currentUserId: String?
    )

    private data class LocalUiSnapshot(
        val viewMode: MatchViewMode,
        val filters: MatchFilterState,
        val modals: MatchModalState,
        val undoDishId: String?,
        val selectedWeekStart: LocalDate
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MatchViewModel(
                        repository = container.mealRepository,
                        authRepository = container.authRepository,
                        matchDeckUseCase = container.matchDeckUseCase,
                        weekFlow = container.selectedWeekStart
                    ) as T
                }
            }
    }
}
