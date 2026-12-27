package com.brixavier.tskr.model

internal data class PlanConnectedTask(
    val template: Reminder,
    val occurrence: ReminderUiItem?,
    val workPeriod: WorkPeriodState?
) {
    val completed: Boolean get() = if (workPeriod != null) occurrence?.isCompleted() == true else !template.isActive
}

internal fun planConnectedTasks(
    planId: String,
    templates: List<Reminder>,
    occurrences: List<ReminderUiItem>,
    periods: Map<String, WorkPeriodState>
): List<PlanConnectedTask> = connectedTaskProjection(
    templates.filter { it.planId == planId }, occurrences, periods
)

internal fun connectedTaskProgressByPlan(
    templates: List<Reminder>,
    occurrences: List<ReminderUiItem>,
    periods: Map<String, WorkPeriodState>
): Map<String, PlanProgress> = connectedTaskProjection(templates.filter { it.planId != null }, occurrences, periods)
    .groupBy { checkNotNull(it.template.planId) }
    .mapValues { (id, tasks) -> PlanProgress(id, completedTasks = tasks.count { it.completed }, totalTasks = tasks.size) }

/**
 * Combines lightweight plan steps and connected tasks into one unified [PlanProgress]
 * so Home and Plans surfaces never ignore connected tasks.
 */
internal fun combinedPlanProgress(
    planId: String,
    stepProgress: PlanProgress?,
    connectedProgress: PlanProgress?
): PlanProgress = PlanProgress(
    planId = planId,
    completedTasks = (stepProgress?.completedTasks ?: 0) + (connectedProgress?.completedTasks ?: 0),
    totalTasks = (stepProgress?.totalTasks ?: 0) + (connectedProgress?.totalTasks ?: 0)
)

private fun connectedTaskProjection(
    templates: List<Reminder>,
    occurrences: List<ReminderUiItem>,
    periods: Map<String, WorkPeriodState>
): List<PlanConnectedTask> {
    val byTemplate = occurrences.groupBy { it.templateId ?: it.occurrenceId }
    return templates.map { template ->
        val rows = byTemplate[template.id].orEmpty()
        val current = rows.firstOrNull { it.isPending() } ?: rows.maxWithOrNull(
            compareBy<ReminderUiItem> { it.completedAtMs }.thenBy { it.occurrenceId }
        )
        PlanConnectedTask(template, current, current?.let { periods[it.occurrenceId] }?.takeIf { it.period != null })
    }
}
