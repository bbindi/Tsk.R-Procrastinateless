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
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRoomExportTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = Clock.fixed(Instant.ofEpochMilli(1800000000000), ZoneOffset.UTC)
    private val password get() = "Synthetic Room export".toCharArray()

    @Test fun emptyAndMixedSnapshotsExportWithoutChangingRowsOrAlarms() = runBlocking {
        withDatabase { database ->
            val empty = database.readBackupSnapshot(clock)
            assertEquals(BackupSnapshot("2.2.0", 22, clock.millis()), empty)
            database.populate()
            val original = database.readBackupSnapshot(clock)
            val ledger = database.alarmDao().state("occurrence", "bkp-occ")
            val session = database.reminderDao().getActiveSession()
            val alarmIntent = Intent(context, AlarmReceiver::class.java)
                .setAction("com.brixavier.tskr.DELIVER_ALARM_V1")
                .setData(AlarmIdentity("occurrence", "bkp-occ", AlarmPurpose.DUE).uri())
            val notifications = context.getSystemService(NotificationManager::class.java)
            val notificationKeys = notifications.activeNotifications.map { it.key }.toSet()
            val existingIntent = Intent(alarmIntent).setData(
                AlarmIdentity("occurrence", "bkp-occ", AlarmPurpose.ADVANCE_WEEK).uri()
            )
            val existing = PendingIntent.getBroadcast(context, 0, existingIntent, PendingIntent.FLAG_IMMUTABLE)
            try {
                assertNull(pending(alarmIntent))
                assertEquals("bkp-plan", original.tasks.first { it.id == "bkp-series" }.planId)
                assertEquals(listOf("bkp-capture", "bkp-series", "bkp-template"), original.tasks.map { it.id })
                assertNull(original.tasks.first().createdAtMs)
                assertNull(original.occurrences.first { it.id == "bkp-loose" }.date)
                assertEquals("2026-12-12", original.occurrences.first { it.id == "bkp-occ" }.nominalRecurrenceDate)
                assertEquals("2026-12-13", original.occurrences.first { it.id == "bkp-occ" }.date)
                assertEquals("[x] Synthetic item", original.occurrences.first { it.id == "bkp-occ" }.checklist)
                assertEquals(1800000000200L, original.occurrences.first { it.id == "bkp-occ" }.snoozedUntilMs)
                assertTrue(original.planNotes.single().content.contains("🧪"))
                assertTrue(original.planSteps.single().isCompleted)
                assertEquals("2026-12-12", original.workPeriods.single().endLocal)
                assertEquals("2026-12-12T16:00", original.periodReminders.single().localTime)
                assertEquals(setOf("CHECK_DUE", "ENDED"), original.sessions.map { it.state }.toSet())
                assertEquals(
                    setOf(
                        BackupAlarmRecovery("OCCURRENCE", "bkp-occ", "DUE", "PUBLISHED", null),
                        BackupAlarmRecovery("OCCURRENCE", "bkp-occ", "SNOOZE", "CLAIMED", null),
                        BackupAlarmRecovery("WORK_PERIOD", "bkp-period", "END", "SKIPPED", null),
                        BackupAlarmRecovery("TEMPLATE", "bkp-template", "SNOOZE", null, 1800000000300L),
                    ), original.alarmRecovery.toSet(),
                )
                val bytes = ByteArrayOutputStream()
                val destination = object : BackupDestination {
                    override fun openOutput() = bytes
                    override fun openReadBack() = bytes.toByteArray().inputStream()
                    override fun discardNewDocument() = true
                }
                val result = BackupExport({ database.readBackupSnapshot(clock) },
                    java.io.File(context.noBackupFilesDir, "portable-backup-export"), clock)
                    .export(password) { destination }
                assertEquals(BackupExportResult.Completed(bytes.size().toLong(), true), result)
                assertEquals(BackupResult.Success(original),
                    BackupArchiveCodec().decode(bytes.toByteArray().inputStream(), password))
                assertEquals(original, database.readBackupSnapshot(clock))
                assertEquals(ledger, database.alarmDao().state("occurrence", "bkp-occ"))
                assertEquals(session, database.reminderDao().getActiveSession())
                assertEquals(notificationKeys, notifications.activeNotifications.map { it.key }.toSet())
                assertNull(pending(alarmIntent))
                assertEquals(existing, pending(existingIntent))
            } finally {
                existing.cancel()
            }
        }
    }

    @Test fun snapshotNeverSeesHalfOfConcurrentPlanEditAndRemainsStableAfterLaterWrites() = runBlocking {
        withDatabase { database ->
            database.populate()
            val before = database.readBackupSnapshot(clock)
            val firstUpdate = CompletableDeferred<Unit>()
            val commit = CompletableDeferred<Unit>()
            val writer = async {
                database.withTransaction {
                    val sql = database.openHelper.writableDatabase
                    sql.execSQL("UPDATE plans SET name='Changed' WHERE id='bkp-plan'")
                    firstUpdate.complete(Unit)
                    commit.await()
                    sql.execSQL("UPDATE plan_note_sections SET title='Changed note' WHERE planId='bkp-plan'")
                }
            }
            withTimeout(10_000) { firstUpdate.await() }
            val started = CompletableDeferred<Unit>()
            val reader = async {
                started.complete(Unit)
                database.readBackupSnapshot(clock)
            }
            withTimeout(10_000) { started.await() }
            assertFalse(reader.isCompleted)
            commit.complete(Unit)
            writer.await()
            val after = reader.await()
            validateBackupSnapshot(after)
            assertEquals("Changed", after.plans.single().name)
            assertEquals("Changed note", after.planNotes.single().title)
            assertEquals("Sample plan", before.plans.single().name)
            assertEquals("Sample note", before.planNotes.single().title)
        }
    }

    @Test fun largeCanonicalTextFailsWithoutTruncatingOrSelectingDocument() = runBlocking {
        withDatabase { database ->
            database.populate()
            val original = "é".repeat(BackupLimits.TEXT_BYTES / 2 + 1)
            database.withTransaction {
                database.openHelper.writableDatabase.execSQL(
                    "UPDATE plan_note_sections SET content=? WHERE id='bkp-note'", arrayOf(original))
            }
            assertEquals(BackupExportResult.Failed(BackupExportError.ARCHIVE, BackupError.LIMIT_EXCEEDED),
                localBackupExport(context, database).export(password) { error("Oversize cannot open a destination") })
            assertEquals(original, database.reminderDao().getNoteSectionById("bkp-note")?.content)
        }
    }

    private fun pending(intent: Intent): PendingIntent? = PendingIntent.getBroadcast(
        context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
    )

    private suspend fun withDatabase(test: suspend (ReminderDatabase) -> Unit) {
        val database = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
        try {
            test(database)
        } finally {
            database.close()
        }
    }

    private suspend fun ReminderDatabase.populate() = withTransaction {
        val sql = openHelper.writableDatabase
        sql.execSQL("""INSERT INTO plans VALUES('bkp-plan','Sample plan','','',NULL,'ACTIVE',1,
            'PERSONAL','AUTOMATIC','SLATE','CATEGORY',NULL)""")
        sql.execSQL("""INSERT INTO reminders VALUES('bkp-series','Sample series','2026-12-12','10:00',1,
            'IMPORTANT','','[ ] Synthetic item','','WEEKLY',1,1,0,1,'bkp-plan','SAT',
            'DAY_OF_MONTH','SPECIFIC_DATE','','',0,2)""")
        sql.execSQL("""INSERT INTO reminders VALUES('bkp-capture','Sample unscheduled',NULL,NULL,1,
            'NORMAL','','','','NONE',1,0,0,0,NULL,'','DAY_OF_MONTH','SPECIFIC_DATE','','',0,NULL)""")
        sql.execSQL("""INSERT INTO reminders VALUES('bkp-template','Sample legacy','2026-12-14','10:00',1,
            'NORMAL','','','','NONE',1,0,0,0,NULL,'','DAY_OF_MONTH','SPECIFIC_DATE','','',0,NULL)""")
        sql.execSQL("""INSERT INTO reminder_occurrences VALUES('bkp-occ','bkp-series','Sample series',
            'IMPORTANT','2026-12-13','11:00','PENDING',NULL,'[x] Synthetic item',1800000000200,
            1,0,1,'bkp-plan',1,'2026-12-12',NULL)""")
        sql.execSQL("""INSERT INTO reminder_occurrences VALUES('bkp-loose','bkp-capture','Sample unscheduled',
            'NORMAL',NULL,NULL,'PENDING',NULL,'',NULL,0,0,0,NULL,0,NULL,NULL)""")
        sql.execSQL("""INSERT INTO reminder_occurrences VALUES('bkp-period',NULL,'Sample period',
            'NORMAL',NULL,NULL,'PENDING',NULL,'',NULL,0,0,0,'bkp-plan',0,NULL,NULL)""")
        sql.execSQL("""INSERT INTO reminder_occurrences VALUES('bkp-done',NULL,'Sample history',
            'NORMAL','2026-12-10','10:00','COMPLETED',NULL,'',NULL,0,0,0,NULL,0,NULL,NULL)""")
        sql.execSQL("""INSERT INTO plan_note_sections VALUES('bkp-note','bkp-plan','Sample note',
            '{"v":1,"blocks":[{"type":"p","text":"Sample 🧪"}]}',0,1,2)""")
        sql.execSQL("INSERT INTO plan_steps VALUES('bkp-step','bkp-plan','Sample step',1,0,1,2)")
        sql.execSQL("INSERT INTO work_periods VALUES('bkp-period','DATE_ONLY','2026-12-11','2026-12-12')")
        sql.execSQL("INSERT INTO work_period_reminders VALUES('bkp-period','END','2026-12-12T16:00',NULL)")
        sql.execSQL("""INSERT INTO activity_sessions VALUES('bkp-active','bkp-occ','CHECK_DUE',1,
            1800000000000,100,1800000000100,1200,3,NULL,NULL,7)""")
        sql.execSQL("""INSERT INTO activity_sessions VALUES('bkp-ended','bkp-deleted','ENDED',NULL,
            10,NULL,NULL,NULL,NULL,20,'STOPPED',0)""")
        sql.execSQL("UPDATE alarm_state SET claimed=12,published=4 WHERE kind='occurrence' AND ownerId='bkp-occ'")
        sql.execSQL("UPDATE alarm_state SET legacySnoozeMs=1800000000300 WHERE kind='template' AND ownerId='bkp-template'")
        sql.execSQL("UPDATE alarm_state SET published=256 WHERE kind='WORK_PERIOD_END' AND ownerId='bkp-period'")
    }
}
