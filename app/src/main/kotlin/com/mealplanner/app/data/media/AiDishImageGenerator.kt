package com.mealplanner.app.data.media

import android.graphics.BitmapFactory
import android.util.Base64
import com.mealplanner.app.BuildConfig
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.random.Random

object AiDishImageGenerator {

    private const val MAX_REDIRECTS = 5
    private const val MAX_TRANSIENT_RETRIES = 2
    private const val MAX_AUTO_WAIT_SECONDS = 10
    private const val GEMINI_IMAGE_MODEL = "gemini-2.5-flash-image"
    private const val REQUEST_IMAGE_SIZE_PX = 1024

    private val json = Json {
        ignoreUnknownKeys = true
    }

    private val cameraAngles = listOf(
        "overhead flat-lay food photography",
        "45-degree close-up food photography",
        "natural side-angle food photography"
    )

    private val tableSurfaces = listOf(
        "on a warm rustic wooden table",
        "on a dark slate stone surface",
        "on a light linen tablecloth",
        "on a matte ceramic countertop"
    )

    private val lightingMoods = listOf(
        "soft natural daylight, appetizing gourmet presentation, shallow depth of field",
        "warm morning sunlight, fresh vibrant colors, editorial food magazine style",
        "bright diffused studio light, crisp textures, inviting homemade presentation"
    )

