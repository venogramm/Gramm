package com.gramm.app.data.remote

import com.gramm.app.data.local.entity.FoodEntity
import com.gramm.app.data.local.entity.FoodNutrientEntity
import com.gramm.app.domain.barcode.BarcodeNormalizer
import com.gramm.app.domain.model.FoodSource
import com.gramm.app.domain.model.NutrientValueStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class RemoteFoodResult(
    val food: FoodEntity,
    val barcode: String?,
    val nutrients: List<FoodNutrientEntity>
)

/**
 * Pluggable interface for external open food databases (Open Food Facts, USDA FDC, etc.).
 * New sources can be registered without modifying core app logic.
 */
interface ExternalFoodSource {
    val sourceName: String
    suspend fun lookupByBarcode(barcode: String): Result<RemoteFoodResult?>
    suspend fun search(query: String, limit: Int = 20, page: Int = 1): Result<List<RemoteFoodResult>>
}

/**
 * Open Food Facts API v2 client (ODbL 1.0 open license).
 * Post-Beta upgrades:
 * - Prioritizes `ru.openfoodfacts.org` (Russian retail catalog & product names) with automatic
 *   fallback to `world.openfoodfacts.org`.
 * - Supports paginated search (`page`), in-memory TTL cache (5 minutes), and rate-limit (`429`) handling.
 * - Explicitly omits missing micronutrients (`UNKNOWN`) rather than fabricating zero values.
 * - Ranks Russian-market matches (`product_name_ru`, Cyrillic text, `en:russia` country tag) first.
 */
class OpenFoodFactsClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) : ExternalFoodSource {

    override val sourceName: String = "Open Food Facts RU/World (API v2)"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private data class CachedEntry<T>(val value: T, val expiresAtMs: Long)

    private val searchCache = ConcurrentHashMap<String, CachedEntry<List<RemoteFoodResult>>>()
    private val barcodeCache = ConcurrentHashMap<String, CachedEntry<RemoteFoodResult?>>()

    override suspend fun lookupByBarcode(barcode: String): Result<RemoteFoodResult?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = BarcodeNormalizer.normalize(barcode)
                val candidates = normalized?.lookupCandidates ?: listOf(barcode.trim()).filter { it.isNotEmpty() }
                if (candidates.isEmpty()) return@runCatching null

                val now = System.currentTimeMillis()
                for (candidate in candidates) {
                    val cached = barcodeCache[candidate]
                    if (cached != null && cached.expiresAtMs > now) {
                        return@runCatching cached.value
                    }
                }

