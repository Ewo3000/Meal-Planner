package com.mealplanner.app

import com.mealplanner.app.data.media.RecipeTextParser
import com.mealplanner.app.data.media.RecipeUrlImporter
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.domain.usecase.IngredientNameNormalizer
import com.mealplanner.app.domain.usecase.IngredientParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IngredientParserTest {

    @Test
    fun `parseSmartPaste parses multiline and comma separated ingredients with amounts units and categories`() {
        val input = """
            - 250 g Kirschtomaten
            • 1,5 EL Olivenöl
            2 Stück Paprika, Basilikum
            400ml Kokosmilch
        """.trimIndent()

        val parsed = IngredientParser.parseSmartPaste(input)

        assertEquals(5, parsed.size)

        assertEquals("Kirschtomaten", parsed[0].name)
        assertEquals("250", parsed[0].amount)
        assertEquals("g", parsed[0].unit)
        assertEquals(IngredientCategory.OBST_GEMUESE, parsed[0].category)

        assertEquals("Olivenöl", parsed[1].name)
        assertEquals("1,5", parsed[1].amount)
        assertEquals("EL", parsed[1].unit)
        assertEquals(IngredientCategory.TROCKENSORTIMENT, parsed[1].category)

        assertEquals("Paprika", parsed[2].name)
        assertEquals("2", parsed[2].amount)
        assertEquals("Stück", parsed[2].unit)
        assertEquals(IngredientCategory.OBST_GEMUESE, parsed[2].category)

        assertEquals("Basilikum", parsed[3].name)
        assertEquals("", parsed[3].amount)
        assertEquals(IngredientCategory.OBST_GEMUESE, parsed[3].category)

        assertEquals("Kokosmilch", parsed[4].name)
        assertEquals("400", parsed[4].amount)
        assertEquals("ml", parsed[4].unit)
        assertEquals(IngredientCategory.TROCKENSORTIMENT, parsed[4].category)
    }

    @Test
    fun `parseSmartPaste cleans German import plural artifacts and empty parens`() {
        val input = """
            1 Zwiebel(n)
            2 Zehe/n Knoblauch
            1 Paprikaschote(n)
            100 g Tomate(n) ()
            1 Dose(n) Kichererbsen
        """.trimIndent()

        val parsed = IngredientParser.parseSmartPaste(input)

        assertEquals(5, parsed.size)
        assertEquals("Zwiebel", parsed[0].name)
        assertEquals("1", parsed[0].amount)
        assertEquals("", parsed[0].unit)

        assertEquals("Knoblauch", parsed[1].name)
        assertEquals("2", parsed[1].amount)
        assertEquals("Zehen", parsed[1].unit)

        assertEquals("Paprika", parsed[2].name)
        assertEquals("1", parsed[2].amount)

        assertEquals("Tomate", parsed[3].name)
        assertEquals("100", parsed[3].amount)
        assertEquals("g", parsed[3].unit)

        assertEquals("Kichererbsen", parsed[4].name)
        assertEquals("1", parsed[4].amount)
        assertEquals("Dose", parsed[4].unit)
    }

    @Test
    fun `canonicalKey ignores leading filler adjectives while preserving meaningful descriptors`() {
        assertEquals(
            IngredientNameNormalizer.canonicalKey("Tomaten"),
            IngredientNameNormalizer.canonicalKey("frische Tomaten")
        )
        assertEquals(
            IngredientNameNormalizer.canonicalKey("Zwiebel(n)"),
            IngredientNameNormalizer.canonicalKey("große bio Zwiebel")
        )
        assertNotEquals(
            IngredientNameNormalizer.canonicalKey("Tomaten"),
            IngredientNameNormalizer.canonicalKey("passierte Tomaten")
        )
    }

    @Test
    fun `mergeDuplicateIngredients sums amounts across RecipeUrlImporter and RecipeTextParser`() {
        val items = IngredientParser.parseSmartPaste(
            """
            1 Paprikaschote(n)
            1 Paprikaschote(n)
            200 g frische Tomaten
            150 g Tomaten
            """.trimIndent()
        )
        val merged = IngredientAmountUtils.mergeDuplicateIngredients(items)

        assertEquals(2, merged.size)
        assertEquals("Paprika", merged[0].name)
        assertEquals("2", merged[0].amount)
        assertEquals("Stück", merged[0].unit)

        assertEquals("Tomaten", merged[1].name)
        assertEquals("350", merged[1].amount)
        assertEquals("g", merged[1].unit)

        val textParsed = RecipeTextParser.parseLocal(
            """
            Paprika-Pfanne
            Zutaten:
            - 1 Paprikaschote(n)
            - 1 Paprikaschote(n)
            Zubereitung:
            Alles anbraten.
            """.trimIndent()
        )
        assertNotNull(textParsed)
        assertEquals(1, textParsed!!.ingredients.size)
        assertEquals("2", textParsed.ingredients[0].amount)
        assertEquals("Stück", textParsed.ingredients[0].unit)
        assertEquals("Paprika", textParsed.ingredients[0].name)

        val html = """
            <html><head><script type="application/ld+json">
            {
              "@context": "https://schema.org",
              "@type": "Recipe",
              "name": "Tomatensalat",
              "recipeIngredient": ["200 g frische Tomaten", "150 g Tomaten"],
              "recipeInstructions": ["Mischen."]
            }
            </script></head><body></body></html>
        """.trimIndent()
        val urlParsed = RecipeUrlImporter.parseRecipeHtml(html, "https://example.com/salat")
        assertNotNull(urlParsed)
        assertEquals(1, urlParsed!!.ingredients.size)
        assertEquals("350", urlParsed.ingredients[0].amount)
        assertEquals("g", urlParsed.ingredients[0].unit)
        assertEquals("Tomaten", urlParsed.ingredients[0].name)
    }

    @Test
    fun `parseRecipeLines and parseSmartPaste keep comma descriptors and merge continuation lines`() {
        // 1. Single line with comma descriptor must NOT split into two items
        val commaSmart = IngredientParser.parseSmartPaste("Tomaten, gestückelt")
        assertEquals(1, commaSmart.size)
        assertEquals("Tomaten, gestückelt", commaSmart[0].name)

        val commaRecipe = IngredientParser.parseRecipeLines(listOf("Tomaten, gestückelt"))
        assertEquals(1, commaRecipe.size)
        assertEquals("Tomaten, gestückelt", commaRecipe[0].name)

        // 2. Multiline Chefkoch pattern: amount + ingredient followed by adjective + parens
        val chefkochLines = IngredientParser.parseRecipeLines(
            listOf(
                "600 ml Tomaten",
                "geschälte (aus der Dose)",
                "etwas Petersilie",
                "glatte",
                "100 g Parmesan",
                "frisch gerieben",
                "400 g Kichererbsen",
                "(abgetropft)"
            )
        )
        assertEquals(4, chefkochLines.size)

        assertEquals("Tomaten, geschälte (aus der Dose)", chefkochLines[0].name)
        assertEquals("600", chefkochLines[0].amount)
        assertEquals("ml", chefkochLines[0].unit)

        assertEquals("Petersilie, glatte", chefkochLines[1].name)
        assertEquals("etwas", chefkochLines[1].amount)
        assertEquals("", chefkochLines[1].unit)

        assertEquals("Parmesan, frisch gerieben", chefkochLines[2].name)
        assertEquals("100", chefkochLines[2].amount)
        assertEquals("g", chefkochLines[2].unit)

        assertEquals("Kichererbsen (abgetropft)", chefkochLines[3].name)
        assertEquals("400", chefkochLines[3].amount)
        assertEquals("g", chefkochLines[3].unit)
    }

    @Test
    fun `RecipeUrlImporter and RecipeTextParser preserve Chefkoch comma and continuation ingredients`() {
        val html = """
            <html><head><script type="application/ld+json">
            {
              "@context": "https://schema.org",
              "@type": "Recipe",
              "name": "Chefkoch Pasta",
              "recipeIngredient": [
                "400 g Tomaten, gestückelt",
                "600 ml Tomaten",
                "geschälte (aus der Dose)",
                "etwas Petersilie",
                "glatte"
              ],
              "recipeInstructions": ["Alles kochen."]
            }
            </script></head><body></body></html>
        """.trimIndent()

        val urlRecipe = RecipeUrlImporter.parseRecipeHtml(html, "https://www.chefkoch.de/rezepte/123/pasta.html")
        assertNotNull(urlRecipe)
        assertEquals(3, urlRecipe!!.ingredients.size)
        assertEquals("Tomaten, gestückelt", urlRecipe.ingredients[0].name)
        assertEquals("400", urlRecipe.ingredients[0].amount)
        assertEquals("g", urlRecipe.ingredients[0].unit)

        assertEquals("Tomaten, geschälte (aus der Dose)", urlRecipe.ingredients[1].name)
        assertEquals("600", urlRecipe.ingredients[1].amount)
        assertEquals("ml", urlRecipe.ingredients[1].unit)

        assertEquals("Petersilie, glatte", urlRecipe.ingredients[2].name)
        assertEquals("etwas", urlRecipe.ingredients[2].amount)

        val rawText = """
            Tomatensauce
            Zutaten:
            - 400 g Tomaten, gestückelt
            - 600 ml Tomaten
            geschälte (aus der Dose)
            - etwas Petersilie
            glatte
            - 200 g Mozzarella
            (in Scheiben)
            Zubereitung:
            Köcheln lassen.
        """.trimIndent()

        val textRecipe = RecipeTextParser.parseLocal(rawText)
        assertNotNull(textRecipe)
        assertEquals(4, textRecipe!!.ingredients.size)
        assertEquals("Tomaten, gestückelt", textRecipe.ingredients[0].name)
        assertEquals("Tomaten, geschälte (aus der Dose)", textRecipe.ingredients[1].name)
        assertEquals("600", textRecipe.ingredients[1].amount)
        assertEquals("ml", textRecipe.ingredients[1].unit)
        assertEquals("Petersilie, glatte", textRecipe.ingredients[2].name)
        assertEquals("Mozzarella (in Scheiben)", textRecipe.ingredients[3].name)
    }

    @Test
    fun `matchesPantryKey rejects German compound false positives while preserving singular plural`() {
        assertFalse(IngredientNameNormalizer.matchesPantryKey("Kokosmilch", "Milch"))
        assertFalse(IngredientNameNormalizer.matchesPantryKey("Puderzucker", "Zucker"))
        assertFalse(IngredientNameNormalizer.matchesPantryKey("Vanillezucker", "Zucker"))
        assertFalse(IngredientNameNormalizer.matchesPantryKey("Erdnussbutter", "Butter"))
        assertFalse(IngredientNameNormalizer.matchesPantryKey("Süßkartoffeln", "Kartoffeln"))
        assertFalse(IngredientNameNormalizer.matchesPantryKey("Glasnudeln", "Nudeln"))

        assertTrue(IngredientNameNormalizer.matchesPantryKey("Kartoffel", "Kartoffeln"))
        assertTrue(IngredientNameNormalizer.matchesPantryKey("Kartoffeln", "Kartoffel"))
        assertTrue(IngredientNameNormalizer.matchesPantryKey("Zwiebel", "Zwiebeln"))
        assertTrue(IngredientNameNormalizer.matchesPantryKey("Zwiebeln", "Zwiebel"))
    }

    @Test
    fun `canonicalKey preserves color adjectives to keep distinct varieties separate`() {
        assertNotEquals(
            IngredientNameNormalizer.canonicalKey("Grüne Bohnen"),
            IngredientNameNormalizer.canonicalKey("Schwarze Bohnen")
        )
        assertNotEquals(
            IngredientNameNormalizer.canonicalKey("Rote Currypaste"),
            IngredientNameNormalizer.canonicalKey("Grüne Currypaste")
        )
        assertNotEquals(
            IngredientNameNormalizer.canonicalKey("Rote Linsen"),
            IngredientNameNormalizer.canonicalKey("Braune Linsen")
        )
    }

    @Test
    fun `parseSmartPaste and parseRecipeLines normalize standalone and mixed unicode fractions`() {
        val parsed = IngredientParser.parseRecipeLines(
            listOf(
                "½ Zitrone",
                "1½ TL Salz",
                "1 ½ EL Olivenöl",
                "¼ Bund Petersilie",
                "¾ l Gemüsebrühe",
                "⅓ TL Muskat",
                "⅔ Tasse Reis",
                "⅛ TL Cayenne",
                "⅜ l Milch",
                "⅝ kg Mehl",
                "⅞ l Wasser"
            )
        )

        assertEquals(11, parsed.size)

        assertEquals("Zitrone", parsed[0].name)
        assertEquals(0.5, IngredientAmountUtils.parseNumber(parsed[0].amount)!!, 1e-6)
        assertEquals("", parsed[0].unit)

        assertEquals("Salz", parsed[1].name)
        assertEquals(1.5, IngredientAmountUtils.parseNumber(parsed[1].amount)!!, 1e-6)
        assertEquals("TL", parsed[1].unit)
        assertEquals("3 TL Salz", IngredientAmountUtils.formatScaledLabel(parsed[1].name, parsed[1].amount, parsed[1].unit, 2.0))

        assertEquals("Olivenöl", parsed[2].name)
        assertEquals(1.5, IngredientAmountUtils.parseNumber(parsed[2].amount)!!, 1e-6)
        assertEquals("EL", parsed[2].unit)
        assertEquals("3 EL Olivenöl", IngredientAmountUtils.formatScaledLabel(parsed[2].name, parsed[2].amount, parsed[2].unit, 2.0))

        assertEquals("Petersilie", parsed[3].name)
        assertEquals(0.25, IngredientAmountUtils.parseNumber(parsed[3].amount)!!, 1e-6)
        assertEquals("Bund", parsed[3].unit)
        assertEquals("0,5 Bund Petersilie", IngredientAmountUtils.formatScaledLabel(parsed[3].name, parsed[3].amount, parsed[3].unit, 2.0))

        assertEquals("Gemüsebrühe", parsed[4].name)
        assertEquals(0.75, IngredientAmountUtils.parseNumber(parsed[4].amount)!!, 1e-6)
        assertEquals("l", parsed[4].unit)

        assertEquals("Muskat", parsed[5].name)
        assertEquals(0.33, IngredientAmountUtils.parseNumber(parsed[5].amount)!!, 0.01)

        assertEquals("Reis", parsed[6].name)
        assertEquals(0.67, IngredientAmountUtils.parseNumber(parsed[6].amount)!!, 0.01)

        assertEquals("Cayenne", parsed[7].name)
        assertEquals(0.125, IngredientAmountUtils.parseNumber(parsed[7].amount)!!, 1e-6)

        assertEquals("Milch", parsed[8].name)
        assertEquals(0.375, IngredientAmountUtils.parseNumber(parsed[8].amount)!!, 1e-6)

        assertEquals("Mehl", parsed[9].name)
        assertEquals(0.625, IngredientAmountUtils.parseNumber(parsed[9].amount)!!, 1e-6)

        assertEquals("Wasser", parsed[10].name)
        assertEquals(0.875, IngredientAmountUtils.parseNumber(parsed[10].amount)!!, 1e-6)
    }
}
