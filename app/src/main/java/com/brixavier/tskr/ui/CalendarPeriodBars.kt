package com.brixavier.tskr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.luminance
import com.brixavier.tskr.ui.theme.getStatusOverdueColor
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.brixavier.tskr.R
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.model.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter


@Composable
internal fun calendarLaneCapacity(rowCount: Int): Int {
    val density = LocalDensity.current
    val height = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val size = MaterialTheme.typography.bodyMedium.lineHeight
    val dateHeight = with(density) { size.toDp() + 24.dp }.coerceAtLeast(44.dp)
    return (((height * 0.54f) / rowCount - dateHeight) / 7.dp).toInt().coerceIn(1, 3)
}

@Composable
internal fun HybridCalendarWeek(
    days: List<MonthGridDay>,
    selectedDate: LocalDate,
    ordinaryTasks: Map<String, List<CalendarItem>>,
    week: CalendarPeriodWeek,
    onSelectDate: (LocalDate) -> Unit,
    onSelectOverflow: (LocalDate) -> Unit,
    open: ((String) -> Unit)?,
    weekMode: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0]
    val size = MaterialTheme.typography.bodyMedium.lineHeight
    val dateHeight = with(density) { size.toDp() + 24.dp }.coerceAtLeast(if (weekMode) 48.dp else 44.dp)
    val compactOverflow = with(density) { MaterialTheme.typography.labelSmall.lineHeight.toDp() + 8.dp }
        .coerceAtLeast(24.dp)
    val dates = days.map { it.date }
    val runs = week.occupiedRuns(dates)
    val hidden = dates.map(week::hiddenCount)
    val lanes = (week.visible.maxOfOrNull { it.lane } ?: -1) + 1
    val laneHeight = if (weekMode) 48.dp else 7.dp
    val barTopGap = if (weekMode || lanes == 0) 0.dp else 3.dp
    val overflowAction = stringResource(R.string.calendar_show_more)
    val overflowDateFormat = insightsDateFormatter("MMMEd")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellWidth = maxWidth / days.size
        val separateOverflow = weekMode && cellWidth < 48.dp
        val overflowHeight = if (weekMode && !separateOverflow) 48.dp else compactOverflow
        val rowHeight = dateHeight + barTopGap + laneHeight * lanes + (if (hidden.any { it > 0 }) overflowHeight else 0.dp)
        Column {
            Box(Modifier.fillMaxWidth().height(rowHeight)) {
                runs.forEach { range ->
                    Box(
                        Modifier.offset(x = cellWidth * range.first + 2.dp)
                            .width(cellWidth * (range.last - range.first + 1) - 4.dp)
                            .fillMaxHeight().testTag("calendar-range-background")
                            .background(colors.primary.copy(alpha = 0.07f), RoundedCornerShape(11.dp))
                    )
                }
                Row(Modifier.fillMaxWidth()) {
                    days.forEach { day ->
                        val tasks = ordinaryTasks[day.date.toString()].orEmpty()
                        val selectedDateCell = day.date == selectedDate
                        val description = CalendarUtils.getDateCellContentDescription(
                            day.date, tasks.size + week.segments.count { it.covers(day.date) },
                            selectedDateCell, day.isToday, locale
                        )
                        Box(
                            Modifier.weight(1f).height(dateHeight).semantics {
                                contentDescription = description
                                selected = selectedDateCell
                            }.clickable { onSelectDate(day.date) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                Modifier.widthIn(min = 32.dp).heightIn(min = 32.dp)
                                    .background(
                                        when {
                                            selectedDateCell -> colors.primary
                                            day.isToday -> colors.secondaryContainer
                                            else -> Color.Transparent
                                        }, CircleShape
                                    )
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    day.date.dayOfMonth.toString(),
                                    color = when {
                                        selectedDateCell -> colors.onPrimary
                                        !day.isCurrentMonth -> colors.onSurfaceVariant
                                        day.isToday -> colors.onSecondaryContainer
                                        else -> colors.onSurface
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selectedDateCell || day.isToday) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                                if (tasks.isNotEmpty()) {
                                    val isDark = colors.surface.luminance() < 0.5f
                                    val dotColor = when {
                                        selectedDateCell -> colors.onPrimary
                                        tasks.any { it.isOverdue } -> colors.error
                                        tasks.any { it.isImportant() } -> getStatusOverdueColor(isDark)
                                        else -> colors.primary
                                    }
                                    Row(Modifier.testTag("calendar-ordinary-dots"), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        repeat(tasks.size.coerceAtMost(3)) {
                                            Box(Modifier.size(3.dp).background(dotColor, CircleShape))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                week.visible.forEach { segment ->
                    key(segment.period.id, segment.firstDate) {
                        val start = calendarDayOffset(dates.first(), segment.firstDate)
                        val count = calendarDayOffset(segment.firstDate, segment.lastDate) + 1
                        val width = cellWidth * count - 6.dp
                        // A narrow segment can still be opened from the date's full-size agenda row.
                        val action = open?.takeIf { width >= 48.dp && (weekMode || count > 1) }
                        val description = buildString {
                            append(calendarPeriodDescription(segment.period))
                            if (segment.continuesBefore) append(", continues from earlier dates")
                            if (segment.continuesAfter) append(", continues on later dates")
                        }
                        val leading = if (segment.continuesBefore) 0.dp else 3.dp
                        val trailing = if (segment.continuesAfter) 0.dp else 3.dp
                        val shape = RoundedCornerShape(leading, trailing, trailing, leading)
                        val accent = periodAccent(segment.period)
                        Box(
                            Modifier.offset(x = cellWidth * start + 3.dp, y = dateHeight + barTopGap + laneHeight * segment.lane)
                                .width(width).height(laneHeight)
                                .testTag("calendar-period-indicator")
                                .clearAndSetSemantics {
                                    if (action != null) {
                                        contentDescription = description
                                        role = Role.Button
                                        onClick(label = "Open task details") { action(segment.period.id); true }
                                    }
                                }
                                .then(if (action != null) Modifier.clickable { action(segment.period.id) } else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            if (segment.period.state.status == WorkPeriodStatus.COMPLETED) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    repeat(count * 3) {
                                        Box(Modifier.weight(1f).height(3.dp).background(accent, CircleShape))
                                    }
                                }
                            } else if (weekMode) {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 20.dp)
                                        .background(accent.copy(alpha = 0.24f), shape).padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.width(4.dp).height(14.dp).background(accent, CircleShape))
                                    if (width >= 70.dp) {
                                        Text(segment.period.title, style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            } else {
                                Box(Modifier.fillMaxWidth().height(4.dp).background(accent, shape))
                            }
                        }
                    }
                }

                if (hidden.any { it > 0 }) {
                    Row(Modifier.offset(y = dateHeight + barTopGap + laneHeight * lanes).fillMaxWidth().height(overflowHeight)) {
                        dates.forEachIndexed { index, date ->
                            val count = hidden[index]
                            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                if (count > 0) {
                                    val marker = if (separateOverflow) Modifier.clearAndSetSemantics {} else {
                                        Modifier.fillMaxSize()
                                            .clearAndSetSemantics {
                                                contentDescription = "$count more Work Periods on $date"
                                                role = Role.Button
                                                onClick(label = overflowAction) { onSelectOverflow(date); true }
                                            }
                                            .clickable { onSelectOverflow(date) }.wrapContentSize()
                                    }
                                    Text("+$count", marker, color = colors.primary,
                                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            if (separateOverflow) {
                dates.forEachIndexed { index, date ->
                    val count = hidden[index]
                    if (count > 0) {
                        TextButton(
                            onClick = { onSelectOverflow(date) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.calendar_more_periods, count, date.format(overflowDateFormat)))
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun periodAccent(period: CalendarWorkPeriod): Color {
    val colors = MaterialTheme.colorScheme
    val token = period.color ?: PlanColor.BLUE
    return PlanColorResolver.resolve(token, colors.surface.luminance() < 0.5f)
}

internal fun WorkPeriodStatus.labelForTask() = when (this) {
    WorkPeriodStatus.COMPLETED -> "Completed"
    WorkPeriodStatus.IN_PERIOD -> "In progress"
    WorkPeriodStatus.OVERDUE -> "Overdue"
    WorkPeriodStatus.UPCOMING -> "Upcoming"
}

@Composable
private fun agendaPeriodRange(range: WorkPeriod): String {
    if (range !is WorkPeriod.DateOnly || range.start.year != range.endInclusive.year) return workPeriodLabel(range)
    val compact = insightsDateFormatter("MMMd")
    val start = range.start.format(compact)
    return if (range.start == range.endInclusive) start else "$start – ${range.endInclusive.format(compact)}"
}

private fun calendarPeriodDescription(period: CalendarWorkPeriod, important: String? = null) =
    listOfNotNull(period.title, "Work Period", workPeriodLabel(period.range), period.state.status?.labelForTask(),
        important, "Local time needs review".takeIf { period.state.issue != null }).joinToString(", ")

@Composable
internal fun CalendarPeriodAgendaItem(
    period: CalendarWorkPeriod,
    open: ((String) -> Unit)?,
    important: Boolean = false
) {
    val accent = periodAccent(period)
    val colors = MaterialTheme.colorScheme
    val importantLabel = if (important) stringResource(R.string.task_important) else null
    val action = if (open == null) Modifier else Modifier.clickable(role = Role.Button) { open(period.id) }
    AgendaCard(accent, Modifier.testTag("calendar-period-agenda").clearAndSetSemantics {
        contentDescription = calendarPeriodDescription(period, importantLabel)
        if (open != null) {
            role = Role.Button
            onClick(label = "Open task details") { open(period.id); true }
        }
    }.then(action)) {
        val done = period.state.status == WorkPeriodStatus.COMPLETED
        Icon(if (done) Icons.Default.Check else Icons.Default.Event, null,
            Modifier.size(20.dp), tint = colors.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(period.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (important) TaskPriorityLabel(true)
            Text("Work Period · ${agendaPeriodRange(period.range)}",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            val status = if (period.state.issue != null) "Local time needs review" else period.state.status?.labelForTask()
            if (status != null) {
                val warning = period.state.status == WorkPeriodStatus.OVERDUE || period.state.issue != null
                Text(status, style = MaterialTheme.typography.labelMedium, color = if (warning) colors.error else colors.onSurface)
            }
        }
    }
}

@Composable
internal fun CalendarPointAgendaItem(
    item: CalendarItem,
    template: Reminder,
    open: () -> Unit,
    toggle: () -> Unit,
    showDate: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val accent = when {
        item.isOverdue -> colors.error
        item.isImportant() -> getStatusOverdueColor(isDark)
        else -> colors.secondary
    }
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val time = runCatching {
        val wallTime = LocalTime.parse(item.time)
        android.text.format.DateFormat.getTimeFormat(context).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
            .format(java.util.Date.from(wallTime.atDate(LocalDate.ofEpochDay(0)).toInstant(java.time.ZoneOffset.UTC)))
    }.getOrDefault(item.time)
    val dateLabel = if (showDate) {
        val parsed = runCatching { LocalDate.parse(item.date) }.getOrNull()
        val today = LocalDate.now()
        when (parsed) {
            null -> null
            today.minusDays(1) -> stringResource(R.string.task_yesterday)
            today -> stringResource(R.string.task_today)
            else -> parsed.format(DateTimeFormatter.ofPattern("d MMM", locale))
        }
    } else null
    AgendaCard(accent, Modifier.testTag("calendar-point-agenda").clickable(role = Role.Button, onClick = open)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (item.isImportant()) TaskPriorityLabel(true)
            val status = when {
                !item.isActive -> R.string.task_completed
                item.isOverdue -> R.string.task_status_overdue
                else -> R.string.calendar_upcoming
            }
            Text(stringResource(status), style = MaterialTheme.typography.labelMedium,
                color = if (item.isOverdue) colors.error else colors.onSurface)
            val recurrence = template.getRecurrenceDisplayName().takeIf { item.isRecurring() }
            Text(listOfNotNull(dateLabel, time, recurrence, item.planName).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        IconButton(onClick = toggle) {
            val action = if (item.isActive) R.string.task_complete_action else R.string.task_restore_action
            Icon(if (item.isActive) Icons.Default.RadioButtonUnchecked else Icons.Default.Check,
                stringResource(action, item.title), tint = accent)
        }
    }
}

@Composable
private fun AgendaCard(accent: Color, modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Card(modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
            Row(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = content)
        }
    }
}
