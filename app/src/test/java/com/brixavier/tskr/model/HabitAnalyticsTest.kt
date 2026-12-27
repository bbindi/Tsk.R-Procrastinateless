package com.brixavier.tskr.model

import com.brixavier.tskr.personality.MessagePools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class HabitAnalyticsTest {

    private val utc: ZoneId = ZoneOffset.UTC
    private val asOf: Instant = LocalDateTime.of(2026, 12, 25, 18, 0).toInstant(ZoneOffset.UTC)
    private val window: InsightsWindow = insightsWindow(InsightsPeriod.THIS_WEEK, asOf, utc)

    private fun ms(year: Int, month: Int, day: Int, hour: Int, min: Int): Long =
        LocalDateTime.of(year, month, day, hour, min).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun emptyData_returnsFallbackCoachingAndZeroStats() {
        val result = calculateHabitAnalytics(
            window = window,
            tasks = emptyList(),
            occurrences = emptyList(),
            looseEndTaskIds = emptySet()
        )
        assertEquals(0, result.snoozes.totalSnoozes)
        assertNull(result.snoozes.mostSnoozedTask)
        assertEquals(0, result.snoozes.cleanFinishes)
        assertNull(result.punctuality.onTimeRatePercent)
        assertNull(result.punctuality.bestWindow)
        assertEquals(0L, result.focus.totalFocusedMinutes)
        assertNull(result.aging.oldestLooseEnd)
        assertNull(result.aging.stalledPlan)
        assertEquals(
            listOf("Keep logging a few completions and I'll spot your strongest rhythm here."),
            result.coachingTips
        )
    }

    @Test
    fun snoozeHotspot_andMorningEveningBuckets_generateTargetedCoaching() {
        val occurrences = listOf(
            // Completed on time in Morning (9:00, due 9:00)
            ReminderOccurrence(
                id = "o1", title = "Read docs", date = "2026-12-23", time = "09:00",
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = ms(2026, 12, 23, 9, 0),
                snoozeCount = 0
            ),
            // Completed on time in Morning (10:30, due 11:00)
            ReminderOccurrence(
                id = "o2", title = "Inbox zero", date = "2026-12-24", time = "11:00",
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = ms(2026, 12, 24, 10, 30),
                snoozeCount = 0
            ),
            // Pending snoozed task (3 snoozes)
            ReminderOccurrence(
                id = "o3", title = "Pay rent", date = "2026-12-25", time = "15:00",
                status = ReminderOccurrence.STATUS_PENDING, snoozeCount = 3,
                snoozedUntilMs = ms(2026, 12, 25, 16, 0)
            ),
            // Completed in Evening (19:00)
            ReminderOccurrence(
                id = "o4", title = "Stretch", date = "2026-12-22", time = "18:00",
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = ms(2026, 12, 22, 19, 0),
                snoozeCount = 1
            )
        )
        val result = calculateHabitAnalytics(
            window = window,
            tasks = emptyList(),
            occurrences = occurrences,
            looseEndTaskIds = emptySet()
        )
        assertEquals(4, result.snoozes.totalSnoozes)
        assertEquals(TaskSnoozeCount("Pay rent", 3), result.snoozes.mostSnoozedTask)
        assertEquals(2, result.snoozes.cleanFinishes)
        assertEquals(ProductiveWindow.MORNING, result.punctuality.bestWindow)
        assertEquals(2, result.punctuality.windowCounts[ProductiveWindow.MORNING])
        assertEquals(1, result.punctuality.windowCounts[ProductiveWindow.EVENING])
        assertTrue(result.coachingTips.any { it.contains("Pay rent") && it.contains("morning") })
    }

    @Test
    fun untimedAndWorkPeriodTasks_areExcludedFromPunctualityRate() {
        val occurrences = listOf(
            ReminderOccurrence(
                id = "timed-ontime", title = "Timed task", date = "2026-12-23", time = "10:00",
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = ms(2026, 12, 23, 9, 55)
            ),
            ReminderOccurrence(
                id = "timed-ontime-2", title = "Timed task 2", date = "2026-12-24", time = "12:00",
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = ms(2026, 12, 24, 12, 0)
            ),
            // Untimed task (must not affect timedCompletedCount)
            ReminderOccurrence(
                id = "untimed", title = "Loose end done", date = null, time = null,
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = ms(2026, 12, 24, 14, 0)
            ),
            // Work period (must not affect timedCompletedCount even though date/time are set)
            ReminderOccurrence(
                id = "wp-1", title = "Sprint", date = "2026-12-20", time = "09:00",
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = ms(2026, 12, 24, 16, 0)
            )
        )
        val result = calculateHabitAnalytics(
            window = window,
            tasks = emptyList(),
            occurrences = occurrences,
            looseEndTaskIds = emptySet(),
            workPeriodOccurrenceIds = setOf("wp-1")
        )
        assertEquals(2, result.punctuality.timedCompletedCount)
        assertEquals(100, result.punctuality.onTimeRatePercent)
        assertTrue(result.coachingTips.any { it.contains("Sharp timing — 100%") })
    }

    @Test
    fun focusStats_andAgingLooseEndAndStalledPlan_workCleanly() {
        val tasks = listOf(
            Reminder(id = "le-1", title = "Organize receipts", date = null, time = null, createdAtMs = ms(2026, 12, 20, 12, 0))
        )
        val plans = listOf(
            Plan(id = "p-1", name = "Launch blog", createdAtMs = ms(2026, 12, 10, 12, 0))
        )
        val sessions = listOf(
            FocusSessionSample(ms(2026, 12, 24, 10, 0), ms(2026, 12, 24, 10, 25), ActivitySessionOutcome.COMPLETED),
            FocusSessionSample(ms(2026, 12, 24, 14, 0), ms(2026, 12, 24, 14, 15), ActivitySessionOutcome.STOPPED),
            // Invalidated session must be ignored
            FocusSessionSample(ms(2026, 12, 24, 15, 0), ms(2026, 12, 24, 16, 0), ActivitySessionOutcome.INVALIDATED)
        )
        val result = calculateHabitAnalytics(
            window = window,
            tasks = tasks,
            occurrences = emptyList(),
            looseEndTaskIds = setOf("le-1"),
            plans = plans,
            planSteps = emptyList(),
            endedSessions = sessions
        )
        assertEquals(2, result.focus.sessionCount)
        assertEquals(40L, result.focus.totalFocusedMinutes)
        assertEquals(20, result.focus.averageSessionMinutes)
        assertEquals(AgingItem("Organize receipts", 5L), result.aging.oldestLooseEnd)
        assertEquals(AgingItem("Launch blog", 15L), result.aging.stalledPlan)
        assertTrue(result.coachingTips.any { it.contains("Organize receipts") && it.contains("5 days") })
        assertTrue(result.coachingTips.any { it.contains("Launch blog") })
        assertTrue(result.coachingTips.any { it.contains("40 elapsed minutes across 2 sessions") })
    }

    @Test
    fun insightPools_areAllNonEmptyAndSelectionIsDeterministic() {
        val pools = listOf(
            MessagePools.INSIGHT_ON_TIME_HIGH, MessagePools.INSIGHT_ON_TIME_MID, MessagePools.INSIGHT_ON_TIME_LOW,
            MessagePools.INSIGHT_SNOOZE_CLEAN, MessagePools.INSIGHT_SNOOZE_LIGHT, MessagePools.INSIGHT_SNOOZE_HEAVY,
            MessagePools.INSIGHT_FOCUS_SHORT, MessagePools.INSIGHT_FOCUS_MEDIUM, MessagePools.INSIGHT_FOCUS_LONG,
            MessagePools.INSIGHT_WINDOW_MORNING, MessagePools.INSIGHT_WINDOW_AFTERNOON,
            MessagePools.INSIGHT_WINDOW_EVENING, MessagePools.INSIGHT_WINDOW_NIGHT,
            MessagePools.INSIGHT_COMPARE_UP, MessagePools.INSIGHT_COMPARE_FLAT, MessagePools.INSIGHT_COMPARE_DOWN,
            MessagePools.INSIGHT_LOOSE_END_FRESH, MessagePools.INSIGHT_LOOSE_END_AGED,
            MessagePools.INSIGHT_PLAN_ZERO_STEPS, MessagePools.INSIGHT_WEEKLY_EMPTY
        )
        for (poolId in pools) {
            val lines = MessagePools.getPool(poolId)
            assertTrue("Pool $poolId should have at least 10 lines", lines.size >= 10)
            assertTrue("Pool $poolId should have no blank lines", lines.all { it.isNotBlank() })
            val firstPick = pickInsightQuip(poolId, "THIS_WEEK|2026-12-21")
            val secondPick = pickInsightQuip(poolId, "THIS_WEEK|2026-12-21")
            assertEquals("Deterministic pick failed for $poolId", firstPick, secondPick)
        }
    }

    @Test
    fun snapshotAndNudgeQuips_matchAllKeyThresholds() {
        val seed = "THIS_WEEK|2026-12-21"
        assertTrue(
            MessagePools.getPool(MessagePools.INSIGHT_SNOOZE_HEAVY).contains(
                habitSnapshotQuip(
                    HabitAnalytics(snoozes = SnoozeHabits(3, TaskSnoozeCount("Pay rent", 3), 0)),
                    seed
                )
            )
        )
        assertTrue(
            MessagePools.getPool(MessagePools.INSIGHT_ON_TIME_LOW).contains(
                habitSnapshotQuip(
                    HabitAnalytics(punctuality = PunctualityInsights(2, 0, 0, ProductiveWindow.NIGHT)),
                    seed
                )
            )
        )
        assertTrue(
            MessagePools.getPool(MessagePools.INSIGHT_ON_TIME_HIGH).contains(
                habitSnapshotQuip(
                    HabitAnalytics(punctuality = PunctualityInsights(4, 4, 100, ProductiveWindow.MORNING)),
                    seed
                )
            )
        )
        assertTrue(
            MessagePools.getPool(MessagePools.INSIGHT_SNOOZE_CLEAN).contains(
                habitSnapshotQuip(HabitAnalytics(snoozes = SnoozeHabits(0, null, 3)), seed)
            )
        )
        assertTrue(MessagePools.getPool(MessagePools.INSIGHT_COMPARE_UP).contains(compareQuip(5, 2, seed)))
        assertTrue(MessagePools.getPool(MessagePools.INSIGHT_COMPARE_FLAT).contains(compareQuip(3, 3, seed)))
        assertTrue(MessagePools.getPool(MessagePools.INSIGHT_COMPARE_DOWN).contains(compareQuip(1, 4, seed)))
        assertTrue(looseEndNudge(AgingItem("Fresh idea", 0), seed).contains("(today)"))
        assertTrue(looseEndNudge(AgingItem("Call mom", 1), seed).contains("Call mom"))
        assertTrue(looseEndNudge(AgingItem("Taxes", 5), seed).contains("5 days"))
        assertTrue(stalledPlanNudge(AgingItem("New plan", 0), seed).contains("started today"))
        assertTrue(stalledPlanNudge(AgingItem("Ship app", 9), seed).contains("0 steps"))
        assertTrue(
            MessagePools.getPool(MessagePools.INSIGHT_SNOOZE_HEAVY).contains(
                mostSnoozedQuip(TaskSnoozeCount("Pay rent", 3), seed)
            )
        )
        assertTrue(
            MessagePools.getPool(MessagePools.INSIGHT_SNOOZE_LIGHT).contains(
                mostSnoozedQuip(TaskSnoozeCount("Stretch", 1), seed)
            )
        )
        val shoutout = weeklyBestDayShoutout("Wednesday", 4, seed)
        assertTrue(shoutout.contains("Wednesday") && shoutout.contains("4"))
        assertEquals(shoutout, weeklyBestDayShoutout("Wednesday", 4, seed))
    }

    @Test
    fun calendarDaysSince_matchesLocalCalendarDayAcrossMidnight() {
        // Created yesterday at 23:00, viewed today at 08:00 (only 9h elapsed, still 1 calendar day)
        val created = ms(2026, 12, 24, 23, 0)
        val viewed = LocalDateTime.of(2026, 12, 25, 8, 0).toInstant(ZoneOffset.UTC)
        assertEquals(1L, calendarDaysSince(created, viewed, utc))
    }

    @Test
    fun combinedPlanProgress_includesConnectedTasksAndSteps() {
        val combined = combinedPlanProgress(
            planId = "p1",
            stepProgress = PlanProgress("p1", completedTasks = 1, totalTasks = 2),
            connectedProgress = PlanProgress("p1", completedTasks = 2, totalTasks = 3)
        )
        assertEquals(3, combined.completedTasks)
        assertEquals(5, combined.totalTasks)
        assertEquals(0.6f, combined.progressRatio, 0.001f)
    }

    @Test
    fun sameTitleDifferentTasks_doNotMergeSnoozeCounts() {
        val occurrences = listOf(
            ReminderOccurrence(
                id = "o-a", templateId = "t-a", title = "Review",
                date = "2026-12-25", time = "10:00", status = ReminderOccurrence.STATUS_PENDING,
                snoozeCount = 2
            ),
            ReminderOccurrence(
                id = "o-b", templateId = "t-b", title = "Review",
                date = "2026-12-25", time = "11:00", status = ReminderOccurrence.STATUS_PENDING,
                snoozeCount = 2
            ),
            ReminderOccurrence(
                id = "o-c", templateId = "t-c", title = "Taxes",
                date = "2026-12-25", time = "12:00", status = ReminderOccurrence.STATUS_PENDING,
                snoozeCount = 3
            )
        )
        val result = calculateHabitAnalytics(window, emptyList(), occurrences, emptySet())
        assertEquals(7, result.snoozes.totalSnoozes)
        assertEquals(TaskSnoozeCount("Taxes", 3), result.snoozes.mostSnoozedTask)
    }

    @Test
    fun punctuality_countsLastFractionalSecondOfDueMinuteAsOnTime() {
        val dueMs = ms(2026, 12, 24, 14, 0)
        val occurrences = listOf(
            // 14:00:59.900 -> still inside the 14:00 due minute -> on time
            ReminderOccurrence(
                id = "o-within", title = "Just in time", date = "2026-12-24", time = "14:00",
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = dueMs + 59_900L
            ),
            // 14:01:00.000 -> next minute -> late
            ReminderOccurrence(
                id = "o-late", title = "One minute late", date = "2026-12-24", time = "14:00",
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = dueMs + 60_000L
            )
        )
        val result = calculateHabitAnalytics(window, emptyList(), occurrences, emptySet())
        assertEquals(2, result.punctuality.timedCompletedCount)
        assertEquals(1, result.punctuality.onTimeCount)
        assertEquals(50, result.punctuality.onTimeRatePercent)
    }

    @Test
    fun sessionDuration_sumsMillisecondsBeforeConvertingToMinutes() {
        val start1 = ms(2026, 12, 24, 10, 0)
        val start2 = ms(2026, 12, 24, 11, 0)
        val sessions = listOf(
            FocusSessionSample(start1, start1 + 59_000L, ActivitySessionOutcome.COMPLETED),
            FocusSessionSample(start2, start2 + 59_000L, ActivitySessionOutcome.COMPLETED)
        )
        val result = calculateHabitAnalytics(window, emptyList(), emptyList(), emptySet(), endedSessions = sessions)
        assertEquals(2, result.focus.sessionCount)
        assertEquals(1L, result.focus.totalFocusedMinutes)
    }

    @Test
    fun stalledPlan_ignoresActivePlansWithCompletedConnectedTasks() {
        val plans = listOf(
            Plan(id = "p-connected", name = "Connected Plan", createdAtMs = ms(2026, 12, 1, 12, 0))
        )
        val tasks = listOf(
            Reminder(
                id = "t-done", title = "Connected step",
                date = "2026-12-24", time = "09:00", planId = "p-connected",
                isActive = false
            )
        )
        val occurrences = listOf(
            ReminderOccurrence(
                id = "o-done", templateId = "t-done", title = "Connected step",
                date = "2026-12-24", time = "09:00", planId = "p-connected",
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = ms(2026, 12, 24, 9, 0)
            )
        )
        val result = calculateHabitAnalytics(
            window = window,
            tasks = tasks,
            occurrences = occurrences,
            looseEndTaskIds = emptySet(),
            plans = plans,
            planSteps = emptyList()
        )
        assertNull(result.aging.stalledPlan)
    }

    @Test
    fun stalledPlan_doesNotCountDeletedTaskCompletionsAsCurrentProgress() {
        val plans = listOf(
            Plan(id = "p-deleted-history", name = "Stalled Plan", createdAtMs = ms(2026, 12, 1, 12, 0))
        )
        // Occurrence preserved from a deleted task (not present in `tasks`)
        val occurrences = listOf(
            ReminderOccurrence(
                id = "o-orphan", templateId = "t-deleted", title = "Old deleted task",
                date = "2026-12-24", time = "09:00", planId = "p-deleted-history",
                status = ReminderOccurrence.STATUS_COMPLETED, completedAtMs = ms(2026, 12, 24, 9, 0)
            )
        )
        val result = calculateHabitAnalytics(
            window = window,
            tasks = emptyList(),
            occurrences = occurrences,
            looseEndTaskIds = emptySet(),
            plans = plans,
            planSteps = emptyList()
        )
        assertEquals("Stalled Plan", result.aging.stalledPlan?.title)
    }
}
