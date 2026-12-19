package com.brixavier.tskr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.brixavier.tskr.bloc.ActivityLifecycle
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ActivitySessionToken
import com.brixavier.tskr.model.ChangeActivitySessionResult
import com.brixavier.tskr.model.ReminderUiItem
import com.brixavier.tskr.model.StartActivitySessionResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ActivityModeControls(
    lifecycle: ActivityLifecycle,
    active: ActivitySession?,
    activeTitle: String?,
    task: ReminderUiItem? = null,
    autoStart: Boolean = false,
    onStartPromptShown: () -> Unit = {},
    dashboard: Boolean = false
) {
    val scope = rememberCoroutineScope()
    var picker by rememberSaveable(task?.occurrenceId) { mutableStateOf(false) }
    var manageId by rememberSaveable { mutableStateOf<String?>(null) }
    var extendRevision by rememberSaveable { mutableStateOf<Long?>(null) }
    var replacement by remember(task?.occurrenceId) { mutableStateOf<ActivitySessionToken?>(null) }
    var requestedDuration by remember { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val managed = active?.takeIf { it.id == manageId }
    val ownsActive = active != null && (task == null || active.occurrenceId == task.occurrenceId)

    fun openSession(id: String) {
        extendRevision = null
        manageId = id
    }

    LaunchedEffect(autoStart) {
        if (autoStart && task?.isPending() == true) {
            if (ownsActive) openSession(active.id) else picker = true
            onStartPromptShown()
        }
    }

    fun onStartResult(result: Result<StartActivitySessionResult>) {
        when (val value = result.getOrNull()) {
            is StartActivitySessionResult.Started -> openSession(value.session.id)
            is StartActivitySessionResult.AlreadyActive -> openSession(value.session.id)
            is StartActivitySessionResult.Conflict -> replacement = ActivitySessionToken(value.session.id, value.session.revision)
            StartActivitySessionResult.InvalidDuration -> error = "Choose a shorter duration."
            StartActivitySessionResult.IneligibleOccurrence -> error = "This task occurrence is no longer available."
            StartActivitySessionResult.StaleReplacement -> error = "The active session changed. Start again to review it."
            null -> error = "Activity Mode couldn’t start. Try again."
        }
    }

    fun change(operation: suspend () -> Result<ChangeActivitySessionResult>) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                if (operation().getOrNull() !is ChangeActivitySessionResult.Changed) {
                    error = "The session couldn’t be updated. Check its current status and try again."
                }
            } finally {
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (ownsActive) {
            ActivityStatus(active, if (task == null) activeTitle else null, dashboard)
            if (dashboard) {
                TextButton(onClick = { openSession(active.id) }, modifier = Modifier.align(Alignment.End),
                    enabled = !busy) { Text("Manage activity") }
            } else {
                OutlinedButton(onClick = { openSession(active.id) }, enabled = !busy) { Text("Manage activity") }
            }
        } else if (task?.isPending() == true) {
            OutlinedButton(onClick = { picker = true }, enabled = !busy) { Text("Start Task") }
        }
    }

    if (picker && task?.isPending() == true) {
        ActivityDurationDialog("Start Task", allowUntimed = true, onDismiss = { picker = false }) { duration ->
            picker = false
            requestedDuration = duration
            busy = true
            scope.launch {
                try {
                    onStartResult(lifecycle.start(task.occurrenceId, duration))
                } finally {
                    busy = false
                }
            }
        }
    }

    replacement?.let { expected ->
        val previousName = activeTitle.takeIf { active?.id == expected.id } ?: "the current task"
        AlertDialog(
            onDismissRequest = { replacement = null },
            title = { Text("Switch tasks?") },
            text = { Text("This stops the activity for $previousName and starts this task. Both tasks stay pending.") },
            confirmButton = {
                TextButton(
                    enabled = !busy && task?.isPending() == true,
                    onClick = {
                        val id = task?.occurrenceId ?: return@TextButton
                        replacement = null
                        busy = true
                        scope.launch {
                            try {
                                onStartResult(lifecycle.replace(expected, id, requestedDuration))
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("Switch tasks") }
            },
            dismissButton = { TextButton(onClick = { replacement = null }) { Text("Cancel") } }
        )
    }

    if (managed != null && extendRevision == null && error == null) {
        val token = ActivitySessionToken(managed.id, managed.revision)
        AlertDialog(
            onDismissRequest = { if (!busy) manageId = null },
            title = { Text(if (managed.state == ActivitySessionState.CHECK_DUE) "Activity check-in" else "Activity Mode") },
            text = {
                Column {
                    ActivityStatus(managed, activeTitle)
                    if (managed.state == ActivitySessionState.CHECK_DUE) Text("Have you finished this task?")
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = { change { lifecycle.complete(token) } }) { Text("Complete") }
            },
            dismissButton = {
                Column {
                    Row {
                        if (managed.checkDeadlineEpochMs != null || managed.state == ActivitySessionState.CHECK_DUE) {
                            TextButton(enabled = !busy, onClick = { change { lifecycle.continueActivity(token) } }) {
                                Text("Continue")
                            }
                        }
                        TextButton(enabled = !busy, onClick = { extendRevision = token.revision }) { Text("Extend") }
                    }
                    Row {
                        TextButton(enabled = !busy, onClick = { change { lifecycle.stop(token) } }) { Text("Stop") }
                        TextButton(enabled = !busy, onClick = { manageId = null }) { Text("Close") }
                    }
                }
            }
        )
    }

    extendRevision?.takeIf { managed != null }?.let { revision ->
        val id = checkNotNull(managed).id
        ActivityDurationDialog("Extend activity", allowUntimed = false, onDismiss = { extendRevision = null }) { duration ->
            extendRevision = null
            change { lifecycle.extend(ActivitySessionToken(id, revision), checkNotNull(duration)) }
        }
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Activity Mode") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun ActivityStatus(session: ActivitySession, title: String?, dashboard: Boolean = false) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var remaining by remember(session) { mutableStateOf(session.remainingMs(ActivitySessionTime.now(context))) }
    if (session.state == ActivitySessionState.WORKING && session.checkDeadlineEpochMs != null) {
        LaunchedEffect(session, owner) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    remaining = session.remainingMs(ActivitySessionTime.now(context))
                    if (remaining == 0L) break
                    delay(1_000)
                }
            }
        }
    }
    val label = when {
        session.state == ActivitySessionState.CHECK_DUE -> "Check-in due"
        remaining == null -> "Working without a timer"
        remaining == 0L -> "Check-in pending"
        else -> activityCountdownLabel(checkNotNull(remaining))
    }
    if (!dashboard) {
        Column {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        val identity: @Composable (Modifier) -> Unit = { modifier ->
            Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Timer, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Activity Mode", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    if (title != null) Text(title, style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val status: @Composable () -> Unit = {
            Column {
                if (label.endsWith(" remaining")) {
                    Text(label.removeSuffix(" remaining"), style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                    Text("remaining", style = MaterialTheme.typography.bodySmall)
                } else Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
        }
        if (maxWidth < 280.dp || LocalDensity.current.fontScale >= 1.25f) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                identity(Modifier.fillMaxWidth())
                status()
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                identity(Modifier.weight(1f))
                Box(Modifier.widthIn(max = 112.dp)) { status() }
            }
        }
    }
}

internal fun activityCountdownLabel(remainingMs: Long): String {
    val seconds = (remainingMs - 1) / 1_000 + 1
    val hours = seconds / 3_600
    val minutes = (seconds / 60 % 60).toString().padStart(2, '0')
    val rest = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:$minutes:$rest remaining" else "$minutes:$rest remaining"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActivityDurationDialog(
    title: String,
    allowUntimed: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Long?) -> Unit
) {
    var minutes by rememberSaveable { mutableStateOf("") }
    val presets = remember { listOf(5, 10, 15, 30, 60) }
    val time = ActivitySessionTime.now(LocalContext.current)
    val custom = minutes.toLongOrNull()?.takeIf(time::acceptsMinutes)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("When should Tsk.R check in?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (preset in presets) {
                        OutlinedButton(onClick = { onSelect(preset * 60_000L) }) { Text("$preset min") }
                    }
                }
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it },
                    label = { Text("Custom minutes") },
                    isError = minutes.isNotEmpty() && custom == null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                if (allowUntimed) TextButton(onClick = { onSelect(null) }) { Text("No timer") }
            }
        },
        confirmButton = {
            Button(enabled = custom != null, onClick = { custom?.let { onSelect(it * 60_000L) } }) { Text("Use custom") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun ActivitySessionTime.acceptsMinutes(minutes: Long): Boolean =
    minutes in 1..(Long.MAX_VALUE / 60_000L) && accepts(minutes * 60_000L)
