package com.brixavier.tskr.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.bloc.ActivityLifecycle
import com.brixavier.tskr.model.*
import com.brixavier.tskr.widget.confirmWidgetOccurrenceCompletion
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OccurrenceCompletionHostTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(), ReminderDatabase::class.java
    ).allowMainThreadQueries().build()
    private val dao = db.reminderDao()
    private val now = Instant.parse("2026-12-30T12:00:00Z").toEpochMilli()
    private val task = Reminder(id = "series", title = "Run", date = "2026-12-01", time = "06:00")
    private val row = ReminderOccurrence(
        id = "target", templateId = task.id, title = task.title, date = "2026-12-20", time = "09:00"
    )
    private val daily = task.copy(recurrenceType = Reminder.RECURRENCE_DAILY)

    @After fun close() = db.close()

    @Test fun oneTimeSuccessHasNoSuccessorAndOnlyCompletionCanRestore() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        assertNull(dao.restoreOccurrenceTransaction(row.id))
        assertEquals(OccurrenceCompletion.Applied(row.id, null), dao.completeOccurrenceTransaction(row.id, now))
        assertFalse(dao.getReminderById(task.id)!!.isActive)
        assertEquals(OccurrenceCompletion.Terminal, dao.completeOccurrenceTransaction(row.id, now + 1))
        assertEquals(now, dao.getOccurrenceById(row.id)!!.completedAtMs)
        assertNull(dao.getOccurrenceById(row.id)!!.skippedAtMs)
        assertNull(dao.restoreOccurrenceTransaction(task.id))
        assertEquals(row, dao.restoreOccurrenceTransaction(row.id))
        assertTrue(dao.getReminderById(task.id)!!.isActive)
        assertNull(dao.restoreOccurrenceTransaction(row.id))
    }

    @Test fun lateCompletionPreservesAnchorPlanChecklistAlertsAndSingleSuccessor() = runBlocking {
        val plan = Plan(id = "p", name = "Fitness", icon = "rocket")
        dao.insertPlan(plan)
        val series = daily.copy(planId = plan.id, subTasksRaw = "[x] Shoes", notify7Days = true,
            notify24Hours = true, notifyDueNow = false, priority = Reminder.PRIORITY_IMPORTANT)
        dao.createReminderWithOccurrence(series, row.copy(
            nominalRecurrenceDate = "2026-12-02", snoozedUntilMs = now + 1000, planId = plan.id
        ))
        val result = dao.completeOccurrenceTransaction(row.id, now) as OccurrenceCompletion.Applied
        val next = requireNotNull(result.successor)
        assertEquals(row.id, result.occurrenceId)
        assertEquals("2026-12-03", next.date)
        assertEquals(next.date, next.nominalRecurrenceDate)
        assertNull(next.skippedAtMs)
        assertEquals(series.time, next.time)
        assertEquals(series.priority, next.priority)
        assertEquals(plan.id, next.planId)
        assertEquals("[ ] Shoes", next.subTasksRaw)
        assertTrue(next.notify7Days && next.notify24Hours && !next.notifyDueNow)
        assertNull(dao.getOccurrenceById(row.id)!!.snoozedUntilMs)
        assertEquals(OccurrenceCompletion.Terminal, dao.completeOccurrenceTransaction(row.id, now))
        assertEquals(next, dao.restoreOccurrenceTransaction(row.id))
        assertTrue(dao.getOccurrenceById(row.id)!!.isCompleted())
        assertEquals(listOf(next), dao.getOccurrencesForTemplate(task.id).filter { it.isPending() })
    }

    @Test fun legacyCutoffAndScheduledDateRemainFallbackAnchors() = runBlocking {
        dao.createReminderWithOccurrence(daily, row.copy(legacyRecurrenceCutoff = "2026-12-05"))
        val applied = dao.completeOccurrenceTransaction(row.id, now) as OccurrenceCompletion.Applied
        assertEquals("2026-12-06", applied.successor!!.date)
        val moved = requireNotNull(applied.successor).copy(nominalRecurrenceDate = null, date = row.date)
        dao.updateOccurrence(moved)
        val next = dao.completeOccurrenceTransaction(moved.id, now) as OccurrenceCompletion.Applied
        assertEquals("2026-12-21", next.successor?.date)
    }

    @Test fun skippedMissingAndTemplateActionsCannotRedirectOrEndAnotherSession() = runBlocking {
        dao.createReminderWithOccurrence(daily, row)
        val skipped = row.copy(id = "old", status = ReminderOccurrence.STATUS_SKIPPED)
        dao.insertOccurrence(skipped)
        val active = (dao.startActivitySession(row.id, null, ActivitySessionTime(now, 100, 1))
            as StartActivitySessionResult.Started).session
        for (id in listOf(task.id, "deleted", skipped.id)) {
            val expected = if (id == skipped.id) OccurrenceCompletion.Terminal else OccurrenceCompletion.Missing
            assertEquals(expected, dao.completeOccurrenceTransaction(id, now))
            assertFalse(confirmWidgetOccurrenceCompletion(db, id))
            assertNull(dao.restoreOccurrenceTransaction(id))
        }
        assertEquals(skipped, dao.getOccurrenceById(skipped.id))
        assertEquals(row, dao.getOccurrenceById(row.id))
        assertEquals(active, dao.observeActiveSession().first())
    }

    @Test fun competingActivityWidgetAndDirectCommandsGrantOnlyOneCredit() = runBlocking {
        dao.createReminderWithOccurrence(daily, row)
        var activityCredits = 0
        val lifecycle = ActivityLifecycle(dao, { ActivitySessionTime(now, 100, 1) }) { _, _ -> activityCredits++ }
        val session = (lifecycle.start(row.id, null).getOrThrow() as StartActivitySessionResult.Started).session
        val results = listOf(
            async(Dispatchers.IO) { confirmWidgetOccurrenceCompletion(db, row.id) },
            async(Dispatchers.IO) { dao.completeOccurrenceTransaction(row.id, now) is OccurrenceCompletion.Applied },
            async(Dispatchers.IO) { lifecycle.complete(ActivitySessionToken(session.id, session.revision)).getOrThrow() is ChangeActivitySessionResult.Changed }
        ).awaitAll()
        assertEquals(1, results.count { it })
        assertEquals(if (results.last()) 1 else 0, activityCredits)
        assertEquals(ActivitySessionOutcome.COMPLETED, dao.getActivitySession(session.id)?.outcome)
        assertEquals(1, dao.getOccurrencesForTemplate(task.id).count { it.isPending() })
        assertTrue(dao.getOccurrenceById(row.id)!!.isCompleted())
    }

    @Test fun conflictingSeriesRejectsActivityWithoutCreditOrMutation() = runBlocking {
        dao.createReminderWithOccurrence(daily, row)
        val lifecycle = ActivityLifecycle(dao, { ActivitySessionTime(now, 100, 1) }) { _, _ -> fail("credit") }
        val session = (lifecycle.start(row.id, null).getOrThrow() as StartActivitySessionResult.Started).session
        dao.insertOccurrence(row.copy(id = "conflict"))
        assertEquals(OccurrenceCompletion.Conflict, dao.completeOccurrenceTransaction(row.id, now))
        assertEquals(ChangeActivitySessionResult.InvalidTransition, lifecycle.complete(ActivitySessionToken(session.id, session.revision)).getOrThrow())
        assertEquals(session, dao.observeActiveSession().first())
        assertEquals(row, dao.getOccurrenceById(row.id))
    }

    @Test fun invalidAnchorAndFailedInsertLeaveOriginalPending() = runBlocking {
        dao.createReminderWithOccurrence(daily, row.copy(nominalRecurrenceDate = "invalid"))
        assertEquals(OccurrenceCompletion.Conflict, dao.completeOccurrenceTransaction(row.id, now))
        assertTrue(dao.getOccurrenceById(row.id)!!.isPending())
        dao.updateOccurrence(row)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_next BEFORE INSERT ON reminder_occurrences BEGIN SELECT RAISE(ABORT, 'fixture'); END"
        )
        assertTrue(runCatching { dao.completeOccurrenceTransaction(row.id, now) }.isFailure)
        assertEquals(listOf(row), dao.getOccurrencesForTemplate(task.id))
    }
}
