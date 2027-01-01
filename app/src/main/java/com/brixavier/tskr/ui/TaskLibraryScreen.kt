package com.brixavier.tskr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.R
import com.brixavier.tskr.ad.AdManager
import com.brixavier.tskr.ad.NativeAdCard
import com.brixavier.tskr.ad.NativeAdEligibility
import com.brixavier.tskr.bloc.ReminderEvent
import com.brixavier.tskr.bloc.ReminderState
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodState
import com.brixavier.tskr.model.WorkPeriodStatus
import com.brixavier.tskr.personality.ActionType
import com.brixavier.tskr.personality.PersonalityContext
import com.brixavier.tskr.personality.PersonalityEngine
import com.brixavier.tskr.ui.theme.getImportantBadgeContainerColor
import com.brixavier.tskr.ui.theme.getImportantBadgeContentColor
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.util.Locale

private val filterOrder = listOf(
    TaskFilter.ALL, TaskFilter.UNSCHEDULED, TaskFilter.ACTIVE,
    TaskFilter.RECURRING, TaskFilter.COMPLETED, TaskFilter.OVERDUE
)

internal enum class TaskLibrarySection(val label: String) {
    OVERDUE("Overdue"),
    TODAY("Today"),
    TOMORROW("Tomorrow"),
    LATER("Later"),
    UNSCHEDULED("Unscheduled"),
    COMPLETED("Completed")
}

internal fun classifyTaskSection(
    task: Reminder,
    overdue: Boolean,
    point: LocalDateTime?,
    period: WorkPeriodState?,
    today: LocalDate
): TaskLibrarySection {
    if (!task.isActive) return TaskLibrarySection.COMPLETED
    if (overdue) return TaskLibrarySection.OVERDUE
    if (period?.period != null) {
        if (period.status == WorkPeriodStatus.IN_PERIOD) return TaskLibrarySection.TODAY
        val startDate = when (val p = period.period) {
            is WorkPeriod.DateOnly -> p.start
            is WorkPeriod.Timed -> p.start.toLocalDate()
        }
        return when {
            !startDate.isAfter(today) -> TaskLibrarySection.TODAY
            startDate == today.plusDays(1) -> TaskLibrarySection.TOMORROW
            else -> TaskLibrarySection.LATER
        }
    }
    val date = point?.toLocalDate() ?: return TaskLibrarySection.UNSCHEDULED
    return when {
        !date.isAfter(today) -> TaskLibrarySection.TODAY
        date == today.plusDays(1) -> TaskLibrarySection.TOMORROW
        else -> TaskLibrarySection.LATER
    }
}

