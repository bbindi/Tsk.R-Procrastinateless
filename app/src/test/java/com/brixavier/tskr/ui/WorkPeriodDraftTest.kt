package com.brixavier.tskr.ui

import com.brixavier.tskr.R
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodReminderPurpose
import com.brixavier.tskr.model.WorkPeriodSchedule
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class WorkPeriodDraftTest {
    private val spring = LocalDate.of(2027, 3, 14)
    private val zone = ZoneId.of("America/New_York")
    private val clock = Clock.fixed(Instant.parse("2027-03-13T10:00:00Z"), zone)

    @Test fun newEndReminderNeedsExplicitTimeAndCanBeDisabled() {
        val draft = WorkPeriodDraft(spring)
        assertTrue(draft.endEnabled)
        assertNull(draft.endReminder)
        assertEquals(R.string.editor_period_end_reminder_time, (draft.validate(clock) as PeriodDraftValidation.Invalid).message)
        val valid = draft.copy(endEnabled = false).validate(clock) as PeriodDraftValidation.Valid
        assertEquals(WorkPeriod.DateOnly(spring, spring), valid.selection.range)
        assertTrue(valid.preview.times.isEmpty())
    }

    @Test fun migratedRangeHydratesWithAllRemindersDisabled() {
        val range = WorkPeriod.DateOnly(spring, spring.plusDays(2))
        val stored = WorkPeriodSchedule("2027-03-12", "12:00", null, listOf(false, false, true), range, emptyMap())
        val draft = WorkPeriodDraft.from(stored, spring)
        assertFalse(draft.endEnabled)
        assertEquals(range, (draft.validate(clock) as PeriodDraftValidation.Valid).selection.range)
    }

    @Test fun switchingMidnightEndKeepsInclusiveLastDayAndDoesNotMoveCheckIn() {
        val timed = WorkPeriodDraft(spring, spring.plusDays(2), timed = true,
            startBoundary = LocalTime.of(9, 0), endBoundary = LocalTime.MIDNIGHT,
            checkInEnabled = true, checkInDate = spring.plusDays(1), checkInTime = LocalTime.NOON,
            endEnabled = false)
        val dateOnly = timed.switchRangeType(false)
        assertEquals(spring.plusDays(1), dateOnly.endDate)
        assertEquals(timed.checkInDate, dateOnly.checkInDate)
        assertEquals(timed.checkInTime, dateOnly.checkInTime)
        val noTimes = WorkPeriodDraft(spring, spring.plusDays(1), endEnabled = false).switchRangeType(true)
        assertTrue(noTimes.validate(clock) is PeriodDraftValidation.Invalid)
        val reversed = timed.copy(endDate = spring)
        assertEquals(R.string.editor_period_end_after_start, (reversed.validate(clock) as PeriodDraftValidation.Invalid).message)
    }

    @Test fun validationNamesGapAndDuplicateAndKeepsRepeatedLocalTime() {
        val issue = WorkPeriodDraft(spring, timed = true, startBoundary = LocalTime.of(2, 30),
            endBoundary = LocalTime.of(4, 0)).validate(clock) as PeriodDraftValidation.Invalid
        assertEquals(R.string.editor_period_start_gap, issue.message)
        val fall = LocalDate.of(2027, 11, 7)
        val repeated = LocalTime.of(1, 30)
        val duplicated = WorkPeriodDraft(fall, startEnabled = true, startReminder = repeated,
            endReminder = repeated).validate(clock) as PeriodDraftValidation.Invalid
        assertEquals(R.string.editor_period_reminder_duplicate, duplicated.message)
        val valid = WorkPeriodDraft(fall, endReminder = repeated).validate(clock) as PeriodDraftValidation.Valid
        assertEquals(fall.atTime(repeated), valid.preview.times[WorkPeriodReminderPurpose.END])
    }

    @Test fun eachIncompleteReminderIdentifiesItsOwnControls() {
        val draft = WorkPeriodDraft(spring, startEnabled = true, checkInEnabled = true)
        val start = WorkPeriodReminderPurpose.START
        val checkIn = WorkPeriodReminderPurpose.CHECK_IN
        val end = WorkPeriodReminderPurpose.END
        assertEquals(setOf(start, checkIn, end), draft.missingReminderFields())
        assertEquals(checkIn, (draft.validate(clock) as PeriodDraftValidation.Invalid).reminderPurpose)

        val withCheckIn = draft.copy(checkInDate = spring, checkInTime = LocalTime.NOON)
        assertEquals(setOf(start, end), withCheckIn.missingReminderFields())
        assertEquals(start, (withCheckIn.validate(clock) as PeriodDraftValidation.Invalid).reminderPurpose)
        val withStart = withCheckIn.copy(startReminder = LocalTime.of(9, 0))
        assertEquals(end, (withStart.validate(clock) as PeriodDraftValidation.Invalid).reminderPurpose)

        val complete = withStart.copy(endReminder = LocalTime.of(17, 0))
        val validated = complete.validate(clock) as PeriodDraftValidation.Valid
        assertTrue(complete.missingReminderFields().isEmpty())
        assertEquals(spring.atTime(17, 0), validated.preview.times[end])
        assertEquals(WorkPeriod.DateOnly(spring, spring), validated.selection.range)
        val saved = WorkPeriodSchedule(null, null, null, emptyList(), validated.selection.range, validated.preview.times)
        assertEquals(complete, WorkPeriodDraft.from(saved, spring))
    }

    @Test fun timedRemindersUseBoundariesWithoutRequiringSeparateClockFields() {
        val draft = WorkPeriodDraft(spring, timed = true, startBoundary = LocalTime.of(9, 0),
            endBoundary = LocalTime.of(17, 0), startEnabled = true)
        assertTrue(draft.missingReminderFields().isEmpty())
        val validation = draft.validate(clock) as PeriodDraftValidation.Valid
        assertEquals(spring.atTime(9, 0), validation.preview.times[WorkPeriodReminderPurpose.START])
        assertEquals(spring.atTime(17, 0), validation.preview.times[WorkPeriodReminderPurpose.END])
        val dateOnly = draft.switchRangeType(false)
        assertEquals(setOf(WorkPeriodReminderPurpose.START, WorkPeriodReminderPurpose.END), dateOnly.missingReminderFields())
        assertEquals(draft, dateOnly.switchRangeType(true))
    }
}
