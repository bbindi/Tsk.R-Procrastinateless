package com.brixavier.tskr.ui

import android.icu.text.MeasureFormat
import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import java.time.ZoneOffset
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.brixavier.tskr.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodReminderProblem
import com.brixavier.tskr.model.WorkPeriodReminderPurpose
import com.brixavier.tskr.model.WorkPeriodReminderValidation
import com.brixavier.tskr.model.WorkPeriodSchedule
import com.brixavier.tskr.model.WorkPeriodState
import com.brixavier.tskr.model.WorkPeriodStatus
import com.brixavier.tskr.model.workPeriodInstant
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleChoice(
    options: List<String>,
    selected: Int,
    enabled: (Int) -> Boolean = { true },
    onSelected: (Int) -> Unit
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, label ->
            SegmentedButton(selected = selected == index, onClick = { onSelected(index) }, enabled = enabled(index),
                shape = SegmentedButtonDefaults.itemShape(index, options.size)) {
                Text(label)
            }
        }
    }
}

@Composable
internal fun WorkPeriodEditor(draft: WorkPeriodDraft, update: (WorkPeriodDraft) -> Unit, clock: Clock) {
    val validation = draft.validate(clock)
    val issue = validation as? PeriodDraftValidation.Invalid
    var showReminders by rememberSaveable { mutableStateOf(false) }
    val enabledReminders = listOf(draft.startEnabled, draft.checkInEnabled, draft.endEnabled).count { it }
    val reminderSummary = when {
        enabledReminders == 0 -> stringResource(R.string.editor_none)
        else -> stringResource(R.string.editor_reminders_enabled, enabledReminders)
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ScheduleChoice(listOf("Date only", "Date & time"), if (draft.timed) 1 else 0) {
                update(draft.switchRangeType(it == 1))
            }
            DateField("Start date", draft.startDate) { update(draft.copy(startDate = it)) }
            if (draft.timed) {
                TimeField("Start time", draft.startBoundary) { update(draft.copy(startBoundary = it)) }
            }
            DateField("End date", draft.endDate) { update(draft.copy(endDate = it)) }
            if (draft.timed) {
                TimeField("End time", draft.endBoundary) { update(draft.copy(endBoundary = it)) }
                val start = draft.startBoundary?.let { draft.startDate.atTime(it) }
                val end = draft.endBoundary?.let { draft.endDate.atTime(it) }
                val duration = start?.let { s -> end?.let { e -> resolvedDuration(s, e, clock.zone) } }
                if (duration != null) Text(durationLabel(duration), style = MaterialTheme.typography.bodyMedium)
                repeatedOffset(start, clock.zone)?.let { Text("Start time uses $it.", style = MaterialTheme.typography.bodySmall) }
                repeatedOffset(end, clock.zone)?.let { Text("End time uses $it.", style = MaterialTheme.typography.bodySmall) }
                if (draft.endBoundary == LocalTime.MIDNIGHT) {
                    Text("Ends at midnight before work on the end date begins.", style = MaterialTheme.typography.bodySmall)
                }
            } else if (draft.endDate >= draft.startDate) {
                Text(dayCount(draft.startDate, draft.endDate), style = MaterialTheme.typography.bodyMedium)
            }
            if (issue != null && !issue.reminder) EditorValidation(stringResource(issue.message))
        }
    }
    EditorSection(
        stringResource(R.string.editor_reminders), reminderSummary, Icons.Default.Notifications,
        showReminders, { showReminders = !showReminders }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ReminderToggle("Start reminder", draft.startEnabled) { update(draft.copy(startEnabled = it)) }
            if (draft.startEnabled && !draft.timed) {
                TimeField("Start reminder time", draft.startReminder) { update(draft.copy(startReminder = it)) }
            }
            ReminderToggle("Progress check-in", draft.checkInEnabled) { update(draft.copy(checkInEnabled = it)) }
            if (draft.checkInEnabled) {
                DateField("Check-in date", draft.checkInDate, draft.startDate) { update(draft.copy(checkInDate = it)) }
                TimeField("Check-in time", draft.checkInTime) { update(draft.copy(checkInTime = it)) }
            }
            ReminderToggle("End reminder", draft.endEnabled) { update(draft.copy(endEnabled = it)) }
            if (draft.endEnabled && !draft.timed) {
                TimeField("End reminder time", draft.endReminder) { update(draft.copy(endReminder = it)) }
                Text("Your Work Period remains active throughout its final day.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (issue?.reminder == true) EditorValidation(stringResource(issue.message))
    if (validation is PeriodDraftValidation.Valid && (showReminders || enabledReminders == 0)) {
        PeriodReminderSummary(validation.preview.times, clock.zone)
    }
}

@Composable
private fun ReminderToggle(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = change,
            modifier = Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun DateField(label: String, date: LocalDate?, fallback: LocalDate = LocalDate.now(), onSelect: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text("$label · ${date?.let(::localDateLabel) ?: "Choose date"}")
    }
    if (open) M3ModalDatePicker(
        initialDate = (date ?: fallback).toString(),
        onDateSelected = { onSelect(LocalDate.parse(it)); open = false },
        onDismiss = { open = false }
    )
}

@Composable
private fun TimeField(label: String, time: LocalTime?, onSelect: (LocalTime) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text("$label · ${time?.let(::localTimeLabel) ?: "Choose time"}")
    }
    if (open) M3ModalTimePicker(
        initialTime = time?.toString().orEmpty(),
        onTimeSelected = { onSelect(LocalTime.parse(it)); open = false },
        onDismiss = { open = false },
        startWithTextInput = true
    )
}

@Composable
internal fun PeriodReminderSummary(times: Map<WorkPeriodReminderPurpose, LocalDateTime>, zone: ZoneId) {
    if (times.isEmpty()) {
        Text("No reminders. The Work Period still applies.", style = MaterialTheme.typography.bodySmall)
        return
    }
    for (purpose in WorkPeriodReminderPurpose.entries) {
        val local = times[purpose] ?: continue
        val offsets = zone.rules.getValidOffsets(local)
        val value = when {
            offsets.isEmpty() -> "${localDateTimeLabel(local)} · Suspended in this time zone"
            offsets.size > 1 -> "${localDateTimeLabel(local)} · UTC${offsets.first()}"
            else -> localDateTimeLabel(local)
        }
        Text("${purpose.label()} · $value", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun WorkPeriodDetails(state: WorkPeriodState?, period: WorkPeriod, schedule: WorkPeriodSchedule?) {
    Text(workPeriodLabel(period))
    when (period) {
        is WorkPeriod.DateOnly -> Text(dayCount(period.start, period.endInclusive))
        is WorkPeriod.Timed -> resolvedDuration(period.start, period.endExclusive, state?.zone ?: ZoneId.systemDefault())
            ?.let { Text(durationLabel(it)) }
    }
    val status = when (state?.status) {
        WorkPeriodStatus.UPCOMING -> "Upcoming"
        WorkPeriodStatus.IN_PERIOD -> "Within Work Period"
        WorkPeriodStatus.OVERDUE -> "Overdue"
        WorkPeriodStatus.COMPLETED -> "Completed"
        null -> null
    }
    if (status != null) Text(status, style = MaterialTheme.typography.labelLarge)
    if (state?.issue != null) {
        val field = when (state.issue) {
            com.brixavier.tskr.model.WorkPeriodIssue.START_IN_GAP -> "Start time"
            com.brixavier.tskr.model.WorkPeriodIssue.END_IN_GAP -> "End time"
            else -> "A period boundary"
        }
        Text("$field is invalid in this time zone. Reminders are suspended.", color = MaterialTheme.colorScheme.error)
    }
    if (period is WorkPeriod.Timed && state != null) {
        repeatedOffset(period.start, state.zone)?.let { Text("Start time uses $it.") }
        repeatedOffset(period.endExclusive, state.zone)?.let { Text("End time uses $it.") }
    }
    if (schedule != null) PeriodReminderSummary(schedule.reminders, state?.zone ?: ZoneId.systemDefault())
}

internal fun compactPlanPeriodLabel(period: WorkPeriod, locale: Locale): String = when (period) {
    is WorkPeriod.DateOnly -> DateIntervalFormat.getInstance("yMMMd", locale).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(DateInterval(period.start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        period.endInclusive.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()))
    is WorkPeriod.Timed -> workPeriodLabel(period)
}

internal fun workPeriodLabel(period: WorkPeriod): String = when (period) {
    is WorkPeriod.DateOnly -> if (period.start == period.endInclusive) localDateLabel(period.start)
        else "${localDateLabel(period.start)} – ${localDateLabel(period.endInclusive)}"
    is WorkPeriod.Timed -> if (period.start.toLocalDate() == period.endExclusive.toLocalDate()) {
        "${localDateTimeLabel(period.start)} – ${localTimeLabel(period.endExclusive.toLocalTime())}"
    } else "${localDateTimeLabel(period.start)} – ${localDateTimeLabel(period.endExclusive)}"
}

private fun localDateLabel(date: LocalDate) = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
private fun localTimeLabel(time: LocalTime) = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
private fun localDateTimeLabel(time: LocalDateTime) =
    time.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))

private fun dayCount(start: LocalDate, end: LocalDate): String =
    MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.WIDE)
        .format(Measure(ChronoUnit.DAYS.between(start, end) + 1, MeasureUnit.DAY)) + " · Inclusive dates"

private fun repeatedOffset(time: LocalDateTime?, zone: ZoneId): String? =
    time?.let { zone.rules.getValidOffsets(it) }?.takeIf { it.size > 1 }?.first()?.let { "UTC$it" }

private fun resolvedDuration(start: LocalDateTime, end: LocalDateTime, zone: ZoneId): Duration? {
    val first = start.workPeriodInstant(zone) ?: return null
    val last = end.workPeriodInstant(zone) ?: return null
    return Duration.between(first, last).takeIf { !it.isNegative && !it.isZero }
}

private fun durationLabel(duration: Duration): String {
    val hours = duration.toHours()
    val minutes = duration.toMinutes() % 60
    val format = MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.WIDE)
    return when {
        hours == 0L -> format.format(Measure(minutes, MeasureUnit.MINUTE))
        minutes == 0L -> format.format(Measure(hours, MeasureUnit.HOUR))
        else -> format.formatMeasures(Measure(hours, MeasureUnit.HOUR), Measure(minutes, MeasureUnit.MINUTE))
    }
}

