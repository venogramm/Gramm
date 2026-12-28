package com.gramm.app.worker

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gramm.app.core.date.DateUtils
import com.gramm.app.core.icon.AppIconVariant
import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.local.entity.AppSettingsEntity
import com.gramm.app.data.local.entity.MealEntity
import com.gramm.app.data.local.entity.NutritionGoalsEntity
import com.gramm.app.data.local.entity.WaterEntryEntity
import com.gramm.app.domain.model.BeverageType
import com.gramm.app.domain.model.IndicatorStyle
import com.gramm.app.presentation.theme.GrammFontScale
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationDeliveryRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: GrammDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        db = Room.inMemoryDatabaseBuilder(context, GrammDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `channels are created with high importance and independent alarms are scheduled for water and meals`() = runBlocking {
        db.profileAndSettingsDao().upsertGoals(NutritionGoalsEntity(id = 1, waterGoalMl = 2000))
        db.profileAndSettingsDao().upsertAppSettings(
            AppSettingsEntity(
                id = 1,
                notificationsMasterEnabled = true,
                waterRemindersEnabled = true,
                mealRemindersEnabled = true,
                waterReminderStartMinutes = 8 * 60,
                waterReminderEndMinutes = 22 * 60,
                waterReminderIntervalMinutes = 60,
                waterReminderDaysCsv = "1,2,3,4,5,6,7"
            )
        )
        val breakfastId = db.diaryDao().insertMeal(
            MealEntity(code = "breakfast", nameRu = "Завтрак", nameEn = "Breakfast", sortOrder = 0, scheduledTime = "09:30", reminderEnabled = true, reminderDaysCsv = "1,2,3,4,5,6,7")
        )
        val lunchId = db.diaryDao().insertMeal(
            MealEntity(code = "lunch", nameRu = "Обед", nameEn = "Lunch", sortOrder = 1, scheduledTime = "13:30", reminderEnabled = true, reminderDaysCsv = "1,2,3,4,5,6,7")
        )

        val morningMs = ZonedDateTime.of(LocalDate.now(), LocalTime.of(8, 30), ZoneId.systemDefault())
            .toInstant().toEpochMilli()

        ReminderNotificationHelper.rescheduleAll(context, db, nowEpochMs = morningMs)

        // Verify NotificationChannels created with IMPORTANCE_HIGH
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val hydChannel = nm.getNotificationChannel(ReminderNotificationHelper.CHANNEL_HYDRATION)
        val mealChannel = nm.getNotificationChannel(ReminderNotificationHelper.CHANNEL_MEALS)
        assertNotNull(hydChannel)
        assertNotNull(mealChannel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, hydChannel.importance)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, mealChannel.importance)

        // Verify 3 independent alarms registered in AlarmManager (1 hydration + 2 meals)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAm = Shadows.shadowOf(am)
        assertEquals(3, shadowAm.scheduledAlarms.size)

        // Disable water reminders and reschedule -> old water alarm cancelled, only 2 meal alarms remain
        val currentSettings = db.profileAndSettingsDao().getAppSettingsOnce()!!
        db.profileAndSettingsDao().upsertAppSettings(currentSettings.copy(waterRemindersEnabled = false))
        ReminderNotificationHelper.rescheduleAll(context, db, nowEpochMs = morningMs)
        assertEquals(2, shadowAm.scheduledAlarms.size)
        assertTrue(breakfastId > 0 && lunchId > 0)
    }

    @Test
    fun `hydration alarm delivers notification below goal and suppresses once goal is reached`() = runBlocking {
        // Grant POST_NOTIFICATIONS permission in Robolectric shadow
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        db.profileAndSettingsDao().upsertGoals(NutritionGoalsEntity(id = 1, waterGoalMl = 2000))
        db.profileAndSettingsDao().upsertAppSettings(
            AppSettingsEntity(
                id = 1,
                notificationsMasterEnabled = true,
                waterRemindersEnabled = true,
                waterReminderStartMinutes = 8 * 60,
                waterReminderEndMinutes = 22 * 60,
                waterReminderIntervalMinutes = 60,
                waterReminderDaysCsv = "1,2,3,4,5,6,7"
            )
        )

        val noonMs = ZonedDateTime.of(LocalDate.now(), LocalTime.of(12, 0), ZoneId.systemDefault())
            .toInstant().toEpochMilli()

        // Below goal -> notification delivered
        val delivered = ReminderNotificationHelper.handleHydrationAlarm(context, db, nowEpochMs = noonMs)
        assertTrue(delivered)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        assertTrue(shadowNm.allNotifications.isNotEmpty())
        nm.cancelAll()

        // Log 2200 ml water -> goal reached -> notification MUST be suppressed
        db.hydrationAndBodyDao().insertWater(
            WaterEntryEntity(
                dateEpochDay = DateUtils.todayEpochDay(),
                volumeMl = 2200,
                beverageType = BeverageType.WATER,
                createdAtEpochMs = noonMs - 120 * 60_000L
            )
        )
        val deliveredAfterGoal = ReminderNotificationHelper.handleHydrationAlarm(context, db, nowEpochMs = noonMs)
        assertFalse(deliveredAfterGoal)
        assertEquals(0, shadowNm.allNotifications.size)
    }

    @Test
    fun `font scale blending clamps safely and all 4 indicator styles and 6 icon variants are distinct`() {
        assertEquals(0.90f, GrammFontScale.computeEffectiveMultiplier(0.90f, 1.0f), 0.001f)
        assertEquals(1.40f, GrammFontScale.computeEffectiveMultiplier(1.40f, 1.0f), 0.001f)
        // With 1.3x system font scale, combined product stays safely <= 1.65x
        val blended = GrammFontScale.computeEffectiveMultiplier(1.40f, 1.30f)
        assertTrue(blended * 1.30f <= GrammFontScale.MAX_COMBINED_WITH_SYSTEM + 0.01f)

        assertEquals(4, IndicatorStyle.entries.size)
        assertEquals(6, AppIconVariant.entries.size)
        assertEquals(6, AppIconVariant.entries.map { it.aliasClassName }.toSet().size)
    }

    @Test
    fun `revoked notification permission prevents scheduling alarms`() = runBlocking {
        Shadows.shadowOf(context as Application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        db.profileAndSettingsDao().upsertGoals(NutritionGoalsEntity(id = 1, waterGoalMl = 2000))
        db.profileAndSettingsDao().upsertAppSettings(
            AppSettingsEntity(
                id = 1,
                notificationsMasterEnabled = true,
                waterRemindersEnabled = true,
                mealRemindersEnabled = true
            )
        )
        val morningMs = ZonedDateTime.of(LocalDate.now(), LocalTime.of(9, 0), ZoneId.systemDefault())
            .toInstant().toEpochMilli()
        ReminderNotificationHelper.rescheduleAll(context, db, nowEpochMs = morningMs)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        assertEquals(0, Shadows.shadowOf(am).scheduledAlarms.size)
    }
}
