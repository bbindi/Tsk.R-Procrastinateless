package com.brixavier.tskr.appfunctions

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.appfunctions.AppFunctionData
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionManager
import androidx.appfunctions.ExecuteAppFunctionRequest
import androidx.appfunctions.ExecuteAppFunctionResponse
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.data.ReminderDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFunctionsPhoneTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val dao = db.reminderDao()

    @Test fun sameAppPlatformHandoffWaitsForOwnerAction() {
        val phase = InstrumentationRegistry.getArguments().getString("appFunctionsTarget")
        assumeTrue(phase == "owner-confirm" || phase == "owner-cancel")
        val confirming = phase == "owner-confirm"
        assertEquals("com.brixavier.tskr.debug", context.packageName)
        assertEquals(context.applicationInfo.uid, android.os.Process.myUid())
        assertTrue(runBlocking { dao.getAllRemindersFlow().first().isEmpty() })
        val manager = checkNotNull(AppFunctionManager.getInstance(context))
        val title = if (confirming) "E-03 confirm this synthetic task" else "E-03 close this synthetic draft"
        val inventory = `$BaseQuickCaptureFunctionService_AppFunctionInventory`()
        val metadata = inventory.functionIdToMetadataMap.getValue(QuickCaptureFunctionService.FUNCTION_ID_PREPARE_QUICK_CAPTURE)
        fun arguments() = AppFunctionData.Builder(metadata.parameters, inventory.componentsMetadata)
        fun execute(parameters: AppFunctionData) = runBlocking {
            withTimeout(20_000) {
                manager.executeAppFunction(ExecuteAppFunctionRequest(
                    context.packageName, QuickCaptureFunctionService.FUNCTION_ID_PREPARE_QUICK_CAPTURE, parameters
                ))
            }
        }
        val blank = execute(arguments().setString("title", "  ").build())
        assertTrue((blank as ExecuteAppFunctionResponse.Error).error is AppFunctionInvalidArgumentException)
        assertThrows(IllegalArgumentException::class.java) { arguments().setInt("title", 7).build() }
        assertTrue(execute(AppFunctionData.EMPTY) is ExecuteAppFunctionResponse.Error)

        fun prepare(): PendingIntent {
            val response = execute(arguments().setString("title", title).build())
                as ExecuteAppFunctionResponse.Success
            return response.returnValue.getParcelable<PendingIntent>(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)
                .let(::checkNotNull)
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                val pending = prepare()
                assertTrue(pending.isImmutable)
                assertEquals(0, matching(title).size)
                launch(scenario, pending)
                awaitReview(visible = true)
                assertEquals(0, matching(title).size)
                report(if (confirming) "awaiting_confirmation" else "awaiting_cancellation")
                awaitReview(visible = false, timeoutMs = 240_000)
                if (confirming) assertSaved(title) else assertEquals(0, matching(title).size)
                assertThrows(PendingIntent.CanceledException::class.java) { pending.send() }
            } finally {
                removeFixtures(title)
            }
        }
    }

    private fun awaitReview(visible: Boolean, timeoutMs: Long = 25_000) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        do {
            var resumed = false
            instrumentation.runOnMainSync {
                val monitor = ActivityLifecycleMonitorRegistry.getInstance()
                resumed = if (visible) {
                    monitor.getActivitiesInStage(Stage.RESUMED).any { it is QuickCaptureReviewActivity }
                } else {
                    val liveStages = listOf(Stage.CREATED, Stage.STARTED, Stage.RESUMED, Stage.PAUSED, Stage.STOPPED)
                    liveStages.any { stage ->
                        monitor.getActivitiesInStage(stage).any { it is QuickCaptureReviewActivity && !it.isFinishing }
                    }
                }
            }
            if (resumed == visible) return
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < deadline)
        fail("Review activity did not reach the expected state")
    }

    private fun launch(scenario: ActivityScenario<MainActivity>, pending: PendingIntent) {
        scenario.onActivity { activity ->
            val options = ActivityOptions.makeBasic()
            if (Build.VERSION.SDK_INT >= 36) {
                options.pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
            } else if (Build.VERSION.SDK_INT >= 34) {
                options.pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            }
            activity.startIntentSenderForResult(pending.intentSender, 57, null, 0, 0, 0, options.toBundle())
        }
    }

    private fun matching(prefix: String) = runBlocking {
        dao.getAllRemindersFlow().first().filter { it.title.startsWith(prefix) }
    }

    private fun assertSaved(title: String) = runBlocking {
        val task = matching(title).single()
        assertEquals(title, task.title)
        assertNull(task.date)
        assertNull(task.time)
        assertNotNull(task.createdAtMs)
        assertFalse(task.isRecurring())
        val occurrence = dao.getOccurrencesForTemplate(task.id).single()
        assertNull(occurrence.planId)
        assertTrue(occurrence.isPending())
        assertNull(occurrence.date)
        assertNull(occurrence.time)
        assertFalse(occurrence.notifyDueNow || occurrence.notify24Hours || occurrence.notify7Days)
        assertNull(db.workPeriodDao().get(occurrence.id))
        assertNull(db.alarmDao().state("occurrence", occurrence.id))
        assertNull(dao.getActiveSession())
        assertTrue(dao.observePendingUnscheduledTasks().first().any { it.occurrenceId == occurrence.id })
    }

    private fun removeFixtures(prefix: String) = runBlocking {
        matching(prefix).forEach { dao.deleteTemplateTransaction(it.id) }
    }

    private fun report(phase: String) {
        instrumentation.sendStatus(0, Bundle().apply { putString("e03", phase) })
    }
}
