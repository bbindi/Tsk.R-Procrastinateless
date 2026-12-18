package com.brixavier.tskr.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.bloc.FirstTaskSchedule
import com.brixavier.tskr.bloc.QuickCaptureRequest
import com.brixavier.tskr.bloc.QuickCaptureResult
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.QuickSchedule
import com.brixavier.tskr.model.WorkPeriodIssue
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.scheduler.AlarmDelivery
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import java.time.Clock
import java.time.ZonedDateTime
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickCapturePersistenceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun captureIsDurableAndSameRequestCannotCreateTwice() = runBlocking<Unit> {
        val name = "quick-capture-" + UUID.randomUUID()
        val request = QuickCaptureRequest("Review \u2014 r\u00e9union \u4f1a\u8bae")
        var room = open(name)
        try {
            val editor = TaskEditor(room)
            assertEquals(QuickCaptureResult.InvalidTitle, editor.capture(QuickCaptureRequest("")))
            assertEquals(QuickCaptureResult.InvalidTitle, editor.capture(QuickCaptureRequest(" \t ")))
            val attempts = listOf(async { editor.capture(request) }, async { editor.capture(request) }).map { it.await() }
            val created = attempts.filterIsInstance<QuickCaptureResult.Created>().single()
            assertTrue(QuickCaptureResult.Conflict in attempts)
            val independent = editor.capture(QuickCaptureRequest(request.title)) as QuickCaptureResult.Created
            assertNotEquals(created.taskId, independent.taskId)
            room.close()
            room = open(name)
            val dao = room.reminderDao()
            val task = checkNotNull(dao.getReminderById(created.taskId))
            val occurrence = checkNotNull(dao.getOccurrenceById(created.occurrenceId))
            assertEquals(request.title, task.title)
            assertEquals(created.taskId, occurrence.templateId)
            assertNull(task.date)
            assertNull(task.time)
            assertNull(occurrence.date)
            assertNull(occurrence.time)
            assertNotNull(task.createdAtMs)
            assertTrue(occurrence.isPending())
            assertFalse(task.isRecurring())
            assertFalse(occurrence.notifyDueNow || occurrence.notify7Days || occurrence.notify24Hours)
            assertNull(room.workPeriodDao().get(occurrence.id))
            assertNull(dao.getActiveSession())
            assertEquals(2, dao.observePendingUnscheduledTasks().first().size)
            assertTrue(dao.getPendingOccurrences().isEmpty())
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun reviewedCaptureRechecksCommitPermissionBeforeWriting() = runBlocking<Unit> {
        val room = open()
        try {
            val editor = TaskEditor(room)
            val dao = room.reminderDao()
            val request = QuickCaptureRequest("E-03 guarded review")
            assertEquals(QuickCaptureResult.Conflict, editor.capture(request) { false })
            assertNull(dao.getReminderById(request.taskId))
            assertTrue(dao.getOccurrencesForTemplate(request.taskId).isEmpty())
            assertTrue(dao.observePendingUnscheduledTasks().first().isEmpty())

            val attempts = listOf(
                async { editor.capture(request) { true } },
                async { editor.capture(request) { true } }
            ).map { it.await() }
            val created = attempts.filterIsInstance<QuickCaptureResult.Created>().single()
            assertTrue(QuickCaptureResult.Conflict in attempts)
            assertEquals(created.occurrenceId, dao.getOccurrencesForTemplate(request.taskId).single().id)
            assertEquals(request.taskId, dao.observePendingUnscheduledTasks().first().single().taskId)
            assertNull(room.alarmDao().state("template", request.taskId))
            assertNull(room.alarmDao().state("occurrence", created.occurrenceId))
        } finally {
            room.close()
        }
    }

    @Test fun confirmationRevokedAfterInsertRollsBackBothRecords() = runBlocking<Unit> {
        val room = open()
        try {
            val request = QuickCaptureRequest("E-04 lock transition")
            var checks = 0
            val denied = TaskEditor(room).capture(request) { ++checks == 1 }
            assertEquals(QuickCaptureResult.Conflict, denied)
            assertEquals(2, checks)
            assertNull(room.reminderDao().getReminderById(request.taskId))
            assertTrue(room.reminderDao().getOccurrencesForTemplate(request.taskId).isEmpty())
            assertTrue(room.reminderDao().observePendingUnscheduledTasks().first().isEmpty())
        } finally {
            room.close()
        }
    }

    @Test fun firstSchedulePreservesIdentityAndOnlyCreatesTheSelectedPlatformAlarm() = runBlocking<Unit> {
        val room = open()
        val editor = TaskEditor(room)
        val dao = room.reminderDao()
        val scheduler = ReminderScheduler(context, room)
        val created = editor.capture(QuickCaptureRequest("Schedule later")) as QuickCaptureResult.Created
        val id = created.occurrenceId
        try {
            val plan = Plan(name = "Linked plan")
            dao.insertPlan(plan)
            dao.assignTaskToPlanTransaction(created.taskId, plan.id)
            val editTarget = checkNotNull(editor.target(id))
            val changed = editTarget.template.copy(notes = "Preserve notes", priority = Reminder.PRIORITY_IMPORTANT)
            assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(changed, editTarget, true, null)))
            val checklist = "[x] Keep progress"
            dao.updateOccurrenceChecklist(id, checklist)
            val original = checkNotNull(dao.getReminderById(created.taskId))
            assertEquals(plan.id, dao.observePendingUnscheduledTasks().first().single().planId)
            assertNull(room.alarmDao().state("template", created.taskId))
            assertNull(room.alarmDao().state("occurrence", id))
            assertTrue(scheduler.drain(recover = true))
            assertTrue(AlarmPurpose.entries.take(4).all { pending(id, it) == null })
            val stale = AlarmDelivery(AlarmIdentity("occurrence", id, AlarmPurpose.DUE), "obsolete")
            assertFalse(scheduler.isCurrent(stale))
            val date = LocalDate.now().plusDays(10)
            val request = FirstTaskSchedule(id, date, LocalTime.NOON, notifyDueNow = true)
            assertEquals(WorkPeriodResult.Success, editor.firstSchedule(request))
            assertEquals(WorkPeriodResult.Conflict, editor.firstSchedule(request))
            val saved = dao.getOccurrencesForTemplate(created.taskId).single()
            assertEquals(id, saved.id)
            assertEquals(created.taskId, saved.templateId)
            assertEquals(date.toString(), saved.date)
            assertEquals("12:00", saved.time)
            assertEquals(plan.id, saved.planId)
            assertEquals(checklist, saved.subTasksRaw)
            assertEquals(Reminder.PRIORITY_IMPORTANT, saved.priority)
            assertEquals("Preserve notes", dao.getReminderById(created.taskId)?.notes)
            assertEquals(original.createdAtMs, dao.getReminderById(created.taskId)?.createdAtMs)
            assertTrue(dao.observePendingUnscheduledTasks().first().isEmpty())
            assertTrue(scheduler.drain())
            assertNotNull(pending(id, AlarmPurpose.DUE))
            assertNull(pending(id, AlarmPurpose.ADVANCE_WEEK))
            assertNull(pending(id, AlarmPurpose.ADVANCE_DAY))
            assertNull(pending(id, AlarmPurpose.SNOOZE))
        } finally {
            dao.deleteTemplateTransaction(created.taskId)
            scheduler.drain()
            room.close()
        }
        assertNull(pending(id, AlarmPurpose.DUE))
    }

    @Test fun unscheduledLifecycleCountsOnlyOutstandingTasksAndRejectsPartialWrites() = runBlocking<Unit> {
        val room = open()
        try {
            val dao = room.reminderDao()
            val editor = TaskEditor(room)
            val created = editor.capture(QuickCaptureRequest("Original")) as QuickCaptureResult.Created
            val original = checkNotNull(editor.target(created.occurrenceId))
            val changed = original.template.copy(title = "Renamed", subTasksRaw = "[ ] Step")
            assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(changed, original, true, null)))
            assertEquals("Renamed", dao.observePendingUnscheduledTasks().first().single().title)
            val plan = Plan(name = "Inbox plan")
            dao.insertPlan(plan)
            dao.assignTaskToPlanTransaction(created.taskId, plan.id)
            assertEquals(0, dao.getConnectedTaskProgress(plan.id).completedTasks)
            assertThrowsDatabaseConstraint { dao.writeReminder(changed.copy(date = "2031-01-01")) }
            assertThrowsDatabaseConstraint { dao.writeOccurrence(original.occurrence.copy(time = "11:15")) }
            assertThrowsDatabaseConstraint { dao.writeOccurrence(original.occurrence.copy(date = " ", time = "11:15")) }
            assertTrue(editor.save(TaskEditorSave(changed.copy(date = "not-a-date", time = "12:00"),
                editor.target(created.occurrenceId), true, null)) is WorkPeriodResult.Invalid)
            assertNull(dao.snoozeOccurrenceNotification(created.occurrenceId, 2_000L, 1_000L))
            dao.completeOccurrenceTransaction(created.occurrenceId, 3_000L)
            assertEquals(1, dao.getConnectedTaskProgress(plan.id).completedTasks)
            assertEquals(3_000L, dao.getOccurrenceById(created.occurrenceId)?.completedAtMs)
            assertTrue(dao.observePendingUnscheduledTasks().first().isEmpty())
            assertNull(room.alarmDao().state("occurrence", created.occurrenceId))
            assertNull(room.alarmDao().state("template", created.taskId))
            val delete = editor.capture(QuickCaptureRequest("Delete")) as QuickCaptureResult.Created
            dao.deleteTemplateTransaction(delete.taskId)
            assertNull(dao.getOccurrenceById(delete.occurrenceId))
            assertNull(room.alarmDao().state("template", delete.taskId))
            assertNull(room.alarmDao().state("occurrence", delete.occurrenceId))
        } finally {
            room.close()
        }
    }

    @Test fun failedOccurrenceInsertRollsBackTheTemplate() = runBlocking<Unit> {
        val room = open()
        try {
            room.openHelper.writableDatabase.execSQL("""
                CREATE TRIGGER test_capture_failure BEFORE INSERT ON reminder_occurrences
                BEGIN SELECT RAISE(ABORT, 'Injected write failure'); END
            """.trimIndent())
            val request = QuickCaptureRequest("Try again",
                schedule = QuickSchedule(LocalDate.now().plusDays(1), LocalTime.NOON, notifyDueNow = true))
            assertTrue(TaskEditor(room).capture(request) is QuickCaptureResult.PersistenceFailure)
            assertNull(room.reminderDao().getReminderById(request.taskId))
            assertTrue(room.reminderDao().observePendingUnscheduledTasks().first().isEmpty())
        } finally {
            room.close()
        }
    }

    @Test fun scheduledCaptureValidatesAtCommitAndWritesTheCanonicalPairOnlyOnce() = runBlocking<Unit> {
        val room = open()
        try {
            val start = ZonedDateTime.parse("2026-12-13T12:00:00Z")
            var now = start
            val editor = TaskEditor(room) { Clock.fixed(now.toInstant(), now.zone) }
            val dao = room.reminderDao()
            val schedule = QuickSchedule(start.toLocalDate(), LocalTime.of(12, 1),
                notifyDueNow = true, selectedZone = start.zone, shortcutAnchor = start.toLocalDate())
            val request = QuickCaptureRequest("Confirmed", schedule = schedule)
            now = start.plusMinutes(1)
            assertEquals(QuickCaptureResult.InvalidSchedule, editor.capture(request))
            assertNull(dao.getReminderById(request.taskId))
            assertTrue(dao.getOccurrencesForTemplate(request.taskId).isEmpty())
            now = start
            val saved = editor.capture(request) as QuickCaptureResult.Created
            assertEquals(QuickCaptureResult.Conflict, editor.capture(request))
            val occurrence = dao.getOccurrencesForTemplate(saved.taskId).single()
            assertEquals(saved.occurrenceId, occurrence.id)
            assertEquals(start.toLocalDate().toString(), occurrence.date)
            assertEquals("12:01", occurrence.time)
            assertTrue(occurrence.notifyDueNow)
            assertFalse(occurrence.notify24Hours || occurrence.notify7Days)
            assertTrue(dao.observePendingUnscheduledTasks().first().isEmpty())
        } finally {
            room.close()
        }
    }

    @Test fun firstSchedulingRejectsExpiredCompletedAndDeletedSelections() = runBlocking<Unit> {
        val room = open()
        try {
            val now = ZonedDateTime.parse("2026-12-13T12:00:00Z")
            val editor = TaskEditor(room) { Clock.fixed(now.toInstant(), now.zone) }
            val dao = room.reminderDao()
            val task = editor.capture(QuickCaptureRequest("Still there")) as QuickCaptureResult.Created
            val request = FirstTaskSchedule(task.occurrenceId, now.toLocalDate(), LocalTime.NOON)
            assertEquals(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_POINT_SCHEDULE), editor.firstSchedule(request))
            assertNull(dao.getOccurrenceById(task.occurrenceId)?.date)
            assertNull(room.alarmDao().state("occurrence", task.occurrenceId))
            dao.completeOccurrenceTransaction(task.occurrenceId)
            val future = request.copy(selection = request.selection.copy(date = now.toLocalDate().plusDays(1)))
            assertEquals(WorkPeriodResult.Conflict, editor.firstSchedule(future))
            dao.deleteTemplateTransaction(task.taskId)
            assertEquals(WorkPeriodResult.MissingOccurrence, editor.firstSchedule(future))
        } finally {
            room.close()
        }
    }

    @Test fun anAdvanceStageExpiringAtCommitDoesNotWriteOrReplaceTheTask() = runBlocking<Unit> {
        val room = open()
        try {
            val now = ZonedDateTime.parse("2026-12-14T12:00:00Z")
            val editor = TaskEditor(room) { Clock.fixed(now.toInstant(), now.zone) }
            val dao = room.reminderDao()
            val selection = QuickSchedule(now.toLocalDate().plusDays(1), LocalTime.NOON,
                notify24Hours = true, notifyDueNow = true)
            val rejected = QuickCaptureRequest("Expired alert", schedule = selection)
            assertEquals(QuickCaptureResult.InvalidSchedule, editor.capture(rejected))
            assertNull(dao.getReminderById(rejected.taskId))
            val pending = editor.capture(QuickCaptureRequest("Preserved")) as QuickCaptureResult.Created
            assertEquals(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_POINT_SCHEDULE),
                editor.firstSchedule(FirstTaskSchedule(pending.occurrenceId, selection)))
            assertNull(dao.getOccurrenceById(pending.occurrenceId)?.date)
            assertNull(room.alarmDao().state("occurrence", pending.occurrenceId))

            assertEquals(WorkPeriodResult.Success,
                editor.firstSchedule(FirstTaskSchedule(pending.occurrenceId, selection.copy(notify24Hours = false))))
            val saved = dao.getOccurrencesForTemplate(pending.taskId).single()
            assertEquals(pending.occurrenceId, saved.id)
            assertTrue(saved.notifyDueNow)
            assertFalse(saved.notify24Hours)
        } finally {
            room.close()
        }
    }

    private fun open(name: String? = null): ReminderDatabase =
        (if (name == null) Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
        else Room.databaseBuilder(context, ReminderDatabase::class.java, name))
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()

    private fun pending(id: String, purpose: AlarmPurpose): PendingIntent? =
        PendingIntent.getBroadcast(context, 0, Intent(context, AlarmReceiver::class.java).apply {
            action = "com.brixavier.tskr.DELIVER_ALARM_V1"
            data = AlarmIdentity("occurrence", id, purpose).uri()
        }, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)

    private suspend fun assertThrowsDatabaseConstraint(write: suspend () -> Unit) {
        val failure = runCatching { write() }.exceptionOrNull()
        assertTrue("Expected SQLite constraint, got $failure", failure is SQLiteConstraintException)
    }
}
