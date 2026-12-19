package com.brixavier.tskr.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.workPeriodClockChanges
import com.brixavier.tskr.model.WorkPeriodState
import com.brixavier.tskr.model.WorkPeriodStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.TimeZone
import kotlinx.coroutines.flow.map

internal enum class TaskCalendarDay { YESTERDAY, TODAY, TOMORROW, OTHER }

internal fun taskCalendarDay(date: LocalDate, today: LocalDate): TaskCalendarDay = when (date) {
    today.minusDays(1) -> TaskCalendarDay.YESTERDAY
    today -> TaskCalendarDay.TODAY
    today.plusDays(1) -> TaskCalendarDay.TOMORROW
    else -> TaskCalendarDay.OTHER
}

internal fun taskLocalDateTime(date: String?, time: String?): LocalDateTime? {
    if (date == null || time == null) return null
    return try {
        LocalDateTime.parse("${date}T$time")
    } catch (_: java.time.DateTimeException) {
        null
    }
}

internal fun isLibraryTaskOverdue(
    pending: Boolean,
    point: LocalDateTime?,
    period: WorkPeriodState?,
    now: ZonedDateTime
): Boolean = pending && (period?.let { it.status == WorkPeriodStatus.OVERDUE }
    ?: (point?.atZone(now.zone)?.toInstant()?.isBefore(now.toInstant().truncatedTo(ChronoUnit.MINUTES)) == true))

@Composable
internal fun taskPresentationTime(): ZonedDateTime {
    val context = LocalContext.current.applicationContext
    val changes = remember(context) {
        workPeriodClockChanges(context, includeMinuteTicks = true).map { ZonedDateTime.now() }
    }
    val now by changes.collectAsStateWithLifecycle(
        initialValue = remember { ZonedDateTime.now() },
        minActiveState = Lifecycle.State.RESUMED
    )
    return now
}

@Composable
internal fun taskScheduleLabel(
    point: LocalDateTime?,
    period: WorkPeriodState?,
    now: ZonedDateTime,
    completed: Boolean,
    overdue: Boolean
): String {
    val schedule = when {
        period?.period != null -> stringResource(R.string.task_period_date, workPeriodLabel(period.period))
        point == null -> stringResource(R.string.task_unscheduled)
        else -> {
            val date = point.toLocalDate()
            val exactDate = insightsDateFormatter(if (date.year == now.year) "MMMd" else "yMMMd")
            val day = when (if (completed) TaskCalendarDay.OTHER else taskCalendarDay(date, now.toLocalDate())) {
                TaskCalendarDay.YESTERDAY -> stringResource(R.string.task_yesterday)
                TaskCalendarDay.TODAY -> stringResource(R.string.task_today)
                TaskCalendarDay.TOMORROW -> stringResource(R.string.task_tomorrow)
                TaskCalendarDay.OTHER -> exactDate.format(date)
            }
            val context = LocalContext.current
            // Format the stored wall time using the device's 12/24-hour setting.
            val time = DateFormat.getTimeFormat(context).apply { timeZone = TimeZone.getTimeZone("UTC") }
                .format(Date.from(point.toInstant(ZoneOffset.UTC)))
            stringResource(R.string.task_date_time, day, time)
        }
    }
    return when {
        overdue -> stringResource(R.string.task_overdue_date, schedule)
        completed && point != null && period?.period == null -> stringResource(R.string.task_scheduled_date, schedule)
        else -> schedule
    }
}

@Composable
internal fun TaskMetadataLine(icon: ImageVector, label: String, attention: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val tint = if (attention) colors.error else colors.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = tint)
        Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodySmall,
            color = tint, fontWeight = if (attention) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
internal fun TaskScheduleLine(label: String, overdue: Boolean) {
    TaskMetadataLine(if (overdue) Icons.Outlined.Schedule else Icons.Outlined.CalendarToday, label, overdue)
}
