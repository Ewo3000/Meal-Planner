package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.AggregatedShoppingItem
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.IngredientCategoryMapper
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.PantryItem
import com.mealplanner.app.domain.model.slotsForDay
import java.text.Collator
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

class AggregateShoppingListUseCase {

    private data class ScaledOccurrence(
        val item: IngredientItem,
        val multiplier: Double
    )

    private data class IngredientBucket(
        val key: String,
        var displayName: String,
        var category: IngredientCategory = IngredientCategory.SONSTIGES,
        val rawKeys: MutableSet<String> = mutableSetOf(),
        val occurrences: MutableList<ScaledOccurrence> = mutableListOf(),
        val sourceDishNames: LinkedHashSet<String> = linkedSetOf()
    )

    operator fun invoke(
        weekStart: LocalDate,
        dayPlans: Map<LocalDate, DayPlan>,
        dishesById: Map<String, Dish>,
        checkedKeys: Set<String>,
        pantryKeys: Set<String>,
        manualItems: List<ManualShoppingItem>,
        fromDate: LocalDate? = null,
        pantryItems: List<PantryItem> = emptyList()
    ): List<AggregatedShoppingItem> {
        val buckets = linkedMapOf<String, IngredientBucket>()

        for (dayOffset in 0L..6L) {
            val date = weekStart.plusDays(dayOffset)
            if (fromDate != null && date.isBefore(fromDate)) continue
            val plan = dayPlans[date] ?: continue
            for (slot in date.slotsForDay()) {
                val mealSlot = plan.slots[slot] ?: continue
                if (mealSlot.isLeftover) continue
                val dish = dishesById[mealSlot.dishId] ?: continue
                val multiplier = mealSlot.portionMultiplier.takeIf { it > 0.0 } ?: 1.0

                for (ingredient in dish.ingredients) {
                    val rawKey = ingredient.normalizedKey
                    val canonicalKey = IngredientNameNormalizer.canonicalKey(ingredient.name)
                    if (canonicalKey.isBlank()) continue
                    val resolvedCategory = if (ingredient.category != IngredientCategory.SONSTIGES) {
                        ingredient.category
                    } else {
                        IngredientCategoryMapper.detectCategory(ingredient.name)
                    }
                    val bucket = buckets.getOrPut(canonicalKey) {
                        IngredientBucket(
                            key = canonicalKey,
                            displayName = ingredient.name.trim(),
                            category = resolvedCategory
                        )
                    }
                    // Prefer plural-looking or longer display name (e.g. "Tomaten" over "Tomate")
                    val candidateName = ingredient.name.trim()
                    if (candidateName.equals(canonicalKey, ignoreCase = true) &&
                        !bucket.displayName.equals(canonicalKey, ignoreCase = true)
                    ) {
                        bucket.displayName = candidateName
                    }
                    if (bucket.category == IngredientCategory.SONSTIGES && resolvedCategory != IngredientCategory.SONSTIGES) {
                        bucket.category = resolvedCategory
                    }
                    if (rawKey.isNotBlank()) bucket.rawKeys.add(rawKey)
                    bucket.rawKeys.add(canonicalKey)
                    bucket.occurrences.add(ScaledOccurrence(ingredient, multiplier))
                    bucket.sourceDishNames.add(dish.name)
                }
            }
        }

        val normalizedPantryKeys = buildSet {
            pantryKeys.forEach { key ->
                add(key)
                val canonical = IngredientNameNormalizer.canonicalKey(key)
                if (canonical.isNotBlank()) add(canonical)
            }
        }

        val pantryByCanonicalKey = buildMap<String, PantryItem> {
            pantryItems.forEach { item ->
                val canonical = IngredientNameNormalizer.canonicalKey(item.key)
                    .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                    .ifBlank { item.key.trim().lowercase(Locale.GERMAN) }
                if (canonical.isNotBlank()) {
                    put(canonical, item)
                }
            }
        }

        val aggregatedFromDishes = buckets.values.map { bucket ->
            val isChecked = bucket.key in checkedKeys || bucket.rawKeys.any { it in checkedKeys }
            val matchedPantry = pantryByCanonicalKey[bucket.key]
                ?: bucket.rawKeys.firstNotNullOfOrNull { pantryByCanonicalKey[it] }
                ?: pantryItems.firstOrNull { item ->
                    IngredientNameNormalizer.matchesPantryKey(bucket.displayName, item.key) ||
                        IngredientNameNormalizer.matchesPantryKey(bucket.key, item.key)
                }
            val isAtHome = if (matchedPantry != null) {
                isPantryCoveringOccurrences(matchedPantry, bucket.occurrences)
            } else {
                bucket.key in normalizedPantryKeys ||
                    bucket.rawKeys.any { it in normalizedPantryKeys } ||
                    normalizedPantryKeys.any { pantryKey ->
                        IngredientNameNormalizer.matchesPantryKey(bucket.displayName, pantryKey) ||
                            IngredientNameNormalizer.matchesPantryKey(bucket.key, pantryKey)
                    }
            }
            AggregatedShoppingItem(
                key = bucket.key,
                name = bucket.displayName,
                amountSummary = summarizeAmounts(bucket.occurrences),
                sourceDishNames = bucket.sourceDishNames.toList(),
                isChecked = isChecked,
                isAtHome = isAtHome,
                isManual = false,
                manualItemId = null,
                category = bucket.category
            )
        }

        val manualAggregated = manualItems.map { item ->
            AggregatedShoppingItem(
                key = "manual:${item.id}",
                name = item.name.trim(),
                amountSummary = item.amount.trim(),
                sourceDishNames = listOf("Manuell"),
                isChecked = item.isChecked,
                isAtHome = false,
                isManual = true,
                manualItemId = item.id,
                category = if (item.category != IngredientCategory.SONSTIGES) {
                    item.category
                } else {
                    IngredientCategoryMapper.detectCategory(item.name)
                }
            )
        }

        val germanCollator = Collator.getInstance(Locale.GERMAN).apply {
            strength = Collator.PRIMARY
        }

        return (aggregatedFromDishes + manualAggregated)
            .sortedWith { a, b -> germanCollator.compare(a.name, b.name) }
    }

