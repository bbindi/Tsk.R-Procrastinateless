package com.brixavier.tskr.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupPlatformCryptoTest {
    @Test fun androidProviderMatchesIndependentUtf8VectorAndOpensArchive() {
        val passphrase = "Synth-é🧪".toCharArray()
        val expected = "b8adee9fbd71dfa17315af551ce5083dcfe1085d8214f5a7d4c093fcacb8b339"
        val key = BackupCryptography.deriveKey(passphrase, ByteArray(16) { it.toByte() }, 600_000)
        assertEquals(expected, key.joinToString("") { "%02x".format(it) })
        val snapshot = BackupSnapshot("2.2.0", 22, 1797000000000L)
        val archive = (BackupArchiveCodec().encode(snapshot, passphrase) as BackupResult.Success).value
        assertEquals(BackupResult.Success(snapshot), BackupArchiveCodec().decode(archive.inputStream(), passphrase))
    }
}
