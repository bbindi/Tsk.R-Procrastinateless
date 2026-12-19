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
import java.security.MessageDigest
import java.security.ProviderException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal enum class BackupProtection { STANDARD, PASSWORD_PROTECTED }

internal class LoadedBackup internal constructor(
    val protection: BackupProtection,
    private val bytes: ByteArray,
) : java.io.Closeable {
    fun open() = bytes.inputStream()
    override fun close() { bytes.fill(0) }
}

private object StandardArchive {
    val magic = "TSKRSTD!".toByteArray(Charsets.US_ASCII)
    const val headerBytes = 14
    const val checksumBytes = 32
    private const val version: Short = 1

    fun header(payloadBytes: Int): ByteArray = ByteBuffer.allocate(headerBytes)
        .put(magic).putShort(version).putInt(payloadBytes).array()

    fun payloadSize(header: ByteArray): Int {
        val fields = ByteBuffer.wrap(header)
        val prefix = ByteArray(magic.size).also { fields.get(it) }
        backupCheck(prefix.contentEquals(magic), BackupError.UNSUPPORTED_FORMAT)
        backupCheck(fields.short == version, BackupError.UNSUPPORTED_VERSION)
        val size = fields.int
        backupCheck(size > 0, BackupError.CORRUPT_ARCHIVE)
        backupCheck(size <= BackupLimits.PAYLOAD_BYTES, BackupError.LIMIT_EXCEEDED)
        return size
    }

    fun digest(header: ByteArray, payload: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").run {
            update(header)
            digest(payload)
        }
}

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

    fun encodeStandard(snapshot: BackupSnapshot): BackupResult<ByteArray> = backupOperation {
        validateBackupSnapshot(snapshot)
        val payload = BackupPayloadCodec.encode(snapshot)
        try {
            val header = StandardArchive.header(payload.size)
            val checksum = StandardArchive.digest(header, payload)
            ByteBuffer.allocate(header.size + payload.size + checksum.size)
                .put(header).put(payload).put(checksum).array()
        } finally {
            payload.fill(0)
        }
    }

    /** Reads the exact bounded input and closes nothing. Format selection never falls back between modes. */
    fun read(input: InputStream): BackupResult<LoadedBackup> = backupOperation {
        val stream = DataInputStream(input)
        val magic = ByteArray(8).also(stream::readFully)
        val standard = magic.contentEquals(StandardArchive.magic)
        backupCheck(standard || BackupEnvelope.hasMagic(magic), BackupError.UNSUPPORTED_FORMAT)
        val header = magic.copyOf(if (standard) StandardArchive.headerBytes else BackupEnvelope.HEADER_BYTES)
        stream.readFully(header, magic.size, header.size - magic.size)
        val bodyBytes = if (standard) StandardArchive.payloadSize(header) + StandardArchive.checksumBytes
            else BackupEnvelope.parse(header).encryptedBytes
        val archive = header.copyOf(header.size + bodyBytes)
        try {
            stream.readFully(archive, header.size, bodyBytes)
            backupCheck(stream.read() == -1, BackupError.CORRUPT_ARCHIVE)
            LoadedBackup(if (standard) BackupProtection.STANDARD else BackupProtection.PASSWORD_PROTECTED, archive)
        } catch (failure: Exception) {
            archive.fill(0)
            throw failure
        }
    }

    fun decode(archive: LoadedBackup, passphrase: CharArray? = null): BackupResult<BackupSnapshot> =
        archive.open().use { stream ->
            when (archive.protection) {
                BackupProtection.STANDARD -> decodeStandard(stream)
                BackupProtection.PASSWORD_PROTECTED -> if (passphrase == null) {
                    BackupResult.Rejected(BackupError.INVALID_PASSPHRASE)
                } else decode(stream, passphrase)
            }
        }

    fun decodeStandard(input: InputStream): BackupResult<BackupSnapshot> = backupOperation {
        val stream = DataInputStream(input)
        val header = ByteArray(StandardArchive.headerBytes).also(stream::readFully)
        val payload = ByteArray(StandardArchive.payloadSize(header))
        try {
            stream.readFully(payload)
            val checksum = ByteArray(StandardArchive.checksumBytes).also(stream::readFully)
            backupCheck(stream.read() == -1, BackupError.CORRUPT_ARCHIVE)
            backupCheck(MessageDigest.isEqual(checksum, StandardArchive.digest(header, payload)),
                BackupError.CORRUPT_ARCHIVE)
            BackupPayloadCodec.decode(payload).also(::validateBackupSnapshot)
        } finally {
            payload.fill(0)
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
        const val VERSION: Short = 1
        private const val AES_GCM: Byte = 1
        private const val PBKDF2_SHA256: Byte = 1
        private const val SALT_BYTES = 16
        private const val NONCE_BYTES = 12
        const val ITERATIONS = 600_000
        const val TAG_BYTES = 16
        const val HEADER_BYTES = 48

        fun hasMagic(prefix: ByteArray): Boolean = prefix.contentEquals(MAGIC)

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
