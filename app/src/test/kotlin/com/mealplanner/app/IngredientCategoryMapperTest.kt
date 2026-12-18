package com.mealplanner.app

import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.IngredientCategoryMapper
import org.junit.Assert.assertEquals
import org.junit.Test

class IngredientCategoryMapperTest {

    @Test
    fun `detectCategory maps German ingredients accurately and falls back to Sonstiges`() {
        assertEquals(IngredientCategory.OBST_GEMUESE, IngredientCategoryMapper.detectCategory("Kirschtomaten"))
        assertEquals(IngredientCategory.OBST_GEMUESE, IngredientCategoryMapper.detectCategory("Babyspinat"))
        assertEquals(IngredientCategory.KUEHLREGAL, IngredientCategoryMapper.detectCategory("Magerquark"))
        assertEquals(IngredientCategory.KUEHLREGAL, IngredientCategoryMapper.detectCategory("Hafermilch"))
        assertEquals(IngredientCategory.KUEHLREGAL, IngredientCategoryMapper.detectCategory("Ei"))
        assertEquals(IngredientCategory.KUEHLREGAL, IngredientCategoryMapper.detectCategory("Eier"))
        assertEquals(IngredientCategory.TROCKENSORTIMENT, IngredientCategoryMapper.detectCategory("Kokosmilch"))
        assertEquals(IngredientCategory.TROCKENSORTIMENT, IngredientCategoryMapper.detectCategory("Basmatireis"))
        assertEquals(IngredientCategory.TROCKENSORTIMENT, IngredientCategoryMapper.detectCategory("Jasminreis"))
        assertEquals(IngredientCategory.TIEFKUEHL, IngredientCategoryMapper.detectCategory("TK-Spinat"))
        assertEquals(IngredientCategory.TIEFKUEHL, IngredientCategoryMapper.detectCategory("Tiefkühl Erbsen"))
        assertEquals(IngredientCategory.SONSTIGES, IngredientCategoryMapper.detectCategory("Küchenrolle"))
        assertEquals(IngredientCategory.SONSTIGES, IngredientCategoryMapper.detectCategory("   "))
    }
}
