package com.mealplanner.app.domain.model

import androidx.annotation.Keep
import java.util.Locale

@Keep
enum class IngredientCategory(
    val label: String,
    val sortOrder: Int
) {
    OBST_GEMUESE("Obst & Gemüse", 0),
    KUEHLREGAL("Kühlregal", 1),
    TROCKENSORTIMENT("Trockensortiment", 2),
    TIEFKUEHL("Tiefkühl", 3),
    SONSTIGES("Sonstiges", 4);

    companion object {
        fun fromKey(raw: String?): IngredientCategory {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return SONSTIGES
            return entries.firstOrNull {
                it.name.equals(trimmed, ignoreCase = true) ||
                    it.label.equals(trimmed, ignoreCase = true)
            } ?: SONSTIGES
        }
    }
}

object IngredientCategoryMapper {

    private val frozenKeywords = listOf(
        "tiefkühl", "tiefkuehl", "gefroren", "fischstäbchen", "pommes",
        "beerenmischung", "tk-", "-tk", "eiscreme", "speiseeis"
    )

    private val frozenTokenRegex = Regex("""(^|[\s(/])tk($|[\s)/,])""", RegexOption.IGNORE_CASE)

    private val dryGoodsPrioritizedKeywords = listOf(
        "kokosmilch", "passierte tomate", "gehackte tomate", "geschälte tomate",
        "tomatenmark", "pesto", "sojasauce", "kichererbsen", "kidneybohnen",
        "schwarze bohnen", "weiße bohnen", "rote linsen", "linsen", "olivenöl",
        "sesamöl", "sonnenblumenöl", "rapsöl", "erdnussöl", "balsamico"
    )

    private val produceKeywords = listOf(
        "tomate", "kirschtomate", "cherrytomate", "gurke", "paprika", "avocado",
        "zwiebel", "schalotte", "knoblauch", "ingwer", "spinat", "babyspinat",
        "rucola", "feldsalat", "eisbergsalat", "salat", "brokkoli", "karotte",
        "möhre", "zucchini", "aubergine", "kartoffel", "süßkartoffel", "kürbis",
        "champignon", "pilz", "lauch", "porree", "frühlingszwiebel", "lauchzwiebel",
        "sellerie", "radieschen", "kohlrabi", "blumenkohl", "weißkohl", "rotkohl",
        "wirsing", "spargel", "zuckerschote", "edamame", "mais", "apfel",
        "äpfel", "banane", "heidelbeere", "blaubeere", "erdbeere", "himbeere",
        "brombeere", "beere", "zitrone", "limette", "orange", "mandarine",
        "traube", "birne", "mango", "ananas", "pfirsich", "basilikum",
        "petersilie", "koriander", "schnittlauch", "minze", "dill", "rosmarin",
        "thymian", "chili", "peperoni", "obst", "gemüse", "granatapfel"
    )

    private val eggRegex = Regex("""(^|[\s(/])(ei|eier)($|[\s)/,])""", RegexOption.IGNORE_CASE)

    private val chilledKeywords = listOf(
        "milch", "hafermilch", "sojamilch", "mandelmilch", "haferdrink",
        "sahne", "schlagsahne", "kochcreme", "schmand", "crème fraîche",
        "creme fraiche", "quark", "magerquark", "joghurt", "skyr", "butter",
        "margarine", "käse", "feta", "mozzarella", "burrata", "parmesan",
        "pecorino", "gouda", "cheddar", "emmentaler", "halloumi", "frischkäse",
        "ricotta", "mascarpone", "hähnchen", "hühnchen", "pute", "rind",
        "rinderhüft", "hackfleisch", "schwein", "speck", "schinken",
        "lachs", "forelle", "kabeljau", "fisch", "garnele", "tofu", "tempeh",
        "eier", "eigelb", "eiweiß", "hühnerei", "flammkuchenteig", "pizzateig",
        "blätterteig", "hefe", "wurst", "salami", "aufschnitt", "hummus"
    )

    private val dryKeywords = listOf(
        "reis", "basmatireis", "jasminreis", "risotto", "nudel", "pasta",
        "spaghetti", "penne", "rigatoni", "fusilli", "tagliatelle", "farfalle",
        "gnocchi", "mehl", "zucker", "puderzucker", "haferflocken", "müsli",
        "brot", "sauerteigbrot", "toast", "brötchen", "tortilla", "wrap",
        "taco", "couscous", "quinoa", "bulgur", "polenta", "stärke",
        "speisestärke", "backpulver", "vanillezucker", "essig", "sauce",
        "ketchup", "mayonnaise", "senf", "honig", "ahornsirup", "agavendicksaft",
        "marmelade", "nuss", "mandel", "cashew", "walnuss", "erdnuss",
        "pinienkern", "sesam", "sonnenblumenkern", "kürbiskern", "chia",
        "gewürz", "salz", "pfeffer", "curry", "paprikapulver", "kreuzkümmel",
        "kurkuma", "zimt", "oregano", "muskat", "brühe", "gemüsebrühe",
        "hühnerbrühe", "kakao", "schokolade", "öl", "dose", "glas",
        "cornflakes", "paniermehl", "semmelbrösel"
    )

    fun detectCategory(ingredientName: String): IngredientCategory {
        val normalized = ingredientName.trim().lowercase(Locale.GERMAN)
        if (normalized.isEmpty()) return IngredientCategory.SONSTIGES

        if (frozenKeywords.any { normalized.contains(it) } || frozenTokenRegex.containsMatchIn(normalized)) {
            return IngredientCategory.TIEFKUEHL
        }
        if (dryGoodsPrioritizedKeywords.any { normalized.contains(it) }) {
            return IngredientCategory.TROCKENSORTIMENT
        }
        if (produceKeywords.any { normalized.contains(it) }) {
            return IngredientCategory.OBST_GEMUESE
        }
        if (chilledKeywords.any { normalized.contains(it) } || eggRegex.containsMatchIn(normalized)) {
            return IngredientCategory.KUEHLREGAL
        }
        if (dryKeywords.any { normalized.contains(it) }) {
            return IngredientCategory.TROCKENSORTIMENT
        }
        return IngredientCategory.SONSTIGES
    }
}
