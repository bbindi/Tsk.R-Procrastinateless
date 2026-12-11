package com.brixavier.tskr.model

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkPeriodStateTest {
    private val zone = ZoneId.of("America/New_York")
    private val day = LocalDate.of(2027, 3, 14)

    private fun state(period: WorkPeriod, instant: String, completed: Boolean = false, inZone: ZoneId = zone) =
        workPeriodState("owner",
            if (completed) WorkPeriodEligibility.COMPLETED else WorkPeriodEligibility.ELIGIBLE,
            period, Clock.fixed(Instant.parse(instant), inZone))

    @Test fun dateOnlyIncludesFinalLocalDayAcrossShortSpringDay() {
        val single = WorkPeriod.DateOnly(day, day)
        assertEquals(WorkPeriodStatus.UPCOMING, state(single, "2027-03-14T04:59:59Z").status)
        val start = state(single, "2027-03-14T05:00:00Z")
        assertEquals(WorkPeriodStatus.IN_PERIOD, start.status)
        assertEquals(Instant.parse("2027-03-15T04:00:00Z"), start.nextChange)
        val several = WorkPeriod.DateOnly(day.minusDays(2), day)
        assertEquals(WorkPeriodStatus.IN_PERIOD, state(several, "2027-03-15T03:59:59Z").status)
        assertEquals(WorkPeriodStatus.OVERDUE, state(single, "2027-03-15T04:00:00Z").status)
    }

    @Test fun timedMidnightEndIsExclusiveAndCompletionTakesPrecedence() {
        val timed = WorkPeriod.Timed(day.atTime(12, 0), day.plusDays(1).atStartOfDay())
        assertEquals(WorkPeriodStatus.UPCOMING, state(timed, "2027-03-14T15:59:59Z").status)
        assertEquals(WorkPeriodStatus.IN_PERIOD, state(timed, "2027-03-14T16:00:00Z").status)
        assertEquals(WorkPeriodStatus.OVERDUE, state(timed, "2027-03-15T04:00:00Z").status)
        assertEquals(WorkPeriodStatus.COMPLETED, state(timed, "2027-03-14T15:59:59Z", true).status)
        assertEquals(WorkPeriodStatus.COMPLETED, state(timed, "2027-03-15T04:00:00Z", true).status)
    }

    @Test fun repeatedHourUsesEarlierOffsetForBothResolvedBoundaries() {
        val fall = LocalDate.of(2027, 11, 7)
        val timed = WorkPeriod.Timed(fall.atTime(1, 15), fall.atTime(1, 45))
        val resolved = state(timed, "2027-11-07T06:20:00Z")
        assertEquals(Instant.parse("2027-11-07T05:15:00Z"), resolved.resolvedStart!!.toInstant())
        assertEquals(Instant.parse("2027-11-07T05:45:00Z"), resolved.resolvedEnd!!.toInstant())
        assertTrue(checkNotNull(resolved.resolvedEnd).isAfter(checkNotNull(resolved.resolvedStart)))
        assertEquals(WorkPeriodStatus.OVERDUE, resolved.status)
    }

    @Test fun newlyMissingTimePreservesLocalValuesAndReportsWhichBoundaryIsInvalid() {
        val gap = day.atTime(2, 15)
        val instant = "2027-03-14T02:30:00Z"
        val period = WorkPeriod.Timed(gap, gap.plusHours(1))
        assertEquals(WorkPeriodStatus.IN_PERIOD, state(period, instant, inZone = ZoneId.of("UTC")).status)
        val unresolved = state(period, instant)
        assertEquals(period, unresolved.period)
        assertNull(unresolved.status)
        assertEquals(WorkPeriodIssue.START_IN_GAP, unresolved.issue)
        assertEquals(WorkPeriodIssue.END_IN_GAP, state(WorkPeriod.Timed(gap.minusHours(1), gap), instant).issue)
        assertEquals(WorkPeriodStatus.COMPLETED, state(period, instant, true).status)
    }
}
