package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.AggregatedShoppingItem
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.ui.common.DateFormatting
import java.time.LocalDate

object ShoppingListFormatter {

    fun formatAsShareText(
        weekStart: LocalDate,
        openItems: List<AggregatedShoppingItem>,
        categoryOrder: List<IngredientCategory> = IngredientCategory.entries.sortedBy { it.sortOrder },
        fromTodayOnly: Boolean = false
    ): String {
        val range = DateFormatting.weekRangeLabel(weekStart)
        val header = if (fromTodayOnly) {
            "🛒 Einkaufsliste ($range · ab heute)"
        } else {
            "🛒 Einkaufsliste ($range)"
        }
        if (openItems.isEmpty()) {
            return "$header\n\nAlles erledigt!"
        }

        val orderMap = categoryOrder.withIndex().associate { (index, cat) -> cat to index }
        val grouped = openItems.groupBy { it.category }
            .entries
            .sortedBy { orderMap[it.key] ?: it.key.sortOrder }

        return buildString {
            appendLine(header)
            for ((category, items) in grouped) {
                appendLine()
                appendLine("*${category.label}*")
                items.forEach { item ->
                    val emoji = IngredientIconMapper.iconFor(item.name)
                    val amountPart = if (item.amountSummary.isNotBlank()) " (${item.amountSummary})" else ""
                    appendLine("☐ $emoji ${item.name}$amountPart")
                }
            }
        }.trimEnd()
    }
}