    private val germanToEnglishHints: Map<String, String> = mapOf(
        // Meat & Poultry
        "hähnchen" to "chicken",
        "hähnchenbrust" to "chicken breast",
        "hähnchenkeule" to "chicken thigh",
        "hühnchen" to "chicken",
        "pute" to "turkey",
        "putenbrust" to "turkey breast",
        "rindfleisch" to "beef",
        "rinderhüftsteak" to "beef steak",
        "rindersteak" to "beef steak",
        "steak" to "grilled steak",
        "hackfleisch" to "minced meat",
        "rinderhack" to "ground beef",
        "schweinefilet" to "pork tenderloin",
        "schweinefleisch" to "pork",
        "nackensteak" to "grilled pork neck steak",
        "speck" to "crispy bacon",
        "bacon" to "bacon",
        "schinken" to "ham",
        "bratwurst" to "grilled bratwurst sausage",
        "wurst" to "sausage",
        "salami" to "salami",
        "chorizo" to "chorizo",
        "lamm" to "lamb",

        // Fish & Seafood
        "lachs" to "salmon",
        "lachsfilet" to "salmon fillet",
        "räucherlachs" to "smoked salmon",
        "thunfisch" to "tuna",
        "forelle" to "trout",
        "kabeljau" to "cod fillet",
        "garnelen" to "shrimp",
        "garnele" to "shrimp",
        "shrimps" to "shrimp",
        "fisch" to "white fish fillet",
        "muscheln" to "mussels",

        // Dairy, Eggs & Plant Proteins
        "käse" to "cheese",
        "feta" to "feta cheese",
        "burrata" to "creamy burrata cheese",
        "mozzarella" to "mozzarella cheese",
        "parmesan" to "grated parmesan cheese",
        "pecorino" to "pecorino cheese",
        "gouda" to "gouda cheese",
        "cheddar" to "cheddar cheese",
        "halloumi" to "grilled halloumi cheese",
        "grillkäse" to "grilled cheese",
        "frischkäse" to "cream cheese",
        "ricotta" to "ricotta cheese",
        "mascarpone" to "mascarpone",
        "quark" to "creamy quark",
        "magerquark" to "creamy quark",
        "kräuterquark" to "herb quark dip",
        "joghurt" to "yogurt",
        "skyr" to "thick skyr yogurt",
        "sahne" to "heavy cream",
        "schmand" to "sour cream",
        "crème fraîche" to "creme fraiche",
        "milch" to "milk",
        "hafermilch" to "oat milk",
        "butter" to "butter",
        "eier" to "eggs",
        "ei" to "fried egg",
        "spiegelei" to "sunny-side-up egg",
        "rührei" to "scrambled eggs",
        "tofu" to "crispy tofu cubes",
        "räuchertofu" to "smoked tofu",
        "tempeh" to "roasted tempeh",
        "hummus" to "creamy hummus",

        // Vegetables & Mushrooms
        "tomate" to "tomato",
        "tomaten" to "ripe tomatoes",
        "kirschtomaten" to "cherry tomatoes",
        "cherrytomaten" to "cherry tomatoes",
        "passierte tomaten" to "tomato sauce",
        "gehackte tomaten" to "crushed tomatoes",
        "tomatenmark" to "tomato paste",
        "paprika" to "bell pepper",
        "gurke" to "cucumber",
        "avocado" to "sliced avocado",
        "brokkoli" to "broccoli florets",
        "blumenkohl" to "cauliflower",
        "spinat" to "spinach",
        "babyspinat" to "baby spinach leaves",
        "rucola" to "arugula",
        "feldsalat" to "lambs lettuce",
        "eisbergsalat" to "crisp lettuce",
        "salat" to "fresh green salad",
        "zucchini" to "zucchini slices",
        "aubergine" to "roasted eggplant",
        "kartoffel" to "potato",
        "kartoffeln" to "roasted potatoes",
        "süßkartoffel" to "sweet potato",
        "kürbis" to "roasted pumpkin",
        "karotte" to "carrot",
        "karotten" to "carrots",
        "möhre" to "carrot",
        "möhren" to "carrots",
        "zwiebel" to "red onion",
        "zwiebeln" to "onions",
        "frühlingszwiebeln" to "scallions",
        "lauchzwiebeln" to "green onions",
        "lauch" to "leek",
        "knoblauch" to "roasted garlic",
        "ingwer" to "fresh ginger",
        "champignons" to "button mushrooms",
        "pilze" to "mushrooms",
        "spargel" to "green asparagus",
        "kohlrabi" to "kohlrabi",
        "weißkohl" to "white cabbage",
        "rotkohl" to "red cabbage",
        "mais" to "sweet corn",
        "maiskolben" to "grilled corn on the cob",
        "edamame" to "edamame beans",
        "oliven" to "olives",
        "ofengemüse" to "roasted vegetables",
        "erbsen" to "green peas",
        "grüne bohnen" to "green beans",
        "radieschen" to "radishes",
        "sellerie" to "celery",
        "rote bete" to "roasted beetroot",

        // Legumes, Grains, Pasta & Bread
        "nudeln" to "pasta",
        "pasta" to "pasta",
        "spaghetti" to "spaghetti",
        "penne" to "penne pasta",
        "rigatoni" to "rigatoni pasta",
        "fusilli" to "fusilli pasta",
        "tagliatelle" to "tagliatelle ribbons",
        "gnocchi" to "golden gnocchi",
        "lasagne" to "layered lasagna",
        "reis" to "steamed rice",
        "jasminreis" to "jasmine rice",
        "basmatireis" to "basmati rice",
        "risotto" to "creamy risotto",
        "couscous" to "fluffy couscous",
        "quinoa" to "quinoa",
        "bulgur" to "bulgur",
        "polenta" to "creamy polenta",
        "linsen" to "lentils",
        "rote linsen" to "red lentils",
        "kichererbsen" to "chickpeas",
        "kidneybohnen" to "kidney beans",
        "schwarze bohnen" to "black beans",
        "brot" to "artisan bread",
        "sauerteigbrot" to "sourdough bread",
        "brötchen" to "crusty bread roll",
        "toast" to "toasted bread",
        "tortilla" to "tortilla wrap",
        "wrap" to "tortilla wrap",
        "flammkuchen" to "flatbread tart",
        "pizzateig" to "crispy pizza crust",
        "haferflocken" to "rolled oats",
        "müsli" to "crunchy granola",

        // Fruits & Berries
        "apfel" to "sliced apple",
        "äpfel" to "apples",
        "banane" to "sliced banana",
        "bananen" to "banana",
        "beeren" to "fresh mixed berries",
        "heidelbeeren" to "blueberries",
        "blaubeeren" to "blueberries",
        "erdbeeren" to "strawberries",
        "himbeeren" to "raspberries",
        "zitrone" to "lemon wedge",
        "limette" to "lime wedge",
        "mango" to "diced mango",
        "granatapfel" to "pomegranate seeds",

        // Herbs, Nuts, Sauces & Pantry
        "basilikum" to "fresh basil leaves",
        "petersilie" to "chopped parsley",
        "koriander" to "fresh cilantro",
        "schnittlauch" to "chopped chives",
        "rosmarin" to "rosemary sprigs",
        "thymian" to "thyme",
        "chili" to "sliced red chili",
        "pesto" to "green basil pesto",
        "kokosmilch" to "creamy coconut curry sauce",
        "sojasauce" to "soy glaze",
        "sesam" to "toasted sesame seeds",
        "pinienkerne" to "toasted pine nuts",
        "cashews" to "roasted cashews",
        "walnüsse" to "walnuts",
        "mandeln" to "sliced almonds",
        "honig" to "honey drizzle",
        "marmelade" to "fruit jam"
    )

