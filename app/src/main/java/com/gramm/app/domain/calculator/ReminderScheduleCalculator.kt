package com.gramm.app.domain.calculator

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class HydrationReminderPolicy(
    val masterEnabled: Boolean,
    val enabled: Boolean,
    val intervalMinutes: Int,
    val startMinutesOfDay: Int,
    val endMinutesOfDay: Int,
    val activeDaysOfWeek: Set<Int>, // ISO 1=Monday .. 7=Sunday
    val mutedUntilEpochMs: Long = 0L
)

data class MealReminderPolicy(
    val mealId: Long,
    val masterEnabled: Boolean,
    val globalMealsEnabled: Boolean,
    val mealEnabled: Boolean,
    val scheduledTimeHhMm: String, // "HH:mm"
    val activeDaysOfWeek: Set<Int>,
    val mutedUntilEpochMs: Long = 0L
)

/**
 * Pure, deterministic scheduling logic for smart Hydration and Meal notifications.
 * Fully unit-tested without Android framework dependencies.
 */
object ReminderScheduleCalculator {

    fun parseDaysCsv(csv: String): Set<Int> {
        val parsed = csv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
        return parsed.ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
    }

    fun parseTimeToMinutes(hhMm: String, fallbackMinutes: Int = 12 * 60): Int {
        val parts = hhMm.trim().split(":")
        if (parts.size != 2) return fallbackMinutes
        val h = parts[0].toIntOrNull() ?: return fallbackMinutes
        val m = parts[1].toIntOrNull() ?: return fallbackMinutes
        if (h !in 0..23 || m !in 0..59) return fallbackMinutes
        return h * 60 + m
    }

    fun formatMinutesToHhMm(minutesOfDay: Int): String {
        val safe = minutesOfDay.coerceIn(0, 23 * 60 + 59)
        return "%02d:%02d".format(safe / 60, safe % 60)
    }

    /**
     * Evaluates whether a hydration notification should actually fire right now,
     * applying smart conditions:
     * 1. Master + hydration enabled + not muted
     * 2. Current weekday is in activeDaysOfWeek
     * 3. Current time is inside [startMinutesOfDay, endMinutesOfDay]
     * 4. Daily hydration goal is NOT yet reached
     * 5. User did NOT log a drink recently (cooldown = max(20 min, interval / 2))
     */
    fun shouldFireHydrationNow(
        policy: HydrationReminderPolicy,
        nowEpochMs: Long,
        todayEffectiveWaterMl: Int,
        waterGoalMl: Int,
        lastDrinkEpochMs: Long?,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (!policy.masterEnabled || !policy.enabled) return false
        if (nowEpochMs < policy.mutedUntilEpochMs) return false
        if (todayEffectiveWaterMl >= waterGoalMl.coerceAtLeast(500)) return false

        val zdt = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val dow = zdt.dayOfWeek.value
        if (dow !in policy.activeDaysOfWeek) return false

        val nowMin = zdt.hour * 60 + zdt.minute
        val startMin = policy.startMinutesOfDay.coerceIn(0, 23 * 60 + 59)
        val endMin = policy.endMinutesOfDay.coerceIn(startMin, 23 * 60 + 59)
        if (nowMin < startMin || nowMin > endMin) return false

        if (lastDrinkEpochMs != null) {
            val cooldownMs = (policy.intervalMinutes.coerceAtLeast(15) / 2).coerceAtLeast(20) * 60_000L
            if (nowEpochMs - lastDrinkEpochMs < cooldownMs) return false
        }
        return true
    }

    /**
     * Computes the next trigger timestamp (epoch millis) for a hydration reminder.
     * Returns null if reminders are disabled or no active days are selected.
     */
    fun computeNextHydrationTriggerMs(
        policy: HydrationReminderPolicy,
        nowEpochMs: Long,
        goalReachedToday: Boolean,
        lastDrinkEpochMs: Long?,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!policy.masterEnabled || !policy.enabled || policy.activeDaysOfWeek.isEmpty()) return null

