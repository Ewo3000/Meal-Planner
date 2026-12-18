package com.mealplanner.app.domain.repository

import com.mealplanner.app.domain.model.ChefProfile
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.PantryItem
import com.mealplanner.app.domain.model.SlotRef
import com.mealplanner.app.domain.model.SwipeSession
import com.mealplanner.app.domain.model.SwipeVote
import com.mealplanner.app.domain.model.SyncStatus
import com.mealplanner.app.domain.model.startOfWeekMonday
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

interface MealRepository {
    val dishes: Flow<List<Dish>>
    val dayPlans: Flow<Map<LocalDate, DayPlan>>
    val partnerUpdatedDates: StateFlow<Map<LocalDate, Long>>
    val checkedShoppingKeys: Flow<Set<String>>
    val checkedShoppingKeysByWeek: Flow<Map<String, Set<String>>>
    val pantryIngredientKeys: Flow<Set<String>>
    val pantryItems: Flow<List<PantryItem>>
    val manualShoppingItems: Flow<List<ManualShoppingItem>>
    val recentManualExtras: Flow<List<String>>
    val swipeSession: Flow<SwipeSession>
    val chefProfiles: Flow<List<ChefProfile>>
    val syncStatus: StateFlow<SyncStatus>

    fun retrySync()

    suspend fun assignDishToSlot(
        date: LocalDate,
        slot: MealSlotType,
        dishId: String,
        cookForTwoDays: Boolean = false,
        portionMultiplier: Double = 1.0,
        isLeftover: Boolean = false
    )
    suspend fun updateSlotPortionMultiplier(date: LocalDate, slot: MealSlotType, multiplier: Double)
    suspend fun assignBatchSlots(assignments: Map<SlotRef, Pair<String, Boolean>>)
    suspend fun copyWeekPlans(sourceWeekStart: LocalDate, targetWeekStart: LocalDate): Int
    suspend fun clearSlot(date: LocalDate, slot: MealSlotType)
    suspend fun swapDays(firstDate: LocalDate, secondDate: LocalDate)
    suspend fun restoreDayPlan(plan: DayPlan)
    suspend fun restoreDayPlans(firstPlan: DayPlan, secondPlan: DayPlan)

    suspend fun upsertDish(dish: Dish): Dish
    suspend fun toggleDishCraving(dishId: String)
    suspend fun deleteDish(dishId: String)

    suspend fun toggleShoppingItemChecked(
        key: String,
        weekStart: LocalDate = LocalDate.now().startOfWeekMonday()
    )
    suspend fun togglePantryItem(normalizedKey: String)
    suspend fun upsertPantryItem(
        name: String,
        quantity: Double,
        unit: String,
        isStaple: Boolean
    )
    suspend fun adjustPantryItemQuantity(key: String, delta: Double)
    suspend fun removePantryItem(key: String)
    suspend fun processPastMealConsumption()
    suspend fun applyPantryCheckBatch(
        weekStart: LocalDate,
        checkedKeysToAdd: Set<String>,
        pantryKeysToAdd: Set<String>
    )
    suspend fun addManualShoppingItem(name: String, amount: String = "")
    suspend fun addManualShoppingItems(items: List<Pair<String, String>>)
    suspend fun addDishIngredientsToShoppingList(dish: Dish, portionMultiplier: Double = 1.0): Int
    suspend fun toggleManualShoppingItem(id: String)
    suspend fun removeManualShoppingItem(id: String)
    suspend fun clearCheckedShoppingItems(
        weekStart: LocalDate = LocalDate.now().startOfWeekMonday()
    )
    suspend fun restoreShoppingSnapshot(
        weekStart: LocalDate,
        checkedKeys: Set<String>,
        manualItems: List<ManualShoppingItem>
    )

    suspend fun importSampleDishes(): Int

    suspend fun recordSwipeVote(dishId: String, vote: SwipeVote)
    suspend fun undoSwipeVote(dishId: String)
    suspend fun resetSwipeSession()

    suspend fun awardChefProgress(xpDelta: Int, statField: String? = null)
}
