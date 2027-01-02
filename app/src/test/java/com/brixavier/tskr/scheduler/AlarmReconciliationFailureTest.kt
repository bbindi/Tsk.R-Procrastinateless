package com.brixavier.tskr.scheduler

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Data
import androidx.work.ForegroundUpdater
import androidx.work.ListenableWorker.Result
import androidx.work.ProgressUpdater
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.impl.utils.taskexecutor.WorkManagerTaskExecutor
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.StartActivitySessionResult
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Executor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowNotificationManager
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [FailingAlarmManager::class])
class AlarmReconciliationFailureTest {
    @Test fun platformFailureRetainsDirtyWorkThroughExhaustionAndLaterRecovery() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shadow = Shadow.extract<FailingAlarmManager>(context.getSystemService(AlarmManager::class.java))
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK)
            .build()
        val occurrence = ReminderOccurrence(
            id = "alarm-platform-failure",
            title = "Synthetic failure fixture",
            date = LocalDate.now().plusDays(2).toString(),
            time = "12:00",
            notify7Days = false,
            notify24Hours = false,
            notifyDueNow = true
        )
        val reminders = db.reminderDao()
        val alarms = db.alarmDao()
        suspend fun reconcile(attempt: Int) = worker(context, attempt).doWork()
        suspend fun state() = alarms.state("occurrence", occurrence.id)

        // The worker opens the process singleton. Use the same isolated database as the fixture.
        val dbClass = ReminderDatabase::class.java
        val previous = ReflectionHelpers.getStaticField<ReminderDatabase?>(dbClass, "INSTANCE")
        ReflectionHelpers.setStaticField(dbClass, "INSTANCE", db)
        try {
            reminders.insertOccurrence(occurrence)
            val pendingSchedule = checkNotNull(state())
            shadow.failSchedule = true
            assertEquals(Result.retry(), reconcile(0))
            assertEquals(Result.retry(), reconcile(4))
            assertEquals(Result.failure(), reconcile(5))
            assertEquals(pendingSchedule, state())
            assertTrue(shadow.scheduledAlarms.isEmpty())

            shadow.failSchedule = false
            assertEquals(Result.success(), reconcile(0))
            assertEquals(pendingSchedule.copy(dirty = false), state())
            assertEquals(1, shadow.scheduledAlarms.size)
            assertEquals(Result.success(), reconcile(0))
            assertEquals(1, shadow.scheduledAlarms.size)

            shadow.failCancel = true
            reminders.deleteOccurrence(occurrence)
            val pendingCancellation = checkNotNull(state())
            assertTrue(pendingCancellation.dirty)
            assertEquals(Result.retry(), reconcile(0))
            assertEquals(pendingCancellation, state())
            assertEquals(1, shadow.scheduledAlarms.size)

            shadow.failCancel = false
            assertEquals(Result.success(), reconcile(1))
            assertNull(state())
            assertTrue(shadow.scheduledAlarms.isEmpty())
        } finally {
            ReflectionHelpers.setStaticField(dbClass, "INSTANCE", previous)
            db.close()
        }
    }

    private fun worker(context: Context, attempt: Int): AlarmReconciliationWorker {
        val executor = Executor { it.run() }
        return AlarmReconciliationWorker(
            context,
            WorkerParameters(
                UUID.randomUUID(), Data.EMPTY, emptyList(), WorkerParameters.RuntimeExtras(),
                attempt, 0, executor, WorkManagerTaskExecutor(executor),
                WorkerFactory.getDefaultWorkerFactory(),
                ProgressUpdater { _, _, _ -> error("Progress is unused") },
                ForegroundUpdater { _, _, _ -> error("Foreground execution is unused") }
            )
        )
    }
}

@Implements(AlarmManager::class)
class FailingAlarmManager : ShadowAlarmManager() {
    var failSchedule = false
    var failCancel = false

    @Implementation
    override fun setExactAndAllowWhileIdle(type: Int, triggerAtMillis: Long, operation: PendingIntent) {
        check(!failSchedule) { "Injected exact alarm failure" }
        super.setExactAndAllowWhileIdle(type, triggerAtMillis, operation)
    }

    @Implementation
    override fun setAndAllowWhileIdle(type: Int, triggerAtMillis: Long, operation: PendingIntent) {
        check(!failSchedule) { "Injected inexact alarm failure" }
        super.setAndAllowWhileIdle(type, triggerAtMillis, operation)
    }

    @Implementation
    override fun cancel(operation: PendingIntent) {
        check(!failCancel) { "Injected alarm cancellation failure" }
        super.cancel(operation)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [FailingNotificationManager::class])
class ActivityCheckPublicationFailureTest {
    @Test fun notificationFailureLeavesDueCheckUnacknowledgedUntilRecovery() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notifications = context.getSystemService(NotificationManager::class.java)
        val shadow = Shadow.extract<FailingNotificationManager>(notifications)
        shadow.setNotificationsEnabled(true)
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK)
            .build()
        val occurrence = ReminderOccurrence(
            id = "check-notification-failure",
            title = "Synthetic check-in fixture",
            date = LocalDate.now().plusDays(2).toString(),
            time = "12:00",
            notify7Days = false,
            notify24Hours = false,
            notifyDueNow = false
        )
        val reminders = db.reminderDao()
        var now = ActivitySessionTime(10_000, 1_000, 1)
        try {
            reminders.insertOccurrence(occurrence)
            val started = reminders.startActivitySession(occurrence.id, 5_000, now)
                as StartActivitySessionResult.Started
            val id = AlarmIdentity("activity", started.session.id, AlarmPurpose.ACTIVITY_CHECK)
            val tag = ReminderScheduler.notificationTag(id)
            val scheduler = ReminderScheduler(context, db, sessionClock = { now })
            now = ActivitySessionTime(15_000, 6_000, 1)
            shadow.failPublication = true

            assertFalse(scheduler.drain())
            val due = checkNotNull(reminders.getActivitySession(started.session.id))
            assertEquals(ActivitySessionState.CHECK_DUE, due.state)
            assertTrue(checkNotNull(reminders.getOccurrenceById(occurrence.id)).isPending())
            val unacknowledged = checkNotNull(db.alarmDao().state(id.kind, id.ownerId))
            assertEquals(id.purpose.bit, unacknowledged.claimed)
            assertEquals(0, unacknowledged.published)
            assertTrue(unacknowledged.dirty)
            assertTrue(shadow.activeNotifications.none { it.tag == tag })

            shadow.failPublication = false
            assertTrue(scheduler.drain(recover = true))
            assertTrue(scheduler.drain(recover = true))
            assertEquals(1, shadow.activeNotifications.count { it.tag == tag })
            assertEquals(1, shadow.successfulPublications)
            assertEquals(id.purpose.bit, db.alarmDao().state(id.kind, id.ownerId)?.published)
            assertEquals(due, reminders.getActivitySession(due.id))
        } finally {
            db.close()
        }
    }
}

@Implements(NotificationManager::class)
class FailingNotificationManager : ShadowNotificationManager() {
    var failCancelTag: String? = null

    @Implementation
    override fun cancel(tag: String?, id: Int) {
        check(tag == null || tag != failCancelTag) { "Injected notification cancellation failure" }
        super.cancel(tag, id)
    }

    var failPublication = false
    var successfulPublications = 0
        private set

    @Implementation
    override fun notify(tag: String?, id: Int, notification: Notification) {
        check(!failPublication) { "Injected notification service failure" }
        super.notify(tag, id, notification)
        successfulPublications++
    }
}
