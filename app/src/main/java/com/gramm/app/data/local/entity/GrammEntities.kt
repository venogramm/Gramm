package com.gramm.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import com.gramm.app.domain.model.ActivityLevel
import com.gramm.app.domain.model.BeverageType
import com.gramm.app.domain.model.BiologicalSex
import com.gramm.app.domain.model.ChartStyle
import com.gramm.app.domain.model.ContrastMode
import com.gramm.app.domain.model.DensityMode
import com.gramm.app.domain.model.FluidUnit
import com.gramm.app.domain.model.FoodSource
import com.gramm.app.domain.model.IndicatorStyle
import com.gramm.app.domain.model.NutrientCategory
import com.gramm.app.domain.model.NutrientValueStatus
import com.gramm.app.domain.model.NutritionGoalType
import com.gramm.app.domain.model.OccupationalActivity
import com.gramm.app.domain.model.PreparationState
import com.gramm.app.domain.model.ThemeMode
import com.gramm.app.domain.model.ThemePreset

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "",
    val isGuestMode: Boolean = true,
    val accountEmail: String? = null,
    val sex: BiologicalSex = BiologicalSex.FEMALE,
    val ageYears: Int = 28,
    val heightCm: Double = 170.0,
    val currentWeightKg: Double = 68.0,
    val targetWeightKg: Double = 64.0,
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    val manualActivityMultiplier: Double? = null,
    val goalType: NutritionGoalType = NutritionGoalType.MAINTENANCE,
    val dietaryPreferencesCsv: String = "BALANCED",
    val foodRestrictionsCsv: String = "",
    val hasMedicalRestrictions: Boolean = false,
    val occupationalActivity: OccupationalActivity = OccupationalActivity.SEDENTARY,
    val avgDailySteps: Int? = null,
    val workoutsPerWeek: Int = 3,
    val workoutDurationMinutes: Int = 45,
    val workoutTypesCsv: String = "MIXED",
    val usualMealsPerDay: Int = 3,
    val macroPreference: String = "BALANCED",
    val safetyFlagsCsv: String = "",
    val preferredWeightUnit: String = "KG",
    val preferredHeightUnit: String = "CM",
    val goalDisplayPreference: String = "CALORIES_AND_MACROS",
    val onboardingDraftStep: Int = 0,
    val lastRecalculatedWeightKg: Double? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "nutrition_goals")
data class NutritionGoalsEntity(
    @PrimaryKey val id: Int = 1,
    val bmrKcal: Int = 1480,
    val bmrRangeMinKcal: Int? = null,
    val bmrRangeMaxKcal: Int? = null,
    val tdeeKcal: Int = 2290,
    val targetCalories: Int = 2000,
    val proteinGrams: Int = 120,
    val fatGrams: Int = 62,
    val carbsGrams: Int = 240,
    val fiberGrams: Int = 28,
    val waterGoalMl: Int = 2350,
    val autoWaterGoal: Boolean = true,
    val fluidUnit: FluidUnit = FluidUnit.ML,
    val saltGoalGrams: Double = 5.0,
    val isManualOverride: Boolean = false,
    val safetyAutoTargetDisabled: Boolean = false,
    val formulaSummary: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "goal_history",
    indices = [Index(value = ["changedAtEpochMs"])]
)
data class GoalHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val changedAtEpochMs: Long = System.currentTimeMillis(),
    val reason: String, // ONBOARDING, RECALCULATION, MANUAL_EDIT, WEIGHT_UPDATE
    val goalType: NutritionGoalType,
    val bmrKcal: Int,
    val tdeeKcal: Int,
    val targetCalories: Int,
    val proteinGrams: Int,
    val fatGrams: Int,
    val carbsGrams: Int,
    val isManualOverride: Boolean,
    val weightKgAtChange: Double,
    val note: String = ""
)

@Entity(
    tableName = "food_brand",
    indices = [Index(value = ["name"], unique = true)]
)
data class FoodBrandEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val manufacturer: String? = null,
    val countryCode: String = "RU"
)

