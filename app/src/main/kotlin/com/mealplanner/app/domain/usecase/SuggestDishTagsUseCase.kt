package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientItem
import java.util.Locale

class SuggestDishTagsUseCase {

    private val meatFishKeywords = listOf(
        "hähnchen", "hühnchen", "huhn", "pute", "truthahn", "geflügel",
        "rind", "kalb", "schwein", "lamm", "ente", "gans",
        "hackfleisch", "speck", "bacon", "schinken", "salami", "wurst",
        "bratwurst", "chorizo", "fleisch", "steak", "schnitzel", "gyros",
        "döner", "kassler", "leberkäse", "mettwurst", "bolognese", "gulasch",
        "lachs", "thunfisch", "forelle", "kabeljau", "fisch", "garnele",
        "garnelen", "shrimp", "scampi", "muschel", "tintenfisch", "calamari",
        "meeresfrüchte", "sardelle", "hering", "makrele", "dorade", "gelatine",
        "chicken", "beef", "pork", "salmon", "tuna"
    )

    private val hackBoundaryRegex = Regex("""(^|[\s(/\-])hack($|[\s)/,])""", RegexOption.IGNORE_CASE)

    private val highProteinKeywords = listOf(
        "hähnchen", "hühnchen", "pute", "rind", "lachs", "thunfisch",
        "magerquark", "quark", "skyr", "tvorog", "tofu", "linsen",
        "kichererbsen", "eier", "protein", "harzer", "hüttenkäse",
        "tempeh", "edamame", "garnelen", "seitan", "hackfleisch", "steak"
    )

    private val eggBoundaryRegex = Regex("""(^|[\s(/\-])(ei|eier)($|[\s)/,])""", RegexOption.IGNORE_CASE)

    private val breakfastKeywords = listOf(
        "haferflocken", "müsli", "joghurt", "beeren", "heidelbeeren",
        "blaubeeren", "erdbeeren", "himbeeren", "brötchen", "toast",
        "marmelade", "pfannkuchen", "pancake", "porridge", "granola",
        "croissant", "frühstück", "rührei", "spiegelei"
    )

    private val grillKeywords = listOf(
        "grill", "bbq", "halloumi", "grillkäse", "bratwurst",
        "steak", "spieß", "spiess", "marinade", "maiskolben",
        "nackensteak", "barbecue"
    )

    private val carbKeywords = listOf(
        "nudel", "pasta", "spaghetti", "penne", "rigatoni", "fusilli",
        "tagliatelle", "lasagne", "gnocchi", "spätzle", "reis", "risotto",
        "kartoffel", "süßkartoffel", "pommes", "knödel", "brot", "brötchen",
        "toast", "baguette", "ciabatta", "mehl", "zucker", "tortilla",
        "wrap", "couscous", "bulgur", "haferflocken", "müsli", "quinoa",
        "polenta", "pizzateig", "blätterteig", "flammkuchenteig",
        "semmelbrösel", "paniermehl"
    )

    operator fun invoke(
        dishName: String,
        ingredients: List<IngredientItem>,
        fallbackCategory: String = DishCategory.DEFAULT.key,
        prepTimeMinutes: Int? = null,
        proteinGrams: Int? = null
    ): Set<String> {
        val cleanName = dishName.trim().lowercase(Locale.GERMAN)
        val normalizedNames = ingredients.map { it.name.trim().lowercase(Locale.GERMAN) }
            .filter { it.isNotEmpty() }
        val canonicalNames = ingredients.map { IngredientNameNormalizer.canonicalKey(it.name) }
            .filter { it.isNotEmpty() }
        val allTexts = (listOf(cleanName) + normalizedNames + canonicalNames).filter { it.isNotEmpty() }

        val suggested = linkedSetOf<String>()

        // 1. Schnell
        if (prepTimeMinutes != null && prepTimeMinutes <= 25) {
            suggested.add("Schnell")
        }

        // 2. Vegetarisch (>= 2 ingredients and no meat/fish/seafood)
        val hasMeatOrFish = allTexts.any { text ->
            meatFishKeywords.any { kw -> text.contains(kw) } || hackBoundaryRegex.containsMatchIn(text)
        }
        if (ingredients.size >= 2 && !hasMeatOrFish) {
            suggested.add("Vegetarisch")
        }

        // 3. High-Protein
        val hasProteinIngredient = allTexts.any { text ->
            highProteinKeywords.any { kw -> text.contains(kw) } || eggBoundaryRegex.containsMatchIn(text)
        }
        if ((proteinGrams != null && proteinGrams >= 30) || hasProteinIngredient) {
            suggested.add("High-Protein")
        }

        // 4. Frühstück
        val isBreakfastCategory = DishCategory.fromKey(fallbackCategory) == DishCategory.FRUEHSTUECK
        val hasBreakfastKeyword = allTexts.any { text ->
            breakfastKeywords.any { kw -> text.contains(kw) }
        }
        if (isBreakfastCategory || hasBreakfastKeyword) {
            suggested.add("Frühstück")
        }

        // 5. Grill
        val hasGrillKeyword = allTexts.any { text ->
            grillKeywords.any { kw -> text.contains(kw) }
        }
        if (hasGrillKeyword) {
            suggested.add("Grill")
        }

        // 6. Low-Carb (>= 2 ingredients and no carb keywords)
        val hasCarbKeyword = allTexts.any { text ->
            carbKeywords.any { kw -> text.contains(kw) }
        }
        if (ingredients.size >= 2 && !hasCarbKeyword) {
            suggested.add("Low-Carb")
        }

        return suggested
    }
}
