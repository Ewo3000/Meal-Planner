package com.mealplanner.app.data.local

import androidx.annotation.Keep
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.IngredientCategoryMapper
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.PantryItem
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Keep
@Serializable
data class IngredientDto(
    val name: String,
    val amount: String = "",
    val unit: String = "",
    val isBasic: Boolean = false,
    val category: String? = null
)

@Keep
@Serializable
data class DishDto(
    val id: String,
    val name: String,
    val ingredients: List<IngredientDto> = emptyList(),
    val tags: List<String> = emptyList(),
    val lastEatenDateIso: String? = null,
    val imageBase64: String? = null,
    val fallbackCategory: String = DishCategory.DEFAULT.key,
    val updatedAt: Long = 0L,
    val updatedBy: String = "local",
    val prepTimeMinutes: Int? = null,
    val kcal: Int? = null,
    val proteinGrams: Int? = null,
    val recipeUrl: String? = null,
    val instructions: String = "",
    val cravedBy: Map<String, String> = emptyMap()
)

@Keep
@Serializable
data class MealSlotDto(
    val dishId: String,
    val isLeftover: Boolean = false,
    val updatedByUserId: String? = null,
    val updatedByInitials: String? = null,
    val updatedAt: Long = 0L,
    val portionMultiplier: Double = 1.0
)

@Keep
@Serializable
data class DayPlanDto(
    val dateIso: String,
    val slots: Map<String, String> = emptyMap(),
    val slotMeta: Map<String, MealSlotDto> = emptyMap(),
    val updatedAt: Long = 0L,
    val updatedBy: String = "local"
)

@Keep
@Serializable
data class ManualShoppingItemDto(
    val id: String,
    val name: String,
    val amount: String = "",
    val isChecked: Boolean = false,
    val category: String? = null
)

@Keep
@Serializable
data class PantryItemDto(
    val key: String,
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = "",
    val isStaple: Boolean = false
)

@Keep
@Serializable
data class WidgetAggregationSourceDto(
    val sourceWeekStartIso: String = "",
    val dishes: List<DishDto> = emptyList(),
    val dayPlans: Map<String, DayPlanDto> = emptyMap(),
    val checkedKeys: Set<String> = emptySet(),
    val checkedKeysByWeek: Map<String, Set<String>> = emptyMap(),
    val pantryKeys: Set<String> = emptySet(),
    val pantryItems: List<PantryItemDto> = emptyList(),
    val manualItems: List<ManualShoppingItemDto> = emptyList()
)

@Keep
@Serializable
data class MealCacheSnapshotDto(
    val schemaVersion: Int = 2,
    val seeded: Boolean = false,
    val householdId: String = "shared_household",
    val dishes: List<DishDto> = emptyList(),
    val dayPlans: Map<String, DayPlanDto> = emptyMap(),
    val checkedShoppingKeys: Set<String> = emptySet(),
    val checkedShoppingKeysByWeek: Map<String, Set<String>> = emptyMap(),
    val pantryIngredientKeys: Set<String> = emptySet(),
    val manualShoppingItems: List<ManualShoppingItemDto> = emptyList()
)

@Keep
@Serializable
data class WidgetDayPlanDto(
    val dateIso: String,
    val breakfastName: String? = null,
    val lunchName: String? = null,
    val dinnerName: String? = null,
    val dinnerDishId: String? = null,
    val dinnerPrepTimeMinutes: Int? = null,
    val dinnerFallbackCategory: String = DishCategory.DEFAULT.key,
    val breakfastIsLeftover: Boolean = false,
    val lunchIsLeftover: Boolean = false,
    val dinnerIsLeftover: Boolean = false,
    val dinnerTags: List<String> = emptyList(),
    val dinnerTopIngredients: List<String> = emptyList()
)

@Keep
@Serializable
data class WidgetShoppingItemDto(
    val key: String,
    val name: String,
    val amountSummary: String = "",
    val emoji: String = "🛒",
    val categoryLabel: String = "",
    val isManual: Boolean = false,
    val manualItemId: String? = null
)

@Keep
@Serializable
data class WidgetCacheSnapshotDto(
    val updatedAt: Long = 0L,
    val days: Map<String, WidgetDayPlanDto> = emptyMap(),
    val shoppingWeekStartIso: String = "",
    val shoppingOpenCount: Int = 0,
    val shoppingItems: List<WidgetShoppingItemDto> = emptyList()
)

data class WidgetCacheDiff(
    val mealsChanged: Boolean,
    val shoppingChanged: Boolean
) {
    val hasChanges: Boolean
        get() = mealsChanged || shoppingChanged
}

fun WidgetCacheSnapshotDto.diffContentFrom(previous: WidgetCacheSnapshotDto?): WidgetCacheDiff {
    if (previous == null) {
        return WidgetCacheDiff(mealsChanged = true, shoppingChanged = true)
    }
    val mealsChanged = days != previous.days
    val shoppingChanged = shoppingWeekStartIso != previous.shoppingWeekStartIso ||
        shoppingOpenCount != previous.shoppingOpenCount ||
        shoppingItems != previous.shoppingItems
    return WidgetCacheDiff(
        mealsChanged = mealsChanged,
        shoppingChanged = shoppingChanged
    )
}

