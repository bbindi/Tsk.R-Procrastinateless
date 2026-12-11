package com.brixavier.tskr.data

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.model.*
import com.brixavier.tskr.scheduler.AlarmDelivery
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkPeriodAlarmTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val platform = context.getSystemService(NotificationManager::class.java)
    private val startPurpose = AlarmPurpose.WORK_PERIOD_START
    private val checkPurpose = AlarmPurpose.WORK_PERIOD_CHECK_IN
    private val endPurpose = AlarmPurpose.WORK_PERIOD_END

    private fun identity(id: String, purpose: AlarmPurpose) = AlarmIdentity(purpose.name, id, purpose)

    private fun open() = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
        .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()

    private suspend fun ReminderDatabase.seed(id: String) {
        reminderDao().insertOccurrence(ReminderOccurrence(id = id, title = "C-04 $id",
            date = "2037-01-01", time = "12:00", subTasksRaw = "[x] Progress"))
    }

    private suspend fun ReminderDatabase.set(
        id: String, range: WorkPeriod, config: WorkPeriodReminderConfig, clock: Clock
    ): WorkPeriodResult = workPeriodDao().configure(id, checkNotNull(workPeriodDao().schedule(id)),
        range, config, clock, authorizeConversion = true)

    private suspend fun ReminderDatabase.state(id: String, purpose: AlarmPurpose): AlarmState =
        checkNotNull(alarmDao().state(purpose.name, id))

    private suspend fun ReminderDatabase.wake(
        scheduler: ReminderScheduler, id: String, purpose: AlarmPurpose, trigger: Long
    ) {
        scheduler.receive(Intent("com.brixavier.tskr.DELIVER_ALARM_V1").setData(identity(id, purpose).uri())
            .putExtra(AlarmDelivery.EXTRA_GENERATION, state(id, purpose).generation)
            .putExtra(AlarmDelivery.EXTRA_TRIGGER_MS, trigger))
    }

    @Test fun conversionActionsAndZoneGapPreserveOccurrenceAndAcknowledgement() = runBlocking {
        val db = open()
        val id = "c04-zone"
        var zone: ZoneId = ZoneOffset.UTC
        val start = LocalDateTime.parse("2027-03-14T02:30")
        val end = start.plusHours(2)
        val range = WorkPeriod.Timed(start, end)
        var now = start.toInstant(ZoneOffset.UTC).toEpochMilli() - 60_000
        val scheduler = ReminderScheduler(context, db, zone = { zone }, clock = { now })
        fun clock() = Clock.fixed(Instant.ofEpochMilli(now), zone)
        try {
            db.seed(id)
            val session = (db.reminderDao().startActivitySession(id, null,
                ActivitySessionTime(now, 1_000, 1)) as StartActivitySessionResult.Started).session
            val dao = db.workPeriodDao()
            val point = checkNotNull(dao.schedule(id))
            val config = WorkPeriodReminderConfig(startEnabled = true, checkIn = start.plusHours(1))
            assertEquals(WorkPeriodResult.Conflict, dao.configure(id, point, range, config, clock()))
            assertEquals(WorkPeriodResult.Success, db.set(id, range, config, clock()))
            assertEquals(WorkPeriodResult.Conflict, dao.configure(id, point, range, config, clock(), true))
            assertNull(db.reminderDao().snoozeOccurrenceNotification(id, now + 30_000, now))
            assertTrue(scheduler.drain())
            assertNull(db.alarmDao().state("occurrence", id))
            val initialStart = db.state(id, startPurpose)
            val initialEnd = db.state(id, endPurpose)
            now = start.toInstant(ZoneOffset.UTC).toEpochMilli()
            db.wake(scheduler, id, startPurpose, now)
            assertEquals(startPurpose.bit, db.state(id, startPurpose).published)
            zone = ZoneId.of("America/New_York")
            assertTrue(scheduler.drain(recover = true))
            assertEquals(range, dao.get(id))
            assertEquals(WorkPeriodIssue.START_IN_GAP, dao.owner(id)?.state(clock())?.issue)
            assertNull(dao.reminder(id, WorkPeriodReminderPurpose.END)?.resolvedMs)
            assertNotEquals(initialEnd.generation, db.state(id, endPurpose).generation)
            assertFalse(scheduler.isCurrent(AlarmDelivery(identity(id, startPurpose), initialStart.generation)))
            zone = ZoneOffset.UTC
            assertTrue(scheduler.drain(recover = true))
            assertEquals(startPurpose.bit, db.state(id, startPurpose).published)
            assertEquals(end.toInstant(ZoneOffset.UTC).toEpochMilli(),
                dao.reminder(id, WorkPeriodReminderPurpose.END)?.resolvedMs)
            val before = checkNotNull(dao.schedule(id))
            assertEquals(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_POINT_SCHEDULE),
                dao.convertToPoint(id, before, start, clock(), true))
            val next = end.plusHours(1)
            assertEquals(WorkPeriodResult.Success, dao.convertToPoint(id, before, next, clock(), true))
            assertTrue(scheduler.drain())
            assertEquals(next.toLocalTime().toString(), db.reminderDao().getOccurrenceById(id)?.time)
            assertEquals("[x] Progress", db.reminderDao().getOccurrenceById(id)?.subTasksRaw)
            assertEquals(session, db.reminderDao().getActiveSession())
            assertNull(dao.get(id))
            assertNull(db.alarmDao().state(endPurpose.name, id))
            assertNotNull(db.alarmDao().state("occurrence", id))
        } finally {
            db.reminderDao().getOccurrenceById(id)?.let { db.reminderDao().deleteOccurrence(it) }
            scheduler.drain()
            db.close()
        }
    }

    @Test fun reconstructionDistinguishesMissedPurposesAndKeepsSnoozePastExpiry() = runBlocking {
        val db = open()
        val id = "c04-recovery"
        val start = LocalDateTime.parse("2027-04-12T08:00")
        val check = start.plusHours(1)
        val end = start.plusHours(2)
        val range = WorkPeriod.Timed(start, end)
        fun epoch(local: LocalDateTime) = local.toInstant(ZoneOffset.UTC).toEpochMilli()
        var now = epoch(check) + 1
        val clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
        val scheduler = ReminderScheduler(context, db, zone = { ZoneOffset.UTC }, clock = { now })
        try {
            db.seed(id)
            assertEquals(WorkPeriodResult.Success, db.set(id, range,
                WorkPeriodReminderConfig(startEnabled = true, checkIn = check), clock))
            assertTrue(scheduler.drain(recover = true))
            assertNotEquals(0, db.state(id, checkPurpose).published)
            db.wake(scheduler, id, checkPurpose, epoch(check))
            assertEquals(0, db.state(id, checkPurpose).claimed)
            db.wake(scheduler, id, startPurpose, epoch(start))
            val startState = db.state(id, startPurpose)
            val alert = AlarmDelivery(identity(id, startPurpose), startState.generation)
            val until = epoch(end.plusMinutes(5))
            assertTrue(scheduler.performAction(alert, snooze = true, snoozeUntilMs = until))
            assertFalse(scheduler.performAction(alert, snooze = false))
            now = until
            assertTrue(scheduler.drain(recover = true))
            db.wake(scheduler, id, startPurpose, until)
            db.wake(scheduler, id, endPurpose, epoch(end))
            assertEquals(startPurpose.bit, db.state(id, startPurpose).published)
            assertEquals(endPurpose.bit, db.state(id, endPurpose).published)
            assertEquals(range, db.workPeriodDao().get(id))
            assertTrue(db.reminderDao().getOccurrenceById(id)!!.isPending())
            val endAlert = AlarmDelivery(identity(id, endPurpose), db.state(id, endPurpose).generation)
            assertTrue(scheduler.performAction(endAlert, snooze = false))
            assertFalse(scheduler.performAction(endAlert, snooze = true))
            assertEquals(range, db.workPeriodDao().get(id))
            assertTrue(db.reminderDao().getOccurrenceById(id)!!.isCompleted())
        } finally {
            db.reminderDao().getOccurrenceById(id)?.let { db.reminderDao().deleteOccurrence(it) }
            scheduler.drain()
            db.close()
        }
    }

    @Test fun actualAlarmManagerPostsAllPurposesAndSnooze() = runBlocking {
        val db = ReminderDatabase.getDatabase(context)
        val id = "c04-live"
        val scheduler = ReminderScheduler(context)
        val zone = ZoneId.systemDefault()
        val local = LocalDateTime.now(zone)
        val start = local.plusSeconds(12)
        val check = start.plusSeconds(18)
        val end = check.plusSeconds(18)
        suspend fun awaitNotice(purpose: AlarmPurpose) = withTimeout(110_000) {
            val tag = ReminderScheduler.notificationTag(identity(id, purpose))
            while (platform.activeNotifications.none { it.tag == tag }) delay(250)
        }
        try {
            db.seed(id)
            assertEquals(WorkPeriodResult.Success, db.set(id, WorkPeriod.Timed(start, end),
                WorkPeriodReminderConfig(startEnabled = true, checkIn = check), Clock.systemDefaultZone()))
            scheduler.reconcile()
            awaitNotice(startPurpose)
            val alert = AlarmDelivery(identity(id, startPurpose), db.state(id, startPurpose).generation)
            assertIsStarted(scheduler.startFromPeriod(alert, null))
            assertTrue(scheduler.performAction(alert, snooze = true, snoozeUntilMs = System.currentTimeMillis() + 8_000))
            awaitNotice(startPurpose)
            awaitNotice(checkPurpose)
            awaitNotice(endPurpose)
            assertEquals(endPurpose.bit, db.state(id, endPurpose).published)
            assertEquals(id, db.reminderDao().getActiveSession()?.occurrenceId)
        } finally {
            db.reminderDao().getOccurrenceById(id)?.let { db.reminderDao().deleteOccurrence(it) }
            scheduler.reconcile()
        }
    }

    @Test fun rangeEditsAndEarlyCompletionSuppressObsoletePlatformDelivery() = runBlocking {
        val db = ReminderDatabase.getDatabase(context)
        val id = "c04-edit"
        val periods = db.workPeriodDao()
        val scheduler = ReminderScheduler(context)
        val zone = ZoneId.systemDefault()
        val start = LocalDateTime.now(zone).plusSeconds(20)
        val first = WorkPeriod.Timed(start, start.plusMinutes(2))
        val revised = WorkPeriod.Timed(start.plusMinutes(2), start.plusMinutes(4))
        val clock = Clock.systemDefaultZone()
        try {
            db.seed(id)
            val config = WorkPeriodReminderConfig(startEnabled = true, checkIn = start.plusMinutes(1))
            assertEquals(WorkPeriodResult.Success, db.set(id, first, config, clock))
            assertTrue(scheduler.drain())
            val stale = db.state(id, startPurpose)
            val before = checkNotNull(periods.schedule(id))
            assertEquals(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_REMINDER_CONFIGURATION),
                periods.configure(id, before, revised, config, clock))
            assertEquals(WorkPeriodResult.Success, periods.configure(id, before, revised,
                config.copy(checkIn = null), clock))
            assertTrue(scheduler.drain())
            assertNotEquals(stale.generation, db.state(id, startPurpose).generation)
            assertFalse(scheduler.performAction(AlarmDelivery(identity(id, startPurpose), stale.generation), false))
            assertNull(db.alarmDao().state(checkPurpose.name, id))
            db.reminderDao().completeOccurrenceTransaction(id)
            assertTrue(scheduler.drain())
            assertEquals(revised, periods.get(id))
            assertTrue(db.reminderDao().getOccurrenceById(id)!!.isCompleted())
            val until = start.atZone(zone).toInstant().toEpochMilli() - System.currentTimeMillis()
            delay(until.coerceAtLeast(0) + 2_000)
            assertTrue(platform.activeNotifications.none { it.tag?.contains("/$id/") == true })
        } finally {
            db.reminderDao().getOccurrenceById(id)?.let { db.reminderDao().deleteOccurrence(it) }
            scheduler.reconcile()
        }
    }

    private fun assertIsStarted(result: StartActivitySessionResult) {
        assertTrue(result is StartActivitySessionResult.Started)
    }
}
