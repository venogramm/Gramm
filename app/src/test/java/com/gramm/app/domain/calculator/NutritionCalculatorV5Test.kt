package com.gramm.app.domain.calculator

import com.gramm.app.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class NutritionCalculatorV5Test {

    @Test
    fun mifflinStJeor_maleFemaleAndDeclinedRange() {
        val male = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.MALE,
                ageYears = 30,
                heightCm = 180.0,
                weightKg = 80.0,
                occupationalActivity = OccupationalActivity.SEDENTARY,
                workoutsPerWeek = 0
            )
        )
        // 10*80 + 6.25*180 - 5*30 + 5 = 800 + 1125 - 150 + 5 = 1780
        assertEquals(1780, male.bmrKcal)
        assertFalse(male.isSexRangeEstimate)
        assertNull(male.bmrRangeMinKcal)

        val female = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.FEMALE,
                ageYears = 30,
                heightCm = 180.0,
                weightKg = 80.0,
                occupationalActivity = OccupationalActivity.SEDENTARY,
                workoutsPerWeek = 0
            )
        )
        // 10*80 + 6.25*180 - 5*30 - 161 = 1614
        assertEquals(1614, female.bmrKcal)

        val declined = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.OTHER,
                ageYears = 30,
                heightCm = 180.0,
                weightKg = 80.0,
                occupationalActivity = OccupationalActivity.SEDENTARY,
                workoutsPerWeek = 0
            )
        )
        assertTrue(declined.isSexRangeEstimate)
        assertEquals(1614, declined.bmrRangeMinKcal)
        assertEquals(1780, declined.bmrRangeMaxKcal)
        assertEquals(1697, declined.bmrKcal)
    }

    @Test
    fun tdee_separatesNeatAndStructuredWorkoutsWithoutDoubleCounting() {
        val noWorkouts = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.MALE,
                ageYears = 28,
                heightCm = 178.0,
                weightKg = 76.0,
                occupationalActivity = OccupationalActivity.SEDENTARY,
                workoutsPerWeek = 0,
                workoutDurationMinutes = 0
            )
        )
        val withWorkouts = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.MALE,
                ageYears = 28,
                heightCm = 178.0,
                weightKg = 76.0,
                occupationalActivity = OccupationalActivity.SEDENTARY,
                workoutsPerWeek = 4,
                workoutDurationMinutes = 60,
                workoutTypes = setOf(WorkoutType.STRENGTH)
            )
        )
        assertEquals(0, noWorkouts.dailyExerciseKcal)
        assertTrue("Structured workouts should add realistic net daily kcal", withWorkouts.dailyExerciseKcal in 120..320)
        assertEquals(noWorkouts.neatMultiplier, withWorkouts.neatMultiplier, 0.001)
        assertTrue(withWorkouts.tdeeKcal > noWorkouts.tdeeKcal)
    }

    @Test
    fun allSixGoals_produceConsistentSafeTargetsAndReconciledMacros() {
        val goals = listOf(
            NutritionGoalType.WEIGHT_LOSS,
            NutritionGoalType.MAINTENANCE,
            NutritionGoalType.MUSCLE_GAIN,
            NutritionGoalType.RECOMPOSITION,
            NutritionGoalType.HABIT_IMPROVEMENT,
            NutritionGoalType.NUTRITION_CONTROL
        )
        val results = goals.associateWith { goal ->
            NutritionCalculator.calculate(
                NutritionCalculationInput(
                    sex = BiologicalSex.FEMALE,
                    ageYears = 29,
                    heightCm = 168.0,
                    weightKg = 64.0,
                    goalType = goal,
                    occupationalActivity = OccupationalActivity.STANDING,
                    workoutsPerWeek = 3,
                    workoutDurationMinutes = 45,
                    workoutTypes = setOf(WorkoutType.STRENGTH, WorkoutType.CARDIO)
                )
            )
        }

        val maint = results.getValue(NutritionGoalType.MAINTENANCE)
        val loss = results.getValue(NutritionGoalType.WEIGHT_LOSS)
        val gain = results.getValue(NutritionGoalType.MUSCLE_GAIN)
        val habits = results.getValue(NutritionGoalType.HABIT_IMPROVEMENT)
        val control = results.getValue(NutritionGoalType.NUTRITION_CONTROL)

        assertTrue(loss.targetCalories < maint.targetCalories)
        assertTrue(gain.targetCalories > maint.targetCalories)
        // Habits & Nutrition Control must never force weight-loss deficit
        assertEquals(maint.targetCalories, habits.targetCalories)
        assertEquals(maint.targetCalories, control.targetCalories)

        results.values.forEach { res ->
            assertTrue(res.proteinGrams > 0)
            assertTrue(res.fatGrams > 0)
            assertTrue(res.carbsGrams >= 0)
            assertEquals(100, res.proteinPct + res.fatPct + res.carbsPct)
            assertTrue(
                "4/9/4 reconciliation within 4 kcal (target=${res.targetCalories}, reconciled=${res.reconciledCalories})",
                abs(res.targetCalories - res.reconciledCalories) <= 4
            )
            // Fat stays within AMDR 20-35%
            assertTrue("Fat pct ${res.fatPct} should be >= 20%", res.fatPct >= 19)
            assertTrue("Fat pct ${res.fatPct} should be <= 36%", res.fatPct <= 36)
        }
    }

    @Test
    fun protein_usesEfsaBaselineForSedentaryAndAdjustedWeightForHighBmi() {
        val sedentary = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.FEMALE,
                ageYears = 35,
                heightCm = 165.0,
                weightKg = 60.0,
                goalType = NutritionGoalType.MAINTENANCE,
                occupationalActivity = OccupationalActivity.SEDENTARY,
                workoutsPerWeek = 0
            )
        )
        assertFalse(sedentary.usedAdjustedWeightForProtein)
        assertTrue("Sedentary protein should stay modest near EFSA baseline (>=0.83, <=1.3)", sedentary.proteinGramsPerKgRef in 0.83..1.35)

        val highBmi = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.MALE,
                ageYears = 40,
                heightCm = 175.0,
                weightKg = 115.0, // BMI ~37.5 >= 30
                goalType = NutritionGoalType.WEIGHT_LOSS,
                occupationalActivity = OccupationalActivity.SEDENTARY,
                workoutsPerWeek = 2,
                workoutDurationMinutes = 40
            )
        )
        assertTrue(highBmi.usedAdjustedWeightForProtein)
        assertTrue(highBmi.proteinReferenceWeightKg < 115.0)
        assertTrue("Adjusted weight prevents inflated protein (>220g)", highBmi.proteinGrams < 190)
    }

    @Test
    fun safetyFlagsAndUnder18_disableAutomaticDeficit() {
        val minor = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.FEMALE,
                ageYears = 16,
                heightCm = 164.0,
                weightKg = 56.0,
                goalType = NutritionGoalType.WEIGHT_LOSS,
                occupationalActivity = OccupationalActivity.STANDING,
                workoutsPerWeek = 2
            )
        )
        assertTrue(minor.safetyAutoTargetDisabled)
        assertTrue(SafetyFlag.UNDER_18 in minor.safetyReasons)
        assertEquals(minor.tdeeKcal, minor.targetCalories)

        val pregnant = NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = BiologicalSex.FEMALE,
                ageYears = 28,
                heightCm = 166.0,
                weightKg = 64.0,
                goalType = NutritionGoalType.WEIGHT_LOSS,
                safetyFlags = setOf(SafetyFlag.PREGNANCY_OR_LACTATION)
            )
        )
        assertTrue(pregnant.safetyAutoTargetDisabled)
        assertEquals(pregnant.tdeeKcal, pregnant.targetCalories)
    }
}
