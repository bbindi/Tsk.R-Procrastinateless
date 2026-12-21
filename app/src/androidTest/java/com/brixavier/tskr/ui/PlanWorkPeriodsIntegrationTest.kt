package com.brixavier.tskr.ui

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import android.graphics.Bitmap

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.bloc.PeriodSelection
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.*
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalTime


@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class PlanWorkPeriodsIntegrationTest {
    init { android.util.Log.i("TskrPhase6Replay", "TEST_INSTANCE_ENTER pid=${Process.myPid()}") }
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    init { android.util.Log.i("TskrPhase6Replay", "ROOM_HANDLE_CREATED pid=${Process.myPid()}") }
    private val dao = db.reminderDao()
    private val editor = TaskEditor(db)
    private val today = LocalDate.now()
    private val plan = Plan(name = "D-01 Build My Bed", color = PlanColor.TEAL.name,
        colorSource = ColorSource.MANUAL.name)
    private val alternate = Plan(name = "D-01 Alternate")
    private val tasks = mutableListOf<Reminder>()
    private val occurrences = mutableListOf<String>()
    private val disabled = WorkPeriodReminderConfig(endEnabled = false)

    private var replayStarted = false

    @After fun removeFixtures() = runBlocking {
        occurrences.forEach { id -> dao.getOccurrenceById(id)?.let { dao.deleteOccurrence(it) } }
        tasks.forEach { dao.deleteTemplateTransaction(it.id) }
        dao.getUpcomingReminders().filter { it.title == "D-01 Created inside Plan" }
            .forEach { dao.deleteTemplateTransaction(it.id) }
        dao.deletePlanTransaction(plan.id)
        dao.deletePlanTransaction(alternate.id)
        if (replayStarted) {
            val remainingTasks = tasks.mapNotNull { dao.getReminderById(it.id)?.id }
            val remainingOccurrences = occurrences.mapNotNull { dao.getOccurrenceById(it)?.id }
            val remainingPlans = listOf(plan.id, alternate.id).mapNotNull { dao.getPlanById(it)?.id }
            val active = dao.getActiveSession()
            report("CLEANUP tasks=$remainingTasks occurrences=$remainingOccurrences plans=$remainingPlans active=$active")
            assertTrue(remainingTasks.isEmpty() && remainingOccurrences.isEmpty() && remainingPlans.isEmpty())
            assertNull(active)
        }
    }

    @Test fun productionPlanShowsMixedTasksAndKeepsPeriodOwnershipAcrossActions() {
        android.util.Log.i("TskrPhase6Replay", "TEST_BODY_ENTER_BEFORE_ROOM_OPEN pid=${Process.myPid()}")
        replayStarted = true
        runBlocking { inspectReplayDatabase() }
        val active = WorkPeriod.DateOnly(today.minusDays(1), today.plusDays(3))

        val overdue = WorkPeriod.DateOnly(today.minusDays(7), today.minusDays(2))
        val (occurrence, session, overdueOccurrence) = runBlocking {
            dao.insertPlan(alternate)
            dao.insertPlan(plan)
            add("D-01 Ordinary")
            val completed = add("D-01 Completed", WorkPeriod.DateOnly(today.minusDays(3), today.minusDays(1)))
            dao.completeOccurrenceTransaction(completed)
            add("D-01 Upcoming", WorkPeriod.Timed(today.plusDays(2).atTime(12, 0), today.plusDays(2).atTime(18, 0)))
            val unrelated = add("D-01 Overdue", overdue, "Exact overdue occurrence")
            val id = add("D-01 Active", active, "Exact active occurrence", WorkPeriodReminderConfig(endTime = LocalTime.NOON))
            report("FIXTURES firstPlan=${plan.id} alternatePlan=${alternate.id} " +
                "taskAndOccurrence=${tasks.zip(occurrences).map { (task, owner) -> "${task.title}:${task.id}/$owner" }}")
            replaySnapshot("B_AFTER_SAVE", id, unrelated)
            val started = dao.startActivitySession(id, 25 * 60_000L, ActivitySessionTime.now(context))
                as StartActivitySessionResult.Started
            replaySnapshot("C_AFTER_ACTIVITY_START", id, unrelated)
            Triple(id, started.session, unrelated)
        }
        context.getSharedPreferences("tsk_r_prefs", 0).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").apply()
        runBlocking { replaySnapshot("D_BEFORE_FOREGROUND", occurrence, overdueOccurrence) }
        ActivityScenario.launch(MainActivity::class.java).use {
            openPlan()
            await(hasText("1 of 5 completed"))
            runBlocking {
                replaySnapshot("D_AFTER_FOREGROUND_UI_READY", occurrence, overdueOccurrence)
                // Foreground recovery runs on IO. Observe its applied state without starting another drain.
                val applied = withTimeoutOrNull(2_000) {
                    while (true) {
                        val row = db.alarmDao().state(AlarmPurpose.WORK_PERIOD_END.name, occurrence)
                        val config = db.workPeriodDao().reminder(occurrence, WorkPeriodReminderPurpose.END)
                        if (row == null || (!row.dirty && config?.resolvedMs != null)) break
                        delay(50)
                    }
                    db.alarmDao().state(AlarmPurpose.WORK_PERIOD_END.name, occurrence)?.dirty == false
                }
                report("D_FOREGROUND_APPLIED_OBSERVED=$applied")
                replaySnapshot("D_AFTER_FOREGROUND_WAIT", occurrence, overdueOccurrence)
            }
            listOf("D-01 Ordinary", "D-01 Completed", "D-01 Upcoming", "D-01 Active", "D-01 Overdue").forEach {
                compose.onNodeWithText(it).assertExists()
            }
            listOf("Completed", "Upcoming", "In progress", "Overdue").forEach {
                compose.onNodeWithText("Work Period · $it").assertExists()
            }
            compose.onNodeWithText("Connected Tasks").performScrollTo()
            capture("before")

            openTask("D-01 Overdue")
            compose.onNodeWithText("Exact overdue occurrence").performScrollTo().assertIsDisplayed()
            back()
            runBlocking { replaySnapshot("E_BEFORE_UNRELATED_COMPLETION", occurrence, overdueOccurrence) }
            clickDescription("Complete D-01 Overdue")
            await(hasText("2 of 5 completed"))
            runBlocking { replaySnapshot("E_AFTER_UNRELATED_COMPLETION", occurrence, overdueOccurrence) }

            openTask("D-01 Active")
            runBlocking { replaySnapshot("F_ORIGINAL_LOOKUP", occurrence, overdueOccurrence) }
            val alarm = runBlocking { checkNotNull(db.alarmDao().state(AlarmPurpose.WORK_PERIOD_END.name, occurrence)) }
            report("F_ORIGINAL_NON_NULL_PASS ledger=$alarm")
            val originalConfig = runBlocking { db.workPeriodDao().reminders(occurrence) }
            val targetTemplate = tasks.single { it.title == "D-01 Active" }.id
            observePlatformAlarm("F_BEFORE_REASSIGNMENT", occurrence)
            choosePlan("Change Plan", alternate.name)
            awaitPlanMembership(occurrence, alternate.id)
            runBlocking { replaySnapshot("G_ALTERNATE_PLAN", occurrence, overdueOccurrence) }
            choosePlan("Change Plan", "No Plan")
            awaitPlanMembership(occurrence, null)
            runBlocking { replaySnapshot("G_UNASSIGNED", occurrence, overdueOccurrence) }
            choosePlan("Assign to Plan", plan.name)
            awaitPlanMembership(occurrence, plan.id)
            runBlocking {
                replaySnapshot("G_ORIGINAL_PLAN", occurrence, overdueOccurrence)
                assertEquals(active, db.workPeriodDao().get(occurrence))
                assertEquals(session, dao.getActiveSession())
                assertEquals(alarm, db.alarmDao().state(AlarmPurpose.WORK_PERIOD_END.name, occurrence))
                assertEquals(originalConfig, db.workPeriodDao().reminders(occurrence))
                assertEquals(targetTemplate, dao.getOccurrenceById(occurrence)?.templateId)
                assertEquals(occurrence, dao.getOccurrencesForTemplate(targetTemplate).single().id)
            }
            report("G_REASSIGNMENT_PASS")
            observePlatformAlarm("G_AFTER_REASSIGNMENT", occurrence)

            back()
            await(hasText("2 of 5 completed"))
            clickDescription("Complete D-01 Active")
            await(hasText("3 of 5 completed"))
            assertEquals(active, runBlocking { db.workPeriodDao().get(occurrence) })
            assertNull(runBlocking { dao.getActiveSession() })
            compose.onNodeWithText("Connected Tasks").performScrollTo()
            capture("after")

            compose.onNodeWithText("Add Connected Task").performScrollTo().performClick()
            compose.onNode(hasSetTextAction() and hasText("What needs to be done?"))
                .performTextReplacement("D-01 Created inside Plan")
            compose.onNode(hasText("Work Period") and hasClickAction()).performScrollTo().performClick()
            clickDescription("End reminder")
            compose.onNodeWithText("Schedule").performClick()
            await(hasText("3 of 6 completed"))
            val saved = runBlocking { dao.getUpcomingReminders().single { it.title == "D-01 Created inside Plan" } }
            assertEquals(plan.id, saved.planId)
            val created = runBlocking { dao.getOccurrencesForTemplate(saved.id).single() }
            assertEquals(plan.id, created.planId)
            assertNotNull(runBlocking { db.workPeriodDao().get(created.id) })
        }
    }

    @Test fun productionRangeEditReturnsToPlanAndUpdatesCalendar() {
        val oldRange = WorkPeriod.DateOnly(today.minusDays(1), today.plusDays(3))
        val newEnd = today.plusDays(5)
        val newRange = oldRange.copy(endInclusive = newEnd)
        val id = runBlocking {
            dao.insertPlan(plan)
            add("D-01 Edit range", oldRange)
        }
        context.getSharedPreferences("tsk_r_prefs", 0).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").apply()
        ActivityScenario.launch(MainActivity::class.java).use {
            openPlan()
            openTask("D-01 Edit range")
            compose.onNodeWithContentDescription("Edit Work Period").performClick()
            await(hasText("Save Changes"))
            compose.onNodeWithContentDescription("End date,", substring = true).performScrollTo()
                .performSemanticsAction(SemanticsActions.OnClick)
            chooseDateInPicker(newEnd)
            compose.onNodeWithText("Save Changes").performSemanticsAction(SemanticsActions.OnClick)
            await(hasText("Connected Tasks"))
            compose.onNodeWithText(compactPlanPeriodLabel(newRange, context.resources.configuration.locales[0])).assertExists()
            assertEquals(newRange, runBlocking { db.workPeriodDao().get(id) })
            assertEquals(plan.id, runBlocking { dao.getOccurrenceById(id)?.planId })
            back()
            compose.onNodeWithContentDescription("Calendar").performClick()
            await(hasText("Your Schedule"))
            await(hasContentDescription("D-01 Edit range, Work Period, ${workPeriodLabel(newRange)}, In progress"))
        }
    }

    private suspend fun inspectReplayDatabase() = db.withTransaction {
        val sql = db.openHelper.writableDatabase
        val triggers = sql.query("""
            SELECT name, sql FROM sqlite_master WHERE type = 'trigger'
            AND name LIKE 'alarm_period_config_%' ORDER BY name
        """.trimIndent()).use { rows ->
            buildMap { while (rows.moveToNext()) put(rows.getString(0), rows.getString(1)) }
        }
        val counts = listOf("reminder_occurrences", "work_period_reminders", "alarm_state").associateWith { table ->
            sql.query("SELECT count(*) FROM $table").use { rows -> rows.moveToFirst(); rows.getInt(0) }
        }
        val alarms = context.getSystemService(AlarmManager::class.java)
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val notifications = context.getSystemService(NotificationManager::class.java)
        report("A_DB schema=${sql.version} date=$today zone=${java.time.ZoneId.systemDefault()} " +
            "initialCounts=$counts effectiveExact=${alarms.canScheduleExactAlarms()} " +
            "exactAppOp=${appOps.unsafeCheckOpNoThrow("android:schedule_exact_alarm", Process.myUid(), context.packageName)} " +
            "notificationsEnabled=${notifications.areNotificationsEnabled()} " +
            "channels=${notifications.notificationChannels.map { it.id to it.importance }}")
        triggers.forEach { (name, definition) -> report("A_TRIGGER $name: $definition") }
        assertEquals(22, sql.version)
        assertTrue(triggers["alarm_period_config_insert"]?.contains("AFTER INSERT ON work_period_reminders") == true)
        assertTrue(counts.values.all { it == 0 })
        assertNull(dao.getActiveSession())
    }

    private suspend fun replaySnapshot(label: String, target: String, unrelated: String) = db.withTransaction {
        val sql = db.openHelper.writableDatabase
        val occurrence = dao.getOccurrenceById(target)
        val templateId = tasks.single { it.title == "D-01 Active" }.id
        val identity = AlarmIdentity(AlarmPurpose.WORK_PERIOD_END.name, target, AlarmPurpose.WORK_PERIOD_END)
        val ledgerQuery = SimpleSQLiteQuery("""
            SELECT kind, ownerId, generation, dirty, claimed, published, legacySnoozeMs FROM alarm_state
            WHERE ownerId IN (?, ?, ?) OR kind = 'WORK_PERIOD_END' ORDER BY kind, ownerId
        """.trimIndent(), arrayOf(target, templateId, unrelated))
        val ledger = sql.query(ledgerQuery).use { rows ->
            buildList {
                while (rows.moveToNext()) {
                    add((0 until rows.columnCount).joinToString("/") { rows.getString(it) ?: "null" })
                }
            }
        }
        val matching = ledger.count { it.startsWith("${identity.kind}/${identity.ownerId}/") }
        val endRows = ledger.count { it.startsWith("${identity.kind}/") }
        report("$label task=$templateId occurrence=$target plan=${occurrence?.planId} " +
            "range=${db.workPeriodDao().get(target)} eligibility=${db.workPeriodDao().owner(target)?.eligibility()} " +
            "configuration=${db.workPeriodDao().reminders(target)} identity=${identity.uri()} " +
            "matchingCount=$matching conflictingEndCount=${endRows - matching} ledger=$ledger " +
            "lookup=${db.alarmDao().state(identity.kind, target)} " +
            "activity=${dao.getActiveSession()} unrelated=${dao.getOccurrenceById(unrelated)}")
    }

    private fun observePlatformAlarm(label: String, occurrence: String) {
        val identity = AlarmIdentity(AlarmPurpose.WORK_PERIOD_END.name, occurrence, AlarmPurpose.WORK_PERIOD_END)
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction("com.brixavier.tskr.DELIVER_ALARM_V1")
            .setData(identity.uri())
        val tokenExists = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) != null
        report("$label PLATFORM identity=${identity.uri()} pendingIntentExists=$tokenExists")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        fun dump(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand(command)
        ).bufferedReader().use { it.readLines() }

        try {
            val intents = dump("dumpsys activity intents -a")
            val records = intents.mapIndexedNotNull { index, line ->
                if (!line.contains(occurrence) || !line.contains("WORK_PERIOD_END")) return@mapIndexedNotNull null
                val header = intents.take(index + 1).lastOrNull { it.contains("PendingIntentRecord{") }
                report("$label PLATFORM_INTENT $header | $line")
                header?.substringAfter("PendingIntentRecord{")?.substringBefore(' ')
            }.toSet()
            val alarms = dump("dumpsys alarm")
            val active = alarms.takeWhile { !it.contains("Alarm Stats:") && !it.contains("App Alarm history:") }
            active.forEachIndexed { index, line ->
                if (line.contains(occurrence) || records.any { line.contains("PendingIntentRecord{$it ") }) {
                    val details = active.subList((index - 4).coerceAtLeast(0), (index + 2).coerceAtMost(active.size))
                    report("$label PLATFORM_MATCH ${details.joinToString(" | ")}")
                }
            }
            report("$label PLATFORM_DUMP matchedIntentRecords=${records.size} " +
                "matchingAlarmLines=${active.count { line -> line.contains(occurrence) || records.any { line.contains("PendingIntentRecord{$it ") } }}")
        } catch (failure: Exception) {
            report("$label PLATFORM_DUMP_UNAVAILABLE $failure")
        }
    }

    private fun report(message: String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply {
            putString("phase6_replay", "time=${Instant.now()} $message")
        })
    }

    private suspend fun add(title: String, period: WorkPeriod? = null, notes: String = "",
                            config: WorkPeriodReminderConfig = disabled): String {
        val task = Reminder(title = title, date = today.toString(), time = "11:00", planId = plan.id,
            notes = notes, notifyDueNow = false)
        tasks.add(task)
        assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(task, null, false,
            period?.let { PeriodSelection(it, config) })))
        return dao.getOccurrencesForTemplate(task.id).single().id.also(occurrences::add)
    }

    private fun choosePlan(action: String, destination: String) {
        compose.onNodeWithText(action).performScrollTo().performClick()
        compose.onNode(hasText(destination) and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("Save Plan").performClick()
    }

    private fun awaitPlanMembership(id: String, planId: String?) = compose.waitUntil(8_000) {
        runBlocking { dao.getOccurrenceById(id)?.planId == planId }
    }

    private fun openPlan() {
        await(hasContentDescription("Plans"))
        compose.onNodeWithContentDescription("Plans").performClick()
        compose.onNodeWithText(plan.name).performScrollTo().performClick()
        await(hasText("Connected Tasks"))
    }

    private fun openTask(title: String) {
        compose.onNodeWithText(title).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        await(hasText("Task Details"))
    }

    private fun back() = compose.onNodeWithContentDescription("Back").performClick()
    private fun clickDescription(label: String) = compose.onNodeWithContentDescription(label).performScrollTo().performClick()
    private fun await(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, 12_000)

    // The emulator date dialog is a native window over the Compose task sheet.
    private fun chooseDateInPicker(date: LocalDate) {
        compose.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val screenshot = checkNotNull(automation.takeScreenshot())
        fun tap(x: Int, y: Int) {
            val screenX = x * screenshot.width / 1080
            val screenY = y * screenshot.height / 2280
            val descriptor = automation.executeShellCommand("input tap $screenX $screenY")
            android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
        }
        val cell = date.withDayOfMonth(1).dayOfWeek.value % 7 + date.dayOfMonth - 1
        tap(144 + (cell % 7) * 132, 1040 + (cell / 7) * 132)
        tap(938, 1833)
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(context.getExternalFilesDir(null), "d01-$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