@Entity(
    tableName = "food",
    foreignKeys = [
        ForeignKey(
            entity = FoodBrandEntity::class,
            parentColumns = ["id"],
            childColumns = ["brandId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["brandId"]),
        Index(value = ["category"]),
        Index(value = ["source"]),
        Index(value = ["nameRu"]),
        Index(value = ["nameEn"]),
        Index(value = ["source", "nameRu"])
    ]
)
data class FoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameRu: String,
    val nameEn: String,
    val brandId: Long? = null,
    val brandName: String? = null,
    val manufacturer: String? = null,
    val category: String = "General",
    val caloriesPer100g: Double,
    val proteinPer100g: Double,
    val fatPer100g: Double,
    val carbsPer100g: Double,
    val defaultServingGrams: Double = 100.0,
    val defaultUnit: String = "g",
    val isAlreadyCooked: Boolean = false,
    val defaultBoiledYield: Double = 1.0,
    val defaultFriedYield: Double = 0.85,
    val defaultBakedYield: Double = 0.80,
    val source: FoodSource = FoodSource.GRAMM_CURATED,
    val sourceReference: String = "Gramm Curated",
    val completenessScore: Float = 0.5f,
    val confidenceScore: Float = 0.9f,
    val moderationStatus: String = "VERIFIED",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Fts4(contentEntity = FoodEntity::class)
@Entity(tableName = "food_fts")
data class FoodFtsEntity(
    val nameRu: String,
    val nameEn: String,
    val brandName: String?,
    val category: String
)

@Entity(
    tableName = "food_barcode",
    foreignKeys = [
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["barcode"], unique = true),
        Index(value = ["foodId"])
    ]
)
data class FoodBarcodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val foodId: Long,
    val barcode: String
)

@Entity(tableName = "nutrient")
data class NutrientEntity(
    @PrimaryKey val code: String,
    val nameEn: String,
    val nameRu: String,
    val unit: String,
    val category: NutrientCategory,
    val dailyReference: Double,
    val referenceSource: String,
    val sortOrder: Int
)

@Entity(
    tableName = "food_nutrient",
    primaryKeys = ["foodId", "nutrientCode"],
    foreignKeys = [
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = NutrientEntity::class,
            parentColumns = ["code"],
            childColumns = ["nutrientCode"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["nutrientCode"])]
)
data class FoodNutrientEntity(
    val foodId: Long,
    val nutrientCode: String,
    val amountPer100g: Double?,
    val status: NutrientValueStatus
)

@Entity(
    tableName = "meal",
    indices = [Index(value = ["sortOrder"])]
)
data class MealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val nameRu: String,
    val nameEn: String,
    val sortOrder: Int,
    val isHidden: Boolean = false,
    val targetCalorieSharePct: Int = 20,
    val scheduledTime: String = "12:00",
    val isDefault: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderDaysCsv: String = "1,2,3,4,5,6,7"
)

@Entity(
    tableName = "meal_entry",
    foreignKeys = [
        ForeignKey(
            entity = MealEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["mealId"]),
        Index(value = ["foodId"]),
        Index(value = ["dateEpochDay", "mealId"])
    ]
)
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val mealId: Long,
    val foodId: Long? = null,
    val recipeId: Long? = null,
    val customLabel: String? = null,
    val loggedGrams: Double,
    val preparationState: PreparationState = PreparationState.RAW,
    val yieldFactor: Double = 1.0,
    val calories: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "recipe")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val cookingMethod: PreparationState = PreparationState.COOKED,
    val servings: Int = 2,
    val totalRawGrams: Double = 0.0,
    val finalCookedGrams: Double = 0.0,
    val yieldFactor: Double = 1.0,
    val caloriesPer100g: Double = 0.0,
    val proteinPer100g: Double = 0.0,
    val fatPer100g: Double = 0.0,
    val carbsPer100g: Double = 0.0,
    val linkedFoodId: Long? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recipe_ingredient",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["recipeId"]),
        Index(value = ["foodId"])
    ]
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val foodId: Long,
    val rawGrams: Double
)

