package com.gramm.app.domain.calculator

import com.gramm.app.domain.model.NutrientCategory
import com.gramm.app.domain.model.NutrientValueStatus

data class NutrientDefinition(
    val code: String,
    val nameEn: String,
    val nameRu: String,
    val unit: String,
    val category: NutrientCategory,
    val dailyReference: Double,
    val referenceSource: String
)

data class LoggedItemNutrientInput(
    val effectiveGrams: Double,
    val nutrientsPer100g: Map<String, NutrientSnapshot>
)

data class DailyNutrientSummary(
    val definition: NutrientDefinition,
    val totalAmount: Double?,
    val status: NutrientValueStatus,
    val percentOfTarget: Double?,
    val itemsWithDataCount: Int,
    val totalItemsCount: Int
)

/**
 * Evidence-based biochemical intake aggregator.
 * Explicitly separates KNOWN, ZERO, and UNKNOWN values so missing food card data
 * is never silently reported as 0.
 * Automatically resolves Salt (g) <-> Sodium (mg) equivalence per logged item without double-counting.
 */
object BiochemicalAnalyzer {

    fun analyze(
        definitions: List<NutrientDefinition>,
        loggedItems: List<LoggedItemNutrientInput>,
        customSaltGoalGrams: Double? = null
    ): List<DailyNutrientSummary> {
        val totalItems = loggedItems.size

        // Normalize each item's salt/sodium pair without mutating original maps
        val resolvedItems = loggedItems.map { item ->
            val (saltSnap, sodiumSnap) = SaltSodiumConverter.resolvePair(
                salt = item.nutrientsPer100g["salt"],
                sodium = item.nutrientsPer100g["sodium"]
            )
            val merged = item.nutrientsPer100g.toMutableMap()
            merged["salt"] = saltSnap
            merged["sodium"] = sodiumSnap
            item.copy(nutrientsPer100g = merged)
        }

        return definitions.map { rawDef ->
            val def = when {
                rawDef.code == "salt" && customSaltGoalGrams != null && customSaltGoalGrams > 0.0 ->
                    rawDef.copy(dailyReference = customSaltGoalGrams)
                rawDef.code == "sodium" && customSaltGoalGrams != null && customSaltGoalGrams > 0.0 ->
                    rawDef.copy(dailyReference = SaltSodiumConverter.sodiumMgFromSaltGrams(customSaltGoalGrams))
                else -> rawDef
            }

            var sum = 0.0
            var knownCount = 0
            var verifiedZeroCount = 0

            for (item in resolvedItems) {
                val snap = item.nutrientsPer100g[def.code]
                when (snap?.status) {
                    NutrientValueStatus.KNOWN -> {
                        val value = (snap.amount ?: 0.0) * (item.effectiveGrams / 100.0)
                        sum += value
                        knownCount++
                    }
                    NutrientValueStatus.ZERO -> {
                        verifiedZeroCount++
                    }
                    else -> Unit
                }
            }

            val dataCount = knownCount + verifiedZeroCount
            val status = when {
                knownCount > 0 -> NutrientValueStatus.KNOWN
                totalItems > 0 && verifiedZeroCount == totalItems -> NutrientValueStatus.ZERO
                else -> NutrientValueStatus.UNKNOWN
            }

            val amount = if (status == NutrientValueStatus.UNKNOWN) null else sum
            val percent = if (amount != null && def.dailyReference > 0.0) {
                (amount / def.dailyReference) * 100.0
            } else {
                null
            }

            DailyNutrientSummary(
                definition = def,
                totalAmount = amount,
                status = status,
                percentOfTarget = percent,
                itemsWithDataCount = dataCount,
                totalItemsCount = totalItems
            )
        }
    }
}
