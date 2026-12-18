package com.brixavier.tskr.data.backup

import java.nio.ByteBuffer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BackupRecoveryTest {
    private val codec = BackupArchiveCodec()
    private val password = "Synthetic restore fixture".toCharArray()

    @Test fun approvalIsBoundToPreviewAndSourceIsNeverReopened() = runBlocking {
        val harness = Harness()
        var sourceBytes = archive(BackupFixture.mixed)
        var opens = 0
        val result = harness.engine.recover(BackupSource {
            opens++
            sourceBytes.inputStream()
        }, password) { request ->
            assertEquals(7, request.preview.occurrences)
            assertEquals(1, request.preview.unscheduled)
            assertEquals(1, request.preview.interruptedSessions)
            assertEquals(1, request.preview.historicalSessions)
            assertEquals(null, harness.committed)
            sourceBytes = archive(BackupFixture.empty)
            request
        }
        assertEquals(RecoveryResult.Committed(false, false), result)
        assertEquals(1, opens)
        assertEquals(BackupFixture.mixed, harness.committed)
    }

    @Test fun cancellationAndOldOrConsumedApprovalCannotAuthorizeAnotherArchive() = runBlocking {
        val harness = Harness()
        val source = source(BackupFixture.empty)
        lateinit var prior: FreshInstallConfirmation
        assertEquals(RecoveryResult.Cancelled, harness.engine.recover(source, password) { prior = it; null })
        assertEquals(RecoveryResult.Failed(RecoveryFailure.STALE_CONFIRMATION),
            harness.engine.recover(source, password) { prior })
        assertEquals(RecoveryResult.Committed(false, false),
            harness.engine.recover(source, password) { prior = it; it })
        // An empty restore leaves the destination eligible, but its old confirmation remains unusable.
        assertEquals(RecoveryResult.Failed(RecoveryFailure.STALE_CONFIRMATION),
            harness.engine.recover(source(BackupFixture.mixed), password) { prior })
    }

    @Test fun failedAuthenticationUnsupportedAndOversizeNeverOfferConfirmation() = runBlocking {
        val harness = Harness()
        val valid = archive(BackupFixture.empty)
        val tampered = valid.copyOf().apply { this[lastIndex] = (last().toInt() xor 1).toByte() }
        val wrongMagic = valid.copyOf().apply { this[0] = 0 }
        val wrongVersion = valid.copyOf().apply { this[9] = 2 }
        val oversized = valid.copyOf().apply { ByteBuffer.wrap(this).putInt(44, Int.MAX_VALUE) }
        for ((bytes, expected) in listOf(tampered to BackupError.AUTHENTICATION_FAILED,
            wrongMagic to BackupError.UNSUPPORTED_FORMAT, wrongVersion to BackupError.UNSUPPORTED_VERSION,
            oversized to BackupError.LIMIT_EXCEEDED, valid.copyOf(50) to BackupError.CORRUPT_ARCHIVE)) {
            assertEquals(RecoveryResult.Failed(RecoveryFailure.ARCHIVE, expected),
                harness.engine.recover(BackupSource { bytes.inputStream() }, password) { error("Unexpected preview") })
        }
        assertEquals(RecoveryResult.Failed(RecoveryFailure.ARCHIVE, BackupError.AUTHENTICATION_FAILED),
            harness.engine.recover(BackupSource { valid.inputStream() }, "wrong".toCharArray()) { error("Unexpected preview") })
        assertEquals(RecoveryResult.Failed(RecoveryFailure.INPUT),
            harness.engine.recover(BackupSource { null }, password) { error("Unexpected preview") })
        assertEquals(null, harness.committed)
    }

    @Test fun aSecondOperationIsRejectedAndStructuredCancellationReleasesTheGuard() = runBlocking {
        val harness = Harness()
        val entered = CompletableDeferred<Unit>()
        val source = source(BackupFixture.mixed)
        val job = async {
            harness.engine.recover(source, password) {
                entered.complete(Unit)
                awaitCancellation()
            }
        }
        entered.await()
        assertEquals(RecoveryResult.AlreadyRunning, Harness().engine.recover(source, password) { it })
        job.cancelAndJoin()
        assertEquals(RecoveryState.Finished(RecoveryResult.Cancelled), harness.engine.state.value)
        assertEquals(RecoveryResult.Committed(false, false), harness.engine.recover(source, password) { it })
    }

    @Test fun nonemptyDestinationGetsNoPreviewAndACommitRaceIsRejected() = runBlocking {
        val harness = Harness()
        harness.empty = false
        val source = source(BackupFixture.empty)
        assertEquals(RecoveryResult.Failed(RecoveryFailure.NONEMPTY_DESTINATION),
            harness.engine.recover(source, password) { error("Unexpected preview") })
        harness.empty = true
        assertEquals(RecoveryResult.Failed(RecoveryFailure.NONEMPTY_DESTINATION),
            harness.engine.recover(source, password) { harness.empty = false; it })
        assertEquals(null, harness.committed)
    }

    @Test fun failureAfterCommitIsReportedAsReconciliationPending() = runBlocking {
        val harness = Harness(reconcile = { error("Synthetic scheduling failure") })
        val result = harness.engine.recover(source(BackupFixture.mixed), password) { it }
        assertEquals(RecoveryResult.Committed(true, false), result)
        assertEquals(BackupFixture.mixed, harness.committed)
    }

    @Test fun cancellationAfterCommitDoesNotPublishARollback() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val harness = Harness(reconcile = { entered.complete(Unit); release.await(); true })
        val source = source(BackupFixture.empty)
        val job = async { harness.engine.recover(source, password) { it } }
        entered.await()
        job.cancel()
        release.complete(Unit)
        job.join()
        assertEquals(RecoveryState.Finished(RecoveryResult.Committed(false, false)), harness.engine.state.value)
    }

    private fun source(snapshot: BackupSnapshot): BackupSource {
        val bytes = archive(snapshot)
        return BackupSource { bytes.inputStream() }
    }

    private fun archive(snapshot: BackupSnapshot): ByteArray =
        (codec.encode(snapshot, password) as BackupResult.Success).value

    private class Harness(reconcile: suspend () -> Boolean = { true }) {
        var empty = true
        var committed: BackupSnapshot? = null
        val engine = BackupRecovery({ empty }, { snapshot, _ ->
            if (!empty) throw RestoreDestinationNotEmpty()
            committed = snapshot
            empty = snapshot.occurrences.isEmpty()
        }, reconcile, { true })
    }
}
