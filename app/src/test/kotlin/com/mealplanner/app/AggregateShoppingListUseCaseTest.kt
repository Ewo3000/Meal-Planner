package com.mealplanner.app

import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.PantryItem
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

    @Test
    fun `keeps color-distinct ingredient varieties separate during shopping aggregation`() {
        val monday = LocalDate.of(2026, 11, 23)
        val tuesday = LocalDate.of(2026, 11, 24)

        val dishA = Dish(
            id = "a",
            name = "Grünes Curry",
            ingredients = listOf(
                IngredientItem("Grüne Bohnen", "250", "g"),
                IngredientItem("Grüne Currypaste", "2", "EL"),
                IngredientItem("Rote Linsen", "150", "g")
            )
        )
        val dishB = Dish(
            id = "b",
            name = "Burrito Bowl",
            ingredients = listOf(
                IngredientItem("Schwarze Bohnen", "1", "Dose"),
                IngredientItem("Rote Currypaste", "1", "EL"),
                IngredientItem("Braune Linsen", "200", "g")
            )
        )

        val result = useCase(
            weekStart = monday,
            dayPlans = mapOf(
                monday to DayPlan(monday, mapOf(MealSlotType.DINNER to MealSlot("a"))),
                tuesday to DayPlan(tuesday, mapOf(MealSlotType.DINNER to MealSlot("b")))
            ),
            dishesById = mapOf("a" to dishA, "b" to dishB),
            checkedKeys = emptySet(),
            pantryKeys = emptySet(),
            manualItems = emptyList()
        )

        assertEquals(6, result.size)
        assertTrue(result.any { it.key == "grüne bohnen" && it.amountSummary == "250 g" })
        assertTrue(result.any { it.key == "schwarze bohnen" && it.amountSummary == "1 Dose" })
        assertTrue(result.any { it.key == "grüne currypaste" && it.amountSummary == "2 EL" })
        assertTrue(result.any { it.key == "rote currypaste" && it.amountSummary == "1 EL" })
        assertTrue(result.any { it.key == "rote linsen" && it.amountSummary == "150 g" })
        assertTrue(result.any { it.key == "braune linsen" && it.amountSummary == "200 g" })
    }

    @Test
    fun `does not mark incompatible pantry units as at home while preserving matching units and staples`() {
        val monday = LocalDate.of(2026, 11, 23)
        val tuesday = LocalDate.of(2026, 11, 24)

        val dishA = Dish(
            id = "a",
            name = "Tomaten-Pfanne",
            ingredients = listOf(
                IngredientItem("Gehackte Tomaten", "800", "g"),
                IngredientItem("Kartoffeln", "1,2", "kg"),
                IngredientItem("Kichererbsen", "4", "Dosen"),
                IngredientItem("Mais", "1", "Dose"),
                IngredientItem("Linsen", "", ""),
                IngredientItem("Salz", "1", "TL")
            )
        )
        val dishB = Dish(
            id = "b",
            name = "Salat",
            ingredients = listOf(
                IngredientItem("Kichererbsen", "400", "g"),
                IngredientItem("Mais", "1", "Dose")
            )
        )

        val pantryItems = listOf(
            PantryItem(key = "gehackte tomaten", name = "Gehackte Tomaten", quantity = 1.0, unit = "Dose", isStaple = false),
            PantryItem(key = "kartoffeln", name = "Kartoffeln", quantity = 1.0, unit = "Stück", isStaple = false),
            PantryItem(key = "kichererbsen", name = "Kichererbsen", quantity = 2.0, unit = "Dose", isStaple = false),
            PantryItem(key = "mais", name = "Mais", quantity = 2.0, unit = "Dose", isStaple = false),
            PantryItem(key = "linsen", name = "Linsen", quantity = 1.0, unit = "Packung", isStaple = false),
            PantryItem(key = "salz", name = "Salz", quantity = 1.0, unit = "", isStaple = true)
        )

        val result = useCase(
            weekStart = monday,
            dayPlans = mapOf(
                monday to DayPlan(monday, mapOf(MealSlotType.DINNER to MealSlot("a"))),
                tuesday to DayPlan(tuesday, mapOf(MealSlotType.DINNER to MealSlot("b")))
            ),
            dishesById = mapOf("a" to dishA, "b" to dishB),
            checkedKeys = emptySet(),
            pantryKeys = emptySet(),
            manualItems = emptyList(),
            pantryItems = pantryItems
        )

        assertFalse(result.first { it.name == "Gehackte Tomaten" }.isAtHome)
        assertFalse(result.first { it.name == "Kartoffeln" }.isAtHome)
        assertFalse(result.first { it.name == "Kichererbsen" }.isAtHome)
        assertTrue(result.first { it.name == "Mais" }.isAtHome)
        assertTrue(result.first { it.name == "Linsen" }.isAtHome)
        assertTrue(result.first { it.name == "Salz" }.isAtHome)
    }

    @Test
    fun `preserves duplicate unparseable amounts and scales parseable amounts in mixed convertible fallback`() {
        val monday = LocalDate.of(2026, 11, 23)
        val tuesday = LocalDate.of(2026, 11, 24)
        val wednesday = LocalDate.of(2026, 11, 25)

        val dishA = Dish(
            id = "a",
            name = "Tofu-Bowl",
            ingredients = listOf(
                IngredientItem("Tofu", "ca. 200", "g"),
                IngredientItem("Knoblauch", "1-2", "Zehen")
            )
        )
        val dishB = Dish(
            id = "b",
            name = "Tofu-Curry",
            ingredients = listOf(
                IngredientItem("Tofu", "ca. 200", "g"),
                IngredientItem("Nudeln", "ca. 150", "g"),
                IngredientItem("Knoblauch", "1-2", "Zehen")
            )
        )
        val dishC = Dish(
            id = "c",
            name = "Pasta",
            ingredients = listOf(
                IngredientItem("Nudeln", "200", "g")
            )
        )

        val result = useCase(
            weekStart = monday,
            dayPlans = mapOf(
                monday to DayPlan(monday, mapOf(MealSlotType.DINNER to MealSlot("a", portionMultiplier = 1.0))),
                tuesday to DayPlan(tuesday, mapOf(MealSlotType.DINNER to MealSlot("b", portionMultiplier = 1.0))),
                wednesday to DayPlan(wednesday, mapOf(MealSlotType.DINNER to MealSlot("c", portionMultiplier = 2.0)))
            ),
            dishesById = mapOf("a" to dishA, "b" to dishB, "c" to dishC),
            checkedKeys = emptySet(),
            pantryKeys = emptySet(),
            manualItems = emptyList()
        )

        val tofu = result.first { it.key == "tofu" }
        assertEquals("ca. 200 g + ca. 200 g", tofu.amountSummary)

        val noodles = result.first { it.key == "nudeln" }
        assertEquals("ca. 150 g + 400 g", noodles.amountSummary)

        val garlic = result.first { it.key == "knoblauch" }
        assertEquals("1-2 Zehen + 1-2 Zehen", garlic.amountSummary)
    }
}
