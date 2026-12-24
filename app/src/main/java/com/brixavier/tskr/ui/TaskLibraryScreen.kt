package com.brixavier.tskr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.luminance
import com.brixavier.tskr.ui.theme.getImportantBadgeContainerColor
import com.brixavier.tskr.ui.theme.getImportantBadgeContentColor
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
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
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
import com.brixavier.tskr.model.WorkPeriodState
import com.brixavier.tskr.personality.ActionType
import com.brixavier.tskr.personality.PersonalityContext
import com.brixavier.tskr.personality.PersonalityEngine
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.util.Locale

private val filterOrder = listOf(
    TaskFilter.ALL, TaskFilter.UNSCHEDULED, TaskFilter.ACTIVE,
    TaskFilter.RECURRING, TaskFilter.COMPLETED, TaskFilter.OVERDUE
)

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
    val pendingOccMap = remember(state.pendingOccurrences) { state.pendingOccurrences.associateBy { it.templateId } }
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
        }.sortedWith { first, second ->
            fun group(task: Reminder) = when {
                !task.isActive -> 2
                task.id in overdueIds -> 0
                else -> 1
            }
            val groupOrder = group(first).compareTo(group(second))
            if (groupOrder != 0) {
                groupOrder
            } else if (!first.isActive) {
                val recent = (completedOccMap[second.id]?.completedAtMs ?: 0L)
                    .compareTo(completedOccMap[first.id]?.completedAtMs ?: 0L)
                if (recent != 0) recent else "${second.date} ${second.time}".compareTo("${first.date} ${first.time}")
            } else {
                val priority = second.isImportant().compareTo(first.isImportant())
                if (priority != 0) priority else "${first.date} ${first.time}".compareTo("${second.date} ${second.time}")
            }
        }
    }
    val emptyLibraryCopy = remember(personalityEngine, reminders.isEmpty()) {
        if (reminders.isEmpty()) personalityEngine.getMessage(PersonalityContext(ActionType.EMPTY_STATE)).text else ""
    }

    Column(Modifier.fillMaxWidth().statusBarsPadding()
        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.task_library_title), Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = "Settings") }
        }
        TextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(stringResource(R.string.task_search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, stringResource(R.string.task_search_clear))
                    }
                }
            } else null,
            modifier = Modifier.fillMaxWidth().testTag("task-library-search"),
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
        LibraryFilters(selectedFilter, counts, filtered.size, query.isNotEmpty(), onFilterSelected)
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f).testTag("task-library-list"),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    val message = when {
                        query.isNotEmpty() -> stringResource(R.string.task_search_empty)
                        selectedFilter == TaskFilter.UNSCHEDULED -> stringResource(R.string.unscheduled_empty)
                        selectedFilter == TaskFilter.OVERDUE -> stringResource(R.string.task_empty_overdue)
                        selectedFilter == TaskFilter.RECURRING -> stringResource(R.string.task_empty_recurring)
                        selectedFilter == TaskFilter.COMPLETED -> stringResource(R.string.task_empty_completed)
                        selectedFilter == TaskFilter.ACTIVE -> stringResource(R.string.task_empty_active)
                        else -> emptyLibraryCopy
                    }
                    Text(message, Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 24.dp),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                val adIndex = NativeAdEligibility.getTaskLibraryAdIndex(filtered.size)
                val showAd = adManager != null && NativeAdEligibility.shouldShowTaskLibraryAd(
                    taskCount = filtered.size, canRequestAds = canRequestAds, isSdkInitialized = isSdkInitialized
                )
                itemsIndexed(filtered, key = { _, task -> task.id }) { index, task ->
                    Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaskLibraryCard(task, planMap[task.planId], pointsByTask[task.id], periodsByTask[task.id], now,
                            overdue = task.id in overdueIds,
                            onOpen = { onOpenTask(unscheduledOccurrences[task.id] ?: task.id) },
                            onToggle = { onEvent(ReminderEvent.ToggleReminder(task.id, !task.isActive)) })
                        if (showAd && index == adIndex - 1) NativeAdCard(adManager)
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryFilters(
    selectedFilter: TaskFilter,
    counts: Map<TaskFilter, Int>,
    results: Int,
    searching: Boolean,
    onFilterSelected: (TaskFilter) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val numbers = insightsNumbers()
    val picker: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier) {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("task-library-filter")) {
                Text(stringResource(selectedFilter.label(), numbers.format(counts.getValue(selectedFilter))),
                    Modifier.weight(1f, fill = false))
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
    }
    val count: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            Text(pluralStringResource(if (searching) R.plurals.task_search_results else R.plurals.task_results,
                results, results), style = MaterialTheme.typography.bodySmall)
            if (searching) Text(stringResource(R.string.task_filter_whole_library),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 310.dp * LocalDensity.current.fontScale) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                picker(Modifier.weight(0.52f))
                count(Modifier.weight(0.48f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                picker(Modifier.fillMaxWidth())
                count(Modifier.fillMaxWidth())
            }
        }
    }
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
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 7.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(task.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (completed) Text(stringResource(R.string.task_completed), style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant)
                if (task.isImportant() && !completed) TaskPriorityLabel(true)
                TaskScheduleLine(taskScheduleLabel(point, period, now, completed, overdue), overdue)
                if (plan != null) TaskMetadataLine(Icons.Outlined.Flag, plan.name)
                if (task.isRecurring()) TaskMetadataLine(Icons.Outlined.Repeat, buildRecurrenceSummary(task.toRecurrenceRule()))
                if (task.subTasksRaw.isNotBlank()) {
                    val steps = remember(task.subTasksRaw) { task.subTasksRaw.split("|").filter { it.isNotBlank() } }
                    TaskMetadataLine(Icons.Outlined.Checklist,
                        stringResource(R.string.task_checklist_progress, steps.count { it.trim().startsWith("[x] ") }, steps.size))
                }
                if (task.notes.isNotBlank()) Text(task.notes, style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onToggle, modifier = Modifier.size(48.dp)) {
                Icon(if (completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = stringResource(if (completed) R.string.task_restore_action else R.string.task_complete_action, task.title),
                    tint = if (completed) colors.primary else colors.onSurfaceVariant)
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
