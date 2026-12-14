package com.brixavier.tskr.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.View
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import com.brixavier.tskr.model.WorkPeriodResult
import java.io.File
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class WeeklyReviewUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val dao = db.reminderDao()
    private val editor = TaskEditor(db)
    private val ids = mutableSetOf<String>()
    private val review get() = compose.onNodeWithTag("weekly-review")

    @After fun removeFixtures() = runBlocking {
        for (id in ids) {
            dao.getOccurrencesForTemplate(id).forEach { dao.deleteOccurrence(it) }
            dao.deleteTemplateTransaction(id)
        }
    }

    @Test fun previousWeekAndCurrentCommitmentsRemainSeparateAndReactive() {
        val today = LocalDate.now()
        val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val lastMonday = thisMonday.minusWeeks(1)
        val zone = ZoneId.systemDefault()
        val args = InstrumentationRegistry.getArguments()
        val visual = args.getString("visual")
        lateinit var digits: NumberFormat
        context.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("isFirstRun", false).putBoolean("v2_whats_new_seen", true).commit()
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            activity.onActivity {
                val config = it.resources.configuration
                digits = NumberFormat.getIntegerInstance(config.locales[0])
                if (visual == "compact") {
                    assertEquals(View.LAYOUT_DIRECTION_RTL, config.layoutDirection)
                    assertEquals(1.6f, config.fontScale, 0.01f)
                    assertEquals(360.0, config.screenWidthDp.toDouble(), 3.0)
                }
                if (visual == "compact" || visual == "dark") {
                    assertEquals(Configuration.UI_MODE_NIGHT_YES, config.uiMode and Configuration.UI_MODE_NIGHT_MASK)
                }
            }
            awaitText("Weekly Progress")
            compose.onNodeWithTag("home-dashboard").performScrollToNode(hasText("Personal Insights"))
            compose.onNodeWithText("Personal Insights").performClick()
            val basic = compose.onNodeWithTag("personal-insights")
            awaitText("Recorded completions")
            basic.performScrollToNode(hasText("This week"))
            if (compose.onAllNodes(hasText("Last week")).fetchSemanticsNodes().isEmpty()) {
                compose.onNodeWithText("This week").performClick()
            }
            compose.onNodeWithText("Last week").performClick()
            awaitText("Recorded completions")

            basic.performScrollToNode(hasText("Weekly Review"))
            compose.onNodeWithText("Weekly Review").performClick()
            awaitCount(digits, 0)
            if (visual == "light") capture("empty")
            verifyVisible("You’re all caught up. No outstanding commitments.")

            val loose = runBlocking {
                val repeat = point("repeat", today.plusDays(1), recurring = true)
                completed(repeat, "monday", lastMonday, zone)
                completed(repeat, "wednesday", lastMonday.plusDays(2), zone)
                for ((suffix, day) in listOf("tuesday" to 1L, "friday" to 4L, "sunday" to 6L, "older" to -1L, "newer" to 7L)) {
                    val id = point(suffix, today.plusDays(2))
                    dao.completeOccurrenceTransaction("$id-pending", lastMonday.plusDays(day).atTime(11, 0)
                        .atZone(zone).toInstant().toEpochMilli())
                }
                val unknown = point("undated", today.plusDays(2))
                val unknownRow = checkNotNull(dao.getOccurrenceById("$unknown-pending"))
                dao.updateOccurrence(unknownRow.copy(status = ReminderOccurrence.STATUS_COMPLETED))
                checkNotNull(dao.getReminderById(unknown)).let { dao.update(it.copy(isActive = false)) }
                point("scheduled", today.plusDays(2))
                point("overdue", today.minusDays(1))
                val periodId = point("period", today.plusDays(3))
                val target = checkNotNull(editor.target("$periodId-pending"))
                assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(
                    target.template, target, editingExisting = true,
                    period = PeriodSelection(WorkPeriod.DateOnly(today, today.plusDays(2)),
                        WorkPeriodReminderConfig(endEnabled = false)),
                    confirmConversion = true
                )))
                captureTask("loose-one")
                captureTask("loose-two")
            }

            review.performScrollToNode(hasText("Your week in review"))
            awaitCount(digits, 5)
            if (visual != null) capture(visual)
            verifyVisible("${digits.format(6)} outstanding right now")
            verifyVisible("Already included in Scheduled.")
            val coverage = hasText("Based on available task records.", substring = true)
            review.performScrollToNode(coverage)
            compose.onNode(coverage).assertIsDisplayed()

            val before = runBlocking { dao.getAllRemindersFlow().first() }
            compose.onNodeWithContentDescription("Back to Personal Insights").performClick()
            awaitText("Recorded completions")
            basic.performScrollToNode(hasText("Last week"))
            compose.onNodeWithText("Last week").assertIsDisplayed()
            basic.performScrollToNode(hasText("Weekly Review"))
            compose.onNodeWithText("Weekly Review").performClick()
            awaitCount(digits, 5)
            assertEquals(before, runBlocking { dao.getAllRemindersFlow().first() })
            assertNull(runBlocking { db.alarmDao().state("occurrence", loose.occurrenceId) })

            runBlocking {
                assertEquals(WorkPeriodResult.Success, editor.firstSchedule(
                    FirstTaskSchedule(loose.occurrenceId, today.plusDays(2), LocalTime.NOON)
                ))
                dao.restoreOccurrenceTransaction("h05-friday-pending")
            }
            awaitCount(digits, 4)
            verifyVisible("${digits.format(7)} outstanding right now")
            activity.recreate()
            awaitText("Your week in review")
            activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            awaitText("Recorded completions")
        }
    }

    private fun awaitCount(digits: NumberFormat, count: Int) {
        compose.waitUntilAtLeastOneExists(hasContentDescription("${digits.format(count)} recorded completions"), 15_000)
    }

    private fun awaitText(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 15_000)
    }

    private fun verifyVisible(text: String) {
        review.performScrollToNode(hasText(text))
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private suspend fun point(suffix: String, date: LocalDate, recurring: Boolean = false): String {
        val id = "h05-$suffix"
        ids.add(id)
        dao.createReminderWithOccurrence(
            Reminder(id = id, title = "Synthetic weekly commitment", date = date.toString(), time = "09:00",
                recurrenceType = if (recurring) Reminder.RECURRENCE_DAILY else Reminder.RECURRENCE_NONE, notifyDueNow = false),
            ReminderOccurrence(id = "$id-pending", templateId = id, title = "Synthetic weekly commitment",
                date = date.toString(), time = "09:00", notifyDueNow = false)
        )
        return id
    }

    private suspend fun completed(template: String, label: String, day: LocalDate, zone: ZoneId) {
        dao.insertOccurrence(ReminderOccurrence(
            id = "$template-$label", templateId = template, title = "Synthetic recurring commitment",
            date = day.plusDays(14).toString(), time = "09:00", status = ReminderOccurrence.STATUS_COMPLETED,
            completedAtMs = day.atTime(11, 0).atZone(zone).toInstant().toEpochMilli(), notifyDueNow = false
        ))
    }

    private suspend fun captureTask(label: String): QuickCaptureResult.Created {
        val id = "h05-$label"
        ids.add(id)
        return editor.capture(QuickCaptureRequest("Synthetic Loose End", id)) as QuickCaptureResult.Created
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(context.getExternalFilesDir(null), "h05-$name.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            bitmap.recycle()
        }
    }
}
