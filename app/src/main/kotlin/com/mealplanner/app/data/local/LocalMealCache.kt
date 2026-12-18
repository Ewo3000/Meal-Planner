package com.mealplanner.app.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.domain.usecase.AggregateShoppingListUseCase
import com.mealplanner.app.domain.usecase.IngredientIconMapper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

private val Context.mealCacheDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "meal_planner_cache"
)

class LocalMealCache(private val context: Context) {

    private val widgetSnapshotKey = stringPreferencesKey("widget_meal_snapshot_json")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val aggregateShoppingListUseCase = AggregateShoppingListUseCase()
    private val thumbnailFingerprints = ConcurrentHashMap<String, Int>()
    @Volatile
    private var lastWidgetSnapshot: WidgetCacheSnapshotDto? = null

    /**
     * Compact offline snapshot ready for Phase 3 Jetpack Glance Homescreen Widgets.
     */
    val widgetSnapshotFlow: Flow<WidgetCacheSnapshotDto> = context.mealCacheDataStore.data.map { prefs ->
        val raw = prefs[widgetSnapshotKey]
        if (raw.isNullOrBlank()) {
            WidgetCacheSnapshotDto()
        } else {
            runCatching { json.decodeFromString<WidgetCacheSnapshotDto>(raw) }
                .getOrElse { WidgetCacheSnapshotDto() }
        }
    }

    suspend fun mirrorFromFirestore(
        dishes: List<Dish>,
        dayPlans: Map<LocalDate, DayPlan>,
        checkedKeys: Set<String>,
        pantryKeys: Set<String>,
        manualItems: List<ManualShoppingItem>,
        checkedKeysByWeek: Map<String, Set<String>> = emptyMap()
    ): WidgetCacheDiff {
        val now = System.currentTimeMillis()
        val dishesById = dishes.associateBy { it.id }
        val currentWeekStart = LocalDate.now().startOfWeekMonday()

        val thumbsChanged = saveWidgetThumbnails(dishes)

        val widgetDays = dayPlans.entries.associate { (date, plan) ->
            val dateIso = date.toString()
            val breakfastSlot = plan.slots[MealSlotType.BREAKFAST]
            val lunchSlot = plan.slots[MealSlotType.LUNCH]
            val dinnerSlot = plan.slots[MealSlotType.DINNER]
            val dinnerDish = dinnerSlot?.dishId?.let { dishesById[it] }
            val topIngredients = dinnerDish?.ingredients
                ?.filterNot { it.isBasic }
                ?.map { it.name.trim() }
                ?.filter { it.isNotEmpty() }
                ?.ifEmpty {
                    dinnerDish.ingredients.map { it.name.trim() }.filter { it.isNotEmpty() }
                }
                ?.take(4)
                .orEmpty()

            dateIso to WidgetDayPlanDto(
                dateIso = dateIso,
                breakfastName = breakfastSlot?.dishId?.let { dishesById[it]?.name },
                lunchName = lunchSlot?.dishId?.let { dishesById[it]?.name },
                dinnerName = dinnerDish?.name,
                dinnerDishId = dinnerDish?.id,
                dinnerPrepTimeMinutes = dinnerDish?.prepTimeMinutes,
                dinnerFallbackCategory = dinnerDish?.fallbackCategory ?: DishCategory.DEFAULT.key,
                breakfastIsLeftover = breakfastSlot?.isLeftover ?: false,
                lunchIsLeftover = lunchSlot?.isLeftover ?: false,
                dinnerIsLeftover = dinnerSlot?.isLeftover ?: false,
                dinnerTags = dinnerDish?.tags?.take(3).orEmpty(),
                dinnerTopIngredients = topIngredients
            )
        }

        val aggregatedShopping = aggregateShoppingListUseCase(
            weekStart = currentWeekStart,
            dayPlans = dayPlans,
            dishesById = dishesById,
            checkedKeys = checkedKeys,
            pantryKeys = pantryKeys,
            manualItems = manualItems
        )
        val openShopping = aggregatedShopping
            .filter { !it.isChecked && !it.isAtHome }
            .sortedWith(compareBy({ it.category.sortOrder }, { it.name }))

        val widgetShoppingItems = openShopping.take(15).map { item ->
            WidgetShoppingItemDto(
                key = item.key,
                name = item.name,
                amountSummary = item.amountSummary,
                emoji = IngredientIconMapper.iconFor(item.name),
                categoryLabel = item.category.label,
                isManual = item.isManual,
                manualItemId = item.manualItemId
            )
        }

        val widgetSnapshot = WidgetCacheSnapshotDto(
            updatedAt = now,
            days = widgetDays,
            shoppingWeekStartIso = currentWeekStart.toString(),
            shoppingOpenCount = openShopping.size,
            shoppingItems = widgetShoppingItems
        )

        val previous = lastWidgetSnapshot ?: runCatching {
            context.mealCacheDataStore.data.first()[widgetSnapshotKey]
                ?.takeIf { it.isNotBlank() }
                ?.let { json.decodeFromString<WidgetCacheSnapshotDto>(it) }
        }.getOrNull()

        val snapshotDiff = widgetSnapshot.diffContentFrom(previous)
        val diff = WidgetCacheDiff(
            mealsChanged = snapshotDiff.mealsChanged || thumbsChanged,
            shoppingChanged = snapshotDiff.shoppingChanged
        )

        if (diff.hasChanges) {
            context.mealCacheDataStore.edit { prefs ->
                prefs[widgetSnapshotKey] = json.encodeToString(WidgetCacheSnapshotDto.serializer(), widgetSnapshot)
            }
            lastWidgetSnapshot = widgetSnapshot
        } else {
            lastWidgetSnapshot = previous ?: widgetSnapshot
        }

        return diff
    }

