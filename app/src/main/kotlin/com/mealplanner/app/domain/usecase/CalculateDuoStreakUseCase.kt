package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.startOfWeekMonday
import java.time.LocalDate

class CalculateDuoStreakUseCase {

    operator fun invoke(
        dayPlans: Map<LocalDate, DayPlan>,
        today: LocalDate = LocalDate.now()
    ): Int {
        val plannedMealsByWeekStart: Map<LocalDate, Int> = dayPlans.values
            .groupBy { it.date.startOfWeekMonday() }
            .mapValues { (_, plans) ->
                plans.sumOf { plan ->
                    plan.slots.values.count { it.dishId.isNotBlank() }
                }
            }

        fun isWeekQualified(weekStart: LocalDate): Boolean =
            (plannedMealsByWeekStart[weekStart] ?: 0) >= MIN_PLANNED_PER_WEEK

        val currentWeekStart = today.startOfWeekMonday()
        val startWeek = if (isWeekQualified(currentWeekStart)) {
            currentWeekStart
        } else {
            val previousWeekStart = currentWeekStart.minusWeeks(1)
            if (isWeekQualified(previousWeekStart)) {
                previousWeekStart
            } else {
                return 0
            }
        }

        var streak = 0
        var cursor = startWeek
        while (isWeekQualified(cursor)) {
            streak += 1
            cursor = cursor.minusWeeks(1)
        }
        return streak
    }

    companion object {
        const val MIN_PLANNED_PER_WEEK = 2
    }
}
