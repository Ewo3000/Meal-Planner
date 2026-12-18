package com.mealplanner.app

import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.SlotRef
import com.mealplanner.app.domain.usecase.GenerateMagicWeekUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class GenerateMagicWeekUseCaseTest {

    private val useCase = GenerateMagicWeekUseCase()

    private fun sampleDishes(): List<Dish> = (1..12).map { idx ->
        Dish(
            id = "d$idx",
            name = "Gericht $idx",
            ingredients = emptyList(),
            tags = when (idx) {
                1 -> listOf("Schnell")
                2 -> listOf("Meal-Prep")
                3 -> listOf("Wochenende")
                else -> emptyList()
            },
            fallbackCategory = if (idx == 4) DishCategory.FRUEHSTUECK.key else DishCategory.PASTA.key,
            lastEatenDate = LocalDate.of(2026, 11, 1).plusDays(idx.toLong()),
            cravedBy = if (idx == 5) mapOf("u1" to "AB") else emptyMap()
        )
    }

    @Test
    fun `fills only empty slots without duplicating dishes across the week`() {
        val monday = LocalDate.of(2026, 11, 23)
        val dishes = sampleDishes()
        val existingPlans = mapOf(
            monday to DayPlan(
                date = monday,
                slots = mapOf(MealSlotType.DINNER to MealSlot("d1"))
            )
        )

        val proposals = useCase.generate(
            weekStart = monday,
            existingPlans = existingPlans,
            dishes = dishes,
            includeLeftovers = false,
            today = monday,
            random = Random(42)
        )

        // Mon filled (1), Tue-Fri (4) + Sat (3) + Sun (3) = 10 open slots
        assertEquals(10, proposals.size)
        assertFalse(proposals.any { it.slotRef == SlotRef(monday, MealSlotType.DINNER) })

        val proposedIds = proposals.map { it.dish.id }
        assertFalse("d1" in proposedIds)
        assertEquals(proposedIds.size, proposedIds.distinct().size)
    }

    @Test
    fun `rerollSlot replaces target slot with a different dish`() {
        val monday = LocalDate.of(2026, 11, 23)
        val dishes = sampleDishes()
        val proposals = useCase.generate(
            weekStart = monday,
            existingPlans = emptyMap(),
            dishes = dishes,
            today = monday,
            random = Random(7)
        )
        val target = proposals.first()
        val rerolled = useCase.rerollSlot(
            slotRef = target.slotRef,
            currentProposals = proposals,
            existingPlans = emptyMap(),
            dishes = dishes,
            today = monday,
            random = Random(99)
        )

        assertNotNull(rerolled)
        assertEquals(target.slotRef, rerolled!!.slotRef)
        assertNotEquals(target.dish.id, rerolled.dish.id)
        assertTrue(rerolled.dish.id in dishes.map { it.id })
    }

    @Test
    fun `prefers Frühstück-tagged dishes for weekend breakfast slots`() {
        val monday = LocalDate.of(2026, 11, 23)
        val breakfastByTag = Dish(
            id = "bf-tag",
            name = "Overnight Oats",
            ingredients = emptyList(),
            tags = listOf("Frühstück"),
            fallbackCategory = DishCategory.DEFAULT.key
        )
        val pastaDishes = (1..6).map { idx ->
            Dish(
                id = "pasta-$idx",
                name = "Pasta $idx",
                ingredients = emptyList(),
                fallbackCategory = DishCategory.PASTA.key
            )
        }

        val proposals = useCase.generate(
            weekStart = monday,
            existingPlans = emptyMap(),
            dishes = pastaDishes + breakfastByTag,
            today = monday,
            random = Random(3)
        )

        val saturdayBreakfast = proposals.first {
            it.slotRef == SlotRef(monday.plusDays(5), MealSlotType.BREAKFAST)
        }
        assertEquals("bf-tag", saturdayBreakfast.dish.id)
    }

    @Test
    fun `gives shared craving match clear priority over single craving and normal dishes`() {
        val monday = LocalDate.of(2026, 11, 23)
        val matchDish = Dish(
            id = "match-dish",
            name = "Chili con Carne",
            ingredients = emptyList(),
            lastEatenDate = monday.minusDays(1),
            cravedBy = mapOf("u1" to "E", "u2" to "J")
        )
        val singleCravingDish = Dish(
            id = "single-dish",
            name = "Bowl",
            ingredients = emptyList(),
            lastEatenDate = monday.minusDays(10),
            cravedBy = mapOf("u1" to "E")
        )
        val normalDishes = (1..4).map { idx ->
            Dish(
                id = "normal-$idx",
                name = "Normal $idx",
                ingredients = emptyList(),
                lastEatenDate = monday.minusDays(10)
            )
        }

        val proposals = useCase.generate(
            weekStart = monday,
            existingPlans = emptyMap(),
            dishes = normalDishes + singleCravingDish + matchDish,
            today = monday,
            random = Random(1)
        )

        assertEquals("match-dish", proposals.first().dish.id)
    }

    @Test
    fun `filters Magic Week proposals and slot rerolls by requiredTags`() {
        val monday = LocalDate.of(2026, 11, 23)
        val dishes = listOf(
            Dish(id = "hp1", name = "Lachs-Bowl", ingredients = emptyList(), tags = listOf("High-Protein", "Schnell")),
            Dish(id = "hp2", name = "Skyr-Pancakes", ingredients = emptyList(), tags = listOf("High-Protein", "Frühstück")),
            Dish(id = "hp3", name = "Hähnchen-Curry", ingredients = emptyList(), tags = listOf("High-Protein", "One-Pot")),
            Dish(id = "other", name = "Butter-Nudeln", ingredients = emptyList(), tags = listOf("Vegetarisch"))
        )

        val proposals = useCase.generate(
            weekStart = monday,
            existingPlans = emptyMap(),
            dishes = dishes,
            requiredTags = setOf("High-Protein"),
            today = monday,
            random = Random(5)
        )

        assertTrue(proposals.isNotEmpty())
        assertTrue(proposals.all { proposal -> proposal.dish.tags.any { it.equals("High-Protein", ignoreCase = true) } })
        assertFalse(proposals.any { it.dish.id == "other" })

        val target = proposals.first()
        val rerolled = useCase.rerollSlot(
            slotRef = target.slotRef,
            currentProposals = proposals,
            existingPlans = emptyMap(),
            dishes = dishes,
            requiredTags = setOf("High-Protein"),
            today = monday,
            random = Random(11)
        )
        assertNotNull(rerolled)
        assertTrue(rerolled!!.dish.tags.any { it.equals("High-Protein", ignoreCase = true) })
        assertNotEquals("other", rerolled.dish.id)

        val emptyProposals = useCase.generate(
            weekStart = monday,
            existingPlans = emptyMap(),
            dishes = dishes,
            requiredTags = setOf("Low-Carb"),
            today = monday,
            random = Random(5)
        )
        assertTrue(emptyProposals.isEmpty())
    }
}
