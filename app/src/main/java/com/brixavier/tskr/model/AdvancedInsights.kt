package com.brixavier.tskr.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

internal data class CompletionBucket(val firstDate: LocalDate, val lastDate: LocalDate, val count: Int)

internal data class ComparedCompletions(
    val startInclusive: Instant,
    val endExclusive: Instant,
    val count: Int
)

internal sealed interface CompletionComparison {
    data class Available(val current: ComparedCompletions, val previous: ComparedCompletions) : CompletionComparison
    data object InsufficientHistory : CompletionComparison
    data object NoEquivalentWindow : CompletionComparison
}

internal data class CommitmentDistribution(val scheduled: Int, val looseEnds: Int)

internal data class AdvancedInsights(
    val activity: List<CompletionBucket>,
    val comparison: CompletionComparison,
    val distribution: CommitmentDistribution?
)

internal fun advancedInsights(
    window: InsightsWindow,
    selected: List<Instant>,
    datedCompletions: List<Instant>,
    undated: Int,
    outstanding: OutstandingCommitments
): AdvancedInsights = AdvancedInsights(
    activity = activityBuckets(window, selected),
    comparison = completionComparison(window, datedCompletions, undated),
    distribution = if (outstanding.total - outstanding.scheduled == outstanding.looseEnds) {
        CommitmentDistribution(outstanding.scheduled, outstanding.looseEnds)
    } else null
)

private fun activityBuckets(window: InsightsWindow, selected: List<Instant>): List<CompletionBucket> {
    val dates = selected.map { it.atZone(window.zone).toLocalDate() }
    val start = window.startInclusive?.atZone(window.zone)?.toLocalDate()
    if (start == null) {
        return dates.groupingBy { it.withDayOfYear(1) }.eachCount().toSortedMap()
            .map { (year, count) -> CompletionBucket(year, year.plusYears(1).minusDays(1), count) }
    }

    val end = minOf(window.asOf, checkNotNull(window.endExclusive))
    if (end <= checkNotNull(window.startInclusive)) return emptyList()
    val last = end.minusNanos(1).atZone(window.zone).toLocalDate()
    val groupByWeek = window.period in setOf(InsightsPeriod.THIS_MONTH, InsightsPeriod.PREVIOUS_MONTH,
        InsightsPeriod.LAST_THIRTY_DAYS)
    fun bucketStart(date: LocalDate): LocalDate = if (groupByWeek) {
        maxOf(start, date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
    } else date
    val counts = dates.groupingBy(::bucketStart).eachCount()
    val starts = (0..ChronoUnit.DAYS.between(start, last)).map { bucketStart(start.plusDays(it)) }.distinct()
    return starts.mapIndexed { index, date ->
        CompletionBucket(date, starts.getOrNull(index + 1)?.minusDays(1) ?: last, counts[date] ?: 0)
    }
}

private fun completionComparison(
    window: InsightsWindow,
    datedCompletions: List<Instant>,
    undated: Int
): CompletionComparison {
    val previousPeriod = when (window.period) {
        InsightsPeriod.THIS_WEEK -> InsightsPeriod.PREVIOUS_WEEK
        InsightsPeriod.THIS_MONTH -> InsightsPeriod.PREVIOUS_MONTH
        else -> return CompletionComparison.NoEquivalentWindow
    }
    val previous = insightsWindow(previousPeriod, window.asOf, window.zone)
    val currentStart = checkNotNull(window.startInclusive)
    val currentEnd = minOf(window.asOf, checkNotNull(window.endExclusive))
    if (currentEnd <= currentStart) return CompletionComparison.NoEquivalentWindow
    val previousStart = checkNotNull(previous.startInclusive)
    val previousBoundary = checkNotNull(previous.endExclusive)
    val cutoff = currentEnd.atZone(window.zone).toLocalDateTime()
    val currentDate = currentStart.atZone(window.zone).toLocalDate()
    val elapsedCalendarDays = ChronoUnit.DAYS.between(currentDate, cutoff.toLocalDate())
    val previousLocalCutoff = previousStart.atZone(window.zone).toLocalDate()
        .plusDays(elapsedCalendarDays).atTime(cutoff.toLocalTime())
    val offsets = window.zone.rules.getValidOffsets(previousLocalCutoff)
    // A missing or repeated wall time cannot match a single elapsed cutoff safely.
    val previousEnd = offsets.singleOrNull()?.let(previousLocalCutoff::toInstant)
        ?: return CompletionComparison.NoEquivalentWindow
    if (previousEnd <= previousStart || previousEnd > previousBoundary ||
        window.zone.rules.getValidOffsets(cutoff).size != 1) {
        return CompletionComparison.NoEquivalentWindow
    }
    // Retained dated activity must reach both windows. This does not claim complete history.
    if (undated > 0 || datedCompletions.none { it <= previousStart }) {
        return CompletionComparison.InsufficientHistory
    }

    fun count(start: Instant, end: Instant) =
        ComparedCompletions(start, end, datedCompletions.count { it >= start && it < end })
    return CompletionComparison.Available(count(currentStart, currentEnd), count(previousStart, previousEnd))
}
