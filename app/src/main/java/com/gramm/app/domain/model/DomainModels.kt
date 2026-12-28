package com.gramm.app.domain.model

enum class BiologicalSex {
    FEMALE, MALE, OTHER
}

enum class ActivityLevel(val factor: Double) {
    SEDENTARY(1.2),
    LIGHT(1.375),
    MODERATE(1.55),
    VERY_ACTIVE(1.725),
    ATHLETE(1.9)
}

/**
 * Daily non-exercise occupational activity (NEAT baseline), separated from structured workouts
 * to prevent double-counting energy expenditure.
 */
enum class OccupationalActivity(
    val neatMultiplier: Double,
    val baselineSteps: Int
) {
    SEDENTARY(1.20, 4000),
    STANDING(1.30, 6500),
    WALKING(1.38, 9500),
    PHYSICAL_LABOR(1.50, 13000)
}

/**
 * Structured workout modalities with average gross MET values (Compendium of Physical Activities).
 * Net exercise expenditure subtracts 1.0 resting MET so resting metabolism is not double-counted.
 */
enum class WorkoutType(val grossMet: Double, val isStrengthOriented: Boolean = false) {
    STRENGTH(5.0, isStrengthOriented = true),
    CARDIO(6.5),
    RUNNING(8.5),
    SWIMMING(7.0),
    TEAM_SPORTS(7.0),
    MIXED(6.0, isStrengthOriented = true),
    OTHER(5.0)
}

enum class DietPreference {
    BALANCED,
    HIGH_PROTEIN,
    LOW_CARB,
    MEDITERRANEAN,
    VEGETARIAN,
    VEGAN,
    CUSTOM
}

enum class MacroPreference {
    BALANCED,
    HIGHER_PROTEIN,
    HIGHER_CARB,
    HIGHER_FAT,
    CUSTOM
}

/**
 * Optional safety screening flags. Gramm never requires or stores medical diagnoses;
 * when any flag is active, automatic calorie restriction targets are disabled in favor of
 * manual setup and specialist guidance.
 */
enum class SafetyFlag {
    UNDER_18,
    PREGNANCY_OR_LACTATION,
    THERAPEUTIC_DIET,
    ENERGY_AFFECTING_CONDITION,
    RESTRICTION_UNSAFE
}

enum class GoalDisplayPreference {
    CALORIES_AND_MACROS,
    MACROS_FOCUS,
    GENTLE_NO_DEFICIT
}

enum class NutritionGoalType(val calorieDeltaRatio: Double, val proteinPerKg: Double) {
    WEIGHT_LOSS(-0.15, 1.7),
    MAINTENANCE(0.0, 1.3),
    MUSCLE_GAIN(0.10, 1.8),
    RECOMPOSITION(-0.06, 1.8),
    HABIT_IMPROVEMENT(0.0, 1.2),
    NUTRITION_CONTROL(0.0, 1.2),
    CUSTOM(0.0, 1.4)
}

enum class PreparationState(val defaultYieldFactor: Double) {
    RAW(1.0),
    BOILED(1.0),
    FRIED(0.85),
    BAKED(0.80),
    COOKED(1.0),
    CUSTOM(1.0)
}

enum class NutrientCategory {
    MACRO,
    LIPID,
    ELECTROLYTE,
    VITAMIN,
    MINERAL
}

/**
 * Strictly separates known measured values, verified zero values, and unknown/missing values.
 */
enum class NutrientValueStatus {
    KNOWN,
    ZERO,
    UNKNOWN
}

enum class FoodSource {
    GRAMM_CURATED,
    OPEN_FOOD_FACTS,
    USER_CUSTOM,
    USER_RECIPE,
    QUICK_ADD
}

enum class FluidUnit {
    ML,
    LITERS,
    FL_OZ
}

/**
 * Built-in beverage types with evidence-based default hydration coefficients and reference per-100ml nutrition.
 * Water-based drinks (WATER, MINERAL_WATER, SPARKLING_WATER) carry 0 kcal and 100% hydration credit.
 */
enum class BeverageType(
    val hydrationCoefficient: Double,
    val defaultKcalPer100Ml: Double,
    val defaultProteinPer100Ml: Double,
    val defaultFatPer100Ml: Double,
    val defaultCarbsPer100Ml: Double,
    val isPureWater: Boolean = false
) {
    WATER(1.00, 0.0, 0.0, 0.0, 0.0, isPureWater = true),
    MINERAL_WATER(1.00, 0.0, 0.0, 0.0, 0.0, isPureWater = true),
    SPARKLING_WATER(1.00, 0.0, 0.0, 0.0, 0.0, isPureWater = true),
    TEA(0.95, 1.0, 0.0, 0.0, 0.2),
    COFFEE(0.85, 2.0, 0.1, 0.0, 0.0),
    MILK(0.90, 52.0, 2.9, 2.5, 4.7),
    JUICE(0.85, 45.0, 0.5, 0.1, 10.5),
    COMPOTE(0.90, 38.0, 0.2, 0.0, 9.2),
    OTHER(0.85, 0.0, 0.0, 0.0, 0.0),
    CUSTOM(0.90, 0.0, 0.0, 0.0, 0.0)
}

