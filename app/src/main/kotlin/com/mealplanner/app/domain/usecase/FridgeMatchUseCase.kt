package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.Dish
import java.util.Locale

data class FridgeMatchResult(
    val dish: Dish,
    val matchedCount: Int,
    val totalCount: Int,
    val missingIngredientNames: List<String>,
    val matchRatio: Float
)

class FridgeMatchUseCase {

    operator fun invoke(
        dishes: List<Dish>,
        availableIngredients: Set<String>,
        pantryKeys: Set<String> = emptySet(),
        includePantry: Boolean = true
    ): List<FridgeMatchResult> {
        val availableCanonical = buildSet {
            availableIngredients.forEach { raw ->
                val c = IngredientNameNormalizer.canonicalKey(raw)
                if (c.isNotBlank()) add(c)
                val lower = raw.trim().lowercase(Locale.GERMAN)
                if (lower.isNotBlank()) add(lower)
            }
            if (includePantry) {
                pantryKeys.forEach { raw ->
                    val c = IngredientNameNormalizer.canonicalKey(raw)
                    if (c.isNotBlank()) add(c)
                    val lower = raw.trim().lowercase(Locale.GERMAN)
                    if (lower.isNotBlank()) add(lower)
                }
            }
        }

        if (availableCanonical.isEmpty()) return emptyList()

        return dishes.mapNotNull { dish ->
            val relevantIngredients = dish.ingredients
                .filterNot { includePantry && it.isBasic }
                .ifEmpty { dish.ingredients }

            if (relevantIngredients.isEmpty()) return@mapNotNull null

            val missing = mutableListOf<String>()
            var matched = 0

            for (ingredient in relevantIngredients) {
                val rawLower = ingredient.normalizedKey
                val canonical = IngredientNameNormalizer.canonicalKey(ingredient.name)
                val isMatch = rawLower in availableCanonical ||
                    canonical in availableCanonical ||
                    availableCanonical.any { avail ->
                        avail.length >= 3 && (canonical.contains(avail) || avail.contains(canonical))
                    }
                if (isMatch) {
                    matched++
                } else {
                    missing.add(ingredient.name.trim())
                }
            }

            if (matched == 0) return@mapNotNull null

            val total = relevantIngredients.size
            val ratio = matched.toFloat() / total.toFloat()
            FridgeMatchResult(
                dish = dish,
                matchedCount = matched,
                totalCount = total,
                missingIngredientNames = missing,
                matchRatio = ratio
            )
        }.sortedWith(
            compareByDescending<FridgeMatchResult> { it.matchRatio }
                .thenByDescending { it.matchedCount }
                .thenBy { it.missingIngredientNames.size }
                .thenBy { it.dish.name }
        )
    }
}