@Entity(
    tableName = "water_entry",
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["dateEpochDay", "createdAtEpochMs"])
    ]
)
data class WaterEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val volumeMl: Int,
    val beverageType: BeverageType = BeverageType.WATER,
    val customName: String? = null,
    val customCoefficient: Double? = null,
    val calories: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val caloriesPer100Ml: Double = 0.0,
    val proteinPer100Ml: Double = 0.0,
    val fatPer100Ml: Double = 0.0,
    val carbsPer100Ml: Double = 0.0,
    val linkedFoodId: Long? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_beverage")
data class CustomBeverageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val defaultVolumeMl: Int = 250,
    val hydrationCoefficient: Double = 0.90,
    val caloriesPer100Ml: Double = 0.0,
    val proteinPer100Ml: Double = 0.0,
    val fatPer100Ml: Double = 0.0,
    val carbsPer100Ml: Double = 0.0,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "search_history",
    indices = [Index(value = ["lastUsedAtEpochMs"])]
)
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val lastUsedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "weight_entry",
    indices = [Index(value = ["dateEpochDay"])]
)
data class WeightEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val weightKg: Double,
    val note: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "body_measurement",
    indices = [Index(value = ["dateEpochDay"])]
)
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val waistCm: Double? = null,
    val hipsCm: Double? = null,
    val chestCm: Double? = null,
    val armsCm: Double? = null,
    val legsCm: Double? = null,
    val bodyFatPct: Double? = null,
    val note: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "favorite_food",
    foreignKeys = [
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FavoriteFoodEntity(
    @PrimaryKey val foodId: Long,
    val addedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recent_food",
    foreignKeys = [
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["lastUsedAtEpochMs"])]
)
data class RecentFoodEntity(
    @PrimaryKey val foodId: Long,
    val lastUsedAtEpochMs: Long = System.currentTimeMillis(),
    val useCount: Int = 1
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val onboardingCompleted: Boolean = false,
    val languageTag: String = "ru",
    val cloudSyncEnabled: Boolean = false,
    val notificationsMasterEnabled: Boolean = true,
    val waterRemindersEnabled: Boolean = false,
    val waterReminderIntervalMinutes: Int = 120,
    val waterReminderStartMinutes: Int = 540,
    val waterReminderEndMinutes: Int = 1260,
    val waterReminderDaysCsv: String = "1,2,3,4,5,6,7",
    val mealRemindersEnabled: Boolean = false,
    val notificationsMutedUntilEpochMs: Long = 0L,
    val dashboardBlocksOrderCsv: String = "CALORIES,MACROS,HYDRATION,MICRONUTRIENTS,RECENT_MEALS,WEIGHT_PROGRESS",
    val hiddenDashboardBlocksCsv: String = "",
    val selectedAppIcon: String = "GRAPHITE",
    val languageManuallySelected: Boolean = false,
    val notificationPermissionPrompted: Boolean = false
)

@Entity(tableName = "theme_settings")
data class ThemeSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val useDynamicColor: Boolean = false,
    val preset: ThemePreset = ThemePreset.GRAPHITE,
    val primaryColorHex: Long = ThemePreset.GRAPHITE.primaryHex,
    val secondaryColorHex: Long = ThemePreset.GRAPHITE.secondaryHex,
    val customBackgroundHex: Long? = null,
    val customSurfaceHex: Long? = null,
    val contrastMode: ContrastMode = ContrastMode.STANDARD,
    val cornerRadiusDp: Int = 20,
    val densityMode: DensityMode = DensityMode.COMFORTABLE,
    val elementScale: Float = 1.0f,
    val chartStyle: ChartStyle = ChartStyle.RING,
    val indicatorStyle: IndicatorStyle = IndicatorStyle.ARC
)
