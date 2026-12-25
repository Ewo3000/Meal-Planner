package com.mealplanner.app.data.media

import com.mealplanner.app.domain.model.DefaultDishTags
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.IngredientCategoryMapper
import com.mealplanner.app.domain.model.IngredientItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.math.roundToInt

data class ImportedJsonRecipe(
    val title: String,
    val prepTimeMinutes: Int? = null,
    val servings: Int? = null,
    val kcal: Int? = null,
    val proteinGrams: Int? = null,
    val tags: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val ingredients: List<IngredientItem> = emptyList(),
    val imagePrompt: String? = null
) {
    val instructions: String
        get() = steps
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { index, step ->
                if (NUMBERED_STEP_REGEX.containsMatchIn(step)) {
                    step
                } else {
                    "${index + 1}. $step"
                }
            }
            .joinToString("\n")

    companion object {
        private val NUMBERED_STEP_REGEX = Regex("""^\d+[.)]\s+""")
    }
}

object RecipeJsonImporter {

    const val FORMAT_V1 = "mealplanner_recipe_v1"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val fencedBlockRegex = Regex(
        """```(?:json)?\s*([\s\S]*?)```""",
        setOf(RegexOption.IGNORE_CASE)
    )

    private val leadingDigitsRegex = Regex("""^(\d+)""")

    private val recipeSpecificKeys = setOf(
        "ingredients",
        "steps",
        "instructions",
        "prepTimeMinutes",
        "kcal",
        "proteinGrams",
        "tags",
        "imagePrompt",
        "image_prompt"
    )

    private val tagAliases: Map<String, String> = mapOf(
        "schnell" to "Schnell",
        "quick" to "Schnell",
        "fast" to "Schnell",
        "highprotein" to "High-Protein",
        "protein" to "High-Protein",
        "eiweissreich" to "High-Protein",
        "mealprep" to "Meal-Prep",
        "prep" to "Meal-Prep",
        "vegetarisch" to "Vegetarisch",
        "veggie" to "Vegetarisch",
        "vegetarian" to "Vegetarisch",
        "onepot" to "One-Pot",
        "eintopf" to "One-Pot",
        "wochenende" to "Wochenende",
        "weekend" to "Wochenende",
        "lowcarb" to "Low-Carb",
        "grill" to "Grill",
        "grillen" to "Grill",
        "bbq" to "Grill",
        "fruehstueck" to "Frühstück",
        "breakfast" to "Frühstück"
    )

    private val normalizedPresetTags: Map<String, String> =
        DefaultDishTags.presets.associateBy { normalizeToken(it) }

    fun parse(rawText: String?): ImportedJsonRecipe? {
        if (rawText.isNullOrBlank()) return null

        val candidates = buildList {
            fencedBlockRegex.findAll(rawText).forEach { match ->
                val block = match.groupValues.getOrNull(1)?.trim().orEmpty()
                if (block.isNotEmpty()) add(block)
            }
            addAll(extractBalancedJsonObjects(rawText))
        }.distinct()

        for (candidate in candidates) {
            val element = runCatching { json.parseToJsonElement(candidate) }.getOrNull()
            val obj = element as? JsonObject ?: continue
            val parsed = parseJsonObject(obj)
            if (parsed != null) return parsed
        }
        return null
    }

    private fun parseJsonObject(obj: JsonObject): ImportedJsonRecipe? {
        val format = obj.stringValue("format") ?: obj.stringValue("schema")
        if (format != null && !format.equals(FORMAT_V1, ignoreCase = true)) {
            return null
        }
        if (format == null && recipeSpecificKeys.none { obj.containsKey(it) }) {
            return null
        }

        val title = (obj.stringValue("title") ?: obj.stringValue("name"))?.trim().orEmpty()
        if (title.isEmpty()) return null

        val prepTimeMinutes = obj.positiveInt("prepTimeMinutes")
        val servings = obj.positiveInt("servings")
        val kcal = obj.positiveInt("kcal")
        val proteinGrams = obj.positiveInt("proteinGrams")
        val tags = parseTags(obj["tags"])
        val steps = parseSteps(obj["steps"], obj["instructions"])
        val ingredients = parseIngredients(obj["ingredients"])
        val imagePrompt = (obj.stringValue("imagePrompt") ?: obj.stringValue("image_prompt"))
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        return ImportedJsonRecipe(
            title = title,
            prepTimeMinutes = prepTimeMinutes,
            servings = servings,
            kcal = kcal,
            proteinGrams = proteinGrams,
            tags = tags,
            steps = steps,
            ingredients = ingredients,
            imagePrompt = imagePrompt
        )
    }

