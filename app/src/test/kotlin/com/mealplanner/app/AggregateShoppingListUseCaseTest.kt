package com.mealplanner.app

import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.usecase.AggregateShoppingListUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AggregateShoppingListUseCaseTest {

    private val useCase = AggregateShoppingListUseCase()

    @Test
    fun `aggregates weekday dinners and weekend slots, skips leftovers, and sums numeric units`() {
        val monday = LocalDate.of(2026, 11, 23)
        val tuesday = LocalDate.of(2026, 11, 24)
        val saturday = LocalDate.of(2026, 11, 28)

        val dishA = Dish(
            id = "a",
            name = "Pasta",
            ingredients = listOf(
                IngredientItem("Kirschtomaten", "250", "g"),
                IngredientItem("Olivenöl", "1", "EL", isBasic = true)
            )
        )
        val dishB = Dish(
            id = "b",
            name = "Shakshuka",
            ingredients = listOf(
                IngredientItem("Kirschtomaten", "150", "g"),
                IngredientItem("Eier", "1,5", "Stück")
            )
        )
        val dishC = Dish(
            id = "c",
            name = "Pancakes",
            ingredients = listOf(
                IngredientItem("Eier", "2,5", "Stück")
            )
        )

        val dayPlans = mapOf(
            monday to DayPlan(
                date = monday,
                // Weekday should ignore BREAKFAST if present and only aggregate DINNER
                slots = mapOf(
                    MealSlotType.BREAKFAST to MealSlot("c"),
                    MealSlotType.DINNER to MealSlot("a")
                )
            ),
            tuesday to DayPlan(
                date = tuesday,
                // Leftover slot must NOT duplicate ingredients
                slots = mapOf(
                    MealSlotType.DINNER to MealSlot("a", isLeftover = true)
                )
            ),
            saturday to DayPlan(
                date = saturday,
                slots = mapOf(
                    MealSlotType.BREAKFAST to MealSlot("c"),
                    MealSlotType.DINNER to MealSlot("b")
                )
            )
        )

        val result = useCase(
            weekStart = monday,
            dayPlans = dayPlans,
            dishesById = mapOf("a" to dishA, "b" to dishB, "c" to dishC),
            checkedKeys = setOf("eier"),
            pantryKeys = setOf("olivenöl"),
            manualItems = listOf(
                ManualShoppingItem(
                    id = "m1",
                    name = "Hafermilch",
                    amount = "2 L",
                    category = IngredientCategory.KUEHLREGAL
                )
            )
        )

        val tomatoes = result.first { it.key == "kirschtomaten" }
        assertEquals("400 g", tomatoes.amountSummary)
        assertEquals(listOf("Pasta", "Shakshuka"), tomatoes.sourceDishNames)
        assertEquals(IngredientCategory.OBST_GEMUESE, tomatoes.category)
        assertFalse(tomatoes.isChecked)
        assertFalse(tomatoes.isAtHome)

        val eggs = result.first { it.key == "eier" }
        assertEquals("4 Stück", eggs.amountSummary)
        assertEquals(IngredientCategory.KUEHLREGAL, eggs.category)
        assertTrue(eggs.isChecked)

        val oil = result.first { it.key == "olivenöl" }
        assertEquals(IngredientCategory.TROCKENSORTIMENT, oil.category)
        assertTrue(oil.isAtHome)

        val manual = result.first { it.isManual }
        assertEquals("Hafermilch", manual.name)
        assertEquals("2 L", manual.amountSummary)
        assertEquals(IngredientCategory.KUEHLREGAL, manual.category)
    }

    @Test
    fun `supports fromDate filter, portion multiplier, unit conversions, and singular-plural merging`() {
        val monday = LocalDate.of(2026, 11, 23)
        val wednesday = LocalDate.of(2026, 11, 25)
        val thursday = LocalDate.of(2026, 11, 26)

        val dishMon = Dish(
            id = "mon",
            name = "Montags-Suppe",
            ingredients = listOf(
                IngredientItem("Sellerie", "200", "g")
            )
        )
        val dishWed = Dish(
            id = "wed",
            name = "Curry",
            ingredients = listOf(
                IngredientItem("Tomate", "500", "g"),
                IngredientItem("Kokosmilch", "200", "ml"),
                IngredientItem("Ei", "2", "Stück")
            )
        )
        val dishThu = Dish(
            id = "thu",
            name = "Chili",
            ingredients = listOf(
                IngredientItem("Tomaten", "1", "kg"),
                IngredientItem("Kokosmilch", "0,5", "l"),
                IngredientItem("Eier", "1", "Stück")
            )
        )

        val dayPlans = mapOf(
            monday to DayPlan(monday, mapOf(MealSlotType.DINNER to MealSlot("mon"))),
            wednesday to DayPlan(wednesday, mapOf(MealSlotType.DINNER to MealSlot("wed", portionMultiplier = 2.0))),
            thursday to DayPlan(thursday, mapOf(MealSlotType.DINNER to MealSlot("thu", portionMultiplier = 1.0)))
        )

        val result = useCase(
            weekStart = monday,
            dayPlans = dayPlans,
            dishesById = mapOf("mon" to dishMon, "wed" to dishWed, "thu" to dishThu),
            checkedKeys = emptySet(),
            pantryKeys = emptySet(),
            manualItems = emptyList(),
            fromDate = wednesday
        )

        // Monday's Sellerie must be excluded by fromDate = Wednesday
        assertFalse(result.any { it.key == "sellerie" })

        // Tomate (500g * 2 = 1kg) + Tomaten (1kg) = 2 kg
        val tomatoes = result.first { it.key == "tomaten" }
        assertEquals("2 kg", tomatoes.amountSummary)

        // Kokosmilch: (200ml * 2 = 400ml) + 0.5l (500ml) = 900 ml
        val coconutMilk = result.first { it.key == "kokosmilch" }
        assertEquals("900 ml", coconutMilk.amountSummary)

        // Ei (2 * 2 = 4) + Eier (1) = 5 Stück
        val eggs = result.first { it.key == "eier" }
        assertEquals("5 Stück", eggs.amountSummary)
    }

    @Test
    fun `excludes standalone slot marked as leftover completely from shopping list`() {
        val monday = LocalDate.of(2026, 11, 23)
        val leftoverDish = Dish(
            id = "leftover",
            name = "Vorgekochtes Chili",
            ingredients = listOf(IngredientItem("Kidneybohnen", "400", "g"))
        )

        val result = useCase(
            weekStart = monday,
            dayPlans = mapOf(
                monday to DayPlan(monday, mapOf(MealSlotType.DINNER to MealSlot("leftover", isLeftover = true)))
            ),
            dishesById = mapOf("leftover" to leftoverDish),
            checkedKeys = emptySet(),
            pantryKeys = emptySet(),
            manualItems = emptyList()
        )

        assertTrue(result.isEmpty())
    }
}
