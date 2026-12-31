package app.macrolog.ai

import android.util.Base64
import app.macrolog.data.MealItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@Serializable
data class Estimate(
    val name: String = "Meal",
    val items: List<MealItem> = emptyList(),
    val confidence: String = "",
    val note: String = "",
)

class GeminiException(message: String) : Exception(message)

/** A meal idea that fits what's left of the day. */
@Serializable
data class Suggestion(
    val name: String = "Idea",
    val why: String = "",
    val items: List<MealItem> = emptyList(),
) {
    val kcal get() = items.sumOf { it.kcal }
    val protein get() = items.sumOf { it.protein }
    val carbs get() = items.sumOf { it.carbs }
    val fat get() = items.sumOf { it.fat }
}

/** What Gemini read off a nutrition facts label, per serving. */
@Serializable
data class LabelReading(
    @SerialName("is_label") val isLabel: Boolean = true,
    val name: String = "",
    @SerialName("serving_text") val servingText: String = "",
    @SerialName("serving_grams") val servingGrams: Double = 0.0,
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val sugar: Double = 0.0,
    val sodium: Double = 0.0,
    val satFat: Double = 0.0,
    val potassium: Double = 0.0,
)

@Serializable
data class GoalSet(val kcal: Int = 0, val protein: Int = 0, val carbs: Int = 0, val fat: Int = 0)

/** A weekly review: what went well, what to focus on, and (only if the data supports it) new goals. */
@Serializable
data class CheckIn(
    val headline: String = "",
    val wins: List<String> = emptyList(),
    val focus: List<String> = emptyList(),
    @SerialName("adjust_goals") val adjust: Boolean = false,
    val reason: String = "",
    val rest: GoalSet? = null,
    val training: GoalSet? = null,
    val date: String = "",
)

@Serializable
private data class SuggestionReply(val suggestions: List<Suggestion> = emptyList())

