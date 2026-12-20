package com.brixavier.tskr.ui

import com.brixavier.tskr.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class PlanConnectedTasksTest {
    private val today = LocalDate.of(2026, 12, 12)
    private val clock = Clock.fixed(Instant.parse("2026-12-12T12:00:00Z"), ZoneOffset.UTC)

    private fun template(id: String, active: Boolean = true, plan: String? = "plan") =
        Reminder(id = id, title = id, date = today.toString(), time = "11:00", planId = plan, isActive = active)

    private fun item(task: Reminder, status: String, period: WorkPeriod? = null, suffix: String = "1") =
        ReminderUiItem(occurrenceId = "${task.id}-$suffix", templateId = task.id, title = task.title,
            date = task.date, time = task.time, priority = task.priority, notes = "",
            subTasksRaw = "[x] Part one|[ ] Part two", motivation = "", status = status,
            completedAtMs = 1L.takeIf { status == ReminderOccurrence.STATUS_COMPLETED },
            planId = task.planId, workPeriod = period)

    @Test fun mixedPlanCountsExplicitCompletionsOnceAndLeavesOverdueWorkIncomplete() {
        val ordinary = template("ordinary", false)
        val complete = template("complete", false)
        val future = template("future")
        val expired = template("expired")
        val pending = template("pending")
        val standalone = template("standalone", plan = null)
        val templates = listOf(ordinary, complete, future, expired, pending, standalone)
        val overdueRange = WorkPeriod.DateOnly(today.minusDays(2), today.minusDays(1))
        val futureRange = WorkPeriod.DateOnly(today.plusDays(1), today.plusDays(3))
        val rows = listOf(
            item(complete, ReminderOccurrence.STATUS_COMPLETED, futureRange),
            item(future, ReminderOccurrence.STATUS_PENDING, futureRange),
            item(expired, ReminderOccurrence.STATUS_PENDING, overdueRange),
            item(standalone, ReminderOccurrence.STATUS_PENDING, overdueRange)
        )
        val states = rows.associate { row ->
            row.occurrenceId to workPeriodState(row.occurrenceId,
                if (row.isCompleted()) WorkPeriodEligibility.COMPLETED else WorkPeriodEligibility.ELIGIBLE,
                row.workPeriod, clock)
        }
        val tasks = planConnectedTasks("plan", templates, rows, states)
        assertEquals(5, tasks.size)
        assertEquals(2, tasks.count { it.completed })
        assertEquals(
            mapOf("plan" to PlanProgress("plan", completedTasks = 2, totalTasks = 5)),
            connectedTaskProgressByPlan(templates, rows, states)
        )
        assertTrue(connectedTaskProgressByPlan(listOf(standalone), rows, states).isEmpty())
        assertEquals(0.4f, PlanProgress("plan", tasks.count { it.completed }, tasks.size).progressRatio)
        assertEquals(WorkPeriodStatus.OVERDUE, tasks.single { it.template.id == expired.id }.workPeriod?.status)
        assertEquals(futureRange, tasks.single { it.template.id == complete.id }.workPeriod?.period)
        assertTrue(tasks.none { it.template == standalone })
    }

    @Test fun pendingOccurrenceWinsOverHistoryAndKeepsItsExactIdentity() {
        val task = template("restored")
        val range = WorkPeriod.DateOnly(today, today.plusDays(1))
        val old = item(task, ReminderOccurrence.STATUS_COMPLETED, range, "old")
        val current = item(task, ReminderOccurrence.STATUS_PENDING, range, "current")
        val states = mapOf(current.occurrenceId to
            workPeriodState(current.occurrenceId, WorkPeriodEligibility.ELIGIBLE, range, clock))
        val row = planConnectedTasks("plan", listOf(task), listOf(old, current), states).single()
        assertEquals(current.occurrenceId, row.occurrence?.occurrenceId)
        assertFalse(row.completed)
    }
}
