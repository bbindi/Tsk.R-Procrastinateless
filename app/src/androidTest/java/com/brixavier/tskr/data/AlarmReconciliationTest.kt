package com.brixavier.tskr.data

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.scheduler.AlarmDelivery
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class AlarmReconciliationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun intent(id: AlarmIdentity) = Intent(context, AlarmReceiver::class.java)
        .setAction("com.brixavier.tskr.DELIVER_ALARM_V1").setData(id.uri())

    private fun pending(id: AlarmIdentity): PendingIntent? = PendingIntent.getBroadcast(
        context, 0, intent(id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
    )

    @Test fun collidingLegacyIdsHaveIndependentPlatformTokens() {
        assertEquals(ReminderScheduler.getRequestCode("Aa", ReminderScheduler.STAGE_DUE_NOW),
            ReminderScheduler.getRequestCode("BB", ReminderScheduler.STAGE_DUE_NOW))
        val a = AlarmIdentity("occurrence", "Aa", AlarmPurpose.DUE)
        val b = AlarmIdentity("occurrence", "BB", AlarmPurpose.DUE)
        val snooze = a.copy(purpose = AlarmPurpose.SNOOZE)
        assertEquals(a, AlarmIdentity.parse(a.uri()))
        assertEquals(a.copy(ownerId = "a/b ?"), AlarmIdentity.parse(a.copy(ownerId = "a/b ?").uri()))
        val tokens = listOf(a, b, snooze).map {
            PendingIntent.getBroadcast(context, 0, intent(it), PendingIntent.FLAG_IMMUTABLE)
        }
        try {
            assertEquals(3, tokens.toSet().size)
            pending(a)!!.cancel()
            assertNull(pending(a))
            assertEquals(tokens[1], pending(b))
            assertEquals(tokens[2], pending(snooze))
        } finally {
            tokens.forEach { it.cancel() }
        }
    }

    @Test fun interruptedCommitReplacementDuplicateAndDeletionConverge() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
        val base = LocalDateTime.now().plusDays(2).withSecond(0).withNano(0)
        fun epoch(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        var now = System.currentTimeMillis()
        val scheduler = ReminderScheduler(context, db) { now }
        val dao = db.reminderDao()
        val ledger = db.alarmDao()
        val row = ReminderOccurrence(id = "g02-isolated", title = "Synthetic reconciliation",
            date = base.toLocalDate().toString(), time = base.toLocalTime().toString())
        val id = AlarmIdentity("occurrence", row.id, AlarmPurpose.DUE)
        suspend fun state() = checkNotNull(ledger.state(id.kind, id.ownerId))
        try {
            dao.insertOccurrence(row)
            val initial = state()
            assertTrue(initial.dirty)
            assertNull(pending(id))
            coroutineScope {
                val first = async { scheduler.drain() }
                val second = async { scheduler.drain() }
                assertTrue(first.await())
                assertTrue(second.await())
            }
            assertNotNull(pending(id))
            assertFalse(state().dirty)
            assertEquals(initial.generation, state().generation)
            dao.updateOccurrenceChecklist(row.id, "[x] Keep")
            assertEquals(initial.generation, state().generation)
            val moved = base.plusDays(1)
            dao.rescheduleOccurrence(row.id, moved.toLocalDate(), moved.toLocalTime())
            val afterMove = state()
            assertNotEquals(initial.generation, afterMove.generation)
            assertTrue(afterMove.dirty)
            now = epoch(base)
            scheduler.receive(intent(id).putExtra(AlarmDelivery.EXTRA_GENERATION, initial.generation)
                .putExtra(AlarmDelivery.EXTRA_TRIGGER_MS, epoch(base)))
            assertEquals(0, state().claimed)
            assertFalse(scheduler.performAction(AlarmDelivery(id, initial.generation), snooze = false))
            scheduler.drain()
            now = epoch(moved)
            val due = intent(id).putExtra(AlarmDelivery.EXTRA_GENERATION, afterMove.generation)
                .putExtra(AlarmDelivery.EXTRA_TRIGGER_MS, now)
            coroutineScope {
                val first = async { scheduler.receive(due) }
                val second = async { scheduler.receive(due) }
                first.await()
                second.await()
            }
            assertEquals(AlarmPurpose.DUE.bit, state().published)
            assertEquals("[x] Keep", dao.getOccurrenceById(row.id)!!.subTasksRaw)
            dao.deleteOccurrence(dao.getOccurrenceById(row.id)!!)
            assertTrue(state().dirty)
            scheduler.drain()
            assertNull(pending(id))
            assertNull(ledger.state(id.kind, id.ownerId))
            assertFalse(scheduler.performAction(AlarmDelivery(id, afterMove.generation), snooze = true))
        } finally {
            pending(id)?.cancel()
            context.getSystemService(NotificationManager::class.java).cancel(ReminderScheduler.notificationTag(id), 0)
            db.close()
        }
    }

    @Test fun chosenSnoozeAndMoveConsumeOnlyTheCurrentAlert() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
        val dao = db.reminderDao()
        val start = LocalDateTime.now().plusDays(1).withSecond(0).withNano(0)
        val now = System.currentTimeMillis()
        val scheduler = ReminderScheduler(context, db) { now }
        val row = ReminderOccurrence(id = "g03-alert", title = "Synthetic alert",
            date = start.toLocalDate().toString(), time = start.toLocalTime().toString(),
            nominalRecurrenceDate = start.toLocalDate().toString(), subTasksRaw = "[x] Keep")
        val id = AlarmIdentity("occurrence", row.id, AlarmPurpose.DUE)
        try {
            dao.insertOccurrence(row)
            val current = db.alarmDao().state(id.kind, id.ownerId)!!
            db.alarmDao().claim(id.kind, id.ownerId, current.generation, id.purpose.bit)
            val alert = AlarmDelivery(id, current.generation)
            val until = now + 900_000L
            assertTrue(scheduler.performAction(alert, snooze = true, snoozeUntilMs = until))
            assertEquals(row.copy(snoozedUntilMs = until, snoozeCount = 1), dao.getOccurrenceById(row.id))
            val target = start.plusDays(2)
            assertFalse(scheduler.moveFromAlert(alert, target.toLocalDate(), target.toLocalTime()))
            val snoozeId = id.copy(purpose = AlarmPurpose.SNOOZE)
            val snoozed = db.alarmDao().state(id.kind, id.ownerId)!!
            db.alarmDao().claim(id.kind, id.ownerId, snoozed.generation, snoozeId.purpose.bit)
            assertTrue(scheduler.moveFromAlert(AlarmDelivery(snoozeId, snoozed.generation), target.toLocalDate(), target.toLocalTime()))
            assertEquals(row.copy(date = target.toLocalDate().toString(), time = target.toLocalTime().toString(), snoozeCount = 1),
                dao.getOccurrenceById(row.id))
        } finally {
            dao.getOccurrenceById(row.id)?.let { dao.deleteOccurrence(it) }
            scheduler.reconcile()
            db.close()
        }
    }

    @Test fun templateOnlySnoozePersistsWithoutAnOccurrence() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
        val dao = db.reminderDao()
        val ledger = db.alarmDao()
        val id = AlarmIdentity("template", "g02-template", AlarmPurpose.DUE)
        val snooze = id.copy(purpose = AlarmPurpose.SNOOZE)
        val now = System.currentTimeMillis()
        val scheduler = ReminderScheduler(context, db) { now }
        val template = Reminder(id = id.ownerId, title = "Synthetic template", date = "2037-01-01", time = "12:00")
        try {
            dao.insertReminder(template)
            val initial = ledger.state(id.kind, id.ownerId)!!
            ledger.claim(id.kind, id.ownerId, initial.generation, id.purpose.bit)
            assertTrue(scheduler.performAction(AlarmDelivery(id, initial.generation), snooze = true))
            val current = ledger.state(id.kind, id.ownerId)!!
            assertEquals(now + 300_000L, current.legacySnoozeMs)
            assertNotEquals(initial.generation, current.generation)
            assertEquals(template, dao.getReminderById(template.id))
            assertTrue(dao.getOccurrencesForTemplate(template.id).isEmpty())
            pending(snooze)!!.cancel()
            assertTrue(scheduler.drain(recover = true))
            assertNotNull(pending(snooze))
            assertFalse(scheduler.performAction(AlarmDelivery(id, initial.generation), snooze = true))
            dao.deleteReminder(template)
            assertTrue(scheduler.drain())
            assertNull(pending(snooze))
        } finally {
            pending(id)?.cancel()
            pending(snooze)?.cancel()
            db.close()
        }
    }

    @Test fun liveObsoleteAlarmsStaySilentAfterOccurrenceChanges() = runBlocking {
        val db = ReminderDatabase.getDatabase(context)
        val dao = db.reminderDao()
        val scheduler = ReminderScheduler(context)
        val notifications = context.getSystemService(NotificationManager::class.java)
        assertTrue(notifications.areNotificationsEnabled())
        val ids = listOf("moved", "completed", "deleted", "replaced").map {
            AlarmIdentity("occurrence", "g02-live-$it", AlarmPurpose.SNOOZE)
        }
        val now = System.currentTimeMillis()
        val oldDeadline = now + 12_000L
        try {
            dao.insertOccurrences(ids.map {
                ReminderOccurrence(id = it.ownerId, title = "Synthetic obsolete alarm", date = "2037-01-01", time = "12:00")
            })
            ids.forEach { dao.snoozeOccurrenceNotification(it.ownerId, oldDeadline, now) }
            scheduler.reconcile()
            assertTrue(ids.all { pending(it) != null })
            val stale = db.alarmDao().state("occurrence", ids.last().ownerId)!!
            dao.rescheduleOccurrence(ids[0].ownerId, java.time.LocalDate.parse("2037-01-02"), java.time.LocalTime.NOON)
            dao.completeOccurrenceTransaction(ids[1].ownerId)
            dao.deleteOccurrence(dao.getOccurrenceById(ids[2].ownerId)!!)
            dao.snoozeOccurrenceNotification(ids[3].ownerId, now + 120_000L, now)
            scheduler.reconcile()
            assertTrue(ids.take(3).all { pending(it) == null })
            assertNotNull(pending(ids.last()))
            assertFalse(scheduler.performAction(AlarmDelivery(ids.last(), stale.generation), snooze = false))
            val legacy = PendingIntent.getBroadcast(context,
                ReminderScheduler.getRequestCode(ids.last().ownerId, ReminderScheduler.STAGE_DUE_NOW),
                Intent(context, AlarmReceiver::class.java)
                    .putExtra(ReminderScheduler.EXTRA_OCCURRENCE_ID, ids.last().ownerId),
                PendingIntent.FLAG_IMMUTABLE)
            try {
                legacy.send()
                delay((oldDeadline - System.currentTimeMillis()).coerceAtLeast(0) + 3_000)
                val tags = ids.map(ReminderScheduler::notificationTag).toSet()
                assertTrue(notifications.activeNotifications.none { it.tag in tags })
                assertEquals(0, db.alarmDao().state("occurrence", ids.last().ownerId)!!.claimed)
            } finally {
                legacy.cancel()
            }
        } finally {
            ids.forEach { id -> dao.getOccurrenceById(id.ownerId)?.let { dao.deleteOccurrence(it) } }
            scheduler.reconcile()
        }
    }

    @Test fun liveDueAndAdvanceStagesPostActualNotifications() = runBlocking {
        val db = ReminderDatabase.getDatabase(context)
        val dao = db.reminderDao()
        val scheduler = ReminderScheduler(context)
        val notifications = context.getSystemService(NotificationManager::class.java)
        assertTrue(notifications.areNotificationsEnabled())
        assertTrue(context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
        val due = LocalDateTime.now().plusMinutes(2).withSecond(0).withNano(0)
        val fixtures = listOf(
            Triple(AlarmPurpose.DUE, due, Reminder.PRIORITY_NORMAL),
            Triple(AlarmPurpose.DUE, due, Reminder.PRIORITY_IMPORTANT),
            Triple(AlarmPurpose.ADVANCE_DAY, due.plusHours(24), Reminder.PRIORITY_NORMAL),
            Triple(AlarmPurpose.ADVANCE_WEEK, due.plusDays(7), Reminder.PRIORITY_NORMAL)
        ).mapIndexed { index, (purpose, date, priority) ->
            val id = "g02-live-stage-$index"
            val occurrence = ReminderOccurrence(id = id, title = "G02 live stage $index", priority = priority,
                date = date.toLocalDate().toString(), time = date.toLocalTime().toString(),
                notify7Days = purpose == AlarmPurpose.ADVANCE_WEEK,
                notify24Hours = purpose == AlarmPurpose.ADVANCE_DAY, notifyDueNow = purpose == AlarmPurpose.DUE)
            AlarmIdentity("occurrence", id, purpose) to occurrence
        }
        try {
            dao.insertOccurrences(fixtures.map { it.second })
            scheduler.reconcile()
            val tags = fixtures.map { ReminderScheduler.notificationTag(it.first) }.toSet()
            withTimeout(160_000) {
                while (!notifications.activeNotifications.map { it.tag }.containsAll(tags)) delay(250)
            }
            for ((identity, _) in fixtures) {
                assertEquals(identity.purpose.bit, db.alarmDao().state(identity.kind, identity.ownerId)!!.published)
            }
        } finally {
            fixtures.forEach { (_, occurrence) -> dao.deleteOccurrence(occurrence) }
            scheduler.reconcile()
        }
    }

    @Test fun liveSnoozePostsAnActualNotification() = runBlocking {
        val db = ReminderDatabase.getDatabase(context)
        val dao = db.reminderDao()
        val scheduler = ReminderScheduler(context)
        val notifications = context.getSystemService(NotificationManager::class.java)
        assertTrue("Grant POST_NOTIFICATIONS before running this live test", notifications.areNotificationsEnabled())
        assertTrue("Grant exact alarm access before running this live test",
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
        val id = AlarmIdentity("occurrence", "g02-live-snooze", AlarmPurpose.SNOOZE)
        val row = ReminderOccurrence(id = id.ownerId, title = "G02 live synthetic snooze",
            date = "2037-01-01", time = "12:00")
        try {
            dao.insertOccurrence(row)
            val now = System.currentTimeMillis()
            dao.snoozeOccurrenceNotification(row.id, now + 5_000, now)
            scheduler.reconcile()
            withTimeout(75_000) {
                while (notifications.activeNotifications.none { it.tag == ReminderScheduler.notificationTag(id) }) delay(250)
            }
            val state = db.alarmDao().state(id.kind, id.ownerId)!!
            assertEquals(id.purpose.bit, state.published)
            assertEquals(row.date, dao.getOccurrenceById(row.id)!!.date)
            dao.updateOccurrence(dao.getOccurrenceById(row.id)!!.copy(notify24Hours = true))
            scheduler.reconcile()
            assertEquals(id.purpose.bit, db.alarmDao().state(id.kind, id.ownerId)!!.published)
            assertNull(pending(id))
        } finally {
            dao.getOccurrenceById(row.id)?.let { dao.deleteOccurrence(it) }
            scheduler.reconcile()
        }
    }
}
