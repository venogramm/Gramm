package com.gramm.app.domain.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleCalculatorTest {

    private val zone: ZoneId = ZoneId.of("Europe/Moscow")

    private fun ms(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(LocalDate.of(year, month, day), LocalTime.of(hour, minute), zone)
            .toInstant().toEpochMilli()

    @Test
    fun `hydration schedules next interval inside active window`() {
        val now = ms(2026, 5, 11, 10, 0) // Monday 10:00
        val next = ReminderScheduleCalculator.computeNextHydrationTriggerMs(
            policy = HydrationReminderPolicy(
                masterEnabled = true,
                enabled = true,
                intervalMinutes = 60,
                startMinutesOfDay = 9 * 60,
                endMinutesOfDay = 21 * 60,
                activeDaysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
                mutedUntilEpochMs = 0L
            ),
            nowEpochMs = now,
            goalReachedToday = false,
            lastDrinkEpochMs = null,
            zoneId = zone
        )
        assertNotNull(next)
        assertEquals(ms(2026, 5, 11, 11, 0), next)
    }

    @Test
    fun `hydration rolls over to next active day when past end window`() {
        val now = ms(2026, 5, 15, 21, 30) // Friday 21:30
        val next = ReminderScheduleCalculator.computeNextHydrationTriggerMs(
            policy = HydrationReminderPolicy(
                masterEnabled = true,
                enabled = true,
                intervalMinutes = 60,
                startMinutesOfDay = 9 * 60,
                endMinutesOfDay = 21 * 60,
                activeDaysOfWeek = setOf(1, 2, 3, 4, 5), // Weekdays only
                mutedUntilEpochMs = 0L
            ),
            nowEpochMs = now,
            goalReachedToday = false,
            lastDrinkEpochMs = null,
            zoneId = zone
        )
        assertNotNull(next)
        val expectedDate = LocalDate.of(2026, 5, 18)
        assertEquals(DayOfWeek.MONDAY, expectedDate.dayOfWeek)
        assertEquals(ms(2026, 5, 18, 9, 0), next)
    }

    @Test
    fun `hydration respects temporary mute pause`() {
        val now = ms(2026, 5, 11, 10, 0)
        val muteUntil = ms(2026, 5, 11, 14, 0)
        val next = ReminderScheduleCalculator.computeNextHydrationTriggerMs(
            policy = HydrationReminderPolicy(
                masterEnabled = true,
                enabled = true,
                intervalMinutes = 60,
                startMinutesOfDay = 9 * 60,
                endMinutesOfDay = 21 * 60,
                activeDaysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
                mutedUntilEpochMs = muteUntil
            ),
            nowEpochMs = now,
            goalReachedToday = false,
            lastDrinkEpochMs = null,
            zoneId = zone
        )
        assertNotNull(next)
        assertTrue(next!! >= muteUntil)
    }

    @Test
    fun `hydration returns null when disabled`() {
        val next = ReminderScheduleCalculator.computeNextHydrationTriggerMs(
            policy = HydrationReminderPolicy(
                masterEnabled = true,
                enabled = false,
                intervalMinutes = 60,
                startMinutesOfDay = 9 * 60,
                endMinutesOfDay = 21 * 60,
                activeDaysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
                mutedUntilEpochMs = 0L
            ),
            nowEpochMs = ms(2026, 5, 11, 10, 0),
            goalReachedToday = false,
            lastDrinkEpochMs = null,
            zoneId = zone
        )
        assertNull(next)
    }

    @Test
    fun `smart hydration suppresses notification when daily goal reached or drank recently`() {
        val nowMs = ms(2026, 5, 11, 12, 0)
        val policy = HydrationReminderPolicy(
            masterEnabled = true,
            enabled = true,
            intervalMinutes = 60,
            startMinutesOfDay = 9 * 60,
            endMinutesOfDay = 21 * 60,
            activeDaysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
            mutedUntilEpochMs = 0L
        )
        // Goal reached -> should NOT notify
        assertFalse(
            ReminderScheduleCalculator.shouldFireHydrationNow(
                policy = policy,
                nowEpochMs = nowMs,
                todayEffectiveWaterMl = 2200,
                waterGoalMl = 2000,
                lastDrinkEpochMs = null,
                zoneId = zone
            )
        )
        // Drank 20 minutes ago (cooldown = 30m for 60m interval) -> should NOT notify
        assertFalse(
            ReminderScheduleCalculator.shouldFireHydrationNow(
                policy = policy,
                nowEpochMs = nowMs,
                todayEffectiveWaterMl = 500,
                waterGoalMl = 2000,
                lastDrinkEpochMs = nowMs - 20 * 60_000L,
                zoneId = zone
            )
        )
        // Drank 55 minutes ago and below goal -> SHOULD notify
        assertTrue(
            ReminderScheduleCalculator.shouldFireHydrationNow(
                policy = policy,
                nowEpochMs = nowMs,
                todayEffectiveWaterMl = 500,
                waterGoalMl = 2000,
                lastDrinkEpochMs = nowMs - 55 * 60_000L,
                zoneId = zone
            )
        )
    }

    @Test
    fun `meal reminder schedules correctly and skips if meal already logged`() {
        val now = ms(2026, 5, 11, 12, 0) // Monday 12:00
        val policy = MealReminderPolicy(
            mealId = 1L,
            masterEnabled = true,
            globalMealsEnabled = true,
            mealEnabled = true,
            scheduledTimeHhMm = "13:30",
            activeDaysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
            mutedUntilEpochMs = 0L
        )
        val next = ReminderScheduleCalculator.computeNextMealTriggerMs(
            policy = policy,
            nowEpochMs = now,
            alreadyLoggedForMealToday = false,
            zoneId = zone
        )
        assertEquals(ms(2026, 5, 11, 13, 30), next)

        // Already logged today -> next trigger skips to tomorrow
        val nextIfLogged = ReminderScheduleCalculator.computeNextMealTriggerMs(
            policy = policy,
            nowEpochMs = now,
            alreadyLoggedForMealToday = true,
            zoneId = zone
        )
        assertEquals(ms(2026, 5, 12, 13, 30), nextIfLogged)

        assertFalse(
            ReminderScheduleCalculator.shouldFireMealNow(
                policy = policy,
                nowEpochMs = now,
                alreadyLoggedForMealToday = true,
                zoneId = zone
            )
        )
        assertTrue(
            ReminderScheduleCalculator.shouldFireMealNow(
                policy = policy,
                nowEpochMs = now,
                alreadyLoggedForMealToday = false,
                zoneId = zone
            )
        )
    }
}
