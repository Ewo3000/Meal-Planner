package com.mealplanner.app.data.media

import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.domain.usecase.IngredientParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class ImportedRecipe(
    val name: String,
    val ingredients: List<IngredientItem>,
    val instructions: String,
    val prepTimeMinutes: Int?,
    val kcal: Int?,
    val proteinGrams: Int?,
    val imageUrl: String?,
    val sourceUrl: String
)

internal data class OpenGraphMeta(
    val title: String?,
    val description: String?,
    val image: String?
)

object RecipeUrlImporter {

    private val urlRegex = Regex("""https?://[^\s<>"{}|\\^`\[\]]+""", RegexOption.IGNORE_CASE)
    private val jsonLdScriptRegex = Regex(
        """<script\b[^>]*type=["']application/ld\+json["'][^>]*>(.*?)</script>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val metaTagRegex = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val metaAttrRegex = Regex(
        """([a-zA-Z0-9_:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')"""
    )
    private val numericDecimalEntityRegex = Regex("""&#(\d+);""")
    private val numericHexEntityRegex = Regex("""&#x([0-9a-fA-F]+);""", RegexOption.IGNORE_CASE)
    private val instagramOgPrefixRegex = Regex(
        """^\s*[\d.,kKmM]+\s+likes?,\s*[\d.,kKmM]+\s+comments?\s*[-–—]\s*[^:\n]{1,120}:\s*(.+)$""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val isoDurationRegex = Regex("""P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?""", RegexOption.IGNORE_CASE)
    private val firstIntRegex = Regex("""\d+""")

    private val socialLoginWallPhrases = listOf(
        "create an account or log in",
        "log in to instagram",
        "melde dich bei instagram an",
        "sign up to see photos",
        "log in to tiktok",
        "melde dich bei tiktok an"
    )

    private val genericShareWrappers = listOf(
        "schau dir diesen beitrag auf instagram an",
        "check out this post on instagram",
        "schau dir dieses reel auf instagram an",
        "schau dir dieses video auf tiktok an"
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun extractFirstUrl(text: String): String? =
        urlRegex.find(text)?.value?.trimEnd('.', ',', ')', ';')

    fun normalizeRecipeUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        extractFirstUrl(trimmed)?.let { return it }
        return if (trimmed.startsWith("www.", ignoreCase = true) && !trimmed.any { it.isWhitespace() }) {
            "https://$trimmed"
        } else {
            null
        }
    }

    fun isSocialMediaUrl(url: String): Boolean = socialMediaPlatformName(url) != null

    private fun socialMediaPlatformName(url: String): String? {
        val host = runCatching { URL(url.trim()).host.lowercase() }.getOrNull() ?: return null
        return when {
            host == "instagram.com" || host.endsWith(".instagram.com") ||
                host == "instagr.am" || host.endsWith(".instagr.am") -> "Instagram"
            host == "tiktok.com" || host.endsWith(".tiktok.com") -> "TikTok"
            else -> null
        }
    }

    fun extractSharedCaptionWithoutUrl(sharedText: String, extractedUrl: String? = null): String? {
        var remaining = urlRegex.replace(sharedText, " ")
        if (!extractedUrl.isNullOrBlank()) {
            remaining = remaining.replace(extractedUrl, " ")
        }
        val cleanedLines = remaining
            .replace("\r\n", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    genericShareWrappers.none { wrapper -> line.lowercase().contains(wrapper) }
            }
        val cleaned = cleanedLines.joinToString("\n").trim()
        if (cleaned.length < 25) return null
        val wordCount = cleaned.split(Regex("""\s+""")).count { it.isNotBlank() }
        return if (cleanedLines.size >= 2 || wordCount >= 4) cleaned else null
    }

    private fun socialBlockedMessage(url: String): String {
        val platform = socialMediaPlatformName(url) ?: "Instagram"
        return "$platform blockiert den direkten Abruf – kopiere die Videobeschreibung und füge sie unten unter ‚Rezept-Text einfügen‘ ein"
    }

    suspend fun fetchRecipeFromUrl(rawUrl: String): Result<ImportedRecipe> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedUrl = normalizeRecipeUrl(rawUrl)
                ?: throw IllegalArgumentException("Bitte eine gültige http(s)-URL eingeben.")
            val isSocial = isSocialMediaUrl(normalizedUrl)
            val (html, finalUrl) = try {
                downloadTextWithFinalUrl(normalizedUrl)
            } catch (err: IOException) {
                if (isSocial) {
                    throw IOException(socialBlockedMessage(normalizedUrl), err)
                }
                throw err
            }
            if (isSocial && isLoginWallUrl(finalUrl)) {
                throw IOException(socialBlockedMessage(normalizedUrl))
            }
            parseRecipeHtml(html, normalizedUrl)
                ?: if (isSocial) {
                    throw IOException(socialBlockedMessage(normalizedUrl))
                } else {
                    throw IOException("Auf der Seite wurden keine strukturierten Rezeptdaten (JSON-LD) gefunden.")
                }
        }
    }

    suspend fun downloadAndCompressImage(imageUrl: String?): String? = withContext(Dispatchers.IO) {
        val url = imageUrl?.trim()?.takeIf { it.startsWith("http") } ?: return@withContext null
        runCatching {
            val connection = openConnectionFollowingRedirects(url)
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                val bytes = connection.inputStream.use { it.readBytes() }
                val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: return@runCatching null
                try {
                    DishImageProcessor.compressBitmapToWebpBase64(bitmap)
                } finally {
                    bitmap.recycle()
                }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    fun parseRecipeHtml(html: String, sourceUrl: String): ImportedRecipe? {
        val matches = jsonLdScriptRegex.findAll(html)
        for (match in matches) {
            val rawJson = match.groupValues[1].trim()
            if (rawJson.isEmpty()) continue
            val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: continue
            val recipeObj = findRecipeObject(root) ?: continue
            val name = decodeHtmlEntities((recipeObj["name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty())
            if (name.isEmpty()) continue

            val rawIngredients = mutableListOf<String>()
            val ingArray = recipeObj["recipeIngredient"] as? JsonArray
            ingArray?.forEach { elem ->
                val line = decodeHtmlEntities((elem as? JsonPrimitive)?.contentOrNull?.trim().orEmpty())
                if (line.isNotEmpty()) rawIngredients.add(line)
            }
            val ingredients = IngredientAmountUtils.mergeDuplicateIngredients(
                IngredientParser.parseRecipeLines(rawIngredients)
            )

            val instructions = parseInstructions(recipeObj["recipeInstructions"])

            val totalMinutes = parseIsoDurationMinutes((recipeObj["totalTime"] as? JsonPrimitive)?.contentOrNull)
                ?: run {
                    val prep = parseIsoDurationMinutes((recipeObj["prepTime"] as? JsonPrimitive)?.contentOrNull) ?: 0
                    val cook = parseIsoDurationMinutes((recipeObj["cookTime"] as? JsonPrimitive)?.contentOrNull) ?: 0
                    (prep + cook).takeIf { it > 0 }
                }

            val nutritionObj = recipeObj["nutrition"] as? JsonObject
            val kcal = (nutritionObj?.get("calories") as? JsonPrimitive)?.contentOrNull
                ?.let { firstIntRegex.find(it)?.value?.toIntOrNull() }
            val protein = (nutritionObj?.get("proteinContent") as? JsonPrimitive)?.contentOrNull
                ?.let { firstIntRegex.find(it)?.value?.toIntOrNull() }
            val imageUrl = extractImageUrl(recipeObj["image"])

            return ImportedRecipe(
                name = name,
                ingredients = ingredients,
                instructions = instructions,
                prepTimeMinutes = totalMinutes,
                kcal = kcal,
                proteinGrams = protein,
                imageUrl = imageUrl,
                sourceUrl = sourceUrl
            )
        }
        if (isSocialMediaUrl(sourceUrl)) {
            val og = parseOpenGraphMeta(html)
            val caption = extractCaptionFromOgDescription(og.title, og.description)
            if (caption != null) {
                val parsed = RecipeTextParser.parseLocal(caption, sourceUrl)
                if (parsed != null && (parsed.ingredients.isNotEmpty() || parsed.instructions.isNotBlank())) {
                    return parsed.copy(
                        imageUrl = og.image?.takeIf { it.startsWith("http") } ?: parsed.imageUrl
                    )
                }
            }
        }
        return null
    }

    internal fun parseOpenGraphMeta(html: String): OpenGraphMeta {
        var title: String? = null
        var description: String? = null
        var image: String? = null

        for (tagMatch in metaTagRegex.findAll(html)) {
            val attrs = mutableMapOf<String, String>()
            for (attrMatch in metaAttrRegex.findAll(tagMatch.value)) {
                val key = attrMatch.groupValues[1].lowercase()
                val value = attrMatch.groupValues[2].ifEmpty { attrMatch.groupValues[3] }
                attrs[key] = value
            }
            val prop = (attrs["property"] ?: attrs["name"])?.lowercase()?.trim() ?: continue
            val content = attrs["content"]?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            when (prop) {
                "og:title" -> if (title == null) title = decodeHtmlEntities(content)
                "og:description", "description" -> if (description == null) description = decodeHtmlEntities(content)
                "og:image" -> if (image == null) image = decodeHtmlEntities(content)
            }
        }
        return OpenGraphMeta(title = title, description = description, image = image)
    }

    internal fun extractCaptionFromOgDescription(ogTitle: String?, ogDescription: String?): String? {
        val rawDesc = ogDescription?.trim().orEmpty()
        if (rawDesc.isEmpty()) return null
        val lowerDesc = rawDesc.lowercase()
        val lowerTitle = ogTitle?.lowercase().orEmpty()
        if (socialLoginWallPhrases.any { phrase -> lowerDesc.contains(phrase) || lowerTitle.contains(phrase) }) {
            return null
        }

        val unwrapped = instagramOgPrefixRegex.matchEntire(rawDesc)?.groupValues?.getOrNull(1)?.trim()
            ?.removeSurrounding("\"", "\"")
            ?.removeSurrounding("“", "”")
            ?.trim()
            ?: rawDesc

        return unwrapped.takeIf { it.isNotBlank() }
    }

    private fun isLoginWallUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("/accounts/login") || lower.contains("/login")
    }

    private fun findRecipeObject(node: JsonElement?): JsonObject? {
        return when (node) {
            is JsonObject -> {
                if (isRecipeType(node["@type"])) {
                    return node
                }
                val graph = node["@graph"]
                if (graph != null) {
                    findRecipeObject(graph)?.let { return it }
                }
                null
            }
            is JsonArray -> {
                for (elem in node) {
                    findRecipeObject(elem)?.let { return it }
                }
                null
            }
            else -> null
        }
    }

    private fun isRecipeType(typeElement: JsonElement?): Boolean {
        return when (typeElement) {
            is JsonPrimitive -> {
                val content = typeElement.contentOrNull ?: return false
                content.equals("Recipe", ignoreCase = true) || content.endsWith("/Recipe", ignoreCase = true)
            }
            is JsonArray -> typeElement.any { isRecipeType(it) }
            else -> false
        }
    }

    private fun parseInstructions(raw: JsonElement?): String {
        val steps = mutableListOf<String>()
        fun collect(node: JsonElement?) {
            when (node) {
                is JsonPrimitive -> {
                    val cleaned = decodeHtmlEntities(node.contentOrNull?.trim().orEmpty())
                    if (cleaned.isNotEmpty()) steps.add(cleaned)
                }
                is JsonArray -> {
                    node.forEach { collect(it) }
                }
                is JsonObject -> {
                    val text = (node["text"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        steps.add(decodeHtmlEntities(text))
                    } else {
                        collect(node["itemListElement"])
                    }
                }
                null -> Unit
            }
        }
        collect(raw)
        return steps
            .mapIndexed { index, step ->
                val cleanStep = step.replace(Regex("""<[^>]+>"""), "").trim()
                if (cleanStep.matches(Regex("""^\d+[.)]\s.*"""))) cleanStep else "${index + 1}. $cleanStep"
            }
            .joinToString("\n\n")
    }

    private fun extractImageUrl(raw: JsonElement?): String? {
        return when (raw) {
            is JsonPrimitive -> raw.contentOrNull?.trim()?.takeIf { it.startsWith("http") }
            is JsonArray -> raw.firstNotNullOfOrNull { extractImageUrl(it) }
            is JsonObject -> (raw["url"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.startsWith("http") }
            null -> null
        }
    }

    fun parseIsoDurationMinutes(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val match = isoDurationRegex.matchEntire(raw.trim()) ?: return null
        val days = match.groupValues[1].toIntOrNull() ?: 0
        val hours = match.groupValues[2].toIntOrNull() ?: 0
        val minutes = match.groupValues[3].toIntOrNull() ?: 0
        val total = days * 24 * 60 + hours * 60 + minutes
        return total.takeIf { it > 0 }
    }

    private fun decodeHtmlEntities(text: String): String {
        val named = text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&auml;", "ä")
            .replace("&ouml;", "ö")
            .replace("&uuml;", "ü")
            .replace("&Auml;", "Ä")
            .replace("&Ouml;", "Ö")
            .replace("&Uuml;", "Ü")
            .replace("&szlig;", "ß")
        val afterDecimal = numericDecimalEntityRegex.replace(named) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else m.value
        }
        return numericHexEntityRegex.replace(afterDecimal) { m ->
            val code = m.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else m.value
        }
    }

    private fun downloadTextWithFinalUrl(url: String): Pair<String, String> {
        val connection = openConnectionFollowingRedirects(url)
        try {
            val status = connection.responseCode
            val finalUrl = connection.url?.toString().orEmpty()
            if (status !in 200..299) {
                throw IOException("Seite antwortete mit HTTP $status")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return body to finalUrl
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnectionFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects < 5) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 20_000
                requestMethod = "GET"
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
                )
            }
            val code = connection.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) throw IOException("Ungültige Weiterleitung")
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
            } else {
                return connection
            }
        }
        throw IOException("Zu viele Weiterleitungen")
    }
}
