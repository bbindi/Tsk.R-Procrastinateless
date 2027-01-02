package com.brixavier.tskr.bloc

import android.content.Context
import android.util.Log
import com.brixavier.tskr.data.OccurrenceSkip
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.data.SkipCommand
import com.brixavier.tskr.data.skipOccurrence
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.widget.WidgetUpdateWorker
import com.brixavier.tskr.widget.refreshTaskWidgets
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// A clean drain confirms API calls only. Android still controls delivery and presentation.
internal data class SkipOutcome(val transaction: OccurrenceSkip, val recoveryNeeded: Boolean = false)

internal class SkipLifecycle(
    context: Context,
    private val database: ReminderDatabase = ReminderDatabase.getDatabase(context.applicationContext),
    private val clock: () -> ActivitySessionTime = { ActivitySessionTime.now(context.applicationContext) },
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val scheduler: ReminderScheduler = ReminderScheduler(context, database, clock, zone) { clock().epochMs },
    private val refreshWidgets: suspend () -> Boolean = { refreshTaskWidgets(context.applicationContext) },
    private val retryWidgets: () -> Unit = { WidgetUpdateWorker.enqueueRestoreRefresh(context.applicationContext) },
    private val retryAlarms: () -> Unit = scheduler::enqueue
) {
    suspend fun skip(command: SkipCommand): SkipOutcome = withContext(Dispatchers.IO) {
        val result = database.skipOccurrence(command, clock, zone)
        if (result !is OccurrenceSkip.Applied) return@withContext SkipOutcome(result)

        // Never replay the command. Both paths read current state, even after intervening edits.
        val alarms = attempt { scheduler.drain(awaitStatus = true) }
        if (!alarms) attempt { retryAlarms(); true }
        val widgets = attempt(refreshWidgets)
        if (!widgets) attempt { retryWidgets(); true }
        SkipOutcome(result, recoveryNeeded = !alarms || !widgets)
    }

    private suspend fun attempt(operation: suspend () -> Boolean): Boolean = try {
        operation()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        Log.w("SkipLifecycle", "Committed Skip needs platform recovery", failure)
        false
    }
}
