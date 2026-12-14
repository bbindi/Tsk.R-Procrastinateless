package com.brixavier.tskr.data

import androidx.room.withTransaction
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.model.PersonalInsights
import com.brixavier.tskr.model.calculatePersonalInsights
import com.brixavier.tskr.model.insightsWindow
import java.time.Clock
import java.time.DateTimeException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Reads the same canonical records as the existing task surfaces, in one Room snapshot. */
internal suspend fun ReminderDatabase.readPersonalInsights(
    period: InsightsPeriod,
    clock: Clock = Clock.systemDefaultZone()
): PersonalInsights = withContext(Dispatchers.Default) {
    withTransaction {
        val reportClock = Clock.fixed(clock.instant(), clock.zone)
        val tasks = reminderDao()
        val reminders = tasks.getAllRemindersFlow().first()
        val occurrences = tasks.getPendingOccurrencesFlow().first() + tasks.getCompletedOccurrencesFlow().first()
        val looseEnds = tasks.observePendingUnscheduledTasks().first().map { it.taskId }.toSet()
        val workPeriods = workPeriodDao().observeOwners().first().filter { it.record != null }
            .associate { owner ->
                val status = try {
                    owner.state(reportClock).status
                } catch (_: DateTimeException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
                owner.id to status
            }
        calculatePersonalInsights(insightsWindow(period, reportClock.instant(), reportClock.zone),
            reminders, occurrences, looseEnds, workPeriods)
    }
}