private fun WorkPeriodReminderPurpose.label() = when (this) {
    WorkPeriodReminderPurpose.START -> "Start reminder"
    WorkPeriodReminderPurpose.CHECK_IN -> "Progress check-in"
    WorkPeriodReminderPurpose.END -> "End reminder"
}

internal fun WorkPeriodReminderValidation.Invalid.messageResource(): Int = when (problem) {
    WorkPeriodReminderProblem.MISSING_TIME -> when (purpose) {
        WorkPeriodReminderPurpose.START -> R.string.editor_period_start_reminder_time
        WorkPeriodReminderPurpose.END -> R.string.editor_period_end_reminder_time
        else -> R.string.editor_period_reminder_time
    }
    WorkPeriodReminderProblem.CHECK_IN_OUTSIDE_RANGE -> R.string.editor_period_check_in_range
    WorkPeriodReminderProblem.WRONG_RANGE_TYPE -> R.string.editor_period_reminder_range_type
    WorkPeriodReminderProblem.REVERSED_REMINDERS -> R.string.editor_period_reminder_order
    WorkPeriodReminderProblem.LOCAL_TIME_GAP -> when (purpose) {
        WorkPeriodReminderPurpose.START -> R.string.editor_period_start_reminder_gap
        WorkPeriodReminderPurpose.CHECK_IN -> R.string.editor_period_check_in_gap
        WorkPeriodReminderPurpose.END -> R.string.editor_period_end_reminder_gap
        null -> R.string.editor_period_reminder_gap
    }
    WorkPeriodReminderProblem.DUPLICATE_TIME -> R.string.editor_period_reminder_duplicate
}
