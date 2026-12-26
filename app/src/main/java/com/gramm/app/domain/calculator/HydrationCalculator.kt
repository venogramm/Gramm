package com.gramm.app.domain.calculator

import com.gramm.app.domain.model.ActivityLevel
import com.gramm.app.domain.model.BeverageType
import com.gramm.app.domain.model.BiologicalSex
import com.gramm.app.domain.model.FluidUnit
import java.util.Locale
import kotlin.math.roundToInt

data class HydrationLogItem(
    val volumeMl: Int,
    val beverageType: BeverageType,
    val customCoefficient: Double? = null,
    val calories: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0
)

data class HydrationSummary(
    val totalFluidMl: Int,
    val effectiveWaterMl: Int,
    val waterOnlyMl: Int,
    val otherDrinksMl: Int,
    val beverageCalories: Double,
    val beverageProtein: Double,
    val beverageFat: Double,
    val beverageCarbs: Double,
    val goalMl: Int,
    val progressRatio: Float
)

data class DrinkMacroTotals(
    val calories: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double
)

data class IndividualFluidGoalResult(
    val goalMl: Int,
    val baseMl: Int,
    val activityBonusMl: Int,
    val ageAdjustmentMl: Int,
    val usedFallback: Boolean
)

object HydrationCalculator {

    const val DEFAULT_FALLBACK_GOAL_ML = 2000
    const val MIN_GOAL_ML = 1200
    const val MAX_GOAL_ML = 4500

    /**
     * Transparent, non-medical individual fluid goal estimator using onboarding profile inputs.
     * - Base: 30 ml per kg of body weight (or 2000 ml fallback if weight is missing/invalid)
     * - Activity adjustment: +0 / +150 / +300 / +500 / +750 ml based on activity level
     * - Mild age adjustment: -100 ml for age >= 60 (still safely clamped)
     * Rounded to nearest 50 ml. Users can always override manually.
     */
    fun calculateIndividualGoal(
        weightKg: Double?,
        ageYears: Int?,
        heightCm: Double?,
        activityLevel: ActivityLevel,
        sex: BiologicalSex = BiologicalSex.OTHER
    ): IndividualFluidGoalResult {
        val validWeight = weightKg?.takeIf { it in 30.0..250.0 }
        val usedFallback = validWeight == null
        val baseMl = if (validWeight != null) {
            (validWeight * 30.0).roundToInt()
        } else {
            DEFAULT_FALLBACK_GOAL_ML
        }
        val activityBonusMl = when (activityLevel) {
            ActivityLevel.SEDENTARY -> 0
            ActivityLevel.LIGHT -> 150
            ActivityLevel.MODERATE -> 300
            ActivityLevel.VERY_ACTIVE -> 500
            ActivityLevel.ATHLETE -> 750
        }
        val ageAdj = if (ageYears != null && ageYears >= 60) -100 else 0
        val raw = baseMl + activityBonusMl + ageAdj
        val rounded = ((raw / 50.0).roundToInt() * 50).coerceIn(MIN_GOAL_ML, MAX_GOAL_ML)
        return IndividualFluidGoalResult(
            goalMl = rounded,
            baseMl = baseMl,
            activityBonusMl = activityBonusMl,
            ageAdjustmentMl = ageAdj,
            usedFallback = usedFallback
        )
    }

    fun effectiveWaterForItem(item: HydrationLogItem): Int {
        val coef = (item.customCoefficient ?: item.beverageType.hydrationCoefficient)
            .coerceIn(0.0, 1.2)
        return (item.volumeMl.coerceAtLeast(0) * coef).roundToInt()
    }

    fun calculateDrinkMacros(
        volumeMl: Int,
        kcalPer100Ml: Double,
        proteinPer100Ml: Double,
        fatPer100Ml: Double,
        carbsPer100Ml: Double
    ): DrinkMacroTotals {
        val scale = volumeMl.coerceAtLeast(0) / 100.0
        return DrinkMacroTotals(
            calories = (kcalPer100Ml.coerceAtLeast(0.0) * scale),
            protein = (proteinPer100Ml.coerceAtLeast(0.0) * scale),
            fat = (fatPer100Ml.coerceAtLeast(0.0) * scale),
            carbs = (carbsPer100Ml.coerceAtLeast(0.0) * scale)
        )
    }

    fun summarize(items: List<HydrationLogItem>, goalMl: Int): HydrationSummary {
        val safeGoal = goalMl.coerceAtLeast(500)
        val totalFluid = items.sumOf { it.volumeMl.coerceAtLeast(0) }
        val effectiveWater = items.sumOf { effectiveWaterForItem(it) }
        val waterOnly = items.filter { it.beverageType.isPureWater }.sumOf { it.volumeMl.coerceAtLeast(0) }
        val otherDrinks = (totalFluid - waterOnly).coerceAtLeast(0)
        val bevKcal = items.sumOf { it.calories.coerceAtLeast(0.0) }
        val bevP = items.sumOf { it.protein.coerceAtLeast(0.0) }
        val bevF = items.sumOf { it.fat.coerceAtLeast(0.0) }
        val bevC = items.sumOf { it.carbs.coerceAtLeast(0.0) }
        val progress = (effectiveWater.toFloat() / safeGoal.toFloat()).coerceIn(0f, 2f)
        return HydrationSummary(
            totalFluidMl = totalFluid,
            effectiveWaterMl = effectiveWater,
            waterOnlyMl = waterOnly,
            otherDrinksMl = otherDrinks,
            beverageCalories = bevKcal,
            beverageProtein = bevP,
            beverageFat = bevF,
            beverageCarbs = bevC,
            goalMl = safeGoal,
            progressRatio = progress
        )
    }

    fun formatVolume(ml: Int, unit: FluidUnit, mlLabel: String, lLabel: String, ozLabel: String): String {
        return when (unit) {
            FluidUnit.ML -> "$ml $mlLabel"
            FluidUnit.LITERS -> "${String.format(Locale.US, "%.2f", ml / 1000.0)} $lLabel"
            FluidUnit.FL_OZ -> "${String.format(Locale.US, "%.1f", ml / 29.5735)} $ozLabel"
        }
    }
}
