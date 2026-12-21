package com.brixavier.tskr.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.View
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.bloc.FirstTaskSchedule
import com.brixavier.tskr.bloc.PeriodSelection
import com.brixavier.tskr.bloc.QuickCaptureRequest
import com.brixavier.tskr.bloc.QuickCaptureResult
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import java.io.File
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class PersonalInsightsUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = ReminderDatabase.getDatabase(context)
    private val dao = database.reminderDao()
    private val editor = TaskEditor(database)
    private val plan = Plan(id = "h03-plan", name = "Synthetic Plan")
    private val report get() = compose.onNodeWithTag("personal-insights")

    @After fun removeFixtures() = runBlocking {
        for (id in listOf("h03-completed", "h03-unknown", "h03-loose", "h03-point", "h03-timed", "h04-archived", "h04-current", "h04-loose")) {
            dao.getOccurrenceById("$id-occ")?.let { dao.deleteOccurrence(it) }
            dao.getOccurrencesForTemplate(id).forEach { dao.deleteOccurrence(it) }
            dao.deleteTemplateTransaction(id)
        }
        dao.deletePlanTransaction(plan.id)
    }

    @Test fun reportShowsCanonicalDataAndRetainsTheSelectedPeriod() {
        val lastMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
        runBlocking {
            insert("h03-completed", true, lastMonday.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
            insert("h03-unknown", true)
        }

        context.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            lateinit var number: NumberFormat
            lateinit var dialogOk: String
            activity.onActivity {
                val config = it.resources.configuration
                number = NumberFormat.getIntegerInstance(config.locales[0])
                dialogOk = it.getString(android.R.string.ok)
                if (InstrumentationRegistry.getArguments().getString("darkRtl") == "true") {
                    assertEquals(View.LAYOUT_DIRECTION_RTL, config.layoutDirection)
                    assertEquals(Configuration.UI_MODE_NIGHT_YES, config.uiMode and Configuration.UI_MODE_NIGHT_MASK)
                    val expectedScale = InstrumentationRegistry.getArguments().getString("fontScale")?.toFloat() ?: 1.3f
                    assertEquals(expectedScale, config.fontScale, 0.01f)
                }
            }
            await("Weekly Progress")
            compose.onNodeWithTag("home-dashboard").performScrollToNode(hasText("Personal Insights"))
            compose.onNodeWithText("Personal Insights").performClick()
            await("No dated completions recorded in this period.")
            await("These records can only tell part of the story.")
            compose.onNodeWithText("no date", substring = true).assertExists()
            val loose = "Loose Ends, incomplete unscheduled commitments: %s"
            assertMetric(loose.format(number.format(0)))

            report.performScrollToNode(hasText("This week"))
            val lastWeek = compose.onAllNodes(hasText("Last week")).fetchSemanticsNodes().isNotEmpty()
            if (!lastWeek) compose.onNodeWithText("This week").performClick()
            compose.onNodeWithText("Last week").performClick()
            await("Grouped by when each commitment was completed.")
            val personality = "Look at you, following through."
            report.performScrollToNode(hasText(personality))
            compose.onNodeWithText(personality).assertIsDisplayed()
            captureInsightsEvidence(context, "basic")
            activity.recreate()
            await("Grouped by when each commitment was completed.")
            await(personality)
            compose.onNodeWithText("Last week").assertIsDisplayed()

            compose.onNodeWithContentDescription("About Personal Insights").performClick()
            compose.onNodeWithText("Reporting time zone:", substring = true).assertExists()
            compose.onNodeWithText(dialogOk).performClick()

            runBlocking { insert("h03-loose") }
            assertMetric(loose.format(number.format(1)))
            assertMetric("Outstanding incomplete commitments: ${number.format(1)}")
            assertMetric("Scheduled outstanding commitments: ${number.format(0)}")
            assertMetric("Overdue within scheduled: ${number.format(0)}")

            compose.onNodeWithContentDescription("Back to Home").performClick()
            await("Weekly Progress")
        }
    }

    @Test fun visibleReportUpdatesAcrossCanonicalMutationsAndAWorkPeriodBoundary() {
        context.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
        ActivityScenario.launch(MainActivity::class.java).use {
            await("Weekly Progress")
            compose.onNodeWithTag("home-dashboard").performScrollToNode(hasText("Personal Insights"))
            compose.onNodeWithText("Personal Insights").performClick()
            await("No dated completions recorded in this period.")
            val captured = runBlocking {
                editor.capture(QuickCaptureRequest("Same synthetic title", "h03-loose")) as QuickCaptureResult.Created
            }
            assertMetric("Loose Ends, incomplete unscheduled commitments: 1")
            val tomorrow = LocalDate.now().plusDays(1)
            runBlocking {
                assertEquals(WorkPeriodResult.Success, editor.firstSchedule(
                    FirstTaskSchedule(captured.occurrenceId, tomorrow, LocalTime.NOON)
                ))
                checkNotNull(dao.rescheduleOccurrence(captured.occurrenceId, tomorrow.plusDays(1), LocalTime.NOON))
                dao.insertPlan(plan)
                dao.assignTaskToPlanTransaction(captured.taskId, plan.id)
            }
            assertMetric("Scheduled outstanding commitments: 1")
            assertMetric("Loose Ends, incomplete unscheduled commitments: 0")

            runBlocking {
                dao.createReminderWithOccurrence(
                    Reminder(id = "h03-point", title = "Ordinary synthetic task", date = tomorrow.toString(),
                        time = "10:00", notifyDueNow = false),
                    ReminderOccurrence(id = "h03-point-occ", templateId = "h03-point", title = "Ordinary synthetic task",
                        date = tomorrow.toString(), time = "10:00", notifyDueNow = false)
                )
            }
            assertMetric("Outstanding incomplete commitments: 2")
            val end = LocalDateTime.now().plusSeconds(12).withNano(0)
            runBlocking {
                val target = checkNotNull(editor.target("h03-point-occ"))
                assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(
                    target.template, target, editingExisting = true,
                    period = PeriodSelection(WorkPeriod.Timed(end.minusMinutes(1), end),
                        WorkPeriodReminderConfig(endEnabled = false)),
                    confirmConversion = true
                )))
            }
            assertMetric("Overdue within scheduled: 1")

            runBlocking { dao.completeOccurrenceTransaction(captured.occurrenceId) }
            assertMetric("Outstanding incomplete commitments: 1")
            report.performScrollToNode(hasText("Grouped by when each commitment was completed."))
            compose.onNodeWithText("Grouped by when each commitment was completed.").assertExists()
            runBlocking { dao.restoreOccurrenceTransaction(captured.occurrenceId) }
            assertMetric("Outstanding incomplete commitments: 2")
            runBlocking {
                dao.assignTaskToPlanTransaction(captured.taskId, null)
                dao.deleteTemplateTransaction(captured.taskId)
                dao.deleteTemplateTransaction("h03-point")
            }
            assertMetric("Outstanding incomplete commitments: 0")

            val due = LocalDateTime.now().withSecond(0).withNano(0)
            runBlocking {
                dao.createReminderWithOccurrence(
                    Reminder(id = "h03-timed", title = "Point due this minute", date = due.toLocalDate().toString(),
                        time = due.toLocalTime().toString(), notifyDueNow = false),
                    ReminderOccurrence(id = "h03-timed-occ", templateId = "h03-timed", title = "Point due this minute",
                        date = due.toLocalDate().toString(), time = due.toLocalTime().toString(), notifyDueNow = false)
                )
            }
            assertMetric("Scheduled outstanding commitments: 1")
            assertMetric("Overdue within scheduled: 1", timeout = 75_000)
        }
    }

    @Test fun advancedSharesTheReportAndTracksCanonicalUpdates() {
        context.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
        val advanced = compose.onNodeWithTag("advanced-insights")
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            lateinit var digits: NumberFormat
            activity.onActivity { digits = NumberFormat.getIntegerInstance(it.resources.configuration.locales[0]) }
            await("Weekly Progress")
            compose.onNodeWithTag("home-dashboard").performScrollToNode(hasText("Personal Insights"))
            compose.onNodeWithText("Personal Insights").performClick()
            await("Recorded completions")
            report.performScrollToNode(hasText("Advanced Insights"))
            compose.onNodeWithText("Advanced Insights").performClick()
            await("Recorded completion activity")
            compose.onNodeWithText("${digits.format(0)} recorded").assertIsDisplayed()
            await("Make room for what matters.")
            val limited = "There is not enough dated history to compare these periods."
            advanced.performScrollToNode(hasText(limited))
            compose.onNodeWithText(limited).assertIsDisplayed()
            captureInsightsEvidence(context, "advanced")

            val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            runBlocking {
                insert("h04-archived", true, monday.minusWeeks(2).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
                insert("h04-current")
                dao.completeOccurrenceTransaction("h04-current-occ", Instant.now().minusSeconds(2).toEpochMilli())
                insert("h04-loose")
            }
            await("${digits.format(1)} recorded")
            await("Each recorded completion is a small step worth noting.")
            advanced.performScrollToNode(hasContentDescription("Previous period: ${digits.format(0)}"))
            compose.onNodeWithContentDescription("Previous period: ${digits.format(0)}").assertIsDisplayed()
            advanced.performScrollToNode(hasContentDescription("Loose Ends, incomplete unscheduled commitments: ${digits.format(1)}"))
            compose.onNodeWithContentDescription("Loose Ends, incomplete unscheduled commitments: ${digits.format(1)}").assertIsDisplayed()

            runBlocking { dao.restoreOccurrenceTransaction("h04-current-occ") }
            advanced.performScrollToNode(hasText("Recorded completion activity"))
            await("${digits.format(0)} recorded")
            activity.recreate()
            await("Advanced Insights")
            compose.onNodeWithContentDescription("Back to Personal Insights").performClick()
            await("Recorded completions")
            assertMetric("Outstanding incomplete commitments: ${digits.format(2)}")
        }
    }

    private fun assertMetric(label: String, timeout: Long = 20_000) {
        report.performScrollToNode(hasText("Current commitments"))
        val matcher = hasContentDescription(label)
        compose.waitUntilAtLeastOneExists(matcher, timeoutMillis = timeout)
        compose.onNode(matcher).performScrollTo().assertIsDisplayed()
    }

    private fun await(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 15_000)
    }

    private suspend fun insert(id: String, completed: Boolean = false, timestamp: Long? = null) {
        dao.createReminderWithOccurrence(
            Reminder(id = id, title = "H-03 synthetic task", date = null, time = null, isActive = !completed, notifyDueNow = false),
            ReminderOccurrence(id = "$id-occ", templateId = id, title = "H-03 synthetic task", date = null, time = null,
                status = if (completed) ReminderOccurrence.STATUS_COMPLETED else ReminderOccurrence.STATUS_PENDING,
                completedAtMs = timestamp, notifyDueNow = false)
        )
    }
}

internal fun captureInsightsEvidence(context: Context, label: String) {
    if (InstrumentationRegistry.getArguments().getString("h06Evidence") != "true") return
    val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
    try {
        File(context.getExternalFilesDir(null), "h06-$label.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    } finally {
        bitmap.recycle()
    }
}
