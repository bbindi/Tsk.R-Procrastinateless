package com.brixavier.tskr.data.backup

import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

internal fun interface BackupSource {
    fun open(): InputStream?
}

internal data class RestorePreview(
    val createdAtMs: Long,
    val sourceAppVersion: String,
    val sourceRoomSchema: Int,
    val archiveVersion: Int,
    val tasks: Int,
    val occurrences: Int,
    val pending: Int,
    val completed: Int,
    val unscheduled: Int,
    val plans: Int,
    val workPeriods: Int,
    val historicalSessions: Int,
    val interruptedSessions: Int,
)

/** Instance identity binds approval to this exact preview and one fresh-install operation. */
internal class FreshInstallConfirmation(val preview: RestorePreview)

internal enum class RecoveryFailure { INPUT, ARCHIVE, NONEMPTY_DESTINATION, STALE_CONFIRMATION, DATABASE, UNEXPECTED }

internal sealed interface RecoveryResult {
    data object AlreadyRunning : RecoveryResult
    data object Cancelled : RecoveryResult
    data class Failed(val reason: RecoveryFailure, val archiveError: BackupError? = null) : RecoveryResult
    data class Committed(val reconciliationPending: Boolean, val widgetRefreshPending: Boolean) : RecoveryResult
}

internal sealed interface RecoveryState {
    data object Idle : RecoveryState
    data object Reading : RecoveryState
    data class AwaitingConfirmation(val request: FreshInstallConfirmation) : RecoveryState
    data object Restoring : RecoveryState
    data object Reconciling : RecoveryState
    data class Finished(val result: RecoveryResult) : RecoveryState
}

internal class BackupRecovery(
    private val isEmpty: suspend () -> Boolean,
    private val restore: suspend (BackupSnapshot, Job) -> Unit,
    private val reconcile: suspend () -> Boolean,
    private val refreshWidgets: suspend () -> Boolean,
    private val codec: BackupArchiveCodec = BackupArchiveCodec(),
) {
    private val mutableState = MutableStateFlow<RecoveryState>(RecoveryState.Idle)
    val state = mutableState.asStateFlow()

    suspend fun recover(
        source: BackupSource?,
        passphrase: CharArray,
        confirm: suspend (FreshInstallConfirmation) -> FreshInstallConfirmation?,
    ): RecoveryResult = withContext(Dispatchers.IO) {
        if (!guard.tryLock()) return@withContext RecoveryResult.AlreadyRunning
        try {
            if (source == null) return@withContext finish(RecoveryResult.Cancelled)
            runRecovery(source, passphrase, confirm)
        } catch (cancelled: CancellationException) {
            // A cancellation delivered across the dispatcher boundary may arrive after the commit.
            if ((mutableState.value as? RecoveryState.Finished)?.result !is RecoveryResult.Committed) {
                finish(RecoveryResult.Cancelled)
            }
            throw cancelled
        } finally {
            guard.unlock()
        }
    }

    private suspend fun runRecovery(
        source: BackupSource,
        passphrase: CharArray,
        confirm: suspend (FreshInstallConfirmation) -> FreshInstallConfirmation?,
    ): RecoveryResult {
        val caller = checkNotNull(currentCoroutineContext()[Job])
        mutableState.value = RecoveryState.Reading
        val snapshot = try {
            val secret = passphrase.copyOf()
            try {
                val input = source.open() ?: return finish(RecoveryResult.Failed(RecoveryFailure.INPUT))
                val decoded = input.use {
                    withContext(Dispatchers.Default) { codec.decode(it, secret) }
                }
                when (decoded) {
                    is BackupResult.Success -> decoded.value
                    is BackupResult.Rejected -> return finish(RecoveryResult.Failed(
                        if (decoded.error == BackupError.IO_FAILURE) RecoveryFailure.INPUT else RecoveryFailure.ARCHIVE,
                        decoded.error,
                    ))
                }
            } finally {
                secret.fill('\u0000')
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            return finish(RecoveryResult.Failed(RecoveryFailure.INPUT))
        } catch (_: RuntimeException) {
            return finish(RecoveryResult.Failed(RecoveryFailure.INPUT))
        }

        val empty = try {
            isEmpty()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return finish(RecoveryResult.Failed(RecoveryFailure.DATABASE))
        }
        if (!empty) return finish(RecoveryResult.Failed(RecoveryFailure.NONEMPTY_DESTINATION))
        val request = FreshInstallConfirmation(snapshot.preview())
        mutableState.value = RecoveryState.AwaitingConfirmation(request)
        val approval = try {
            confirm(request)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return finish(RecoveryResult.Failed(RecoveryFailure.UNEXPECTED))
        }
        if (approval == null) return finish(RecoveryResult.Cancelled)
        if (approval !== request) return finish(RecoveryResult.Failed(RecoveryFailure.STALE_CONFIRMATION))

        mutableState.value = RecoveryState.Restoring
        // Keep the commit result observable even when cancellation races Room's final commit.
        // The transaction itself checks the caller job up to its final invariant check.
        return withContext(NonCancellable) {
            try {
                caller.ensureActive()
                restore(snapshot, caller)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RestoreDestinationNotEmpty) {
                return@withContext finish(RecoveryResult.Failed(RecoveryFailure.NONEMPTY_DESTINATION))
            } catch (_: Exception) {
                return@withContext finish(RecoveryResult.Failed(RecoveryFailure.DATABASE))
            }
            mutableState.value = RecoveryState.Reconciling
            val alarmsReady = afterCommit(reconcile)
            val widgetsReady = afterCommit(refreshWidgets)
            finish(RecoveryResult.Committed(!alarmsReady, !widgetsReady))
        }
    }

    private fun finish(result: RecoveryResult): RecoveryResult {
        mutableState.value = RecoveryState.Finished(result)
        return result
    }

    private companion object {
        val guard = Mutex()
    }
}

internal class RestoreDestinationNotEmpty : IllegalStateException()

private suspend fun afterCommit(action: suspend () -> Boolean): Boolean = try {
    action()
} catch (_: Exception) {
    // Records are already durable. The caller must retain the committed outcome.
    false
}

private fun BackupSnapshot.preview(): RestorePreview {
    val pending = occurrences.filter { it.status == "PENDING" }
    val periodOwners = workPeriods.mapTo(mutableSetOf()) { it.occurrenceId }
    return RestorePreview(
        createdAtMs, sourceAppVersion, sourceRoomSchema, BackupEnvelope.VERSION.toInt(), tasks.size, occurrences.size,
        pending.size, occurrences.count { it.status == "COMPLETED" },
        pending.count { it.date == null && it.id !in periodOwners },
        plans.size, workPeriods.size, sessions.count { it.state == "ENDED" }, sessions.count { it.state != "ENDED" },
    )
}
