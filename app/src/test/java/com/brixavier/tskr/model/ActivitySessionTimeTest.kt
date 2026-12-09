package com.brixavier.tskr.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivitySessionTimeTest {
    private val session = ActivitySession(
        id = "session", occurrenceId = "occurrence", state = ActivitySessionState.WORKING,
        activeSlot = ActivitySession.ACTIVE_SLOT, startedAtEpochMs = 20_000, estimatedDurationMs = 5_000,
        checkDeadlineEpochMs = 25_000, checkDeadlineElapsedMs = 15_000, checkDeadlineBootCount = 7
    )

    @Test fun sameBootUsesMonotonicTimeDespiteWallChange() {
        assertEquals(2_000L, session.remainingMs(ActivitySessionTime(100_000, 13_000, 7)))
    }

    @Test fun differentOrUnknownBootUsesWallDeadline() {
        assertEquals(1_000L, session.remainingMs(ActivitySessionTime(24_000, 1_000, 8)))
        assertEquals(0L, session.remainingMs(ActivitySessionTime(26_000, 1_000, null)))
    }

    @Test fun recordedCheckDueStaysDueAfterClockMovesBackward() {
        val due = session.copy(state = ActivitySessionState.CHECK_DUE)
        assertEquals(0L, due.remainingMs(ActivitySessionTime(10_000, 1_000, 8)))
    }

    @Test fun untimedSessionHasNoRemainingDuration() {
        assertNull(session.copy(estimatedDurationMs = null, checkDeadlineEpochMs = null,
            checkDeadlineElapsedMs = null, checkDeadlineBootCount = null)
            .remainingMs(ActivitySessionTime(24_000, 13_000, 7)))
    }

    @Test fun durationValidationRejectsInvalidAndOverflowingTimers() {
        val time = ActivitySessionTime(2, 10, 7)
        assertTrue(time.accepts(null))
        assertTrue(time.accepts(1))
        assertFalse(time.accepts(0))
        assertFalse(time.accepts(-1))
        assertFalse(time.accepts(Long.MAX_VALUE - 9))
    }
}
