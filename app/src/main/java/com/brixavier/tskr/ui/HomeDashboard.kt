package com.brixavier.tskr.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.model.ReminderUiItem
import com.brixavier.tskr.model.WeeklyProgress
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodEligibility
import com.brixavier.tskr.model.WorkPeriodStatus
import com.brixavier.tskr.model.workPeriodState
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import java.util.Date

internal data class HomeAttentionItem(
    val task: ReminderUiItem,
    val start: LocalDateTime,
    val overdue: Boolean,
    val importantToday: Boolean,
    val periodStatus: WorkPeriodStatus? = null
)

internal fun homeAttentionPreview(tasks: List<ReminderUiItem>, clock: Clock): List<HomeAttentionItem> {
    val now = LocalDateTime.now(clock)
    val candidates = tasks.asSequence().filter { it.isPending() }.mapNotNull { task ->
        val period = task.workPeriod
        if (period != null) {
            val status = workPeriodState(task.occurrenceId, WorkPeriodEligibility.ELIGIBLE, period, clock).status
                ?: return@mapNotNull null
            val start = when (period) {
                is WorkPeriod.DateOnly -> period.start.atStartOfDay()
                is WorkPeriod.Timed -> period.start
            }
            HomeAttentionItem(task, start, status == WorkPeriodStatus.OVERDUE, false, status)
        } else {
            val date = task.date ?: return@mapNotNull null
            val time = task.time ?: return@mapNotNull null
            val start = try {
                LocalDateTime.parse("${date}T$time")
            } catch (_: DateTimeParseException) {
                return@mapNotNull null
            }
            val overdue = start.isBefore(now)
            val importantToday = !overdue && task.isImportant() && start.toLocalDate() == now.toLocalDate()
            HomeAttentionItem(task, start, overdue, importantToday)
        }
    }.distinctBy { it.task.occurrenceId }.sortedWith(
        compareBy<HomeAttentionItem> {
            when {
                it.overdue -> 0
                it.importantToday -> 1
                it.periodStatus == WorkPeriodStatus.IN_PERIOD -> 2
                else -> 3
            }
        }.thenBy { it.start }.thenBy { it.task.occurrenceId }
    ).toList()
    val important = candidates.firstOrNull { it.importantToday }
    val firstOverdue = candidates.firstOrNull { it.overdue }
    val inProgress = candidates.firstOrNull { it.periodStatus == WorkPeriodStatus.IN_PERIOD }
    return (listOfNotNull(firstOverdue, important, inProgress) + candidates)
        .distinctBy { it.task.occurrenceId }.take(3)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeGreeting(greeting: String, message: String, streak: Int, onSettings: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tsk.R", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Settings") }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text(greeting, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold)
            if (streak > 0) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocalFireDepartment, null, Modifier.size(16.dp))
                        Text("$streak day streak", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun HomeAttention(items: List<HomeAttentionItem>, clock: Clock, onViewAll: () -> Unit,
                           onOpen: (ReminderUiItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Needs your attention", Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            TextButton(onClick = onViewAll) { Text("View all") }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth()) {
                if (items.isEmpty()) {
                    Text("No scheduled commitments need your attention.",
                        Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items.forEachIndexed { index, entry ->
                    key(entry.task.occurrenceId) {
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                        val task = entry.task
                        val period = task.workPeriod
                        val (icon, accent) = when {
                            entry.overdue -> Icons.Default.ErrorOutline to MaterialTheme.colorScheme.error
                            period != null -> Icons.Default.DateRange to MaterialTheme.colorScheme.tertiary
                            task.isImportant() -> Icons.Default.Flag to MaterialTheme.colorScheme.error
                            else -> Icons.Default.Schedule to MaterialTheme.colorScheme.primary
                        }
                        val subtitle = if (period != null) {
                            val status = when (entry.periodStatus) {
                                WorkPeriodStatus.OVERDUE -> "Overdue"
                                WorkPeriodStatus.IN_PERIOD -> "In progress"
                                else -> "Upcoming"
                            }
                            "${workPeriodLabel(period)} · $status"
                        } else {
                            val time = getRelativeTimeSpan(task.date, task.time, Date.from(clock.instant()))
                            val status = when {
                                entry.overdue && time == "Yesterday" -> "Overdue · Yesterday"
                                entry.overdue && !time.startsWith("Overdue") -> "Overdue"
                                entry.importantToday -> {
                                    val formatter = android.text.format.DateFormat.getTimeFormat(LocalContext.current)
                                    "Today, ${formatter.format(Date.from(entry.start.atZone(clock.zone).toInstant()))}"
                                }
                                else -> time
                            }
                            if (task.isImportant()) "$status · Important" else status
                        }
                        Surface(onClick = { onOpen(task) }, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = .12f)),
                                    contentAlignment = Alignment.Center) { Icon(icon, null, tint = accent) }
                                Column(Modifier.weight(1f)) {
                                    Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = accent)
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeWeeklyProgress(progress: WeeklyProgress, onInsights: (() -> Unit)?) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Weekly Progress", Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (onInsights != null) TextButton(onClick = onInsights) { Text("Personal Insights") }
            }
            if (progress.totalScheduledCount == 0) {
                Text("No tasks scheduled for this week.", Modifier.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.bodySmall)
            } else {
                Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${progress.progressPercent}%", style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        LinearProgressIndicator(
                            progress = { progress.progressRatio },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.18f)
                        )
                        Text("${progress.completedCount} of ${progress.totalScheduledCount} scheduled tasks completed this week",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeOverview(pending: Int, recurring: Int, plans: Int, onPending: () -> Unit,
                          onRecurring: () -> Unit, onPlans: () -> Unit) {
    val metrics = listOf(
        Triple("Pending", pending, Icons.Default.Checklist) to onPending,
        Triple("Recurring", recurring, Icons.Default.Repeat) to onRecurring,
        Triple("Plans", plans, Icons.Default.Flag) to onPlans
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("At a Glance", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold)
        BoxWithConstraints {
            val stacked = maxWidth < 290.dp || LocalDensity.current.fontScale >= 1.25f
            val content: @Composable (String, Int, ImageVector, () -> Unit, Modifier) -> Unit =
                { label, count, icon, click, modifier ->
                    Surface(onClick = click, modifier = modifier,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    metrics.forEach { (metric, click) -> content(metric.first, metric.second, metric.third, click, Modifier.fillMaxWidth()) }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    metrics.forEach { (metric, click) -> content(metric.first, metric.second, metric.third, click, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
internal fun PrimaryNavigation(selected: Screen, showInsights: Boolean, modifier: Modifier = Modifier,
                               onMeasured: (Int) -> Unit, onSelect: (Screen) -> Unit, onCreate: () -> Unit) {
    val items = listOf(
        Triple(Screen.Home, Icons.Default.Home, "Home"),
        Triple(Screen.Tasks, Icons.Default.CheckCircle, "Tasks"),
        Triple(Screen.Plans, Icons.Default.Flag, "Plans"),
        Triple(Screen.Calendar, Icons.Default.CalendarToday, "Calendar"),
        Triple(Screen.Insights, Icons.Default.BarChart, "Insights")
    ).filter { showInsights || it.first != Screen.Insights }
    BoxWithConstraints(modifier.fillMaxWidth().testTag("floating-navigation").onSizeChanged { onMeasured(it.height) },
        contentAlignment = Alignment.Center) {
        val minimumPill = (items.size * 48 + 16).dp
        val adjacent = maxWidth >= minimumPill + 56.dp
        val fabSize = if (maxWidth >= minimumPill + 64.dp || !adjacent) 56.dp else 48.dp
        val gap = if (adjacent && maxWidth >= minimumPill + fabSize + 8.dp) 8.dp else 0.dp
        val pillWidth = minOf(if (adjacent) maxWidth - fabSize - gap else maxWidth, (items.size * 56 + 24).dp)
        val height = maxOf(64.dp, (44 + 16 * LocalDensity.current.fontScale).dp)
        val pill: @Composable () -> Unit = {
            Surface(modifier = Modifier.width(pillWidth), shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp) {
                val scrolling = pillWidth < minimumPill
                val fontScale = LocalDensity.current.fontScale
                val desiredExtraWidth = (64f * fontScale - 48f).coerceAtLeast(16f)
                val extraWidth = (pillWidth.value - minimumPill.value).coerceIn(0f, desiredExtraWidth)
                val expansion = extraWidth / 48f
                val activeIndicatorColor = lerp(
                    MaterialTheme.colorScheme.surfaceContainerHigh,
                    MaterialTheme.colorScheme.primaryContainer,
                    0.75f
                )
                Row(Modifier.then(if (scrolling) Modifier.horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth())
                    .padding(horizontal = 8.dp, vertical = 6.dp).height(height - 12.dp).selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically) {
                    items.forEach { (screen, icon, label) ->
                        val active = selected == screen
                        val weight by animateFloatAsState(if (active) 1f + expansion else 1f, label = "tab width")
                        val fade by animateFloatAsState(if (active) 1f else 0f, label = "tab label")
                        val corner by animateFloatAsState(if (active) 24f else 26f, label = "tab corner")
                        val surface by animateColorAsState(
                            if (active) activeIndicatorColor else MaterialTheme.colorScheme.surfaceContainerHigh,
                            label = "tab surface")
                        val tint by animateColorAsState(
                            if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "tab icon")
                        Box((if (scrolling) Modifier.width(56.dp) else Modifier.weight(weight))
                            .height(50.dp).clip(RoundedCornerShape(corner.dp)).background(surface)
                            .selectable(active, role = Role.Tab, onClick = { onSelect(screen) })
                            .semantics {
                                contentDescription = label
                                if (active) stateDescription = "Selected"
                            },
                            contentAlignment = Alignment.Center) {
                            val iconLift by animateFloatAsState(if (active) -9f else 0f, label = "tab icon offset")
                            Icon(icon, null, Modifier.offset(y = iconLift.dp).size(22.dp), tint = tint)
                            if (fade > 0f) Text(label, Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)
                                .alpha(fade).clearAndSetSemantics { }, color = tint,
                                style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        val fab: @Composable () -> Unit = {
            FloatingActionButton(onClick = onCreate, modifier = Modifier.size(fabSize), shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(3.dp)) {
                Icon(Icons.Default.Add, "Create", Modifier.size(26.dp))
            }
        }
        if (adjacent) Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
            pill()
            fab()
        } else Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            fab()
            pill()
        }
    }
}

@Composable
internal fun CreateChoice(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.heightIn(min = 48.dp).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
    }
}
