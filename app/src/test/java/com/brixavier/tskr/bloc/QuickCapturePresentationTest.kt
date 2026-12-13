package com.brixavier.tskr.bloc

import com.brixavier.tskr.model.QuickSchedule
import org.junit.Assert.*
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Test

class QuickCapturePresentationTest {
    @Test fun blankInputDoesNotCreateSubmission() {
        val ui = QuickCapturePresentation()
        ui.open()
        ui.edit("   ")
        assertNull(ui.begin())
        assertEquals(CaptureError.INVALID_TITLE, ui.state.value?.error)
        ui.dismiss()
        assertNull(ui.state.value)
    }

    @Test fun rejectedScheduleRetainsTheDraftAndRequestIdentityForCorrection() {
        val ui = QuickCapturePresentation()
        ui.open()
        ui.edit("Keep this title")
        val point = QuickSchedule(LocalDate.of(2026, 12, 13), LocalTime.NOON)
        val request = checkNotNull(ui.begin(point))
        assertNull(ui.begin(point))
        assertFalse(ui.finish(request, QuickCaptureResult.InvalidSchedule))
        assertEquals(CaptureError.INVALID_SCHEDULE, ui.state.value?.error)
        assertEquals("Keep this title", ui.state.value?.title)
        val corrected = point.copy(date = point.date.plusDays(1))
        assertEquals(request.copy(schedule = corrected), ui.begin(corrected))
    }

    @Test fun submissionBlocksDuplicateActionsAndKeepsUnicodeDraftAfterFailure() {
        val ui = QuickCapturePresentation()
        ui.open()
        val title = "Écrire — مهمة"
        ui.edit(title)
        val request = checkNotNull(ui.begin())
        assertEquals(title, request.title)
        ui.edit("Unintended replacement")
        ui.dismiss()
        ui.open()
        assertNull(ui.begin())
        assertEquals(title, ui.state.value?.title)
        assertFalse(ui.finish(request, QuickCaptureResult.PersistenceFailure(IllegalStateException())))
        assertEquals(CaptureError.SAVE_FAILED, ui.state.value?.error)
        assertEquals(title, ui.state.value?.title)
        assertEquals(request, ui.begin())
        assertTrue(ui.finish(request, QuickCaptureResult.Created(request.taskId, "occurrence")))
        assertNull(ui.state.value)
        assertFalse(ui.finish(request, QuickCaptureResult.Created(request.taskId, "occurrence")))
        ui.open()
        ui.edit(title)
        assertNotEquals(request.taskId, ui.begin()?.taskId)
    }
}
