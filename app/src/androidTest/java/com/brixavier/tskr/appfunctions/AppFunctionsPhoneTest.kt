package com.brixavier.tskr.appfunctions

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.ActivityOptions
import android.app.KeyguardManager
import android.app.appfunctions.AppFunctionException
import android.app.appfunctions.AppFunctionManager as PlatformAppFunctionManager
import android.app.appfunctions.ExecuteAppFunctionRequest as PlatformRequest
import android.app.appfunctions.ExecuteAppFunctionResponse as PlatformResponse
import android.app.appsearch.GenericDocument
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.OutcomeReceiver
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.brixavier.tskr.R
import androidx.lifecycle.ViewModelProvider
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
import com.brixavier.tskr.bloc.CaptureError
import com.brixavier.tskr.bloc.ReminderBloc
import com.brixavier.tskr.data.ReminderDatabase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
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
        assumeTrue(phase == "owner-confirm" || phase == "owner-cancel" || phase == "e04-owner-lock")
        val verifyLock = phase == "e04-owner-lock"
        val confirming = phase != "owner-cancel"
        assertEquals("com.brixavier.tskr.debug", context.packageName)
        assertEquals(context.applicationInfo.uid, android.os.Process.myUid())
        assertTrue(runBlocking { dao.getAllRemindersFlow().first().isEmpty() })
        val manager = checkNotNull(AppFunctionManager.getInstance(context))
        val title = when {
            verifyLock -> "E-04 synthetic lock review"
            confirming -> "E-03 confirm this synthetic task"
            else -> "E-03 close this synthetic draft"
        }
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
                if (verifyLock) {
                    report("lock_the_visible_review")
                    awaitKeyguard(locked = true)
                    assertEquals(0, matching(title).size)
                    report("unlock_without_confirming")
                    awaitKeyguard(locked = false)
                    assertEquals(0, matching(title).size)
                    awaitReview(visible = true)
                    assertEquals(0, matching(title).size)
                    report("resumed_without_a_save")
                }
                report(if (confirming) "awaiting_confirmation" else "awaiting_cancellation")
                awaitReview(visible = false, timeoutMs = 240_000)
                if (confirming) assertSaved(title) else assertEquals(0, matching(title).size)
                assertThrows(PendingIntent.CanceledException::class.java) { pending.send() }
            } finally {
                removeFixtures(title)
            }
        }
    }

    @Test fun functionDisableAndInvocationCancellationRespectSeparateBoundaries() = runBlocking<Unit> {
        val phase = InstrumentationRegistry.getArguments().getString("appFunctionsTarget")
        val ownerTap = phase == "e04-platform-owner"
        assumeTrue(phase == "e04-platform" || ownerTap)
        check(context.packageName == "com.brixavier.tskr.debug" && Build.VERSION.SDK_INT >= 37)
        val manager = checkNotNull(AppFunctionManager.getInstance(context))
        val platform = checkNotNull(context.getSystemService(PlatformAppFunctionManager::class.java))
        val id = QuickCaptureFunctionService.FUNCTION_ID_PREPARE_QUICK_CAPTURE
        val title = "E-04 synthetic platform lifecycle"
        val inventory = `$BaseQuickCaptureFunctionService_AppFunctionInventory`()
        val metadata = inventory.functionIdToMetadataMap.getValue(id)
        val arguments = AppFunctionData.Builder(metadata.parameters, inventory.componentsMetadata)
            .setString("title", title).build()
        val request = ExecuteAppFunctionRequest(context.packageName, id, arguments)
        val prepared = withTimeout(15_000) { manager.executeAppFunction(request) } as ExecuteAppFunctionResponse.Success
        val pending = checkNotNull(prepared.returnValue.getParcelable<PendingIntent>(
            ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE
        ))
        suspend fun setEnabled(state: Int) = withTimeout(15_000) {
            suspendCancellableCoroutine<Unit> { continuation ->
                platform.setAppFunctionEnabled(id, state, context.mainExecutor, object : OutcomeReceiver<Void, Exception> {
                    override fun onResult(result: Void?) = continuation.resume(Unit)
                    override fun onError(error: Exception) = continuation.resumeWithException(error)
                })
            }
        }
        val cancelledCall = CompletableDeferred<String>()
        val cancellation = CancellationSignal()
        class Arguments : GenericDocument.Builder<Arguments>("tskr", "review", "arguments")
        val document = Arguments().setPropertyString("title", title).build()
        platform.executeAppFunction(
            PlatformRequest.Builder(context.packageName, id).setParameters(document).build(),
            context.mainExecutor,
            cancellation,
            object : OutcomeReceiver<PlatformResponse, AppFunctionException> {
                override fun onResult(result: PlatformResponse) {
                    cancelledCall.complete("cancellation_raced_preparation_result")
                }

                override fun onError(error: AppFunctionException) {
                    cancelledCall.complete("cancellation_callback_error_" + error.errorCode)
                }
            }
        )
        cancellation.cancel()
        report(withTimeoutOrNull(4_000) { cancelledCall.await() } ?: "no_result_after_native_cancellation")
        assertEquals(0, matching(title).size)

        try {
            setEnabled(PlatformAppFunctionManager.APP_FUNCTION_STATE_DISABLED)
            assertFalse(context.reviewFunctionEnabled())
            assertTrue(withTimeout(15_000) { manager.executeAppFunction(request) } is ExecuteAppFunctionResponse.Error)
            report("function_disabled_blocks_new_invocations")
            val keyguard = checkNotNull(context.getSystemService(KeyguardManager::class.java))
            if (!keyguard.isKeyguardLocked && !keyguard.isDeviceLocked) {
                var stillDeliverable = false
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    scenario.onActivity {
                        val options = ActivityOptions.makeBasic().apply {
                            pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                        }
                        stillDeliverable = try {
                            pending.send(options.toBundle())
                            true
                        } catch (_: PendingIntent.CanceledException) {
                            false
                        }
                    }
                    if (stillDeliverable) {
                        awaitReview(visible = true)
                        if (ownerTap) {
                            report("tap_save_on_disabled_dev_review")
                        } else {
                            val label = context.getString(R.string.quick_capture_submit)
                            val button = awaitOwnNode(label)
                            val action = generateSequence(button) { it.parent }.firstOrNull { it.isClickable }
                            assertTrue(checkNotNull(action).performAction(AccessibilityNodeInfo.ACTION_CLICK))
                        }
                        awaitReviewRejection(if (ownerTap) 120_000 else 15_000)
                        assertEquals(0, matching(title).size)
                        instrumentation.runOnMainSync {
                            ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                                .filterIsInstance<QuickCaptureReviewActivity>().single().finish()
                        }
                        awaitReview(visible = false)
                    }
                }
                report(if (stillDeliverable) "disabled_review_rejected_confirmation" else "disabled_token_cancelled_by_platform")
            } else {
                report("locked_phone_pending_delivery_not_exercised")
            }
            assertEquals(0, matching(title).size)
        } finally {
            pending.cancel()
            setEnabled(PlatformAppFunctionManager.APP_FUNCTION_STATE_DEFAULT)
        }

    }

    private fun awaitReviewRejection(timeoutMs: Long) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        do {
            var rejected = false
            instrumentation.runOnMainSync {
                val review = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .filterIsInstance<QuickCaptureReviewActivity>().singleOrNull()
                val draft = review?.let { ViewModelProvider(it)[ReminderBloc::class.java].captureDraft.value }
                rejected = draft?.error == CaptureError.SAVE_FAILED && !draft.saving
            }
            if (rejected) return
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < deadline)
        error("The DEV review did not report rejected confirmation")
    }

    private fun awaitOwnNode(text: String): AccessibilityNodeInfo {
        val automation = instrumentation.uiAutomation
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        val deadline = SystemClock.elapsedRealtime() + 15_000
        do {
            val roots = automation.windows.mapNotNull { it.root }.filter { it.packageName == context.packageName }
            for (root in roots) {
                root.findAccessibilityNodeInfosByText(text)
                    .firstOrNull { it.text?.toString() == text || it.contentDescription?.toString() == text }
                    ?.let { return it }
            }
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < deadline)
        error("Expected DEV review control did not appear")
    }

    private fun awaitKeyguard(locked: Boolean) {
        val keyguard = checkNotNull(context.getSystemService(KeyguardManager::class.java))
        val deadline = SystemClock.elapsedRealtime() + 120_000
        do {
            val isLocked = keyguard.isDeviceLocked || keyguard.isKeyguardLocked
            if (isLocked == locked) return
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < deadline)
        fail("Device did not reach the requested keyguard state")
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
