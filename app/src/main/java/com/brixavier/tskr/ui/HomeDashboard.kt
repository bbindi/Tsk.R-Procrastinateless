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
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.brixavier.tskr.ui.theme.getImportantBadgeContentColor
import com.brixavier.tskr.ui.theme.getStatusCompletedColor
import com.brixavier.tskr.ui.theme.getStatusOverdueColor
import com.brixavier.tskr.ui.theme.getStatusUpcomingColor
import java.time.temporal.ChronoUnit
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
import com.brixavier.tskr.model.isPointTaskOverdue
import com.brixavier.tskr.model.workPeriodState
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZonedDateTime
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
    val nowZoned = ZonedDateTime.now(clock)
    val nowDate = nowZoned.toLocalDate()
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
            val overdue = isPointTaskOverdue(start, nowZoned)
            val importantToday = !overdue && task.isImportant() && start.toLocalDate() == nowDate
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = greeting,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(
                onClick = onSettings,
                modifier = Modifier.size(TskRSpacing.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (streak > 0) {
                TskRStatusIndicator(
                    icon = Icons.Outlined.LocalFireDepartment,
                    label = "$streak day streak",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
internal fun HomeAttention(items: List<HomeAttentionItem>, clock: Clock, onViewAll: () -> Unit,
                           onOpen: (ReminderUiItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TskRSectionHeader(
            title = "Needs your attention",
            actionLabel = "View all",
            onAction = onViewAll
        )
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth()) {
                if (items.isEmpty()) {
                    Text(
                        "No scheduled commitments need your attention.",
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items.forEachIndexed { index, entry ->
                    key(entry.task.occurrenceId) {
                        if (index > 0) {
                            HorizontalDivider(
                                Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                        val task = entry.task
                        val period = task.workPeriod
                        val colors = MaterialTheme.colorScheme
                        val isDark = colors.surface.luminance() < 0.5f
                        val nowZoned = ZonedDateTime.now(clock)
                        val nowDate = nowZoned.toLocalDate()
                        val daysAhead = ChronoUnit.DAYS.between(nowDate, entry.start.toLocalDate())
                        val dateColor = when {
                            entry.overdue -> colors.error
                            daysAhead <= 0L -> getStatusUpcomingColor(colors, isDark)
                            daysAhead in 1L..6L -> getStatusCompletedColor(colors, isDark)
                            else -> colors.onSurfaceVariant
                        }
                        val (icon, iconAccent) = when {
                            entry.overdue -> Icons.Outlined.ErrorOutline to colors.error
                            period != null -> Icons.Outlined.DateRange to colors.primary
                            task.isImportant() -> Icons.Outlined.Flag to colors.error
                            else -> Icons.Outlined.Schedule to dateColor
                        }
                        val context = LocalContext.current
                        val timeText = if (period != null) {
                            workPeriodLabel(period)
                        } else if (entry.overdue) {
                            taskScheduleLabel(entry.start, null, nowZoned, completed = false, overdue = true)
                        } else {
                            val rel = getRelativeTimeSpan(task.date, task.time, Date.from(clock.instant()))
                            val timeFormatter = android.text.format.DateFormat.getTimeFormat(context)
                            val formattedClock = timeFormatter.format(Date.from(entry.start.atZone(clock.zone).toInstant()))
                            when {
                                daysAhead == 0L -> "Today, $formattedClock"
                                daysAhead == 1L -> "Tomorrow, $formattedClock"
                                else -> rel
                            }
                        }
                        val suffixText = if (period != null) {
                            when (entry.periodStatus) {
                                WorkPeriodStatus.OVERDUE -> " · Overdue"
                                WorkPeriodStatus.IN_PERIOD -> " · In progress"
                                else -> " · Upcoming"
                            }
                        } else if (task.isImportant()) {
                            " · Important"
                        } else ""
                        val suffixColor = when {
                            period != null && entry.periodStatus == WorkPeriodStatus.OVERDUE -> colors.error
                            period != null -> colors.onSurfaceVariant
                            task.isImportant() -> colors.error
                            else -> colors.onSurfaceVariant
                        }
                        val styledSubtitle = buildAnnotatedString {
                            withStyle(SpanStyle(color = dateColor, fontWeight = FontWeight.Medium)) {
                                append(timeText)
                            }
                            if (suffixText.isNotEmpty()) {
                                withStyle(SpanStyle(color = suffixColor)) {
                                    append(suffixText)
                                }
                            }
                        }
                        Surface(onClick = { onOpen(task) }, color = colors.surfaceContainerLow) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(iconAccent.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) { Icon(icon, null, Modifier.size(20.dp), tint = iconAccent) }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        task.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(styledSubtitle, style = MaterialTheme.typography.bodySmall)
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null,
                                    Modifier.size(20.dp),
                                    tint = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeWeeklyProgress(
    progress: WeeklyProgress,
    pending: Int,
    recurring: Int,
    plans: Int,
    onPending: () -> Unit,
    onRecurring: () -> Unit,
    onPlans: () -> Unit,
    onInsights: (() -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val heroContainer = if (isDark) {
        lerp(colors.surfaceContainerHigh, colors.primaryContainer, 0.34f)
    } else {
        colors.primaryContainer
    }
    val heroContent = if (isDark) colors.onSurface else colors.onPrimaryContainer
    val heroMuted = if (isDark) colors.onSurfaceVariant else colors.onPrimaryContainer.copy(alpha = 0.85f)
    val heroAccent = if (isDark) colors.primary else colors.onPrimaryContainer
    val heroTrack = if (isDark) colors.surfaceContainerLow else colors.onPrimaryContainer.copy(alpha = 0.18f)
    val heroDivider = if (isDark) colors.outlineVariant.copy(alpha = 0.35f) else colors.onPrimaryContainer.copy(alpha = 0.14f)
    val innerTileColor = if (isDark) {
        colors.surfaceContainerLow
    } else {
        colors.surface.copy(alpha = 0.58f).compositeOver(heroContainer)
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = heroContainer,
        contentColor = heroContent
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Weekly progress",
                    Modifier
                        .weight(1f)
                        .semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = heroContent
                )
                if (onInsights != null) {
                    TskRTextButton(
                        text = "Insights",
                        onClick = onInsights,
                        contentColor = heroAccent
                    )
                }
            }
            if (progress.totalScheduledCount == 0) {
                Text(
                    "No tasks scheduled for this week.",
                    style = MaterialTheme.typography.bodySmall,
                    color = heroMuted
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "${progress.progressPercent}%",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = heroAccent
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { progress.progressRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = heroAccent,
                            trackColor = heroTrack,
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            "${progress.completedCount} of ${progress.totalScheduledCount} scheduled tasks done this week",
                            style = MaterialTheme.typography.bodySmall,
                            color = heroMuted
                        )
                    }
                }
            }
            HorizontalDivider(color = heroDivider)
            // Integrated At a Glance counts inside Weekly Progress
            val metrics = listOf(
                Triple("Pending", pending, Icons.Outlined.Checklist) to onPending,
                Triple("Recurring", recurring, Icons.Outlined.Repeat) to onRecurring,
                Triple("Plans", plans, Icons.Outlined.Flag) to onPlans
            )
            BoxWithConstraints {
                val stacked = maxWidth < 270.dp || LocalDensity.current.fontScale >= 1.25f
                val tile: @Composable (String, Int, ImageVector, () -> Unit, Modifier) -> Unit =
                    { label, count, icon, click, modifier ->
                        Surface(
                            onClick = click,
                            modifier = modifier,
                            color = innerTileColor,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Row(
                                Modifier
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, null, Modifier.size(16.dp), tint = colors.primary)
                                Column {
                                    Text(
                                        count.toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        metrics.forEach { (m, click) -> tile(m.first, m.second, m.third, click, Modifier.fillMaxWidth()) }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        metrics.forEach { (m, click) -> tile(m.first, m.second, m.third, click, Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PrimaryNavigation(selected: Screen, showInsights: Boolean, modifier: Modifier = Modifier,
                               onMeasured: (Int) -> Unit, onSelect: (Screen) -> Unit, onCreate: () -> Unit) {
    val items = listOf(
        Triple(Screen.Home, Pair(Icons.Filled.Home, Icons.Outlined.Home), "Home"),
        Triple(Screen.Tasks, Pair(Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle), "Tasks"),
        Triple(Screen.Plans, Pair(Icons.Filled.Flag, Icons.Outlined.Flag), "Plans"),
        Triple(Screen.Calendar, Pair(Icons.Filled.CalendarToday, Icons.Outlined.CalendarToday), "Calendar"),
        Triple(Screen.Insights, Pair(Icons.Filled.BarChart, Icons.Outlined.BarChart), "Insights")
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
                    items.forEach { (screen, icons, label) ->
                        val active = selected == screen
                        val icon = if (active) icons.first else icons.second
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
