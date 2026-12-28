package com.gramm.app.features.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gramm.app.R
import com.gramm.app.core.date.DateUtils
import com.gramm.app.core.icon.AppIconVariant
import com.gramm.app.domain.calculator.BodyMetricsAnalyzer
import com.gramm.app.domain.calculator.HydrationCalculator
import com.gramm.app.domain.calculator.HydrationLogItem
import com.gramm.app.domain.calculator.WeightPoint
import com.gramm.app.domain.model.BeverageType
import com.gramm.app.domain.model.BodyPeriod
import com.gramm.app.domain.model.DashboardBlockType
import com.gramm.app.domain.model.NutrientValueStatus
import com.gramm.app.presentation.components.*
import com.gramm.app.presentation.motion.GrammMotion
import com.gramm.app.presentation.theme.LocalGrammDesignTokens
import com.gramm.app.presentation.viewmodel.GrammViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: GrammViewModel,
    onOpenAddFood: () -> Unit,
    onOpenBiochem: () -> Unit,
    onOpenHydration: () -> Unit,
    onOpenBody: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenScanner: () -> Unit
) {
    val tokens = LocalGrammDesignTokens.current
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val loggedDates by viewModel.loggedDatesAroundSelected.collectAsState()
    val goals by viewModel.goals.collectAsState()
    val entries by viewModel.diaryEntries.collectAsState()
    val waterEntries by viewModel.waterEntries.collectAsState()
    val biochem by viewModel.biochemicalSummary.collectAsState()
    val weights by viewModel.weightEntries.collectAsState()
    val settings by viewModel.appSettings.collectAsState()

    var showCustomizeSheet by remember { mutableStateOf(false) }
    var showCalendarDialog by remember { mutableStateOf(false) }

    val hydration = remember(waterEntries, goals.waterGoalMl) {
        HydrationCalculator.summarize(
            waterEntries.map {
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

    // Single source of truth: Food + Beverages combined without double counting
    val foodKcal = entries.sumOf { it.entry.calories }.roundToInt()
    val beverageKcal = hydration.beverageCalories.roundToInt()
    val totalKcal = foodKcal + beverageKcal

    val consumedProtein = (entries.sumOf { it.entry.protein } + hydration.beverageProtein).roundToInt()
    val consumedFat = (entries.sumOf { it.entry.fat } + hydration.beverageFat).roundToInt()
    val consumedCarbs = (entries.sumOf { it.entry.carbs } + hydration.beverageCarbs).roundToInt()

    val saltSummary = remember(biochem) { biochem.firstOrNull { it.definition.code == "salt" } }
    val sodiumSummary = remember(biochem) { biochem.firstOrNull { it.definition.code == "sodium" } }

    val weightStats = remember(weights, selectedDate) {
        BodyMetricsAnalyzer.analyzePeriod(
            weights.map { WeightPoint(it.dateEpochDay, it.weightKg) },
            BodyPeriod.MONTH,
            selectedDate
        )
    }

    val blockOrder = remember(settings.dashboardBlocksOrderCsv) {
        settings.dashboardBlocksOrderCsv
            .split(",")
            .mapNotNull { runCatching { DashboardBlockType.valueOf(it.trim()) }.getOrNull() }
            .ifEmpty { DashboardBlockType.entries }
    }
    val hiddenBlocks = remember(settings.hiddenDashboardBlocksCsv) {
        settings.hiddenDashboardBlocksCsv
            .split(",")
            .mapNotNull { runCatching { DashboardBlockType.valueOf(it.trim()) }.getOrNull() }
            .toSet()
    }
    val visibleBlocks = blockOrder.filter { it !in hiddenBlocks }
    val isRussian = Locale.getDefault().language == "ru" || settings.languageTag == "ru"

    val unitG = stringResource(R.string.unit_g)
    val unitMg = stringResource(R.string.unit_mg)
    val unitMl = stringResource(R.string.unit_ml)
    val unitL = stringResource(R.string.unit_l)
    val unitOz = stringResource(R.string.unit_fl_oz)
    val unitKcal = stringResource(R.string.unit_kcal)
    val unitKg = stringResource(R.string.unit_kg)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(tokens.sectionSpacing)
        ) {
            // Top bar with Gramm Logo, Scanner & Customize
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GrammBrandLogo(size = 36.dp, selectedIcon = AppIconVariant.fromName(settings.selectedAppIcon))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                            Text(
                                when {
                                    DateUtils.isToday(selectedDate) -> stringResource(R.string.diary_today)
                                    DateUtils.isYesterday(selectedDate) -> stringResource(R.string.diary_yesterday)
                                    else -> DateUtils.formatMedium(selectedDate)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showCalendarDialog = true }) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = stringResource(R.string.date_open_calendar))
                        }
                        IconButton(onClick = onOpenScanner) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = stringResource(R.string.food_scan_barcode))
                        }
                        IconButton(onClick = { showCustomizeSheet = true }) {
                            Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.dashboard_customize))
                        }
                    }
                }
            }

            // Compact branded Gramm horizontal date strip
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

            // Empty-day notice when browsing a date with zero entries
            if (entries.isEmpty() && waterEntries.isEmpty() && !DateUtils.isToday(selectedDate)) {
                item {
                    GrammSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Rounded.EventNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.date_empty_day_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    stringResource(R.string.date_empty_day_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            items(visibleBlocks, key = { it.name }) { block ->
                when (block) {
                    DashboardBlockType.CALORIES -> {
                        GrammSurfaceCard(onClick = onOpenDiary) {
                            GrammCalorieIndicator(
                                consumed = totalKcal,
                                goal = goals.targetCalories,
                                consumedLabel = stringResource(R.string.dashboard_consumed),
                                remainingLabel = stringResource(R.string.dashboard_remaining),
                                overLabel = stringResource(R.string.dashboard_over),
                                unitLabel = unitKcal
                            )
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        stringResource(R.string.dashboard_food_kcal),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "$foodKcal $unitKcal",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        stringResource(R.string.dashboard_beverage_kcal),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "$beverageKcal $unitKcal",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.waterColor
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        stringResource(R.string.dashboard_total_kcal),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "$totalKcal $unitKcal",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    DashboardBlockType.MACROS -> {
                        val fiberSummary = remember(biochem) { biochem.firstOrNull { it.definition.code == "fiber" } }
                        val consumedFiber = (fiberSummary?.totalAmount ?: 0.0).roundToInt()
                        GrammSurfaceCard {
                            Text(stringResource(R.string.dashboard_macros), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            GrammMacroBar(
                                label = stringResource(R.string.macro_protein),
                                currentGrams = consumedProtein,
                                targetGrams = goals.proteinGrams,
                                color = tokens.proteinColor,
                                unitLabel = unitG
                            )
                            Spacer(Modifier.height(10.dp))
                            GrammMacroBar(
                                label = stringResource(R.string.macro_fat),
                                currentGrams = consumedFat,
                                targetGrams = goals.fatGrams,
                                color = tokens.fatColor,
                                unitLabel = unitG
                            )
                            Spacer(Modifier.height(10.dp))
                            GrammMacroBar(
                                label = stringResource(R.string.macro_carbs),
                                currentGrams = consumedCarbs,
                                targetGrams = goals.carbsGrams,
                                color = tokens.carbsColor,
                                unitLabel = unitG
                            )
                            Spacer(Modifier.height(10.dp))
                            GrammMacroBar(
                                label = stringResource(R.string.macro_fiber),
                                currentGrams = consumedFiber,
                                targetGrams = goals.fiberGrams,
                                color = tokens.fiberColor,
                                unitLabel = unitG
                            )
                        }
                    }

                    DashboardBlockType.HYDRATION -> {
                        val animWaterProgress by animateFloatAsState(
                            targetValue = hydration.progressRatio.coerceIn(0f, 1f),
                            animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_SLOW, reducedMotion),
                            label = "water_prog"
                        )
                        GrammSurfaceCard(onClick = onOpenHydration) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(stringResource(R.string.dashboard_hydration), style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${HydrationCalculator.formatVolume(hydration.effectiveWaterMl, goals.fluidUnit, unitMl, unitL, unitOz)} / ${HydrationCalculator.formatVolume(hydration.goalMl, goals.fluidUnit, unitMl, unitL, unitOz)}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = tokens.waterColor
                                    )
                                    if (beverageKcal > 0) {
                                        Text(
                                            "${stringResource(R.string.dashboard_beverage_kcal)}: $beverageKcal $unitKcal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = { viewModel.addWater(250, BeverageType.WATER) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(stringResource(R.string.dashboard_water_quick_add_fmt, 250))
                                    }
                                    FilledTonalButton(
                                        onClick = { viewModel.addWater(500, BeverageType.WATER) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(stringResource(R.string.dashboard_water_quick_add_fmt, 500))
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { animWaterProgress },
                                modifier = Modifier.fillMaxWidth().height(7.dp),
                                color = tokens.waterColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }

                    DashboardBlockType.MICRONUTRIENTS -> {
                        val keyCodes = setOf("salt", "sodium", "vit_c", "vit_d", "iron", "magnesium")
                        val highlighted = biochem.filter { it.definition.code in keyCodes }
                        val saltAmount = saltSummary?.totalAmount
                        val saltGoal = goals.saltGoalGrams.coerceAtLeast(0.5)
                        val saltRatio = ((saltAmount ?: 0.0) / saltGoal).toFloat().coerceIn(0f, 1f)
                        val animSaltRatio by animateFloatAsState(
                            targetValue = saltRatio,
                            animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_SLOW, reducedMotion),
                            label = "salt_prog"
                        )
                        val saltOver = (saltAmount ?: 0.0) > saltGoal

                        GrammSurfaceCard(onClick = onOpenBiochem) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.dashboard_salt_card_title), style = MaterialTheme.typography.titleMedium)
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(8.dp))
                            if (saltSummary == null || saltSummary.status == NutrientValueStatus.UNKNOWN) {
                                Text(
                                    stringResource(R.string.salt_status_no_data),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${String.format(Locale.US, "%.1f", saltAmount ?: 0.0)} / ${String.format(Locale.US, "%.1f", saltGoal)} $unitG",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (saltOver) MaterialTheme.colorScheme.error else tokens.saltColor
                                    )
                                    Text(
                                        "${stringResource(R.string.macro_sodium)}: ${(sodiumSummary?.totalAmount ?: 0.0).roundToInt()} $unitMg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { animSaltRatio },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = if (saltOver) MaterialTheme.colorScheme.error else tokens.saltColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(10.dp))

                            Text(stringResource(R.string.dashboard_micronutrients), style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(6.dp))
                            highlighted.filter { it.definition.code != "salt" && it.definition.code != "sodium" }.forEach { item ->
                                val name = if (isRussian) item.definition.nameRu else item.definition.nameEn
                                val valueText = when (item.status) {
                                    NutrientValueStatus.UNKNOWN -> stringResource(R.string.food_unknown_nutrient)
                                    else -> "${String.format(Locale.US, "%.1f", item.totalAmount ?: 0.0)} / ${item.definition.dailyReference.roundToInt()} ${localizedUnit(item.definition.unit)}"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        valueText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (item.status == NutrientValueStatus.UNKNOWN)
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    DashboardBlockType.RECENT_MEALS -> {
                        GrammSurfaceCard(onClick = onOpenDiary) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.dashboard_recent_meals), style = MaterialTheme.typography.titleMedium)
                                Text("${entries.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(8.dp))
                            if (entries.isEmpty()) {
                                Text(
                                    stringResource(R.string.dashboard_no_meals_yet),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                entries.takeLast(4).reversed().forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            if (isRussian) item.displayNameRu else item.displayNameEn,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            "${item.entry.calories.roundToInt()} $unitKcal",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DashboardBlockType.WEIGHT_PROGRESS -> {
                        GrammSurfaceCard(onClick = onOpenBody) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.dashboard_weight_progress), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    weightStats.latestWeightKg?.let { "${String.format(Locale.US, "%.1f", it)} $unitKg" } ?: "—",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (weightStats.trendPoints.size >= 2) {
                                Spacer(Modifier.height(8.dp))
                                GrammTrendChart(
                                    values = weightStats.trendPoints.map { it.rawWeightKg },
                                    secondaryValues = weightStats.trendPoints.map { it.smoothedWeightKg },
                                    modifier = Modifier.fillMaxWidth().height(90.dp)
                                )
                            } else if (weightStats.latestWeightKg == null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    stringResource(R.string.dashboard_empty_weight),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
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

    if (showCustomizeSheet) {
        ModalBottomSheet(onDismissRequest = { showCustomizeSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.dashboard_block_visibility), style = MaterialTheme.typography.titleLarge)
                blockOrder.forEachIndexed { idx, block ->
                    val isVisible = block !in hiddenBlocks
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            stringResource(dashboardBlockNameRes(block)),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            enabled = idx > 0,
                            onClick = {
                                val mutable = blockOrder.toMutableList()
                                val item = mutable.removeAt(idx)
                                mutable.add(idx - 1, item)
                                viewModel.updateSettings { it.copy(dashboardBlocksOrderCsv = mutable.joinToString(",") { b -> b.name }) }
                            }
                        ) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null) }
                        IconButton(
                            enabled = idx < blockOrder.lastIndex,
                            onClick = {
                                val mutable = blockOrder.toMutableList()
                                val item = mutable.removeAt(idx)
                                mutable.add(idx + 1, item)
                                viewModel.updateSettings { it.copy(dashboardBlocksOrderCsv = mutable.joinToString(",") { b -> b.name }) }
                            }
                        ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null) }
                        GrammSwitch(
                            checked = isVisible,
                            onCheckedChange = { checked ->
                                val nextHidden = if (checked) hiddenBlocks - block else hiddenBlocks + block
                                viewModel.updateSettings { it.copy(hiddenDashboardBlocksCsv = nextHidden.joinToString(",") { b -> b.name }) }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun dashboardBlockNameRes(block: DashboardBlockType): Int = when (block) {
    DashboardBlockType.CALORIES -> R.string.dashboard_block_calories
    DashboardBlockType.MACROS -> R.string.dashboard_block_macros
    DashboardBlockType.HYDRATION -> R.string.dashboard_block_hydration
    DashboardBlockType.MICRONUTRIENTS -> R.string.dashboard_block_micros
    DashboardBlockType.RECENT_MEALS -> R.string.dashboard_block_meals
    DashboardBlockType.WEIGHT_PROGRESS -> R.string.dashboard_block_weight
}

@Composable
private fun localizedUnit(unit: String): String = when (unit.lowercase()) {
    "g" -> stringResource(R.string.unit_g)
    "mg" -> stringResource(R.string.unit_mg)
    "mcg" -> stringResource(R.string.unit_mcg)
    else -> unit
}
