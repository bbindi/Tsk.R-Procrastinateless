package com.brixavier.tskr.appfunctions

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import java.io.File
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.R
import com.brixavier.tskr.data.ReminderDatabase
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class AppFunctionsReviewTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val dao = db.reminderDao()
    private val field = hasSetTextAction() and hasText(context.getString(R.string.quick_capture_title))
    private val prompt = hasText(context.getString(R.string.quick_capture_review_prompt))
    private val submit = context.getString(R.string.quick_capture_submit)
    private val close = context.getString(R.string.quick_capture_dismiss)

    @Test fun localHandoffOnlySavesAfterExplicitReviewAndCannotBeRelaunched() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("appFunctionsTarget") == "unsupported")
        val retainForLauncher = InstrumentationRegistry.getArguments().getString("retainReviewFixture") == "true"
        val title = if (retainForLauncher) "E-03 widget review" else "E-03 local " + UUID.randomUUID()
        var completed = false
        val edited = "$title edited"
        val pending = QuickCaptureReviewActivity.prepare(context, title)
        val cancelled = QuickCaptureReviewActivity.prepare(context, title)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                launch(scenario, pending)
                awaitReview()
                compose.onNode(field).assertTextContains(title)
                compose.onNodeWithText(context.getString(R.string.quick_schedule_open)).assertDoesNotExist()
                compose.onNode(field).performTextReplacement(edited)
                val oldReview = checkNotNull(resumedReview())
                InstrumentationRegistry.getInstrumentation().runOnMainSync { oldReview.recreate() }
                compose.waitUntil(25_000) {
                    val current = resumedReview()
                    current != null && current !== oldReview
                }
                awaitReview()
                compose.onNode(field).assertTextContains(edited)
                compose.onNode(field).performImeAction()
                assertEquals(0, matching(title).size)
                compose.onNodeWithText(submit).performClick()
                awaitClosed()
                assertSaved(edited)
                assertThrows(PendingIntent.CanceledException::class.java) { pending.send() }

                launch(scenario, cancelled)
                awaitReview()
                compose.onNodeWithContentDescription(close).performClick()
                awaitClosed()
                assertEquals(1, matching(title).size)
                completed = true
            } finally {
                if (!retainForLauncher || !completed) removeFixtures(title)
            }
        }
    }

    @Test fun reviewedCapturePublishesToAnAlreadyPinnedLauncher() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("appFunctionsTarget") == "e04-widget")
        val title = "E-04 automatic widget review"
        val launcherDone = File(context.cacheDir, "e04_launcher_observed")
        launcherDone.delete()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                assertEquals(0, matching(title).size)
                launch(scenario, QuickCaptureReviewActivity.prepare(context, title))
                awaitReview()
                assertEquals(0, matching(title).size)
                compose.onNodeWithText(submit).performClick()
                awaitClosed()
                assertSaved(title)
                InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply {
                    putString("e04Widget", "committed_observe_launcher")
                })
                val deadline = SystemClock.elapsedRealtime() + 120_000
                while (!launcherDone.exists() && SystemClock.elapsedRealtime() < deadline) {
                    SystemClock.sleep(150)
                }
                assertTrue("The launcher fixture did not observe the refreshed widget", launcherDone.exists())
            } finally {
                launcherDone.delete()
            }
        }
    }

    private fun launch(scenario: ActivityScenario<MainActivity>, pending: PendingIntent) {
        scenario.onActivity { activity ->
            val options = ActivityOptions.makeBasic()
            if (Build.VERSION.SDK_INT >= 36) {
                options.pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
            } else if (Build.VERSION.SDK_INT >= 34) {
                options.pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            }
            activity.startIntentSenderForResult(pending.intentSender, 57, null, 0, 0, 0, options.toBundle())
        }
    }

    private fun resumedReview(): QuickCaptureReviewActivity? {
        var review: QuickCaptureReviewActivity? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            review = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<QuickCaptureReviewActivity>().singleOrNull()
        }
        return review
    }

    private fun awaitReview() = compose.waitUntil(25_000) {
        compose.onAllNodes(prompt).fetchSemanticsNodes().isNotEmpty()
    }

    private fun awaitClosed(timeoutMs: Long = 25_000) = compose.waitUntil(timeoutMs) {
        compose.onAllNodes(prompt).fetchSemanticsNodes().isEmpty()
    }

    private fun matching(prefix: String) = runBlocking {
        dao.getAllRemindersFlow().first().filter { it.title.startsWith(prefix) }
    }

    private fun assertSaved(title: String) = runBlocking {
        val task = matching(title).single()
        assertEquals(title, task.title)
        assertNull(task.date)
        assertNull(task.time)
        assertNotNull(task.createdAtMs)
        assertFalse(task.isRecurring())
        val occurrence = dao.getOccurrencesForTemplate(task.id).single()
        assertNull(occurrence.planId)
        assertTrue(occurrence.isPending())
        assertNull(occurrence.date)
        assertNull(occurrence.time)
        assertFalse(occurrence.notifyDueNow || occurrence.notify24Hours || occurrence.notify7Days)
        assertNull(db.workPeriodDao().get(occurrence.id))
        assertNull(db.alarmDao().state("occurrence", occurrence.id))
        assertNull(dao.getActiveSession())
        assertTrue(dao.observePendingUnscheduledTasks().first().any { it.occurrenceId == occurrence.id })
    }

    private fun removeFixtures(prefix: String) = runBlocking {
        matching(prefix).forEach { dao.deleteTemplateTransaction(it.id) }
    }

}
