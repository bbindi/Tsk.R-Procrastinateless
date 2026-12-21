package com.brixavier.tskr.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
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
import com.brixavier.tskr.bloc.QuickCaptureRequest
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.data.readPersonalInsights
import com.brixavier.tskr.model.CompletionComparison
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import java.io.File
import java.text.NumberFormat
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class IntegratedInsightsUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = ReminderDatabase.getDatabase(context)
    private val dao = database.reminderDao()
    private val fixtureIds = mutableListOf<String>()
    private val basic get() = compose.onNodeWithTag("personal-insights")
    private val advanced get() = compose.onNodeWithTag("advanced-insights")
    private val review get() = compose.onNodeWithTag("weekly-review")

    @Test fun nativeSundayMidnightRefreshesWeeklyReviewTodayAndOverdue() = withEmulatorClock {
        val monday = Instant.parse("2026-12-21T00:00:00Z")
        setTime(monday.minusSeconds(600))
        runBlocking {
            point("h07-due", LocalDate.parse("2026-12-20"), "23:59")
            insertHistory("h07-history", listOf(Instant.parse("2026-12-20T21:00:00Z")))
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            openBasic()
            choosePeriod("This week", "Last week")
            waitForText("No dated completions recorded in this period.")
            basic.performScrollToNode(hasText("Weekly Review"))
            compose.onNodeWithText("Weekly Review").performClick()
            assertReviewCount(0)
            review.performScrollToNode(hasText("A new week brings another opportunity."))
            compose.onNodeWithText("A new week brings another opportunity.").assertIsDisplayed()
            review.performScrollToNode(hasText("Reviewed week"))

            setTime(monday.minusSeconds(22))
            assertReviewCount(0)
            assertTrue("The pre-rollover report must be checked before midnight", Instant.now() < monday)
            assertReviewCount(1, timeout = 45_000)
            assertTrue("Weekly Review must advance after the device crosses midnight", Instant.now() >= monday)
            review.performScrollToNode(hasText("Some commitments could use another look when you’re ready."))
            compose.onNodeWithText("Every finished commitment counts.").assertIsDisplayed()
            compose.onNodeWithText("Some commitments could use another look when you’re ready.").assertIsDisplayed()

            review.performScrollToNode(hasText("Reviewed week"))
            // In Los Angeles the device is back on Sunday. This completion is outside last week again.
            shell("cmd alarm set-timezone America/Los_Angeles")
            assertReviewCount(0)
            review.performScrollToNode(hasText("A new week brings another opportunity."))
            compose.onNodeWithText("A new week brings another opportunity.").assertIsDisplayed()
            compose.onNodeWithText("Some commitments could use another look when you’re ready.").assertDoesNotExist()
            review.performScrollToNode(hasText("Reviewed week"))
            shell("cmd alarm set-timezone Atlantic/Reykjavik")
            assertReviewCount(1)

            compose.onNodeWithContentDescription("Back to Personal Insights").performClick()
            waitForText("Grouped by when each commitment was completed.")
            choosePeriod("Last week", "This week")
            waitForText("No dated completions recorded in this period.")
            choosePeriod("This week", "Today")

            setTime(monday.minusSeconds(22))
            waitForText("Grouped by when each commitment was completed.")
            assertTrue("The Today report must update before midnight", Instant.now() < monday)
            waitForText("No dated completions recorded in this period.", 45_000)
            assertTrue(Instant.now() >= monday)
            val overdue = hasContentDescription("Overdue within scheduled: 1")
            basic.performScrollToNode(overdue)
            compose.onNodeWithContentDescription("Overdue within scheduled: 1").assertIsDisplayed()
        }
    }

    @Test fun populatedReportsReconcileUnequalBarsMatchedPeriodsAndCurrentDistribution() = withEmulatorClock {
        val cutoff = Instant.parse("2026-12-16T12:00:00Z")
        setTime(cutoff)
        runBlocking {
            val past = Instant.parse("2026-12-07T08:00:00Z")
            val monday = Instant.parse("2026-12-14T08:00:00Z")
            val wednesday = Instant.parse("2026-12-16T08:00:00Z")
            insertHistory("h07-repeat", listOf(past, past.plusSeconds(900), past.plusSeconds(172_800)) +
                List(1234) { monday.plusSeconds(it.toLong()) } + List(8) { wednesday.plusSeconds(it.toLong()) })
            insertHistory("h07-month-history", listOf(
                Instant.parse("2026-11-01T00:00:00Z"), Instant.parse("2026-11-02T13:00:00Z")
            ))
            val overdue = point("h07-overdue", LocalDate.parse("2026-12-15"), "10:00")
            val snoozed = dao.snoozeOccurrenceNotification(overdue, cutoff.plusSeconds(3600).toEpochMilli(), cutoff.toEpochMilli())
            assertEquals("10:00", snoozed?.time)
            fixtureIds.add("h07-loose")
            TaskEditor(database).capture(QuickCaptureRequest("Synthetic Loose End", "h07-loose"))
            val now = Clock.fixed(cutoff, ZoneOffset.UTC)
            val snapshot = database.readPersonalInsights(InsightsPeriod.THIS_WEEK, now)
            assertEquals(1242, snapshot.recordedCompletions.count)
            assertEquals(listOf(1234, 0, 8), snapshot.advanced.activity.map { it.count })
            val match = snapshot.advanced.comparison as CompletionComparison.Available
            assertEquals(1242, match.current.count)
            assertEquals(3, match.previous.count)
            val month = database.readPersonalInsights(InsightsPeriod.THIS_MONTH, now)
            assertEquals(1245, month.recordedCompletions.count)
            val monthMatch = month.advanced.comparison as CompletionComparison.Available
            assertEquals(1245, monthMatch.current.count)
            assertEquals(2, monthMatch.previous.count)
            assertEquals(2, snapshot.outstanding.total)
            assertEquals(1, snapshot.outstanding.overdue)
        }

        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            var digits = NumberFormat.getIntegerInstance()
            activity.onActivity { digits = NumberFormat.getIntegerInstance(it.resources.configuration.locales[0]) }
            openBasic()
            waitForText(digits.format(1242))
            basic.performScrollToNode(hasText("Advanced Insights"))
            compose.onNodeWithText("Advanced Insights").performClick()
            waitForText("${digits.format(1242)} recorded")
            advanced.performScrollToNode(hasText("Each recorded completion is a small step worth noting."))
            compose.onNodeWithText("Each recorded completion is a small step worth noting.").assertIsDisplayed()
            takeEvidence("advanced")
            for (label in listOf("Current period: ${digits.format(1242)}", "Previous period: ${digits.format(3)}")) {
                advanced.performScrollToNode(hasContentDescription(label))
                compose.onNodeWithContentDescription(label).performScrollTo().assertIsDisplayed()
            }
            val outstanding = "Outstanding incomplete commitments: ${digits.format(2)}"
            val overdue = "Overdue within scheduled: ${digits.format(1)}"
            advanced.performScrollToNode(hasContentDescription(outstanding))
            compose.onNodeWithContentDescription(outstanding).assertIsDisplayed()
            advanced.performScrollToNode(hasContentDescription(overdue))
            compose.onNodeWithContentDescription(overdue).assertIsDisplayed()
            takeEvidence("distribution")
            runBlocking { dao.rescheduleOccurrence("h07-overdue-occ", LocalDate.parse("2026-12-19"), LocalTime.NOON) }
            compose.waitUntilAtLeastOneExists(hasContentDescription("Overdue within scheduled: ${digits.format(0)}"), 15_000)
            compose.onNodeWithContentDescription("Back to Personal Insights").performClick()
            basic.performScrollToNode(hasText("Weekly Review"))
            compose.onNodeWithText("Weekly Review").performClick()
            assertReviewCount(3, digits)
            review.performScrollToNode(hasText("Reviewed week"))
            takeEvidence("weekly")

            runBlocking { dao.getOccurrenceById("h07-repeat-0")?.let { dao.deleteOccurrence(it) } }
            assertReviewCount(2, digits)
            review.performScrollToNode(hasText("Based on available task records.", substring = true))
            compose.onNodeWithText("Based on available task records.", substring = true).assertIsDisplayed()
        }
    }

    private fun openBasic() {
        waitForText("Weekly Progress")
        compose.onNodeWithTag("home-dashboard").performScrollToNode(hasText("Personal Insights"))
        compose.onNodeWithText("Personal Insights").performClick()
        waitForText("Recorded completions")
    }

    private fun choosePeriod(current: String, next: String) {
        basic.performScrollToNode(hasText(current))
        compose.onNodeWithText(current).performClick()
        compose.onNodeWithText(next).performClick()
    }

    private fun assertReviewCount(count: Int, numbers: NumberFormat = NumberFormat.getIntegerInstance(), timeout: Long = 15_000) {
        compose.waitUntilAtLeastOneExists(hasContentDescription("${numbers.format(count)} recorded completions"), timeout)
    }

    private fun waitForText(text: String, timeout: Long = 15_000) {
        compose.waitUntilAtLeastOneExists(hasText(text), timeout)
    }

    private suspend fun point(id: String, date: LocalDate, time: String): String {
        fixtureIds.add(id)
        val item = ReminderOccurrence(id = "$id-occ", templateId = id, title = "Synthetic point task",
            date = date.toString(), time = time, notifyDueNow = false)
        dao.createReminderWithOccurrence(Reminder(id = id, title = item.title, date = item.date, time = time,
            notifyDueNow = false), item)
        return item.id
    }

    private suspend fun insertHistory(id: String, completions: List<Instant>) {
        fixtureIds.add(id)
        dao.insertReminder(Reminder(id = id, title = "Synthetic recurring history", date = "2026-12-31",
            time = "12:00", isActive = false, recurrenceType = Reminder.RECURRENCE_DAILY, notifyDueNow = false))
        dao.insertOccurrences(completions.mapIndexed { index, time ->
            ReminderOccurrence(id = "$id-$index", templateId = id, title = "Synthetic recurring history",
                date = "2026-12-31", time = "12:00", status = ReminderOccurrence.STATUS_COMPLETED,
                completedAtMs = time.toEpochMilli(), notifyDueNow = false)
        })
    }

    private fun withEmulatorClock(test: () -> Unit) {
        assumeTrue(InstrumentationRegistry.getArguments().getString("h07Clock") == "true")
        assumeTrue(Build.VERSION.SDK_INT == 35 && shell("getprop ro.kernel.qemu") == "1")
        val zone = shell("getprop persist.sys.timezone")
        val autoTime = shell("settings get global auto_time")
        val autoZone = shell("settings get global auto_time_zone")
        val time = Instant.now()
        val elapsed = SystemClock.elapsedRealtime()
        context.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
        try {
            shell("settings put global auto_time 0")
            shell("settings put global auto_time_zone 0")
            shell("cmd alarm set-timezone Atlantic/Reykjavik")
            test()
        } finally {
            try {
                shell("cmd alarm set-timezone $zone")
                setTime(time.plusMillis(SystemClock.elapsedRealtime() - elapsed))
            } finally {
                restoreSetting("auto_time", autoTime)
                restoreSetting("auto_time_zone", autoZone)
                runBlocking {
                    for (id in fixtureIds) {
                        dao.getOccurrencesForTemplate(id).forEach { dao.deleteOccurrenceRow(it) }
                        dao.deleteTemplateTransaction(id)
                    }
                }
            }
        }
    }

    private fun restoreSetting(key: String, value: String) {
        shell(if (value == "null") "settings delete global $key" else "settings put global $key $value")
    }

    private fun setTime(value: Instant) {
        shell("cmd alarm set-time ${value.toEpochMilli()}")
        assertTrue("The emulator must accept the requested clock setting", Instant.now() in value..value.plusSeconds(5))
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ).bufferedReader().use { it.readText().trim() }

    private fun takeEvidence(name: String) {
        val run = InstrumentationRegistry.getArguments().getString("h07Evidence") ?: return
        compose.waitForIdle()
        val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(context.getExternalFilesDir(null), "h07-$name-$run.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            bitmap.recycle()
        }
    }
}
