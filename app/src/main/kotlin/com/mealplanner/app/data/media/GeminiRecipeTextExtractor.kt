package com.mealplanner.app.data.media

import com.mealplanner.app.BuildConfig
import com.mealplanner.app.domain.model.IngredientCategoryMapper
import com.mealplanner.app.domain.model.IngredientItem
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

object GeminiRecipeTextExtractor {

    private const val MODEL_NAME = "gemini-4-hydrogen"
    private const val TIMEOUT_MS = 12_000
    private val numberedStepRegex = Regex("""^\d+[.)]\s+.*""")

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Serializable
    private data class GeminiExtractedIngredient(
        val name: String = "",
        val amount: String = "",
        val unit: String = ""
    )

    @Serializable
    private data class GeminiExtractedRecipe(
        val title: String? = null,
        val prepTimeMinutes: Int? = null,
        val kcal: Int? = null,
        val proteinGrams: Int? = null,
        val ingredients: List<GeminiExtractedIngredient> = emptyList(),
        val instructions: List<String> = emptyList()
    )

    suspend fun extractOrFallback(
        rawText: String,
        sourceUrl: String = ""
    ): ImportedRecipe? = withContext(Dispatchers.IO) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return@withContext null

        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
        if (apiKey.isNotEmpty()) {
            val geminiResult = try {
                requestGeminiExtraction(
                    apiKey = apiKey,
                    rawText = trimmed,
                    sourceUrl = sourceUrl
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
            if (geminiResult != null) {
                return@withContext geminiResult
            }
        }

        RecipeTextParser.parse(trimmed, sourceUrl)
    }

    private fun requestGeminiExtraction(
        apiKey: String,
        rawText: String,
        sourceUrl: String
    ): ImportedRecipe? {
        val endpoint =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent?key=$apiKey"
        val requestBody = buildRequestBody(rawText)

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
            parseGeminiResponseBody(body, sourceUrl)
        } finally {
            connection.disconnect()
        }
    }

    internal fun buildRequestBody(rawText: String): String {
        val systemPrompt =
            "Extrahiere aus der folgenden Rezept-/Social-Media-Caption den Gerichtnamen, " +
                "die Zutaten (getrennt nach Name, Menge als String und Einheit als String) " +
                "sowie die Zubereitungsschritte. Ignoriere Hashtags, Social-Media-Floskeln, " +
                "Rabattcodes und Werbung. Wenn Werte nicht erkennbar sind, setze null bzw. leere Liste."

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
                                    add(buildJsonObject { put("text", rawText) })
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
                    "title",
                    buildJsonObject {
                        put("type", "STRING")
                        put("nullable", true)
                    }
                )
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
            }
        )
        put(
            "required",
            buildJsonArray {
                add(JsonPrimitive("ingredients"))
                add(JsonPrimitive("instructions"))
            }
        )
    }

    internal fun parseGeminiResponseBody(
        responseBody: String,
        sourceUrl: String = ""
    ): ImportedRecipe? {
        val root = runCatching { json.parseToJsonElement(responseBody) as? JsonObject }.getOrNull()
            ?: return null
        val candidateJsonText = extractCandidateText(root) ?: return null
        val extracted = runCatching {
            json.decodeFromString<GeminiExtractedRecipe>(candidateJsonText)
        }.getOrNull() ?: return null

        val mappedIngredients = extracted.ingredients
            .flatMap { raw ->
                val rawName = raw.name.trim()
                if (rawName.isEmpty()) {
                    emptyList()
                } else {
                    val rawAmount = raw.amount.trim()
                    val rawUnit = raw.unit.trim()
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

        val formattedInstructions = extracted.instructions
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { index, step ->
                if (numberedStepRegex.matches(step)) step else "${index + 1}. $step"
            }
            .joinToString("\n\n")

        val cleanTitle = extracted.title?.trim().orEmpty()
        if (cleanTitle.isEmpty() && mappedIngredients.isEmpty() && formattedInstructions.isEmpty()) {
            return null
        }

        return ImportedRecipe(
            name = cleanTitle.ifEmpty { "Importiertes Rezept" },
            ingredients = mappedIngredients,
            instructions = formattedInstructions,
            prepTimeMinutes = extracted.prepTimeMinutes?.takeIf { it > 0 },
            kcal = extracted.kcal?.takeIf { it > 0 },
            proteinGrams = extracted.proteinGrams?.takeIf { it > 0 },
            imageUrl = null,
            sourceUrl = sourceUrl.trim()
        )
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
}