    private fun summarizeAmounts(occurrences: List<ScaledOccurrence>): String {
        if (occurrences.isEmpty()) return ""

        val nonBlankAmounts = occurrences.filter {
            it.item.amount.isNotBlank() || it.item.unit.isNotBlank()
        }
        if (nonBlankAmounts.isEmpty()) {
            val totalCount = occurrences.sumOf { it.multiplier }
            return if (totalCount > 1.001) {
                "${IngredientAmountUtils.formatNumber(totalCount)}×"
            } else {
                ""
            }
        }

        val byCanonicalUnit = linkedMapOf<String, MutableList<ScaledOccurrence>>()
        for (occ in nonBlankAmounts) {
            val canonicalUnit = canonicalUnitKey(occ.item.unit)
            byCanonicalUnit.getOrPut(canonicalUnit) { mutableListOf() }.add(occ)
        }

        val unitParts = byCanonicalUnit.entries.map { (canonicalUnit, group) ->
            when (canonicalUnit) {
                BASE_GRAMS -> summarizeConvertibleGroup(
                    group = group,
                    smallUnit = "g",
                    largeUnit = "kg",
                    factorForUnit = { unit -> if (unit.equals("kg", ignoreCase = true)) 1000.0 else 1.0 }
                )
                BASE_MILLILITERS -> summarizeConvertibleGroup(
                    group = group,
                    smallUnit = "ml",
                    largeUnit = "l",
                    factorForUnit = { unit -> if (unit.equals("l", ignoreCase = true)) 1000.0 else 1.0 }
                )
                else -> {
                    val displayUnit = group.firstOrNull { it.item.unit.isNotBlank() }?.item?.unit?.trim().orEmpty()
                    val parsedNumbers = group.map { occ ->
                        IngredientAmountUtils.parseNumber(occ.item.amount)?.times(occ.multiplier)
                    }
                    if (parsedNumbers.all { it != null }) {
                        val sum = parsedNumbers.filterNotNull().sum()
                        val formatted = IngredientAmountUtils.formatNumber(sum)
                        if (displayUnit.isNotEmpty()) "$formatted $displayUnit" else formatted
                    } else {
                        group.map { occ ->
                            val parsed = IngredientAmountUtils.parseNumber(occ.item.amount)
                            if (parsed != null) {
                                val scaled = IngredientAmountUtils.formatNumber(parsed * occ.multiplier)
                                val unit = occ.item.unit.trim()
                                if (unit.isNotEmpty()) "$scaled $unit" else scaled
                            } else {
                                val rawQty = listOf(occ.item.amount.trim(), occ.item.unit.trim())
                                    .filter { it.isNotEmpty() }
                                    .joinToString(" ")
                                if (abs(occ.multiplier - 1.0) > 1e-6 && rawQty.isNotEmpty()) {
                                    "$rawQty (${IngredientAmountUtils.formatNumber(occ.multiplier)}×)"
                                } else {
                                    rawQty
                                }
                            }
                        }.joinToString(" + ")
                    }
                }
            }
        }

        return unitParts.joinToString(" + ")
    }

