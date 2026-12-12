package com.brixavier.tskr.model

import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.PriorityQueue

internal data class CalendarWorkPeriod(
    val title: String,
    val range: WorkPeriod,
    val state: WorkPeriodState,
    val color: PlanColor? = null
) {
    val id: String get() = state.occurrenceId

    val firstDate: LocalDate get() = when (range) {
        is WorkPeriod.DateOnly -> range.start
        is WorkPeriod.Timed -> range.start.toLocalDate()
    }

    val lastDate: LocalDate get() = when (range) {
        is WorkPeriod.DateOnly -> range.endInclusive
        is WorkPeriod.Timed -> range.endExclusive.toLocalDate()
            .minusDays(if (range.endExclusive.toLocalTime() == LocalTime.MIDNIGHT) 1 else 0)
    }

    fun covers(date: LocalDate): Boolean {
        if (date !in range) return false
        // Keep the stored local window visible when a zone change invalidates an endpoint.
        val start = state.resolvedStart ?: return true
        val end = state.resolvedEnd ?: return true
        val dayStart = date.atStartOfDay(state.zone).toInstant()
        val dayEnd = date.plusDays(1).atStartOfDay(state.zone).toInstant()
        return dayStart < dayEnd && start.toInstant() < dayEnd && end.toInstant() > dayStart
    }
}

internal data class CalendarPeriodSegment(
    val period: CalendarWorkPeriod,
    val firstDate: LocalDate,
    val lastDate: LocalDate,
    val lane: Int = 0
) {
    val continuesBefore: Boolean get() = firstDate > period.firstDate
    val continuesAfter: Boolean get() = lastDate < period.lastDate
    fun covers(date: LocalDate) = date in firstDate..lastDate
}

internal data class CalendarPeriodWeek(val segments: List<CalendarPeriodSegment>, val capacity: Int) {
    val visible = segments.filter { it.lane < capacity }

    fun occupiedRuns(dates: List<LocalDate>): List<IntRange> {
        val runs = mutableListOf<IntRange>()
        dates.forEachIndexed { index, date ->
            if (segments.none { it.covers(date) }) return@forEachIndexed
            val previous = runs.lastOrNull()
            if (previous != null && previous.last + 1 == index) {
                runs[runs.lastIndex] = previous.first..index
            } else {
                runs.add(index..index)
            }
        }
        return runs
    }

    fun hiddenCount(date: LocalDate): Int = segments.asSequence()
        .filter { it.lane >= capacity && it.covers(date) }
        .map { it.period.id }
        .distinct()
        .count()
}

private val periodOrder = compareBy<CalendarWorkPeriod> { it.firstDate }
    .thenBy { it.lastDate }.thenBy { it.id }

internal fun periodsForCalendarDate(periods: List<CalendarWorkPeriod>, date: LocalDate) =
    periods.filter { it.covers(date) }.distinctBy { it.id }.sortedWith(periodOrder)

private val calendarAccents = listOf(PlanColor.BLUE, PlanColor.VIOLET, PlanColor.TEAL,
    PlanColor.ROSE, PlanColor.INDIGO)

internal fun preferredCalendarAccent(occurrenceId: String): PlanColor =
    calendarAccents[Math.floorMod(occurrenceId.hashCode(), calendarAccents.size)]

internal fun assignCalendarAccents(periods: List<CalendarWorkPeriod>): Map<String, PlanColor> {
    val ordered = periods.distinctBy { it.id }.sortedWith(periodOrder)
    val explicit = ordered.filter { it.color != null }.groupBy { it.color }
    val explicitStarts = explicit.mapValues { (_, entries) -> entries.map { it.firstDate }.sorted() }
    val explicitEnds = explicit.mapValues { (_, entries) -> entries.map { it.lastDate }.sorted() }
    val activeFallbacks = calendarAccents.associateWith { PriorityQueue<LocalDate>() }

    return ordered.associate { period ->
        val accent = period.color ?: run {
            val preferred = calendarAccents.indexOf(preferredCalendarAccent(period.id))
            // Prefer a free contrasting accent, reserving explicit colors even for later starts.
            val chosen = calendarAccents.indices.asSequence()
                .map { calendarAccents[(preferred + it) % calendarAccents.size] }
                .minBy { candidate ->
                    val active = activeFallbacks.getValue(candidate)
                    while (active.peek()?.let { it < period.firstDate } == true) active.remove()
                    val starts = explicitStarts[candidate]?.binarySearch {
                        if (it <= period.lastDate) -1 else 1
                    }?.inv() ?: 0
                    val ends = explicitEnds[candidate]?.binarySearch {
                        if (it < period.firstDate) -1 else 1
                    }?.inv() ?: 0
                    active.size + starts - ends
                }
            activeFallbacks.getValue(chosen).add(period.lastDate)
            chosen
        }
        period.id to accent
    }
}

internal fun calendarDayOffset(first: LocalDate, date: LocalDate) = ChronoUnit.DAYS.between(first, date).toInt()

/** Each row contains only visible dates, including any adjacent-month cells. */
internal fun layoutCalendarPeriods(
    weeks: List<List<LocalDate>>,
    periods: List<CalendarWorkPeriod>,
    capacity: Int
): List<CalendarPeriodWeek> {
    val ordered = periods.distinctBy { it.id }.sortedWith(periodOrder)
    var previous = emptyMap<String, Int>()
    return weeks.map { dates ->
        val laneEnds = mutableMapOf<Int, LocalDate>()
        val segments = ordered.flatMap { period ->
            // A timed range can have a gap when a zone skips a whole local date.
            val slices = mutableListOf<CalendarPeriodSegment>()
            for (date in dates.filter(period::covers)) {
                val last = slices.lastOrNull()
                if (last != null && last.lastDate.plusDays(1) == date &&
                    last.lastDate.month == date.month
                ) {
                    slices[slices.lastIndex] = last.copy(lastDate = date)
                } else {
                    slices.add(CalendarPeriodSegment(period, date, date))
                }
            }
            slices
        }.sortedWith(compareBy<CalendarPeriodSegment> { it.firstDate }.thenBy { it.period.firstDate }
            .thenBy { it.period.lastDate }.thenBy { it.period.id })
        val current = mutableMapOf<String, Int>()
        val positioned = segments.map { segment ->
            fun available(lane: Int) = laneEnds[lane]?.let { it < segment.firstDate } ?: true
            val preferred = current[segment.period.id] ?: previous[segment.period.id]
            val firstFree = (0..laneEnds.size).first(::available)
            // Keep a continuing lane even when the lanes before it happen to be empty.
            val lane = preferred?.takeIf {
                available(it) && (it < capacity || firstFree >= capacity)
            } ?: firstFree
            laneEnds[lane] = segment.lastDate
            current[segment.period.id] = lane
            segment.copy(lane = lane)
        }
        previous = current
        CalendarPeriodWeek(positioned, capacity)
    }
}
