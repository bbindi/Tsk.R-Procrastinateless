package com.brixavier.tskr.ui

import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityModePresentationTest {
    private val timed = ActivitySession(
        id = "session", occurrenceId = "task", state = ActivitySessionState.WORKING,
        activeSlot = ActivitySession.ACTIVE_SLOT, startedAtEpochMs = 10_000L,
        estimatedDurationMs = 60_000L, checkDeadlineEpochMs = 70_000L,
        checkDeadlineElapsedMs = 65_000L, checkDeadlineBootCount = 1
    )

    @Test fun countdownExpiryWaitsForCanonicalCheckInState() {
        val before = timed.remainingMs(ActivitySessionTime(69_000L, 64_000L, 1))
        val elapsed = timed.remainingMs(ActivitySessionTime(70_000L, 65_000L, 1))
        assertEquals(ActivityPresentationState.TIMED, activityPresentationState(timed, before))
        assertEquals(ActivityPresentationState.PENDING, activityPresentationState(timed, elapsed))
        assertEquals(ActivityPresentationState.DUE,
            activityPresentationState(timed.copy(state = ActivitySessionState.CHECK_DUE), elapsed))
    }

    @Test fun onlyUntimedActivityHidesContinue() {
        val untimed = timed.copy(estimatedDurationMs = null, checkDeadlineEpochMs = null,
            checkDeadlineElapsedMs = null, checkDeadlineBootCount = null)
        val status = activityPresentationState(untimed, null)
        assertEquals(ActivityPresentationState.UNTIMED, status)
        assertFalse(status.canContinue)
        listOf(ActivityPresentationState.TIMED, ActivityPresentationState.PENDING, ActivityPresentationState.DUE)
            .forEach { assertTrue(it.canContinue) }
    }

    @Test fun customDurationKeepsCanonicalMinimumAndOverflowChecks() {
        val now = ActivitySessionTime(10_000L, 5_000L, 1)
        assertEquals(60_000L, activityCustomDurationMs("1", now))
        assertEquals(300_000L, activityCustomDurationMs("5", now))
        listOf("", "0", "-1", "1.5", "not a number", Long.MAX_VALUE.toString()).forEach {
            assertNull(activityCustomDurationMs(it, now))
        }
        assertNull(activityCustomDurationMs("1", now.copy(epochMs = Long.MAX_VALUE - 20_000L)))
        assertNull(activityCustomDurationMs("1", now.copy(elapsedRealtimeMs = Long.MAX_VALUE - 20_000L)))
    }

    @Test fun countdownKeepsDisplayRoundingAndLongDurations() {
        assertEquals("00:01 remaining", activityCountdownLabel(1L))
        assertEquals("01:00 remaining", activityCountdownLabel(59_999L))
        assertEquals("12:00:00 remaining", activityCountdownLabel(43_200_000L))
    }
}
