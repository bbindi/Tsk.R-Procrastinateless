package com.brixavier.tskr.widget

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.PlanStep
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetActivePlanFilterTest {

    private lateinit var db: ReminderDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun r04_ac01_ac02_ac03_ac04_completedPlanExcludedFromActiveWidgetSlotWhileTasksRemainVisible() = runBlocking {
        val dao = db.reminderDao()
        val plan = Plan(id = "p-wed", name = "Wedding Plan", status = Plan.STATUS_ACTIVE)
        dao.insertPlan(plan)
        dao.insertStep(PlanStep(id = "s1", planId = plan.id, text = "Book venue", isCompleted = false))

        val reminder = Reminder(
            id = "rem-1",
            title = "Pay florist",
            date = "2026-12-20",
            time = "10:00",
            isActive = true,
            planId = plan.id
        )
        val occ = ReminderOccurrence(
            id = "occ-1",
            templateId = reminder.id,
            title = reminder.title,
            date = reminder.date,
            time = reminder.time,
            status = ReminderOccurrence.STATUS_PENDING,
            planId = plan.id
        )
        dao.insertReminder(reminder)
        dao.insertOccurrence(occ)

        // R04-AC01: Active plan displayed
        val activeState = WidgetDataResolver.resolveWidgetState(db, nowStr = "2026-12-10 09:00")
        assertEquals("Wedding Plan", activeState.activePlanName)
        assertTrue(activeState.hasActivePlan())
        assertEquals(1, activeState.pendingTasks.size)

        // R04-AC02 & AC03: Complete plan -> excluded from activePlanName, pending task STILL visible
        dao.completePlanTransaction(plan.id, completedAtMs = 1765000000000L)
        val completedState = WidgetDataResolver.resolveWidgetState(db, nowStr = "2026-12-10 09:00")
        assertNull(completedState.activePlanName)
        assertFalse(completedState.hasActivePlan())
        assertEquals(1, completedState.pendingTasks.size)
        assertEquals("Pay florist", completedState.pendingTasks.first().title)

        // R04-AC04: Reopen plan -> restored to activePlanName
        dao.reopenPlanTransaction(plan.id)
        val reopenedState = WidgetDataResolver.resolveWidgetState(db, nowStr = "2026-12-10 09:00")
        assertEquals("Wedding Plan", reopenedState.activePlanName)
        assertTrue(reopenedState.hasActivePlan())
    }

    @Test
    fun r04_ac05_missingOrDeletedPlanHandledGracefully() = runBlocking {
        val dao = db.reminderDao()
        val reminder = Reminder(
            id = "rem-orphan",
            title = "Standalone Task",
            date = "2026-12-20",
            time = "10:00",
            isActive = true,
            planId = null
        )
        val occ = ReminderOccurrence(
            id = "occ-orphan",
            templateId = reminder.id,
            title = reminder.title,
            date = reminder.date,
            time = reminder.time,
            status = ReminderOccurrence.STATUS_PENDING,
            planId = null
        )
        dao.insertReminder(reminder)
        dao.insertOccurrence(occ)

        val state = WidgetDataResolver.resolveWidgetState(db, nowStr = "2026-12-10 09:00")
        assertNull(state.activePlanName)
        assertFalse(state.hasActivePlan())
        assertEquals(1, state.pendingTasks.size)
    }

    @Test
    fun r04_ac05_danglingNonNullMissingPlanIdHandledGracefullyWithoutCrash() = runBlocking {
        // Production Room enforces ON DELETE SET NULL on reminders/reminder_occurrences -> plans,
        // so normal plan deletion nullifies planId. Disable foreign keys in this controlled fixture
        // to simulate a genuinely dangling non-null planId and verify WidgetDataResolver resilience.
        val sqlite = db.openHelper.writableDatabase
        sqlite.execSQL("PRAGMA foreign_keys = OFF;")
        sqlite.execSQL(
            """
            INSERT INTO reminders (
                id, title, date, time, isActive, priority, notes, subTasksRaw, motivation,
                recurrenceType, recurrenceInterval, notify7Days, notify24Hours, notifyDueNow,
                planId, recurrenceDaysOfWeek, recurrenceMonthlyMode, recurrenceYearlyMode,
                recurrenceOrdinal, recurrenceWeekday, recurrenceYearlyMonth
            ) VALUES (
                'rem-dangling', 'Dangling Plan Task', '2026-12-20', '10:00', 1, 'NORMAL', '', '', '',
                'NONE', 1, 0, 0, 1, 'deleted-plan-999', '', 'DAY_OF_MONTH', 'SPECIFIC_DATE', '', '', 0
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            INSERT INTO reminder_occurrences (
                id, templateId, title, priority, date, time, status, completedAtMs,
                subTasksRaw, snoozedUntilMs, notify7Days, notify24Hours, notifyDueNow,
                planId, snoozeCount
            ) VALUES (
                'occ-dangling', 'rem-dangling', 'Dangling Plan Task', 'NORMAL', '2026-12-20', '10:00',
                'PENDING', NULL, '', NULL, 0, 0, 1, 'deleted-plan-999', 0
            )
            """.trimIndent()
        )
        sqlite.execSQL("PRAGMA foreign_keys = ON;")

        val state = WidgetDataResolver.resolveWidgetState(db, nowStr = "2026-12-10 09:00")
        assertNull("Missing non-null planId must not populate activePlanName", state.activePlanName)
        assertFalse(state.hasActivePlan())
        assertEquals(1, state.pendingTasks.size)
        assertEquals("Dangling Plan Task", state.pendingTasks.first().title)
    }

    @Test
    fun activePlanWithOnlyConnectedTasksPopulatesPlanProgressAndTaskPlanName() = runBlocking {
        val dao = db.reminderDao()
        val plan = Plan(id = "p-fin", name = "2027 Financial Plan", status = Plan.STATUS_ACTIVE)
        dao.insertPlan(plan)

        val doneTask = Reminder(
            id = "rem-done", title = "Open savings account", date = "2026-12-01", time = "09:00",
            isActive = false, planId = plan.id
        )
        val pendingTask = Reminder(
            id = "rem-open", title = "Make first repayment", date = "2027-01-05", time = "17:00",
            isActive = true, planId = plan.id
        )
        val pendingOcc = ReminderOccurrence(
            id = "occ-open", templateId = pendingTask.id, title = pendingTask.title,
            date = pendingTask.date, time = pendingTask.time, status = ReminderOccurrence.STATUS_PENDING,
            planId = plan.id
        )
        dao.insertReminder(doneTask)
        dao.insertReminder(pendingTask)
        dao.insertOccurrence(pendingOcc)

        val state = WidgetDataResolver.resolveWidgetState(db, nowStr = "2026-12-27 08:00")
        assertTrue(state.hasActivePlan())
        assertEquals("2027 Financial Plan", state.activePlanName)
        assertEquals(1, state.activePlanCompletedTasks)
        assertEquals(2, state.activePlanTotalTasks)
        assertEquals(50, state.getPlanProgressPercent())
        assertEquals("2027 Financial Plan", state.pendingTasks.first().planName)
    }

    @Test
    fun incrementStreakIfNeeded_tracksConsecutiveDaysAndIsIdempotentSameDay() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("widget_streak_test_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val day1 = java.time.LocalDate.of(2026, 12, 27)
        assertEquals(1, incrementStreakIfNeeded(prefs, day1))
        // Repeated completion same day does not double-increment
        assertEquals(1, incrementStreakIfNeeded(prefs, day1))
        // Next consecutive day increments to 2
        assertEquals(2, incrementStreakIfNeeded(prefs, day1.plusDays(1)))
        // Skipping a day resets to 1
        assertEquals(1, incrementStreakIfNeeded(prefs, day1.plusDays(3)))
    }
}
