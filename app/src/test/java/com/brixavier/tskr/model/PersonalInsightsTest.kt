package com.brixavier.tskr.model

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalInsightsTest {
    private val utc = ZoneOffset.UTC

    @Test fun currentWeekIncludesTheStartAndExcludesTheCutoffAndEnd() {
        val asOf = Instant.parse("2026-01-01T12:00:00Z")
        val current = insightsWindow(InsightsPeriod.THIS_WEEK, asOf, utc)
        assertEquals(Instant.parse("2025-12-29T00:00:00Z"), current.startInclusive)
        assertEquals(Instant.parse("2026-01-05T00:00:00Z"), current.endExclusive)
        assertTrue(current.includes(checkNotNull(current.startInclusive)))
        assertFalse(current.includes(checkNotNull(current.startInclusive).minusMillis(1)))
        assertTrue(current.includes(asOf.minusMillis(1)))
        assertFalse(current.includes(asOf))
        assertFalse(current.includes(checkNotNull(current.endExclusive)))

        val previous = insightsWindow(InsightsPeriod.PREVIOUS_WEEK, asOf, utc)
        assertTrue(previous.includes(checkNotNull(current.startInclusive).minusMillis(1)))
        assertFalse(previous.includes(checkNotNull(current.startInclusive)))
        val sunday = insightsWindow(InsightsPeriod.THIS_WEEK, asOf, utc, DayOfWeek.SUNDAY)
        assertEquals(Instant.parse("2025-12-28T00:00:00Z"), sunday.startInclusive)
    }

    @Test fun calendarMonthsAndRollingDatesKeepTheirOwnBoundaries() {
        val asOf = Instant.parse("2024-03-01T12:00:00Z")
        val previousMonth = insightsWindow(InsightsPeriod.PREVIOUS_MONTH, asOf, utc)
        assertEquals(Instant.parse("2024-02-01T00:00:00Z"), previousMonth.startInclusive)
        assertTrue(previousMonth.includes(Instant.parse("2024-02-29T23:59:59Z")))
        assertFalse(previousMonth.includes(Instant.parse("2024-03-01T00:00:00Z")))
        val currentMonth = insightsWindow(InsightsPeriod.THIS_MONTH, asOf, utc)
        assertEquals(Instant.parse("2024-04-01T00:00:00Z"), currentMonth.endExclusive)
        assertEquals(Instant.parse("2024-02-24T00:00:00Z"),
            insightsWindow(InsightsPeriod.LAST_SEVEN_DAYS, asOf, utc).startInclusive)
        assertEquals(Instant.parse("2024-02-01T00:00:00Z"),
            insightsWindow(InsightsPeriod.LAST_THIRTY_DAYS, asOf, utc).startInclusive)
    }

    @Test fun aReportingDayFollowsTheZoneAndDoesNotAssumeTwentyFourHours() {
        val zone = ZoneId.of("America/New_York")
        fun hours(asOf: String): Long {
            val day = insightsWindow(InsightsPeriod.TODAY, Instant.parse(asOf), zone)
            return Duration.between(day.startInclusive, day.endExclusive).toHours()
        }
        assertEquals(23L, hours("2026-03-08T16:00:00Z"))
        assertEquals(25L, hours("2026-11-01T16:00:00Z"))
        val now = Instant.parse("2026-01-02T03:30:00Z")
        val event = Instant.parse("2026-01-01T17:00:00Z")
        assertTrue(insightsWindow(InsightsPeriod.TODAY, now, zone).includes(event))
        assertFalse(insightsWindow(InsightsPeriod.TODAY, now, utc).includes(event))
    }

    @Test fun completionCountsUseExactRetainedOccurrenceIdsAndKnownInstants() {
        val at = Instant.parse("2026-12-14T12:00:00Z")
        val window = insightsWindow(InsightsPeriod.TODAY, at, utc)
        val sibling = occurrence("one", "recurring", status = ReminderOccurrence.STATUS_COMPLETED,
            completedAt = checkNotNull(window.startInclusive).toEpochMilli())
        val rows = listOf(
            sibling, sibling,
            sibling.copy(id = "two", completedAtMs = at.minusSeconds(1).toEpochMilli()),
            sibling.copy(id = "deleted-parent", templateId = null),
            sibling.copy(id = "unknown", completedAtMs = null),
            sibling.copy(id = "yesterday", completedAtMs = checkNotNull(window.startInclusive).minusMillis(1).toEpochMilli()),
            sibling.copy(id = "future", completedAtMs = at.toEpochMilli()),
            sibling.copy(id = "reopened", status = ReminderOccurrence.STATUS_PENDING, completedAtMs = null),
            sibling.copy(id = "skipped", status = ReminderOccurrence.STATUS_SKIPPED)
        )
        assertEquals(RecordedCompletions(3, 1),
            calculatePersonalInsights(window, emptyList(), rows, emptySet(), emptyMap()).recordedCompletions)
        val allTime = insightsWindow(InsightsPeriod.ALL_TIME, at, utc)
        assertEquals(RecordedCompletions(4, 1),
            calculatePersonalInsights(allTime, emptyList(), rows, emptySet(), emptyMap()).recordedCompletions)
    }

    @Test fun currentCountsUseCanonicalPairsEffectiveTimesAndSeparateCoverageGaps() {
        val zone = ZoneId.of("America/New_York")
        val window = insightsWindow(InsightsPeriod.PREVIOUS_WEEK, Instant.parse("2026-03-08T16:00:30Z"), zone)
        val date = "2026-03-08"
        val tasks = listOf("loose", "point", "due-this-minute", "period", "gap", "bad", "unpaired", "inactive")
            .map { Reminder(id = it, title = "Duplicate title", date = null, time = null, isActive = it != "inactive") }
        val rows = listOf(
            occurrence("loose", null),
            occurrence("point-a", "point", date, "11:59"),
            occurrence("point-b", "point", date, "11:58"),
            occurrence("due", "due-this-minute", date, "12:00"),
            occurrence("period-instance", "period"),
            occurrence("gap", null, date, "02:20"),
            occurrence("bad-time", "bad", date, "invalid"),
            occurrence("inactive", null, date, "09:00"),
            occurrence("missing-parent", "deleted", date, "09:00")
        )
        val report = calculatePersonalInsights(window, tasks, rows, setOf("loose"),
            mapOf("period-instance" to WorkPeriodStatus.OVERDUE))
        assertEquals(OutstandingCommitments(total = 6, looseEnds = 1, scheduled = 4, overdue = 2,
            activeWithoutPendingOccurrence = 1, pendingWithoutClassifiableSchedule = 1,
            scheduledWithUnresolvedDeadline = 1), report.outstanding)
    }

    private fun occurrence(
        id: String,
        owner: String?,
        date: String? = null,
        time: String? = null,
        status: String = ReminderOccurrence.STATUS_PENDING,
        completedAt: Long? = null
    ) = ReminderOccurrence(id = id, templateId = owner, title = "Duplicate title", date = date, time = time,
        status = status, completedAtMs = completedAt)
}
