package com.brixavier.tskr.data

import android.app.AlarmManager
import android.content.Context
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.bloc.PeriodSelection
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.model.*
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import androidx.room.Room
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkPeriodEndLedgerDiagnosticTest {
    @Test fun productionSaveMaterializesEndLedgerBeforeReconciliation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clock = Clock.fixed(Instant.parse("2027-01-05T09:00:00Z"), ZoneOffset.UTC)
        val time = ActivitySessionTime(clock.millis(), 1_000L, 1)
        val db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
        try {
            val alarm = shadowOf(context.getSystemService(AlarmManager::class.java))
            diagnose(db, context, clock, time, ::println) { identity, epoch ->
                val matches = alarm.scheduledAlarms.filter { entry ->
                    shadowOf(entry.operation).savedIntent.data == identity.uri()
                }
                println("SHADOW_REGISTRATION identity=${identity.uri()} times=${matches.map { it.triggerAtTime }}")
                assertEquals(listOf(epoch), matches.map { it.triggerAtTime })
            }
            assertTrue(alarm.scheduledAlarms.isEmpty())
            println("SHADOW_ALARM_CLEANUP_PASS")
        } finally {
            db.close()
        }
    }
}

private suspend fun diagnose(
    db: ReminderDatabase,
    context: Context,
    clock: Clock,
    time: ActivitySessionTime,
    report: (String) -> Unit,
    observeRegistration: (AlarmIdentity, Long) -> Unit
) {
    val dao = db.reminderDao()
    val sql = db.openHelper.writableDatabase
    val range = WorkPeriod.DateOnly(LocalDate.now(clock).minusDays(1), LocalDate.now(clock).plusDays(3))
    val task = Reminder(id = "phase6-end-task", title = "Synthetic END ledger", date = LocalDate.now(clock).toString(),
        time = "11:00", planId = "phase6-end-plan-a", notifyDueNow = false, notify7Days = false, notify24Hours = false)
    val first = Plan(id = checkNotNull(task.planId), name = "Synthetic Plan A")
    val second = Plan(id = "phase6-end-plan-b", name = "Synthetic Plan B")
    val config = WorkPeriodReminderConfig(endEnabled = true, endTime = LocalTime.NOON)
    val expectedLocal = range.endInclusive.atTime(LocalTime.NOON)
    val expectedEpoch = expectedLocal.atZone(clock.zone).toInstant().toEpochMilli()
    val purpose = AlarmPurpose.WORK_PERIOD_END
    val scheduler = ReminderScheduler(context, db, { time }, { clock.zone }, { clock.millis() })
    check(expectedEpoch > clock.millis())

    val triggers = sql.query("""
        SELECT name, sql FROM sqlite_master WHERE type = 'trigger'
        AND name LIKE 'alarm_period_config_%' ORDER BY name
    """.trimIndent()).use { rows ->
        buildMap { while (rows.moveToNext()) put(rows.getString(0), rows.getString(1)) }
    }
    report("schema=${sql.version} clock=${clock.instant()} zone=${clock.zone} fixture=$range END=$expectedLocal epoch=$expectedEpoch")
    triggers.forEach { (name, definition) -> report("trigger $name = $definition") }
    assertEquals(22, sql.version)
    val insert = triggers["alarm_period_config_insert"]
    assertNotNull("Production insert trigger is missing", insert)
    assertTrue(checkNotNull(insert).contains("AFTER INSERT ON work_period_reminders"))
    assertTrue(dao.getOccurrencesForTemplate(task.id).isEmpty())
    assertNull(dao.getReminderById(task.id))
    assertNull(dao.getPlanById(first.id))
    assertNull(dao.getPlanById(second.id))
    assertNull(dao.getActiveSession())
    report("fixture initially absent")

    var occurrence: ReminderOccurrence? = null
    try {
        dao.insertPlan(first)
        dao.insertPlan(second)
        val save = TaskEditor(db) { clock }.save(TaskEditorSave(task, null, false, PeriodSelection(range, config)))
        report("save=$save")
        assertEquals(WorkPeriodResult.Success, save)
        val committed = dao.getOccurrencesForTemplate(task.id).single()
        occurrence = committed
        val id = committed.id
        val identity = AlarmIdentity(purpose.name, id, purpose)
        val ownerQuery = "SELECT kind || ':' || ownerId FROM alarm_state WHERE ownerId IN (?, ?) ORDER BY kind, ownerId"
        fun fixtureKinds() = sql.query(SimpleSQLiteQuery(ownerQuery, arrayOf(id, task.id))).use { rows ->
            buildList { while (rows.moveToNext()) add(rows.getString(0)) }
        }
        suspend fun snapshot(stage: String): AlarmState? {
            val period = db.workPeriodDao().get(id)
            val owner = db.workPeriodDao().owner(id)
            val configured = db.workPeriodDao().reminders(id)
            val row = db.alarmDao().state(purpose.name, id)
            report("$stage task=${task.id} occurrence=$id plan=${dao.getOccurrenceById(id)?.planId} " +
                "eligibility=${owner?.eligibility()} range=$period reminders=$configured ledger=$row fixtureKinds=${fixtureKinds()}")
            return row
        }

        val savedLedger = snapshot("AFTER_SAVE_BEFORE_RECONCILIATION")
        assertEquals(task.id, committed.templateId)
        assertEquals(first.id, committed.planId)
        assertEquals(range, db.workPeriodDao().get(id))
        assertEquals(expectedLocal, db.workPeriodDao().schedule(id)?.reminders?.get(WorkPeriodReminderPurpose.END))
        assertTrue("Save-time ledger missing or not dirty", savedLedger?.dirty == true)
        assertEquals(0, checkNotNull(savedLedger).claimed)
        assertEquals(0, savedLedger.published)
        assertEquals(1, fixtureKinds().count { it.startsWith("${purpose.name}:") })

        val started = dao.startActivitySession(id, 25 * 60_000L, time) as StartActivitySessionResult.Started
        assertEquals(savedLedger, snapshot("AFTER_ACTIVITY_START_BEFORE_RECONCILIATION"))
        val drained = scheduler.drain()
        val applied = snapshot("AFTER_RECONCILIATION")
        report("drain=$drained")
        observeRegistration(identity, expectedEpoch)
        assertTrue("Existing reconciliation left dirty work", drained)
        assertNotNull(applied)
        assertFalse(checkNotNull(applied).dirty)
        assertEquals(expectedEpoch, db.workPeriodDao().reminder(id, WorkPeriodReminderPurpose.END)?.resolvedMs)
        val resolvedEnd = db.workPeriodDao().reminder(id, WorkPeriodReminderPurpose.END)

        for (destination in listOf(second.id, null, first.id)) {
            val source = dao.getOccurrenceById(id)?.planId
            assertTrue(dao.changeWorkPeriodPlan(id, source, destination))
            assertEquals(destination, dao.getReminderById(task.id)?.planId)
            assertEquals(committed.copy(planId = destination), dao.getOccurrenceById(id))
            assertEquals(range, db.workPeriodDao().get(id))
            assertEquals(started.session, dao.getActiveSession())
            assertEquals(resolvedEnd, db.workPeriodDao().reminder(id, WorkPeriodReminderPurpose.END))
            assertEquals(applied, snapshot("AFTER_REASSIGNMENT"))
            assertEquals(1, fixtureKinds().count { it.startsWith("${purpose.name}:") })
        }
        observeRegistration(identity, expectedEpoch)
        report("REASSIGNMENT_PASS first -> second -> none -> first")
    } finally {
        occurrence?.let { dao.deleteTemplateTransaction(task.id) }
        dao.deletePlanTransaction(first.id)
        dao.deletePlanTransaction(second.id)
        scheduler.drain()
        assertNull(dao.getReminderById(task.id))
        assertNull(dao.getPlanById(first.id))
        assertNull(dao.getPlanById(second.id))
        assertNull(dao.getActiveSession())
        occurrence?.let { assertNull(db.alarmDao().state(purpose.name, it.id)) }
        report("FIXTURE_CLEANUP_PASS")
    }
}
