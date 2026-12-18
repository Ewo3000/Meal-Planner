package com.mealplanner.app

import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.usecase.DishSortOrder
import com.mealplanner.app.domain.usecase.FilterSortDishesUseCase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class FilterSortDishesUseCaseTest {

    private val useCase = FilterSortDishesUseCase()

    private val dishes = listOf(
        Dish(
            id = "recent",
            name = "Tomaten-Pasta",
            ingredients = listOf(IngredientItem("Kirschtomaten"), IngredientItem("Rigatoni")),
            tags = listOf("Schnell", "Vegetarisch"),
            lastEatenDate = LocalDate.of(2026, 11, 20)
        ),
        Dish(
            id = "oldest",
            name = "Stir-Fry",
            ingredients = listOf(IngredientItem("Brokkoli"), IngredientItem("Rindfleisch")),
            tags = listOf("High-Protein", "Schnell"),
            lastEatenDate = LocalDate.of(2026, 11, 1)
        ),
        Dish(
            id = "never",
            name = "Flammkuchen",
            ingredients = listOf(IngredientItem("Flammkuchenteig")),
            tags = listOf("Wochenende", "Schnell"),
            lastEatenDate = null
        )
    )

    @Test
    fun `sorts least recently eaten with null dates first`() {
        val sorted = useCase(
            dishes = dishes,
            query = "",
            selectedTags = emptySet(),
            sortOrder = DishSortOrder.LEAST_RECENTLY_EATEN
        )

        assertEquals(listOf("never", "oldest", "recent"), sorted.map { it.id })
    }

    @Test
    fun `filters by ingredient query and multiple tags`() {
        val byIngredient = useCase(
            dishes = dishes,
            query = "brokkoli",
            selectedTags = emptySet(),
            sortOrder = DishSortOrder.ALPHABETICAL
        )
        assertEquals(listOf("oldest"), byIngredient.map { it.id })

        val byTags = useCase(
            dishes = dishes,
            query = "",
            selectedTags = setOf("Schnell", "Vegetarisch"),
            sortOrder = DishSortOrder.ALPHABETICAL
        )
        assertEquals(listOf("recent"), byTags.map { it.id })
    }

    @Test
    fun `prioritizes shared craving matches before single cravings and normal dishes`() {
        val mixed = listOf(
            Dish(
                id = "normal",
                name = "Normal",
                ingredients = emptyList(),
                lastEatenDate = null
            ),
            Dish(
                id = "single",
                name = "Single Craving",
                ingredients = emptyList(),
                lastEatenDate = LocalDate.of(2026, 11, 10),
                cravedBy = mapOf("u1" to "E")
            ),
            Dish(
                id = "match",
                name = "Shared Match",
                ingredients = emptyList(),
                lastEatenDate = LocalDate.of(2026, 11, 25),
                cravedBy = mapOf("u1" to "E", "u2" to "J")
            )
        )

        val sorted = useCase(
            dishes = mixed,
            query = "",
            selectedTags = emptySet(),
            sortOrder = DishSortOrder.LEAST_RECENTLY_EATEN
        )

        assertEquals(listOf("match", "single", "normal"), sorted.map { it.id })
    }
}
