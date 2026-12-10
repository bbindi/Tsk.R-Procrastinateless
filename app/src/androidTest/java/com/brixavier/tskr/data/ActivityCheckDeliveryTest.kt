package com.brixavier.tskr.data

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ActivitySessionToken
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.StartActivitySessionResult
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.scheduler.ActivityCheckRequest
import com.brixavier.tskr.scheduler.AlarmDelivery
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivityCheckDeliveryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val notifications get() = context.getSystemService(NotificationManager::class.java)

    private fun occurrence(id: String) = ReminderOccurrence(id = id, title = "Synthetic activity $id",
        date = "2037-01-01", time = "12:00")

    private fun identity(session: ActivitySession) = AlarmIdentity("activity", session.id, AlarmPurpose.ACTIVITY_CHECK)

    @Test fun futureRebootRebasesOnceAndOverdueRecoveryIgnoresWallClockWithinBoot() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
        val dao = db.reminderDao()
        var now = ActivitySessionTime(10_000, 1_000, 1)
        val scheduler = ReminderScheduler(context, db, sessionClock = { now })
        val row = occurrence("b03-rebase")
        val other = occurrence("b03-conflict")
        dao.insertOccurrences(listOf(row, other))
        val initial = (dao.startActivitySession(row.id, 5_000, now) as StartActivitySessionResult.Started).session
        val id = identity(initial)
        suspend fun state() = checkNotNull(db.alarmDao().state(id.kind, id.ownerId))
        try {
            val firstGeneration = state().generation
            assertTrue(dao.startActivitySession(row.id, 10_000, now) is StartActivitySessionResult.AlreadyActive)
            assertTrue(dao.startActivitySession(other.id, 10_000, now) is StartActivitySessionResult.Conflict)
            assertEquals(firstGeneration, state().generation)
            now = ActivitySessionTime(12_000, 200, 2)
            assertTrue(scheduler.drain(recover = true))
            assertEquals(3_200L, dao.getActivitySession(initial.id)!!.checkDeadlineElapsedMs)
            assertEquals(2, dao.getActivitySession(initial.id)!!.checkDeadlineBootCount)
            assertNotEquals(firstGeneration, state().generation)
            val rebasedGeneration = state().generation
            now = ActivitySessionTime(3_000_000, 500, 2)
            val wakeup = Intent(context, AlarmReceiver::class.java)
                .setAction("com.brixavier.tskr.DELIVER_ALARM_V1").setData(id.uri())
                .putExtra(AlarmDelivery.EXTRA_GENERATION, rebasedGeneration)
                .putExtra(AlarmDelivery.EXTRA_TRIGGER_MS, 3_200L)
            scheduler.receive(wakeup)
            assertEquals(ActivitySessionState.WORKING, dao.getActivitySession(initial.id)!!.state)
            assertEquals(rebasedGeneration, state().generation)
            now = ActivitySessionTime(2_000, 3_200, 2)
            scheduler.receive(wakeup)
            scheduler.receive(wakeup)
            val due = dao.getActivitySession(initial.id)!!
            assertEquals(ActivitySessionState.CHECK_DUE, due.state)
            assertEquals(1L, due.revision)
            assertTrue(dao.getOccurrenceById(row.id)!!.isPending())
            val request = ActivityCheckRequest(AlarmDelivery(id, state().generation), row.id, due.revision, "extend")
            assertFalse(scheduler.actOnActivityCheck(request.copy(occurrenceId = other.id), 4_000))
            assertTrue(scheduler.actOnActivityCheck(request, 4_000))
            assertEquals(7_200L, dao.getActivitySession(initial.id)!!.checkDeadlineElapsedMs)
            assertFalse(scheduler.actOnActivityCheck(request.copy(route = "complete")))
            now = ActivitySessionTime(10_000, 50, 3)
            assertTrue(scheduler.drain(recover = true))
            val recovered = dao.getActivitySession(initial.id)!!
            assertEquals(ActivitySessionState.CHECK_DUE, recovered.state)
            val stop = ActivityCheckRequest(AlarmDelivery(id, state().generation), row.id, recovered.revision, "stop")
            assertTrue(scheduler.actOnActivityCheck(stop))
            assertTrue(dao.getOccurrenceById(row.id)!!.isPending())
            assertNull(dao.getActiveSession())
        } finally {
            dao.getActivitySession(initial.id)?.takeIf { it.activeSlot != null }?.let {
                dao.stopActivitySession(ActivitySessionToken(it.id, it.revision), now)
            }
            scheduler.reconcile()
            db.close()
        }
    }

    @Test fun realStopAndCompleteActionsRejectReplacementAndOnlyCompleteTheOwner() = runBlocking {
        val db = ReminderDatabase.getDatabase(context)
        val dao = db.reminderDao()
        val scheduler = ReminderScheduler(context)
        val first = occurrence("b03-first")
        val second = occurrence("b03-second")
        dao.insertOccurrences(listOf(first, second))
        suspend fun notice(session: ActivitySession): android.app.Notification {
            val id = identity(session)
            val tag = ReminderScheduler.notificationTag(id)
            val sample = ActivitySessionTime.now(context)
            dao.markActivitySessionCheckDue(
                ActivitySessionToken(session.id, session.revision),
                sample.copy(epochMs = sample.epochMs + 10_000, elapsedRealtimeMs = sample.elapsedRealtimeMs + 10_000)
            )
            scheduler.reconcile()
            return notifications.activeNotifications.first { it.tag == tag }.notification
        }
        try {
            val old = (dao.startActivitySession(first.id, 5_000, ActivitySessionTime.now(context))
                as StartActivitySessionResult.Started).session
            val oldNotice = notice(old)
            val previous = dao.getActiveSession()!!
            val current = (dao.startActivitySession(second.id, 5_000, ActivitySessionTime.now(context),
                ActivitySessionToken(previous.id, previous.revision)) as StartActivitySessionResult.Started).session
            val currentNotice = notice(current)
            oldNotice.actions.first { it.title == "Complete" }.actionIntent.send()
            currentNotice.actions.first { it.title == "Stop" }.actionIntent.send()
            withTimeout(10_000) { while (dao.getActiveSession() != null) delay(100) }
            assertTrue(dao.getOccurrenceById(first.id)!!.isPending())
            assertTrue(dao.getOccurrenceById(second.id)!!.isPending())
            val last = (dao.startActivitySession(second.id, 5_000, ActivitySessionTime.now(context))
                as StartActivitySessionResult.Started).session
            notice(last).actions.first { it.title == "Complete" }.actionIntent.send()
            withTimeout(10_000) { while (dao.getActiveSession() != null) delay(100) }
            assertTrue(dao.getOccurrenceById(second.id)!!.isCompleted())
            assertTrue(dao.getOccurrenceById(first.id)!!.isPending())
        } finally {
            listOf(first, second).forEach { row -> dao.getOccurrenceById(row.id)?.let { dao.deleteOccurrence(it) } }
            scheduler.reconcile()
        }
    }

    @Test fun actualElapsedAlarmPostsAndNotificationActionsStayScoped() = runBlocking {
        assertTrue(notifications.areNotificationsEnabled())
        val db = ReminderDatabase.getDatabase(context)
        val dao = db.reminderDao()
        val scheduler = ReminderScheduler(context)
        val row = occurrence("b03-live")
        dao.insertOccurrence(row)
        try {
            val initial = (dao.startActivitySession(row.id, 5_000, ActivitySessionTime.now(context))
                as StartActivitySessionResult.Started).session
            val id = identity(initial)
            val tag = ReminderScheduler.notificationTag(id)
            scheduler.reconcile()
            val notice = withTimeout(95_000) {
                var current = notifications.activeNotifications.firstOrNull { it.tag == tag }
                while (current == null) {
                    delay(200)
                    current = notifications.activeNotifications.firstOrNull { it.tag == tag }
                }
                current
            }
            val due = dao.getActivitySession(initial.id)!!
            assertEquals(ActivitySessionState.CHECK_DUE, due.state)
            assertTrue(dao.getOccurrenceById(row.id)!!.isPending())
            assertNotNull(db.alarmDao().state("occurrence", row.id))
            notice.notification.deleteIntent.send()
            notifications.cancel(tag, 0)
            scheduler.reconcile(recover = true)
            assertTrue(notifications.activeNotifications.none { it.tag == tag })
            assertEquals(ActivitySessionState.CHECK_DUE, dao.getActiveSession()!!.state)
            notice.notification.actions.first { it.title == "Continue" }.actionIntent.send()
            withTimeout(10_000) {
                while (dao.getActiveSession()?.state != ActivitySessionState.WORKING) delay(100)
            }
            assertNull(dao.getActiveSession()!!.checkDeadlineEpochMs)
            notice.notification.actions.first { it.title == "Complete" }.actionIntent.send()
            assertTrue(dao.getOccurrenceById(row.id)!!.isPending())
        } finally {
            dao.getOccurrenceById(row.id)?.let { dao.deleteOccurrence(it) }
            scheduler.reconcile()
        }
    }
}
