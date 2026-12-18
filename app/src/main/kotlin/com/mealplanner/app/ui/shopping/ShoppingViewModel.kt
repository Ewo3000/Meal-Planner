package com.mealplanner.app.ui.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mealplanner.app.di.AppContainer
import com.mealplanner.app.domain.model.AggregatedShoppingItem
import com.mealplanner.app.domain.model.AppPreferences
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.PantryItem
import com.mealplanner.app.domain.model.QuickAddChipItem
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.domain.repository.MealRepository
import com.mealplanner.app.domain.repository.SettingsRepository
import com.mealplanner.app.domain.usecase.AggregateShoppingListUseCase
import com.mealplanner.app.domain.usecase.IngredientParser
import com.mealplanner.app.domain.usecase.ShoppingListFormatter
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
import java.util.Locale

enum class ShoppingViewMode {
    LIST,
    PANTRY
}

val defaultQuickAddChips: List<QuickAddChipItem> = listOf(
    QuickAddChipItem("Hafermilch", "🥛"),
    QuickAddChipItem("Bananen", "🍌"),
    QuickAddChipItem("Brot", "🍞"),
    QuickAddChipItem("Kaffee", "☕"),
    QuickAddChipItem("Butter", "🧈"),
    QuickAddChipItem("Eier", "🥚")
)

data class ShoppingUiState(
    val viewMode: ShoppingViewMode = ShoppingViewMode.LIST,
    val selectedWeekStart: LocalDate = LocalDate.now().startOfWeekMonday(),
    val isCurrentWeek: Boolean = true,
    val hidePantryItems: Boolean = true,
    val categoryOrder: List<IngredientCategory> = IngredientCategory.entries.sortedBy { it.sortOrder },
    val recentManualExtras: List<String> = emptyList(),
    val customQuickAddChips: List<QuickAddChipItem> = defaultQuickAddChips,
    val allItems: List<AggregatedShoppingItem> = emptyList(),
    val currentWeekCheckedKeys: Set<String> = emptySet(),
    val rawManualItems: List<ManualShoppingItem> = emptyList(),
    val pantryInventory: List<PantryItem> = emptyList()
) {
    val openToBuyItems: List<AggregatedShoppingItem>
        get() = allItems.filter { !it.isChecked && !it.isAtHome }

    val openRecipeItems: List<AggregatedShoppingItem>
        get() = openToBuyItems.filter { !it.isManual }

    val openItemsByCategory: List<Pair<IngredientCategory, List<AggregatedShoppingItem>>>
        get() {
            val grouped = openToBuyItems.groupBy { it.category }
            val orderedCategories = (categoryOrder + IngredientCategory.entries.filterNot { it in categoryOrder })
            return orderedCategories.mapNotNull { category ->
                val items = grouped[category].orEmpty()
                if (items.isEmpty()) null else category to items
            }
        }

    val pantryItems: List<AggregatedShoppingItem>
        get() = allItems.filter { it.isAtHome && !it.isChecked }

    val checkedItems: List<AggregatedShoppingItem>
        get() = allItems.filter { it.isChecked }

    val openCount: Int
        get() = openToBuyItems.size

    val totalToBuyCount: Int
        get() = openToBuyItems.size + checkedItems.size

    val hiddenPantryCount: Int
        get() = pantryItems.size

    val quickExtraSuggestions: List<QuickAddChipItem>
        get() {
            val openLower = openToBuyItems.map { it.name.trim().lowercase(Locale.GERMAN) }.toSet()
            val customByKey = customQuickAddChips.associateBy { it.name.trim().lowercase(Locale.GERMAN) }
            val recentChips = recentManualExtras.mapNotNull { name ->
                val trimmed = name.trim()
                if (trimmed.isEmpty()) return@mapNotNull null
                val key = trimmed.lowercase(Locale.GERMAN)
                customByKey[key] ?: QuickAddChipItem(name = trimmed, emoji = "")
            }
            return (recentChips + customQuickAddChips)
                .distinctBy { it.name.trim().lowercase(Locale.GERMAN) }
                .filter { it.name.trim().lowercase(Locale.GERMAN) !in openLower }
                .take(10)
        }
}

sealed interface ShoppingEvent {
    data class Cleared(
        val message: String,
        val weekStart: LocalDate,
        val previousCheckedKeys: Set<String>,
        val previousManualItems: List<ManualShoppingItem>
    ) : ShoppingEvent
}

