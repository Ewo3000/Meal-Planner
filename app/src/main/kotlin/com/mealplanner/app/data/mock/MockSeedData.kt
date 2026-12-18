package com.mealplanner.app.data.mock

import com.mealplanner.app.data.local.DayPlanDto
import com.mealplanner.app.data.local.DishDto
import com.mealplanner.app.data.local.IngredientDto
import com.mealplanner.app.data.local.MealCacheSnapshotDto
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.startOfWeekMonday
import java.time.LocalDate
import java.util.Locale

object MockSeedData {

    fun createSeedSnapshot(today: LocalDate = LocalDate.now()): MealCacheSnapshotDto {
        val now = System.currentTimeMillis()
        val dishes = listOf(
            DishDto(
                id = "dish-teriyaki-salmon",
                name = "Teriyaki-Lachs Bowl",
                ingredients = listOf(
                    IngredientDto("Lachsfilet", "300", "g"),
                    IngredientDto("Jasminreis", "180", "g"),
                    IngredientDto("Edamame", "150", "g"),
                    IngredientDto("Avocado", "1", "Stück"),
                    IngredientDto("Gurke", "0,5", "Stück"),
                    IngredientDto("Sojasauce", "3", "EL", isBasic = true),
                    IngredientDto("Sesamöl", "1", "EL", isBasic = true)
                ),
                tags = listOf("High-Protein", "Schnell"),
                lastEatenDateIso = today.minusDays(16).toString(),
                fallbackCategory = "BOWL",
                updatedAt = now
            ),
            DishDto(
                id = "dish-burrata-pasta",
                name = "Cremige Tomaten-Burrata-Pasta",
                ingredients = listOf(
                    IngredientDto("Rigatoni", "250", "g"),
                    IngredientDto("Kirschtomaten", "300", "g"),
                    IngredientDto("Burrata", "1", "Stück"),
                    IngredientDto("Knoblauch", "2", "Zehen", isBasic = true),
                    IngredientDto("Olivenöl", "2", "EL", isBasic = true),
                    IngredientDto("Basilikum", "1", "Bund"),
                    IngredientDto("Salz & Pfeffer", "", "", isBasic = true)
                ),
                tags = listOf("Schnell", "Vegetarisch"),
                lastEatenDateIso = today.minusDays(3).toString(),
                fallbackCategory = "PASTA",
                updatedAt = now
            ),
            DishDto(
                id = "dish-chicken-curry",
                name = "Hähnchen-Curry mit Kichererbsen",
                ingredients = listOf(
                    IngredientDto("Hähnchenbrust", "350", "g"),
                    IngredientDto("Kichererbsen (Dose)", "1", "Dose"),
                    IngredientDto("Kokosmilch", "400", "ml"),
                    IngredientDto("Basmatireis", "180", "g"),
                    IngredientDto("Zwiebel", "1", "Stück", isBasic = true),
                    IngredientDto("Currypulver", "2", "TL", isBasic = true),
                    IngredientDto("Babyspinat", "100", "g")
                ),
                tags = listOf("High-Protein", "Meal-Prep", "One-Pot"),
                lastEatenDateIso = today.minusDays(11).toString(),
                fallbackCategory = "CURRY",
                updatedAt = now
            ),
            DishDto(
                id = "dish-halloumi-wraps",
                name = "Knusprige Halloumi-Wraps",
                ingredients = listOf(
                    IngredientDto("Halloumi", "225", "g"),
                    IngredientDto("Weizen-Tortillas", "4", "Stück"),
                    IngredientDto("Rote Paprika", "1", "Stück"),
                    IngredientDto("Joghurt", "150", "g"),
                    IngredientDto("Rucola", "60", "g"),
                    IngredientDto("Olivenöl", "1", "EL", isBasic = true)
                ),
                tags = listOf("Schnell", "Vegetarisch"),
                lastEatenDateIso = today.minusDays(19).toString(),
                fallbackCategory = "BOWL",
                updatedAt = now
            ),
            DishDto(
                id = "dish-oven-veggies-feta",
                name = "Ofengemüse mit Feta & Kräuterquark",
                ingredients = listOf(
                    IngredientDto("Süßkartoffel", "400", "g"),
                    IngredientDto("Zucchini", "1", "Stück"),
                    IngredientDto("Rote Paprika", "1", "Stück"),
                    IngredientDto("Feta", "200", "g"),
                    IngredientDto("Magerquark", "250", "g"),
                    IngredientDto("Rosmarin", "1", "TL", isBasic = true),
                    IngredientDto("Olivenöl", "2", "EL", isBasic = true)
                ),
                tags = listOf("Vegetarisch", "Meal-Prep"),
                lastEatenDateIso = today.minusDays(7).toString(),
                fallbackCategory = "PFANNE",
                updatedAt = now
            ),
            DishDto(
                id = "dish-beef-broccoli",
                name = "Rindfleisch-Brokkoli-Stir-Fry",
                ingredients = listOf(
                    IngredientDto("Rinderhüftsteak", "320", "g"),
                    IngredientDto("Brokkoli", "400", "g"),
                    IngredientDto("Jasminreis", "160", "g"),
                    IngredientDto("Ingwer", "20", "g"),
                    IngredientDto("Knoblauch", "2", "Zehen", isBasic = true),
                    IngredientDto("Sojasauce", "3", "EL", isBasic = true),
                    IngredientDto("Sesamöl", "1", "EL", isBasic = true)
                ),
                tags = listOf("High-Protein", "Schnell", "Low-Carb"),
                lastEatenDateIso = today.minusDays(22).toString(),
                fallbackCategory = "PFANNE",
                updatedAt = now
            ),
            DishDto(
                id = "dish-lentil-bolognese",
                name = "Linsen-Bolognese",
                ingredients = listOf(
                    IngredientDto("Rote Linsen", "180", "g"),
                    IngredientDto("Passierte Tomaten", "500", "ml"),
                    IngredientDto("Spaghetti", "250", "g"),
                    IngredientDto("Karotten", "2", "Stück"),
                    IngredientDto("Zwiebel", "1", "Stück", isBasic = true),
                    IngredientDto("Knoblauch", "2", "Zehen", isBasic = true),
                    IngredientDto("Salz & Pfeffer", "", "", isBasic = true)
                ),
                tags = listOf("Vegetarisch", "Meal-Prep", "One-Pot"),
                lastEatenDateIso = today.minusDays(14).toString(),
                fallbackCategory = "PASTA",
                updatedAt = now
            ),
            DishDto(
                id = "dish-shakshuka",
                name = "Shakshuka mit Sauerteigbrot",
                ingredients = listOf(
                    IngredientDto("Eier", "4", "Stück"),
                    IngredientDto("Gehackte Tomaten (Dose)", "1", "Dose"),
                    IngredientDto("Sauerteigbrot", "4", "Scheiben"),
                    IngredientDto("Rote Paprika", "1", "Stück"),
                    IngredientDto("Feta", "100", "g"),
                    IngredientDto("Kreuzkümmel", "1", "TL", isBasic = true),
                    IngredientDto("Olivenöl", "1", "EL", isBasic = true)
                ),
                tags = listOf("Wochenende", "Vegetarisch", "One-Pot"),
                lastEatenDateIso = today.minusDays(9).toString(),
                fallbackCategory = "FRUEHSTUECK",
                updatedAt = now
            ),
            DishDto(
                id = "dish-protein-pancakes",
                name = "Protein-Pancakes mit Beeren",
                ingredients = listOf(
                    IngredientDto("Haferflocken", "120", "g"),
                    IngredientDto("Magerquark", "200", "g"),
                    IngredientDto("Eier", "2", "Stück"),
                    IngredientDto("Heidelbeeren", "150", "g"),
                    IngredientDto("Banane", "1", "Stück"),
                    IngredientDto("Backpulver", "1", "TL", isBasic = true)
                ),
                tags = listOf("Wochenende", "High-Protein", "Vegetarisch"),
                lastEatenDateIso = today.minusDays(6).toString(),
                fallbackCategory = "FRUEHSTUECK",
                updatedAt = now
            ),
            DishDto(
                id = "dish-flammkuchen",
                name = "Flammkuchen Elsässer Art",
                ingredients = listOf(
                    IngredientDto("Flammkuchenteig", "2", "Rollen"),
                    IngredientDto("Crème fraîche", "200", "g"),
                    IngredientDto("Schinkenwürfel", "125", "g"),
                    IngredientDto("Zwiebel", "2", "Stück", isBasic = true),
                    IngredientDto("Salz & Pfeffer", "", "", isBasic = true)
                ),
                tags = listOf("Wochenende", "Schnell"),
                lastEatenDateIso = null,
                fallbackCategory = "DEFAULT",
                updatedAt = now
            )
        )

        val pantryKeys = dishes
            .flatMap { it.ingredients }
            .filter { it.isBasic }
            .map { it.name.trim().lowercase(Locale.GERMAN) }
            .toSet()

        val weekMonday = today.startOfWeekMonday()
        val dayPlans = mapOf(
            weekMonday.toString() to DayPlanDto(
                dateIso = weekMonday.toString(),
                slots = mapOf(MealSlotType.DINNER.name to "dish-burrata-pasta"),
                updatedAt = now
            ),
            weekMonday.plusDays(1).toString() to DayPlanDto(
                dateIso = weekMonday.plusDays(1).toString(),
                slots = mapOf(MealSlotType.DINNER.name to "dish-chicken-curry"),
                updatedAt = now
            ),
            weekMonday.plusDays(2).toString() to DayPlanDto(
                dateIso = weekMonday.plusDays(2).toString(),
                slots = mapOf(MealSlotType.DINNER.name to "dish-halloumi-wraps"),
                updatedAt = now
            ),
            weekMonday.plusDays(3).toString() to DayPlanDto(
                dateIso = weekMonday.plusDays(3).toString(),
                slots = mapOf(MealSlotType.DINNER.name to "dish-teriyaki-salmon"),
                updatedAt = now
            ),
            // Freitag bewusst leer gelassen für schnelles Ausprobieren von Smart-Add
            weekMonday.plusDays(5).toString() to DayPlanDto(
                dateIso = weekMonday.plusDays(5).toString(),
                slots = mapOf(
                    MealSlotType.BREAKFAST.name to "dish-protein-pancakes",
                    MealSlotType.DINNER.name to "dish-oven-veggies-feta"
                ),
                updatedAt = now
            ),
            weekMonday.plusDays(6).toString() to DayPlanDto(
                dateIso = weekMonday.plusDays(6).toString(),
                slots = mapOf(
                    MealSlotType.BREAKFAST.name to "dish-shakshuka",
                    MealSlotType.LUNCH.name to "dish-lentil-bolognese",
                    MealSlotType.DINNER.name to "dish-flammkuchen"
                ),
                updatedAt = now
            )
        )

        return MealCacheSnapshotDto(
            schemaVersion = 1,
            seeded = true,
            householdId = "local-household",
            dishes = dishes,
            dayPlans = dayPlans,
            checkedShoppingKeys = emptySet(),
            pantryIngredientKeys = pantryKeys,
            manualShoppingItems = emptyList()
        )
    }
}
