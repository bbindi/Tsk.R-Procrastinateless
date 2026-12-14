package com.brixavier.tskr.personality

import com.brixavier.tskr.R
import com.brixavier.tskr.model.PersonalInsights
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.model.RecordedCompletions
import com.brixavier.tskr.model.calculatePersonalInsights
import com.brixavier.tskr.model.insightsWindow
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsightsPersonalityTest {
    private val now = Instant.parse("2026-12-14T12:00:00Z")
    private val zone = ZoneId.of("Atlantic/Reykjavik")
    private val report = calculatePersonalInsights(
        insightsWindow(InsightsPeriod.THIS_WEEK, now, zone),
        emptyList(), emptyList(), emptySet(), emptyMap()
    )

    @Test fun absentReportsHaveNoMessage() {
        InsightsPersonalitySurface.entries.forEach {
            assertNull(PersonalityEngine.getInsightsMessages(null, it))
        }
    }

    @Test fun zeroAndPartialHistoryRespectTheWindowAndItsCoverage() {
        assertEquals(R.string.insights_small_start, messages(report).reflection)
        val lastWeek = report.copy(window = insightsWindow(InsightsPeriod.PREVIOUS_WEEK, now, zone))
        assertEquals(R.string.review_reflection_neutral, messages(lastWeek).reflection)
        assertEquals(R.string.insights_personality_neutral,
            messages(report, InsightsPersonalitySurface.ADVANCED).reflection)
        for (surface in InsightsPersonalitySurface.entries) {
            val partial = report.copy(recordedCompletions = RecordedCompletions(0, 2))
            assertEquals(R.string.insights_personality_partial, messages(partial, surface).reflection)
        }
    }

    @Test fun positiveRecognitionIsSurfaceSpecificEvenWithUndatedCompletions() {
        val expected = listOf(
            R.string.insights_follow_through,
            R.string.insights_personality_advanced_positive,
            R.string.review_reflection_completed
        )
        for ((surface, message) in InsightsPersonalitySurface.entries.zip(expected)) {
            for (undated in listOf(0, 2)) {
                val populated = report.copy(recordedCompletions = RecordedCompletions(1, undated))
                assertEquals(message, messages(populated, surface).reflection)
            }
        }
    }

    @Test fun currentGuidanceUsesKnownStateAndPrioritizesVerifiedOverdue() {
        val empty = report.outstanding
        val cases = listOf(
            empty to R.string.insights_personality_caught_up,
            empty.copy(activeWithoutPendingOccurrence = 1) to R.string.insights_personality_neutral,
            empty.copy(total = 1, looseEnds = 1) to R.string.review_reflection_loose,
            empty.copy(total = 1, scheduled = 1) to R.string.insights_personality_neutral,
            empty.copy(total = 1, scheduled = 1, overdue = 1) to R.string.review_reflection_overdue,
            empty.copy(total = 2, scheduled = 1, looseEnds = 1, overdue = 1) to R.string.review_reflection_overdue,
            empty.copy(total = 1, scheduled = 1, scheduledWithUnresolvedDeadline = 1) to R.string.insights_personality_neutral,
            empty.copy(total = 2, scheduled = 1, looseEnds = 1, scheduledWithUnresolvedDeadline = 1) to R.string.review_reflection_loose
        )
        for ((backlog, expected) in cases) {
            val result = messages(report.copy(outstanding = backlog))
            assertEquals(expected, result.guidance)
            assertEquals(R.string.insights_small_start, result.reflection)
        }
    }

    @Test fun equivalentFactsStayStableAcrossClocksAndLargeCounts() {
        val populated = report.copy(
            recordedCompletions = RecordedCompletions(Int.MAX_VALUE, Int.MAX_VALUE),
            outstanding = report.outstanding.copy(total = Int.MAX_VALUE, scheduled = Int.MAX_VALUE, overdue = Int.MAX_VALUE)
        )
        val refreshed = populated.copy(window = populated.window.copy(asOf = now.plusSeconds(60)))
        assertEquals(messages(populated), messages(refreshed))
        assertEquals(R.string.insights_follow_through, messages(refreshed).reflection)
        assertEquals(R.string.review_reflection_overdue, messages(refreshed).guidance)
    }

    private fun messages(
        data: PersonalInsights,
        surface: InsightsPersonalitySurface = InsightsPersonalitySurface.BASIC
    ) = checkNotNull(PersonalityEngine.getInsightsMessages(data, surface))
}