    fun buildPrompt(
        dishName: String,
        ingredients: List<IngredientItem>,
        category: DishCategory = DishCategory.inferFrom(dishName),
        seed: Int = Random.nextInt(1, Int.MAX_VALUE)
    ): String {
        val cleanName = dishName.trim().ifEmpty { "healthy homemade meal" }
        val topIngredients = ingredients
            .filterNot { it.isBasic }
            .ifEmpty { ingredients }
            .take(5)
            .map { translateHint(it.name.trim()) }
            .filter { it.isNotEmpty() }

        val subject = if (topIngredients.isNotEmpty()) {
            "$cleanName with ${topIngredients.joinToString(", ")}"
        } else {
            cleanName
        }

        val setting = categorySetting(category)
        val positiveSeed = if (seed == Int.MIN_VALUE) 0 else kotlin.math.abs(seed)
        val angle = cameraAngles[positiveSeed % cameraAngles.size]
        val surface = tableSurfaces[(positiveSeed / cameraAngles.size) % tableSurfaces.size]
        val mood = lightingMoods[(positiveSeed / (cameraAngles.size * tableSurfaces.size)) % lightingMoods.size]

        return "$subject, served $setting, $angle, $surface, $mood"
    }

    fun buildPollinationsUrl(
        dishName: String,
        ingredients: List<IngredientItem>,
        category: DishCategory = DishCategory.inferFrom(dishName),
        seed: Int = Random.nextInt(1, Int.MAX_VALUE),
        useAuthenticatedEndpoint: Boolean = false
    ): String {
        val positiveSeed = if (seed == Int.MIN_VALUE) 1 else kotlin.math.abs(seed).coerceAtLeast(1)
        val prompt = buildPrompt(
            dishName = dishName,
            ingredients = ingredients,
            category = category,
            seed = positiveSeed
        )
        return buildPollinationsUrlForPrompt(
            prompt = prompt,
            seed = positiveSeed,
            useAuthenticatedEndpoint = useAuthenticatedEndpoint
        )
    }

    private fun buildPollinationsUrlForPrompt(
        prompt: String,
        seed: Int,
        useAuthenticatedEndpoint: Boolean
    ): String {
        val positiveSeed = if (seed == Int.MIN_VALUE) 1 else kotlin.math.abs(seed).coerceAtLeast(1)
        val encodedPrompt = URLEncoder.encode(prompt, "UTF-8").replace("+", "%20")
        return if (useAuthenticatedEndpoint) {
            "https://gen.pollinations.ai/image/$encodedPrompt?model=flux&width=$REQUEST_IMAGE_SIZE_PX&height=$REQUEST_IMAGE_SIZE_PX&seed=$positiveSeed"
        } else {
            "https://image.pollinations.ai/prompt/$encodedPrompt?width=$REQUEST_IMAGE_SIZE_PX&height=$REQUEST_IMAGE_SIZE_PX&nologo=true&seed=$positiveSeed"
        }
    }

    internal fun parseRetryAfterSeconds(headerValue: String?): Int? {
        val parsed = headerValue?.trim()?.toIntOrNull() ?: return null
        return parsed.takeIf { it > 0 }
    }

    internal fun formatHttpErrorMessage(status: Int, retryAfterSeconds: Int?): String = when (status) {
        402, 429 -> if (retryAfterSeconds != null) {
            "Der kostenlose KI-Bilddienst ist kurz ausgelastet. Bitte in ca. $retryAfterSeconds Sekunden erneut versuchen."
        } else {
            "Der kostenlose KI-Bilddienst ist gerade im Limit (HTTP $status). Bitte in ca. 30–60 Sekunden erneut versuchen."
        }
        502, 503, 504 ->
            "Der KI-Bilddienst ist momentan überlastet (HTTP $status). Bitte gleich noch einmal versuchen."
        else -> "KI-Bilddienst antwortete mit HTTP $status"
    }

