package com.brixavier.tskr.bloc

import androidx.room.withTransaction
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.data.WorkPeriodRecurrenceConflict
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.QuickSchedule
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodEligibility
import com.brixavier.tskr.model.WorkPeriodIssue
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.model.WorkPeriodSchedule
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.CancellationException

internal data class QuickCaptureRequest(
    val title: String,
    val taskId: String = UUID.randomUUID().toString(),
    val schedule: QuickSchedule? = null
)

internal sealed interface QuickCaptureResult {
    data class Created(val taskId: String, val occurrenceId: String) : QuickCaptureResult
    data object InvalidTitle : QuickCaptureResult
    data object InvalidSchedule : QuickCaptureResult
    data object Conflict : QuickCaptureResult
    data class PersistenceFailure(val cause: Exception) : QuickCaptureResult
}

internal data class FirstTaskSchedule(
    val occurrenceId: String,
    val selection: QuickSchedule
) {
    constructor(
        occurrenceId: String,
        date: LocalDate,
        time: LocalTime,
        notify7Days: Boolean = false,
        notify24Hours: Boolean = false,
        notifyDueNow: Boolean = false
    ) : this(occurrenceId, QuickSchedule(date, time, notify7Days, notify24Hours, notifyDueNow))
}

internal data class FirstScheduleSubmission(val occurrenceId: String, val result: WorkPeriodResult? = null)

internal fun validTaskTitle(title: String): Boolean = title.isNotBlank()

