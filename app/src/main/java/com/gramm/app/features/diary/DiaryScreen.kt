package com.gramm.app.features.diary

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gramm.app.R
import com.gramm.app.core.date.DateUtils
import com.gramm.app.data.local.entity.MealEntity
import com.gramm.app.data.repository.DiaryEntryDisplay
import com.gramm.app.domain.model.PreparationState
import com.gramm.app.presentation.components.GrammCalendarDialog
import com.gramm.app.presentation.components.GrammDateStrip
import com.gramm.app.presentation.components.GrammSurfaceCard
import com.gramm.app.presentation.components.GrammSwitch
import com.gramm.app.presentation.theme.LocalGrammDesignTokens
import com.gramm.app.core.locale.AppLocaleManager
import com.gramm.app.features.settings.MealRemindersCard
import com.gramm.app.presentation.viewmodel.GrammViewModel
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScreen(
    viewModel: GrammViewModel,
    onAddFoodToMeal: (Long) -> Unit
) {
    val tokens = LocalGrammDesignTokens.current
    val selectedDate by viewModel.selectedDate.collectAsState()
    val meals by viewModel.meals.collectAsState()
    val entries by viewModel.diaryEntries.collectAsState()
    val waterEntries by viewModel.waterEntries.collectAsState()
    val loggedDates by viewModel.loggedDatesAroundSelected.collectAsState()
    val goals by viewModel.goals.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    val biochem by viewModel.biochemicalSummary.collectAsState()
    val isRussian = AppLocaleManager.isRussianActive(settings.languageTag)

    var showDatePicker by remember { mutableStateOf(false) }
    var showManageMeals by remember { mutableStateOf(false) }
    var entryToMove by remember { mutableStateOf<DiaryEntryDisplay?>(null) }

    val visibleMeals = meals.filter { !it.isHidden }
    val entriesByMeal = entries.groupBy { it.entry.mealId }
    val foodKcal = entries.sumOf { it.entry.calories }.roundToInt()
    val beverageKcal = waterEntries.sumOf { it.calories }.roundToInt()
    val totalKcal = foodKcal + beverageKcal
    val totalProtein = entries.sumOf { it.entry.protein } + waterEntries.sumOf { it.protein }
    val totalFat = entries.sumOf { it.entry.fat } + waterEntries.sumOf { it.fat }
    val totalCarbs = entries.sumOf { it.entry.carbs } + waterEntries.sumOf { it.carbs }
    val totalFiber = remember(biochem) { biochem.firstOrNull { it.definition.code == "fiber" }?.totalAmount ?: 0.0 }

    val unitKcal = stringResource(R.string.unit_kcal)
    val unitG = stringResource(R.string.unit_g)
    val pShort = stringResource(R.string.macro_p_short)
    val fShort = stringResource(R.string.macro_f_short)
    val cShort = stringResource(R.string.macro_c_short)
    val copiedMsg = stringResource(R.string.diary_copy_yesterday_done)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.diary_title))
                        Text(
                            "${DateUtils.formatMedium(selectedDate)} • $totalKcal / ${goals.targetCalories} $unitKcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = stringResource(R.string.diary_pick_date))
                    }
                    IconButton(onClick = { showManageMeals = true }) {
                        Icon(Icons.Rounded.EditCalendar, contentDescription = stringResource(R.string.diary_manage_meals))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(tokens.sectionSpacing)
        ) {
            item {
                GrammDateStrip(
                    selectedDate = selectedDate,
                    loggedDates = loggedDates,
                    onSelectDate = { viewModel.selectDate(it) },
                    onShiftDate = { viewModel.shiftDate(it) },
                    onSelectToday = { viewModel.selectToday() },
                    onOpenCalendar = { showDatePicker = true }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!DateUtils.isToday(selectedDate)) {
                        AssistChip(
                            onClick = { viewModel.selectToday() },
                            label = { Text(stringResource(R.string.diary_today)) }
                        )
                    }
                    AssistChip(
                        onClick = {
                            viewModel.copyFromDay(DateUtils.shiftDays(selectedDate, -1))
                            viewModel.postStatus(copiedMsg)
                        },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(stringResource(R.string.diary_copy_yesterday)) }
                    )
                }
            }

            // Compact daily 4-macro summary (Protein, Fat, Carbs, Fiber)
            item(key = "diary_macros_summary") {
                GrammSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.macro_protein), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${totalProtein.roundToInt()}/${goals.proteinGrams}$unitG", style = MaterialTheme.typography.labelLarge, color = tokens.proteinColor)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.macro_fat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${totalFat.roundToInt()}/${goals.fatGrams}$unitG", style = MaterialTheme.typography.labelLarge, color = tokens.fatColor)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.macro_carbs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${totalCarbs.roundToInt()}/${goals.carbsGrams}$unitG", style = MaterialTheme.typography.labelLarge, color = tokens.carbsColor)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.macro_fiber), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${totalFiber.roundToInt()}/${goals.fiberGrams}$unitG", style = MaterialTheme.typography.labelLarge, color = tokens.fiberColor)
                        }
                    }
                }
            }

            // Meal Reminders (relocated from Settings directly into Diary)
            item(key = "meal_reminders_card") {
                MealRemindersCard(
                    viewModel = viewModel,
                    settings = settings,
                    meals = meals,
                    isRussian = isRussian
                )
            }

            items(visibleMeals, key = { it.id }) { meal ->
                val mealItems = entriesByMeal[meal.id].orEmpty()
                val mealKcal = mealItems.sumOf { it.entry.calories }.roundToInt()
                val mealTargetKcal = (goals.targetCalories * meal.targetCalorieSharePct / 100.0).roundToInt()
                val mealTitle = if (isRussian) meal.nameRu else meal.nameEn

                GrammSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mealTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${meal.scheduledTime}  •  $mealKcal / ~$mealTargetKcal $unitKcal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(onClick = {
                                viewModel.copyPreviousMeal(meal.id)
                                viewModel.postStatus(copiedMsg)
                            }) {
                                Icon(Icons.Rounded.History, contentDescription = stringResource(R.string.meal_copy_previous))
                            }
                            FilledTonalIconButton(onClick = { onAddFoodToMeal(meal.id) }) {
                                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.meal_add_food))
                            }
                        }
                    }

                    if (mealItems.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.meal_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        mealItems.forEach { item ->
                            val prepLabel = stringResource(prepStateNameRes(item.entry.preparationState))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        if (isRussian) item.displayNameRu else item.displayNameEn,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        "${item.entry.loggedGrams.roundToInt()} $unitG ($prepLabel)  •  " +
                                            "$pShort ${item.entry.protein.roundToInt()}  $fShort ${item.entry.fat.roundToInt()}  $cShort ${item.entry.carbs.roundToInt()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${item.entry.calories.roundToInt()}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(onClick = { entryToMove = item }) {
                                    Icon(Icons.Rounded.DriveFileMove, contentDescription = stringResource(R.string.meal_move_entry), modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.deleteEntry(item.entry.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.action_delete), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        GrammCalendarDialog(
            selectedDate = selectedDate,
            loggedDates = loggedDates,
            onSelectDate = { viewModel.selectDate(it) },
            onDismiss = { showDatePicker = false }
        )
    }

    entryToMove?.let { moving ->
        AlertDialog(
            onDismissRequest = { entryToMove = null },
            title = { Text(stringResource(R.string.meal_move_entry)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    visibleMeals.forEach { target ->
                        TextButton(
                            onClick = {
                                viewModel.moveEntry(moving.entry.id, target.id)
                                entryToMove = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isRussian) target.nameRu else target.nameEn)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { entryToMove = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showManageMeals) {
        ManageMealsDialog(
            meals = meals,
            isRussian = isRussian,
            onDismiss = { showManageMeals = false },
            onAddMeal = { name, time, share ->
                viewModel.addCustomMeal(name, time, share)
            },
            onUpdateMeal = { viewModel.updateMeal(it) },
            onDeleteMeal = { viewModel.deleteMeal(it) }
        )
    }
}

private fun prepStateNameRes(state: PreparationState): Int = when (state) {
    PreparationState.RAW -> R.string.prep_raw
    PreparationState.BOILED -> R.string.prep_boiled
    PreparationState.FRIED -> R.string.prep_fried
    PreparationState.BAKED -> R.string.prep_baked
    PreparationState.COOKED -> R.string.prep_cooked
    PreparationState.CUSTOM -> R.string.prep_custom
}

@Composable
private fun ManageMealsDialog(
    meals: List<MealEntity>,
    isRussian: Boolean,
    onDismiss: () -> Unit,
    onAddMeal: (String, String, Int) -> Unit,
    onUpdateMeal: (MealEntity) -> Unit,
    onDeleteMeal: (MealEntity) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var newTime by remember { mutableStateOf("15:00") }
    var newShare by remember { mutableStateOf("10") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.diary_manage_meals)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                meals.forEach { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${if (isRussian) m.nameRu else m.nameEn} (${m.scheduledTime})",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        GrammSwitch(
                            checked = !m.isHidden,
                            onCheckedChange = { vis -> onUpdateMeal(m.copy(isHidden = !vis)) }
                        )
                        if (!m.isDefault) {
                            IconButton(onClick = { onDeleteMeal(m) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                HorizontalDivider()
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(stringResource(R.string.meal_create_custom)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTime,
                        onValueChange = { newTime = it },
                        label = { Text(stringResource(R.string.meal_time_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newShare,
                        onValueChange = { newShare = it.filter { c -> c.isDigit() } },
                        label = { Text(stringResource(R.string.unit_percent)) },
                        singleLine = true,
                        modifier = Modifier.weight(0.6f)
                    )
                }
                Button(
                    enabled = newName.isNotBlank(),
                    onClick = {
                        onAddMeal(newName.trim(), newTime.ifBlank { "15:00" }, newShare.toIntOrNull() ?: 10)
                        newName = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.meal_add_food))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}
