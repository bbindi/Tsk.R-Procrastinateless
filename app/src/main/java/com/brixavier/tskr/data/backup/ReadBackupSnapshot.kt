package com.brixavier.tskr.data.backup

import android.database.Cursor
import android.database.sqlite.SQLiteBlobTooBigException
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.brixavier.tskr.BuildConfig
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.PERIOD_SKIPPED
import java.time.Clock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Reads canonical records and portable recovery metadata at the same Room transaction boundary. */
internal suspend fun ReminderDatabase.readBackupSnapshot(clock: Clock = Clock.systemUTC()): BackupSnapshot = try {
    withTransaction {
        val capturedAt = clock.millis()
        val rows = SnapshotRows(this@readBackupSnapshot)
        val tasks = rows.read("reminders", "id",
            "id, title, date, time, isActive, priority, notes, subTasksRaw, motivation, recurrenceType, " +
            "recurrenceInterval, notify7Days, notify24Hours, notifyDueNow, planId, recurrenceDaysOfWeek, " +
            "recurrenceMonthlyMode, recurrenceYearlyMode, recurrenceOrdinal, recurrenceWeekday, " +
            "recurrenceYearlyMonth, createdAtMs") {
            BackupTask(
                id = text("id"),
                title = text("title"),
                date = optionalText("date"),
                time = optionalText("time"),
                isActive = flag("isActive"),
                priority = text("priority"),
                notes = text("notes"),
                checklist = text("subTasksRaw"),
                motivation = text("motivation"),
                recurrenceType = text("recurrenceType"),
                recurrenceInterval = int("recurrenceInterval"),
                notify7Days = flag("notify7Days"),
                notify24Hours = flag("notify24Hours"),
                notifyDueNow = flag("notifyDueNow"),
                planId = optionalText("planId"),
                recurrenceDaysOfWeek = text("recurrenceDaysOfWeek"),
                recurrenceMonthlyMode = text("recurrenceMonthlyMode"),
                recurrenceYearlyMode = text("recurrenceYearlyMode"),
                recurrenceOrdinal = text("recurrenceOrdinal"),
                recurrenceWeekday = text("recurrenceWeekday"),
                recurrenceYearlyMonth = int("recurrenceYearlyMonth"),
                createdAtMs = optionalLong("createdAtMs"),
            )
        }
        val occurrences = rows.read("reminder_occurrences", "id",
            "id, templateId, title, priority, date, time, status, completedAtMs, subTasksRaw, snoozedUntilMs, " +
            "notify7Days, notify24Hours, notifyDueNow, planId, snoozeCount, nominalRecurrenceDate, " +
            "legacyRecurrenceCutoff, skippedAtMs") {
            BackupOccurrence(
                id = text("id"),
                templateId = optionalText("templateId"),
                title = text("title"),
                priority = text("priority"),
                date = optionalText("date"),
                time = optionalText("time"),
                status = text("status"),
                completedAtMs = optionalLong("completedAtMs"),
                checklist = text("subTasksRaw"),
                snoozedUntilMs = optionalLong("snoozedUntilMs"),
                notify7Days = flag("notify7Days"),
                notify24Hours = flag("notify24Hours"),
                notifyDueNow = flag("notifyDueNow"),
                planId = optionalText("planId"),
                snoozeCount = int("snoozeCount"),
                nominalRecurrenceDate = optionalText("nominalRecurrenceDate"),
                legacyRecurrenceCutoff = optionalText("legacyRecurrenceCutoff"),
                skippedAtMs = optionalLong("skippedAtMs"),
            )
        }
        val plans = rows.read("plans", "id",
            "id, name, description, icon, deadline, status, createdAtMs, category, categorySource, color, " +
            "colorSource, completedAtMs") {
            BackupPlan(
                id = text("id"),
                name = text("name"),
                description = text("description"),
                icon = text("icon"),
                deadline = optionalText("deadline"),
                status = text("status"),
                createdAtMs = long("createdAtMs"),
                category = text("category"),
                categorySource = text("categorySource"),
                color = text("color"),
                colorSource = text("colorSource"),
                completedAtMs = optionalLong("completedAtMs"),
            )
        }
        val planNotes = rows.read("plan_note_sections", "id",
            "id, planId, title, content, sortOrder, createdAtMs, updatedAtMs") {
            BackupPlanNote(
                id = text("id"),
                planId = text("planId"),
                title = text("title"),
                content = text("content"),
                sortOrder = int("sortOrder"),
                createdAtMs = long("createdAtMs"),
                updatedAtMs = long("updatedAtMs"),
            )
        }
        val planSteps = rows.read("plan_steps", "id",
            "id, planId, text, isCompleted, sortOrder, createdAtMs, updatedAtMs") {
            BackupPlanStep(
                id = text("id"),
                planId = text("planId"),
                text = text("text"),
                isCompleted = flag("isCompleted"),
                sortOrder = int("sortOrder"),
                createdAtMs = long("createdAtMs"),
                updatedAtMs = long("updatedAtMs"),
            )
        }
        val workPeriods = rows.read("work_periods", "occurrenceId",
            "occurrenceId, kind, startLocal, endLocal") {
            BackupWorkPeriod(
                occurrenceId = text("occurrenceId"),
                kind = text("kind"),
                startLocal = text("startLocal"),
                endLocal = text("endLocal"),
            )
        }
        val periodReminders = rows.read("work_period_reminders", "occurrenceId, purpose",
            "occurrenceId, purpose, localTime") {
            BackupPeriodReminder(
                occurrenceId = text("occurrenceId"),
                purpose = text("purpose"),
                localTime = text("localTime"),
            )
        }
        val sessions = rows.read("activity_sessions", "id",
            "id, occurrenceId, state, startedAtEpochMs, estimatedDurationMs, checkDeadlineEpochMs, " +
            "endedAtEpochMs, outcome") {
            BackupSession(
                id = text("id"),
                occurrenceId = text("occurrenceId"),
                state = text("state"),
                startedAtMs = long("startedAtEpochMs"),
                estimatedDurationMs = optionalLong("estimatedDurationMs"),
                checkDeadlineMs = optionalLong("checkDeadlineEpochMs"),
                endedAtMs = optionalLong("endedAtEpochMs"),
                outcome = optionalText("outcome"),
            )
        }
        val snapshot = BackupSnapshot(
            sourceAppVersion = BuildConfig.VERSION_NAME,
            sourceRoomSchema = openHelper.readableDatabase.version,
            createdAtMs = capturedAt,
            tasks = tasks,
            occurrences = occurrences,
            plans = plans,
            planNotes = planNotes,
            planSteps = planSteps,
            workPeriods = workPeriods,
            periodReminders = periodReminders,
            sessions = sessions,
        )
        snapshot.copy(alarmRecovery = rows.alarmRecovery(snapshot))
    }
} catch (_: SQLiteBlobTooBigException) {
    throw BackupRejected(BackupError.LIMIT_EXCEEDED)
}

