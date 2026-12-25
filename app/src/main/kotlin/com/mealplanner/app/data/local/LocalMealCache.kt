package com.mealplanner.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mealplanner.app.MealPlannerApplication
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.PantryItem
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.domain.usecase.AggregateShoppingListUseCase
import com.mealplanner.app.domain.usecase.IngredientIconMapper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

private val Context.mealCacheDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "meal_planner_cache"
)

class LocalMealCache(private val context: Context) {

    private val widgetSnapshotKey = stringPreferencesKey("widget_meal_snapshot_json")
    private val widgetAggregationSourceKey = stringPreferencesKey("widget_aggregation_source_json")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val aggregateShoppingListUseCase = AggregateShoppingListUseCase()
    private val thumbnailFingerprints = ConcurrentHashMap<String, Int>()

    @Volatile
    private var lastWidgetSnapshot: WidgetCacheSnapshotDto? = null

    @Volatile
    private var lastAggregationSource: WidgetAggregationSourceDto? = null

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
        checkedKeysByWeek: Map<String, Set<String>> = emptyMap(),
        pantryItems: List<PantryItem> = emptyList(),
        today: LocalDate = LocalDate.now()
    ): WidgetCacheDiff {
        val now = System.currentTimeMillis()
        val currentWeekStart = today.startOfWeekMonday()

        val thumbsChanged = saveWidgetThumbnails(dishes)

        val widgetSnapshot = buildWidgetSnapshot(
            dishes = dishes,
            dayPlans = dayPlans,
            checkedKeys = checkedKeys,
            checkedKeysByWeek = checkedKeysByWeek,
            pantryKeys = pantryKeys,
            pantryItems = pantryItems,
            manualItems = manualItems,
            today = today,
            updatedAt = now,
            sourceWeekStartIso = currentWeekStart.toString(),
            aggregateShoppingListUseCase = aggregateShoppingListUseCase
        )

        val aggregationSource = buildAggregationSource(
            dishes = dishes,
            dayPlans = dayPlans,
            checkedKeys = checkedKeys,
            checkedKeysByWeek = checkedKeysByWeek,
            pantryKeys = pantryKeys,
            pantryItems = pantryItems,
            manualItems = manualItems,
            today = today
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
        val sourceChanged = lastAggregationSource != aggregationSource

        if (diff.hasChanges || sourceChanged) {
            context.mealCacheDataStore.edit { prefs ->
                if (diff.hasChanges) {
                    prefs[widgetSnapshotKey] = json.encodeToString(WidgetCacheSnapshotDto.serializer(), widgetSnapshot)
                }
                if (sourceChanged) {
                    prefs[widgetAggregationSourceKey] =
                        json.encodeToString(WidgetAggregationSourceDto.serializer(), aggregationSource)
                }
            }
            if (diff.hasChanges) {
                lastWidgetSnapshot = widgetSnapshot
            } else {
                lastWidgetSnapshot = previous ?: widgetSnapshot
            }
            lastAggregationSource = aggregationSource
        } else {
            lastWidgetSnapshot = previous ?: widgetSnapshot
        }

        return diff
    }

    /**
     * Re-aggregates the widget snapshot locally for [today] (e.g. at midnight / Monday rollover)
     * without requiring network access.
     */
    suspend fun reaggregateForToday(today: LocalDate = LocalDate.now()): WidgetCacheDiff {
        val prefs = runCatching { context.mealCacheDataStore.data.first() }.getOrNull()
        val source = lastAggregationSource ?: prefs?.get(widgetAggregationSourceKey)
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { json.decodeFromString<WidgetAggregationSourceDto>(raw) }.getOrNull() }
            ?: return WidgetCacheDiff(mealsChanged = false, shoppingChanged = false)
        lastAggregationSource = source

        val dishes = source.dishes.map { it.toDomain() }
        val dayPlans = source.dayPlans.values
            .mapNotNull { dto -> runCatching { dto.toDomain() }.getOrNull() }
            .associateBy { it.date }
        val pantryItems = source.pantryItems.map { it.toDomain() }
        val manualItems = source.manualItems.map { it.toDomain() }

        val updatedSnapshot = buildWidgetSnapshot(
            dishes = dishes,
            dayPlans = dayPlans,
            checkedKeys = source.checkedKeys,
            checkedKeysByWeek = source.checkedKeysByWeek,
            pantryKeys = source.pantryKeys,
            pantryItems = pantryItems,
            manualItems = manualItems,
            today = today,
            updatedAt = System.currentTimeMillis(),
            sourceWeekStartIso = source.sourceWeekStartIso,
            aggregateShoppingListUseCase = aggregateShoppingListUseCase
        )

        val previous = lastWidgetSnapshot ?: prefs?.get(widgetSnapshotKey)
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { json.decodeFromString<WidgetCacheSnapshotDto>(raw) }.getOrNull() }

        val diff = updatedSnapshot.diffContentFrom(previous)
        if (diff.hasChanges) {
            context.mealCacheDataStore.edit { editablePrefs ->
                editablePrefs[widgetSnapshotKey] =
                    json.encodeToString(WidgetCacheSnapshotDto.serializer(), updatedSnapshot)
            }
            lastWidgetSnapshot = updatedSnapshot
        } else {
            lastWidgetSnapshot = previous ?: updatedSnapshot
        }
        return diff
    }

    suspend fun removeWidgetShoppingItemOptimistically(
        itemKey: String,
        weekIso: String? = null,
        isManual: Boolean = false,
        manualItemId: String? = null
    ) {
        val prefs = runCatching { context.mealCacheDataStore.data.first() }.getOrNull() ?: return
        val current = lastWidgetSnapshot ?: prefs[widgetSnapshotKey]
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { json.decodeFromString<WidgetCacheSnapshotDto>(raw) }.getOrNull() }
            ?: return
        val remaining = current.shoppingItems.filterNot { it.key == itemKey }
        if (remaining.size == current.shoppingItems.size) return

        val updatedSnapshot = current.copy(
            updatedAt = System.currentTimeMillis(),
            shoppingOpenCount = (current.shoppingOpenCount - 1).coerceAtLeast(0),
            shoppingItems = remaining
        )

        val existingSource = lastAggregationSource ?: prefs[widgetAggregationSourceKey]
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { json.decodeFromString<WidgetAggregationSourceDto>(raw) }.getOrNull() }
        val updatedSource = existingSource?.let { src ->
            if (isManual && !manualItemId.isNullOrBlank()) {
                src.copy(
                    manualItems = src.manualItems.map { item ->
                        if (item.id == manualItemId) item.copy(isChecked = true) else item
                    }
                )
            } else {
                val effectiveWeekIso = weekIso?.takeIf { it.isNotBlank() }
                    ?: current.shoppingWeekStartIso.ifBlank { LocalDate.now().startOfWeekMonday().toString() }
                val updatedByWeek = src.checkedKeysByWeek.toMutableMap().apply {
                    put(effectiveWeekIso, (this[effectiveWeekIso].orEmpty()) + itemKey)
                }
                src.copy(
                    checkedKeys = if (effectiveWeekIso == src.sourceWeekStartIso) {
                        src.checkedKeys + itemKey
                    } else {
                        src.checkedKeys
                    },
                    checkedKeysByWeek = updatedByWeek
                )
            }
        }

        context.mealCacheDataStore.edit { editablePrefs ->
            editablePrefs[widgetSnapshotKey] =
                json.encodeToString(WidgetCacheSnapshotDto.serializer(), updatedSnapshot)
            if (updatedSource != null) {
                editablePrefs[widgetAggregationSourceKey] =
                    json.encodeToString(WidgetAggregationSourceDto.serializer(), updatedSource)
            }
        }
        lastWidgetSnapshot = updatedSnapshot
        if (updatedSource != null) {
            lastAggregationSource = updatedSource
        }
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
                val targetValidAndCompact = target.exists() &&
                    target.length() > 0L &&
                    !isThumbnailOversizedOrInvalid(target, MAX_WIDGET_THUMB_PX)
                if (previousFingerprint == fingerprint && targetValidAndCompact) {
                    continue
                }

                val rawBytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: continue
                val compressedBytes = encodeDownscaledWebp(rawBytes, MAX_WIDGET_THUMB_PX) ?: continue
                val shouldWrite = !targetValidAndCompact ||
                    previousFingerprint != null ||
                    target.length() != compressedBytes.size.toLong() ||
                    !runCatching { target.readBytes().contentEquals(compressedBytes) }.getOrDefault(false)

                if (shouldWrite) {
                    target.writeBytes(compressedBytes)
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

    private fun encodeDownscaledWebp(rawBytes: ByteArray, maxDimPx: Int): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = calculateDecodeInSampleSize(
                rawWidth = bounds.outWidth,
                rawHeight = bounds.outHeight,
                maxDimPx = maxDimPx,
                strictlyWithinMax = false
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
        val (targetW, targetH) = calculateScaledDimensions(decoded.width, decoded.height, maxDimPx)
        val scaled = if (targetW > 0 && targetH > 0 && (decoded.width != targetW || decoded.height != targetH)) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        return try {
            val out = ByteArrayOutputStream()
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            val ok = scaled.compress(format, WIDGET_THUMB_WEBP_QUALITY, out)
            if (ok) out.toByteArray() else null
        } finally {
            scaled.recycle()
        }
    }

    suspend fun clearCache() {
        context.mealCacheDataStore.edit { prefs ->
            prefs.remove(widgetSnapshotKey)
            prefs.remove(widgetAggregationSourceKey)
        }
        lastWidgetSnapshot = null
        lastAggregationSource = null
        thumbnailFingerprints.clear()
        runCatching {
            widgetThumbsDir(context).deleteRecursively()
        }
    }

    companion object {
        const val MAX_WIDGET_THUMB_PX = 192
        private const val WIDGET_THUMB_WEBP_QUALITY = 80
        private const val SOURCE_PAST_DAYS = 7L
        private const val SOURCE_FUTURE_DAYS = 21L

        fun from(context: Context): LocalMealCache {
            val app = context.applicationContext as? MealPlannerApplication
            return app?.container?.localMealCache ?: LocalMealCache(context.applicationContext)
        }

        fun widgetThumbsDir(context: Context): File = File(context.filesDir, "widget_thumbs")

        fun widgetThumbFile(context: Context, dishId: String?): File? {
            if (dishId.isNullOrBlank()) return null
            val file = File(widgetThumbsDir(context), "$dishId.webp")
            return file.takeIf { it.exists() && it.length() > 0L }
        }

        internal fun calculateDecodeInSampleSize(
            rawWidth: Int,
            rawHeight: Int,
            maxDimPx: Int = MAX_WIDGET_THUMB_PX,
            strictlyWithinMax: Boolean = false
        ): Int {
            if (rawWidth <= 0 || rawHeight <= 0 || maxDimPx <= 0) return 1
            val maxRaw = maxOf(rawWidth, rawHeight)
            if (maxRaw <= maxDimPx) return 1
            var sampleSize = 1
            if (strictlyWithinMax) {
                while (maxRaw / sampleSize > maxDimPx) {
                    sampleSize *= 2
                }
            } else {
                while (maxRaw / (sampleSize * 2) >= maxDimPx) {
                    sampleSize *= 2
                }
            }
            return sampleSize
        }

        internal fun calculateScaledDimensions(
            width: Int,
            height: Int,
            maxDimPx: Int = MAX_WIDGET_THUMB_PX
        ): Pair<Int, Int> {
            if (width <= 0 || height <= 0 || maxDimPx <= 0) return 0 to 0
            if (width <= maxDimPx && height <= maxDimPx) return width to height
            val scale = maxDimPx.toFloat() / maxOf(width, height).toFloat()
            val targetW = (width * scale).roundToInt().coerceIn(1, maxDimPx)
            val targetH = (height * scale).roundToInt().coerceIn(1, maxDimPx)
            return targetW to targetH
        }

        private fun isThumbnailOversizedOrInvalid(file: File, maxDimPx: Int): Boolean {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            return bounds.outWidth <= 0 ||
                bounds.outHeight <= 0 ||
                bounds.outWidth > maxDimPx ||
                bounds.outHeight > maxDimPx
        }

        fun decodeWidgetThumbnailSafely(
            file: File,
            maxDimPx: Int = MAX_WIDGET_THUMB_PX
        ): Bitmap? = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = calculateDecodeInSampleSize(
                    rawWidth = bounds.outWidth,
                    rawHeight = bounds.outHeight,
                    maxDimPx = maxDimPx,
                    strictlyWithinMax = true
                )
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
            if (decoded.width <= maxDimPx && decoded.height <= maxDimPx) {
                return decoded
            }
            val (targetW, targetH) = calculateScaledDimensions(decoded.width, decoded.height, maxDimPx)
            if (targetW <= 0 || targetH <= 0) {
                decoded.recycle()
                return null
            }
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        }.getOrNull()

        internal fun buildAggregationSource(
            dishes: List<Dish>,
            dayPlans: Map<LocalDate, DayPlan>,
            checkedKeys: Set<String>,
            checkedKeysByWeek: Map<String, Set<String>>,
            pantryKeys: Set<String>,
            pantryItems: List<PantryItem>,
            manualItems: List<ManualShoppingItem>,
            today: LocalDate = LocalDate.now()
        ): WidgetAggregationSourceDto {
            val minDate = today.minusDays(SOURCE_PAST_DAYS)
            val maxDate = today.plusDays(SOURCE_FUTURE_DAYS)
            val windowPlans = dayPlans.filterKeys { date ->
                !date.isBefore(minDate) && !date.isAfter(maxDate)
            }
            val referencedDishIds = windowPlans.values
                .flatMap { plan -> plan.slots.values }
                .map { it.dishId }
                .filter { it.isNotBlank() }
                .toSet()

            val compactDishes = dishes
                .filter { it.id in referencedDishIds }
                .sortedBy { it.id }
                .map { dish ->
                    dish.copy(
                        imageBase64 = null,
                        instructions = "",
                        recipeUrl = null,
                        cravedBy = emptyMap()
                    ).toDto()
                }

            val sortedPlans = windowPlans.entries
                .sortedBy { it.key }
                .associate { (date, plan) -> date.toString() to plan.toDto() }

            return WidgetAggregationSourceDto(
                sourceWeekStartIso = today.startOfWeekMonday().toString(),
                dishes = compactDishes,
                dayPlans = sortedPlans,
                checkedKeys = checkedKeys,
                checkedKeysByWeek = checkedKeysByWeek,
                pantryKeys = pantryKeys,
                pantryItems = pantryItems.sortedBy { it.key }.map { it.toDto() },
                manualItems = manualItems.sortedBy { it.id }.map { it.toDto() }
            )
        }

        internal fun buildWidgetSnapshot(
            dishes: List<Dish>,
            dayPlans: Map<LocalDate, DayPlan>,
            checkedKeys: Set<String>,
            checkedKeysByWeek: Map<String, Set<String>>,
            pantryKeys: Set<String>,
            pantryItems: List<PantryItem>,
            manualItems: List<ManualShoppingItem>,
            today: LocalDate = LocalDate.now(),
            updatedAt: Long = System.currentTimeMillis(),
            sourceWeekStartIso: String = "",
            aggregateShoppingListUseCase: AggregateShoppingListUseCase = AggregateShoppingListUseCase()
        ): WidgetCacheSnapshotDto {
            val dishesById = dishes.associateBy { it.id }
            val currentWeekStart = today.startOfWeekMonday()
            val currentWeekIso = currentWeekStart.toString()

            val effectiveCheckedKeys = checkedKeysByWeek[currentWeekIso]
                ?: if (checkedKeysByWeek.isEmpty() && (sourceWeekStartIso.isBlank() || sourceWeekStartIso == currentWeekIso)) {
                    checkedKeys
                } else {
                    emptySet()
                }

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
                checkedKeys = effectiveCheckedKeys,
                pantryKeys = pantryKeys,
                manualItems = manualItems,
                fromDate = today,
                pantryItems = pantryItems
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

            return WidgetCacheSnapshotDto(
                updatedAt = updatedAt,
                days = widgetDays,
                shoppingWeekStartIso = currentWeekIso,
                shoppingOpenCount = openShopping.size,
                shoppingItems = widgetShoppingItems
            )
        }
    }
}
