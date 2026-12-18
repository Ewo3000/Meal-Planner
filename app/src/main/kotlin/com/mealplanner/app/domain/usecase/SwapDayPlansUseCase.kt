package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.isWeekend

class SwapDayPlansUseCase {

    /**
     * - Weekend <-> Weekend: swaps all 3 slots (Breakfast, Lunch, Dinner).
     * - Weekday <-> Weekday: swaps Dinner.
     * - Weekday <-> Weekend: swaps Dinner while preserving Weekend Breakfast & Lunch.
     */
    operator fun invoke(
        firstPlan: DayPlan,
        secondPlan: DayPlan,
        updatedAt: Long = System.currentTimeMillis(),
        updatedBy: String = "local"
    ): Pair<DayPlan, DayPlan> {
        val bothWeekend = firstPlan.date.isWeekend() && secondPlan.date.isWeekend()
        if (bothWeekend) {
            return firstPlan.copy(
                slots = secondPlan.slots,
                updatedAt = updatedAt,
                updatedBy = updatedBy
            ) to secondPlan.copy(
                slots = firstPlan.slots,
                updatedAt = updatedAt,
                updatedBy = updatedBy
            )
        }

        val firstDinner = firstPlan.slots[MealSlotType.DINNER]
        val secondDinner = secondPlan.slots[MealSlotType.DINNER]

        val newFirstSlots = firstPlan.slots.toMutableMap().apply {
            if (secondDinner != null) put(MealSlotType.DINNER, secondDinner)
            else remove(MealSlotType.DINNER)
        }
        val newSecondSlots = secondPlan.slots.toMutableMap().apply {
            if (firstDinner != null) put(MealSlotType.DINNER, firstDinner)
            else remove(MealSlotType.DINNER)
        }

        return firstPlan.copy(
            slots = newFirstSlots,
            updatedAt = updatedAt,
            updatedBy = updatedBy
        ) to secondPlan.copy(
            slots = newSecondSlots,
            updatedAt = updatedAt,
            updatedBy = updatedBy
        )
    }
}
