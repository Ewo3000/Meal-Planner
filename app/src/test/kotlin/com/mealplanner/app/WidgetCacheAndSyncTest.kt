package com.mealplanner.app

import com.mealplanner.app.data.firestore.FirestoreMealRepository
import com.mealplanner.app.data.firestore.FirestoreMealRepository.Companion.IncrementalChangeType
import com.mealplanner.app.data.firestore.FirestoreMealRepository.Companion.IncrementalDocChange
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.data.local.toDomain
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.PantryItem
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.domain.usecase.AggregateShoppingListUseCase
import com.mealplanner.app.widget.WidgetSyncHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WidgetCacheAndSyncTest {

    @Test
    fun `widget snapshot matches ShoppingViewModel parity with fromDate today and quantity pantryItems`() {
        val monday = LocalDate.of(2026, 6, 1) // Monday
        val wednesday = LocalDate.of(2026, 6, 3) // Today = Wednesday
        val thursday = LocalDate.of(2026, 6, 4)

        val pastDish = Dish(
            id = "d-past",
            name = "Montags-Suppe",
            ingredients = listOf(IngredientItem(name = "Kürbis", amount = "500", unit = "g"))
        )
        val todayDish = Dish(
            id = "d-today",
            name = "Pasta",
            ingredients = listOf(
                IngredientItem(name = "Spaghetti", amount = "500", unit = "g"),
                IngredientItem(name = "Parmesan", amount = "100", unit = "g")
            )
        )
        val tomorrowDish = Dish(
            id = "d-tomorrow",
            name = "Curry",
            ingredients = listOf(
                IngredientItem(name = "Reis", amount = "300", unit = "g"),
                IngredientItem(name = "Kokosmilch", amount = "400", unit = "ml")
            )
        )

        val dishes = listOf(pastDish, todayDish, tomorrowDish)
        val dayPlans = mapOf(
            monday to DayPlan(date = monday, slots = mapOf(MealSlotType.DINNER to MealSlot("d-past"))),
            wednesday to DayPlan(date = wednesday, slots = mapOf(MealSlotType.DINNER to MealSlot("d-today"))),
            thursday to DayPlan(date = thursday, slots = mapOf(MealSlotType.DINNER to MealSlot("d-tomorrow")))
        )
        // Pantry has enough Spaghetti (1000g >= 500g), NOT enough Reis (100g < 300g)
        val pantryItems = listOf(
            PantryItem(key = "spaghetti", name = "Spaghetti", quantity = 1000.0, unit = "g", isStaple = false),
            PantryItem(key = "reis", name = "Reis", quantity = 100.0, unit = "g", isStaple = false)
        )

        val snapshot = LocalMealCache.buildWidgetSnapshot(
            dishes = dishes,
            dayPlans = dayPlans,
            checkedKeys = emptySet(),
            checkedKeysByWeek = emptyMap(),
            pantryKeys = emptySet(),
            pantryItems = pantryItems,
            manualItems = emptyList(),
            today = wednesday,
            updatedAt = 1234L
        )

        // Compare directly against ShoppingViewModel's AggregateShoppingListUseCase call
        val expectedFromViewModel = AggregateShoppingListUseCase()(
            weekStart = wednesday.startOfWeekMonday(),
            dayPlans = dayPlans,
            dishesById = dishes.associateBy { it.id },
            checkedKeys = emptySet(),
            pantryKeys = emptySet(),
            manualItems = emptyList(),
            fromDate = wednesday,
            pantryItems = pantryItems
        ).filter { !it.isChecked && !it.isAtHome }

        val widgetNames = snapshot.shoppingItems.map { it.name }.toSet()
        val viewModelNames = expectedFromViewModel.map { it.name }.toSet()

        assertEquals(viewModelNames, widgetNames)
        assertFalse("Past Monday ingredient should be hidden from today", "Kürbis" in widgetNames)
        assertFalse("Covered quantity pantry item should be hidden", "Spaghetti" in widgetNames)
        assertTrue("Insufficient quantity pantry item must remain on shopping list", "Reis" in widgetNames)
        assertTrue("Parmesan" in widgetNames)
        assertTrue("Kokosmilch" in widgetNames)
    }

    @Test
    fun `midnight rollover to next Monday drops previous week items and does not leak checked keys`() {
        val sunday = LocalDate.of(2026, 6, 7) // Sunday of week 1 (weekStart 2026-06-01)
        val nextMonday = LocalDate.of(2026, 6, 8) // Monday of week 2 (weekStart 2026-06-08)

        val week1Dish = Dish(
            id = "d-w1",
            name = "Sonntagsbraten",
            ingredients = listOf(IngredientItem(name = "Rotkohl", amount = "500", unit = "g"))
        )
        val week2Dish = Dish(
            id = "d-w2",
            name = "Montags-Bowl",
            ingredients = listOf(IngredientItem(name = "Avocado", amount = "2", unit = "Stück"))
        )
        val dishes = listOf(week1Dish, week2Dish)
        val dayPlans = mapOf(
            sunday to DayPlan(date = sunday, slots = mapOf(MealSlotType.DINNER to MealSlot("d-w1"))),
            nextMonday to DayPlan(date = nextMonday, slots = mapOf(MealSlotType.DINNER to MealSlot("d-w2")))
        )

        // Persist aggregation source on Sunday evening with "avocado" checked in week 1
        val source = LocalMealCache.buildAggregationSource(
            dishes = dishes,
            dayPlans = dayPlans,
            checkedKeys = setOf("avocado"),
            checkedKeysByWeek = mapOf(sunday.startOfWeekMonday().toString() to setOf("avocado")),
            pantryKeys = emptySet(),
            pantryItems = emptyList(),
            manualItems = listOf(ManualShoppingItem(id = "m-1", name = "Küchenrolle")),
            today = sunday
        )

        val sundaySnapshot = LocalMealCache.buildWidgetSnapshot(
            dishes = source.dishes.map { it.toDomain() },
            dayPlans = source.dayPlans.values.map { it.toDomain() }.associateBy { it.date },
            checkedKeys = source.checkedKeys,
            checkedKeysByWeek = source.checkedKeysByWeek,
            pantryKeys = source.pantryKeys,
            pantryItems = source.pantryItems.map { it.toDomain() },
            manualItems = source.manualItems.map { it.toDomain() },
            today = sunday,
            sourceWeekStartIso = source.sourceWeekStartIso
        )
        assertEquals("2026-06-01", sundaySnapshot.shoppingWeekStartIso)
        assertTrue(sundaySnapshot.shoppingItems.any { it.name == "Rotkohl" })
        assertFalse(sundaySnapshot.shoppingItems.any { it.name == "Avocado" })

        // Re-aggregate locally at Monday 00:05 using the exact same stored source (offline)
        val mondaySnapshot = LocalMealCache.buildWidgetSnapshot(
            dishes = source.dishes.map { it.toDomain() },
            dayPlans = source.dayPlans.values.map { it.toDomain() }.associateBy { it.date },
            checkedKeys = source.checkedKeys,
            checkedKeysByWeek = source.checkedKeysByWeek,
            pantryKeys = source.pantryKeys,
            pantryItems = source.pantryItems.map { it.toDomain() },
            manualItems = source.manualItems.map { it.toDomain() },
            today = nextMonday,
            sourceWeekStartIso = source.sourceWeekStartIso
        )
        assertEquals("2026-06-08", mondaySnapshot.shoppingWeekStartIso)
        assertFalse("Previous week recipe item must disappear on Monday", mondaySnapshot.shoppingItems.any { it.name == "Rotkohl" })
        assertTrue("New week item must appear and ignore previous week's checkedKeys", mondaySnapshot.shoppingItems.any { it.name == "Avocado" })
        assertTrue("Open manual item remains visible", mondaySnapshot.shoppingItems.any { it.name == "Küchenrolle" })
    }

    @Test
    fun `incremental map apply handles ADDED, MODIFIED, REMOVED and skips empty metadata ticks`() {
        val cache = LinkedHashMap<String, String>()

        // Initial empty snapshot MUST emit so initial empty collection resolves
        val initialEmptyEmit = FirestoreMealRepository.applyIncrementalChanges(
            cache = cache,
            initialized = false,
            changes = emptyList()
        )
        assertTrue(initialEmptyEmit)
        assertTrue(cache.isEmpty())

        // Subsequent empty metadata tick MUST NOT re-emit
        val metadataTickEmit = FirestoreMealRepository.applyIncrementalChanges(
            cache = cache,
            initialized = true,
            changes = emptyList()
        )
        assertFalse(metadataTickEmit)

        // ADDED two docs
        assertTrue(
            FirestoreMealRepository.applyIncrementalChanges(
                cache = cache,
                initialized = true,
                changes = listOf(
                    IncrementalDocChange("d1", IncrementalChangeType.ADDED, "Pasta"),
                    IncrementalDocChange("d2", IncrementalChangeType.ADDED, "Curry")
                )
            )
        )
        assertEquals(mapOf("d1" to "Pasta", "d2" to "Curry"), cache)

        // MODIFIED d1 and REMOVED d2
        assertTrue(
            FirestoreMealRepository.applyIncrementalChanges(
                cache = cache,
                initialized = true,
                changes = listOf(
                    IncrementalDocChange("d1", IncrementalChangeType.MODIFIED, "Pasta Bolognese"),
                    IncrementalDocChange("d2", IncrementalChangeType.REMOVED, null)
                )
            )
        )
        assertEquals(mapOf("d1" to "Pasta Bolognese"), cache)

        // Empty tick after updates still skipped
        assertFalse(
            FirestoreMealRepository.applyIncrementalChanges(
                cache = cache,
                initialized = true,
                changes = emptyList()
            )
        )
    }

    @Test
    fun `thumbnail sizing computes valid inSampleSize and target dimensions within 192px`() {
        // Large 1200x900 photo
        val writeSample = LocalMealCache.calculateDecodeInSampleSize(1200, 900, 192, strictlyWithinMax = false)
        assertEquals(4, writeSample) // 1200/4 = 300 >= 192, 1200/8 = 150 < 192

        val strictReadSample = LocalMealCache.calculateDecodeInSampleSize(1200, 900, 192, strictlyWithinMax = true)
        assertEquals(8, strictReadSample) // 1200/8 = 150 <= 192
        assertTrue(1200 / strictReadSample <= 192)
        assertTrue(900 / strictReadSample <= 192)

        // Exact aspect-ratio downscale
        assertEquals(192 to 144, LocalMealCache.calculateScaledDimensions(1200, 900, 192))
        assertEquals(144 to 192, LocalMealCache.calculateScaledDimensions(900, 1200, 192))
        assertEquals(192 to 192, LocalMealCache.calculateScaledDimensions(1024, 1024, 192))

        // Small image must not be upscaled
        assertEquals(1, LocalMealCache.calculateDecodeInSampleSize(120, 90, 192, strictlyWithinMax = true))
        assertEquals(120 to 90, LocalMealCache.calculateScaledDimensions(120, 90, 192))

        // Already exact 192x192
        assertEquals(1, LocalMealCache.calculateDecodeInSampleSize(192, 192, 192, strictlyWithinMax = true))
        assertEquals(192 to 192, LocalMealCache.calculateScaledDimensions(192, 192, 192))
    }

    @Test
    fun `widget sync helper bounds meal plan window and deduplicates referenced dish IDs`() {
        val today = LocalDate.of(2026, 6, 10)
        assertEquals("2026-06-03" to "2026-06-24", WidgetSyncHelper.widgetPlanDateRange(today))

        val plans = mapOf(
            today to DayPlan(
                date = today,
                slots = mapOf(
                    MealSlotType.LUNCH to MealSlot("dish-1"),
                    MealSlotType.DINNER to MealSlot("dish-2")
                )
            ),
            today.plusDays(1) to DayPlan(
                date = today.plusDays(1),
                slots = mapOf(
                    MealSlotType.DINNER to MealSlot("dish-1"),
                    MealSlotType.BREAKFAST to MealSlot("  ")
                )
            )
        )
        assertEquals(listOf("dish-1", "dish-2"), WidgetSyncHelper.collectReferencedDishIds(plans))
    }
}
