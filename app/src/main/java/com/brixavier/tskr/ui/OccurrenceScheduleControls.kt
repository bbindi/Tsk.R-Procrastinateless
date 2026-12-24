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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.FirstTaskSchedule
import com.brixavier.tskr.bloc.FirstScheduleSubmission
import com.brixavier.tskr.model.WorkPeriodResult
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
import androidx.compose.runtime.saveable.rememberSaveable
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
    firstScheduleState: FirstScheduleSubmission? = null,
    onClearFirstSchedule: (String) -> Unit = {},
    onFirstSchedule: ((FirstTaskSchedule) -> Unit)? = null,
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
            FirstScheduleControl(task.occurrenceId, firstScheduleState, onClearFirstSchedule, onFirstSchedule)
        }
        return
    }
    if (!workPeriod && (task.date == null || task.time == null)) return
    LaunchedEffect(openFromAlert, task.occurrenceId) {
        if (openFromAlert && task.isPending()) open(if (workPeriod) ScheduleDialog.SNOOZE else ScheduleDialog.OPTIONS)
    }

    if (!task.isPending() || (workPeriod && !openFromAlert)) return

    if (!workPeriod) Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = { open(ScheduleDialog.SNOOZE) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Snooze", maxLines = 1)
        }
        OutlinedButton(
            onClick = {
                val scheduled = runCatching { LocalDateTime.parse("${task.date}T${task.time}") }.getOrNull()
                open(ScheduleDialog.MOVE, scheduled?.takeIf { it.isAfter(LocalDateTime.now()) } ?: LocalDateTime.now().plusHours(1))
            },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.EventRepeat, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Reschedule", maxLines = 1)
        }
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
                        Surface(
                            onClick = { open(ScheduleDialog.SNOOZE) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.Snooze, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Snooze reminder", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            }
                        }
                        Surface(
                            onClick = { open(ScheduleDialog.MOVE) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.EventRepeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Reschedule this occurrence", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            }
                        }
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
                        Surface(
                            onClick = { if (!busy) pickDate = true },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formattedDate, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                        Surface(
                            onClick = { if (!busy) pickTime = true },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formattedTime, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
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
internal fun ScheduleDatePicker(date: LocalDate, onDismiss: () -> Unit, onDate: (LocalDate) -> Unit) {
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
private fun FirstScheduleControl(
    occurrenceId: String,
    state: FirstScheduleSubmission?,
    onClear: (String) -> Unit,
    onSchedule: (FirstTaskSchedule) -> Unit
) {
    var open by rememberSaveable(occurrenceId) { mutableStateOf(false) }
    val busy = state != null && state.result == null
    OutlinedButton(enabled = !busy, onClick = {
        onClear(occurrenceId)
        open = true
    }) { Text(stringResource(R.string.first_schedule_title)) }
    if (!open) return

    fun close() {
        open = false
        onClear(occurrenceId)
    }

    val failure = when (state?.takeIf { it.occurrenceId == occurrenceId }?.result) {
        null, WorkPeriodResult.Success -> null
        is WorkPeriodResult.Invalid -> R.string.first_schedule_invalid
        WorkPeriodResult.Conflict, WorkPeriodResult.MissingOccurrence -> R.string.quick_schedule_changed
        else -> R.string.first_schedule_failed
    }
    QuickScheduleDialog(
        newCapture = false,
        saving = busy,
        canSubmit = true,
        failure = failure,
        onConfirm = { schedule ->
            if (schedule == null) close() else onSchedule(FirstTaskSchedule(occurrenceId, schedule))
        },
        onDismiss = ::close
    )
}

@Composable
internal fun ScheduleReminderOption(label: Int, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Text(stringResource(label))
    }
}
