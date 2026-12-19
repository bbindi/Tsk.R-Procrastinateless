package com.brixavier.tskr.data.backup

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OptionalBackupProtectionTest {
    @get:Rule val temporary = TemporaryFolder()
    private val codec = BackupArchiveCodec()
    private val password get() = "I02 compatibility fixture".toCharArray()

    @Test fun formatsPreserveSameRecordsAndLegacyFixtureIsStillReadable() {
        val legacy = "54534B5242414B2100010101000927C0000102030405060708090A0B0C0D0E0F101112131415161718191A1B0000004D" +
            "3A07478725A06147B27BFB318A901ABDB47BA4CFB7EA4CA7CD786682D44787E4449FF93D64F2B1310123" +
            "F72B58B8224A1D862B7B5A56F20A343F62F61CC0C1DCE1CCC09004616881F8DF6488C5"
        val bytes = legacy.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        load(bytes).use {
            assertEquals(BackupProtection.PASSWORD_PROTECTED, it.protection)
            assertEquals(BackupResult.Success(BackupSnapshot("2.2.0", 22, 1)), codec.decode(it, password))
        }
        val snapshot = BackupFixture.mixed
        for (mode in BackupProtection.entries) {
            load(encode(snapshot, mode)).use {
                assertEquals(mode, it.protection)
                assertEquals(BackupResult.Success(snapshot), codec.decode(it, password.takeIf {
                    mode == BackupProtection.PASSWORD_PROTECTED
                }))
            }
        }
    }

    @Test fun standardRejectsBadChecksumAndChecksumCannotBypassSemanticChecks() {
        val archive = encode(BackupFixture.mixed, BackupProtection.STANDARD)
        archive[archive.lastIndex] = (archive.last().toInt() xor 1).toByte()
        load(archive).use { assertEquals(BackupResult.Rejected(BackupError.CORRUPT_ARCHIVE), codec.decode(it)) }
        val mixed = BackupFixture.mixed
        val invalid = BackupPayloadCodec.encode(mixed.copy(plans = emptyList()))
        val header = ByteBuffer.allocate(14).put("TSKRSTD!".toByteArray()).putShort(1).putInt(invalid.size).array()
        val data = header + invalid
        val checksummed = data + MessageDigest.getInstance("SHA-256").digest(data)
        load(checksummed).use { assertEquals(BackupResult.Rejected(BackupError.INVALID_RELATIONSHIP), codec.decode(it)) }
    }

    @Test fun bothModesRejectUnsupportedVersionsOversizeAndTrailingBytes() {
        for (mode in BackupProtection.entries) {
            val archive = encode(BackupFixture.empty, mode)
            fun altered(byte: Int) = archive.copyOf().apply { this[9] = byte.toByte() }
            assertEquals(BackupResult.Rejected(BackupError.UNSUPPORTED_VERSION), codec.read(altered(2).inputStream()))
            val offset = if (mode == BackupProtection.STANDARD) 10 else 44
            val oversize = archive.copyOf().apply { ByteBuffer.wrap(this).putInt(offset, Int.MAX_VALUE) }
            assertEquals(BackupResult.Rejected(BackupError.LIMIT_EXCEEDED), codec.read(oversize.inputStream()))
            assertEquals(BackupResult.Rejected(BackupError.CORRUPT_ARCHIVE), codec.read((archive + byteArrayOf(0)).inputStream()))
        }
    }

    @Test fun tamperedEncryptedInputsNeverFallBack() {
        val archive = encode(BackupFixture.empty, BackupProtection.PASSWORD_PROTECTED)
        for (index in listOf(16, 32, 51, archive.lastIndex)) {
            val changed = archive.copyOf().apply { this[index] = (this[index].toInt() xor 1).toByte() }
            load(changed).use {
                assertEquals(BackupProtection.PASSWORD_PROTECTED, it.protection)
                assertEquals(BackupResult.Rejected(BackupError.AUTHENTICATION_FAILED), codec.decode(it, password))
            }
        }
        val changedMagic = archive.copyOf().apply { "TSKRSTD!".toByteArray().copyInto(this) }
        assertTrue(codec.read(changedMagic.inputStream()) is BackupResult.Rejected)
    }

    @Test fun standardNeedsNoPromptProtectedRetriesSameLoadedInputAndBothRequireApproval() = runBlocking {
        for (mode in BackupProtection.entries) {
            val archive = encode(BackupFixture.mixed, mode)
            var opened = 0
            var prompted = 0
            var written = 0
            val engine = BackupRecovery({ true }, { snapshot, _ ->
                assertEquals(BackupFixture.mixed, snapshot)
                written++
            }, { true }, { true })
            val input = BackupSource { opened++; archive.inputStream() }
            val result = engine.recover(input, { error ->
                assertEquals(BackupProtection.PASSWORD_PROTECTED, mode)
                if (prompted++ == 0) {
                    assertNull(error)
                    "incorrect".toCharArray()
                } else {
                    assertEquals(BackupError.AUTHENTICATION_FAILED, error)
                    password
                }
            }) { preview ->
                assertEquals(0, written)
                assertEquals(mode, preview.preview.protection)
                preview
            }
            assertEquals(RecoveryResult.Committed(false, false), result)
            assertEquals(1, opened)
            assertEquals(1, written)
            assertEquals(if (mode == BackupProtection.STANDARD) 0 else 2, prompted)
            assertEquals(RecoveryResult.Cancelled, engine.recover(input, { password }) { null })
            assertEquals(1, written)
        }
    }

    @Test fun standardExportStaysInMemoryAndProtectedDoesNotDowngrade() = runBlocking {
        val directory = temporary.newFolder()
        val exporter = BackupExport({ BackupFixture.mixed }, directory)
        val out = ByteArrayOutputStream()
        fun file() = object : BackupDestination {
            override fun openOutput() = out
            override fun openReadBack() = out.toByteArray().inputStream()
            override fun discardNewDocument() = true
        }
        val result = exporter.export(BackupProtection.STANDARD) {
            assertTrue(directory.listFiles()!!.isEmpty())
            file()
        }
        assertEquals(BackupExportResult.Completed(out.size().toLong(), true), result)
        assertEquals(BackupResult.Success(BackupFixture.mixed), codec.decodeStandard(out.toByteArray().inputStream()))
        assertEquals(BackupExportResult.Cancelled(false, false), exporter.export(BackupProtection.STANDARD) { null })
        assertEquals(BackupExportResult.Failed(BackupExportError.ARCHIVE, BackupError.INVALID_PASSPHRASE),
            exporter.export(BackupProtection.PASSWORD_PROTECTED) { error("Must not open picker") })
        assertTrue(directory.listFiles()!!.isEmpty())
    }

    private fun load(bytes: ByteArray) = (codec.read(bytes.inputStream()) as BackupResult.Success).value

    private fun encode(snapshot: BackupSnapshot, mode: BackupProtection): ByteArray {
        val result = if (mode == BackupProtection.STANDARD) codec.encodeStandard(snapshot) else codec.encode(snapshot, password)
        return (result as BackupResult.Success).value
    }
}
