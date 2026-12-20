package com.brixavier.tskr.ui

import com.brixavier.tskr.bloc.PeriodSelection
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodEligibility
import com.brixavier.tskr.model.WorkPeriodIssue
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import com.brixavier.tskr.model.WorkPeriodReminderPurpose
import com.brixavier.tskr.model.WorkPeriodReminderValidation
import com.brixavier.tskr.model.WorkPeriodSchedule
import com.brixavier.tskr.model.workPeriodState
import androidx.annotation.StringRes
import com.brixavier.tskr.R
import java.io.Serializable
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

internal data class WorkPeriodDraft(
    val startDate: LocalDate,
    val endDate: LocalDate = startDate,
    val timed: Boolean = false,
    val startBoundary: LocalTime? = null,
    val endBoundary: LocalTime? = null,
    val startEnabled: Boolean = false,
    val startReminder: LocalTime? = null,
    val checkInEnabled: Boolean = false,
    val checkInDate: LocalDate? = null,
    val checkInTime: LocalTime? = null,
    val endEnabled: Boolean = true,
    val endReminder: LocalTime? = null
) : Serializable {
    fun switchRangeType(useTime: Boolean): WorkPeriodDraft {
        if (timed == useTime) return this
        val inclusiveEnd = if (!useTime && endBoundary == LocalTime.MIDNIGHT && endDate > startDate) {
            endDate.minusDays(1)
        } else endDate
        return copy(timed = useTime, endDate = inclusiveEnd)
    }

    fun missingReminderFields(): Set<WorkPeriodReminderPurpose> = buildSet {
        if (!timed && startEnabled && startReminder == null) add(WorkPeriodReminderPurpose.START)
        if (checkInEnabled && (checkInDate == null || checkInTime == null)) add(WorkPeriodReminderPurpose.CHECK_IN)
        if (!timed && endEnabled && endReminder == null) add(WorkPeriodReminderPurpose.END)
    }

    fun validate(clock: Clock): PeriodDraftValidation {
        if (timed && (startBoundary == null || endBoundary == null)) {
            return PeriodDraftValidation.Invalid(R.string.editor_period_times)
        }
        val range = try {
            if (timed) WorkPeriod.Timed(startDate.atTime(startBoundary), endDate.atTime(endBoundary))
            else WorkPeriod.DateOnly(startDate, endDate)
        } catch (_: IllegalArgumentException) {
            return PeriodDraftValidation.Invalid(if (timed) R.string.editor_period_end_after_start else R.string.editor_period_end_date)
        }
        val issue = workPeriodState("", WorkPeriodEligibility.ELIGIBLE, range, clock).issue
        if (issue != null) {
            val message = when (issue) {
                WorkPeriodIssue.START_IN_GAP -> R.string.editor_period_start_gap
                WorkPeriodIssue.END_IN_GAP -> R.string.editor_period_end_gap
                else -> R.string.editor_period_zone_end
            }
            return PeriodDraftValidation.Invalid(message)
        }
        val checkIn = if (checkInEnabled) {
            val date = checkInDate
            val time = checkInTime
            if (date == null || time == null) return PeriodDraftValidation.Invalid(R.string.editor_period_check_in_required, reminder = true, reminderPurpose = WorkPeriodReminderPurpose.CHECK_IN)
            date.atTime(time)
        } else null
        val config = WorkPeriodReminderConfig(
            startEnabled = startEnabled, startTime = startReminder.takeUnless { timed },
            checkIn = checkIn, endEnabled = endEnabled, endTime = endReminder.takeUnless { timed }
        )
        return when (val validation = config.validate(range, clock.zone)) {
            is WorkPeriodReminderValidation.Invalid -> PeriodDraftValidation.Invalid(validation.messageResource(), reminder = true, reminderPurpose = validation.purpose)
            is WorkPeriodReminderValidation.Valid -> PeriodDraftValidation.Valid(PeriodSelection(range, config), validation)
        }
    }

    companion object {
        fun from(schedule: WorkPeriodSchedule?, fallbackDate: LocalDate): WorkPeriodDraft {
            val period = schedule?.period ?: return WorkPeriodDraft(fallbackDate)
            val reminders = schedule.reminders
            val start = reminders[WorkPeriodReminderPurpose.START]
            val check = reminders[WorkPeriodReminderPurpose.CHECK_IN]
            val end = reminders[WorkPeriodReminderPurpose.END]
            val range = when (period) {
                is WorkPeriod.DateOnly -> WorkPeriodDraft(period.start, period.endInclusive)
                is WorkPeriod.Timed -> WorkPeriodDraft(
                    period.start.toLocalDate(), period.endExclusive.toLocalDate(), timed = true,
                    startBoundary = period.start.toLocalTime(), endBoundary = period.endExclusive.toLocalTime()
                )
            }
            return range.copy(
                startEnabled = start != null, startReminder = start?.toLocalTime()?.takeUnless { range.timed },
                checkInEnabled = check != null, checkInDate = check?.toLocalDate(), checkInTime = check?.toLocalTime(),
                endEnabled = end != null, endReminder = end?.toLocalTime()?.takeUnless { range.timed }
            )
        }
    }
}

internal sealed interface PeriodDraftValidation {
    data class Invalid(
        @StringRes val message: Int,
        val reminder: Boolean = false,
        val reminderPurpose: WorkPeriodReminderPurpose? = null
    ) : PeriodDraftValidation
    data class Valid(val selection: PeriodSelection, val preview: WorkPeriodReminderValidation.Valid) : PeriodDraftValidation
}

@StringRes
internal fun WorkPeriodReminderPurpose.missingFieldMessage(): Int = when (this) {
    WorkPeriodReminderPurpose.START -> R.string.editor_period_start_reminder_time
    WorkPeriodReminderPurpose.CHECK_IN -> R.string.editor_period_check_in_required
    WorkPeriodReminderPurpose.END -> R.string.editor_period_end_reminder_time
}
