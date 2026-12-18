package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.IngredientItem
import java.util.Locale
import kotlin.math.abs

object IngredientNameNormalizer {

    private val singularToPlural: Map<String, String> = mapOf(
        "tomate" to "tomaten",
        "kirschtomate" to "kirschtomaten",
        "cherrytomate" to "cherrytomaten",
        "zwiebel" to "zwiebeln",
        "frühlingszwiebel" to "frühlingszwiebeln",
        "lauchzwiebel" to "lauchzwiebeln",
        "schalotte" to "schalotten",
        "karotte" to "karotten",
        "möhre" to "möhren",
        "kartoffel" to "kartoffeln",
        "süßkartoffel" to "süßkartoffeln",
        "gurke" to "gurken",
        "ei" to "eier",
        "banane" to "bananen",
        "apfel" to "äpfel",
        "zitrone" to "zitronen",
        "limette" to "limetten",
        "orange" to "orangen",
        "champignon" to "champignons",
        "pilz" to "pilze",
        "avocado" to "avocados",
        "knoblauchzehe" to "knoblauchzehen",
        "erdbeere" to "erdbeeren",
        "himbeere" to "himbeeren",
        "blaubeere" to "blaubeeren",
        "heidelbeere" to "heidelbeeren",
        "olive" to "oliven",
        "kichererbse" to "kichererbsen",
        "bohne" to "bohnen",
        "kidneybohne" to "kidneybohnen",
        "linse" to "linsen",
        "rote linse" to "rote linsen",
        "nudel" to "nudeln",
        "garnele" to "garnelen",
        "mandel" to "mandeln",
        "walnuss" to "walnüsse",
        "haselnuss" to "haselnüsse",
        "tortilla" to "tortillas",
        "brötchen" to "brötchen",
        "paprika" to "paprika",
        "paprikaschote" to "paprika",
        "paprikaschoten" to "paprika",
        "gemüsezwiebel" to "zwiebeln",
        "gemüsezwiebeln" to "zwiebeln",
        "speisezwiebel" to "zwiebeln",
        "speisezwiebeln" to "zwiebeln",
        "haushaltszwiebel" to "zwiebeln",
        "haushaltszwiebeln" to "zwiebeln",
        "metzgerzwiebel" to "zwiebeln",
        "metzgerzwiebeln" to "zwiebeln",
        "speisekartoffel" to "kartoffeln",
        "speisekartoffeln" to "kartoffeln",
        "pellkartoffel" to "kartoffeln",
        "pellkartoffeln" to "kartoffeln",
        "chilischote" to "chilischoten",
        "chilischoten" to "chilischoten",
        "chili" to "chilischoten",
        "chilis" to "chilischoten",
        "peperoni" to "chilischoten"
    )

    private val descriptorAdjectives: Set<String> = setOf(
        "frisch", "frische", "frischer", "frisches", "frischem", "frischen",
        "groß", "große", "großer", "großes", "großem", "großen",
        "gross", "grosse", "grosser", "grosses",
        "klein", "kleine", "kleiner", "kleines", "kleinem", "kleinen",
        "mittelgroß", "mittelgroße", "mittelgroßer", "mittelgroßes",
        "mittelgross", "mittelgrosse", "mittelgrosser", "mittelgrosses",
        "dick", "dicke", "dicker", "dickes",
        "dünn", "dünne", "dünner", "dünnes",
        "rot", "rote", "roter", "rotes", "rotem", "roten",
        "grün", "grüne", "grüner", "grünes", "grünem", "grünen",
        "gelb", "gelbe", "gelber", "gelbes", "gelbem", "gelben",
        "weiß", "weiße", "weißer", "weißes", "weißem", "weißen",
        "weiss", "weisse", "weisser", "weisses",
        "braun", "braune", "brauner", "braunes",
        "schwarz", "schwarze", "schwarzer", "schwarzes",
        "bio",
        "reif", "reife", "reifer", "reifes",
        "gehackt", "gehackte", "gehackter", "gehacktes",
        "gewürfelt", "gewürfelte", "geschnitten", "geschnittene",
        "geschält", "geschälte", "entkernt", "entkernte",
        "festkochend", "festkochende", "mehligkochend", "mehligkochende",
        "scharf", "scharfe", "scharfer", "scharfes",
        "mild", "milde", "milder", "mildes"
    )