enum class ThemeMode {
    LIGHT, DARK, OLED, SYSTEM
}

/**
 * Curated Gramm architectural color presets — restrained, high-contrast across Light, Dark, and OLED.
 * Every preset provides dedicated light & dark accent pairs so no palette (including SILVER)
 * can blend into its background in any theme mode.
 */
enum class ThemePreset(
    val primaryHex: Long,
    val secondaryHex: Long,
    val lightPrimaryHex: Long,
    val lightSecondaryHex: Long,
    val lightBgHex: Long,
    val lightSurfaceHex: Long,
    val lightOutlineHex: Long,
    val darkBgHex: Long,
    val darkSurfaceHex: Long,
    val darkOutlineHex: Long,
    val preferredMode: ThemeMode
) {
    GRAPHITE(
        primaryHex = 0xFF94AAC7,
        secondaryHex = 0xFF7085A3,
        lightPrimaryHex = 0xFF334459,
        lightSecondaryHex = 0xFF53667E,
        lightBgHex = 0xFFEDF0F5,
        lightSurfaceHex = 0xFFFFFFFF,
        lightOutlineHex = 0xFFC5CDD9,
        darkBgHex = 0xFF121418,
        darkSurfaceHex = 0xFF1A1E25,
        darkOutlineHex = 0xFF323946,
        preferredMode = ThemeMode.DARK
    ),
    OBSIDIAN(
        primaryHex = 0xFFD0D9E6,
        secondaryHex = 0xFF96A5B8,
        lightPrimaryHex = 0xFF1E242E,
        lightSecondaryHex = 0xFF4B5566,
        lightBgHex = 0xFFECEEF2,
        lightSurfaceHex = 0xFFFFFFFF,
        lightOutlineHex = 0xFFC3C9D4,
        darkBgHex = 0xFF000000,
        darkSurfaceHex = 0xFF101217,
        darkOutlineHex = 0xFF2D333F,
        preferredMode = ThemeMode.OLED
    ),
    MIDNIGHT(
        primaryHex = 0xFF88A0F0,
        secondaryHex = 0xFFA495ED,
        lightPrimaryHex = 0xFF344B96,
        lightSecondaryHex = 0xFF5A4E99,
        lightBgHex = 0xFFECEFFA,
        lightSurfaceHex = 0xFFFFFFFF,
        lightOutlineHex = 0xFFC3CBE2,
        darkBgHex = 0xFF0D111C,
        darkSurfaceHex = 0xFF161D2E,
        darkOutlineHex = 0xFF303B56,
        preferredMode = ThemeMode.DARK
    ),
    SILVER(
        primaryHex = 0xFFD8E0EA,
        secondaryHex = 0xFFA5B2C4,
        lightPrimaryHex = 0xFF2B3545,
        lightSecondaryHex = 0xFF515F75,
        lightBgHex = 0xFFE5EAF0,
        lightSurfaceHex = 0xFFFFFFFF,
        lightOutlineHex = 0xFFB4BFCE,
        darkBgHex = 0xFF14171D,
        darkSurfaceHex = 0xFF1F242E,
        darkOutlineHex = 0xFF424C5E,
        preferredMode = ThemeMode.LIGHT
    ),
    SOFT_NEUTRAL(
        primaryHex = 0xFFC5B8A5,
        secondaryHex = 0xFFA79A88,
        lightPrimaryHex = 0xFF594F43,
        lightSecondaryHex = 0xFF776B5C,
        lightBgHex = 0xFFF0EDE7,
        lightSurfaceHex = 0xFFFCFBF8,
        lightOutlineHex = 0xFFCFC7BC,
        darkBgHex = 0xFF161513,
        darkSurfaceHex = 0xFF211F1C,
        darkOutlineHex = 0xFF3D3933,
        preferredMode = ThemeMode.LIGHT
    )
}

enum class ContrastMode { STANDARD, HIGH }
enum class DensityMode { COMPACT, COMFORTABLE, SPACIOUS }
enum class ChartStyle { RING, BAR, LINE }
enum class IndicatorStyle { RING, ARC, LINEAR, MINIMAL }

enum class DashboardBlockType {
    CALORIES,
    MACROS,
    HYDRATION,
    MICRONUTRIENTS,
    RECENT_MEALS,
    WEIGHT_PROGRESS
}

enum class BodyPeriod(val days: Int?) {
    WEEK(7),
    MONTH(30),
    THREE_MONTHS(90),
    YEAR(365),
    ALL(null)
}
