package com.brixavier.tskr.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.SchedulingMode
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.ui.theme.ReminderAppTheme
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalTestApi::class)
class WorkPeriodEditorUiTest {
    @get:Rule val compose = createComposeRule()
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),
        ReminderDatabase::class.java).addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
    private val editor = TaskEditor(db)
    private var shown by mutableStateOf(true)

    @After fun close() = db.close()

    @Test fun ordinaryDraftKeepsDefaultModeAndSavesNormally() {
        editorContent()
        title("C-05 ordinary")
        compose.onNodeWithText("Single date").performScrollTo().assertIsSelected()
        compose.onNodeWithText("Schedule").performClick()
        compose.waitUntil(10_000) { !shown }
        val task = runBlocking { db.reminderDao().getUpcomingReminders().single() }
        val occurrence = runBlocking { db.reminderDao().getOccurrencesForTemplate(task.id).single() }
        assertEquals(SchedulingMode.POINT_IN_TIME, runBlocking { editor.target(occurrence.id)?.schedule?.mode })
    }

    @Test fun singleDayDraftRequiresExplicitReminderTimeAndSurvivesRestoration() {
        val restoration = StateRestorationTester(compose)
        editorContent(restoration = restoration)
        title("C-05 single day")
        choosePeriod()
        compose.onNodeWithText("Choose a time for the end reminder.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Schedule").assertIsNotEnabled()
        toggle("End reminder")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNode(hasText("Work Period") and hasClickAction()).performScrollTo().assertIsSelected()
        compose.onNodeWithText("No reminders. The Work Period still applies.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Schedule").performClick()
        compose.waitUntil(10_000) { !shown }
        val task = runBlocking { db.reminderDao().getUpcomingReminders().single() }
        assertEquals("C-05 single day", task.title)
        runBlocking {
            val id = db.reminderDao().getOccurrencesForTemplate(task.id).single().id
            val schedule = checkNotNull(db.workPeriodDao().schedule(id))
            assertEquals(WorkPeriod.DateOnly(LocalDate.now(), LocalDate.now()), schedule.period)
            assertTrue(schedule.reminders.isEmpty())
        }
    }

    @Test fun conversionCancellationKeepsPointScheduleAndConfirmedSaveKeepsExactId() {
        val task = Reminder(title = "C-05 conversion", date = LocalDate.now().plusDays(1).toString(), time = "12:00")
        val occurrence = runBlocking {
            assertEquals(WorkPeriodResult.Success, editor.save(com.brixavier.tskr.bloc.TaskEditorSave(task, null, false, null)))
            db.reminderDao().getOccurrencesForTemplate(task.id).single()
        }
        editorContent(task, occurrence.id)
        choosePeriod()
        toggle("End reminder")
        compose.onNodeWithText("Save Changes").performClick()
        compose.onAllNodesWithText("Convert to Work Period").assertCountEquals(2)
        compose.onNodeWithText("Keep editing").performClick()
        assertNull(runBlocking { db.workPeriodDao().get(occurrence.id) })
        compose.onNodeWithText("Save Changes").performClick()
        compose.onNode(hasText("Convert to Work Period") and hasClickAction()).performClick()
        compose.waitUntil(10_000) { !shown }
        assertNotNull(runBlocking { db.workPeriodDao().get(occurrence.id) })
        assertEquals(occurrence.id, runBlocking { db.reminderDao().getOccurrencesForTemplate(task.id).single().id })
    }

    @Test fun timedDraftUsesExplicitBoundaryTimes() {
        editorContent()
        title("C-05 timed")
        choosePeriod()
        compose.onNodeWithText("Date & time").performScrollTo().performClick()
        compose.onNodeWithText("Choose a start and end time.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Start time ·", substring = true).performScrollTo().performClick()
        selectTime("12")
        compose.onNodeWithText("End time ·", substring = true).performScrollTo().performClick()
        selectTime("14")
        toggle("Start reminder")
        compose.onNodeWithText("Schedule").performClick()
        compose.waitUntil(10_000) { !shown }
        runBlocking {
            val saved = db.reminderDao().getUpcomingReminders().single()
            val item = db.reminderDao().getOccurrencesForTemplate(saved.id).single()
            val schedule = checkNotNull(editor.target(item.id)).schedule
            assertTrue(schedule.period is WorkPeriod.Timed)
            assertEquals(java.time.LocalTime.of(14, 0), (schedule.period as WorkPeriod.Timed).endExclusive.toLocalTime())
            assertEquals(2, schedule.reminders.size)
        }
    }

    private fun selectTime(hour: String) {
        val dialogField = hasSetTextAction() and hasAnyAncestor(isDialog() and hasAnyDescendant(hasText("Use clock")))
        compose.onAllNodes(dialogField)[0].performTextReplacement(hour)
        compose.onNode(hasText("OK") and hasAnyAncestor(isDialog())).performClick()
    }

    private fun editorContent(task: Reminder? = null, id: String? = null, restoration: StateRestorationTester? = null) {
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            ReminderAppTheme {
                if (shown) AddReminderBottomSheet(reminderToEdit = task, sheetState = rememberModalBottomSheetState(
                    skipPartiallyExpanded = true), onDismiss = { shown = false }, editorOccurrenceId = id,
                    loadEditorTarget = editor::target, onSave = editor::save, deliveryLimited = false)
            }
        }
        if (restoration == null) compose.setContent(content) else restoration.setContent(content)
    }

    private fun title(text: String) {
        compose.onNode(hasSetTextAction() and hasText("What needs to be done?")).performTextReplacement(text)
    }

    private fun choosePeriod() {
        compose.waitUntil(8_000) {
            compose.onAllNodes(hasText("Work Period") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("Work Period") and hasClickAction()).performScrollTo().performClick()
    }

    private fun toggle(label: String) {
        compose.onNodeWithContentDescription(label).performScrollTo().performClick()
    }

}
