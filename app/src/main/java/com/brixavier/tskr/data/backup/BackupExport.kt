package com.brixavier.tskr.data.backup

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.DigestInputStream
import java.security.MessageDigest
import java.time.Clock
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/** A new destination owned by this export. Null input signifies unavailable independent read-back. */
internal interface BackupDestination {
    fun openOutput(): OutputStream?
    fun openReadBack(): InputStream?
    fun discardNewDocument(): Boolean
}

internal enum class BackupExportPhase { IDLE, PREPARING, CAPTURING, ENCRYPTING, SAVING, VERIFYING }
internal enum class BackupExportError {
    SNAPSHOT, ARCHIVE, STAGING, STAGING_SPACE, DESTINATION_UNAVAILABLE, DESTINATION_PERMISSION,
    DESTINATION_WRITE, DESTINATION_VERIFICATION, CLEANUP, UNEXPECTED,
}

internal sealed interface BackupExportResult {
    data object AlreadyRunning : BackupExportResult
    data class Cancelled(val destinationMayRemain: Boolean, val stagingMayRemain: Boolean) : BackupExportResult
    data class Completed(val bytes: Long, val verifiedReadBack: Boolean, val stagingMayRemain: Boolean = false) : BackupExportResult
    data class Failed(
        val reason: BackupExportError,
        val archiveError: BackupError? = null,
        val destinationMayRemain: Boolean = false,
        val stagingMayRemain: Boolean = false,
    ) : BackupExportResult
}

internal sealed interface BackupExportState {
    data class Running(val phase: BackupExportPhase) : BackupExportState
    data class Finished(val result: BackupExportResult) : BackupExportState
}

