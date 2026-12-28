package com.gramm.app.features.settings

import android.content.Intent
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.os.LocaleListCompat
import com.gramm.app.R
import com.gramm.app.core.icon.AppIconManager
import com.gramm.app.core.icon.AppIconVariant
import com.gramm.app.domain.model.*
import com.gramm.app.presentation.components.GrammCalorieIndicator
import com.gramm.app.presentation.components.GrammSurfaceCard
import com.gramm.app.presentation.components.GrammSwitch
import com.gramm.app.presentation.theme.GrammFontScale
import com.gramm.app.presentation.theme.LocalGrammDesignTokens
import com.gramm.app.presentation.viewmodel.GrammViewModel
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: GrammViewModel,
    onOpenRecipes: () -> Unit,
    onOpenHydration: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenBody: () -> Unit,
    onOpenIconPicker: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalGrammDesignTokens.current
    val goals by viewModel.goals.collectAsState()
    val goalHistory by viewModel.goalHistory.collectAsState()
    val weightRecalcTarget by viewModel.weightChangeForRecalcPrompt.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    val theme by viewModel.themeSettings.collectAsState()
    val meals by viewModel.meals.collectAsState()

    val currentIcon = remember(settings.selectedAppIcon) {
        AppIconVariant.fromName(settings.selectedAppIcon)
    }
    var previewIcon by remember(currentIcon) { mutableStateOf(currentIcon) }

    var showGoalsDialog by remember { mutableStateOf(false) }
    var showCalcInfoDialog by remember { mutableStateOf(false) }
    var showGoalHistoryDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val exportSuccessLabel = stringResource(R.string.export_success)
    val backupFailedLabel = stringResource(R.string.settings_backup_failed)
    val dataDeletedLabel = stringResource(R.string.settings_data_deleted)
    val iconAppliedNotice = stringResource(R.string.icon_applied_notice)

    val unitKcal = stringResource(R.string.unit_kcal)
    val unitG = stringResource(R.string.unit_g)
    val unitMl = stringResource(R.string.unit_ml)
    val pShort = stringResource(R.string.macro_p_short)
    val fShort = stringResource(R.string.macro_f_short)
    val cShort = stringResource(R.string.macro_c_short)
    val saltLabel = stringResource(R.string.macro_salt)

    fun shareFile(file: File, mime: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, file.name)) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.settings_title)) })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(tokens.sectionSpacing)
        ) {
            // Profile & Nutrition Goals (including Salt)
            item {
                GrammSurfaceCard(onClick = { showGoalsDialog = true }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.settings_profile_goals), style = MaterialTheme.typography.titleMedium)
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${goals.targetCalories} $unitKcal • $pShort ${goals.proteinGrams}$unitG • $fShort ${goals.fatGrams}$unitG • $cShort ${goals.carbsGrams}$unitG • ${stringResource(R.string.macro_fiber)} ${goals.fiberGrams}$unitG",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "${stringResource(R.string.dashboard_hydration)}: ${goals.waterGoalMl} $unitMl • $saltLabel: ${String.format(Locale.US, "%.1f", goals.saltGoalGrams)} $unitG",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = { showCalcInfoDialog = true },
                            leadingIcon = { Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(stringResource(R.string.settings_how_goals_calculated)) }
                        )
                        AssistChip(
                            onClick = { showGoalHistoryDialog = true },
                            leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(stringResource(R.string.settings_goal_history)) }
                        )
                        AssistChip(
                            onClick = { viewModel.reopenOnboarding() },
                            leadingIcon = { Icon(Icons.Rounded.Assignment, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(stringResource(R.string.settings_retake_questionnaire)) }
                        )
                    }
                    if (weightRecalcTarget != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_weight_recalc_prompt, String.format(Locale.US, "%.1f", weightRecalcTarget)),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.applyWeightRecalculation(weightRecalcTarget!!) }) {
                                    Text(stringResource(R.string.action_recalculate))
                                }
                            }
                        }
                    }
                }
            }

            // Quick Links to Recipes & Hydration
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(onClick = onOpenRecipes, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.recipes_title))
                    }
                    FilledTonalButton(onClick = onOpenBody, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.nav_body))
                    }
                }
            }

            // App Icon — opens dedicated Gramm 4.0 Icon Picker screen
            item {
                GrammSurfaceCard(onClick = onOpenIconPicker) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AdaptiveIconPreview(variant = currentIcon, sizeDp = 52)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(stringResource(R.string.settings_app_icon), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(currentIcon.titleRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                stringResource(currentIcon.subtitleRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Text Size (90% – 140%) with live preview & Reset button
            item {
                val pct = (theme.elementScale.coerceIn(GrammFontScale.MIN_SCALE, GrammFontScale.MAX_SCALE) * 100f).roundToInt()
                GrammSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.settings_text_size), style = MaterialTheme.typography.titleMedium)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ) {
                            Text(
                                "$pct%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Slider(
                        value = theme.elementScale.coerceIn(GrammFontScale.MIN_SCALE, GrammFontScale.MAX_SCALE),
                        onValueChange = { raw ->
                            val snapped = (raw * 10f).roundToInt() / 10f
                            viewModel.updateTheme { it.copy(elementScale = snapped.coerceIn(GrammFontScale.MIN_SCALE, GrammFontScale.MAX_SCALE)) }
                        },
                        valueRange = GrammFontScale.MIN_SCALE..GrammFontScale.MAX_SCALE,
                        steps = 4
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        GrammFontScale.PRESET_STEPS.forEach { step ->
                            val stepPct = (step * 100f).roundToInt()
                            Text(
                                "$stepPct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (stepPct == pct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (stepPct == pct) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                stringResource(R.string.settings_text_size_preview_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                stringResource(R.string.settings_text_size_preview_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (pct != 100) {
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            onClick = { viewModel.updateTheme { it.copy(elementScale = GrammFontScale.DEFAULT_SCALE) } },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.settings_text_size_reset))
                        }
                    }
                }
            }

            // Language Switcher (RU / EN)
            item {
                GrammSurfaceCard {
                    Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.languageTag == "ru",
                            onClick = { viewModel.selectLanguage("ru") },
                            label = { Text(stringResource(R.string.settings_language_ru)) }
                        )
                        FilterChip(
                            selected = settings.languageTag == "en",
                            onClick = { viewModel.selectLanguage("en") },
                            label = { Text(stringResource(R.string.settings_language_en)) }
                        )
                    }
                }
            }

            // Theme & Appearance Studio (5 curated luxury palettes, zero bright green)
            item {
                GrammSurfaceCard {
                    Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))

                    Text(stringResource(R.string.theme_mode), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.DARK to R.string.theme_dark,
                            ThemeMode.OLED to R.string.theme_oled,
                            ThemeMode.LIGHT to R.string.theme_light,
                            ThemeMode.SYSTEM to R.string.theme_system
                        ).forEach { (mode, resId) ->
                            FilterChip(
                                selected = theme.themeMode == mode,
                                onClick = { viewModel.updateTheme { it.copy(themeMode = mode) } },
                                label = { Text(stringResource(resId)) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.theme_dynamic), style = MaterialTheme.typography.bodyMedium)
                        GrammSwitch(
                            checked = theme.useDynamicColor,
                            onCheckedChange = { dyn -> viewModel.updateTheme { it.copy(useDynamicColor = dyn) } }
                        )
                    }

                    Text(stringResource(R.string.theme_presets), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreset.entries.forEach { preset ->
                            val selected = !theme.useDynamicColor && theme.preset == preset
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    viewModel.updateTheme {
                                        it.copy(
                                            preset = preset,
                                            primaryColorHex = preset.primaryHex,
                                            secondaryColorHex = preset.secondaryHex,
                                            useDynamicColor = false
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.darkBgHex))
                                            .border(2.dp, Color(preset.primaryHex), CircleShape)
                                    )
                                },
                                label = { Text(stringResource(presetNameRes(preset))) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("${stringResource(R.string.theme_corners)}: ${theme.cornerRadiusDp} dp", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = theme.cornerRadiusDp.toFloat(),
                        onValueChange = { v -> viewModel.updateTheme { it.copy(cornerRadiusDp = v.toInt()) } },
                        valueRange = 8f..28f
                    )

                    Text(stringResource(R.string.theme_density), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            DensityMode.COMPACT to R.string.theme_density_compact,
                            DensityMode.COMFORTABLE to R.string.theme_density_comfortable,
                            DensityMode.SPACIOUS to R.string.theme_density_spacious
                        ).forEach { (d, resId) ->
                            FilterChip(
                                selected = theme.densityMode == d,
                                onClick = { viewModel.updateTheme { it.copy(densityMode = d) } },
                                label = { Text(stringResource(resId)) }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.theme_indicator_style), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            IndicatorStyle.RING to R.string.theme_indicator_ring,
                            IndicatorStyle.ARC to R.string.theme_indicator_arc,
                            IndicatorStyle.LINEAR to R.string.theme_indicator_linear,
                            IndicatorStyle.MINIMAL to R.string.theme_indicator_minimal
                        ).forEach { (st, resId) ->
                            FilterChip(
                                selected = theme.indicatorStyle == st,
                                onClick = { viewModel.updateTheme { it.copy(indicatorStyle = st) } },
                                label = { Text(stringResource(resId)) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            GrammCalorieIndicator(
                                consumed = 1480,
                                goal = 2100,
                                consumedLabel = stringResource(R.string.dashboard_consumed),
                                remainingLabel = stringResource(R.string.dashboard_remaining),
                                overLabel = stringResource(R.string.dashboard_over),
                                unitLabel = unitKcal,
                                styleOverride = theme.indicatorStyle
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.theme_contrast), style = MaterialTheme.typography.bodyMedium)
                        GrammSwitch(
                            checked = theme.contrastMode == ContrastMode.HIGH,
                            onCheckedChange = { high ->
                                viewModel.updateTheme {
                                    it.copy(contrastMode = if (high) ContrastMode.HIGH else ContrastMode.STANDARD)
                                }
                            }
                        )
                    }
                }
            }

            // Notifications & Reminders (Unified Smart Schedule)
            item {
                NotificationSettingsSection(
                    viewModel = viewModel,
                    settings = settings,
                    onOpenWaterReminders = onOpenHydration,
                    onOpenMealReminders = onOpenDiary
                )
            }

            // Export (CSV / PDF) & JSON Backup
            item {
                GrammSurfaceCard {
                    Text(stringResource(R.string.settings_export_backup), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.exportCsv { file ->
                                    viewModel.postStatus(exportSuccessLabel)
                                    shareFile(file, "text/csv")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.export_csv_diary)) }

                        OutlinedButton(
                            onClick = {
                                viewModel.exportPdf { file ->
                                    viewModel.postStatus(exportSuccessLabel)
                                    shareFile(file, "application/pdf")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.export_pdf_report)) }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    viewModel.createBackup {
                                        viewModel.postStatus(exportSuccessLabel)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(stringResource(R.string.backup_create)) }

                            FilledTonalButton(
                                onClick = {
                                    viewModel.restoreBackup { res ->
                                        res.fold(
                                            onSuccess = { count ->
                                                viewModel.postStatus(context.getString(R.string.settings_backup_restored_fmt, count))
                                            },
                                            onFailure = {
                                                viewModel.postStatus(backupFailedLabel)
                                            }
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(stringResource(R.string.backup_restore)) }
                        }
                    }
                }
            }

            // Privacy & Data Transparency
            item {
                GrammSurfaceCard {
                    Text(stringResource(R.string.settings_privacy), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.privacy_local_data), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.privacy_external_data), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.privacy_cloud_sync), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        GrammSwitch(
                            checked = settings.cloudSyncEnabled,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(cloudSyncEnabled = c) } }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.privacy_delete_all))
                    }
                }
            }
        }
    }

    if (showGoalsDialog) {
        var kcal by remember { mutableStateOf(goals.targetCalories.toString()) }
        var p by remember { mutableStateOf(goals.proteinGrams.toString()) }
        var f by remember { mutableStateOf(goals.fatGrams.toString()) }
        var c by remember { mutableStateOf(goals.carbsGrams.toString()) }
        var fiber by remember { mutableStateOf(goals.fiberGrams.toString()) }
        var water by remember { mutableStateOf(goals.waterGoalMl.toString()) }
        var salt by remember { mutableStateOf(String.format(Locale.US, "%.1f", goals.saltGoalGrams)) }

        AlertDialog(
            onDismissRequest = { showGoalsDialog = false },
            title = { Text(stringResource(R.string.settings_profile_goals)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kcal,
                        onValueChange = { kcal = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.settings_goals_calories)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = p,
                            onValueChange = { p = it.filter { ch -> ch.isDigit() } },
                            label = { Text(pShort) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = f,
                            onValueChange = { f = it.filter { ch -> ch.isDigit() } },
                            label = { Text(fShort) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = c,
                            onValueChange = { c = it.filter { ch -> ch.isDigit() } },
                            label = { Text(cShort) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = fiber,
                        onValueChange = { fiber = it.filter { ch -> ch.isDigit() } },
                        label = { Text("${stringResource(R.string.macro_fiber)} ($unitG)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = water,
                            onValueChange = { water = it.filter { ch -> ch.isDigit() } },
                            label = { Text(stringResource(R.string.settings_goals_water)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = salt,
                            onValueChange = { salt = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text(stringResource(R.string.settings_goals_salt)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Text(
                        stringResource(R.string.salt_who_guideline),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveManualGoals(
                        goals.copy(
                            targetCalories = kcal.toIntOrNull()?.coerceAtLeast(1000) ?: goals.targetCalories,
                            proteinGrams = p.toIntOrNull() ?: goals.proteinGrams,
                            fatGrams = f.toIntOrNull() ?: goals.fatGrams,
                            carbsGrams = c.toIntOrNull() ?: goals.carbsGrams,
                            fiberGrams = fiber.toIntOrNull()?.coerceIn(10, 120) ?: goals.fiberGrams,
                            waterGoalMl = water.toIntOrNull()?.coerceAtLeast(500) ?: goals.waterGoalMl,
                            saltGoalGrams = salt.toDoubleOrNull()?.coerceIn(1.0, 20.0) ?: goals.saltGoalGrams
                        )
                    )
                    showGoalsDialog = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showGoalsDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }


    if (showCalcInfoDialog) {
        AlertDialog(
            onDismissRequest = { showCalcInfoDialog = false },
            title = { Text(stringResource(R.string.settings_how_goals_calculated)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val bmrDisplay = if (goals.bmrRangeMinKcal != null && goals.bmrRangeMaxKcal != null) {
                        "${goals.bmrRangeMinKcal}–${goals.bmrRangeMaxKcal} (${goals.bmrKcal})"
                    } else {
                        "${goals.bmrKcal}"
                    }
                    Text(
                        text = "BMR: $bmrDisplay $unitKcal • TDEE: ${goals.tdeeKcal} $unitKcal • ${stringResource(R.string.dashboard_goal)}: ${goals.targetCalories} $unitKcal",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.calc_method_full_body),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (goals.isManualOverride) {
                        Text(
                            text = stringResource(R.string.calc_manual_override_active),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCalcInfoDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showGoalHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showGoalHistoryDialog = false },
            title = { Text(stringResource(R.string.settings_goal_history)) },
            text = {
                if (goalHistory.isEmpty()) {
                    Text(stringResource(R.string.settings_goal_history_empty), style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        goalHistory.take(8).forEach { h ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${h.targetCalories} $unitKcal • $pShort ${h.proteinGrams} / $fShort ${h.fatGrams} / $cShort ${h.carbsGrams}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${h.reason} • ${String.format(Locale.US, "%.1f", h.weightKgAtChange)} kg • TDEE ${h.tdeeKcal}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGoalHistoryDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.settings_delete_confirm_title)) },
            text = { Text(stringResource(R.string.settings_delete_confirm_body)) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        viewModel.clearAllUserData()
                        showDeleteConfirm = false
                        viewModel.postStatus(dataDeletedLabel)
                    }
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun AppIconPreviewTile(variant: AppIconVariant, sizeDp: Int) {
    val bgRes = AppIconManager.backgroundDrawableRes(variant)
    val fgRes = AppIconManager.foregroundDrawableRes(variant)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp * 0.26f).dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = RoundedCornerShape((sizeDp * 0.26f).dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = bgRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )
        Image(
            painter = painterResource(id = fgRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun iconNameRes(variant: AppIconVariant): Int = when (variant) {
    AppIconVariant.GRAPHITE -> R.string.icon_graphite_name
    AppIconVariant.OBSIDIAN -> R.string.icon_obsidian_name
    AppIconVariant.MIDNIGHT -> R.string.icon_midnight_name
    AppIconVariant.SILVER -> R.string.icon_silver_name
    AppIconVariant.MINIMAL -> R.string.icon_minimal_name
    AppIconVariant.SIGNATURE -> R.string.icon_signature_name
}

private fun iconDescRes(variant: AppIconVariant): Int = when (variant) {
    AppIconVariant.GRAPHITE -> R.string.icon_graphite_desc
    AppIconVariant.OBSIDIAN -> R.string.icon_obsidian_desc
    AppIconVariant.MIDNIGHT -> R.string.icon_midnight_desc
    AppIconVariant.SILVER -> R.string.icon_silver_desc
    AppIconVariant.MINIMAL -> R.string.icon_minimal_desc
    AppIconVariant.SIGNATURE -> R.string.icon_signature_desc
}

private fun presetNameRes(preset: ThemePreset): Int = when (preset) {
    ThemePreset.GRAPHITE -> R.string.preset_graphite
    ThemePreset.OBSIDIAN -> R.string.preset_obsidian
    ThemePreset.MIDNIGHT -> R.string.preset_midnight
    ThemePreset.SILVER -> R.string.preset_silver
    ThemePreset.SOFT_NEUTRAL -> R.string.preset_soft_neutral
}
