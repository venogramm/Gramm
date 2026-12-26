package com.gramm.app.domain.calculator

import com.gramm.app.domain.model.NutrientValueStatus
import com.gramm.app.domain.model.PreparationState

data class MacroSnapshot(
    val calories: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double
)

data class NutrientSnapshot(
    val nutrientCode: String,
    val amount: Double?,
    val status: NutrientValueStatus
)

data class RecipeIngredientInput(
    val foodId: Long,
    val rawGrams: Double,
    val caloriesPer100g: Double,
    val proteinPer100g: Double,
    val fatPer100g: Double,
    val carbsPer100g: Double,
    val nutrientsPer100g: Map<String, NutrientSnapshot> = emptyMap(),
    val alreadyCooked: Boolean = false
)

data class RecipeCalculationResult(
    val totalRawGrams: Double,
    val finalCookedGrams: Double,
    val yieldFactor: Double,
    val servings: Int,
    val totalMacros: MacroSnapshot,
    val per100gCooked: MacroSnapshot,
    val perServing: MacroSnapshot,
    val per100gNutrients: Map<String, NutrientSnapshot>,
    val perServingNutrients: Map<String, NutrientSnapshot>
)

/**
 * Handles raw-to-cooked weight conversions and recipe nutrition without double-counting moisture loss/gain.
 *
 * Principle:
 * If a food card is stored per 100g RAW, and the user weighs [loggedGrams] of COOKED food
 * with [yieldFactor] = (cooked_weight / raw_weight), then the equivalent raw weight is:
 *   rawEquivalentGrams = loggedGrams / yieldFactor
 *
 * Example 1 (Buckwheat): 100g dry -> 250g boiled => yieldFactor = 2.5.
 * User logs 250g boiled => rawEquivalentGrams = 250 / 2.5 = 100g dry => exact dry macros!
 *
 * Example 2 (Chicken breast): 100g raw -> 75g baked => yieldFactor = 0.75.
 * User logs 150g baked => rawEquivalentGrams = 150 / 0.75 = 200g raw => exact raw macros!
 *
 * If [foodCardIsAlreadyCooked] is true or [preparationState] == RAW, no yield division is applied
 * (preventing double-counting).
 */
object CookingWeightCalculator {

    fun rawEquivalentGrams(
        loggedGrams: Double,
        preparationState: PreparationState,
        yieldFactor: Double,
        foodCardIsAlreadyCooked: Boolean = false
    ): Double {
        val safeGrams = loggedGrams.coerceAtLeast(0.0)
        if (foodCardIsAlreadyCooked || preparationState == PreparationState.RAW) {
            return safeGrams
        }
        val safeYield = yieldFactor.coerceIn(0.2, 5.0)
        return safeGrams / safeYield
    }

    fun calculateEntryMacros(
        loggedGrams: Double,
        caloriesPer100g: Double,
        proteinPer100g: Double,
        fatPer100g: Double,
        carbsPer100g: Double,
        preparationState: PreparationState = PreparationState.RAW,
        yieldFactor: Double = 1.0,
        foodCardIsAlreadyCooked: Boolean = false
    ): MacroSnapshot {
        val effectiveGrams = rawEquivalentGrams(
            loggedGrams = loggedGrams,
            preparationState = preparationState,
            yieldFactor = yieldFactor,
            foodCardIsAlreadyCooked = foodCardIsAlreadyCooked
        )
        val scale = effectiveGrams / 100.0
        return MacroSnapshot(
            calories = caloriesPer100g * scale,
            protein = proteinPer100g * scale,
            fat = fatPer100g * scale,
            carbs = carbsPer100g * scale
        )
    }

    fun calculateRecipe(
        ingredients: List<RecipeIngredientInput>,
        finalCookedGramsInput: Double?,
        servings: Int
    ): RecipeCalculationResult {
        val safeServings = servings.coerceAtLeast(1)
        val totalRaw = ingredients.sumOf { it.rawGrams.coerceAtLeast(0.0) }
        val finalCooked = (finalCookedGramsInput?.takeIf { it > 0.0 } ?: totalRaw).coerceAtLeast(1.0)
        val yieldFactor = if (totalRaw > 0.0) finalCooked / totalRaw else 1.0

        var totalKcal = 0.0
        var totalProtein = 0.0
        var totalFat = 0.0
        var totalCarbs = 0.0

        val allNutrientCodes = ingredients.flatMap { it.nutrientsPer100g.keys }.toSet()
        val nutrientSums = mutableMapOf<String, Double>()
        val nutrientKnownCounts = mutableMapOf<String, Int>()
        val nutrientZeroCounts = mutableMapOf<String, Int>()

        for (ing in ingredients) {
            val scale = ing.rawGrams.coerceAtLeast(0.0) / 100.0
            totalKcal += ing.caloriesPer100g * scale
            totalProtein += ing.proteinPer100g * scale
            totalFat += ing.fatPer100g * scale
            totalCarbs += ing.carbsPer100g * scale

            for (code in allNutrientCodes) {
                val snap = ing.nutrientsPer100g[code]
                when (snap?.status) {
                    NutrientValueStatus.KNOWN -> {
                        nutrientSums[code] = (nutrientSums[code] ?: 0.0) + (snap.amount ?: 0.0) * scale
                        nutrientKnownCounts[code] = (nutrientKnownCounts[code] ?: 0) + 1
                    }
                    NutrientValueStatus.ZERO -> {
                        nutrientZeroCounts[code] = (nutrientZeroCounts[code] ?: 0) + 1
                    }
                    else -> Unit
                }
            }
        }

        val per100Scale = 100.0 / finalCooked
        val perServingScale = 1.0 / safeServings

        val per100Nutrients = mutableMapOf<String, NutrientSnapshot>()
        val perServingNutrients = mutableMapOf<String, NutrientSnapshot>()

        for (code in allNutrientCodes) {
            val knownCount = nutrientKnownCounts[code] ?: 0
            val zeroCount = nutrientZeroCounts[code] ?: 0
            val totalVal = nutrientSums[code] ?: 0.0

            val status = when {
                knownCount > 0 -> NutrientValueStatus.KNOWN
                zeroCount == ingredients.size && ingredients.isNotEmpty() -> NutrientValueStatus.ZERO
                else -> NutrientValueStatus.UNKNOWN
            }

            per100Nutrients[code] = NutrientSnapshot(
                nutrientCode = code,
                amount = if (status == NutrientValueStatus.UNKNOWN) null else totalVal * per100Scale,
                status = status
            )
            perServingNutrients[code] = NutrientSnapshot(
                nutrientCode = code,
                amount = if (status == NutrientValueStatus.UNKNOWN) null else totalVal * perServingScale,
                status = status
            )
        }

        return RecipeCalculationResult(
            totalRawGrams = totalRaw,
            finalCookedGrams = finalCooked,
            yieldFactor = yieldFactor,
            servings = safeServings,
            totalMacros = MacroSnapshot(totalKcal, totalProtein, totalFat, totalCarbs),
            per100gCooked = MacroSnapshot(
                calories = totalKcal * per100Scale,
                protein = totalProtein * per100Scale,
                fat = totalFat * per100Scale,
                carbs = totalCarbs * per100Scale
            ),
            perServing = MacroSnapshot(
                calories = totalKcal * perServingScale,
                protein = totalProtein * perServingScale,
                fat = totalFat * perServingScale,
                carbs = totalCarbs * perServingScale
            ),
            per100gNutrients = per100Nutrients,
            perServingNutrients = perServingNutrients
        )
    }
}
