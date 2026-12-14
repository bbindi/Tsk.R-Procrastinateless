package com.brixavier.tskr.model

import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class QuickScheduleTest {
    @Test fun todayRequiresAFutureMinuteAndTomorrowUsesTheLocalCalendar() {
        val now = ZonedDateTime.parse("2026-12-31T18:00:00Z")
        val date = resolveQuickDates(QuickScheduleChoice.TODAY, now).single()
        assertEquals(now.toLocalDate(), date)
        assertTrue(QuickSchedule(date, LocalTime.of(18, 1)).isValid(now.clock()))
        assertFalse(QuickSchedule(date, LocalTime.of(18, 0)).isValid(now.clock()))
        assertFalse(QuickSchedule(date, LocalTime.of(17, 0)).isValid(now.clock()))
        assertEquals(listOf(LocalDate.parse("2027-01-01")), resolveQuickDates(QuickScheduleChoice.TOMORROW, now))
        val monthEnd = ZonedDateTime.parse("2026-04-30T21:00:00Z")
        assertEquals(listOf(LocalDate.parse("2026-05-01")), resolveQuickDates(QuickScheduleChoice.TOMORROW, monthEnd))
    }

    @Test fun weekendShowsRemainingDaysOrTheNextEligibleWeekend() {
        fun dates(value: String) = resolveQuickDates(QuickScheduleChoice.WEEKEND, ZonedDateTime.parse(value))
            .map(LocalDate::toString)
        assertEquals(listOf("2026-12-12", "2026-12-13"), dates("2026-12-09T10:00:00Z"))
        assertEquals(listOf("2026-12-12", "2026-12-13"), dates("2026-12-12T23:58:50Z"))
        assertEquals(listOf("2026-12-13"), dates("2026-12-12T23:59:10Z"))
        assertEquals(listOf("2026-12-13"), dates("2026-12-13T11:00:00Z"))
        assertEquals(listOf("2026-12-19", "2026-12-20"), dates("2026-12-13T23:59:00Z"))
    }

    @Test fun fullDayRegionalWeekendsAndFallbackArePredictable() {
        val weekend = wholeWeekendDays(6, 0, 7, 86_400_000)
        assertEquals(setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY), weekend)
        assertEquals(weekend, wholeWeekendDays(6, 0, 1, 0))
        assertEquals(defaultWeekend, wholeWeekendDays(6, 43_200_000, 1, 0))
        assertEquals(defaultWeekend, wholeWeekendDays(0, 0, 0, 0))
        val thursday = ZonedDateTime.parse("2026-12-10T17:00:00+03:00[Asia/Riyadh]")
        assertEquals(listOf(LocalDate.parse("2026-12-11"), LocalDate.parse("2026-12-12")),
            resolveQuickDates(QuickScheduleChoice.WEEKEND, thursday, weekend))
        assertTrue(resolveQuickDates(QuickScheduleChoice.CUSTOM, thursday).isEmpty())
        assertTrue(resolveQuickDates(QuickScheduleChoice.LATER, thursday).isEmpty())
    }

    @Test fun shortcutsGoStaleAtMidnightOrAcrossTimeZones() {
        val before = ZonedDateTime.parse("2026-12-12T23:55:00Z")
        val point = QuickSchedule(before.toLocalDate().plusDays(1), LocalTime.NOON,
            selectedZone = before.zone, shortcutAnchor = before.toLocalDate())
        assertTrue(point.isValid(before.clock()))
        assertFalse(point.isValid(before.plusMinutes(10).clock()))
        assertFalse(point.isValid(before.withZoneSameInstant(ZoneId.of("America/New_York")).clock()))
        assertTrue(point.copy(shortcutAnchor = null).isValid(before.plusMinutes(10).clock()))
    }

    @Test fun gapsAreRejectedAndOverlapUsesTheFirstOccurrence() {
        val beforeGap = ZonedDateTime.parse("2026-03-08T01:00:00-05:00[America/New_York]")
        val gap = QuickSchedule(beforeGap.toLocalDate(), LocalTime.of(2, 30))
        assertFalse(gap.isValid(beforeGap.clock()))
        assertTrue(gap.copy(time = LocalTime.of(3, 30)).isValid(beforeGap.clock()))
        val beforeOverlap = ZonedDateTime.parse("2026-11-01T00:30:00-04:00[America/New_York]")
        val overlap = QuickSchedule(beforeOverlap.toLocalDate(), LocalTime.of(1, 30))
        assertTrue(overlap.isValid(beforeOverlap.clock()))
        val between = ZonedDateTime.parse("2026-11-01T01:15:00-05:00[America/New_York]")
        assertFalse(overlap.isValid(between.clock()))
    }

    @Test fun advanceEligibilityMatchesEachLocalCalendarCutoff() {
        val now = ZonedDateTime.parse("2026-12-14T12:00:00Z")
        val today = now.toLocalDate()
        fun schedule(days: Long, time: LocalTime = LocalTime.NOON) = QuickSchedule(today.plusDays(days), time)
        val weekend = resolveQuickDates(QuickScheduleChoice.WEEKEND, now).first()
        assertFalse(schedule(0, LocalTime.of(13, 0)).advanceIsFuture(now, 1))
        assertFalse(schedule(1, LocalTime.of(11, 59)).advanceIsFuture(now, 1))
        assertFalse(schedule(1).advanceIsFuture(now, 1))
        assertTrue(schedule(1, LocalTime.of(12, 1)).advanceIsFuture(now, 1))
        assertTrue(QuickSchedule(weekend, LocalTime.NOON).advanceIsFuture(now, 1))
        assertFalse(QuickSchedule(weekend, LocalTime.NOON).advanceIsFuture(now, 7))
        assertFalse(schedule(6).advanceIsFuture(now, 7))
        assertFalse(schedule(7).advanceIsFuture(now, 7))
        assertTrue(schedule(8).advanceIsFuture(now, 7))
        assertTrue(schedule(1).copy(notifyDueNow = true).isConfirmable(now.clock()))
        assertFalse(schedule(1).copy(notify24Hours = true, notifyDueNow = true).isConfirmable(now.clock()))
    }

    @Test fun elapsedAdvanceUsesTheSchedulerLocalTimeAcrossDst() {
        val before = ZonedDateTime.parse("2026-03-07T12:59:59-05:00[America/New_York]")
        val due = QuickSchedule(before.toLocalDate().plusDays(1), LocalTime.of(13, 0), notify24Hours = true)
        assertTrue(due.isConfirmable(before.clock()))
        val cutoff = before.plusSeconds(1)
        assertEquals(cutoff.toInstant().toEpochMilli(), ordinaryAdvanceEpoch(due.date.atTime(due.time), before.zone, 1))
        assertFalse(due.isConfirmable(cutoff.clock()))
        assertTrue(due.copy(notify24Hours = false, notifyDueNow = true).isConfirmable(cutoff.clock()))
    }

    private fun ZonedDateTime.clock() = Clock.fixed(toInstant(), zone)
}
