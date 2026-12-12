package com.brixavier.tskr.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.bloc.PeriodSelection
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.model.*
import com.brixavier.tskr.scheduler.AlarmPurpose
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkPeriodEditorTransactionTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),
        ReminderDatabase::class.java).addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
    private val dao = db.reminderDao()
    private val clock = Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC)
    private val editor = TaskEditor(db) { clock }
    private val day = LocalDate.of(2027, 1, 5)
    private val base = Reminder(title = "C-05 fixture", date = day.toString(), time = "10:00", notes = "Notes")
    private val dateOnly = PeriodSelection(WorkPeriod.DateOnly(day, day), WorkPeriodReminderConfig(endEnabled = false))

    @After fun close() = db.close()

    @Test fun invalidOrFailedPeriodCreationRollsBackBothRowsAndDuplicateSaveIsRejected() = runBlocking {
        val invalid = dateOnly.copy(reminders = WorkPeriodReminderConfig())
        assertTrue(editor.save(TaskEditorSave(base, null, false, invalid)) is WorkPeriodResult.Invalid)
        assertNull(dao.getReminderById(base.id))
        assertTrue(dao.getOccurrencesForTemplate(base.id).isEmpty())
        db.openHelper.writableDatabase.execSQL("""
            CREATE TRIGGER reject_editor_save BEFORE INSERT ON work_periods
            BEGIN SELECT RAISE(ABORT, 'synthetic'); END
        """.trimIndent())
        assertTrue(editor.save(TaskEditorSave(base, null, false, dateOnly)) is WorkPeriodResult.PersistenceFailure)
        assertNull(dao.getReminderById(base.id))
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_editor_save")
        assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(base, null, false, dateOnly)))
        assertEquals(WorkPeriodResult.Conflict, editor.save(TaskEditorSave(base, null, false, dateOnly)))
        assertEquals(dateOnly.range, db.workPeriodDao().get(dao.getOccurrencesForTemplate(base.id).single().id))
    }

    @Test fun conversionRetainsExactOccurrenceAndSessionAndChecksStaleEdits() = runBlocking {
        val plan = Plan(name = "Synthetic Plan")
        dao.insertPlan(plan)
        val task = base.copy(planId = plan.id, subTasksRaw = "Step")
        assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(task, null, false, null)))
        val row = dao.getOccurrencesForTemplate(task.id).single()
        dao.updateOccurrenceChecklist(row.id, "[x] Step")
        val time = ActivitySessionTime(clock.millis(), 1_000, 1)
        val session = (dao.startActivitySession(row.id, 5_000, time) as StartActivitySessionResult.Started).session
        val original = checkNotNull(editor.target(row.id))
        val content = task.copy(title = "Converted", subTasksRaw = "[x] Step")
        val convert = TaskEditorSave(content, original, true, dateOnly)
        assertEquals(WorkPeriodResult.Conflict, editor.save(convert))
        assertNull(db.workPeriodDao().get(row.id))
        assertEquals(WorkPeriodResult.Success, editor.save(convert.copy(confirmConversion = true)))
        assertEquals(WorkPeriodResult.Conflict, editor.save(convert.copy(confirmConversion = true)))
        assertEquals(session, dao.getActiveSession())
        val saved = checkNotNull(editor.target(row.id))
        assertEquals("[x] Step", saved.occurrence.subTasksRaw)
        assertEquals(plan.id, saved.occurrence.planId)
        assertEquals("Notes", saved.template.notes)
        assertEquals("Converted", saved.occurrence.title)
        val reverse = TaskEditorSave(content.copy(date = "", time = ""), saved, true, null, true)
        assertEquals(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_POINT_SCHEDULE), editor.save(reverse))
        assertEquals(WorkPeriodResult.Success,
            editor.save(reverse.copy(task = content.copy(date = day.plusDays(2).toString(), time = "08:00"))))
        assertEquals(session, dao.getActiveSession())
        assertNull(db.workPeriodDao().get(row.id))
        assertEquals("08:00", dao.getOccurrenceById(row.id)?.time)
    }

    @Test fun planMembershipChangesLeaveTheAlarmLedgerAndActivitySessionIntact() = runBlocking {
        val first = Plan(name = "First")
        val second = Plan(name = "Second")
        dao.insertPlan(first)
        dao.insertPlan(second)
        val task = base.copy(subTasksRaw = "First step|Another step")
        val config = dateOnly.copy(reminders = WorkPeriodReminderConfig(endTime = LocalTime.NOON))
        assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(task, null, false, config)))
        val original = dao.getOccurrencesForTemplate(task.id).single()
        dao.updateOccurrenceChecklist(original.id, "[x] First step|[ ] Another step")
        val session = (dao.startActivitySession(original.id, 5_000, ActivitySessionTime(clock.millis(), 1_000, 1))
            as StartActivitySessionResult.Started).session
        val kind = AlarmPurpose.WORK_PERIOD_END.name
        db.alarmDao().snoozePeriod(kind, original.id, clock.millis() + 60_000)
        val alarm = checkNotNull(db.alarmDao().state(kind, original.id))
        val snapshot = checkNotNull(editor.target(original.id))

        assertTrue(dao.changeWorkPeriodPlan(original.id, null, first.id))
        assertFalse(dao.changeWorkPeriodPlan(original.id, null, second.id))
        assertTrue(dao.changeWorkPeriodPlan(original.id, first.id, second.id))
        assertEquals(0, dao.getConnectedTaskProgress(first.id).totalTasks)
        assertEquals(PlanProgress(second.id, 0, 1), dao.getConnectedTaskProgress(second.id))
        dao.deletePlanTransaction(second.id)
        assertFalse(dao.changeWorkPeriodPlan(original.id, null, second.id))
        assertEquals(snapshot, editor.target(original.id))
        assertEquals(alarm, db.alarmDao().state(kind, original.id))
        assertEquals(session, dao.getActiveSession())

        assertTrue(dao.changeWorkPeriodPlan(original.id, null, first.id))
        assertTrue(dao.changeWorkPeriodPlan(original.id, first.id, null))
        assertEquals(snapshot, editor.target(original.id))
        assertTrue(dao.changeWorkPeriodPlan(original.id, null, first.id))
        dao.completeOccurrenceTransaction(original.id, clock.millis())
        assertNull(dao.getActiveSession())
        assertEquals(PlanProgress(first.id, 1, 1), dao.getConnectedTaskProgress(first.id))
        assertFalse(dao.changeWorkPeriodPlan(original.id, first.id, null))
        assertEquals(config.range, db.workPeriodDao().get(original.id))
        assertEquals(original.id, dao.restoreOccurrenceTransaction(original.id)?.id)
        assertEquals(PlanProgress(first.id, 0, 1), dao.getConnectedTaskProgress(first.id))
        dao.deleteTemplateTransaction(task.id)
        assertFalse(dao.changeWorkPeriodPlan(original.id, first.id, null))
        assertNull(db.workPeriodDao().get(original.id))
    }

    @Test fun unchangedSavePreservesAcknowledgementAndCompletionRetainsHistory() = runBlocking {
        val config = dateOnly.copy(reminders = WorkPeriodReminderConfig(endTime = LocalTime.NOON))
        assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(base, null, false, config)))
        val occurrence = dao.getOccurrencesForTemplate(base.id).single()
        val end = AlarmPurpose.WORK_PERIOD_END
        val alarm = checkNotNull(db.alarmDao().state(end.name, occurrence.id))
        db.alarmDao().claim(end.name, occurrence.id, alarm.generation, end.bit)
        db.alarmDao().published(end.name, occurrence.id, alarm.generation, end.bit)
        val original = checkNotNull(editor.target(occurrence.id))
        assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(base, original, true, config)))
        val after = checkNotNull(db.alarmDao().state(end.name, occurrence.id))
        assertEquals(alarm.generation, after.generation)
        assertEquals(end.bit, after.published)
        dao.completeOccurrenceTransaction(occurrence.id, clock.millis())
        assertEquals(config.range, db.workPeriodDao().get(occurrence.id))
        assertTrue(dao.getOccurrenceById(occurrence.id)!!.isCompleted())
    }
}