    suspend fun removeWidgetShoppingItemOptimistically(itemKey: String) {
        val current = runCatching { widgetSnapshotFlow.first() }.getOrNull() ?: return
        val remaining = current.shoppingItems.filterNot { it.key == itemKey }
        if (remaining.size == current.shoppingItems.size) return
        val updated = current.copy(
            updatedAt = System.currentTimeMillis(),
            shoppingOpenCount = (current.shoppingOpenCount - 1).coerceAtLeast(0),
            shoppingItems = remaining
        )
        context.mealCacheDataStore.edit { prefs ->
            prefs[widgetSnapshotKey] = json.encodeToString(WidgetCacheSnapshotDto.serializer(), updated)
        }
        lastWidgetSnapshot = updated
    }

    private fun saveWidgetThumbnails(dishes: List<Dish>): Boolean {
        return runCatching {
            val dir = widgetThumbsDir(context).apply { mkdirs() }
            val expectedNames = mutableSetOf<String>()
            val expectedDishIds = mutableSetOf<String>()
            var changed = false
            for (dish in dishes) {
                val b64 = dish.imageBase64?.takeIf { it.isNotBlank() } ?: continue
                val fileName = "${dish.id}.webp"
                expectedNames.add(fileName)
                expectedDishIds.add(dish.id)
                val fingerprint = 31 * b64.hashCode() + b64.length
                val previousFingerprint = thumbnailFingerprints[dish.id]
                val target = File(dir, fileName)
                if (previousFingerprint == fingerprint && target.exists() && target.length() > 0L) {
                    continue
                }
                val bytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: continue
                val shouldWrite = previousFingerprint != null || !target.exists() || target.length() != bytes.size.toLong()
                if (shouldWrite) {
                    target.writeBytes(bytes)
                    changed = true
                }
                thumbnailFingerprints[dish.id] = fingerprint
            }
            thumbnailFingerprints.keys.retainAll(expectedDishIds)
            dir.listFiles()?.forEach { file ->
                if (file.name !in expectedNames && file.delete()) {
                    changed = true
                }
            }
            changed
        }.getOrDefault(false)
    }

    suspend fun clearCache() {
        context.mealCacheDataStore.edit { prefs ->
            prefs.remove(widgetSnapshotKey)
        }
        lastWidgetSnapshot = null
        thumbnailFingerprints.clear()
        runCatching {
            widgetThumbsDir(context).deleteRecursively()
        }
    }

    companion object {
        fun widgetThumbsDir(context: Context): File = File(context.filesDir, "widget_thumbs")

        fun widgetThumbFile(context: Context, dishId: String?): File? {
            if (dishId.isNullOrBlank()) return null
            val file = File(widgetThumbsDir(context), "$dishId.webp")
            return file.takeIf { it.exists() && it.length() > 0L }
        }
    }
}
