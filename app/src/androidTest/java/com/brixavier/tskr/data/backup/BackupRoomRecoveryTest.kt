package com.brixavier.tskr.data.backup

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.data.readPersonalInsights
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.widget.WidgetDataResolver
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRoomRecoveryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val password = "Synthetic Room recovery".toCharArray()

    @Test fun rejectsCompletedHistoryPlansAndWritesAfterPreview() = runBlocking {
        val source = source(mixed())
        for (sql in listOf(
            """INSERT INTO plans VALUES('existing','Keep','','',NULL,'ACTIVE',1,
                'PERSONAL','AUTOMATIC','SLATE','CATEGORY',NULL)""",
            """INSERT INTO reminder_occurrences VALUES('existing',NULL,'Keep','NORMAL','2026-12-10',
                '10:00','COMPLETED',NULL,'',NULL,0,0,0,NULL,0,NULL,NULL,NULL)""",
            """INSERT INTO reminder_occurrences VALUES('existing',NULL,'Keep','NORMAL',NULL,
                NULL,'PENDING',NULL,'',NULL,0,0,0,NULL,0,NULL,NULL,NULL)""",
        )) {
            withDatabase { db ->
                db.withTransaction { db.openHelper.writableDatabase.execSQL(sql) }
                val before = db.readBackupSnapshot()
                assertEquals(RecoveryResult.Failed(RecoveryFailure.NONEMPTY_DESTINATION),
                    engine(db).recover(source, password) { error("Unexpected preview") })
                val after = db.readBackupSnapshot().copy(createdAtMs = before.createdAtMs)
                assertEquals(before, after)
            }
        }
        withDatabase { db ->
            val raced = engine(db).recover(source, password) {
                db.withTransaction {
                    db.openHelper.writableDatabase.execSQL(
                        "INSERT INTO activity_sessions VALUES('retained','deleted','ENDED',NULL,1,NULL,NULL,NULL,NULL,2,'STOPPED',0)")
                }
                it
            }
            assertEquals(RecoveryResult.Failed(RecoveryFailure.NONEMPTY_DESTINATION), raced)
            assertEquals(listOf("retained"), db.readBackupSnapshot().sessions.map { it.id })
        }
    }

    @Test fun emptyArchiveDoesNotInventDataAndMetadataAloneIsEligible() = runBlocking {
        withDatabase { db ->
            db.withTransaction {
                db.openHelper.writableDatabase.execSQL(
                    "INSERT INTO alarm_state VALUES('occurrence','orphan','old-generation',0,0,0,NULL)")
            }
            assertTrue(db.isFreshRestoreDestination())
            val empty = BackupSnapshot("2.2.0", 22, 1)
            assertEquals(RecoveryResult.Committed(false, false), engine(db).recover(source(empty), password) { it })
            assertTrue(db.isFreshRestoreDestination())
            assertTrue(db.alarmDao().state("occurrence", "orphan")!!.dirty)
        }
    }

    @Test fun midTransactionFailureRollsBackParentsChildrenAndLedger() = runBlocking {
        val snapshot = mixed()
        withDatabase { db ->
            db.withTransaction {
                db.openHelper.writableDatabase.execSQL("""
                    CREATE TRIGGER fail_restore BEFORE INSERT ON plan_steps
                    BEGIN SELECT RAISE(ABORT, 'synthetic restore fault'); END
                """.trimIndent())
            }
            assertEquals(RecoveryResult.Failed(RecoveryFailure.DATABASE),
                engine(db).recover(source(snapshot), password) { it })
            assertTrue(db.isFreshRestoreDestination())
            assertTrue(db.alarmDao().dirty(1).isEmpty())
        }
        withDatabase { db ->
            val bad = snapshot.copy(occurrences = snapshot.occurrences.map { it.copy(planId = "missing") })
            val job = Job()
            try {
                assertTrue(runCatching { db.restoreFreshSnapshot(bad, job) }.isFailure)
            } finally {
                job.complete()
            }
            assertTrue(db.isFreshRestoreDestination())
            assertTrue(db.alarmDao().dirty(1).isEmpty())
        }
    }

    @Test fun restoresCanonicalProjectionsAndInvalidatesAllThreeKindsOfImportedActiveSession() = runBlocking {
        val original = mixed()
        val active = original.sessions.single { it.state == "CHECK_DUE" }
        for (variant in listOf(active, active.copy(state = "WORKING"),
            active.copy(state = "WORKING", estimatedDurationMs = null, checkDeadlineMs = null))) {
            withDatabase { db ->
                val archive = original.copy(sessions = original.sessions.map { if (it.id == active.id) variant else it })
                val capture = async { db.reminderDao().observePendingUnscheduledTasks().first { it.isNotEmpty() } }
                assertEquals(RecoveryResult.Committed(false, false),
                    engine(db).recover(source(archive), password) { it })
                val actual = db.readBackupSnapshot().copy(createdAtMs = archive.createdAtMs)
                val restored = actual.sessions.single { it.id == active.id }
                assertEquals(variant.copy(state = "ENDED", endedAtMs = restored.endedAtMs, outcome = "INVALIDATED"), restored)
                assertEquals(archive.copy(sessions = actual.sessions), actual)
                assertNull(db.reminderDao().getActiveSession())
                assertEquals("CHECK_DUE", active.state)
                assertEquals("bkp-loose", withTimeout(10_000) { capture.await() }.single().occurrenceId)
                assertEquals("bkp-plan", db.reminderDao().getAllPlansFlow().first().single().id)
                val plan = db.reminderDao().getPlanProgress("bkp-plan")
                assertEquals(1, plan.totalTasks)
                assertTrue(db.reminderDao().getStepsForPlan("bkp-plan").single().isCompleted)
                val insights = db.readPersonalInsights(InsightsPeriod.ALL_TIME)
                assertEquals(1, insights.outstanding.looseEnds)
                assertEquals(1, insights.recordedCompletions.retainedWithoutCompletionTime)
                assertTrue(WidgetDataResolver.resolveWidgetState(db).pendingTasks.any { it.title == "Sample series" })
                val calendar = db.workPeriodDao().observeCalendarPeriods("2026-12-11", "2026-12-12").first()
                assertEquals("bkp-period", calendar.single().period.occurrenceId)
                assertEquals("bkp-done", db.reminderDao().getCompletedOccurrencesFlow().first().single().id)
                assertFalse(db.isFreshRestoreDestination())
                assertEquals(RecoveryResult.Failed(RecoveryFailure.NONEMPTY_DESTINATION),
                    engine(db).recover(source(archive), password) { error("Repeat cannot be confirmed") })
            }
        }
    }

    @Test fun durableReplayProtectionAndFutureAlarmsSurviveDatabaseReopen() = runBlocking {
        val file = "i04-synthetic-${UUID.randomUUID()}.db"
        val snapshot = futureRecoveryFixture(mixed())
        fun open() = Room.databaseBuilder(context, ReminderDatabase::class.java, file)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
        val initial = open()
        try {
            assertEquals(RecoveryResult.Committed(true, false),
                engine(initial, reconcile = { error("Injected post-commit scheduling failure") })
                    .recover(source(snapshot), password) { it })
            assertTrue(initial.alarmDao().dirty(1).isNotEmpty())
        } finally {
            initial.close()
        }
        val reopened = open()
        val due = AlarmIdentity("occurrence", "bkp-occ", AlarmPurpose.DUE)
        val snoozedAdvance = AlarmIdentity("occurrence", "bkp-occ", AlarmPurpose.ADVANCE_WEEK)
        val advance = AlarmIdentity("occurrence", "i04-point", AlarmPurpose.ADVANCE_WEEK)
        val pendingDue = AlarmIdentity("occurrence", "i04-point", AlarmPurpose.DUE)
        val snooze = AlarmIdentity("occurrence", "bkp-occ", AlarmPurpose.SNOOZE)
        val unscheduled = AlarmIdentity("occurrence", "bkp-loose", AlarmPurpose.DUE)
        val completed = AlarmIdentity("occurrence", "bkp-done", AlarmPurpose.DUE)
        val activity = AlarmIdentity("activity", "bkp-active", AlarmPurpose.ACTIVITY_CHECK)
        val periodAlarms = listOf(AlarmPurpose.WORK_PERIOD_START, AlarmPurpose.WORK_PERIOD_CHECK_IN,
            AlarmPurpose.WORK_PERIOD_END).map { AlarmIdentity(it.name, "i04-timed", it) }
        val ids = listOf(due, snoozedAdvance, advance, pendingDue, snooze, unscheduled, completed, activity) + periodAlarms
        try {
            val scheduler = ReminderScheduler(context, reopened)
            val originalReceipt = reopened.alarmDao().state(due.kind, due.ownerId)!!
            val history = context.getSystemService(NotificationManager::class.java)
            assertTrue(scheduler.drain())
            assertTrue(ReminderScheduler(context, reopened).drain(recover = true))
            assertEquals(originalReceipt.generation, reopened.alarmDao().state(due.kind, due.ownerId)!!.generation)
            assertEquals(AlarmPurpose.DUE.bit,
                reopened.alarmDao().state(due.kind, due.ownerId)!!.published and AlarmPurpose.DUE.bit)
            assertNull(token(due))
            assertTrue(history.activeNotifications.none { it.tag == ReminderScheduler.notificationTag(due) })
            assertNull(token(snoozedAdvance)) // A pending snooze suppresses ordinary stages for this owner.
            assertNotNull(token(advance))
            assertNotNull(token(pendingDue))
            assertNotNull(token(snooze))
            assertTrue(periodAlarms.all { token(it) != null })
            assertNull(token(unscheduled))
            assertNull(token(completed))
            assertNull(token(activity))
            assertTrue(reopened.alarmDao().dirty(1).isEmpty())
        } finally {
            val alarmManager = context.getSystemService(android.app.AlarmManager::class.java)
            for (id in ids) token(id)?.let { alarmManager.cancel(it); it.cancel() }
            reopened.close()
            check(context.deleteDatabase(file))
        }
    }

    private fun token(id: AlarmIdentity): PendingIntent? = PendingIntent.getBroadcast(
        context, 0, Intent(context, AlarmReceiver::class.java).setData(id.uri())
            .setAction("com.brixavier.tskr.DELIVER_ALARM_V1"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
    )

    private suspend fun mixed(): BackupSnapshot {
        var snapshot: BackupSnapshot? = null
        withDatabase { db -> db.populateExportFixture(); snapshot = db.readBackupSnapshot() }
        return checkNotNull(snapshot)
    }

    private fun source(snapshot: BackupSnapshot): BackupSource {
        val bytes = (BackupArchiveCodec().encode(snapshot, password) as BackupResult.Success).value
        return BackupSource { bytes.inputStream() }
    }

    private fun engine(db: ReminderDatabase, reconcile: suspend () -> Boolean = { true }) =
        BackupRecovery({ db.isFreshRestoreDestination() }, { snapshot, job -> db.restoreFreshSnapshot(snapshot, job) },
            reconcile, { true })

    private suspend fun withDatabase(test: suspend (ReminderDatabase) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
        try {
            test(db)
        } finally {
            db.close()
        }
    }
}