class ShoppingViewModel(
    private val mealRepository: MealRepository,
    private val settingsRepository: SettingsRepository,
    private val aggregateShoppingList: AggregateShoppingListUseCase,
    private val onShiftWeek: (Long) -> Unit,
    private val onJumpCurrentWeek: () -> Unit,
    weekFlow: StateFlow<LocalDate>
) : ViewModel() {

    private val viewMode = MutableStateFlow(ShoppingViewMode.LIST)
    private val _events = MutableSharedFlow<ShoppingEvent>()
    val events: SharedFlow<ShoppingEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            mealRepository.processPastMealConsumption()
        }
    }

    val uiState: StateFlow<ShoppingUiState> = combine(
        viewMode,
        weekFlow,
        mealRepository.dishes,
        mealRepository.dayPlans,
        mealRepository.checkedShoppingKeysByWeek,
        mealRepository.pantryIngredientKeys,
        mealRepository.pantryItems,
        mealRepository.manualShoppingItems,
        mealRepository.recentManualExtras,
        settingsRepository.preferences
    ) { values ->
        val mode = values[0] as ShoppingViewMode
        val weekStart = values[1] as LocalDate
        @Suppress("UNCHECKED_CAST")
        val dishes = values[2] as List<Dish>
        @Suppress("UNCHECKED_CAST")
        val dayPlans = values[3] as Map<LocalDate, DayPlan>
        @Suppress("UNCHECKED_CAST")
        val checkedByWeek = values[4] as Map<String, Set<String>>
        @Suppress("UNCHECKED_CAST")
        val pantryKeys = values[5] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val pantryItems = values[6] as List<PantryItem>
        @Suppress("UNCHECKED_CAST")
        val manualItems = values[7] as List<ManualShoppingItem>
        @Suppress("UNCHECKED_CAST")
        val recentExtras = values[8] as List<String>
        val prefs = values[9] as AppPreferences

        val today = LocalDate.now()
        val isCurrentWeek = weekStart == today.startOfWeekMonday()
        val checkedForWeek = checkedByWeek[weekStart.toString()].orEmpty()
        // "Ab heute" ist stilles Standardverhalten für die aktuelle Woche
        val effectiveFromDate = if (isCurrentWeek) today else null

        val aggregated = aggregateShoppingList(
            weekStart = weekStart,
            dayPlans = dayPlans,
            dishesById = dishes.associateBy { it.id },
            checkedKeys = checkedForWeek,
            pantryKeys = pantryKeys,
            manualItems = manualItems,
            fromDate = effectiveFromDate,
            pantryItems = pantryItems
        )

        ShoppingUiState(
            viewMode = mode,
            selectedWeekStart = weekStart,
            isCurrentWeek = isCurrentWeek,
            hidePantryItems = prefs.hidePantryItems,
            categoryOrder = prefs.categoryOrder,
            recentManualExtras = recentExtras,
            customQuickAddChips = prefs.customQuickAddChips ?: defaultQuickAddChips,
            allItems = aggregated,
            currentWeekCheckedKeys = checkedForWeek,
            rawManualItems = manualItems,
            pantryInventory = pantryItems
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShoppingUiState(selectedWeekStart = weekFlow.value)
    )

    fun setViewMode(mode: ShoppingViewMode) {
        viewMode.value = mode
    }

    fun previousWeek() {
        onShiftWeek(-1L)
    }

    fun nextWeek() {
        onShiftWeek(1L)
    }

    fun jumpToCurrentWeek() {
        onJumpCurrentWeek()
    }

    fun addCustomQuickAddChip(name: String, emoji: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val current = uiState.value.customQuickAddChips
        val updated = (current.filterNot { it.name.equals(cleanName, ignoreCase = true) } +
            QuickAddChipItem(name = cleanName, emoji = emoji.trim()))
        viewModelScope.launch {
            settingsRepository.setCustomQuickAddChips(updated)
        }
    }

    fun removeCustomQuickAddChip(name: String) {
        val current = uiState.value.customQuickAddChips
        val updated = current.filterNot { it.name.equals(name.trim(), ignoreCase = true) }
        viewModelScope.launch {
            settingsRepository.setCustomQuickAddChips(updated)
        }
    }

    fun toggleHidePantryItems() {
        val current = uiState.value.hidePantryItems
        viewModelScope.launch {
            settingsRepository.setHidePantryItems(!current)
        }
    }

    fun updateCategoryOrder(order: List<IngredientCategory>) {
        viewModelScope.launch {
            settingsRepository.setCategoryOrder(order)
        }
    }

    fun toggleItemChecked(item: AggregatedShoppingItem) {
        val weekStart = uiState.value.selectedWeekStart
        viewModelScope.launch {
            if (item.isManual && item.manualItemId != null) {
                mealRepository.toggleManualShoppingItem(item.manualItemId)
            } else {
                mealRepository.toggleShoppingItemChecked(item.key, weekStart)
            }
        }
    }

    fun toggleItemAtHome(item: AggregatedShoppingItem) {
        if (item.isManual) return
        viewModelScope.launch {
            mealRepository.togglePantryItem(item.key)
        }
    }

    fun upsertPantryItem(
        name: String,
        quantity: Double,
        unit: String,
        isStaple: Boolean
    ) {
        viewModelScope.launch {
            mealRepository.upsertPantryItem(
                name = name,
                quantity = quantity,
                unit = unit,
                isStaple = isStaple
            )
        }
    }

    fun adjustPantryItemQuantity(key: String, delta: Double) {
        viewModelScope.launch {
            mealRepository.adjustPantryItemQuantity(key, delta)
        }
    }

    fun removePantryItem(key: String) {
        viewModelScope.launch {
            mealRepository.removePantryItem(key)
        }
    }

    fun applyPantryCheck(
        checkedKeysToAdd: Set<String>,
        pantryKeysToAdd: Set<String>
    ) {
        if (checkedKeysToAdd.isEmpty() && pantryKeysToAdd.isEmpty()) return
        val weekStart = uiState.value.selectedWeekStart
        viewModelScope.launch {
            mealRepository.applyPantryCheckBatch(
                weekStart = weekStart,
                checkedKeysToAdd = checkedKeysToAdd,
                pantryKeysToAdd = pantryKeysToAdd
            )
        }
    }

    fun addSmartManualInput(raw: String) {
        val parsed = IngredientParser.parseSmartPaste(raw)
        if (parsed.isEmpty()) return
        val pairs = parsed.map { item ->
            val qty = listOf(item.amount.trim(), item.unit.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" ")
            item.name.trim() to qty
        }
        viewModelScope.launch {
            mealRepository.addManualShoppingItems(pairs)
        }
    }

    fun addQuickExtra(name: String) {
        viewModelScope.launch {
            mealRepository.addManualShoppingItem(name, "")
        }
    }

    fun removeManualItem(item: AggregatedShoppingItem) {
        val id = item.manualItemId ?: return
        viewModelScope.launch {
            mealRepository.removeManualShoppingItem(id)
        }
    }

    fun clearChecked() {
        val snapshot = uiState.value
        val count = snapshot.checkedItems.size
        viewModelScope.launch {
            mealRepository.clearCheckedShoppingItems(snapshot.selectedWeekStart)
            if (count > 0) {
                _events.emit(
                    ShoppingEvent.Cleared(
                        message = "$count erledigte Artikel zurückgesetzt",
                        weekStart = snapshot.selectedWeekStart,
                        previousCheckedKeys = snapshot.currentWeekCheckedKeys,
                        previousManualItems = snapshot.rawManualItems
                    )
                )
            }
        }
    }

    fun undoClearChecked(
        weekStart: LocalDate,
        previousCheckedKeys: Set<String>,
        previousManualItems: List<ManualShoppingItem>
    ) {
        viewModelScope.launch {
            mealRepository.restoreShoppingSnapshot(
                weekStart = weekStart,
                checkedKeys = previousCheckedKeys,
                manualItems = previousManualItems
            )
        }
    }

    fun formatShareText(): String {
        val snapshot = uiState.value
        return ShoppingListFormatter.formatAsShareText(
            weekStart = snapshot.selectedWeekStart,
            openItems = snapshot.openToBuyItems,
            categoryOrder = snapshot.categoryOrder,
            fromTodayOnly = snapshot.isCurrentWeek
        )
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ShoppingViewModel(
                        mealRepository = container.mealRepository,
                        settingsRepository = container.settingsRepository,
                        aggregateShoppingList = container.aggregateShoppingListUseCase,
                        onShiftWeek = container::shiftSelectedWeek,
                        onJumpCurrentWeek = container::jumpToCurrentWeek,
                        weekFlow = container.selectedWeekStart
                    ) as T
                }
            }
    }
}
