package com.mealplanner.app

import com.mealplanner.app.data.media.RecipeJsonImporter
import com.mealplanner.app.domain.model.IngredientCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeJsonImporterTest {

    @Test
    fun `parses pure mealplanner_recipe_v1 json with all fields`() {
        val raw = """
            {
              "format": "mealplanner_recipe_v1",
              "title": "High-Protein Teriyaki Lachs Bowl",
              "prepTimeMinutes": 25,
              "servings": 2,
              "kcal": 620,
              "proteinGrams": 44,
              "tags": ["high protein", "Schnell", "UnbekannterTag"],
              "ingredients": [
                {
                  "name": "Lachsfilet",
                  "amount": 300,
                  "unit": "g",
                  "isBasic": false,
                  "category": "Kühlregal"
                },
                {
                  "name": "Jasminreis",
                  "amount": "150",
                  "unit": "g",
                  "isBasic": true,
                  "category": "Trockensortiment"
                }
              ],
              "steps": [
                "Reis nach Packungsanleitung kochen.",
                "2. Lachs in Teriyaki-Sauce glasieren und anbraten."
              ],
              "imagePrompt": "overhead flat-lay of glazed teriyaki salmon bowl with jasmine rice and edamame"
            }
        """.trimIndent()

        val result = RecipeJsonImporter.parse(raw)
        assertNotNull(result)
        requireNotNull(result)

        assertEquals("High-Protein Teriyaki Lachs Bowl", result.title)
        assertEquals(25, result.prepTimeMinutes)
        assertEquals(2, result.servings)
        assertEquals(620, result.kcal)
        assertEquals(44, result.proteinGrams)
        assertEquals(listOf("High-Protein", "Schnell"), result.tags)
        assertEquals(2, result.ingredients.size)
        assertEquals("Lachsfilet", result.ingredients[0].name)
        assertEquals("300", result.ingredients[0].amount)
        assertEquals("g", result.ingredients[0].unit)
        assertFalse(result.ingredients[0].isBasic)
        assertEquals(IngredientCategory.KUEHLREGAL, result.ingredients[0].category)
        assertTrue(result.ingredients[1].isBasic)
        assertEquals(IngredientCategory.TROCKENSORTIMENT, result.ingredients[1].category)
        assertEquals(
            "1. Reis nach Packungsanleitung kochen.\n2. Lachs in Teriyaki-Sauce glasieren und anbraten.",
            result.instructions
        )
        assertEquals(
            "overhead flat-lay of glazed teriyaki salmon bowl with jasmine rice and edamame",
            result.imagePrompt
        )
    }

    @Test
    fun `extracts json from markdown code fence with surrounding prose`() {
        val raw = """
            Hier ist dein Rezept im gewünschten Format:

            ```json
            {
              "format": "mealplanner_recipe_v1",
              "title": "Cremige Tomaten-Pasta",
              "prepTimeMinutes": 20,
              "tags": ["veggie", "One Pot"],
              "ingredients": [
                { "name": "Penne", "amount": 250, "unit": "g", "category": "pasta" },
                { "name": "Babyspinat", "amount": 100, "unit": "g", "category": "produce" }
              ],
              "steps": ["Pasta kochen", "Mit Spinat vermengen"]
            }
            ```

            Guten Appetit!
        """.trimIndent()

        val result = RecipeJsonImporter.parse(raw)
        assertNotNull(result)
        requireNotNull(result)

        assertEquals("Cremige Tomaten-Pasta", result.title)
        assertEquals(20, result.prepTimeMinutes)
        assertEquals(listOf("Vegetarisch", "One-Pot"), result.tags)
        assertEquals(IngredientCategory.TROCKENSORTIMENT, result.ingredients[0].category)
        assertEquals(IngredientCategory.OBST_GEMUESE, result.ingredients[1].category)
        assertNull(result.imagePrompt)
    }

    @Test
    fun `handles missing optional fields and unknown category fallback`() {
        val raw = """
            {
              "format": "mealplanner_recipe_v1",
              "title": "Einfacher Quark-Snack",
              "ingredients": [
                { "name": "Magerquark", "category": "unbekannte_kategorie" },
                { "name": "TK-Beerenmischung" }
              ]
            }
        """.trimIndent()

        val result = RecipeJsonImporter.parse(raw)
        assertNotNull(result)
        requireNotNull(result)

        assertEquals("Einfacher Quark-Snack", result.title)
        assertNull(result.prepTimeMinutes)
        assertNull(result.servings)
        assertNull(result.kcal)
        assertNull(result.proteinGrams)
        assertTrue(result.tags.isEmpty())
        assertEquals("", result.instructions)
        assertEquals(2, result.ingredients.size)
        assertEquals(IngredientCategory.KUEHLREGAL, result.ingredients[0].category)
        assertEquals(IngredientCategory.TIEFKUEHL, result.ingredients[1].category)
    }

    @Test
    fun `returns null for invalid json, wrong format, or missing title`() {
        assertNull(RecipeJsonImporter.parse("Kein JSON hier"))
        assertNull(RecipeJsonImporter.parse("""{"format":"other_v2","title":"Test"}"""))
        assertNull(RecipeJsonImporter.parse("""{"format":"mealplanner_recipe_v1","title":"   "}"""))
    }

    @Test
    fun `treats json null amount and unit as empty strings rather than literal null`() {
        val raw = """
            {
              "format": "mealplanner_recipe_v1",
              "title": "Ofengemüse",
              "ingredients": [
                { "name": "Salz & Pfeffer", "amount": null, "unit": null, "isBasic": true },
                { "name": "Olivenöl", "amount": null, "unit": "EL", "isBasic": true }
              ]
            }
        """.trimIndent()

        val result = RecipeJsonImporter.parse(raw)
        assertNotNull(result)
        requireNotNull(result)

        assertEquals(2, result.ingredients.size)
        assertEquals("", result.ingredients[0].amount)
        assertEquals("", result.ingredients[0].unit)
        assertEquals("", result.ingredients[1].amount)
        assertEquals("EL", result.ingredients[1].unit)
    }
}
