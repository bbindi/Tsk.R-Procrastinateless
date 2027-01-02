package com.brixavier.tskr.engine

import com.brixavier.tskr.model.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class SkipSuccessorTest {
    private val daily = Reminder(title = "Run", date = "2026-01-05", time = "06:00", recurrenceType = "DAILY")
    private val row = ReminderOccurrence(title = "Run", date = daily.date, time = daily.time)
    private fun next(
        task: Reminder = daily, target: ReminderOccurrence = row,
        now: String = "2026-01-08T06:00:00Z", zone: String = "UTC"
    ) = RecurrenceEngine.skipSuccessor(task, target, Instant.parse(now), ZoneId.of(zone))

    @Test fun strictInstantAndAdvanceSkip() {
        assertEquals("2026-01-08", next(now = "2026-01-08T05:59:59Z")!!.date.toString())
        assertEquals("2026-01-09", next()!!.date.toString())
        assertEquals("2026-01-06", next(now = "2026-01-04T10:00:00Z")!!.date.toString())
        assertEquals("2026-01-08", next(zone = "America/New_York")!!.date.toString())
    }

    @Test fun originalGridAndAnchorPrecedence() {
        val moved = row.copy(date = "2026-01-20", time = "22:00",
            nominalRecurrenceDate = "2026-01-09", legacyRecurrenceCutoff = "2026-01-12")
        val legacy = moved.copy(nominalRecurrenceDate = null)
        assertEquals("2026-01-10T06:00:00Z", next(target = moved)!!.instant.toString())
        assertEquals("2026-01-13", next(target = legacy)!!.date.toString())
        assertEquals("2026-01-21", next(target = row.copy(date = moved.date))!!.date.toString())
        assertEquals("2026-01-11", next(daily.copy(recurrenceType = Reminder.RECURRENCE_CUSTOM_DAYS,
            recurrenceInterval = 3))!!.date.toString())
        assertEquals("2026-01-09", next(daily.copy(recurrenceType = "WEEKLY",
            recurrenceDaysOfWeek = "MON|FRI"))!!.date.toString())
        assertEquals("2026-01-09", next(daily.copy(date = "0001-01-01"))!!.date.toString())
    }

    @Test fun clampedSlotsRecoverOriginalDay() {
        fun advance(base: String, anchor: String, type: String) =
            next(daily.copy(date = base, recurrenceType = type), row.copy(date = anchor),
                "2020-01-01T00:00:00Z")!!.date.toString()
        assertEquals("2026-02-28", advance("2026-01-31", "2026-01-31", "MONTHLY"))
        assertEquals("2026-03-31", advance("2026-01-31", "2026-02-28", "MONTHLY"))
        assertEquals("2025-02-28", advance("2024-02-29", "2024-02-29", "YEARLY"))
        assertEquals("2028-02-29", advance("2024-02-29", "2027-02-28", "YEARLY"))
    }

    @Test fun gapShiftsForwardAndOverlapUsesFirstOffsetOnly() {
        fun resolve(time: String, now: String) =
            next(daily.copy(time = time), row, now, "America/New_York")!!.instant.toString()
        assertEquals("2026-03-08T07:30:00Z", resolve("02:30", "2026-03-08T07:00:00Z"))
        assertEquals("2026-11-01T05:30:00Z", resolve("01:30", "2026-11-01T05:00:00Z"))
        assertEquals("2026-11-02T06:30:00Z", resolve("01:30", "2026-11-01T05:30:00Z"))
    }

    @Test fun rejectInvalidOrUnrepresentableSlots() {
        assertNull(next(daily.copy(recurrenceInterval = 0)))
        assertNull(next(daily.copy(recurrenceType = "WEEKLY", recurrenceDaysOfWeek = "MON|BAD")))
        assertNull(next(daily.copy(recurrenceType = "YEARLY", recurrenceInterval = Int.MAX_VALUE)))
        assertNull(next(target = row.copy(nominalRecurrenceDate = "bad")))
        assertNull(next(target = row.copy(date = "9999-12-31")))
    }
}
