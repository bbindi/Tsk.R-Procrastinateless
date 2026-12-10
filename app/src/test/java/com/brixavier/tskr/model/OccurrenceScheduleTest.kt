package com.brixavier.tskr.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OccurrenceScheduleTest {
    @Test fun customSnoozeIsPositiveAndCannotOverflow() {
        assertEquals(901_000L, snoozeAfterMinutes(15, 1_000))
        assertNull(snoozeAfterMinutes(0, 1_000))
        assertNull(snoozeAfterMinutes(-1, 1_000))
        assertNull(snoozeAfterMinutes(Long.MAX_VALUE, 1_000))
    }

    @Test fun localSelectionRejectsPastAndMissingTimesAndUsesOrdinaryAlarmOffset() {
        val zone = ZoneId.of("America/New_York")
        val spring = LocalDate.of(2027, 3, 14)
        val autumn = LocalDate.of(2027, 11, 7)
        assertNull(futureOccurrenceEpoch(spring, LocalTime.of(2, 30), 0, zone))
        val expected = Instant.parse("2027-11-07T05:30:00Z").toEpochMilli()
        assertEquals(expected, futureOccurrenceEpoch(autumn, LocalTime.of(1, 30), 0, zone))
        assertNull(futureOccurrenceEpoch(autumn, LocalTime.of(1, 30), expected, zone))
    }
}
