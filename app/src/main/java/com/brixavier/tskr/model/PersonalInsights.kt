package com.brixavier.tskr.model

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

internal enum class InsightsPeriod {
    TODAY, THIS_WEEK, PREVIOUS_WEEK, THIS_MONTH, PREVIOUS_MONTH, LAST_SEVEN_DAYS, LAST_THIRTY_DAYS, ALL_TIME
}

internal data class InsightsWindow(
    val period: InsightsPeriod,
    val zone: ZoneId,
    val asOf: Instant,
    val startInclusive: Instant?,
    val endExclusive: Instant?
) {
    fun includes(instant: Instant): Boolean =
        (startInclusive == null || instant >= startInclusive) &&
            (endExclusive == null || instant < endExclusive) && instant < asOf
}

internal fun insightsWindow(
    period: InsightsPeriod,
    asOf: Instant,
    zone: ZoneId,
    weekStart: DayOfWeek = DayOfWeek.MONDAY
): InsightsWindow {
    val today = asOf.atZone(zone).toLocalDate()
    val tomorrow = today.plusDays(1)
    val week = today.with(TemporalAdjusters.previousOrSame(weekStart))
    val month = today.withDayOfMonth(1)
    val bounds: Pair<LocalDate, LocalDate>? = when (period) {
        InsightsPeriod.TODAY -> today to tomorrow
        InsightsPeriod.THIS_WEEK -> week to week.plusWeeks(1)
        InsightsPeriod.PREVIOUS_WEEK -> week.minusWeeks(1) to week
        InsightsPeriod.THIS_MONTH -> month to month.plusMonths(1)
        InsightsPeriod.PREVIOUS_MONTH -> month.minusMonths(1) to month
        InsightsPeriod.LAST_SEVEN_DAYS -> tomorrow.minusDays(7) to tomorrow
        InsightsPeriod.LAST_THIRTY_DAYS -> tomorrow.minusDays(30) to tomorrow
        InsightsPeriod.ALL_TIME -> null
    }
    return InsightsWindow(period, zone, asOf, bounds?.first?.atStartOfDay(zone)?.toInstant(),
        bounds?.second?.atStartOfDay(zone)?.toInstant())
}

internal data class RecordedCompletions(
    val count: Int,
    // This is an undated count across retained rows, never assigned to the selected window.
    val retainedWithoutCompletionTime: Int
)

internal data class OutstandingCommitments(
    val total: Int,
    val looseEnds: Int,
    val scheduled: Int,
    val overdue: Int,
    val activeWithoutPendingOccurrence: Int,
    val pendingWithoutClassifiableSchedule: Int,
    val scheduledWithUnresolvedDeadline: Int
)

internal data class PersonalInsights(
    val window: InsightsWindow,
    val recordedCompletions: RecordedCompletions,
    val outstanding: OutstandingCommitments,
    val advanced: AdvancedInsights,
    val habits: HabitAnalytics = HabitAnalytics()
)

internal fun calculatePersonalInsights(
    window: InsightsWindow,
    tasks: List<Reminder>,
    occurrences: List<ReminderOccurrence>,
    looseEndTaskIds: Set<String>,
    workPeriodStatuses: Map<String, WorkPeriodStatus?>,
    plans: List<Plan> = emptyList(),
    planSteps: List<PlanStep> = emptyList(),
    endedSessions: List<FocusSessionSample> = emptyList()
): PersonalInsights {
    val completed = occurrences.filter { it.isCompleted() }.distinctBy { it.id }
    val datedCompletions = completed.mapNotNull { it.completedAtMs?.let(Instant::ofEpochMilli) }
    val selectedCompletions = datedCompletions.filter(window::includes)
    val recorded = RecordedCompletions(selectedCompletions.size, completed.size - datedCompletions.size)

    val pending = occurrences.filter { it.isPending() }.groupBy { it.templateId ?: it.id }
    val active = tasks.filter { it.isActive }.distinctBy { it.id }
    val now = window.asOf.atZone(window.zone).toLocalDateTime().truncatedTo(ChronoUnit.MINUTES)
    var total = 0
    var loose = 0
    var scheduled = 0
    var overdue = 0
    var unclassified = 0
    var unresolved = 0
    for (task in active) {
        val taskOccurrences = pending[task.id] ?: continue
        total++
        if (task.id in looseEndTaskIds) {
            loose++
            continue
        }
        val schedules = taskOccurrences.mapNotNull { occurrence ->
            if (occurrence.id in workPeriodStatuses) {
                workPeriodStatuses[occurrence.id]?.let {
                    if (it == WorkPeriodStatus.OVERDUE) Deadline.OVERDUE else Deadline.CURRENT
                } ?: Deadline.UNRESOLVED
            } else {
                pointDeadline(occurrence, now, window.zone)
            }
        }
        if (schedules.isEmpty()) {
            unclassified++
        } else {
            scheduled++
            if (schedules.any { it == Deadline.OVERDUE }) overdue++
            if (schedules.any { it == Deadline.UNRESOLVED }) unresolved++
        }
    }
    val outstanding = OutstandingCommitments(
        total = total,
        looseEnds = loose,
        scheduled = scheduled,
        overdue = overdue,
        activeWithoutPendingOccurrence = active.size - total,
        pendingWithoutClassifiableSchedule = unclassified,
        scheduledWithUnresolvedDeadline = unresolved
    )
    val habits = calculateHabitAnalytics(
        window = window,
        tasks = tasks,
        occurrences = occurrences,
        looseEndTaskIds = looseEndTaskIds,
        workPeriodOccurrenceIds = workPeriodStatuses.keys,
        plans = plans,
        planSteps = planSteps,
        endedSessions = endedSessions
    )
    return PersonalInsights(
        window,
        recorded,
        outstanding,
        advancedInsights(
            window, selectedCompletions, datedCompletions, recorded.retainedWithoutCompletionTime, outstanding
        ),
        habits
    )
}

private enum class Deadline { CURRENT, OVERDUE, UNRESOLVED }

private fun pointDeadline(occurrence: ReminderOccurrence, now: LocalDateTime, zone: ZoneId): Deadline? {
    val date = occurrence.date ?: return null
    val time = occurrence.time ?: return null
    val local = try {
        LocalDateTime.parse("${date}T${time}")
    } catch (_: DateTimeException) {
        return null
    }
    return when {
        zone.rules.getValidOffsets(local).isEmpty() -> Deadline.UNRESOLVED
        local < now -> Deadline.OVERDUE
        else -> Deadline.CURRENT
    }
}
