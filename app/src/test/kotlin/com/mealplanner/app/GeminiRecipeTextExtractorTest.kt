package com.mealplanner.app

import com.mealplanner.app.data.media.GeminiRecipeTextExtractor
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiRecipeTextExtractorTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `builds request body with LOW thinkingLevel, JSON mime type, and exact responseSchema`() {
        val bodyText = GeminiRecipeTextExtractor.buildRequestBody("200 g Nudeln kochen")
        val root = json.parseToJsonElement(bodyText) as JsonObject
        val genConfig = root["generationConfig"] as JsonObject

        val thinkingConfig = genConfig["thinkingConfig"] as JsonObject
        assertEquals("LOW", (thinkingConfig["thinkingLevel"] as JsonPrimitive).contentOrNull)
        assertEquals("application/json", (genConfig["responseMimeType"] as JsonPrimitive).contentOrNull)

        val schema = genConfig["responseSchema"] as JsonObject
        assertEquals("OBJECT", (schema["type"] as JsonPrimitive).contentOrNull)
        val topProps = schema["properties"] as JsonObject
        assertEquals(true, ((topProps["title"] as JsonObject)["nullable"] as JsonPrimitive).booleanOrNull)
        assertEquals("INTEGER", ((topProps["kcal"] as JsonObject)["type"] as JsonPrimitive).contentOrNull)

        val ingItems = (topProps["ingredients"] as JsonObject)["items"] as JsonObject
        val ingRequired = (ingItems["required"] as JsonArray).map { (it as JsonPrimitive).content }
        assertEquals(listOf("name", "amount", "unit"), ingRequired)

        val topRequired = (schema["required"] as JsonArray).map { (it as JsonPrimitive).content }
        assertEquals(listOf("ingredients", "instructions"), topRequired)
    }

    @Test
    fun `parses structured Gemini response, skips thought parts, and refines missing amount via IngredientParser`() {
        val innerJson = """
            {
              "title": "High-Protein Skyr Bowl",
              "prepTimeMinutes": 10,
              "kcal": 410,
              "proteinGrams": 36,
              "ingredients": [
                { "name": "Skyr", "amount": "250", "unit": "g" },
                { "name": "80 g Haferflocken", "amount": "", "unit": "" }
              ],
              "instructions": [
                "Skyr in eine Schüssel geben.",
                "Haferflocken darauf verteilen."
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

        val parsed = GeminiRecipeTextExtractor.parseGeminiResponseBody(
            responseBody = apiResponse,
            sourceUrl = "https://www.instagram.com/reel/abc/"
        )

        assertNotNull(parsed)
        assertEquals("High-Protein Skyr Bowl", parsed!!.name)
        assertEquals(10, parsed.prepTimeMinutes)
        assertEquals(410, parsed.kcal)
        assertEquals(36, parsed.proteinGrams)
        assertEquals(2, parsed.ingredients.size)
        assertEquals("Skyr", parsed.ingredients[0].name)
        assertEquals("250", parsed.ingredients[0].amount)
        assertEquals("Haferflocken", parsed.ingredients[1].name)
        assertEquals("80", parsed.ingredients[1].amount)
        assertEquals("g", parsed.ingredients[1].unit)
        assertEquals(
            "1. Skyr in eine Schüssel geben.\n\n2. Haferflocken darauf verteilen.",
            parsed.instructions
        )
    }

    @Test
    fun `returns null on invalid Gemini response body`() {
        assertNull(GeminiRecipeTextExtractor.parseGeminiResponseBody("not-json"))
        assertNull(GeminiRecipeTextExtractor.parseGeminiResponseBody("""{"candidates":[]}"""))
    }

    @Test
    fun `falls back silently to local RecipeTextParser when API key is missing`() = runBlocking {
        val caption = """
            Schnelle Pesto-Pasta
            Zutaten:
            - 250 g Penne
            - 2 EL Pesto
            Zubereitung:
            Pasta kochen und mit Pesto mischen.
        """.trimIndent()

        val result = GeminiRecipeTextExtractor.extractOrFallback(caption)
        assertNotNull(result)
        assertEquals("Schnelle Pesto-Pasta", result!!.name)
        assertEquals(2, result.ingredients.size)
        assertEquals("Penne", result.ingredients[0].name)
        assertTrue(result.instructions.contains("1. Pasta kochen"))
    }
}