                for (candidate in candidates) {
                    // Prioritize RU mirror first, then global mirror
                    for (host in listOf(HOST_RU, HOST_WORLD)) {
                        val url = "https://$host/api/v2/product/$candidate.json?fields=$PRODUCT_FIELDS"
                        val request = Request.Builder()
                            .url(url)
                            .header("User-Agent", USER_AGENT)
                            .get()
                            .build()
                        val outcome = runCatching {
                            httpClient.newCall(request).execute().use { response ->
                                if (response.code == 404) return@use null
                                if (response.code == 429) error("RATE_LIMITED")
                                if (!response.isSuccessful) error("HTTP ${response.code}")
                                val body = response.body?.string().orEmpty()
                                val root = json.parseToJsonElement(body).jsonObject
                                val status = root["status"]?.jsonPrimitive?.intOrNull ?: 0
                                if (status != 1) return@use null
                                val product = root["product"]?.jsonObject ?: return@use null
                                parseProduct(product, candidate)
                            }
                        }
                        val parsed = outcome.getOrNull()
                        if (parsed != null) {
                            barcodeCache[candidate] = CachedEntry(parsed, now + CACHE_TTL_MS)
                            return@runCatching parsed
                        }
                        if (outcome.exceptionOrNull()?.message == "RATE_LIMITED") {
                            throw outcome.exceptionOrNull()!!
                        }
                    }
                }
                barcodeCache[candidates.first()] = CachedEntry(null, now + CACHE_TTL_MS)
                null
            }
        }

    override suspend fun search(query: String, limit: Int, page: Int): Result<List<RemoteFoodResult>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = query.trim()
                if (clean.length < 2) return@runCatching emptyList()
                val safePage = page.coerceAtLeast(1)
                val safeLimit = limit.coerceIn(5, 40)
                val cacheKey = "${clean.lowercase()}|$safeLimit|$safePage"
                val now = System.currentTimeMillis()
                searchCache[cacheKey]?.takeIf { it.expiresAtMs > now }?.let {
                    return@runCatching it.value
                }

                val encoded = URLEncoder.encode(clean, "UTF-8")
                val hasCyrillic = clean.any { it in '\u0400'..'\u04FF' }

                // 1. Primary: Russian Open Food Facts endpoint with Russia country filter for RU market relevance
                val ruUrl = buildString {
                    append("https://$HOST_RU/api/v2/search?search_terms=$encoded")
                    append("&fields=$PRODUCT_FIELDS&page_size=$safeLimit&page=$safePage&sort_by=unique_scans_n")
                    if (hasCyrillic) {
                        append("&countries_tags_en=russia")
                    }
                }

                var results = executeSearchRequest(ruUrl)

                // 2. Fallback to broader RU/World search if RU-filtered returned too few hits
                if (results.size < 4 && safePage == 1) {
                    val worldUrl = "https://$HOST_WORLD/api/v2/search?search_terms=$encoded&fields=$PRODUCT_FIELDS&page_size=$safeLimit&page=$safePage&sort_by=unique_scans_n"
                    val fallback = runCatching { executeSearchRequest(worldUrl) }.getOrDefault(emptyList())
                    val seen = results.mapTo(mutableSetOf()) { it.barcode ?: it.food.nameRu.lowercase() }
                    results = results + fallback.filter { (it.barcode ?: it.food.nameRu.lowercase()) !in seen }
                }

                // Rank Russian-named & higher-completeness items first
                val ranked = results.sortedWith(
                    compareByDescending<RemoteFoodResult> { item ->
                        val hasRuName = item.food.nameRu.any { it in '\u0400'..'\u04FF' }
                        if (hasRuName) 1 else 0
                    }.thenByDescending { it.food.completenessScore }
                )

                searchCache[cacheKey] = CachedEntry(ranked, now + CACHE_TTL_MS)
                ranked
            }
        }

    private fun executeSearchRequest(url: String): List<RemoteFoodResult> {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        return httpClient.newCall(request).execute().use { response ->
            if (response.code == 429) error("RATE_LIMITED")
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val root = json.parseToJsonElement(body).jsonObject
            val products = root["products"]?.jsonArray ?: return emptyList()
            products.mapNotNull { el ->
                runCatching { parseProduct(el.jsonObject, null) }.getOrNull()
            }
        }
    }

    private fun parseProduct(product: JsonObject, fallbackBarcode: String?): RemoteFoodResult? {
        val nameRu = product["product_name_ru"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: product["product_name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: return null
        val nameEn = product["product_name_en"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: product["product_name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: nameRu

        val nutriments = product["nutriments"]?.jsonObject ?: return null
        val kcal = nutriments["energy-kcal_100g"]?.jsonPrimitive?.doubleOrNull
            ?: nutriments["energy-kcal"]?.jsonPrimitive?.doubleOrNull
            ?: return null
        val protein = (nutriments["proteins_100g"]?.jsonPrimitive?.doubleOrNull ?: 0.0).coerceAtLeast(0.0)
        val fat = (nutriments["fat_100g"]?.jsonPrimitive?.doubleOrNull ?: 0.0).coerceAtLeast(0.0)
        val carbs = (nutriments["carbohydrates_100g"]?.jsonPrimitive?.doubleOrNull ?: 0.0).coerceAtLeast(0.0)

        val brand = product["brands"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val code = product["code"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: fallbackBarcode
        val completeness = product["completeness"]?.jsonPrimitive?.doubleOrNull?.toFloat()?.coerceIn(0.15f, 1.0f) ?: 0.35f
        val nutritionUnit = product["nutrition_data_per"]?.jsonPrimitive?.content.orEmpty()
        val unit = if (nutritionUnit.contains("100ml", ignoreCase = true)) "ml" else "g"
        val servingGrams = product["serving_quantity"]?.jsonPrimitive?.doubleOrNull?.takeIf { it in 5.0..1000.0 } ?: 100.0

        val nutrientPairs = mutableListOf<FoodNutrientEntity>()
        fun addIfPresent(offKey: String, codeKey: String, multiplier: Double = 1.0) {
            val raw = nutriments[offKey]?.jsonPrimitive?.doubleOrNull ?: return
            if (raw < 0.0) return
            val value = raw * multiplier
            nutrientPairs.add(
                FoodNutrientEntity(
                    foodId = 0L,
                    nutrientCode = codeKey,
                    amountPer100g = value,
                    status = if (value == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN
                )
            )
        }

        addIfPresent("fiber_100g", "fiber")
        addIfPresent("sugars_100g", "sugar")
        addIfPresent("saturated-fat_100g", "sat_fat")
        addIfPresent("monounsaturated-fat_100g", "mono_fat")
        addIfPresent("polyunsaturated-fat_100g", "poly_fat")
        addIfPresent("trans-fat_100g", "trans_fat")
        addIfPresent("omega-3-fat_100g", "omega_3")
        addIfPresent("omega-6-fat_100g", "omega_6")
        addIfPresent("cholesterol_100g", "cholesterol", 1000.0)
        addIfPresent("salt_100g", "salt", 1.0)
        addIfPresent("sodium_100g", "sodium", 1000.0)
        addIfPresent("potassium_100g", "potassium", 1000.0)
        addIfPresent("vitamin-a_100g", "vit_a", 1_000_000.0)
        addIfPresent("vitamin-c_100g", "vit_c", 1000.0)
        addIfPresent("vitamin-d_100g", "vit_d", 1_000_000.0)
        addIfPresent("vitamin-e_100g", "vit_e", 1000.0)
        addIfPresent("vitamin-k_100g", "vit_k", 1_000_000.0)
        addIfPresent("vitamin-b1_100g", "vit_b1", 1000.0)
        addIfPresent("vitamin-b2_100g", "vit_b2", 1000.0)
        addIfPresent("vitamin-pp_100g", "vit_b3", 1000.0)
        addIfPresent("vitamin-b6_100g", "vit_b6", 1000.0)
        addIfPresent("vitamin-b9_100g", "vit_b9", 1_000_000.0)
        addIfPresent("vitamin-b12_100g", "vit_b12", 1_000_000.0)
        addIfPresent("calcium_100g", "calcium", 1000.0)
        addIfPresent("magnesium_100g", "magnesium", 1000.0)
        addIfPresent("iron_100g", "iron", 1000.0)
        addIfPresent("zinc_100g", "zinc", 1000.0)
        addIfPresent("phosphorus_100g", "phosphorus", 1000.0)
        addIfPresent("iodine_100g", "iodine", 1_000_000.0)
        addIfPresent("selenium_100g", "selenium", 1_000_000.0)

        val food = FoodEntity(
            nameRu = nameRu,
            nameEn = nameEn,
            brandName = brand,
            category = "Open Food Facts",
            caloriesPer100g = kcal.coerceAtLeast(0.0),
            proteinPer100g = protein,
            fatPer100g = fat,
            carbsPer100g = carbs,
            defaultServingGrams = servingGrams,
            defaultUnit = unit,
            isAlreadyCooked = true,
            source = FoodSource.OPEN_FOOD_FACTS,
            sourceReference = "Open Food Facts RU (ODbL)",
            completenessScore = completeness,
            confidenceScore = 0.80f
        )

        return RemoteFoodResult(food = food, barcode = code, nutrients = nutrientPairs)
    }

    companion object {
        private const val HOST_RU = "ru.openfoodfacts.org"
        private const val HOST_WORLD = "world.openfoodfacts.org"
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private const val USER_AGENT = "GrammAndroid/0.1.0-beta.2 (https://github.com/venogramm/gramm; nutrition-tracker)"
        private const val PRODUCT_FIELDS =
            "code,product_name,product_name_ru,product_name_en,brands,nutriments,completeness,nutrition_data_per,serving_quantity,countries_tags"
    }
}
