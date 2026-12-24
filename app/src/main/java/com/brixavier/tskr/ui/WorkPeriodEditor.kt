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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import android.text.format.DateFormat
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
internal fun WorkPeriodEditor(
    draft: WorkPeriodDraft,
    update: (WorkPeriodDraft) -> Unit,
    clock: Clock,
    validation: PeriodDraftValidation,
    rangeTarget: BringIntoViewRequester,
    reminderTarget: BringIntoViewRequester
) {
    val issue = validation as? PeriodDraftValidation.Invalid
    val missing = draft.missingReminderFields()
    val remindersNeedAttention = missing.isNotEmpty() || issue?.reminder == true
    var showReminders by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(remindersNeedAttention) {
        if (remindersNeedAttention) showReminders = true
    }
    val expanded = showReminders || remindersNeedAttention
    val reminderToReview = issue?.reminderPurpose ?: missing.firstOrNull()
    fun reviewTarget(purpose: WorkPeriodReminderPurpose): Modifier =
        if (reminderToReview == purpose) Modifier.bringIntoViewRequester(reminderTarget) else Modifier
    val enabledReminders = listOf(draft.startEnabled, draft.checkInEnabled, draft.endEnabled).count { it }
    val count = if (enabledReminders == 0) stringResource(R.string.editor_none)
        else stringResource(R.string.editor_reminders_enabled, enabledReminders)
    val reminderSummary = if (remindersNeedAttention) "$count · ${stringResource(R.string.editor_reminders_attention)}"
        else count

    Card(
        Modifier.fillMaxWidth().bringIntoViewRequester(rangeTarget),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Include specific times", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (draft.timed) "Date & time range" else "Date only (all day)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = draft.timed,
                    onCheckedChange = { update(draft.switchRangeType(it)) },
                    modifier = Modifier.semantics { contentDescription = "Include specific times" }
                )
            }
            val startDate: @Composable (Modifier) -> Unit = {
                DateField("Start date", draft.startDate, modifier = it) { date -> update(draft.copy(startDate = date)) }
            }
            val endDate: @Composable (Modifier) -> Unit = {
                DateField("End date", draft.endDate, modifier = it) { date -> update(draft.copy(endDate = date)) }
            }
            if (draft.timed) {
                PeriodFieldRow(startDate) {
                    TimeField("Start time", draft.startBoundary, it) { time -> update(draft.copy(startBoundary = time)) }
                }
                PeriodFieldRow(endDate) {
                    TimeField("End time", draft.endBoundary, it) { time -> update(draft.copy(endBoundary = time)) }
                }
                val start = draft.startBoundary?.let(draft.startDate::atTime)
                val end = draft.endBoundary?.let(draft.endDate::atTime)
                val duration = start?.let { s -> end?.let { e -> resolvedDuration(s, e, clock.zone) } }
                if (duration != null) Text(durationLabel(duration), style = MaterialTheme.typography.bodyMedium)
                repeatedOffset(start, clock.zone)?.let { Text("Start time uses $it.", style = MaterialTheme.typography.bodySmall) }
                repeatedOffset(end, clock.zone)?.let { Text("End time uses $it.", style = MaterialTheme.typography.bodySmall) }
                if (draft.endBoundary == LocalTime.MIDNIGHT) {
                    Text("Ends at midnight before work on the end date begins.", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                PeriodFieldRow(startDate, endDate)
                if (draft.endDate >= draft.startDate) {
                    Text(dayCount(draft.startDate, draft.endDate), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (issue != null && !issue.reminder) EditorValidation(stringResource(issue.message))
        }
    }
    EditorSection(
        stringResource(R.string.editor_reminders), reminderSummary, Icons.Default.Notifications,
        expanded, { showReminders = !expanded },
        headerModifier = if (reminderToReview == null) Modifier.bringIntoViewRequester(reminderTarget) else Modifier,
        showExpandedSummary = true,
        collapseAllowed = !remindersNeedAttention
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val start = WorkPeriodReminderPurpose.START
            val checkIn = WorkPeriodReminderPurpose.CHECK_IN
            val end = WorkPeriodReminderPurpose.END

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReminderToggle("Start reminder", draft.startEnabled) { update(draft.copy(startEnabled = it)) }
                    if (draft.startEnabled) {
                        Text(localDateLabel(draft.startDate), if (draft.timed) reviewTarget(start) else Modifier, style = MaterialTheme.typography.bodySmall)
                        if (!draft.timed) {
                            TimeField("Start notification time", draft.startReminder, reviewTarget(start).fillMaxWidth()) { update(draft.copy(startReminder = it)) }
                        }
                        ReminderFieldValidation(start, missing, issue)
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    ReminderToggle("Progress check-in", draft.checkInEnabled) { update(draft.copy(checkInEnabled = it)) }
                    if (draft.checkInEnabled) {
                        PeriodFieldRow(
                            { DateField("Check-in date", draft.checkInDate, draft.startDate, if (draft.checkInDate == null) it.then(reviewTarget(checkIn)) else it) { date ->
                                update(draft.copy(checkInDate = date))
                            } },
                            { TimeField("Check-in notification time", draft.checkInTime, if (draft.checkInDate == null) it else it.then(reviewTarget(checkIn))) { time ->
                                update(draft.copy(checkInTime = time))
                            } }
                        )
                        ReminderFieldValidation(checkIn, missing, issue)
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    ReminderToggle("End reminder", draft.endEnabled) { update(draft.copy(endEnabled = it)) }
                    if (draft.endEnabled) {
                        Text(localDateLabel(draft.endDate), if (draft.timed) reviewTarget(end) else Modifier, style = MaterialTheme.typography.bodySmall)
                        if (!draft.timed) {
                            TimeField("End notification time", draft.endReminder, reviewTarget(end).fillMaxWidth()) { update(draft.copy(endReminder = it)) }
                        }
                        ReminderFieldValidation(end, missing, issue)
                    }
                }
            }
            if (issue?.reminder == true && issue.reminderPurpose == null) {
                EditorValidation(stringResource(issue.message))
            }
            if (validation is PeriodDraftValidation.Valid && enabledReminders != 0) {
                PeriodReminderSummary(validation.preview.times, clock.zone)
            }
        }
    }
}

@Composable
private fun ReminderFieldValidation(
    purpose: WorkPeriodReminderPurpose,
    missing: Set<WorkPeriodReminderPurpose>,
    issue: PeriodDraftValidation.Invalid?
) {
    val message = if (purpose in missing) purpose.missingFieldMessage() else issue?.takeIf { it.reminderPurpose == purpose }?.message
    if (message != null) EditorValidation(stringResource(message))
}

@Composable
private fun PeriodFieldRow(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 208.dp * fontScale.coerceAtLeast(1f) + 8.dp) {
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                first(Modifier.weight(1f).fillMaxHeight())
                second(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        }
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
private fun DateField(
    label: String,
    date: LocalDate?,
    fallback: LocalDate = LocalDate.now(),
    modifier: Modifier = Modifier.fillMaxWidth(),
    onSelect: (LocalDate) -> Unit
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val value = date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)) ?: "Choose date"
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    EditorScheduleField(label, value, "$label, $value", Icons.Default.CalendarToday, modifier) {
        focus.clearFocus()
        keyboard?.hide()
        open = true
    }
    if (open) M3ModalDatePicker(
        initialDate = (date ?: fallback).toString(),
        onDateSelected = { onSelect(LocalDate.parse(it)); open = false },
        onDismiss = { open = false }
    )
}

@Composable
private fun TimeField(
    label: String,
    time: LocalTime?,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onSelect: (LocalTime) -> Unit
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val pattern = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
    val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, pattern), locale)
    val value = time?.format(format) ?: "Choose time"
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    EditorScheduleField(label, value, "$label, $value", Icons.Default.Schedule, modifier) {
        focus.clearFocus()
        keyboard?.hide()
        open = true
    }
    if (open) M3ModalTimePicker(
        initialTime = time?.toString().orEmpty(),
        onTimeSelected = { onSelect(LocalTime.parse(it)); open = false },
        onDismiss = { open = false }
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
