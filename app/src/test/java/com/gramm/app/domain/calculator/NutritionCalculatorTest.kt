package com.gramm.app.domain.calculator

import com.gramm.app.domain.model.ActivityLevel
import com.gramm.app.domain.model.BiologicalSex
import com.gramm.app.domain.model.NutritionGoalType
import org.junit.Assert.*
import org.junit.Test

class NutritionCalculatorTest {

    @Test
    fun mifflinStJeorBmr_male_isAccurate() {
        // 10*80 + 6.25*180 - 5*30 + 5 = 800 + 1125 - 150 + 5 = 1780
        val bmr = NutritionCalculator.calculateBmr(BiologicalSex.MALE, 30, 180.0, 80.0)
        assertEquals(1780.0, bmr, 0.01)
    }

    @Test
    fun mifflinStJeorBmr_female_isAccurate() {
        // 10*60 + 6.25*165 - 5*25 - 161 = 600 + 1031.25 - 125 - 161 = 1345.25
        val bmr = NutritionCalculator.calculateBmr(BiologicalSex.FEMALE, 25, 165.0, 60.0)
        assertEquals(1345.25, bmr, 0.01)
    }

    @Test
    fun weightLossGoal_reducesTdeeAndRespectsSafetyFloor() {
        val result = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.FEMALE,
                ageYears = 30,
                heightCm = 160.0,
                weightKg = 52.0,
                activityLevel = ActivityLevel.SEDENTARY,
                goalType = NutritionGoalType.WEIGHT_LOSS
            )
        )
        assertTrue(result.targetCalories >= NutritionCalculator.MIN_SAFE_CALORIES_FEMALE)
        assertTrue(result.proteinGrams > 0 && result.fatGrams > 0 && result.carbsGrams > 0)
        assertTrue(result.formulaSummary.contains("Mifflin–St Jeor"))
    }

    @Test
    fun muscleGainGoal_exceedsTdee() {
        val result = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.MALE,
                ageYears = 26,
                heightCm = 182.0,
                weightKg = 78.0,
                activityLevel = ActivityLevel.MODERATE,
                goalType = NutritionGoalType.MUSCLE_GAIN
            )
        )
        assertTrue(result.targetCalories > result.tdeeKcal)
        assertFalse(result.safetyWarningRequired)
    }

    @Test
    fun medicalRestriction_triggersSafetyWarning() {
        val result = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.MALE,
                ageYears = 35,
                heightCm = 178.0,
                weightKg = 82.0,
                activityLevel = ActivityLevel.MODERATE,
                goalType = NutritionGoalType.MAINTENANCE,
                hasMedicalRestrictions = true
            )
        )
        assertTrue(result.safetyWarningRequired)
    }

    @Test
    fun customMacroPercentages_areAppliedExactly() {
        val result = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.MALE,
                ageYears = 30,
                heightCm = 180.0,
                weightKg = 80.0,
                activityLevel = ActivityLevel.MODERATE,
                goalType = NutritionGoalType.CUSTOM,
                customCalories = 2000,
                customProteinPct = 30,
                customFatPct = 25,
                customCarbsPct = 45
            )
        )
        assertEquals(2000, result.targetCalories)
        assertEquals(150, result.proteinGrams) // 600 / 4
        assertEquals(56, result.fatGrams)      // 500 / 9 ≈ 55.5 -> 56
        assertEquals(225, result.carbsGrams)   // 900 / 4
    }
}
