package com.brixavier.tskr.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.bloc.*
import com.brixavier.tskr.data.backup.*
import com.brixavier.tskr.engine.RecurrenceEngine
import com.brixavier.tskr.model.*
import java.time.*
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OccurrenceSkipHostTest {
    private fun database() = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(), ReminderDatabase::class.java
    ).allowMainThreadQueries().addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
    private val db = database()
    private val dao = db.reminderDao()
    private val now = Instant.parse("2026-01-08T06:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val time = ActivitySessionTime(now.toEpochMilli(), 5000, 1)
    private val task = Reminder(id = "series", title = "Run", date = "2026-01-05", time = "06:00",
        recurrenceType = "DAILY", notify7Days = true, subTasksRaw = "[x] Shoes", createdAtMs = time.epochMs - 864000000)
    private val row = ReminderOccurrence(id = "row", templateId = task.id, title = task.title,
        date = "2026-01-08", time = task.time)
    private val request = SkipCommand(row, task, RecurrenceEngine.skipSuccessor(task, row, now, clock.zone), true)
    private suspend fun skip(cmd: SkipCommand = request, at: ActivitySessionTime = time) =
        db.skipOccurrence(cmd, { at }, { clock.zone })

    @After fun close() = db.close()

    @Test fun overdueSnoozeHistoryInheritanceAndBackup() = runBlocking {
        dao.insertPlan(Plan(id = "p", name = "Fitness", icon = "rocket"))
        val series = task.copy(planId = "p")
        val old = row.copy(planId = "p", date = "2026-01-06", nominalRecurrenceDate = task.date,
            snoozedUntilMs = time.epochMs + 60000, snoozeCount = 2, subTasksRaw = "[x] Shoes")
        dao.createReminderWithOccurrence(series, old)
        val result = skip(request.copy(occurrence = old, template = series)) as OccurrenceSkip.Applied
        val history = old.copy(status = "SKIPPED", skippedAtMs = time.epochMs, snoozedUntilMs = null)
        assertEquals(history, result.skipped)
        assertFalse(history.isCompleted())
        val insights = calculatePersonalInsights(insightsWindow(InsightsPeriod.ALL_TIME, now, clock.zone),
            listOf(series), dao.getOccurrencesForTemplate(series.id), emptySet(), emptyMap())
        assertEquals(RecordedCompletions(0, 0), insights.recordedCompletions)
        assertTrue(checkNotNull(db.alarmDao().state("occurrence", old.id)).dirty)
        assertTrue(checkNotNull(db.alarmDao().state("occurrence", result.successor.id)).dirty)
        assertEquals(0, dao.getConnectedTaskProgress("p").completedTasks)
        val next = result.successor
        assertNotEquals(old.id, next.id)
        assertEquals(row.copy(id = next.id, date = "2026-01-09", nominalRecurrenceDate = "2026-01-09",
            notify7Days = true, planId = "p", subTasksRaw = "[ ] Shoes"), next)
        val codec = BackupArchiveCodec()
        val bytes = (codec.encodeStandard(db.readBackupSnapshot(clock)) as BackupResult.Success).value
        val decoded = (codec.decodeStandard(bytes.inputStream()) as BackupResult.Success).value
        val restored = database()
        try {
            restored.restoreFreshSnapshot(decoded, Job(), clock)
            assertEquals(history, restored.reminderDao().getOccurrenceById(old.id))
            assertEquals(listOf(next), restored.reminderDao().getPendingOccurrences())
        } finally {
            restored.close()
        }
    }

    @Test fun advanceSkipAndDuplicateCannotCompleteOrRestoreHistory() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val early = time.copy(epochMs = time.epochMs - 86400000)
        val results = List(2) { async { skip(at = early) } }.awaitAll()
        assertEquals(1, results.filterIsInstance<OccurrenceSkip.Applied>().size)
        assertTrue(OccurrenceSkip.Terminal in results)
        assertEquals(OccurrenceSkip.Terminal, skip())
        assertEquals(OccurrenceCompletion.Terminal, dao.completeOccurrenceTransaction(row.id, time.epochMs))
        assertNull(dao.restoreOccurrenceTransaction(row.id))
        assertEquals(early.epochMs, dao.getOccurrenceById(row.id)?.skippedAtMs)
        assertEquals("2026-01-09", dao.getPendingOccurrences().single().date)
    }

    @Test fun completionFirstWins() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val applied = dao.completeOccurrenceTransaction(row.id, time.epochMs) as OccurrenceCompletion.Applied
        assertEquals(OccurrenceSkip.Terminal, skip())
        assertEquals(applied.successor, dao.getPendingOccurrences().single())
    }

    @Test fun staleEvidenceAndInvalidTargets() = runBlocking {
        assertEquals(OccurrenceSkip.Missing, skip())
        dao.createReminderWithOccurrence(task, row)
        assertEquals(OccurrenceSkip.Missing, skip(request.copy(occurrence = row.copy(id = task.id))))
        assertEquals(OccurrenceSkip.Reconfirm, skip(request.copy(confirmed = false)))
        assertEquals(OccurrenceSkip.Reconfirm, skip(request.copy(confirmedSuccessor = null)))
        assertEquals(OccurrenceSkip.Reconfirm, skip(at = time.copy(epochMs = time.epochMs + 86400000)))
        assertEquals(OccurrenceSkip.Reconfirm, db.skipOccurrence(request, { time }, { ZoneId.of("Asia/Tokyo") }))
        for (changed in listOf(row.copy(time = "07:00"), row.copy(snoozedUntilMs = 123),
            row.copy(snoozeCount = 1), row.copy(nominalRecurrenceDate = task.date))) {
            dao.writeOccurrence(changed)
            assertEquals(OccurrenceSkip.Stale, skip())
        }
        dao.writeOccurrence(row)
        dao.update(task.copy(recurrenceInterval = 2))
        assertEquals(OccurrenceSkip.Stale, skip())
        val invalid = task.copy(recurrenceInterval = 0)
        dao.update(invalid)
        assertEquals(OccurrenceSkip.Conflict, skip(request.copy(template = invalid)))
        dao.update(task.copy(isActive = false))
        assertEquals(OccurrenceSkip.Ineligible, skip())
        dao.update(task)
        dao.insertOccurrence(row.copy(id = "second"))
        assertEquals(OccurrenceSkip.Conflict, skip())
        dao.deleteReminderRow(task)
        assertEquals(OccurrenceSkip.Ineligible, skip())
        dao.deleteOccurrenceRow(row)
        assertEquals(OccurrenceSkip.Missing, skip())
    }

    @Test fun oneTimeAndWorkPeriodRemainIneligible() = runBlocking {
        val once = task.copy(recurrenceType = "NONE")
        dao.createReminderWithOccurrence(once, row)
        assertEquals(OccurrenceSkip.Ineligible, skip(request.copy(template = once)))
        val editor = TaskEditor(db) { clock }
        val target = checkNotNull(editor.target(row.id))
        val day = LocalDate.now(clock)
        assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(once, target, true,
            PeriodSelection(WorkPeriod.DateOnly(day, day.plusDays(1)), WorkPeriodReminderConfig(endEnabled = false)), true)))
        assertTrue(dao.occurrenceHasWorkPeriod(row.id))
        assertEquals(OccurrenceSkip.Ineligible, skip())
    }

    private suspend fun start(duration: Long?, id: String = row.id): ActivitySession =
        (dao.startActivitySession(id, duration, ActivitySessionTime(time.epochMs - 1000, 4000, 1))
            as StartActivitySessionResult.Started).session

    private fun ActivitySession.token() = ActivitySessionToken(id, revision)

    private suspend fun settle(duration: Long?, due: Boolean = false) {
        dao.createReminderWithOccurrence(task, row)
        val active = start(duration)
        assertEquals(OccurrenceSkip.Reconfirm, skip())
        if (due) {
            dao.markActivitySessionCheckDue(active.token(), time)
            assertEquals(OccurrenceSkip.Reconfirm, skip(request.copy(stopAndSkip = active.token())))
        }
        val current = checkNotNull(dao.getActiveSession())
        val result = skip(request.copy(stopAndSkip = current.token())) as OccurrenceSkip.Applied
        assertEquals(active.id, result.stoppedSessionId)
        assertEquals(current.copy(state = ActivitySessionState.ENDED, endedAtEpochMs = time.epochMs,
            outcome = ActivitySessionOutcome.STOPPED, activeSlot = null, revision = current.revision + 1),
            dao.getActivitySession(active.id))
    }

    @Test fun timed() = runBlocking { settle(60000) }
    @Test fun untimed() = runBlocking { settle(null) }
    @Test fun checkDue() = runBlocking { settle(500, true) }

    @Test fun unrelatedSessionSurvives() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        dao.createReminderWithOccurrence(task.copy(id = "other"), row.copy(id = "other-row", templateId = "other"))
        val other = start(null, "other-row")
        assertNull((skip() as OccurrenceSkip.Applied).stoppedSessionId)
        assertEquals(other, dao.getActiveSession())
    }

    @Test fun failedInsertRollsBackStopAndSkip() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val active = start(null)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_next BEFORE INSERT ON reminder_occurrences BEGIN SELECT RAISE(ABORT, 'fixture'); END"
        )
        val failure = runCatching { skip(request.copy(stopAndSkip = active.token())) }.exceptionOrNull()
        assertTrue(failure.toString(), failure is android.database.sqlite.SQLiteConstraintException)
        assertEquals(active, dao.getActiveSession())
        assertEquals(listOf(row), dao.getOccurrencesForTemplate(task.id))
    }

    @Test fun ignoredOccurrenceWriteRollsBackSession() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val active = start(null)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER ignore_skip BEFORE UPDATE ON reminder_occurrences BEGIN SELECT RAISE(IGNORE); END"
        )
        assertTrue(runCatching { skip(request.copy(stopAndSkip = active.token())) }.isFailure)
        assertEquals(active, dao.getActiveSession())
        assertEquals(listOf(row), dao.getOccurrencesForTemplate(task.id))
    }

    @Test fun ignoredSessionWritePreventsSkip() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val active = start(60000)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER ignore_stop BEFORE UPDATE ON activity_sessions BEGIN SELECT RAISE(IGNORE); END"
        )
        assertTrue(runCatching { skip(request.copy(stopAndSkip = active.token())) }.isFailure)
        assertEquals(active, dao.getActiveSession())
        assertEquals(listOf(row), dao.getOccurrencesForTemplate(task.id))
    }
}
