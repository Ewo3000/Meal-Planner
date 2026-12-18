package com.mealplanner.app

import com.mealplanner.app.data.media.RecipeTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeTextParserTest {

    @Test
    fun `parses German Instagram reel caption and filters hashtags and boilerplate`() {
        val caption = """
            🍝 Cremige High-Protein Tomaten-Pasta 🔥🍅

            In nur 20 Minuten fertig • 540 kcal • 42 g Protein

            🛒 Zutaten (für 2 Portionen):
            - 250 g Penne
            • 400 g passierte Tomaten
            * 150 g Frischkäse light
            🧄 2 Knoblauchzehen
            Für die Garnitur:
            🌱 Basilikum

            👩‍🍳 Zubereitung:
            Pasta kochen.
            Knoblauch anbraten und mit Tomaten sowie Frischkäse verrühren.
            Alles mischen und genießen! #mealprep

            Folge mir für mehr schnelle Rezepte!
            Speichere dir das Rezept für später!
            #foodporn #highprotein #pasta #schnelleküche
        """.trimIndent()

        val parsed = RecipeTextParser.parseLocal(caption, "https://www.instagram.com/reel/abc123/")

        assertNotNull(parsed)
        assertEquals("Cremige High-Protein Tomaten-Pasta", parsed!!.name)
        assertEquals(20, parsed.prepTimeMinutes)
        assertEquals(540, parsed.kcal)
        assertEquals(42, parsed.proteinGrams)
        assertEquals("https://www.instagram.com/reel/abc123/", parsed.sourceUrl)

        assertEquals(5, parsed.ingredients.size)
        assertEquals("Penne", parsed.ingredients[0].name)
        assertEquals("250", parsed.ingredients[0].amount)
        assertEquals("g", parsed.ingredients[0].unit)
        assertEquals("passierte Tomaten", parsed.ingredients[1].name)
        assertEquals("Frischkäse light", parsed.ingredients[2].name)
        assertEquals("Knoblauchzehen", parsed.ingredients[3].name)
        assertEquals("Basilikum", parsed.ingredients[4].name)

        assertTrue(parsed.instructions.contains("1. Pasta kochen."))
        assertTrue(parsed.instructions.contains("2. Knoblauch anbraten"))
        assertTrue(parsed.instructions.contains("3. Alles mischen und genießen!"))
        assertFalse(parsed.instructions.contains("#mealprep"))
        assertFalse(parsed.instructions.contains("Folge mir"))
        assertFalse(parsed.instructions.contains("Speichere dir"))
        assertFalse(parsed.instructions.contains("#foodporn"))
    }

    @Test
    fun `parses alternative headers like Du brauchst, So gehts, and English headings`() {
        val caption = """
            Crispy Halloumi Bowl
            Du brauchst:
            - 200 g Halloumi
            - 150 g Quinoa

            So geht's:
            1. Quinoa kochen.
            2. Halloumi anbraten.
        """.trimIndent()

        val parsed = RecipeTextParser.parseLocal(caption)
        assertNotNull(parsed)
        assertEquals("Crispy Halloumi Bowl", parsed!!.name)
        assertEquals(2, parsed.ingredients.size)
        assertEquals("Halloumi", parsed.ingredients[0].name)
        assertTrue(parsed.instructions.contains("1. Quinoa kochen."))
        assertTrue(parsed.instructions.contains("2. Halloumi anbraten."))

        val english = """
            Quick Oats
            Ingredients:
            - 80 g Haferflocken
            Instructions:
            Cook with milk for 5 Min.
        """.trimIndent()
        val parsedEnglish = RecipeTextParser.parseLocal(english)
        assertNotNull(parsedEnglish)
        assertEquals("Quick Oats", parsedEnglish!!.name)
        assertEquals(1, parsedEnglish.ingredients.size)
        assertEquals(5, parsedEnglish.prepTimeMinutes)
        assertTrue(parsedEnglish.instructions.contains("1. Cook with milk"))
    }

    @Test
    fun `returns null when input has only hashtags or boilerplate`() {
        val junk = """
            #foodporn #yummy #reels
            Folge mir für mehr!
            Speichere dir das Rezept
        """.trimIndent()

        assertNull(RecipeTextParser.parseLocal(junk))
        assertNull(RecipeTextParser.parseLocal("   \n  "))
    }
}
