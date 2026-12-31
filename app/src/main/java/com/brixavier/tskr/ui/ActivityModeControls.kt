package com.brixavier.tskr.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.ActivityLifecycle
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledTonalButton
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ActivitySessionToken
import com.brixavier.tskr.model.ChangeActivitySessionResult
import com.brixavier.tskr.model.ReminderUiItem
import com.brixavier.tskr.model.StartActivitySessionResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalTextApi::class)
private val ActivityClockFontFamily = FontFamily(
    Font(
        resId = R.font.outfit_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.outfit_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

@Composable
fun ActivityModeControls(
    lifecycle: ActivityLifecycle,
    active: ActivitySession?,
    activeTitle: String?,
    task: ReminderUiItem? = null,
    autoStart: Boolean = false,
    onStartPromptShown: () -> Unit = {},
    dashboard: Boolean = false,
    onManageSession: ((String) -> Unit)? = null,
    showEntryControls: Boolean = true,
    requestedManagementId: String? = null,
    onManagementRequestShown: () -> Unit = {}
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
    var startMinutes by rememberSaveable(task?.occurrenceId) { mutableStateOf("") }
    var extensionMinutes by rememberSaveable(manageId) { mutableStateOf("") }
    val ownsActive = active != null && (task == null || active.occurrenceId == task.occurrenceId)

    fun openSession(id: String) {
        if (onManageSession != null) {
            onManageSession(id)
        } else if (manageId != id) {
            extendRevision = null
            manageId = id
        }
    }

    LaunchedEffect(requestedManagementId, active?.id) {
        if (requestedManagementId != null && requestedManagementId == active?.id && ownsActive) {
            openSession(requestedManagementId)
            onManagementRequestShown()
        }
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

    if (showEntryControls) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (ownsActive) {
                ActivityStatus(active, if (task == null) activeTitle else null, dashboard)
                if (dashboard) {
                    TextButton(onClick = { openSession(active.id) }, modifier = Modifier.align(Alignment.End),
                        enabled = !busy) { Text("Manage activity") }
                } else {
                    TskRSecondaryButton(
                        text = "Manage activity",
                        onClick = { openSession(active.id) },
                        enabled = !busy,
                        height = TskRSpacing.PrimaryButtonHeight,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (task?.isPending() == true) {
                TskRSecondaryButton(
                    text = "Start Task",
                    leadingIcon = Icons.Default.PlayArrow,
                    onClick = { picker = true },
                    enabled = !busy,
                    height = TskRSpacing.PrimaryButtonHeight,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (picker && task?.isPending() == true) {
        ActivityDurationDialog(
            title = "Start Task",
            confirmLabel = "Start",
            allowUntimed = true,
            minutes = startMinutes,
            onMinutesChange = { startMinutes = it },
            onDismiss = { picker = false }
        ) { duration ->
            if (busy) return@ActivityDurationDialog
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
        ActivityManagementDialog(
            session = managed,
            title = activeTitle ?: task?.title,
            busy = busy,
            onComplete = { change { lifecycle.complete(token) } },
            onExtend = { if (!busy) extendRevision = token.revision },
            onContinue = { change { lifecycle.continueActivity(token) } },
            onStop = { change { lifecycle.stop(token) } },
            onClose = { if (!busy) manageId = null }
        )
    }

    extendRevision?.takeIf { managed != null }?.let { revision ->
        val session = checkNotNull(managed)
        val isSettingNewTimer = session.checkDeadlineEpochMs == null && session.state != ActivitySessionState.CHECK_DUE
        val title = stringResource(if (isSettingNewTimer) R.string.activity_set_timer else R.string.activity_extend_title)
        val confirmLabel = if (isSettingNewTimer) "Set timer" else "Extend"
        ActivityDurationDialog(
            title = title,
            confirmLabel = confirmLabel,
            allowUntimed = false,
            minutes = extensionMinutes,
            onMinutesChange = { extensionMinutes = it },
            onDismiss = { extendRevision = null }
        ) { duration ->
            if (busy) return@ActivityDurationDialog
            extendRevision = null
            change { lifecycle.extend(ActivitySessionToken(session.id, revision), checkNotNull(duration)) }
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
private fun ActivityManagementDialog(
    session: ActivitySession,
    title: String?,
    busy: Boolean,
    onComplete: () -> Unit,
    onExtend: () -> Unit,
    onContinue: () -> Unit,
    onStop: () -> Unit,
    onClose: () -> Unit
) {
    val remaining = rememberActivityRemaining(session)
    val status = activityPresentationState(session, remaining)
    val colors = MaterialTheme.colorScheme
    val heading = stringResource(R.string.activity_manage_heading)
    Dialog(onDismissRequest = onClose) {
        Surface(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().semantics { paneTitle = heading },
            shape = MaterialTheme.shapes.extraLarge,
            color = colors.surfaceContainerLow,
            contentColor = colors.onSurface,
            tonalElevation = 2.dp
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        heading,
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onClose, enabled = !busy, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, stringResource(R.string.activity_close_dialog))
                    }
                }

                Text(
                    title ?: stringResource(R.string.activity_active_task),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = if (status == ActivityPresentationState.DUE) colors.tertiaryContainer
                        else colors.surfaceContainerHighest,
                    contentColor = if (status == ActivityPresentationState.DUE) colors.onTertiaryContainer
                        else colors.onSurface,
                    border = if (status == ActivityPresentationState.DUE) null
                        else BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Column(
                        Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (status == ActivityPresentationState.TIMED && remaining != null) {
                            Text(
                                activityCountdownTime(remaining),
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = ActivityClockFontFamily,
                                    fontFeatureSettings = "tnum",
                                    letterSpacing = (-1.0).sp
                                ),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                autoSize = TextAutoSize.StepBased(minFontSize = 36.sp, maxFontSize = 56.sp)
                            )
                        }
                        // Only the state label is a live region. The countdown remains independently readable.
                        Text(
                            stringResource(status.label),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = if (status == ActivityPresentationState.TIMED) MaterialTheme.typography.bodyMedium
                                else MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (status == ActivityPresentationState.DUE) {
                            Text(stringResource(R.string.activity_check_prompt), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Button(
                    onClick = onComplete,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    ActivityActionCopy(R.string.activity_complete, R.string.activity_complete_details)
                }
                OutlinedButton(
                    onClick = onExtend,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    ActivityActionCopy(
                        if (status == ActivityPresentationState.UNTIMED) R.string.activity_set_timer else R.string.activity_extend,
                        R.string.activity_extend_details
                    )
                }
                if (status.canContinue) {
                    FilledTonalButton(
                        onClick = onContinue,
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.surfaceContainerHighest,
                            contentColor = colors.onSurface
                        ),
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) {
                        ActivityActionCopy(R.string.activity_continue, R.string.activity_continue_details)
                    }
                }
                FilledTonalButton(
                    onClick = onStop,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colors.errorContainer.copy(alpha = 0.45f),
                        contentColor = colors.error
                    ),
                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    ActivityActionCopy(R.string.activity_stop, R.string.activity_stop_details)
                }
            }
        }
    }
}

@Composable
private fun ActivityActionCopy(@StringRes label: Int, @StringRes details: Int) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(stringResource(details), style = MaterialTheme.typography.bodySmall)
    }
}

internal enum class ActivityPresentationState(@StringRes val label: Int) {
    TIMED(R.string.activity_until_check_in),
    UNTIMED(R.string.activity_no_timer_status),
    PENDING(R.string.activity_check_pending),
    DUE(R.string.activity_check_due);

    val canContinue: Boolean get() = this != UNTIMED
}

internal fun activityPresentationState(session: ActivitySession, remainingMs: Long?): ActivityPresentationState = when {
    session.state == ActivitySessionState.CHECK_DUE -> ActivityPresentationState.DUE
    remainingMs == null -> ActivityPresentationState.UNTIMED
    remainingMs == 0L -> ActivityPresentationState.PENDING
    else -> ActivityPresentationState.TIMED
}


@Composable
private fun rememberActivityRemaining(session: ActivitySession): Long? {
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
    return remaining
}

@Composable
private fun ActivityStatus(session: ActivitySession, title: String?, dashboard: Boolean = false) {
    val remaining = rememberActivityRemaining(session)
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

    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Timer, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(
                    "Activity Mode",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (title != null) Text(title, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (label.endsWith(" remaining")) {
                Text(
                    label.removeSuffix(" remaining"),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = ActivityClockFontFamily,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-1.5).sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 40.sp, maxFontSize = 72.sp)
                )
                Text(
                    "REMAINING",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

internal fun activityCountdownLabel(remainingMs: Long): String = "${activityCountdownTime(remainingMs)} remaining"

private fun activityCountdownTime(remainingMs: Long): String {
    val seconds = (remainingMs - 1) / 1_000 + 1
    val hours = seconds / 3_600
    val minutes = (seconds / 60 % 60).toString().padStart(2, '0')
    val rest = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:$minutes:$rest" else "$minutes:$rest"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActivityDurationDialog(
    title: String,
    allowUntimed: Boolean,
    minutes: String,
    onMinutesChange: (String) -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String = "Start",
    onSelect: (Long?) -> Unit
) {
    val rows = remember { listOf(listOf(5, 10, 15), listOf(30, 45, 60)) }
    val time = ActivitySessionTime.now(LocalContext.current)
    var selectedPreset by remember { mutableStateOf<Int?>(null) }
    val custom = activityCustomDurationMs(minutes, time)
    val effectiveDurationMs = custom ?: selectedPreset?.let { it * 60_000L }
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceContainerLow,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("When should Tsk.R check in?", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { preset ->
                                val isSelected = selectedPreset == preset && minutes.isEmpty()
                                Surface(
                                    onClick = {
                                        selectedPreset = preset
                                        onMinutesChange("")
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) colors.primaryContainer else colors.surfaceContainerHighest,
                                    contentColor = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                                    border = if (isSelected) {
                                        BorderStroke(1.5.dp, colors.primary)
                                    } else {
                                        BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f))
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier.heightIn(min = 46.dp).padding(horizontal = 6.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("$preset min", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = minutes,
                    onValueChange = {
                        onMinutesChange(it)
                        if (it.isNotEmpty()) selectedPreset = null
                    },
                    label = { Text("Custom minutes") },
                    leadingIcon = { Icon(Icons.Default.Timer, contentDescription = null, tint = colors.onSurfaceVariant) },
                    isError = minutes.isNotEmpty() && custom == null,
                    supportingText = if (minutes.isNotEmpty() && custom == null) {
                        { Text(stringResource(R.string.activity_duration_invalid)) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceContainerHighest,
                        unfocusedContainerColor = colors.surfaceContainerHighest,
                        errorContainerColor = colors.surfaceContainerHighest,
                        focusedIndicatorColor = colors.primary,
                        unfocusedIndicatorColor = colors.outlineVariant.copy(alpha = 0.6f),
                        errorIndicatorColor = colors.error
                    )
                )
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (allowUntimed) {
                    TextButton(onClick = { onSelect(null) }) { Text("No timer") }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        enabled = effectiveDurationMs != null,
                        onClick = { effectiveDurationMs?.let(onSelect) },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(confirmLabel) }
                }
            }
        }
    )
}

internal fun activityCustomDurationMs(input: String, time: ActivitySessionTime): Long? =
    input.toLongOrNull()
        ?.takeIf { it in 1..(Long.MAX_VALUE / 60_000L) }
        ?.let { it * 60_000L }
        ?.takeIf(time::accepts)
