package com.brixavier.tskr.model

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyReviewWindowTest {
    @Test fun previousWeekChangesAtLocalMondayAcrossTheNewYear() {
        val monday = Instant.parse("2025-01-06T00:00:00Z")
        val before = insightsWindow(InsightsPeriod.PREVIOUS_WEEK, monday.minusMillis(1), ZoneOffset.UTC)
        val after = insightsWindow(InsightsPeriod.PREVIOUS_WEEK, monday, ZoneOffset.UTC)
        assertEquals(Instant.parse("2024-12-23T00:00:00Z"), before.startInclusive)
        val start = Instant.parse("2024-12-30T00:00:00Z")
        assertEquals(start, after.startInclusive)
        assertEquals(monday, after.endExclusive)
        assertTrue(after.includes(start))
        assertTrue(after.includes(monday.minusMillis(1)))
        assertFalse(after.includes(monday))
        val newYork = insightsWindow(InsightsPeriod.PREVIOUS_WEEK, monday, ZoneId.of("America/New_York"))
        assertEquals(Instant.parse("2024-12-23T05:00:00Z"), newYork.startInclusive)
    }

    @Test fun previousWeekHasTheActualLocalDurationThroughDst() {
        val zone = ZoneId.of("America/New_York")
        fun hours(cutoff: String): Long {
            val report = insightsWindow(InsightsPeriod.PREVIOUS_WEEK, Instant.parse(cutoff), zone)
            return Duration.between(report.startInclusive, report.endExclusive).toHours()
        }
        assertEquals(167L, hours("2026-03-09T04:00:00Z"))
        assertEquals(169L, hours("2026-11-02T05:00:00Z"))
    }
}