@Composable
internal fun TasksPage(
    state: ReminderState,
    personalityEngine: PersonalityEngine,
    selectedFilter: TaskFilter,
    onFilterSelected: (TaskFilter) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    listState: LazyListState,
    unscheduledCount: Int,
    unscheduledOccurrences: Map<String, String>,
    onOpenTask: (String) -> Unit,
    adManager: AdManager?,
    onEvent: (ReminderEvent) -> Unit,
    onOpenSettings: () -> Unit,
    bottomClearance: Dp
) {
    val canRequestAds = adManager?.canRequestAds?.collectAsState()?.value ?: false
    val isSdkInitialized = adManager?.isInitialized?.collectAsState()?.value ?: false
    val now = taskPresentationTime()
    val today = now.toLocalDate()

    // Match pending occurrences by templateId ?: id (earliest pending first) so Tasks and Home never disagree.
    val pendingOccMap = remember(state.pendingOccurrences) {
        state.pendingOccurrences
            .groupBy { it.templateId ?: it.id }
            .mapValues { (_, list) ->
                list.minWithOrNull(compareBy<ReminderOccurrence> {
                    if (it.date != null && it.time != null) "${it.date} ${it.time}" else "\uFFFF"
                }.thenBy { it.id })
            }
    }
    val completedOccMap = remember(state.completedOccurrences) {
        state.completedOccurrences.associateBy { it.templateId ?: it.id }
    }
    val planMap = remember(state.plans) { state.plans.associateBy { it.id } }
    val reminders = remember(state.reminders, pendingOccMap) {
        state.reminders.map { reminder ->
            val pending = pendingOccMap[reminder.id]
            if (reminder.isActive && pending != null) {
                reminder.copy(date = pending.date, time = pending.time, subTasksRaw = pending.subTasksRaw)
            } else reminder
        }
    }
    val periodsByTask = remember(state.completedOccurrences, state.pendingOccurrences, state.workPeriods) {
        (state.completedOccurrences + state.pendingOccurrences).mapNotNull { occurrence ->
            state.workPeriods[occurrence.id]?.takeIf { it.period != null }
                ?.let { (occurrence.templateId ?: occurrence.id) to it }
        }.toMap()
    }
    val pointsByTask = remember(reminders) {
        reminders.associate { it.id to taskLocalDateTime(it.date, it.time) }
    }
    val overdueIds = remember(reminders, pointsByTask, periodsByTask, now) {
        reminders.mapNotNullTo(mutableSetOf()) { task ->
            task.id.takeIf { isLibraryTaskOverdue(task.isActive, pointsByTask[task.id], periodsByTask[task.id], now) }
        }
    }
    val counts = remember(reminders, overdueIds, unscheduledCount) {
        mapOf(
            TaskFilter.ALL to reminders.size,
            TaskFilter.UNSCHEDULED to unscheduledCount,
            TaskFilter.ACTIVE to reminders.count { it.isActive },
            TaskFilter.RECURRING to reminders.count { it.isActive && it.isRecurring() },
            TaskFilter.COMPLETED to reminders.count { !it.isActive },
            TaskFilter.OVERDUE to overdueIds.size
        )
    }
    val query = searchQuery.trim().lowercase(Locale.US)
    val filtered = remember(reminders, selectedFilter, query, planMap, completedOccMap, overdueIds, unscheduledOccurrences) {
        reminders.filter { reminder ->
            val matchesFilter = when (selectedFilter) {
                TaskFilter.ALL -> true
                TaskFilter.ACTIVE -> reminder.isActive
                TaskFilter.RECURRING -> reminder.isActive && reminder.isRecurring()
                TaskFilter.COMPLETED -> !reminder.isActive
                TaskFilter.OVERDUE -> reminder.id in overdueIds
                TaskFilter.UNSCHEDULED -> reminder.id in unscheduledOccurrences
            }
            matchesFilter && (query.isEmpty() || reminder.title.lowercase(Locale.US).contains(query) ||
                reminder.notes.lowercase(Locale.US).contains(query) || reminder.subTasksRaw.lowercase(Locale.US).contains(query) ||
                planMap[reminder.planId]?.name?.lowercase(Locale.US)?.contains(query) == true)
        }
    }

    val groupedSections = remember(filtered, overdueIds, pointsByTask, periodsByTask, today, completedOccMap) {
        val buckets = filtered.groupBy { task ->
            classifyTaskSection(task, task.id in overdueIds, pointsByTask[task.id], periodsByTask[task.id], today)
        }
        TaskLibrarySection.entries.mapNotNull { section ->
            val list = buckets[section].orEmpty()
            if (list.isEmpty()) null else section to list.sortedWith { first, second ->
                if (!first.isActive) {
                    val recent = (completedOccMap[second.id]?.completedAtMs ?: 0L)
                        .compareTo(completedOccMap[first.id]?.completedAtMs ?: 0L)
                    if (recent != 0) recent else "${second.date} ${second.time}".compareTo("${first.date} ${first.time}")
                } else {
                    val priority = second.isImportant().compareTo(first.isImportant())
                    if (priority != 0) priority else "${first.date} ${first.time}".compareTo("${second.date} ${second.time}")
                }
            }
        }
    }
    val flatTasks = remember(groupedSections) { groupedSections.flatMap { it.second } }

    val emptyLibraryCopy = remember(personalityEngine, reminders.isEmpty()) {
        if (reminders.isEmpty()) personalityEngine.getMessage(PersonalityContext(ActionType.EMPTY_STATE)).text else ""
    }

    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = TskRSpacing.ScreenMargin, end = TskRSpacing.ScreenMargin, top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TskRScreenHeader(
            title = stringResource(R.string.task_library_title),
            onOpenSettings = onOpenSettings
        )
        TextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(stringResource(R.string.task_search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, stringResource(R.string.task_search_clear))
                    }
                }
            } else null,
            modifier = Modifier.fillMaxWidth().testTag("task-library-search"),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = tskRFilledTextFieldColors()
        )
        LibraryFilterRow(selectedFilter, counts, flatTasks.size, query.isNotEmpty(), onFilterSelected)

        LazyColumn(
            Modifier.fillMaxWidth().weight(1f).testTag("task-library-list"),
            state = listState,
            contentPadding = PaddingValues(top = 4.dp, bottom = bottomClearance),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (flatTasks.isEmpty()) {
                item("tasks-empty") {
                    val message = when {
                        query.isNotEmpty() -> stringResource(R.string.task_search_empty)
                        selectedFilter == TaskFilter.UNSCHEDULED -> stringResource(R.string.unscheduled_empty)
                        selectedFilter == TaskFilter.OVERDUE -> stringResource(R.string.task_empty_overdue)
                        selectedFilter == TaskFilter.RECURRING -> stringResource(R.string.task_empty_recurring)
                        selectedFilter == TaskFilter.COMPLETED -> stringResource(R.string.task_empty_completed)
                        selectedFilter == TaskFilter.ACTIVE -> stringResource(R.string.task_empty_active)
                        else -> emptyLibraryCopy
                    }
                    TskREmptyState(
                        icon = Icons.Outlined.CheckCircle,
                        title = "Nothing here",
                        body = message
                    )
                }
            } else {
                val adIndex = NativeAdEligibility.getTaskLibraryAdIndex(flatTasks.size)
                val showAd = adManager != null && NativeAdEligibility.shouldShowTaskLibraryAd(
                    taskCount = flatTasks.size, canRequestAds = canRequestAds, isSdkInitialized = isSdkInitialized
                )
                var runningIndex = 0
                groupedSections.forEach { (section, sectionTasks) ->
                    val startIndex = runningIndex
                    runningIndex += sectionTasks.size
                    item(key = "section-${section.name}") {
                        Text(
                            text = section.label,
                            modifier = Modifier
                                .padding(top = if (startIndex == 0) 4.dp else 8.dp, bottom = 2.dp)
                                .semantics { heading() },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (section == TaskLibrarySection.OVERDUE) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    itemsIndexed(sectionTasks, key = { _, task -> task.id }) { localIndex, task ->
                        val globalIndex = startIndex + localIndex
                        Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TaskLibraryCard(
                                task = task,
                                plan = planMap[task.planId],
                                point = pointsByTask[task.id],
                                period = periodsByTask[task.id],
                                now = now,
                                overdue = task.id in overdueIds,
                                onOpen = { onOpenTask(unscheduledOccurrences[task.id] ?: pendingOccMap[task.id]?.id ?: task.id) },
                                onToggle = {
                                    val target = if (task.isActive) pendingOccMap[task.id] else completedOccMap[task.id]
                                    target?.let { onEvent(ReminderEvent.ToggleReminder(it.id, !task.isActive)) }
                                }
                            )
                            if (showAd && globalIndex == adIndex - 1) {
                                NativeAdCard(adManager)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryFilterRow(
    selectedFilter: TaskFilter,
    counts: Map<TaskFilter, Int>,
    results: Int,
    searching: Boolean,
    onFilterSelected: (TaskFilter) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val numbers = insightsNumbers()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box {
            FilledTonalButton(
                onClick = { expanded = true },
                modifier = Modifier.heightIn(min = TskRSpacing.MinTouchTarget).testTag("task-library-filter"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
            ) {
                Text(selectedFilter.shortLabel(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                Icon(Icons.Default.ArrowDropDown, stringResource(R.string.task_filter_accessibility))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                filterOrder.forEach { filter ->
                    DropdownMenuItem(
                        modifier = Modifier.semantics { selected = filter == selectedFilter },
                        text = { Text(stringResource(filter.label(), numbers.format(counts.getValue(filter)))) },
                        onClick = {
                            expanded = false
                            onFilterSelected(filter)
                        }
                    )
                }
            }
        }
        // Single unified task count on the right (no duplicate count inside the filter pill)
        Text(
            text = pluralStringResource(
                if (searching) R.plurals.task_search_results else R.plurals.task_results,
                results,
                results
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun TaskFilter.shortLabel(): String = when (this) {
    TaskFilter.ALL -> "All"
    TaskFilter.UNSCHEDULED -> "Loose Ends"
    TaskFilter.ACTIVE -> "Active"
    TaskFilter.RECURRING -> "Recurring"
    TaskFilter.COMPLETED -> "Completed"
    TaskFilter.OVERDUE -> "Overdue"
}

private fun TaskFilter.label(): Int = when (this) {
    TaskFilter.ALL -> R.string.task_filter_all
    TaskFilter.UNSCHEDULED -> R.string.task_filter_unscheduled
    TaskFilter.ACTIVE -> R.string.task_filter_active
    TaskFilter.RECURRING -> R.string.task_filter_recurring
    TaskFilter.COMPLETED -> R.string.task_filter_completed
    TaskFilter.OVERDUE -> R.string.task_filter_overdue
}

@Composable
private fun TaskLibraryCard(
    task: Reminder,
    plan: Plan?,
    point: LocalDateTime?,
    period: WorkPeriodState?,
    now: ZonedDateTime,
    overdue: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val completed = !task.isActive
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (task.isImportant() && !completed) {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = stringResource(R.string.task_important),
                            modifier = Modifier.size(14.dp),
                            tint = colors.error
                        )
                    }
                    Text(
                        task.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (completed) colors.onSurfaceVariant else colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TaskScheduleLine(taskScheduleLabel(point, period, now, completed, overdue), overdue)
                val metaParts = buildList {
                    if (plan != null) add(plan.name)
                    if (task.isRecurring()) add(buildRecurrenceSummary(task.toRecurrenceRule()))
                    if (task.subTasksRaw.isNotBlank()) {
                        val steps = task.subTasksRaw.split("|").filter { it.isNotBlank() }
                        add("${steps.count { it.trim().startsWith("[x] ") }}/${steps.size} steps")
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onToggle, modifier = Modifier.size(TskRSpacing.MinTouchTarget)) {
                Icon(
                    imageVector = if (completed) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = stringResource(
                        if (completed) R.string.task_restore_action else R.string.task_complete_action,
                        task.title
                    ),
                    tint = if (completed) colors.primary else colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun TaskPriorityLabel(important: Boolean) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    Surface(
        color = if (important) getImportantBadgeContainerColor(isDark) else colors.surfaceContainerHigh,
        contentColor = if (important) getImportantBadgeContentColor(isDark) else colors.onSurfaceVariant,
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (important) Icon(Icons.Outlined.Flag, null, Modifier.size(12.dp))
            Text(
                stringResource(if (important) R.string.task_important else R.string.task_normal),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
