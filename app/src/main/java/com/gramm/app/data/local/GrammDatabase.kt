package com.gramm.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gramm.app.data.local.dao.*
import com.gramm.app.data.local.entity.*
import com.gramm.app.domain.model.*

class GrammTypeConverters {
    @TypeConverter fun fromSex(v: BiologicalSex): String = v.name
    @TypeConverter fun toSex(v: String): BiologicalSex = runCatching { BiologicalSex.valueOf(v) }.getOrDefault(BiologicalSex.FEMALE)

    @TypeConverter fun fromActivity(v: ActivityLevel): String = v.name
    @TypeConverter fun toActivity(v: String): ActivityLevel = runCatching { ActivityLevel.valueOf(v) }.getOrDefault(ActivityLevel.MODERATE)

    @TypeConverter fun fromOccupationalActivity(v: OccupationalActivity): String = v.name
    @TypeConverter fun toOccupationalActivity(v: String): OccupationalActivity = runCatching { OccupationalActivity.valueOf(v) }.getOrDefault(OccupationalActivity.SEDENTARY)

    @TypeConverter fun fromGoal(v: NutritionGoalType): String = v.name
    @TypeConverter fun toGoal(v: String): NutritionGoalType = runCatching { NutritionGoalType.valueOf(v) }.getOrDefault(NutritionGoalType.MAINTENANCE)

    @TypeConverter fun fromPrep(v: PreparationState): String = v.name
    @TypeConverter fun toPrep(v: String): PreparationState = runCatching { PreparationState.valueOf(v) }.getOrDefault(PreparationState.RAW)

    @TypeConverter fun fromNutrientCat(v: NutrientCategory): String = v.name
    @TypeConverter fun toNutrientCat(v: String): NutrientCategory = runCatching { NutrientCategory.valueOf(v) }.getOrDefault(NutrientCategory.VITAMIN)

    @TypeConverter fun fromNutrientStatus(v: NutrientValueStatus): String = v.name
    @TypeConverter fun toNutrientStatus(v: String): NutrientValueStatus = runCatching { NutrientValueStatus.valueOf(v) }.getOrDefault(NutrientValueStatus.UNKNOWN)

    @TypeConverter fun fromFoodSource(v: FoodSource): String = v.name
    @TypeConverter fun toFoodSource(v: String): FoodSource = runCatching { FoodSource.valueOf(v) }.getOrDefault(FoodSource.GRAMM_CURATED)

    @TypeConverter fun fromBeverage(v: BeverageType): String = v.name
    @TypeConverter fun toBeverage(v: String): BeverageType = runCatching { BeverageType.valueOf(v) }.getOrDefault(BeverageType.WATER)

    @TypeConverter fun fromFluidUnit(v: FluidUnit): String = v.name
    @TypeConverter fun toFluidUnit(v: String): FluidUnit = runCatching { FluidUnit.valueOf(v) }.getOrDefault(FluidUnit.ML)

    @TypeConverter fun fromThemeMode(v: ThemeMode): String = v.name
    @TypeConverter fun toThemeMode(v: String): ThemeMode = runCatching { ThemeMode.valueOf(v) }.getOrDefault(ThemeMode.DARK)

    @TypeConverter fun fromThemePreset(v: ThemePreset): String = v.name
    @TypeConverter fun toThemePreset(v: String): ThemePreset = runCatching { ThemePreset.valueOf(v) }.getOrDefault(ThemePreset.GRAPHITE)

    @TypeConverter fun fromContrast(v: ContrastMode): String = v.name
    @TypeConverter fun toContrast(v: String): ContrastMode = runCatching { ContrastMode.valueOf(v) }.getOrDefault(ContrastMode.STANDARD)

    @TypeConverter fun fromDensity(v: DensityMode): String = v.name
    @TypeConverter fun toDensity(v: String): DensityMode = runCatching { DensityMode.valueOf(v) }.getOrDefault(DensityMode.COMFORTABLE)

    @TypeConverter fun fromChartStyle(v: ChartStyle): String = v.name
    @TypeConverter fun toChartStyle(v: String): ChartStyle = runCatching { ChartStyle.valueOf(v) }.getOrDefault(ChartStyle.RING)

