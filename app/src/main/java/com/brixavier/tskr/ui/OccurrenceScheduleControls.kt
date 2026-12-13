package com.brixavier.tskr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.FirstTaskSchedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.model.ReminderUiItem
import com.brixavier.tskr.model.futureOccurrenceEpoch
import com.brixavier.tskr.model.snoozeAfterMinutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private enum class ScheduleDialog { OPTIONS, SNOOZE, SNOOZE_AT, MOVE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OccurrenceScheduleControls(
    task: ReminderUiItem,
    openFromAlert: Boolean,
    onCloseAlert: () -> Unit,
    onSnooze: suspend (Long) -> Boolean,
    onFirstSchedule: (suspend (FirstTaskSchedule) -> Boolean)? = null,
    onMove: suspend (LocalDate, LocalTime) -> Boolean
) {
    val scope = rememberCoroutineScope()
    var dialog by remember(task.occurrenceId) { mutableStateOf<ScheduleDialog?>(null) }
    var selection by remember(task.occurrenceId) { mutableStateOf(LocalDateTime.now()) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var minutes by remember { mutableStateOf("") }

    fun open(target: ScheduleDialog, initial: LocalDateTime = LocalDateTime.now().plusHours(1)) {
        selection = initial.withSecond(0).withNano(0)
        minutes = ""
        error = null
        dialog = target
    }

    fun close() {
        dialog = null
        pickDate = false
        pickTime = false
        error = null
        if (openFromAlert) onCloseAlert()
    }

    fun submit(operation: suspend () -> Boolean) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                if (operation()) close()
                else error = "This reminder changed, or the time has passed. Check the task and try again."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Couldn’t update the reminder. Try again."
            } finally {
                busy = false
            }
        }
    }

    val workPeriod = task.workPeriod != null
    if (!workPeriod && task.date == null && task.time == null) {
        if (task.isPending() && onFirstSchedule != null) {
            FirstScheduleControl(task.occurrenceId, onFirstSchedule)
        }
        return
    }
    if (!workPeriod && (task.date == null || task.time == null)) return
    LaunchedEffect(openFromAlert, task.occurrenceId) {
        if (openFromAlert && task.isPending()) open(if (workPeriod) ScheduleDialog.SNOOZE else ScheduleDialog.OPTIONS)
    }

    if (!task.isPending() || (workPeriod && !openFromAlert)) return

    if (!workPeriod) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { open(ScheduleDialog.SNOOZE) }) { Text("Snooze") }
        OutlinedButton(onClick = {
            val scheduled = runCatching { LocalDateTime.parse("${task.date}T${task.time}") }.getOrNull()
            open(ScheduleDialog.MOVE, scheduled?.takeIf { it.isAfter(LocalDateTime.now()) } ?: LocalDateTime.now().plusHours(1))
        }) { Text("Reschedule") }
    }

    val current = dialog ?: return
    val move = current == ScheduleDialog.MOVE
    val formattedDate = selection.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    val formattedTime = selection.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    val validCustom = minutes.toLongOrNull()?.let { snoozeAfterMinutes(it, System.currentTimeMillis()) } != null

    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text(when (current) {
            ScheduleDialog.OPTIONS -> "Reminder options"
            ScheduleDialog.SNOOZE -> "Snooze reminder"
            ScheduleDialog.SNOOZE_AT -> "Snooze until"
            ScheduleDialog.MOVE -> "Reschedule this occurrence"
        }) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (current) {
                    ScheduleDialog.OPTIONS -> {
                        OutlinedButton(onClick = { open(ScheduleDialog.SNOOZE) }) { Text("Snooze reminder") }
                        OutlinedButton(onClick = { open(ScheduleDialog.MOVE) }) { Text("Reschedule this occurrence") }
                    }
                    ScheduleDialog.SNOOZE -> {
                        Text(if (workPeriod) "Snoozing delays this reminder without changing your Work Period."
                            else "The task keeps its scheduled date and time.")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (preset in listOf(5L, 15L, 30L, 60L)) {
                                OutlinedButton(enabled = !busy, onClick = {
                                    submit { onSnooze(checkNotNull(snoozeAfterMinutes(preset, System.currentTimeMillis()))) }
                                }) { Text(if (preset == 60L) "1 hour" else "$preset min") }
                            }
                            OutlinedButton(enabled = !busy, onClick = {
                                val now = LocalDateTime.now()
                                val today = now.toLocalDate()
                                open(ScheduleDialog.SNOOZE_AT, minOf(now.plusHours(1), today.atTime(23, 59)))
                            }) { Text("Later today") }
                            OutlinedButton(enabled = !busy, onClick = {
                                open(ScheduleDialog.SNOOZE_AT, LocalDate.now().plusDays(1).atTime(9, 0))
                            }) { Text("Tomorrow") }
                            OutlinedButton(enabled = !busy, onClick = { open(ScheduleDialog.SNOOZE_AT) }) {
                                Text("Choose date and time")
                            }
                        }
                        OutlinedTextField(
                            value = minutes,
                            onValueChange = { minutes = it },
                            enabled = !busy,
                            label = { Text("Custom minutes") },
                            isError = minutes.isNotEmpty() && !validCustom,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    ScheduleDialog.SNOOZE_AT, ScheduleDialog.MOVE -> {
                        Text(if (move && task.isRecurring()) "Only this occurrence moves. The series keeps its schedule."
                            else if (move) "The scheduled date and time will change."
                            else "Only the reminder will move.")
                        OutlinedButton(enabled = !busy, onClick = { pickDate = true }) { Text("Date: $formattedDate") }
                        OutlinedButton(enabled = !busy, onClick = { pickTime = true }) { Text("Time: $formattedTime") }
                    }
                }
                error?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            when (current) {
                ScheduleDialog.OPTIONS -> Unit
                ScheduleDialog.SNOOZE -> Button(enabled = validCustom && !busy, onClick = {
                    val epoch = minutes.toLongOrNull()?.let { snoozeAfterMinutes(it, System.currentTimeMillis()) }
                        ?: return@Button
                    submit { onSnooze(epoch) }
                }) { Text("Use custom") }
                else -> Button(enabled = !busy, onClick = {
                    val date = selection.toLocalDate()
                    val time = selection.toLocalTime()
                    val epoch = futureOccurrenceEpoch(date, time, System.currentTimeMillis())
                    if (epoch == null) error = "Choose a future local time that exists on this date."
                    else submit { if (move) onMove(date, time) else onSnooze(epoch) }
                }) { Text(if (move) "Reschedule" else "Snooze") }
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = ::close) { Text("Cancel") } }
    )

    if (pickDate) {
        ScheduleDatePicker(selection.toLocalDate(), onDismiss = { pickDate = false }) { date ->
            selection = date.atTime(selection.toLocalTime())
            error = null
            pickDate = false
        }
    }

    if (pickTime) {
        M3ModalTimePicker(
            initialTime = selection.toLocalTime().toString(),
            onTimeSelected = {
                selection = selection.toLocalDate().atTime(LocalTime.parse(it))
                error = null
                pickTime = false
            },
            onDismiss = { pickTime = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleDatePicker(date: LocalDate, onDismiss: () -> Unit, onDate: (LocalDate) -> Unit) {
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                picker.selectedDateMillis?.let { onDate(Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate()) }
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) { DatePicker(picker) }
}

@Composable
private fun FirstScheduleControl(occurrenceId: String, onSchedule: suspend (FirstTaskSchedule) -> Boolean) {
    val scope = rememberCoroutineScope()
    var open by remember(occurrenceId) { mutableStateOf(false) }
    var date by remember(occurrenceId) { mutableStateOf<LocalDate?>(null) }
    var time by remember(occurrenceId) { mutableStateOf<LocalTime?>(null) }
    var editingDate by remember { mutableStateOf(false) }
    var editingTime by remember { mutableStateOf(false) }
    var due by remember { mutableStateOf(false) }
    var day by remember { mutableStateOf(false) }
    var week by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val label = stringResource(R.string.first_schedule_title)

    OutlinedButton(onClick = {
        date = null
        time = null
        due = false
        day = false
        week = false
        error = null
        open = true
    }) { Text(label) }

    if (!open) return
    val selectedDate = date
    val selectedTime = time
    AlertDialog(
        onDismissRequest = { if (!busy) open = false },
        title = { Text(label) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.first_schedule_hint))
                OutlinedButton(enabled = !busy, onClick = { editingDate = true }) {
                    Text(if (selectedDate == null) stringResource(R.string.first_schedule_choose_date)
                        else stringResource(R.string.first_schedule_date,
                            selectedDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))))
                }
                OutlinedButton(enabled = !busy, onClick = { editingTime = true }) {
                    Text(if (selectedTime == null) stringResource(R.string.first_schedule_choose_time)
                        else stringResource(R.string.first_schedule_time,
                            selectedTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))))
                }
                ScheduleReminderOption(R.string.first_schedule_due, due, !busy) { due = it }
                ScheduleReminderOption(R.string.first_schedule_day, day, !busy) { day = it }
                ScheduleReminderOption(R.string.first_schedule_week, week, !busy) { week = it }
                error?.let { Text(stringResource(it), color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = !busy && selectedDate != null && selectedTime != null, onClick = {
                if (busy || selectedDate == null || selectedTime == null) return@Button
                if (futureOccurrenceEpoch(selectedDate, selectedTime, System.currentTimeMillis()) == null) {
                    error = R.string.first_schedule_invalid
                    return@Button
                }
                val request = FirstTaskSchedule(occurrenceId, selectedDate, selectedTime,
                    notify7Days = week, notify24Hours = day, notifyDueNow = due)
                busy = true
                error = null
                scope.launch {
                    try {
                        if (onSchedule(request)) open = false
                        else error = R.string.first_schedule_failed
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        error = R.string.first_schedule_failed
                    } finally {
                        busy = false
                    }
                }
            }) { Text(label) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { open = false }) { Text("Cancel") } }
    )
    if (editingDate) {
        ScheduleDatePicker(date ?: LocalDateTime.now().plusHours(1).toLocalDate(),
            onDismiss = { editingDate = false }) {
            date = it
            error = null
            editingDate = false
        }
    }
    if (editingTime) {
        M3ModalTimePicker(
            initialTime = (time ?: LocalTime.now().plusHours(1).withSecond(0).withNano(0)).toString(),
            onTimeSelected = {
                time = LocalTime.parse(it)
                error = null
                editingTime = false
            },
            onDismiss = { editingTime = false }
        )
    }
}

@Composable
private fun ScheduleReminderOption(label: Int, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Text(stringResource(label))
    }
}