    private fun summarizeConvertibleGroup(
        group: List<ScaledOccurrence>,
        smallUnit: String,
        largeUnit: String,
        factorForUnit: (String) -> Double
    ): String {
        val parsedBaseValues = group.map { occ ->
            val num = IngredientAmountUtils.parseNumber(occ.item.amount) ?: return@map null
            num * occ.multiplier * factorForUnit(occ.item.unit.trim())
        }
        if (parsedBaseValues.all { it != null }) {
            val totalBase = parsedBaseValues.filterNotNull().sum()
            return if (totalBase >= 1000.0) {
                "${IngredientAmountUtils.formatNumber(totalBase / 1000.0)} $largeUnit"
            } else {
                "${IngredientAmountUtils.formatNumber(totalBase)} $smallUnit"
            }
        }
        return group.mapIndexed { index, occ ->
            val scaledBase = parsedBaseValues[index]
            if (scaledBase != null) {
                if (scaledBase >= 1000.0) {
                    "${IngredientAmountUtils.formatNumber(scaledBase / 1000.0)} $largeUnit"
                } else {
                    "${IngredientAmountUtils.formatNumber(scaledBase)} $smallUnit"
                }
            } else {
                val rawQty = listOf(occ.item.amount.trim(), occ.item.unit.trim())
                    .filter { it.isNotEmpty() }
                    .joinToString(" ")
                if (abs(occ.multiplier - 1.0) > 1e-6 && rawQty.isNotEmpty()) {
                    "$rawQty (${IngredientAmountUtils.formatNumber(occ.multiplier)}×)"
                } else {
                    rawQty
                }
            }
        }.joinToString(" + ")
    }

    private fun canonicalUnitKey(rawUnit: String): String =
        when (rawUnit.trim().lowercase(Locale.GERMAN)) {
            "g", "kg" -> BASE_GRAMS
            "ml", "l" -> BASE_MILLILITERS
            else -> rawUnit.trim().lowercase(Locale.GERMAN)
        }

