package com.brixavier.tskr.model

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

enum class WorkPeriodReminderPurpose { START, CHECK_IN, END }

/** A null selected time is permitted only for boundary-based timed reminders. */
data class WorkPeriodReminderConfig(
    val startEnabled: Boolean = false,
    val startTime: LocalTime? = null,
    val checkIn: LocalDateTime? = null,
    val endEnabled: Boolean = true,
    val endTime: LocalTime? = null
) {
    internal fun localTimes(period: WorkPeriod, zone: ZoneId): Map<WorkPeriodReminderPurpose, LocalDateTime>? =
        (validate(period, zone) as? WorkPeriodReminderValidation.Valid)?.times

    fun validate(period: WorkPeriod, zone: ZoneId): WorkPeriodReminderValidation {
        fun invalid(problem: WorkPeriodReminderProblem, purpose: WorkPeriodReminderPurpose? = null) =
            WorkPeriodReminderValidation.Invalid(problem, purpose)
        val times = mutableMapOf<WorkPeriodReminderPurpose, LocalDateTime>()
        when (period) {
            is WorkPeriod.DateOnly -> {
                if (startEnabled) times[WorkPeriodReminderPurpose.START] =
                    period.start.atTime(startTime ?: return invalid(WorkPeriodReminderProblem.MISSING_TIME, WorkPeriodReminderPurpose.START))
                if (endEnabled) times[WorkPeriodReminderPurpose.END] =
                    period.endInclusive.atTime(endTime ?: return invalid(WorkPeriodReminderProblem.MISSING_TIME, WorkPeriodReminderPurpose.END))
                if (checkIn != null && checkIn.toLocalDate() !in period) {
                    return invalid(WorkPeriodReminderProblem.CHECK_IN_OUTSIDE_RANGE, WorkPeriodReminderPurpose.CHECK_IN)
                }
            }
            is WorkPeriod.Timed -> {
                if (startTime != null || endTime != null) return invalid(WorkPeriodReminderProblem.WRONG_RANGE_TYPE)
                if (startEnabled) times[WorkPeriodReminderPurpose.START] = period.start
                if (endEnabled) times[WorkPeriodReminderPurpose.END] = period.endExclusive
                if (checkIn != null && (checkIn <= period.start || checkIn >= period.endExclusive)) {
                    return invalid(WorkPeriodReminderProblem.CHECK_IN_OUTSIDE_RANGE, WorkPeriodReminderPurpose.CHECK_IN)
                }
            }
        }
        if (checkIn != null) times[WorkPeriodReminderPurpose.CHECK_IN] = checkIn
        val startReminder = times[WorkPeriodReminderPurpose.START]
        val endReminder = times[WorkPeriodReminderPurpose.END]
        if (startReminder != null && endReminder != null && startReminder > endReminder) {
            return invalid(WorkPeriodReminderProblem.REVERSED_REMINDERS)
        }
        val instants = times.map { (purpose, local) ->
            local.workPeriodInstant(zone) ?: return invalid(WorkPeriodReminderProblem.LOCAL_TIME_GAP, purpose)
        }
        if (instants.distinct().size != times.size) return invalid(WorkPeriodReminderProblem.DUPLICATE_TIME)
        return WorkPeriodReminderValidation.Valid(times)
    }
}

enum class WorkPeriodReminderProblem {
    MISSING_TIME, CHECK_IN_OUTSIDE_RANGE, WRONG_RANGE_TYPE, REVERSED_REMINDERS, LOCAL_TIME_GAP, DUPLICATE_TIME
}

sealed interface WorkPeriodReminderValidation {
    data class Valid(val times: Map<WorkPeriodReminderPurpose, LocalDateTime>) : WorkPeriodReminderValidation
    data class Invalid(val problem: WorkPeriodReminderProblem, val purpose: WorkPeriodReminderPurpose?) : WorkPeriodReminderValidation
}

enum class SchedulingMode { POINT_IN_TIME, WORK_PERIOD }

data class WorkPeriodSchedule(
    val pointDate: String?,
    val pointTime: String?,
    val pointSnoozeMs: Long?,
    val pointStages: List<Boolean>,
    val period: WorkPeriod?,
    val reminders: Map<WorkPeriodReminderPurpose, LocalDateTime>
) {
    fun invalidReminders(zone: ZoneId): Set<WorkPeriodReminderPurpose> = reminders.entries
        .filter { (_, local) -> local.workPeriodInstant(zone) == null }.mapTo(mutableSetOf()) { it.key }

    val mode: SchedulingMode get() =
        if (period == null) SchedulingMode.POINT_IN_TIME else SchedulingMode.WORK_PERIOD
}

internal fun LocalDateTime.workPeriodInstant(zone: ZoneId) =
    zone.rules.getValidOffsets(this).firstOrNull()?.let { toInstant(it) }
