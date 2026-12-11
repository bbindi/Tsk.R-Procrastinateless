package com.brixavier.tskr.bloc

import androidx.room.withTransaction
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.data.WorkPeriodRecurrenceConflict
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodEligibility
import com.brixavier.tskr.model.WorkPeriodIssue
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.model.WorkPeriodSchedule
import java.time.Clock
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException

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

    suspend fun target(exactId: String): TaskEditorTarget? = database.withTransaction {
        val occurrence = tasks.getOccurrenceById(exactId) ?: return@withTransaction null
        val template = tasks.getReminderById(occurrence.templateId ?: occurrence.id)
            ?: return@withTransaction null
        val schedule = periods.schedule(exactId) ?: return@withTransaction null
        val owner = periods.owner(exactId) ?: return@withTransaction null
        TaskEditorTarget(template, occurrence, schedule, owner.eligibility())
    }

    suspend fun save(request: TaskEditorSave): WorkPeriodResult = try {
        database.withTransaction {
            val task = request.task
            val original = request.original
            val selection = request.period
            val clock = clock()
            if (selection != null && task.isRecurring()) {
                reject(WorkPeriodResult.Ineligible(WorkPeriodEligibility.RECURRING))
            }
            if (!request.editingExisting) {
                if (tasks.getReminderById(task.id) != null) reject(WorkPeriodResult.Conflict)
                val occurrence = initialTaskOccurrence(task)
                tasks.createReminderWithOccurrence(task, occurrence)
                if (selection != null) {
                    val current = checkNotNull(periods.schedule(occurrence.id))
                    requireSuccess(periods.configure(occurrence.id, current, selection.range,
                        selection.reminders, clock, authorizeConversion = true))
                }
            } else if (original == null) {
                // Existing ordinary templates can still be edited when they have no occurrence.
                val template = tasks.getReminderById(task.id) ?: reject(WorkPeriodResult.MissingOccurrence)
                if (selection != null || tasks.hasWorkPeriod(template.id)) reject(WorkPeriodResult.Conflict)
                tasks.editReminderWithSessionGuard(task)
            } else {
                val id = original.occurrence.id
                val current = target(id) ?: reject(WorkPeriodResult.MissingOccurrence)
                if (current != original || current.template.id != task.id) reject(WorkPeriodResult.Conflict)
                val existingPeriod = current.schedule.period
                if (selection == null && existingPeriod == null) {
                    tasks.editReminderWithSessionGuard(task)
                    if (current.occurrence.isPending()) {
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
