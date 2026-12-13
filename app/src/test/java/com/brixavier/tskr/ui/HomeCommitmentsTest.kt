package com.brixavier.tskr.ui

import com.brixavier.tskr.data.PendingUnscheduledTask
import com.brixavier.tskr.personality.ActionType
import com.brixavier.tskr.personality.MessagePools
import com.brixavier.tskr.personality.PersonalityContext
import com.brixavier.tskr.personality.PersonalityEngine
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class HomeCommitmentsTest {
    private val now = ZonedDateTime.parse("2026-12-13T00:30:00Z")
    private val current = now.toInstant().toEpochMilli()

    @Test fun previewIsBoundedAndOrdersReliableHistoryOldestFirstWithStableTies() {
        val tasks = listOf(
            task("newest", current), task("late-tie", current - 1),
            task("unknown", null), task("early-tie", current - 1),
            task("invalid", -1), task("future", current + 1)
        )
        val expected = listOf("early-tie", "late-tie")
        assertEquals(expected, homeCommitmentPreview(tasks, now).map { it.taskId })
        assertEquals(expected, homeCommitmentPreview(tasks.reversed(), now).map { it.taskId })
        assertEquals(listOf("future", "invalid"), homeCommitmentPreview(
            tasks.filter { it.taskId in listOf("unknown", "invalid", "future") }, now
        ).map { it.taskId })
        assertTrue(homeCommitmentPreview(emptyList(), now).isEmpty())
    }

    @Test fun ageUsesLocalCalendarDaysAndOmitsUnreliableTimestamps() {
        val justBeforeMidnight = task("valid", current - 3_600_000)
        assertEquals(1, commitmentAgeDays(justBeforeMidnight, now))
        assertEquals(0, commitmentAgeDays(justBeforeMidnight, now.withZoneSameInstant(ZoneId.of("America/New_York"))))
        assertEquals(3, commitmentAgeDays(task("three", now.minusDays(3).toInstant().toEpochMilli()), now))
        listOf(null, 0L, -1L, current + 1).forEach { timestamp ->
            assertNull(commitmentAgeDays(task("unreliable", timestamp), now))
        }
    }

    @Test fun personalityUsesDifferentPoolsForOneAndSeveralCommitments() {
        val engine = PersonalityEngine()
        val single = PersonalityContext(actionType = ActionType.UNSCHEDULED_COMMITMENTS, outstandingCommitments = 1)
        assertTrue(engine.getMessage(single).text in MessagePools.getPool(MessagePools.ONE_UNSCHEDULED_COMMITMENT))
        assertTrue(engine.getMessage(single.copy(outstandingCommitments = 4)).text in
            MessagePools.getPool(MessagePools.MULTIPLE_UNSCHEDULED_COMMITMENTS))
    }

    private fun task(id: String, created: Long?) = PendingUnscheduledTask(id, "occurrence-$id", id, created, null)
}
