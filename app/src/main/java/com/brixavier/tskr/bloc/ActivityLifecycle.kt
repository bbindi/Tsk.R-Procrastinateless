package com.brixavier.tskr.bloc

import com.brixavier.tskr.data.ReminderDao
import com.brixavier.tskr.model.*
import kotlinx.coroutines.CancellationException

class ActivityLifecycle(
    private val dao: ReminderDao,
    private val clock: () -> ActivitySessionTime,
    private val onChanged: suspend () -> Unit = {},
    private val onCompleted: suspend (String, ReminderOccurrence?) -> Unit
) {
    val activeSession = dao.observeActiveSession()

    suspend fun start(occurrenceId: String, durationMs: Long?) =
        operation { dao.startActivitySession(occurrenceId, durationMs, clock()) }

    suspend fun replace(expected: ActivitySessionToken, occurrenceId: String, durationMs: Long?) =
        operation { dao.startActivitySession(occurrenceId, durationMs, clock(), expected) }

    suspend fun continueActivity(token: ActivitySessionToken) =
        operation { dao.continueActivitySession(token) }

    suspend fun extend(token: ActivitySessionToken, durationMs: Long) =
        operation { dao.extendActivitySession(token, durationMs, clock()) }

    suspend fun stop(token: ActivitySessionToken) =
        operation { dao.stopActivitySession(token, clock()) }

    suspend fun handleCheckDue(token: ActivitySessionToken) =
        operation { dao.markActivitySessionCheckDue(token, clock()) }

    suspend fun complete(token: ActivitySessionToken) = operation {
        val (result, successor) = dao.completeActivityTransaction(token, clock().epochMs)
        if (result is ChangeActivitySessionResult.Changed) onCompleted(result.session.occurrenceId, successor)
        result
    }

    private suspend fun <T> operation(block: suspend () -> T): Result<T> = try {
        val result = block()
        if (result is StartActivitySessionResult.Started || result is ChangeActivitySessionResult.Changed) onChanged()
        Result.success(result)
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (failure: Exception) {
        Result.failure(failure)
    }
}
