package com.brixavier.tskr.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.View
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.QuickCaptureRequest
import com.brixavier.tskr.bloc.QuickCaptureResult
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.data.PendingUnscheduledTask
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.Plan
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class HomeCommitmentsUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val dao = db.reminderDao()
    private val ids = mutableSetOf<String>()
    private val plan = Plan(name = "F-03 Plan")
    private val dashboard get() = compose.onNodeWithTag("home-dashboard")

    @After fun removeFixtures() = runBlocking {
        ids.forEach { dao.deleteTemplateTransaction(it) }
        dao.deletePlanTransaction(plan.id)
    }

    @Test fun productionHomeTracksQuickCaptureAndExactTaskManagement() {
        assertTrue(pending().isEmpty())
        runBlocking { dao.insertPlan(plan) }
        launch().use { activity ->
            scrollHomeTo("Needs your attention")
            compose.onNodeWithText("Loose Ends").assertDoesNotExist()
            clickDescription("Tasks")
            await(hasText("Task Library"))
            click("Active (0)")
            clickDescription("Home")

            val first = capture("F-03 Same title")
            scrollHomeTo("Loose Ends")
            compose.onNode(hasText("Loose Ends") and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertExists()
            compose.onNodeWithText("1 outstanding commitment").assertExists()
            compose.onNodeWithText("Captured today").assertExists()
            compose.onNodeWithText("+ 1 more commitment").assertDoesNotExist()
            captureScreen("one")
            val second = capture("F-03 Assemble the reference materials")
            val duplicate = capture("F-03 Same title")
            assertNoScheduleSideEffects(first, second, duplicate)

            scrollHomeTo("Loose Ends")
            compose.onNodeWithText("3 outstanding commitments").assertExists()
            compose.onNode(hasText("Pending") and hasText("3") and hasClickAction()).assertExists()
            compose.onNodeWithText("+ 1 more commitment").assertExists()
            compose.onAllNodesWithText("F-03 Same title").assertCountEquals(1)
            compose.onNodeWithText("F-03 Assemble the reference materials").assertExists()
            val message = listOf("No rush. I haven't forgotten these.", "Your captured thoughts are right here.")
                .single { compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
            reviewAboveNavigation()
            captureScreen("multiple")
            scrollHomeTo("Needs your attention")
            scrollHomeTo("Loose Ends")
            compose.onNodeWithText(message).assertExists()

            scrollHomeTo("F-03 Same title")
            click("F-03 Same title")
            await(hasText("Task Details"))
            clickDescription("Back")
            scrollHomeTo("F-03 Same title")
            click("F-03 Same title")
            await(hasText("Task Details"))
            clickDescription("Edit Task")
            compose.onNode(hasSetTextAction() and hasText("What needs to be done?"))
                .performTextReplacement("F-03 Exact edit")
            compose.onNode(hasText("No Plan") and hasClickAction()).performScrollTo().performClick()
            click(plan.name)
            click("Save Changes")
            compose.waitUntil(10_000) { pending().any { it.occurrenceId == first.occurrenceId && it.planId == plan.id } }
            assertEquals("F-03 Exact edit", pending().single { it.occurrenceId == first.occurrenceId }.title)
            assertEquals("F-03 Same title", pending().single { it.occurrenceId == duplicate.occurrenceId }.title)

            compose.waitUntilDoesNotExist(hasSetTextAction() and hasText("What needs to be done?"), 10_000)
            activity.recreate()
            scrollHomeTo("F-03 Exact edit")
            compose.onNodeWithText("3 outstanding commitments").assertExists()
            reviewAboveNavigation().performTouchInput { click() }
            await(hasText("Task Library"))
            compose.onNodeWithText("Unscheduled (3)").assertIsSelected()
            click("F-03 Exact edit")
            await(hasText("Task Details"))
            compose.onNodeWithText("Schedule task").performScrollTo().performClick()
            click("Choose date")
            click("OK")
            click("Choose time")
            click("OK")
            compose.onNode(hasText("Schedule task") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
            compose.waitUntil(10_000) { pending().none { it.taskId == first.taskId } }
            val scheduled = runBlocking { dao.getOccurrencesForTemplate(first.taskId).single() }
            assertEquals(first.occurrenceId, scheduled.id)
            assertEquals(plan.id, scheduled.planId)
            assertEquals(first.createdAtMs, runBlocking { dao.getReminderById(first.taskId)?.createdAtMs })
            assertNotNull(scheduled.date)
            assertNotNull(scheduled.time)
            assertFalse(scheduled.notify7Days || scheduled.notify24Hours || scheduled.notifyDueNow)
            clickDescription("Back")
            await(hasText("Unscheduled (2)"))
            compose.onNodeWithText("Unscheduled (2)").assertIsSelected()
            compose.onNodeWithText("F-03 Exact edit").assertDoesNotExist()
            clickDescription("Home")
            scrollHomeTo("Loose Ends")
            compose.onNodeWithText("2 outstanding commitments").assertExists()

            reviewAboveNavigation().performTouchInput { click() }
            await(hasText("Task Library"))
            val completion = hasContentDescription("Toggle completion") and
                hasAnyAncestor(hasText(second.title) and hasClickAction())
            compose.onNode(completion).performClick()
            await(hasText("Unscheduled (1)"))
            assertTrue(runBlocking { dao.getOccurrenceById(second.occurrenceId)?.isCompleted() == true })
            click(duplicate.title)
            await(hasText("Task Details"))
            clickDescription("Delete Task")
            click("Delete")
            await(hasText("Unscheduled (0)"))
            compose.onNodeWithText("No unscheduled tasks.").assertExists()
            clickDescription("Home")
            scrollHomeTo("Needs your attention")
            compose.onNodeWithText("Loose Ends").assertDoesNotExist()
            assertTrue(pending().isEmpty())
            assertNoScheduleSideEffects(second, duplicate)
        }
    }

    @Test fun productionCompactHomeKeepsLongPreviewAndReviewReachable() {
        val longTitle = "F-03 A long commitment title to check wrapping and make sure the exact task stays accessible"
        val task = runBlocking {
            val captured = TaskEditor(db).capture(QuickCaptureRequest(longTitle)) as QuickCaptureResult.Created
            ids.add(captured.taskId)
            val reminder = checkNotNull(dao.getReminderById(captured.taskId))
            dao.writeReminder(reminder.copy(createdAtMs = null))
            checkNotNull(dao.observePendingUnscheduledTasks().first().find { it.taskId == captured.taskId })
        }
        launch().use { activity ->
            var localizedFilter = ""
            activity.onActivity {
                localizedFilter = it.getString(R.string.unscheduled_filter, 1)
                val config = it.resources.configuration
                assertEquals(View.LAYOUT_DIRECTION_RTL, config.layoutDirection)
                assertEquals(Configuration.UI_MODE_NIGHT_YES, config.uiMode and Configuration.UI_MODE_NIGHT_MASK)
                assertEquals(1.3f, config.fontScale, 0.01f)
            }
            scrollHomeTo(longTitle)
            compose.onNodeWithText(longTitle).assertIsDisplayed()
            compose.onNodeWithText("Captured today").assertDoesNotExist()
            val review = reviewAboveNavigation()
            captureScreen("compact")
            review.performTouchInput { click() }
            await(hasText("Task Library"))
            compose.onNodeWithText(localizedFilter).assertIsSelected()
            click(longTitle)
            await(hasText("Task Details"))
            compose.onNodeWithText(longTitle).assertExists()
            assertNoScheduleSideEffects(task)
        }
    }

    private fun launch(): ActivityScenario<MainActivity> {
        context.getSharedPreferences("tsk_r_prefs", 0).edit()
            .putBoolean("isFirstRun", false).putBoolean("v2_whats_new_seen", true).commit()
        return ActivityScenario.launch(MainActivity::class.java)
    }

    private fun capture(title: String): PendingUnscheduledTask {
        val before = pending().mapTo(mutableSetOf()) { it.taskId }
        clickDescription("Create")
        click("Quick Capture")
        val field = hasSetTextAction() and hasText("What do you need to do?")
        await(field)
        compose.onNode(field).performTextInput(title)
        click("Capture it")
        compose.waitUntil(10_000) { pending().any { it.taskId !in before } }
        return pending().single { it.taskId !in before }.also { ids.add(it.taskId) }
    }

    private fun pending() = runBlocking { dao.observePendingUnscheduledTasks().first() }

    private fun assertNoScheduleSideEffects(vararg tasks: PendingUnscheduledTask) = runBlocking {
        for (task in tasks) {
            assertNull(db.alarmDao().state("template", task.taskId))
            assertNull(db.alarmDao().state("occurrence", task.occurrenceId))
        }
        assertNull(dao.getActiveSession())
    }

    private fun scrollHomeTo(text: String) {
        await(hasTestTag("home-dashboard"))
        dashboard.performScrollToNode(hasText(text))
        await(hasText(text))
    }

    private fun reviewAboveNavigation(): SemanticsNodeInteraction {
        compose.mainClock.advanceTimeBy(5_000)
        scrollHomeTo("Review commitments")
        val review = compose.onNodeWithText("Review commitments")
        val navigation = compose.onNodeWithTag("floating-navigation")
        val navTop = navigation.getUnclippedBoundsInRoot().top.value
        val feedback = hasText("Task updated.") or hasText("Task captured.")
        val feedbackTop = if (compose.onAllNodes(feedback).fetchSemanticsNodes().size == 1) {
            compose.onNode(feedback).getUnclippedBoundsInRoot().top.value - 24f
        } else navTop
        val overlap = review.getUnclippedBoundsInRoot().bottom.value - minOf(navTop, feedbackTop)
        if (overlap >= 0f) {
            val distance = (overlap + 24f) * context.resources.displayMetrics.density
            dashboard.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, distance) }
        }
        assertTrue(review.getUnclippedBoundsInRoot().bottom < navigation.getUnclippedBoundsInRoot().top)
        return review.assertIsDisplayed()
    }

    private fun click(text: String) {
        val match = hasText(text) and hasClickAction()
        await(match)
        compose.onNode(match).performClick()
    }

    private fun clickDescription(text: String) {
        await(hasContentDescription(text))
        compose.onNodeWithContentDescription(text).performClick()
    }

    private fun await(matcher: SemanticsMatcher) = compose.waitUntil(12_000) {
        try {
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        } catch (error: IllegalStateException) {
            if (!error.message.orEmpty().startsWith("No compose hierarchies")) throw error
            false
        }
    }

    private fun captureScreen(name: String) {
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.waitForIdle(300, 3_000)
        val image = checkNotNull(automation.takeScreenshot())
        try {
            File(context.getExternalFilesDir(null), "f03-$name.png").outputStream().use {
                image.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        } finally {
            image.recycle()
        }
    }
}
