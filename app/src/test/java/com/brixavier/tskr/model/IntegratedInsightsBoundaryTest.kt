package com.brixavier.tskr.model

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegratedInsightsBoundaryTest {
    @Test fun leapDayAndJanuaryRolloverUseExactCalendarBounds() {
        val march = insightsWindow(InsightsPeriod.PREVIOUS_MONTH,
            Instant.parse("2024-03-01T00:00:00Z"), ZoneOffset.UTC)
        assertEquals(Instant.parse("2024-02-01T00:00:00Z"), march.startInclusive)
        assertTrue(march.includes(Instant.parse("2024-02-29T23:59:59Z")))
        assertFalse(march.includes(Instant.parse("2024-03-01T00:00:00Z")))

        val december = insightsWindow(InsightsPeriod.PREVIOUS_MONTH,
            Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC)
        assertTrue(december.includes(Instant.parse("2026-12-01T00:00:00Z")))
        assertFalse(december.includes(Instant.parse("2027-01-01T00:00:00Z")))
    }

    @Test fun repeatedHourAddsTwoDistinctCompletionsAndGapCutoffWithholdsComparison() {
        val zone = ZoneId.of("America/New_York")
        val now = Instant.parse("2026-11-01T07:00:00Z")
        val times = listOf(Instant.parse("2026-11-01T05:30:00Z"), Instant.parse("2026-11-01T06:30:00Z"))
        val window = insightsWindow(InsightsPeriod.TODAY, now, zone)
        val empty = OutstandingCommitments(0, 0, 0, 0, 0, 0, 0)
        assertTrue(times.all(window::includes))
        assertEquals(2, advancedInsights(window, times, times, 0, empty).activity.single().count)

        val gapMatch = insightsWindow(InsightsPeriod.THIS_WEEK, Instant.parse("2026-03-15T06:30:00Z"), zone)
        assertEquals(CompletionComparison.NoEquivalentWindow,
            advancedInsights(gapMatch, emptyList(), times, 0, empty).comparison)
    }

    @Test fun reconciledDistributionSupportsIntLimitsWithoutAddingOverdue() {
        val window = insightsWindow(InsightsPeriod.THIS_WEEK, Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC)
        val backlog = OutstandingCommitments(Int.MAX_VALUE, 1, Int.MAX_VALUE - 1, Int.MAX_VALUE - 1, 0, 0, 0)
        val projection = advancedInsights(window, emptyList(), emptyList(), 0, backlog)
        assertEquals(CommitmentDistribution(Int.MAX_VALUE - 1, 1), projection.distribution)
        assertEquals(listOf(0, 0, 0), projection.activity.map { it.count })
    }
}