    private fun isPantryCoveringOccurrences(
        pantry: PantryItem,
        occurrences: List<ScaledOccurrence>
    ): Boolean {
        if (pantry.isStaple) return true
        if (pantry.quantity <= 0.0) return false
        if (occurrences.isEmpty()) return true

        val pantryUnitNorm = PantryQuantityUtils.normalizeUnit(pantry.unit)
        val nonBlank = occurrences.filter { it.item.amount.isNotBlank() || it.item.unit.isNotBlank() }
        if (nonBlank.isEmpty()) {
            return if (PantryQuantityUtils.isCountableUnit(pantryUnitNorm)) {
                val requiredPortions = occurrences.sumOf { it.multiplier }
                pantry.quantity + 1e-6 >= requiredPortions
            } else {
                pantry.quantity > 0.0
            }
        }

        if (PantryQuantityUtils.isWeightUnit(pantryUnitNorm)) {
            val pantryGrams = pantry.quantity * PantryQuantityUtils.weightFactorToGrams(pantryUnitNorm)
            val requiredGrams = nonBlank.map { occ ->
                val occUnit = PantryQuantityUtils.normalizeUnit(occ.item.unit)
                if (!PantryQuantityUtils.isWeightUnit(occUnit)) return@map null
                val num = IngredientAmountUtils.parseNumber(occ.item.amount) ?: return@map null
                num * occ.multiplier * PantryQuantityUtils.weightFactorToGrams(occUnit)
            }
            if (requiredGrams.all { it != null }) {
                return pantryGrams + 1e-6 >= requiredGrams.filterNotNull().sum()
            }
        }

        if (PantryQuantityUtils.isVolumeUnit(pantryUnitNorm)) {
            val pantryMl = pantry.quantity * PantryQuantityUtils.volumeFactorToMl(pantryUnitNorm)
            val requiredMl = nonBlank.map { occ ->
                val occUnit = PantryQuantityUtils.normalizeUnit(occ.item.unit)
                if (!PantryQuantityUtils.isVolumeUnit(occUnit)) return@map null
                val num = IngredientAmountUtils.parseNumber(occ.item.amount) ?: return@map null
                num * occ.multiplier * PantryQuantityUtils.volumeFactorToMl(occUnit)
            }
            if (requiredMl.all { it != null }) {
                return pantryMl + 1e-6 >= requiredMl.filterNotNull().sum()
            }
        }

        val allSameUnit = nonBlank.all { PantryQuantityUtils.normalizeUnit(it.item.unit) == pantryUnitNorm }
        if (allSameUnit) {
            val requiredQty = nonBlank.sumOf { occ ->
                val num = IngredientAmountUtils.parseNumber(occ.item.amount) ?: 1.0
                num * occ.multiplier
            }
            return pantry.quantity + 1e-6 >= requiredQty
        }

        return false
    }

    companion object {
        private const val BASE_GRAMS = "__grams__"
        private const val BASE_MILLILITERS = "__milliliters__"
    }
}

object PantryQuantityUtils {
    fun normalizeUnit(rawUnit: String): String =
        when (rawUnit.trim().lowercase(Locale.GERMAN)) {
            "dose", "dosen" -> "dose"
            "packung", "packungen", "pck", "pkg" -> "packung"
            "glas", "gläser" -> "glas"
            "stück", "stk", "" -> "stück"
            else -> rawUnit.trim().lowercase(Locale.GERMAN)
        }

    fun isWeightUnit(normalizedUnit: String): Boolean =
        normalizedUnit == "g" || normalizedUnit == "kg"

    fun weightFactorToGrams(normalizedUnit: String): Double =
        if (normalizedUnit == "kg") 1000.0 else 1.0

    fun isVolumeUnit(normalizedUnit: String): Boolean =
        normalizedUnit == "ml" || normalizedUnit == "l"

    fun volumeFactorToMl(normalizedUnit: String): Double =
        if (normalizedUnit == "l") 1000.0 else 1.0

    fun isCountableUnit(normalizedUnit: String): Boolean =
        normalizedUnit == "dose" ||
            normalizedUnit == "packung" ||
            normalizedUnit == "glas" ||
            normalizedUnit == "stück"
}
