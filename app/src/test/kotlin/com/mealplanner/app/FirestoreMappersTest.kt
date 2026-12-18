package com.mealplanner.app

import com.mealplanner.app.data.firestore.FirestoreMappers
import com.mealplanner.app.data.firestore.ShoppingStateData
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.PantryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
}
