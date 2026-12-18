package com.mealplanner.app

import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.usecase.FridgeMatchUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FridgeMatchUseCaseTest {

    private val useCase = FridgeMatchUseCase()

    @Test
    fun `ranks dishes by match ratio and reports missing ingredients accurately`() {
        val pasta = Dish(
            id = "pasta",
            name = "Tomaten-Pasta",
            ingredients = listOf(
                IngredientItem("Nudeln", "250", "g"),
                IngredientItem("Tomaten", "400", "g"),
                IngredientItem("Olivenöl", "1", "EL", isBasic = true)
            )
        )
        val bowl = Dish(
            id = "bowl",
            name = "Lachs-Bowl",
            ingredients = listOf(
                IngredientItem("Lachsfilet", "300", "g"),
                IngredientItem("Reis", "200", "g"),
                IngredientItem("Avocado", "1", "Stück"),
                IngredientItem("Gurke", "1", "Stück")
            )
        )

        val results = useCase(
            dishes = listOf(bowl, pasta),
            availableIngredients = setOf("Tomate", "Nudeln", "Lachsfilet"),
            pantryKeys = setOf("olivenöl"),
            includePantry = true
        )

        assertEquals(2, results.size)
        // Pasta has 2/2 non-basic ingredients matched (via singular "Tomate" matching "Tomaten")
        assertEquals("pasta", results[0].dish.id)
        assertEquals(2, results[0].matchedCount)
        assertEquals(2, results[0].totalCount)
        assertTrue(results[0].missingIngredientNames.isEmpty())

        // Bowl has 1/4 matched
        assertEquals("bowl", results[1].dish.id)
        assertEquals(1, results[1].matchedCount)
        assertEquals(listOf("Reis", "Avocado", "Gurke"), results[1].missingIngredientNames)
    }
}
