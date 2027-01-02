package com.brixavier.tskr.data

import androidx.room.withTransaction
import com.brixavier.tskr.engine.RecurrenceEngine
import com.brixavier.tskr.model.*
import com.brixavier.tskr.scheduler.AlarmDelivery
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import java.time.LocalDateTime
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class SkipCommand(
    val occurrence: ReminderOccurrence,
    val template: Reminder,
    val confirmedSuccessor: RecurrenceEngine.Slot?,
    val confirmed: Boolean = false,
    val stopAndSkip: ActivitySessionToken? = null,
    val mission: AlarmDelivery? = null
)

internal data class SkipTarget(val occurrenceId: String, val templateId: String, val mission: AlarmDelivery? = null)

// Both callers hold the same Room transaction as their occurrence and template reads.
private suspend fun ReminderDatabase.currentMission(
    delivery: AlarmDelivery, row: ReminderOccurrence, now: Instant, zone: ZoneId
): Boolean {
    val id = delivery.identity
    if (id.kind != "occurrence" || id.ownerId != row.id || id.purpose.stage != ReminderScheduler.STAGE_DUE_NOW)
        return false
    val state = alarmDao().state(id.kind, id.ownerId) ?: return false
    if (state.generation != delivery.generation || state.claimed and id.purpose.bit == 0) return false
    val due = LocalDateTime.parse("${row.date}T${row.time}").atZone(zone).toInstant()
    if (due > now) return false
    return when (id.purpose) {
        AlarmPurpose.DUE -> row.notifyDueNow && (row.snoozedUntilMs == null || row.snoozedUntilMs < due.toEpochMilli())
        AlarmPurpose.SNOOZE -> row.snoozedUntilMs?.let { it <= now.toEpochMilli() } == true
        else -> false
    }
}

internal suspend fun ReminderDatabase.prepareSkip(
    target: SkipTarget, clock: Clock = Clock.systemDefaultZone()
): SkipCommand? = withContext(Dispatchers.IO) {
    withTransaction {
        val dao = reminderDao()
        val row = dao.getOccurrenceById(target.occurrenceId) ?: return@withTransaction null
        if (!row.isPending() || row.templateId != target.templateId || row.completedAtMs != null ||
            row.skippedAtMs != null) return@withTransaction null
        val template = dao.getReminderById(target.templateId) ?: return@withTransaction null
        if (!template.isActive || !template.isRecurring() || dao.hasWorkPeriod(template.id) ||
            dao.getOccurrencesForTemplate(template.id).count { it.isPending() } != 1) return@withTransaction null
        val now = clock.instant()
        val slot = RecurrenceEngine.skipSuccessor(template, row, now, clock.zone) ?: return@withTransaction null
        if (target.mission != null && !currentMission(target.mission, row, now, clock.zone)) return@withTransaction null
        val active = dao.getActiveSession()?.takeIf { it.occurrenceId == row.id }
        SkipCommand(row, template, slot, stopAndSkip = active?.let { ActivitySessionToken(it.id, it.revision) },
            mission = target.mission)
    }
}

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
        val instant = Instant.ofEpochMilli(now.epochMs)
        val currentZone = zone()
        val slot = RecurrenceEngine.skipSuccessor(template, row, instant, currentZone)
            ?: return@withTransaction OccurrenceSkip.Conflict
        if (command.mission != null && !currentMission(command.mission, row, instant, currentZone))
            return@withTransaction OccurrenceSkip.Stale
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
