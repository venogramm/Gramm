package com.gramm.app.features.hydration

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gramm.app.R
import com.gramm.app.core.date.DateUtils
import com.gramm.app.data.local.entity.CustomBeverageEntity
import com.gramm.app.data.local.entity.WaterEntryEntity
import com.gramm.app.domain.calculator.HydrationCalculator
import com.gramm.app.domain.calculator.HydrationLogItem
import com.gramm.app.domain.model.BeverageType
import com.gramm.app.domain.model.FluidUnit
import com.gramm.app.presentation.components.GrammCalendarDialog
import com.gramm.app.presentation.components.GrammDateStrip
import com.gramm.app.presentation.components.GrammFluidProgressIndicator
import com.gramm.app.presentation.components.GrammSurfaceCard
import com.gramm.app.presentation.components.GrammSwitch
import com.gramm.app.presentation.components.GrammTrendChart
import com.gramm.app.presentation.motion.GrammMotion
import com.gramm.app.presentation.theme.LocalGrammDesignTokens
import com.gramm.app.core.locale.AppLocaleManager
import com.gramm.app.features.settings.WaterRemindersCard
import com.gramm.app.presentation.viewmodel.GrammViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HydrationScreen(
    viewModel: GrammViewModel,
    onBack: (() -> Unit)? = null
) {
    val tokens = LocalGrammDesignTokens.current
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val loggedDates by viewModel.loggedDatesAroundSelected.collectAsState()
    val profile by viewModel.profile.collectAsState()
    val goals by viewModel.goals.collectAsState()
    val entries by viewModel.waterEntries.collectAsState()
    val last7 by viewModel.waterLast7Days.collectAsState()
    val customBeverages by viewModel.customBeverages.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    val isRussian = AppLocaleManager.isRussianActive(settings.languageTag)

    var selectedBeverage by remember { mutableStateOf(BeverageType.WATER) }
    var selectedCustomBeverage by remember { mutableStateOf<CustomBeverageEntity?>(null) }
    var customMlText by remember { mutableStateOf("250") }
    var addMilkModifier by remember { mutableStateOf(false) }
    var addSugarModifier by remember { mutableStateOf(false) }

    var showCalendarDialog by remember { mutableStateOf(false) }
    var showGoalSheet by remember { mutableStateOf(false) }
    var showCreateCustomDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<WaterEntryEntity?>(null) }

    val unitMl = stringResource(R.string.unit_ml)
    val unitL = stringResource(R.string.unit_l)
    val unitOz = stringResource(R.string.unit_fl_oz)
    val unitKcal = stringResource(R.string.unit_kcal)
    val unitG = stringResource(R.string.unit_g)
    val pShort = stringResource(R.string.macro_p_short)
    val fShort = stringResource(R.string.macro_f_short)
    val cShort = stringResource(R.string.macro_c_short)
    val drinkAddedToast = stringResource(R.string.hydration_added_toast)

    val summary = remember(entries, goals.waterGoalMl) {
        HydrationCalculator.summarize(
            entries.map {
                HydrationLogItem(
                    volumeMl = it.volumeMl,
                    beverageType = it.beverageType,
                    customCoefficient = it.customCoefficient,
                    calories = it.calories,
                    protein = it.protein,
                    fat = it.fat,
                    carbs = it.carbs
                )
            },
            goals.waterGoalMl
        )
    }

    val animatedEffective by animateIntAsState(
        targetValue = summary.effectiveWaterMl,
        animationSpec = GrammMotion.tweenStandard(GrammMotion.DURATION_MEDIUM, reducedMotion),
        label = "hyd_eff_int"
    )
    val waterShare = remember(summary) {
        val goal = summary.goalMl.coerceAtLeast(1).toFloat()
        (summary.waterOnlyMl / goal).coerceIn(0f, 1f)
    }
    val totalShare = remember(summary) {
        summary.progressRatio.coerceIn(0f, 1f)
    }
    val animWaterShare by animateFloatAsState(
        targetValue = waterShare,
        animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_SLOW, reducedMotion),
        label = "hyd_water_arc"
    )
    val animTotalShare by animateFloatAsState(
        targetValue = totalShare,
        animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_SLOW, reducedMotion),
        label = "hyd_total_arc"
    )

    val dailyTotals7 = remember(last7, selectedDate, goals.waterGoalMl) {
        val byDay = last7.groupBy { it.dateEpochDay }
        ((selectedDate - 6)..selectedDate).map { day ->
            val list = byDay[day].orEmpty()
            HydrationCalculator.summarize(
                list.map { HydrationLogItem(it.volumeMl, it.beverageType, it.customCoefficient, it.calories, it.protein, it.fat, it.carbs) },
                goals.waterGoalMl
            ).effectiveWaterMl.toDouble()
        }
    }

    val builtInDrinks = remember {
        listOf(
            BeverageType.WATER,
            BeverageType.MINERAL_WATER,
            BeverageType.SPARKLING_WATER,
            BeverageType.TEA,
            BeverageType.COFFEE,
            BeverageType.MILK,
            BeverageType.JUICE,
            BeverageType.COMPOTE,
            BeverageType.OTHER
        )
    }

    fun logSelectedDrink(volumeMl: Int) {
        val custom = selectedCustomBeverage
        if (custom != null) {
            viewModel.addWater(
                volumeMl = volumeMl,
                type = BeverageType.CUSTOM,
                customName = custom.name,
                customCoef = custom.hydrationCoefficient,
                kcalPer100Ml = custom.caloriesPer100Ml,
                proteinPer100Ml = custom.proteinPer100Ml,
                fatPer100Ml = custom.fatPer100Ml,
                carbsPer100Ml = custom.carbsPer100Ml
            )
        } else {
            // Apply optional milk (+50ml milk 2.5% -> ~26 kcal, 1.45P/1.25F/2.35C) & sugar (+1 tsp 5g -> 20 kcal, 5C)
            val supportsModifiers = selectedBeverage == BeverageType.COFFEE || selectedBeverage == BeverageType.TEA
            var baseK100 = selectedBeverage.defaultKcalPer100Ml
            var baseP100 = selectedBeverage.defaultProteinPer100Ml
            var baseF100 = selectedBeverage.defaultFatPer100Ml
            var baseC100 = selectedBeverage.defaultCarbsPer100Ml
            val modTags = mutableListOf<String>()

            if (supportsModifiers && volumeMl > 0) {
                val factor = 100.0 / volumeMl.toDouble()
                if (addMilkModifier) {
                    baseK100 += 26.5 * factor
                    baseP100 += 1.45 * factor
                    baseF100 += 1.25 * factor
                    baseC100 += 2.35 * factor
                    modTags.add("+milk")
                }
                if (addSugarModifier) {
                    baseK100 += 20.0 * factor
                    baseC100 += 5.0 * factor
                    modTags.add("+sugar")
                }
            }
            val labelName = if (modTags.isNotEmpty()) {
                null // localized via beverageType; store clean suffix only if custom
            } else null

            viewModel.addWater(
                volumeMl = volumeMl,
                type = selectedBeverage,
                customName = labelName,
                customCoef = selectedBeverage.hydrationCoefficient,
                kcalPer100Ml = baseK100,
                proteinPer100Ml = baseP100,
                fatPer100Ml = baseF100,
                carbsPer100Ml = baseC100
            )
        }
        viewModel.postStatus(drinkAddedToast)
    }

    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.hydration_title)) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showGoalSheet = true }) {
                        Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.hydration_goal_settings))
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
            // Date strip synced with Dashboard & Diary
            item {
                GrammDateStrip(
                    selectedDate = selectedDate,
                    loggedDates = loggedDates,
                    onSelectDate = { viewModel.selectDate(it) },
                    onShiftDate = { viewModel.shiftDate(it) },
                    onSelectToday = { viewModel.selectToday() },
                    onOpenCalendar = { showCalendarDialog = true }
                )
            }

            // Hero Fluid Progress Card — respects global IndicatorStyle (RING / ARC / LINEAR / MINIMAL)
            item {
                val pct = ((summary.effectiveWaterMl * 100f) / summary.goalMl.coerceAtLeast(1)).roundToInt()
                GrammSurfaceCard {
                    GrammFluidProgressIndicator(
                        waterShare = waterShare,
                        totalShare = totalShare,
                        pct = pct,
                        formattedEffective = HydrationCalculator.formatVolume(animatedEffective, goals.fluidUnit, unitMl, unitL, unitOz),
                        formattedGoal = HydrationCalculator.formatVolume(summary.goalMl, goals.fluidUnit, unitMl, unitL, unitOz),
                        waterLabel = "${stringResource(R.string.hydration_pure_water)}: ${HydrationCalculator.formatVolume(summary.waterOnlyMl, goals.fluidUnit, unitMl, unitL, unitOz)}",
                        otherLabel = "${stringResource(R.string.hydration_other_drinks)}: ${HydrationCalculator.formatVolume(summary.otherDrinksMl, goals.fluidUnit, unitMl, unitL, unitOz)}",
                        goalLabel = stringResource(R.string.hydration_daily_goal),
                        adjustGoalLabel = stringResource(R.string.hydration_adjust_goal),
                        onAdjustGoal = { showGoalSheet = true }
                    )
                }
            }

            // Separate Beverage Calories & Macros card (zero overlap at any font scale up to 140%)
            item {
                GrammSurfaceCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.hydration_beverage_calories_title),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f).padding(end = 12.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            ) {
                                Text(
                                    "${summary.beverageCalories.roundToInt()} $unitKcal",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            stringResource(R.string.hydration_beverage_calories_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (summary.beverageCalories > 0.0 || summary.beverageProtein > 0.0 || summary.beverageCarbs > 0.0) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "$pShort ${String.format(Locale.US, "%.1f", summary.beverageProtein)} $unitG",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.proteinColor
                                )
                                Text(
                                    "$fShort ${String.format(Locale.US, "%.1f", summary.beverageFat)} $unitG",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.fatColor
                                )
                                Text(
                                    "$cShort ${String.format(Locale.US, "%.1f", summary.beverageCarbs)} $unitG",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.carbsColor
                                )
                            }
                        }
                    }
                }
            }

            // Fast Drink Picker & Quick Volumes
            item {
                GrammSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.hydration_quick_add_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(onClick = { showCreateCustomDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.hydration_new_custom_drink))
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        builtInDrinks.forEach { type ->
                            val selected = selectedCustomBeverage == null && selectedBeverage == type
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedCustomBeverage = null
                                    selectedBeverage = type
                                },
                                label = { Text(stringResource(beverageNameRes(type))) }
                            )
                        }
                        customBeverages.forEach { custom ->
                            val selected = selectedCustomBeverage?.id == custom.id
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCustomBeverage = custom },
                                label = { Text(custom.name) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            if (selectedCustomBeverage?.id == custom.id) selectedCustomBeverage = null
                                            viewModel.deleteCustomBeverage(custom.id)
                                        },
                                        modifier = Modifier.size(16.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(12.dp))
                                    }
                                }
                            )
                        }
                    }

                    // Optional Coffee/Tea add-ins (milk / sugar)
                    AnimatedVisibility(
                        visible = selectedCustomBeverage == null &&
                            (selectedBeverage == BeverageType.COFFEE || selectedBeverage == BeverageType.TEA)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = addMilkModifier,
                                onClick = { addMilkModifier = !addMilkModifier },
                                label = { Text(stringResource(R.string.hydration_addon_milk)) }
                            )
                            FilterChip(
                                selected = addSugarModifier,
                                onClick = { addSugarModifier = !addSugarModifier },
                                label = { Text(stringResource(R.string.hydration_addon_sugar)) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 6 Quick Volume Chips: 150, 200, 250, 300, 400, 500 ml
                    val quickVolumes = listOf(150, 200, 250, 300, 400, 500)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            quickVolumes.take(3).forEach { ml ->
                                FilledTonalButton(
                                    onClick = { logSelectedDrink(ml) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) { Text("+$ml") }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            quickVolumes.drop(3).forEach { ml ->
                                FilledTonalButton(
                                    onClick = { logSelectedDrink(ml) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) { Text("+$ml") }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customMlText,
                            onValueChange = { customMlText = it.filter { c -> c.isDigit() } },
                            label = { Text(stringResource(R.string.hydration_custom_ml)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val ml = customMlText.toIntOrNull()?.coerceIn(10, 5000) ?: 250
                                logSelectedDrink(ml)
                            }
                        ) {
                            Text(stringResource(R.string.hydration_add))
                        }
                    }
                }
            }

            // 7-day trend
            item {
                GrammSurfaceCard {
                    Text(
                        "${stringResource(R.string.hydration_7day_trend)} (${DateUtils.formatShortDayMonth(selectedDate - 6)} – ${DateUtils.formatShortDayMonth(selectedDate)})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    GrammTrendChart(
                        values = dailyTotals7,
                        lineColor = tokens.waterColor,
                        modifier = Modifier.fillMaxWidth().height(100.dp)
                    )
                }
            }

            // Water Reminders (relocated from Settings directly into Hydration)
            item(key = "water_reminders_card") {
                WaterRemindersCard(
                    viewModel = viewModel,
                    settings = settings,
                    isRussian = isRussian
                )
            }

            // Daily Consumption History
            item {
                Text(stringResource(R.string.hydration_history), style = MaterialTheme.typography.titleMedium)
            }

            if (entries.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.hydration_empty_today),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(entries, key = { it.id }) { entry ->
                    val eff = HydrationCalculator.effectiveWaterForItem(
                        HydrationLogItem(entry.volumeMl, entry.beverageType, entry.customCoefficient, entry.calories, entry.protein, entry.fat, entry.carbs)
                    )
                    val timeStr = remember(entry.createdAtEpochMs) {
                        Instant.ofEpochMilli(entry.createdAtEpochMs)
                            .atZone(ZoneId.systemDefault())
                            .format(timeFormatter)
                    }
                    GrammSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        entry.customName ?: stringResource(beverageNameRes(entry.beverageType)),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        timeStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${HydrationCalculator.formatVolume(entry.volumeMl, goals.fluidUnit, unitMl, unitL, unitOz)}  •  ${stringResource(R.string.hydration_effective_water)}: ${HydrationCalculator.formatVolume(eff, goals.fluidUnit, unitMl, unitL, unitOz)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (entry.calories > 0.1) {
                                    Text(
                                        "${entry.calories.roundToInt()} $unitKcal  •  $pShort ${String.format(Locale.US, "%.1f", entry.protein)} / $fShort ${String.format(Locale.US, "%.1f", entry.fat)} / $cShort ${String.format(Locale.US, "%.1f", entry.carbs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = { editingEntry = entry }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit))
                                }
                                IconButton(onClick = { viewModel.deleteWater(entry.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.action_delete))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    stringResource(R.string.hydration_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showCalendarDialog) {
        GrammCalendarDialog(
            selectedDate = selectedDate,
            loggedDates = loggedDates,
            onSelectDate = { viewModel.selectDate(it) },
            onDismiss = { showCalendarDialog = false }
        )
    }

    // Individual Fluid Goal & Units Sheet
    if (showGoalSheet) {
        val calcPreview = remember(profile) {
            HydrationCalculator.calculateIndividualGoal(
                weightKg = profile.currentWeightKg,
                ageYears = profile.ageYears,
                heightCm = profile.heightCm,
                activityLevel = profile.activityLevel,
                sex = profile.sex
            )
        }
        var manualGoalText by remember(goals.waterGoalMl) { mutableStateOf(goals.waterGoalMl.toString()) }
        ModalBottomSheet(onDismissRequest = { showGoalSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.hydration_goal_settings), style = MaterialTheme.typography.titleLarge)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.hydration_auto_goal_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(
                                R.string.hydration_auto_goal_formula_fmt,
                                calcPreview.baseMl,
                                calcPreview.activityBonusMl,
                                calcPreview.goalMl
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    GrammSwitch(
                        checked = goals.autoWaterGoal,
                        onCheckedChange = { checked ->
                            viewModel.updateFluidGoalSettings(autoWaterGoal = checked)
                        }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualGoalText,
                        onValueChange = { manualGoalText = it.filter { c -> c.isDigit() } },
                        label = { Text(stringResource(R.string.hydration_manual_goal_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val ml = manualGoalText.toIntOrNull()
                            if (ml != null) {
                                viewModel.updateFluidGoalSettings(manualGoalMl = ml, autoWaterGoal = false)
                                showGoalSheet = false
                            }
                        }
                    ) { Text(stringResource(R.string.action_save)) }
                }

                OutlinedButton(
                    onClick = {
                        viewModel.recalculateFluidGoal()
                        manualGoalText = calcPreview.goalMl.toString()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.hydration_recalculate_goal))
                }

                Text(stringResource(R.string.hydration_unit_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FluidUnit.entries.forEach { u ->
                        FilterChip(
                            selected = goals.fluidUnit == u,
                            onClick = { viewModel.updateFluidGoalSettings(fluidUnit = u) },
                            label = {
                                Text(
                                    when (u) {
                                        FluidUnit.ML -> unitMl
                                        FluidUnit.LITERS -> unitL
                                        FluidUnit.FL_OZ -> unitOz
                                    }
                                )
                            }
                        )
                    }
                }

                Text(
                    stringResource(R.string.hydration_non_medical_disclaimer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Create Custom Beverage Dialog
    if (showCreateCustomDialog) {
        var name by remember { mutableStateOf("") }
        var kcalText by remember { mutableStateOf("0") }
        var pText by remember { mutableStateOf("0") }
        var fText by remember { mutableStateOf("0") }
        var cText by remember { mutableStateOf("0") }
        var coefText by remember { mutableStateOf("90") }

        AlertDialog(
            onDismissRequest = { showCreateCustomDialog = false },
            title = { Text(stringResource(R.string.hydration_new_custom_drink)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.hydration_custom_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = kcalText,
                            onValueChange = { kcalText = it },
                            label = { Text(stringResource(R.string.hydration_kcal_per_100ml)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = coefText,
                            onValueChange = { coefText = it.filter { ch -> ch.isDigit() } },
                            label = { Text(stringResource(R.string.hydration_coef_pct)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = pText,
                            onValueChange = { pText = it },
                            label = { Text(pShort) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fText,
                            onValueChange = { fText = it },
                            label = { Text(fShort) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cText,
                            onValueChange = { cText = it },
                            label = { Text(cShort) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        viewModel.saveCustomBeverage(
                            CustomBeverageEntity(
                                name = name.trim(),
                                hydrationCoefficient = ((coefText.toIntOrNull() ?: 90).coerceIn(10, 100)) / 100.0,
                                caloriesPer100Ml = kcalText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                                proteinPer100Ml = pText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                                fatPer100Ml = fText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                                carbsPer100Ml = cText.replace(",", ".").toDoubleOrNull() ?: 0.0
                            )
                        )
                        showCreateCustomDialog = false
                    }
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCustomDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Edit Existing Drink Entry Dialog
    editingEntry?.let { entry ->
        var editVol by remember(entry) { mutableStateOf(entry.volumeMl.toString()) }
        var editName by remember(entry) { mutableStateOf(entry.customName.orEmpty()) }
        var editKcal by remember(entry) { mutableStateOf(entry.caloriesPer100Ml.toString()) }
        var editP by remember(entry) { mutableStateOf(entry.proteinPer100Ml.toString()) }
        var editF by remember(entry) { mutableStateOf(entry.fatPer100Ml.toString()) }
        var editC by remember(entry) { mutableStateOf(entry.carbsPer100Ml.toString()) }

        AlertDialog(
            onDismissRequest = { editingEntry = null },
            title = { Text(stringResource(R.string.hydration_edit_drink)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text(stringResource(R.string.hydration_custom_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editVol,
                            onValueChange = { editVol = it.filter { ch -> ch.isDigit() } },
                            label = { Text(stringResource(R.string.hydration_custom_ml)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editKcal,
                            onValueChange = { editKcal = it },
                            label = { Text(stringResource(R.string.hydration_kcal_per_100ml)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = editP,
                            onValueChange = { editP = it },
                            label = { Text(pShort) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editF,
                            onValueChange = { editF = it },
                            label = { Text(fShort) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editC,
                            onValueChange = { editC = it },
                            label = { Text(cShort) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateWater(
                            existing = entry,
                            volumeMl = editVol.toIntOrNull() ?: entry.volumeMl,
                            type = entry.beverageType,
                            customName = editName.ifBlank { null },
                            customCoef = entry.customCoefficient,
                            kcalPer100Ml = editKcal.replace(",", ".").toDoubleOrNull() ?: entry.caloriesPer100Ml,
                            proteinPer100Ml = editP.replace(",", ".").toDoubleOrNull() ?: entry.proteinPer100Ml,
                            fatPer100Ml = editF.replace(",", ".").toDoubleOrNull() ?: entry.fatPer100Ml,
                            carbsPer100Ml = editC.replace(",", ".").toDoubleOrNull() ?: entry.carbsPer100Ml
                        )
                        editingEntry = null
                    }
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingEntry = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

private fun beverageNameRes(type: BeverageType): Int = when (type) {
    BeverageType.WATER -> R.string.hydration_drink_water
    BeverageType.MINERAL_WATER -> R.string.hydration_drink_mineral
    BeverageType.SPARKLING_WATER -> R.string.hydration_drink_sparkling
    BeverageType.TEA -> R.string.hydration_drink_tea
    BeverageType.COFFEE -> R.string.hydration_drink_coffee
    BeverageType.MILK -> R.string.hydration_drink_milk
    BeverageType.JUICE -> R.string.hydration_drink_juice
    BeverageType.COMPOTE -> R.string.hydration_drink_compote
    BeverageType.OTHER -> R.string.hydration_drink_other
    BeverageType.CUSTOM -> R.string.hydration_drink_custom
}