data class TaskEditorTarget(
    val template: Reminder,
    val occurrence: ReminderOccurrence,
    val schedule: WorkPeriodSchedule,
    val eligibility: WorkPeriodEligibility
) {
    fun revision(): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest(toString().toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}

data class PeriodSelection(val range: WorkPeriod, val reminders: WorkPeriodReminderConfig)

data class TaskEditorSave(
    val task: Reminder,
    val original: TaskEditorTarget?,
    val editingExisting: Boolean,
    val period: PeriodSelection?,
    val confirmConversion: Boolean = false
)

internal class TaskEditor(
    private val database: ReminderDatabase,
    private val clock: () -> Clock = Clock::systemDefaultZone
) {
    private val tasks = database.reminderDao()
    private val periods = database.workPeriodDao()

    suspend fun capture(
        request: QuickCaptureRequest,
        canCommit: (() -> Boolean)? = null
    ): QuickCaptureResult {
        if (!validTaskTitle(request.title)) return QuickCaptureResult.InvalidTitle
        return try {
            database.withTransaction {
                if (tasks.getReminderById(request.taskId) != null) return@withTransaction QuickCaptureResult.Conflict
                val clock = clock()
                val schedule = request.schedule
                if (schedule != null && !schedule.isConfirmable(clock)) return@withTransaction QuickCaptureResult.InvalidSchedule
                val task = Reminder(
                    id = request.taskId,
                    title = request.title,
                    date = schedule?.date?.toString(),
                    time = schedule?.time?.toString(),
                    notify7Days = schedule?.notify7Days == true,
                    notify24Hours = schedule?.notify24Hours == true,
                    notifyDueNow = schedule?.notifyDueNow == true,
                    createdAtMs = clock.millis()
                )
                if (canCommit?.invoke() == false) return@withTransaction QuickCaptureResult.Conflict
                val occurrence = create(task)
                if (canCommit?.invoke() == false) throw CaptureCommitDenied()
                QuickCaptureResult.Created(task.id, occurrence.id)
            }
        } catch (_: CaptureCommitDenied) {
            QuickCaptureResult.Conflict
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            QuickCaptureResult.PersistenceFailure(failure)
        }
    }

    private class CaptureCommitDenied : RuntimeException()

    suspend fun firstSchedule(request: FirstTaskSchedule): WorkPeriodResult {
        val original = target(request.occurrenceId) ?: return WorkPeriodResult.MissingOccurrence
        if (!original.occurrence.isPending() || !original.template.isActive || original.schedule.period != null ||
            original.schedule.pointDate != null || original.schedule.pointTime != null ||
            original.template.date != null || original.template.time != null) return WorkPeriodResult.Conflict
        val selected = request.selection
        val task = original.template.copy(date = selected.date.toString(), time = selected.time.toString(),
            notify7Days = selected.notify7Days, notify24Hours = selected.notify24Hours, notifyDueNow = selected.notifyDueNow)
        return save(TaskEditorSave(task, original, true, null), confirmedSchedule = selected)
    }

    private suspend fun create(task: Reminder): ReminderOccurrence {
        val occurrence = initialTaskOccurrence(task)
        tasks.createReminderWithOccurrence(task, occurrence)
        return occurrence
    }

    suspend fun target(exactId: String): TaskEditorTarget? = database.withTransaction {
        val occurrence = tasks.getOccurrenceById(exactId) ?: return@withTransaction null
        val template = tasks.getReminderById(occurrence.templateId ?: occurrence.id)
            ?: return@withTransaction null
        val schedule = periods.schedule(exactId) ?: return@withTransaction null
        val owner = periods.owner(exactId) ?: return@withTransaction null
        TaskEditorTarget(template, occurrence, schedule, owner.eligibility())
    }

    suspend fun save(request: TaskEditorSave, confirmedSchedule: QuickSchedule? = null): WorkPeriodResult = try {
        database.withTransaction {
            val task = request.task
            val original = request.original
            val selection = request.period
            val clock = clock()
            if (confirmedSchedule != null && !confirmedSchedule.isConfirmable(clock)) {
                reject(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_POINT_SCHEDULE))
            }
            if (!validTaskTitle(task.title)) reject(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_TITLE))
            if ((task.date == null) != (task.time == null) ||
                task.date == null && (task.isRecurring() || selection != null || task.notify7Days ||
                    task.notify24Hours || task.notifyDueNow)) {
                reject(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_POINT_SCHEDULE))
            }
            if (task.date != null && (task.date != original?.template?.date || task.time != original?.template?.time) &&
                runCatching { LocalDateTime.parse("${task.date}T${task.time}") }.isFailure) {
                reject(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_POINT_SCHEDULE))
            }
            if (selection != null && task.isRecurring()) {
                reject(WorkPeriodResult.Ineligible(WorkPeriodEligibility.RECURRING))
            }
            if (!request.editingExisting) {
                if (tasks.getReminderById(task.id) != null) reject(WorkPeriodResult.Conflict)
                val occurrence = create(task)
                if (selection != null) {
                    val current = checkNotNull(periods.schedule(occurrence.id))
                    requireSuccess(periods.configure(occurrence.id, current, selection.range,
                        selection.reminders, clock, authorizeConversion = true))
                }
            } else if (original == null) {
                // Existing ordinary templates can still be edited when they have no occurrence.
                val template = tasks.getReminderById(task.id) ?: reject(WorkPeriodResult.MissingOccurrence)
                if (selection != null || tasks.hasWorkPeriod(template.id)) reject(WorkPeriodResult.Conflict)
                if (template.date != null && task.date == null) reject(WorkPeriodResult.Conflict)
                tasks.editReminderWithSessionGuard(task)
            } else {
                val id = original.occurrence.id
                val current = target(id) ?: reject(WorkPeriodResult.MissingOccurrence)
                if (current != original || current.template.id != task.id) reject(WorkPeriodResult.Conflict)
                val existingPeriod = current.schedule.period
                if (task.date == null && (current.schedule.pointDate != null || existingPeriod != null)) {
                    reject(WorkPeriodResult.Conflict)
                }
                if (selection == null && existingPeriod == null) {
                    val firstPoint = current.schedule.pointDate == null && task.date != null
                    if (firstPoint && (!current.template.isActive ||
                            tasks.getOccurrencesForTemplate(task.id).singleOrNull { it.isPending() }?.id != id)) {
                        reject(WorkPeriodResult.Conflict)
                    }
                    tasks.editReminderWithSessionGuard(task)
                    if (current.occurrence.isPending() && !firstPoint) {
                        tasks.updateOccurrenceChecklist(id, task.subTasksRaw)
                    }
                } else {
                    if (selection == null) {
                        val point = runCatching { LocalDateTime.parse("${task.date}T${task.time}") }.getOrNull()
                            ?: reject(WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_POINT_SCHEDULE))
                        requireSuccess(periods.convertToPoint(id, current.schedule, point, clock, request.confirmConversion))
                    } else {
                        requireSuccess(periods.configure(id, current.schedule, selection.range, selection.reminders,
                            clock, request.confirmConversion))
                    }
                    val updated = checkNotNull(tasks.getOccurrenceById(id))
                    // The canonical conversion owns scheduling fields. The editor applies content to that exact row.
                    val template = if (selection == null) task else task.copy(
                        date = current.template.date, time = current.template.time,
                        notify7Days = current.template.notify7Days, notify24Hours = current.template.notify24Hours,
                        notifyDueNow = current.template.notifyDueNow
                    )
                    tasks.update(template)
                    tasks.updateOccurrence(updated.copy(
                        title = task.title, priority = task.priority, subTasksRaw = task.subTasksRaw,
                        planId = task.planId,
                        notify7Days = if (selection == null) task.notify7Days else updated.notify7Days,
                        notify24Hours = if (selection == null) task.notify24Hours else updated.notify24Hours,
                        notifyDueNow = if (selection == null) task.notifyDueNow else updated.notifyDueNow
                    ))
                }
            }
            WorkPeriodResult.Success
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (rejected: RejectedSave) {
        rejected.result
    } catch (_: WorkPeriodRecurrenceConflict) {
        WorkPeriodResult.Ineligible(WorkPeriodEligibility.RECURRING)
    } catch (failure: Exception) {
        WorkPeriodResult.PersistenceFailure(failure)
    }

    private fun requireSuccess(result: WorkPeriodResult) {
        if (result != WorkPeriodResult.Success) reject(result)
    }

    private fun reject(result: WorkPeriodResult): Nothing = throw RejectedSave(result)

    private class RejectedSave(val result: WorkPeriodResult) : RuntimeException()
}