    @TypeConverter fun fromIndicatorStyle(v: IndicatorStyle): String = v.name
    @TypeConverter fun toIndicatorStyle(v: String): IndicatorStyle = runCatching { IndicatorStyle.valueOf(v) }.getOrDefault(IndicatorStyle.ARC)
}

@Database(
    entities = [
        UserProfileEntity::class,
        NutritionGoalsEntity::class,
        GoalHistoryEntity::class,
        FoodBrandEntity::class,
        FoodEntity::class,
        FoodFtsEntity::class,
        FoodBarcodeEntity::class,
        NutrientEntity::class,
        FoodNutrientEntity::class,
        MealEntity::class,
        MealEntryEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        WaterEntryEntity::class,
        CustomBeverageEntity::class,
        SearchHistoryEntity::class,
        WeightEntryEntity::class,
        BodyMeasurementEntity::class,
        FavoriteFoodEntity::class,
        RecentFoodEntity::class,
        AppSettingsEntity::class,
        ThemeSettingsEntity::class
    ],
    version = 5,
    exportSchema = true
)
@TypeConverters(GrammTypeConverters::class)
abstract class GrammDatabase : RoomDatabase() {
    abstract fun profileAndSettingsDao(): ProfileAndSettingsDao
    abstract fun foodDao(): FoodDao
    abstract fun diaryDao(): DiaryDao
    abstract fun recipeDao(): RecipeDao
    abstract fun hydrationAndBodyDao(): HydrationAndBodyDao

