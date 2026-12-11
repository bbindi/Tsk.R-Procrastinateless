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
import java.time.LocalDate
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
        db.workPeriodDao().set(first.id, dateOnly)
        db.workPeriodDao().set(second.id, timed)
        db.close()
        db = openDatabase()

        val periods = db.workPeriodDao()
        assertEquals(dateOnly, periods.get(first.id))
        assertEquals(timed, periods.get(second.id))
        periods.set(first.id, timed)
        assertEquals(timed, periods.get(first.id))
        assertEquals(timed, periods.get(second.id))

        periods.remove(first.id)
        periods.remove(first.id)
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

        periods.set(row.id, dateOnly)
        periods.remove(row.id)
        periods.set(row.id, timed)
        assertEquals(row, reminders.getOccurrenceById(row.id))
        assertEquals(session, reminders.getActiveSession())
        assertEquals(occurrenceAlarm, db.alarmDao().state("occurrence", row.id))
        assertEquals(checkAlarm, db.alarmDao().state("activity", session.id))

        val renamed = row.copy(title = "Renamed")
        reminders.insertOccurrence(renamed)
        assertEquals(renamed, reminders.getOccurrenceById(row.id))
        assertEquals(timed, periods.get(row.id))
        assertEquals(occurrenceAlarm, db.alarmDao().state("occurrence", row.id))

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
        val failure = runCatching { periods.set("missing", dateOnly) }.exceptionOrNull()
        assertTrue(failure is SQLiteConstraintException)
        assertNull(periods.get("missing"))
    }

    private fun openDatabase(): ReminderDatabase =
        Room.databaseBuilder(context, ReminderDatabase::class.java, databaseName)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK)
            .build()

    private fun occurrence(id: String) =
        ReminderOccurrence(id = id, title = "Synthetic work period", date = day.toString(), time = "12:00")
}
