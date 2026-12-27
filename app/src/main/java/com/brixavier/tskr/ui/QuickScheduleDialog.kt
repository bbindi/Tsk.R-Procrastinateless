package com.brixavier.tskr.ui

import android.icu.util.Calendar
import android.icu.util.ULocale
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.workPeriodClockChanges
import com.brixavier.tskr.model.QuickSchedule
import com.brixavier.tskr.model.QuickScheduleChoice
import com.brixavier.tskr.model.hasFutureMinute
import com.brixavier.tskr.model.resolveQuickDates
import com.brixavier.tskr.model.wholeWeekendDays
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickScheduleDialog(
    newCapture: Boolean,
    saving: Boolean,
    canSubmit: Boolean,
    failure: Int?,
    onConfirm: (QuickSchedule?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val weekend = remember(locale) {
        val data = Calendar.getInstance(ULocale.forLocale(locale)).weekData
        wholeWeekendDays(data.weekendOnset, data.weekendOnsetMillis, data.weekendCease, data.weekendCeaseMillis)
    }
    val clockChanges = remember(context) { workPeriodClockChanges(context, includeMinuteTicks = true).map { ZonedDateTime.now() } }
    val clockReading by clockChanges.collectAsStateWithLifecycle(ZonedDateTime.now())
    var choice by rememberSaveable { mutableStateOf(QuickScheduleChoice.CUSTOM) }
    var dateText by rememberSaveable { mutableStateOf<String?>(null) }
    var timeText by rememberSaveable { mutableStateOf<String?>(null) }
    var zoneText by rememberSaveable { mutableStateOf<String?>(null) }
    var anchorText by rememberSaveable { mutableStateOf<String?>(null) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    var due by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableStateOf(false) }
    var week by rememberSaveable { mutableStateOf(false) }
    var validationError by rememberSaveable { mutableStateOf<Int?>(null) }
    var showFailure by rememberSaveable(failure) { mutableStateOf(true) }

    val date = dateText?.let(LocalDate::parse)
    val time = timeText?.let(LocalTime::parse)
    val zone = zoneText?.let(ZoneId::of)
    val anchor = anchorText?.let(LocalDate::parse)
    val stale = (zone != null && zone != clockReading.zone) ||
        (anchor != null && anchor != clockReading.toLocalDate())
    val later = choice == QuickScheduleChoice.LATER
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val timeFormat = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", locale)
    val point = if (date != null && time != null) QuickSchedule(date, time, week, day, due, zone, anchor) else null
    val dayEligible = point?.advanceIsFuture(clockReading, 1) == true
    val weekEligible = point?.advanceIsFuture(clockReading, 7) == true
    val selectedWeekend = resolveQuickDates(QuickScheduleChoice.WEEKEND, clockReading, weekend)

    fun clearFeedback() {
        validationError = null
        showFailure = false
    }

    fun select(choiceToSet: QuickScheduleChoice) {
        val now = ZonedDateTime.now()
        choice = choiceToSet
        dateText = resolveQuickDates(choiceToSet, now, weekend).firstOrNull()?.toString()
        timeText = null
        val preset = choiceToSet != QuickScheduleChoice.CUSTOM && choiceToSet != QuickScheduleChoice.LATER
        zoneText = now.zone.id.takeIf { preset }
        anchorText = now.toLocalDate().toString().takeIf { preset }
        clearFeedback()
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !saving, dismissOnClickOutside = !saving),
        title = {
            Text(stringResource(if (newCapture) R.string.quick_schedule_heading else R.string.first_schedule_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuickScheduleChoice.entries.forEach { option ->
                            val selected = choice == option
                            val resolved = resolveQuickDates(option, clockReading, weekend)
                            val label = when (option) {
                                QuickScheduleChoice.TODAY -> R.string.quick_schedule_today
                                QuickScheduleChoice.TOMORROW -> R.string.quick_schedule_tomorrow
                                QuickScheduleChoice.WEEKEND -> R.string.quick_schedule_weekend
                                QuickScheduleChoice.CUSTOM -> R.string.quick_schedule_custom
                                QuickScheduleChoice.LATER -> R.string.quick_capture_decide_later
                            }
                            FilterChip(
                                selected = selected,
                                enabled = !saving,
                                onClick = { select(option) },
                                label = {
                                    Column {
                                        Text(stringResource(label))
                                        val shown = if (selected) date ?: resolved.firstOrNull() else resolved.firstOrNull()
                                        if (shown != null && resolved.isNotEmpty()) {
                                            Text(shown.format(dateFormat), style = MaterialTheme.typography.labelSmall
                                                .copy(textDirection = TextDirection.Content))
                                        }
                                    }
                                },
                                leadingIcon = if (selected) {{ Icon(Icons.Outlined.Check, null) }} else null
                            )
                        }
                    }

                    if (later) {
                        Text(stringResource(R.string.quick_schedule_keep))
                    } else {
                        if (choice == QuickScheduleChoice.CUSTOM) {
                            TskRSecondaryButton(
                                text = if (date == null) stringResource(R.string.first_schedule_choose_date)
                                    else stringResource(R.string.first_schedule_date, date.format(dateFormat)),
                                onClick = { pickDate = true },
                                enabled = !saving,
                                leadingIcon = Icons.Outlined.CalendarToday,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (choice == QuickScheduleChoice.WEEKEND && !stale && selectedWeekend.size > 1) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                selectedWeekend.forEach { dayOption ->
                                    FilterChip(selected = date == dayOption, enabled = !saving,
                                        onClick = {
                                            val now = ZonedDateTime.now()
                                            if (dayOption in resolveQuickDates(choice, now, weekend)) {
                                                dateText = dayOption.toString()
                                                zoneText = now.zone.id
                                                anchorText = now.toLocalDate().toString()
                                                clearFeedback()
                                            } else validationError = R.string.quick_schedule_stale
                                        },
                                        label = { Text(dayOption.format(dateFormat)) })
                                }
                            }
                        }

                        TskRSecondaryButton(
                            text = if (time == null) stringResource(R.string.first_schedule_choose_time)
                                else stringResource(R.string.first_schedule_time, time.format(timeFormat)),
                            onClick = { pickTime = true },
                            enabled = !saving,
                            leadingIcon = Icons.Outlined.Schedule,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(stringResource(R.string.quick_schedule_alerts), style = MaterialTheme.typography.labelLarge)
                        ScheduleReminderOption(R.string.first_schedule_due, due, !saving) { due = it; clearFeedback() }
                        ScheduleReminderOption(R.string.first_schedule_day, day && dayEligible, !saving && dayEligible) {
                            day = it
                            clearFeedback()
                        }
                        ScheduleReminderOption(R.string.first_schedule_week, week && weekEligible, !saving && weekEligible) {
                            week = it
                            clearFeedback()
                        }
                        if (point == null || !dayEligible || !weekEligible) {
                            Text(stringResource(R.string.quick_schedule_advance_hint), style = MaterialTheme.typography.bodySmall)
                        }
                    }

                }
                val error = when {
                    !later && stale -> R.string.quick_schedule_stale
                    choice == QuickScheduleChoice.TODAY && !hasFutureMinute(clockReading.toLocalDate(), clockReading) ->
                        R.string.quick_schedule_no_today
                    else -> validationError ?: failure.takeIf { showFailure }
                }
                if (error != null) EditorValidation(stringResource(error))
                if (!later && error == null && point == null) {
                    Text(
                        stringResource(if (date == null) R.string.quick_schedule_date_required else R.string.quick_schedule_time_required),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                modifier = Modifier.heightIn(min = TskRSpacing.MinTouchTarget),
                enabled = !saving && canSubmit && (later || point != null),
                onClick = {
                if (later) onConfirm(null)
                else if (point != null) {
                    val now = ZonedDateTime.now()
                    val clock = Clock.fixed(now.toInstant(), now.zone)
                    when {
                        !point.isCurrent(now) -> validationError = R.string.quick_schedule_stale
                        !point.isValid(clock) -> validationError = R.string.first_schedule_invalid
                        !point.isConfirmable(clock) -> {
                            day = day && point.advanceIsFuture(now, 1)
                            week = week && point.advanceIsFuture(now, 7)
                            validationError = R.string.quick_schedule_advance_elapsed
                        }
                        else -> {
                            validationError = null
                            showFailure = true
                            onConfirm(point)
                        }
                    }
                }
            }) {
                Text(
                    stringResource(when {
                        saving -> R.string.quick_capture_saving
                        later -> if (newCapture) R.string.quick_schedule_capture_later else R.string.quick_schedule_done
                        newCapture -> R.string.quick_schedule_confirm
                        else -> R.string.first_schedule_title
                    }),
                    fontWeight = FontWeight.Medium
                )
            }
        },
        dismissButton = {
            TskRTextButton(
                text = stringResource(R.string.quick_schedule_cancel),
                onClick = onDismiss,
                enabled = !saving,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )

    if (pickDate && !saving) {
        ScheduleDatePicker(date ?: LocalDate.now(), onDismiss = { pickDate = false }) {
            dateText = it.toString()
            zoneText = ZoneId.systemDefault().id
            pickDate = false
            clearFeedback()
        }
    }
    if (pickTime && !saving) {
        val now = ZonedDateTime.now()
        val proposed = now.plusHours(1).withSecond(0).withNano(0)
        val suggestion = if (date == now.toLocalDate() && proposed.toLocalDate() != date) LocalTime.of(23, 59)
            else proposed.toLocalTime()
        M3ModalTimePicker(
            initialTime = (time ?: suggestion).toString(),
            onTimeSelected = {
                timeText = it
                pickTime = false
                clearFeedback()
            },
            onDismiss = { pickTime = false }
        )
    }
}