    companion object {
        const val DB_NAME = "gramm_nutrition.db"

        /**
         * Non-destructive v1 -> v2 migration (Update 2.0)
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE nutrition_goals ADD COLUMN saltGoalGrams REAL NOT NULL DEFAULT 5.0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN selectedAppIcon TEXT NOT NULL DEFAULT 'GRAPHITE'")
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO nutrient (code, nameEn, nameRu, unit, category, dailyReference, referenceSource, sortOrder)
                    VALUES ('salt', 'Salt', 'Соль', 'g', 'ELECTROLYTE', 5.0, 'WHO Guideline', 19)
                    """.trimIndent()
                )
            }
        }

        /**
         * Non-destructive v2 -> v3 migration (Update 3.0)
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE nutrition_goals ADD COLUMN autoWaterGoal INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE nutrition_goals ADD COLUMN fluidUnit TEXT NOT NULL DEFAULT 'ML'")

                db.execSQL("ALTER TABLE water_entry ADD COLUMN calories REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE water_entry ADD COLUMN protein REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE water_entry ADD COLUMN fat REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE water_entry ADD COLUMN carbs REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE water_entry ADD COLUMN caloriesPer100Ml REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE water_entry ADD COLUMN proteinPer100Ml REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE water_entry ADD COLUMN fatPer100Ml REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE water_entry ADD COLUMN carbsPer100Ml REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE water_entry ADD COLUMN linkedFoodId INTEGER DEFAULT NULL")

                db.execSQL("ALTER TABLE meal ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE meal ADD COLUMN reminderDaysCsv TEXT NOT NULL DEFAULT '1,2,3,4,5,6,7'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_beverage` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `defaultVolumeMl` INTEGER NOT NULL,
                        `hydrationCoefficient` REAL NOT NULL,
                        `caloriesPer100Ml` REAL NOT NULL,
                        `proteinPer100Ml` REAL NOT NULL,
                        `fatPer100Ml` REAL NOT NULL,
                        `carbsPer100Ml` REAL NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `search_history` (
                        `query` TEXT NOT NULL,
                        `lastUsedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`query`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_search_history_lastUsedAtEpochMs` ON `search_history` (`lastUsedAtEpochMs`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_settings_v3` (
                        `id` INTEGER NOT NULL,
                        `onboardingCompleted` INTEGER NOT NULL,
                        `languageTag` TEXT NOT NULL,
                        `cloudSyncEnabled` INTEGER NOT NULL,
                        `notificationsMasterEnabled` INTEGER NOT NULL,
                        `waterRemindersEnabled` INTEGER NOT NULL,
                        `waterReminderIntervalMinutes` INTEGER NOT NULL,
                        `waterReminderStartMinutes` INTEGER NOT NULL,
                        `waterReminderEndMinutes` INTEGER NOT NULL,
                        `waterReminderDaysCsv` TEXT NOT NULL,
                        `mealRemindersEnabled` INTEGER NOT NULL,
                        `notificationsMutedUntilEpochMs` INTEGER NOT NULL,
                        `dashboardBlocksOrderCsv` TEXT NOT NULL,
                        `hiddenDashboardBlocksCsv` TEXT NOT NULL,
                        `selectedAppIcon` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `app_settings_v3` (
                        id, onboardingCompleted, languageTag, cloudSyncEnabled,
                        notificationsMasterEnabled, waterRemindersEnabled,
                        waterReminderIntervalMinutes, waterReminderStartMinutes, waterReminderEndMinutes,
                        waterReminderDaysCsv, mealRemindersEnabled, notificationsMutedUntilEpochMs,
                        dashboardBlocksOrderCsv, hiddenDashboardBlocksCsv, selectedAppIcon
                    )
                    SELECT
                        id, onboardingCompleted, languageTag, cloudSyncEnabled,
                        1, waterRemindersEnabled,
                        waterReminderIntervalHours * 60, 540, 1260,
                        '1,2,3,4,5,6,7', mealRemindersEnabled, 0,
                        dashboardBlocksOrderCsv, hiddenDashboardBlocksCsv, selectedAppIcon
                    FROM `app_settings`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `app_settings`")
                db.execSQL("ALTER TABLE `app_settings_v3` RENAME TO `app_settings`")
            }
        }

        /**
         * Non-destructive v3 -> v4 migration (Update 5.0):
         * - Structured onboarding lifestyle, workout, diet, safety, and unit columns in user_profile
         * - BMR range and safety lock flag in nutrition_goals
         * - Goal change history table (goal_history)
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN occupationalActivity TEXT NOT NULL DEFAULT 'SEDENTARY'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN avgDailySteps INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN workoutsPerWeek INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN workoutDurationMinutes INTEGER NOT NULL DEFAULT 45")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN workoutTypesCsv TEXT NOT NULL DEFAULT 'MIXED'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN usualMealsPerDay INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN macroPreference TEXT NOT NULL DEFAULT 'BALANCED'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN safetyFlagsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN preferredWeightUnit TEXT NOT NULL DEFAULT 'KG'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN preferredHeightUnit TEXT NOT NULL DEFAULT 'CM'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN goalDisplayPreference TEXT NOT NULL DEFAULT 'CALORIES_AND_MACROS'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN onboardingDraftStep INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN lastRecalculatedWeightKg REAL DEFAULT NULL")

                db.execSQL("ALTER TABLE nutrition_goals ADD COLUMN bmrRangeMinKcal INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE nutrition_goals ADD COLUMN bmrRangeMaxKcal INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE nutrition_goals ADD COLUMN safetyAutoTargetDisabled INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goal_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `changedAtEpochMs` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `goalType` TEXT NOT NULL,
                        `bmrKcal` INTEGER NOT NULL,
                        `tdeeKcal` INTEGER NOT NULL,
                        `targetCalories` INTEGER NOT NULL,
                        `proteinGrams` INTEGER NOT NULL,
                        `fatGrams` INTEGER NOT NULL,
                        `carbsGrams` INTEGER NOT NULL,
                        `isManualOverride` INTEGER NOT NULL,
                        `weightKgAtChange` REAL NOT NULL,
                        `note` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_history_changedAtEpochMs` ON `goal_history` (`changedAtEpochMs`)")
            }
        }

        /**
         * Non-destructive v4 -> v5 migration (Post-Beta 0.1.0-beta.2):
         * - Persists manual language choice & one-time notification permission prompt state
         * - Adds composite performance indices for daily diary, water, and catalog queries
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN languageManuallySelected INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN notificationPermissionPrompted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_source_nameRu` ON `food` (`source`, `nameRu`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_entry_dateEpochDay_mealId` ON `meal_entry` (`dateEpochDay`, `mealId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_water_entry_dateEpochDay_createdAtEpochMs` ON `water_entry` (`dateEpochDay`, `createdAtEpochMs`)")
            }
        }

        fun create(context: Context): GrammDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                GrammDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
    }
}
