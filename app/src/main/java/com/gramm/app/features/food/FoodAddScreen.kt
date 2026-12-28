package com.gramm.app.features.food

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gramm.app.R
import com.gramm.app.data.local.entity.FoodEntity
import com.gramm.app.domain.calculator.CookingWeightCalculator
import com.gramm.app.domain.calculator.SaltSodiumConverter
import com.gramm.app.core.locale.AppLocaleManager
import com.gramm.app.domain.model.FoodSource
import com.gramm.app.domain.model.PreparationState
import com.gramm.app.presentation.components.GrammSurfaceCard
import com.gramm.app.presentation.viewmodel.GrammViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FoodAddScreen(
    viewModel: GrammViewModel,
    initialMealId: Long?,
    onBack: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenRecipes: () -> Unit
) {
    val meals by viewModel.meals.collectAsState()
    val visibleMeals = meals.filter { !it.isHidden }
    var selectedMealId by remember(initialMealId, visibleMeals) {
        mutableLongStateOf(initialMealId ?: visibleMeals.firstOrNull()?.id ?: 1L)
    }

    val searchQuery by viewModel.searchQuery.collectAsState()
    val localResults by viewModel.localSearchResults.collectAsState()
    val onlineResults by viewModel.onlineSearchResults.collectAsState()
    val isOnlineSearching by viewModel.isOnlineSearching.collectAsState()
    val onlineError by viewModel.onlineSearchError.collectAsState()
    val favorites by viewModel.favoriteFoods.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val recents by viewModel.recentFoods.collectAsState()
    val searchHistory by viewModel.searchHistory.collectAsState()
    val recipes by viewModel.recipes.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    val canLoadMoreOnline by viewModel.canLoadMoreOnline.collectAsState()
    val isRussian = AppLocaleManager.isRussianActive(settings.languageTag)
    var sourceFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Local, 2=Custom, 3=Online

    var selectedTab by remember { mutableIntStateOf(0) }
    var foodToLog by remember { mutableStateOf<FoodEntity?>(null) }
    var showCreateFoodDialog by remember { mutableStateOf(false) }

    var quickLabel by remember { mutableStateOf("") }
    var quickKcal by remember { mutableStateOf("") }
    var quickP by remember { mutableStateOf("") }
    var quickF by remember { mutableStateOf("") }
    var quickC by remember { mutableStateOf("") }

    val addedMsg = stringResource(R.string.food_added_to_meal)
    val quickAddedMsg = stringResource(R.string.food_quick_added)
    val unitKcal = stringResource(R.string.unit_kcal)
    val unitG = stringResource(R.string.unit_g)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.food_search_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(onClick = onOpenScanner) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = stringResource(R.string.food_scan_barcode))
                    }
                    IconButton(onClick = { showCreateFoodDialog = true }) {
                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = stringResource(R.string.food_create_custom))
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(
                selectedTabIndex = visibleMeals.indexOfFirst { it.id == selectedMealId }.coerceAtLeast(0),
                edgePadding = 12.dp,
                divider = {}
            ) {
                visibleMeals.forEach { m ->
                    Tab(
                        selected = m.id == selectedMealId,
                        onClick = { selectedMealId = m.id },
                        text = { Text(if (isRussian) m.nameRu else m.nameEn) }
                    )
                }
            }

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(stringResource(R.string.food_tab_search)) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(stringResource(R.string.food_tab_favorites)) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(stringResource(R.string.food_tab_recent)) })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(stringResource(R.string.food_tab_recipes)) })
                Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text(stringResource(R.string.food_tab_quick)) })
            }

            when (selectedTab) {
                0 -> {
                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.updateSearchQuery(it) },
                            placeholder = { Text(stringResource(R.string.food_search_hint)) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = null)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = onOpenScanner,
                                leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, null, Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.food_scan_barcode)) }
                            )
                            AssistChip(
                                onClick = { showCreateFoodDialog = true },
                                leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.food_create_custom)) }
                            )
                        }

                        if (searchQuery.isBlank() && searchHistory.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.food_search_history),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = { viewModel.clearSearchHistory() },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text(stringResource(R.string.action_clear), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                searchHistory.take(8).forEach { h ->
                                    AssistChip(
                                        onClick = { viewModel.updateSearchQuery(h.query) },
                                        leadingIcon = { Icon(Icons.Rounded.History, null, Modifier.size(14.dp)) },
                                        label = { Text(h.query, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        if (searchQuery.length >= 2) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { viewModel.runOnlineFoodSearch() },
                                enabled = !isOnlineSearching,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (isOnlineSearching) stringResource(R.string.food_online_searching)
                                    else stringResource(R.string.food_online_search)
                                )
                            }
                        }

                        if (onlineError != null) {
                            Text(
                                stringResource(R.string.food_online_error),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            listOf(
                                0 to R.string.food_filter_all,
                                1 to R.string.food_filter_local,
                                2 to R.string.food_filter_custom,
                                3 to R.string.food_filter_online
                            ).forEach { (idx, labelRes) ->
                                FilterChip(
                                    selected = sourceFilter == idx,
                                    onClick = { sourceFilter = idx },
                                    label = { Text(stringResource(labelRes)) }
                                )
                            }
                        }

                        val combined = remember(localResults, onlineResults, searchQuery, sourceFilter) {
                            val base = if (searchQuery.isBlank()) localResults
                            else (localResults + onlineResults).distinctBy { it.id }
                            when (sourceFilter) {
                                1 -> base.filter { it.source == FoodSource.GRAMM_CURATED }
                                2 -> base.filter { it.source == FoodSource.USER_CUSTOM || it.source == FoodSource.USER_RECIPE }
                                3 -> base.filter { it.source == FoodSource.OPEN_FOOD_FACTS }
                                else -> base
                            }
                        }

                        if (combined.isEmpty() && searchQuery.isNotBlank()) {
                            Spacer(Modifier.height(16.dp))
                            Text(stringResource(R.string.food_no_results), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.food_try_online_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(combined, key = { it.id }) { food ->
                                    FoodRowItem(
                                        food = food,
                                        isRussian = isRussian,
                                        isFavorite = food.id in favoriteIds,
                                        onToggleFavorite = { viewModel.toggleFavorite(food.id) },
                                        onClick = { foodToLog = food }
                                    )
                                }
                                if (canLoadMoreOnline && searchQuery.length >= 2) {
                                    item(key = "load_more_online") {
                                        OutlinedButton(
                                            onClick = { viewModel.runOnlineFoodSearch(loadMore = true) },
                                            enabled = !isOnlineSearching,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                if (isOnlineSearching) stringResource(R.string.food_online_searching)
                                                else stringResource(R.string.food_online_load_more)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (favorites.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.food_favorites_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(favorites, key = { it.id }) { food ->
                                FoodRowItem(
                                    food = food,
                                    isRussian = isRussian,
                                    isFavorite = true,
                                    onToggleFavorite = { viewModel.toggleFavorite(food.id) },
                                    onClick = { foodToLog = food }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    if (recents.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.food_recent_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(recents, key = { it.id }) { food ->
                                FoodRowItem(
                                    food = food,
                                    isRussian = isRussian,
                                    isFavorite = food.id in favoriteIds,
                                    onToggleFavorite = { viewModel.toggleFavorite(food.id) },
                                    onClick = { foodToLog = food }
                                )
                            }
                        }
                    }
                }

                3 -> {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        Button(onClick = onOpenRecipes, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.recipes_create))
                        }
                        Spacer(Modifier.height(12.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recipes, key = { it.id }) { recipe ->
                                GrammSurfaceCard(onClick = {
                                    viewModel.logRecipe(recipe, selectedMealId, 1.0)
                                    viewModel.postStatus(addedMsg)
                                    onBack()
                                }) {
                                    Text(recipe.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${recipe.caloriesPer100g.roundToInt()} $unitKcal / 100 $unitG • " +
                                            stringResource(R.string.recipes_servings_fmt, recipe.servings, recipe.finalCookedGrams.roundToInt()),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                4 -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(stringResource(R.string.quick_add_title), style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = quickLabel,
                            onValueChange = { quickLabel = it },
                            label = { Text(stringResource(R.string.quick_add_name)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = quickKcal,
                            onValueChange = { quickKcal = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text(stringResource(R.string.dashboard_calories)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = quickP,
                                onValueChange = { quickP = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text(stringResource(R.string.macro_protein)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = quickF,
                                onValueChange = { quickF = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text(stringResource(R.string.macro_fat)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = quickC,
                                onValueChange = { quickC = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text(stringResource(R.string.macro_carbs)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                        Button(
                            enabled = (quickKcal.toDoubleOrNull() ?: 0.0) > 0.0,
                            onClick = {
                                viewModel.logQuickAdd(
                                    mealId = selectedMealId,
                                    label = quickLabel.trim(),
                                    kcal = quickKcal.toDoubleOrNull() ?: 0.0,
                                    p = quickP.toDoubleOrNull() ?: 0.0,
                                    f = quickF.toDoubleOrNull() ?: 0.0,
                                    c = quickC.toDoubleOrNull() ?: 0.0
                                )
                                viewModel.postStatus(quickAddedMsg)
                                onBack()
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text(stringResource(R.string.food_add_to_meal))
                        }
                    }
                }
            }
        }
    }

    foodToLog?.let { food ->
        var fiberPer100g by remember(food.id) { mutableStateOf<Double?>(null) }
        LaunchedEffect(food.id) {
            fiberPer100g = viewModel.getFoodFiberPer100g(food.id)
        }
        FoodLogBottomSheet(
            food = food,
            fiberPer100g = fiberPer100g,
            isRussian = isRussian,
            onDismiss = { foodToLog = null },
            onConfirm = { grams, prep, customYield ->
                viewModel.logFood(selectedMealId, food, grams, prep, customYield)
                viewModel.postStatus(addedMsg)
                foodToLog = null
                onBack()
            }
        )
    }

    if (showCreateFoodDialog) {
        CreateCustomFoodDialog(
            initialBarcode = "",
            onDismiss = { showCreateFoodDialog = false },
            onCreate = { name, brand, barcode, kcal, p, f, c, serving, fiber, sugar, sodium, salt ->
                viewModel.createCustomFood(
                    name, brand, barcode, kcal, p, f, c, serving, fiber, sugar, sodium, salt
                ) { created ->
                    showCreateFoodDialog = false
                    foodToLog = created
                }
            }
        )
    }
}

@Composable
private fun FoodRowItem(
    food: FoodEntity,
    isRussian: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val unitKcal = stringResource(R.string.unit_kcal)
    val pShort = stringResource(R.string.macro_p_short)
    val fShort = stringResource(R.string.macro_f_short)
    val cShort = stringResource(R.string.macro_c_short)

    GrammSurfaceCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(if (isRussian) food.nameRu else food.nameEn, style = MaterialTheme.typography.titleMedium)
                val subtitle = listOfNotNull(
                    food.brandName,
                    "${food.caloriesPer100g.roundToInt()} $unitKcal",
                    "$pShort ${food.proteinPer100g.roundToInt()}  $fShort ${food.fatPer100g.roundToInt()}  $cShort ${food.carbsPer100g.roundToInt()}"
                ).joinToString(" • ")
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${food.sourceReference} • ${(food.completenessScore * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = null,
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FoodLogBottomSheet(
    food: FoodEntity,
    fiberPer100g: Double? = null,
    isRussian: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Double, PreparationState, Double?) -> Unit
) {
    var gramsText by remember { mutableStateOf(food.defaultServingGrams.roundToInt().toString()) }
    var prepState by remember { mutableStateOf(if (food.isAlreadyCooked) PreparationState.COOKED else PreparationState.RAW) }
    var customYieldText by remember { mutableStateOf(food.defaultBoiledYield.toString()) }

    val unitG = stringResource(R.string.unit_g)
    val unitKcal = stringResource(R.string.unit_kcal)

    val grams = gramsText.toDoubleOrNull() ?: 0.0
    val yieldFactor = when (prepState) {
        PreparationState.RAW -> 1.0
        PreparationState.BOILED -> food.defaultBoiledYield
        PreparationState.FRIED -> food.defaultFriedYield
        PreparationState.BAKED -> food.defaultBakedYield
        PreparationState.COOKED -> food.defaultBoiledYield
        PreparationState.CUSTOM -> customYieldText.toDoubleOrNull() ?: 1.0
    }
    val preview = CookingWeightCalculator.calculateEntryMacros(
        loggedGrams = grams,
        caloriesPer100g = food.caloriesPer100g,
        proteinPer100g = food.proteinPer100g,
        fatPer100g = food.fatPer100g,
        carbsPer100g = food.carbsPer100g,
        preparationState = prepState,
        yieldFactor = yieldFactor,
        foodCardIsAlreadyCooked = food.isAlreadyCooked
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (isRussian) food.nameRu else food.nameEn, style = MaterialTheme.typography.titleLarge)
            Text(
                "${stringResource(R.string.food_source)}: ${food.sourceReference} • ${stringResource(R.string.food_completeness)}: ${(food.completenessScore * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = gramsText,
                onValueChange = { gramsText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(stringResource(R.string.food_grams_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(50, 100, 150, 200).forEach { preset ->
                    AssistChip(onClick = { gramsText = preset.toString() }, label = { Text("$preset $unitG") })
                }
            }

            if (!food.isAlreadyCooked) {
                Text(stringResource(R.string.food_prep_state), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        PreparationState.RAW to R.string.prep_raw,
                        PreparationState.BOILED to R.string.prep_boiled,
                        PreparationState.FRIED to R.string.prep_fried,
                        PreparationState.BAKED to R.string.prep_baked,
                        PreparationState.CUSTOM to R.string.prep_custom
                    ).forEach { (st, resId) ->
                        FilterChip(
                            selected = prepState == st,
                            onClick = { prepState = st },
                            label = { Text(stringResource(resId)) }
                        )
                    }
                }
                if (prepState == PreparationState.CUSTOM) {
                    OutlinedTextField(
                        value = customYieldText,
                        onValueChange = { customYieldText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.yield_factor_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                Text(
                    stringResource(R.string.yield_explanation),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            GrammSurfaceCard {
                Text(
                    "${preview.calories.roundToInt()} $unitKcal",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                val fiberStr = fiberPer100g?.let { f100 ->
                    val effFactor = if (food.isAlreadyCooked) grams / 100.0 else (grams / yieldFactor.coerceAtLeast(0.1)) / 100.0
                    "  •  ${stringResource(R.string.macro_fiber)}: ${String.format(Locale.US, "%.1f", (f100 * effFactor).coerceAtLeast(0.0))} $unitG"
                }.orEmpty()
                Text(
                    "${stringResource(R.string.macro_protein)}: ${String.format(Locale.US, "%.1f", preview.protein)} $unitG  •  " +
                        "${stringResource(R.string.macro_fat)}: ${String.format(Locale.US, "%.1f", preview.fat)} $unitG  •  " +
                        "${stringResource(R.string.macro_carbs)}: ${String.format(Locale.US, "%.1f", preview.carbs)} $unitG" +
                        fiberStr,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                enabled = grams > 0.0,
                onClick = { onConfirm(grams, prepState, if (prepState == PreparationState.CUSTOM) yieldFactor else null) },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(stringResource(R.string.food_add_to_meal))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun CreateCustomFoodDialog(
    initialBarcode: String,
    onDismiss: () -> Unit,
    onCreate: (String, String?, String?, Double, Double, Double, Double, Double, Double?, Double?, Double?, Double?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf(initialBarcode) }
    var kcal by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var f by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    var serving by remember { mutableStateOf("100") }
    var fiber by remember { mutableStateOf("") }
    var sugar by remember { mutableStateOf("") }
    var saltG by remember { mutableStateOf("") }
    var sodiumMg by remember { mutableStateOf("") }

    val pShort = stringResource(R.string.macro_p_short)
    val fShort = stringResource(R.string.macro_f_short)
    val cShort = stringResource(R.string.macro_c_short)
    val unitKcal = stringResource(R.string.unit_kcal)
    val unitG = stringResource(R.string.unit_g)
    val unitMg = stringResource(R.string.unit_mg)

    // Auto-preview derived counterpart when only one of Salt or Sodium is entered
    val saltVal = saltG.toDoubleOrNull()
    val sodiumVal = sodiumMg.toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.create_food_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.quick_add_name)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text(stringResource(R.string.food_brand_label)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text(stringResource(R.string.food_barcode_label)) },
                    singleLine = true
                )
                Text(stringResource(R.string.food_per_100g), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = kcal,
                        onValueChange = { kcal = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(unitKcal) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = serving,
                        onValueChange = { serving = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.food_serving_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = p,
                        onValueChange = { p = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(pShort) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = f,
                        onValueChange = { f = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(fShort) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = c,
                        onValueChange = { c = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(cShort) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = fiber,
                        onValueChange = { fiber = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.macro_fiber)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = sugar,
                        onValueChange = { sugar = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.macro_sugar)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = saltG,
                        onValueChange = { saltG = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("${stringResource(R.string.macro_salt)} ($unitG)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = sodiumMg,
                        onValueChange = { sodiumMg = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("${stringResource(R.string.macro_sodium)} ($unitMg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                if (saltVal != null && sodiumVal == null) {
                    val derivedSodium = SaltSodiumConverter.sodiumMgFromSaltGrams(saltVal).roundToInt()
                    Text(
                        "${stringResource(R.string.sodium_derived_from_salt)}: $derivedSodium $unitMg",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (sodiumVal != null && saltVal == null) {
                    val derivedSalt = SaltSodiumConverter.saltGramsFromSodiumMg(sodiumVal)
                    Text(
                        "${stringResource(R.string.salt_derived_from_sodium)}: ${String.format(Locale.US, "%.2f", derivedSalt)} $unitG",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && (kcal.toDoubleOrNull() != null),
                onClick = {
                    onCreate(
                        name.trim(),
                        brand.trim().ifBlank { null },
                        barcode.trim().ifBlank { null },
                        kcal.toDoubleOrNull() ?: 0.0,
                        p.toDoubleOrNull() ?: 0.0,
                        f.toDoubleOrNull() ?: 0.0,
                        c.toDoubleOrNull() ?: 0.0,
                        serving.toDoubleOrNull() ?: 100.0,
                        fiber.toDoubleOrNull(),
                        sugar.toDoubleOrNull(),
                        sodiumVal,
                        saltVal
                    )
                }
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
