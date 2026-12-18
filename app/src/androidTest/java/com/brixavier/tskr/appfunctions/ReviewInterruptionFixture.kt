package com.brixavier.tskr.appfunctions

import android.app.ActivityOptions
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.bloc.QuickCaptureRequest
import com.brixavier.tskr.bloc.QuickCaptureResult
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.data.ReminderDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewInterruptionFixture {
    @Test fun runPhase() = runBlocking<Unit> {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val phase = InstrumentationRegistry.getArguments().getString("e04Interruption")
        assumeTrue(phase != null)
        val context = ApplicationProvider.getApplicationContext<Context>()
        check(context.packageName == "com.brixavier.tskr.debug" &&
            Build.VERSION.SDK_INT == 35 && Build.MODEL.startsWith("sdk_gphone"))
        val name = "e04-synthetic-transaction"
        val request = QuickCaptureRequest("E-04 interruption", "bf92fc69-0280-4eab-bbdc-9a6587fc73b2")
        val db = Room.databaseBuilder(context, ReminderDatabase::class.java, name).build()
        val dao = db.reminderDao()
        val editor = TaskEditor(db)
        fun stopAt(boundary: String): Nothing {
            instrumentation.sendStatus(0, Bundle().apply { putString("e04Boundary", boundary) })
            Process.killProcess(Process.myPid())
            error("Test process did not exit")
        }
        try {
            when (phase) {
                "die-with-open-review" -> {
                    val title = "E-04 abandoned review fixture"
                    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                        scenario.onActivity {
                            val options = ActivityOptions.makeBasic().apply {
                                pendingIntentBackgroundActivityStartMode =
                                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                            }
                            val pending = QuickCaptureReviewActivity.prepare(context, title)
                            it.startIntentSenderForResult(pending.intentSender, 88, null, 0, 0, 0, options.toBundle())
                        }
                        val deadline = SystemClock.elapsedRealtime() + 20_000
                        var review: QuickCaptureReviewActivity? = null
                        while (review == null && SystemClock.elapsedRealtime() < deadline) {
                            instrumentation.runOnMainSync {
                                review = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                                    .filterIsInstance<QuickCaptureReviewActivity>().singleOrNull()
                            }
                            if (review == null) SystemClock.sleep(100)
                        }
                        val openReview = checkNotNull(review)
                        assertTrue(ReminderDatabase.getDatabase(context).reminderDao().getAllRemindersFlow().first()
                            .none { it.title == title })
                        instrumentation.runOnMainSync { openReview.moveTaskToBack(true) }
                        var stopped = false
                        val stoppedDeadline = SystemClock.elapsedRealtime() + 10_000
                        while (!stopped && SystemClock.elapsedRealtime() < stoppedDeadline) {
                            instrumentation.runOnMainSync {
                                stopped = ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(openReview) == Stage.STOPPED
                            }
                            if (!stopped) SystemClock.sleep(100)
                        }
                        assertTrue(stopped)
                        stopAt("open_review_backgrounded_without_confirmation")
                    }
                }
                "verify-abandoned-review" -> {
                    val titles = ReminderDatabase.getDatabase(context).reminderDao().getAllRemindersFlow().first()
                    assertTrue(titles.none { it.title == "E-04 abandoned review fixture" })
                }
                "die-before-commit" -> {
                    assertNull(dao.getReminderById(request.taskId))
                    var checks = 0
                    editor.capture(request) {
                        if (++checks == 2) stopAt("after_both_inserts_before_commit")
                        true
                    }
                    fail("Expected process death before commit")
                }
                "verify-rollback" -> {
                    assertNull(dao.getReminderById(request.taskId))
                    assertTrue(dao.getOccurrencesForTemplate(request.taskId).isEmpty())
                    assertTrue(dao.observePendingUnscheduledTasks().first().isEmpty())
                }
                "die-after-commit" -> {
                    assertNull(dao.getReminderById(request.taskId))
                    assertTrue(editor.capture(request) { true } is QuickCaptureResult.Created)
                    stopAt("after_commit_before_ui_acknowledgement")
                }
                "verify-commit" -> {
                    val saved = checkNotNull(dao.getReminderById(request.taskId))
                    val occurrence = dao.getOccurrencesForTemplate(request.taskId).single()
                    assertNull(saved.date)
                    assertNull(saved.time)
                    assertNull(occurrence.date)
                    assertNull(occurrence.time)
                    assertNull(db.alarmDao().state("occurrence", occurrence.id))
                    assertEquals(QuickCaptureResult.Conflict, editor.capture(request) { true })
                    assertEquals(occurrence.id, dao.getOccurrencesForTemplate(request.taskId).single().id)
                    assertEquals(1, dao.observePendingUnscheduledTasks().first().size)
                }
                else -> error("Unknown interruption fixture phase")
            }
        } finally {
            db.close()
            if (phase == "verify-commit") context.deleteDatabase(name)
        }
    }
}
