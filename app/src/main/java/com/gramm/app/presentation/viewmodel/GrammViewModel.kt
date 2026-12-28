package com.gramm.app.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gramm.app.core.date.DateUtils
import com.gramm.app.core.icon.AppIconManager
import com.gramm.app.core.icon.AppIconVariant
import com.gramm.app.data.local.entity.*
import com.gramm.app.data.repository.DiaryEntryDisplay
import com.gramm.app.data.repository.GrammRepository
import com.gramm.app.domain.calculator.*
import com.gramm.app.domain.model.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import com.gramm.app.core.locale.AppLocaleManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

data class BarcodeLookupUiState(
    val isLoading: Boolean = false,
    val lastScannedCode: String = "",
    val normalizedCode: String = "",
    val formatLabel: String = "",
    val isValidCheckDigit: Boolean = true,
    val foundFood: FoodEntity? = null,
    val fromRemote: Boolean = false,
    val notFound: Boolean = false,
    val networkError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class GrammViewModel(
    val repository: GrammRepository
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(DateUtils.todayEpochDay())
    val selectedDate: StateFlow<Long> = _selectedDate.asStateFlow()

    val profile: StateFlow<UserProfileEntity> = repository.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfileEntity())

    val goals: StateFlow<NutritionGoalsEntity> = repository.observeGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NutritionGoalsEntity())

    val goalHistory: StateFlow<List<GoalHistoryEntity>> = repository.observeGoalHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appSettings: StateFlow<AppSettingsEntity> = repository.observeAppSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettingsEntity())

    val themeSettings: StateFlow<ThemeSettingsEntity> = repository.observeThemeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeSettingsEntity())

    val meals: StateFlow<List<MealEntity>> = repository.observeMeals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val diaryEntries: StateFlow<List<DiaryEntryDisplay>> = _selectedDate
        .flatMapLatest { repository.observeDiaryForDate(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val biochemicalSummary: StateFlow<List<DailyNutrientSummary>> = _selectedDate
        .flatMapLatest { repository.observeBiochemicalForDate(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val waterEntries: StateFlow<List<WaterEntryEntity>> = _selectedDate
        .flatMapLatest { repository.observeWaterForDate(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val waterLast7Days: StateFlow<List<WaterEntryEntity>> = _selectedDate
        .flatMapLatest { repository.observeWaterLast7Days(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customBeverages: StateFlow<List<CustomBeverageEntity>> = repository.observeCustomBeverages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Dates that have logged food or fluid entries within ±90 days of the selected date
     * (used for subtle activity indicators in the date strip and full calendar).
     */
    val loggedDatesAroundSelected: StateFlow<Set<Long>> = _selectedDate
        .flatMapLatest { center -> repository.observeLoggedDatesInRange(center - 90, center + 31) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val weightEntries: StateFlow<List<WeightEntryEntity>> = repository.observeWeights()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weightChangeForRecalcPrompt: StateFlow<Double?> = combine(profile, weightEntries) { p, weights ->
        val latestWeight = weights.lastOrNull()?.weightKg ?: return@combine null
        val baseline = p.lastRecalculatedWeightKg ?: p.currentWeightKg
        val delta = kotlin.math.abs(latestWeight - baseline)
        if (delta >= 2.0) latestWeight else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val bodyMeasurements: StateFlow<List<BodyMeasurementEntity>> = repository.observeMeasurements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFoods: StateFlow<List<FoodEntity>> = repository.observeAllFoods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteIds: StateFlow<Set<Long>> = repository.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val favoriteFoods: StateFlow<List<FoodEntity>> = repository.observeFavoriteFoods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentFoods: StateFlow<List<FoodEntity>> = repository.observeRecentFoods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = repository.observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recipes: StateFlow<List<RecipeEntity>> = repository.observeRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Search & Barcode states
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _localSearchResults = MutableStateFlow<List<FoodEntity>>(emptyList())
    val localSearchResults: StateFlow<List<FoodEntity>> = _localSearchResults.asStateFlow()

    private val _onlineSearchResults = MutableStateFlow<List<FoodEntity>>(emptyList())
    val onlineSearchResults: StateFlow<List<FoodEntity>> = _onlineSearchResults.asStateFlow()

    private val _isOnlineSearching = MutableStateFlow(false)
    val isOnlineSearching: StateFlow<Boolean> = _isOnlineSearching.asStateFlow()

    private val _onlineSearchError = MutableStateFlow<String?>(null)
    val onlineSearchError: StateFlow<String?> = _onlineSearchError.asStateFlow()

    private val _onlineSearchPage = MutableStateFlow(1)
    val onlineSearchPage: StateFlow<Int> = _onlineSearchPage.asStateFlow()

    private val _canLoadMoreOnline = MutableStateFlow(false)
    val canLoadMoreOnline: StateFlow<Boolean> = _canLoadMoreOnline.asStateFlow()

    private var onlineSearchJob: Job? = null

    private val _barcodeState = MutableStateFlow(BarcodeLookupUiState())
    val barcodeState: StateFlow<BarcodeLookupUiState> = _barcodeState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                _searchQuery.debounce(180L),
                allFoods
            ) { query, foods ->
                query to foods
            }.collectLatest { (query, foods) ->
                _localSearchResults.value = if (query.isBlank()) {
                    foods
                } else {
                    repository.searchLocalFoods(query)
                }
            }
        }
    }

    fun clearStatusBanner() { _statusBanner.value = null }
    fun postStatus(msg: String) { _statusBanner.value = msg }

    fun selectDate(epochDay: Long) { _selectedDate.value = epochDay }
    fun shiftDate(deltaDays: Long) { _selectedDate.value = DateUtils.shiftDays(_selectedDate.value, deltaDays) }
    fun selectToday() { _selectedDate.value = DateUtils.todayEpochDay() }

    fun selectLanguage(tag: String) {
        val normalized = AppLocaleManager.normalizeTag(tag)
        AppLocaleManager.applyLanguage(normalized)
        viewModelScope.launch {
            repository.updateAppSettings {
                it.copy(languageTag = normalized, languageManuallySelected = true)
            }
        }
    }

    fun markNotificationPermissionPrompted() {
        viewModelScope.launch {
            repository.updateAppSettings {
                it.copy(notificationPermissionPrompted = true)
            }
        }
    }

    suspend fun getFoodFiberPer100g(foodId: Long): Double? = repository.getFoodFiberPer100g(foodId)

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
        _onlineSearchError.value = null
        if (q.isBlank()) {
            _onlineSearchResults.value = emptyList()
            _onlineSearchPage.value = 1
            _canLoadMoreOnline.value = false
        }
    }

    fun recordSearchQuery(q: String) {
        viewModelScope.launch { repository.recordSearchHistory(q) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { repository.clearSearchHistory() }
    }

    fun runOnlineFoodSearch(loadMore: Boolean = false) {
        val q = _searchQuery.value.trim()
        if (q.length < 2) return
        val nextPage = if (loadMore) _onlineSearchPage.value + 1 else 1
        onlineSearchJob?.cancel()
        onlineSearchJob = viewModelScope.launch {
            _isOnlineSearching.value = true
            _onlineSearchError.value = null
            val res = repository.searchOnlineFoods(q, page = nextPage)
            _isOnlineSearching.value = false
            res.onSuccess { list ->
                _onlineSearchPage.value = nextPage
                _canLoadMoreOnline.value = list.size >= 15
                _onlineSearchResults.value = if (loadMore) {
                    (_onlineSearchResults.value + list).distinctBy { it.id }
                } else {
                    list
                }
            }.onFailure { err ->
                _onlineSearchError.value = err.message ?: "Offline"
            }
        }
    }

    fun lookupBarcode(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _barcodeState.value = BarcodeLookupUiState(isLoading = true, lastScannedCode = clean, normalizedCode = clean)
            val res = repository.lookupBarcodeDetailed(clean)
            _barcodeState.value = BarcodeLookupUiState(
                isLoading = false,
                lastScannedCode = res.rawCode,
                normalizedCode = res.normalizedCode,
                formatLabel = res.format.name.replace('_', '-'),
                isValidCheckDigit = res.isValidCheckDigit,
                foundFood = res.food,
                fromRemote = res.fromRemote,
                notFound = res.food == null,
                networkError = res.networkError
            )
        }
    }

    fun resetBarcodeState() { _barcodeState.value = BarcodeLookupUiState() }

    fun saveOnboardingDraft(profileEntity: UserProfileEntity, stepIndex: Int) {
        viewModelScope.launch {
            repository.saveOnboardingDraft(profileEntity, stepIndex)
        }
    }

    fun pauseOnboardingForLater(profileEntity: UserProfileEntity, stepIndex: Int) {
        viewModelScope.launch {
            repository.saveOnboardingDraft(profileEntity, stepIndex)
            repository.updateAppSettings { it.copy(onboardingCompleted = true) }
        }
    }

    fun reopenOnboarding() {
        viewModelScope.launch {
            repository.updateAppSettings { it.copy(onboardingCompleted = false) }
        }
    }

    fun completeOnboarding(
        profileEntity: UserProfileEntity,
        guestMode: Boolean,
        confirmedManualGoals: NutritionGoalsEntity? = null
    ) {
        viewModelScope.launch {
            val savedProfile = profileEntity.copy(isGuestMode = guestMode, onboardingDraftStep = 0)
            if (confirmedManualGoals != null) {
                repository.saveProfileAndRecalculateGoals(savedProfile, reason = "ONBOARDING")
                repository.saveManualGoals(confirmedManualGoals, reason = "ONBOARDING_MANUAL")
            } else {
                repository.saveProfileAndRecalculateGoals(savedProfile, reason = "ONBOARDING")
            }
            repository.updateAppSettings { it.copy(onboardingCompleted = true) }
        }
    }

    fun saveProfile(profileEntity: UserProfileEntity, forceRecalculate: Boolean = true) {
        viewModelScope.launch {
            repository.saveProfileAndRecalculateGoals(
                profile = profileEntity,
                reason = "PROFILE_UPDATE",
                respectExistingManualGoals = !forceRecalculate
            )
        }
    }

    fun applyWeightRecalculation(newWeightKg: Double) {
        viewModelScope.launch {
            val current = profile.value
            repository.saveProfileAndRecalculateGoals(
                profile = current.copy(currentWeightKg = newWeightKg),
                reason = "WEIGHT_UPDATE",
                respectExistingManualGoals = false
            )
        }
    }

    fun saveManualGoals(goalsEntity: NutritionGoalsEntity) {
        viewModelScope.launch { repository.saveManualGoals(goalsEntity) }
    }

    fun updateFluidGoalSettings(
        manualGoalMl: Int? = null,
        autoWaterGoal: Boolean? = null,
        fluidUnit: FluidUnit? = null
    ) {
        viewModelScope.launch {
            repository.updateFluidGoalSettings(manualGoalMl, autoWaterGoal, fluidUnit)
        }
    }

    fun recalculateFluidGoal() {
        viewModelScope.launch { repository.recalculateWaterGoalFromProfile() }
    }

    fun selectAppIcon(context: Context, variant: AppIconVariant, appliedMessage: String) {
        viewModelScope.launch {
            AppIconManager.applyIcon(context, variant)
            repository.updateAppSettings { it.copy(selectedAppIcon = variant.name) }
            postStatus(appliedMessage)
        }
    }

    fun logFood(
        mealId: Long,
        food: FoodEntity,
        grams: Double,
        prepState: PreparationState,
        customYield: Double? = null
    ) {
        viewModelScope.launch {
            if (_searchQuery.value.trim().length >= 2) {
                repository.recordSearchHistory(_searchQuery.value)
            }
            repository.logFoodEntry(_selectedDate.value, mealId, food, grams, prepState, customYield)
        }
    }

    fun logQuickAdd(mealId: Long, label: String, kcal: Double, p: Double, f: Double, c: Double) {
        viewModelScope.launch {
            repository.logQuickAddEntry(_selectedDate.value, mealId, label, kcal, p, f, c)
        }
    }

    fun deleteEntry(entryId: Long) {
        viewModelScope.launch { repository.deleteDiaryEntry(entryId) }
    }

    fun moveEntry(entryId: Long, targetMealId: Long) {
        viewModelScope.launch { repository.moveDiaryEntry(entryId, targetMealId) }
    }

    fun copyPreviousMeal(mealId: Long) {
        viewModelScope.launch {
            val yesterday = DateUtils.shiftDays(_selectedDate.value, -1)
            repository.copyPreviousMeal(yesterday, mealId, _selectedDate.value, mealId)
        }
    }

    fun addCustomMeal(name: String, time: String, sharePct: Int) {
        viewModelScope.launch { repository.addCustomMeal(name, time, sharePct) }
    }

    fun updateMeal(meal: MealEntity) {
        viewModelScope.launch { repository.updateMeal(meal) }
    }

    fun deleteMeal(meal: MealEntity) {
        viewModelScope.launch { repository.deleteMeal(meal) }
    }

    fun copyFromDay(sourceEpochDay: Long) {
        viewModelScope.launch {
            repository.copyDayToDate(sourceEpochDay, _selectedDate.value)
        }
    }

    fun toggleFavorite(foodId: Long) {
        viewModelScope.launch {
            val isFav = foodId in favoriteIds.value
            repository.toggleFavorite(foodId, isFav)
        }
    }

    fun createCustomFood(
        name: String,
        brand: String?,
        barcode: String?,
        calories: Double,
        protein: Double,
        fat: Double,
        carbs: Double,
        serving: Double,
        fiber: Double?,
        sugar: Double?,
        sodium: Double?,
        salt: Double? = null,
        onCreated: (FoodEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val created = repository.createCustomFood(
                name, brand, barcode, calories, protein, fat, carbs, serving, fiber, sugar, sodium, salt
            )
            onCreated(created)
        }
    }

    fun createCustomFoodAndLog(
        mealId: Long,
        name: String,
        brand: String?,
        barcode: String?,
        calories: Double,
        protein: Double,
        fat: Double,
        carbs: Double,
        servingGrams: Double
    ) {
        viewModelScope.launch {
            val created = repository.createCustomFood(
                name = name,
                brand = brand,
                barcode = barcode,
                calories = calories,
                protein = protein,
                fat = fat,
                carbs = carbs,
                servingGrams = servingGrams
            )
            repository.logFoodEntry(_selectedDate.value, mealId, created, servingGrams, PreparationState.RAW)
        }
    }

    // --- Hydration & Drinks ---
    fun addWater(
        volumeMl: Int,
        type: BeverageType,
        customName: String? = null,
        customCoef: Double? = null,
        kcalPer100Ml: Double? = null,
        proteinPer100Ml: Double? = null,
        fatPer100Ml: Double? = null,
        carbsPer100Ml: Double? = null,
        linkedFoodId: Long? = null
    ) {
        viewModelScope.launch {
            repository.addWater(
                epochDay = _selectedDate.value,
                volumeMl = volumeMl,
                beverageType = type,
                customName = customName,
                customCoefficient = customCoef,
                kcalPer100Ml = kcalPer100Ml,
                proteinPer100Ml = proteinPer100Ml,
                fatPer100Ml = fatPer100Ml,
                carbsPer100Ml = carbsPer100Ml,
                linkedFoodId = linkedFoodId
            )
        }
    }

    fun updateWater(
        existing: WaterEntryEntity,
        volumeMl: Int,
        type: BeverageType,
        customName: String?,
        customCoef: Double?,
        kcalPer100Ml: Double,
        proteinPer100Ml: Double,
        fatPer100Ml: Double,
        carbsPer100Ml: Double
    ) {
        viewModelScope.launch {
            repository.updateWater(
                existing, volumeMl, type, customName, customCoef,
                kcalPer100Ml, proteinPer100Ml, fatPer100Ml, carbsPer100Ml
            )
        }
    }

    fun deleteWater(id: Long) {
        viewModelScope.launch { repository.deleteWater(id) }
    }

    fun saveCustomBeverage(beverage: CustomBeverageEntity) {
        viewModelScope.launch { repository.saveCustomBeverage(beverage) }
    }

    fun deleteCustomBeverage(id: Long) {
        viewModelScope.launch { repository.deleteCustomBeverage(id) }
    }

    // --- Notifications temporary mute ---
    fun muteNotificationsForHours(hours: Int) {
        val until = System.currentTimeMillis() + hours * 3_600_000L
        updateSettings { it.copy(notificationsMutedUntilEpochMs = until) }
    }

    fun muteNotificationsUntilTomorrow() {
        val tomorrowStart = LocalDate.now().plusDays(1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        updateSettings { it.copy(notificationsMutedUntilEpochMs = tomorrowStart) }
    }

    fun clearNotificationMute() {
        updateSettings { it.copy(notificationsMutedUntilEpochMs = 0L) }
    }

    // --- Body & Recipes ---
    fun addWeight(weightKg: Double, note: String? = null) {
        viewModelScope.launch { repository.addWeight(_selectedDate.value, weightKg, note) }
    }

    fun deleteWeight(id: Long) {
        viewModelScope.launch { repository.deleteWeight(id) }
    }

    fun addBodyMeasurement(entry: BodyMeasurementEntity) {
        viewModelScope.launch { repository.addMeasurement(entry) }
    }

    fun deleteBodyMeasurement(id: Long) {
        viewModelScope.launch { repository.deleteMeasurement(id) }
    }

    fun saveRecipe(
        name: String,
        method: PreparationState,
        servings: Int,
        finalCookedGrams: Double?,
        ingredients: List<Pair<FoodEntity, Double>>,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveRecipe(name, method, servings, finalCookedGrams, ingredients)
            onSaved()
        }
    }

    fun deleteRecipe(id: Long) {
        viewModelScope.launch { repository.deleteRecipe(id) }
    }

    fun logRecipe(recipe: RecipeEntity, mealId: Long, servings: Double) {
        viewModelScope.launch { repository.logRecipeToMeal(recipe, _selectedDate.value, mealId, servings) }
    }

    fun updateTheme(transform: (ThemeSettingsEntity) -> ThemeSettingsEntity) {
        viewModelScope.launch { repository.updateThemeSettings(transform) }
    }

    fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        viewModelScope.launch { repository.updateAppSettings(transform) }
    }

    fun exportCsv(onReady: (File) -> Unit) {
        viewModelScope.launch { onReady(repository.exportCsv()) }
    }

    fun exportPdf(onReady: (File) -> Unit) {
        viewModelScope.launch { onReady(repository.exportPdf()) }
    }

    fun createBackup(onReady: (File) -> Unit) {
        viewModelScope.launch { onReady(repository.createBackup()) }
    }

    fun restoreBackup(onDone: (Result<Int>) -> Unit) {
        viewModelScope.launch { onDone(repository.restoreBackup()) }
    }

    fun clearAllUserData() {
        viewModelScope.launch { repository.clearAllUserData() }
    }

    class Factory(
        private val repository: GrammRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GrammViewModel(repository) as T
    }
}
