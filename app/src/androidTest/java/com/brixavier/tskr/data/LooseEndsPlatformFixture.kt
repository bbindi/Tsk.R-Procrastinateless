package com.brixavier.tskr.data

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.compose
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
import com.brixavier.tskr.widget.LooseEndsWidget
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
                    .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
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
            "stale-scheduled", "stale-completed", "stale-deleted",
            "stale-edited", "stale-plan-in", "stale-plan-out" -> publishStalePreview(phase)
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

    @OptIn(ExperimentalGlanceApi::class)
    private suspend fun publishStalePreview(phase: String) {
        val widgetId = widgets.getAppWidgetIds(loose).single()
        val occurrence = dao.getOccurrencesForTemplate(ids[1]).single()
        check(dao.observePendingUnscheduledTasks().first().any { it.occurrenceId == occurrence.id })
        val plan = if (phase.startsWith("stale-plan-")) {
            dao.getAllPlansFlow().first().single { it.name == "F-06 Linked Plan" }
        } else null
        if (phase == "stale-plan-out") dao.assignTaskToPlanTransaction(ids[1], checkNotNull(plan).id)
        val snapshot = LooseEndsWidget().compose(
            context = context,
            id = GlanceAppWidgetManager(context).getGlanceIdBy(widgetId),
            options = widgets.getAppWidgetOptions(widgetId),
            size = DpSize(250.dp, 306.dp),
            state = preferencesOf(booleanPreferencesKey("loose_ends_show_titles") to true)
        )
        when (phase) {
            "stale-scheduled" -> assertEquals(WorkPeriodResult.Success, editor.firstSchedule(
                FirstTaskSchedule(occurrence.id, LocalDate.now().plusDays(1), LocalTime.NOON)
            ))
            "stale-completed" -> dao.completeOccurrenceTransaction(occurrence.id)
            "stale-deleted" -> dao.deleteTemplateTransaction(ids[1])
            "stale-edited" -> {
                val target = checkNotNull(editor.target(occurrence.id))
                assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(
                    target.template.copy(title = "F-06 Renamed exact preview"), target, true, null
                )))
            }
            "stale-plan-in" -> dao.assignTaskToPlanTransaction(ids[1], checkNotNull(plan).id)
            "stale-plan-out" -> dao.assignTaskToPlanTransaction(ids[1], null)
        }
        val pending = dao.observePendingUnscheduledTasks().first()
        val changed = pending.singleOrNull { it.occurrenceId == occurrence.id }
        when (phase) {
            "stale-edited" -> assertEquals("F-06 Renamed exact preview", changed?.title)
            "stale-plan-in" -> assertEquals(checkNotNull(plan).id, checkNotNull(changed).planId)
            "stale-plan-out" -> assertNull(checkNotNull(changed).planId)
            else -> assertNull(changed)
        }
        check(pending.any { it.taskId == ids[0] && it.title == "F-05 Duplicate title" })
        // Re-deliver the actual old Glance views after the change to reproduce a delayed host update.
        widgets.updateAppWidget(widgetId, snapshot)
        report("stale-id", occurrence.id)
    }

    private fun report(key: String, value: String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString(key, value) })
    }
}
