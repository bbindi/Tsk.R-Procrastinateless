package com.brixavier.tskr.widget

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetDataResolverHostTest {

    private lateinit var database: ReminderDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun resolveWidgetState_includesDateOnlyAndTimedWorkPeriodsAndTheirActivePlan() = runBlocking {
        val dao = database.reminderDao()
        val sql = database.openHelper.writableDatabase

        val plan = Plan(id = "plan-wp", name = "Quarter Launch", icon = "rocket")
        dao.insertPlan(plan)

        // Date-only Work Period linked to the active plan
        val dateOnlyReminder = Reminder(
            id = "rem-wp-date",
            title = "Draft Launch Spec",
            date = null,
            time = null,
            priority = Reminder.PRIORITY_IMPORTANT,
            planId = plan.id
        )
        val dateOnlyOcc = ReminderOccurrence(
            id = "occ-wp-date",
            templateId = dateOnlyReminder.id,
            title = dateOnlyReminder.title,
            date = null,
            time = null,
            priority = dateOnlyReminder.priority,
            planId = plan.id,
            status = ReminderOccurrence.STATUS_PENDING
        )
        dao.insertReminder(dateOnlyReminder)
        dao.insertOccurrence(dateOnlyOcc)
        sql.execSQL(
            "INSERT INTO work_periods (occurrenceId, kind, startLocal, endLocal) VALUES (?, ?, ?, ?)",
            arrayOf(dateOnlyOcc.id, "DATE_ONLY", "2026-12-24", "2026-12-28")
        )

        // Overdue Timed Work Period
        val timedReminder = Reminder(
            id = "rem-wp-timed",
            title = "Submit Q4 Metrics",
            date = null,
            time = null,
            priority = Reminder.PRIORITY_NORMAL
        )
        val timedOcc = ReminderOccurrence(
            id = "occ-wp-timed",
            templateId = timedReminder.id,
            title = timedReminder.title,
            date = null,
            time = null,
            priority = timedReminder.priority,
            status = ReminderOccurrence.STATUS_PENDING
        )
        dao.insertReminder(timedReminder)
        dao.insertOccurrence(timedOcc)
        sql.execSQL(
            "INSERT INTO work_periods (occurrenceId, kind, startLocal, endLocal) VALUES (?, ?, ?, ?)",
            arrayOf(timedOcc.id, "TIMED", "2026-12-24T09:00", "2026-12-25T17:00")
        )

        val fixedClock = Clock.fixed(Instant.parse("2026-12-26T10:00:00Z"), ZoneOffset.UTC)
        val state = WidgetDataResolver.resolveWidgetState(
            database = database,
            limit = 10,
            clock = fixedClock
        )

        assertEquals(2, state.totalPendingCount)
        assertEquals(1, state.overdueCount)
        assertEquals("Quarter Launch", state.activePlanName)
        assertEquals(1, state.activePlanTotalTasks)
        assertEquals(0, state.activePlanCompletedTasks)

        val byId = state.pendingTasks.associateBy { it.occurrenceId }
        val dateOnlyItem = byId[dateOnlyOcc.id]
        val timedItem = byId[timedOcc.id]
        assertNotNull(dateOnlyItem)
        assertNotNull(timedItem)
        assertFalse(dateOnlyItem!!.isOverdue)
        assertNotNull(dateOnlyItem.workPeriodLabel)
        assertTrue(timedItem!!.isOverdue)
        assertNotNull(timedItem.workPeriodLabel)
    }

    @Test
    fun confirmWidgetOccurrenceCompletion_returnsTrueOnceForOneTimeAndWorkPeriodTasks() = runBlocking {
        val dao = database.reminderDao()
        val sql = database.openHelper.writableDatabase

        val oneTimeRem = Reminder(
            id = "rem-once", title = "Pay utility bill",
            date = "2026-12-26", time = "09:00", priority = Reminder.PRIORITY_NORMAL
        )
        val oneTimeOcc = ReminderOccurrence(
            id = "occ-once", templateId = oneTimeRem.id, title = oneTimeRem.title,
            date = oneTimeRem.date, time = oneTimeRem.time, priority = oneTimeRem.priority,
            status = ReminderOccurrence.STATUS_PENDING
        )
        dao.insertReminder(oneTimeRem)
        dao.insertOccurrence(oneTimeOcc)

        // One-time task: DAO completeOccurrenceTransaction returns null (no recurrence successor),
        // yet confirmWidgetOccurrenceCompletion must return true so credit + reconcile execute.
        assertTrue(confirmWidgetOccurrenceCompletion(database, oneTimeOcc.id))
        assertTrue(dao.getOccurrenceById(oneTimeOcc.id)!!.isCompleted())
        // Second attempt must return false to prevent duplicate credit.
        assertFalse(confirmWidgetOccurrenceCompletion(database, oneTimeOcc.id))

        // Work Period completion must also confirm true once.
        val wpRem = Reminder(id = "rem-wp-once", title = "Audit docs", date = null, time = null)
        val wpOcc = ReminderOccurrence(
            id = "occ-wp-once", templateId = wpRem.id, title = wpRem.title,
            date = null, time = null, status = ReminderOccurrence.STATUS_PENDING
        )
        dao.insertReminder(wpRem)
        dao.insertOccurrence(wpOcc)
        sql.execSQL(
            "INSERT INTO work_periods (occurrenceId, kind, startLocal, endLocal) VALUES (?, ?, ?, ?)",
            arrayOf(wpOcc.id, "DATE_ONLY", "2026-12-24", "2026-12-28")
        )
        assertTrue(confirmWidgetOccurrenceCompletion(database, wpOcc.id))
        assertFalse(confirmWidgetOccurrenceCompletion(database, wpOcc.id))
    }

    @Test
    fun stableWidgetItemId_staysNonNegativeForGlanceIncludingKnownNegativeHashFixture() {
        val fixtureId = "00000000-0000-4000-8000-000000000003"
        val fixtureHash = stableWidgetItemId(fixtureId)
        assertTrue("Expected nonnegative Glance itemId, got $fixtureHash", fixtureHash >= 0L)
        for (i in 0 until 200) {
            val id = stableWidgetItemId("00000000-0000-4000-8000-%012d".format(i))
            assertTrue("Expected nonnegative Glance itemId for $i, got $id", id >= 0L)
        }
    }

    @Test
    fun resolveWidgetState_preservesExactInstantDuringDstFallbackOverlap() = runBlocking {
        val dao = database.reminderDao()
        val nyZone = java.time.ZoneId.of("America/New_York")
        val rem = Reminder(
            id = "rem-dst", title = "Night shift check",
            date = "2026-11-01", time = "01:45", priority = Reminder.PRIORITY_NORMAL
        )
        val occ = ReminderOccurrence(
            id = "occ-dst", templateId = rem.id, title = rem.title,
            date = rem.date, time = rem.time, priority = rem.priority,
            status = ReminderOccurrence.STATUS_PENDING
        )
        dao.insertReminder(rem)
        dao.insertOccurrence(occ)

        // Second 01:15 on 2026-11-01 in New York is 01:15-05:00 (06:15Z), which is AFTER
        // the first 01:45-04:00 (05:45Z). The task must therefore be marked overdue.
        val second0115Instant = Instant.parse("2026-11-01T06:15:00Z")
        val dstClock = Clock.fixed(second0115Instant, nyZone)

        val state = WidgetDataResolver.resolveWidgetState(database, limit = 5, clock = dstClock)
        assertEquals(1, state.totalPendingCount)
        assertEquals(1, state.overdueCount)
        assertTrue(state.pendingTasks.first().isOverdue)
    }

    @Test
    fun resolveWidgetState_doesNotMarkTaskOverdueDuringItsDueMinute() = runBlocking {
        val dao = database.reminderDao()
        val rem = Reminder(
            id = "rem-due-min", title = "Standup",
            date = "2026-12-26", time = "10:00", priority = Reminder.PRIORITY_NORMAL
        )
        val occ = ReminderOccurrence(
            id = "occ-due-min", templateId = rem.id, title = rem.title,
            date = rem.date, time = rem.time, priority = rem.priority,
            status = ReminderOccurrence.STATUS_PENDING
        )
        dao.insertReminder(rem)
        dao.insertOccurrence(occ)

        val withinDueMinute = Clock.fixed(Instant.parse("2026-12-26T10:00:59Z"), ZoneOffset.UTC)
        val withinState = WidgetDataResolver.resolveWidgetState(database, limit = 5, clock = withinDueMinute)
        assertEquals(0, withinState.overdueCount)
        assertFalse(withinState.pendingTasks.first().isOverdue)

        val afterDueMinute = Clock.fixed(Instant.parse("2026-12-26T10:01:00Z"), ZoneOffset.UTC)
        val afterState = WidgetDataResolver.resolveWidgetState(database, limit = 5, clock = afterDueMinute)
        assertEquals(1, afterState.overdueCount)
        assertTrue(afterState.pendingTasks.first().isOverdue)
    }

    @Test
    fun midnightWorkName_keysByRolloverDateSoDifferentDaysDoNotReplaceEachOther() {
        val beforeMidnight = java.time.ZonedDateTime.of(2026, 12, 26, 23, 59, 0, 0, ZoneOffset.UTC)
        val afterMidnight = java.time.ZonedDateTime.of(2026, 12, 27, 0, 0, 30, 0, ZoneOffset.UTC)
        assertEquals("TaskWidgetMidnightRefresh_2026-12-27", WidgetUpdateWorker.midnightWorkName(beforeMidnight))
        assertEquals("TaskWidgetMidnightRefresh_2026-12-28", WidgetUpdateWorker.midnightWorkName(afterMidnight))
    }
}