    private val artifactRegex = Regex("""\((?:en|er|n|e|s|\s*)\)""", RegexOption.IGNORE_CASE)

    fun canonicalKey(rawName: String): String {
        val cleaned = rawName.trim()
            .replace(artifactRegex, "")
            .replace(",", " ")
            .replace(Regex("""\s+"""), " ")
            .lowercase(Locale.GERMAN)
            .trim()
        if (cleaned.isEmpty()) return ""

        singularToPlural[cleaned]?.let { return it }

        val rawTokens = cleaned.split(" ").map { token ->
            if (token.startsWith("bio-") && token.length > 4) {
                token.removePrefix("bio-")
            } else {
                token
            }
        }
        val filteredTokens = rawTokens.filterNot { it in descriptorAdjectives }
        val effectiveTokens = if (filteredTokens.isNotEmpty()) filteredTokens else rawTokens
        val normalized = effectiveTokens.joinToString(" ")
        return singularToPlural[normalized] ?: normalized
    }

    fun stemToken(token: String): String {
        val t = token.trim().lowercase(Locale.GERMAN)
        return when {
            t.length > 4 && (t.endsWith("en") || t.endsWith("er") || t.endsWith("es")) ->
                t.dropLast(2)
            t.length > 3 && (t.endsWith("n") || t.endsWith("e")) ->
                t.dropLast(1)
            t.length > 4 && t.endsWith("s") ->
                t.dropLast(1)
            else -> t
        }
    }

    fun matchesPantryKey(ingredientNameOrKey: String, pantryNameOrKey: String): Boolean {
        val ingCanonical = canonicalKey(ingredientNameOrKey)
        val pantryCanonical = canonicalKey(pantryNameOrKey)
        if (ingCanonical.isBlank() || pantryCanonical.isBlank()) return false
        if (ingCanonical == pantryCanonical) return true

        val ingTokens = ingCanonical.split(" ").filter { it.isNotBlank() }
        val pantryTokens = pantryCanonical.split(" ").filter { it.isNotBlank() }
        if (ingTokens.isEmpty() || pantryTokens.isEmpty()) return false

        if (ingTokens.size == 1 && pantryTokens.size == 1) {
            val ingStem = stemToken(ingTokens.first())
            val pantryStem = stemToken(pantryTokens.first())
            if (ingStem.length >= 4 && ingStem == pantryStem) return true
        }

        if (pantryTokens.size == 1) {
            val pTok = pantryTokens.first()
            val pStem = stemToken(pTok)
            if (pStem.length < 4) return false

            if (ingTokens.any { it == pTok || stemToken(it) == pStem }) {
                return true
            }

            val lastStem = stemToken(ingTokens.last())
            if (lastStem.endsWith(pStem) && lastStem.length >= pStem.length + 3) {
                return true
            }
        }

        return false
    }
}

object IngredientAmountUtils {

    fun parseNumber(raw: String): Double? {
        val cleaned = raw.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        cleaned.toDoubleOrNull()?.let { return it }
        val fractionParts = cleaned.split("/")
        if (fractionParts.size == 2) {
            val num = fractionParts[0].trim().toDoubleOrNull()
            val den = fractionParts[1].trim().toDoubleOrNull()
            if (num != null && den != null && den != 0.0) {
                return num / den
            }
        }
        return null
    }

    fun formatNumber(value: Double): String {
        val rounded = value.toLong()
        return if (abs(value - rounded.toDouble()) < 1e-6) {
            rounded.toString()
        } else {
            val formatted = String.format(Locale.GERMAN, "%.2f", value)
            formatted.trimEnd('0').trimEnd(',')
        }
    }

