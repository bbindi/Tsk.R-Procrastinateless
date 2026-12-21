package com.brixavier.tskr.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.ACTION_QUICK_CAPTURE
import com.brixavier.tskr.ACTION_WIDGET_HANDOFF
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.restoreCaptureText
import com.brixavier.tskr.storeCaptureText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class ExternalCaptureUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dao = ReminderDatabase.getDatabase(context).reminderDao()
    private val field = hasSetTextAction() and hasText("What do you need to do?")
    private val title = "F-05 Réunion مهمة"

    @After fun cleanup() = runBlocking {
        dao.getAllRemindersFlow().first().filter { it.title == title }.forEach { dao.deleteTemplateTransaction(it.id) }
    }

    @Test fun sharedDraftSurvivesRecreationAndRepeatedRequestsRequireConfirmation() {
        onboardingSeen()
        val shared = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, title)
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            send(activity, shared)
            await(field and hasText(title))
            assertTrue(savedTasks().isEmpty())
            activity.recreate()
            await(field and hasText(title))

            val empty = Intent(context, MainActivity::class.java).setAction(ACTION_QUICK_CAPTURE)
            send(activity, empty)
            send(activity, shared)
            await(field and hasText(title))
            compose.onNodeWithText("Keep your current draft?").assertDoesNotExist()
            assertTrue(savedTasks().isEmpty())

            val different = Intent(shared).putExtra(Intent.EXTRA_TEXT, "F-05 Replacement")
            send(activity, different)
            await(hasText("Keep your current draft?"))
            compose.onNodeWithText("Keep current draft").performClick()
            await(field and hasText(title))
            compose.onNodeWithText("Capture it").performClick()
            compose.waitUntil(10_000) { savedTasks().size == 1 }
            val task = savedTasks().single()
            val occurrence = runBlocking { dao.getOccurrencesForTemplate(task.id).single() }
            assertNull(occurrence.date)
            assertNull(occurrence.time)
            assertFalse(occurrence.notifyDueNow || occurrence.notify24Hours || occurrence.notify7Days)
        }
    }

    @Test fun actualSharesheetPrefillsAndCancelCreatesNothing() {
        onboardingSeen()
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            activity.onActivity {
                val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, title)
                it.startActivity(Intent.createChooser(share, null))
            }
            compose.waitUntil(12_000) {
                val root = automation.rootInActiveWindow ?: return@waitUntil false
                val target = root.findAccessibilityNodeInfosByText("Tsk.R")
                    .firstOrNull { it.text?.toString() == "Tsk.R" } ?: return@waitUntil false
                var node: android.view.accessibility.AccessibilityNodeInfo? = target
                while (node != null && !node.isClickable) node = node.parent
                node?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK) == true
            }
            await(field and hasText(title))
            compose.onNodeWithContentDescription("Close Quick Capture").performClick()
            assertTrue(savedTasks().isEmpty())
        }
    }

    @Test fun unsupportedAndForgedRequestsLeaveTheCurrentDraftUntouched() {
        onboardingSeen()
        val capture = Intent(context, MainActivity::class.java).setAction(ACTION_QUICK_CAPTURE)
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            send(activity, capture)
            await(field)
            compose.onNode(field).performTextInput("Existing draft")
            val invalid = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "F-05 other")
                .also { it.clipData = ClipData.newRawUri("attachment", android.net.Uri.parse("content://invalid/item")) }
            send(activity, invalid)
            val forged = Intent(context, MainActivity::class.java).setAction(ACTION_WIDGET_HANDOFF)
                .putExtra("captureHandoff", "fake")
                .putExtra(MainActivity.EXTRA_OPEN_REMINDER_ID, "target")
            send(activity, forged)
            await(field and hasText("Existing draft"))
            compose.onNodeWithText("Keep your current draft?").assertDoesNotExist()
            assertTrue(savedTasks().isEmpty())
        }
    }

    @Test fun oversizedDraftStateRoundTripsWithoutBinderSizedText() {
        val expected = ("F-05 R\u00e9union \u0645\u0647\u0645\u0629 ").repeat(3_000)
        val state = Bundle()
        storeCaptureText(context, state, "title", expected)
        assertNull(state.getString("capture.saved.title"))
        assertEquals(expected, restoreCaptureText(context, state, "title"))
        assertNull(restoreCaptureText(context, state, "title"))
    }

    private fun send(activity: ActivityScenario<MainActivity>, request: Intent) {
        activity.onActivity {
            it.startActivity(request.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
    }

    private fun savedTasks() = runBlocking { dao.getAllRemindersFlow().first().filter { it.title == title } }

    private fun onboardingSeen() {
        context.getSharedPreferences("tsk_r_prefs", 0).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
    }

    private fun await(matcher: SemanticsMatcher) = compose.waitUntil(12_000) {
        try {
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        } catch (error: IllegalStateException) {
            if (!error.message.orEmpty().startsWith("No compose hierarchies")) throw error
            false
        }
    }
}