private class SnapshotRows(private val database: ReminderDatabase) {
    private var recordCount = 0
    private var textBytes = 0

    suspend fun <T> read(table: String, order: String, columns: String, map: Row.() -> T): List<T> {
        val context = currentCoroutineContext()
        // All identifiers are fixed Room 22 projections. Charge each row before materializing it.
        return database.query(SimpleSQLiteQuery(
            "SELECT $columns FROM $table ORDER BY $order LIMIT ${BackupLimits.RECORDS_PER_COLLECTION + 1}"
        )).use { cursor ->
            val row = Row(cursor)
            buildList {
                while (cursor.moveToNext()) {
                    context.ensureActive()
                    checkRecord(size)
                    add(row.map())
                }
            }
        }
    }

    suspend fun alarmRecovery(snapshot: BackupSnapshot): List<BackupAlarmRecovery> {
        val context = currentCoroutineContext()
        val tasks = snapshot.tasks.associateBy { it.id }
        val occurrences = snapshot.occurrences.associateBy { it.id }
        val pendingOwners = snapshot.occurrences.asSequence().filter { it.status == "PENDING" }
            .map { it.templateId ?: it.id }.toSet()
        val periodIds = snapshot.workPeriods.mapTo(mutableSetOf()) { it.occurrenceId }
        val periodKeys = snapshot.periodReminders.mapTo(mutableSetOf()) { it.occurrenceId to it.purpose }
        return database.query(SimpleSQLiteQuery("""
            SELECT kind, ownerId, claimed, published, legacySnoozeMs FROM alarm_state
            WHERE kind != 'activity' AND (claimed != 0 OR published != 0 OR legacySnoozeMs IS NOT NULL)
            ORDER BY kind, ownerId
        """.trimIndent())).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    context.ensureActive()
                    val kind = cursor.getString(0)
                    val id = cursor.getString(1)
                    val claimed = cursor.getInt(2)
                    val published = cursor.getInt(3)
                    val deadline = if (cursor.isNull(4)) null else cursor.getLong(4)
                    val occurrence = occurrences[id]?.takeIf {
                        it.status == "PENDING" && tasks[it.templateId ?: id]?.isActive != false
                    }
                    when (kind) {
                        "occurrence" -> if (occurrence != null && occurrence.date != null && id !in periodIds) {
                            addOrdinary(id, "OCCURRENCE", occurrence.notify7Days, occurrence.notify24Hours,
                                occurrence.notifyDueNow, occurrence.snoozedUntilMs, claimed, published)
                        }
                        "template" -> tasks[id]?.takeIf { it.isActive && it.date != null && id !in pendingOwners }?.let {
                            addOrdinary(id, "TEMPLATE", it.notify7Days, it.notify24Hours, it.notifyDueNow,
                                deadline, claimed, published)
                        }
                        else -> {
                            val purpose = AlarmPurpose.entries.firstOrNull { it.period != null && it.name == kind }
                            val stage = purpose?.period?.name
                            if (purpose != null && stage != null && occurrence != null && (id to stage) in periodKeys) {
                                val status = disposition(purpose, claimed, published)
                                if (status != null || deadline != null) {
                                    checkRecord(size)
                                    add(BackupAlarmRecovery("WORK_PERIOD", id, stage, status, deadline))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun MutableList<BackupAlarmRecovery>.addOrdinary(
        id: String, kind: String, week: Boolean, day: Boolean, due: Boolean,
        deadline: Long?, claimed: Int, published: Int,
    ) {
        val stages = listOf(AlarmPurpose.ADVANCE_WEEK to week, AlarmPurpose.ADVANCE_DAY to day,
            AlarmPurpose.DUE to due, AlarmPurpose.SNOOZE to (deadline != null))
        for ((purpose, enabled) in stages) {
            if (!enabled) continue
            val status = disposition(purpose, claimed, published)
            val portableDeadline = deadline.takeIf { kind == "TEMPLATE" && purpose == AlarmPurpose.SNOOZE }
            if (status == null && portableDeadline == null) continue
            checkRecord(size)
            add(BackupAlarmRecovery(kind, id, purpose.name, status, portableDeadline))
        }
    }

    private fun disposition(purpose: AlarmPurpose, claimed: Int, published: Int): String? = when {
        published and purpose.bit != 0 -> "PUBLISHED"
        purpose.period != null && published and PERIOD_SKIPPED != 0 -> "SKIPPED"
        claimed and purpose.bit != 0 -> "CLAIMED"
        else -> null
    }

    private fun checkRecord(index: Int) {
        backupCheck(index < BackupLimits.RECORDS_PER_COLLECTION && recordCount < BackupLimits.TOTAL_RECORDS,
            BackupError.LIMIT_EXCEEDED)
        recordCount++
    }

    inner class Row(private val cursor: Cursor) {
        private fun column(name: String) = cursor.getColumnIndexOrThrow(name)
        fun text(name: String): String {
            val value = cursor.getString(column(name))
            backupCheck(value.length <= BackupLimits.TEXT_BYTES, BackupError.LIMIT_EXCEEDED)
            val bytes = value.toByteArray(Charsets.UTF_8).size
            backupCheck(bytes <= BackupLimits.TEXT_BYTES && bytes <= BackupLimits.PAYLOAD_BYTES - textBytes,
                BackupError.LIMIT_EXCEEDED)
            textBytes += bytes
            return value
        }

        fun optionalText(name: String) = if (cursor.isNull(column(name))) null else text(name)
        fun int(name: String) = cursor.getInt(column(name))
        fun long(name: String) = cursor.getLong(column(name))
        fun optionalLong(name: String) = if (cursor.isNull(column(name))) null else long(name)
        fun flag(name: String) = int(name) != 0
    }
}
