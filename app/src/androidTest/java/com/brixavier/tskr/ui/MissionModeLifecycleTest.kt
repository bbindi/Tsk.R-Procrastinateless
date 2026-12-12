package com.brixavier.tskr.ui

import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.AlarmActivity
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.scheduler.AlarmDelivery
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MissionModeLifecycleTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = ReminderDatabase.getDatabase(context)
    private val dao = database.reminderDao()
    private val scheduler = ReminderScheduler(context)

    @Test fun advanceWarningDismissesAndKeepsExactOccurrencePending() {
        withMission(AlarmPurpose.ADVANCE_WEEK) { occurrence, scenario ->
            await(occurrence.title)
            tap("ACKNOWLEDGE WARNING")
            compose.waitUntil(8_000) { scenario.state == Lifecycle.State.DESTROYED }
            assertTrue(runBlocking { dao.getOccurrenceById(occurrence.id)?.isPending() == true })
        }
    }

    @Test fun currentMissionRetainsControlsThroughBackgroundAndRecreationAndCompletesExactOccurrence() {
        withMission(AlarmPurpose.DUE) { occurrence, scenario ->
            await(occurrence.title)
            recordAlarmSignals()
            assertStartAndScheduleControls()
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.recreate()
            await(occurrence.title)
            assertStartAndScheduleControls()
            tap("COMPLETE TASK", substring = true)
            compose.waitUntil(8_000) {
                runBlocking { dao.getOccurrenceById(occurrence.id)?.isCompleted() == true }
            }
        }
    }

    private fun assertStartAndScheduleControls() {
        compose.onNodeWithText("Start Task").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Snooze or reschedule").performScrollTo().assertIsEnabled()
    }

    private fun withMission(
        purpose: AlarmPurpose,
        test: (ReminderOccurrence, ActivityScenario<AlarmActivity>) -> Unit
    ) {
        val occurrence = ReminderOccurrence(
            title = "R01 synthetic ${purpose.name}",
            priority = Reminder.PRIORITY_IMPORTANT,
            date = LocalDate.now().plusDays(10).toString(),
            time = "12:00",
            notify7Days = purpose == AlarmPurpose.ADVANCE_WEEK
        )
        val identity = AlarmIdentity("occurrence", occurrence.id, purpose)
        try {
            val delivery = runBlocking {
                dao.insertOccurrence(occurrence)
                val state = checkNotNull(database.alarmDao().state(identity.kind, identity.ownerId))
                assertEquals(1, database.alarmDao().claim(identity.kind, identity.ownerId, state.generation, purpose.bit))
                AlarmDelivery(identity, state.generation)
            }
            val intent = delivery.bind(Intent(context, AlarmActivity::class.java).apply {
                putExtra(ReminderScheduler.EXTRA_REMINDER_TITLE, occurrence.title)
                putExtra(ReminderScheduler.EXTRA_REMINDER_PRIORITY, occurrence.priority)
                putExtra(ReminderScheduler.EXTRA_ALARM_STAGE, purpose.stage)
            }, "r01-instrumentation")
            ActivityScenario.launch<AlarmActivity>(intent).use { test(occurrence, it) }
        } finally {
            runBlocking {
                dao.getOccurrenceById(occurrence.id)?.let { dao.deleteOccurrence(it) }
                scheduler.reconcile()
            }
        }
    }

    private fun recordAlarmSignals() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        for ((service, filter) in listOf("audio" to "USAGE_ALARM", "vibrator_manager" to context.packageName)) {
            val descriptor = automation.executeShellCommand("dumpsys $service")
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().useLines { lines ->
                lines.filter { filter in it }.take(12).forEach { Log.i("R01MissionSignals", "$service $it") }
            }
        }
    }

    private fun await(text: String) = compose.waitUntil(8_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tap(text: String, substring: Boolean = false) =
        compose.onNodeWithText(text, substring = substring).performScrollTo().assertIsEnabled().performClick()
}
