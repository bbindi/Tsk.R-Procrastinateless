package com.brixavier.tskr.data.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.data.ReminderDatabase
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SkipHistoryBackupHostTest {
    private val clock = Clock.fixed(Instant.ofEpochMilli(BackupFixture.NOW), ZoneOffset.UTC)
    private fun database() = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(), ReminderDatabase::class.java
    ).allowMainThreadQueries().addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
    private val db = database()
    private val codec = BackupArchiveCodec()
    private val mixed = BackupFixture.mixed
    private val skipped = mixed.occurrences.single { it.id == "occ-moved" }.copy(
        status = "SKIPPED", completedAtMs = null, skippedAtMs = clock.millis() - 1234
    )
    private val snapshot = mixed.copy(sourceRoomSchema = 23,
        occurrences = mixed.occurrences.filterNot { it.id == skipped.id } +
            skipped + skipped.copy(id = "legacy", skippedAtMs = null))

    @After fun close() = db.close()

    private fun decode(bytes: ByteArray): BackupResult<BackupSnapshot> =
        (codec.read(bytes.inputStream()) as BackupResult.Success).value.use { codec.decode(it) }

    // Valid standard envelope around an independently supplied positional payload.
    private fun standard(payload: ByteArray): ByteArray {
        val body = ByteBuffer.allocate(14).put("TSKRSTD!".toByteArray()).putShort(1)
            .putInt(payload.size).array() + payload
        return body + MessageDigest.getInstance("SHA-256").digest(body)
    }

    @Test fun v1SkippedHistoryRestoresWithoutInventingAnInstant() = runBlocking {
        // Frozen V1 stream with a detached historical SKIPPED occurrence.
        val payload = Base64.getDecoder().decode("AAAAAQAAAAUzLjAuMAAAABYAAAGiZYvyAAAAAAAAAAABAAAAA29sZAAAAAAEVGFzawAAAAZOT1JNQUwBAAAACjIwMjYtMTItMDEBAAAABTA2OjAwAAAAB1NLSVBQRUQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA==")
        val historical = (decode(standard(payload)) as BackupResult.Success).value
        assertNull(historical.occurrences.single().skippedAtMs)
        db.restoreFreshSnapshot(historical, Job(), clock)
        val row = requireNotNull(db.reminderDao().getOccurrenceById("old"))
        assertEquals("SKIPPED", row.status)
        assertNull(row.skippedAtMs)
        assertNull(row.completedAtMs)
        assertNull(db.alarmDao().state("occurrence", row.id))
    }

    @Test fun v2RoomExportAndFreshRestoreKeepExactHistoryAndExcludeAlarmReplay() = runBlocking {
        validateBackupSnapshot(snapshot)
        db.restoreFreshSnapshot(snapshot, Job(), clock)
        val exported = db.readBackupSnapshot(clock)
        assertEquals(23, exported.sourceRoomSchema)
        assertEquals(2, ByteBuffer.wrap(BackupPayloadCodec.encode(exported)).int)
        assertEquals(skipped, exported.occurrences.single { it.id == skipped.id })
        val archive = (codec.encodeStandard(exported) as BackupResult.Success).value
        val decoded = (decode(archive) as BackupResult.Success).value
        assertEquals(exported, decoded)
        val target = database()
        try {
            target.restoreFreshSnapshot(decoded, Job(), clock)
            val dao = target.reminderDao()
            val history = requireNotNull(dao.getOccurrenceById(skipped.id))
            assertEquals(skipped.skippedAtMs, history.skippedAtMs)
            assertEquals(skipped.planId, history.planId)
            assertEquals(skipped.nominalRecurrenceDate, history.nominalRecurrenceDate)
            assertEquals(skipped.date, history.date)
            assertNull(requireNotNull(dao.getOccurrenceById("legacy")).skippedAtMs)
            assertNull(target.alarmDao().state("occurrence", history.id))
            assertTrue(target.alarmDao().hasPendingOccurrence(requireNotNull(history.templateId)))
            assertFalse(dao.getPendingOccurrences().any { it.id == history.id })
            assertNull(dao.restoreOccurrenceTransaction(history.id))
            val series = requireNotNull(dao.getReminderById(requireNotNull(history.templateId)))
            dao.updateReminderTransaction(series.copy(time = "12:15"), java.time.LocalDate.of(2026, 12, 14))
            assertEquals(history, dao.getOccurrenceById(history.id))
        } finally {
            target.close()
        }
    }

    @Test fun invalidOutcomesAndAlarmClaimsNeverReachRestore() = runBlocking {
        for (bad in listOf(
            skipped.copy(status = "PENDING"), skipped.copy(status = "COMPLETED"),
            skipped.copy(completedAtMs = 1), skipped.copy(skippedAtMs = -1),
            skipped.copy(skippedAtMs = Long.MAX_VALUE)
        )) {
            val invalid = snapshot.copy(occurrences = snapshot.occurrences.map { if (it.id == bad.id) bad else it })
            assertTrue(decode(standard(BackupPayloadCodec.encode(invalid))) is BackupResult.Rejected)
        }
        val noSuccessor = snapshot.copy(
            occurrences = snapshot.occurrences.filterNot { it.id == "occ-snoozed" },
            alarmRecovery = snapshot.alarmRecovery.filterNot { it.ownerId == "occ-snoozed" }
        )
        assertTrue(decode(standard(BackupPayloadCodec.encode(noSuccessor))) is BackupResult.Rejected)
        val replay = snapshot.copy(alarmRecovery = snapshot.alarmRecovery +
            BackupAlarmRecovery("OCCURRENCE", skipped.id, "DUE", "CLAIMED", null))
        assertTrue(decode(standard(BackupPayloadCodec.encode(replay))) is BackupResult.Rejected)
        assertTrue(db.isFreshRestoreDestination())
    }

    @Test fun failedAndCancelledRestorePreserveFreshDestination() = runBlocking {
        validateBackupSnapshot(snapshot)
        // The default INSERT policy must still abort a duplicate canonical key.
        val duplicate = snapshot.copy(occurrences = snapshot.occurrences + skipped)
        assertTrue(runCatching { db.restoreFreshSnapshot(duplicate, Job(), clock) }.isFailure)
        assertTrue(db.isFreshRestoreDestination())
        val cancelled = Job().apply { cancel() }
        assertTrue(runCatching { db.restoreFreshSnapshot(snapshot, cancelled, clock) }.isFailure)
        assertTrue(db.isFreshRestoreDestination())
        db.openHelper.writableDatabase.execSQL("""CREATE TRIGGER abort_history BEFORE INSERT ON reminder_occurrences
            WHEN NEW.skippedAtMs IS NOT NULL BEGIN SELECT RAISE(ABORT, 'test rollback'); END""")
        assertTrue(runCatching { db.restoreFreshSnapshot(snapshot, Job(), clock) }.isFailure)
        assertTrue(db.isFreshRestoreDestination())
        assertNull(db.alarmDao().state("occurrence", "occ-1"))
    }
}
