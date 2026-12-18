package com.mealplanner.app.domain.model

data class SuggestedFridgeRecipe(
    val title: String,
    val prepTimeMinutes: Int? = null,
    val kcal: Int? = null,
    val proteinGrams: Int? = null,
    val ingredients: List<IngredientItem>,
    val instructions: String,
    val matchingIngredients: List<String>,
    val missingIngredients: List<String>,
    val isFromAi: Boolean = false
)
