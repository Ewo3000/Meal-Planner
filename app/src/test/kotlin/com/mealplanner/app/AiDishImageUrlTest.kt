package com.mealplanner.app

import com.mealplanner.app.data.media.AiDishImageGenerator
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiDishImageUrlTest {

    @Test
    fun `builds valid Pollinations URL with English style prompt, category dishware, and seed`() {
        val url = AiDishImageGenerator.buildPollinationsUrl(
            dishName = "Teriyaki-Lachs Bowl",
            ingredients = listOf(
                IngredientItem("Lachsfilet", "300", "g"),
                IngredientItem("Avocado", "1", "Stück"),
                IngredientItem("Sojasauce", "3", "EL", isBasic = true)
            ),
            category = DishCategory.BOWL,
            seed = 12345
        )

        assertTrue(url.startsWith("https://image.pollinations.ai/prompt/"))
        assertTrue(url.contains("width=1024&height=1024&nologo=true&seed=12345"))
        assertTrue(url.contains("salmon%20fillet"))
        assertTrue(url.contains("ceramic%20bowl"))
    }

    @Test
    fun `varies prompt setting, camera angle, and surface across categories and seeds`() {
        val pastaPrompt = AiDishImageGenerator.buildPrompt(
            dishName = "Spaghetti Pesto",
            ingredients = listOf(IngredientItem("Spaghetti", "250", "g"), IngredientItem("Pesto", "2", "EL")),
            category = DishCategory.PASTA,
            seed = 1
        )
        val skilletPrompt = AiDishImageGenerator.buildPrompt(
            dishName = "Gemüsepfanne",
            ingredients = listOf(IngredientItem("Zucchini", "1", "Stück"), IngredientItem("Halloumi", "200", "g")),
            category = DishCategory.PFANNE,
            seed = 8
        )

        assertTrue(pastaPrompt.contains("pasta plate"))
        assertTrue(skilletPrompt.contains("cast-iron skillet"))
        assertTrue(skilletPrompt.contains("grilled halloumi cheese"))
        assertNotEquals(pastaPrompt, skilletPrompt)
    }

    @Test
    fun `infers dish fallback category from name and tags`() {
        assertEquals(DishCategory.PASTA, DishCategory.inferFrom("Cremige Tomaten-Burrata-Pasta"))
        assertEquals(DishCategory.BOWL, DishCategory.inferFrom("Teriyaki-Lachs Bowl"))
        assertEquals(DishCategory.CURRY, DishCategory.inferFrom("Hähnchen-Curry"))
        assertEquals(DishCategory.FRUEHSTUECK, DishCategory.inferFrom("Protein-Pancakes"))
        assertEquals(DishCategory.DEFAULT, DishCategory.inferFrom("Flammkuchen"))
    }

    @Test
    fun `builds authenticated gen pollinations URL when enabled`() {
        val url = AiDishImageGenerator.buildPollinationsUrl(
            dishName = "Spaghetti Bolognese",
            ingredients = listOf(IngredientItem("Spaghetti", "250", "g")),
            category = DishCategory.PASTA,
            seed = 777,
            useAuthenticatedEndpoint = true
        )

        assertTrue(url.startsWith("https://gen.pollinations.ai/image/"))
        assertTrue(url.contains("model=flux&width=1024&height=1024&seed=777"))
    }

    @Test
    fun `parses Retry-After header seconds safely`() {
        assertEquals(25, AiDishImageGenerator.parseRetryAfterSeconds("25"))
        assertEquals(10, AiDishImageGenerator.parseRetryAfterSeconds(" 10 "))
        assertNull(AiDishImageGenerator.parseRetryAfterSeconds("0"))
        assertNull(AiDishImageGenerator.parseRetryAfterSeconds("-5"))
        assertNull(AiDishImageGenerator.parseRetryAfterSeconds(null))
        assertNull(AiDishImageGenerator.parseRetryAfterSeconds("abc"))
    }

    @Test
    fun `formats clear German error messages for HTTP 402, 429, 503 and generic codes`() {
        val msg402WithRetry = AiDishImageGenerator.formatHttpErrorMessage(402, 25)
        assertTrue(msg402WithRetry.contains("25 Sekunden"))

        val msg402WithoutRetry = AiDishImageGenerator.formatHttpErrorMessage(402, null)
        assertTrue(msg402WithoutRetry.contains("HTTP 402"))
        assertTrue(msg402WithoutRetry.contains("30–60 Sekunden"))

        val msg429WithRetry = AiDishImageGenerator.formatHttpErrorMessage(429, 12)
        assertTrue(msg429WithRetry.contains("12 Sekunden"))

        val msg503 = AiDishImageGenerator.formatHttpErrorMessage(503, null)
        assertTrue(msg503.contains("überlastet"))
        assertTrue(msg503.contains("HTTP 503"))

        assertEquals(
            "KI-Bilddienst antwortete mit HTTP 500",
            AiDishImageGenerator.formatHttpErrorMessage(500, null)
        )
    }
}
