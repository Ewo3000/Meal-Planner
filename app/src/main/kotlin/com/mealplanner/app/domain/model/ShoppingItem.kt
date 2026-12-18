package com.mealplanner.app.domain.model

data class ManualShoppingItem(
    val id: String,
    val name: String,
    val amount: String = "",
    val isChecked: Boolean = false,
    val category: IngredientCategory = IngredientCategory.SONSTIGES
)

data class AggregatedShoppingItem(
    val key: String,
    val name: String,
    val amountSummary: String,
    val sourceDishNames: List<String>,
    val isChecked: Boolean,
    val isAtHome: Boolean,
    val isManual: Boolean = false,
    val manualItemId: String? = null,
    val category: IngredientCategory = IngredientCategory.SONSTIGES
)
