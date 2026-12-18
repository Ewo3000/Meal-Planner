package com.mealplanner.app.data.media

import com.mealplanner.app.BuildConfig
import com.mealplanner.app.domain.model.IngredientCategoryMapper
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.SuggestedFridgeRecipe
import com.mealplanner.app.domain.usecase.IngredientNameNormalizer
import com.mealplanner.app.domain.usecase.IngredientParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class FridgeAiRecipeSuggester(
    private val apiKeyProvider: () -> String = { BuildConfig.GEMINI_API_KEY }
) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Serializable
    private data class GeminiSuggestedIngredient(
        val name: String = "",
        val amount: String = "",
        val unit: String = ""
    )

    @Serializable
    private data class GeminiSuggestedRecipe(
        val title: String = "",
        val prepTimeMinutes: Int? = null,
        val kcal: Int? = null,
        val proteinGrams: Int? = null,
        val ingredients: List<GeminiSuggestedIngredient> = emptyList(),
        val instructions: List<String> = emptyList(),
        val matchingIngredients: List<String> = emptyList(),
        val missingIngredients: List<String> = emptyList()
    )

    @Serializable
    private data class GeminiFridgeSuggestionsPayload(
        val recipes: List<GeminiSuggestedRecipe> = emptyList()
    )

    suspend fun suggestRecipes(
        availableIngredients: Set<String>,
        pantryKeys: Set<String> = emptySet(),
        includePantry: Boolean = true
    ): List<SuggestedFridgeRecipe> = withContext(Dispatchers.IO) {
        val cleanedAvailable = availableIngredients
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        if (cleanedAvailable.isEmpty()) return@withContext emptyList()

        val apiKey = apiKeyProvider().trim()
        if (apiKey.isNotEmpty()) {
            val geminiResult = try {
                requestGeminiSuggestions(
                    apiKey = apiKey,
                    availableIngredients = cleanedAvailable,
                    pantryKeys = pantryKeys,
                    includePantry = includePantry
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                emptyList()
            }
            if (geminiResult.isNotEmpty()) {
                return@withContext geminiResult
                    .distinctBy { it.title.trim().lowercase(Locale.GERMAN) }
                    .take(MAX_SUGGESTIONS)
            }
        }

        buildLocalFallback(
            availableIngredients = cleanedAvailable,
            pantryKeys = pantryKeys,
            includePantry = includePantry
        )
    }

    private fun requestGeminiSuggestions(
        apiKey: String,
        availableIngredients: Set<String>,
        pantryKeys: Set<String>,
        includePantry: Boolean
    ): List<SuggestedFridgeRecipe> {
        val endpoint =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent?key=$apiKey"
        val requestBody = buildRequestBody(
            availableIngredients = availableIngredients,
            pantryKeys = pantryKeys,
            includePantry = includePantry
        )

        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("User-Agent", "MealPlanner-Android/${BuildConfig.VERSION_NAME}")
        }

        return try {
            connection.outputStream.use { it.write(requestBody.toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Gemini API antwortete mit HTTP ${connection.responseCode}")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseGeminiResponseBody(
                responseBody = body,
                availableIngredients = availableIngredients,
                pantryKeys = pantryKeys,
                includePantry = includePantry
            )
        } finally {
            connection.disconnect()
        }
    }

    internal fun buildRequestBody(
        availableIngredients: Set<String>,
        pantryKeys: Set<String> = emptySet(),
        includePantry: Boolean = true
    ): String {
        val systemPrompt =
            "Du bist ein deutscher Alltags-Kochassistent. Schlage auf Basis der vorhandenen " +
                "Kühlschrank-Zutaten (und optional der Vorräte) 3 bis 5 realistische, alltagstaugliche " +
                "Rezepte auf Deutsch vor. Halte fehlende Einkaufszutaten möglichst klein. " +
                "Gib pro Rezept einen klaren Titel, realistische Zubereitungszeit in Minuten, " +
                "geschätzte Kalorien (kcal) und Protein (proteinGrams) pro Portion, strukturierte " +
                "Zutaten (name, amount als String, unit als String), prägnante Zubereitungsschritte " +
                "sowie listenweise matchingIngredients (bereits da) und missingIngredients (fehlt noch) an."

        val sortedFridge = availableIngredients
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .sorted()
        val userPrompt = buildString {
            append("Vorhandene Kühlschrank-Zutaten: ")
            append(sortedFridge.joinToString(", "))
            if (includePantry && pantryKeys.isNotEmpty()) {
                val sortedPantry = pantryKeys
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .sorted()
                    .take(25)
                if (sortedPantry.isNotEmpty()) {
                    append("\nZusätzliche Vorräte (Basis): ")
                    append(sortedPantry.joinToString(", "))
                }
            }
            append("\nLiefere 3 bis 5 abwechslungsreiche Rezeptideen im vorgegebenen JSON-Schema.")
        }

        return buildJsonObject {
            put(
                "systemInstruction",
                buildJsonObject {
                    put(
                        "parts",
                        buildJsonArray {
                            add(buildJsonObject { put("text", systemPrompt) })
                        }
                    )
                }
            )
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "parts",
                                buildJsonArray {
                                    add(buildJsonObject { put("text", userPrompt) })
                                }
                            )
                        }
                    )
                }
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put(
                        "thinkingConfig",
                        buildJsonObject {
                            put("thinkingLevel", "LOW")
                        }
                    )
                    put("responseMimeType", "application/json")
                    put("responseSchema", buildResponseSchema())
                }
            )
        }.toString()
    }

    private fun buildResponseSchema(): JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put(
            "properties",
            buildJsonObject {
                put(
                    "recipes",
                    buildJsonObject {
                        put("type", "ARRAY")
                        put(
                            "items",
                            buildJsonObject {
                                put("type", "OBJECT")
                                put(
                                    "properties",
                                    buildJsonObject {
                                        put("title", buildJsonObject { put("type", "STRING") })
                                        put(
                                            "prepTimeMinutes",
                                            buildJsonObject {
                                                put("type", "INTEGER")
                                                put("nullable", true)
                                            }
                                        )
                                        put(
                                            "kcal",
                                            buildJsonObject {
                                                put("type", "INTEGER")
                                                put("nullable", true)
                                            }
                                        )
                                        put(
                                            "proteinGrams",
                                            buildJsonObject {
                                                put("type", "INTEGER")
                                                put("nullable", true)
                                            }
                                        )
                                        put(
                                            "ingredients",
                                            buildJsonObject {
                                                put("type", "ARRAY")
                                                put(
                                                    "items",
                                                    buildJsonObject {
                                                        put("type", "OBJECT")
                                                        put(
                                                            "properties",
                                                            buildJsonObject {
                                                                put("name", buildJsonObject { put("type", "STRING") })
                                                                put("amount", buildJsonObject { put("type", "STRING") })
                                                                put("unit", buildJsonObject { put("type", "STRING") })
                                                            }
                                                        )
                                                        put(
                                                            "required",
                                                            buildJsonArray {
                                                                add(JsonPrimitive("name"))
                                                                add(JsonPrimitive("amount"))
                                                                add(JsonPrimitive("unit"))
                                                            }
                                                        )
                                                    }
                                                )
                                            }
                                        )
                                        put(
                                            "instructions",
                                            buildJsonObject {
                                                put("type", "ARRAY")
                                                put("items", buildJsonObject { put("type", "STRING") })
                                            }
                                        )
                                        put(
                                            "matchingIngredients",
                                            buildJsonObject {
                                                put("type", "ARRAY")
                                                put("items", buildJsonObject { put("type", "STRING") })
                                            }
                                        )
                                        put(
                                            "missingIngredients",
                                            buildJsonObject {
                                                put("type", "ARRAY")
                                                put("items", buildJsonObject { put("type", "STRING") })
                                            }
                                        )
                                    }
                                )
                                put(
                                    "required",
                                    buildJsonArray {
                                        add(JsonPrimitive("title"))
                                        add(JsonPrimitive("ingredients"))
                                        add(JsonPrimitive("instructions"))
                                        add(JsonPrimitive("matchingIngredients"))
                                        add(JsonPrimitive("missingIngredients"))
                                    }
                                )
                            }
                        )
                    }
                )
            }
        )
        put(
            "required",
            buildJsonArray {
                add(JsonPrimitive("recipes"))
            }
        )
    }

    internal fun parseGeminiResponseBody(
        responseBody: String,
        availableIngredients: Set<String> = emptySet(),
        pantryKeys: Set<String> = emptySet(),
        includePantry: Boolean = true
    ): List<SuggestedFridgeRecipe> {
        val root = runCatching { json.parseToJsonElement(responseBody) as? JsonObject }.getOrNull()
            ?: return emptyList()
        val candidateJsonText = extractCandidateText(root) ?: return emptyList()
        val payload = runCatching {
            json.decodeFromString<GeminiFridgeSuggestionsPayload>(candidateJsonText)
        }.getOrNull() ?: return emptyList()

        val availableCanonical = buildAvailableCanonicalSet(
            availableIngredients = availableIngredients,
            pantryKeys = pantryKeys,
            includePantry = includePantry
        )

        return payload.recipes
            .mapNotNull { raw ->
                val cleanTitle = raw.title.trim()
                if (cleanTitle.isEmpty()) return@mapNotNull null

                val mappedIngredients = raw.ingredients
                    .flatMap { ing ->
                        val rawName = ing.name.trim()
                        if (rawName.isEmpty()) {
                            emptyList()
                        } else {
                            val rawAmount = ing.amount.trim()
                            val rawUnit = ing.unit.trim()
                            if (rawAmount.isEmpty() && rawUnit.isEmpty()) {
                                IngredientParser.parseSmartPaste(rawName)
                            } else {
                                listOf(
                                    IngredientItem(
                                        name = rawName,
                                        amount = rawAmount,
                                        unit = rawUnit,
                                        category = IngredientCategoryMapper.detectCategory(rawName)
                                    )
                                )
                            }
                        }
                    }
                    .distinctBy { it.normalizedKey }

                val formattedInstructions = raw.instructions
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .mapIndexed { index, step ->
                        if (numberedStepRegex.matches(step)) step else "${index + 1}. $step"
                    }
                    .joinToString("\n\n")

                if (mappedIngredients.isEmpty() && formattedInstructions.isEmpty()) {
                    return@mapNotNull null
                }

                val (matching, missing) = if (availableCanonical.isNotEmpty() && mappedIngredients.isNotEmpty()) {
                    partitionIngredients(mappedIngredients, availableCanonical, includePantry)
                } else {
                    raw.matchingIngredients.map { it.trim() }.filter { it.isNotEmpty() }.distinct() to
                        raw.missingIngredients.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                }

                SuggestedFridgeRecipe(
                    title = cleanTitle,
                    prepTimeMinutes = raw.prepTimeMinutes?.takeIf { it > 0 },
                    kcal = raw.kcal?.takeIf { it > 0 },
                    proteinGrams = raw.proteinGrams?.takeIf { it > 0 },
                    ingredients = mappedIngredients,
                    instructions = formattedInstructions,
                    matchingIngredients = matching,
                    missingIngredients = missing,
                    isFromAi = true
                )
            }
            .distinctBy { it.title.trim().lowercase(Locale.GERMAN) }
            .take(MAX_SUGGESTIONS)
    }

    internal fun buildLocalFallback(
        availableIngredients: Set<String>,
        pantryKeys: Set<String> = emptySet(),
        includePantry: Boolean = true
    ): List<SuggestedFridgeRecipe> {
        val cleanedAvailable = availableIngredients
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { IngredientNameNormalizer.canonicalKey(it) }
            .sorted()
        if (cleanedAvailable.isEmpty()) return emptyList()

        val availableCanonical = buildAvailableCanonicalSet(
            availableIngredients = cleanedAvailable.toSet(),
            pantryKeys = pantryKeys,
            includePantry = includePantry
        )

        val scoredTemplates = fallbackTemplates
            .map { template ->
                val (matching, missing) = partitionIngredients(
                    ingredients = template.ingredients,
                    availableCanonical = availableCanonical,
                    includePantry = includePantry
                )
                ScoredFallback(
                    recipe = SuggestedFridgeRecipe(
                        title = template.title,
                        prepTimeMinutes = template.prepTimeMinutes,
                        kcal = template.kcal,
                        proteinGrams = template.proteinGrams,
                        ingredients = template.ingredients,
                        instructions = template.instructions,
                        matchingIngredients = matching,
                        missingIngredients = missing,
                        isFromAi = false
                    ),
                    matchedCount = matching.size,
                    missingCount = missing.size
                )
            }
            .filter { it.matchedCount > 0 }
            .sortedWith(
                compareByDescending<ScoredFallback> { it.matchedCount }
                    .thenBy { it.missingCount }
                    .thenBy { it.recipe.title }
            )
            .map { it.recipe }

        val dynamicSuggestions = buildDynamicSuggestions(
            cleanedAvailable = cleanedAvailable,
            availableCanonical = availableCanonical,
            includePantry = includePantry
        )

        val combined = (scoredTemplates + dynamicSuggestions)
            .distinctBy { it.title.trim().lowercase(Locale.GERMAN) }
            .take(MAX_SUGGESTIONS)

        return if (combined.size >= MIN_SUGGESTIONS) {
            combined.take(4.coerceAtMost(MAX_SUGGESTIONS))
        } else {
            combined
        }
    }

    private fun buildDynamicSuggestions(
        cleanedAvailable: List<String>,
        availableCanonical: Set<String>,
        includePantry: Boolean
    ): List<SuggestedFridgeRecipe> {
        val first = cleanedAvailable.first()
        val second = cleanedAvailable.getOrNull(1)
        val extraUserItems = cleanedAvailable.drop(2).take(2)
        val focusLabel = if (second != null) "$first & $second" else first

        fun itemFor(name: String, amount: String = "", unit: String = "", isBasic: Boolean = false): IngredientItem =
            IngredientItem(
                name = name,
                amount = amount,
                unit = unit,
                isBasic = isBasic,
                category = IngredientCategoryMapper.detectCategory(name)
            )

        val userIngredientItems = cleanedAvailable.take(4).map { itemFor(it) }

        val panIngredients = (userIngredientItems + listOf(
            itemFor("Zwiebeln", "1", "Stück", isBasic = true),
            itemFor("Knoblauchzehe", "1", "Stück", isBasic = true),
            itemFor("Olivenöl", "1", "EL", isBasic = true),
            itemFor("Reis", "150", "g")
        )).distinctBy { it.normalizedKey }

        val pastaIngredients = (userIngredientItems + listOf(
            itemFor("Nudeln", "250", "g"),
            itemFor("Frischkäse", "100", "g"),
            itemFor("Knoblauchzehe", "1", "Stück", isBasic = true),
            itemFor("Olivenöl", "1", "EL", isBasic = true)
        )).distinctBy { it.normalizedKey }

        val bowlIngredients = (userIngredientItems + listOf(
            itemFor("Quinoa oder Couscous", "150", "g"),
            itemFor("Joghurt", "100", "g"),
            itemFor("Zitrone", "0.5", "Stück"),
            itemFor("Olivenöl", "1", "EL", isBasic = true)
        )).distinctBy { it.normalizedKey }

        val ovenIngredients = (userIngredientItems + listOf(
            itemFor("Kartoffeln", "400", "g"),
            itemFor("Feta", "120", "g"),
            itemFor("Olivenöl", "2", "EL", isBasic = true)
        )).distinctBy { it.normalizedKey }

        val candidates = listOf(
            TemplateRecipe(
                title = "Schnelle $focusLabel-Pfanne",
                prepTimeMinutes = 20,
                kcal = 520,
                proteinGrams = 28,
                ingredients = panIngredients,
                instructions = buildString {
                    append("1. Reis nach Packungsanweisung garen.\n\n")
                    append("2. $focusLabel")
                    if (extraUserItems.isNotEmpty()) append(" sowie ${extraUserItems.joinToString(", ")}")
                    append(" vorbereiten und klein schneiden.\n\n")
                    append("3. Zwiebel und Knoblauch in Olivenöl anschwitzen, übrige Zutaten 6–8 Minuten anbraten, abschmecken und mit Reis servieren.")
                }
            ),
            TemplateRecipe(
                title = "Cremige $first-Pasta",
                prepTimeMinutes = 20,
                kcal = 590,
                proteinGrams = 24,
                ingredients = pastaIngredients,
                instructions = "1. Nudeln in Salzwasser al dente kochen, etwas Kochwasser auffangen.\n\n" +
                    "2. $focusLabel in Olivenöl mit Knoblauch kurz anbraten.\n\n" +
                    "3. Frischkäse und einen Schuss Nudelwasser einrühren, mit den Nudeln schwenken und würzen."
            ),
            TemplateRecipe(
                title = "Bunte $first-Bowl",
                prepTimeMinutes = 18,
                kcal = 480,
                proteinGrams = 22,
                ingredients = bowlIngredients,
                instructions = "1. Quinoa oder Couscous zubereiten und leicht abkühlen lassen.\n\n" +
                    "2. $focusLabel mundgerecht vorbereiten (bei Bedarf kurz anbraten).\n\n" +
                    "3. Alles in einer Bowl anrichten und mit Joghurt-Zitronen-Dressing beträufeln."
            ),
            TemplateRecipe(
                title = "Ofenblech mit $focusLabel",
                prepTimeMinutes = 30,
                kcal = 540,
                proteinGrams = 25,
                ingredients = ovenIngredients,
                instructions = "1. Backofen auf 200 °C Umluft vorheizen.\n\n" +
                    "2. Kartoffeln und $focusLabel in Stücke schneiden, mit Olivenöl, Salz und Pfeffer auf dem Blech mischen.\n\n" +
                    "3. ca. 22–25 Minuten rösten, Feta darüber bröseln und weitere 5 Minuten überbacken."
            )
        )

        return candidates.map { tpl ->
            val (matching, missing) = partitionIngredients(tpl.ingredients, availableCanonical, includePantry)
            SuggestedFridgeRecipe(
                title = tpl.title,
                prepTimeMinutes = tpl.prepTimeMinutes,
                kcal = tpl.kcal,
                proteinGrams = tpl.proteinGrams,
                ingredients = tpl.ingredients,
                instructions = tpl.instructions,
                matchingIngredients = matching,
                missingIngredients = missing,
                isFromAi = false
            )
        }
    }

    private fun buildAvailableCanonicalSet(
        availableIngredients: Set<String>,
        pantryKeys: Set<String>,
        includePantry: Boolean
    ): Set<String> = buildSet {
        availableIngredients.forEach { raw ->
            val canonical = IngredientNameNormalizer.canonicalKey(raw)
            if (canonical.isNotBlank()) add(canonical)
            val lower = raw.trim().lowercase(Locale.GERMAN)
            if (lower.isNotBlank()) add(lower)
        }
        if (includePantry) {
            pantryKeys.forEach { raw ->
                val canonical = IngredientNameNormalizer.canonicalKey(raw)
                if (canonical.isNotBlank()) add(canonical)
                val lower = raw.trim().lowercase(Locale.GERMAN)
                if (lower.isNotBlank()) add(lower)
            }
        }
    }

    private fun partitionIngredients(
        ingredients: List<IngredientItem>,
        availableCanonical: Set<String>,
        includePantry: Boolean
    ): Pair<List<String>, List<String>> {
        val matching = mutableListOf<String>()
        val missing = mutableListOf<String>()
        for (ingredient in ingredients) {
            val cleanName = ingredient.name.trim()
            if (cleanName.isEmpty()) continue
            val rawLower = ingredient.normalizedKey
            val canonical = IngredientNameNormalizer.canonicalKey(cleanName)
            val isMatch = (includePantry && ingredient.isBasic) ||
                rawLower in availableCanonical ||
                canonical in availableCanonical ||
                availableCanonical.any { avail ->
                    avail.length >= 3 && (canonical.contains(avail) || avail.contains(canonical))
                }
            if (isMatch) {
                matching.add(cleanName)
            } else {
                missing.add(cleanName)
            }
        }
        return matching.distinct() to missing.distinct()
    }

    private fun extractCandidateText(root: JsonObject): String? {
        val candidates = root["candidates"] as? JsonArray ?: return null
        for (candidate in candidates) {
            val content = (candidate as? JsonObject)?.get("content") as? JsonObject ?: continue
            val parts = content["parts"] as? JsonArray ?: continue
            for (part in parts) {
                val partObj = part as? JsonObject ?: continue
                if ((partObj["thought"] as? JsonPrimitive)?.booleanOrNull == true) continue
                val text = (partObj["text"] as? JsonPrimitive)?.contentOrNull
                if (!text.isNullOrBlank()) return text.trim()
            }
        }
        return null
    }

    private data class TemplateRecipe(
        val title: String,
        val prepTimeMinutes: Int,
        val kcal: Int,
        val proteinGrams: Int,
        val ingredients: List<IngredientItem>,
        val instructions: String
    )

    private data class ScoredFallback(
        val recipe: SuggestedFridgeRecipe,
        val matchedCount: Int,
        val missingCount: Int
    )

    companion object {
        private const val MODEL_NAME = "gemini-4-hydrogen"
        private const val TIMEOUT_MS = 18_000
        private const val MIN_SUGGESTIONS = 3
        private const val MAX_SUGGESTIONS = 5
        private val numberedStepRegex = Regex("""^\d+[.)]\s+.*""")

        private fun ing(
            name: String,
            amount: String = "",
            unit: String = "",
            isBasic: Boolean = false
        ): IngredientItem = IngredientItem(
            name = name,
            amount = amount,
            unit = unit,
            isBasic = isBasic,
            category = IngredientCategoryMapper.detectCategory(name)
        )

        private val fallbackTemplates: List<TemplateRecipe> = listOf(
            TemplateRecipe(
                title = "Lachs-Spinat-Pasta",
                prepTimeMinutes = 20,
                kcal = 620,
                proteinGrams = 38,
                ingredients = listOf(
                    ing("Lachs", "250", "g"),
                    ing("Spinat", "150", "g"),
                    ing("Nudeln", "250", "g"),
                    ing("Frischkäse", "100", "g"),
                    ing("Knoblauchzehe", "1", "Stück", isBasic = true),
                    ing("Olivenöl", "1", "EL", isBasic = true)
                ),
                instructions = "1. Nudeln al dente kochen und etwas Kochwasser aufbewahren.\n\n" +
                    "2. Lachs würfeln, in Olivenöl mit Knoblauch anbraten, Spinat zugeben und zusammenfallen lassen.\n\n" +
                    "3. Frischkäse mit einem Schuss Nudelwasser unterrühren und mit den Nudeln vermengen."
            ),
            TemplateRecipe(
                title = "Gemüse-Reis-Pfanne mit Ei",
                prepTimeMinutes = 20,
                kcal = 510,
                proteinGrams = 22,
                ingredients = listOf(
                    ing("Reis", "180", "g"),
                    ing("Eier", "2", "Stück"),
                    ing("Paprika", "1", "Stück"),
                    ing("Karotten", "2", "Stück"),
                    ing("Zwiebeln", "1", "Stück", isBasic = true),
                    ing("Sojasauce", "2", "EL", isBasic = true)
                ),
                instructions = "1. Reis garen oder vorgekochten Reis verwenden.\n\n" +
                    "2. Gemüse und Zwiebeln fein schneiden und in einer heißen Pfanne bissfest anbraten.\n\n" +
                    "3. Reis und verquirlte Eier unterheben, kurz stocken lassen und mit Sojasauce abschmecken."
            ),
            TemplateRecipe(
                title = "Cremiges Kichererbsen-Spinat-Curry",
                prepTimeMinutes = 25,
                kcal = 540,
                proteinGrams = 20,
                ingredients = listOf(
                    ing("Kichererbsen", "240", "g"),
                    ing("Spinat", "150", "g"),
                    ing("Kokosmilch", "200", "ml"),
                    ing("Tomaten", "200", "g"),
                    ing("Reis", "150", "g"),
                    ing("Zwiebeln", "1", "Stück", isBasic = true)
                ),
                instructions = "1. Reis nach Anleitung garen.\n\n" +
                    "2. Zwiebeln anbraten, Tomaten und Kichererbsen mit Currypulver zugeben.\n\n" +
                    "3. Mit Kokosmilch 10 Minuten köcheln lassen, Spinat unterheben und zum Reis servieren."
            ),
            TemplateRecipe(
                title = "Herzhaftes Gemüse-Omelett",
                prepTimeMinutes = 12,
                kcal = 410,
                proteinGrams = 28,
                ingredients = listOf(
                    ing("Eier", "3", "Stück"),
                    ing("Tomaten", "1", "Stück"),
                    ing("Spinat", "80", "g"),
                    ing("Käse", "50", "g"),
                    ing("Olivenöl", "1", "EL", isBasic = true)
                ),
                instructions = "1. Gemüse klein schneiden und in Olivenöl kurz andünsten.\n\n" +
                    "2. Eier verquirlen, würzen und über das Gemüse gießen.\n\n" +
                    "3. Käse darüber streuen, zugedeckt stocken lassen und zusammenklappen."
            ),
            TemplateRecipe(
                title = "Hähnchen-Gemüse-Blech",
                prepTimeMinutes = 30,
                kcal = 560,
                proteinGrams = 44,
                ingredients = listOf(
                    ing("Hähnchen", "300", "g"),
                    ing("Kartoffeln", "400", "g"),
                    ing("Paprika", "1", "Stück"),
                    ing("Zucchini", "1", "Stück"),
                    ing("Olivenöl", "2", "EL", isBasic = true)
                ),
                instructions = "1. Ofen auf 200 °C Umluft vorheizen.\n\n" +
                    "2. Kartoffeln, Gemüse und Hähnchen mundgerecht schneiden und mit Olivenöl und Gewürzen mischen.\n\n" +
                    "3. Auf einem Blech 25 Minuten goldbraun backen."
            ),
            TemplateRecipe(
                title = "Tomaten-Mozzarella-Gnocchi",
                prepTimeMinutes = 15,
                kcal = 580,
                proteinGrams = 23,
                ingredients = listOf(
                    ing("Gnocchi", "400", "g"),
                    ing("Kirschtomaten", "200", "g"),
                    ing("Mozzarella", "125", "g"),
                    ing("Basilikum", "1", "Handvoll"),
                    ing("Olivenöl", "1", "EL", isBasic = true)
                ),
                instructions = "1. Gnocchi in Olivenöl in einer Pfanne goldbraun anbraten.\n\n" +
                    "2. Halbierte Kirschtomaten zugeben und kurz mitschmoren.\n\n" +
                    "3. Mozzarella zupfen, unterheben bis er schmilzt, und mit Basilikum servieren."
            ),
            TemplateRecipe(
                title = "Schnelle Thunfisch-Avocado-Bowl",
                prepTimeMinutes = 15,
                kcal = 530,
                proteinGrams = 34,
                ingredients = listOf(
                    ing("Thunfisch", "150", "g"),
                    ing("Avocado", "1", "Stück"),
                    ing("Reis", "150", "g"),
                    ing("Gurke", "0.5", "Stück"),
                    ing("Sojasauce", "2", "EL", isBasic = true)
                ),
                instructions = "1. Reis garen und in eine Schüssel geben.\n\n" +
                    "2. Avocado und Gurke in Scheiben schneiden und mit abgetropftem Thunfisch anrichten.\n\n" +
                    "3. Mit Sojasauce und etwas Zitrone beträufeln."
            ),
            TemplateRecipe(
                title = "Rote-Linsen-Tomaten-Suppe",
                prepTimeMinutes = 25,
                kcal = 430,
                proteinGrams = 22,
                ingredients = listOf(
                    ing("Rote Linsen", "180", "g"),
                    ing("Tomaten", "400", "g"),
                    ing("Karotten", "2", "Stück"),
                    ing("Zwiebeln", "1", "Stück", isBasic = true),
                    ing("Gemüsebrühe", "600", "ml", isBasic = true)
                ),
                instructions = "1. Zwiebeln und gewürfelte Karotten im Topf anbraten.\n\n" +
                    "2. Rote Linsen, Tomaten und Gemüsebrühe zugeben.\n\n" +
                    "3. 15 Minuten köcheln lassen, nach Wunsch cremig pürieren und abschmecken."
            ),
            TemplateRecipe(
                title = "Knuspriger Feta-Wrap",
                prepTimeMinutes = 12,
                kcal = 490,
                proteinGrams = 21,
                ingredients = listOf(
                    ing("Tortillas", "2", "Stück"),
                    ing("Feta", "120", "g"),
                    ing("Tomaten", "1", "Stück"),
                    ing("Gurke", "0.5", "Stück"),
                    ing("Joghurt", "80", "g")
                ),
                instructions = "1. Gemüse klein würfeln und Feta zerbröseln.\n\n" +
                    "2. Tortillas mit Joghurt bestreichen, mit Gemüse und Feta füllen.\n\n" +
                    "3. Einrollen und optional kurz in der Pfanne knusprig anrösten."
            ),
            TemplateRecipe(
                title = "High-Protein Skyr-Beeren-Bowl",
                prepTimeMinutes = 8,
                kcal = 390,
                proteinGrams = 34,
                ingredients = listOf(
                    ing("Skyr", "250", "g"),
                    ing("Haferflocken", "60", "g"),
                    ing("Beeren", "100", "g"),
                    ing("Banane", "1", "Stück")
                ),
                instructions = "1. Skyr cremig rühren und in eine Schüssel geben.\n\n" +
                    "2. Banane in Scheiben schneiden und mit Beeren und Haferflocken toppen."
            )
        )
    }
}
