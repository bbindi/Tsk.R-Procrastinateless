package com.brixavier.tskr.data.backup

import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupArchiveCodecTest {
    // Public synthetic passphrase for test vectors only.
    private val passphrase get() = "Synth-é🧪".toCharArray()
    private val codec = BackupArchiveCodec()
    private val mixed = BackupFixture.mixed

    @Test fun emptyAndMixedRoundTripAcrossCodecInstances() {
        for (snapshot in listOf(BackupFixture.empty, mixed)) {
            val archive = encode(snapshot)
            assertEquals(BackupResult.Success(snapshot),
                BackupArchiveCodec().decode(archive.inputStream(), passphrase))
        }
        assertTrue(mixed.tasks.map { it.title }.distinct().size < mixed.tasks.size)
        assertEquals(null, mixed.tasks.first { it.id == "task-capture" }.createdAtMs)
    }

    @Test fun protectedArchiveKeepsExplicitAndUnknownSkipEvidence() {
        val old = mixed.occurrences.single { it.id == "occ-moved" }.copy(status = "SKIPPED", completedAtMs = null)
        val snapshot = mixed.copy(sourceRoomSchema = 23, occurrences =
            mixed.occurrences.filterNot { it.id == old.id } + old + old.copy(id = "dated", skippedAtMs = 123456L))
        assertEquals(BackupResult.Success(snapshot), decode(encode(snapshot)))
    }

    @Test fun timedUntimedAndDueSessionsRemainSourceFacts() {
        for (session in listOf(BackupFixture.untimed, BackupFixture.checkDue)) {
            val snapshot = mixed.copy(sessions = mixed.sessions.filter { it.state == "ENDED" } + session)
            assertEquals(BackupResult.Success(snapshot), decode(encode(snapshot)))
        }
    }

    @Test fun successfulEncryptionUsesFreshSaltAndNonce() {
        val a = encode(BackupFixture.empty)
        val b = encode(BackupFixture.empty)
        assertFalse(a.copyOfRange(16, 32).contentEquals(b.copyOfRange(16, 32)))
        assertFalse(a.copyOfRange(32, 44).contentEquals(b.copyOfRange(32, 44)))
    }

    @Test fun portableKdfMatchesIndependentUtf8Vector() {
        val expected = "b8adee9fbd71dfa17315af551ce5083dcfe1085d8214f5a7d4c093fcacb8b339"
        val key = BackupCryptography.deriveKey(passphrase, ByteArray(16) { it.toByte() }, 600_000)
        assertEquals(expected, key.joinToString("") { "%02x".format(it) })
    }

    @Test fun rejectsWrongPassphraseAndTamperedAuthenticatedBytes() {
        val archive = encode(mixed)
        assertEquals(BackupResult.Rejected(BackupError.AUTHENTICATION_FAILED),
            codec.decode(archive.inputStream(), "wrong".toCharArray()))
        for (index in listOf(16, 32, BackupEnvelope.HEADER_BYTES + 3, archive.lastIndex)) {
            val altered = archive.copyOf().apply { this[index] = (this[index].toInt() xor 1).toByte() }
            assertRejected(BackupError.AUTHENTICATION_FAILED, altered)
        }
    }

    @Test fun rejectsMalformedAndUnsupportedEnvelopesBeforeDecryption() {
        val archive = encode(BackupFixture.empty)
        assertRejected(BackupError.UNSUPPORTED_FORMAT, archive.changing(0, 0))
        assertRejected(BackupError.UNSUPPORTED_VERSION, archive.changing(9, 2))
        assertRejected(BackupError.UNSUPPORTED_ENCRYPTION, archive.changing(10, 2))
        assertRejected(BackupError.UNSUPPORTED_ENCRYPTION, archive.changing(11, 2))
        val excessWork = archive.copyOf().apply { ByteBuffer.wrap(this).putInt(12, Int.MAX_VALUE) }
        assertRejected(BackupError.UNSUPPORTED_ENCRYPTION, excessWork)
        val emptyBody = archive.copyOf().apply { ByteBuffer.wrap(this).putInt(44, 0) }
        assertRejected(BackupError.CORRUPT_ARCHIVE, emptyBody)
        val excessBody = archive.copyOf().apply { ByteBuffer.wrap(this).putInt(44, Int.MAX_VALUE) }
        assertRejected(BackupError.LIMIT_EXCEEDED, excessBody)
        assertRejected(BackupError.CORRUPT_ARCHIVE, archive.copyOf(12))
        assertRejected(BackupError.CORRUPT_ARCHIVE, archive.copyOf(archive.size - 1))
        assertRejected(BackupError.CORRUPT_ARCHIVE, archive + byteArrayOf(0))
    }

    @Test fun rejectsUnsupportedAndIllFormedAuthenticatedPayload() {
        val payload = BackupPayloadCodec.encode(BackupFixture.empty)
        assertRejected(BackupError.UNSUPPORTED_VERSION, seal(payload.changing(3, 3)))
        assertRejected(BackupError.MALFORMED_RECORDS, seal(payload.copyOf(5)))
        assertRejected(BackupError.MALFORMED_RECORDS, seal(payload.changing(8, 0xff.toByte())))
        assertRejected(BackupError.MALFORMED_RECORDS, seal(payload + byteArrayOf(0)))
        val oversized = payload.copyOf().apply { ByteBuffer.wrap(this).putInt(4, Int.MAX_VALUE) }
        assertRejected(BackupError.LIMIT_EXCEEDED, seal(oversized))
        val oversizedCollection = payload.copyOf().apply { ByteBuffer.wrap(this).putInt(25, 20_001) }
        assertRejected(BackupError.LIMIT_EXCEEDED, seal(oversizedCollection))
    }

    @Test fun rejectsDuplicateAndMissingOwnersWithAuthenticatedInput() {
        val duplicate = mixed.copy(tasks = mixed.tasks + mixed.tasks.first())
        assertRejected(BackupError.DUPLICATE_RECORD, seal(BackupPayloadCodec.encode(duplicate)))
        rejectSnapshot(BackupError.INVALID_RELATIONSHIP, mixed.copy(tasks = mixed.tasks.drop(1)))
        rejectSnapshot(BackupError.INVALID_RELATIONSHIP, mixed.copy(plans = emptyList()))
        rejectSnapshot(BackupError.INVALID_RELATIONSHIP, mixed.copy(planSteps =
            listOf(mixed.planSteps.single().copy(planId = "missing"))))
        rejectSnapshot(BackupError.INVALID_RELATIONSHIP, mixed.copy(workPeriods = emptyList()))
    }

    @Test fun rejectsInvalidScheduleRecurrenceAndReminderOwnership() {
        val task = mixed.tasks.first()
        rejectSnapshot(BackupError.UNSUPPORTED_DOMAIN_STATE, mixed.copy(tasks =
            listOf(task.copy(time = null)) + mixed.tasks.drop(1)))
        val occurrence = mixed.occurrences.first()
        rejectSnapshot(BackupError.UNSUPPORTED_DOMAIN_STATE, mixed.copy(occurrences =
            listOf(occurrence.copy(nominalRecurrenceDate = "2026-12-12")) + mixed.occurrences.drop(1)))
        rejectSnapshot(BackupError.UNSUPPORTED_DOMAIN_STATE, mixed.copy(occurrences =
            listOf(occurrence.copy(date = null, time = null)) + mixed.occurrences.drop(1)))
        rejectSnapshot(BackupError.INVALID_RELATIONSHIP, mixed.copy(alarmRecovery =
            listOf(mixed.alarmRecovery.first().copy(ownerId = "missing"))))
        rejectSnapshot(BackupError.UNSUPPORTED_DOMAIN_STATE, mixed.copy(alarmRecovery =
            listOf(mixed.alarmRecovery.first().copy(ownerId = "occ-capture"))))
    }

    @Test fun rejectsUnsupportedWorkPeriodAndConflictingActiveSessions() {
        val period = mixed.workPeriods.first()
        rejectSnapshot(BackupError.UNSUPPORTED_DOMAIN_STATE, mixed.copy(workPeriods =
            listOf(period.copy(endLocal = "2026-12-01")) + mixed.workPeriods.drop(1)))
        rejectSnapshot(BackupError.UNSUPPORTED_DOMAIN_STATE, mixed.copy(sessions =
            mixed.sessions + BackupFixture.untimed.copy(id = "second-active")))
        rejectSnapshot(BackupError.INVALID_RELATIONSHIP, mixed.copy(sessions =
            listOf(BackupFixture.checkDue.copy(occurrenceId = "missing"))))
    }

    @Test fun rejectsResourceAbuseAndReportsIoFailure() {
        val tooManyTasks = mixed.copy(tasks = List(BackupLimits.RECORDS_PER_COLLECTION + 1) { mixed.tasks.first() })
        rejectSnapshot(BackupError.LIMIT_EXCEEDED, tooManyTasks)
        val longText = "é".repeat(BackupLimits.TEXT_BYTES / 2 + 1)
        rejectSnapshot(BackupError.LIMIT_EXCEEDED, mixed.copy(planNotes =
            listOf(mixed.planNotes.single().copy(content = longText))))
        val oversizedPayload = mixed.copy(planNotes = List(33) { index ->
            mixed.planNotes.single().copy(id = "note-$index", content = "a".repeat(BackupLimits.TEXT_BYTES))
        })
        rejectSnapshot(BackupError.LIMIT_EXCEEDED, oversizedPayload)
        assertEquals(BackupResult.Rejected(BackupError.INVALID_PASSPHRASE), codec.encode(mixed, charArrayOf()))
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException()
        }
        assertEquals(BackupResult.Rejected(BackupError.IO_FAILURE), codec.decode(broken, passphrase))
    }

    private fun seal(payload: ByteArray): ByteArray {
        val envelope = BackupEnvelope.random(SecureRandom(), payload.size)
        val header = envelope.header()
        return header + BackupCryptography.cipher(Cipher.ENCRYPT_MODE, passphrase, envelope, header).doFinal(payload)
    }

    private fun encode(snapshot: BackupSnapshot): ByteArray =
        (codec.encode(snapshot, passphrase) as BackupResult.Success).value

    private fun decode(archive: ByteArray) = codec.decode(archive.inputStream(), passphrase)
    private fun assertRejected(error: BackupError, archive: ByteArray) =
        assertEquals(BackupResult.Rejected(error), decode(archive))
    private fun rejectSnapshot(error: BackupError, snapshot: BackupSnapshot) =
        assertEquals(BackupResult.Rejected(error), codec.encode(snapshot, passphrase))
    private fun ByteArray.changing(index: Int, value: Byte) = copyOf().apply { this[index] = value }
}
