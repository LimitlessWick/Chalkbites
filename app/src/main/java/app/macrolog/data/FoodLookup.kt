package app.macrolog.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Looks up packaged food by barcode in Open Food Facts (free, no key). Returns one serving. */
class FoodLookup {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    class NotFound : Exception("Not found")

    suspend fun byBarcode(code: String): MealItem = withContext(Dispatchers.IO) {
        val digits = code.filter(Char::isDigit)
        if (digits.isEmpty()) throw NotFound()
        val request = Request.Builder()
            .url("https://world.openfoodfacts.org/api/v2/product/$digits.json?fields=product_name,brands,nutriments,serving_quantity")
            .header("User-Agent", "Chalkbites/1.0 (personal Android app)")
            .build()
        http.newCall(request).execute().use { r ->
            if (r.code == 404) throw NotFound()
            if (!r.isSuccessful) throw Exception("Open Food Facts error ${r.code}")
            val root = Json.parseToJsonElement(r.body?.string().orEmpty()).jsonObject
            if (root["status"]?.jsonPrimitive?.intOrNull != 1) throw NotFound()
            val product = root["product"]?.jsonObject ?: throw NotFound()
            val n: JsonObject? = product["nutriments"]?.jsonObject
            fun num(key: String) = n?.get(key)?.jsonPrimitive?.doubleOrNull
            fun text(key: String) = product[key]?.jsonPrimitive?.content?.trim().orEmpty()

            val kcal100 = num("energy-kcal_100g") ?: num("energy_100g")?.div(4.184)
            val protein100 = num("proteins_100g")
            val carbs100 = num("carbohydrates_100g")
            val fat100 = num("fat_100g")
            if (kcal100 == null && protein100 == null && carbs100 == null && fat100 == null) throw NotFound()

            val grams = product["serving_quantity"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0 } ?: 100.0
            val f = grams / 100.0
            val brand = text("brands").substringBefore(',').trim()
            val name = listOf(brand, text("product_name")).filter { it.isNotBlank() }.distinct().joinToString(" ")
                .ifBlank { "Barcode $digits" }.take(80)
            MealItem(
                name = name, grams = grams,
                kcal = (kcal100 ?: 0.0) * f, protein = (protein100 ?: 0.0) * f,
                carbs = (carbs100 ?: 0.0) * f, fat = (fat100 ?: 0.0) * f,
            )
        }
    }
}