internal class BackupExport(
    private val readSnapshot: suspend () -> BackupSnapshot,
    private val stagingDirectory: File,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val codec: BackupArchiveCodec = BackupArchiveCodec(),
) {
    private val mutableState = MutableStateFlow<BackupExportState>(BackupExportState.Running(BackupExportPhase.IDLE))
    val state = mutableState.asStateFlow()

    suspend fun export(passphrase: CharArray, chooseDestination: suspend (String) -> BackupDestination?) =
        export(BackupProtection.PASSWORD_PROTECTED, passphrase, chooseDestination)

    suspend fun export(
        protection: BackupProtection,
        passphrase: CharArray? = null,
        chooseDestination: suspend (filename: String) -> BackupDestination?,
    ): BackupExportResult = withContext(Dispatchers.IO) {
        if (!guard.tryLock()) return@withContext BackupExportResult.AlreadyRunning
        try {
            runExport(protection, passphrase, chooseDestination)
        } finally {
            guard.unlock()
        }
    }

    private suspend fun runExport(
        protection: BackupProtection,
        passphrase: CharArray?,
        chooseDestination: suspend (String) -> BackupDestination?,
    ): BackupExportResult {
        var staging: EncryptedStaging? = null
        var inMemory: ByteArray? = null
        var destination: BackupDestination? = null
        var result: BackupExportResult? = null
        var cancellation: CancellationException? = null
        var step = BackupExportError.UNEXPECTED
        var committed = false
        var selectionPending = false
        setPhase(BackupExportPhase.PREPARING)
        try {
            step = BackupExportError.STAGING
            if (protection == BackupProtection.PASSWORD_PROTECTED) EncryptedStaging.prepare(stagingDirectory)
            val secret = passphrase?.copyOf()
            val expectedDigest: ByteArray
            val archiveBytes: Long
            try {
                if (protection == BackupProtection.PASSWORD_PROTECTED) {
                    if (secret == null) throw BackupRejected(BackupError.INVALID_PASSPHRASE)
                    checkPassphrase(secret)
                }
                step = BackupExportError.SNAPSHOT
                setPhase(BackupExportPhase.CAPTURING)
                val snapshot = readSnapshot()
                step = BackupExportError.ARCHIVE
                if (protection == BackupProtection.STANDARD) {
                    setPhase(BackupExportPhase.VERIFYING)
                    expectedDigest = withContext(Dispatchers.Default) {
                        val bytes = codec.encodeStandard(snapshot).valueOrReject().also { inMemory = it }
                        backupCheck(codec.decodeStandard(bytes.inputStream()).valueOrReject() == snapshot,
                            BackupError.CORRUPT_ARCHIVE)
                        sha256().digest(bytes)
                    }
                    archiveBytes = checkNotNull(inMemory).size.toLong()
                } else {
                    setPhase(BackupExportPhase.ENCRYPTING)
                    val encrypted = withContext(Dispatchers.Default) {
                        codec.encode(snapshot, checkNotNull(secret)).valueOrReject()
                    }
                    step = BackupExportError.STAGING
                    if (stagingDirectory.usableSpace < encrypted.size.toLong()) {
                        throw ExportRejected(BackupExportError.STAGING_SPACE)
                    }
                    val staged = EncryptedStaging.create(stagingDirectory).also { staging = it }
                    staged.write(encrypted)
                    archiveBytes = encrypted.size.toLong()
                    setPhase(BackupExportPhase.VERIFYING)
                    expectedDigest = withContext(Dispatchers.Default) {
                        val digest = sha256()
                        DigestInputStream(FileInputStream(staged.ready), digest).use {
                            backupCheck(codec.decode(it, checkNotNull(secret)).valueOrReject() == snapshot,
                                BackupError.CORRUPT_ARCHIVE)
                        }
                        digest.digest()
                    }
                }
            } finally {
                secret?.fill('\u0000')
            }
            currentCoroutineContext().ensureActive()
            setPhase(BackupExportPhase.SAVING)
            step = BackupExportError.DESTINATION_UNAVAILABLE
            selectionPending = true
            destination = chooseDestination(filename())
            selectionPending = false
            currentCoroutineContext().ensureActive()
            if (destination == null) {
                result = BackupExportResult.Cancelled(false, false)
            } else {
                val output = destination.openOutput() ?: throw ExportRejected(BackupExportError.DESTINATION_UNAVAILABLE)
                step = BackupExportError.DESTINATION_WRITE
                output.use {
                    (inMemory?.inputStream() ?: FileInputStream(checkNotNull(staging).ready)).use { input ->
                        val actualDigest = transfer(input, it, archiveBytes, step)
                        exportCheck(MessageDigest.isEqual(expectedDigest, actualDigest), step)
                    }
                }
                setPhase(BackupExportPhase.VERIFYING)
                step = BackupExportError.DESTINATION_VERIFICATION
                val verified = destination.openReadBack()?.use {
                    MessageDigest.isEqual(expectedDigest, transfer(it, null, archiveBytes, step))
                        .also { matches -> exportCheck(matches, step) }
                } ?: false
                currentCoroutineContext().ensureActive()
                committed = true
                result = BackupExportResult.Completed(archiveBytes, verified)
            }
        } catch (error: CancellationException) {
            cancellation = error
            result = BackupExportResult.Cancelled(false, false)
        } catch (error: ExportRejected) {
            result = BackupExportResult.Failed(error.reason)
        } catch (error: BackupRejected) {
            result = BackupExportResult.Failed(BackupExportError.ARCHIVE, error.error)
        } catch (_: SecurityException) {
            val reason = if (step in destinationSteps) BackupExportError.DESTINATION_PERMISSION else step
            result = BackupExportResult.Failed(reason)
        } catch (_: IOException) {
            result = BackupExportResult.Failed(step)
        } catch (_: RuntimeException) {
            result = BackupExportResult.Failed(step)
        } finally {
            inMemory?.fill(0)
            val destinationRemains = selectionPending || (!committed && destination?.let {
                !cleanup(it::discardNewDocument)
            } == true)
            val stagingRemains = staging?.let { !cleanup(it::remove) } == true
            result = when (val outcome = result) {
                is BackupExportResult.Cancelled -> outcome.copy(destinationRemains, stagingRemains)
                is BackupExportResult.Failed -> outcome.copy(
                    destinationMayRemain = destinationRemains, stagingMayRemain = stagingRemains)
                is BackupExportResult.Completed -> outcome.copy(stagingMayRemain = stagingRemains)
                else -> outcome
            }
            result?.let { mutableState.value = BackupExportState.Finished(it) }
        }
        cancellation?.let { throw it }
        return checkNotNull(result)
    }

    private fun filename() = "TskR-Backup-${filenameTime.format(clock.instant().atZone(clock.zone))}.tskrbackup"
    private fun setPhase(phase: BackupExportPhase) {
        mutableState.value = BackupExportState.Running(phase)
    }

    private companion object {
        // All instances share the app-private staging directory and one process ownership boundary.
        val guard = Mutex()
        val filenameTime = DateTimeFormatter.ofPattern("uuuu-MM-dd-HHmmss", Locale.ROOT)
        val destinationSteps = setOf(BackupExportError.DESTINATION_UNAVAILABLE,
            BackupExportError.DESTINATION_WRITE, BackupExportError.DESTINATION_VERIFICATION)
    }
}

