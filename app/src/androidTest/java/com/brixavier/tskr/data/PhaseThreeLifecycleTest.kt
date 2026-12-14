package com.brixavier.tskr.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.bloc.ActivityLifecycle
import com.brixavier.tskr.bloc.FirstTaskSchedule
import com.brixavier.tskr.bloc.PeriodSelection
import com.brixavier.tskr.bloc.QuickCaptureRequest
import com.brixavier.tskr.bloc.QuickCaptureResult
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ActivitySessionToken
import com.brixavier.tskr.model.ChangeActivitySessionResult
import com.brixavier.tskr.model.CommitmentDistribution
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.StartActivitySessionResult
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import com.brixavier.tskr.model.WorkPeriodResult
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhaseThreeLifecycleTest {
    @Test fun capturedCommitmentKeepsItsIdentityThroughActivityModeAndReporting() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "p3-" + UUID.randomUUID()
        fun open() = Room.databaseBuilder(context, ReminderDatabase::class.java, name).build()
        val now = Instant.parse("2026-12-16T10:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)
        val due = LocalDate.parse("2026-12-16")
        val plan = Plan(name = "P3 original Plan")
        val movedPlan = Plan(name = "P3 destination Plan")
        var db = open()
        try {
            var dao = db.reminderDao()
            var editor = TaskEditor(db) { clock }
            val capture = editor.capture(QuickCaptureRequest("P3 canonical capture")) as QuickCaptureResult.Created
            val id = capture.occurrenceId
            val taskId = capture.taskId
            val raw = checkNotNull(editor.target(id))
            assertEquals(taskId, raw.occurrence.templateId)
            assertEquals(now.toEpochMilli(), raw.template.createdAtMs)
            assertNull(raw.occurrence.date)
            assertNull(raw.occurrence.time)
            assertNull(db.alarmDao().state("template", taskId))
            assertNull(db.alarmDao().state("occurrence", id))
            assertEquals(id, dao.observePendingUnscheduledTasks().first().single().occurrenceId)
            assertReport(db, now, completed = 0, scheduled = 0, loose = 1)

            dao.insertPlan(plan)
            dao.insertPlan(movedPlan)
            dao.assignTaskToPlanTransaction(taskId, plan.id)
            val target = checkNotNull(editor.target(id))
            assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(
                target.template.copy(notes = "Synthetic notes", subTasksRaw = "[x] Keep checklist"),
                target, true, null
            )))
            assertEquals(WorkPeriodResult.Success, editor.firstSchedule(FirstTaskSchedule(id, due, LocalTime.NOON)))
            val scheduled = dao.getOccurrencesForTemplate(taskId).single()
            assertEquals(id, scheduled.id)
            assertEquals(plan.id, scheduled.planId)
            assertFalse(scheduled.notifyDueNow || scheduled.notify24Hours || scheduled.notify7Days)
            assertTrue(dao.observePendingUnscheduledTasks().first().isEmpty())
            assertReport(db, now, completed = 0, scheduled = 1, loose = 0)

            val sessionTime = ActivitySessionTime(now.toEpochMilli(), 200L, 1)
            var lifecycle = ActivityLifecycle(dao, clock = { sessionTime }, onCompleted = { _, _ -> })
            val started = lifecycle.start(id, 3_600_000L).getOrThrow() as StartActivitySessionResult.Started
            assertEquals(id, started.session.occurrenceId)
            val snoozed = checkNotNull(dao.snoozeOccurrenceNotification(
                id, now.plusSeconds(900).toEpochMilli(), now.toEpochMilli()
            ))
            assertEquals(scheduled.date to scheduled.time, snoozed.date to snoozed.time)
            val rescheduled = checkNotNull(dao.rescheduleOccurrence(id, due.plusDays(1), LocalTime.of(11, 0)))
            assertEquals(id, rescheduled.id)
            assertNull(rescheduled.snoozedUntilMs)
            dao.assignTaskToPlanTransaction(taskId, movedPlan.id)
            val continued = lifecycle.continueActivity(started.session.token()).getOrThrow() as ChangeActivitySessionResult.Changed
            val extended = lifecycle.extend(continued.session.token(), 600_000L).getOrThrow() as ChangeActivitySessionResult.Changed
            assertEquals(started.session.id, extended.session.id)
            assertReport(db, now, completed = 0, scheduled = 1, loose = 0)

            db.close()
            db = open()
            dao = db.reminderDao()
            editor = TaskEditor(db) { clock }
            val reopened = checkNotNull(editor.target(id))
            assertEquals(taskId, reopened.template.id)
            assertEquals(movedPlan.id, reopened.occurrence.planId)
            assertEquals("Synthetic notes", reopened.template.notes)
            assertEquals("[x] Keep checklist", reopened.occurrence.subTasksRaw)
            assertEquals(now.toEpochMilli(), reopened.template.createdAtMs)
            assertEquals(extended.session, dao.getActiveSession())
            assertNull(reopened.occurrence.completedAtMs)
            assertReport(db, now, completed = 0, scheduled = 1, loose = 0)

            lifecycle = ActivityLifecycle(dao, clock = { sessionTime }, onCompleted = { _, _ -> })
            assertTrue(lifecycle.stop(extended.session.token()).getOrThrow() is ChangeActivitySessionResult.Changed)
            assertReport(db, now, completed = 0, scheduled = 1, loose = 0)
            val restarted = lifecycle.start(id, null).getOrThrow() as StartActivitySessionResult.Started
            assertTrue(lifecycle.complete(restarted.session.token()).getOrThrow() is ChangeActivitySessionResult.Changed)
            assertNull(dao.getActiveSession())
            assertEquals(1, dao.getConnectedTaskProgress(movedPlan.id).completedTasks)
            assertEquals(0, dao.getConnectedTaskProgress(plan.id).completedTasks)
            assertReport(db, now.plusSeconds(1), completed = 1, scheduled = 0, loose = 0)

            assertNotNull(dao.restoreOccurrenceTransaction(id))
            assertNull(dao.getOccurrenceById(id)?.completedAtMs)
            assertReport(db, now.plusSeconds(1), completed = 0, scheduled = 1, loose = 0)
            val restored = checkNotNull(editor.target(id))
            assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(
                restored.template, restored, true,
                PeriodSelection(WorkPeriod.DateOnly(due, due.plusDays(1)),
                    WorkPeriodReminderConfig(endEnabled = false)),
                confirmConversion = true
            )))
            val expired = Instant.parse("2026-12-18T12:00:00Z")
            assertReport(db, expired, completed = 0, scheduled = 1, loose = 0, overdue = 1)
            assertEquals(0, dao.getConnectedTaskProgress(movedPlan.id).completedTasks)
            dao.completeOccurrenceTransaction(id, expired.toEpochMilli())
            assertEquals(1, dao.getConnectedTaskProgress(movedPlan.id).completedTasks)
            dao.deleteTemplateTransaction(taskId)
            assertNull(dao.getReminderById(taskId))
            assertTrue(checkNotNull(dao.getOccurrenceById(id)).isCompleted())
            assertReport(db, expired.plusSeconds(1), completed = 1, scheduled = 0, loose = 0)
            dao.deleteOccurrence(checkNotNull(dao.getOccurrenceById(id)))
            assertReport(db, expired.plusSeconds(1), completed = 0, scheduled = 0, loose = 0)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
        Unit
    }

    private suspend fun assertReport(
        db: ReminderDatabase, cutoff: Instant, completed: Int, scheduled: Int, loose: Int, overdue: Int = 0
    ) {
        val clock = Clock.fixed(cutoff, ZoneOffset.UTC)
        val current = db.readPersonalInsights(InsightsPeriod.THIS_WEEK, clock)
        val review = db.readPersonalInsights(InsightsPeriod.PREVIOUS_WEEK, clock)
        assertEquals(completed, current.recordedCompletions.count)
        assertEquals(completed, current.advanced.activity.sumOf { it.count })
        assertEquals(0, review.recordedCompletions.count)
        assertEquals(current.outstanding, review.outstanding)
        assertEquals(scheduled + loose, current.outstanding.total)
        assertEquals(overdue, current.outstanding.overdue)
        assertEquals(CommitmentDistribution(scheduled, loose), current.advanced.distribution)
    }

    private fun ActivitySession.token() = ActivitySessionToken(id, revision)
}
