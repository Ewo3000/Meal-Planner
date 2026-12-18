package com.mealplanner.app

import com.mealplanner.app.data.media.RecipeUrlImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeUrlImporterTest {

    @Test
    fun `extracts recipe from JSON-LD graph including ingredients, steps, duration, and nutrition`() {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {
              "@context": "https://schema.org",
              "@graph": [
                {
                  "@type": "WebPage",
                  "name": "Blog"
                },
                {
                  "@type": ["Recipe"],
                  "name": "Cremiges Kichererbsen-Curry &amp; Reis",
                  "totalTime": "PT1H15M",
                  "recipeIngredient": [
                    "400 g Kichererbsen",
                    "1 Dose Kokosmilch",
                    "250g Basmatireis"
                  ],
                  "recipeInstructions": [
                    { "@type": "HowToStep", "text": "Reis kochen." },
                    { "@type": "HowToStep", "text": "Curry 15 Min. k&ouml;cheln." }
                  ],
                  "nutrition": {
                    "@type": "NutritionInformation",
                    "calories": "640 kcal",
                    "proteinContent": "24 g"
                  },
                  "image": ["https://example.com/curry.jpg"]
                }
              ]
            }
            </script>
            </head><body></body></html>
        """.trimIndent()

        val parsed = RecipeUrlImporter.parseRecipeHtml(html, "https://example.com/curry")

        assertNotNull(parsed)
        assertEquals("Cremiges Kichererbsen-Curry & Reis", parsed!!.name)
        assertEquals(75, parsed.prepTimeMinutes)
        assertEquals(640, parsed.kcal)
        assertEquals(24, parsed.proteinGrams)
        assertEquals("https://example.com/curry.jpg", parsed.imageUrl)
        assertEquals(3, parsed.ingredients.size)
        assertEquals("Kichererbsen", parsed.ingredients[0].name)
        assertEquals("400", parsed.ingredients[0].amount)
        assertTrue(parsed.instructions.contains("1. Reis kochen."))
        assertTrue(parsed.instructions.contains("2. Curry 15 Min. köcheln."))
    }

    @Test
    fun `extractFirstUrl pulls url out of share sheet text`() {
        val shared = "Schau dir dieses Rezept an: https://www.chefkoch.de/rezepte/12345/pasta.html!"
        assertEquals(
            "https://www.chefkoch.de/rezepte/12345/pasta.html!",
            RecipeUrlImporter.extractFirstUrl(shared)
        )
    }

    @Test
    fun `detects social media URLs and extracts shared captions`() {
        assertTrue(RecipeUrlImporter.isSocialMediaUrl("https://www.instagram.com/reel/XYZ123/"))
        assertTrue(RecipeUrlImporter.isSocialMediaUrl("https://www.tiktok.com/@chef/video/12345"))
        assertFalse(RecipeUrlImporter.isSocialMediaUrl("https://www.chefkoch.de/rezepte/12345/pasta.html"))

        val withCaption = """
            Lachs-Teriyaki Bowl
            Zutaten:
            - 200 g Lachs
            - 150 g Reis
            https://www.instagram.com/reel/XYZ123/?igsh=abc
        """.trimIndent()
        val extracted = RecipeUrlImporter.extractSharedCaptionWithoutUrl(
            withCaption,
            "https://www.instagram.com/reel/XYZ123/?igsh=abc"
        )
        assertNotNull(extracted)
        assertTrue(extracted!!.contains("200 g Lachs"))

        val bareShare = "Schau dir diesen Beitrag auf Instagram an https://www.instagram.com/reel/XYZ123/"
        assertNull(
            RecipeUrlImporter.extractSharedCaptionWithoutUrl(
                bareShare,
                "https://www.instagram.com/reel/XYZ123/"
            )
        )
    }

    @Test
    fun `extracts Instagram recipe via OpenGraph meta tags and rejects login wall`() {
        val igHtml = """
            <html><head>
            <meta property="og:title" content="Chef on Instagram" />
            <meta property="og:image" content="https://scontent.cdninstagram.com/v/thumb.jpg" />
            <meta property="og:description" content="12K likes, 45 comments - chef on May 1, 2026: &quot;High-Protein Curry&#10;Zutaten:&#10;- 300 g Hähnchen&#10;- 200 ml Kokosmilch&#10;Zubereitung:&#10;Alles anbraten und köcheln.&quot;" />
            </head><body></body></html>
        """.trimIndent()

        val parsed = RecipeUrlImporter.parseRecipeHtml(igHtml, "https://www.instagram.com/reel/XYZ123/")
        assertNotNull(parsed)
        assertEquals("High-Protein Curry", parsed!!.name)
        assertEquals("https://scontent.cdninstagram.com/v/thumb.jpg", parsed.imageUrl)
        assertEquals(2, parsed.ingredients.size)
        assertEquals("Hähnchen", parsed.ingredients[0].name)
        assertTrue(parsed.instructions.contains("1. Alles anbraten"))

        val loginWallHtml = """
            <html><head>
            <meta property="og:title" content="Login • Instagram" />
            <meta property="og:description" content="Welcome back to Instagram. Sign in to check out what your friends, family &amp; interests have been capturing &amp; sharing around the world. Log in to Instagram" />
            </head><body></body></html>
        """.trimIndent()
        assertNull(RecipeUrlImporter.parseRecipeHtml(loginWallHtml, "https://www.instagram.com/reel/XYZ123/"))
    }
}
