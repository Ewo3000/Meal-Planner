package com.mealplanner.app.data.media

import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.domain.usecase.IngredientParser
import java.util.Locale

object RecipeTextParser {

    private enum class Section {
        HEADER,
        INGREDIENTS,
        INSTRUCTIONS
    }

    private val inlineHashtagRegex = Regex("""(?:^|\s)#[\p{L}\p{N}_]+""")
    private val pureHashtagTokenRegex = Regex("""#[\p{L}\p{N}_]+""")
    private val urlRegex = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val leadingNoiseRegex = Regex("""^[^\p{L}\p{N}½¼¾]+""")
    private val leadingIngredientNoiseRegex = Regex("""^[^\p{L}\p{N}½¼¾(]+""")
    private val trailingTitleNoiseRegex = Regex("""[^\p{L}\p{N})]+$""")
    private val leadingInstructionEmojiRegex = Regex("""^[^\p{L}\p{N}(]+""")
    private val numberedStepRegex = Regex("""^\d+[.)]\s+.*""")
    private val quantityLeadRegex = Regex("""^(?:\d+(?:[.,/]\d+)?|[½¼¾])\s*\S+.*""")
    private val bulletLeadRegex = Regex("""^[-•*▪▫‣–—✓✔☑]\s+.*""")
    private val portionsHeaderRegex = Regex("""^für\s+(?:ca\.?\s*)?\d+\s+(?:portion(?:en)?|pers(?:onen)?)\b.*""")

    private val prepTimeRegex = Regex("""\b(\d{1,3})\s*(?:min\.?|minuten|mins)\b""", RegexOption.IGNORE_CASE)
    private val kcalRegex = Regex("""\b(\d{2,4})\s*kcal\b""", RegexOption.IGNORE_CASE)
    private val proteinAfterRegex = Regex("""\b(\d{1,3})\s*g\s*(?:protein|eiweiß|eiweiss)\b""", RegexOption.IGNORE_CASE)
    private val proteinBeforeRegex = Regex("""\b(?:protein|eiweiß|eiweiss)\s*[:\-]?\s*(\d{1,3})\s*g\b""", RegexOption.IGNORE_CASE)

    private val boilerplatePhrases = listOf(
        "folge mir",
        "follow me",
        "speichere dir",
        "speicher dir",
        "save this",
        "rezept speichern",
        "markiere jemanden",
        "markiere einen freund",
        "tag a friend",
        "link in bio",
        "kommentiere",
        "comment below",
        "abonniere",
        "lass gerne ein",
        "lass ein like",
        "like & share",
        "für mehr rezepte",
        "mehr rezepte",
        "werbung",
        "anzeige"
    )

    suspend fun parseRecipeText(
        rawText: String,
        sourceUrl: String = ""
    ): ImportedRecipe? = GeminiRecipeTextExtractor.extractOrFallback(
        rawText = rawText,
        sourceUrl = sourceUrl
    )

    fun parseLocal(rawText: String, sourceUrl: String = ""): ImportedRecipe? =
        parse(rawText = rawText, sourceUrl = sourceUrl)

    fun parse(rawText: String, sourceUrl: String = ""): ImportedRecipe? {
        val normalized = rawText.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (normalized.isEmpty()) return null

        val cleanedLines = normalized
            .split("\n")
            .map { it.trim() }
            .filter { line -> line.isNotEmpty() && !isPureHashtagOrNoiseLine(line) && !isBoilerplateLine(line) }
            .map { line -> inlineHashtagRegex.replace(line, " ").trim() }
            .filter { it.isNotEmpty() }

        if (cleanedLines.isEmpty()) return null

        var currentSection = Section.HEADER
        var title = ""
        val ingredientLines = mutableListOf<String>()
        val instructionLines = mutableListOf<String>()
        val uncategorizedLines = mutableListOf<String>()
        var hasExplicitSections = false

        for (line in cleanedLines) {
            val headerMatch = detectSectionHeader(line)
            if (headerMatch != null) {
                hasExplicitSections = true
                currentSection = headerMatch.first
                val remainder = headerMatch.second
                if (!remainder.isNullOrBlank()) {
                    when (currentSection) {
                        Section.INGREDIENTS -> ingredientLines.add(remainder)
                        Section.INSTRUCTIONS -> instructionLines.add(remainder)
                        Section.HEADER -> Unit
                    }
                }
                continue
            }

            when (currentSection) {
                Section.HEADER -> {
                    if (title.isEmpty()) {
                        val candidateTitle = cleanTitle(line)
                        if (candidateTitle.isNotEmpty()) {
                            title = candidateTitle
                        }
                    } else {
                        uncategorizedLines.add(line)
                    }
                }
                Section.INGREDIENTS -> ingredientLines.add(line)
                Section.INSTRUCTIONS -> instructionLines.add(line)
            }
        }

        if (!hasExplicitSections && uncategorizedLines.isNotEmpty()) {
            classifyUncategorizedLines(
                lines = uncategorizedLines,
                outIngredients = ingredientLines,
                outInstructions = instructionLines
            )
        } else if (hasExplicitSections && uncategorizedLines.isNotEmpty() && instructionLines.isEmpty()) {
            // Preserve intro/extra lines if no explicit instructions existed
            val proseLines = uncategorizedLines.filter { !looksLikeIngredientLine(it) }
            if (proseLines.isNotEmpty() && ingredientLines.isNotEmpty()) {
                instructionLines.addAll(proseLines)
            }
        }

        val parsedIngredients = IngredientAmountUtils.mergeDuplicateIngredients(
            IngredientParser.parseRecipeLines(
                ingredientLines.mapNotNull { cleanIngredientLine(it) }
            )
        )

        val formattedInstructions = formatInstructionSteps(instructionLines)

        if (title.isBlank() && parsedIngredients.isEmpty() && formattedInstructions.isBlank()) {
            return null
        }

        val prepTime = prepTimeRegex.find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.takeIf { it in 1..300 }
        val kcal = kcalRegex.find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.takeIf { it in 20..5000 }
        val protein = (proteinAfterRegex.find(normalized) ?: proteinBeforeRegex.find(normalized))
            ?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.takeIf { it in 1..400 }

        return ImportedRecipe(
            name = title.ifBlank { "Importiertes Rezept" },
            ingredients = parsedIngredients,
            instructions = formattedInstructions,
            prepTimeMinutes = prepTime,
            kcal = kcal,
            proteinGrams = protein,
            imageUrl = null,
            sourceUrl = sourceUrl.trim()
        )
    }

