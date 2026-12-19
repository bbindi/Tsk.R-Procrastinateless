package com.brixavier.tskr.ui

import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodEligibility
import com.brixavier.tskr.model.workPeriodState
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskPresentationTest {
    @Test fun calendarLabelsUseLocalDayAcrossMidnight() {
        val zone = ZoneId.of("America/Los_Angeles")
        val before = ZonedDateTime.of(2026, 12, 31, 23, 58, 0, 0, zone)
        val after = before.plusMinutes(2)
        val date = LocalDate.of(2027, 1, 1)
        assertEquals(TaskCalendarDay.TOMORROW, taskCalendarDay(date, before.toLocalDate()))
        assertEquals(TaskCalendarDay.TODAY, taskCalendarDay(date, after.toLocalDate()))
        assertEquals(TaskCalendarDay.YESTERDAY, taskCalendarDay(before.toLocalDate(), after.toLocalDate()))
        assertEquals(TaskCalendarDay.OTHER, taskCalendarDay(date.plusDays(1), before.toLocalDate()))
    }

    @Test fun pointDeadlineKeepsDueMinuteAndCompletionSemantics() {
        val zone = ZoneId.of("UTC")
        val point = checkNotNull(taskLocalDateTime("2026-12-19", "16:00"))
        val due = point.atZone(zone)
        assertFalse(isLibraryTaskOverdue(true, point, null, due.minusMinutes(1)))
        assertFalse(isLibraryTaskOverdue(true, point, null, due.plusSeconds(59)))
        assertTrue(isLibraryTaskOverdue(true, point, null, due.plusMinutes(1)))
        assertFalse(isLibraryTaskOverdue(false, point, null, due.plusHours(1)))
        assertFalse(isLibraryTaskOverdue(true, null, null, due))
        assertNull(taskLocalDateTime("2026-02-30", "11:00"))
        assertNull(taskLocalDateTime("2026-12-19", null))
    }

    @Test fun workPeriodStateTakesPriorityOverLegacyPointFields() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 12, 19, 16, 0, 0, 0, zone)
        val alreadyPast = now.minusHours(3).toLocalDateTime()
        val period = WorkPeriod.DateOnly(now.toLocalDate(), now.toLocalDate())
        val inside = workPeriodState("synthetic", WorkPeriodEligibility.ELIGIBLE, period, Clock.fixed(now.toInstant(), zone))
        val after = now.toLocalDate().plusDays(1).atStartOfDay(zone)
        val closed = workPeriodState("synthetic", WorkPeriodEligibility.ELIGIBLE, period, Clock.fixed(after.toInstant(), zone))
        assertFalse(isLibraryTaskOverdue(true, alreadyPast, inside, now))
        assertTrue(isLibraryTaskOverdue(true, null, closed, after))
        assertFalse(isLibraryTaskOverdue(false, alreadyPast, closed, after))
    }
}
