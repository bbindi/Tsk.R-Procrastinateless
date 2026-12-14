package com.brixavier.tskr

import android.content.Intent
import com.brixavier.tskr.bloc.CaptureDraft
import com.brixavier.tskr.bloc.QuickCapturePresentation
import com.brixavier.tskr.widget.looseEndsMessage
import com.brixavier.tskr.widget.looseEndsPreviewLimit
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class ExternalCaptureTest {
    @Test fun onlyPlainTextWithoutAttachmentsCanPrefill() {
        val text = "Réunion\nمهمة https://example.test"
        assertEquals(CaptureEntry.Share(text), captureEntry(Intent.ACTION_SEND, "text/plain", text))
        val long = "a".repeat(100_000)
        assertEquals(CaptureEntry.Share(long), captureEntry(Intent.ACTION_SEND, "text/plain", long))
        assertEquals(CaptureEntry.InvalidShare, captureEntry(Intent.ACTION_SEND, "text/plain", " "))
        assertEquals(CaptureEntry.InvalidShare, captureEntry(Intent.ACTION_SEND, "text/html", text))
        assertEquals(CaptureEntry.InvalidShare, captureEntry(Intent.ACTION_SEND, "text/plain", text, true))
        assertEquals(CaptureEntry.InvalidShare, captureEntry(Intent.ACTION_SEND_MULTIPLE, "text/plain", text))
        assertEquals(CaptureEntry.Open, captureEntry(ACTION_QUICK_CAPTURE))
        assertNull(captureEntry(ACTION_QUICK_CAPTURE, "image/png"))
        assertNull(captureEntry(ACTION_WIDGET_HANDOFF))
    }

    @Test fun sharedTitleRequiresExplicitReplacementOfAnExistingDraft() {
        val ui = QuickCapturePresentation()
        ui.open()
        ui.edit("Keep this")
        val original = ui.state.value
        ui.offerShared("New text")
        ui.offerShared("Another text")
        assertEquals(original, ui.state.value)
        assertEquals("New text", ui.sharedConflict.value)
        ui.resolveShared(false)
        assertEquals(original, ui.state.value)
        assertNull(ui.sharedConflict.value)
        ui.offerShared("New text")
        ui.resolveShared(true)
        assertEquals("New text", ui.state.value?.title)
        assertNotEquals(original?.id, ui.state.value?.id)
        ui.offerShared("New text")
        assertNull(ui.sharedConflict.value)
        assertEquals("New text", ui.begin()?.title)
    }

    @Test fun aRestoredOrSavingDraftRemainsTheCanonicalSubmission() {
        val ui = QuickCapturePresentation()
        val saved = CaptureDraft(title = "Retained")
        ui.restore(saved, null)
        ui.open()
        val request = checkNotNull(ui.begin())
        ui.offerShared("Queued")
        ui.resolveShared(true)
        assertEquals(saved.id, ui.state.value?.id)
        assertEquals(saved.id, request.taskId)
        assertEquals("Queued", ui.sharedConflict.value)
        assertNull(ui.begin())
    }

    @Test fun widgetRoutesUseCanonicalIdsAndPreviewPrivacyIsIndependentOfCapacity() {
        val id = UUID.randomUUID().toString()
        assertEquals(id, commitmentOccurrenceId(id))
        assertNull(commitmentOccurrenceId("/$id"))
        assertNull(commitmentOccurrenceId("1-1-1-1-1"))
        assertEquals(0, looseEndsPreviewLimit(112f, 106f, 1f, true))
        assertEquals(1, looseEndsPreviewLimit(220f, 120f, 1f, true))
        assertEquals(2, looseEndsPreviewLimit(220f, 258f, 1f, true))
        assertEquals(3, looseEndsPreviewLimit(220f, 306f, 1f, true))
        assertEquals(0, looseEndsPreviewLimit(220f, 306f, 1f, false))
        assertEquals(looseEndsMessage(2), looseEndsMessage(2))
        assertNotEquals(looseEndsMessage(1), looseEndsMessage(2))
    }
}
