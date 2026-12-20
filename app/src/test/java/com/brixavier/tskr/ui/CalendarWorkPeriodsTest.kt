package com.brixavier.tskr.ui

import com.brixavier.tskr.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class CalendarWorkPeriodsTest {
    private val leap = LocalDate.of(2028, 2, 29)
    private val clock = Clock.fixed(Instant.parse("2028-02-29T12:00:00Z"), ZoneOffset.UTC)

    private fun period(id: String, range: WorkPeriod, localClock: Clock = clock,
                       eligibility: WorkPeriodEligibility = WorkPeriodEligibility.ELIGIBLE) =
        CalendarWorkPeriod(id, range, workPeriodState(id, eligibility, range, localClock))

    private fun dates(start: LocalDate, count: Int) = List(count) { start.plusDays(it.toLong()) }

    @Test fun dateOnlyIncludesBothBoundariesAndLeapDay() {
        val single = period("single", WorkPeriod.DateOnly(leap, leap))
        val multi = period("multi", WorkPeriod.DateOnly(leap.minusDays(1), leap.plusDays(1)))
        assertEquals(listOf(multi, single), periodsForCalendarDate(listOf(single, multi, single), leap))
        assertEquals(listOf(multi), periodsForCalendarDate(listOf(single, multi), leap.plusDays(1)))
        assertFalse(multi.covers(leap.plusDays(2)))
    }

    @Test fun timedCoverageExcludesMidnightAndIncludesIntradayEndDate() {
        val start = leap.atTime(16, 30)
        assertTrue(period("same", WorkPeriod.Timed(start, start.plusHours(1))).covers(leap))
        val midnight = period("midnight", WorkPeriod.Timed(start, leap.plusDays(1).atStartOfDay()))
        assertEquals(leap, midnight.lastDate)
        assertFalse(midnight.covers(leap.plusDays(1)))
        assertTrue(period("after", WorkPeriod.Timed(start, leap.plusDays(1).atTime(0, 1))).covers(leap.plusDays(1)))
    }

    @Test fun visibleWindowStartsOnLocaleWeekdayAndIncludesAdjacentDates() {
        val feb = YearMonth.from(leap)
        val sunday = CalendarUtils.generateMonthGrid(feb, leap, DayOfWeek.SUNDAY)
        val monday = CalendarUtils.generateMonthGrid(feb, leap, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2028, 1, 30), sunday.first().date)
        assertEquals(LocalDate.of(2028, 1, 31), monday.first().date)
        assertFalse(sunday.first().isCurrentMonth)
        assertEquals(28, CalendarUtils.generateMonthGrid(YearMonth.of(2027, 2), leap, DayOfWeek.MONDAY).size)
        assertEquals(42, CalendarUtils.generateMonthGrid(YearMonth.of(2027, 5), leap, DayOfWeek.SUNDAY).size)
    }

    @Test fun longCompletedRangeIsSplitAndBoundedAcrossWeeksMonthsAndYears() {
        val start = LocalDate.of(2027, 12, 27)
        val range = WorkPeriod.DateOnly(start.minusYears(10), start.plusYears(10))
        val completed = period("history", range, eligibility = WorkPeriodEligibility.COMPLETED)
        val segments = layoutCalendarPeriods(dates(start, 14).chunked(7), listOf(completed), 2).flatMap { it.visible }
        assertEquals(listOf(start, start.plusDays(5), start.plusDays(7)), segments.map { it.firstDate })
        assertEquals(listOf(start.plusDays(4), start.plusDays(6), start.plusDays(13)), segments.map { it.lastDate })
        assertTrue(segments.all { it.continuesBefore && it.continuesAfter && it.lane == 0 })
        assertEquals(range, segments.last().period.range)
        assertEquals(WorkPeriodStatus.COMPLETED, segments.last().period.state.status)
    }

    @Test fun overlapIsDeterministicLanesReuseAndOverflowIsUniquePerDate() {
        val start = leap.minusDays(8)
        val a = period("a", WorkPeriod.DateOnly(start, start.plusDays(1)))
        val b = period("b", a.range)
        val c = period("c", WorkPeriod.DateOnly(start.plusDays(2), start.plusDays(4)))
        val d = period("d", WorkPeriod.DateOnly(start.plusDays(1), start.plusDays(2)))
        val rows = listOf(dates(start, 7))
        val layout = layoutCalendarPeriods(rows, listOf(d, b, c, a, b), 1).single()
        assertEquals(layout, layoutCalendarPeriods(rows, listOf(a, b, c, d), 1).single())
        assertEquals(0, layout.segments.first { it.period == a }.lane)
        assertEquals(0, layout.segments.first { it.period == c }.lane)
        assertEquals(2, layout.hiddenCount(start.plusDays(1)))
        assertEquals(3, periodsForCalendarDate(listOf(d, b, c, a, b), start.plusDays(1)).size)
        for (date in rows.single()) {
            val lanes = layout.segments.filter { it.covers(date) }.map { it.lane }
            assertEquals(lanes.size, lanes.distinct().size)
        }
    }

    @Test fun localDstTransitionsPreserveValidDatesAndShowInvalidOriginalBoundary() {
        val zone = ZoneId.of("America/New_York")
        val fixtureClock = clock.withZone(zone)
        val spring = LocalDate.of(2028, 3, 12)
        val across = period("spring", WorkPeriod.Timed(spring.minusDays(1).atTime(22, 0),
            spring.plusDays(1).atStartOfDay()), fixtureClock)
        assertTrue(across.covers(spring))
        assertFalse(across.covers(spring.plusDays(1)))
        val range = WorkPeriod.Timed(spring.atTime(2, 30), spring.atTime(4, 0))
        val invalid = period("gap", range, fixtureClock)
        assertEquals(WorkPeriodIssue.START_IN_GAP, invalid.state.issue)
        assertEquals(range, invalid.range)
        assertTrue(invalid.covers(spring))
        val fall = LocalDate.of(2028, 11, 5)
        val repeated = period("fall", WorkPeriod.Timed(fall.atTime(1, 15), fall.atTime(1, 45)), fixtureClock)
        assertEquals(ZoneOffset.ofHours(-4), repeated.state.resolvedStart?.offset)
        assertTrue(repeated.covers(fall))
    }

    @Test fun sharedBackgroundBridgesAdjacentDatesAndIncludesHiddenCoverage() {
        val start = leap.minusDays(8)
        val a = period("a", WorkPeriod.DateOnly(start.plusDays(1), start.plusDays(3)))
        val b = period("b", WorkPeriod.DateOnly(start.plusDays(2), start.plusDays(4)))
        val c = period("c", WorkPeriod.DateOnly(start.plusDays(6), start.plusDays(6)))
        val days = dates(start, 7)
        val hidden = layoutCalendarPeriods(listOf(days), listOf(a, b, c), 0).single()
        assertEquals(listOf(1..4, 6..6), hidden.occupiedRuns(days))
        assertEquals(2, hidden.hiddenCount(days[2]))
        val reordered = layoutCalendarPeriods(listOf(days), listOf(c, b, a), 2).single()
        assertEquals(hidden.occupiedRuns(days), reordered.occupiedRuns(days))
        assertTrue(reordered.visible.filter { it.covers(days[2]) }.map { it.lane }.distinct().size == 2)
    }

    @Test fun segmentAccentBelongsToTheOccurrenceAcrossWeeksAndSelection() {
        val start = leap.minusDays(6)
        val a = period("occurrence-a", WorkPeriod.DateOnly(start, start.plusDays(10)))
        val weeks = dates(start, 14).chunked(7)
        val accents = assignCalendarAccents(listOf(a))
        val colored = listOf(a.copy(color = accents.getValue(a.id)))
        val segments = layoutCalendarPeriods(weeks, colored, 3).flatMap { it.visible }
        val agenda = periodsForCalendarDate(colored, start.plusDays(8)).single()
        assertNotNull(agenda.color)
        assertEquals(listOf(agenda.color), segments.map { it.period.color }.distinct())
    }

    @Test fun continuingVisibleLaneSurvivesWhenEarlierLanesBecomeEmpty() {
        val start = LocalDate.of(2026, 12, 6)
        val a = period("early", WorkPeriod.DateOnly(start, start.plusDays(6)))
        val b = period("continuing", WorkPeriod.DateOnly(start.plusDays(1), start.plusDays(10)))
        val c = period("new", WorkPeriod.DateOnly(start.plusDays(7), start.plusDays(9)))
        val weeks = dates(start, 14).chunked(7)
        val layout = layoutCalendarPeriods(weeks, listOf(c, b, a), 3)
        assertEquals(listOf(1, 1), layout.flatMap { it.visible }.filter { it.period == b }.map { it.lane })
        assertEquals(0, layout[1].visible.single { it.period == c }.lane)
        assertEquals(layout, layoutCalendarPeriods(weeks, listOf(a, c, b), 3))
        assertEquals(0, layoutCalendarPeriods(weeks, listOf(a, b), 1)[1].visible.single().lane)
    }

    @Test fun december12OverflowCountsOnlyTheIntersectingHiddenOccurrences() {
        val start = LocalDate.of(2026, 12, 6)
        val tenth = start.plusDays(4)
        val twelfth = start.plusDays(6)
        val lead = period("lead", WorkPeriod.DateOnly(tenth.minusDays(1), tenth.plusDays(3)))
        val overlays = (0..4).map { period("overlay-$it", WorkPeriod.DateOnly(tenth, tenth.plusDays(it.toLong()))) }
        val all = overlays + lead
        val week = layoutCalendarPeriods(listOf(dates(start, 7)), all, 3).single()
        val visible = week.visible.filter { it.covers(twelfth) }
        assertEquals(listOf(lead), visible.map { it.period })
        assertEquals(3, week.hiddenCount(twelfth))
        assertEquals(4, periodsForCalendarDate(all, twelfth).size)
        assertEquals(0, week.hiddenCount(tenth.minusDays(1)))
    }

    @Test fun fallbackColorsResolveHashCollisionsAndRespectExplicitColors() {
        val range = WorkPeriod.DateOnly(leap, leap.plusDays(2))

        val first = period("Aa", range)
        val second = period("BB", range)
        assertEquals(first.id.hashCode(), second.id.hashCode())
        val explicitColor = preferredCalendarAccent(first.id)
        val explicit = period("explicit", range).copy(color = explicitColor)
        val periods = listOf(second, explicit, first)
        val result = assignCalendarAccents(periods)
        assertEquals(result, assignCalendarAccents(periods.reversed()))
        assertEquals(explicitColor, result.getValue(explicit.id))
        assertEquals(3, result.values.distinct().size)
    }

    @Test fun timedPeriodOmitsAWhollySkippedLocalDate() {
        val skipped = LocalDate.of(2011, 12, 30)
        val period = period("skip", WorkPeriod.Timed(skipped.minusDays(1).atTime(23, 0),
            skipped.plusDays(1).atTime(1, 0)), clock.withZone(ZoneId.of("Pacific/Apia")))
        val output = layoutCalendarPeriods(listOf(dates(skipped.minusDays(1), 3)), listOf(period), 1).single()
        assertEquals(listOf(skipped.minusDays(1), skipped.plusDays(1)), output.visible.map { it.firstDate })
        assertFalse(period.covers(skipped))
    }

    @Test fun weeklyGridProjectsTheSameCrossMonthOccurrencesAsTheMonthRow() {
        val week = CalendarUtils.generateWeekGrid(leap, leap, DayOfWeek.MONDAY)
        val visibleDates = week.map { it.date }
        val monthRow = CalendarUtils.generateMonthGrid(YearMonth.from(leap), leap, DayOfWeek.MONDAY)
            .chunked(7).single { row -> row.any { it.date == leap } }
        assertEquals(monthRow.map { it.date }, visibleDates)
        assertEquals(listOf(leap), week.filter { it.isToday }.map { it.date })

        val crossMonth = period("cross", WorkPeriod.DateOnly(leap.minusDays(5), leap.plusDays(8)))
        val midnight = period("midnight", WorkPeriod.Timed(leap.atTime(19, 0), leap.plusDays(1).atStartOfDay()))
        val periods = listOf(crossMonth, midnight, crossMonth)
        val weekly = layoutCalendarPeriods(listOf(visibleDates), periods, capacity = 1).single()
        val monthly = layoutCalendarPeriods(listOf(monthRow.map { it.date }), periods, capacity = 1).single()
        assertEquals(monthly, weekly)
        assertEquals(listOf("cross", "cross"), weekly.visible.map { it.period.id })
        assertEquals(listOf(visibleDates.first(), leap.plusDays(1)), weekly.visible.map { it.firstDate })
        assertEquals(listOf(leap, visibleDates.last()), weekly.visible.map { it.lastDate })
        assertEquals(1, weekly.hiddenCount(leap))
        assertEquals(0, weekly.hiddenCount(leap.plusDays(1)))
        assertEquals(listOf("cross", "midnight"), periodsForCalendarDate(periods, leap).map { it.id })
    }
}
