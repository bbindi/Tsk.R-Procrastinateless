package com.brixavier.tskr.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.StartActivitySessionResult
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.bloc.WorkPeriodLifecycle
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionToken
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.WorkPeriodEligibility
import com.brixavier.tskr.model.WorkPeriodIssue
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.model.WorkPeriodStatus
import java.time.Clock
import java.time.Instant
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkPeriodPersistenceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val databaseName = "c02_work_period_test.db"
    private lateinit var db: ReminderDatabase
    private val clock = Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC)
    private val day = LocalDate.of(2027, 11, 7)
    private val dateOnly = WorkPeriod.DateOnly(day, day.plusDays(2))
    private val timed = WorkPeriod.Timed(day.atTime(1, 30), day.plusDays(1).atStartOfDay())

    @Before fun open() {
        context.deleteDatabase(databaseName)
        db = openDatabase()
    }

    @After fun close() {
        db.close()
        context.deleteDatabase(databaseName)
    }

    @Test fun roundTripBothRangeKindsAcrossReopenAndReplaceOneInPlace() = runBlocking {
        val first = occurrence("date-only")
        val second = occurrence("timed")
        db.reminderDao().insertOccurrences(listOf(first, second))
        convertFixture(first.id, dateOnly)
        convertFixture(second.id, timed)
        db.close()
        db = openDatabase()

        val periods = db.workPeriodDao()
        assertEquals(dateOnly, periods.get(first.id))
        assertEquals(timed, periods.get(second.id))
        periods.change(first.id, dateOnly, timed, clock)
        assertEquals(timed, periods.get(first.id))
        assertEquals(timed, periods.get(second.id))

        assertEquals(WorkPeriodResult.Success, removeFixture(first.id, timed))
        assertEquals(WorkPeriodResult.Conflict, removeFixture(first.id, timed))
        assertNull(periods.get(first.id))
        assertEquals(first, db.reminderDao().getOccurrenceById(first.id))
        assertEquals(timed, periods.get(second.id))
    }

    @Test fun periodWritesPreserveAlarmAndSessionWhileOwnerUpsertsPreserveRange() = runBlocking {
        val row = occurrence("stable-owner")
        val reminders = db.reminderDao()
        val periods = db.workPeriodDao()
        reminders.insertOccurrence(row)
        val time = ActivitySessionTime(10_000, 1_000, 1)
        val session = (reminders.startActivitySession(row.id, 5_000, time) as StartActivitySessionResult.Started).session
        val occurrenceAlarm = db.alarmDao().state("occurrence", row.id)
        val checkAlarm = db.alarmDao().state("activity", session.id)
        assertNotNull(occurrenceAlarm)
        assertNotNull(checkAlarm)

        convertFixture(row.id, dateOnly)
        removeFixture(row.id, dateOnly)
        convertFixture(row.id, timed)
        val convertedAlarm = db.alarmDao().state("occurrence", row.id)
        assertNotEquals(occurrenceAlarm?.generation, convertedAlarm?.generation)
        assertEquals(row, reminders.getOccurrenceById(row.id))
        assertEquals(session, reminders.getActiveSession())
        assertEquals(convertedAlarm, db.alarmDao().state("occurrence", row.id))
        assertEquals(checkAlarm, db.alarmDao().state("activity", session.id))

        val renamed = row.copy(title = "Renamed")
        reminders.insertOccurrence(renamed)
        assertEquals(renamed, reminders.getOccurrenceById(row.id))
        assertEquals(timed, periods.get(row.id))
        assertEquals(convertedAlarm, db.alarmDao().state("occurrence", row.id))

        val changedTime = renamed.copy(time = "15:00")
        reminders.insertOccurrences(listOf(changedTime))
        assertEquals(changedTime, reminders.getOccurrenceById(row.id))
        assertEquals(timed, periods.get(row.id))
        assertNotEquals(occurrenceAlarm?.generation, db.alarmDao().state("occurrence", row.id)?.generation)
        assertEquals(checkAlarm, db.alarmDao().state("activity", session.id))

        reminders.completeOccurrenceTransaction(row.id, time.epochMs)
        assertTrue(checkNotNull(reminders.getOccurrenceById(row.id)).isCompleted())
        assertNull(reminders.getActiveSession())
        assertEquals(timed, periods.get(row.id))

        reminders.deleteOccurrence(checkNotNull(reminders.getOccurrenceById(row.id)))
        assertNull(periods.get(row.id))
    }

    @Test fun foreignKeyRejectsMissingOccurrence() = runBlocking {
        val periods = db.workPeriodDao()
        val failure = runCatching {
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO work_periods VALUES ('missing', 'DATE_ONLY', '2027-11-07', '2027-11-09')"
            )
        }.exceptionOrNull()
        assertTrue(failure is SQLiteConstraintException)
        assertNull(periods.get("missing"))
    }

    @Test fun exactOwnerAndRecurrenceGuardsPreserveTheWholeTask() = runBlocking {
        val dao = db.reminderDao()
        val periods = WorkPeriodLifecycle(db.workPeriodDao()) { clock }
        val plan = Plan(id = "plan", name = "Synthetic")
        dao.insertPlan(plan)
        val template = Reminder(id = "template", title = "One-off", date = day.toString(), time = "12:00", planId = plan.id)
        val owner = occurrence("owner").copy(templateId = template.id, planId = plan.id, subTasksRaw = "[x] Done")
        dao.createReminderWithOccurrence(template, owner)
        assertEquals(WorkPeriodResult.MissingOccurrence, periods.attachForTest(template.id, dateOnly))
        assertEquals(WorkPeriodResult.Success, periods.attachForTest(owner.id, dateOnly))
        val conflict = runCatching {
            dao.editReminderWithSessionGuard(template.copy(recurrenceType = "DAILY", planId = null))
        }.exceptionOrNull()
        assertTrue(conflict is WorkPeriodRecurrenceConflict)
        assertEquals(template, dao.getReminderById(template.id))
        assertEquals(owner, dao.getOccurrenceById(owner.id))
        assertEquals(dateOnly, periods.get(owner.id)?.period)
        assertEquals(WorkPeriodResult.Success, periods.removeForTest(owner.id, dateOnly))
        assertEquals(owner.copy(date = "2028-11-07"), dao.getOccurrenceById(owner.id))

        dao.editReminderWithSessionGuard(template.copy(recurrenceType = "DAILY"))
        assertEquals(WorkPeriodResult.Ineligible(WorkPeriodEligibility.RECURRING),
            periods.attachForTest(owner.id, dateOnly))
        val skipped = occurrence("skipped").copy(status = ReminderOccurrence.STATUS_SKIPPED)
        dao.insertOccurrence(skipped)
        assertEquals(WorkPeriodResult.Ineligible(WorkPeriodEligibility.INELIGIBLE),
            periods.attachForTest(skipped.id, dateOnly))
    }

    @Test fun concurrentEditsRejectTheLoserAndStaleRemoval() = runBlocking {
        val owner = occurrence("race")
        db.reminderDao().insertOccurrence(owner)
        val periods = WorkPeriodLifecycle(db.workPeriodDao()) { clock }
        assertEquals(WorkPeriodResult.Success, periods.attachForTest(owner.id, dateOnly))
        assertEquals(WorkPeriodResult.Conflict, periods.attachForTest(owner.id, timed))
        val choices = listOf(timed, WorkPeriod.DateOnly(day, day))
        val results = choices.map { range ->
            async(Dispatchers.IO) { periods.update(owner.id, dateOnly) { range } }
        }.awaitAll()
        assertEquals(1, results.count { it == WorkPeriodResult.Success })
        assertEquals(1, results.count { it == WorkPeriodResult.Conflict })
        assertEquals(WorkPeriodResult.Conflict, periods.removeForTest(owner.id, dateOnly))
        assertEquals(choices[results.indexOf(WorkPeriodResult.Success)], periods.get(owner.id)?.period)
    }

    @Test fun flowResolvesZoneChangesAndPreservesInvalidLocalBoundaries() = runBlocking {
        val owner = occurrence("zone")
        db.reminderDao().insertOccurrence(owner)
        var current = clock
        val periods = WorkPeriodLifecycle(db.workPeriodDao()) { current }
        val gap = LocalDate.of(2027, 3, 14).atTime(2, 30)
        val range = WorkPeriod.Timed(gap, gap.plusHours(1))
        assertEquals(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_RANGE),
            periods.attach(owner.id) { WorkPeriod.Timed(gap, gap) })
        val refresh = MutableStateFlow(0)
        withTimeout(15_000) {
            val states = periods.observe(refresh.map { Unit }).produceIn(this)
            try {
                assertNull(states.receive().getValue(owner.id).period)
                assertEquals(WorkPeriodResult.Success, periods.attachForTest(owner.id, range))
                assertEquals(range, states.receive().getValue(owner.id).period)
                current = clock.withZone(ZoneId.of("America/New_York"))
                refresh.value++
                val unresolved = states.receive().getValue(owner.id)
                assertEquals(WorkPeriodIssue.START_IN_GAP, unresolved.issue)
                assertNull(unresolved.status)
                assertEquals(range, unresolved.period)
                assertEquals(WorkPeriodResult.Invalid(WorkPeriodIssue.START_IN_GAP),
                    periods.update(owner.id, range) { range })
                assertEquals(range, db.workPeriodDao().get(owner.id))
                assertEquals(WorkPeriodResult.Success, periods.removeForTest(owner.id, range))
                assertNull(states.receive().getValue(owner.id).period)
            } finally {
                states.cancel()
            }
        }
    }

    @Test fun earlyCompletionAndReopeningKeepTheRangeAndReleaseUntimedOwnership() = runBlocking {
        val dao = db.reminderDao()
        val owner = occurrence("early")
        dao.insertOccurrence(owner)
        var current = clock
        val periods = WorkPeriodLifecycle(db.workPeriodDao()) { current }
        assertEquals(WorkPeriodResult.Success, periods.attachForTest(owner.id, dateOnly))
        val time = ActivitySessionTime(clock.millis(), 1_000, 1)
        val session = (dao.startActivitySession(owner.id, null, time) as StartActivitySessionResult.Started).session
        assertEquals(WorkPeriodResult.Success, periods.update(owner.id, dateOnly) { timed })
        assertEquals(session, dao.getActiveSession())
        assertEquals(WorkPeriodStatus.UPCOMING, periods.get(owner.id)?.status)
        dao.completeOccurrenceTransaction(owner.id, clock.millis())
        assertNull(dao.getActiveSession())
        assertEquals(timed, periods.get(owner.id)?.period)
        assertEquals(WorkPeriodStatus.COMPLETED, periods.get(owner.id)?.status)
        assertEquals(WorkPeriodResult.Ineligible(WorkPeriodEligibility.COMPLETED), periods.removeForTest(owner.id, timed))
        current = Clock.fixed(day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)
        dao.restoreOccurrenceTransaction(owner.id)
        assertEquals(WorkPeriodStatus.OVERDUE, periods.get(owner.id)?.status)
        assertEquals(timed, periods.get(owner.id)?.period)
    }

    @Test fun expiryAndCheckDueAreIndependentUntilExplicitDeletion() = runBlocking {
        val dao = db.reminderDao()
        val owner = occurrence("elapsed")
        dao.insertOccurrence(owner)
        var current = clock
        val periods = WorkPeriodLifecycle(db.workPeriodDao()) { current }
        val time = ActivitySessionTime(clock.millis(), 1_000, 1)
        val session = (dao.startActivitySession(owner.id, 5_000, time) as StartActivitySessionResult.Started).session
        assertEquals(WorkPeriodResult.Success, periods.attachForTest(owner.id, timed))
        current = Clock.fixed(day.plusDays(2).atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)
        assertEquals(WorkPeriodStatus.OVERDUE, periods.get(owner.id)?.status)
        assertEquals(session, dao.getActiveSession())
        assertTrue(checkNotNull(dao.getOccurrenceById(owner.id)).isPending())
        dao.markActivitySessionCheckDue(ActivitySessionToken(session.id, session.revision),
            ActivitySessionTime(time.epochMs + 5_000, 6_000, 1))
        val due = checkNotNull(dao.getActiveSession())
        assertEquals(ActivitySessionState.CHECK_DUE, due.state)
        assertEquals(WorkPeriodResult.Success, periods.removeForTest(owner.id, timed))
        assertEquals(due, dao.getActiveSession())
        assertEquals(WorkPeriodResult.Success, periods.attachForTest(owner.id, dateOnly))
        dao.deleteOccurrence(owner)
        assertNull(dao.getActiveSession())
        assertNull(db.workPeriodDao().get(owner.id))
    }

    @Test fun failedWriteReturnsPersistenceFailureAndRollsBack() = runBlocking {
        val owner = occurrence("failure")
        db.reminderDao().insertOccurrence(owner)
        val periods = WorkPeriodLifecycle(db.workPeriodDao()) { clock }
        db.openHelper.writableDatabase.execSQL("""
            CREATE TRIGGER reject_write BEFORE INSERT ON work_periods
            BEGIN SELECT RAISE(ABORT, 'Injected failure'); END
        """.trimIndent())
        assertTrue(periods.attachForTest(owner.id, timed) is WorkPeriodResult.PersistenceFailure)
        assertNull(periods.get(owner.id)?.period)
        assertEquals(owner, db.reminderDao().getOccurrenceById(owner.id))
    }

    private suspend fun WorkPeriodLifecycle.attachForTest(id: String, range: WorkPeriod): WorkPeriodResult {
        val before = schedule(id) ?: return WorkPeriodResult.MissingOccurrence
        if (before.period != null) return WorkPeriodResult.Conflict
        return configure(id, before, range, WorkPeriodReminderConfig(endEnabled = false), authorizeConversion = true)
    }

    private suspend fun WorkPeriodLifecycle.removeForTest(id: String, expected: WorkPeriod): WorkPeriodResult {
        val before = schedule(id) ?: return WorkPeriodResult.MissingOccurrence
        if (before.period != expected) return WorkPeriodResult.Conflict
        return convertToPoint(id, before, LocalDateTime.parse("2028-11-07T12:00"), authorizeConversion = true)
    }

    private suspend fun convertFixture(id: String, range: WorkPeriod): WorkPeriodResult {
        val dao = db.workPeriodDao()
        return dao.configure(id, checkNotNull(dao.schedule(id)), range,
            WorkPeriodReminderConfig(endEnabled = false), clock, authorizeConversion = true)
    }

    private suspend fun removeFixture(id: String, expected: WorkPeriod): WorkPeriodResult {
        val dao = db.workPeriodDao()
        val before = checkNotNull(dao.schedule(id))
        if (before.period != expected) return WorkPeriodResult.Conflict
        return dao.convertToPoint(id, before, LocalDateTime.parse("${before.pointDate}T${before.pointTime}"),
            clock, authorizeConversion = true)
    }

    private fun openDatabase(): ReminderDatabase =
        Room.databaseBuilder(context, ReminderDatabase::class.java, databaseName)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK)
            .build()

    private fun occurrence(id: String) =
        ReminderOccurrence(id = id, title = "Synthetic work period", date = day.toString(), time = "12:00")
}