    fun formatScaledLabel(
        name: String,
        amount: String,
        unit: String,
        multiplier: Double
    ): String {
        val cleanName = name.trim()
        val cleanAmount = amount.trim()
        val cleanUnit = unit.trim()
        if (cleanAmount.isEmpty() && cleanUnit.isEmpty()) {
            return cleanName
        }
        val effectiveAmount = if (abs(multiplier - 1.0) < 1e-6 || cleanAmount.isEmpty()) {
            cleanAmount
        } else {
            val parsed = parseNumber(cleanAmount)
            if (parsed != null) {
                formatNumber(parsed * multiplier)
            } else {
                "$cleanAmount (${formatNumber(multiplier)}×)"
            }
        }
        val qty = listOf(effectiveAmount, cleanUnit)
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        return if (qty.isNotEmpty()) "$qty $cleanName" else cleanName
    }

    fun mergeDuplicateIngredients(items: List<IngredientItem>): List<IngredientItem> {
        if (items.size <= 1) return items
        val grouped = LinkedHashMap<String, MutableList<IngredientItem>>()
        for (item in items) {
            val key = IngredientNameNormalizer.canonicalKey(item.name)
                .ifBlank { item.normalizedKey }
            grouped.getOrPut(key) { mutableListOf() }.add(item)
        }
        return grouped.values.map { group ->
            if (group.size == 1) group.first() else mergeGroup(group)
        }
    }

    private fun mergeGroup(group: List<IngredientItem>): IngredientItem {
        val preferred = group.minByOrNull { it.name.length } ?: group.first()
        val isBasic = group.any { it.isBasic }
        val category = group.first().category

        val withAmount = group.filter { it.amount.isNotBlank() || it.unit.isNotBlank() }
        if (withAmount.isEmpty()) {
            return preferred.copy(isBasic = isBasic, category = category)
        }

        val parsedEntries = withAmount.map { item ->
            Triple(parseNumber(item.amount), item.unit.trim(), item)
        }

        if (parsedEntries.all { it.first != null }) {
            val unitsLower = parsedEntries.map { it.second.lowercase(Locale.GERMAN) }.toSet()

            // Same unit or countable ("", "stück")
            if (unitsLower.size == 1 || unitsLower.all { it.isEmpty() || it == "stück" }) {
                val total = parsedEntries.sumOf { it.first!! }
                val resolvedUnit = parsedEntries.firstOrNull { it.second.isNotBlank() }?.second
                    ?: if (parsedEntries.size > 1) "Stück" else ""
                return preferred.copy(
                    amount = formatNumber(total),
                    unit = resolvedUnit,
                    isBasic = isBasic,
                    category = category
                )
            }

            // Weight units (g / kg)
            if (unitsLower.all { it == "g" || it == "kg" }) {
                val totalGrams = parsedEntries.sumOf { (num, unit, _) ->
                    if (unit.equals("kg", ignoreCase = true)) num!! * 1000.0 else num!!
                }
                return preferred.copy(
                    amount = formatNumber(totalGrams),
                    unit = "g",
                    isBasic = isBasic,
                    category = category
                )
            }

            // Volume units (ml / l)
            if (unitsLower.all { it == "ml" || it == "l" }) {
                val totalMl = parsedEntries.sumOf { (num, unit, _) ->
                    if (unit.equals("l", ignoreCase = true)) num!! * 1000.0 else num!!
                }
                return preferred.copy(
                    amount = formatNumber(totalMl),
                    unit = "ml",
                    isBasic = isBasic,
                    category = category
                )
            }
        }

        val combined = withAmount.joinToString(" + ") { item ->
            listOf(item.amount.trim(), item.unit.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" ")
        }
        return preferred.copy(
            amount = combined,
            unit = "",
            isBasic = isBasic,
            category = category
        )
    }
}
