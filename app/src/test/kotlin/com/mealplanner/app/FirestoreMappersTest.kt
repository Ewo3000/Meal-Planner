package com.mealplanner.app

import com.mealplanner.app.data.firestore.FirestoreMappers
import com.mealplanner.app.data.firestore.FirestoreMealRepository
import com.mealplanner.app.data.firestore.ShoppingStateData
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.PantryItem
import com.mealplanner.app.domain.model.SyncAccessStatus
import com.mealplanner.app.domain.model.SyncStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FirestoreMappersTest {

    @Test
    fun `dish round-trip preserves ingredients, categories, nutrition, tags, and nullable lastEatenDate`() {
        val original = Dish(
            id = "dish-1",
            name = "Teriyaki-Lachs Bowl",
            ingredients = listOf(
                IngredientItem("Lachsfilet", "300", "g", isBasic = false, category = IngredientCategory.KUEHLREGAL),
                IngredientItem("Sojasauce", "3", "EL", isBasic = true, category = IngredientCategory.TROCKENSORTIMENT)
            ),
            tags = listOf("High-Protein", "Schnell"),
            lastEatenDate = LocalDate.of(2026, 11, 10),
            imageBase64 = "UklGRg==",
            fallbackCategory = "BOWL",
            updatedAt = 123456L,
            updatedBy = "user@example.com",
            prepTimeMinutes = 20,
            kcal = 620,
            proteinGrams = 38,
            recipeUrl = "https://example.com/lachs-bowl",
            instructions = "1. Reis kochen\n2. Lachs anbraten",
            cravedBy = mapOf("u1" to "AB")
        )

        val map = FirestoreMappers.dishToFirestoreMap(original)
        val parsed = FirestoreMappers.dishFromFirestoreMap("dish-1", map)

        assertEquals(original, parsed)

        val neverEaten = original.copy(lastEatenDate = null, prepTimeMinutes = null, kcal = null, proteinGrams = null)
        val parsedNever = FirestoreMappers.dishFromFirestoreMap(
            "dish-1",
            FirestoreMappers.dishToFirestoreMap(neverEaten)
        )
        assertNotNull(parsedNever)
        assertNull(parsedNever?.lastEatenDate)
        assertNull(parsedNever?.prepTimeMinutes)
    }

    @Test
    fun `legacy dish map without new fields deserializes cleanly with defaults and auto-detected category`() {
        val legacyMap = mapOf(
            "id" to "legacy-1",
            "name" to "Tomaten-Pasta",
            "ingredients" to listOf(
                mapOf("name" to "Kirschtomaten", "amount" to "250", "unit" to "g", "isBasic" to false)
            ),
            "tags" to listOf("Schnell")
        )

        val parsed = FirestoreMappers.dishFromFirestoreMap("legacy-1", legacyMap)

        assertNotNull(parsed)
        assertNull(parsed?.prepTimeMinutes)
        assertNull(parsed?.kcal)
        assertNull(parsed?.proteinGrams)
        assertEquals(IngredientCategory.OBST_GEMUESE, parsed?.ingredients?.first()?.category)
    }

    @Test
    fun `day plan round-trip preserves weekend slots and slot metadata`() {
        val date = LocalDate.of(2026, 11, 29)
        val original = DayPlan(
            date = date,
            slots = mapOf(
                MealSlotType.BREAKFAST to MealSlot("dish-pancakes", isLeftover = false, updatedByUserId = "u1", updatedByInitials = "AB", updatedAt = 999L, portionMultiplier = 1.5),
                MealSlotType.LUNCH to MealSlot("dish-bolognese", isLeftover = true, updatedByUserId = "u2", updatedByInitials = "CD", updatedAt = 1000L, portionMultiplier = 1.0),
                MealSlotType.DINNER to MealSlot("dish-flammkuchen", isLeftover = false, updatedByUserId = "u1", updatedByInitials = "AB", updatedAt = 999L, portionMultiplier = 2.0)
            ),
            updatedAt = 999L,
            updatedBy = "user@example.com"
        )

        val map = FirestoreMappers.dayPlanToFirestoreMap(original)
        val parsed = FirestoreMappers.dayPlanFromFirestoreMap(date.toString(), map)

        assertEquals(original, parsed)
    }

    @Test
    fun `legacy day plan map without slotMeta deserializes seamlessly`() {
        val date = LocalDate.of(2026, 11, 24)
        val legacyMap = mapOf(
            "date" to date.toString(),
            "slots" to mapOf("DINNER" to "dish-curry"),
            "updatedAt" to 500L,
            "updatedBy" to "partner@example.com"
        )

        val parsed = FirestoreMappers.dayPlanFromFirestoreMap(date.toString(), legacyMap)

        assertNotNull(parsed)
        assertEquals("dish-curry", parsed?.dishIdFor(MealSlotType.DINNER))
        assertFalse(parsed?.slotFor(MealSlotType.DINNER)?.isLeftover ?: true)
        assertEquals(500L, parsed?.slotFor(MealSlotType.DINNER)?.updatedAt)
    }

    @Test
    fun `shopping state round-trip preserves checked, pantry, and manual items`() {
        val original = ShoppingStateData(
            checkedKeys = setOf("lachsfilet", "avocado"),
            checkedKeysByWeek = mapOf(
                "2026-11-23" to setOf("lachsfilet", "avocado"),
                "2026-11-30" to setOf("reis")
            ),
            pantryKeys = setOf("olivenöl", "salz & pfeffer"),
            pantryItems = listOf(
                PantryItem(
                    key = "tomaten",
                    name = "Gehackte Tomaten",
                    quantity = 3.0,
                    unit = "Dose",
                    isStaple = false
                )
            ),
            consumedMealSlots = setOf("2026-11-30_DINNER"),
            manualItems = listOf(
                ManualShoppingItem(
                    id = "m1",
                    name = "Hafermilch",
                    amount = "2 L",
                    isChecked = true,
                    category = IngredientCategory.KUEHLREGAL
                )
            ),
            recentManualExtras = listOf("Hafermilch", "Bananen")
        )

        val map = FirestoreMappers.shoppingStateToFirestoreMap(original, 42L, "user@example.com")
        val parsed = FirestoreMappers.shoppingStateFromFirestoreMap(map)

        assertEquals(original, parsed)
    }

    @Test
    fun `shopping state reads pure legacy array document without data loss`() {
        val legacyDoc = mapOf(
            "checkedKeys" to listOf("tomaten"),
            "pantryKeys" to listOf("olivenöl", "kichererbsen"),
            "pantryItems" to listOf(
                mapOf(
                    "key" to "kichererbsen",
                    "name" to "Kichererbsen",
                    "quantity" to 2.0,
                    "unit" to "Dose",
                    "isStaple" to false
                )
            ),
            "manualItems" to listOf(
                mapOf(
                    "id" to "m-legacy-1",
                    "name" to "Bananen",
                    "amount" to "5 Stück",
                    "isChecked" to false,
                    "category" to "OBST_GEMUESE"
                )
            )
        )

        assertTrue(FirestoreMappers.hasLegacyManualItems(legacyDoc))
        assertTrue(FirestoreMappers.hasLegacyPantryItems(legacyDoc))

        val parsed = FirestoreMappers.shoppingStateFromFirestoreMap(legacyDoc)
        assertEquals(1, parsed.pantryItems.size)
        assertEquals("kichererbsen", parsed.pantryItems.first().key)
        assertEquals(2.0, parsed.pantryItems.first().quantity, 1e-6)
        assertEquals(1, parsed.manualItems.size)
        assertEquals("m-legacy-1", parsed.manualItems.first().id)
        assertEquals("Bananen", parsed.manualItems.first().name)
        assertFalse(parsed.manualItems.first().isChecked)
    }

    @Test
    fun `shopping state reads new map document directly`() {
        val mapDoc = mapOf(
            "pantryItemsMap" to mapOf(
                "reis" to mapOf(
                    "key" to "reis",
                    "name" to "Basmatireis",
                    "quantity" to 1.5,
                    "unit" to "kg",
                    "isStaple" to false
                )
            ),
            "manualItemsMap" to mapOf(
                "m-map-1" to mapOf(
                    "id" to "m-map-1",
                    "name" to "Hafermilch",
                    "amount" to "2 l",
                    "isChecked" to true,
                    "category" to "KUEHLREGAL"
                )
            )
        )

        assertFalse(FirestoreMappers.hasLegacyManualItems(mapDoc))
        assertFalse(FirestoreMappers.hasLegacyPantryItems(mapDoc))

        val parsed = FirestoreMappers.shoppingStateFromFirestoreMap(mapDoc)
        assertEquals(1, parsed.pantryItems.size)
        assertEquals("reis", parsed.pantryItems.first().key)
        assertEquals(1.5, parsed.pantryItems.first().quantity, 1e-6)
        assertEquals(1, parsed.manualItems.size)
        assertEquals("m-map-1", parsed.manualItems.first().id)
        assertTrue(parsed.manualItems.first().isChecked)
    }

    @Test
    fun `shopping state merges mixed legacy and map document with map winning on collision`() {
        val mixedDoc = mapOf(
            "pantryItems" to listOf(
                mapOf("key" to "reis", "name" to "Reis", "quantity" to 1.0, "unit" to "kg", "isStaple" to false),
                mapOf("key" to "kichererbsen", "name" to "Kichererbsen", "quantity" to 2.0, "unit" to "Dose", "isStaple" to false)
            ),
            "pantryItemsMap" to mapOf(
                "reis" to mapOf("key" to "reis", "name" to "Basmatireis", "quantity" to 0.5, "unit" to "kg", "isStaple" to false),
                "linsen" to mapOf("key" to "linsen", "name" to "Rote Linsen", "quantity" to 500.0, "unit" to "g", "isStaple" to false)
            ),
            "manualItems" to listOf(
                mapOf("id" to "m1", "name" to "Milch", "amount" to "1 l", "isChecked" to false, "category" to "KUEHLREGAL"),
                mapOf("id" to "m2", "name" to "Brot", "amount" to "", "isChecked" to false, "category" to "TROCKENSORTIMENT")
            ),
            "manualItemsMap" to mapOf(
                "m1" to mapOf("id" to "m1", "name" to "Milch", "amount" to "1 l", "isChecked" to true, "category" to "KUEHLREGAL"),
                "m3" to mapOf("id" to "m3", "name" to "Kaffee", "amount" to "1 Packung", "isChecked" to false, "category" to "TROCKENSORTIMENT")
            )
        )

        val parsed = FirestoreMappers.shoppingStateFromFirestoreMap(mixedDoc)

        // Pantry: legacy kichererbsen preserved, map reis overrides legacy reis, map linsen added
        assertEquals(3, parsed.pantryItems.size)
        val reis = parsed.pantryItems.first { it.key == "reis" }
        assertEquals("Basmatireis", reis.name)
        assertEquals(0.5, reis.quantity, 1e-6)
        assertTrue(parsed.pantryItems.any { it.key == "kichererbsen" && it.quantity == 2.0 })
        assertTrue(parsed.pantryItems.any { it.key == "linsen" && it.quantity == 500.0 })

        // Manual: legacy m2 preserved, map m1 overrides legacy m1 (isChecked=true), map m3 added
        assertEquals(3, parsed.manualItems.size)
        assertTrue(parsed.manualItems.first { it.id == "m1" }.isChecked)
        assertTrue(parsed.manualItems.any { it.id == "m2" && it.name == "Brot" })
        assertTrue(parsed.manualItems.any { it.id == "m3" && it.name == "Kaffee" })
    }

    @Test
    fun `day plan document with empty slots map after clearSlot deserializes as empty day`() {
        val date = LocalDate.of(2026, 12, 26)
        val clearedDoc = mapOf(
            "date" to date.toString(),
            "slots" to emptyMap<String, Any?>(),
            "slotMeta" to emptyMap<String, Any?>(),
            "updatedAt" to 1234L,
            "updatedBy" to "user@example.com"
        )

        val parsed = FirestoreMappers.dayPlanFromFirestoreMap(date.toString(), clearedDoc)

        assertNotNull(parsed)
        assertEquals(date, parsed?.date)
        assertTrue(parsed?.slots?.isEmpty() == true)
        assertNull(parsed?.slotFor(MealSlotType.DINNER))
    }

    @Test
    fun `aggregate sync status prioritizes PERMISSION_DENIED over ERROR over ACTIVE`() {
        val active = SyncStatus(SyncAccessStatus.ACTIVE)
        val error = SyncStatus(SyncAccessStatus.ERROR, "Network")
        val denied = SyncStatus(SyncAccessStatus.PERMISSION_DENIED, "Denied")

        assertEquals(SyncAccessStatus.ACTIVE, FirestoreMealRepository.resolveAggregateSyncStatus(listOf(active, active)).accessStatus)
        assertEquals(SyncAccessStatus.ERROR, FirestoreMealRepository.resolveAggregateSyncStatus(listOf(active, error, active)).accessStatus)
        assertEquals(SyncAccessStatus.PERMISSION_DENIED, FirestoreMealRepository.resolveAggregateSyncStatus(listOf(active, error, denied)).accessStatus)
    }
}
