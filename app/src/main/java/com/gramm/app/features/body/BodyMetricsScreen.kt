package com.gramm.app.features.body

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gramm.app.R
import com.gramm.app.core.date.DateUtils
import com.gramm.app.data.local.entity.BodyMeasurementEntity
import com.gramm.app.domain.calculator.BodyMetricsAnalyzer
import com.gramm.app.domain.calculator.WeightPoint
import com.gramm.app.domain.model.BodyPeriod
import com.gramm.app.presentation.components.GrammSurfaceCard
import com.gramm.app.presentation.components.GrammTrendChart
import com.gramm.app.presentation.theme.LocalGrammDesignTokens
import com.gramm.app.presentation.viewmodel.GrammViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyMetricsScreen(viewModel: GrammViewModel) {
    val tokens = LocalGrammDesignTokens.current
    val selectedDate by viewModel.selectedDate.collectAsState()
    val weights by viewModel.weightEntries.collectAsState()
    val measurements by viewModel.bodyMeasurements.collectAsState()

    var period by remember { mutableStateOf(BodyPeriod.MONTH) }
    var showWeightDialog by remember { mutableStateOf(false) }
    var showMeasurementsDialog by remember { mutableStateOf(false) }

    val unitKg = stringResource(R.string.unit_kg)
    val unitCm = stringResource(R.string.unit_cm)
    val waistShort = stringResource(R.string.body_waist_short)
    val hipsShort = stringResource(R.string.body_hips_short)
    val chestShort = stringResource(R.string.body_chest_short)
    val armsShort = stringResource(R.string.body_arms_short)
    val legsShort = stringResource(R.string.body_legs_short)
    val fatShort = stringResource(R.string.body_fat_short)

    val stats = remember(weights, period, selectedDate) {
        BodyMetricsAnalyzer.analyzePeriod(
            allPoints = weights.map { WeightPoint(it.dateEpochDay, it.weightKg) },
            period = period,
            referenceEpochDay = selectedDate
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.body_title)) })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(tokens.sectionSpacing)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { showWeightDialog = true }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.body_log_weight))
                    }
                    OutlinedButton(onClick = { showMeasurementsDialog = true }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.body_log_measurements))
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        BodyPeriod.WEEK to R.string.body_period_week,
                        BodyPeriod.MONTH to R.string.body_period_month,
                        BodyPeriod.THREE_MONTHS to R.string.body_period_3m,
                        BodyPeriod.YEAR to R.string.body_period_year,
                        BodyPeriod.ALL to R.string.body_period_all
                    ).forEach { (p, resId) ->
                        FilterChip(
                            selected = period == p,
                            onClick = { period = p },
                            label = { Text(stringResource(resId)) }
                        )
                    }
                }
            }

            item {
                GrammSurfaceCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(stringResource(R.string.body_current_weight), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                stats.latestWeightKg?.let { "${String.format(Locale.US, "%.1f", it)} $unitKg" } ?: "—",
                                style = MaterialTheme.typography.headlineMedium
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.body_ema_trend), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                stats.latestSmoothedKg?.let { "${String.format(Locale.US, "%.1f", it)} $unitKg" } ?: "—",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.body_change), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                stats.deltaKg?.let { "${if (it >= 0) "+" else ""}${String.format(Locale.US, "%.1f", it)} $unitKg" } ?: "—",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (stats.trendPoints.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        GrammTrendChart(
                            values = stats.trendPoints.map { it.rawWeightKg },
                            secondaryValues = stats.trendPoints.map { it.smoothedWeightKg },
                            modifier = Modifier.fillMaxWidth().height(140.dp)
                        )
                    }
                }
            }

            item {
                Text(stringResource(R.string.body_history), style = MaterialTheme.typography.titleMedium)
            }

            if (weights.isEmpty() && measurements.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.body_no_weights),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(weights.reversed(), key = { "w_${it.id}" }) { w ->
                GrammSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${String.format(Locale.US, "%.1f", w.weightKg)} $unitKg", style = MaterialTheme.typography.titleMedium)
                            Text(DateUtils.formatMedium(w.dateEpochDay), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.deleteWeight(w.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        }
                    }
                }
            }

            items(measurements, key = { "m_${it.id}" }) { m ->
                GrammSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(DateUtils.formatMedium(m.dateEpochDay), style = MaterialTheme.typography.titleMedium)
                            val parts = listOfNotNull(
                                m.waistCm?.let { "$waistShort $it $unitCm" },
                                m.hipsCm?.let { "$hipsShort $it $unitCm" },
                                m.chestCm?.let { "$chestShort $it $unitCm" },
                                m.armsCm?.let { "$armsShort $it $unitCm" },
                                m.legsCm?.let { "$legsShort $it $unitCm" },
                                m.bodyFatPct?.let { "$fatShort $it%" }
                            )
                            Text(parts.joinToString(" • "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.deleteBodyMeasurement(m.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        }
                    }
                }
            }
        }
    }

    if (showWeightDialog) {
        var wtText by remember { mutableStateOf(weights.lastOrNull()?.weightKg?.toString() ?: "70.0") }
        AlertDialog(
            onDismissRequest = { showWeightDialog = false },
            title = { Text(stringResource(R.string.body_log_weight)) },
            text = {
                OutlinedTextField(
                    value = wtText,
                    onValueChange = { wtText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.field_weight)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    wtText.toDoubleOrNull()?.let { viewModel.addWeight(it) }
                    showWeightDialog = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showWeightDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showMeasurementsDialog) {
        var waist by remember { mutableStateOf("") }
        var hips by remember { mutableStateOf("") }
        var chest by remember { mutableStateOf("") }
        var arms by remember { mutableStateOf("") }
        var legs by remember { mutableStateOf("") }
        var fat by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMeasurementsDialog = false },
            title = { Text(stringResource(R.string.body_log_measurements)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = waist, onValueChange = { waist = it }, label = { Text(stringResource(R.string.body_waist)) }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = hips, onValueChange = { hips = it }, label = { Text(stringResource(R.string.body_hips)) }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = chest, onValueChange = { chest = it }, label = { Text(stringResource(R.string.body_chest)) }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = arms, onValueChange = { arms = it }, label = { Text(stringResource(R.string.body_arms)) }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = legs, onValueChange = { legs = it }, label = { Text(stringResource(R.string.body_legs)) }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = fat, onValueChange = { fat = it }, label = { Text(stringResource(R.string.body_fat_pct)) }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addBodyMeasurement(
                        BodyMeasurementEntity(
                            dateEpochDay = selectedDate,
                            waistCm = waist.toDoubleOrNull(),
                            hipsCm = hips.toDoubleOrNull(),
                            chestCm = chest.toDoubleOrNull(),
                            armsCm = arms.toDoubleOrNull(),
                            legsCm = legs.toDoubleOrNull(),
                            bodyFatPct = fat.toDoubleOrNull()
                        )
                    )
                    showMeasurementsDialog = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showMeasurementsDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
