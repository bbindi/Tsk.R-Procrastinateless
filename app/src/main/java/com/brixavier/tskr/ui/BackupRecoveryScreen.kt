package com.brixavier.tskr.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brixavier.tskr.data.backup.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackupRecoveryScreen(model: BackupScreenModel, onBack: () -> Unit, onHome: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val createContract = remember(context) { CreateBackupDocument(context) }
    val openContract = remember(context) { OpenBackupDocument(context) }
    var saveId by rememberSaveable { mutableStateOf<String?>(null) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(createContract) { result ->
        model.saved(saveId, result)
        saveId = null
    }
    val open = rememberLauncherForActivityResult(openContract) { result ->
        model.opened(openId, result)
        openId = null
    }
    val picker = model.picker
    LaunchedEffect(picker?.id, saveId, openId) {
        if (picker != null) {
            try {
                when (picker.kind) {
                    BackupPickerKind.SAVE -> if (saveId == null) {
                        saveId = picker.id
                        save.launch(checkNotNull(picker.filename))
                    }
                    BackupPickerKind.OPEN -> if (openId == null) {
                        openId = picker.id
                        open.launch(Unit)
                    }
                }
            } catch (_: RuntimeException) {
                if (saveId == picker.id) saveId = null
                if (openId == picker.id) openId = null
                model.pickerUnavailable(picker)
            }
        }
    }

    val exportState by model.exportState.collectAsStateWithLifecycle()
    val recoveryState by model.recoveryState.collectAsStateWithLifecycle()
    val committing = !model.exporting &&
        (recoveryState == RecoveryState.Restoring || recoveryState == RecoveryState.Reconciling)
    val confirmation = model.confirmation
    val goBack: () -> Unit = {
        when {
            confirmation != null -> model.respondToPreview(null)
            model.busy -> model.cancelRunning()
            model.page == BackupPage.CREATE -> model.showOverview()
            else -> { model.leave(); onBack() }
        }
    }
    BackHandler(onBack = goBack)
    model.passwordPrompt?.let { prompt ->
        key(prompt) { UnlockBackupDialog(prompt, model::respondToPassword) }
    }

    val title = when {
        confirmation != null -> "Review backup"
        model.page == BackupPage.CREATE && !model.busy -> "Create backup"
        else -> "Backup & recovery"
    }
    val section = when {
        confirmation != null -> "backup-preview"
        model.busy -> "backup-progress"
        model.page == BackupPage.CREATE -> "backup-create"
        else -> "backup-main"
    }
    val scroll = key(section) { rememberScrollState() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = goBack, enabled = !committing && picker == null) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier.widthIn(max = 620.dp).fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp)
                    .testTag(section),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when {
                    confirmation != null -> RestorePreviewContent(confirmation, model::respondToPreview)
                    model.busy -> BackupProgress(
                        if (model.exporting) exportPhase(exportState) else recoveryPhase(recoveryState),
                        canCancel = !committing && picker == null && model.passwordPrompt == null,
                        onCancel = model::cancelRunning,
                    )
                    model.page == BackupPage.CREATE -> CreateBackupContent(model::create)
                    else -> {
                        BackupStatusCard(model.history)
                        model.notice?.let { notice ->
                            BackupNoticeCard(notice) { model.leave(); onHome() }
                        }
                        TskRPrimaryButton(
                            text = "Create backup",
                            onClick = model::showCreate,
                            enabled = picker == null,
                            leadingIcon = Icons.Outlined.Archive,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TskRSecondaryButton(
                            text = "Restore a backup",
                            onClick = model::chooseRestore,
                            enabled = picker == null,
                            leadingIcon = Icons.Outlined.Restore,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("A standard backup is readable by anyone with the file. Choose password protection for extra privacy.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupStatusCard(history: BackupHistory?) {
    val status = when (history?.kind) {
        BackupHistoryKind.VERIFIED -> "Last backup verified"
        BackupHistoryKind.WRITTEN -> "Last backup written"
        BackupHistoryKind.FAILED -> "Last backup attempt failed"
        null -> "No backup created yet"
    }
    val note = when (history?.kind) {
        BackupHistoryKind.VERIFIED -> "Verified at the time of saving."
        BackupHistoryKind.WRITTEN -> "The destination could not be read back."
        BackupHistoryKind.FAILED -> "Try again when your destination is available."
        null -> "Keep a copy of your commitments, plans and history."
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(
                if (history?.kind == BackupHistoryKind.VERIFIED) Icons.Outlined.CheckCircle else Icons.Outlined.Archive,
                contentDescription = null, modifier = Modifier.size(29.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text("Keep your progress safe.", style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold)
            Text(status, style = MaterialTheme.typography.titleMedium)
            if (history != null) Text(backupDate(history.timeMs), style = MaterialTheme.typography.labelLarge)
            Text(note, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CreateBackupContent(onCreate: (BackupProtection, CharArray?) -> Unit) {
    var protection by rememberSaveable { mutableStateOf(BackupProtection.STANDARD) }
    var passphrase by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val protected = protection == BackupProtection.PASSWORD_PROTECTED
    val mismatch = repeat.isNotEmpty() && passphrase != repeat
    val valid = !protected || (validPassphrase(passphrase) && passphrase == repeat)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProtectionChoice(
            "Standard backup", "No password required.", !protected, false,
        ) {
            protection = BackupProtection.STANDARD
            passphrase = ""
            repeat = ""
            visible = false
        }
        ProtectionChoice(
            "Password-protected backup", "Extra privacy for your personal information.", protected, true,
        ) { protection = BackupProtection.PASSWORD_PROTECTED }
    }
    if (protected) {
        PasswordField("Passphrase", passphrase, { passphrase = it }, visible, { visible = !visible })
        PasswordField("Confirm passphrase", repeat, { repeat = it }, visible, null, mismatch)
        Text(
            if (mismatch) "Passphrases don’t match."
            else if (passphrase.isNotEmpty() && !validPassphrase(passphrase)) "Use a valid passphrase up to 1,024 characters."
            else "Keep this passphrase somewhere safe. A lost passphrase can make the file unrecoverable.",
            color = if (mismatch) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        Text("Anyone with access to a standard backup can read its contents.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    TskRPrimaryButton(
        text = "Choose where to save",
        onClick = {
            val secret = if (protected) passphrase.toCharArray() else null
            passphrase = ""
            repeat = ""
            visible = false
            onCreate(protection, secret)
        },
        enabled = valid,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ProtectionChoice(title: String, description: String, selected: Boolean, locked: Boolean, choose: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = choose),
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(if (locked) Icons.Outlined.Lock else Icons.Outlined.Archive, contentDescription = null)
        }
    }
}

private fun validPassphrase(value: String): Boolean {
    val secret = value.toCharArray()
    return try {
        checkPassphrase(secret)
        true
    } catch (_: BackupRejected) {
        false
    } finally {
        secret.fill('\u0000')
    }
}

@Composable
private fun PasswordField(
    label: String, value: String, change: (String) -> Unit,
    visible: Boolean, toggle: (() -> Unit)?, isError: Boolean = false,
) {
    TextField(
        value = value, onValueChange = change, singleLine = true, isError = isError,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = tskRFilledTextFieldColors(),
        label = { Text(label) },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = toggle?.let {
            {
                IconButton(onClick = it) {
                    Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (visible) "Hide passphrase" else "Show passphrase")
                }
            }
        },
    )
}

@Composable
private fun UnlockBackupDialog(prompt: BackupPasswordPrompt, respond: (CharArray?) -> Unit) {
    var value by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val failed = prompt.previousError != null
    AlertDialog(
        onDismissRequest = { respond(null) },
        icon = { Icon(Icons.Outlined.Lock, null) },
        title = { Text("Unlock backup") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (failed) "Couldn’t unlock this backup. Check your passphrase or choose another file."
                    else "Enter the passphrase used to protect this backup.")
                PasswordField("Passphrase", value, { value = it }, visible, { visible = !visible }, failed)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { val secret = value.toCharArray(); value = ""; respond(secret) },
                enabled = validPassphrase(value)
            ) { Text(if (failed) "Try again" else "Unlock") }
        },
        dismissButton = { TextButton(onClick = { respond(null) }) { Text("Cancel") } }
    )
}

@Composable
private fun RestorePreviewContent(
    request: FreshInstallConfirmation,
    respond: (FreshInstallConfirmation?) -> Unit,
) {
    val preview = request.preview
    Text(if (preview.protection == BackupProtection.STANDARD) "Backup validated" else "Protected backup authenticated",
        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    Text("Created ${backupDate(preview.createdAtMs)}.", style = MaterialTheme.typography.bodyLarge)
    val metrics = listOf(
        "Commitments" to preview.occurrences,
        "Completed" to preview.completed,
        "Unscheduled" to preview.unscheduled,
        "Plans" to preview.plans,
        "Work Periods" to preview.workPeriods,
        "Session history" to preview.historicalSessions,
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val singleColumn = maxWidth < 310.dp || LocalDensity.current.fontScale > 1.35f
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in metrics.chunked(if (singleColumn) 1 else 2)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((label, count) in row) {
                        Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainer) {
                            Column(Modifier.padding(14.dp)) {
                                Text(count.toString(), style = MaterialTheme.typography.headlineSmall)
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
    Text("Eligible reminders will be rebuilt and completion history will be preserved.",
        style = MaterialTheme.typography.bodyMedium)
    if (preview.interruptedSessions > 0) {
        Text("Imported active Activity Mode sessions will remain stopped.", style = MaterialTheme.typography.bodyMedium)
    }
    TskRPrimaryButton(
        text = "Restore",
        onClick = { respond(request) },
        modifier = Modifier.fillMaxWidth()
    )
    TskRSecondaryButton(
        text = "Cancel",
        onClick = { respond(null) },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun BackupProgress(message: String, canCancel: Boolean, onCancel: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleLarge)
            LinearProgressIndicator(Modifier.fillMaxWidth())
            if (canCancel) TskRTextButton(text = "Cancel", onClick = onCancel)
        }
    }
}

@Composable
private fun BackupNoticeCard(notice: BackupNotice, onHome: () -> Unit) {
    val message = when (notice) {
        is BackupNotice.Export -> exportMessage(notice.result)
        is BackupNotice.Restore -> restoreMessage(notice.result)
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyLarge)
            if (notice is BackupNotice.Restore && notice.result is RecoveryResult.Committed) {
                TskRTextButton(text = "Go to Home", onClick = onHome)
            }
        }
    }
}

private fun exportMessage(result: BackupExportResult): String = when (result) {
    is BackupExportResult.Completed -> {
        val message = if (result.verifiedReadBack) "Your backup has been saved and verified."
            else "Your backup was written. The destination could not be read back."
        if (result.stagingMayRemain) "$message Private staging cleanup is pending." else message
    }
    is BackupExportResult.Cancelled -> when {
        result.destinationMayRemain -> "Backup cancelled. An incomplete file may remain at the destination."
        result.stagingMayRemain -> "Backup cancelled. Private staging cleanup is pending."
        else -> "Backup cancelled."
    }
    is BackupExportResult.Failed -> when {
        result.destinationMayRemain -> "Backup failed. An incomplete file may remain at the destination."
        result.archiveError == BackupError.LIMIT_EXCEEDED -> "This backup is larger than the supported limit."
        result.reason == BackupExportError.STAGING_SPACE -> "Free up some device space and try again."
        else -> "Couldn’t save this backup. Try another destination."
    }
    BackupExportResult.AlreadyRunning -> "A backup is already running."
}

internal fun restoreMessage(result: RecoveryResult): String = when (result) {
    is RecoveryResult.Committed -> when {
        result.reconciliationPending -> "Your data is restored. Some reminders are still being set up."
        result.widgetRefreshPending -> "Your data is restored. Widgets are still refreshing."
        else -> "Recovery completed. Your commitments are back."
    }
    RecoveryResult.Cancelled -> "Restore cancelled."
    RecoveryResult.AlreadyRunning -> "A restore is already running."
    is RecoveryResult.Failed -> when {
        result.reason == RecoveryFailure.NONEMPTY_DESTINATION ->
            "This backup can’t be restored while existing commitments or plans are present."
        result.reason == RecoveryFailure.INPUT -> "Couldn’t read this file. Choose it again or try another copy."
        result.archiveError == BackupError.LIMIT_EXCEEDED -> "This backup is larger than the supported limit."
        result.archiveError == BackupError.AUTHENTICATION_FAILED -> "Couldn’t unlock this backup. Check your passphrase or choose another file."
        result.reason == RecoveryFailure.ARCHIVE -> "This backup is invalid or uses an unsupported format."
        else -> "Recovery failed. Your existing data is unchanged."
    }
}

private fun exportPhase(state: BackupExportState): String = when ((state as? BackupExportState.Running)?.phase) {
    BackupExportPhase.ENCRYPTING -> "Protecting backup"
    BackupExportPhase.SAVING -> "Saving backup"
    BackupExportPhase.VERIFYING -> "Verifying backup"
    else -> "Preparing backup"
}

private fun recoveryPhase(state: RecoveryState): String = when (state) {
    RecoveryState.Validating -> "Validating backup"
    RecoveryState.Unlocking -> "Unlocking backup"
    RecoveryState.Restoring -> "Restoring commitments"
    RecoveryState.Reconciling -> "Rebuilding reminders"
    else -> "Reading backup"
}

private fun backupDate(millis: Long): String = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(millis))
