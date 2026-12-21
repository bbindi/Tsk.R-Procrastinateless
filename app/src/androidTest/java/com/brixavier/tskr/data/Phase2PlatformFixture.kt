package com.brixavier.tskr.data

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.bloc.PeriodSelection
import com.brixavier.tskr.bloc.ReminderBloc
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.StartActivitySessionResult
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import com.brixavier.tskr.model.WorkPeriodReminderPurpose
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.widget.TskRWidgetReceiver
import com.brixavier.tskr.widget.WidgetDataResolver
import com.brixavier.tskr.widget.WidgetUiState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Synthetic records shared by the real system time-zone and launcher-host checks. */
@RunWith(AndroidJUnit4::class)
class Phase2PlatformFixture {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val dao = db.reminderDao()
    private val periods = db.workPeriodDao()
    private val editor = TaskEditor(db)
    private val scheduler = ReminderScheduler(context)
    private val plan = Plan(id = "p201-plan", name = "Phase 2 Plan")
    private val purpose = AlarmPurpose.WORK_PERIOD_END

    @Test fun runPhase() = runBlocking<Unit> {
        val phase = InstrumentationRegistry.getArguments().getString("phase")
        assumeTrue("Run with an explicit platform fixture phase", phase != null)
        when (phase) {
            "seed-zone", "seed-future-zone" -> {
                preparePrefs()
                dao.insertPlan(plan)
                val now = LocalDateTime.now()
                // A 63-minute lead leaves the reminder in the future after a one-hour move east.
                val leadMinutes = if (phase == "seed-future-zone") 63L else 3L
                val end = now.plusMinutes(leadMinutes).withSecond(0).withNano(0)
                val timed = add("timed", "P2 Timed period",
                    WorkPeriod.Timed(now.minusMinutes(1), end), WorkPeriodReminderConfig(), plan.id)
                val range = WorkPeriod.DateOnly(now.toLocalDate(), end.toLocalDate())
                val date = add("date", "P2 Date period", range,
                    WorkPeriodReminderConfig(endTime = end.toLocalTime()))
                val acknowledged = add("ack", "P2 Acknowledged", range,
                    WorkPeriodReminderConfig(endTime = end.toLocalTime()), plan.id)
                val state = checkNotNull(db.alarmDao().state(purpose.name, acknowledged))
                db.alarmDao().claim(purpose.name, acknowledged, state.generation, purpose.bit)
                db.alarmDao().published(purpose.name, acknowledged, state.generation, purpose.bit)
                assertTrue(dao.startActivitySession(timed, 1_200_000L, ActivitySessionTime.now(context))
                    is StartActivitySessionResult.Started)
                assertTrue(scheduler.drain())
                report("timed", timed)
                report("date", date)
                report("ack", acknowledged)
            }
            "inspect-zone" -> for (name in listOf("timed", "date", "ack")) {
                report(name, dao.getOccurrencesForTemplate("p201-$name").single().id)
            }
            "seed-widget", "edit-widget", "reschedule-widget", "convert-widget" -> {
                preparePrefs()
                val id = "p201-widget"
                val title = if (phase == "seed-widget") "P2 Widget original" else "P2 Widget edited"
                val now = LocalDateTime.now().plusHours(if (phase == "reschedule-widget") 2 else 1)
                val task = Reminder(id = id, title = title, date = now.toLocalDate().toString(),
                    time = now.toLocalTime().withSecond(0).withNano(0).toString(), notifyDueNow = false)
                val original = dao.getOccurrencesForTemplate(id).singleOrNull()?.let { editor.target(it.id) }
                val period = if (phase == "convert-widget") PeriodSelection(
                    WorkPeriod.DateOnly(now.toLocalDate(), now.toLocalDate()),
                    WorkPeriodReminderConfig(endEnabled = false)) else null
                val bloc = ReminderBloc(db, scheduler, context)
                assertEquals(WorkPeriodResult.Success, bloc.saveTaskEditor(
                    TaskEditorSave(task, original, original != null, period, confirmConversion = true)))
                send("widget", "phase=$phase id=${dao.getOccurrencesForTemplate(id).single().id}")
            }
            "pin-widget" -> {
                preparePrefs()
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        val widgets = activity.getSystemService(AppWidgetManager::class.java)
                        assertTrue("Launcher does not support pinning", widgets.isRequestPinAppWidgetSupported)
                        assertTrue(widgets.requestPinAppWidget(ComponentName(activity, TskRWidgetReceiver::class.java), null, null))
                    }
                }
            }
            "cleanup" -> {
                for (name in listOf("timed", "date", "ack", "widget")) {
                    val id = "p201-$name"
                    dao.getOccurrencesForTemplate(id).forEach { dao.deleteOccurrence(it) }
                    dao.deleteTemplateTransaction(id)
                }
                dao.deletePlanTransaction(plan.id)
                assertTrue(scheduler.drain())
            }
            else -> error("Choose a Phase 2 fixture phase")
        }
    }

    @Test fun widgetObservationRefreshesItsActiveCollector() = runBlocking<Unit> {
        val fixtureDb = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java).build()
        val states = Channel<WidgetUiState>(Channel.CONFLATED)
        val collector = launch {
            WidgetDataResolver.observeWidgetState(fixtureDb, 5).collect { states.send(it) }
        }
        suspend fun await(matches: (WidgetUiState) -> Boolean): WidgetUiState =
            withTimeout(5_000L) { states.receiveAsFlow().first(matches) }

        val taskEditor = TaskEditor(fixtureDb)
        val task = Reminder(title = "Original", date = "2030-12-12", time = "10:00")
        var occurrenceId: String? = null
        try {
            await { it.pendingTasks.isEmpty() }
            assertEquals(WorkPeriodResult.Success, taskEditor.save(TaskEditorSave(task, null, false, null)))
            val id = await { it.pendingTasks.singleOrNull()?.title == "Original" }
                .pendingTasks.single().occurrenceId
            occurrenceId = id
            val edited = task.copy(title = "Edited", time = "11:00")
            assertEquals(WorkPeriodResult.Success,
                taskEditor.save(TaskEditorSave(edited, taskEditor.target(id), true, null)))
            assertEquals(id, await {
                it.pendingTasks.singleOrNull()?.let { row -> row.title == "Edited" && row.time == "11:00" } == true
            }.pendingTasks.single().occurrenceId)
            assertTrue(WidgetDataResolver.markCompleting(id))
            await { it.pendingTasks.isEmpty() }
            WidgetDataResolver.clearCompleting(id)
            await { it.pendingTasks.singleOrNull()?.occurrenceId == id }
            val day = LocalDate.parse(task.date)
            val period = PeriodSelection(WorkPeriod.DateOnly(day, day), WorkPeriodReminderConfig(endEnabled = false))
            assertEquals(WorkPeriodResult.Success, taskEditor.save(
                TaskEditorSave(edited, taskEditor.target(id), true, period, confirmConversion = true)
            ))
            await { it.pendingTasks.isEmpty() }
        } finally {
            occurrenceId?.let(WidgetDataResolver::clearCompleting)
            collector.cancelAndJoin()
            fixtureDb.close()
        }
    }

    private fun preparePrefs() {
        context.getSharedPreferences("tsk_r_prefs", 0).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
    }

    private suspend fun add(
        key: String, title: String, range: WorkPeriod, config: WorkPeriodReminderConfig, planId: String? = null
    ): String {
        val task = Reminder(id = "p201-$key", title = title, date = LocalDateTime.now().toLocalDate().toString(),
            time = "12:00", notifyDueNow = false, planId = planId)
        assertEquals(WorkPeriodResult.Success,
            editor.save(TaskEditorSave(task, null, false, PeriodSelection(range, config))))
        return dao.getOccurrencesForTemplate(task.id).single().id
    }

    private suspend fun report(name: String, id: String) {
        val row = checkNotNull(periods.reminder(id, WorkPeriodReminderPurpose.END))
        val period = checkNotNull(periods.get(id))
        val state = checkNotNull(db.alarmDao().state(purpose.name, id))
        val session = dao.getActiveSession()
        send("fixture", "name=$name id=$id zone=${ZoneId.systemDefault()} local=${row.localTime} " +
            "epoch=${row.resolvedMs} generation=${state.generation} published=${state.published} " +
            "activity=${session?.id} elapsed=${session?.checkDeadlineElapsedMs} range=$period")
    }

    private fun send(key: String, text: String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString(key, text) })
    }
}
