package com.mealplanner.app

import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.usecase.CalculateDuoStreakUseCase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CalculateDuoStreakUseCaseTest {

    private val useCase = CalculateDuoStreakUseCase()

    private fun planFor(date: LocalDate, vararg slots: MealSlotType): Pair<LocalDate, DayPlan> =
        date to DayPlan(
            date = date,
            slots = slots.associateWith { slot -> MealSlot(dishId = "dish-${date}-${slot.name}") }
        )

    @Test
    fun `consecutive qualified weeks return exact streak count`() {
        val today = LocalDate.of(2026, 6, 17) // Wednesday, KW 25
        val dayPlans = mapOf(
            // Current week (KW 25): 2 planned days
            planFor(LocalDate.of(2026, 6, 15), MealSlotType.DINNER),
            planFor(LocalDate.of(2026, 6, 17), MealSlotType.DINNER),
            // Previous week (KW 24): 2 planned days
            planFor(LocalDate.of(2026, 6, 8), MealSlotType.DINNER),
            planFor(LocalDate.of(2026, 6, 10), MealSlotType.DINNER),
            // Two weeks ago (KW 23): 2 planned meals on weekend
            planFor(LocalDate.of(2026, 6, 6), MealSlotType.LUNCH, MealSlotType.DINNER)
        )

        assertEquals(3, useCase(dayPlans, today))
    }

    @Test
    fun `grace rule on Monday morning preserves streak when current week is empty and previous week qualified`() {
        val mondayMorning = LocalDate.of(2026, 6, 15) // Monday, KW 25 (nothing planned yet)
        val dayPlans = mapOf(
            // KW 24 qualified
            planFor(LocalDate.of(2026, 6, 9), MealSlotType.DINNER),
            planFor(LocalDate.of(2026, 6, 11), MealSlotType.DINNER),
            // KW 23 qualified
            planFor(LocalDate.of(2026, 6, 2), MealSlotType.DINNER),
            planFor(LocalDate.of(2026, 6, 4), MealSlotType.DINNER)
        )

        assertEquals(2, useCase(dayPlans, mondayMorning))

        // Once current week reaches threshold (2 meals), streak increases by +1
        val withCurrentWeekQualified = dayPlans + mapOf(
            planFor(LocalDate.of(2026, 6, 15), MealSlotType.DINNER),
            planFor(LocalDate.of(2026, 6, 16), MealSlotType.DINNER)
        )
        assertEquals(3, useCase(withCurrentWeekQualified, mondayMorning))
    }

    @Test
    fun `gap of an unqualified previous week resets streak to zero when current week is also below threshold`() {
        val today = LocalDate.of(2026, 6, 17) // KW 25
        val dayPlans = mapOf(
            // Current week (KW 25): only 1 meal -> below threshold
            planFor(LocalDate.of(2026, 6, 15), MealSlotType.DINNER),
            // Previous week (KW 24): only 1 meal -> gap!
            planFor(LocalDate.of(2026, 6, 10), MealSlotType.DINNER),
            // Two weeks ago (KW 23): qualified, but broken by KW 24 gap
            planFor(LocalDate.of(2026, 6, 2), MealSlotType.DINNER),
            planFor(LocalDate.of(2026, 6, 4), MealSlotType.DINNER)
        )

        assertEquals(0, useCase(dayPlans, today))
    }

    @Test
    fun `very first planned week returns streak of one`() {
        val today = LocalDate.of(2026, 6, 18) // Thursday, KW 25
        val dayPlans = mapOf(
            planFor(LocalDate.of(2026, 6, 16), MealSlotType.DINNER),
            planFor(LocalDate.of(2026, 6, 18), MealSlotType.DINNER)
        )

        assertEquals(1, useCase(dayPlans, today))
    }

    @Test
    fun `year boundary ISO week 52 to week 1 continues streak seamlessly`() {
        // 2025-12-22 is Monday of ISO 2025-W52; 2025-12-29..2026-01-04 is ISO 2026-W01
        val today = LocalDate.of(2026, 1, 2) // Friday in ISO 2026-W01
        val dayPlans = mapOf(
            // ISO 2026-W01 (spans Dec 29 2025 – Jan 4 2026)
            planFor(LocalDate.of(2025, 12, 30), MealSlotType.DINNER),
            planFor(LocalDate.of(2026, 1, 2), MealSlotType.DINNER),
            // ISO 2025-W52
            planFor(LocalDate.of(2025, 12, 23), MealSlotType.DINNER),
            planFor(LocalDate.of(2025, 12, 25), MealSlotType.DINNER)
        )

        assertEquals(2, useCase(dayPlans, today))
    }

    @Test
    fun `year boundary ISO week 53 to week 1 continues streak seamlessly`() {
        // 2026 has 53 ISO weeks: 2026-12-28..2027-01-03 is ISO 2026-W53; 2027-01-04..2027-01-10 is ISO 2027-W01
        val today = LocalDate.of(2027, 1, 6) // Wednesday in ISO 2027-W01
        val dayPlans = mapOf(
            // ISO 2027-W01
            planFor(LocalDate.of(2027, 1, 4), MealSlotType.DINNER),
            planFor(LocalDate.of(2027, 1, 6), MealSlotType.DINNER),
            // ISO 2026-W53
            planFor(LocalDate.of(2026, 12, 29), MealSlotType.DINNER),
            planFor(LocalDate.of(2027, 1, 2), MealSlotType.DINNER),
            // ISO 2026-W52
            planFor(LocalDate.of(2026, 12, 21), MealSlotType.DINNER),
            planFor(LocalDate.of(2026, 12, 23), MealSlotType.DINNER)
        )

        assertEquals(3, useCase(dayPlans, today))
    }
}
