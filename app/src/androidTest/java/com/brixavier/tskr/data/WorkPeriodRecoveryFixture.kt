package com.brixavier.tskr.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.model.*
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Test-only entry point used across ADB clock changes, reboots and APK replacement. */
@RunWith(AndroidJUnit4::class)
class WorkPeriodRecoveryFixture {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val args = InstrumentationRegistry.getArguments()
    private val scheduler = ReminderScheduler(context)
    private val end = AlarmPurpose.WORK_PERIOD_END
    private val prefix = "c04-platform-"

    @Test fun runPhase() = runBlocking {
        when (args.getString("phase")) {
            "seed" -> {
                val id = prefix + checkNotNull(args.getString("case"))
                val clock = Clock.systemDefaultZone()
                val boundary = LocalDateTime.now(clock).plusSeconds(checkNotNull(args.getString("seconds")).toLong())
                    .withNano(0)
                val range = WorkPeriod.Timed(boundary.minusMinutes(2), boundary)
                val dao = db.reminderDao()
                dao.insertOccurrence(ReminderOccurrence(id = id, title = id, date = "2037-01-01", time = "12:00"))
                val periods = db.workPeriodDao()
                assertEquals(WorkPeriodResult.Success, periods.configure(id, checkNotNull(periods.schedule(id)), range,
                    WorkPeriodReminderConfig(), clock, authorizeConversion = true))
                if (args.getString("case") == "zone") {
                    val result = dao.startActivitySession(id, 600_000L, ActivitySessionTime.now(context))
                    assertTrue(result is StartActivitySessionResult.Started)
                }
                assertTrue(scheduler.drain())
                report(id)
            }
            "inspect" -> report(prefix + checkNotNull(args.getString("case")))
            "cleanup" -> {
                for (name in listOf("zone", "future", "missed", "replace")) {
                    val dao = db.reminderDao()
                    dao.getOccurrenceById(prefix + name)?.let { dao.deleteOccurrence(it) }
                }
                assertTrue(scheduler.drain())
            }
            else -> error("Choose a fixture phase")
        }
    }

    private suspend fun report(id: String) {
        val row = checkNotNull(db.workPeriodDao().reminder(id, WorkPeriodReminderPurpose.END))
        val period = checkNotNull(db.workPeriodDao().get(id))
        val state = checkNotNull(db.alarmDao().state(end.name, id))
        val active = db.reminderDao().getActiveSession()
        val bundle = android.os.Bundle().apply {
            putString("fixture", "id=$id zone=${ZoneId.systemDefault()} range=$period local=${row.localTime} " +
                "epoch=${row.resolvedMs} generation=${state.generation} published=${state.published} " +
                "activity=${active?.id} elapsed=${active?.checkDeadlineElapsedMs}")
        }
        InstrumentationRegistry.getInstrumentation().sendStatus(0, bundle)
    }
}
