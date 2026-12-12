package com.brixavier.tskr.model

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

enum class WorkPeriodStatus { UPCOMING, IN_PERIOD, OVERDUE, COMPLETED }
enum class WorkPeriodEligibility { ELIGIBLE, RECURRING, COMPLETED, INELIGIBLE }
enum class WorkPeriodIssue { START_IN_GAP, END_IN_GAP, INVALID_RANGE, INVALID_REMINDER_CONFIGURATION, INVALID_POINT_SCHEDULE, INVALID_TITLE }

sealed interface WorkPeriodResult {
    data object Success : WorkPeriodResult
    data object MissingOccurrence : WorkPeriodResult
    data class Ineligible(val reason: WorkPeriodEligibility) : WorkPeriodResult
    data class Invalid(val issue: WorkPeriodIssue) : WorkPeriodResult
    data object Conflict : WorkPeriodResult
    data class PersistenceFailure(val cause: Exception) : WorkPeriodResult
}

data class WorkPeriodState(
    val occurrenceId: String,
    val eligibility: WorkPeriodEligibility,
    val period: WorkPeriod?,
    val zone: ZoneId,
    val status: WorkPeriodStatus? = null,
    val issue: WorkPeriodIssue? = null,
    val resolvedStart: ZonedDateTime? = null,
    val resolvedEnd: ZonedDateTime? = null,
    internal val nextChange: Instant? = null
)

fun workPeriodState(
    occurrenceId: String,
    eligibility: WorkPeriodEligibility,
    period: WorkPeriod?,
    clock: Clock
): WorkPeriodState {
    val zone = clock.zone
    val now = clock.instant()
    val completed = eligibility == WorkPeriodEligibility.COMPLETED
    val base = WorkPeriodState(occurrenceId, eligibility, period, zone,
        status = WorkPeriodStatus.COMPLETED.takeIf { completed && period != null })
    return when (period) {
        null -> base
        is WorkPeriod.DateOnly -> {
            val today = now.atZone(zone).toLocalDate()
            when {
                completed -> base
                today < period.start -> base.copy(
                    status = WorkPeriodStatus.UPCOMING,
                    nextChange = period.start.atStartOfDay(zone).toInstant()
                )
                today <= period.endInclusive -> base.copy(
                    status = WorkPeriodStatus.IN_PERIOD,
                    nextChange = period.endInclusive.takeUnless { it == LocalDate.MAX }
                        ?.plusDays(1)?.atStartOfDay(zone)?.toInstant()
                )
                else -> base.copy(status = WorkPeriodStatus.OVERDUE)
            }
        }
        is WorkPeriod.Timed -> {
            // The first valid offset is the earlier occurrence of a repeated wall time.
            val startOffset = zone.rules.getValidOffsets(period.start).firstOrNull()
                ?: return base.copy(issue = WorkPeriodIssue.START_IN_GAP)
            val endOffset = zone.rules.getValidOffsets(period.endExclusive).firstOrNull()
                ?: return base.copy(issue = WorkPeriodIssue.END_IN_GAP)
            val start = ZonedDateTime.ofStrict(period.start, startOffset, zone)
            val end = ZonedDateTime.ofStrict(period.endExclusive, endOffset, zone)
            if (!end.isAfter(start)) return base.copy(issue = WorkPeriodIssue.INVALID_RANGE)
            val resolved = base.copy(resolvedStart = start, resolvedEnd = end)
            when {
                completed -> resolved
                now < start.toInstant() -> resolved.copy(status = WorkPeriodStatus.UPCOMING, nextChange = start.toInstant())
                now < end.toInstant() -> resolved.copy(status = WorkPeriodStatus.IN_PERIOD, nextChange = end.toInstant())
                else -> resolved.copy(status = WorkPeriodStatus.OVERDUE)
            }
        }
    }
}
