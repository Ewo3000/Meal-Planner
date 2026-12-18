package com.mealplanner.app.ui.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mealplanner.app.di.AppContainer
import com.mealplanner.app.domain.model.AppPreferences
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.SlotRef
import com.mealplanner.app.domain.model.slotsForDay
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.domain.repository.MealRepository
import com.mealplanner.app.domain.repository.SettingsRepository
import com.mealplanner.app.domain.usecase.DishSortOrder
import com.mealplanner.app.domain.usecase.FilterSortDishesUseCase
import com.mealplanner.app.domain.usecase.GenerateMagicWeekUseCase
import com.mealplanner.app.domain.usecase.MagicSlotProposal
import com.mealplanner.app.ui.common.DateFormatting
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
import kotlin.math.roundToInt

enum class PlannerViewMode {
    WEEK,
    DAY
}

private data class SmartAddDraftState(
    val activeSlot: SlotRef? = null,
    val query: String = "",
    val selectedTags: Set<String> = emptySet(),
    val sortOrder: DishSortOrder = DishSortOrder.LEAST_RECENTLY_EATEN,
    val portionMultiplier: Double = 1.0
)

private data class PlannerModalState(
    val magicWeekProposals: List<MagicSlotProposal>? = null,
    val magicWeekIncludeLeftovers: Boolean = false,
    val magicWeekSelectedTags: Set<String> = emptySet(),
    val cookingSession: Pair<Dish, Double>? = null,
    val editingDish: Dish? = null
)

data class PlannerUiState(
    val viewMode: PlannerViewMode = PlannerViewMode.WEEK,
    val selectedWeekStart: LocalDate = LocalDate.now().startOfWeekMonday(),
    val selectedDayIndex: Int = (LocalDate.now().dayOfWeek.value - 1).coerceIn(0, 6),
    val dishes: List<Dish> = emptyList(),
    val dishesById: Map<String, Dish> = emptyMap(),
    val dayPlans: Map<LocalDate, DayPlan> = emptyMap(),
    val partnerUpdatedDates: Map<LocalDate, Long> = emptyMap(),
    val pantryKeys: Set<String> = emptySet(),
    val expandedSlots: Set<SlotRef> = emptySet(),
    val swapSourceDate: LocalDate? = null,
    val activeSmartAddSlot: SlotRef? = null,
    val smartAddQuery: String = "",
    val smartAddSelectedTags: Set<String> = emptySet(),
    val smartAddSortOrder: DishSortOrder = DishSortOrder.LEAST_RECENTLY_EATEN,
    val smartAddPortionMultiplier: Double = 1.0,
    val magicWeekProposals: List<MagicSlotProposal>? = null,
    val magicWeekIncludeLeftovers: Boolean = false,
    val magicWeekSelectedTags: Set<String> = emptySet(),
    val cookingSession: Pair<Dish, Double>? = null,
    val editingDish: Dish? = null,
    val averagePrepTimeMinutes: Int? = null,
    val averageProteinGrams: Int? = null,
    val averageKcal: Int? = null,
    val showMacros: Boolean = true
) {
    val weekDates: List<LocalDate>
        get() = (0L..6L).map { selectedWeekStart.plusDays(it) }

    val availableTags: List<String>
        get() = dishes.flatMap { it.tags }.distinct().sorted()
}

sealed interface PlannerEvent {
    data class SwapCompleted(
        val message: String,
        val previousFirstPlan: DayPlan,
        val previousSecondPlan: DayPlan
    ) : PlannerEvent

    data class SlotCleared(
        val message: String,
        val previousPlan: DayPlan
    ) : PlannerEvent

    data class Message(val text: String) : PlannerEvent
}

