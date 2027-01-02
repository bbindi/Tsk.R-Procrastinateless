package com.brixavier.tskr.data

import androidx.room.withTransaction
import com.brixavier.tskr.engine.RecurrenceEngine
import com.brixavier.tskr.model.*
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class SkipCommand(
    val occurrence: ReminderOccurrence,
    val template: Reminder,
    val confirmedSuccessor: RecurrenceEngine.Slot?,
    val confirmed: Boolean = false,
    val stopAndSkip: ActivitySessionToken? = null
)

internal sealed interface OccurrenceSkip {
    data class Applied(
        val skipped: ReminderOccurrence,
        val successor: ReminderOccurrence,
        val stoppedSessionId: String?
    ) : OccurrenceSkip
    data object Missing : OccurrenceSkip
    data object Terminal : OccurrenceSkip
    data object Stale : OccurrenceSkip
    data object Ineligible : OccurrenceSkip
    data object Conflict : OccurrenceSkip
    data object Reconfirm : OccurrenceSkip
}

internal suspend fun ReminderDatabase.skipOccurrence(
    command: SkipCommand,
    clock: () -> ActivitySessionTime,
    zone: () -> ZoneId = ZoneId::systemDefault
): OccurrenceSkip = withContext(Dispatchers.IO) {
    withTransaction {
        val dao = reminderDao()
        val row = dao.getOccurrenceById(command.occurrence.id) ?: return@withTransaction OccurrenceSkip.Missing
        if (!row.isPending()) return@withTransaction OccurrenceSkip.Terminal
        val template = row.templateId?.let { dao.getReminderById(it) }
            ?: return@withTransaction OccurrenceSkip.Ineligible
        if (!template.isActive || !template.isRecurring() || dao.hasWorkPeriod(template.id)) {
            return@withTransaction OccurrenceSkip.Ineligible
        }
        if (row != command.occurrence || template != command.template) return@withTransaction OccurrenceSkip.Stale
        if (row.completedAtMs != null || row.skippedAtMs != null ||
            dao.getOccurrencesForTemplate(template.id).count { it.isPending() } != 1
        ) return@withTransaction OccurrenceSkip.Conflict
        if (!command.confirmed || command.confirmedSuccessor == null) return@withTransaction OccurrenceSkip.Reconfirm

        val now = clock()
        val slot = RecurrenceEngine.skipSuccessor(template, row, Instant.ofEpochMilli(now.epochMs), zone())
            ?: return@withTransaction OccurrenceSkip.Conflict
        if (slot != command.confirmedSuccessor) return@withTransaction OccurrenceSkip.Reconfirm

        val active = dao.getActiveSession()?.takeIf { it.occurrenceId == row.id }
        val token = active?.let { ActivitySessionToken(it.id, it.revision) }
        if (token != command.stopAndSkip) return@withTransaction OccurrenceSkip.Reconfirm
        if (token != null) {
            val stopped = dao.stopActivitySession(token, now)
            check(stopped is ChangeActivitySessionResult.Changed && dao.getActivitySession(token.id) == stopped.session)
        }

        // Verify writes inside Room, including silent ignores and the upsert update path.
        val skipped = row.copy(status = ReminderOccurrence.STATUS_SKIPPED, skippedAtMs = now.epochMs,
            completedAtMs = null, snoozedUntilMs = null)
        dao.writeOccurrence(skipped)
        check(dao.getOccurrenceById(row.id) == skipped)
        val next = dao.newSuccessor(template, slot.date.toString())
        check(dao.insertOccurrence(next) != -1L && dao.getOccurrenceById(next.id) == next)
        OccurrenceSkip.Applied(skipped, next, token?.id)
    }
}
