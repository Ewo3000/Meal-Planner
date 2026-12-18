package com.mealplanner.app

import com.mealplanner.app.domain.model.AggregatedShoppingItem
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.usecase.ShoppingListFormatter
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ShoppingListFormatterTest {

    @Test
    fun `formats open shopping items respecting custom category order`() {
        val items = listOf(
            AggregatedShoppingItem(
                key = "tomaten",
                name = "Tomaten",
                amountSummary = "400 g",
                sourceDishNames = listOf("Pasta"),
                isChecked = false,
                isAtHome = false,
                category = IngredientCategory.OBST_GEMUESE
            ),
            AggregatedShoppingItem(
                key = "milch",
                name = "Hafermilch",
                amountSummary = "2 l",
                sourceDishNames = listOf("Manuell"),
                isChecked = false,
                isAtHome = false,
                isManual = true,
                category = IngredientCategory.KUEHLREGAL
            )
        )

        val customOrder = listOf(
            IngredientCategory.KUEHLREGAL,
            IngredientCategory.OBST_GEMUESE,
            IngredientCategory.TROCKENSORTIMENT,
            IngredientCategory.TIEFKUEHL,
            IngredientCategory.SONSTIGES
        )

        val formatted = ShoppingListFormatter.formatAsShareText(
            weekStart = LocalDate.of(2026, 11, 23),
            openItems = items,
            categoryOrder = customOrder,
            fromTodayOnly = true
        )

        assertTrue(formatted.contains("ab heute"))
        val chilledIdx = formatted.indexOf("*Kühlregal*")
        val produceIdx = formatted.indexOf("*Obst & Gemüse*")
        assertTrue(chilledIdx in 0 until produceIdx)
        assertTrue(formatted.contains("Hafermilch (2 l)"))
        assertTrue(formatted.contains("Tomaten (400 g)"))
    }
}
