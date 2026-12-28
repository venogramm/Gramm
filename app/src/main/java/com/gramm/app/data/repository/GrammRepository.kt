package com.gramm.app.data.repository

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.gramm.app.core.date.DateUtils
import com.gramm.app.core.security.KeystoreCryptoManager
import com.gramm.app.data.export.DataExportAndBackupManager
import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.local.entity.*
import com.gramm.app.data.remote.ExternalFoodSource
import com.gramm.app.data.remote.RemoteFoodResult
import com.gramm.app.domain.barcode.BarcodeNormalizer
import com.gramm.app.domain.barcode.RetailBarcodeFormat
import com.gramm.app.domain.calculator.*
import com.gramm.app.domain.model.*
import com.gramm.app.domain.search.FoodSearchMatcher
import com.gramm.app.widget.GrammWidget
import com.gramm.app.worker.ReminderNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.io.File

data class DiaryEntryDisplay(
    val entry: MealEntryEntity,
    val displayNameRu: String,
    val displayNameEn: String,
    val brandName: String?
)

data class BarcodeLookupResult(
    val food: FoodEntity?,
    val fromRemote: Boolean,
    val rawCode: String,
    val normalizedCode: String,
    val format: RetailBarcodeFormat,
    val isValidCheckDigit: Boolean,
    val networkError: Boolean = false
)