class PlannerViewModel(
    private val repository: MealRepository,
    private val settingsRepository: SettingsRepository,
    private val filterSortDishes: FilterSortDishesUseCase,
    private val generateMagicWeek: GenerateMagicWeekUseCase,
    private val onShiftWeek: (Long) -> Unit,
    private val onJumpCurrentWeek: () -> Unit,
    private val weekFlow: StateFlow<LocalDate>
) : ViewModel() {

    private val viewMode = MutableStateFlow(PlannerViewMode.WEEK)
    private val selectedDayIndex = MutableStateFlow((LocalDate.now().dayOfWeek.value - 1).coerceIn(0, 6))
    private val expandedSlots = MutableStateFlow<Set<SlotRef>>(emptySet())
    private val swapSourceDate = MutableStateFlow<LocalDate?>(null)
    private val smartAddState = MutableStateFlow(SmartAddDraftState())
    private val modalState = MutableStateFlow(PlannerModalState())

    private val _events = MutableSharedFlow<PlannerEvent>()
    val events: SharedFlow<PlannerEvent> = _events.asSharedFlow()

    val uiState: StateFlow<PlannerUiState> = combine(
        viewMode,
        weekFlow,
        selectedDayIndex,
        repository.dishes,
        repository.dayPlans,
        repository.partnerUpdatedDates,
        repository.pantryIngredientKeys,
        expandedSlots,
        swapSourceDate,
        smartAddState,
        modalState,
        settingsRepository.preferences
    ) { values ->
        val mode = values[0] as PlannerViewMode
        val weekStart = values[1] as LocalDate
        val dayIdx = values[2] as Int
        @Suppress("UNCHECKED_CAST")
        val dishes = values[3] as List<Dish>
        @Suppress("UNCHECKED_CAST")
        val plans = values[4] as Map<LocalDate, DayPlan>
        @Suppress("UNCHECKED_CAST")
        val partnerDates = values[5] as Map<LocalDate, Long>
        @Suppress("UNCHECKED_CAST")
        val pantry = values[6] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val expanded = values[7] as Set<SlotRef>
        val swapSource = values[8] as LocalDate?
        val smart = values[9] as SmartAddDraftState
        val modals = values[10] as PlannerModalState
        val prefs = values[11] as AppPreferences

        val dishesById = dishes.associateBy { it.id }
        val refreshedCooking = modals.cookingSession?.let { (d, mult) ->
            (dishesById[d.id] ?: d) to mult
        }
        val weekDates = (0L..6L).map { weekStart.plusDays(it) }
        val plannedDishes = weekDates.flatMap { date ->
            val plan = plans[date]
            date.slotsForDay().mapNotNull { slot ->
                val dishId = plan?.slotFor(slot)?.dishId ?: return@mapNotNull null
                dishesById[dishId]
            }
        }
        val averagePrepTimeMinutes = plannedDishes
            .mapNotNull { it.prepTimeMinutes }
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.roundToInt()
        val averageProteinGrams = plannedDishes
            .mapNotNull { it.proteinGrams }
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.roundToInt()
        val averageKcal = plannedDishes
            .mapNotNull { it.kcal }
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.roundToInt()

        PlannerUiState(
            viewMode = mode,
            selectedWeekStart = weekStart,
            selectedDayIndex = dayIdx,
            dishes = dishes,
            dishesById = dishesById,
            dayPlans = plans,
            partnerUpdatedDates = partnerDates,
            pantryKeys = pantry,
            expandedSlots = expanded,
            swapSourceDate = swapSource,
            activeSmartAddSlot = smart.activeSlot,
            smartAddQuery = smart.query,
            smartAddSelectedTags = smart.selectedTags,
            smartAddSortOrder = smart.sortOrder,
            smartAddPortionMultiplier = smart.portionMultiplier,
            magicWeekProposals = modals.magicWeekProposals,
            magicWeekIncludeLeftovers = modals.magicWeekIncludeLeftovers,
            magicWeekSelectedTags = modals.magicWeekSelectedTags,
            cookingSession = refreshedCooking,
            editingDish = modals.editingDish,
            averagePrepTimeMinutes = averagePrepTimeMinutes,
            averageProteinGrams = averageProteinGrams,
            averageKcal = averageKcal,
            showMacros = prefs.showMacros
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlannerUiState(selectedWeekStart = weekFlow.value)
    )

    fun setViewMode(mode: PlannerViewMode) {
        viewMode.value = mode
        if (mode == PlannerViewMode.DAY) {
            val today = LocalDate.now()
            val weekStart = weekFlow.value
            val offset = java.time.temporal.ChronoUnit.DAYS.between(weekStart, today).toInt()
            if (offset in 0..6) {
                selectedDayIndex.value = offset
            }
        }
    }

    fun selectDayIndex(index: Int) {
        selectedDayIndex.value = index.coerceIn(0, 6)
    }

    fun previousWeek() {
        onShiftWeek(-1L)
    }

    fun nextWeek() {
        onShiftWeek(1L)
    }

    fun jumpToToday() {
        swapSourceDate.value = null
        onJumpCurrentWeek()
        selectedDayIndex.value = (LocalDate.now().dayOfWeek.value - 1).coerceIn(0, 6)
    }

    fun toggleSlotAccordion(slotRef: SlotRef) {
        expandedSlots.value = expandedSlots.value.toMutableSet().apply {
            if (contains(slotRef)) remove(slotRef) else add(slotRef)
        }
    }

    fun onDaySwapTap(targetDate: LocalDate) {
        val sourceDate = swapSourceDate.value
        if (sourceDate == null) {
            swapSourceDate.value = targetDate
            return
        }
        if (sourceDate == targetDate) {
            swapSourceDate.value = null
            return
        }

        val currentPlans = uiState.value.dayPlans
        val prevFirst = currentPlans[sourceDate] ?: DayPlan(date = sourceDate)
        val prevSecond = currentPlans[targetDate] ?: DayPlan(date = targetDate)

        swapSourceDate.value = null
        viewModelScope.launch {
            repository.swapDays(sourceDate, targetDate)
            val label = "${DateFormatting.shortDayWithDate(sourceDate)} ↔ ${DateFormatting.shortDayWithDate(targetDate)} getauscht"
            _events.emit(
                PlannerEvent.SwapCompleted(
                    message = label,
                    previousFirstPlan = prevFirst,
                    previousSecondPlan = prevSecond
                )
            )
        }
    }

    fun cancelSwap() {
        swapSourceDate.value = null
    }

    fun undoSwap(firstPlan: DayPlan, secondPlan: DayPlan) {
        viewModelScope.launch {
            repository.restoreDayPlans(firstPlan, secondPlan)
        }
    }

    fun undoSlotClear(previousPlan: DayPlan) {
        viewModelScope.launch {
            repository.restoreDayPlan(previousPlan)
        }
    }

    fun openSmartAdd(slotRef: SlotRef) {
        swapSourceDate.value = null
        smartAddState.value = SmartAddDraftState(activeSlot = slotRef)
    }

    fun closeSmartAdd() {
        smartAddState.value = smartAddState.value.copy(activeSlot = null)
    }

    fun updateSmartAddQuery(query: String) {
        smartAddState.value = smartAddState.value.copy(query = query)
    }

    fun toggleSmartAddTag(tag: String) {
        val current = smartAddState.value.selectedTags
        val updated = if (tag in current) current - tag else current + tag
        smartAddState.value = smartAddState.value.copy(selectedTags = updated)
    }

    fun toggleSmartAddSortOrder() {
        val nextSort = when (smartAddState.value.smartAddSortOrderOrDefault()) {
            DishSortOrder.LEAST_RECENTLY_EATEN -> DishSortOrder.ALPHABETICAL
            DishSortOrder.ALPHABETICAL -> DishSortOrder.LEAST_RECENTLY_EATEN
        }
        smartAddState.value = smartAddState.value.copy(sortOrder = nextSort)
    }

    private fun SmartAddDraftState.smartAddSortOrderOrDefault(): DishSortOrder = sortOrder

    fun setSmartAddPortionMultiplier(multiplier: Double) {
        smartAddState.value = smartAddState.value.copy(portionMultiplier = multiplier)
    }

    fun filteredSmartAddDishes(state: PlannerUiState): List<Dish> {
        val base = filterSortDishes(
            dishes = state.dishes,
            query = state.smartAddQuery,
            selectedTags = state.smartAddSelectedTags,
            sortOrder = state.smartAddSortOrder
        )
        val craved = base.filter { it.cravedBy.isNotEmpty() }
        val others = base.filter { it.cravedBy.isEmpty() }
        return craved + others
    }

    fun assignDishToActiveSlot(
        dishId: String,
        cookForTwoDays: Boolean = false,
        portionMultiplier: Double = smartAddState.value.portionMultiplier,
        isLeftover: Boolean = false
    ) {
        val slot = smartAddState.value.activeSlot ?: return
        smartAddState.value = smartAddState.value.copy(activeSlot = null)
        viewModelScope.launch {
            repository.assignDishToSlot(
                date = slot.date,
                slot = slot.slotType,
                dishId = dishId,
                cookForTwoDays = cookForTwoDays && !isLeftover,
                portionMultiplier = portionMultiplier,
                isLeftover = isLeftover
            )
        }
    }

    fun createAndAssignDishToActiveSlot(
        name: String,
        ingredients: List<IngredientItem>,
        tags: List<String>,
        imageBase64: String? = null,
        fallbackCategory: String = DishCategory.DEFAULT.key,
        prepTimeMinutes: Int? = null,
        kcal: Int? = null,
        proteinGrams: Int? = null,
        recipeUrl: String? = null,
        instructions: String = "",
        cookForTwoDays: Boolean = false,
        portionMultiplier: Double = smartAddState.value.portionMultiplier,
        isLeftover: Boolean = false
    ) {
        val slot = smartAddState.value.activeSlot ?: return
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return

        smartAddState.value = smartAddState.value.copy(activeSlot = null)
        viewModelScope.launch {
            val saved = repository.upsertDish(
                Dish(
                    id = "",
                    name = trimmedName,
                    ingredients = ingredients,
                    tags = tags,
                    lastEatenDate = null,
                    imageBase64 = imageBase64,
                    fallbackCategory = fallbackCategory,
                    prepTimeMinutes = prepTimeMinutes,
                    kcal = kcal,
                    proteinGrams = proteinGrams,
                    recipeUrl = recipeUrl,
                    instructions = instructions
                )
            )
            repository.assignDishToSlot(
                date = slot.date,
                slot = slot.slotType,
                dishId = saved.id,
                cookForTwoDays = cookForTwoDays && !isLeftover,
                portionMultiplier = portionMultiplier,
                isLeftover = isLeftover
            )
            val suffix = when {
                isLeftover -> " (als Reste)"
                cookForTwoDays -> " (inkl. Reste)"
                else -> ""
            }
            _events.emit(PlannerEvent.Message("„${saved.name}“ gespeichert & eingeplant$suffix"))
        }
    }

    fun clearSlot(slotRef: SlotRef) {
        val currentState = uiState.value
        val prevPlan = currentState.dayPlans[slotRef.date]
        val dishName = prevPlan?.slotFor(slotRef.slotType)?.dishId?.let { currentState.dishesById[it]?.name }
        expandedSlots.value = expandedSlots.value - slotRef
        viewModelScope.launch {
            repository.clearSlot(slotRef.date, slotRef.slotType)
            if (prevPlan != null) {
                val label = if (dishName != null) "„$dishName“ entfernt" else "Slot geleert"
                _events.emit(PlannerEvent.SlotCleared(label, prevPlan))
            }
        }
    }

    fun updateSlotPortionMultiplier(slotRef: SlotRef, multiplier: Double) {
        viewModelScope.launch {
            repository.updateSlotPortionMultiplier(slotRef.date, slotRef.slotType, multiplier)
        }
    }

    fun toggleDishCraving(dishId: String) {
        viewModelScope.launch {
            repository.toggleDishCraving(dishId)
        }
    }

    fun openMagicWeek() {
        val current = uiState.value
        val proposals = generateMagicWeek.generate(
            weekStart = current.selectedWeekStart,
            existingPlans = current.dayPlans,
            dishes = current.dishes,
            includeLeftovers = modalState.value.magicWeekIncludeLeftovers,
            requiredTags = modalState.value.magicWeekSelectedTags
        )
        modalState.value = modalState.value.copy(magicWeekProposals = proposals)
    }

    fun closeMagicWeek() {
        modalState.value = modalState.value.copy(
            magicWeekProposals = null,
            magicWeekSelectedTags = emptySet()
        )
    }

    fun toggleMagicWeekTag(tag: String) {
        val current = uiState.value
        val currentTags = modalState.value.magicWeekSelectedTags
        val updatedTags = if (tag in currentTags) currentTags - tag else currentTags + tag
        val proposals = generateMagicWeek.generate(
            weekStart = current.selectedWeekStart,
            existingPlans = current.dayPlans,
            dishes = current.dishes,
            includeLeftovers = modalState.value.magicWeekIncludeLeftovers,
            requiredTags = updatedTags
        )
        modalState.value = modalState.value.copy(
            magicWeekSelectedTags = updatedTags,
            magicWeekProposals = proposals
        )
    }

    fun toggleMagicIncludeLeftovers(enabled: Boolean) {
        val current = uiState.value
        val proposals = generateMagicWeek.generate(
            weekStart = current.selectedWeekStart,
            existingPlans = current.dayPlans,
            dishes = current.dishes,
            includeLeftovers = enabled,
            requiredTags = modalState.value.magicWeekSelectedTags
        )
        modalState.value = modalState.value.copy(
            magicWeekIncludeLeftovers = enabled,
            magicWeekProposals = proposals
        )
    }

    fun rerollMagicSlot(slotRef: SlotRef) {
        val current = uiState.value
        val proposals = modalState.value.magicWeekProposals ?: return
        val updated = generateMagicWeek.rerollSlot(
            slotRef = slotRef,
            currentProposals = proposals,
            existingPlans = current.dayPlans,
            dishes = current.dishes,
            requiredTags = modalState.value.magicWeekSelectedTags
        ) ?: return
        modalState.value = modalState.value.copy(
            magicWeekProposals = proposals.map { if (it.slotRef == slotRef) updated else it }
        )
    }

    fun rerollAllMagicWeek() {
        openMagicWeek()
    }

    fun applyMagicWeek() {
        val proposals = modalState.value.magicWeekProposals ?: return
        modalState.value = modalState.value.copy(magicWeekProposals = null)
        val assignments = proposals.associate { it.slotRef to (it.dish.id to it.cookForTwoDays) }
        viewModelScope.launch {
            repository.assignBatchSlots(assignments)
            _events.emit(PlannerEvent.Message("${assignments.size} Gerichte in den Wochenplan übernommen"))
        }
    }

    fun copyToNextWeek() {
        val sourceWeek = uiState.value.selectedWeekStart
        val targetWeek = sourceWeek.plusWeeks(1)
        viewModelScope.launch {
            val copied = repository.copyWeekPlans(sourceWeek, targetWeek)
            val msg = if (copied > 0) {
                "$copied Slots in nächste Woche kopiert"
            } else {
                "Keine offenen Ziel-Slots in nächster Woche gefunden"
            }
            _events.emit(PlannerEvent.Message(msg))
        }
    }

    fun copyFromPreviousWeek() {
        val targetWeek = uiState.value.selectedWeekStart
        val sourceWeek = targetWeek.minusWeeks(1)
        viewModelScope.launch {
            val copied = repository.copyWeekPlans(sourceWeek, targetWeek)
            val msg = if (copied > 0) {
                "$copied Slots aus Vorwoche übernommen"
            } else {
                "Keine freien Slots aus der Vorwoche zum Übernehmen"
            }
            _events.emit(PlannerEvent.Message(msg))
        }
    }

    fun openCooking(dish: Dish, multiplier: Double) {
        modalState.value = modalState.value.copy(cookingSession = dish to multiplier)
    }

    fun closeCooking() {
        modalState.value = modalState.value.copy(cookingSession = null)
    }

    fun openEditDish(dish: Dish) {
        modalState.value = modalState.value.copy(editingDish = dish)
    }

    fun closeEditDish() {
        modalState.value = modalState.value.copy(editingDish = null)
    }

    fun saveEditedDish(
        existingId: String?,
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
    ) {
        if (name.isBlank()) return
        val original = modalState.value.editingDish
        closeEditDish()
        viewModelScope.launch {
            repository.upsertDish(
                Dish(
                    id = existingId.orEmpty(),
                    name = name.trim(),
                    ingredients = ingredients,
                    tags = tags,
                    lastEatenDate = original?.lastEatenDate,
                    imageBase64 = imageBase64,
                    fallbackCategory = fallbackCategory,
                    prepTimeMinutes = prepTimeMinutes,
                    kcal = kcal,
                    proteinGrams = proteinGrams,
                    recipeUrl = recipeUrl,
                    instructions = instructions,
                    cravedBy = original?.cravedBy.orEmpty()
                )
            )
            _events.emit(PlannerEvent.Message("„${name.trim()}“ aktualisiert"))
        }
    }

    fun deleteEditedDish(dishId: String) {
        closeEditDish()
        viewModelScope.launch {
            repository.deleteDish(dishId)
            _events.emit(PlannerEvent.Message("Gericht gelöscht"))
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PlannerViewModel(
                        repository = container.mealRepository,
                        settingsRepository = container.settingsRepository,
                        filterSortDishes = container.filterSortDishesUseCase,
                        generateMagicWeek = container.generateMagicWeekUseCase,
                        onShiftWeek = container::shiftSelectedWeek,
                        onJumpCurrentWeek = container::jumpToCurrentWeek,
                        weekFlow = container.selectedWeekStart
                    ) as T
                }
            }
    }
}
