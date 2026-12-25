package com.mealplanner.app.ui.dishes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.mealplanner.app.data.firestore.FirestoreMealRepository
import com.mealplanner.app.data.media.FridgeAiRecipeSuggester
import com.mealplanner.app.data.media.ImportedJsonRecipe
import com.mealplanner.app.di.AppContainer
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.SuggestedFridgeRecipe
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.domain.repository.MealRepository
import com.mealplanner.app.domain.usecase.DishSortOrder
import com.mealplanner.app.domain.usecase.FilterSortDishesUseCase
import com.mealplanner.app.domain.usecase.FridgeMatchResult
import com.mealplanner.app.domain.usecase.FridgeMatchUseCase
import com.mealplanner.app.domain.usecase.IngredientNameNormalizer
import com.mealplanner.app.domain.usecase.SuggestDishTagsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class FridgeDraftState(
    val isActive: Boolean = false,
    val selectedIngredients: Set<String> = emptySet(),
    val includePantry: Boolean = true,
    val aiSuggestions: List<SuggestedFridgeRecipe> = emptyList(),
    val isLoadingAiSuggestions: Boolean = false,
    val aiSuggestionsInfo: String? = null
)

private data class DishesModalState(
    val editingDish: Dish? = null,
    val editingDishId: String? = null,
    val isEditorOpen: Boolean = false,
    val pendingImportUrl: String? = null,
    val pendingImportText: String? = null,
    val pendingImportJson: ImportedJsonRecipe? = null,
    val pendingSuggestedRecipe: SuggestedFridgeRecipe? = null,
    val focusUrlImport: Boolean = false,
    val dishToSchedule: Dish? = null,
    val cookingDish: Dish? = null
)

data class DishesUiState(
    val query: String = "",
    val selectedTags: Set<String> = emptySet(),
    val sortOrder: DishSortOrder = DishSortOrder.LEAST_RECENTLY_EATEN,
    val allDishes: List<Dish> = emptyList(),
    val dishesById: Map<String, Dish> = emptyMap(),
    val dayPlans: Map<LocalDate, DayPlan> = emptyMap(),
    val pantryKeys: Set<String> = emptySet(),
    val filteredDishes: List<Dish> = emptyList(),
    val availableTags: List<String> = emptyList(),
    val selectedWeekStart: LocalDate = LocalDate.now().startOfWeekMonday(),
    val editingDish: Dish? = null,
    val isEditorOpen: Boolean = false,
    val pendingImportUrl: String? = null,
    val pendingImportText: String? = null,
    val pendingImportJson: ImportedJsonRecipe? = null,
    val pendingSuggestedRecipe: SuggestedFridgeRecipe? = null,
    val focusUrlImportInEditor: Boolean = false,
    val dishToSchedule: Dish? = null,
    val cookingDish: Dish? = null,
    val isFridgeMatchMode: Boolean = false,
    val selectedFridgeIngredients: Set<String> = emptySet(),
    val includePantryInFridge: Boolean = true,
    val suggestedFridgeIngredients: List<String> = emptyList(),
    val fridgeMatchResults: Map<String, FridgeMatchResult> = emptyMap(),
    val aiFridgeSuggestions: List<SuggestedFridgeRecipe> = emptyList(),
    val isLoadingAiFridgeSuggestions: Boolean = false,
    val aiFridgeSuggestionsInfo: String? = null
)

sealed interface DishesEvent {
    data class IngredientsAddedToShoppingList(
        val message: String,
        val weekStart: LocalDate,
        val previousCheckedKeys: Set<String> = emptySet(),
        val previousManualItems: List<ManualShoppingItem> = emptyList(),
        val addedManualItemIds: List<String> = emptyList()
    ) : DishesEvent
}

