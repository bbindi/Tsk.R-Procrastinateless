package com.brixavier.tskr.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.view.View
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class QuickScheduleUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val dao = db.reminderDao()
    private val tasks = mutableSetOf<String>()
    private val plan = Plan(name = "F-04 Plan")
    private val field = hasSetTextAction() and hasText("What do you need to do?")
    private val ordinary = listOf(AlarmPurpose.DUE, AlarmPurpose.ADVANCE_DAY, AlarmPurpose.ADVANCE_WEEK, AlarmPurpose.SNOOZE)

    @After fun cleanup() = runBlocking {
        tasks.forEach { dao.deleteTemplateTransaction(it) }
        dao.deletePlanTransaction(plan.id)
    }

    @Test fun productionSchedulingPreservesIdentityUpdatesHomeAndRegistersOnlyChosenAlert() {
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        runBlocking { dao.insertPlan(plan) }
        launch().use { activity ->
            openCapture("F-04 Do tomorrow")
            click("Capture it")
            val original = awaitTask("F-04 Do tomorrow")
            val before = runBlocking { dao.getOccurrencesForTemplate(original.id).single() }
            val checklist = "[x] Keep progress"
            runBlocking {
                dao.assignTaskToPlanTransaction(original.id, plan.id)
                dao.updateOccurrenceChecklist(before.id, checklist)
            }
            assertNull(before.date)
            assertTrue(ordinary.all { pending(before.id, it) == null })

            await(hasTestTag("home-dashboard"))
            compose.onNodeWithTag("home-dashboard").performScrollToNode(hasText(original.title))
            click(original.title)
            await(hasText("Task Details"))
            click("Schedule task", scroll = true)
            clickOption("Decide later")
            click("Done", dialog = true)
            assertNull(runBlocking { dao.getOccurrenceById(before.id)?.date })

            click("Schedule task", scroll = true)
            clickOption("Tomorrow")
            compose.onNode(hasText("Tomorrow") and hasClickAction()).assertIsSelected()
            compose.onNode(hasText("Schedule task") and hasClickAction() and hasAnyAncestor(isDialog())).assertIsNotEnabled()
            click("Choose time", scroll = true, dialog = true)
            click("OK", dialog = true)
            compose.onNode(hasText("Remind me when it is due") and isToggleable()).assertIsOff()
            capture("existing")
            activity.recreate()
            await(hasText("Tomorrow") and hasClickAction())
            compose.onNode(hasText("Tomorrow") and hasClickAction()).assertIsSelected()
            click("Schedule task", dialog = true)
            compose.waitUntil(10_000) { runBlocking { dao.getOccurrenceById(before.id)?.date != null } }
            val scheduled = runBlocking { dao.getOccurrencesForTemplate(original.id).single() }
            assertEquals(before.id, scheduled.id)
            assertEquals(tomorrow.toString(), scheduled.date)
            assertEquals(plan.id, scheduled.planId)
            assertEquals(checklist, scheduled.subTasksRaw)
            assertEquals(original.createdAtMs, runBlocking { dao.getReminderById(original.id)?.createdAtMs })
            assertTrue(scheduled.isPending())
            assertEquals(0, runBlocking { dao.getConnectedTaskProgress(plan.id).completedTasks })
            assertFalse(scheduled.notifyDueNow || scheduled.notify7Days || scheduled.notify24Hours)
            assertTrue(ordinary.all { pending(before.id, it) == null })
            clickDescription("Back")
            await(hasTestTag("home-dashboard"))
            compose.onNodeWithTag("home-dashboard").performScrollToNode(hasText("At a Glance"))
            compose.onNodeWithText("Loose Ends").assertDoesNotExist()
            clickDescription("Calendar")
            await(hasText("Your Schedule"))
            click("Day")
            click("Today")
            clickDescription("Next")
            await(hasText(tomorrow.format(DateTimeFormatter.ofPattern("EEEE, MMM dd, yyyy", Locale.US))))
            await(hasText(original.title))
            capture("calendar")

            clickDescription("Home")
            openCapture("F-04 With an alert")
            click("Scheduling options", scroll = true)
            clickOption("Today")
            click("Choose time", scroll = true, dialog = true)
            click("OK", dialog = true)
            compose.onNode(hasText("Remind me when it is due") and isToggleable())
                .performScrollTo().assertIsOff().performClick().assertIsOn()
            capture("capture")
            click("Schedule commitment", dialog = true)
            val alerted = awaitTask("F-04 With an alert")
            val alarmOwner = runBlocking { dao.getOccurrencesForTemplate(alerted.id).single() }
            assertEquals(today.toString(), alarmOwner.date)
            compose.waitUntil(10_000) { pending(alarmOwner.id, AlarmPurpose.DUE) != null }
            assertTrue(alarmOwner.notifyDueNow)
            assertTrue(ordinary.filter { it != AlarmPurpose.DUE }.all { pending(alarmOwner.id, it) == null })

            openCapture("F-04 Canceled")
            click("Scheduling options", scroll = true)
            clickOption("This weekend")
            compose.onNode(hasText("This weekend") and hasClickAction()).assertIsSelected()
            click("Cancel", dialog = true)
            await(field and hasText("F-04 Canceled"))
            clickDescription("Close Quick Capture")
            assertTrue(runBlocking { dao.getAllRemindersFlow().first().none { it.title == "F-04 Canceled" } })

            openCapture("F-04 Later")
            click("Scheduling options", scroll = true)
            clickOption("Decide later")
            click("Capture without scheduling", dialog = true)
            val later = awaitTask("F-04 Later")
            val unscheduled = runBlocking { dao.getOccurrencesForTemplate(later.id).single() }
            assertNull(unscheduled.date)
            assertNull(unscheduled.time)
            assertTrue(ordinary.all { pending(unscheduled.id, it) == null })
        }
    }

    @Test fun compactDarkRtlKeepsKeyboardAndSchedulingControlsReachable() {
        launch().use { activity ->
            activity.onActivity {
                val config = it.resources.configuration
                assertEquals(View.LAYOUT_DIRECTION_RTL, config.layoutDirection)
                assertEquals(Configuration.UI_MODE_NIGHT_YES, config.uiMode and Configuration.UI_MODE_NIGHT_MASK)
                assertEquals(1.3f, config.fontScale, 0.01f)
            }
            openCapture("F-04 Compact")
            compose.onNode(field).assertIsFocused()
            compose.waitUntil(8_000) {
                val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
                ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("dumpsys input_method"))
                    .bufferedReader().useLines { lines -> lines.any { it.trim() == "mInputShown=true" } }
            }
            compose.onNodeWithText("Capture it").assertIsDisplayed()
            click("Scheduling options", scroll = true)
            clickOption("This weekend")
            click("Choose time", scroll = true, dialog = true)
            click("OK", dialog = true)
            compose.onNode(hasText("Remind me when it is due") and isToggleable()).performScrollTo().assertIsDisplayed().assertIsOff()
            compose.onNode(hasText("Schedule commitment") and hasAnyAncestor(isDialog())).assertIsDisplayed().assertIsEnabled()
            click("Cancel", dialog = true)
            await(field and hasText("F-04 Compact"))
            clickDescription("Close Quick Capture")
            assertTrue(runBlocking { dao.getAllRemindersFlow().first().none { it.title == "F-04 Compact" } })
        }
    }

    private fun launch(): ActivityScenario<MainActivity> {
        context.getSharedPreferences("tsk_r_prefs", 0).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
        return ActivityScenario.launch(MainActivity::class.java)
    }

    private fun openCapture(title: String) {
        clickDescription("Create")
        click("Quick Capture")
        await(field)
        compose.onNode(field).performTextInput(title)
    }

    private fun awaitTask(title: String): Reminder {
        compose.waitUntil(10_000) { runBlocking { dao.getAllRemindersFlow().first().any { it.title == title } } }
        return runBlocking { dao.getAllRemindersFlow().first().single { it.title == title } }.also { tasks += it.id }
    }

    private fun click(text: String, scroll: Boolean = false, dialog: Boolean = false) {
        val target = hasText(text) and hasClickAction()
        val matcher = if (dialog) target and hasAnyAncestor(isDialog()) else target
        await(matcher)
        val node = compose.onNode(matcher)
        if (scroll) node.performScrollTo()
        node.performClick()
    }

    private fun clickOption(option: String) = click(option, scroll = true, dialog = true)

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

    private fun pending(id: String, purpose: AlarmPurpose): PendingIntent? =
        PendingIntent.getBroadcast(context, 0, Intent(context, AlarmReceiver::class.java).apply {
            action = "com.brixavier.tskr.DELIVER_ALARM_V1"
            data = AlarmIdentity("occurrence", id, purpose).uri()
        }, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)

    private fun capture(name: String) {
        compose.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.waitForIdle(250, 3_000)
        val image = checkNotNull(automation.takeScreenshot())
        try {
            File(context.getExternalFilesDir(null), "f04-$name.png").outputStream().use {
                image.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        } finally {
            image.recycle()
        }
    }
}
