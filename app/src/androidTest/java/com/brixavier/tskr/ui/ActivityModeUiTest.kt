package com.brixavier.tskr.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.bloc.ActivityLifecycle
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ActivitySessionToken
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.ReminderUiItem
import com.brixavier.tskr.ui.theme.ReminderAppTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivityModeUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun startsUntimedThenRequiresExplicitSwitchAndResolvesCheckIn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java).build()
        val dao = db.reminderDao()
        val first = ReminderOccurrence(id = "b04-first", title = "First task", date = "2037-01-01", time = "12:00")
        val second = first.copy(id = "b04-second", title = "Second task")
        runBlocking { dao.insertOccurrences(listOf(first, second)) }
        val clock = java.util.concurrent.atomic.AtomicReference(ActivitySessionTime.now(context))
        val lifecycle = ActivityLifecycle(dao, clock::get) { _, _ -> }
        var task by mutableStateOf(first.asUiItem())

        try {
            compose.setContent {
                val active by lifecycle.activeSession.collectAsStateWithLifecycle(initialValue = null)
                ReminderAppTheme {
                    ActivityModeControls(lifecycle, active, if (active?.occurrenceId == first.id) first.title else second.title, task)
                }
            }
            tap("Start Task")
            compose.onNodeWithText("No timer").performScrollTo().performClick()
            waitFor("Complete task")
            assertEquals(first.id, runBlocking { dao.getActiveSession()?.occurrenceId })
            assertEquals(null, runBlocking { dao.getActiveSession()?.checkDeadlineEpochMs })
            val beforeClose = runBlocking { dao.getActiveSession() }
            compose.onNodeWithText("Set timer").performScrollTo().performClick()
            waitFor("Use custom")
            tap("Cancel")
            assertEquals(beforeClose, runBlocking { dao.getActiveSession() })
            compose.onNodeWithContentDescription("Close activity dialog").performScrollTo().performClick()
            assertEquals(beforeClose, runBlocking { dao.getActiveSession() })
            compose.runOnIdle { task = second.asUiItem() }

            tap("Start Task")
            tap("5 min")
            waitFor("Switch tasks?")
            assertEquals(first.id, runBlocking { dao.getActiveSession()?.occurrenceId })
            tap("Cancel")
            assertEquals(first.id, runBlocking { dao.getActiveSession()?.occurrenceId })

            tap("Start Task")
            tap("5 min")
            waitFor("Switch tasks?")
            tap("Switch tasks")
            waitFor("Complete task")
            val timed = checkNotNull(runBlocking { dao.getActiveSession() })
            assertEquals(second.id, timed.occurrenceId)
            assertEquals(300_000L, timed.estimatedDurationMs)
            assertTrue(runBlocking { dao.getOccurrenceById(first.id)!!.isPending() })

            clock.updateAndGet { it.copy(epochMs = it.epochMs + 300_000L, elapsedRealtimeMs = it.elapsedRealtimeMs + 300_000L) }
            runBlocking { lifecycle.handleCheckDue(ActivitySessionToken(timed.id, timed.revision)).getOrThrow() }
            waitFor("Have you finished this task?")
            assertTrue(runBlocking { dao.getOccurrenceById(second.id)!!.isPending() })
            compose.onNodeWithText("Continue").performScrollTo().performClick()
            compose.waitUntil(5_000) { runBlocking { dao.getActiveSession()?.checkDeadlineEpochMs == null } }
            compose.onNodeWithText("Stop activity").performScrollTo().performClick()
            compose.waitUntil(5_000) { runBlocking { dao.getActiveSession() == null } }
            assertTrue(runBlocking { dao.getOccurrenceById(second.id)!!.isPending() })
        } finally {
            db.close()
        }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).assertIsEnabled().performClick()

    private fun waitFor(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun ReminderOccurrence.asUiItem() =
        ReminderUiItem(id, templateId, title, date, time, priority, "", subTasksRaw, "", status, completedAtMs)
}
