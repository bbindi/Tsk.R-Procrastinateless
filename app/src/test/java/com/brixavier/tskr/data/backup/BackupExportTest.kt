package com.brixavier.tskr.data.backup

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupExportTest {
    @get:Rule val folder = TemporaryFolder()
    private val clock = Clock.fixed(Instant.parse("2026-12-19T01:02:03Z"), ZoneOffset.UTC)
    private val passphrase get() = "Synthetic export fixture".toCharArray()

    @Test fun verifiedExportRecoversAbandonedStagingAndPreservesPreviousBackup() = runBlocking {
        val directory = folder.newFolder()
        val orphan = File(directory, "archive-23.part").apply { writeBytes(byteArrayOf(1)) }
        val prior = File(directory, "previous.tskrbackup").apply { writeBytes(byteArrayOf(3, 4)) }
        val destination = FakeDestination()
        val engine = engine(directory, BackupFixture.mixed)
        val result = engine.export(passphrase) { filename ->
            assertEquals("TskR-Backup-2026-12-19-010203.tskrbackup", filename)
            assertFalse(orphan.exists())
            val stage = directory.listFiles()!!.single { it.name.endsWith(".stage") }
            assertEquals("TSKRBAK!", stage.inputStream().use { String(it.readNBytes(8), Charsets.US_ASCII) })
            assertFalse(stage.readBytes().toString(Charsets.UTF_8).contains("Synthetic — café"))
            destination
        }
        val bytes = destination.bytes()
        assertEquals(BackupExportResult.Completed(bytes.size.toLong(), true), result)
        assertEquals(BackupResult.Success(BackupFixture.mixed), BackupArchiveCodec().decode(bytes.inputStream(), passphrase))
        assertArrayEquals(byteArrayOf(3, 4), prior.readBytes())
        assertEquals(listOf(prior), directory.listFiles()!!.toList())
        assertFalse(destination.discarded)
    }

    @Test fun identicalSnapshotsUseFreshSaltAndNonceAndPermitLimitedVerification() = runBlocking {
        val directory = folder.newFolder()
        val engine = engine(directory)
        val a = FakeDestination(allowRead = false)
        val b = FakeDestination()
        assertEquals(false, (engine.export(passphrase) { a } as BackupExportResult.Completed).verifiedReadBack)
        assertEquals(true, (engine.export(passphrase) { b } as BackupExportResult.Completed).verifiedReadBack)
        assertFalse(a.bytes().copyOfRange(16, 32).contentEquals(b.bytes().copyOfRange(16, 32)))
        assertFalse(a.bytes().copyOfRange(32, 44).contentEquals(b.bytes().copyOfRange(32, 44)))
        assertTrue(directory.listFiles()!!.isEmpty())
    }

    @Test fun pickerCancellationAndBusyExportReleaseTheSharedGuard() = runBlocking {
        val directory = folder.newFolder()
        val engine = engine(directory)
        val enteredPicker = CompletableDeferred<Unit>()
        val picker = CompletableDeferred<BackupDestination?>()
        val first = async { engine.export(passphrase) { enteredPicker.complete(Unit); picker.await() } }
        enteredPicker.await()
        assertEquals(BackupExportResult.AlreadyRunning,
            engine(directory).export(passphrase) { error("Unexpected second picker") })
        picker.complete(null)
        assertEquals(BackupExportResult.Cancelled(false, false), first.await())
        assertTrue(directory.listFiles()!!.isEmpty())
        assertTrue(engine.export(passphrase) { FakeDestination() } is BackupExportResult.Completed)
    }

    @Test fun structuredCancellationBeforePickerNeverCreatesExternalDocument() = runBlocking {
        val directory = folder.newFolder()
        val enteredSnapshot = CompletableDeferred<Unit>()
        val engine = BackupExport({ enteredSnapshot.complete(Unit); awaitCancellation() }, directory)
        val job = async { engine.export(passphrase) { error("No picker on cancelled snapshot") } }
        enteredSnapshot.await()
        job.cancelAndJoin()
        assertEquals(BackupExportState.Finished(BackupExportResult.Cancelled(false, false)), engine.state.value)
        assertTrue(directory.listFiles()!!.isEmpty())
    }

    @Test fun cancellationAfterWritingBeginsDiscardsOnlyTheSelectedDocument() = runBlocking {
        val directory = folder.newFolder()
        val old = File(directory, "previous.tskrbackup").apply { writeBytes(byteArrayOf(7)) }
        val enteredWrite = CompletableDeferred<Unit>()
        val continueWrite = java.util.concurrent.CountDownLatch(1)
        val destination = FakeDestination(write = {
            enteredWrite.complete(Unit)
            check(continueWrite.await(15, java.util.concurrent.TimeUnit.SECONDS))
        })
        val engine = engine(directory)
        val job = async { engine.export(passphrase) { destination } }
        enteredWrite.await()
        job.cancel()
        continueWrite.countDown()
        job.join()
        assertEquals(BackupExportState.Finished(BackupExportResult.Cancelled(false, false)), engine.state.value)
        assertTrue(destination.discarded)
        assertArrayEquals(byteArrayOf(7), old.readBytes())
        assertEquals(listOf(old), directory.listFiles()!!.toList())
    }

    @Test fun writeAndCloseFailuresAndUnavailableDestinationAreNotSuccess() = runBlocking {
        val directory = folder.newFolder()
        val engine = engine(directory)
        val badWrite = FakeDestination(remove = false, write = { throw IOException() })
        assertEquals(BackupExportResult.Failed(BackupExportError.DESTINATION_WRITE, destinationMayRemain = true),
            engine.export(passphrase) { badWrite })
        assertTrue(badWrite.discarded)
        val closing = FakeDestination(close = { throw IOException() })
        assertEquals(BackupExportResult.Failed(BackupExportError.DESTINATION_WRITE),
            engine.export(passphrase) { closing })
        assertTrue(closing.discarded)
        assertEquals(BackupExportResult.Failed(BackupExportError.DESTINATION_UNAVAILABLE),
            engine.export(passphrase) { FakeDestination(allowWrite = false) })
        assertEquals(BackupExportResult.Failed(BackupExportError.DESTINATION_PERMISSION, destinationMayRemain = true),
            engine.export(passphrase) { throw SecurityException() })
        assertTrue(directory.listFiles()!!.isEmpty())
    }

    @Test fun corruptedOrTruncatedDestinationFailsReadBack() = runBlocking {
        val directory = folder.newFolder()
        val engine = engine(directory)
        for (mutation in listOf<(ByteArray) -> ByteArray>(
            { it.copyOf(it.size - 1) }, { it.apply { this[20] = (this[20].toInt() xor 1).toByte() } },
            { it + byteArrayOf(0) },
        )) {
            val destination = FakeDestination(read = mutation)
            assertEquals(BackupExportResult.Failed(BackupExportError.DESTINATION_VERIFICATION),
                engine.export(passphrase) { destination })
            assertTrue(destination.discarded)
            assertTrue(directory.listFiles()!!.isEmpty())
        }
    }

    @Test fun stagingFaultInvalidPassphraseAndOversizeFailBeforePicker() = runBlocking {
        val unavailable = folder.newFile()
        assertEquals(BackupExportResult.Failed(BackupExportError.STAGING),
            engine(unavailable).export(passphrase) { error("No destination on staging failure") })
        val directory = folder.newFolder()
        assertEquals(BackupExportResult.Failed(BackupExportError.ARCHIVE, BackupError.INVALID_PASSPHRASE),
            engine(directory).export(charArrayOf()) { error("No destination on invalid passphrase") })
        val oversized = BackupFixture.mixed.copy(planNotes = List(33) { index ->
            BackupFixture.mixed.planNotes.single().copy(id = "large-$index", content = "a".repeat(BackupLimits.TEXT_BYTES))
        })
        assertEquals(BackupExportResult.Failed(BackupExportError.ARCHIVE, BackupError.LIMIT_EXCEEDED),
            engine(directory, oversized).export(passphrase) { error("No destination on oversize") })
        assertTrue(directory.listFiles()!!.isEmpty())
    }

    private fun engine(directory: File, data: BackupSnapshot = BackupFixture.empty) = BackupExport({ data }, directory, clock)

    private class FakeDestination(
        private val allowRead: Boolean = true,
        private val allowWrite: Boolean = true,
        private val remove: Boolean = true,
        private val write: () -> Unit = {},
        private val close: () -> Unit = {},
        private val read: (ByteArray) -> ByteArray = { it },
    ) : BackupDestination {
        private val output = ByteArrayOutputStream()
        var discarded = false
            private set
        fun bytes(): ByteArray = output.toByteArray()
        override fun openOutput(): OutputStream? = if (!allowWrite) null else object : OutputStream() {
            override fun write(value: Int) = error("Bulk write expected")
            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                output.write(bytes, offset, length)
                write()
            }
            override fun close() { this@FakeDestination.close.invoke() }
        }
        override fun openReadBack() = if (allowRead) read(bytes()).inputStream() else null
        override fun discardNewDocument(): Boolean {
            discarded = true
            return remove
        }
    }
}
