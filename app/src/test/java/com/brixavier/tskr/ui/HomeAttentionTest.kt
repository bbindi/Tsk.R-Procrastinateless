package com.brixavier.tskr.ui

import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.ReminderUiItem
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodStatus
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeAttentionTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-19T10:00:00Z"), ZoneOffset.UTC)

    @Test fun overdueBacklogLeavesRoomForImportantTodayAndRunningWorkPeriod() {
        val tasks = listOf(
            task("oldest", "2026-12-17"),
            task("older", "2026-12-18"),
            task("this-morning", time = "08:00"),
            task("important", time = "15:00").copy(priority = Reminder.PRIORITY_IMPORTANT),
            task("window", date = null, time = null).copy(
                workPeriod = WorkPeriod.DateOnly(LocalDate.parse("2026-12-19"), LocalDate.parse("2026-12-22"))
            )
        )
        val preview = homeAttentionPreview(tasks, clock)
        assertEquals(listOf("oldest", "important", "window"), preview.map { it.task.occurrenceId })
        assertEquals(WorkPeriodStatus.IN_PERIOD, preview.last().periodStatus)
    }

    @Test fun previewFiltersUnscheduledHistoryAndInvalidDatesAndBreaksTiesByOccurrence() {
        val tasks = listOf(
            task("z"), task("a"), task("a"),
            task("loose", null, null),
            task("invalid", "invalid"),
            task("done").copy(status = ReminderOccurrence.STATUS_COMPLETED),
            task("skipped").copy(status = ReminderOccurrence.STATUS_SKIPPED)
        )
        assertEquals(listOf("a", "z"), homeAttentionPreview(tasks, clock).map { it.task.occurrenceId })
    }

    private fun task(id: String, date: String? = "2026-12-19", time: String? = "12:00") =
        ReminderUiItem(id, null, "Same title", date, time, Reminder.PRIORITY_NORMAL, "", "", "",
            ReminderOccurrence.STATUS_PENDING, null)
}
