package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.SlotRef
import com.mealplanner.app.domain.model.isWeekend
import com.mealplanner.app.domain.model.slotsForDay
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.random.Random

data class MagicSlotProposal(
    val slotRef: SlotRef,
    val dish: Dish,
    val cookForTwoDays: Boolean = false
)

class GenerateMagicWeekUseCase {

    fun generate(
        weekStart: LocalDate,
        existingPlans: Map<LocalDate, DayPlan>,
        dishes: List<Dish>,
        includeLeftovers: Boolean = false,
        requiredTags: Set<String> = emptySet(),
        today: LocalDate = LocalDate.now(),
        random: Random = Random.Default
    ): List<MagicSlotProposal> {
        val eligibleDishes = filterByRequiredTags(dishes, requiredTags)
        if (eligibleDishes.isEmpty()) return emptyList()

        val alreadyPlannedDishIds = mutableSetOf<String>()
        for (offset in 0L..6L) {
            val date = weekStart.plusDays(offset)
            existingPlans[date]?.slots?.values?.forEach { alreadyPlannedDishIds.add(it.dishId) }
        }

        val proposals = mutableListOf<MagicSlotProposal>()
        val coveredByLeftover = mutableSetOf<SlotRef>()
        var leftoverBudgetsRemaining = if (includeLeftovers) 2 else 0
        var lastCategory: String? = null

        for (offset in 0L..6L) {
            val date = weekStart.plusDays(offset)
            val existingPlan = existingPlans[date]
            val slots = date.slotsForDay()

            for (slotType in slots) {
                val slotRef = SlotRef(date, slotType)
                val existingSlot = existingPlan?.slotFor(slotType)
                if (existingSlot != null) {
                    val existingDish = dishes.firstOrNull { it.id == existingSlot.dishId }
                    if (existingDish != null && slotType == MealSlotType.DINNER) {
                        lastCategory = existingDish.fallbackCategory
                    }
                    continue
                }
                if (slotRef in coveredByLeftover) continue

                val picked = pickDishForSlot(
                    slotRef = slotRef,
                    dishes = eligibleDishes,
                    usedDishIds = alreadyPlannedDishIds,
                    previousCategory = lastCategory,
                    today = today,
                    random = random
                ) ?: continue

                alreadyPlannedDishIds.add(picked.id)
                if (slotType == MealSlotType.DINNER) {
                    lastCategory = picked.fallbackCategory
                }

                val canPlanLeftover = leftoverBudgetsRemaining > 0 &&
                    !date.isWeekend() &&
                    slotType == MealSlotType.DINNER &&
                    offset < 6L &&
                    picked.tags.any {
                        it.equals("Meal-Prep", ignoreCase = true) ||
                            it.equals("One-Pot", ignoreCase = true)
                    }

                var cookForTwo = false
                if (canPlanLeftover) {
                    val nextDate = date.plusDays(1)
                    val nextSlotType = if (nextDate.isWeekend()) MealSlotType.LUNCH else MealSlotType.DINNER
                    val nextPlan = existingPlans[nextDate]
                    if (nextPlan?.slotFor(nextSlotType) == null) {
                        cookForTwo = true
                        leftoverBudgetsRemaining--
                        coveredByLeftover.add(SlotRef(nextDate, nextSlotType))
                    }
                }

                proposals.add(
                    MagicSlotProposal(
                        slotRef = slotRef,
                        dish = picked,
                        cookForTwoDays = cookForTwo
                    )
                )
            }
        }

        return proposals
    }

    fun rerollSlot(
        slotRef: SlotRef,
        currentProposals: List<MagicSlotProposal>,
        existingPlans: Map<LocalDate, DayPlan>,
        dishes: List<Dish>,
        requiredTags: Set<String> = emptySet(),
        today: LocalDate = LocalDate.now(),
        random: Random = Random.Default
    ): MagicSlotProposal? {
        val eligibleDishes = filterByRequiredTags(dishes, requiredTags)
        if (eligibleDishes.isEmpty()) return null
        val currentProposal = currentProposals.firstOrNull { it.slotRef == slotRef }
        val usedDishIds = mutableSetOf<String>()
        existingPlans.values.forEach { plan ->
            plan.slots.values.forEach { usedDishIds.add(it.dishId) }
        }
        currentProposals.forEach { usedDishIds.add(it.dish.id) }

        val candidates = eligibleDishes.filter { it.id != currentProposal?.dish?.id }
            .ifEmpty { eligibleDishes }

        val picked = pickDishForSlot(
            slotRef = slotRef,
            dishes = candidates,
            usedDishIds = usedDishIds,
            previousCategory = null,
            today = today,
            random = random
        ) ?: return null

        return MagicSlotProposal(
            slotRef = slotRef,
            dish = picked,
            cookForTwoDays = currentProposal?.cookForTwoDays ?: false
        )
    }

    private fun filterByRequiredTags(dishes: List<Dish>, requiredTags: Set<String>): List<Dish> {
        if (requiredTags.isEmpty()) return dishes
        return dishes.filter { dish ->
            requiredTags.all { required ->
                dish.tags.any { it.equals(required, ignoreCase = true) }
            }
        }
    }

    private fun pickDishForSlot(
        slotRef: SlotRef,
        dishes: List<Dish>,
        usedDishIds: Set<String>,
        previousCategory: String?,
        today: LocalDate,
        random: Random
    ): Dish? {
        if (dishes.isEmpty()) return null
        val unused = dishes.filter { it.id !in usedDishIds }
        val pool = unused.ifEmpty { dishes }

        val scored = pool.map { dish ->
            var score = 0.0

            // Reward dishes not eaten recently
            score += when (val last = dish.lastEatenDate) {
                null -> 35.0
                else -> ChronoUnit.DAYS.between(last, today).coerceIn(0L, 45L).toDouble()
            }

            // Reward partner cravings with a strong extra bonus for shared matches
            when {
                dish.cravedBy.size >= 2 -> score += 55.0 + ((dish.cravedBy.size - 2) * 6.0)
                dish.cravedBy.size == 1 -> score += 30.0
            }

            val isBreakfastSlot = slotRef.slotType == MealSlotType.BREAKFAST
            val isBreakfastDish = dish.fallbackCategory == DishCategory.FRUEHSTUECK.key ||
                dish.tags.any { it.equals("Frühstück", ignoreCase = true) || it.equals("Fruehstueck", ignoreCase = true) }

            if (isBreakfastSlot) {
                score += if (isBreakfastDish) 45.0 else -15.0
            } else if (isBreakfastDish) {
                score -= 45.0
            }

            if (!slotRef.date.isWeekend()) {
                val isQuick = dish.tags.any { it.equals("Schnell", ignoreCase = true) } ||
                    (dish.prepTimeMinutes != null && dish.prepTimeMinutes <= 25)
                if (isQuick) score += 12.0
            } else if (!isBreakfastSlot) {
                if (dish.tags.any { it.equals("Wochenende", ignoreCase = true) }) {
                    score += 14.0
                }
            }

            if (previousCategory != null && dish.fallbackCategory == previousCategory) {
                score -= 12.0
            }

            // Small deterministic-friendly jitter so consecutive runs vary nicely
            score += random.nextDouble(0.0, 10.0)

            dish to score
        }.sortedByDescending { it.second }

        val bestScore = scored.first().second
        val topSlice = scored
            .filter { bestScore - it.second <= 15.0 }
            .take(3)
            .ifEmpty { scored.take(1) }
        return topSlice[random.nextInt(topSlice.size)].first
    }
}
