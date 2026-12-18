package com.mealplanner.app

import com.mealplanner.app.data.firestore.FirestoreMealRepository
import com.mealplanner.app.data.firestore.ShoppingStateData
import com.mealplanner.app.domain.model.AggregatedShoppingItem
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.ui.cooking.ActiveCookingTimer
import com.mealplanner.app.ui.cooking.detectTimerMinutesInText
import com.mealplanner.app.ui.cooking.parseInstructionSteps
import com.mealplanner.app.ui.cooking.tickActiveTimers
import com.mealplanner.app.ui.shopping.ShoppingUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ShoppingAndCookingUpgradesTest {

    @Test
    fun `applyPantryCheckToState batches weekly checked keys and canonicalized pantry keys`() {
        val currentWeek = LocalDate.of(2026, 11, 23)
        val targetWeek = LocalDate.of(2026, 11, 30)
        val initial = ShoppingStateData(
            checkedKeys = setOf("salz"),
            checkedKeysByWeek = mapOf(currentWeek.toString() to setOf("salz")),
            pantryKeys = setOf("olivenöl")
        )

        val updated = FirestoreMealRepository.applyPantryCheckToState(
            current = initial,
            weekStart = targetWeek,
            currentWeek = currentWeek,
            checkedKeysToAdd = setOf("tomaten", "zwiebeln"),
            pantryKeysToAdd = setOf("Knoblauchzehe")
        )

        assertEquals(setOf("salz"), updated.checkedKeysByWeek[currentWeek.toString()])
        assertEquals(setOf("tomaten", "zwiebeln"), updated.checkedKeysByWeek[targetWeek.toString()])
        assertTrue("knoblauchzehen" in updated.pantryKeys)
        assertTrue("olivenöl" in updated.pantryKeys)
    }

    @Test
    fun `ShoppingUiState filters openRecipeItems and omits empty categories`() {
        val state = ShoppingUiState(
            allItems = listOf(
                AggregatedShoppingItem(
                    key = "tomaten",
                    name = "Tomaten",
                    amountSummary = "400 g",
                    sourceDishNames = listOf("Pasta"),
                    category = IngredientCategory.OBST_GEMUESE,
                    isChecked = false,
                    isAtHome = false,
                    isManual = false
                ),
                AggregatedShoppingItem(
                    key = "hafermilch",
                    name = "Hafermilch",
                    amountSummary = "1 l",
                    sourceDishNames = emptyList(),
                    category = IngredientCategory.KUEHLREGAL,
                    isChecked = false,
                    isAtHome = false,
                    isManual = true,
                    manualItemId = "m1"
                ),
                AggregatedShoppingItem(
                    key = "nudeln",
                    name = "Nudeln",
                    amountSummary = "500 g",
                    sourceDishNames = listOf("Pasta"),
                    category = IngredientCategory.TROCKENSORTIMENT,
                    isChecked = true,
                    isAtHome = false,
                    isManual = false
                )
            )
        )

        assertEquals(listOf("tomaten"), state.openRecipeItems.map { it.key })
        assertEquals(
            listOf(IngredientCategory.OBST_GEMUESE, IngredientCategory.KUEHLREGAL),
            state.openItemsByCategory.map { it.first }
        )
    }

    @Test
    fun `detectTimerMinutesInText and tickActiveTimers handle parallel cooking timers`() {
        val step = "Zwiebeln 5 Minuten anschwitzen, dann 1 Stunde köcheln und 12 Min. ziehen lassen."
        assertEquals(listOf(5, 12, 60), detectTimerMinutesInText(step))

        val steps = parseInstructionSteps("1. Vorbereiten.\n\n2. Kochen.")
        assertEquals(2, steps.size)

        val timers = listOf(
            ActiveCookingTimer(id = 1L, label = "5 Min.", totalSeconds = 300, remainingSeconds = 1, isRunning = true),
            ActiveCookingTimer(id = 2L, label = "10 Min.", totalSeconds = 600, remainingSeconds = 120, isRunning = true),
            ActiveCookingTimer(id = 3L, label = "Pausiert", totalSeconds = 60, remainingSeconds = 30, isRunning = false)
        )

        val (ticked, anyFinishedNow) = tickActiveTimers(timers)
        assertTrue(anyFinishedNow)
        assertEquals(0, ticked[0].remainingSeconds)
        assertFalse(ticked[0].isRunning)
        assertEquals(119, ticked[1].remainingSeconds)
        assertTrue(ticked[1].isRunning)
        assertEquals(30, ticked[2].remainingSeconds)

        val (_, secondFinished) = tickActiveTimers(ticked)
        assertFalse(secondFinished)
    }
}