    private fun parseTags(element: JsonElement?): List<String> {
        val array = element as? JsonArray ?: return emptyList()
        val result = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        for (item in array) {
            val raw = (item as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (raw.isEmpty()) continue
            val normalized = normalizeToken(raw)
            val mapped = normalizedPresetTags[normalized] ?: tagAliases[normalized]
            if (mapped != null && seen.add(mapped)) {
                result.add(mapped)
            }
        }
        return result
    }

    private fun parseSteps(stepsElement: JsonElement?, instructionsElement: JsonElement?): List<String> {
        val stepsArray = stepsElement as? JsonArray ?: instructionsElement as? JsonArray
        if (stepsArray != null) {
            return stepsArray.mapNotNull { item ->
                (item as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            }
        }
        val instructionsText = (instructionsElement as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        if (instructionsText.isNotEmpty()) {
            return instructionsText.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
        return emptyList()
    }

    private fun parseIngredients(element: JsonElement?): List<IngredientItem> {
        val array = element as? JsonArray ?: return emptyList()
        val result = mutableListOf<IngredientItem>()
        for (item in array) {
            val obj = item as? JsonObject ?: continue
            val name = obj.stringValue("name")?.trim().orEmpty()
            if (name.isEmpty()) continue

            val amount = formatAmount(obj["amount"])
            val unit = obj.stringValue("unit")?.trim().orEmpty()
            val isBasic = obj.booleanValue("isBasic") ?: false
            val category = mapIngredientCategory(
                rawCategory = obj.stringValue("category"),
                ingredientName = name
            )
            result.add(
                IngredientItem(
                    name = name,
                    amount = amount,
                    unit = unit,
                    isBasic = isBasic,
                    category = category
                )
            )
        }
        return result
    }

    internal fun mapIngredientCategory(rawCategory: String?, ingredientName: String): IngredientCategory {
        val normalized = normalizeToken(rawCategory.orEmpty())
        if (normalized.isEmpty()) {
            return IngredientCategoryMapper.detectCategory(ingredientName)
        }
        return when (normalized) {
            "obstgemuese", "obstundgemuese", "obst", "gemuese",
            "produce", "vegetables", "fruits", "fruitandveg", "freshproduce" ->
                IngredientCategory.OBST_GEMUESE

            "kuehlregal", "kuehl", "kuehlung", "chilled", "dairy",
            "meat", "fish", "fleisch", "fisch", "molkerei", "kaese", "refrigerated" ->
                IngredientCategory.KUEHLREGAL

            "trockensortiment", "trocken", "vorrat", "vorratskammer", "pantry",
            "drygoods", "dry", "grains", "pasta", "spices", "gewuerze",
            "konserven", "canned", "baking", "backen" ->
                IngredientCategory.TROCKENSORTIMENT

            "tiefkuehl", "tiefkuehlkost", "tk", "frozen", "freezer" ->
                IngredientCategory.TIEFKUEHL

            "sonstiges", "other", "misc", "miscellaneous" ->
                IngredientCategory.SONSTIGES

            else -> IngredientCategoryMapper.detectCategory(ingredientName)
        }
    }

    private fun formatAmount(element: JsonElement?): String {
        if (element == null || element is JsonNull) return ""
        val primitive = element as? JsonPrimitive ?: return ""
        if (primitive.isString) {
            return primitive.content.trim()
        }
        val intVal = primitive.intOrNull
        if (intVal != null) {
            return intVal.toString()
        }
        val doubleVal = primitive.doubleOrNull
        if (doubleVal != null) {
            return if (doubleVal % 1.0 == 0.0) {
                doubleVal.toLong().toString()
            } else {
                doubleVal.toString()
            }
        }
        return primitive.contentOrNull?.trim().orEmpty()
    }

    private fun JsonObject.stringValue(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.booleanValue(key: String): Boolean? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        primitive.booleanOrNull?.let { return it }
        return when (primitive.contentOrNull?.trim()?.lowercase()) {
            "true", "1", "yes", "ja" -> true
            "false", "0", "no", "nein" -> false
            else -> null
        }
    }

    private fun JsonObject.positiveInt(key: String): Int? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        val parsed = primitive.intOrNull
            ?: primitive.doubleOrNull?.roundToInt()
            ?: primitive.contentOrNull?.trim()?.let { raw ->
                leadingDigitsRegex.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
        return parsed?.takeIf { it > 0 }
    }

    private fun normalizeToken(raw: String): String {
        val lower = raw.trim().lowercase()
            .replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("ß", "ss")
        return buildString(lower.length) {
            for (ch in lower) {
                if (ch.isLetterOrDigit()) append(ch)
            }
        }
    }

    private fun extractBalancedJsonObjects(text: String): List<String> {
        val results = mutableListOf<String>()
        var depth = 0
        var startIndex = -1
        var inString = false
        var escaped = false

        for (i in text.indices) {
            val ch = text[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                continue
            }

            when (ch) {
                '"' -> inString = true
                '{' -> {
                    if (depth == 0) startIndex = i
                    depth++
                }
                '}' -> {
                    if (depth > 0) {
                        depth--
                        if (depth == 0 && startIndex >= 0) {
                            results.add(text.substring(startIndex, i + 1))
                            startIndex = -1
                        }
                    }
                }
            }
        }
        return results
    }
}
