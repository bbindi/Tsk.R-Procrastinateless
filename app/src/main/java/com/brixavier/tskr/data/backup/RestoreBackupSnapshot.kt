package com.brixavier.tskr.data.backup

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionOutcome
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.PERIOD_SKIPPED
import java.time.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive

private val canonicalTables = listOf(
    "plans", "reminders", "reminder_occurrences", "plan_note_sections", "plan_steps",
    "work_periods", "work_period_reminders", "activity_sessions",
)

internal suspend fun ReminderDatabase.isFreshRestoreDestination(): Boolean = withTransaction {
    openHelper.readableDatabase.isCanonicalEmpty()
}

private fun SupportSQLiteDatabase.isCanonicalEmpty(): Boolean {
    val existing = canonicalTables.joinToString(" OR ") { "EXISTS (SELECT 1 FROM $it)" }
    return query("SELECT $existing").use { it.moveToFirst() && it.getInt(0) == 0 }
}

/** Call only with an authenticated, fully validated snapshot from the recovery operation. */
internal suspend fun ReminderDatabase.restoreFreshSnapshot(
    snapshot: BackupSnapshot,
    caller: Job,
    clock: Clock = Clock.systemUTC(),
) = withTransaction {
    val sql = openHelper.writableDatabase
    caller.ensureActive()
    if (!sql.isCanonicalEmpty()) throw RestoreDestinationNotEmpty()

    for (row in snapshot.plans) {
        caller.ensureActive()
        sql.insertCanonical("plans",
            "id" to row.id,
            "name" to row.name,
            "description" to row.description,
            "icon" to row.icon,
            "deadline" to row.deadline,
            "status" to row.status,
            "createdAtMs" to row.createdAtMs,
            "category" to row.category,
            "categorySource" to row.categorySource,
            "color" to row.color,
            "colorSource" to row.colorSource,
            "completedAtMs" to row.completedAtMs,
        )
    }
    for (row in snapshot.tasks) {
        caller.ensureActive()
        sql.insertCanonical("reminders",
            "id" to row.id,
            "title" to row.title,
            "date" to row.date,
            "time" to row.time,
            "isActive" to row.isActive,
            "priority" to row.priority,
            "notes" to row.notes,
            "subTasksRaw" to row.checklist,
            "motivation" to row.motivation,
            "recurrenceType" to row.recurrenceType,
            "recurrenceInterval" to row.recurrenceInterval,
            "notify7Days" to row.notify7Days,
            "notify24Hours" to row.notify24Hours,
            "notifyDueNow" to row.notifyDueNow,
            "planId" to row.planId,
            "recurrenceDaysOfWeek" to row.recurrenceDaysOfWeek,
            "recurrenceMonthlyMode" to row.recurrenceMonthlyMode,
            "recurrenceYearlyMode" to row.recurrenceYearlyMode,
            "recurrenceOrdinal" to row.recurrenceOrdinal,
            "recurrenceWeekday" to row.recurrenceWeekday,
            "recurrenceYearlyMonth" to row.recurrenceYearlyMonth,
            "createdAtMs" to row.createdAtMs,
        )
    }
    for (row in snapshot.occurrences) {
        caller.ensureActive()
        sql.insertCanonical("reminder_occurrences",
            "id" to row.id,
            "templateId" to row.templateId,
            "title" to row.title,
            "priority" to row.priority,
            "date" to row.date,
            "time" to row.time,
            "status" to row.status,
            "completedAtMs" to row.completedAtMs,
            "subTasksRaw" to row.checklist,
            "snoozedUntilMs" to row.snoozedUntilMs,
            "notify7Days" to row.notify7Days,
            "notify24Hours" to row.notify24Hours,
            "notifyDueNow" to row.notifyDueNow,
            "planId" to row.planId,
            "snoozeCount" to row.snoozeCount,
            "nominalRecurrenceDate" to row.nominalRecurrenceDate,
            "legacyRecurrenceCutoff" to row.legacyRecurrenceCutoff,
            "skippedAtMs" to row.skippedAtMs,
        )
    }
    for (row in snapshot.planNotes) {
        caller.ensureActive()
        sql.insertCanonical("plan_note_sections",
            "id" to row.id,
            "planId" to row.planId,
            "title" to row.title,
            "content" to row.content,
            "sortOrder" to row.sortOrder,
            "createdAtMs" to row.createdAtMs,
            "updatedAtMs" to row.updatedAtMs,
        )
    }
    for (row in snapshot.planSteps) {
        caller.ensureActive()
        sql.insertCanonical("plan_steps",
            "id" to row.id,
            "planId" to row.planId,
            "text" to row.text,
            "isCompleted" to row.isCompleted,
            "sortOrder" to row.sortOrder,
            "createdAtMs" to row.createdAtMs,
            "updatedAtMs" to row.updatedAtMs,
        )
    }
    for (row in snapshot.workPeriods) {
        caller.ensureActive()
        sql.insertCanonical("work_periods",
            "occurrenceId" to row.occurrenceId,
            "kind" to row.kind,
            "startLocal" to row.startLocal,
            "endLocal" to row.endLocal,
        )
    }
    for (row in snapshot.periodReminders) {
        caller.ensureActive()
        sql.insertCanonical("work_period_reminders",
            "occurrenceId" to row.occurrenceId,
            "purpose" to row.purpose,
            "localTime" to row.localTime,
        )
    }
    val recoveredAt = clock.millis()
    for (row in snapshot.sessions) {
        caller.ensureActive()
        // The canonical domain already uses invalidation when an active session can no longer continue.
        val historical = row.state == ActivitySessionState.ENDED.name
        reminderDao().insertActivitySession(ActivitySession(
            id = row.id,
            occurrenceId = row.occurrenceId,
            state = ActivitySessionState.ENDED,
            activeSlot = null,
            startedAtEpochMs = row.startedAtMs,
            estimatedDurationMs = row.estimatedDurationMs,
            checkDeadlineEpochMs = row.checkDeadlineMs,
            checkDeadlineElapsedMs = null,
            checkDeadlineBootCount = null,
            endedAtEpochMs = if (historical) row.endedAtMs else recoveredAt,
            outcome = if (historical) ActivitySessionOutcome.valueOf(checkNotNull(row.outcome))
                else ActivitySessionOutcome.INVALIDATED,
        ))
    }

    // Schema triggers create fresh generation rows. Apply portable delivery facts to those rows
    // before commit so foreground/boot reconciliation cannot observe an unprotected delivery.
    sql.compileStatement("""
        UPDATE alarm_state SET dirty = 1, claimed = claimed | ?, published = published | ?,
            legacySnoozeMs = COALESCE(?, legacySnoozeMs)
        WHERE kind = ? AND ownerId = ?
    """.trimIndent()).use { update ->
        for (row in snapshot.alarmRecovery) {
            caller.ensureActive()
            val period = row.ownerKind == "WORK_PERIOD"
            val purpose = if (period) AlarmPurpose.valueOf("WORK_PERIOD_${row.stage}")
                else AlarmPurpose.valueOf(row.stage)
            val kind = if (period) purpose.name else if (row.ownerKind == "TEMPLATE") "template" else "occurrence"
            val disposition = row.disposition
            val claimed = if (disposition == "PUBLISHED" || disposition == "CLAIMED") purpose.bit else 0
            val published = when (disposition) {
                "PUBLISHED" -> purpose.bit
                "SKIPPED" -> PERIOD_SKIPPED
                else -> 0
            }
            update.bindLong(1, claimed.toLong())
            update.bindLong(2, published.toLong())
            val deadline = row.snoozedUntilMs
            if (deadline == null) update.bindNull(3) else update.bindLong(3, deadline)
            update.bindString(4, kind)
            update.bindString(5, row.ownerId)
            check(update.executeUpdateDelete() == 1)
        }
    }
    // Orphaned maintenance rows alone don't make the database nonempty. Let the scheduler retire them.
    alarmDao().reapply()
    sql.query("PRAGMA foreign_key_check").use { check(!it.moveToFirst()) }
    check(reminderDao().getActiveSession() == null)
    val counts = listOf(snapshot.plans.size, snapshot.tasks.size, snapshot.occurrences.size, snapshot.planNotes.size,
        snapshot.planSteps.size, snapshot.workPeriods.size, snapshot.periodReminders.size, snapshot.sessions.size)
    sql.query("SELECT " + canonicalTables.joinToString(", ") { "(SELECT COUNT(*) FROM $it)" }).use { cursor ->
        check(cursor.moveToFirst() && counts.indices.all { cursor.getInt(it) == counts[it] })
    }
    caller.ensureActive()
}

private fun SupportSQLiteDatabase.insertCanonical(table: String, vararg fields: Pair<String, Any?>) {
    val values = ContentValues(fields.size)
    for ((column, value) in fields) {
        when (value) {
            null -> values.putNull(column)
            is String -> values.put(column, value)
            is Int -> values.put(column, value)
            is Long -> values.put(column, value)
            is Boolean -> values.put(column, value)
            else -> error("Unsupported storage field type")
        }
    }
    // Default ABORT keeps canonical inserts strict without overriding the Work Period
    // triggers' own OR REPLACE when they invalidate an existing alarm ledger row.
    check(insert(table, SQLiteDatabase.CONFLICT_NONE, values) != -1L)
}
