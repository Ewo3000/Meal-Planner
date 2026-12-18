package com.mealplanner.app.domain.model

import androidx.annotation.Keep
import java.time.LocalDate
import java.util.Locale

@Keep
enum class DishCategory(val key: String, val labelDe: String) {
    PASTA("PASTA", "Pasta"),
    BOWL("BOWL", "Bowl"),
    CURRY("CURRY", "Curry"),
    SALAT("SALAT", "Salat"),
    SUPPE("SUPPE", "Suppe"),
    PFANNE("PFANNE", "Pfanne"),
    FRUEHSTUECK("FRUEHSTUECK", "Frühstück"),
    DEFAULT("DEFAULT", "Allgemein");

    companion object {
        fun fromKey(key: String?): DishCategory =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: DEFAULT

        fun inferFrom(name: String, tags: List<String> = emptyList()): DishCategory {
            val haystack = (listOf(name) + tags).joinToString(" ").lowercase(Locale.GERMAN)
            return when {
                "pasta" in haystack || "spaghetti" in haystack || "penne" in haystack ||
                    "rigatoni" in haystack || "nudeln" in haystack || "bolognese" in haystack ||
                    "lasagne" in haystack || "gnocchi" in haystack -> PASTA
                "bowl" in haystack || "poke" in haystack || "wrap" in haystack ||
                    "taco" in haystack || "burrito" in haystack -> BOWL
                "curry" in haystack || "dal" in haystack || "tikka" in haystack ||
                    "masala" in haystack -> CURRY
                "salat" in haystack || "caesar" in haystack -> SALAT
                "suppe" in haystack || "eintopf" in haystack || "ramen" in haystack ||
                    "chili" in haystack -> SUPPE
                "pfanne" in haystack || "stir-fry" in haystack || "wok" in haystack ||
                    "geschnetzeltes" in haystack || "brat" in haystack -> PFANNE
                "frühstück" in haystack || "pancake" in haystack || "porridge" in haystack ||
                    "müsli" in haystack || "shakshuka" in haystack || "omelett" in haystack -> FRUEHSTUECK
                else -> DEFAULT
            }
        }
    }
}

@Keep
data class IngredientItem(
    val name: String,
    val amount: String = "",
    val unit: String = "",
    val isBasic: Boolean = false,
    val category: IngredientCategory = IngredientCategory.SONSTIGES
) {
    val normalizedKey: String
        get() = name.trim().lowercase(Locale.GERMAN)

    fun displayLabel(): String {
        val qty = listOf(amount.trim(), unit.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        return if (qty.isNotEmpty()) "$qty ${name.trim()}" else name.trim()
    }
}

@Keep
data class Dish(
    val id: String,
    val name: String,
    val ingredients: List<IngredientItem>,
    val tags: List<String> = emptyList(),
    val lastEatenDate: LocalDate? = null,
    val imageBase64: String? = null,
    val fallbackCategory: String = DishCategory.DEFAULT.key,
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "local",
    val prepTimeMinutes: Int? = null,
    val kcal: Int? = null,
    val proteinGrams: Int? = null,
    val recipeUrl: String? = null,
    val instructions: String = "",
    val cravedBy: Map<String, String> = emptyMap()
)

object DefaultDishTags {
    val presets: List<String> = listOf(
        "Schnell",
        "High-Protein",
        "Meal-Prep",
        "Vegetarisch",
        "One-Pot",
        "Wochenende",
        "Low-Carb",
        "Grill",
        "Frühstück"
    )
}
