package com.brixavier.tskr.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.brixavier.tskr.data.backup.*
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class BackupPage { OVERVIEW, CREATE }
internal enum class BackupPickerKind { SAVE, OPEN }
internal data class BackupPickerRequest(val kind: BackupPickerKind, val filename: String? = null) {
    val id: String = UUID.randomUUID().toString()
}
internal data class BackupPasswordPrompt(val previousError: BackupError?)
internal enum class BackupHistoryKind { VERIFIED, WRITTEN, FAILED }
internal data class BackupHistory(val kind: BackupHistoryKind, val timeMs: Long)
internal sealed interface BackupNotice {
    data class Export(val result: BackupExportResult) : BackupNotice
    data class Restore(val result: RecoveryResult) : BackupNotice
}

internal class BackupScreenModel(application: Application) : AndroidViewModel(application) {
    private val export = localBackupExport(application)
    private val recovery = localBackupRecovery(application)
    private val preferences = application.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE)
    val exportState = export.state
    val recoveryState = recovery.state

    var page by mutableStateOf(BackupPage.OVERVIEW)
        private set
    var picker by mutableStateOf<BackupPickerRequest?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var exporting by mutableStateOf(false)
        private set
    var passwordPrompt by mutableStateOf<BackupPasswordPrompt?>(null)
        private set
    var confirmation by mutableStateOf<FreshInstallConfirmation?>(null)
        private set
    var history by mutableStateOf(readHistory())
        private set
    var notice by mutableStateOf<BackupNotice?>(null)
        private set

    private var operation: Job? = null
    private var destinationReply: CompletableDeferred<BackupDestination?>? = null
    private var passwordReply: CompletableDeferred<CharArray?>? = null
    private var confirmationReply: CompletableDeferred<FreshInstallConfirmation?>? = null

    fun showCreate() {
        if (busy || picker != null) return
        notice = null
        page = BackupPage.CREATE
    }

    fun showOverview() {
        if (!busy && picker == null) page = BackupPage.OVERVIEW
    }

    fun leave() {
        if (!busy && picker == null) {
            page = BackupPage.OVERVIEW
            notice = null
        }
    }

    fun create(protection: BackupProtection, passphrase: CharArray?) {
        if (busy || picker != null) {
            passphrase?.fill('\u0000')
            return
        }
        busy = true
        exporting = true
        notice = null
        operation = viewModelScope.launch {
            try {
                completeExport(export.export(protection, passphrase) { name ->
                    withContext(Dispatchers.Main.immediate) {
                        // The engine has already validated the archive. The picker needs no passphrase.
                        passphrase?.fill('\u0000')
                        val reply = CompletableDeferred<BackupDestination?>()
                        destinationReply = reply
                        picker = BackupPickerRequest(BackupPickerKind.SAVE, name)
                        try {
                            reply.await()
                        } finally {
                            destinationReply = null
                        }
                    }
                })
            } catch (cancelled: CancellationException) {
                (export.state.value as? BackupExportState.Finished)?.result?.let(::completeExport)
                throw cancelled
            } finally {
                passphrase?.fill('\u0000')
                busy = false
                exporting = false
            }
        }
    }

    fun chooseRestore() {
        if (busy || picker != null) return
        notice = null
        picker = BackupPickerRequest(BackupPickerKind.OPEN)
    }

    fun saved(id: String?, destination: BackupDestination?) {
        val matches = id != null && picker?.id == id && picker?.kind == BackupPickerKind.SAVE
        if (matches) picker = null
        if (matches && destinationReply?.complete(destination) == true) return
        if (destination != null) viewModelScope.launch(Dispatchers.IO) {
            val removed = runCatching { destination.discardNewDocument() }.getOrDefault(false)
            if (!removed) withContext(Dispatchers.Main) {
                notice = BackupNotice.Export(BackupExportResult.Cancelled(true, false))
            }
        }
    }

    fun opened(id: String?, source: BackupSource?) {
        if (id == null || picker?.id != id || picker?.kind != BackupPickerKind.OPEN) return
        picker = null
        if (source == null) return
        busy = true
        notice = null
        operation = viewModelScope.launch {
            try {
                val result = recovery.recover(source, { previous ->
                    withContext(Dispatchers.Main.immediate) {
                        val reply = CompletableDeferred<CharArray?>()
                        passwordReply = reply
                        passwordPrompt = BackupPasswordPrompt(previous)
                        try {
                            reply.await()
                        } finally {
                            passwordReply = null
                            passwordPrompt = null
                        }
                    }
                }) { request ->
                    withContext(Dispatchers.Main.immediate) {
                        val reply = CompletableDeferred<FreshInstallConfirmation?>()
                        confirmationReply = reply
                        confirmation = request
                        try {
                            reply.await()
                        } finally {
                            confirmationReply = null
                            confirmation = null
                        }
                    }
                }
                notice = BackupNotice.Restore(result)
            } catch (cancelled: CancellationException) {
                val result = (recovery.state.value as? RecoveryState.Finished)?.result
                notice = BackupNotice.Restore(result ?: RecoveryResult.Cancelled)
                throw cancelled
            } finally {
                busy = false
            }
        }
    }

    fun respondToPassword(value: CharArray?) {
        if (passwordReply?.complete(value) != true) value?.fill('\u0000')
        passwordPrompt = null
    }

    fun respondToPreview(request: FreshInstallConfirmation?) {
        if (request != null && request !== confirmation) return
        confirmationReply?.complete(request)
        confirmation = null
    }

    fun pickerUnavailable(request: BackupPickerRequest) {
        if (picker?.id != request.id) return
        if (request.kind == BackupPickerKind.SAVE) {
            picker = null
            destinationReply?.completeExceptionally(java.io.IOException())
        } else {
            picker = null
            notice = BackupNotice.Restore(RecoveryResult.Failed(RecoveryFailure.INPUT))
        }
    }

    fun cancelRunning() {
        if (!busy || picker != null) return
        if (!exporting && recovery.state.value in listOf(RecoveryState.Restoring, RecoveryState.Reconciling)) return
        operation?.cancel()
    }

    private fun completeExport(result: BackupExportResult) {
        notice = BackupNotice.Export(result)
        val kind = when (result) {
            is BackupExportResult.Completed -> if (result.verifiedReadBack) BackupHistoryKind.VERIFIED else BackupHistoryKind.WRITTEN
            is BackupExportResult.Failed -> BackupHistoryKind.FAILED
            else -> null
        }
        if (kind != null) {
            val time = System.currentTimeMillis()
            preferences.edit { putString(HISTORY, "${kind.name}:$time") }
            history = BackupHistory(kind, time)
        }
        page = BackupPage.OVERVIEW
    }

    private fun readHistory(): BackupHistory? {
        val fields = preferences.getString(HISTORY, null)?.split(':', limit = 2) ?: return null
        val kind = BackupHistoryKind.entries.firstOrNull { it.name == fields.firstOrNull() } ?: return null
        val timestamp = fields.getOrNull(1)?.toLongOrNull() ?: return null
        return BackupHistory(kind, timestamp)
    }

    private companion object {
        const val HISTORY = "backup_last_export_status"
    }
}
