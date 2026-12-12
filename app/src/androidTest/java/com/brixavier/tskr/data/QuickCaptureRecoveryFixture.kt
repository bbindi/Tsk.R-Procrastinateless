package com.brixavier.tskr.data

import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.bloc.FirstTaskSchedule
import com.brixavier.tskr.bloc.QuickCaptureRequest
import com.brixavier.tskr.bloc.QuickCaptureResult
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Deliberately keeps synthetic records between separate adb invocations on a disposable AVD. */
@RunWith(AndroidJUnit4::class)
class QuickCaptureRecoveryFixture {
    @Test fun recoveryPhase() = runBlocking<Unit> {
        val arguments = InstrumentationRegistry.getArguments()
        val phase = arguments.getString("quickCaptureRecovery")
        assumeTrue("Supply a recovery phase", phase != null)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = ReminderDatabase.getDatabase(context)
        val dao = database.reminderDao()
        val scheduler = ReminderScheduler(context, database)
        val editor = TaskEditor(database)
        val pendingId = "r01-recovery-capture"
        val controlId = "r01-recovery-control"

        when (phase) {
            "seed" -> {
                assertTrue(editor.capture(QuickCaptureRequest("R01 Unscheduled", pendingId)) is QuickCaptureResult.Created)
                val control = editor.capture(QuickCaptureRequest("R01 Scheduled control", controlId)) as QuickCaptureResult.Created
                val local = LocalDateTime.now().plusDays(2).withSecond(0).withNano(0)
                assertEquals(WorkPeriodResult.Success, editor.firstSchedule(
                    FirstTaskSchedule(control.occurrenceId, local.toLocalDate(), local.toLocalTime(), notifyDueNow = true)
                ))
                assertTrue(scheduler.drain())
            }
            "inspect" -> Unit
            "cleanup" -> {
                dao.deleteTemplateTransaction(pendingId)
                dao.deleteTemplateTransaction(controlId)
                assertTrue(scheduler.drain())
                return@runBlocking
            }
            else -> error("Unknown recovery phase")
        }

        val pendingTask = checkNotNull(dao.getReminderById(pendingId))
        val pending = dao.getOccurrencesForTemplate(pendingId).single()
        val control = dao.getOccurrencesForTemplate(controlId).single()
        assertEquals(listOf(pendingId), dao.observePendingUnscheduledTasks().first().map { it.taskId })
        assertNull(pendingTask.date)
        assertNull(pendingTask.time)
        assertNull(database.alarmDao().state("template", pendingId))
        assertNull(database.alarmDao().state("occurrence", pending.id))
        assertNotNull(database.alarmDao().state("occurrence", control.id))
        val epoch = LocalDateTime.parse(checkNotNull(control.date) + "T" + checkNotNull(control.time))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply {
            putString("quickCaptureRecovery", "phase=$phase capture=$pendingId occurrence=${pending.id} " +
                "capturedAt=${pendingTask.createdAtMs} control=${control.id} epoch=$epoch purpose=${AlarmPurpose.DUE}")
        })
    }
}