internal fun futureRecoveryFixture(snapshot: BackupSnapshot): BackupSnapshot {
    val today = LocalDate.now()
    val day = today.plusDays(16).toString()
    val timed = today.plusDays(3).toString()
    val occurrence = snapshot.occurrences.first { it.id == "bkp-occ" }
    val period = snapshot.occurrences.first { it.id == "bkp-period" }
    return snapshot.copy(
        tasks = snapshot.tasks.map { if (it.id == "bkp-series" || it.id == "bkp-template") it.copy(date = day) else it },
        occurrences = snapshot.occurrences.map {
            if (it.id == occurrence.id) it.copy(date = day, nominalRecurrenceDate = today.plusDays(15).toString(),
                snoozedUntilMs = ZonedDateTime.now().plusDays(2).toInstant().toEpochMilli()) else it
        } + listOf(
            period.copy(id = "i04-timed"),
            occurrence.copy(id = "i04-point", templateId = null, date = day, snoozedUntilMs = null,
                snoozeCount = 0, nominalRecurrenceDate = null),
        ),
        workPeriods = snapshot.workPeriods + BackupWorkPeriod("i04-timed", "TIMED", "${timed}T09:00", "${timed}T12:00"),
        periodReminders = snapshot.periodReminders + listOf(
            BackupPeriodReminder("i04-timed", "START", "${timed}T09:00"),
            BackupPeriodReminder("i04-timed", "CHECK_IN", "${timed}T10:00"),
            BackupPeriodReminder("i04-timed", "END", "${timed}T12:00"),
        ),
        alarmRecovery = snapshot.alarmRecovery.filter { it.ownerKind != "TEMPLATE" && it.stage != "SNOOZE" },
    )
}
