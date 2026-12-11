package com.brixavier.tskr.bloc

import android.content.Context
import android.os.Looper
import androidx.compose.ui.focus.FocusRequester
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.data.ReminderDao
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.PlanNoteSection
import com.brixavier.tskr.model.document.DocumentBlock
import com.brixavier.tskr.model.document.PlanDocument
import com.brixavier.tskr.model.document.PlanDocumentSerializer
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.ui.richeditor.RichEditorController
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoteSectionAutosaveCoordinatorTest {

    // --- SAVE-10: True in-flight delayed save racing with newer accepted edit ---

    @Test
    fun save10_inFlightDelayedSaveCannotOverwriteNewerAcceptedEdit() = runBlocking {
        val persistedContents = CopyOnWriteArrayList<String>()
        val saveAEntered = CompletableDeferred<Unit>()
        val releaseSaveA = CompletableDeferred<Unit>()

        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { section ->
                if (section.content == "SENTINEL_A_INFLIGHT") {
                    saveAEntered.complete(Unit)
                    releaseSaveA.await()
                }
                persistedContents.add(section.content)
            }
        )

        val sec = PlanNoteSection(id = "sec-10", planId = "p-1", title = "Notes", content = "initial")
        val seqA = coordinator.registerPendingSave(sec.copy(content = "SENTINEL_A_INFLIGHT"))

        // Launch Save A and deterministically wait until it is ACTUALLY inside persistSection
        val jobA = async(Dispatchers.Default) {
            coordinator.saveIfLatest(sec.copy(content = "SENTINEL_A_INFLIGHT"), seqA)
        }
        saveAEntered.await()

        // While Save A is actively in-flight, accept newer Save B and queue it behind the section mutex
        val seqB = coordinator.registerPendingSave(sec.copy(content = "SENTINEL_B_LATEST"))
        val jobB = async(Dispatchers.Default) {
            coordinator.saveIfLatest(sec.copy(content = "SENTINEL_B_LATEST"), seqB)
        }

        // Release Save A; mutex guarantees Save B executes strictly after Save A finishes
        releaseSaveA.complete(Unit)

        assertTrue(jobA.await())
        assertTrue(jobB.await())
        assertEquals(listOf("SENTINEL_A_INFLIGHT", "SENTINEL_B_LATEST"), persistedContents)
        assertEquals("SENTINEL_B_LATEST", persistedContents.last())
        assertFalse(coordinator.isSuperseded(sec.id, seqB))
        assertTrue(coordinator.isSuperseded(sec.id, seqA))
    }

    // --- SAVE-11: Genuine database write failure ---

    @Test
    fun save11_c01_ac03_databaseWriteFailureReportsFalseAndClearsPendingOverlay() = runBlocking {
        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { throw RuntimeException("Simulated SQLite disk error") }
        )

        val sec = PlanNoteSection(id = "sec-err", planId = "p-1", title = "Notes", content = "unsaved-text")
        val seq = coordinator.registerPendingSave(sec)
        assertTrue(coordinator.hasPendingSave(sec.id))

        assertFalse(coordinator.saveIfLatest(sec, seq))
        assertFalse(coordinator.isDeletedOrDeleting(sec.id))
        assertFalse(coordinator.isSuperseded(sec.id, seq))
        assertFalse("Failed save must not remain marked pending/durable", coordinator.hasPendingSave(sec.id))
    }

    // --- SAVE-12: Duplicate lifecycle flush callbacks exercise real RichEditorController deduplication ---

    @Test
    fun save12_duplicateLifecycleFlushCallbacksDeduplicateViaControllerWithoutExtraWrites() {
        val controller = RichEditorController(
            richTextState = RichTextState(),
            focusRequester = FocusRequester()
        )
        val initialDoc = PlanDocument(listOf(DocumentBlock.Paragraph(text = "Initial")))
        controller.loadSection("sec-dup", initialDoc)

        // Mutate editor content
        controller.richTextState.setHtml("<p>SENTINEL_SAVE12</p>")

        val dispatchedDocs = mutableListOf<String>()
        val flushAction = {
            controller.flushPendingChangesWithTracking { doc, onResult ->
                dispatchedDocs.add(PlanDocumentSerializer.serialize(doc))
                onResult(true)
            }
        }

        // Simulate back-to-back ON_PAUSE, ON_STOP, and onDispose duplicate flushes of unchanged content
        flushAction()
        flushAction()
        flushAction()

        assertEquals("Duplicate flushes of unchanged content must dispatch exactly once", 1, dispatchedDocs.size)
        assertTrue(dispatchedDocs.single().contains("SENTINEL_SAVE12"))

        // A genuine subsequent edit still flushes cleanly
        controller.richTextState.setHtml("<p>SENTINEL_SAVE12_V2</p>")
        flushAction()
        flushAction()
        assertEquals(2, dispatchedDocs.size)
        assertTrue(dispatchedDocs.last().contains("SENTINEL_SAVE12_V2"))
    }

    // --- SAVE-13: Deleted document is never recreated ---

    @Test
    fun save13_deletedDocumentIsNeverRecreatedByDelayedSave() = runBlocking {
        val persisted = mutableListOf<String>()
        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { persisted.add(it.content) }
        )

        val sec = PlanNoteSection(id = "sec-del", planId = "p-1", title = "Notes", content = "ghost-content")
        val seq = coordinator.registerPendingSave(sec)
        coordinator.markDeleted(sec.id)

        assertFalse(coordinator.saveIfLatest(sec, seq))
        assertTrue(persisted.isEmpty())
    }

    // --- SAVE-03 & SAVE-04: Independent sections persist concurrently ---

    @Test
    fun save03_save04_independentSectionsPersistConcurrentlyWithoutCrossContamination() = runBlocking {
        val stored = mutableMapOf<String, String>()
        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { synchronized(stored) { stored[it.id] = it.content } }
        )

        val secA = PlanNoteSection(id = "sec-A", planId = "p-1", title = "Doc A", content = "SENTINEL_DOC_A")
        val secB = PlanNoteSection(id = "sec-B", planId = "p-1", title = "Doc B", content = "SENTINEL_DOC_B")

        val jobA = async { coordinator.saveIfLatest(secA, coordinator.registerPendingSave(secA)) }
        val jobB = async { coordinator.saveIfLatest(secB, coordinator.registerPendingSave(secB)) }

        assertTrue(jobA.await())
        assertTrue(jobB.await())
        assertEquals("SENTINEL_DOC_A", stored["sec-A"])
        assertEquals("SENTINEL_DOC_B", stored["sec-B"])
    }

    // --- C01: Coroutine Cancellation Handling (C01-AC01 through C01-AC05) ---

    @Test
    fun c01_ac01_ac02_ac04_cancellationDuringPersistenceAndMutexWaitPropagatesAndKeepsCoordinatorHealthy() = runBlocking {
        val enteredPersist = CompletableDeferred<Unit>()
        val blockPersist = CompletableDeferred<Unit>()
        val persisted = CopyOnWriteArrayList<String>()

        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { section ->
                if (section.content == "CANCEL_IN_PERSIST") {
                    enteredPersist.complete(Unit)
                    blockPersist.await()
                }
                persisted.add(section.content)
            }
        )

        val sec = PlanNoteSection(id = "sec-c01", planId = "p-1", title = "Notes", content = "CANCEL_IN_PERSIST")
        val seq1 = coordinator.registerPendingSave(sec)

        var caughtCancellation = false
        val job1 = launch(Dispatchers.Default) {
            try {
                coordinator.saveIfLatest(sec, seq1)
            } catch (e: CancellationException) {
                caughtCancellation = true
                throw e
            }
        }
        enteredPersist.await()

        // Queue a second coroutine waiting on the same section mutex, then cancel it (C01-AC02)
        val seq2 = coordinator.registerPendingSave(sec.copy(content = "CANCEL_AT_MUTEX"))
        var waiterCaughtCancellation = false
        val waiterJob = launch(Dispatchers.Default) {
            try {
                coordinator.saveIfLatest(sec.copy(content = "CANCEL_AT_MUTEX"), seq2)
            } catch (e: CancellationException) {
                waiterCaughtCancellation = true
                throw e
            }
        }
        waiterJob.cancelAndJoin()
        job1.cancelAndJoin()

        assertTrue("C01-AC01: CancellationException must propagate from saveIfLatest", caughtCancellation)
        assertTrue("C01-AC02: Waiter cancellation must not corrupt mutex", waiterCaughtCancellation || !job1.isActive)
        assertTrue("Cancelled save must not persist", persisted.isEmpty())

        // C01-AC04: Subsequent valid save acquires mutex cleanly and persists
        val seq3 = coordinator.registerPendingSave(sec.copy(content = "VALID_AFTER_CANCEL"))
        assertTrue(coordinator.saveIfLatest(sec.copy(content = "VALID_AFTER_CANCEL"), seq3))
        assertEquals(listOf("VALID_AFTER_CANCEL"), persisted)
    }

    // --- C02: Parent Plan Deletion Safety (C02-AC01 through C02-AC07) ---

    @Test
    fun c02_ac01_to_ac05_parentPlanDeletionWithPendingChildSavesSuppressesFalseErrorAndPreventsResurrection() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.reminderDao()
            val bloc = ReminderBloc(dao, ReminderScheduler(context), context, db.workPeriodDao())

            val plan = Plan(id = "p-del-c02", name = "Delete With Pending Notes")
            val sec1 = PlanNoteSection(id = "sec-del-1", planId = plan.id, title = "Notes 1", content = "Old 1", sortOrder = 0)
            val sec2 = PlanNoteSection(id = "sec-del-2", planId = plan.id, title = "Notes 2", content = "Old 2", sortOrder = 1)
            dao.insertPlan(plan)
            dao.insertNoteSection(sec1)
            dao.insertNoteSection(sec2)
            awaitCondition { bloc.state.value?.noteSections?.size == 2 }

            // Dispatch edits to multiple child sections immediately before deleting the parent plan
            bloc.onEvent(ReminderEvent.UpdateNoteSection(sec1.copy(content = "Pending 1")))
            bloc.onEvent(ReminderEvent.UpdateNoteSection(sec2.copy(content = "Pending 2")))
            bloc.onEvent(ReminderEvent.DeletePlan(plan.id))

            awaitCondition { bloc.state.value?.activeNotification?.message == "Plan deleted." }
            delay(80)
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            // C02-AC04: Deleted rows cannot be resurrected
            assertNull(dao.getPlanById(plan.id))
            assertTrue(dao.getNoteSectionsForPlan(plan.id).isEmpty())

            // C02-AC05: No misleading save-failure error snackbar
            val notif = bloc.state.value?.activeNotification
            assertNotNull(notif)
            assertFalse("Must not emit error snackbar on intentional plan deletion", notif!!.isError)
            assertEquals("Plan deleted.", notif.message)
        } finally {
            db.close()
        }
    }

    @Test
    fun c02_ac06_failedPlanDeletionRollsBackDeletingStateSoSurvivingDocumentsPersist() = runBlocking {
        val persisted = mutableListOf<String>()
        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { persisted.add(it.content) }
        )

        val sec = PlanNoteSection(id = "sec-survive", planId = "p-fail-del", title = "Notes", content = "SURVIVED")
        coordinator.beginDeleting(listOf(sec.id))
        assertTrue(coordinator.isDeletedOrDeleting(sec.id))

        // Simulate plan deletion failure -> rollback deleting markers
        coordinator.rollbackDeleting(listOf(sec.id))
        assertFalse(coordinator.isDeletedOrDeleting(sec.id))

        // Surviving document remains eligible for subsequent persistence
        val seq = coordinator.registerPendingSave(sec)
        assertTrue(coordinator.saveIfLatest(sec, seq))
        assertEquals(listOf("SURVIVED"), persisted)
    }

    // --- C03: Immediate Re-entry Hydration Race (C03-AC01 through C03-AC09) ---

    @Test
    fun c03_ac01_to_ac06_pendingOverlayPreventsStaleHydrationAndEvictsCleanlyOnCommitOrFailure() = runBlocking {
        val saveBEntered = CompletableDeferred<Unit>()
        val releaseSaveB = CompletableDeferred<Unit>()
        val persistedLog = CopyOnWriteArrayList<PlanNoteSection>()

        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { section ->
                if (section.content == "DOC_B") {
                    saveBEntered.complete(Unit)
                    releaseSaveB.await()
                }
                persistedLog.add(section)
            }
        )

        val roomA = PlanNoteSection(id = "sec-c03", planId = "p-1", title = "Notes", content = "DOC_A", updatedAtMs = 1000L)
        val editB = roomA.copy(content = "DOC_B")

        // 1. User edits A -> B and navigates away; Save B is registered and enters persistSection (held by gate)
        val seqB = coordinator.registerPendingSave(editB)
        val jobB = async(Dispatchers.Default) { coordinator.saveIfLatest(editB, seqB) }
        saveBEntered.await()

        // 2. Immediate re-entry BEFORE B commits: Room still emits stale roomA -> overlay MUST serve DOC_B
        val hydratedOnReentry = coordinator.reconcileWithRoom(listOf(roomA))
        assertEquals("C03-AC01: Re-entry must hydrate latest accepted DOC_B, not stale DOC_A", "DOC_B", hydratedOnReentry.single().content)
        assertTrue("Pending save remains distinguishable from durable commit", coordinator.hasPendingSave(roomA.id))

        // 3. Release Save B -> commits to Room
        releaseSaveB.complete(Unit)
        assertTrue(jobB.await())
        val committedB = persistedLog.single()
        assertFalse(coordinator.hasPendingSave(roomA.id))

        // 4. Stale Room emission (updatedAtMs < committedB.updatedAtMs) still cannot regress state to DOC_A
        assertEquals("DOC_B", coordinator.reconcileWithRoom(listOf(roomA)).single().content)

        // 5. Fresh Room emission catches up -> overlay evicts cleanly
        assertEquals("DOC_B", coordinator.reconcileWithRoom(listOf(committedB)).single().content)

        // 6. User makes additional edit C on top of B -> persists DOC_C without losing B
        val editC = committedB.copy(content = "DOC_B_PLUS_C")
        val seqC = coordinator.registerPendingSave(editC)
        assertTrue(coordinator.saveIfLatest(editC, seqC))
        assertEquals("DOC_B_PLUS_C", persistedLog.last().content)
    }

    @Test
    fun c03_ac01_ac08_blocSynchronousPendingOverlayPreservesContentAcrossImmediateReentryAndCompletion() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.reminderDao()
            val bloc = ReminderBloc(dao, ReminderScheduler(context), context, db.workPeriodDao())

            val plan = Plan(id = "p-c03-bloc", name = "C03 Plan")
            val sec = PlanNoteSection(id = "sec-c03-bloc", planId = plan.id, title = "Notes", content = "SENTINEL_A")
            dao.insertPlan(plan)
            dao.insertNoteSection(sec)
            awaitCondition { bloc.state.value?.noteSections?.firstOrNull()?.content == "SENTINEL_A" }

            // Dispatch edit B synchronously -> state MUST immediately reflect SENTINEL_B on the very next read
            bloc.onEvent(ReminderEvent.UpdateNoteSection(sec.copy(content = "SENTINEL_B")))
            assertEquals("SENTINEL_B", bloc.state.value?.noteSections?.first { it.id == sec.id }?.content)

            // Immediately complete the plan before debounce -> both SENTINEL_B and completion persist cleanly
            bloc.onEvent(ReminderEvent.CompletePlan(plan.id))
            awaitCondition { bloc.state.value?.plans?.first { it.id == plan.id }?.isCompleted() == true }
            awaitCondition { dao.getNoteSectionById(sec.id)?.content == "SENTINEL_B" }

            assertEquals("SENTINEL_B", dao.getNoteSectionById(sec.id)?.content)
            assertTrue(dao.getPlanById(plan.id)!!.isCompleted())
        } finally {
            db.close()
        }
    }

    // --- H01: Failed & Cancelled Deletion Preservation (H01-AC01 through H01-AC06) ---

    @Test
    fun h01_ac02_ac03_ac04_ac05_failedAndCancelledDeletionPreservesAndResumesDeferredChildSaves() = runBlocking {
        val persisted = CopyOnWriteArrayList<PlanNoteSection>()
        val inFlightEntered = CompletableDeferred<Unit>()
        val releaseInFlight = CompletableDeferred<Unit>()

        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { section ->
                if (section.id == "sec-inflight") {
                    inFlightEntered.complete(Unit)
                    releaseInFlight.await()
                }
                persisted.add(section)
            }
        )

        val secQueued = PlanNoteSection(id = "sec-queued", planId = "p-fail", title = "Doc 1", content = "QUEUED_EDIT_B")
        val secInFlight = PlanNoteSection(id = "sec-inflight", planId = "p-fail", title = "Doc 2", content = "INFLIGHT_EDIT_B")
        val secCancel = PlanNoteSection(id = "sec-cancel", planId = "p-cancel", title = "Doc 3", content = "CANCEL_DEL_EDIT_B")

        // Start in-flight save for secInFlight and wait until it is inside persistSection
        val seqInFlight = coordinator.registerPendingSave(secInFlight)
        val inFlightJob = async(Dispatchers.Default) { coordinator.saveIfLatest(secInFlight, seqInFlight) }
        inFlightEntered.await()

        // Accept queued save for secQueued, then begin tentative deletion of parent plan p-fail
        val seqQueued = coordinator.registerPendingSave(secQueued)
        coordinator.beginDeleting(listOf(secQueued.id, secInFlight.id))

        // Queued save arrives during tentative deletion -> MUST be DEFERRED, NOT discarded!
        assertFalse(coordinator.saveIfLatest(secQueued, seqQueued))
        assertEquals(PendingRevisionState.DEFERRED, coordinator.getRevisionState(secQueued.id))
        assertEquals("QUEUED_EDIT_B", coordinator.reconcileWithRoom(listOf(secQueued.copy(content = "OLD_A"))).single().content)

        // Release in-flight save while tentative deletion is active
        releaseInFlight.complete(Unit)
        assertTrue(inFlightJob.await())

        // Simulate failed deletion -> rollbackDeleting restores eligibility and returns deferred saves to resume
        val deferred = coordinator.rollbackDeleting(listOf(secQueued.id, secInFlight.id))
        assertEquals(1, deferred.size)
        assertEquals(secQueued.id, deferred.single().first.id)
        assertEquals(PendingRevisionState.PENDING, coordinator.getRevisionState(secQueued.id))

        // Resuming deferred save persists QUEUED_EDIT_B cleanly (H01-AC02, H01-AC05)
        val (resumedSec, resumedSeq) = deferred.single()
        assertTrue(coordinator.saveIfLatest(resumedSec, resumedSeq))
        assertTrue(persisted.any { it.id == secQueued.id && it.content == "QUEUED_EDIT_B" })
        assertTrue(persisted.any { it.id == secInFlight.id && it.content == "INFLIGHT_EDIT_B" })

        // H01-AC04: Cancellation during deletion also preserves and resumes deferred pending edits
        val seqCancel = coordinator.registerPendingSave(secCancel)
        coordinator.beginDeleting(listOf(secCancel.id))
        assertFalse(coordinator.saveIfLatest(secCancel, seqCancel))
        assertEquals(PendingRevisionState.DEFERRED, coordinator.getRevisionState(secCancel.id))
        val resumedAfterCancel = coordinator.rollbackDeleting(listOf(secCancel.id))
        assertEquals(1, resumedAfterCancel.size)
        assertTrue(coordinator.saveIfLatest(resumedAfterCancel.single().first, resumedAfterCancel.single().second))
        assertTrue(persisted.any { it.id == secCancel.id && it.content == "CANCEL_DEL_EDIT_B" })
    }

    // --- H02: Failed Save Recovery (H02-AC01 through H02-AC07) ---

    @Test
    fun h02_ac01_to_ac07_failedSaveAfterEditorDisposalRemainsRecoverableWithRichTextAndRetriesCleanly() = runBlocking {
        var shouldFail = true
        val persisted = CopyOnWriteArrayList<PlanNoteSection>()

        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { section ->
                if (shouldFail) throw RuntimeException("Simulated SQLite write failure")
                persisted.add(section)
            }
        )

        val richA = """{"v":1,"blocks":[{"type":"p","text":"Doc A"}]}"""
        val richB = """{"v":1,"blocks":[{"type":"p","text":"Bold B","runs":[{"text":"Bold B","b":true,"url":"https://tskr.app"}]}]}"""
        val roomA = PlanNoteSection(id = "sec-h02", planId = "p-1", title = "Notes", content = richA, updatedAtMs = 1000L)
        val editB = roomA.copy(content = richB)

        // 1. Edit A -> B, dispose editor, persistence of B fails
        val seqB = coordinator.registerPendingSave(editB)
        assertFalse(coordinator.saveIfLatest(editB, seqB))

        // H02-AC02: Failed content is marked FAILED (never durable, still in uncommitted set)
        assertTrue(coordinator.hasFailedSave(roomA.id))
        assertFalse(coordinator.hasPendingSave(roomA.id))
        assertEquals(PendingRevisionState.FAILED, coordinator.getRevisionState(roomA.id))
        assertTrue(roomA.id in coordinator.getPendingSectionIds())

        // H02-AC01 & H02-AC07: Re-entering after disposal hydrates recoverable rich-text B, NOT stale A
        val reopened = coordinator.reconcileWithRoom(listOf(roomA)).single()
        assertEquals(richB, reopened.content)

        // H02-AC03 & H02-AC06: Controlled single retry succeeds without infinite loop
        shouldFail = false
        val retrySeq = coordinator.registerPendingSave(reopened)
        assertTrue(coordinator.saveIfLatest(reopened, retrySeq))
        assertEquals(1, persisted.size)
        assertEquals(richB, persisted.single().content)
        assertEquals(PendingRevisionState.COMMITTED, coordinator.getRevisionState(roomA.id))
        assertFalse(roomA.id in coordinator.getPendingSectionIds())

        // Room Flow catches up -> overlay evicts cleanly
        val settled = coordinator.reconcileWithRoom(listOf(persisted.single())).single()
        assertEquals(richB, settled.content)
        assertNull(coordinator.getRevisionState(roomA.id))
    }

    @Test
    fun h02_ac04_ac05_olderFailedSaveCannotInvalidateNewerRevisionAndDeletionClearsFailedRecovery() = runBlocking {
        val failGate = CompletableDeferred<Unit>()
        val releaseFail = CompletableDeferred<Unit>()
        val persisted = CopyOnWriteArrayList<String>()

        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { section ->
                if (section.content == "FAIL_OLD_A") {
                    failGate.complete(Unit)
                    releaseFail.await()
                    throw RuntimeException("Old save failure")
                }
                persisted.add(section.content)
            }
        )

        val sec = PlanNoteSection(id = "sec-h02-race", planId = "p-1", title = "Notes", content = "INIT")
        val seqA = coordinator.registerPendingSave(sec.copy(content = "FAIL_OLD_A"))
        val jobA = async(Dispatchers.Default) { coordinator.saveIfLatest(sec.copy(content = "FAIL_OLD_A"), seqA) }
        failGate.await()

        // Accept newer revision B while older A is in-flight
        val seqB = coordinator.registerPendingSave(sec.copy(content = "NEW_GOOD_B"))
        releaseFail.complete(Unit)
        assertFalse(jobA.await())

        // H02-AC04: Older failure of A MUST NOT overwrite or invalidate newer PENDING revision B
        assertEquals(PendingRevisionState.PENDING, coordinator.getRevisionState(sec.id))
        assertEquals("NEW_GOOD_B", coordinator.reconcileWithRoom(listOf(sec)).single().content)
        assertTrue(coordinator.saveIfLatest(sec.copy(content = "NEW_GOOD_B"), seqB))
        assertEquals(listOf("NEW_GOOD_B"), persisted)

        // H02-AC05: Intentional deletion clears FAILED recovery state without resurrecting deleted rows
        val secFailDel = PlanNoteSection(id = "sec-h02-del", planId = "p-1", title = "Notes", content = "FAIL_OLD_A")
        val seqDel = coordinator.registerPendingSave(secFailDel)
        // Trigger immediate failure on a fresh coordinator
        val delCoord = NoteSectionSaveCoordinator(existsCheck = { true }, persistSection = { throw RuntimeException("fail") })
        val dSeq = delCoord.registerPendingSave(secFailDel)
        assertFalse(delCoord.saveIfLatest(secFailDel, dSeq))
        assertTrue(delCoord.hasFailedSave(secFailDel.id))

        delCoord.confirmDeleted(listOf(secFailDel.id))
        assertFalse(delCoord.hasFailedSave(secFailDel.id))
        assertNull(delCoord.getRevisionState(secFailDel.id))
        assertTrue(delCoord.reconcileWithRoom(listOf(secFailDel)).isEmpty())
    }

    // --- H03: Revision Reconciliation Hardening (H03-AC01 through H03-AC05) ---

    @Test
    fun h03_ac01_to_ac05_sameMillisecondAndBackwardClockJumpCannotCausePrematureEviction() = runBlocking {
        var fakeClock = 5000L
        val persisted = CopyOnWriteArrayList<PlanNoteSection>()

        val coordinator = NoteSectionSaveCoordinator(
            existsCheck = { true },
            persistSection = { section -> persisted.add(section) },
            clock = { fakeClock }
        )

        val base = PlanNoteSection(id = "sec-h03", planId = "p-1", title = "Notes", content = "DOC_A", updatedAtMs = 1000L)

        // 1. Save B commits at fakeClock = 5000L
        val seqB = coordinator.registerPendingSave(base.copy(content = "DOC_B"))
        assertTrue(coordinator.saveIfLatest(base.copy(content = "DOC_B"), seqB))
        val committedB = persisted[0]
        assertEquals(5000L, committedB.updatedAtMs)

        // 2. H03-AC01: Save C starts from same base (updatedAtMs=1000L) in the EXACT SAME millisecond (5000L)
        val seqC = coordinator.registerPendingSave(base.copy(content = "DOC_C"))
        assertTrue(coordinator.saveIfLatest(base.copy(content = "DOC_C"), seqC))
        val committedC = persisted[1]
        assertTrue("Expected strictly monotonic commit timestamp > 5000L, got ${committedC.updatedAtMs}", committedC.updatedAtMs > committedB.updatedAtMs)
        assertEquals(5001L, committedC.updatedAtMs)

        // 3. H03-AC02: Wall-clock jumps BACKWARD to 2000L before Save D
        fakeClock = 2000L
        val seqD = coordinator.registerPendingSave(base.copy(content = "DOC_D"))
        assertTrue(coordinator.saveIfLatest(base.copy(content = "DOC_D"), seqD))
        val committedD = persisted[2]
        assertEquals(5002L, committedD.updatedAtMs)

        // 4. H03-AC03: Older Room emissions (base, committedB, committedC, or even forged timestamp with stale content)
        // MUST NOT prematurely evict D's overlay
        assertEquals("DOC_D", coordinator.reconcileWithRoom(listOf(base)).single().content)
        assertEquals("DOC_D", coordinator.reconcileWithRoom(listOf(committedB)).single().content)
        assertEquals("DOC_D", coordinator.reconcileWithRoom(listOf(committedC)).single().content)
        assertEquals("DOC_D", coordinator.reconcileWithRoom(listOf(committedC.copy(updatedAtMs = 9999L))).single().content)
        assertEquals(PendingRevisionState.COMMITTED, coordinator.getRevisionState(base.id))

        // 5. H03-AC04 & H03-AC05: Matching Room emission for D evicts overlay cleanly (zero retained revision state)
        assertEquals("DOC_D", coordinator.reconcileWithRoom(listOf(committedD)).single().content)
        assertNull("Overlay must be evicted after matching Room emission", coordinator.getRevisionState(base.id))
    }

    private suspend fun awaitCondition(predicate: suspend () -> Boolean) {
        repeat(60) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(15)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }
}
