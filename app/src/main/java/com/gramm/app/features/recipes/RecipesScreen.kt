package com.gramm.app.features.recipes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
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
import com.gramm.app.domain.calculator.RecipeIngredientInput
import com.gramm.app.domain.model.PreparationState
import com.gramm.app.presentation.components.GrammSurfaceCard
import com.gramm.app.presentation.viewmodel.GrammViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipesScreen(
    viewModel: GrammViewModel,
    onBack: () -> Unit
) {
    val recipes by viewModel.recipes.collectAsState()
    val allFoods by viewModel.allFoods.collectAsState()
    val meals by viewModel.meals.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    val isRussian = Locale.getDefault().language == "ru" || settings.languageTag == "ru"

    var showBuilder by remember { mutableStateOf(false) }

    val unitKcal = stringResource(R.string.unit_kcal)
    val unitG = stringResource(R.string.unit_g)
    val pShort = stringResource(R.string.macro_p_short)
    val fShort = stringResource(R.string.macro_f_short)
    val cShort = stringResource(R.string.macro_c_short)
    val savedMsg = stringResource(R.string.recipes_saved_status)
    val loggedMsg = stringResource(R.string.recipes_logged_status)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recipes_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null) }
                },
                actions = {
                    IconButton(onClick = { showBuilder = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.recipes_create))
                    }
                }
            )
        }
    ) { padding ->
        if (recipes.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.recipes_empty), style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = { showBuilder = true }) {
                        Text(stringResource(R.string.recipes_create))
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(recipes, key = { it.id }) { recipe ->
                    GrammSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(recipe.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${recipe.caloriesPer100g.roundToInt()} $unitKcal / 100 $unitG  •  $pShort ${recipe.proteinPer100g.roundToInt()}  $fShort ${recipe.fatPer100g.roundToInt()}  $cShort ${recipe.carbsPer100g.roundToInt()}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${recipe.totalRawGrams.roundToInt()} $unitG → ${recipe.finalCookedGrams.roundToInt()} $unitG (×${String.format(Locale.US, "%.2f", recipe.yieldFactor)}) • " +
                                        stringResource(R.string.recipes_servings_fmt, recipe.servings, recipe.finalCookedGrams.roundToInt()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row {
                                FilledTonalButton(onClick = {
                                    val mealId = meals.firstOrNull { !it.isHidden }?.id ?: 1L
                                    viewModel.logRecipe(recipe, mealId, 1.0)
                                    viewModel.postStatus(loggedMsg)
                                    onBack()
                                }) {
                                    Text(stringResource(R.string.recipe_log_to_diary))
                                }
                                IconButton(onClick = { viewModel.deleteRecipe(recipe.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBuilder) {
        RecipeBuilderDialog(
            allFoods = allFoods,
            isRussian = isRussian,
            onDismiss = { showBuilder = false },
            onSave = { name, method, servings, finalGrams, ingredients ->
                viewModel.saveRecipe(name, method, servings, finalGrams, ingredients) {
                    showBuilder = false
                    viewModel.postStatus(savedMsg)
                }
            }
        )
    }
}

@Composable
private fun RecipeBuilderDialog(
    allFoods: List<FoodEntity>,
    isRussian: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, PreparationState, Int, Double?, List<Pair<FoodEntity, Double>>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var servingsText by remember { mutableStateOf("2") }
    var finalWeightText by remember { mutableStateOf("") }
    val method = PreparationState.COOKED
    var ingredients by remember { mutableStateOf<List<Pair<FoodEntity, Double>>>(emptyList()) }
    var showFoodPicker by remember { mutableStateOf(false) }

    val unitKcal = stringResource(R.string.unit_kcal)
    val unitG = stringResource(R.string.unit_g)
    val pShort = stringResource(R.string.macro_p_short)
    val fShort = stringResource(R.string.macro_f_short)
    val cShort = stringResource(R.string.macro_c_short)

    val preview = remember(ingredients, finalWeightText, servingsText) {
        CookingWeightCalculator.calculateRecipe(
            ingredients = ingredients.map { (f, g) ->
                RecipeIngredientInput(
                    foodId = f.id,
                    rawGrams = g,
                    caloriesPer100g = f.caloriesPer100g,
                    proteinPer100g = f.proteinPer100g,
                    fatPer100g = f.fatPer100g,
                    carbsPer100g = f.carbsPer100g
                )
            },
            finalCookedGramsInput = finalWeightText.toDoubleOrNull(),
            servings = servingsText.toIntOrNull() ?: 1
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.recipes_create)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.recipe_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = servingsText,
                        onValueChange = { servingsText = it.filter { c -> c.isDigit() } },
                        label = { Text(stringResource(R.string.recipe_servings_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = finalWeightText,
                        onValueChange = { finalWeightText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.recipe_final_weight)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }

                OutlinedButton(
                    onClick = { showFoodPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.recipe_add_ingredient))
                }

                ingredients.forEachIndexed { idx, (food, grams) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${if (isRussian) food.nameRu else food.nameEn} (${grams.roundToInt()} $unitG)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            ingredients = ingredients.toMutableList().also { it.removeAt(idx) }
                        }) { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    }
                }

                if (ingredients.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        "${stringResource(R.string.recipe_raw_weight)}: ${preview.totalRawGrams.roundToInt()} $unitG • ${stringResource(R.string.recipe_yield_ratio)}: ×${String.format(Locale.US, "%.2f", preview.yieldFactor)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        "${stringResource(R.string.recipe_per_100g)}: ${preview.per100gCooked.calories.roundToInt()} $unitKcal ($pShort ${preview.per100gCooked.protein.roundToInt()} $fShort ${preview.per100gCooked.fat.roundToInt()} $cShort ${preview.per100gCooked.carbs.roundToInt()})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "${stringResource(R.string.recipe_per_serving)}: ${preview.perServing.calories.roundToInt()} $unitKcal",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && ingredients.isNotEmpty(),
                onClick = {
                    onSave(
                        name.trim(),
                        method,
                        servingsText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                        finalWeightText.toDoubleOrNull(),
                        ingredients
                    )
                }
            ) { Text(stringResource(R.string.recipe_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )

    if (showFoodPicker) {
        var gramInput by remember { mutableStateOf("100") }
        AlertDialog(
            onDismissRequest = { showFoodPicker = false },
            title = { Text(stringResource(R.string.recipe_add_ingredient)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gramInput,
                        onValueChange = { gramInput = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.recipes_ingredient_grams)) },
                        singleLine = true
                    )
                    LazyColumn(modifier = Modifier.height(240.dp)) {
                        items(allFoods.take(30), key = { it.id }) { food ->
                            TextButton(
                                onClick = {
                                    ingredients = ingredients + (food to (gramInput.toDoubleOrNull() ?: 100.0))
                                    showFoodPicker = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isRussian) food.nameRu else food.nameEn, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFoodPicker = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}
