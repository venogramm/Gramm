package com.gramm.app.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.gramm.app.R
import com.gramm.app.core.date.DateUtils
import com.gramm.app.presentation.motion.GrammMotion
import com.gramm.app.presentation.theme.LocalGrammDesignTokens
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Compact branded Gramm horizontal date strip:
 * - 7-day ribbon (Mon..Sun of the week containing selectedDate)
 * - Highlighted selected date pill, subtle ring/dot for Today, subtle dot for days with logged data
 * - Previous / Next day buttons, 1-tap "Today" jump when viewing another day, and full Calendar button
 */
@Composable
fun GrammDateStrip(
    selectedDate: Long,
    loggedDates: Set<Long>,
    onSelectDate: (Long) -> Unit,
    onShiftDate: (Long) -> Unit,
    onSelectToday: () -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGrammDesignTokens.current
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val today = DateUtils.todayEpochDay()
    val locale = Locale.getDefault()

    val selectedLocal = remember(selectedDate) { DateUtils.fromEpochDay(selectedDate) }
    val weekStart = remember(selectedLocal) {
        val offsetFromMonday = selectedLocal.dayOfWeek.value - DayOfWeek.MONDAY.value
        selectedLocal.minusDays(offsetFromMonday.toLong())
    }
    val weekDays = remember(weekStart) { (0L..6L).map { weekStart.plusDays(it) } }
    val monthHeader = remember(selectedLocal, locale) {
        DateTimeFormatter.ofPattern("LLLL yyyy", locale)
            .format(selectedLocal)
            .replaceFirstChar { it.titlecase(locale) }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header row: Month & Year (clickable to open calendar) + Today chip + Prev/Next + Calendar icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = onOpenCalendar)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = stringResource(R.string.date_open_calendar),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = monthHeader,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (selectedDate != today) {
                        AssistChip(
                            onClick = onSelectToday,
                            label = {
                                Text(
                                    stringResource(R.string.diary_today),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Today,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            modifier = Modifier.height(30.dp)
                        )
                    }
                    IconButton(
                        onClick = { onShiftDate(-1) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            contentDescription = stringResource(R.string.date_prev_day),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { onShiftDate(1) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = stringResource(R.string.date_next_day),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // 7-day horizontal ribbon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                weekDays.forEach { day ->
                    val epochDay = day.toEpochDay()
                    val isSelected = epochDay == selectedDate
                    val isToday = epochDay == today
                    val hasData = epochDay in loggedDates

                    val bgColor by animateColorAsState(
                        targetValue = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isToday -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            else -> Color.Transparent
                        },
                        animationSpec = GrammMotion.tweenStandard(GrammMotion.DURATION_FAST, reducedMotion),
                        label = "day_bg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        animationSpec = GrammMotion.tweenStandard(GrammMotion.DURATION_FAST, reducedMotion),
                        label = "day_fg"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.03f else 1f,
                        animationSpec = GrammMotion.springSnappy(reducedMotion),
                        label = "day_scale"
                    )

                    val dayShort = remember(day, locale) {
                        day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                            .take(2)
                            .replaceFirstChar { it.titlecase(locale) }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .scale(scale)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bgColor)
                            .then(
                                if (isToday && !isSelected) {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(role = Role.Button) { onSelectDate(epochDay) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = dayShort,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = day.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor
                        )
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !hasData -> Color.Transparent
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full custom Gramm Calendar Dialog:
 * - Month navigation with smooth transition
 * - Quick jump to Today
 * - Visual highlight for Selected Date, ring indicator for Today, and activity dots for logged days
 * - Supports past & future dates, Light and Dark/OLED themes
 */
@Composable
fun GrammCalendarDialog(
    selectedDate: Long,
    loggedDates: Set<Long>,
    onSelectDate: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGrammDesignTokens.current
    val today = DateUtils.todayEpochDay()
    val locale = Locale.getDefault()
    val initialMonth = remember(selectedDate) {
        val d = DateUtils.fromEpochDay(selectedDate)
        YearMonth.of(d.year, d.month)
    }
    var visibleMonth by remember { mutableStateOf(initialMonth) }

    val weekdayHeaders = remember(locale) {
        DayOfWeek.entries.map { dow ->
            dow.getDisplayName(TextStyle.SHORT, locale)
                .take(2)
                .replaceFirstChar { it.titlecase(locale) }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(tokens.cornerRadius + 4.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: Title + Today button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.date_calendar_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = {
                            onSelectDate(today)
                            onDismiss()
                        }
                    ) {
                        Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.diary_today))
                    }
                }

                // Month switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = stringResource(R.string.date_prev_month))
                    }
                    AnimatedContent(
                        targetState = visibleMonth,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "cal_month"
                    ) { ym ->
                        val title = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
                            .format(ym.atDay(1))
                            .replaceFirstChar { it.titlecase(locale) }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    IconButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = stringResource(R.string.date_next_month))
                    }
                }

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdayHeaders.forEach { label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Month grid
                val firstOfMonth = visibleMonth.atDay(1)
                val leadingEmpty = firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value
                val daysInMonth = visibleMonth.lengthOfMonth()
                val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7
                val rows = totalCells / 7

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - leadingEmpty + 1
                                if (dayNum < 1 || dayNum > daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f).height(42.dp))
                                } else {
                                    val date = visibleMonth.atDay(dayNum)
                                    val epochDay = date.toEpochDay()
                                    val isSelected = epochDay == selectedDate
                                    val isToday = epochDay == today
                                    val hasData = epochDay in loggedDates

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                                        RoundedCornerShape(12.dp)
                                                    )
                                                } else Modifier
                                            )
                                            .clickable(role = Role.Button) {
                                                onSelectDate(epochDay)
                                                onDismiss()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    isToday -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            !hasData -> Color.Transparent
                                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                                            else -> MaterialTheme.colorScheme.primary
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer: Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        }
    }
}