class GrammRepository(
    private val context: Context,
    val db: GrammDatabase,
    private val externalFoodSource: ExternalFoodSource,
    val cryptoManager: KeystoreCryptoManager,
    val exportManager: DataExportAndBackupManager
) {
    private val profileDao = db.profileAndSettingsDao()
    private val foodDao = db.foodDao()
    private val diaryDao = db.diaryDao()
    private val recipeDao = db.recipeDao()
    private val hydrationBodyDao = db.hydrationAndBodyDao()

    // --- Profile, Goals, Settings, Theme ---
    fun observeProfile(): Flow<UserProfileEntity> =
        profileDao.observeProfile().map { it ?: UserProfileEntity() }

    fun observeGoals(): Flow<NutritionGoalsEntity> =
        profileDao.observeGoals().map { it ?: NutritionGoalsEntity() }

    fun observeAppSettings(): Flow<AppSettingsEntity> =
        profileDao.observeAppSettings().map { it ?: AppSettingsEntity() }

    fun observeThemeSettings(): Flow<ThemeSettingsEntity> =
        profileDao.observeThemeSettings().map { it ?: ThemeSettingsEntity() }

    fun observeGoalHistory(): Flow<List<GoalHistoryEntity>> =
        profileDao.observeGoalHistory()

    fun buildCalculationInput(
        profile: UserProfileEntity,
        customCalories: Int? = null,
        customProteinPct: Int? = null,
        customFatPct: Int? = null,
        customCarbsPct: Int? = null
    ): NutritionCalculationInput {
        val dietPref = runCatching {
            DietPreference.valueOf(profile.dietaryPreferencesCsv.split(",").firstOrNull()?.trim().orEmpty())
        }.getOrDefault(DietPreference.BALANCED)
        val macroPref = runCatching { MacroPreference.valueOf(profile.macroPreference) }
            .getOrDefault(MacroPreference.BALANCED)
        return NutritionCalculationInput(
            sex = profile.sex,
            ageYears = profile.ageYears,
            heightCm = profile.heightCm,
            weightKg = profile.currentWeightKg,
            activityLevel = profile.activityLevel,
            goalType = profile.goalType,
            manualActivityMultiplier = profile.manualActivityMultiplier,
            occupationalActivity = profile.occupationalActivity,
            avgDailySteps = profile.avgDailySteps,
            workoutsPerWeek = profile.workoutsPerWeek,
            workoutDurationMinutes = profile.workoutDurationMinutes,
            workoutTypes = NutritionCalculator.parseWorkoutTypesCsv(profile.workoutTypesCsv),
            dietPreference = dietPref,
            macroPreference = macroPref,
            safetyFlags = NutritionCalculator.parseSafetyFlagsCsv(profile.safetyFlagsCsv),
            customCalories = customCalories,
            customProteinPct = customProteinPct,
            customFatPct = customFatPct,
            customCarbsPct = customCarbsPct,
            hasMedicalRestrictions = profile.hasMedicalRestrictions
        )
    }

    suspend fun saveOnboardingDraft(profile: UserProfileEntity, stepIndex: Int) {
        profileDao.upsertProfile(
            profile.copy(
                id = 1,
                onboardingDraftStep = stepIndex,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveProfileAndRecalculateGoals(
        profile: UserProfileEntity,
        customCalories: Int? = null,
        customProteinPct: Int? = null,
        customFatPct: Int? = null,
        customCarbsPct: Int? = null,
        reason: String = "RECALCULATION",
        respectExistingManualGoals: Boolean = false
    ): NutritionCalculationResult {
        val now = System.currentTimeMillis()
        val updatedProfile = profile.copy(
            id = 1,
            lastRecalculatedWeightKg = profile.currentWeightKg,
            updatedAtEpochMs = now
        )
        profileDao.upsertProfile(updatedProfile)
        val existingGoals = profileDao.getGoalsOnce()
        val result = NutritionCalculator.calculate(
            buildCalculationInput(updatedProfile, customCalories, customProteinPct, customFatPct, customCarbsPct)
        )

        val preserveManual = respectExistingManualGoals && existingGoals != null && existingGoals.isManualOverride && customCalories == null
        val keepManualWater = existingGoals != null && !existingGoals.autoWaterGoal
        val nextWaterGoal = if (keepManualWater) existingGoals!!.waterGoalMl else result.waterGoalMl

        val nextGoals = if (preserveManual && existingGoals != null) {
            existingGoals.copy(
                bmrKcal = result.bmrKcal,
                bmrRangeMinKcal = result.bmrRangeMinKcal,
                bmrRangeMaxKcal = result.bmrRangeMaxKcal,
                tdeeKcal = result.tdeeKcal,
                safetyAutoTargetDisabled = result.safetyAutoTargetDisabled,
                formulaSummary = result.formulaSummary,
                updatedAtEpochMs = now
            )
        } else {
            NutritionGoalsEntity(
                id = 1,
                bmrKcal = result.bmrKcal,
                bmrRangeMinKcal = result.bmrRangeMinKcal,
                bmrRangeMaxKcal = result.bmrRangeMaxKcal,
                tdeeKcal = result.tdeeKcal,
                targetCalories = result.targetCalories,
                proteinGrams = result.proteinGrams,
                fatGrams = result.fatGrams,
                carbsGrams = result.carbsGrams,
                fiberGrams = result.fiberGrams,
                waterGoalMl = nextWaterGoal,
                autoWaterGoal = existingGoals?.autoWaterGoal ?: true,
                fluidUnit = existingGoals?.fluidUnit ?: FluidUnit.ML,
                saltGoalGrams = existingGoals?.saltGoalGrams ?: SaltSodiumConverter.WHO_DAILY_SALT_LIMIT_GRAMS,
                isManualOverride = customCalories != null,
                safetyAutoTargetDisabled = result.safetyAutoTargetDisabled,
                formulaSummary = result.formulaSummary,
                updatedAtEpochMs = now
            )
        }
        profileDao.upsertGoals(nextGoals)
        if (!preserveManual) {
            profileDao.insertGoalHistory(
                GoalHistoryEntity(
                    changedAtEpochMs = now,
                    reason = reason,
                    goalType = updatedProfile.goalType,
                    bmrKcal = nextGoals.bmrKcal,
                    tdeeKcal = nextGoals.tdeeKcal,
                    targetCalories = nextGoals.targetCalories,
                    proteinGrams = nextGoals.proteinGrams,
                    fatGrams = nextGoals.fatGrams,
                    carbsGrams = nextGoals.carbsGrams,
                    isManualOverride = nextGoals.isManualOverride,
                    weightKgAtChange = updatedProfile.currentWeightKg,
                    note = result.formulaSummary
                )
            )
        }
        if (hydrationBodyDao.getLatestWeightOnce() == null) {
            hydrationBodyDao.insertWeight(
                WeightEntryEntity(
                    dateEpochDay = DateUtils.todayEpochDay(),
                    weightKg = updatedProfile.currentWeightKg
                )
            )
        }
        refreshWidgetSafely()
        rescheduleRemindersSafely()
        return result
    }

    suspend fun saveManualGoals(goals: NutritionGoalsEntity, reason: String = "MANUAL_EDIT") {
        val now = System.currentTimeMillis()
        val profile = profileDao.getProfileOnce() ?: UserProfileEntity()
        val updated = goals.copy(id = 1, isManualOverride = true, updatedAtEpochMs = now)
        profileDao.upsertGoals(updated)
        profileDao.insertGoalHistory(
            GoalHistoryEntity(
                changedAtEpochMs = now,
                reason = reason,
                goalType = profile.goalType,
                bmrKcal = updated.bmrKcal,
                tdeeKcal = updated.tdeeKcal,
                targetCalories = updated.targetCalories,
                proteinGrams = updated.proteinGrams,
                fatGrams = updated.fatGrams,
                carbsGrams = updated.carbsGrams,
                isManualOverride = true,
                weightKgAtChange = profile.currentWeightKg,
                note = "Manual override"
            )
        )
        refreshWidgetSafely()
        rescheduleRemindersSafely()
    }

    suspend fun recalculateWaterGoalFromProfile(): Int {
        val profile = profileDao.getProfileOnce() ?: UserProfileEntity()
        val currentGoals = profileDao.getGoalsOnce() ?: NutritionGoalsEntity()
        val calc = HydrationCalculator.calculateIndividualGoal(
            weightKg = profile.currentWeightKg,
            ageYears = profile.ageYears,
            heightCm = profile.heightCm,
            activityLevel = profile.activityLevel,
            sex = profile.sex
        )
        profileDao.upsertGoals(
            currentGoals.copy(
                id = 1,
                waterGoalMl = calc.goalMl,
                autoWaterGoal = true,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        refreshWidgetSafely()
        rescheduleRemindersSafely()
        return calc.goalMl
    }

    suspend fun updateFluidGoalSettings(
        manualGoalMl: Int? = null,
        autoWaterGoal: Boolean? = null,
        fluidUnit: FluidUnit? = null
    ) {
        val current = profileDao.getGoalsOnce() ?: NutritionGoalsEntity()
        val nextAuto = autoWaterGoal ?: current.autoWaterGoal
        val nextGoalMl = when {
            manualGoalMl != null -> manualGoalMl.coerceIn(HydrationCalculator.MIN_GOAL_ML, HydrationCalculator.MAX_GOAL_ML)
            nextAuto -> {
                val p = profileDao.getProfileOnce() ?: UserProfileEntity()
                HydrationCalculator.calculateIndividualGoal(
                    weightKg = p.currentWeightKg,
                    ageYears = p.ageYears,
                    heightCm = p.heightCm,
                    activityLevel = p.activityLevel,
                    sex = p.sex
                ).goalMl
            }
            else -> current.waterGoalMl
        }
        profileDao.upsertGoals(
            current.copy(
                id = 1,
                waterGoalMl = nextGoalMl,
                autoWaterGoal = nextAuto,
                fluidUnit = fluidUnit ?: current.fluidUnit,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        refreshWidgetSafely()
        rescheduleRemindersSafely()
    }

    suspend fun updateAppSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        val current = profileDao.getAppSettingsOnce() ?: AppSettingsEntity()
        profileDao.upsertAppSettings(transform(current))
        rescheduleRemindersSafely()
    }

    suspend fun updateThemeSettings(transform: (ThemeSettingsEntity) -> ThemeSettingsEntity) {
        val current = profileDao.getThemeSettingsOnce() ?: ThemeSettingsEntity()
        profileDao.upsertThemeSettings(transform(current))
    }

    // --- Meals & Diary ---
    fun observeMeals(): Flow<List<MealEntity>> = diaryDao.observeAllMeals()

    fun observeLoggedDatesInRange(startDay: Long, endDay: Long): Flow<Set<Long>> =
        combine(
            diaryDao.observeDatesWithMealEntries(startDay, endDay),
            hydrationBodyDao.observeDatesWithWaterEntries(startDay, endDay)
        ) { mealDays, waterDays ->
            (mealDays + waterDays).toSet()
        }

    fun observeDiaryForDate(epochDay: Long): Flow<List<DiaryEntryDisplay>> =
        combine(
            diaryDao.observeEntriesForDate(epochDay),
            foodDao.observeAllFoods()
        ) { entries, foods ->
            val foodMap = foods.associateBy { it.id }
            entries.map { e ->
                val f = e.foodId?.let { foodMap[it] }
                DiaryEntryDisplay(
                    entry = e,
                    displayNameRu = e.customLabel ?: f?.nameRu ?: "Продукт",
                    displayNameEn = e.customLabel ?: f?.nameEn ?: "Food",
                    brandName = f?.brandName
                )
            }
        }

    suspend fun logFoodEntry(
        dateEpochDay: Long,
        mealId: Long,
        food: FoodEntity,
        grams: Double,
        preparationState: PreparationState,
        customYieldFactor: Double? = null
    ) {
        val yieldFactor = customYieldFactor ?: when (preparationState) {
            PreparationState.RAW -> 1.0
            PreparationState.BOILED -> food.defaultBoiledYield
            PreparationState.FRIED -> food.defaultFriedYield
            PreparationState.BAKED -> food.defaultBakedYield
            PreparationState.COOKED -> food.defaultBoiledYield
            PreparationState.CUSTOM -> 1.0
        }
        val macros = CookingWeightCalculator.calculateEntryMacros(
            loggedGrams = grams,
            caloriesPer100g = food.caloriesPer100g,
            proteinPer100g = food.proteinPer100g,
            fatPer100g = food.fatPer100g,
            carbsPer100g = food.carbsPer100g,
            preparationState = preparationState,
            yieldFactor = yieldFactor,
            foodCardIsAlreadyCooked = food.isAlreadyCooked
        )
        diaryDao.insertEntry(
            MealEntryEntity(
                dateEpochDay = dateEpochDay,
                mealId = mealId,
                foodId = food.id,
                loggedGrams = grams,
                preparationState = preparationState,
                yieldFactor = yieldFactor,
                calories = macros.calories,
                protein = macros.protein,
                fat = macros.fat,
                carbs = macros.carbs
            )
        )
        val prevRecent = foodDao.getRecent(food.id)
        foodDao.upsertRecent(
            RecentFoodEntity(
                foodId = food.id,
                lastUsedAtEpochMs = System.currentTimeMillis(),
                useCount = (prevRecent?.useCount ?: 0) + 1
            )
        )
        refreshWidgetSafely()
        rescheduleRemindersSafely()
    }

    suspend fun logQuickAddEntry(
        dateEpochDay: Long,
        mealId: Long,
        label: String,
        calories: Double,
        protein: Double,
        fat: Double,
        carbs: Double
    ) {
        diaryDao.insertEntry(
            MealEntryEntity(
                dateEpochDay = dateEpochDay,
                mealId = mealId,
                foodId = null,
                customLabel = label.ifBlank { null },
                loggedGrams = 100.0,
                preparationState = PreparationState.COOKED,
                yieldFactor = 1.0,
                calories = calories.coerceAtLeast(0.0),
                protein = protein.coerceAtLeast(0.0),
                fat = fat.coerceAtLeast(0.0),
                carbs = carbs.coerceAtLeast(0.0)
            )
        )
        refreshWidgetSafely()
        rescheduleRemindersSafely()
    }

    suspend fun deleteDiaryEntry(entryId: Long) {
        diaryDao.deleteEntryById(entryId)
        refreshWidgetSafely()
        rescheduleRemindersSafely()
    }

    suspend fun moveDiaryEntry(entryId: Long, targetMealId: Long) {
        diaryDao.moveEntryToMeal(entryId, targetMealId)
        refreshWidgetSafely()
        rescheduleRemindersSafely()
    }

    suspend fun copyPreviousMeal(sourceDate: Long, sourceMealId: Long, targetDate: Long, targetMealId: Long): Int {
        val count = diaryDao.copyMealFromDate(sourceDate, sourceMealId, targetDate, targetMealId)
        refreshWidgetSafely()
        rescheduleRemindersSafely()
        return count
    }

    suspend fun copyDayToDate(sourceDate: Long, targetDate: Long): Int {
        val count = diaryDao.copyWholeDay(sourceDate, targetDate)
        refreshWidgetSafely()
        rescheduleRemindersSafely()
        return count
    }

    suspend fun addCustomMeal(name: String, time: String, sharePct: Int) {
        val meals = diaryDao.getAllMealsOnce()
        val nextOrder = (meals.maxOfOrNull { it.sortOrder } ?: 0) + 1
        diaryDao.insertMeal(
            MealEntity(
                code = "custom_${System.currentTimeMillis()}",
                nameRu = name,
                nameEn = name,
                sortOrder = nextOrder,
                targetCalorieSharePct = sharePct.coerceIn(0, 100),
                scheduledTime = time,
                isDefault = false,
                reminderEnabled = false
            )
        )
        rescheduleRemindersSafely()
    }

    suspend fun updateMeal(meal: MealEntity) {
        diaryDao.updateMeal(meal)
        rescheduleRemindersSafely()
    }

    suspend fun deleteMeal(meal: MealEntity) {
        diaryDao.deleteMeal(meal)
        rescheduleRemindersSafely()
    }

    // --- Foods, Search, Barcode ---
    fun observeAllFoods(): Flow<List<FoodEntity>> = foodDao.observeAllFoods()
    fun observeFavoriteIds(): Flow<Set<Long>> = foodDao.observeFavoriteIds().map { it.toSet() }
    fun observeFavoriteFoods(): Flow<List<FoodEntity>> = foodDao.observeFavoriteFoods()
    fun observeRecentFoods(): Flow<List<FoodEntity>> = foodDao.observeRecentFoods()
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>> = foodDao.observeSearchHistory()

    suspend fun recordSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        foodDao.upsertSearchHistory(SearchHistoryEntity(query = clean, lastUsedAtEpochMs = System.currentTimeMillis()))
    }

    suspend fun clearSearchHistory() = foodDao.clearSearchHistory()

    suspend fun toggleFavorite(foodId: Long, currentlyFavorite: Boolean) {
        if (currentlyFavorite) foodDao.removeFavorite(foodId)
        else foodDao.addFavorite(FavoriteFoodEntity(foodId = foodId))
    }

    suspend fun searchLocalFoods(query: String): List<FoodEntity> = withContext(Dispatchers.Default) {
        val all = foodDao.getAllFoodsOnce()
        if (query.isBlank()) return@withContext all
        val barcodes = foodDao.getAllBarcodesOnce().groupBy { it.foodId }
        all.mapNotNull { f ->
            val code = barcodes[f.id]?.firstOrNull()?.barcode
            val score = FoodSearchMatcher.scoreMatch(query, f.nameRu, f.nameEn, f.brandName, code)
            if (score > 0) f to score else null
        }.sortedByDescending { it.second }.map { it.first }
    }

    suspend fun searchOnlineFoods(query: String, page: Int = 1): Result<List<FoodEntity>> {
        recordSearchHistory(query)
        val res = externalFoodSource.search(query, limit = 20, page = page)
        return res.map { list ->
            list.map { cacheRemoteFood(it) }
        }
    }

    suspend fun getFoodFiberPer100g(foodId: Long): Double? {
        val nutrients = foodDao.getNutrientsForFood(foodId)
        val fiber = nutrients.firstOrNull { it.nutrientCode == "fiber" } ?: return null
        return when (fiber.status) {
            NutrientValueStatus.KNOWN -> fiber.amountPer100g
            NutrientValueStatus.ZERO -> 0.0
            NutrientValueStatus.UNKNOWN -> null
        }
    }

    suspend fun lookupBarcode(barcode: String): Pair<FoodEntity?, Boolean> {
        val detailed = lookupBarcodeDetailed(barcode)
        return detailed.food to detailed.fromRemote
    }

    suspend fun lookupBarcodeDetailed(rawBarcode: String): BarcodeLookupResult {
        val normalized = BarcodeNormalizer.normalize(rawBarcode)
        val cleanCode = normalized?.normalizedValue ?: rawBarcode.trim()
        val candidates = normalized?.lookupCandidates ?: listOf(cleanCode).filter { it.isNotEmpty() }
        val format = normalized?.format ?: RetailBarcodeFormat.UNKNOWN
        val validCheck = normalized?.isValidCheckDigit ?: false

        if (candidates.isEmpty()) {
            return BarcodeLookupResult(null, false, rawBarcode, "", format, false, false)
        }

        // 1. Local DB check across all normalized GTIN candidates (preserving leading zeros)
        val local = foodDao.findFoodByBarcodeCandidates(candidates)
        if (local != null) {
            return BarcodeLookupResult(local, false, rawBarcode, cleanCode, format, validCheck, false)
        }

        // 2. Remote Open Food Facts API v2 check
        val remoteResult = externalFoodSource.lookupByBarcode(cleanCode)
        val remoteFood = remoteResult.getOrNull()
        if (remoteFood != null) {
            val cached = cacheRemoteFood(remoteFood)
            // Also index the exact scanned code if different from OFF canonical code
            if (cleanCode.isNotEmpty() && foodDao.findFoodByBarcode(cleanCode) == null) {
                foodDao.insertBarcode(FoodBarcodeEntity(foodId = cached.id, barcode = cleanCode))
            }
            return BarcodeLookupResult(cached, true, rawBarcode, cleanCode, format, validCheck, false)
        }

        return BarcodeLookupResult(
            food = null,
            fromRemote = false,
            rawCode = rawBarcode,
            normalizedCode = cleanCode,
            format = format,
            isValidCheckDigit = validCheck,
            networkError = remoteResult.isFailure
        )
    }

    /**
     * Non-destructive bulk import with duplicate detection (by barcode or normalized name+brand).
     * Never overwrites user custom foods (FoodSource.USER_CUSTOM).
     */
    suspend fun bulkImportFoods(items: List<RemoteFoodResult>): Int {
        var imported = 0
        for (item in items) {
            val existingByBarcode = item.barcode?.let { code ->
                val cands = BarcodeNormalizer.normalize(code)?.lookupCandidates ?: listOf(code.trim())
                foodDao.findFoodByBarcodeCandidates(cands)
            }
            if (existingByBarcode != null) continue
            val normName = item.food.nameRu.trim().lowercase()
            val normBrand = item.food.brandName?.trim()?.lowercase().orEmpty()
            val duplicate = foodDao.getAllFoodsOnce().firstOrNull { f ->
                f.nameRu.trim().lowercase() == normName &&
                    f.brandName?.trim()?.lowercase().orEmpty() == normBrand
            }
            if (duplicate != null) continue
            cacheRemoteFood(item)
            imported++
        }
        return imported
    }

    private suspend fun cacheRemoteFood(remote: RemoteFoodResult): FoodEntity {
        val existingByBarcode = remote.barcode?.let { foodDao.findFoodByBarcode(it) }
        if (existingByBarcode != null) return existingByBarcode

        // Deduplicate by normalized name + brand to prevent duplicates on repeated imports
        val normName = remote.food.nameRu.trim().lowercase()
        val normBrand = remote.food.brandName?.trim()?.lowercase().orEmpty()
        val existingMatch = foodDao.getAllFoodsOnce().firstOrNull { f ->
            f.nameRu.trim().lowercase() == normName &&
                f.brandName?.trim()?.lowercase().orEmpty() == normBrand
        }
        if (existingMatch != null) {
            remote.barcode?.let { code ->
                if (foodDao.findFoodByBarcode(code) == null) {
                    foodDao.insertBarcode(FoodBarcodeEntity(foodId = existingMatch.id, barcode = code))
                }
            }
            return existingMatch
        }

        val id = foodDao.insertFood(remote.food)
        remote.barcode?.let {
            foodDao.insertBarcode(FoodBarcodeEntity(foodId = id, barcode = it))
        }
        if (remote.nutrients.isNotEmpty()) {
            foodDao.insertFoodNutrients(remote.nutrients.map { it.copy(foodId = id) })
        }
        return remote.food.copy(id = id)
    }

    suspend fun createCustomFood(
        name: String,
        brand: String?,
        barcode: String?,
        calories: Double,
        protein: Double,
        fat: Double,
        carbs: Double,
        servingGrams: Double,
        fiber: Double? = null,
        sugar: Double? = null,
        sodiumMg: Double? = null,
        saltGrams: Double? = null
    ): FoodEntity {
        val brandId = brand?.takeIf { it.isNotBlank() }?.let { b ->
            foodDao.findBrandByName(b)?.id ?: foodDao.insertBrand(FoodBrandEntity(name = b))
        }
        val extraCount = listOfNotNull(fiber, sugar, sodiumMg ?: saltGrams).size
        val completeness = (0.25f + extraCount * 0.12f).coerceAtMost(0.85f)
        val food = FoodEntity(
            nameRu = name,
            nameEn = name,
            brandId = brandId,
            brandName = brand?.takeIf { it.isNotBlank() },
            category = "Custom",
            caloriesPer100g = calories,
            proteinPer100g = protein,
            fatPer100g = fat,
            carbsPer100g = carbs,
            defaultServingGrams = servingGrams.coerceAtLeast(1.0),
            isAlreadyCooked = true,
            source = FoodSource.USER_CUSTOM,
            sourceReference = "User Local",
            completenessScore = completeness,
            confidenceScore = 1.0f,
            moderationStatus = "LOCAL_DRAFT"
        )
        val id = foodDao.insertFood(food)
        barcode?.takeIf { it.isNotBlank() }?.let {
            foodDao.insertBarcode(FoodBarcodeEntity(foodId = id, barcode = it.trim()))
        }
        val extra = mutableListOf<FoodNutrientEntity>()
        fiber?.let { extra.add(FoodNutrientEntity(id, "fiber", it, if (it == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN)) }
        sugar?.let { extra.add(FoodNutrientEntity(id, "sugar", it, if (it == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN)) }

        val pair = SaltSodiumConverter.resolvePair(
            saltGrams = saltGrams,
            saltStatus = if (saltGrams == null) NutrientValueStatus.UNKNOWN else if (saltGrams == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN,
            sodiumMg = sodiumMg,
            sodiumStatus = if (sodiumMg == null) NutrientValueStatus.UNKNOWN else if (sodiumMg == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN
        )
        if (pair.saltStatus != NutrientValueStatus.UNKNOWN && pair.saltGrams != null) {
            extra.add(FoodNutrientEntity(id, "salt", pair.saltGrams, pair.saltStatus))
        }
        if (pair.sodiumStatus != NutrientValueStatus.UNKNOWN && pair.sodiumMg != null) {
            extra.add(FoodNutrientEntity(id, "sodium", pair.sodiumMg, pair.sodiumStatus))
        }
        if (extra.isNotEmpty()) foodDao.insertFoodNutrients(extra)
        return food.copy(id = id)
    }

    suspend fun getNutrientsForFood(foodId: Long): Map<String, FoodNutrientEntity> =
        foodDao.getNutrientsForFood(foodId).associateBy { it.nutrientCode }

    // --- Biochemical Analysis (includes Salt & Sodium with user's custom salt goal) ---
    fun observeBiochemicalForDate(epochDay: Long): Flow<List<DailyNutrientSummary>> =
        combine(
            foodDao.observeAllNutrients(),
            diaryDao.observeEntriesForDate(epochDay),
            foodDao.observeAllFoods(),
            observeGoals()
        ) { nutrientDefs, entries, foods, goals ->
            val foodMap = foods.associateBy { it.id }
            val foodIds = entries.mapNotNull { it.foodId }.distinct()
            val allFoodNutrients = if (foodIds.isEmpty()) emptyList()
            else foodDao.getNutrientsForFoods(foodIds)
            val byFoodId = allFoodNutrients.groupBy { it.foodId }

            val defs = nutrientDefs.map {
                NutrientDefinition(it.code, it.nameEn, it.nameRu, it.unit, it.category, it.dailyReference, it.referenceSource)
            }
            val inputs = entries.map { entry ->
                val f = entry.foodId?.let { foodMap[it] }
                val effectiveGrams = CookingWeightCalculator.rawEquivalentGrams(
                    loggedGrams = entry.loggedGrams,
                    preparationState = entry.preparationState,
                    yieldFactor = entry.yieldFactor,
                    foodCardIsAlreadyCooked = f?.isAlreadyCooked ?: true
                )
                val map = entry.foodId?.let { fid ->
                    byFoodId[fid].orEmpty().associate { fn ->
                        fn.nutrientCode to NutrientSnapshot(fn.nutrientCode, fn.amountPer100g, fn.status)
                    }
                }.orEmpty()
                LoggedItemNutrientInput(effectiveGrams = effectiveGrams, nutrientsPer100g = map)
            }
            BiochemicalAnalyzer.analyze(defs, inputs, customSaltGoalGrams = goals.saltGoalGrams)
        }

    // --- Recipes ---
    fun observeRecipes(): Flow<List<RecipeEntity>> = recipeDao.observeAllRecipes()

    suspend fun saveRecipe(
        name: String,
        method: PreparationState,
        servings: Int,
        finalCookedGrams: Double?,
        ingredients: List<Pair<FoodEntity, Double>>
    ): RecipeEntity {
        val foodIds = ingredients.map { it.first.id }.distinct()
        val nutrientsByFood = if (foodIds.isEmpty()) emptyMap()
        else foodDao.getNutrientsForFoods(foodIds).groupBy { it.foodId }

        val calcInputs = ingredients.map { (food, grams) ->
            val rawMap = nutrientsByFood[food.id].orEmpty().associate {
                it.nutrientCode to NutrientSnapshot(it.nutrientCode, it.amountPer100g, it.status)
            }.toMutableMap()
            val saltSnap = rawMap["salt"]
            val sodiumSnap = rawMap["sodium"]
            val pair = SaltSodiumConverter.resolvePair(
                saltGrams = saltSnap?.amount,
                saltStatus = saltSnap?.status ?: NutrientValueStatus.UNKNOWN,
                sodiumMg = sodiumSnap?.amount,
                sodiumStatus = sodiumSnap?.status ?: NutrientValueStatus.UNKNOWN
            )
            if (pair.saltStatus != NutrientValueStatus.UNKNOWN) {
                rawMap["salt"] = NutrientSnapshot("salt", pair.saltGrams, pair.saltStatus)
            }
            if (pair.sodiumStatus != NutrientValueStatus.UNKNOWN) {
                rawMap["sodium"] = NutrientSnapshot("sodium", pair.sodiumMg, pair.sodiumStatus)
            }
            RecipeIngredientInput(
                foodId = food.id,
                rawGrams = grams,
                caloriesPer100g = food.caloriesPer100g,
                proteinPer100g = food.proteinPer100g,
                fatPer100g = food.fatPer100g,
                carbsPer100g = food.carbsPer100g,
                nutrientsPer100g = rawMap,
                alreadyCooked = food.isAlreadyCooked
            )
        }
        val calc = CookingWeightCalculator.calculateRecipe(calcInputs, finalCookedGrams, servings)

        val linkedFoodId = foodDao.insertFood(
            FoodEntity(
                nameRu = name,
                nameEn = name,
                category = "Recipes",
                caloriesPer100g = calc.per100gCooked.calories,
                proteinPer100g = calc.per100gCooked.protein,
                fatPer100g = calc.per100gCooked.fat,
                carbsPer100g = calc.per100gCooked.carbs,
                defaultServingGrams = calc.finalCookedGrams / calc.servings,
                isAlreadyCooked = true,
                source = FoodSource.USER_RECIPE,
                sourceReference = "User Recipe",
                completenessScore = 0.7f,
                confidenceScore = 0.95f
            )
        )
        val foodNutrientRows = calc.per100gNutrients.values.map {
            FoodNutrientEntity(linkedFoodId, it.nutrientCode, it.amount, it.status)
        }
        if (foodNutrientRows.isNotEmpty()) foodDao.insertFoodNutrients(foodNutrientRows)

        val entity = RecipeEntity(
            name = name,
            cookingMethod = method,
            servings = calc.servings,
            totalRawGrams = calc.totalRawGrams,
            finalCookedGrams = calc.finalCookedGrams,
            yieldFactor = calc.yieldFactor,
            caloriesPer100g = calc.per100gCooked.calories,
            proteinPer100g = calc.per100gCooked.protein,
            fatPer100g = calc.per100gCooked.fat,
            carbsPer100g = calc.per100gCooked.carbs,
            linkedFoodId = linkedFoodId
        )
        val savedId = recipeDao.saveRecipeWithIngredients(
            entity,
            ingredients.map { (f, g) -> RecipeIngredientEntity(recipeId = 0, foodId = f.id, rawGrams = g) }
        )
        return entity.copy(id = savedId)
    }

    suspend fun deleteRecipe(recipeId: Long) = recipeDao.deleteRecipeById(recipeId)

    suspend fun logRecipeToMeal(recipe: RecipeEntity, dateEpochDay: Long, mealId: Long, servingsCount: Double) {
        val grams = (recipe.finalCookedGrams / recipe.servings.coerceAtLeast(1)) * servingsCount
        val linkedFood = recipe.linkedFoodId?.let { foodDao.getFoodById(it) }
        if (linkedFood != null) {
            logFoodEntry(dateEpochDay, mealId, linkedFood, grams, PreparationState.COOKED, 1.0)
        } else {
            val scale = grams / 100.0
            logQuickAddEntry(
                dateEpochDay, mealId, recipe.name,
                recipe.caloriesPer100g * scale,
                recipe.proteinPer100g * scale,
                recipe.fatPer100g * scale,
                recipe.carbsPer100g * scale
            )
        }
    }

    // --- Hydration & Custom Beverages (Single Source of Truth, Zero Double Counting) ---
    fun observeWaterForDate(epochDay: Long): Flow<List<WaterEntryEntity>> =
        hydrationBodyDao.observeWaterForDate(epochDay)

    fun observeWaterLast7Days(endEpochDay: Long): Flow<List<WaterEntryEntity>> =
        hydrationBodyDao.observeWaterInRange(endEpochDay - 6, endEpochDay)

    fun observeCustomBeverages(): Flow<List<CustomBeverageEntity>> =
        hydrationBodyDao.observeCustomBeverages()

    suspend fun saveCustomBeverage(beverage: CustomBeverageEntity): Long =
        hydrationBodyDao.insertCustomBeverage(beverage)

    suspend fun deleteCustomBeverage(id: Long) =
        hydrationBodyDao.deleteCustomBeverageById(id)

    suspend fun addWater(
        epochDay: Long,
        volumeMl: Int,
        beverageType: BeverageType,
        customName: String? = null,
        customCoefficient: Double? = null,
        kcalPer100Ml: Double? = null,
        proteinPer100Ml: Double? = null,
        fatPer100Ml: Double? = null,
        carbsPer100Ml: Double? = null,
        linkedFoodId: Long? = null,
        createdAtEpochMs: Long = System.currentTimeMillis()
    ) {
        val safeVol = volumeMl.coerceAtLeast(10)
        val k100 = (kcalPer100Ml ?: beverageType.defaultKcalPer100Ml).coerceAtLeast(0.0)
        val p100 = (proteinPer100Ml ?: beverageType.defaultProteinPer100Ml).coerceAtLeast(0.0)
        val f100 = (fatPer100Ml ?: beverageType.defaultFatPer100Ml).coerceAtLeast(0.0)
        val c100 = (carbsPer100Ml ?: beverageType.defaultCarbsPer100Ml).coerceAtLeast(0.0)
        val macros = HydrationCalculator.calculateDrinkMacros(safeVol, k100, p100, f100, c100)

        hydrationBodyDao.insertWater(
            WaterEntryEntity(
                dateEpochDay = epochDay,
                volumeMl = safeVol,
                beverageType = beverageType,
                customName = customName?.takeIf { it.isNotBlank() },
                customCoefficient = customCoefficient,
                calories = macros.calories,
                protein = macros.protein,
                fat = macros.fat,
                carbs = macros.carbs,
                caloriesPer100Ml = k100,
                proteinPer100Ml = p100,
                fatPer100Ml = f100,
                carbsPer100Ml = c100,
                linkedFoodId = linkedFoodId,
                createdAtEpochMs = createdAtEpochMs
            )
        )
        refreshWidgetSafely()
        rescheduleRemindersSafely()
    }

    suspend fun updateWater(
        existing: WaterEntryEntity,
        volumeMl: Int,
        beverageType: BeverageType,
        customName: String?,
        customCoefficient: Double?,
        kcalPer100Ml: Double,
        proteinPer100Ml: Double,
        fatPer100Ml: Double,
        carbsPer100Ml: Double
    ) {
        val safeVol = volumeMl.coerceAtLeast(10)
        val macros = HydrationCalculator.calculateDrinkMacros(
            safeVol, kcalPer100Ml, proteinPer100Ml, fatPer100Ml, carbsPer100Ml
        )
        hydrationBodyDao.updateWater(
            existing.copy(
                volumeMl = safeVol,
                beverageType = beverageType,
                customName = customName?.takeIf { it.isNotBlank() },
                customCoefficient = customCoefficient,
                calories = macros.calories,
                protein = macros.protein,
                fat = macros.fat,
                carbs = macros.carbs,
                caloriesPer100Ml = kcalPer100Ml.coerceAtLeast(0.0),
                proteinPer100Ml = proteinPer100Ml.coerceAtLeast(0.0),
                fatPer100Ml = fatPer100Ml.coerceAtLeast(0.0),
                carbsPer100Ml = carbsPer100Ml.coerceAtLeast(0.0)
            )
        )
        refreshWidgetSafely()
        rescheduleRemindersSafely()
    }

    suspend fun deleteWater(id: Long) {
        hydrationBodyDao.deleteWaterById(id)
        refreshWidgetSafely()
        rescheduleRemindersSafely()
    }

    fun observeWeights(): Flow<List<WeightEntryEntity>> = hydrationBodyDao.observeAllWeights()
    fun observeMeasurements(): Flow<List<BodyMeasurementEntity>> = hydrationBodyDao.observeAllMeasurements()

    suspend fun addWeight(epochDay: Long, weightKg: Double, note: String? = null) {
        hydrationBodyDao.insertWeight(WeightEntryEntity(dateEpochDay = epochDay, weightKg = weightKg, note = note))
        val profile = profileDao.getProfileOnce()
        if (profile != null) {
            profileDao.upsertProfile(profile.copy(currentWeightKg = weightKg))
            val goals = profileDao.getGoalsOnce()
            if (goals != null && goals.autoWaterGoal) {
                recalculateWaterGoalFromProfile()
            }
        }
    }

    suspend fun deleteWeight(id: Long) = hydrationBodyDao.deleteWeightById(id)

    suspend fun addMeasurement(entry: BodyMeasurementEntity) {
        hydrationBodyDao.insertMeasurement(entry)
    }

    suspend fun deleteMeasurement(id: Long) = hydrationBodyDao.deleteMeasurementById(id)

    // --- Export, Backup, Privacy ---
    suspend fun exportCsv(): File = exportManager.exportDiaryToCsv()
    suspend fun exportPdf(): File = exportManager.exportNutritionReportPdf()
    suspend fun createBackup(): File = exportManager.createJsonBackup()
    suspend fun restoreBackup(): Result<Int> = exportManager.restoreLatestJsonBackup()

    suspend fun clearAllUserData() {
        db.diaryDao().getAllEntriesOnce().forEach { db.diaryDao().deleteEntryById(it.id) }
        db.hydrationAndBodyDao().getAllWaterOnce().forEach { db.hydrationAndBodyDao().deleteWaterById(it.id) }
        db.hydrationAndBodyDao().getAllWeightsOnce().forEach { db.hydrationAndBodyDao().deleteWeightById(it.id) }
        db.hydrationAndBodyDao().getAllMeasurementsOnce().forEach { db.hydrationAndBodyDao().deleteMeasurementById(it.id) }
        db.recipeDao().getAllRecipesOnce().forEach { db.recipeDao().deleteRecipeById(it.id) }
        db.foodDao().clearSearchHistory()
        cryptoManager.clearAllSecrets()
        refreshWidgetSafely()
        rescheduleRemindersSafely()
    }

    private suspend fun refreshWidgetSafely() {
        runCatching { GrammWidget().updateAll(context) }
    }

    private suspend fun rescheduleRemindersSafely() {
        runCatching { ReminderNotificationHelper.rescheduleAll(context, db) }
    }
}
