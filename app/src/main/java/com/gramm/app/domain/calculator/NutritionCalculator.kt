package com.gramm.app.domain.calculator

import com.gramm.app.domain.model.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class NutritionCalculationInput(
    val sex: BiologicalSex,
    val ageYears: Int,
    val heightCm: Double,
    val weightKg: Double,
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    val goalType: NutritionGoalType = NutritionGoalType.MAINTENANCE,
    val manualActivityMultiplier: Double? = null,
    val occupationalActivity: OccupationalActivity? = null,
    val avgDailySteps: Int? = null,
    val workoutsPerWeek: Int? = null,
    val workoutDurationMinutes: Int? = null,
    val workoutTypes: Set<WorkoutType> = emptySet(),
    val dietPreference: DietPreference = DietPreference.BALANCED,
    val macroPreference: MacroPreference = MacroPreference.BALANCED,
    val safetyFlags: Set<SafetyFlag> = emptySet(),
    val customCalories: Int? = null,
    val customProteinPct: Int? = null,
    val customFatPct: Int? = null,
    val customCarbsPct: Int? = null,
    val hasMedicalRestrictions: Boolean = false
)

data class NutritionCalculationResult(
    val bmrKcal: Int,
    val bmrRangeMinKcal: Int?,
    val bmrRangeMaxKcal: Int?,
    val isSexRangeEstimate: Boolean,
    val neatMultiplier: Double,
    val dailyExerciseKcal: Int,
    val stepsAdjustmentKcal: Int,
    val tdeeKcal: Int,
    val targetCalories: Int,
    val proteinGrams: Int,
    val fatGrams: Int,
    val carbsGrams: Int,
    val proteinPct: Int,
    val fatPct: Int,
    val carbsPct: Int,
    val reconciledCalories: Int,
    val fiberGrams: Int,
    val waterGoalMl: Int,
    val bmi: Double,
    val proteinReferenceWeightKg: Double,
    val usedAdjustedWeightForProtein: Boolean,
    val proteinGramsPerKgRef: Double,
    val safetyAutoTargetDisabled: Boolean,
    val safetyReasons: List<SafetyFlag>,
    val warnings: List<String>,
    val formulaSummary: String
) {
    val safetyWarningRequired: Boolean
        get() = safetyAutoTargetDisabled || warnings.isNotEmpty()
}

/**
 * Evidence-based nutrition and energy expenditure calculator for Gramm 5.0:
 * - BMR: Mifflin–St Jeor (1990). When biological sex is declined (OTHER), computes both
 *   male and female formula bounds and displays a transparent range + midpoint.
 * - TDEE: Non-double-counted model separating daily occupational NEAT from structured
 *   exercise expenditure (using net MET = grossMET - 1.0 resting MET) and optional steps calibration.
 * - Protein: EFSA population baseline (0.83 g/kg/day) vs ISSN active/training range (1.4–2.0 g/kg/day),
 *   with adjusted body weight for BMI >= 30.0.
 * - Fat & Carbs: NASEM AMDR (Fat 20–35%, Carbs 45–65%) adapted to training load and diet preference,
 *   mathematically reconciled with 4/9/4 kcal/g factors and zero negative values.
 * - Safety: Disables automatic calorie restriction targets for minors (<18), pregnancy/lactation,
 *   therapeutic diets, or conditions where restriction may be unsafe.
 */
object NutritionCalculator {

    private const val MIN_ADULT_AGE = 18
    private const val MAX_AGE = 100
    const val MIN_SAFE_CALORIES_FEMALE = 1200
    const val MIN_SAFE_CALORIES_MALE = 1500
    private const val SAFE_MIN_KCAL_FEMALE = MIN_SAFE_CALORIES_FEMALE
    private const val SAFE_MIN_KCAL_MALE = MIN_SAFE_CALORIES_MALE
    private const val SAFE_MIN_KCAL_OTHER = 1350

