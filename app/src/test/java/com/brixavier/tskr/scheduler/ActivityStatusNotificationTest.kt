package com.brixavier.tskr.scheduler

import android.app.NotificationManager
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionOutcome
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionTime
import org.junit.Assert.*
import org.junit.Test

class ActivityStatusNotificationTest {
    private val now = ActivitySessionTime(50_000L, 20_000L, 3)
    private val timed = ActivitySession(
        id = "active", occurrenceId = "recurrence-2", state = ActivitySessionState.WORKING,
        activeSlot = ActivitySession.ACTIVE_SLOT, startedAtEpochMs = 40_000L, estimatedDurationMs = 30_000L,
        checkDeadlineEpochMs = 70_000L, checkDeadlineElapsedMs = 30_000L, checkDeadlineBootCount = 3
    )

    private fun presentation(session: ActivitySession? = timed, time: ActivitySessionTime = now,
                             dismissed: String? = null) = activityStatusPresentation(session, "Read", time, dismissed)

    @Test fun countdownMirrorsSameBootMonotonicTimeAndRecoversUsingWallDeadline() {
        assertEquals(ActivityStatusCountdown(60_000L, 10_000L), presentation()!!.countdown)
        assertEquals(ActivityStatusCountdown(70_000L, 20_000L), presentation(time = now.copy(bootCount = 4))!!.countdown)
        assertEquals(ActivityStatusCountdown(110_000L, 10_000L),
            presentation(time = now.copy(epochMs = 100_000L))!!.countdown)
        assertNull(presentation(time = now.copy(epochMs = Long.MAX_VALUE - 5L)))
    }

    @Test fun extensionContinueAndSetTimerKeepIdentityButReplacePresentation() {
        val extended = timed.copy(checkDeadlineElapsedMs = 60_000L, checkDeadlineEpochMs = 90_000L, revision = 1)
        val next = presentation(extended)!!
        assertEquals(ActivityStatusCountdown(90_000L, 40_000L), next.countdown)
        assertEquals(presentation()!!.identity, next.identity)
        val untimed = extended.copy(estimatedDurationMs = null, checkDeadlineEpochMs = null,
            checkDeadlineElapsedMs = null, checkDeadlineBootCount = null, revision = 2)
        assertNull(presentation(untimed)!!.countdown)
        assertEquals(next.identity, presentation(untimed)!!.identity)
        assertEquals(next.countdown, presentation(extended.copy(revision = 3))!!.countdown)
    }

    @Test fun checkDueExpiredInactiveStoppedAndCompletedDoNotProduceStatus() {
        assertNull(presentation(null))
        assertNull(presentation(time = now.copy(elapsedRealtimeMs = 30_000L)))
        assertNull(presentation(timed.copy(state = ActivitySessionState.CHECK_DUE)))
        listOf(ActivitySessionOutcome.STOPPED, ActivitySessionOutcome.COMPLETED).forEach { outcome ->
            assertNull(presentation(timed.copy(state = ActivitySessionState.ENDED, activeSlot = null,
                endedAtEpochMs = 50_000L, outcome = outcome)))
        }
        assertNull(activityStatusPresentation(timed, null, now, null))
    }

    @Test fun switchingReplacesIdentityAndDismissalStaysScopedToOriginalSession() {
        val identity = presentation()!!.identity
        val switched = timed.copy(id = "replacement", occurrenceId = "recurrence-3")
        assertTrue(identity.matches(timed))
        assertFalse(identity.matches(switched))
        assertFalse(identity.matches(timed.copy(occurrenceId = "recurrence-3")))
        assertNull(presentation(timed.copy(revision = 4), dismissed = "active"))
        assertNotNull(presentation(switched, dismissed = "active"))
    }

    @Test fun matchingPostedStateOnlyUpdatesOnRelevantChanges() {
        val current = presentation()!!
        val posted = PostedActivityStatus(current.identity, current.revision, current.title, current.countdown!!.anchorEpochMs)
        assertTrue(posted.matches(current))
        assertTrue(posted.matches(presentation(time = now.copy(epochMs = 50_004L))!!))
        assertFalse(posted.matches(presentation(time = now.copy(epochMs = 70_000L))!!))
        assertFalse(posted.matches(current.copy(revision = 1)))
        assertFalse(posted.matches(current.copy(title = "Updated task")))
        assertFalse(posted.matches(current.copy(countdown = null)))
        assertFalse(posted.matches(current.copy(identity = current.identity.copy(sessionId = "replacement"))))
    }

    @Test fun recoveryRespectsDismissalRaceAndAllowsNewStateOrExpiredTimeout() {
        val current = presentation()!!
        val previous = RecentActivityStatus(current.identity, current.revision, 30_000L)
        assertTrue(previous.mayHaveBeenDismissed(current, 29_999L))
        assertFalse(previous.mayHaveBeenDismissed(current, 30_000L))
        assertFalse(previous.mayHaveBeenDismissed(current.copy(revision = 1), 29_999L))
        assertFalse(previous.mayHaveBeenDismissed(current.copy(identity = current.identity.copy(sessionId = "new")), 29_999L))
    }

    @Test fun postingRespectsApplicationAndChannelSettings() {
        assertFalse(activityStatusAllowed(false, NotificationManager.IMPORTANCE_LOW))
        assertFalse(activityStatusAllowed(true, NotificationManager.IMPORTANCE_NONE))
        assertTrue(activityStatusAllowed(true, null))
        assertTrue(activityStatusAllowed(true, NotificationManager.IMPORTANCE_LOW))
    }

    @Test fun promotionChecksAreGuardedAndStandardFallbackKeepsTheSameStatus() {
        var platformQueried = false
        val allowed = { platformQueried = true; true }
        assertFalse(shouldRequestActivityPromotion(35, true, { error("Old OS queried promotion permission") }, allowed))
        assertFalse(shouldRequestActivityPromotion(37, false, { error("Untimed session queried promotion permission") }, allowed))
        assertFalse(shouldRequestActivityPromotion(37, true, { false }, allowed))
        assertFalse(platformQueried)
        assertFalse(shouldRequestActivityPromotion(36, true, { true }, { false }))
        assertTrue(shouldRequestActivityPromotion(36, true, { true }, allowed))
        assertTrue(platformQueried)

        val current = presentation()!!
        val fallback = PostedActivityStatus(current.identity, current.revision, current.title,
            current.countdown!!.anchorEpochMs)
        assertTrue(fallback.matches(current, requestPromotion = false))
        assertFalse(fallback.matches(current, requestPromotion = true))
        val promoted = fallback.copy(promotionRequested = true)
        assertTrue(promoted.matches(current, requestPromotion = true))
        assertFalse(promoted.matches(current, requestPromotion = false))
        assertEquals(fallback.identity, promoted.identity)
    }
}