/** Calls the Google Gemini API directly with the user's own API key. */
class GeminiClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /** Verifies that the API key and model respond successfully. */
    suspend fun testConnection(apiKey: String, model: String): String {
        val reply = call(
            apiKey = apiKey,
            model = model,
            maxTokens = 256,
            parts = parts(emptyList(), "Reply with only the word OK."),
            jsonMode = false,
        )
        return reply.trim().ifBlank { "Connected" }
    }

    /** Estimates the macros of a meal from its photos and description. */
    suspend fun estimate(
        apiKey: String,
        model: String,
        images: List<ByteArray>,
        description: String,
        mealType: String,
        context: List<String>,
    ): Estimate {
        val reply = call(
            apiKey = apiKey,
            model = model,
            maxTokens = 2048,
            parts = parts(images, estimatePrompt(images.isNotEmpty(), description, mealType, context)),
            jsonMode = true,
        )
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) throw GeminiException("Couldn't read the estimate from Gemini.")
        return json.decodeFromString(Estimate.serializer(), reply.substring(start, end + 1))
    }

    /**
     * Suggests a few meals or snacks that fit the macros left today.
     * [left] can be negative when a goal is already passed.
     */
    suspend fun suggest(
        apiKey: String,
        model: String,
        left: app.macrolog.data.Goals,
        mealType: String,
        request: String,
        usual: List<String>,
    ): List<Suggestion> {
        val prompt = """
            Suggest 4 options for my next ${mealType.lowercase()} that fit what's left of today's targets.
            Left today: ${left.kcal} kcal, ${left.protein} g protein, ${left.carbs} g carbs, ${left.fat} g fat (a negative number means that target is already passed).
            ${if (request.isNotBlank()) "What I'm after or what I have: $request" else ""}
            ${if (usual.isNotEmpty()) "Meals I eat often: ${usual.joinToString(", ")}" else ""}

            Guidelines: simple, realistic food someone could make or buy today. Where my usual meals fit, make one option a version of them. Prioritize reaching the protein target. Stay within the calories left; if few or no calories are left, suggest light, high-protein options rather than nothing. Give real portion sizes in grams, with standard nutrition values (kcal roughly 4*protein + 4*carbs + 9*fat).
            Reply with only JSON in this shape:
            {"suggestions":[{"name":"short name","why":"one short sentence on why it fits","items":[{"name":"food","grams":0,"kcal":0,"protein":0,"carbs":0,"fat":0}]}]}
        """.trimIndent()
        val reply = call(apiKey, model, 2048, parts(emptyList(), prompt), jsonMode = true)
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) throw GeminiException("Couldn't read the suggestions from Gemini.")
        return json.decodeFromString(SuggestionReply.serializer(), reply.substring(start, end + 1)).suggestions
            .filter { it.items.isNotEmpty() }.take(5)
    }

    /** Reads the per-serving numbers off a photo of a nutrition facts label. */
    suspend fun readLabel(apiKey: String, model: String, image: ByteArray): LabelReading {
        val prompt = """
            Read the nutrition facts label in this photo and report the values PER SERVING exactly as printed.
            serving_grams: the serving size in grams (treat ml as grams). If only "per 100 g" values are printed, report those and use 100.
            If energy is only given in kJ, convert to kcal (divide by 4.184).
            name: the product name if visible, otherwise a short description of the food.
            If the photo is not a nutrition label, or it's too blurry to read, set is_label to false.
            Reply with only JSON in this shape:
            {"is_label":true,"name":"","serving_text":"serving size as printed, e.g. 2/3 cup (55g)","serving_grams":0,"kcal":0,"protein":0,"carbs":0,"fat":0,"fiber":0,"sugar":0,"sodium":0,"satFat":0,"potassium":0}
        """.trimIndent()
        val reply = call(apiKey, model, 1024, parts(listOf(image), prompt), jsonMode = true)
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) throw GeminiException("Couldn't read the nutrition label.")
        return json.decodeFromString(LabelReading.serializer(), reply.substring(start, end + 1))
    }

    /** A short, encouraging weekly review from a plain-text summary of the week. */
    suspend fun checkIn(apiKey: String, model: String, summary: String): CheckIn {
        val prompt = """
            You are a supportive, evidence-based nutrition coach writing a short weekly check-in for someone tracking macros around their gym training.

            $summary

            Rules:
            - Base everything on the numbers above; be specific (mention days, numbers) and encouraging, never preachy.
            - "wins": 2 or 3 short points about what went well. "focus": 1 to 3 short, concrete actions for next week.
            - Only set adjust_goals to true when the data clearly supports it: for example the weight trend over 2+ weeks doesn't match their aim, or a target was missed nearly every day because it doesn't fit how they eat. Otherwise false.
            - If adjusting: change calories by at most 10%, never below 1200 kcal; keep protein tied to body weight; give both rest and training goals; explain why in one sentence in "reason".
            - If fewer than 4 days were logged, say there isn't enough to judge yet, keep it brief, and don't adjust.
            Reply with only JSON in this shape:
            {"headline":"one sentence","wins":["..."],"focus":["..."],"adjust_goals":false,"reason":"","rest":{"kcal":0,"protein":0,"carbs":0,"fat":0},"training":{"kcal":0,"protein":0,"carbs":0,"fat":0}}
        """.trimIndent()
        val reply = call(apiKey, model, 2048, parts(emptyList(), prompt), jsonMode = true)
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) throw GeminiException("Couldn't read the check-in from Gemini.")
        return json.decodeFromString(CheckIn.serializer(), reply.substring(start, end + 1))
    }

    /** Redraws a meal photo as a flat, top-down colored-chalk illustration. Returns SVG markup. */
    suspend fun illustrate(apiKey: String, model: String, image: ByteArray, description: String): String {
        val reply = call(apiKey, model, 8192, parts(listOf(image), illustrationPrompt(description)), jsonMode = false)
        val start = reply.indexOf("<svg")
        val end = reply.lastIndexOf("</svg>")
        if (start < 0 || end <= start) throw GeminiException("No chalk drawing in Gemini's reply.")
        val svg = reply.substring(start, end + 6)
        // Only plain shapes are expected; refuse anything that could load or run something.
        val banned = Regex("<(script|image|foreignObject|iframe|use)\\b|href\\s*=|\\son\\w+\\s*=", RegexOption.IGNORE_CASE)
        if (banned.containsMatchIn(svg)) throw GeminiException("Illustration rejected.")
        return svg
    }

    /** Adjusts an existing meal's items and macros based on a short user instruction (e.g. "only ate half", "added 2 tbsp ranch"). */
    suspend fun tweakMeal(
        apiKey: String,
        model: String,
        mealName: String,
        items: List<MealItem>,
        instruction: String,
    ): Estimate {
        val current = items.joinToString("\n") {
            "- ${it.name}: ${it.grams}g (${it.kcal} kcal, ${it.protein}g P, ${it.carbs}g C, ${it.fat}g F, ${it.fiber}g fiber, ${it.sugar}g sugar, ${it.sodium}mg sodium, ${it.satFat}g satFat, ${it.potassium}mg potassium)"
        }
        val prompt = """
            Adjust this logged meal according to the user's change request. Keep unchanged items as they are; modify, scale, add, or remove items as requested.
            Meal name: $mealName
            Current items:
            $current

            Change request: $instruction

            Guidelines: use realistic standard nutrition values (kcal roughly 4*protein + 4*carbs + 9*fat for each item). Also estimate fiber (g), sugar (g), sodium (mg), satFat (g), and potassium (mg). Update the meal name only if the change warrants it.
            Reply with only JSON in this shape:
            {"name":"meal name","items":[{"name":"component","grams":0,"kcal":0,"protein":0,"carbs":0,"fat":0,"fiber":0,"sugar":0,"sodium":0,"satFat":0,"potassium":0}],"confidence":"low|medium|high","note":"one short sentence summarizing what changed"}
        """.trimIndent()
        val reply = call(apiKey, model, 2048, parts(emptyList(), prompt), jsonMode = true)
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) throw GeminiException("Couldn't read the updated estimate from Gemini.")
        return json.decodeFromString(Estimate.serializer(), reply.substring(start, end + 1))
    }

    private fun parts(images: List<ByteArray>, text: String): JsonArray = buildJsonArray {
        images.forEach { bytes ->
            addJsonObject {
                putJsonObject("inlineData") {
                    put("mimeType", "image/jpeg")
                    put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                }
            }
        }
        addJsonObject {
            put("text", text)
        }
    }

    private suspend fun call(
        apiKey: String,
        model: String,
        maxTokens: Int,
        parts: JsonArray,
        jsonMode: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim().trim('"', '\'').replace(Regex("\\s+"), "")
        val cleanModel = model.trim().ifBlank { app.macrolog.data.DEFAULT_MODEL }
        if (cleanKey.isBlank()) throw GeminiException("Add your Gemini API key in Me › Gemini AI.")

        val body = buildJsonObject {
            putJsonArray("contents") {
                addJsonObject {
                    put("role", "user")
                    put("parts", parts)
                }
            }
            putJsonObject("generationConfig") {
                put("maxOutputTokens", maxTokens)
                if (jsonMode) put("responseMimeType", "application/json")
            }
        }
        val candidates = buildList {
            add(cleanModel)
            app.macrolog.data.GEMINI_MODELS.forEach { if (it != cleanModel) add(it) }
        }
        var lastException: GeminiException? = null

        for ((modelIdx, targetModel) in candidates.withIndex()) {
            val attempts = if (modelIdx == 0) 2 else 1
            for (attempt in 0 until attempts) {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$targetModel:generateContent"
                val request = Request.Builder()
                    .url(url)
                    .header("x-goog-api-key", cleanKey)
                    .header("Content-Type", "application/json")
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                http.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val apiMessage = runCatching {
                            json.parseToJsonElement(text).jsonObject["error"]?.jsonObject
                                ?.get("message")?.jsonPrimitive?.content
                        }.getOrNull()
                        val err = GeminiException(
                            when (response.code) {
                                400 -> apiMessage ?: "Invalid Gemini request (400). Check your API key and model."
                                401, 403 -> "Key rejected (${response.code}): ${apiMessage ?: "Check your Gemini API key in Me › Gemini AI."}"
                                404 -> "Model '$targetModel' not found (404). Try gemini-3.5-flash-lite or gemini-3.8-flash."
                                429 -> "Rate limit reached (429). Try again in a moment."
                                503 -> "Gemini is busy (503). Try again shortly."
                                else -> "Gemini error ${response.code}: ${apiMessage ?: "unknown"}"
                            }
                        )
                        if (response.code == 503 || response.code == 429) {
                            lastException = err
                            if (attempt + 1 < attempts) {
                                delay(if (response.code == 429) 1800 else 1200)
                                return@use
                            }
                            if (modelIdx + 1 < candidates.size) {
                                return@use
                            }
                        }
                        throw err
                    }
                    val root: JsonObject = json.parseToJsonElement(text).jsonObject
                    val candidateParts = root["candidates"]?.jsonArray
                        ?.firstOrNull()?.jsonObject
                        ?.get("content")?.jsonObject
                        ?.get("parts")?.jsonArray
                        ?: throw GeminiException("Gemini sent an empty reply.")

                    // Skip any reasoning/thought parts and join actual text content.
                    val replyText = candidateParts
                        .filter { it.jsonObject["thought"]?.jsonPrimitive?.booleanOrNull != true }
                        .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                        .joinToString("\n")
                    if (replyText.isBlank()) throw GeminiException("Gemini sent an empty reply.")
                    return@withContext replyText
                }
            }
        }
        throw lastException ?: GeminiException("Gemini is busy (503). Try again shortly.")
    }

    private fun estimatePrompt(hasPhotos: Boolean, description: String, mealType: String, context: List<String>) = """
        You are a careful nutrition estimator. Estimate the macronutrients of one meal${if (hasPhotos) " shown in the attached photo(s)" else ""}.
        Meal type: $mealType
        Description from the user: ${description.ifBlank { "(none)" }}
        Context tags: ${context.joinToString(", ").ifBlank { "(none)" }}

        Method: list each visible or described component separately, estimate its cooked weight in grams from typical plate and bowl sizes, and use standard nutrition values. Also estimate fiber (g), sugar (g), sodium (mg), satFat (g), and potassium (mg). Apply the tags: "Half portion" means the user ate half of what is shown; "Olive oil" means it was cooked with about 1 tbsp olive oil; "Restaurant meal" means generous portions and added fats; "Homemade" means modest added fats; "No added sugar" means no sugar in sauces or drinks. Make kcal roughly equal to 4*protein + 4*carbs + 9*fat for each item.

        Reply with only JSON in this shape:
        {"name":"short meal name","items":[{"name":"component","grams":0,"kcal":0,"protein":0,"carbs":0,"fat":0,"fiber":0,"sugar":0,"sodium":0,"satFat":0,"potassium":0}],"confidence":"low|medium|high","note":"one short sentence on the biggest source of uncertainty"}
    """.trimIndent()
}