class DishesViewModel(
    private val repository: MealRepository,
    private val filterSortDishes: FilterSortDishesUseCase,
    private val fridgeMatch: FridgeMatchUseCase,
    weekFlow: StateFlow<LocalDate>,
    private val fridgeAiRecipeSuggester: FridgeAiRecipeSuggester = FridgeAiRecipeSuggester(),
    private val suggestDishTags: SuggestDishTagsUseCase = SuggestDishTagsUseCase(),
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val selectedTags = MutableStateFlow<Set<String>>(emptySet())
    private val sortOrder = MutableStateFlow(DishSortOrder.LEAST_RECENTLY_EATEN)
    private val fridgeDraft = MutableStateFlow(FridgeDraftState())
    private val modalState = MutableStateFlow(
        DishesModalState(
            editingDishId = savedStateHandle.get<String>(KEY_EDITING_DISH_ID),
            isEditorOpen = savedStateHandle.get<Boolean>(KEY_IS_EDITOR_OPEN) == true,
            pendingImportUrl = savedStateHandle.get<String>(KEY_PENDING_IMPORT_URL),
            pendingImportText = savedStateHandle.get<String>(KEY_PENDING_IMPORT_TEXT),
            focusUrlImport = savedStateHandle.get<Boolean>(KEY_FOCUS_URL_IMPORT) == true
        )
    )
    private var aiSuggestionJob: Job? = null
    private var lastAddedManualItemIds: List<String> = emptyList()
    private var isSavingDish = false
    private var isSchedulingSuggestedRecipe = false

    private fun updateModalState(transform: (DishesModalState) -> DishesModalState) {
        val updated = transform(modalState.value)
        modalState.value = updated
        savedStateHandle[KEY_IS_EDITOR_OPEN] = updated.isEditorOpen
        savedStateHandle[KEY_EDITING_DISH_ID] = updated.editingDishId
        savedStateHandle[KEY_PENDING_IMPORT_URL] = updated.pendingImportUrl
        savedStateHandle[KEY_PENDING_IMPORT_TEXT] = updated.pendingImportText
        savedStateHandle[KEY_FOCUS_URL_IMPORT] = updated.focusUrlImport
    }

    private val _events = MutableSharedFlow<DishesEvent>()
    val events: SharedFlow<DishesEvent> = _events.asSharedFlow()

    val uiState: StateFlow<DishesUiState> = combine(
        query,
        selectedTags,
        sortOrder,
        repository.dishes,
        repository.dayPlans,
        repository.pantryIngredientKeys,
        weekFlow,
        fridgeDraft,
        modalState
    ) { values ->
        val q = values[0] as String
        @Suppress("UNCHECKED_CAST")
        val tags = values[1] as Set<String>
        val sort = values[2] as DishSortOrder
        @Suppress("UNCHECKED_CAST")
        val dishes = values[3] as List<Dish>
        @Suppress("UNCHECKED_CAST")
        val dayPlans = values[4] as Map<LocalDate, DayPlan>
        @Suppress("UNCHECKED_CAST")
        val pantryKeys = values[5] as Set<String>
        val weekStart = values[6] as LocalDate
        val fridge = values[7] as FridgeDraftState
        val modals = values[8] as DishesModalState

        val dishesById = dishes.associateBy { it.id }
        val baseFiltered = filterSortDishes(dishes, q, tags, sort)

        val matchList = if (fridge.isActive && (fridge.selectedIngredients.isNotEmpty() || fridge.includePantry)) {
            fridgeMatch(
                dishes = baseFiltered,
                availableIngredients = fridge.selectedIngredients,
                pantryKeys = pantryKeys,
                includePantry = fridge.includePantry
            )
        } else {
            emptyList()
        }
        val matchById = matchList.associateBy { it.dish.id }
        val finalDishes = if (fridge.isActive && fridge.selectedIngredients.isNotEmpty()) {
            matchList.map { it.dish }
        } else {
            baseFiltered
        }

        val frequentIngredients = dishes
            .flatMap { it.ingredients }
            .filterNot { it.isBasic }
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { IngredientNameNormalizer.canonicalKey(it) to it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key.second }
            .distinctBy { IngredientNameNormalizer.canonicalKey(it) }
            .take(14)

        val resolvedEditingDish = modals.editingDish
            ?: modals.editingDishId?.let { id -> dishesById[id] }

        DishesUiState(
            query = q,
            selectedTags = tags,
            sortOrder = sort,
            allDishes = dishes,
            dishesById = dishesById,
            dayPlans = dayPlans,
            pantryKeys = pantryKeys,
            filteredDishes = finalDishes,
            availableTags = dishes.flatMap { it.tags }.distinct().sorted(),
            selectedWeekStart = weekStart,
            editingDish = resolvedEditingDish,
            isEditorOpen = modals.isEditorOpen,
            pendingImportUrl = modals.pendingImportUrl,
            pendingImportText = modals.pendingImportText,
            pendingImportJson = modals.pendingImportJson,
            pendingSuggestedRecipe = modals.pendingSuggestedRecipe,
            focusUrlImportInEditor = modals.focusUrlImport,
            dishToSchedule = modals.dishToSchedule,
            cookingDish = modals.cookingDish?.let { dishesById[it.id] ?: it },
            isFridgeMatchMode = fridge.isActive,
            selectedFridgeIngredients = fridge.selectedIngredients,
            includePantryInFridge = fridge.includePantry,
            suggestedFridgeIngredients = frequentIngredients,
            fridgeMatchResults = matchById,
            aiFridgeSuggestions = fridge.aiSuggestions,
            isLoadingAiFridgeSuggestions = fridge.isLoadingAiSuggestions,
            aiFridgeSuggestionsInfo = fridge.aiSuggestionsInfo
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DishesUiState(selectedWeekStart = weekFlow.value)
    )

    fun updateQuery(value: String) {
        query.value = value
    }

    fun toggleTag(tag: String) {
        selectedTags.value = selectedTags.value.toMutableSet().apply {
            if (contains(tag)) remove(tag) else add(tag)
        }
    }

    fun toggleSortOrder() {
        sortOrder.value = when (sortOrder.value) {
            DishSortOrder.LEAST_RECENTLY_EATEN -> DishSortOrder.ALPHABETICAL
            DishSortOrder.ALPHABETICAL -> DishSortOrder.LEAST_RECENTLY_EATEN
        }
    }

    fun toggleFridgeMatchMode() {
        val current = fridgeDraft.value
        fridgeDraft.value = current.copy(isActive = !current.isActive)
    }

    fun toggleFridgeIngredient(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val current = fridgeDraft.value.selectedIngredients
        val canonical = IngredientNameNormalizer.canonicalKey(trimmed)
        val existing = current.firstOrNull { IngredientNameNormalizer.canonicalKey(it) == canonical }
        val updated = if (existing != null) current - existing else current + trimmed
        if (updated.isEmpty()) {
            aiSuggestionJob?.cancel()
            fridgeDraft.value = fridgeDraft.value.copy(
                selectedIngredients = emptySet(),
                aiSuggestions = emptyList(),
                isLoadingAiSuggestions = false,
                aiSuggestionsInfo = null
            )
        } else {
            fridgeDraft.value = fridgeDraft.value.copy(selectedIngredients = updated)
        }
    }

    fun addCustomFridgeIngredients(raw: String) {
        val parts = raw.split(Regex("""[,;\n]"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.isEmpty()) return
        val updated = fridgeDraft.value.selectedIngredients + parts
        fridgeDraft.value = fridgeDraft.value.copy(selectedIngredients = updated)
    }

    fun toggleIncludePantryInFridge() {
        val current = fridgeDraft.value
        fridgeDraft.value = current.copy(includePantry = !current.includePantry)
    }

    fun clearFridgeIngredients() {
        aiSuggestionJob?.cancel()
        fridgeDraft.value = fridgeDraft.value.copy(
            selectedIngredients = emptySet(),
            aiSuggestions = emptyList(),
            isLoadingAiSuggestions = false,
            aiSuggestionsInfo = null
        )
    }

    fun requestAiFridgeSuggestions() {
        val draft = fridgeDraft.value
        if (draft.selectedIngredients.isEmpty()) return
        aiSuggestionJob?.cancel()
        fridgeDraft.value = draft.copy(
            isLoadingAiSuggestions = true,
            aiSuggestionsInfo = null
        )
        aiSuggestionJob = viewModelScope.launch {
            val pantryKeys = if (draft.includePantry) {
                runCatching { repository.pantryIngredientKeys.first() }.getOrDefault(emptySet())
            } else {
                emptySet()
            }
            val results = fridgeAiRecipeSuggester.suggestRecipes(
                availableIngredients = draft.selectedIngredients,
                pantryKeys = pantryKeys,
                includePantry = draft.includePantry
            )
            val info = when {
                results.isEmpty() -> "Keine passenden Ideen gefunden."
                results.none { it.isFromAi } -> "Lokale Ideen (ohne KI-Verbindung)"
                else -> null
            }
            fridgeDraft.value = fridgeDraft.value.copy(
                aiSuggestions = results,
                isLoadingAiSuggestions = false,
                aiSuggestionsInfo = info
            )
        }
    }

    fun openSuggestedRecipeInEditor(recipe: SuggestedFridgeRecipe) {
        updateModalState {
            it.copy(
                editingDish = null,
                editingDishId = null,
                pendingImportUrl = null,
                pendingImportText = null,
                pendingImportJson = null,
                pendingSuggestedRecipe = recipe,
                focusUrlImport = false,
                isEditorOpen = true
            )
        }
    }

    fun openUrlImportEditor() {
        updateModalState {
            it.copy(
                editingDish = null,
                editingDishId = null,
                pendingImportUrl = null,
                pendingImportText = null,
                pendingImportJson = null,
                pendingSuggestedRecipe = null,
                focusUrlImport = true,
                isEditorOpen = true
            )
        }
    }

    fun scheduleSuggestedRecipeDirectly(recipe: SuggestedFridgeRecipe) {
        val cleanTitle = recipe.title.trim()
        if (cleanTitle.isEmpty()) return
        if (isSchedulingSuggestedRecipe) return
        isSchedulingSuggestedRecipe = true
        viewModelScope.launch {
            try {
                val existing = uiState.value.allDishes.firstOrNull {
                    it.name.trim().equals(cleanTitle, ignoreCase = true)
                }
                val targetDish = existing ?: run {
                    val categoryKey = DishCategory.inferFrom(cleanTitle).key
                    val autoTags = suggestDishTags(
                        dishName = cleanTitle,
                        ingredients = recipe.ingredients,
                        fallbackCategory = categoryKey,
                        prepTimeMinutes = recipe.prepTimeMinutes,
                        proteinGrams = recipe.proteinGrams
                    ).toList()
                    repository.upsertDish(
                        Dish(
                            id = "",
                            name = cleanTitle,
                            ingredients = recipe.ingredients,
                            tags = autoTags,
                            fallbackCategory = categoryKey,
                            prepTimeMinutes = recipe.prepTimeMinutes,
                            kcal = recipe.kcal,
                            proteinGrams = recipe.proteinGrams,
                            instructions = recipe.instructions.trim()
                        )
                    )
                }
                updateModalState { it.copy(dishToSchedule = targetDish) }
            } finally {
                isSchedulingSuggestedRecipe = false
            }
        }
    }

    fun toggleDishCraving(dishId: String) {
        viewModelScope.launch {
            repository.toggleDishCraving(dishId)
        }
    }

    fun addDishIngredientsToShoppingList(dish: Dish, portionMultiplier: Double = 1.0) {
        viewModelScope.launch {
            val currentWeek = LocalDate.now().startOfWeekMonday()
            val addedIds = if (repository is FirestoreMealRepository) {
                repository.addDishIngredientsReturningIds(dish, portionMultiplier)
            } else {
                val beforeIds = runCatching { repository.manualShoppingItems.first() }
                    .getOrDefault(emptyList())
                    .map { it.id }
                    .toSet()
                val addedCount = repository.addDishIngredientsToShoppingList(dish, portionMultiplier)
                if (addedCount > 0) {
                    runCatching { repository.manualShoppingItems.first() }
                        .getOrDefault(emptyList())
                        .map { it.id }
                        .filter { it !in beforeIds }
                } else {
                    emptyList()
                }
            }
            if (addedIds.isNotEmpty()) {
                lastAddedManualItemIds = addedIds
                val message = if (addedIds.size == 1) {
                    "1 Zutat auf die Einkaufsliste gesetzt"
                } else {
                    "${addedIds.size} Zutaten auf die Einkaufsliste gesetzt"
                }
                _events.emit(
                    DishesEvent.IngredientsAddedToShoppingList(
                        message = message,
                        weekStart = currentWeek,
                        addedManualItemIds = addedIds
                    )
                )
            }
        }
    }

    fun undoAddDishIngredients(
        weekStart: LocalDate,
        previousCheckedKeys: Set<String>,
        previousManualItems: List<ManualShoppingItem>,
        addedManualItemIds: List<String> = lastAddedManualItemIds
    ) {
        val idsToRemove = addedManualItemIds.ifEmpty { lastAddedManualItemIds }
        if (idsToRemove.isEmpty()) return
        if (idsToRemove == lastAddedManualItemIds) {
            lastAddedManualItemIds = emptyList()
        }
        viewModelScope.launch {
            if (repository is FirestoreMealRepository) {
                repository.removeManualShoppingItems(idsToRemove)
            } else {
                idsToRemove.forEach { id -> repository.removeManualShoppingItem(id) }
            }
        }
    }

    fun openNewDishEditor() {
        updateModalState {
            it.copy(
                editingDish = null,
                editingDishId = null,
                pendingImportUrl = null,
                pendingImportText = null,
                pendingImportJson = null,
                pendingSuggestedRecipe = null,
                focusUrlImport = false,
                isEditorOpen = true
            )
        }
    }

    fun openImportFromUrl(url: String) {
        openImportFromShare(url = url, text = null)
    }

    fun openImportFromShare(url: String?, text: String?) {
        updateModalState {
            it.copy(
                editingDish = null,
                editingDishId = null,
                pendingImportUrl = url,
                pendingImportText = text,
                pendingImportJson = null,
                pendingSuggestedRecipe = null,
                focusUrlImport = false,
                isEditorOpen = true
            )
        }
    }

    fun openImportFromJson(recipe: ImportedJsonRecipe) {
        updateModalState {
            it.copy(
                editingDish = null,
                editingDishId = null,
                pendingImportUrl = null,
                pendingImportText = null,
                pendingImportJson = recipe,
                pendingSuggestedRecipe = null,
                focusUrlImport = false,
                isEditorOpen = true
            )
        }
    }

    fun openDishEditor(dish: Dish) {
        updateModalState {
            it.copy(
                editingDish = dish,
                editingDishId = dish.id,
                pendingImportUrl = null,
                pendingImportText = null,
                pendingImportJson = null,
                pendingSuggestedRecipe = null,
                focusUrlImport = false,
                isEditorOpen = true
            )
        }
    }

    fun closeDishEditor() {
        updateModalState {
            it.copy(
                isEditorOpen = false,
                editingDish = null,
                editingDishId = null,
                pendingImportUrl = null,
                pendingImportText = null,
                pendingImportJson = null,
                pendingSuggestedRecipe = null,
                focusUrlImport = false
            )
        }
    }

    fun openCooking(dish: Dish) {
        updateModalState { it.copy(cookingDish = dish) }
    }

    fun closeCooking() {
        updateModalState { it.copy(cookingDish = null) }
    }

    fun saveDish(
        existingId: String?,
        name: String,
        ingredients: List<IngredientItem>,
        tags: List<String>,
        lastEatenDate: LocalDate?,
        imageBase64: String? = null,
        fallbackCategory: String = DishCategory.DEFAULT.key,
        prepTimeMinutes: Int? = null,
        kcal: Int? = null,
        proteinGrams: Int? = null,
        recipeUrl: String? = null,
        instructions: String = ""
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        if (isSavingDish) return
        isSavingDish = true

        val resolvedId = existingId?.takeIf { it.isNotBlank() } ?: modalState.value.editingDishId
        val existingDish = modalState.value.editingDish ?: resolvedId?.let { uiState.value.dishesById[it] }
        val existingCraved = existingDish?.cravedBy.orEmpty()
        val resolvedLastEaten = lastEatenDate ?: existingDish?.lastEatenDate
        closeDishEditor()
        viewModelScope.launch {
            try {
                repository.upsertDish(
                    Dish(
                        id = resolvedId.orEmpty(),
                        name = cleanName,
                        ingredients = ingredients,
                        tags = tags,
                        lastEatenDate = resolvedLastEaten,
                        imageBase64 = imageBase64,
                        fallbackCategory = fallbackCategory,
                        prepTimeMinutes = prepTimeMinutes,
                        kcal = kcal,
                        proteinGrams = proteinGrams,
                        recipeUrl = recipeUrl,
                        instructions = instructions,
                        cravedBy = existingCraved
                    )
                )
            } finally {
                isSavingDish = false
            }
        }
    }

    fun deleteDish(dishId: String) {
        closeDishEditor()
        viewModelScope.launch {
            repository.deleteDish(dishId)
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

    companion object {
        private const val KEY_IS_EDITOR_OPEN = "dishes_editor_open"
        private const val KEY_EDITING_DISH_ID = "dishes_editing_dish_id"
        private const val KEY_PENDING_IMPORT_URL = "dishes_pending_import_url"
        private const val KEY_PENDING_IMPORT_TEXT = "dishes_pending_import_text"
        private const val KEY_FOCUS_URL_IMPORT = "dishes_focus_url_import"

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                    return DishesViewModel(
                        repository = container.mealRepository,
                        filterSortDishes = container.filterSortDishesUseCase,
                        fridgeMatch = container.fridgeMatchUseCase,
                        weekFlow = container.selectedWeekStart,
                        fridgeAiRecipeSuggester = container.fridgeAiRecipeSuggester,
                        suggestDishTags = container.suggestDishTagsUseCase,
                        savedStateHandle = extras.createSavedStateHandle()
                    ) as T
                }

                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DishesViewModel(
                        repository = container.mealRepository,
                        filterSortDishes = container.filterSortDishesUseCase,
                        fridgeMatch = container.fridgeMatchUseCase,
                        weekFlow = container.selectedWeekStart,
                        fridgeAiRecipeSuggester = container.fridgeAiRecipeSuggester,
                        suggestDishTags = container.suggestDishTagsUseCase,
                        savedStateHandle = SavedStateHandle()
                    ) as T
                }
            }
    }
}
