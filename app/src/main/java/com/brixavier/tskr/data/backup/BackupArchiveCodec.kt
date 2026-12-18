package com.brixavier.tskr.data.backup

import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.nio.BufferUnderflowException
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.security.GeneralSecurityException
import java.security.ProviderException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Operates only on supplied data and streams. The caller owns and closes the stream and clears the passphrase. */
internal class BackupArchiveCodec {
    private val random = SecureRandom()

    fun encode(snapshot: BackupSnapshot, passphrase: CharArray): BackupResult<ByteArray> = backupOperation {
        checkPassphrase(passphrase)
        validateBackupSnapshot(snapshot)
        val plaintext = BackupPayloadCodec.encode(snapshot)
        try {
            val envelope = BackupEnvelope.random(random, plaintext.size)
            val header = envelope.header()
            val encrypted = BackupCryptography.cipher(Cipher.ENCRYPT_MODE, passphrase, envelope, header)
                .doFinal(plaintext)
            header + encrypted
        } finally {
            plaintext.fill(0)
        }
    }

    fun decode(input: InputStream, passphrase: CharArray): BackupResult<BackupSnapshot> = backupOperation {
        val stream = DataInputStream(input)
        val header = ByteArray(BackupEnvelope.HEADER_BYTES).also(stream::readFully)
        val envelope = BackupEnvelope.parse(header)
        checkPassphrase(passphrase)
        val encrypted = ByteArray(envelope.encryptedBytes).also(stream::readFully)
        backupCheck(stream.read() == -1, BackupError.CORRUPT_ARCHIVE)
        val plaintext = BackupCryptography.cipher(Cipher.DECRYPT_MODE, passphrase, envelope, header)
            .doFinal(encrypted)
        try {
            BackupPayloadCodec.decode(plaintext).also(::validateBackupSnapshot)
        } finally {
            plaintext.fill(0)
        }
    }
}

internal class BackupEnvelope private constructor(
    val salt: ByteArray,
    val nonce: ByteArray,
    val encryptedBytes: Int,
) {
    fun header(): ByteArray = ByteBuffer.allocate(HEADER_BYTES)
        .put(MAGIC)
        .putShort(VERSION)
        .put(AES_GCM)
        .put(PBKDF2_SHA256)
        .putInt(ITERATIONS)
        .put(salt)
        .put(nonce)
        .putInt(encryptedBytes)
        .array()

    companion object {
        private val MAGIC = "TSKRBAK!".toByteArray(Charsets.US_ASCII)
        private const val VERSION: Short = 1
        private const val AES_GCM: Byte = 1
        private const val PBKDF2_SHA256: Byte = 1
        private const val SALT_BYTES = 16
        private const val NONCE_BYTES = 12
        const val ITERATIONS = 600_000
        const val TAG_BYTES = 16
        const val HEADER_BYTES = 48

        fun random(random: SecureRandom, plaintextBytes: Int) = BackupEnvelope(
            ByteArray(SALT_BYTES).also(random::nextBytes),
            ByteArray(NONCE_BYTES).also(random::nextBytes),
            plaintextBytes + TAG_BYTES,
        )

        fun parse(header: ByteArray): BackupEnvelope {
            val input = ByteBuffer.wrap(header)
            val magic = ByteArray(MAGIC.size).also { input.get(it) }
            backupCheck(magic.contentEquals(MAGIC), BackupError.UNSUPPORTED_FORMAT)
            backupCheck(input.short == VERSION, BackupError.UNSUPPORTED_VERSION)
            backupCheck(input.get() == AES_GCM && input.get() == PBKDF2_SHA256 &&
                input.int == ITERATIONS, BackupError.UNSUPPORTED_ENCRYPTION)
            val salt = ByteArray(SALT_BYTES).also { input.get(it) }
            val nonce = ByteArray(NONCE_BYTES).also { input.get(it) }
            val size = input.int
            backupCheck(size > TAG_BYTES, BackupError.CORRUPT_ARCHIVE)
            backupCheck(size <= BackupLimits.PAYLOAD_BYTES + TAG_BYTES, BackupError.LIMIT_EXCEEDED)
            return BackupEnvelope(salt, nonce, size)
        }
    }
}

internal object BackupCryptography {
    fun cipher(mode: Int, passphrase: CharArray, envelope: BackupEnvelope, header: ByteArray): Cipher {
        val key = deriveKey(passphrase, envelope.salt, BackupEnvelope.ITERATIONS)
        try {
            return Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(BackupEnvelope.TAG_BYTES * 8, envelope.nonce))
                updateAAD(header)
            }
        } finally {
            key.fill(0)
        }
    }

    internal fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

internal fun checkPassphrase(passphrase: CharArray) {
    backupCheck(passphrase.size in 1..1024, BackupError.INVALID_PASSPHRASE)
    val encoder = Charsets.UTF_8.newEncoder()
    backupCheck(encoder.canEncode(CharBuffer.wrap(passphrase)), BackupError.INVALID_PASSPHRASE)
}

private inline fun <T> backupOperation(block: () -> T): BackupResult<T> = try {
    BackupResult.Success(block())
} catch (error: BackupRejected) {
    BackupResult.Rejected(error.error)
} catch (_: AEADBadTagException) {
    BackupResult.Rejected(BackupError.AUTHENTICATION_FAILED)
} catch (_: BadPaddingException) {
    BackupResult.Rejected(BackupError.AUTHENTICATION_FAILED)
} catch (_: EOFException) {
    BackupResult.Rejected(BackupError.CORRUPT_ARCHIVE)
} catch (_: CharacterCodingException) {
    BackupResult.Rejected(BackupError.MALFORMED_RECORDS)
} catch (_: BufferUnderflowException) {
    BackupResult.Rejected(BackupError.MALFORMED_RECORDS)
} catch (_: IOException) {
    BackupResult.Rejected(BackupError.IO_FAILURE)
} catch (_: GeneralSecurityException) {
    BackupResult.Rejected(BackupError.CRYPTO_FAILURE)
} catch (_: ProviderException) {
    BackupResult.Rejected(BackupError.CRYPTO_FAILURE)
}
