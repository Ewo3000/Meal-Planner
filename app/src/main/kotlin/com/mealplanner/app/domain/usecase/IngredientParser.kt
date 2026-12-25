package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.IngredientCategoryMapper
import com.mealplanner.app.domain.model.IngredientItem
import java.util.Locale

object IngredientParser {

    private val bulletPrefixOnlyRegex = Regex("""^[\s•\-*+–—·]+""")
    private val slashPluralArtifactRegex = Regex("""(?<=\p{L})/(en|n|e)\b""", RegexOption.IGNORE_CASE)
    private val parenPluralArtifactRegex = Regex("""\((?:en|er|n|e|s)\)""", RegexOption.IGNORE_CASE)
    private val emptyParensRegex = Regex("""\(\s*\)""")
    private val leadingSpecialCharsRegex = Regex("""^[^\p{L}\p{N}(]+""")
    private val multiWhitespaceRegex = Regex("""\s+""")
    private val paprikaschoteRegex = Regex("""\bpaprikaschoten?\b""", RegexOption.IGNORE_CASE)
    private val amountUnitNameRegex = Regex(
        """^(\d+(?:[.,/]\d+)?)\s*(g|kg|ml|l|el|tl|stücke|stück|stk\.?|prise|prisen|bund|dose|dosen|gläser|glas|scheibe|scheiben|zehe|zehen|packung|pck\.?|becher|tasse|tassen|rolle|rollen|handvoll|päckchen)?\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val attachedUnitRegex = Regex(
        """^(\d+(?:[.,/]\d+)?)(g|kg|ml|l)\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val unicodeFractionValues: Map<Char, Double> = mapOf(
        '½' to 0.5,
        '¼' to 0.25,
        '¾' to 0.75,
        '⅓' to (1.0 / 3.0),
        '⅔' to (2.0 / 3.0),
        '⅛' to 0.125,
        '⅜' to 0.375,
        '⅝' to 0.625,
        '⅞' to 0.875
    )
    private val leadingUnicodeFractionRegex = Regex("""^(\d+)?\s*([½¼¾⅓⅔⅛⅜⅝⅞])(?=\s|$|\p{L})""")
    private val vagueAmountRegex = Regex(
        """^(etwas|wenig|ein\s+wenig|n\.\s*b\.|nach\s+bedarf)\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )

    private val splitDelimitersRegex = Regex("""[\n;]|(?<!\d),(?!\d)""")

    private val continuationAdjectivePrefixes = listOf(
        "geschält",
        "gestückelt",
        "gehackt",
        "gewürfelt",
        "glatt",
        "kraus",
        "frisch",
        "gerieben",
        "passiert",
        "geschnitten",
        "gehobelt",
        "gepresst",
        "gemahlen",
        "getrocknet",
        "gefroren",
        "tiefgekühlt",
        "entkernt",
        "entsteint",
        "halbiert",
        "geviertelt",
        "zerkleinert",
        "püriert",
        "geröstet",
        "gekocht",
        "gegart",
        "eingelegt",
        "abgetropft",
        "aufgetaut",
        "gewürzt",
        "ungesalzen",
        "gesalzen",
        "ungesüßt",
        "gesüßt"
    )

    private val continuationPhrasePrefixes = listOf(
        "fein ",
        "grob ",
        "klein ",
        "dünn ",
        "in scheiben",
        "in würfeln",
        "in streifen",
        "in ringen",
        "aus der dose",
        "aus dem glas",
        "nach geschmack",
        "nach bedarf",
        "zum braten",
        "zum garnieren",
        "zum bestreuen",
        "zum abschmecken"
    )

    /**
     * Parses free-form smart-paste text (e.g. manual shopping input "2 l Hafermilch, Bananen"
     * or pasted multiline ingredient lists). Commas separate items, EXCEPT when the following
     * fragment is a preparation/state adjective or parenthetical note (e.g. "Tomaten, gestückelt").
     */
    fun parseSmartPaste(raw: String, isBasic: Boolean = false): List<IngredientItem> {
        val entries = raw
            .split(splitDelimitersRegex)
            .map { cleanRawEntry(it) }
            .filter { it.isNotEmpty() }

        val parsed = entries.map { entry ->
            parseSingleEntry(entry, isBasic)
        }
        return mergeContinuationFragments(parsed)
    }

    /**
     * Parses pre-segmented recipe ingredient lines (e.g. from JSON-LD URL import or recipe text
     * sections). Commas inside a single ingredient line never split ingredients, and continuation
     * lines without amount/unit starting with preparation adjectives or parentheses are merged
     * into the previous ingredient.
     */
    fun parseRecipeLines(lines: List<String>, isBasic: Boolean = false): List<IngredientItem> {
        val entries = lines
            .flatMap { it.split("\n") }
            .map { cleanRawEntry(it) }
            .filter { it.isNotEmpty() }

        val parsed = entries.map { entry ->
            parseSingleEntry(entry, isBasic)
        }
        return mergeContinuationFragments(parsed)
    }

    private fun mergeContinuationFragments(items: List<IngredientItem>): List<IngredientItem> {
        if (items.size <= 1) return items
        val result = mutableListOf<IngredientItem>()
        for (item in items) {
            val previous = result.lastOrNull()
            if (previous != null && isContinuationFragment(item)) {
                val fragment = item.name.trim()
                val separator = if (fragment.startsWith("(")) " " else ", "
                val mergedName = "${previous.name}$separator$fragment"
                result[result.lastIndex] = previous.copy(
                    name = mergedName,
                    isBasic = previous.isBasic || item.isBasic
                )
            } else {
                result.add(item)
            }
        }
        return result
    }

    private fun isContinuationFragment(item: IngredientItem): Boolean {
        if (item.amount.isNotBlank() || item.unit.isNotBlank()) return false
        val text = item.name.trim()
        if (text.isEmpty()) return false
        if (text.startsWith("(")) return true

        val lower = text.lowercase(Locale.GERMAN)
        if (continuationPhrasePrefixes.any { lower.startsWith(it) }) return true

        val firstToken = lower
            .split(Regex("""[\s,;:(]+"""))
            .firstOrNull { it.isNotBlank() }
            ?: return false

        return continuationAdjectivePrefixes.any { prefix ->
            firstToken.startsWith(prefix)
        }
    }

    private fun parseSingleEntry(rawEntry: String, isBasic: Boolean): IngredientItem {
        val entry = normalizeLeadingUnicodeFractions(rawEntry)
        val attachedMatch = attachedUnitRegex.matchEntire(entry)
        if (attachedMatch != null) {
            val amount = attachedMatch.groupValues[1].trim()
            val unit = normalizeUnit(attachedMatch.groupValues[2].trim())
            val name = cleanIngredientName(attachedMatch.groupValues[3])
            return IngredientItem(
                name = name,
                amount = amount,
                unit = unit,
                isBasic = isBasic,
                category = IngredientCategoryMapper.detectCategory(name)
            )
        }

        val spacedMatch = amountUnitNameRegex.matchEntire(entry)
        if (spacedMatch != null) {
            val amount = spacedMatch.groupValues[1].trim()
            val rawUnit = spacedMatch.groupValues[2].trim()
            val name = cleanIngredientName(spacedMatch.groupValues[3])
            if (name.isNotEmpty()) {
                return IngredientItem(
                    name = name,
                    amount = amount,
                    unit = normalizeUnit(rawUnit),
                    isBasic = isBasic,
                    category = IngredientCategoryMapper.detectCategory(name)
                )
            }
        }

        val vagueMatch = vagueAmountRegex.matchEntire(entry)
        if (vagueMatch != null) {
            val amount = vagueMatch.groupValues[1].trim()
            val name = cleanIngredientName(vagueMatch.groupValues[2])
            if (name.isNotEmpty()) {
                return IngredientItem(
                    name = name,
                    amount = amount,
                    unit = "",
                    isBasic = isBasic,
                    category = IngredientCategoryMapper.detectCategory(name)
                )
            }
        }

        val cleanedName = cleanIngredientName(entry)
        return IngredientItem(
            name = cleanedName,
            amount = "",
            unit = "",
            isBasic = isBasic,
            category = IngredientCategoryMapper.detectCategory(cleanedName)
        )
    }

    private fun normalizeLeadingUnicodeFractions(entry: String): String {
        val match = leadingUnicodeFractionRegex.find(entry) ?: return entry
        val whole = match.groupValues[1].toDoubleOrNull() ?: 0.0
        val fractionChar = match.groupValues[2].firstOrNull() ?: return entry
        val fractionVal = unicodeFractionValues[fractionChar] ?: return entry
        val total = whole + fractionVal
        val decimals = when (fractionChar) {
            '⅛', '⅜', '⅝', '⅞' -> 3
            else -> 2
        }
        val formatted = String.format(Locale.GERMAN, "%.${decimals}f", total)
            .trimEnd('0')
            .trimEnd(',')
        return formatted + entry.substring(match.range.last + 1)
    }

    private fun cleanRawEntry(raw: String): String {
        return raw
            .replace(bulletPrefixOnlyRegex, "")
            .replace(slashPluralArtifactRegex, "$1")
            .replace(parenPluralArtifactRegex, "")
            .replace(emptyParensRegex, "")
            .replace(multiWhitespaceRegex, " ")
            .trim()
    }

    private fun cleanIngredientName(rawName: String): String {
        return rawName
            .replace(slashPluralArtifactRegex, "$1")
            .replace(parenPluralArtifactRegex, "")
            .replace(emptyParensRegex, "")
            .replace(leadingSpecialCharsRegex, "")
            .replace(paprikaschoteRegex, "Paprika")
            .replace(multiWhitespaceRegex, " ")
            .trim()
    }

    private fun normalizeUnit(rawUnit: String): String {
        val cleaned = rawUnit
            .replace(slashPluralArtifactRegex, "$1")
            .replace(parenPluralArtifactRegex, "")
            .replace(emptyParensRegex, "")
            .removeSuffix(".")
            .trim()
        return when (cleaned.lowercase()) {
            "el" -> "EL"
            "tl" -> "TL"
            "stk", "stück", "stücke" -> "Stück"
            "g", "kg", "ml", "l" -> cleaned.lowercase()
            else -> cleaned
        }
    }
}