private class ExportRejected(val reason: BackupExportError) : IOException()
private fun exportCheck(condition: Boolean, error: BackupExportError) {
    if (!condition) throw ExportRejected(error)
}

private fun <T> BackupResult<T>.valueOrReject(): T = when (this) {
    is BackupResult.Success -> value
    is BackupResult.Rejected -> throw BackupRejected(error)
}

private fun sha256(): MessageDigest = MessageDigest.getInstance("SHA-256")

private suspend fun transfer(
    input: InputStream, output: OutputStream?, expectedSize: Long, error: BackupExportError,
): ByteArray {
    val context = currentCoroutineContext()
    val digest = sha256()
    val buffer = ByteArray(32 * 1024)
    var remaining = expectedSize
    while (remaining > 0) {
        context.ensureActive()
        val count = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
        exportCheck(count > 0, error)
        output?.write(buffer, 0, count)
        digest.update(buffer, 0, count)
        remaining -= count
    }
    context.ensureActive()
    exportCheck(input.read() == -1, error)
    return digest.digest()
}

private inline fun cleanup(block: () -> Boolean): Boolean = try {
    block()
} catch (_: IOException) {
    false
} catch (_: RuntimeException) {
    false
}

private class EncryptedStaging private constructor(private val pending: File) {
    val ready = File(pending.parentFile, pending.name.removeSuffix(".part") + ".stage")

    fun write(encrypted: ByteArray) {
        FileOutputStream(pending).use {
            it.write(encrypted)
            it.fd.sync()
        }
        Files.move(pending.toPath(), ready.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }

    fun remove(): Boolean {
        val removedPending = cleanup { removeFile(pending) }
        val removedReady = cleanup { removeFile(ready) }
        return removedPending && removedReady
    }

    companion object {
        private val ownedName = Regex("archive--?[0-9]+\\.(part|stage)")

        fun prepare(directory: File) {
            if ((!directory.isDirectory && !directory.mkdirs()) || Files.isSymbolicLink(directory.toPath())) {
                throw ExportRejected(BackupExportError.STAGING)
            }
            val entries = directory.listFiles() ?: throw ExportRejected(BackupExportError.STAGING)
            for (entry in entries) {
                if (ownedName.matches(entry.name) && !Files.isDirectory(entry.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                    exportCheck(removeFile(entry), BackupExportError.CLEANUP)
                }
            }
        }

        fun create(directory: File) = EncryptedStaging(File.createTempFile("archive-", ".part", directory))

        private fun removeFile(file: File): Boolean {
            Files.deleteIfExists(file.toPath())
            return true
        }
    }
}
