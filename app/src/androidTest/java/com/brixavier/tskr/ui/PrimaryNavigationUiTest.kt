package com.brixavier.tskr.ui

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class PrimaryNavigationUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun destinationsShareOneSelectedTabAndInsightsSurvivesRecreation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            assertDestination("Home", "Needs your attention")
            for ((tab, title) in listOf("Tasks" to "Task Library", "Plans" to "Your Plans",
                "Calendar" to "Your Schedule", "Insights" to "Recorded completions")) {
                compose.onNodeWithContentDescription(tab).performClick()
                assertDestination(tab, title)
            }
            activity.recreate()
            assertDestination("Insights", "Recorded completions")
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            compose.waitUntil(timeoutMillis = 10_000) {
                automation.rootInActiveWindow?.announcesSelectedTab("Insights") == true
            }
            compose.onNodeWithContentDescription("Back to Home").assertDoesNotExist()
            activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            assertDestination("Home", "Needs your attention")
            compose.onNodeWithText("Personal Insights").performClick()
            assertDestination("Insights", "Recorded completions")
            compose.onNodeWithContentDescription("Back to Home").performClick()
            assertDestination("Home", "Needs your attention")
            compose.onNodeWithContentDescription("Insights").performClick()
            compose.onNodeWithContentDescription("Insights").performClick()
            compose.onNodeWithContentDescription("Back to Home").assertDoesNotExist()
            activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            assertDestination("Home", "Needs your attention")
        }
    }

    private fun AccessibilityNodeInfo.announcesSelectedTab(label: String): Boolean {
        if (contentDescription?.toString() == label) {
            // Android may expose Compose's tab label as a child of its selected tab node.
            return isSelected || stateDescription?.toString() == "Selected" ||
                parent?.let { it.isSelected || it.stateDescription?.toString() == "Selected" } == true
        }
        return (0 until childCount).any { getChild(it)?.announcesSelectedTab(label) == true }
    }

    private fun assertDestination(tab: String, title: String) {
        compose.waitUntilAtLeastOneExists(hasText(title), 20_000)
        val tabs = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        compose.onAllNodes(tabs and isSelected()).assertCountEquals(1)
        compose.onNode(tabs and hasContentDescription(tab)).assertIsSelected()
        compose.onNodeWithContentDescription("Create").assertHasClickAction()
    }
}
