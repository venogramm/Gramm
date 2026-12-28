package com.gramm.app.features.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gramm.app.R
import com.gramm.app.data.local.entity.AppSettingsEntity
import com.gramm.app.data.local.entity.MealEntity
import com.gramm.app.domain.calculator.HydrationReminderPolicy
import com.gramm.app.domain.calculator.MealReminderPolicy
import com.gramm.app.domain.calculator.ReminderScheduleCalculator
import com.gramm.app.presentation.components.GrammSurfaceCard
import com.gramm.app.presentation.components.GrammSwitch
import com.gramm.app.presentation.viewmodel.GrammViewModel
import com.gramm.app.worker.NotificationDiagnostics
import com.gramm.app.worker.ReminderNotificationHelper
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
private fun rememberNotificationDiagnostics(): Pair<NotificationDiagnostics, () -> Unit> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var diagnostics by remember { mutableStateOf(ReminderNotificationHelper.inspectDiagnostics(context)) }
    val refresh = { diagnostics = ReminderNotificationHelper.inspectDiagnostics(context) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                diagnostics = ReminderNotificationHelper.inspectDiagnostics(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return diagnostics to refresh
}

/**
 * System-level Notifications & Permissions section inside SettingsScreen.
 * User-facing Water and Meal reminder schedules live in HydrationScreen and DiaryScreen respectively
 * to eliminate duplication and keep Settings focused on system permissions, diagnostics, and global mute.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationSettingsSection(
    viewModel: GrammViewModel,
    settings: AppSettingsEntity,
    onOpenWaterReminders: () -> Unit,
    onOpenMealReminders: () -> Unit
) {
    val context = LocalContext.current
    val (diagnostics, refreshDiagnostics) = rememberNotificationDiagnostics()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshDiagnostics()
        viewModel.updateSettings { it.copy(notificationPermissionPrompted = true) }
    }

    val nowMs = System.currentTimeMillis()
    val isMuted = settings.notificationsMutedUntilEpochMs > nowMs
    val mutedTimeStr = remember(settings.notificationsMutedUntilEpochMs) {
        if (settings.notificationsMutedUntilEpochMs > 0L) {
            Instant.ofEpochMilli(settings.notificationsMutedUntilEpochMs)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))
        } else ""
    }

    val testSentMsg = stringResource(R.string.notif_test_sent)
    val testFailedMsg = stringResource(R.string.notif_test_failed)

    GrammSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.settings_notifications), style = MaterialTheme.typography.titleMedium)
            }
            GrammSwitch(
                checked = settings.notificationsMasterEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !diagnostics.hasPostPermission) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.updateSettings { it.copy(notificationsMasterEnabled = enabled) }
                }
            )
        }

        Spacer(Modifier.height(10.dp))

        // Live Notification Diagnostics Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(
                1.dp,
                if (diagnostics.isFullyReady) MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
            )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    stringResource(R.string.notif_diag_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                DiagStatusRow(
                    ok = diagnostics.hasPostPermission && diagnostics.areSystemNotificationsEnabled,
                    label = if (diagnostics.hasPostPermission && diagnostics.areSystemNotificationsEnabled)
                        stringResource(R.string.notif_diag_perm_ok)
                    else
                        stringResource(R.string.notif_diag_perm_missing)
                )
                DiagStatusRow(
                    ok = diagnostics.isHydrationChannelEnabled && diagnostics.isMealsChannelEnabled,
                    label = if (diagnostics.isHydrationChannelEnabled && diagnostics.isMealsChannelEnabled)
                        stringResource(R.string.notif_diag_channels_ok)
                    else
                        stringResource(R.string.notif_diag_channels_off)
                )
                DiagStatusRow(
                    ok = diagnostics.canScheduleExactAlarms,
                    label = if (diagnostics.canScheduleExactAlarms)
                        stringResource(R.string.notif_diag_exact_ok)
                    else
                        stringResource(R.string.notif_diag_exact_missing)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    if (!diagnostics.hasPostPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        FilledTonalButton(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text(stringResource(R.string.notif_permission_request)) }
                    }
                    if (!diagnostics.isFullyReady) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(ReminderNotificationHelper.buildSystemNotificationSettingsIntent(context))
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text(stringResource(R.string.notif_open_system_settings)) }
                    }
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !diagnostics.hasPostPermission) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                val ok = ReminderNotificationHelper.sendTestNotification(context)
                                viewModel.postStatus(if (ok) testSentMsg else testFailedMsg)
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.notif_send_test))
                    }
                }
            }
        }

        AnimatedVisibility(visible = settings.notificationsMasterEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 12.dp)) {
                if (isMuted) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.notif_muted_until_fmt, mutedTimeStr),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearNotificationMute() }) {
                            Text(stringResource(R.string.notif_resume))
                        }
                    }
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(
                            onClick = { viewModel.muteNotificationsForHours(2) },
                            leadingIcon = { Icon(Icons.Rounded.NotificationsPaused, null, Modifier.size(16.dp)) },
                            label = { Text(stringResource(R.string.notif_pause_2h)) }
                        )
                        AssistChip(
                            onClick = { viewModel.muteNotificationsUntilTomorrow() },
                            label = { Text(stringResource(R.string.notif_pause_today)) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    stringResource(R.string.notif_manage_in_sections_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = onOpenWaterReminders,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.notif_go_water_reminders), maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onOpenMealReminders,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.notif_go_meal_reminders), maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * Water Reminders card embedded directly inside HydrationScreen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaterRemindersCard(
    viewModel: GrammViewModel,
    settings: AppSettingsEntity,
    isRussian: Boolean
) {
    val context = LocalContext.current
    val (diagnostics, refreshDiagnostics) = rememberNotificationDiagnostics()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshDiagnostics()
        viewModel.updateSettings { it.copy(notificationPermissionPrompted = true) }
    }

    var showCustomIntervalDialog by remember { mutableStateOf(false) }
    var showWaterStartPicker by remember { mutableStateOf(false) }
    var showWaterEndPicker by remember { mutableStateOf(false) }

    val activeWaterDays = remember(settings.waterReminderDaysCsv) {
        ReminderScheduleCalculator.parseDaysCsv(settings.waterReminderDaysCsv)
    }
    val nowMs = System.currentTimeMillis()
    val nextHydrationPreview = remember(settings, nowMs) {
        val nextMs = ReminderScheduleCalculator.computeNextHydrationTriggerMs(
            policy = HydrationReminderPolicy(
                masterEnabled = settings.notificationsMasterEnabled,
                enabled = settings.waterRemindersEnabled,
                intervalMinutes = settings.waterReminderIntervalMinutes,
                startMinutesOfDay = settings.waterReminderStartMinutes,
                endMinutesOfDay = settings.waterReminderEndMinutes,
                activeDaysOfWeek = ReminderScheduleCalculator.parseDaysCsv(settings.waterReminderDaysCsv),
                mutedUntilEpochMs = settings.notificationsMutedUntilEpochMs
            ),
            nowEpochMs = nowMs,
            goalReachedToday = false,
            lastDrinkEpochMs = null
        )
        nextMs?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd.MM • HH:mm"))
        }
    }

    val dayLabels = if (isRussian) {
        listOf(1 to "Пн", 2 to "Вт", 3 to "Ср", 4 to "Чт", 5 to "Пт", 6 to "Сб", 7 to "Вс")
    } else {
        listOf(1 to "Mo", 2 to "Tu", 3 to "We", 4 to "Th", 5 to "Fr", 6 to "Sa", 7 to "Su")
    }
    val scheduleResetMsg = stringResource(R.string.notif_schedule_reset_done)
    val permissionMissing = !diagnostics.hasPostPermission || !diagnostics.areSystemNotificationsEnabled

    GrammSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.NotificationsNone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.settings_reminders_water), style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(R.string.notif_water_smart_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            GrammSwitch(
                checked = settings.waterRemindersEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !diagnostics.hasPostPermission) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.updateSettings {
                        it.copy(
                            waterRemindersEnabled = enabled,
                            notificationsMasterEnabled = if (enabled) true else it.notificationsMasterEnabled
                        )
                    }
                }
            )
        }

        if (settings.waterRemindersEnabled && permissionMissing) {
            Spacer(Modifier.height(8.dp))
            ReminderPermissionWarningBanner(
                onRequestOrOpen = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !diagnostics.hasPostPermission) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        runCatching {
                            context.startActivity(ReminderNotificationHelper.buildSystemNotificationSettingsIntent(context))
                        }
                    }
                }
            )
        }

        AnimatedVisibility(visible = settings.waterRemindersEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimeWindowChipCard(
                        label = stringResource(R.string.notif_window_from),
                        timeText = ReminderScheduleCalculator.formatMinutesToHhMm(settings.waterReminderStartMinutes),
                        onClick = { showWaterStartPicker = true },
                        modifier = Modifier.weight(1f)
                    )
                    TimeWindowChipCard(
                        label = stringResource(R.string.notif_window_to),
                        timeText = ReminderScheduleCalculator.formatMinutesToHhMm(settings.waterReminderEndMinutes),
                        onClick = { showWaterEndPicker = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (nextHydrationPreview != null && !permissionMissing) {
                    Text(
                        stringResource(R.string.notif_next_trigger_fmt, nextHydrationPreview),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(stringResource(R.string.notif_interval_label), style = MaterialTheme.typography.labelMedium)
                val presets = listOf(
                    30 to stringResource(R.string.notif_int_30m),
                    45 to stringResource(R.string.notif_int_45m),
                    60 to stringResource(R.string.notif_int_1h),
                    90 to stringResource(R.string.notif_int_90m),
                    120 to stringResource(R.string.notif_int_2h)
                )
                val isCustomInterval = presets.none { it.first == settings.waterReminderIntervalMinutes }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (mins, label) ->
                        FilterChip(
                            selected = settings.waterReminderIntervalMinutes == mins,
                            onClick = { viewModel.updateSettings { it.copy(waterReminderIntervalMinutes = mins) } },
                            label = { Text(label) }
                        )
                    }
                    FilterChip(
                        selected = isCustomInterval,
                        onClick = { showCustomIntervalDialog = true },
                        label = {
                            Text(
                                if (isCustomInterval) "${settings.waterReminderIntervalMinutes} ${stringResource(R.string.unit_min)}"
                                else stringResource(R.string.notif_int_custom)
                            )
                        }
                    )
                }

                Text(stringResource(R.string.notif_days_label), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayLabels.forEach { (dayNum, label) ->
                        val selected = dayNum in activeWaterDays
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = if (selected && activeWaterDays.size > 1) activeWaterDays - dayNum else activeWaterDays + dayNum
                                viewModel.updateSettings { it.copy(waterReminderDaysCsv = next.sorted().joinToString(",")) }
                            },
                            label = { Text(label) }
                        )
                    }
                }

                TextButton(
                    onClick = {
                        viewModel.updateSettings {
                            it.copy(
                                waterReminderStartMinutes = 9 * 60,
                                waterReminderEndMinutes = 21 * 60,
                                waterReminderIntervalMinutes = 90,
                                waterReminderDaysCsv = "1,2,3,4,5,6,7",
                                notificationsMutedUntilEpochMs = 0L
                            )
                        }
                        viewModel.postStatus(scheduleResetMsg)
                    },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.notif_reset_schedule))
                }
            }
        }
    }

    if (showWaterStartPicker) {
        GrammTimePickerDialog(
            title = stringResource(R.string.notif_pick_start_time),
            initialHour = (settings.waterReminderStartMinutes / 60).coerceIn(0, 23),
            initialMinute = (settings.waterReminderStartMinutes % 60).coerceIn(0, 59),
            onDismiss = { showWaterStartPicker = false },
            onConfirm = { h, m ->
                val newStart = h * 60 + m
                val adjustedEnd = if (settings.waterReminderEndMinutes <= newStart) {
                    (newStart + 60).coerceAtMost(23 * 60 + 55)
                } else settings.waterReminderEndMinutes
                viewModel.updateSettings {
                    it.copy(waterReminderStartMinutes = newStart, waterReminderEndMinutes = adjustedEnd)
                }
                showWaterStartPicker = false
            }
        )
    }

    if (showWaterEndPicker) {
        GrammTimePickerDialog(
            title = stringResource(R.string.notif_pick_end_time),
            initialHour = (settings.waterReminderEndMinutes / 60).coerceIn(0, 23),
            initialMinute = (settings.waterReminderEndMinutes % 60).coerceIn(0, 59),
            onDismiss = { showWaterEndPicker = false },
            onConfirm = { h, m ->
                val newEnd = h * 60 + m
                val adjustedStart = if (newEnd <= settings.waterReminderStartMinutes) {
                    (newEnd - 60).coerceAtLeast(0)
                } else settings.waterReminderStartMinutes
                viewModel.updateSettings {
                    it.copy(waterReminderStartMinutes = adjustedStart, waterReminderEndMinutes = newEnd)
                }
                showWaterEndPicker = false
            }
        )
    }

    if (showCustomIntervalDialog) {
        var customMinText by remember { mutableStateOf(settings.waterReminderIntervalMinutes.toString()) }
        AlertDialog(
            onDismissRequest = { showCustomIntervalDialog = false },
            title = { Text(stringResource(R.string.notif_int_custom)) },
            text = {
                OutlinedTextField(
                    value = customMinText,
                    onValueChange = { customMinText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.notif_int_custom_minutes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val mins = (customMinText.toIntOrNull() ?: 60).coerceIn(15, 480)
                    viewModel.updateSettings { it.copy(waterReminderIntervalMinutes = mins) }
                    showCustomIntervalDialog = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomIntervalDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

/**
 * Meal Reminders card embedded directly inside DiaryScreen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealRemindersCard(
    viewModel: GrammViewModel,
    settings: AppSettingsEntity,
    meals: List<MealEntity>,
    isRussian: Boolean
) {
    val context = LocalContext.current
    val (diagnostics, refreshDiagnostics) = rememberNotificationDiagnostics()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshDiagnostics()
        viewModel.updateSettings { it.copy(notificationPermissionPrompted = true) }
    }

    var expanded by remember { mutableStateOf(false) }
    var pickingTimeForMeal by remember { mutableStateOf<MealEntity?>(null) }
    var editingDaysForMeal by remember { mutableStateOf<MealEntity?>(null) }

    val dayLabels = if (isRussian) {
        listOf(1 to "Пн", 2 to "Вт", 3 to "Ср", 4 to "Чт", 5 to "Пт", 6 to "Сб", 7 to "Вс")
    } else {
        listOf(1 to "Mo", 2 to "Tu", 3 to "We", 4 to "Th", 5 to "Fr", 6 to "Sa", 7 to "Su")
    }

    val visibleMeals = remember(meals) { meals.filter { !it.isHidden } }
    val activeCount = visibleMeals.count { it.reminderEnabled }
    val nowMs = System.currentTimeMillis()
    val permissionMissing = !diagnostics.hasPostPermission || !diagnostics.areSystemNotificationsEnabled

    GrammSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.NotificationsNone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.settings_reminders_meals), style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    if (settings.mealRemindersEnabled) {
                        stringResource(R.string.notif_meal_active_count_fmt, activeCount, visibleMeals.size)
                    } else {
                        stringResource(R.string.notif_meal_smart_hint)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            GrammSwitch(
                checked = settings.mealRemindersEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !diagnostics.hasPostPermission) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    if (enabled) expanded = true
                    viewModel.updateSettings {
                        it.copy(
                            mealRemindersEnabled = enabled,
                            notificationsMasterEnabled = if (enabled) true else it.notificationsMasterEnabled
                        )
                    }
                }
            )
        }

        if (settings.mealRemindersEnabled && permissionMissing) {
            Spacer(Modifier.height(8.dp))
            ReminderPermissionWarningBanner(
                onRequestOrOpen = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !diagnostics.hasPostPermission) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        runCatching {
                            context.startActivity(ReminderNotificationHelper.buildSystemNotificationSettingsIntent(context))
                        }
                    }
                }
            )
        }

        if (settings.mealRemindersEnabled) {
            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    if (expanded) stringResource(R.string.notif_hide_schedule)
                    else stringResource(R.string.notif_configure_schedule)
                )
            }
        }

        AnimatedVisibility(visible = settings.mealRemindersEnabled && expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                visibleMeals.forEach { meal ->
                    val mealDays = ReminderScheduleCalculator.parseDaysCsv(meal.reminderDaysCsv)
                    val mealName = if (isRussian) meal.nameRu else meal.nameEn
                    val nextMealMs = ReminderScheduleCalculator.computeNextMealTriggerMs(
                        policy = MealReminderPolicy(
                            mealId = meal.id,
                            masterEnabled = settings.notificationsMasterEnabled,
                            globalMealsEnabled = settings.mealRemindersEnabled,
                            mealEnabled = meal.reminderEnabled,
                            scheduledTimeHhMm = meal.scheduledTime,
                            activeDaysOfWeek = mealDays,
                            mutedUntilEpochMs = settings.notificationsMutedUntilEpochMs
                        ),
                        nowEpochMs = nowMs,
                        alreadyLoggedForMealToday = false
                    )
                    val nextMealStr = nextMealMs?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("dd.MM • HH:mm"))
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mealName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    if (meal.reminderEnabled && nextMealStr != null && !permissionMissing) {
                                        Text(
                                            stringResource(R.string.notif_next_trigger_fmt, nextMealStr),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                GrammSwitch(
                                    checked = meal.reminderEnabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.updateMeal(meal.copy(reminderEnabled = enabled))
                                    }
                                )
                            }
                            if (meal.reminderEnabled) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilledTonalButton(
                                        onClick = { pickingTimeForMeal = meal },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(meal.scheduledTime, fontWeight = FontWeight.SemiBold)
                                    }
                                    OutlinedButton(
                                        onClick = { editingDaysForMeal = meal },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            if (mealDays.size == 7) stringResource(R.string.notif_every_day)
                                            else mealDays.sorted().mapNotNull { d -> dayLabels.firstOrNull { it.first == d }?.second }.joinToString(", ")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pickingTimeForMeal?.let { meal ->
        val mins = ReminderScheduleCalculator.parseTimeToMinutes(meal.scheduledTime, 12 * 60)
        val mealName = if (isRussian) meal.nameRu else meal.nameEn
        GrammTimePickerDialog(
            title = mealName,
            initialHour = (mins / 60).coerceIn(0, 23),
            initialMinute = (mins % 60).coerceIn(0, 59),
            onDismiss = { pickingTimeForMeal = null },
            onConfirm = { h, m ->
                val hhMm = ReminderScheduleCalculator.formatMinutesToHhMm(h * 60 + m)
                viewModel.updateMeal(meal.copy(scheduledTime = hhMm))
                pickingTimeForMeal = null
            }
        )
    }

    editingDaysForMeal?.let { meal ->
        var selectedDays by remember(meal) {
            mutableStateOf(ReminderScheduleCalculator.parseDaysCsv(meal.reminderDaysCsv))
        }
        val mealName = if (isRussian) meal.nameRu else meal.nameEn
        AlertDialog(
            onDismissRequest = { editingDaysForMeal = null },
            title = { Text(mealName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.notif_days_label), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        dayLabels.forEach { (dayNum, label) ->
                            val selected = dayNum in selectedDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedDays = if (selected && selectedDays.size > 1) selectedDays - dayNum else selectedDays + dayNum
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val daysCsv = selectedDays.sorted().joinToString(",")
                    viewModel.updateMeal(meal.copy(reminderDaysCsv = daysCsv))
                    editingDaysForMeal = null
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingDaysForMeal = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun ReminderPermissionWarningBanner(onRequestOrOpen: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                stringResource(R.string.notif_diag_perm_missing),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            TextButton(onClick = onRequestOrOpen) {
                Text(stringResource(R.string.notif_permission_request))
            }
        }
    }
}

@Composable
private fun DiagStatusRow(ok: Boolean, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp)
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TimeWindowChipCard(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(timeText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Icon(
                Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrammTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )
    var useKeyboardInput by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { useKeyboardInput = !useKeyboardInput }) {
                    Icon(
                        if (useKeyboardInput) Icons.Rounded.Schedule else Icons.Rounded.Keyboard,
                        contentDescription = null
                    )
                }
            }
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (useKeyboardInput) {
                    TimeInput(state = state)
                } else {
                    TimePicker(state = state)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(state.hour, state.minute) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
