package com.brixavier.tskr.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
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
import java.time.format.FormatStyle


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
    open: ((String) -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val size = MaterialTheme.typography.bodyMedium.lineHeight
    val dateHeight = with(density) { size.toDp() + 24.dp }.coerceAtLeast(44.dp)
    val overflowHeight = with(density) { MaterialTheme.typography.labelSmall.lineHeight.toDp() + 8.dp }
        .coerceAtLeast(24.dp)
    val dates = days.map { it.date }
    val runs = week.occupiedRuns(dates)
    val hidden = dates.map(week::hiddenCount)
    val lanes = (week.visible.maxOfOrNull { it.lane } ?: -1) + 1
    val laneHeight = 7.dp
    val rowHeight = dateHeight + laneHeight * lanes + (if (hidden.any { it > 0 }) overflowHeight else 0.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().height(rowHeight)) {
        val cellWidth = maxWidth / days.size
        days.forEachIndexed { index, day ->
            if (runs.none { index in it }) {
                Box(Modifier.offset(x = cellWidth * index + 2.dp).width(cellWidth - 4.dp)
                    .fillMaxHeight().background(colors.surfaceContainerHigh, RoundedCornerShape(11.dp)))
            }
        }
        runs.forEach { range ->
            Box(Modifier.offset(x = cellWidth * range.first + 2.dp)
                .width(cellWidth * (range.last - range.first + 1) - 4.dp)
                .fillMaxHeight().testTag("calendar-range-background")
                .background(colors.primary.copy(alpha = 0.14f), RoundedCornerShape(11.dp)))
        }
        Row(Modifier.fillMaxWidth()) {
            days.forEach { day ->
                val tasks = ordinaryTasks[day.date.toString()].orEmpty()
                val selectedDateCell = day.date == selectedDate
                val description = CalendarUtils.getDateCellContentDescription(day.date,
                    tasks.size + week.segments.count { it.covers(day.date) }, selectedDateCell, day.isToday)
                Box(
                    Modifier.weight(1f).height(dateHeight).semantics {
                        contentDescription = description
                        selected = selectedDateCell
                    }.clickable { onSelectDate(day.date) },
                    contentAlignment = Alignment.Center
                ) {
                    val numberColor = when {
                        selectedDateCell -> colors.onPrimary
                        !day.isCurrentMonth -> colors.onSurfaceVariant.copy(alpha = 0.65f)
                        day.isToday -> colors.onSecondaryContainer
                        else -> colors.onSurface
                    }
                    val dotColor = when {
                        selectedDateCell -> colors.onPrimary
                        tasks.any { it.isImportant() || it.isOverdue } -> colors.error
                        else -> colors.primary
                    }
                    Column(
                        Modifier.widthIn(min = 32.dp).heightIn(min = 32.dp)
                            .background(when {
                                selectedDateCell -> colors.primary
                                day.isToday -> colors.secondaryContainer
                                else -> Color.Transparent
                            }, CircleShape)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(day.date.dayOfMonth.toString(), color = numberColor,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selectedDateCell || day.isToday) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1)
                        if (tasks.isNotEmpty()) {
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
                val action = open?.takeIf { count > 1 && width >= 48.dp }
                val description = buildString {
                    append(calendarPeriodDescription(segment.period))
                    if (segment.continuesBefore) append(", continues from earlier dates")
                    if (segment.continuesAfter) append(", continues on later dates")
                }
                val leading = if (segment.continuesBefore) 0.dp else 2.dp
                val trailing = if (segment.continuesAfter) 0.dp else 2.dp
                val shape = RoundedCornerShape(leading, trailing, trailing, leading)
                val accent = periodAccent(segment.period)
                val completed = segment.period.state.status == WorkPeriodStatus.COMPLETED
                Box(
                    Modifier.offset(x = cellWidth * start + 3.dp, y = dateHeight + laneHeight * segment.lane)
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
                    if (completed) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(count * 3) {
                                Box(Modifier.weight(1f).height(3.dp).background(accent, CircleShape))
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxWidth().height(4.dp).background(accent, shape))
                    }
                }
            }
        }
        if (hidden.any { it > 0 }) {
            Row(Modifier.offset(y = dateHeight + laneHeight * lanes).fillMaxWidth().height(overflowHeight)) {
                dates.forEachIndexed { index, date ->
                    val count = hidden[index]
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        if (count > 0) {
                            Text("+$count", Modifier.fillMaxSize().wrapContentSize()
                                .clearAndSetSemantics {
                                    contentDescription = "$count more Work Periods on $date"
                                    role = Role.Button
                                    onClick(label = "Show all tasks for this date") { onSelectOverflow(date); true }
                                }.clickable { onSelectOverflow(date) },
                                color = colors.primary, style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

private fun calendarPeriodStatus(period: CalendarWorkPeriod) = when (period.state.status) {
    WorkPeriodStatus.COMPLETED -> "Completed"
    WorkPeriodStatus.IN_PERIOD -> "In progress"
    WorkPeriodStatus.OVERDUE -> "Overdue"
    WorkPeriodStatus.UPCOMING -> "Upcoming"
    null -> null
}

private fun agendaPeriodRange(range: WorkPeriod): String {
    if (range !is WorkPeriod.DateOnly || range.start.year != range.endInclusive.year) return workPeriodLabel(range)
    val compact = DateTimeFormatter.ofPattern("MMM d")
    val start = range.start.format(compact)
    return if (range.start == range.endInclusive) start else "$start – ${range.endInclusive.format(compact)}"
}

private fun calendarPeriodDescription(period: CalendarWorkPeriod) =
    listOfNotNull(period.title, "Work Period", workPeriodLabel(period.range), calendarPeriodStatus(period),
        "Local time needs review".takeIf { period.state.issue != null }).joinToString(", ")

@Composable
internal fun CalendarPeriodAgendaItem(period: CalendarWorkPeriod, open: ((String) -> Unit)?) {
    val accent = periodAccent(period)
    val colors = MaterialTheme.colorScheme
    val action = if (open == null) Modifier else Modifier.clickable(role = Role.Button) { open(period.id) }
    AgendaCard(accent, Modifier.testTag("calendar-period-agenda").clearAndSetSemantics {
        contentDescription = calendarPeriodDescription(period)
        if (open != null) {
            role = Role.Button
            onClick(label = "Open task details") { open(period.id); true }
        }
    }.then(action)) {
        val done = period.state.status == WorkPeriodStatus.COMPLETED
        Icon(if (done) Icons.Default.Check else Icons.Default.Event, null,
            Modifier.size(20.dp), tint = colors.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(period.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val status = if (period.state.issue != null) "Local time needs review" else calendarPeriodStatus(period)
            Text(listOfNotNull(agendaPeriodRange(period.range), status).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Surface(color = accent.copy(alpha = 0.14f), contentColor = colors.onSurface, shape = CircleShape) {
            Text("Work Period", Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun CalendarPointAgendaItem(
    item: CalendarItem,
    template: Reminder,
    open: () -> Unit,
    toggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accent = if (item.isOverdue || item.isImportant()) colors.error else colors.secondary
    val time = runCatching { LocalTime.parse(item.time).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)) }
        .getOrDefault(item.time)
    AgendaCard(accent, Modifier.testTag("calendar-point-agenda").clickable(role = Role.Button, onClick = open)) {
        Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val status = when {
                !item.isActive -> "Completed"
                item.isRecurring() -> template.getRecurrenceDisplayName()
                else -> null
            }
            Text(listOfNotNull(time, status, item.planName).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = toggle) {
            Icon(if (item.isActive) Icons.Default.RadioButtonUnchecked else Icons.Default.Check,
                if (item.isActive) "Complete ${item.title}" else "Reopen ${item.title}", tint = accent)
        }
    }
}

@Composable
private fun AgendaCard(accent: Color, modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Card(modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
            Row(Modifier.weight(1f).padding(start = 9.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = content)
        }
    }
}
