package com.brixavier.tskr.ui

import android.content.Context
import android.graphics.Bitmap

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.bloc.PeriodSelection
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.*
import com.brixavier.tskr.scheduler.AlarmPurpose
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalTime


@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class PlanWorkPeriodsIntegrationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val dao = db.reminderDao()
    private val editor = TaskEditor(db)
    private val today = LocalDate.now()
    private val plan = Plan(name = "D-01 Build My Bed", color = PlanColor.TEAL.name,
        colorSource = ColorSource.MANUAL.name)
    private val alternate = Plan(name = "D-01 Alternate")
    private val tasks = mutableListOf<Reminder>()
    private val occurrences = mutableListOf<String>()
    private val disabled = WorkPeriodReminderConfig(endEnabled = false)

    @After fun removeFixtures() = runBlocking {
        occurrences.forEach { id -> dao.getOccurrenceById(id)?.let { dao.deleteOccurrence(it) } }
        tasks.forEach { dao.deleteTemplateTransaction(it.id) }
        dao.getUpcomingReminders().filter { it.title == "D-01 Created inside Plan" }
            .forEach { dao.deleteTemplateTransaction(it.id) }
        dao.deletePlanTransaction(plan.id)
        dao.deletePlanTransaction(alternate.id)
    }

    @Test fun productionPlanShowsMixedTasksAndKeepsPeriodOwnershipAcrossActions() {
        val active = WorkPeriod.DateOnly(today.minusDays(1), today.plusDays(3))

        val overdue = WorkPeriod.DateOnly(today.minusDays(7), today.minusDays(2))
        val (occurrence, session) = runBlocking {
            dao.insertPlan(alternate)
            dao.insertPlan(plan)
            add("D-01 Ordinary")
            val completed = add("D-01 Completed", WorkPeriod.DateOnly(today.minusDays(3), today.minusDays(1)))
            dao.completeOccurrenceTransaction(completed)
            add("D-01 Upcoming", WorkPeriod.Timed(today.plusDays(2).atTime(12, 0), today.plusDays(2).atTime(18, 0)))
            add("D-01 Overdue", overdue, "Exact overdue occurrence")
            val id = add("D-01 Active", active, "Exact active occurrence", WorkPeriodReminderConfig(endTime = LocalTime.NOON))
            val started = dao.startActivitySession(id, 25 * 60_000L, ActivitySessionTime.now(context))
                as StartActivitySessionResult.Started
            id to started.session
        }
        context.getSharedPreferences("tsk_r_prefs", 0).edit()
            .putBoolean("isFirstRun", false).putBoolean("v2_whats_new_seen", true).apply()
        ActivityScenario.launch(MainActivity::class.java).use {
            openPlan()
            await(hasText("1 of 5 completed"))
            listOf("D-01 Ordinary", "D-01 Completed", "D-01 Upcoming", "D-01 Active", "D-01 Overdue").forEach {
                compose.onNodeWithText(it).assertExists()
            }
            listOf("Completed", "Upcoming", "In progress", "Overdue").forEach {
                compose.onNodeWithText("Work Period · $it").assertExists()
            }
            compose.onNodeWithText("Connected Tasks").performScrollTo()
            capture("before")

            openTask("D-01 Overdue")
            compose.onNodeWithText("Exact overdue occurrence").performScrollTo().assertIsDisplayed()
            back()
            clickDescription("Complete D-01 Overdue")
            await(hasText("2 of 5 completed"))

            openTask("D-01 Active")
            val alarm = runBlocking { checkNotNull(db.alarmDao().state(AlarmPurpose.WORK_PERIOD_END.name, occurrence)) }
            choosePlan("Change Plan", alternate.name)
            awaitPlanMembership(occurrence, alternate.id)
            choosePlan("Change Plan", "No Plan")
            awaitPlanMembership(occurrence, null)
            choosePlan("Assign to Plan", plan.name)
            awaitPlanMembership(occurrence, plan.id)
            runBlocking {
                assertEquals(active, db.workPeriodDao().get(occurrence))
                assertEquals(session, dao.getActiveSession())
                assertEquals(alarm, db.alarmDao().state(AlarmPurpose.WORK_PERIOD_END.name, occurrence))
            }

            back()
            await(hasText("2 of 5 completed"))
            clickDescription("Complete D-01 Active")
            await(hasText("3 of 5 completed"))
            assertEquals(active, runBlocking { db.workPeriodDao().get(occurrence) })
            assertNull(runBlocking { dao.getActiveSession() })
            compose.onNodeWithText("Connected Tasks").performScrollTo()
            capture("after")

            compose.onNodeWithText("Add Connected Task").performScrollTo().performClick()
            compose.onNode(hasSetTextAction() and hasText("What needs to be done?"))
                .performTextReplacement("D-01 Created inside Plan")
            compose.onNode(hasText("Work Period") and hasClickAction()).performScrollTo().performClick()
            clickDescription("End reminder")
            compose.onNodeWithText("Schedule").performClick()
            await(hasText("3 of 6 completed"))
            val saved = runBlocking { dao.getUpcomingReminders().single { it.title == "D-01 Created inside Plan" } }
            assertEquals(plan.id, saved.planId)
            val created = runBlocking { dao.getOccurrencesForTemplate(saved.id).single() }
            assertEquals(plan.id, created.planId)
            assertNotNull(runBlocking { db.workPeriodDao().get(created.id) })
        }
    }

    @Test fun productionRangeEditReturnsToPlanAndUpdatesCalendar() {
        val oldRange = WorkPeriod.DateOnly(today.minusDays(1), today.plusDays(3))
        val newEnd = today.plusDays(5)
        val newRange = oldRange.copy(endInclusive = newEnd)
        val id = runBlocking {
            dao.insertPlan(plan)
            add("D-01 Edit range", oldRange)
        }
        context.getSharedPreferences("tsk_r_prefs", 0).edit()
            .putBoolean("isFirstRun", false).putBoolean("v2_whats_new_seen", true).apply()
        ActivityScenario.launch(MainActivity::class.java).use {
            openPlan()
            openTask("D-01 Edit range")
            compose.onNodeWithContentDescription("Edit Work Period").performClick()
            await(hasText("Save Changes"))
            compose.onNodeWithContentDescription("End date,", substring = true).performScrollTo()
                .performSemanticsAction(SemanticsActions.OnClick)
            chooseDateInPicker(newEnd)
            compose.onNodeWithText("Save Changes").performSemanticsAction(SemanticsActions.OnClick)
            await(hasText("Connected Tasks"))
            compose.onNodeWithText(compactPlanPeriodLabel(newRange, context.resources.configuration.locales[0])).assertExists()
            assertEquals(newRange, runBlocking { db.workPeriodDao().get(id) })
            assertEquals(plan.id, runBlocking { dao.getOccurrenceById(id)?.planId })
            back()
            compose.onNodeWithContentDescription("Calendar").performClick()
            await(hasText("Your Schedule"))
            await(hasContentDescription("D-01 Edit range, Work Period, ${workPeriodLabel(newRange)}, In progress"))
        }
    }

    private suspend fun add(title: String, period: WorkPeriod? = null, notes: String = "",
                            config: WorkPeriodReminderConfig = disabled): String {
        val task = Reminder(title = title, date = today.toString(), time = "11:00", planId = plan.id,
            notes = notes, notifyDueNow = false)
        tasks.add(task)
        assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(task, null, false,
            period?.let { PeriodSelection(it, config) })))
        return dao.getOccurrencesForTemplate(task.id).single().id.also(occurrences::add)
    }

    private fun choosePlan(action: String, destination: String) {
        compose.onNodeWithText(action).performScrollTo().performClick()
        compose.onNode(hasText(destination) and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("Save Plan").performClick()
    }

    private fun awaitPlanMembership(id: String, planId: String?) = compose.waitUntil(8_000) {
        runBlocking { dao.getOccurrenceById(id)?.planId == planId }
    }

    private fun openPlan() {
        await(hasContentDescription("Plans"))
        compose.onNodeWithContentDescription("Plans").performClick()
        compose.onNodeWithText(plan.name).performScrollTo().performClick()
        await(hasText("Connected Tasks"))
    }

    private fun openTask(title: String) {
        compose.onNodeWithText(title).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        await(hasText("Task Details"))
    }

    private fun back() = compose.onNodeWithContentDescription("Back").performClick()
    private fun clickDescription(label: String) = compose.onNodeWithContentDescription(label).performScrollTo().performClick()
    private fun await(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, 12_000)

    // The emulator date dialog is a native window over the Compose task sheet.
    private fun chooseDateInPicker(date: LocalDate) {
        compose.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val screenshot = checkNotNull(automation.takeScreenshot())
        fun tap(x: Int, y: Int) {
            val screenX = x * screenshot.width / 1080
            val screenY = y * screenshot.height / 2280
            val descriptor = automation.executeShellCommand("input tap $screenX $screenY")
            android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
        }
        val cell = date.withDayOfMonth(1).dayOfWeek.value % 7 + date.dayOfMonth - 1
        tap(144 + (cell % 7) * 132, 1040 + (cell / 7) * 132)
        tap(938, 1833)
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(context.getExternalFilesDir(null), "d01-$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
