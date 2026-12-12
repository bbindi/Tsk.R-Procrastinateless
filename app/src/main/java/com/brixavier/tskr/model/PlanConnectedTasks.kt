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
): List<PlanConnectedTask> {
    val byTemplate = occurrences.groupBy { it.templateId ?: it.occurrenceId }
    return templates.filter { it.planId == planId }.map { template ->
        val rows = byTemplate[template.id].orEmpty()
        val current = rows.firstOrNull { it.isPending() } ?: rows.maxWithOrNull(
            compareBy<ReminderUiItem> { it.completedAtMs }.thenBy { it.occurrenceId }
        )
        PlanConnectedTask(template, current, current?.let { periods[it.occurrenceId] }?.takeIf { it.period != null })
    }
}
