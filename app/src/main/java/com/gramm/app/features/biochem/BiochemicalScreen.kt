package com.gramm.app.features.biochem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gramm.app.R
import com.gramm.app.core.date.DateUtils
import com.gramm.app.domain.calculator.DailyNutrientSummary
import com.gramm.app.domain.model.NutrientCategory
import com.gramm.app.domain.model.NutrientValueStatus
import com.gramm.app.presentation.components.GrammSurfaceCard
import com.gramm.app.presentation.motion.GrammMotion
import com.gramm.app.presentation.theme.LocalGrammDesignTokens
import com.gramm.app.presentation.viewmodel.GrammViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BiochemicalScreen(viewModel: GrammViewModel) {
    val tokens = LocalGrammDesignTokens.current
    val selectedDate by viewModel.selectedDate.collectAsState()
    val summary by viewModel.biochemicalSummary.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    val isRussian = Locale.getDefault().language == "ru" || settings.languageTag == "ru"

    val grouped = remember(summary) { summary.groupBy { it.definition.category } }
    val categories = listOf(
        NutrientCategory.MACRO to R.string.biochem_cat_macros,
        NutrientCategory.ELECTROLYTE to R.string.biochem_cat_electrolytes,
        NutrientCategory.LIPID to R.string.biochem_cat_lipids,
        NutrientCategory.VITAMIN to R.string.biochem_cat_vitamins,
        NutrientCategory.MINERAL to R.string.biochem_cat_minerals
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.biochem_title))
                        Text(
                            DateUtils.formatMedium(selectedDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                GrammSurfaceCard {
                    Text(stringResource(R.string.biochem_subtitle), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.biochem_data_missing_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            categories.forEach { (cat, titleRes) ->
                val list = grouped[cat].orEmpty()
                if (list.isNotEmpty()) {
                    item(key = "hdr_${cat.name}") {
                        Text(
                            stringResource(titleRes),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    if (cat == NutrientCategory.ELECTROLYTE) {
                        item(key = "salt_sodium_note") {
                            GrammSurfaceCard {
                                Text(
                                    stringResource(R.string.salt_who_guideline),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.saltColor
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    stringResource(R.string.salt_sodium_equivalence_note),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    items(list, key = { it.definition.code }) { item ->
                        NutrientRowCard(item, isRussian)
                    }
                }
            }

            item {
                Text(
                    stringResource(R.string.biochem_not_diagnosis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun NutrientRowCard(item: DailyNutrientSummary, isRussian: Boolean) {
    val tokens = LocalGrammDesignTokens.current
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val name = if (isRussian) item.definition.nameRu else item.definition.nameEn
    val pct = item.percentOfTarget?.roundToInt()
    val isSaltOrSodium = item.definition.code == "salt" || item.definition.code == "sodium"
    val isOverLimit = isSaltOrSodium && (item.percentOfTarget ?: 0.0) > 100.0
    val unitLabel = when (item.definition.unit.lowercase()) {
        "g" -> stringResource(R.string.unit_g)
        "mg" -> stringResource(R.string.unit_mg)
        "mcg" -> stringResource(R.string.unit_mcg)
        else -> item.definition.unit
    }

    val animProgress by animateFloatAsState(
        targetValue = ((item.percentOfTarget ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_SLOW, reducedMotion),
        label = "nutrient_${item.definition.code}"
    )

    val barColor = when {
        item.status == NutrientValueStatus.UNKNOWN -> MaterialTheme.colorScheme.outlineVariant
        isOverLimit -> MaterialTheme.colorScheme.error
        isSaltOrSodium -> tokens.saltColor
        else -> MaterialTheme.colorScheme.primary
    }

    GrammSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (item.totalItemsCount == 0) stringResource(R.string.biochem_no_data_logged)
                    else stringResource(R.string.biochem_coverage_fmt, item.itemsWithDataCount, item.totalItemsCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val refFormatted = if (item.definition.code == "salt") {
                    String.format(Locale.US, "%.1f", item.definition.dailyReference)
                } else {
                    String.format(Locale.US, "%.0f", item.definition.dailyReference)
                }
                val amountLabel = when (item.status) {
                    NutrientValueStatus.UNKNOWN -> stringResource(R.string.food_unknown_nutrient)
                    NutrientValueStatus.ZERO -> stringResource(R.string.food_zero_nutrient)
                    NutrientValueStatus.KNOWN -> "${String.format(Locale.US, "%.1f", item.totalAmount ?: 0.0)} / $refFormatted $unitLabel"
                }
                Text(
                    amountLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (item.status == NutrientValueStatus.UNKNOWN)
                        MaterialTheme.colorScheme.onSurfaceVariant
                    else barColor
                )
                if (pct != null) {
                    Text("$pct%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { animProgress },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round
        )
    }
}
