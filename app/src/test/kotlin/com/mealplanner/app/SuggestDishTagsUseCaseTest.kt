package com.mealplanner.app

import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.usecase.SuggestDishTagsUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestDishTagsUseCaseTest {

    private val useCase = SuggestDishTagsUseCase()

    @Test
    fun `does not suggest Vegetarisch or Low-Carb with fewer than 2 ingredients`() {
        val result = useCase(
            dishName = "Spinat",
            ingredients = listOf(IngredientItem("Spinat", "200", "g"))
        )

        assertFalse("Vegetarisch" in result)
        assertFalse("Low-Carb" in result)
    }

    @Test
    fun `suggests Vegetarisch, High-Protein, and Low-Carb for tofu-broccoli stir-fry`() {
        val result = useCase(
            dishName = "Tofu-Brokkoli-Pfanne",
            ingredients = listOf(
                IngredientItem("Tofu", "250", "g"),
                IngredientItem("Brokkoli", "300", "g"),
                IngredientItem("Sojasauce", "2", "EL", isBasic = true)
            ),
            prepTimeMinutes = 20
        )

        assertTrue("Vegetarisch" in result)
        assertTrue("High-Protein" in result)
        assertTrue("Low-Carb" in result)
        assertTrue("Schnell" in result)
    }

    @Test
    fun `does not false-match ei inside Reis or Olivenöl for High-Protein`() {
        val result = useCase(
            dishName = "Gemüse-Reis",
            ingredients = listOf(
                IngredientItem("Basmatireis", "200", "g"),
                IngredientItem("Zucchini", "1", "Stück"),
                IngredientItem("Olivenöl", "1", "EL", isBasic = true)
            )
        )

        assertTrue("Vegetarisch" in result)
        assertFalse("High-Protein" in result)
        assertFalse("Low-Carb" in result)
    }

    @Test
    fun `suggests High-Protein when proteinGrams is at least 30 or Lachs is present`() {
        val byMacros = useCase(
            dishName = "Gemüsepfanne",
            ingredients = listOf(
                IngredientItem("Zucchini", "1", "Stück"),
                IngredientItem("Paprika", "1", "Stück")
            ),
            proteinGrams = 32
        )
        assertTrue("High-Protein" in byMacros)

        val byFish = useCase(
            dishName = "Lachs mit Spargel",
            ingredients = listOf(
                IngredientItem("Lachsfilet", "300", "g"),
                IngredientItem("Spargel", "400", "g")
            )
        )
        assertTrue("High-Protein" in byFish)
        assertFalse("Vegetarisch" in byFish)
        assertTrue("Low-Carb" in byFish)
    }

    @Test
    fun `suggests Grill and Frühstück accurately`() {
        val grill = useCase(
            dishName = "Halloumi-Gemüse-Spieße",
            ingredients = listOf(
                IngredientItem("Halloumi", "250", "g"),
                IngredientItem("Zucchini", "1", "Stück"),
                IngredientItem("Maiskolben", "2", "Stück")
            )
        )
        assertTrue("Grill" in grill)
        assertTrue("Vegetarisch" in grill)

        val breakfast = useCase(
            dishName = "Beeren-Porridge",
            ingredients = listOf(
                IngredientItem("Haferflocken", "80", "g"),
                IngredientItem("Heidelbeeren", "100", "g")
            ),
            fallbackCategory = DishCategory.FRUEHSTUECK.key
        )
        assertEquals(setOf("Frühstück", "Vegetarisch"), breakfast)
    }
}