        val intervalMin = policy.intervalMinutes.coerceIn(15, 480)
        val startMin = policy.startMinutesOfDay.coerceIn(0, 23 * 60 + 58)
        val endMin = policy.endMinutesOfDay.coerceIn(startMin + 1, 23 * 60 + 59)

        val effectiveStartBaseMs = maxOf(nowEpochMs, policy.mutedUntilEpochMs)
        val baseZdt = Instant.ofEpochMilli(effectiveStartBaseMs).atZone(zoneId)
        val todayDate = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()

        for (dayOffset in 0..7) {
            val candidateDate: LocalDate = baseZdt.toLocalDate().plusDays(dayOffset.toLong())
            if (candidateDate == todayDate && goalReachedToday) continue
            if (candidateDate.dayOfWeek.value !in policy.activeDaysOfWeek) continue

            val windowStart = ZonedDateTime.of(
                candidateDate,
                LocalTime.of(startMin / 60, startMin % 60),
                zoneId
            )
            val windowEnd = ZonedDateTime.of(
                candidateDate,
                LocalTime.of(endMin / 60, endMin % 60),
                zoneId
            )

            val candidateZdt = if (dayOffset == 0 && baseZdt.isAfter(windowStart)) {
                val anchorMs = if (lastDrinkEpochMs != null && lastDrinkEpochMs > nowEpochMs - intervalMin * 60_000L) {
                    maxOf(effectiveStartBaseMs, lastDrinkEpochMs + intervalMin * 60_000L)
                } else {
                    effectiveStartBaseMs + intervalMin * 60_000L
                }
                Instant.ofEpochMilli(anchorMs).atZone(zoneId)
            } else {
                windowStart
            }

            if (!candidateZdt.isAfter(windowEnd) && candidateZdt.toInstant().toEpochMilli() > nowEpochMs) {
                return candidateZdt.toInstant().toEpochMilli()
            }
        }
        return null
    }

    /**
     * Evaluates whether a meal reminder should fire right now:
     * suppresses if meal already has at least one entry logged for today.
     */
    fun shouldFireMealNow(
        policy: MealReminderPolicy,
        nowEpochMs: Long,
        alreadyLoggedForMealToday: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (!policy.masterEnabled || !policy.globalMealsEnabled || !policy.mealEnabled) return false
        if (nowEpochMs < policy.mutedUntilEpochMs) return false
        if (alreadyLoggedForMealToday) return false
        val dow = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).dayOfWeek.value
        return dow in policy.activeDaysOfWeek
    }

    /**
     * Computes the next trigger timestamp for a specific meal reminder.
     * Skips today if the scheduled time has passed OR if the user already logged that meal today.
     */
    fun computeNextMealTriggerMs(
        policy: MealReminderPolicy,
        nowEpochMs: Long,
        alreadyLoggedForMealToday: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!policy.masterEnabled || !policy.globalMealsEnabled || !policy.mealEnabled || policy.activeDaysOfWeek.isEmpty()) {
            return null
        }

        val targetMin = parseTimeToMinutes(policy.scheduledTimeHhMm)
        val effectiveBaseMs = maxOf(nowEpochMs, policy.mutedUntilEpochMs)
        val baseZdt = Instant.ofEpochMilli(effectiveBaseMs).atZone(zoneId)
        val todayDate = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()

        for (dayOffset in 0..7) {
            val candidateDate = baseZdt.toLocalDate().plusDays(dayOffset.toLong())
            if (candidateDate == todayDate && alreadyLoggedForMealToday) continue
            if (candidateDate.dayOfWeek.value !in policy.activeDaysOfWeek) continue

            val triggerZdt = ZonedDateTime.of(
                candidateDate,
                LocalTime.of(targetMin / 60, targetMin % 60),
                zoneId
            )
            val triggerMs = triggerZdt.toInstant().toEpochMilli()
            if (triggerMs > effectiveBaseMs) {
                return triggerMs
            }
        }
        return null
    }
}