/** The house style for meal illustrations: colored chalk on the board. */
fun illustrationPrompt(description: String) = """
    Redraw the meal in the attached photo as a colored-chalk drawing on a dark green chalkboard, as SVG.
    ${if (description.isNotBlank()) "The user describes it as: $description\n" else ""}
    Canvas: <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">. Leave the background transparent: the app places the drawing on the board (#284536). Do not draw any background.
    View: seen from directly above, centered. The bowl or plate is a slightly wobbly, hand-drawn white chalk outline (#F2EFE6, stroke-width 8, no fill) about 200 px from the center, with a thinner inner rim (stroke-width 4, opacity 0.7). Draw outlines as paths with gentle irregularity, never perfect circles, as if drawn by hand.
    Broth or sauce: loose parallel diagonal hatching strokes in a muted chalk tone that matches the dish (e.g. #C99A5E for ramen broth, #D9735A for tomato sauce; stroke-width 3, opacity 0.55), kept inside the rim. For a plate, leave the plate empty where there is no food.
    Food: colored chalk. Each piece gets a chalky outline (stroke-width 4-6, stroke-linecap and stroke-linejoin round) plus a softer fill in the same color family (fill-opacity 0.8). Typical colors: noodles or pasta as wavy cream lines (#F6EAD0, stroke-width 8, no fill); leafy greens fill #3E7D32 / #5FA046 with #7CC36A outline; meat fill #8A5038 / #7A4A33 with #E6A08A outline; egg white fill #F2EFE6 with a #FFD34D yolk outlined #F2B320; rice as small white chalk dabs; garnish as short #9FE07A strokes. Pick fitting chalk colors for anything else, bright enough to read on dark green.
    Composition: every component of the meal is recognizable and placed roughly where it is in the photo. Loose, friendly, hand-drawn.
    Allowed elements: svg, g, circle, ellipse, path, line, polygon, polyline. At most 90 elements. No <rect>, <style>, <script>, <image>, <text>, <defs>, <filter>, <use>, gradients, href or event attributes.
    Reply with only the SVG markup.
""".trimIndent()