    fun calculateBmr(
        sex: BiologicalSex,
        ageYears: Int,
        heightCm: Double,
        weightKg: Double
    ): Double {
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * ageYears
        return when (sex) {
            BiologicalSex.MALE -> base + 5.0
            BiologicalSex.FEMALE -> base - 161.0
            BiologicalSex.OTHER -> base - 78.0
        }
    }

    fun calculate(input: NutritionCalculationInput): NutritionCalculationResult {
        val safeAge = input.ageYears.coerceIn(10, MAX_AGE)
        val safeHeight = input.heightCm.coerceIn(120.0, 230.0)
        val safeWeight = input.weightKg.coerceIn(30.0, 260.0)
        val heightM = safeHeight / 100.0
        val bmi = safeWeight / (heightM * heightM)

        // 1. Safety screening
        val activeSafetyFlags = linkedSetOf<SafetyFlag>()
        activeSafetyFlags.addAll(input.safetyFlags)
        if (safeAge < MIN_ADULT_AGE) {
            activeSafetyFlags.add(SafetyFlag.UNDER_18)
        }
        if (input.hasMedicalRestrictions && activeSafetyFlags.isEmpty()) {
            activeSafetyFlags.add(SafetyFlag.THERAPEUTIC_DIET)
        }
        val safetyDisabled = activeSafetyFlags.isNotEmpty()

        // 2. BMR via Mifflin–St Jeor (1990)
        val baseBmr = 10.0 * safeWeight + 6.25 * safeHeight - 5.0 * safeAge
        val bmrMale = (baseBmr + 5.0).roundToInt().coerceAtLeast(800)
        val bmrFemale = (baseBmr - 161.0).roundToInt().coerceAtLeast(800)
        val isSexRange = input.sex == BiologicalSex.OTHER
        val bmr = when (input.sex) {
            BiologicalSex.MALE -> bmrMale
            BiologicalSex.FEMALE -> bmrFemale
            BiologicalSex.OTHER -> ((bmrMale + bmrFemale) / 2.0).roundToInt()
        }
        val bmrMin = if (isSexRange) bmrFemale else null
        val bmrMax = if (isSexRange) bmrMale else null

        // 3. TDEE without double-counting NEAT + structured exercise
        val neatMultiplier: Double
        val dailyExerciseKcal: Int
        val stepsAdjustmentKcal: Int
        val tdeeRaw: Double

        if (input.manualActivityMultiplier != null) {
            neatMultiplier = input.manualActivityMultiplier.coerceIn(1.15, 2.3)
            dailyExerciseKcal = 0
            stepsAdjustmentKcal = 0
            tdeeRaw = bmr * neatMultiplier
        } else if (input.occupationalActivity != null || input.workoutsPerWeek != null) {
            val occ = input.occupationalActivity ?: OccupationalActivity.SEDENTARY
            neatMultiplier = occ.neatMultiplier

            // Optional steps calibration relative to occupational baseline (prevents double-counting)
            stepsAdjustmentKcal = if (input.avgDailySteps != null && input.avgDailySteps > 0) {
                val deltaSteps = (input.avgDailySteps.coerceIn(1000, 30000) - occ.baselineSteps)
                // ~0.038 kcal/kg per 1000 steps delta, bounded to avoid distorting TDEE
                val deltaKcal = (deltaSteps / 1000.0) * (0.038 * safeWeight)
                deltaKcal.roundToInt().coerceIn(-180, 320)
            } else {
                0
            }

            // Structured exercise expenditure using NET MET (grossMET - 1.0 resting MET)
            val freq = (input.workoutsPerWeek ?: 0).coerceIn(0, 14)
            val durMin = (input.workoutDurationMinutes ?: 0).coerceIn(0, 240)
            val avgGrossMet = if (input.workoutTypes.isNotEmpty()) {
                input.workoutTypes.map { it.grossMet }.average()
            } else {
                WorkoutType.MIXED.grossMet
            }
            val netMet = (avgGrossMet - 1.0).coerceAtLeast(1.5)
            val avgDailyMinutes = (freq * durMin) / 7.0
            // Standard ACSM MET energy equation: kcal/min = MET * 3.5 * weightKg / 200
            dailyExerciseKcal = (avgDailyMinutes * (netMet * 3.5 * safeWeight / 200.0))
                .roundToInt()
                .coerceIn(0, 1200)

            tdeeRaw = (bmr * neatMultiplier) + dailyExerciseKcal + stepsAdjustmentKcal
        } else {
            // Backward-compatible legacy ActivityLevel path
            neatMultiplier = input.activityLevel.factor
            dailyExerciseKcal = 0
            stepsAdjustmentKcal = 0
            tdeeRaw = bmr * neatMultiplier
        }

        val tdee = roundToNearest10(tdeeRaw.roundToInt().coerceAtLeast(bmr + 100))

        // 4. Target Calories (Goal adjustment + Safety Guardrails)
        val warnings = mutableListOf<String>()
        val safeFloor = when (input.sex) {
            BiologicalSex.MALE -> SAFE_MIN_KCAL_MALE
            BiologicalSex.FEMALE -> SAFE_MIN_KCAL_FEMALE
            BiologicalSex.OTHER -> SAFE_MIN_KCAL_OTHER
        }

        val rawTarget = when {
            input.customCalories != null -> input.customCalories.coerceIn(1000, 6500)
            safetyDisabled -> {
                warnings.add("SAFETY_AUTO_TARGET_DISABLED")
                tdee // Neutral maintenance reference only; never auto-apply deficit/surplus
            }
            else -> {
                val adjusted = when (input.goalType) {
                    NutritionGoalType.WEIGHT_LOSS -> {
                        val pctDeficit = (tdee * 0.15).roundToInt().coerceIn(200, 500)
                        tdee - pctDeficit
                    }
                    NutritionGoalType.RECOMPOSITION -> {
                        val mildDeficit = (tdee * 0.06).roundToInt().coerceIn(80, 200)
                        tdee - mildDeficit
                    }
                    NutritionGoalType.MUSCLE_GAIN -> {
                        val surplus = (tdee * 0.10).roundToInt().coerceIn(180, 350)
                        tdee + surplus
                    }
                    NutritionGoalType.MAINTENANCE,
                    NutritionGoalType.HABIT_IMPROVEMENT,
                    NutritionGoalType.NUTRITION_CONTROL,
                    NutritionGoalType.CUSTOM -> tdee
                }
                roundToNearest10(adjusted)
            }
        }

        val targetCalories = if (input.customCalories != null) {
            if (rawTarget < safeFloor) warnings.add("CUSTOM_BELOW_SAFE_FLOOR")
            rawTarget
        } else if (safetyDisabled) {
            tdee
        } else {
            if (rawTarget < safeFloor) {
                warnings.add("DEFICIT_CLAMPED_SAFE_FLOOR")
                safeFloor
            } else {
                rawTarget
            }
        }

        // 5. Individualized Macro Calculation
        val usedAdjustedWeight = bmi >= 30.0
        val proteinRefWeight = if (usedAdjustedWeight) {
            val ibwAtBmi249 = 24.9 * heightM * heightM
            ibwAtBmi249 + 0.25 * (safeWeight - ibwAtBmi249)
        } else {
            safeWeight
        }

        val hasCustomMacroSplit = input.customProteinPct != null &&
            input.customFatPct != null &&
            input.customCarbsPct != null &&
            (input.customProteinPct + input.customFatPct + input.customCarbsPct) == 100

        var proteinGrams: Int
        var fatGrams: Int
        var carbsGrams: Int

        if (hasCustomMacroSplit) {
            val pPct = input.customProteinPct!!
            val fPct = input.customFatPct!!
            val cPct = input.customCarbsPct!!
            if (fPct < 20) warnings.add("FAT_BELOW_AMDR")
            if (pPct < 10 || pPct > 40) warnings.add("EXTREME_MACRO_SPLIT")
            proteinGrams = ((targetCalories * pPct / 100.0) / 4.0).roundToInt().coerceAtLeast(0)
            fatGrams = ((targetCalories * fPct / 100.0) / 9.0).roundToInt().coerceAtLeast(0)
            carbsGrams = ((targetCalories * cPct / 100.0) / 4.0).roundToInt().coerceAtLeast(0)
        } else {
            // Protein target: EFSA 0.83 g/kg/day population floor vs ISSN 1.4-2.0 g/kg/day active range
            val freq = input.workoutsPerWeek ?: when (input.activityLevel) {
                ActivityLevel.SEDENTARY -> 0
                ActivityLevel.LIGHT -> 2
                ActivityLevel.MODERATE -> 3
                ActivityLevel.VERY_ACTIVE -> 5
                ActivityLevel.ATHLETE -> 6
            }
            val hasStrength = input.workoutTypes.any { it.isStrengthOriented }

            var proteinPerKg = when {
                safetyDisabled -> 1.1 // Conservative balanced adult/reference baseline
                freq <= 1 && input.goalType in setOf(
                    NutritionGoalType.MAINTENANCE,
                    NutritionGoalType.HABIT_IMPROVEMENT,
                    NutritionGoalType.NUTRITION_CONTROL
                ) -> 1.05 // Comfortably above EFSA 0.83 g/kg/day without overshooting sedentary adults
                input.goalType == NutritionGoalType.WEIGHT_LOSS -> if (hasStrength || freq >= 3) 1.75 else 1.50
                input.goalType == NutritionGoalType.RECOMPOSITION -> if (hasStrength || freq >= 3) 1.85 else 1.60
                input.goalType == NutritionGoalType.MUSCLE_GAIN -> if (hasStrength || freq >= 3) 1.80 else 1.55
                freq >= 4 -> 1.65
                freq >= 2 -> 1.45
                else -> 1.20
            }

            // Diet & macro preference nudges within evidence-based bounds
            when (input.dietPreference) {
                DietPreference.HIGH_PROTEIN -> proteinPerKg = (proteinPerKg + 0.15).coerceAtMost(2.0)
                DietPreference.VEGAN -> proteinPerKg = proteinPerKg.coerceAtMost(1.6)
                else -> Unit
            }
            when (input.macroPreference) {
                MacroPreference.HIGHER_PROTEIN -> proteinPerKg = (proteinPerKg + 0.15).coerceAtMost(2.0)
                else -> Unit
            }
            proteinPerKg = proteinPerKg.coerceIn(0.83, 2.0)

            val maxProteinGramsByEnergy = ((targetCalories * 0.35) / 4.0).roundToInt()
            val minProteinGramsByEfsa = (proteinRefWeight * 0.83).roundToInt()
            proteinGrams = (proteinRefWeight * proteinPerKg).roundToInt()
                .coerceIn(minProteinGramsByEfsa, max(minProteinGramsByEfsa, maxProteinGramsByEnergy))

            // Fat target: NASEM AMDR 20-35% of energy
            val fatRatio = when {
                input.macroPreference == MacroPreference.HIGHER_FAT -> 0.33
                input.dietPreference == DietPreference.LOW_CARB -> 0.34
                input.dietPreference == DietPreference.MEDITERRANEAN -> 0.31
                input.macroPreference == MacroPreference.HIGHER_CARB -> 0.23
                input.goalType == NutritionGoalType.WEIGHT_LOSS -> 0.26
                else -> 0.28
            }.coerceIn(0.20, 0.35)

            val minFatGrams = max(((targetCalories * 0.20) / 9.0).roundToInt(), (proteinRefWeight * 0.6).roundToInt())
            val maxFatGrams = ((targetCalories * 0.35) / 9.0).roundToInt()
            fatGrams = ((targetCalories * fatRatio) / 9.0).roundToInt()
                .coerceIn(minFatGrams, max(minFatGrams, maxFatGrams))

            // Carbs: remaining energy, never negative
            val remainingKcal = (targetCalories - (proteinGrams * 4) - (fatGrams * 9)).coerceAtLeast(0)
            carbsGrams = (remainingKcal / 4.0).roundToInt().coerceAtLeast(0)
        }

        // 6. Mathematical reconciliation with 4/9/4 kcal/g so macros and target calories stay consistent
        var reconciled = proteinGrams * 4 + fatGrams * 9 + carbsGrams * 4
        val diff = targetCalories - reconciled
        if (!hasCustomMacroSplit && abs(diff) >= 4) {
            val carbAdjust = (diff / 4.0).roundToInt()
            if (carbsGrams + carbAdjust >= 0) {
                carbsGrams += carbAdjust
            }
            reconciled = proteinGrams * 4 + fatGrams * 9 + carbsGrams * 4
        }

        val totalMacroKcal = max(1, reconciled)
        val proteinPct = ((proteinGrams * 400.0) / totalMacroKcal).roundToInt()
        val fatPct = ((fatGrams * 900.0) / totalMacroKcal).roundToInt()
        val carbsPct = (100 - proteinPct - fatPct).coerceAtLeast(0)

        // 7. Fiber (NASEM DRI ~14g / 1000 kcal) & Hydration
        val fiberGrams = ((targetCalories / 1000.0) * 14.0).roundToInt().coerceIn(20, 50)
        val hydration = HydrationCalculator.calculateIndividualGoal(
            weightKg = safeWeight,
            ageYears = safeAge,
            heightCm = safeHeight,
            activityLevel = input.activityLevel,
            sex = input.sex
        )

        val proteinPerKgActualRef = if (proteinRefWeight > 0) proteinGrams / proteinRefWeight else 0.0
        val bmrLabel = if (isSexRange) "$bmrMin–$bmrMax (mid $bmr)" else "$bmr"
        val summary = "Mifflin–St Jeor BMR $bmrLabel kcal | NEAT x${"%.2f".format(neatMultiplier)} + EAT $dailyExerciseKcal kcal = TDEE $tdee kcal -> Target $targetCalories kcal"

        return NutritionCalculationResult(
            bmrKcal = bmr,
            bmrRangeMinKcal = bmrMin,
            bmrRangeMaxKcal = bmrMax,
            isSexRangeEstimate = isSexRange,
            neatMultiplier = neatMultiplier,
            dailyExerciseKcal = dailyExerciseKcal,
            stepsAdjustmentKcal = stepsAdjustmentKcal,
            tdeeKcal = tdee,
            targetCalories = targetCalories,
            proteinGrams = proteinGrams,
            fatGrams = fatGrams,
            carbsGrams = carbsGrams,
            proteinPct = proteinPct,
            fatPct = fatPct,
            carbsPct = carbsPct,
            reconciledCalories = reconciled,
            fiberGrams = fiberGrams,
            waterGoalMl = hydration.goalMl,
            bmi = bmi,
            proteinReferenceWeightKg = proteinRefWeight,
            usedAdjustedWeightForProtein = usedAdjustedWeight,
            proteinGramsPerKgRef = proteinPerKgActualRef,
            safetyAutoTargetDisabled = safetyDisabled,
            safetyReasons = activeSafetyFlags.toList(),
            warnings = warnings,
            formulaSummary = summary
        )
    }

    private fun roundToNearest10(value: Int): Int = ((value + 5) / 10) * 10

    fun parseWorkoutTypesCsv(csv: String): Set<WorkoutType> =
        csv.split(",")
            .mapNotNull { token -> runCatching { WorkoutType.valueOf(token.trim()) }.getOrNull() }
            .toSet()

    fun parseSafetyFlagsCsv(csv: String): Set<SafetyFlag> =
        csv.split(",")
            .mapNotNull { token -> runCatching { SafetyFlag.valueOf(token.trim()) }.getOrNull() }
            .toSet()
}
