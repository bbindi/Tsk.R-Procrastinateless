package com.brixavier.tskr.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdvancedInsightsTest {
    private val zone = ZoneOffset.UTC

    @Test fun bucketsReconcileWithBasicAndOmitUndatedFutureAndRepeatedRows() {
        val cutoff = Instant.parse("2026-12-16T12:00:00Z")
        val window = insightsWindow(InsightsPeriod.THIS_WEEK, cutoff, zone)
        val monday = completion("one", "2026-12-14T00:00:00Z")
        val report = calculatePersonalInsights(window, emptyList(), listOf(
            monday, monday, completion("two", "2026-12-16T11:59:59Z"),
            completion("future", "2026-12-16T12:00:00Z"),
            completion("previous", "2026-12-13T10:00:00Z"),
            completion("undated", null),
            completion("restored", "2026-12-14T08:00:00Z").copy(status = ReminderOccurrence.STATUS_PENDING)
        ), emptySet(), emptyMap())

        assertEquals(RecordedCompletions(2, 1), report.recordedCompletions)
        assertEquals(listOf(1, 0, 1), report.advanced.activity.map { it.count })
        assertEquals(report.recordedCompletions.count, report.advanced.activity.sumOf { it.count })
        assertEquals(LocalDate.parse("2026-12-16"), report.advanced.activity.last().lastDate)
    }

    @Test fun monthAndAllTimeBucketsCountTheSameKnownRowsWithoutInventingHistory() {
        val cutoff = Instant.parse("2026-03-10T12:00:00Z")
        val entries = listOf(completion("a", "2026-03-01T08:00:00Z"),
            completion("b", "2026-03-09T00:00:00Z"), completion("c", "2024-09-01T00:00:00Z"))
        fun report(period: InsightsPeriod) = calculatePersonalInsights(
            insightsWindow(period, cutoff, zone), emptyList(), entries, emptySet(), emptyMap()
        )
        assertEquals(listOf("2026-03-01", "2026-03-02", "2026-03-09"),
            report(InsightsPeriod.THIS_MONTH).advanced.activity.map { it.firstDate.toString() })
        assertEquals(listOf(1, 0, 1), report(InsightsPeriod.THIS_MONTH).advanced.activity.map { it.count })
        assertEquals(listOf(2024, 2026), report(InsightsPeriod.ALL_TIME).advanced.activity.map { it.firstDate.year })
        assertEquals(3, report(InsightsPeriod.ALL_TIME).advanced.activity.sumOf { it.count })
    }

    @Test fun matchedWeekRespectsPartialLocalCutoffAndAllowsARecordedZero() {
        val newYork = ZoneId.of("America/New_York")
        val cutoff = Instant.parse("2026-03-09T16:00:00Z")
        val window = insightsWindow(InsightsPeriod.THIS_WEEK, cutoff, newYork)
        val entries = listOf(completion("earlier", "2026-02-23T15:00:00Z"),
            completion("now", "2026-03-09T15:59:59Z"),
            completion("previousExclusiveEnd", "2026-03-02T17:00:00Z"))
        val result = calculatePersonalInsights(window, emptyList(), entries, emptySet(), emptyMap())
            .advanced.comparison as CompletionComparison.Available
        assertEquals(1, result.current.count)
        assertEquals(0, result.previous.count)
        assertEquals(Instant.parse("2026-03-02T17:00:00Z"), result.previous.endExclusive)
    }

    @Test fun comparisonsWithholdThinCoverageAnUnequalMonthAndAnAmbiguousCutoff() {
        val baseline = listOf(completion("known", "2025-12-01T00:00:00Z"))
        fun result(at: String, period: InsightsPeriod, entries: List<ReminderOccurrence>, tz: ZoneId = zone) =
            calculatePersonalInsights(insightsWindow(period, Instant.parse(at), tz),
                emptyList(), entries, emptySet(), emptyMap()).advanced.comparison

        assertEquals(CompletionComparison.InsufficientHistory,
            result("2026-03-10T12:00:00Z", InsightsPeriod.THIS_WEEK, emptyList()))
        assertEquals(CompletionComparison.InsufficientHistory,
            result("2026-03-10T12:00:00Z", InsightsPeriod.THIS_MONTH, baseline + completion("unknown", null)))
        assertEquals(CompletionComparison.NoEquivalentWindow,
            result("2026-03-31T12:00:00Z", InsightsPeriod.THIS_MONTH, baseline))
        assertEquals(CompletionComparison.NoEquivalentWindow,
            result("2026-11-01T05:30:00Z", InsightsPeriod.THIS_WEEK, baseline, ZoneId.of("America/New_York")))
    }

    @Test fun distributionDoesNotAddOverdueOrForceUnclassifiedRowsIntoASegment() {
        val window = insightsWindow(InsightsPeriod.TODAY, Instant.parse("2026-03-09T12:00:00Z"), zone)
        val scheduled = OutstandingCommitments(4, 1, 3, 2, 0, 0, 0)
        assertEquals(CommitmentDistribution(3, 1), advancedInsights(window, emptyList(), emptyList(), 0,
            scheduled).distribution)
        assertNull(advancedInsights(window, emptyList(), emptyList(), 0,
            scheduled.copy(total = 5, pendingWithoutClassifiableSchedule = 1)).distribution)
        assertEquals(CommitmentDistribution(0, 0), advancedInsights(window, emptyList(), emptyList(), 0,
            OutstandingCommitments(0, 0, 0, 0, 0, 0, 0)).distribution)
    }

    private fun completion(id: String, at: String?) = ReminderOccurrence(
        id = id,
        templateId = "same-recurring-template",
        title = "Shared title",
        date = "2026-08-01",
        time = "09:00",
        status = ReminderOccurrence.STATUS_COMPLETED,
        completedAtMs = at?.let { Instant.parse(it).toEpochMilli() }
    )
}
