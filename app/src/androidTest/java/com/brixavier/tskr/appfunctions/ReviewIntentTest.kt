package com.brixavier.tskr.appfunctions

import android.app.ActivityOptions
import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.data.ReminderDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.UUID
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewIntentTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun reviewRequiresCanonicalTokenAndPlainValidTitle() {
        val id = UUID.randomUUID()
        val valid = Intent().setData(Uri.parse("tskr-appfunction-review:$id")).putExtra("reviewTitle", "Test")
        assertEquals(id.toString(), QuickCaptureReviewActivity.reviewDraft(valid)?.id)
        assertEquals("Test", QuickCaptureReviewActivity.reviewDraft(valid)?.title)
        assertNull(QuickCaptureReviewActivity.reviewDraft(Intent()))
        assertNull(QuickCaptureReviewActivity.reviewDraft(Intent(valid).putExtra("reviewTitle", 7)))
        assertNull(QuickCaptureReviewActivity.reviewDraft(Intent(valid).putExtra("reviewTitle", " ")))
        assertNull(QuickCaptureReviewActivity.reviewDraft(Intent(valid).setType("text/plain")))
        assertNull(QuickCaptureReviewActivity.reviewDraft(Intent(valid).setData(Uri.parse("tskr-appfunction-review:$id#extra"))))
        assertNull(QuickCaptureReviewActivity.reviewDraft(Intent(valid).setData(Uri.parse("other:$id"))))
    }

    @Test fun preparedActionCannotSaveThroughLockedDelivery() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("e04Keyguard") == "true")
        check(context.packageName == "com.brixavier.tskr.debug" &&
            Build.VERSION.SDK_INT == 35 && Build.MODEL.startsWith("sdk_gphone"))
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val keyguard = checkNotNull(context.getSystemService(KeyguardManager::class.java))
        val dao = ReminderDatabase.getDatabase(context).reminderDao()
        val title = "E-04 synthetic locked delivery"
        fun report(phase: String) = instrumentation.sendStatus(0, Bundle().apply { putString("e04Lock", phase) })
        fun awaitLock(locked: Boolean) {
            val deadline = SystemClock.elapsedRealtime() + 45_000
            while ((keyguard.isKeyguardLocked || keyguard.isDeviceLocked) != locked &&
                SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(100)
            assertEquals(locked, keyguard.isKeyguardLocked || keyguard.isDeviceLocked)
        }
        fun assertEmpty() = runBlocking { assertTrue(dao.getAllRemindersFlow().first().none { it.title == title }) }
        ActivityScenario.launch(MainActivity::class.java).use {
            awaitLock(false)
            assertTrue(keyguard.isDeviceSecure)
            val pending = QuickCaptureReviewActivity.prepare(context, title)
            try {
                report("prepared_lock_before_delivery")
                awaitLock(true)
                val options = ActivityOptions.makeBasic().apply {
                    pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                }
                pending.send(options.toBundle())
                assertEmpty()
                instrumentation.runOnMainSync {
                    val reviews = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                        .filterIsInstance<QuickCaptureReviewActivity>()
                    assertTrue(reviews.none { it.hasWindowFocus() })
                }
                report("locked_delivery_no_write_unlock")
                awaitLock(false)
                assertEmpty()
                assertThrows(PendingIntent.CanceledException::class.java) { pending.send() }
                report("unlocked_without_confirmation")
            } finally {
                pending.cancel()
            }
        }
    }

    @Test fun independentSameTitleActionsHaveDistinctImmutableTokensAndCancellationIsFinal() {
        val first = QuickCaptureReviewActivity.prepare(context, "Same title")
        val second = QuickCaptureReviewActivity.prepare(context, "Same title")
        try {
            assertTrue(first.isImmutable)
            assertTrue(second.isImmutable)
            assertNotEquals(first, second)
            first.cancel()
            assertThrows(PendingIntent.CanceledException::class.java) { first.send() }
        } finally {
            second.cancel()
        }
    }
}
