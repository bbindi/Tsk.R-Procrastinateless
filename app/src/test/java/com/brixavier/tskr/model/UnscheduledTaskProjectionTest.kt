package com.brixavier.tskr.model

import com.brixavier.tskr.bloc.validTaskTitle
import com.brixavier.tskr.personality.BehavioralContextResolver
import com.brixavier.tskr.widget.WidgetDataResolver
import org.junit.Assert.*
import org.junit.Test

class UnscheduledTaskProjectionTest {
    @Test fun titleValidationAcceptsMultilingualTextAndRejectsOnlyBlankInput() {
        assertFalse(validTaskTitle(""))
        assertFalse(validTaskTitle(" \t\n "))
        assertTrue(validTaskTitle("  r\u00e9union \u2014 \u4f1a\u8bae  "))
    }

    @Test fun absentScheduleDoesNotBecomeADeadlineOrDisplaceScheduledContent() {
        val captured = Reminder(id = "capture", title = "Later", date = null, time = null, notifyDueNow = false)
        val scheduled = Reminder(id = "point", title = "Today", date = "2026-12-07", time = "12:00")
        val pending = listOf(captured, scheduled).map {
            ReminderOccurrence(templateId = it.id, title = it.title, date = it.date, time = it.time,
                notifyDueNow = it.notifyDueNow)
        }
        val now = "2026-12-08 10:00"
        assertEquals(listOf(scheduled.id), CalendarUtils.mapToCalendarItems(
            listOf(captured, scheduled), pending, emptyList(), java.time.LocalDateTime.parse(now.replace(' ', 'T')).atZone(java.time.ZoneOffset.UTC)).map { it.templateId })
        assertEquals(listOf(scheduled.id), WidgetDataResolver.mapPendingOccurrencesToWidgetItems(
            pending, listOf(captured, scheduled).associateBy { it.id }, nowStr = now).map { it.reminderId })
        assertEquals(1, WeeklyProgressCalculator.calculate(pending, "2026-12-07", "2026-12-13").totalScheduledCount)
        assertEquals(0, BehavioralContextResolver.calculateOverdueMinutes(captured.date, captured.time, now))
        assertFalse(BehavioralContextResolver.isEarlyCompletion(pending.first().copy(completedAtMs = 1L)))
    }
}