fun IngredientDto.toDomain(): IngredientItem = IngredientItem(
    name = name,
    amount = amount,
    unit = unit,
    isBasic = isBasic,
    category = if (!category.isNullOrBlank()) {
        IngredientCategory.fromKey(category)
    } else {
        IngredientCategoryMapper.detectCategory(name)
    }
)

fun IngredientItem.toDto(): IngredientDto = IngredientDto(
    name = name.trim(),
    amount = amount.trim(),
    unit = unit.trim(),
    isBasic = isBasic,
    category = category.name
)

fun DishDto.toDomain(): Dish = Dish(
    id = id,
    name = name,
    ingredients = ingredients.map { it.toDomain() },
    tags = tags,
    lastEatenDate = lastEatenDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    imageBase64 = imageBase64?.takeIf { it.isNotBlank() },
    fallbackCategory = DishCategory.fromKey(fallbackCategory).key,
    updatedAt = updatedAt,
    updatedBy = updatedBy,
    prepTimeMinutes = prepTimeMinutes,
    kcal = kcal,
    proteinGrams = proteinGrams,
    recipeUrl = recipeUrl?.takeIf { it.isNotBlank() },
    instructions = instructions,
    cravedBy = cravedBy
)

fun Dish.toDto(): DishDto = DishDto(
    id = id,
    name = name.trim(),
    ingredients = ingredients.map { it.toDto() },
    tags = tags.distinct(),
    lastEatenDateIso = lastEatenDate?.toString(),
    imageBase64 = imageBase64?.takeIf { it.isNotBlank() },
    fallbackCategory = DishCategory.fromKey(fallbackCategory).key,
    updatedAt = updatedAt,
    updatedBy = updatedBy,
    prepTimeMinutes = prepTimeMinutes,
    kcal = kcal,
    proteinGrams = proteinGrams,
    recipeUrl = recipeUrl?.takeIf { it.isNotBlank() },
    instructions = instructions,
    cravedBy = cravedBy
)

fun DayPlanDto.toDomain(): DayPlan {
    val parsedDate = LocalDate.parse(dateIso)
    val parsedSlots = buildMap {
        for ((key, meta) in slotMeta) {
            val slotType = runCatching { MealSlotType.valueOf(key) }.getOrNull() ?: continue
            if (meta.dishId.isNotBlank()) {
                put(
                    slotType,
                    MealSlot(
                        dishId = meta.dishId,
                        isLeftover = meta.isLeftover,
                        updatedByUserId = meta.updatedByUserId,
                        updatedByInitials = meta.updatedByInitials,
                        updatedAt = meta.updatedAt,
                        portionMultiplier = meta.portionMultiplier.takeIf { it > 0.0 } ?: 1.0
                    )
                )
            }
        }
        for ((key, value) in slots) {
            val slotType = runCatching { MealSlotType.valueOf(key) }.getOrNull() ?: continue
            if (!containsKey(slotType) && value.isNotBlank()) {
                put(slotType, MealSlot(dishId = value, isLeftover = false, updatedAt = updatedAt))
            }
        }
    }
    return DayPlan(
        date = parsedDate,
        slots = parsedSlots,
        updatedAt = updatedAt,
        updatedBy = updatedBy
    )
}

fun DayPlan.toDto(): DayPlanDto = DayPlanDto(
    dateIso = date.toString(),
    slots = slots.entries.associate { (k, v) -> k.name to v.dishId },
    slotMeta = slots.entries.associate { (k, v) ->
        k.name to MealSlotDto(
            dishId = v.dishId,
            isLeftover = v.isLeftover,
            updatedByUserId = v.updatedByUserId,
            updatedByInitials = v.updatedByInitials,
            updatedAt = v.updatedAt,
            portionMultiplier = v.portionMultiplier
        )
    },
    updatedAt = updatedAt,
    updatedBy = updatedBy
)

fun ManualShoppingItemDto.toDomain(): ManualShoppingItem = ManualShoppingItem(
    id = id,
    name = name,
    amount = amount,
    isChecked = isChecked,
    category = if (!category.isNullOrBlank()) {
        IngredientCategory.fromKey(category)
    } else {
        IngredientCategoryMapper.detectCategory(name)
    }
)

fun ManualShoppingItem.toDto(): ManualShoppingItemDto = ManualShoppingItemDto(
    id = id,
    name = name,
    amount = amount,
    isChecked = isChecked,
    category = category.name
)

fun PantryItemDto.toDomain(): PantryItem = PantryItem(
    key = key,
    name = name,
    quantity = quantity,
    unit = unit,
    isStaple = isStaple
)

fun PantryItem.toDto(): PantryItemDto = PantryItemDto(
    key = key,
    name = name,
    quantity = quantity,
    unit = unit,
    isStaple = isStaple
)
