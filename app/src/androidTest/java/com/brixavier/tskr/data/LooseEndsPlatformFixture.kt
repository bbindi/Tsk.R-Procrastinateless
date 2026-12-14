package com.brixavier.tskr.data

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.bloc.FirstTaskSchedule
import com.brixavier.tskr.bloc.QuickCaptureRequest
import com.brixavier.tskr.bloc.QuickCaptureResult
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.widget.LooseEndsWidgetReceiver
import com.brixavier.tskr.widget.TskRWidgetReceiver
import com.brixavier.tskr.widget.refreshTaskWidgets
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LooseEndsPlatformFixture {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val dao = db.reminderDao()
    private val editor = TaskEditor(db)
    private val widgets = AppWidgetManager.getInstance(context)
    private val next = ComponentName(context, TskRWidgetReceiver::class.java)
    private val loose = ComponentName(context, LooseEndsWidgetReceiver::class.java)
    private val ids = (0..3).map { UUID.nameUUIDFromBytes("f05-fixture-$it".toByteArray()).toString() }
    private val scheduled = UUID.nameUUIDFromBytes("f05-next-up".toByteArray()).toString()

    @Test fun runPhase() = runBlocking<Unit> {
        val phase = InstrumentationRegistry.getArguments().getString("phase")
        assumeNotNull(phase)
        when (phase) {
            "seed" -> {
                context.getSharedPreferences("tsk_r_prefs", 0).edit()
                    .putBoolean("isFirstRun", false).putBoolean("v2_whats_new_seen", true).commit()
                val control = Reminder(id = scheduled, title = "F-05 Scheduled control",
                    date = LocalDate.now().plusDays(1).toString(), time = "12:00", notifyDueNow = false)
                assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(control, null, false, null)))
                for ((index, id) in ids.withIndex()) {
                    val title = if (index < 2) "F-05 Duplicate title" else "F-05 Later item ${index + 1}"
                    val result = editor.capture(QuickCaptureRequest(title, id)) as QuickCaptureResult.Created
                    val target = checkNotNull(editor.target(result.occurrenceId))
                    if (index == 3) dao.writeReminder(target.template.copy(createdAtMs = null))
                    else if (index == 0) {
                        dao.writeReminder(target.template.copy(createdAtMs = System.currentTimeMillis() - 172_800_000))
                        assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(
                            checkNotNull(dao.getReminderById(id)).copy(notes = "F-05 Exact first task"),
                            editor.target(result.occurrenceId), true, null
                        )))
                    }
                    report("occurrence-$index", result.occurrenceId)
                }
                assertTrue(refreshTaskWidgets(context))
            }
            "pin-next", "pin-loose" -> {
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    scenario.onActivity {
                        assertTrue(widgets.isRequestPinAppWidgetSupported)
                        assertTrue(widgets.requestPinAppWidget(if (phase == "pin-next") next else loose, null, null))
                    }
                }
            }
            "inspect" -> {
                report("next", widgets.getAppWidgetIds(next).joinToString())
                report("loose", widgets.getAppWidgetIds(loose).joinToString())
                report("outstanding", dao.observePendingUnscheduledTasks().first().size.toString())
                assertTrue(refreshTaskWidgets(context))
            }
            "mutate" -> {
                val existing = dao.getOccurrencesForTemplate(ids[0]).single()
                val target = checkNotNull(editor.target(existing.id))
                assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(
                    target.template.copy(title = "F-05 Edited commitment"), target, true, null
                )))
                val toSchedule = dao.getOccurrencesForTemplate(ids[1]).single()
                assertEquals(WorkPeriodResult.Success, editor.firstSchedule(
                    FirstTaskSchedule(toSchedule.id, LocalDate.now().plusDays(1), LocalTime.NOON)
                ))
                dao.completeOccurrenceTransaction(dao.getOccurrencesForTemplate(ids[2]).single().id)
                dao.deleteTemplateTransaction(ids[3])
                assertTrue(refreshTaskWidgets(context))
                check(dao.observePendingUnscheduledTasks().first().filter { it.taskId in ids }.single().taskId == ids[0])
            }
            "clear" -> {
                for (id in ids + scheduled) {
                    dao.getOccurrencesForTemplate(id).forEach { dao.deleteOccurrence(it) }
                    dao.deleteTemplateTransaction(id)
                }
                assertTrue(refreshTaskWidgets(context))
            }
            else -> error("Unknown fixture phase")
        }
    }

    private fun report(key: String, value: String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString(key, value) })
    }
}
