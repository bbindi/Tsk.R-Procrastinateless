package com.brixavier.tskr.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkPeriodTest {
    @Test fun dateOnlyIncludesBothBoundariesAcrossMonthAndYear() {
        val start = LocalDate.of(2026, 12, 30)
        val end = LocalDate.of(2027, 1, 3)
        val period = WorkPeriod.DateOnly(start, end)

        assertFalse(start.minusDays(1) in period)
        assertTrue(start in period)
        assertTrue(LocalDate.of(2027, 1, 1) in period)
        assertTrue(end in period)
        assertFalse(end.plusDays(1) in period)
        assertTrue(start in WorkPeriod.DateOnly(start, start))
    }

    @Test fun reversedDateOnlyRangeIsRejected() {
        val date = LocalDate.of(2026, 12, 30)
        assertThrows(IllegalArgumentException::class.java) { WorkPeriod.DateOnly(date, date.minusDays(1)) }
    }

    @Test fun timedRangeCanCoverOneDayOrSpanSeveralDays() {
        val start = LocalDateTime.of(2026, 12, 30, 9, 0)
        val end = LocalDateTime.of(2027, 1, 1, 0, 1)
        val oneDay = WorkPeriod.Timed(start, start.plusHours(1))
        val severalDays = WorkPeriod.Timed(start, end)

        assertTrue(start.toLocalDate() in oneDay)
        assertFalse(start.toLocalDate().plusDays(1) in oneDay)
        assertTrue(end.toLocalDate() in severalDays)
        assertFalse(end.toLocalDate().plusDays(1) in severalDays)
    }

    @Test fun exclusiveMidnightEndDoesNotCoverTheNextDay() {
        val start = LocalDateTime.of(2026, 12, 30, 9, 0)
        val midnight = LocalDateTime.of(2026, 12, 31, 0, 0)
        val period = WorkPeriod.Timed(start, midnight)

        assertTrue(start.toLocalDate() in period)
        assertFalse(midnight.toLocalDate() in period)
    }

    @Test fun emptyOrReversedTimedRangeIsRejected() {
        val start = LocalDateTime.of(2026, 12, 30, 9, 0)
        assertThrows(IllegalArgumentException::class.java) { WorkPeriod.Timed(start, start) }
        assertThrows(IllegalArgumentException::class.java) { WorkPeriod.Timed(start, start.minusMinutes(1)) }
    }

    @Test fun daylightSavingGapsAreInvalidAtEitherEndpointInTheSuppliedZone() {
        val zone = ZoneId.of("America/New_York")
        val gap = LocalDateTime.of(2027, 3, 14, 2, 30)
        assertFalse(WorkPeriod.Timed(gap, gap.plusHours(1)).hasValidLocalTimes(zone))
        assertFalse(WorkPeriod.Timed(gap.minusHours(1), gap).hasValidLocalTimes(zone))
        assertTrue(WorkPeriod.Timed(gap.minusHours(1), gap.plusHours(1)).hasValidLocalTimes(zone))
        assertTrue(WorkPeriod.Timed(gap, gap.plusHours(1)).hasValidLocalTimes(ZoneId.of("UTC")))
    }

    @Test fun repeatedFallBackHourRemainsAValidLocalBoundary() {
        val zone = ZoneId.of("America/New_York")
        val overlap = LocalDateTime.of(2027, 11, 7, 1, 30)
        assertTrue(WorkPeriod.Timed(overlap, overlap.plusHours(1)).hasValidLocalTimes(zone))
        assertTrue(WorkPeriod.Timed(overlap.minusHours(1), overlap).hasValidLocalTimes(zone))
    }
}
