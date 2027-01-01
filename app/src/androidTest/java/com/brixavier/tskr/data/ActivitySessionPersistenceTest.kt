package com.brixavier.tskr.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionOutcome
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ActivitySessionToken
import com.brixavier.tskr.model.ChangeActivitySessionResult
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.StartActivitySessionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivitySessionPersistenceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "activity_session_test.db"
    private lateinit var db: ReminderDatabase
    private val dao get() = db.reminderDao()
    private val now = ActivitySessionTime(10_000, 2_000, 1)
    private val later = ActivitySessionTime(15_000, 7_000, 1)

    @Before fun open() {
        context.deleteDatabase(name)
        db = Room.databaseBuilder(context, ReminderDatabase::class.java, name).build()
    }

    @After fun close() {
        db.close()
        context.deleteDatabase(name)
    }

    private suspend fun seed(id: String, templateId: String? = null): ReminderOccurrence {
        val occurrence = ReminderOccurrence(
            id = id, title = "Synthetic task", date = "2026-12-01", time = "13:00",
            templateId = templateId, subTasksRaw = "Keep progress", snoozedUntilMs = 80_000
        )
        dao.insertOccurrence(occurrence)
        return occurrence
    }

    private fun ActivitySession.token() = ActivitySessionToken(id, revision)

    private suspend fun start(id: String, duration: Long? = 5_000): ActivitySession =
        (dao.startActivitySession(id, duration, now) as StartActivitySessionResult.Started).session

    @Test fun timedSessionSurvivesReopenAndExpiryHoldsSlotWithoutCompletingTask() = runBlocking {
        val occurrence = seed("first")
        seed("second")
        val session = start(occurrence.id)
        assertEquals(5_000L, session.estimatedDurationMs)
        assertEquals(15_000L, session.checkDeadlineEpochMs)
        assertEquals(7_000L, session.checkDeadlineElapsedMs)
        assertEquals(1, session.checkDeadlineBootCount)
        db.close()
        db = Room.databaseBuilder(context, ReminderDatabase::class.java, name).build()
        assertEquals(session, dao.observeActiveSession().first())
        assertEquals(ChangeActivitySessionResult.InvalidTransition, dao.markActivitySessionCheckDue(session.token(), now))
        val due = (dao.markActivitySessionCheckDue(session.token(), later) as ChangeActivitySessionResult.Changed).session
        assertEquals(ActivitySessionState.CHECK_DUE, due.state)
        assertEquals(StartActivitySessionResult.Conflict(due), dao.startActivitySession("second", null, later))
        assertEquals(occurrence, dao.getOccurrenceById(occurrence.id))
    }

    @Test fun snoozeAndMovePreserveRecurringSlotsAndActivityOwnership() = runBlocking {
        val daily = Reminder(id = "daily", title = "Daily", date = "2024-03-09", time = "23:30", recurrenceType = "DAILY")
        dao.insertReminder(daily)
        val occurrence = seed("daily-occ", daily.id).copy(
            date = daily.date, time = daily.time, nominalRecurrenceDate = daily.date, snoozedUntilMs = null
        )
        dao.updateOccurrence(occurrence)
        val session = start(occurrence.id)
        val zone = java.time.ZoneId.of("America/New_York")
        val startMs = java.time.LocalDateTime.parse("2024-03-09T23:30").atZone(zone).toInstant().toEpochMilli()
        val firstDeadline = startMs + 2 * 3_600_000L
        dao.snoozeOccurrenceNotification(occurrence.id, firstDeadline, startMs)
        val deadline = java.time.LocalDateTime.parse("2024-03-10T12:00").atZone(zone).toInstant().toEpochMilli()
        assertEquals(occurrence.copy(snoozedUntilMs = deadline, snoozeCount = 2),
            dao.snoozeOccurrenceNotification(occurrence.id, deadline, startMs))
        assertEquals(session, dao.getActiveSession())
        val due = (dao.markActivitySessionCheckDue(session.token(), later) as ChangeActivitySessionResult.Changed).session
        val moved = dao.rescheduleOccurrence(occurrence.id, java.time.LocalDate.parse("2024-03-14"), java.time.LocalTime.NOON)!!
        assertEquals("2024-03-14", moved.date)
        assertEquals("2024-03-09", moved.nominalRecurrenceDate)
        assertEquals(occurrence.subTasksRaw, moved.subTasksRaw)
        assertNull(moved.snoozedUntilMs)
        assertEquals(due, dao.getActiveSession())
        dao.snoozeOccurrenceNotification(occurrence.id, deadline, startMs)
        val next = (dao.completeOccurrenceTransaction(occurrence.id, startMs) as OccurrenceCompletion.Applied).successor!!
        assertEquals("2024-03-10", next.date)
        assertEquals(next.date, next.nominalRecurrenceDate)
        assertEquals("23:30", next.time)
        assertNull(dao.getOccurrenceById(occurrence.id)!!.snoozedUntilMs)
        assertNull(dao.getActiveSession())
        assertEquals(OccurrenceCompletion.Terminal, dao.completeOccurrenceTransaction(occurrence.id, startMs))
        assertEquals(listOf(next), dao.getOccurrencesForTemplate(daily.id).filter { it.isPending() })
    }

    @Test fun weeklyMoveAndDeliveredSnoozeKeepTheOriginalWeekday() = runBlocking {
        val weekly = Reminder(id = "weekly", title = "Weekly", date = "2024-01-01", time = "09:00",
            recurrenceType = "WEEKLY", recurrenceDaysOfWeek = "MONDAY")
        dao.insertReminder(weekly)
        val id = "weekly-occ"
        dao.insertOccurrence(ReminderOccurrence(id = id, templateId = weekly.id, title = weekly.title,
            date = weekly.date, time = weekly.time, nominalRecurrenceDate = weekly.date))
        dao.rescheduleOccurrence(id, java.time.LocalDate.parse("2024-01-04"), java.time.LocalTime.NOON)
        dao.snoozeOccurrenceNotification(id, 2000, 1000)
        dao.snoozeOccurrenceNotification(id, 3000, 1000)
        assertEquals(3000L, dao.getOccurrenceById(id)!!.snoozedUntilMs)
        assertEquals("2024-01-04", dao.getOccurrenceById(id)!!.date)
        assertEquals("2024-01-08", (dao.completeOccurrenceTransaction(id, 4000) as OccurrenceCompletion.Applied).successor!!.date)
    }

    @Test fun monthEndSuccessorAndExplicitSeriesEditPreserveTheOwningRow() = runBlocking {
        val monthly = Reminder(id = "monthly", title = "Monthly", date = "2024-01-31", time = "09:00", recurrenceType = "MONTHLY")
        dao.insertReminder(monthly)
        val occurrence = seed("monthly-occ", monthly.id).copy(
            date = monthly.date, time = monthly.time, nominalRecurrenceDate = monthly.date
        )
        dao.updateOccurrence(occurrence)
        val session = start(occurrence.id, null)
        val moved = dao.rescheduleOccurrence(occurrence.id, java.time.LocalDate.parse("2024-03-05"), java.time.LocalTime.NOON)!!
        assertEquals(moved, dao.updateReminderTransaction(monthly.copy(title = moved.title)))
        assertEquals(session, dao.getActiveSession())
        val next = (dao.completeOccurrenceTransaction(occurrence.id, now.epochMs) as OccurrenceCompletion.Applied).successor!!
        assertEquals("2024-02-29", next.date)
        assertEquals("2024-03-05", dao.getOccurrenceById(occurrence.id)!!.date)
        val nextSession = start(next.id, null)
        val edited = dao.updateReminderTransaction(monthly.copy(date = "2024-04-15"), java.time.LocalDate.parse("2024-04-01"))!!
        assertEquals(next.id, edited.id)
        assertEquals("2024-04-15", edited.nominalRecurrenceDate)
        assertEquals(nextSession, dao.getActiveSession())
        Unit
    }

    @Test fun sameOccurrenceConcurrentStartsReuseTiming() = runBlocking {
        seed("first")
        val results = (1..8).map {
            async(Dispatchers.Default) { dao.startActivitySession("first", it * 1_000L, now) }
        }.awaitAll()
        val active = dao.getActiveSession()!!
        assertEquals(1, results.count { it == StartActivitySessionResult.Started(active) })
        assertEquals(7, results.count { it == StartActivitySessionResult.AlreadyActive(active) })
        assertEquals(active, dao.getActivitySession(active.id))
    }

    @Test fun differentConcurrentStartsConflictAndDatabaseRejectsSecondSlot() = runBlocking {
        seed("first")
        seed("second")
        val results = listOf("first", "second").map {
            async(Dispatchers.Default) { dao.startActivitySession(it, null, now) }
        }.awaitAll()
        val active = dao.getActiveSession()!!
        assertEquals(1, results.count { it == StartActivitySessionResult.Started(active) })
        assertEquals(1, results.count { it == StartActivitySessionResult.Conflict(active) })
        assertNull(active.checkDeadlineEpochMs)
        assertNull(active.estimatedDurationMs)
        try {
            dao.insertActivitySession(active.copy(id = "another"))
            fail("The active-slot index accepted a duplicate")
        } catch (_: SQLiteConstraintException) {
            assertEquals(active, dao.getActiveSession())
        }
    }

    @Test fun continueAndExtendInvalidateOldActionsAndDeferLeavesTaskPending() = runBlocking {
        val occurrence = seed("first")
        val session = start(occurrence.id)
        val due = (dao.markActivitySessionCheckDue(session.token(), later) as ChangeActivitySessionResult.Changed).session
        val continued = (dao.continueActivitySession(due.token()) as ChangeActivitySessionResult.Changed).session
        assertEquals(ActivitySessionState.WORKING, continued.state)
        assertNull(continued.remainingMs(later))
        assertNull(continued.checkDeadlineElapsedMs)
        assertNull(continued.checkDeadlineBootCount)
        assertEquals(ChangeActivitySessionResult.Stale, dao.extendActivitySession(due.token(), 5_000, later))
        assertEquals(ChangeActivitySessionResult.InvalidTransition, dao.extendActivitySession(continued.token(), 0, later))
        val extended = (dao.extendActivitySession(continued.token(), 5_000, later) as ChangeActivitySessionResult.Changed).session
        assertEquals(20_000L, extended.checkDeadlineEpochMs)
        val ended = (dao.stopActivitySession(extended.token(), later, defer = true) as ChangeActivitySessionResult.Changed).session
        assertEquals(ActivitySessionOutcome.DEFERRED, ended.outcome)
        assertEquals(ChangeActivitySessionResult.AlreadyEnded(ended), dao.stopActivitySession(extended.token(), later))
        assertNull(dao.getActiveSession())
        assertEquals(occurrence, dao.getOccurrenceById(occurrence.id))
    }

    @Test fun replacementRollsBackIfInsertFailsAndLeavesOldTaskPendingOnSuccess() = runBlocking {
        val original = seed("first")
        seed("second")
        val active = start(original.id)
        assertEquals(StartActivitySessionResult.IneligibleOccurrence, dao.startActivitySession("missing", null, later, active.token()))
        assertEquals(StartActivitySessionResult.StaleReplacement,
            dao.startActivitySession("second", null, later, active.token().copy(revision = 99)))
        db.openHelper.writableDatabase.execSQL("""
            CREATE TRIGGER fail_replacement BEFORE INSERT ON activity_sessions
            WHEN NEW.occurrenceId = 'second' BEGIN SELECT RAISE(ABORT, 'fixture failure'); END
        """.trimIndent())
        try {
            dao.startActivitySession("second", null, later, active.token())
            fail("Replacement unexpectedly succeeded")
        } catch (_: SQLiteConstraintException) {
            assertEquals(active, dao.getActiveSession())
            assertEquals(active, dao.getActivitySession(active.id))
        }
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_replacement")
        val replacement = dao.startActivitySession("second", null, later, active.token()) as StartActivitySessionResult.Started
        assertEquals(replacement.session, dao.getActiveSession())
        assertEquals(ActivitySessionOutcome.STOPPED, dao.getActivitySession(active.id)?.outcome)
        assertEquals(original, dao.getOccurrenceById(original.id))
    }

    @Test fun completionEndsExactSessionAndKeepsRecurrenceAndChecklistBehavior() = runBlocking {
        val template = Reminder(id = "series", title = "Synthetic", date = "2026-12-01", time = "13:00",
            recurrenceType = Reminder.RECURRENCE_DAILY, subTasksRaw = "Keep progress")
        dao.insertReminder(template)
        val occurrence = seed("first", template.id)
        val session = start(occurrence.id)
        dao.updateReminderTransaction(template.copy(time = "14:00"))
        assertEquals(session, dao.getActiveSession())
        val scheduled = dao.getOccurrenceById(occurrence.id)!!
        val next = (dao.completeOccurrenceTransaction(occurrence.id, later.epochMs) as OccurrenceCompletion.Applied).successor!!
        assertEquals(java.time.LocalDate.parse(scheduled.date).plusDays(1).toString(), next.date)
        assertEquals(template.id, next.templateId)
        assertEquals(scheduled.subTasksRaw, dao.getOccurrenceById(occurrence.id)?.subTasksRaw)
        assertEquals(ActivitySessionOutcome.COMPLETED, dao.getActivitySession(session.id)?.outcome)
        assertEquals(StartActivitySessionResult.IneligibleOccurrence, dao.startActivitySession(occurrence.id, null, later))
        assertNull(dao.getActiveSession())
    }

    @Test fun deletionAndDeactivationReleaseSlotButRetainMinimalHistory() = runBlocking {
        val template = Reminder(id = "one", title = "Synthetic", date = "2026-12-01", time = "13:00")
        dao.insertReminder(template)
        val occurrence = seed("first", template.id)
        val first = start(occurrence.id)
        dao.updateReminderTransaction(template.copy(isActive = false))
        assertNull(dao.getActiveSession())
        assertEquals(ActivitySessionOutcome.INVALIDATED, dao.getActivitySession(first.id)?.outcome)
        assertEquals(StartActivitySessionResult.IneligibleOccurrence, dao.startActivitySession(occurrence.id, null, later))
        dao.update(template)
        val second = start(occurrence.id)
        dao.deleteTemplateTransaction(template.id)
        assertNull(dao.getActiveSession())
        assertNull(dao.getOccurrenceById(occurrence.id))
        val history = dao.getActivitySession(second.id)!!
        assertEquals(ActivitySessionOutcome.INVALIDATED, history.outcome)
        assertEquals(occurrence.id, history.occurrenceId)
        val third = start(seed("direct-delete").id)
        dao.deleteOccurrence(dao.getOccurrenceById(third.occurrenceId)!!)
        assertNull(dao.getActiveSession())
        assertEquals(ActivitySessionOutcome.INVALIDATED, dao.getActivitySession(third.id)?.outcome)
    }
}
