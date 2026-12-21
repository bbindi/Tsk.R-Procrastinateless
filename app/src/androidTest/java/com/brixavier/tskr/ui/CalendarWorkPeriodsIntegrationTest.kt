package com.brixavier.tskr.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.unit.dp

import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.bloc.PeriodSelection
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.*
import com.brixavier.tskr.scheduler.AlarmPurpose
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class CalendarWorkPeriodsIntegrationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val dao = db.reminderDao()
    private val editor = TaskEditor(db)
    private val periods = db.workPeriodDao()
    private val tasks = mutableListOf<Reminder>()
    private val fixturePlans = mutableListOf<Plan>()
    private val occurrences = mutableListOf<String>()
    private val month = YearMonth.now()
    private val day = month.atDay(10)

    @After fun removeSyntheticRows() = runBlocking {
        for (id in occurrences) dao.getOccurrenceById(id)?.let { dao.deleteOccurrence(it) }
        for (task in tasks) dao.deleteTemplateTransaction(task.id)
        for (plan in fixturePlans) dao.deletePlanTransaction(plan.id)
    }

    @Test fun productionReferenceShowsIntegratedRangesAndCompactAgenda() {
        runBlocking {
            addPeriod("Finalize bed design", WorkPeriod.DateOnly(day.minusDays(1), day.plusDays(2)), "",
                fixturePlan(PlanColor.BLUE))
            addPeriod("Research materials", WorkPeriod.DateOnly(day, day.plusDays(4)), "",
                fixturePlan(PlanColor.VIOLET))
            addPeriod("Compare quotes", WorkPeriod.DateOnly(day.plusDays(1), day.plusDays(2)), "",
                fixturePlan(PlanColor.TEAL))
            addPeriod("Pick up fasteners", WorkPeriod.DateOnly(day.minusDays(6), day.minusDays(6)), "")
            val ordinary = Reminder(title = "Review monthly expenses", date = day.toString(),
                time = "10:00", notifyDueNow = false)
            tasks.add(ordinary)
            dao.insertReminder(ordinary)
            val occurrence = ReminderOccurrence(templateId = ordinary.id, title = ordinary.title,
                date = ordinary.date, time = ordinary.time, notifyDueNow = false)
            dao.insertOccurrence(occurrence)
            occurrences.add(occurrence.id)
        }
        openCalendar().use {
            selectDate(day, 3)
            await(agenda("Finalize bed design"))
            compose.onNode(agenda("Research materials")).assertExists()
            compose.onNodeWithText("Review monthly expenses").assertExists()
            capture("reference")
        }
    }

    @Test fun productionGridShowsOverflowAndRoutesToTheExactOccurrence() {
        val lead = WorkPeriod.DateOnly(day.minusDays(1), day.plusDays(3))
        val overlays = (0..4).map { index -> WorkPeriod.DateOnly(day, day.plusDays(index.toLong())) }
        runBlocking {
            addPeriod("Shared Calendar title", lead, "Exact range bar target")
            overlays.forEachIndexed { index, range ->
                addPeriod("Overlap ${index + 1}", range, "Exact agenda target ${index + 1}")
            }
            val recurring = Reminder(title = "Recurring Calendar fixture", date = day.minusMonths(1).toString(),
                time = "11:00", recurrenceType = Reminder.RECURRENCE_DAILY, notifyDueNow = false)
            tasks.add(recurring)
            dao.insertReminder(recurring)
            val occurrence = ReminderOccurrence(templateId = recurring.id, title = recurring.title,
                date = day.toString(), time = recurring.time, nominalRecurrenceDate = day.toString(), notifyDueNow = false)
            dao.insertOccurrence(occurrence)
            occurrences.add(occurrence.id)
        }
        openCalendar().use {
            val rangeBar = hasContentDescription("Shared Calendar title, Work Period", substring = true)
            await(rangeBar)
            compose.onAllNodes(rangeBar).onFirst().performScrollTo().assertIsDisplayed()
            compose.onAllNodes(rangeBar).onFirst().performTouchInput { click() }
            await(hasText("Task Details"))
            compose.onNodeWithText("Exact range bar target").performScrollTo().assertIsDisplayed()
            goBack()

            val twelfth = day.plusDays(2)
            selectDate(twelfth, 4)
            val cell = compose.onNodeWithContentDescription(
                CalendarUtils.getDateCellContentDescription(twelfth, 4, true, twelfth == LocalDate.now()))
                .getUnclippedBoundsInRoot()
            val center = cell.left + (cell.right - cell.left) / 2
            val indicators = compose.onAllNodesWithTag("calendar-period-indicator", useUnmergedTree = true)
            val visibleOnDate = indicators.fetchSemanticsNodes().indices.count { index ->
                val bounds = indicators[index].getUnclippedBoundsInRoot()
                bounds.left <= center && bounds.right >= center &&
                    bounds.top >= cell.bottom - 1.dp && bounds.top < cell.bottom + 21.dp
            }
            val hiddenOnDate = 4 - visibleOnDate
            assertTrue(visibleOnDate in 1..3)
            compose.onNodeWithContentDescription("$hiddenOnDate more Work Periods on $twelfth").assertIsDisplayed()
            if (month == YearMonth.of(2026, 12)) {
                assertEquals(1, visibleOnDate)
                assertEquals(3, hiddenOnDate)
            }
            capture("grid")
            compose.onAllNodesWithTag("calendar-period-agenda").assertCountEquals(4)
            listOf("Shared Calendar title", "Overlap 3", "Overlap 4", "Overlap 5").forEach {
                compose.onNode(agenda(it)).assertExists()
            }
            scrollToAgendaEnd()
            assertAboveFloatingControls(compose.onNode(agenda("Overlap 5")))

            val dateDescription = CalendarUtils.getDateCellContentDescription(day, 7, false, day == LocalDate.now())
            await(hasContentDescription(dateDescription) or hasContentDescription(
                CalendarUtils.getDateCellContentDescription(day, 7, true, day == LocalDate.now())))
            val overflow = SemanticsMatcher("day overflow") { node ->
                node.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) {
                    emptyList()
                }.any { it.matches(Regex("[3-5] more Work Periods on $day")) }
            }
            compose.onNode(overflow).performScrollTo().performClick()
            await(hasText("7 tasks"))
            capture("agenda")
            compose.onNodeWithText("Recurring Calendar fixture").performScrollTo().assertIsDisplayed()
            for (index in 1..5) {
                compose.onNode(agenda("Overlap $index")).performScrollTo().assertIsDisplayed()
            }
            compose.onNode(agenda("Overlap 5")).performScrollTo().performClick()
            await(hasText("Task Details"))
            compose.onNodeWithText("Exact agenda target 5").performScrollTo().assertIsDisplayed()
            goBack()
            await(hasText("7 tasks"))
            scrollToAgendaEnd()
            val lastCard = compose.onNodeWithTag("calendar-point-agenda")
            assertAboveFloatingControls(lastCard)
            val toggle = compose.onNodeWithContentDescription("Complete Recurring Calendar fixture")
            assertAboveFloatingControls(toggle)
            capture("clearance")
            lastCard.performTouchInput { click() }
            await(hasText("Task Details"))
            goBack()
            scrollToAgendaEnd()
            toggle.performTouchInput { click() }
            awaitAbsent(hasText("Recurring Calendar fixture"))
            await(hasText("6 tasks"))
        }
    }

    @Test fun productionCalendarReactsToRangeEditSnoozeCompletionConversionAndDeletion() {
        val selection = WorkPeriod.DateOnly(day, day.plusDays(2))
        val last = month.atEndOfMonth()
        val next = last.plusDays(1)
        val ranged = WorkPeriod.DateOnly(last.minusDays(2), next.plusDays(2))
        val midnight = WorkPeriod.Timed(last.atTime(20, 0), next.atStartOfDay())
        val (progress, historical, convert) = runBlocking {
            val p = addPeriod("Session Calendar", selection, "")
            val h = addPeriod("Historical Calendar", ranged, "")
            val c = addPeriod("Convert Calendar", selection, "")
            addPeriod("Delete Calendar", selection, "")
            addPeriod("Midnight Calendar", midnight, "")
            Triple(p, h, c)
        }
        openCalendar().use {
            selectDate(last, 2)
            await(agenda("Midnight Calendar"))
            selectDate(month.atDay(3), 0)
            val session = runBlocking {
                val time = ActivitySessionTime.now(context)
                (dao.startActivitySession(progress, 25 * 60_000L, time) as StartActivitySessionResult.Started).session
            }
            selectDate(day, 3)
            await(agenda("Session Calendar"))
            val newRange = WorkPeriod.DateOnly(day.plusDays(1), day.plusDays(4))
            runBlocking {
                val target = checkNotNull(editor.target(progress))
                assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(target.template, target, true,
                    PeriodSelection(newRange, WorkPeriodReminderConfig(endTime = LocalTime.NOON)))))
            }
            awaitAbsent(agenda("Session Calendar"))
            selectDate(day.plusDays(1), 3)
            await(agenda("Session Calendar"))
            runBlocking {
                val before = periods.get(progress)
                val alarm = db.alarmDao()
                val kind = AlarmPurpose.WORK_PERIOD_END.name
                val deadline = System.currentTimeMillis() + 300_000
                alarm.snoozePeriod(kind, progress, deadline)
                assertEquals(deadline, alarm.state(kind, progress)?.legacySnoozeMs)
                assertEquals(before, periods.get(progress))
            }
            compose.onNode(agenda("Session Calendar")).assertExists()
            runBlocking {
                val target = checkNotNull(editor.target(convert))
                val point = target.template.copy(date = LocalDate.now().plusMonths(2).toString(), time = "10:30")
                assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(point, target, true, null, true)))
            }
            awaitAbsent(hasContentDescription("Convert Calendar, Work Period", substring = true))
            openAgenda("Delete Calendar")
            compose.onNodeWithContentDescription("Delete Task").performClick()
            compose.onNodeWithText("Delete").performClick()
            await(hasText("Your Schedule"))
            awaitAbsent(hasContentDescription("Delete Calendar, Work Period", substring = true))
            selectDate(last, 2)
            openAgenda("Historical Calendar")
            compose.onNodeWithText("Complete Task").performClick()
            await(hasText("Your Schedule"))
            compose.onNodeWithContentDescription("Next month").performScrollTo().performClick()
            await(agenda("Historical Calendar"))
            compose.onNode(agenda("Historical Calendar")).performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Historical Calendar, Work Period, ${workPeriodLabel(ranged)}, Completed")
                .assertExists()
            awaitAbsent(agenda("Midnight Calendar"))
            capture("continuation")
            runBlocking {
                assertEquals(session, dao.getActiveSession())
                assertEquals(ranged, periods.get(historical))
                val results = periods.observeCalendarPeriods(next.toString(), next.plusDays(6).toString()).first()
                assertEquals(setOf(historical), results.map { it.period.occurrenceId }.toSet())
            }
        }
    }

    private val noReminders get() = WorkPeriodReminderConfig(endEnabled = false)

    private suspend fun fixturePlan(color: PlanColor): String {
        val plan = Plan(name = "${color.displayName} Calendar fixture", color = color.name,
            colorSource = ColorSource.MANUAL.name)
        fixturePlans.add(plan)
        dao.insertPlan(plan)
        return plan.id
    }

    private suspend fun addPeriod(title: String, period: WorkPeriod, notes: String, planId: String? = null): String {
        val task = Reminder(title = title, date = month.atDay(3).toString(), time = "08:00",
            notes = notes, planId = planId)
        tasks.add(task)
        assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(task, null, false,
            PeriodSelection(period, noReminders))))
        return dao.getOccurrencesForTemplate(task.id).single().id.also(occurrences::add)
    }

    private fun openCalendar(): ActivityScenario<MainActivity> {
        context.getSharedPreferences("tsk_r_prefs", 0).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").apply()
        return ActivityScenario.launch(MainActivity::class.java).also {
            await(hasContentDescription("Calendar"))
            compose.onNodeWithContentDescription("Calendar").performClick()
            await(hasText("Your Schedule"))
        }
    }

    private fun agenda(title: String) = hasContentDescription("$title, Work Period", substring = true) and
        hasTestTag("calendar-period-agenda")

    private fun scrollToAgendaEnd() {
        compose.onNodeWithTag("calendar-scroll").performSemanticsAction(SemanticsActions.ScrollBy) {
            it(0f, 10_000f)
        }
        compose.waitForIdle()
    }

    private fun assertAboveFloatingControls(node: SemanticsNodeInteraction) {
        node.assertIsDisplayed().assertHasClickAction()
        val overlayTop = compose.onNodeWithTag("floating-navigation").getUnclippedBoundsInRoot().top
        assertTrue("Agenda action overlaps the floating controls",
            node.getUnclippedBoundsInRoot().bottom <= overlayTop - 6.dp)
    }

    private fun openAgenda(title: String) {
        compose.onNode(agenda(title)).performSemanticsAction(SemanticsActions.OnClick)
        await(hasText("Task Details"))
    }

    private fun selectDate(date: LocalDate, count: Int) {
        val today = date == LocalDate.now()
        val cell = hasContentDescription(CalendarUtils.getDateCellContentDescription(date, count, false, today)) or
            hasContentDescription(CalendarUtils.getDateCellContentDescription(date, count, true, today))
        await(cell)
        compose.onNode(cell).performScrollTo().performClick()
        val locale = context.resources.configuration.locales[0]
        val skeleton = if (date.year == LocalDate.now().year) "MMMEd" else "yMMMEd"
        val pattern = android.icu.text.DateTimePatternGenerator.getInstance(locale).getBestPattern(skeleton)
        await(hasTestTag("calendar-agenda-header") and
            hasAnyDescendant(hasText(date.format(DateTimeFormatter.ofPattern(pattern, locale)))))
    }

    private fun goBack() {
        compose.onNodeWithContentDescription("Back").performClick()
        await(hasText("Your Schedule"))
    }

    private fun await(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, 12_000)
    private fun awaitAbsent(matcher: SemanticsMatcher) = compose.waitUntilDoesNotExist(matcher, 12_000)

    private fun capture(name: String) {
        compose.waitForIdle()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(context.getExternalFilesDir(null), "c06-$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
