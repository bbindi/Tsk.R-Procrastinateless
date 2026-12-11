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
    internal fun localTimes(period: WorkPeriod, zone: ZoneId): Map<WorkPeriodReminderPurpose, LocalDateTime>? {
        val times = mutableMapOf<WorkPeriodReminderPurpose, LocalDateTime>()
        when (period) {
            is WorkPeriod.DateOnly -> {
                if (startEnabled) times[WorkPeriodReminderPurpose.START] =
                    period.start.atTime(startTime ?: return null)
                if (endEnabled) times[WorkPeriodReminderPurpose.END] =
                    period.endInclusive.atTime(endTime ?: return null)
                if (checkIn != null && checkIn.toLocalDate() !in period) return null
            }
            is WorkPeriod.Timed -> {
                if (startTime != null || endTime != null) return null
                if (startEnabled) times[WorkPeriodReminderPurpose.START] = period.start
                if (endEnabled) times[WorkPeriodReminderPurpose.END] = period.endExclusive
                if (checkIn != null && (checkIn <= period.start || checkIn >= period.endExclusive)) return null
            }
        }
        if (checkIn != null) times[WorkPeriodReminderPurpose.CHECK_IN] = checkIn
        val startReminder = times[WorkPeriodReminderPurpose.START]
        val endReminder = times[WorkPeriodReminderPurpose.END]
        if (startReminder != null && endReminder != null && startReminder > endReminder) return null
        val resolved = times.values.map { it.workPeriodInstant(zone) ?: return null }
        if (resolved.distinct().size != times.size) return null
        return times
    }
}

enum class SchedulingMode { POINT_IN_TIME, WORK_PERIOD }

data class WorkPeriodSchedule(
    val pointDate: String,
    val pointTime: String,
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
