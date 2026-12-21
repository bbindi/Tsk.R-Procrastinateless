package com.brixavier.tskr.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.view.View
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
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
class QuickCaptureUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dao = ReminderDatabase.getDatabase(context).reminderDao()
    private val plan = Plan(name = "F-02 Plan")
    private val taskIds = mutableSetOf<String>()
    private val field = hasSetTextAction() and hasText("What do you need to do?")
    private val sheet = hasText("Quick Capture") and hasNoClickAction()

    @After fun removeFixtures() = runBlocking {
        taskIds.forEach { dao.deleteTemplateTransaction(it) }
        dao.deletePlanTransaction(plan.id)
    }

    @Test fun productionCaptureSurvivesRecreationAndSupportsTaskLifecycle() {
        runBlocking { dao.insertPlan(plan) }
        launch().use { activity ->
            openMenu()
            click("Task reminder")
            await(hasSetTextAction() and hasText("What needs to be done?"))
            compose.onNode(hasText("Cancel") and hasClickAction()).performClick()
            await(hasContentDescription("Create"))

            openCapture()
            compose.onNode(field).assertIsFocused()
            compose.onNodeWithText("Capture it").assertIsNotEnabled()
            compose.onNode(field).performTextInput("F-02 Draft")
            activity.recreate()
            await(field and hasText("F-02 Draft"))
            compose.onNode(field).performTextReplacement("F-02 Capture")
            awaitKeyboard()
            captureScreen("keyboard")
            compose.onNode(field).performImeAction()
            val captured = awaitPending("F-02 Capture")
            await(hasText("Task captured.", substring = true))
            captureScreen("success")
            val occurrence = runBlocking { checkNotNull(dao.getOccurrenceById(captured.occurrenceId)) }
            assertNull(occurrence.date)
            assertNull(occurrence.time)
            assertFalse(occurrence.notifyDueNow || occurrence.notify24Hours || occurrence.notify7Days)

            openUnscheduled(1)
            await(hasText("Task Library"))
            await(hasText("F-02 Capture"))
            captureScreen("tasks")
            compose.onNodeWithTag("task-library-search").performTextInput("F-02")
            details("F-02 Capture")
            clickDescription("Edit Task")
            compose.onNode(hasSetTextAction() and hasText("What needs to be done?"))
                .performTextReplacement("F-02 Edited")
            compose.onNode(hasText("No Plan") and hasClickAction()).performScrollTo().performClick()
            click(plan.name)
            click("Save Changes")
            await(hasText("Task Details"))
            await(hasText("F-02 Edited"))
            compose.waitUntil(8_000) {
                runBlocking { dao.getOccurrenceById(captured.occurrenceId)?.planId == plan.id }
            }
            assertNull(runBlocking { dao.getOccurrenceById(captured.occurrenceId)?.date })
            compose.onNodeWithText("Schedule task").performScrollTo().performClick()
            compose.onNode(hasText("Schedule task") and hasClickAction() and hasAnyAncestor(isDialog()))
                .assertIsNotEnabled()
            click("Choose date")
            click("OK")
            click("Choose time")
            click("OK")
            compose.onNode(hasText("Schedule task") and hasClickAction() and hasAnyAncestor(isDialog()))
                .performClick()
            compose.waitUntil(8_000) {
                runBlocking { dao.getOccurrenceById(captured.occurrenceId)?.date != null }
            }
            val scheduled = runBlocking { dao.getOccurrencesForTemplate(captured.taskId).single() }
            assertEquals(captured.occurrenceId, scheduled.id)
            assertEquals(plan.id, scheduled.planId)
            assertNotNull(scheduled.time)
            assertFalse(scheduled.notifyDueNow || scheduled.notify24Hours || scheduled.notify7Days)
            clickDescription("Back")
            await(hasText("Unscheduled (0)"))
            await(hasTestTag("task-library-search") and hasText("F-02"))
            await(hasText("0 matching tasks"))

            create("F-02 Finish")
            val finishing = awaitPending("F-02 Finish")
            openUnscheduled(1)
            await(hasText("F-02 Finish"))
            clickDescription("Complete F-02 Finish")
            await(hasText("Unscheduled (0)"))
            assertTrue(runBlocking { dao.getOccurrenceById(finishing.occurrenceId)?.isCompleted() == true })
            compose.onNodeWithTag("task-library-filter").performClick()
            click("Completed (1)")
            await(hasContentDescription("Restore F-02 Finish"))

            create("F-02 Delete")
            val deleting = awaitPending("F-02 Delete")
            openUnscheduled(1)
            details("F-02 Delete")
            clickDescription("Delete Task")
            click("Delete")
            await(hasText("Unscheduled (0)"))
            assertNull(runBlocking { dao.getOccurrenceById(deleting.occurrenceId) })
        }
    }

    @Test fun productionSheetKeepsSubmitVisibleWithIme() {
        launch().use { activity ->
            val expectedDirection = InstrumentationRegistry.getArguments().getString("expectedDirection")
            if (expectedDirection == "rtl") {
                activity.onActivity {
                    assertEquals(View.LAYOUT_DIRECTION_RTL, it.resources.configuration.layoutDirection)
                }
            }
            openCapture()
            compose.onNode(field).assertIsFocused()
            awaitKeyboard()
            compose.onNode(field).performTextInput("F-02 Layout")
            compose.onNodeWithText("Capture it").assertIsDisplayed().assertIsEnabled()
            compose.onNodeWithContentDescription("Close Quick Capture").assertIsDisplayed().performClick()
            compose.onNode(sheet).assertDoesNotExist()
            assertTrue(runBlocking { dao.observePendingUnscheduledTasks().first().isEmpty() })
        }
    }

    private fun launch(): ActivityScenario<MainActivity> {
        context.getSharedPreferences("tsk_r_prefs", 0).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
        return ActivityScenario.launch(MainActivity::class.java)
    }

    private fun openMenu() {
        await(hasContentDescription("Create"))
        clickDescription("Create")
    }

    private fun openCapture() {
        openMenu()
        click("Quick Capture")
        await(field)
    }

    private fun create(title: String) {
        openCapture()
        compose.onNode(field).performTextInput(title)
        click("Capture it")
    }

    private fun openUnscheduled(count: Int) {
        val filter = "Unscheduled ($count)"
        if (compose.onAllNodesWithTag("task-library-filter").fetchSemanticsNodes().isEmpty()) clickDescription("Tasks")
        if (compose.onAllNodesWithText(filter).fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithTag("task-library-filter").performClick()
            click(filter)
        }
    }

    private fun details(title: String) {
        await(hasText(title))
        compose.onNodeWithText(title).performSemanticsAction(SemanticsActions.OnClick)
        await(hasText("Task Details"))
    }

    private fun awaitPending(title: String): com.brixavier.tskr.data.PendingUnscheduledTask {
        compose.waitUntil(8_000) {
            runBlocking { dao.observePendingUnscheduledTasks().first().any { it.title == title } }
        }
        return runBlocking { dao.observePendingUnscheduledTasks().first().single { it.title == title } }
            .also { taskIds.add(it.taskId) }
    }

    private fun click(text: String) {
        await(hasText(text) and hasClickAction())
        compose.onNode(hasText(text) and hasClickAction()).performClick()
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

    private fun awaitKeyboard() = compose.waitUntil(8_000) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val descriptor = automation.executeShellCommand("dumpsys input_method")
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().useLines { lines ->
            lines.any { it.trim() == "mInputShown=true" }
        }
    }

    private fun captureScreen(name: String) {
        compose.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.waitForIdle(300, 3_000)
        val screenshot = checkNotNull(automation.takeScreenshot())
        try {
            File(context.getExternalFilesDir(null), "f02-$name.png").outputStream().use {
                screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        } finally {
            screenshot.recycle()
        }
    }
}
