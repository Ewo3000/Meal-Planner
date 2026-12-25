package com.mealplanner.app

import com.mealplanner.app.data.firestore.FirestoreMealRepository
import com.mealplanner.app.data.firestore.ShoppingStateData
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.PantryItem
import com.mealplanner.app.domain.usecase.AggregateShoppingListUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PantryInventoryTest {

    private val aggregateUseCase = AggregateShoppingListUseCase()

    @Test
    fun `shopping list matching checks staple, weight conversion, countable units, and insufficient quantity`() {
        val monday = LocalDate.of(2026, 11, 30)
        val dish = Dish(
            id = "d1",
            name = "Chili",
            ingredients = listOf(
                IngredientItem("Salz", "1", "Prise", isBasic = true),
                IngredientItem("Kidneybohnen", "400", "g"),
                IngredientItem("Kichererbsen", "1", "Dose"),
                IngredientItem("Reis", "500", "g"),
                IngredientItem("Kokosmilch", "200", "ml"),
                IngredientItem("Mais", "2", "Dose")
            )
        )
        val dayPlans = mapOf(
            monday to DayPlan(monday, mapOf(MealSlotType.DINNER to MealSlot("d1")))
        )
        val pantryItems = listOf(
            PantryItem(key = "salz", name = "Salz", quantity = 1.0, unit = "", isStaple = true),
            PantryItem(key = "kidneybohnen", name = "Kidneybohnen", quantity = 1.0, unit = "Dose", isStaple = false),
            PantryItem(key = "kichererbsen", name = "Kichererbsen", quantity = 1.0, unit = "Dose", isStaple = false),
            PantryItem(key = "reis", name = "Reis", quantity = 1.0, unit = "kg", isStaple = false),
            PantryItem(key = "kokosmilch", name = "Kokosmilch", quantity = 0.5, unit = "l", isStaple = false),
            PantryItem(key = "mais", name = "Mais", quantity = 1.0, unit = "Dose", isStaple = false)
        )

        val result = aggregateUseCase(
            weekStart = monday,
            dayPlans = dayPlans,
            dishesById = mapOf("d1" to dish),
            checkedKeys = emptySet(),
            pantryKeys = setOf("mais"), // even if legacy key exists, structured 1.0 < 2.0 Dose must NOT be at home
            manualItems = emptyList(),
            pantryItems = pantryItems
        )

        assertTrue(result.first { it.key == "salz" }.isAtHome)
        assertFalse(result.first { it.key == "kidneybohnen" }.isAtHome)
        assertTrue(result.first { it.key == "kichererbsen" }.isAtHome)
        assertTrue(result.first { it.key == "reis" }.isAtHome)
        assertTrue(result.first { it.key == "kokosmilch" }.isAtHome)
        assertFalse(result.first { it.key == "mais" }.isAtHome)
    }

    @Test
    fun `post-cooking deduction reduces countable and weight items, preserves staples, and is idempotent`() {
        val today = LocalDate.of(2026, 12, 1)
        val yesterday = today.minusDays(1)
        val dish = Dish(
            id = "d1",
            name = "Tomaten-Curry",
            ingredients = listOf(
                IngredientItem("Gehackte Tomaten", "400", "g"),
                IngredientItem("Reis", "250", "g"),
                IngredientItem("Salz", "1", "TL", isBasic = true)
            )
        )
        val dayPlans = mapOf(
            yesterday to DayPlan(
                date = yesterday,
                slots = mapOf(MealSlotType.DINNER to MealSlot("d1", isLeftover = false, portionMultiplier = 2.0))
            ),
            today to DayPlan(
                date = today,
                slots = mapOf(MealSlotType.DINNER to MealSlot("d1", isLeftover = false, portionMultiplier = 1.0))
            )
        )
        val initial = ShoppingStateData(
            pantryKeys = setOf("tomaten", "reis", "salz"),
            pantryItems = listOf(
                PantryItem(key = "tomaten", name = "Gehackte Tomaten", quantity = 3.0, unit = "Dose", isStaple = false),
                PantryItem(key = "reis", name = "Reis", quantity = 1.0, unit = "kg", isStaple = false),
                PantryItem(key = "salz", name = "Salz", quantity = 1.0, unit = "", isStaple = true)
            )
        )

        val afterFirstRun = FirestoreMealRepository.applyPastMealConsumption(
            current = initial,
            dayPlans = dayPlans,
            dishesById = mapOf("d1" to dish),
            today = today
        )

        // 3.0 Dose - (1.0 * 2.0) = 1.0 Dose
        assertEquals(1.0, afterFirstRun.pantryItems.first { it.key == "tomaten" }.quantity, 1e-6)
        // 1.0 kg - (0.25 kg * 2.0) = 0.5 kg
        assertEquals(0.5, afterFirstRun.pantryItems.first { it.key == "reis" }.quantity, 1e-6)
        // Staple untouched
        val salt = afterFirstRun.pantryItems.first { it.key == "salz" }
        assertTrue(salt.isStaple)
        assertEquals(1.0, salt.quantity, 1e-6)
        assertTrue("${yesterday}_DINNER" in afterFirstRun.consumedMealSlots)
        assertFalse("${today}_DINNER" in afterFirstRun.consumedMealSlots)

        // Idempotency: second run must not deduct again
        val afterSecondRun = FirestoreMealRepository.applyPastMealConsumption(
            current = afterFirstRun,
            dayPlans = dayPlans,
            dishesById = mapOf("d1" to dish),
            today = today
        )
        assertEquals(afterFirstRun, afterSecondRun)
    }

    @Test
    fun `post-cooking deduction prunes consumedMealSlots older than 60 days and skips leftovers`() {
        val today = LocalDate.of(2026, 12, 1)
        val yesterday = today.minusDays(1)
        val oldSlot = "${today.minusDays(61)}_DINNER"
        val dish = Dish(
            id = "d1",
            name = "Reste",
            ingredients = listOf(IngredientItem("Kidneybohnen", "1", "Dose"))
        )
        val initial = ShoppingStateData(
            pantryItems = listOf(PantryItem("kidneybohnen", "Kidneybohnen", 2.0, "Dose", isStaple = false)),
            consumedMealSlots = setOf(oldSlot)
        )
        val dayPlans = mapOf(
            yesterday to DayPlan(yesterday, mapOf(MealSlotType.DINNER to MealSlot("d1", isLeftover = true)))
        )

        val updated = FirestoreMealRepository.applyPastMealConsumption(
            current = initial,
            dayPlans = dayPlans,
            dishesById = mapOf("d1" to dish),
            today = today
        )

        assertFalse(oldSlot in updated.consumedMealSlots)
        assertEquals(2.0, updated.pantryItems.first().quantity, 1e-6)
    }

    @Test
    fun `smart normalization and fallback match adjectives, synonyms, and compounds without false positives`() {
        val monday = LocalDate.of(2026, 11, 30)
        val dish = Dish(
            id = "d1",
            name = "Bunte Pfanne",
            ingredients = listOf(
                IngredientItem("große Kartoffeln", "500", "g"),
                IngredientItem("große Zwiebeln", "2", "Stück"),
                IngredientItem("Gemüsezwiebeln", "1", "Stück"),
                IngredientItem("Silberzwiebeln", "1", "Glas"),
                IngredientItem("rote Chilischoten", "2", "Stück"),
                IngredientItem("Reismilch", "200", "ml"),
                IngredientItem("Tomatenmark", "1", "EL")
            )
        )
        val pantryItems = listOf(
            PantryItem(key = "kartoffeln", name = "Kartoffeln", quantity = 2.0, unit = "kg", isStaple = false),
            PantryItem(key = "zwiebeln", name = "Zwiebeln", quantity = 5.0, unit = "Stück", isStaple = false),
            PantryItem(key = "chilischoten", name = "Chilischoten", quantity = 1.0, unit = "", isStaple = true),
            PantryItem(key = "reis", name = "Reis", quantity = 1.0, unit = "kg", isStaple = false),
            PantryItem(key = "tomaten", name = "Tomaten", quantity = 3.0, unit = "Dose", isStaple = false)
        )

        val result = aggregateUseCase(
            weekStart = monday,
            dayPlans = mapOf(monday to DayPlan(monday, mapOf(MealSlotType.DINNER to MealSlot("d1")))),
            dishesById = mapOf("d1" to dish),
            checkedKeys = emptySet(),
            pantryKeys = emptySet(),
            manualItems = emptyList(),
            pantryItems = pantryItems
        )

        assertTrue(result.first { it.name.contains("Kartoffeln", ignoreCase = true) }.isAtHome)
        assertTrue(result.first { it.name.contains("Zwiebeln", ignoreCase = true) }.isAtHome)
        assertFalse(result.first { it.name.contains("Silberzwiebeln", ignoreCase = true) }.isAtHome)
        assertTrue(result.first { it.name.contains("Chilischoten", ignoreCase = true) }.isAtHome)
        assertFalse(result.first { it.name.contains("Reismilch", ignoreCase = true) }.isAtHome)
        assertFalse(result.first { it.name.contains("Tomatenmark", ignoreCase = true) }.isAtHome)
    }
}
