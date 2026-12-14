package com.brixavier.tskr.bloc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.brixavier.tskr.data.WorkPeriodDao
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodIssue
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.model.WorkPeriodState
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import com.brixavier.tskr.model.WorkPeriodSchedule
import java.time.Clock
import java.time.LocalDateTime
import java.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transformLatest

class WorkPeriodLifecycle(
    private val dao: WorkPeriodDao,
    private val reconcile: suspend () -> Unit = {},
    private val clock: () -> Clock = { Clock.systemDefaultZone() }
) {
    suspend fun get(occurrenceId: String): WorkPeriodState? = dao.owner(occurrenceId)?.state(clock())

    suspend fun schedule(id: String) = dao.schedule(id)

    suspend fun configure(
        id: String,
        expected: WorkPeriodSchedule,
        period: WorkPeriod,
        config: WorkPeriodReminderConfig = WorkPeriodReminderConfig(),
        authorizeConversion: Boolean = false
    ) = mutate { dao.configure(id, expected, period, config, clock(), authorizeConversion) }

    suspend fun convertToPoint(
        id: String,
        expected: WorkPeriodSchedule,
        local: LocalDateTime,
        authorizeConversion: Boolean
    ) = mutate { dao.convertToPoint(id, expected, local, clock(), authorizeConversion) }

    suspend fun attach(occurrenceId: String, range: () -> WorkPeriod) =
        change(occurrenceId, null, range)

    suspend fun update(occurrenceId: String, expected: WorkPeriod, range: () -> WorkPeriod) =
        change(occurrenceId, expected, range)

    suspend fun remove(occurrenceId: String, expected: WorkPeriod) =
        change(occurrenceId, expected) { null }

    private suspend fun change(
        occurrenceId: String,
        expected: WorkPeriod?,
        range: () -> WorkPeriod?
    ): WorkPeriodResult {
        val replacement = try {
            range()
        } catch (_: IllegalArgumentException) {
            return WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_RANGE)
        }
        return mutate { dao.change(occurrenceId, expected, replacement, clock()) }
    }

    private suspend fun mutate(operation: suspend () -> WorkPeriodResult): WorkPeriodResult {
        val result = try {
            operation()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            WorkPeriodResult.PersistenceFailure(failure)
        }
        if (result == WorkPeriodResult.Success) reconcile()
        return result
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(refresh: Flow<Unit>): Flow<Map<String, WorkPeriodState>> =
        combine(dao.observeOwners(), refresh) { owners, _ -> owners }
            .transformLatest { owners ->
                // Room and clock changes cancel the pending boundary and recompute from local values.
                while (true) {
                    val current = clock()
                    val snapshot = Clock.fixed(current.instant(), current.zone)
                    val states = owners.associate { it.id to it.state(snapshot) }
                    emit(states)
                    val next = states.values.mapNotNull { it.nextChange }.minOrNull() ?: break
                    val until = Duration.between(current.instant(), next)
                    delay(until.coerceAtMost(Duration.ofMillis(Long.MAX_VALUE)).toMillis().coerceAtLeast(1))
                }
            }.flowOn(Dispatchers.Default)
}

internal fun workPeriodClockChanges(context: Context, includeMinuteTicks: Boolean = false) = callbackFlow {
    val app = context.applicationContext
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
        addAction(Intent.ACTION_DATE_CHANGED)
        addAction(Intent.ACTION_SCREEN_ON)
        if (includeMinuteTicks) addAction(Intent.ACTION_TIME_TICK)
    }
    ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    trySend(Unit)
    awaitClose { app.unregisterReceiver(receiver) }
}
