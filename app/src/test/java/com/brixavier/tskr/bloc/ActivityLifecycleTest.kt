package com.brixavier.tskr.bloc

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.data.*
import com.brixavier.tskr.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ActivityLifecycleTest {
    @Test fun lifecycleUsesCommittedStateAndCompletesOnlyTheExactOccurrence() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ReminderDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val dao = db.reminderDao()
            val template = Reminder(id = "t", title = "Task", date = "2026-12-09", time = "12:00")
            dao.insertReminder(template)
            val occurrence = ReminderOccurrence(id = "a", templateId = "t", title = "Task", date = template.date, time = template.time)
            dao.insertOccurrences(listOf(occurrence, occurrence.copy(id = "b")))
            var time = ActivitySessionTime(100, 100, 1)
            val completed = mutableListOf<String>()
            val lifecycle = ActivityLifecycle(dao, { time }) { id, _ -> completed.add(id) }
            val first = (lifecycle.start("a", null).getOrThrow() as StartActivitySessionResult.Started).session
            assertEquals(StartActivitySessionResult.AlreadyActive(first), lifecycle.start("a", null).getOrThrow())
            assertEquals(StartActivitySessionResult.Conflict(first), lifecycle.start("b", 10).getOrThrow())
            val next = (lifecycle.replace(first.token(), "b", 10).getOrThrow() as StartActivitySessionResult.Started).session
            assertTrue(dao.getOccurrenceById("a")!!.isPending())
            assertThrows(ActiveSessionEditConflict::class.java) { runBlocking { dao.editReminderWithSessionGuard(template.copy(isActive = false)) } }
            dao.editReminderWithSessionGuard(template.copy(title = "Updated"))
            assertEquals(next, lifecycle.activeSession.first())
            time = ActivitySessionTime(110, 110, 1)
            val due = (lifecycle.handleCheckDue(next.token()).getOrThrow() as ChangeActivitySessionResult.Changed).session
            assertEquals(ChangeActivitySessionResult.Stale, lifecycle.handleCheckDue(next.token()).getOrThrow())
            assertTrue(dao.getOccurrenceById("b")!!.isPending())
            val continued = (lifecycle.continueActivity(due.token()).getOrThrow() as ChangeActivitySessionResult.Changed).session
            assertNull(continued.checkDeadlineEpochMs)
            val extended = (lifecycle.extend(continued.token(), 20).getOrThrow() as ChangeActivitySessionResult.Changed).session
            assertEquals(130L, extended.checkDeadlineEpochMs)
            assertEquals(ChangeActivitySessionResult.Stale, lifecycle.complete(continued.token()).getOrThrow())
            lifecycle.complete(extended.token()).getOrThrow()
            lifecycle.complete(extended.token()).getOrThrow()
            assertEquals(listOf("b"), completed)
            assertTrue(dao.getOccurrenceById("b")!!.isCompleted())
            assertNull(lifecycle.activeSession.first())
            dao.update(template)
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_start BEFORE INSERT ON activity_sessions BEGIN SELECT RAISE(ABORT, 'fixture'); END")
            assertTrue(lifecycle.start("a", null).isFailure)
            assertNull(lifecycle.activeSession.first())
        } finally {
            db.close()
        }
    }

    private fun ActivitySession.token() = ActivitySessionToken(id, revision)
}
