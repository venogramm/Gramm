package com.gramm.app.core.date

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object DateUtils {
    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun fromEpochDay(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    fun shiftDays(epochDay: Long, deltaDays: Long): Long =
        LocalDate.ofEpochDay(epochDay).plusDays(deltaDays).toEpochDay()

    fun formatMedium(epochDay: Long, locale: Locale = Locale.getDefault()): String {
        val date = LocalDate.ofEpochDay(epochDay)
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        return date.format(formatter)
    }

    fun formatShortDayMonth(epochDay: Long, locale: Locale = Locale.getDefault()): String {
        val date = LocalDate.ofEpochDay(epochDay)
        val formatter = DateTimeFormatter.ofPattern("d MMM", locale)
        return date.format(formatter)
    }

    fun formatIso(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).toString()

    fun epochRangeForDaysBack(endEpochDay: Long, days: Int): LongRange {
        val safeDays = days.coerceAtLeast(1)
        val start = endEpochDay - (safeDays - 1)
        return start..endEpochDay
    }

    fun isToday(epochDay: Long, today: Long = todayEpochDay()): Boolean = epochDay == today

    fun isYesterday(epochDay: Long, today: Long = todayEpochDay()): Boolean = epochDay == today - 1
}
