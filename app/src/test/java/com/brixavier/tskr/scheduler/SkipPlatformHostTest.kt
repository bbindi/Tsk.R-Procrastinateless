package com.brixavier.tskr.scheduler

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Resources
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.SkipLifecycle
import com.brixavier.tskr.data.*
import com.brixavier.tskr.engine.RecurrenceEngine
import com.brixavier.tskr.model.*
import com.brixavier.tskr.widget.WidgetDataResolver
import com.brixavier.tskr.widget.confirmWidgetOccurrenceCompletion
import java.time.*
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [FailingAlarmManager::class, FailingNotificationManager::class])
class SkipPlatformHostTest {
    // Host tests omit packaged app resources. Supply only the status card's labels.
    private val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
        private val base = baseContext.resources
        private val labels = object : Resources(base.assets, base.displayMetrics, base.configuration) {
            override fun getString(id: Int): String = when (id) {
                R.string.activity_status_channel, R.string.activity_manage_heading,
                R.string.activity_status_generic, R.string.activity_no_timer_status,
                R.string.activity_until_check_in, R.string.activity_status_manage -> "Activity"
                else -> base.getString(id)
            }
        }
        override fun getApplicationContext(): Context = this
        override fun getResources(): Resources = labels
    }
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notifications = Shadow.extract<FailingNotificationManager>(manager)
    private val alarms = Shadow.extract<FailingAlarmManager>(context.getSystemService(AlarmManager::class.java))
    private val originalZone = TimeZone.getDefault()
    private val previous = ReflectionHelpers.getStaticField<ReminderDatabase?>(ReminderDatabase::class.java, "INSTANCE")
    private fun open() = Room.databaseBuilder(context, ReminderDatabase::class.java, "skip-host")
        .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).allowMainThreadQueries().build().also {
            ReflectionHelpers.setStaticField(ReminderDatabase::class.java, "INSTANCE", it)
        }
    private var db = open()
    private val dao get() = db.reminderDao()
    private val clock = Clock.fixed(Instant.parse("2035-01-01T06:00:00Z"), ZoneOffset.UTC)
    private val now = ActivitySessionTime(clock.millis(), 10000, 1)
    private val task = Reminder(id = "series", title = "Run", date = "2035-01-12", time = "09:00",
        createdAtMs = now.epochMs, recurrenceType = "DAILY", notify7Days = true, notify24Hours = true)
    private val row = ReminderOccurrence(id = "old", templateId = task.id, title = task.title,
        date = task.date, time = task.time, notify7Days = true, notify24Hours = true)
    private fun command(target: ReminderOccurrence = row, session: ActivitySession? = null) =
        SkipCommand(target, task, RecurrenceEngine.skipSuccessor(task, target, clock.instant(), clock.zone),
            true, session?.let { ActivitySessionToken(it.id, it.revision) })
    private fun scheduler() = ReminderScheduler(context, db, { now }, { clock.zone }, { clock.millis() })
    private var widgets = 0
    private var retries = 0
    private var failWidget = false
    private fun service() = SkipLifecycle(context, db, { now }, { clock.zone }, scheduler(),
        refreshWidgets = { widgets++; check(!failWidget); true },
        retryWidgets = { retries++ }, retryAlarms = { retries++ })
    private fun intents() = alarms.scheduledAlarms.map { shadowOf(it.operation).savedIntent }
    private fun purposes(id: String) = intents().mapNotNull { AlarmIdentity.parse(it.data) }
        .filter { it.ownerId == id }.map { it.purpose }.sortedBy { it.bit }
    private val stages = listOf(AlarmPurpose.ADVANCE_WEEK, AlarmPurpose.ADVANCE_DAY, AlarmPurpose.DUE)
    private suspend fun drain() = scheduler().drain(awaitStatus = true)
    private fun status() = manager.activeNotifications.singleOrNull { it.tag == "activity-status" }
        ?.notification?.extras?.getString("status_session")
    private suspend fun start(duration: Long?, id: String = row.id) =
        (dao.startActivitySession(id, duration, now.copy(epochMs = now.epochMs - 1000, elapsedRealtimeMs = 9000))
            as StartActivitySessionResult.Started).session

    @Before fun setup() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        notifications.setNotificationsEnabled(true)
    }

    @After fun close() {
        TimeZone.setDefault(originalZone)
        ReflectionHelpers.setStaticField(ReminderDatabase::class.java, "INSTANCE", previous)
        db.close()
    }

    @Test fun allStagesRetireAndWidgetsReadOnlyCommittedRows() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        dao.insertOccurrence(row.copy(id = "unrelated", templateId = null))
        assertTrue(drain())
        assertEquals(stages, purposes(row.id))
        val old = intents().first { AlarmIdentity.parse(it.data)?.ownerId == row.id }
        val delivery = checkNotNull(AlarmDelivery.read(old))
        assertEquals(1, db.alarmDao().claim("occurrence", row.id, delivery.generation, delivery.identity.purpose.bit))
        assertTrue(scheduler().isCurrent(delivery))
        assertFalse(scheduler().isCurrent(delivery.copy(generation = "stale")))
        val tag = ReminderScheduler.notificationTag(delivery.identity)
        manager.notify(tag, 0, Notification())
        manager.notify("unrelated", 0, Notification())
        val outcome = service().skip(command())
        assertFalse(outcome.recoveryNeeded)
        val next = (outcome.transaction as OccurrenceSkip.Applied).successor
        assertTrue(purposes(row.id).isEmpty())
        assertEquals(stages, purposes(next.id))
        assertEquals(stages, purposes("unrelated"))
        assertEquals(listOf("unrelated"), manager.activeNotifications.map { it.tag })
        assertEquals(1, widgets)
        val items = WidgetDataResolver.resolveWidgetState(db, clock = clock).pendingTasks
        assertTrue(items.any { it.occurrenceId == next.id })
        assertFalse(items.any { it.occurrenceId == row.id })
        assertFalse(confirmWidgetOccurrenceCompletion(db, row.id))
        assertFalse(scheduler().isCurrent(delivery))
        assertFalse(scheduler().performAction(delivery, false))
        assertTrue(drain())
        assertEquals(stages, purposes(next.id))
        assertEquals(listOf(next), dao.getOccurrencesForTemplate(task.id).filter { it.isPending() })
    }

    @Test fun rejectionAndRollbackDoNotDrainOrRefresh() = runBlocking {
        val service = service()
        assertEquals(OccurrenceSkip.Missing, service.skip(command()).transaction)
        dao.createReminderWithOccurrence(task, row)
        assertEquals(OccurrenceSkip.Stale, service.skip(command(row.copy(time = "11:00"))).transaction)
        assertEquals(OccurrenceSkip.Reconfirm, service.skip(command().copy(confirmed = false)).transaction)
        dao.update(task.copy(isActive = false))
        assertEquals(OccurrenceSkip.Ineligible, service.skip(command()).transaction)
        dao.update(task)
        val second = row.copy(id = "second")
        dao.insertOccurrence(second)
        assertEquals(OccurrenceSkip.Conflict, service.skip(command()).transaction)
        dao.deleteOccurrence(second)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_next BEFORE INSERT ON reminder_occurrences BEGIN SELECT RAISE(ABORT, 'fixture'); END")
        assertTrue(runCatching { service.skip(command()) }.isFailure)
        assertEquals(row, dao.getOccurrenceById(row.id))
        dao.writeOccurrence(row.copy(status = "SKIPPED", skippedAtMs = now.epochMs))
        assertEquals(OccurrenceSkip.Terminal, service.skip(command()).transaction)
        assertTrue(intents().isEmpty())
        assertEquals(0, widgets + retries)
        assertTrue(checkNotNull(db.alarmDao().state("occurrence", row.id)).dirty)
    }

    @Test fun failedSnoozeCancellationAndRegistrationRecoverAfterReopen() = runBlocking {
        val snoozed = row.copy(snoozedUntilMs = now.epochMs, snoozeCount = 1)
        dao.createReminderWithOccurrence(task, snoozed)
        assertTrue(drain())
        val queued = Intent(intents().single())
        val delivery = checkNotNull(AlarmDelivery.read(queued))
        assertEquals(AlarmPurpose.SNOOZE, delivery.identity.purpose)
        alarms.failCancel = true
        alarms.failSchedule = true
        failWidget = true
        val outcome = service().skip(command(snoozed))
        assertTrue(outcome.recoveryNeeded)
        assertEquals(2, retries)
        val applied = outcome.transaction as OccurrenceSkip.Applied
        assertNull(applied.skipped.snoozedUntilMs)
        assertTrue(checkNotNull(db.alarmDao().state("occurrence", row.id)).dirty)
        assertTrue(checkNotNull(db.alarmDao().state("occurrence", applied.successor.id)).dirty)
        scheduler().receive(queued)
        scheduler().receive(Intent().putExtra(ReminderScheduler.EXTRA_REMINDER_ID, task.id))
        assertFalse(scheduler().isCurrent(delivery))
        assertTrue(manager.activeNotifications.isEmpty())
        db.close()
        db = open()
        alarms.failCancel = false
        alarms.failSchedule = false
        repeat(2) { assertTrue(scheduler().drain(recover = true, awaitStatus = true)) }
        assertTrue(purposes(row.id).isEmpty())
        assertEquals(stages, purposes(applied.successor.id))
        assertEquals(listOf(applied.successor), dao.getPendingOccurrences())
        assertEquals(applied.skipped, dao.getOccurrenceById(row.id))
        val items = WidgetDataResolver.resolveWidgetState(db, clock = clock).pendingTasks
        assertEquals(listOf(applied.successor.id), items.map { it.occurrenceId })
    }

    @Test fun timedStopRetiresTimerAndStatus() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val active = start(600000)
        assertTrue(drain())
        assertEquals(listOf(AlarmPurpose.ACTIVITY_CHECK), purposes(active.id))
        assertEquals(active.id, status())
        val result = service().skip(command(row, active))
        assertFalse(result.recoveryNeeded)
        assertTrue(result.transaction is OccurrenceSkip.Applied)
        assertNull(status())
        assertTrue(purposes(active.id).isEmpty())
        assertEquals(ActivitySessionOutcome.STOPPED, dao.getActivitySession(active.id)?.outcome)
    }

    @Test fun untimedStatusFailureRetriesEvenWithoutTimerLedger() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val active = start(null)
        assertTrue(drain())
        assertEquals(active.id, status())
        notifications.failCancelTag = "activity-status"
        assertTrue(service().skip(command(row, active)).recoveryNeeded)
        assertEquals(1, retries)
        assertEquals(active.id, status())
        notifications.failCancelTag = null
        assertTrue(drain())
        assertNull(status())
        assertEquals(ActivitySessionOutcome.STOPPED, dao.getActivitySession(active.id)?.outcome)
    }

    @Test fun checkDueNotificationFailureKeepsOwnerDirty() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val session = start(500)
        assertTrue(drain())
        val due = checkNotNull(dao.getActiveSession())
        assertEquals(ActivitySessionState.CHECK_DUE, due.state)
        val tag = ReminderScheduler.notificationTag(AlarmIdentity("activity", session.id, AlarmPurpose.ACTIVITY_CHECK))
        assertTrue(manager.activeNotifications.any { it.tag == tag })
        notifications.failCancelTag = tag
        assertTrue(service().skip(command(row, due)).recoveryNeeded)
        assertTrue(checkNotNull(db.alarmDao().state("activity", session.id)).dirty)
        notifications.failCancelTag = null
        assertTrue(drain())
        assertFalse(manager.activeNotifications.any { it.tag == tag })
        assertNull(db.alarmDao().state("activity", session.id))
    }

    @Test fun reminderCleanupRetriesWithoutTouchingUnrelatedSession() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        dao.insertOccurrence(row.copy(id = "other", templateId = null))
        val other = start(null, "other")
        assertTrue(drain())
        val tag = ReminderScheduler.notificationTag(AlarmIdentity("occurrence", row.id, AlarmPurpose.DUE))
        manager.notify(tag, 0, Notification())
        notifications.failCancelTag = tag
        val result = service().skip(command())
        assertTrue(result.recoveryNeeded)
        assertTrue(checkNotNull(db.alarmDao().state("occurrence", row.id)).dirty)
        notifications.failCancelTag = null
        assertTrue(drain())
        assertFalse(manager.activeNotifications.any { it.tag == tag })
        assertEquals(other, dao.getActiveSession())
        assertEquals(other.id, status())
    }

    @Test fun secondSkipBeforeRecoveryRegistersOnlyNewestPendingOwner() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val first = db.skipOccurrence(command(), { now }, { clock.zone }) as OccurrenceSkip.Applied
        val second = db.skipOccurrence(command(first.successor), { now }, { clock.zone }) as OccurrenceSkip.Applied
        assertTrue(drain())
        assertTrue(purposes(first.successor.id).isEmpty())
        assertEquals(stages, purposes(second.successor.id))
        assertEquals(listOf(second.successor), dao.getPendingOccurrences())
    }

    @Test fun delayedRecoveryAfterCommitPreservesReplacementAndLatestEdit() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val active = start(600000)
        assertTrue(drain())
        val applied = db.skipOccurrence(command(row, active), { now }, { clock.zone }) as OccurrenceSkip.Applied
        db.close()
        db = open()
        val edited = applied.successor.copy(time = "14:00", notify7Days = false)
        dao.updateOccurrence(edited)
        val replacement = start(null, edited.id)
        val state = checkNotNull(db.alarmDao().state("occurrence", edited.id))
        assertTrue(drain())
        assertTrue(drain())
        assertEquals(replacement.id, status())
        assertEquals(replacement, dao.getActiveSession())
        assertTrue(purposes(active.id).isEmpty())
        assertEquals(stages.drop(1), purposes(edited.id))
        assertEquals(state.copy(dirty = false), db.alarmDao().state("occurrence", edited.id))
        assertEquals(edited, dao.getOccurrenceById(edited.id))
    }

    @Test fun delayedRecoveryAfterCompletionAndDeletionNeverReplaysSuccessor() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        val applied = db.skipOccurrence(command(), { now }, { clock.zone }) as OccurrenceSkip.Applied
        val completion = dao.completeOccurrenceTransaction(applied.successor.id, now.epochMs) as OccurrenceCompletion.Applied
        val latest = checkNotNull(completion.successor)
        assertTrue(drain())
        assertTrue(purposes(applied.successor.id).isEmpty())
        assertEquals(stages, purposes(latest.id))
        dao.deleteTemplateTransaction(task.id)
        assertTrue(drain())
        assertTrue(intents().isEmpty())
    }

    @Test fun deletionBeforeRecoveryRetiresOldAlarmsWithoutRegisteringDeletedSuccessor() = runBlocking {
        dao.createReminderWithOccurrence(task, row)
        assertTrue(drain())
        val applied = db.skipOccurrence(command(), { now }, { clock.zone }) as OccurrenceSkip.Applied
        dao.deleteTemplateTransaction(task.id)
        assertTrue(drain())
        assertNull(dao.getOccurrenceById(applied.successor.id))
        assertTrue(intents().isEmpty())
    }
}