    suspend fun generateDishImageBase64(
        dishName: String,
        ingredients: List<IngredientItem>,
        category: DishCategory = DishCategory.inferFrom(dishName),
        customPrompt: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val seed = Random.nextInt(1, Int.MAX_VALUE)
        val prompt = customPrompt?.trim()?.takeIf { it.isNotEmpty() }
            ?: buildPrompt(
                dishName = dishName,
                ingredients = ingredients,
                category = category,
                seed = seed
            )

        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
        if (apiKey.isNotEmpty()) {
            val geminiResult = try {
                Result.success(generateViaGeminiApi(apiKey = apiKey, prompt = prompt))
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
            if (geminiResult.isSuccess) {
                return@withContext geminiResult
            }
        }

        val pollinationsApiKey = BuildConfig.POLLINATIONS_API_KEY.trim()
        val useAuthEndpoint = pollinationsApiKey.isNotEmpty()
        val url = buildPollinationsUrlForPrompt(
            prompt = prompt,
            seed = seed,
            useAuthenticatedEndpoint = useAuthEndpoint
        )

        try {
            Result.success(
                fetchPollinationsImageWithRetry(
                    url = url,
                    bearerToken = pollinationsApiKey.ifEmpty { null }
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun fetchPollinationsImageWithRetry(
        url: String,
        bearerToken: String?
    ): String {
        var transientRetries = 0
        var rateLimitRetried = false

        while (true) {
            var retryDelayMs: Long? = null
            val connection = openConnectionFollowingRedirects(url, bearerToken)
            try {
                val status = connection.responseCode
                if (status == HttpURLConnection.HTTP_OK) {
                    val bytes = connection.inputStream.use { it.readBytes() }
                    return compressBytesToWebpBase64(bytes)
                }

                val retryAfter = parseRetryAfterSeconds(connection.getHeaderField("Retry-After"))
                when {
                    status in setOf(502, 503, 504) && transientRetries < MAX_TRANSIENT_RETRIES -> {
                        transientRetries++
                        retryDelayMs = transientRetries * 2_000L
                    }
                    status in setOf(402, 429) &&
                        !rateLimitRetried &&
                        retryAfter != null &&
                        retryAfter <= MAX_AUTO_WAIT_SECONDS -> {
                        rateLimitRetried = true
                        retryDelayMs = (retryAfter + 1) * 1_000L
                    }
                    else -> {
                        throw IOException(formatHttpErrorMessage(status, retryAfter))
                    }
                }
            } finally {
                connection.disconnect()
            }

            if (retryDelayMs != null) {
                delay(retryDelayMs)
            }
        }
    }

    private fun generateViaGeminiApi(apiKey: String, prompt: String): String {
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_IMAGE_MODEL:generateContent?key=$apiKey"
        val requestBody = buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "parts",
                                buildJsonArray {
                                    add(buildJsonObject { put("text", prompt) })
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
                        "responseModalities",
                        buildJsonArray {
                            add(JsonPrimitive("IMAGE"))
                        }
                    )
                }
            )
        }.toString()

        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 45_000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("User-Agent", "MealPlanner-Android/${BuildConfig.VERSION_NAME}")
        }

        return try {
            connection.outputStream.use { it.write(requestBody.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IOException("Gemini Bilddienst antwortete mit HTTP $status")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = json.parseToJsonElement(body) as? JsonObject
                ?: throw IOException("Ungültige Gemini-Antwort")
            val base64Data = extractInlineImageBase64(root)
                ?: throw IOException("Kein Bild in der Gemini-Antwort enthalten")
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            compressBytesToWebpBase64(bytes)
        } finally {
            connection.disconnect()
        }
    }

    private fun extractInlineImageBase64(root: JsonObject): String? {
        val candidates = root["candidates"] as? JsonArray ?: return null
        for (candidate in candidates) {
            val content = (candidate as? JsonObject)?.get("content") as? JsonObject ?: continue
            val parts = content["parts"] as? JsonArray ?: continue
            for (part in parts) {
                val partObj = part as? JsonObject ?: continue
                val inlineData = (partObj["inlineData"] ?: partObj["inline_data"]) as? JsonObject ?: continue
                val data = (inlineData["data"] as? JsonPrimitive)?.contentOrNull
                if (!data.isNullOrBlank()) return data
            }
        }
        return null
    }

    private fun compressBytesToWebpBase64(bytes: ByteArray): String {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IOException("KI-Bild konnte nicht dekodiert werden")
        return try {
            DishImageProcessor.compressBitmapToWebpBase64(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun categorySetting(category: DishCategory): String = when (category) {
        DishCategory.PASTA -> "on a wide ceramic pasta plate"
        DishCategory.BOWL -> "in a handcrafted ceramic bowl"
        DishCategory.CURRY -> "in a deep stoneware bowl with warm flatbread"
        DishCategory.SALAT -> "in a shallow rustic salad bowl"
        DishCategory.SUPPE -> "in a warm ceramic soup bowl"
        DishCategory.PFANNE -> "in a dark cast-iron skillet"
        DishCategory.FRUEHSTUECK -> "on a bright stoneware breakfast plate"
        DishCategory.DEFAULT -> "on a modern ceramic dinner plate"
    }

    private fun translateHint(rawName: String): String {
        val lower = rawName.lowercase(Locale.GERMAN)
        return germanToEnglishHints.entries
            .sortedByDescending { it.key.length }
            .firstOrNull { lower.contains(it.key) }
            ?.value
            ?: rawName
    }

    private fun openConnectionFollowingRedirects(
        initialUrl: String,
        bearerToken: String? = null
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects < MAX_REDIRECTS) {
            val parsedUrl = URL(currentUrl)
            val connection = (parsedUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 45_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "MealPlanner-Android/${BuildConfig.VERSION_NAME}")
                if (!bearerToken.isNullOrBlank() && parsedUrl.host.equals("gen.pollinations.ai", ignoreCase = true)) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
            }
            val code = connection.responseCode
            if (code in setOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Ungültige Weiterleitung vom KI-Bilddienst")
                }
                currentUrl = URL(parsedUrl, location).toString()
                redirects++
            } else {
                return connection
            }
        }
        throw IOException("Zu viele Weiterleitungen vom KI-Bilddienst")
    }
}
