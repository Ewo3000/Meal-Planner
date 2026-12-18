package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.Dish
import java.text.Collator
import java.util.Locale

enum class DishSortOrder(val labelDe: String) {
    LEAST_RECENTLY_EATEN("Lange nicht gegessen"),
    ALPHABETICAL("A–Z")
}

class FilterSortDishesUseCase {

    operator fun invoke(
        dishes: List<Dish>,
        query: String,
        selectedTags: Set<String>,
        sortOrder: DishSortOrder
    ): List<Dish> {
        val normalizedQuery = query.trim().lowercase(Locale.GERMAN)
        val germanCollator = Collator.getInstance(Locale.GERMAN).apply {
            strength = Collator.PRIMARY
        }

        val filtered = dishes.filter { dish ->
            val matchesTags = selectedTags.isEmpty() || selectedTags.all { tag ->
                dish.tags.any { it.equals(tag, ignoreCase = true) }
            }
            val matchesQuery = normalizedQuery.isEmpty() ||
                dish.name.lowercase(Locale.GERMAN).contains(normalizedQuery) ||
                dish.tags.any { it.lowercase(Locale.GERMAN).contains(normalizedQuery) } ||
                dish.ingredients.any { it.name.lowercase(Locale.GERMAN).contains(normalizedQuery) }
            matchesTags && matchesQuery
        }

        return when (sortOrder) {
            DishSortOrder.LEAST_RECENTLY_EATEN -> filtered.sortedWith { a, b ->
                val tierCompare = cravingTier(b).compareTo(cravingTier(a))
                if (tierCompare != 0) {
                    return@sortedWith tierCompare
                }
                val dateA = a.lastEatenDate
                val dateB = b.lastEatenDate
                when {
                    dateA == null && dateB == null -> germanCollator.compare(a.name, b.name)
                    dateA == null -> -1
                    dateB == null -> 1
                    dateA != dateB -> dateA.compareTo(dateB)
                    else -> germanCollator.compare(a.name, b.name)
                }
            }
            DishSortOrder.ALPHABETICAL -> filtered.sortedWith { a, b ->
                germanCollator.compare(a.name, b.name)
            }
        }
    }

    private fun cravingTier(dish: Dish): Int = when {
        dish.cravedBy.size >= 2 -> 2
        dish.cravedBy.size == 1 -> 1
        else -> 0
    }
}
