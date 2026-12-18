package com.mealplanner.app

import com.mealplanner.app.data.media.FridgeAiRecipeSuggester
import com.mealplanner.app.data.media.RecipeUrlImporter
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FridgeAiRecipeSuggesterTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `builds Gemini request body with LOW thinkingLevel, JSON mime type, and recipes schema`() {
        val suggester = FridgeAiRecipeSuggester(apiKeyProvider = { "" })
        val bodyText = suggester.buildRequestBody(
            availableIngredients = setOf("Lachs", "Spinat"),
            pantryKeys = setOf("olivenöl", "knoblauch"),
            includePantry = true
        )
        val root = json.parseToJsonElement(bodyText) as JsonObject
        val genConfig = root["generationConfig"] as JsonObject

        val thinkingConfig = genConfig["thinkingConfig"] as JsonObject
        assertEquals("LOW", (thinkingConfig["thinkingLevel"] as JsonPrimitive).contentOrNull)
        assertEquals("application/json", (genConfig["responseMimeType"] as JsonPrimitive).contentOrNull)

        val schema = genConfig["responseSchema"] as JsonObject
        assertEquals("OBJECT", (schema["type"] as JsonPrimitive).contentOrNull)
        val topRequired = (schema["required"] as JsonArray).map { (it as JsonPrimitive).content }
        assertEquals(listOf("recipes"), topRequired)

        val userPromptText = (((root["contents"] as JsonArray)[0] as JsonObject)["parts"] as JsonArray)
            .let { (it[0] as JsonObject)["text"] as JsonPrimitive }
            .content
        assertTrue(userPromptText.contains("Lachs"))
        assertTrue(userPromptText.contains("Spinat"))
        assertTrue(userPromptText.contains("knoblauch"))
    }

    @Test
    fun `parses structured Gemini response, skips thought parts, and partitions matching vs missing ingredients`() {
        val innerJson = """
            {
              "recipes": [
                {
                  "title": "Lachs-Spinat-Pfanne",
                  "prepTimeMinutes": 20,
                  "kcal": 580,
                  "proteinGrams": 39,
                  "ingredients": [
                    { "name": "Lachs", "amount": "250", "unit": "g" },
                    { "name": "Spinat", "amount": "150", "unit": "g" },
                    { "name": "Frischkäse", "amount": "100", "unit": "g" }
                  ],
                  "instructions": [
                    "Lachs anbraten.",
                    "Spinat und Frischkäse zugeben."
                  ],
                  "matchingIngredients": ["Lachs", "Spinat"],
                  "missingIngredients": ["Frischkäse"]
                }
              ]
            }
        """.trimIndent()

        val escapedInner = JsonPrimitive(innerJson).toString()
        val apiResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "thought": true, "text": "thinking..." },
                      { "text": $escapedInner }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val suggester = FridgeAiRecipeSuggester(apiKeyProvider = { "" })
        val parsed = suggester.parseGeminiResponseBody(
            responseBody = apiResponse,
            availableIngredients = setOf("Lachs", "Spinat"),
            pantryKeys = emptySet(),
            includePantry = true
        )

        assertEquals(1, parsed.size)
        val recipe = parsed.first()
        assertEquals("Lachs-Spinat-Pfanne", recipe.title)
        assertEquals(20, recipe.prepTimeMinutes)
        assertEquals(580, recipe.kcal)
        assertEquals(39, recipe.proteinGrams)
        assertTrue(recipe.isFromAi)
        assertEquals(listOf("Lachs", "Spinat"), recipe.matchingIngredients)
        assertEquals(listOf("Frischkäse"), recipe.missingIngredients)
        assertEquals("1. Lachs anbraten.\n\n2. Spinat und Frischkäse zugeben.", recipe.instructions)
    }

    @Test
    fun `returns empty list on malformed Gemini response body`() {
        val suggester = FridgeAiRecipeSuggester(apiKeyProvider = { "" })
        assertTrue(suggester.parseGeminiResponseBody("not-json").isEmpty())
        assertTrue(suggester.parseGeminiResponseBody("""{"candidates":[]}""").isEmpty())
    }

    @Test
    fun `falls back deterministically when API key is missing and returns 3 to 5 recipes`() = runBlocking {
        val suggester = FridgeAiRecipeSuggester(apiKeyProvider = { "" })

        val emptyResult = suggester.suggestRecipes(emptySet())
        assertTrue(emptyResult.isEmpty())

        val results = suggester.suggestRecipes(
            availableIngredients = setOf("Lachs", "Spinat"),
            pantryKeys = setOf("olivenöl", "knoblauchzehe"),
            includePantry = true
        )
        assertTrue(results.size in 3..5)
        assertTrue(results.none { it.isFromAi })
        assertTrue(results.all { it.title.isNotBlank() && it.ingredients.isNotEmpty() && it.instructions.isNotBlank() })
        assertTrue(results.first().matchingIngredients.any { it.contains("Lachs", ignoreCase = true) })
    }

    @Test
    fun `normalizes web recipe URLs cleanly`() {
        assertEquals(
            "https://www.chefkoch.de/rezepte/123/pasta.html",
            RecipeUrlImporter.normalizeRecipeUrl("Rezept: https://www.chefkoch.de/rezepte/123/pasta.html")
        )
        assertEquals(
            "https://www.lecker.de/lachs-spinat",
            RecipeUrlImporter.normalizeRecipeUrl("  www.lecker.de/lachs-spinat  ")
        )
        assertNull(RecipeUrlImporter.normalizeRecipeUrl("kein link"))
    }
}
