package com.mealplanner.app

import com.mealplanner.app.domain.usecase.IngredientIconMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IngredientIconMapperTest {

    @Test
    fun `contains at least 150 food keywords`() {
        assertTrue(
            "Expected >= 150 keywords, got ${IngredientIconMapper.keywordCount}",
            IngredientIconMapper.keywordCount >= 150
        )
    }

    @Test
    fun `maps common German ingredients accurately and falls back cleanly`() {
        assertEquals("🍗", IngredientIconMapper.iconFor("Hähnchenbrust"))
        assertEquals("🐟", IngredientIconMapper.iconFor("Lachsfilet"))
        assertEquals("🍝", IngredientIconMapper.iconFor("Spaghetti"))
        assertEquals("🍚", IngredientIconMapper.iconFor("Basmatireis"))
        assertEquals("🥔", IngredientIconMapper.iconFor("Kartoffeln"))
        assertEquals("🍠", IngredientIconMapper.iconFor("Süßkartoffel"))
        assertEquals("🍅", IngredientIconMapper.iconFor("Kirschtomaten"))
        assertEquals("🧅", IngredientIconMapper.iconFor("Zwiebel"))
        assertEquals("🧄", IngredientIconMapper.iconFor("Knoblauch"))
        assertEquals("🫑", IngredientIconMapper.iconFor("Rote Paprika"))
        assertEquals("🥦", IngredientIconMapper.iconFor("Brokkoli"))
        assertEquals("🥕", IngredientIconMapper.iconFor("Karotten"))
        assertEquals("🥚", IngredientIconMapper.iconFor("Eier"))
        assertEquals("🧀", IngredientIconMapper.iconFor("Feta"))
        assertEquals("🥛", IngredientIconMapper.iconFor("Magerquark"))
        assertEquals("🍋", IngredientIconMapper.iconFor("Zitrone"))
        assertEquals("🥑", IngredientIconMapper.iconFor("Avocado"))
        assertEquals("🍄", IngredientIconMapper.iconFor("Champignons"))
        assertEquals("🥬", IngredientIconMapper.iconFor("Babyspinat"))
        assertEquals("🥩", IngredientIconMapper.iconFor("Hackfleisch"))
        assertEquals("🥘", IngredientIconMapper.iconFor("Seitan"))
        assertEquals("🥘", IngredientIconMapper.iconFor("Unbekannte Spezialzutat"))
    }

    @Test
    fun `matches short 2-char keywords only on exact word match`() {
        assertEquals("🥚", IngredientIconMapper.iconFor("Ei"))
        assertEquals("🥚", IngredientIconMapper.iconFor("1 Ei"))
        assertEquals("🥘", IngredientIconMapper.iconFor("Haferbrei"))
        assertEquals("🥘", IngredientIconMapper.iconFor("Gemüse-Allerlei"))
    }
}