    private fun isPureHashtagOrNoiseLine(line: String): Boolean {
        val withoutTagsAndUrls = pureHashtagTokenRegex.replace(urlRegex.replace(line, ""), "")
        return withoutTagsAndUrls.none { it.isLetterOrDigit() }
    }

    private fun isBoilerplateLine(line: String): Boolean {
        val lower = line.lowercase(Locale.GERMAN)
        return boilerplatePhrases.any { phrase -> lower.contains(phrase) }
    }

    private fun detectSectionHeader(line: String): Pair<Section, String?>? {
        val trimmedLead = line.replace(leadingNoiseRegex, "").trim()
        if (trimmedLead.isEmpty()) return null

        val colonIndex = trimmedLead.indexOf(':')
        val headerCandidateRaw = if (colonIndex >= 0) trimmedLead.substring(0, colonIndex) else trimmedLead
        val remainder = if (colonIndex >= 0) trimmedLead.substring(colonIndex + 1).trim().takeIf { it.isNotEmpty() } else null

        val normalized = headerCandidateRaw
            .replace(Regex("""\([^)]*\)"""), "")
            .trim()
            .lowercase(Locale.GERMAN)
            .trimEnd('-', '–', '—')
            .trim()

        if (normalized.isEmpty()) return null

        val isIngredients = normalized in setOf(
            "zutaten",
            "ingredients",
            "du brauchst",
            "ihr braucht",
            "einkaufsliste"
        ) ||
            normalized.startsWith("zutaten ") ||
            normalized.startsWith("ingredients ") ||
            normalized.startsWith("du brauchst ") ||
            normalized.startsWith("ihr braucht ") ||
            ((normalized.startsWith("für ca.") || normalized.startsWith("für ca ") || portionsHeaderRegex.matches(normalized)) &&
                !normalized.contains("min") &&
                trimmedLead.length <= 40)

        if (isIngredients) {
            return Section.INGREDIENTS to remainder
        }

        val isInstructions = normalized in setOf(
            "zubereitung",
            "anleitung",
            "so geht's",
            "so gehts",
            "so wird's gemacht",
            "so wirds gemacht",
            "schritte",
            "instructions",
            "method",
            "directions"
        ) ||
            normalized.startsWith("zubereitung ") ||
            normalized.startsWith("anleitung ") ||
            normalized.startsWith("instructions ")

        if (isInstructions) {
            return Section.INSTRUCTIONS to remainder
        }

        return null
    }

    private fun cleanTitle(line: String): String {
        return line
            .replace(leadingNoiseRegex, "")
            .replace(trailingTitleNoiseRegex, "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun looksLikeIngredientLine(line: String): Boolean {
        val trimmed = line.trim()
        if (bulletLeadRegex.matches(trimmed)) return true
        val noNoise = trimmed.replace(leadingNoiseRegex, "").trim()
        return noNoise.length <= 75 && quantityLeadRegex.matches(noNoise) && !numberedStepRegex.matches(noNoise)
    }

    private fun classifyUncategorizedLines(
        lines: List<String>,
        outIngredients: MutableList<String>,
        outInstructions: MutableList<String>
    ) {
        for (line in lines) {
            if (looksLikeIngredientLine(line)) {
                outIngredients.add(line)
            } else {
                outInstructions.add(line)
            }
        }
    }

    private fun cleanIngredientLine(line: String): String? {
        val stripped = line.replace(leadingIngredientNoiseRegex, "").trim()
        if (stripped.isEmpty()) return null
        // Skip sub-headings inside ingredient lists like "Für die Sauce:"
        if (stripped.endsWith(":") && stripped.none { it.isDigit() }) return null
        return stripped
    }

    private fun formatInstructionSteps(lines: List<String>): String {
        val cleaned = lines
            .map { it.replace(leadingInstructionEmojiRegex, "").trim() }
            .filter { it.isNotEmpty() }

        return cleaned.mapIndexed { index, step ->
            if (numberedStepRegex.matches(step)) step else "${index + 1}. $step"
        }.joinToString("\n\n")
    }
}
