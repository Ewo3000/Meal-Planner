package com.mealplanner.app

import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.resolveNextDayLeftoverSlot
import com.mealplanner.app.domain.usecase.SwapDayPlansUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SwapDaysLogicTest {

    private val swapUseCase = SwapDayPlansUseCase()

    @Test
    fun `swapping two weekdays swaps dinner slots`() {
        val tue = DayPlan(
            date = LocalDate.of(2026, 11, 24),
            slots = mapOf(MealSlotType.DINNER to MealSlot("curry"))
        )
        val thu = DayPlan(
            date = LocalDate.of(2026, 11, 26),
            slots = mapOf(MealSlotType.DINNER to MealSlot("salmon", isLeftover = true))
        )

        val (swappedTue, swappedThu) = swapUseCase(tue, thu)

        assertEquals("salmon", swappedTue.dishIdFor(MealSlotType.DINNER))
        assertEquals(true, swappedTue.slotFor(MealSlotType.DINNER)?.isLeftover)
        assertEquals("curry", swappedThu.dishIdFor(MealSlotType.DINNER))
    }

    @Test
    fun `swapping two weekend days swaps all three slots`() {
        val sat = DayPlan(
            date = LocalDate.of(2026, 11, 28),
            slots = mapOf(
                MealSlotType.BREAKFAST to MealSlot("pancakes"),
                MealSlotType.DINNER to MealSlot("feta")
            )
        )
        val sun = DayPlan(
            date = LocalDate.of(2026, 11, 29),
            slots = mapOf(
                MealSlotType.BREAKFAST to MealSlot("shakshuka"),
                MealSlotType.LUNCH to MealSlot("bolognese"),
                MealSlotType.DINNER to MealSlot("flammkuchen")
            )
        )

        val (swappedSat, swappedSun) = swapUseCase(sat, sun)

        assertEquals("shakshuka", swappedSat.dishIdFor(MealSlotType.BREAKFAST))
        assertEquals("bolognese", swappedSat.dishIdFor(MealSlotType.LUNCH))
        assertEquals("flammkuchen", swappedSat.dishIdFor(MealSlotType.DINNER))

        assertEquals("pancakes", swappedSun.dishIdFor(MealSlotType.BREAKFAST))
        assertNull(swappedSun.dishIdFor(MealSlotType.LUNCH))
        assertEquals("feta", swappedSun.dishIdFor(MealSlotType.DINNER))
    }

    @Test
    fun `swapping weekday and weekend swaps dinner while preserving weekend breakfast and lunch`() {
        val fri = DayPlan(
            date = LocalDate.of(2026, 11, 27),
            slots = emptyMap()
        )
        val sat = DayPlan(
            date = LocalDate.of(2026, 11, 28),
            slots = mapOf(
                MealSlotType.BREAKFAST to MealSlot("pancakes"),
                MealSlotType.LUNCH to MealSlot("soup"),
                MealSlotType.DINNER to MealSlot("feta")
            )
        )

        val (swappedFri, swappedSat) = swapUseCase(fri, sat)

        assertEquals("feta", swappedFri.dishIdFor(MealSlotType.DINNER))
        assertEquals("pancakes", swappedSat.dishIdFor(MealSlotType.BREAKFAST))
        assertEquals("soup", swappedSat.dishIdFor(MealSlotType.LUNCH))
        assertNull(swappedSat.dishIdFor(MealSlotType.DINNER))
    }

    @Test
    fun `resolveNextDayLeftoverSlot applies weekday and weekend transition rules`() {
        val tue = LocalDate.of(2026, 11, 24)
        val sat = LocalDate.of(2026, 11, 28)
        val sun = LocalDate.of(2026, 11, 29)
        val nextMon = LocalDate.of(2026, 11, 30)

        assertEquals(MealSlotType.DINNER, resolveNextDayLeftoverSlot(tue, emptyMap()))
        assertEquals(MealSlotType.LUNCH, resolveNextDayLeftoverSlot(sat, emptyMap()))
        assertEquals(
            MealSlotType.DINNER,
            resolveNextDayLeftoverSlot(sat, mapOf(MealSlotType.LUNCH to MealSlot("occupied")))
        )
        assertEquals(MealSlotType.LUNCH, resolveNextDayLeftoverSlot(sun, emptyMap()))
        assertEquals(MealSlotType.DINNER, resolveNextDayLeftoverSlot(nextMon, emptyMap()))
    }
}
