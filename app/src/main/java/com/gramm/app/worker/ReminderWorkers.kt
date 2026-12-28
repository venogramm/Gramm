package com.gramm.app.worker

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gramm.app.GrammApplication
import com.gramm.app.MainActivity
import com.gramm.app.R
import com.gramm.app.core.date.DateUtils
import com.gramm.app.core.locale.AppLocaleManager
import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.local.entity.AppSettingsEntity
import com.gramm.app.domain.calculator.HydrationCalculator
import com.gramm.app.domain.calculator.HydrationLogItem
import com.gramm.app.domain.calculator.HydrationReminderPolicy
import com.gramm.app.domain.calculator.MealReminderPolicy
import com.gramm.app.domain.calculator.ReminderScheduleCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

data class NotificationDiagnostics(
    val hasPostPermission: Boolean,
    val areSystemNotificationsEnabled: Boolean,
    val isHydrationChannelEnabled: Boolean,
    val isMealsChannelEnabled: Boolean,
    val canScheduleExactAlarms: Boolean
) {
    val isFullyReady: Boolean
        get() = hasPostPermission && areSystemNotificationsEnabled && isHydrationChannelEnabled && isMealsChannelEnabled
}

object ReminderNotificationHelper {
    const val CHANNEL_HYDRATION = "gramm_hydration_v4"
    const val CHANNEL_MEALS = "gramm_meals_v4"

    const val ACTION_HYDRATION_ALARM = "com.gramm.app.action.HYDRATION_REMINDER"
    const val ACTION_MEAL_ALARM = "com.gramm.app.action.MEAL_REMINDER"
    const val EXTRA_MEAL_ID = "extra_meal_id"

