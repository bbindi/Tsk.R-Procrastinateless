package com.brixavier.tskr.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.model.RecordedCompletions
import com.brixavier.tskr.model.calculatePersonalInsights
import com.brixavier.tskr.model.insightsWindow
import com.brixavier.tskr.ui.theme.ReminderAppTheme
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class InsightsReportStateUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun failureAndRetryKeepUnavailableAndSupersededReportsOutOfView() {
        val permitFailure = CompletableDeferred<Unit>()
        val previousWeek = CompletableDeferred<Unit>()
        val changes = flowOf(Unit)
        var attempts = 0
        compose.setContent {
            ReminderAppTheme {
                PersonalInsightsScreen(changes = changes, onBack = {}, loadReport = { period ->
                    if (period == InsightsPeriod.THIS_WEEK && attempts++ == 0) {
                        permitFailure.await()
                        error("Synthetic report failure")
                    }
                    if (period == InsightsPeriod.PREVIOUS_WEEK) previousWeek.await()
                    val window = insightsWindow(period, Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC)
                    val report = calculatePersonalInsights(window, emptyList(), emptyList(), emptySet(), emptyMap())
                    if (period == InsightsPeriod.THIS_MONTH) {
                        report.copy(recordedCompletions = RecordedCompletions(1, 0))
                    } else report
                })
            }
        }
        await("Loading insights…")
        compose.onNodeWithText("One small commitment is a good beginning.").assertDoesNotExist()
        permitFailure.complete(Unit)
        await("Couldn’t load insights right now.")
        compose.onNodeWithText("Recorded completions").assertDoesNotExist()
        compose.onNodeWithText("Try again").performClick()
        await("One small commitment is a good beginning.")
        compose.onNodeWithText("Last week").performClick()
        await("Loading insights…")
        compose.onNodeWithText("This month").performClick()
        await("Look at you, following through.")
        previousWeek.complete(Unit)
        compose.waitForIdle()
        compose.onNodeWithText("Look at you, following through.").assertExists()
        compose.onNodeWithText("A new week brings another opportunity.").assertDoesNotExist()
    }

    private fun await(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 10_000)
}