    const val REQ_CODE_HYDRATION = 41001
    const val REQ_CODE_MEAL_BASE = 42000
    const val NOTIF_ID_HYDRATION = 2101
    const val NOTIF_ID_MEAL_BASE = 2200
    const val NOTIF_ID_TEST = 2999

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        } else {
            true
        }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun inspectDiagnostics(context: Context): NotificationDiagnostics {
        ensureChannels(context)
        val hasPerm = hasNotificationPermission(context)
        val sysEnabled = runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)
        var hydChannelOk = true
        var mealChannelOk = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val hyd = mgr?.getNotificationChannel(CHANNEL_HYDRATION)
            val meal = mgr?.getNotificationChannel(CHANNEL_MEALS)
            hydChannelOk = hyd == null || hyd.importance != NotificationManager.IMPORTANCE_NONE
            mealChannelOk = meal == null || meal.importance != NotificationManager.IMPORTANCE_NONE
        }
        return NotificationDiagnostics(
            hasPostPermission = hasPerm,
            areSystemNotificationsEnabled = sysEnabled,
            isHydrationChannelEnabled = hydChannelOk,
            isMealsChannelEnabled = mealChannelOk,
            canScheduleExactAlarms = canScheduleExactAlarms(context)
        )
    }

    fun buildSystemNotificationSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun buildExactAlarmSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildSystemNotificationSettingsIntent(context)
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val hydrationChannel = NotificationChannel(
                CHANNEL_HYDRATION,
                context.getString(R.string.notif_channel_hydration),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_hydration_desc)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val mealsChannel = NotificationChannel(
                CHANNEL_MEALS,
                context.getString(R.string.notif_channel_meals),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_meals_desc)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            mgr.createNotificationChannel(hydrationChannel)
            mgr.createNotificationChannel(mealsChannel)
        }
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_gramm)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()
        return runCatching {
            mgr.notify(notificationId, notif)
            true
        }.getOrDefault(false)
    }

    fun sendTestNotification(context: Context): Boolean {
        return showNotification(
            context = context,
            channelId = CHANNEL_HYDRATION,
            notificationId = NOTIF_ID_TEST,
            title = context.getString(R.string.notif_test_title),
            body = context.getString(R.string.notif_test_body)
        )
    }

    internal fun hydrationPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_HYDRATION_ALARM
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE_HYDRATION,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun mealPendingIntent(context: Context, mealId: Long): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_MEAL_ALARM
            putExtra(EXTRA_MEAL_ID, mealId)
        }
        val reqCode = REQ_CODE_MEAL_BASE + (mealId.toInt() and 0x0FFF)
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleAlarm(context: Context, triggerAtMs: Long, pi: PendingIntent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pi)
        runCatching {
            if (canScheduleExactAlarms(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }
    }

    private fun cancelAlarm(context: Context, pi: PendingIntent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        runCatching { am.cancel(pi) }
    }

    internal fun obtainDatabase(context: Context): GrammDatabase {
        val app = context.applicationContext as? GrammApplication
        return app?.container?.database ?: GrammDatabase.create(context.applicationContext)
    }

    /**
     * Cancels stale alarms and schedules the next valid Hydration and per-Meal alarms
     * based on live database state. Safe to call on startup, settings edit, drink/meal log, or boot.
     */
    suspend fun rescheduleAll(context: Context, db: GrammDatabase, nowEpochMs: Long = System.currentTimeMillis()) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) {
            cancelAlarm(context, hydrationPendingIntent(context))
            db.diaryDao().getAllMealsOnce().forEach { meal ->
                cancelAlarm(context, mealPendingIntent(context, meal.id))
            }
            return
        }
        val settings = db.profileAndSettingsDao().getAppSettingsOnce() ?: AppSettingsEntity()
        val goals = db.profileAndSettingsDao().getGoalsOnce()
        val today = DateUtils.todayEpochDay()
        val todayWater = db.hydrationAndBodyDao().getWaterForDateOnce(today)
        val waterGoalMl = goals?.waterGoalMl ?: 2350
        val effectiveWater = HydrationCalculator.summarize(
            todayWater.map { HydrationLogItem(it.volumeMl, it.beverageType, it.customCoefficient, it.calories, it.protein, it.fat, it.carbs) },
            waterGoalMl
        ).effectiveWaterMl
        val lastDrinkMs = todayWater.maxOfOrNull { it.createdAtEpochMs }

        // 1. Hydration alarm
        val hydrationPolicy = HydrationReminderPolicy(
            masterEnabled = settings.notificationsMasterEnabled,
            enabled = settings.waterRemindersEnabled,
            intervalMinutes = settings.waterReminderIntervalMinutes,
            startMinutesOfDay = settings.waterReminderStartMinutes,
            endMinutesOfDay = settings.waterReminderEndMinutes,
            activeDaysOfWeek = ReminderScheduleCalculator.parseDaysCsv(settings.waterReminderDaysCsv),
            mutedUntilEpochMs = settings.notificationsMutedUntilEpochMs
        )
        val nextHydration = ReminderScheduleCalculator.computeNextHydrationTriggerMs(
            policy = hydrationPolicy,
            nowEpochMs = nowEpochMs,
            goalReachedToday = effectiveWater >= waterGoalMl,
            lastDrinkEpochMs = lastDrinkMs
        )
        val hPi = hydrationPendingIntent(context)
        if (nextHydration != null) {
            scheduleAlarm(context, nextHydration, hPi)
        } else {
            cancelAlarm(context, hPi)
        }

        // 2. Per-meal alarms (independent requestCode per meal)
        val meals = db.diaryDao().getAllMealsOnce()
        for (meal in meals) {
            val pi = mealPendingIntent(context, meal.id)
            if (meal.isHidden) {
                cancelAlarm(context, pi)
                continue
            }
            val alreadyLogged = db.diaryDao().countEntriesForMealOnDate(today, meal.id) > 0
            val mealPolicy = MealReminderPolicy(
                mealId = meal.id,
                masterEnabled = settings.notificationsMasterEnabled,
                globalMealsEnabled = settings.mealRemindersEnabled,
                mealEnabled = meal.reminderEnabled,
                scheduledTimeHhMm = meal.scheduledTime,
                activeDaysOfWeek = ReminderScheduleCalculator.parseDaysCsv(meal.reminderDaysCsv),
                mutedUntilEpochMs = settings.notificationsMutedUntilEpochMs
            )
            val nextMealTrigger = ReminderScheduleCalculator.computeNextMealTriggerMs(
                policy = mealPolicy,
                nowEpochMs = nowEpochMs,
                alreadyLoggedForMealToday = alreadyLogged
            )
            if (nextMealTrigger != null) {
                scheduleAlarm(context, nextMealTrigger, pi)
            } else {
                cancelAlarm(context, pi)
            }
        }
    }

    internal suspend fun handleHydrationAlarm(
        context: Context,
        db: GrammDatabase,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        val settings = db.profileAndSettingsDao().getAppSettingsOnce() ?: AppSettingsEntity()
        val goals = db.profileAndSettingsDao().getGoalsOnce()
        val today = DateUtils.todayEpochDay()
        val todayWater = db.hydrationAndBodyDao().getWaterForDateOnce(today)
        val waterGoalMl = goals?.waterGoalMl ?: 2350
        val effectiveWater = HydrationCalculator.summarize(
            todayWater.map { HydrationLogItem(it.volumeMl, it.beverageType, it.customCoefficient, it.calories, it.protein, it.fat, it.carbs) },
            waterGoalMl
        ).effectiveWaterMl
        val lastDrinkMs = todayWater.maxOfOrNull { it.createdAtEpochMs }

        val policy = HydrationReminderPolicy(
            masterEnabled = settings.notificationsMasterEnabled,
            enabled = settings.waterRemindersEnabled,
            intervalMinutes = settings.waterReminderIntervalMinutes,
            startMinutesOfDay = settings.waterReminderStartMinutes,
            endMinutesOfDay = settings.waterReminderEndMinutes,
            activeDaysOfWeek = ReminderScheduleCalculator.parseDaysCsv(settings.waterReminderDaysCsv),
            mutedUntilEpochMs = settings.notificationsMutedUntilEpochMs
        )

        var delivered = false
        if (ReminderScheduleCalculator.shouldFireHydrationNow(
                policy = policy,
                nowEpochMs = nowEpochMs,
                todayEffectiveWaterMl = effectiveWater,
                waterGoalMl = waterGoalMl,
                lastDrinkEpochMs = lastDrinkMs
            )
        ) {
            val remainingMl = (waterGoalMl - effectiveWater).coerceAtLeast(0)
            delivered = showNotification(
                context = context,
                channelId = CHANNEL_HYDRATION,
                notificationId = NOTIF_ID_HYDRATION,
                title = context.getString(R.string.notif_water_title),
                body = context.getString(R.string.notif_water_body_remaining_fmt, remainingMl)
            )
        }
        rescheduleAll(context, db, nowEpochMs + 60_000L)
        return delivered
    }

    internal suspend fun handleMealAlarm(
        context: Context,
        db: GrammDatabase,
        mealId: Long,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        val settings = db.profileAndSettingsDao().getAppSettingsOnce() ?: AppSettingsEntity()
        val meal = db.diaryDao().getAllMealsOnce().firstOrNull { it.id == mealId }
        var delivered = false
        if (meal != null && !meal.isHidden) {
            val today = DateUtils.todayEpochDay()
            val alreadyLogged = db.diaryDao().countEntriesForMealOnDate(today, meal.id) > 0
            val policy = MealReminderPolicy(
                mealId = meal.id,
                masterEnabled = settings.notificationsMasterEnabled,
                globalMealsEnabled = settings.mealRemindersEnabled,
                mealEnabled = meal.reminderEnabled,
                scheduledTimeHhMm = meal.scheduledTime,
                activeDaysOfWeek = ReminderScheduleCalculator.parseDaysCsv(meal.reminderDaysCsv),
                mutedUntilEpochMs = settings.notificationsMutedUntilEpochMs
            )
            if (ReminderScheduleCalculator.shouldFireMealNow(policy, nowEpochMs, alreadyLogged)) {
                val isRu = AppLocaleManager.isRussianActive(settings.languageTag)
                val mealName = if (isRu) meal.nameRu else meal.nameEn
                delivered = showNotification(
                    context = context,
                    channelId = CHANNEL_MEALS,
                    notificationId = NOTIF_ID_MEAL_BASE + (meal.id.toInt() and 0x0FFF),
                    title = context.getString(R.string.notif_meal_title_fmt, mealName),
                    body = context.getString(R.string.notif_meal_body)
                )
            }
        }
        rescheduleAll(context, db, nowEpochMs + 60_000L)
        return delivered
    }
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val action = intent.action
        val mealId = intent.getLongExtra(ReminderNotificationHelper.EXTRA_MEAL_ID, -1L)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = ReminderNotificationHelper.obtainDatabase(appContext)
                when (action) {
                    ReminderNotificationHelper.ACTION_HYDRATION_ALARM ->
                        ReminderNotificationHelper.handleHydrationAlarm(appContext, db)
                    ReminderNotificationHelper.ACTION_MEAL_ALARM ->
                        if (mealId > 0) ReminderNotificationHelper.handleMealAlarm(appContext, db, mealId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val validActions = buildSet {
            add(Intent.ACTION_BOOT_COMPLETED)
            add(Intent.ACTION_MY_PACKAGE_REPLACED)
            add(Intent.ACTION_TIME_CHANGED)
            add(Intent.ACTION_TIMEZONE_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)
            }
        }
        if (intent.action !in validActions) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = ReminderNotificationHelper.obtainDatabase(appContext)
                ReminderNotificationHelper.rescheduleAll(appContext, db)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
