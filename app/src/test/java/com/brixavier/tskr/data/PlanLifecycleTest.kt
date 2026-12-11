package com.brixavier.tskr.data

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.bloc.ReminderBloc
import com.brixavier.tskr.bloc.ReminderEvent
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.PlanNoteSection
import com.brixavier.tskr.model.PlanStatus
import com.brixavier.tskr.model.PlanStep
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.ui.buildIncompletePlanWarning
import com.brixavier.tskr.ui.formatPlanCompletionDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlanLifecycleTest {

    private lateinit var context: Context
    private lateinit var db: ReminderDatabase
    private lateinit var dao: ReminderDao

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.reminderDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun newPlan_defaultsToActiveWithNullCompletionTimestamp() {
        val plan = Plan(name = "Wedding Plan")
        assertEquals(Plan.STATUS_ACTIVE, plan.status)
        assertEquals(PlanStatus.ACTIVE, plan.getPlanStatus())
        assertTrue(plan.isActive())
        assertFalse(plan.isCompleted())
        assertNull(plan.completedAtMs)
    }

    @Test
    fun completeAndReopenPlanTransaction_transitionsAndPreservesAllAssociatedData() = runBlocking {
        val plan = Plan(id = "plan-wedding", name = "Test Wedding Plan", description = "Big day")
        dao.insertPlan(plan)

        val step1 = PlanStep(id = "step-1", planId = plan.id, text = "Book venue", isCompleted = true, sortOrder = 0)
        val step2 = PlanStep(id = "step-2", planId = plan.id, text = "Send invites", isCompleted = false, sortOrder = 1)
        dao.insertSteps(listOf(step1, step2))

        val note = PlanNoteSection(id = "note-1", planId = plan.id, title = "Notes", content = "Caterer contact info")
        dao.insertNoteSection(note)

        val task = Reminder(
            id = "task-1",
            title = "Pay deposit",
            date = "2026-12-20",
            time = "10:00",
            isActive = true,
            planId = plan.id
        )
        val occ = ReminderOccurrence(
            id = "occ-1",
            templateId = task.id,
            title = task.title,
            date = task.date,
            time = task.time,
            status = ReminderOccurrence.STATUS_PENDING,
            planId = plan.id
        )
        dao.insertReminder(task)
        dao.insertOccurrence(occ)

        // Complete plan
        val completionTs = 1765000000000L
        val completed = dao.completePlanTransaction(plan.id, completedAtMs = completionTs)
        assertNotNull(completed)
        assertEquals(Plan.STATUS_COMPLETED, completed!!.status)
        assertEquals(completionTs, completed.completedAtMs)
        assertTrue(completed.isCompleted())

        // Verify Active and Completed queries filter properly
        val activePlans = dao.getActivePlansFlow().first()
        val completedPlans = dao.getCompletedPlansFlow().first()
        assertTrue(activePlans.none { it.id == plan.id })
        assertEquals(listOf(plan.id), completedPlans.map { it.id })

        // Verify steps, notes, and connected tasks were NOT auto-completed or deleted
        val savedSteps = dao.getStepsForPlan(plan.id)
        assertEquals(2, savedSteps.size)
        assertTrue(savedSteps.first { it.id == "step-1" }.isCompleted)
        assertFalse(savedSteps.first { it.id == "step-2" }.isCompleted)

        val savedNotes = dao.getNoteSectionsForPlan(plan.id)
        assertEquals(1, savedNotes.size)
        assertEquals("Caterer contact info", savedNotes.first().content)

        val savedTask = dao.getReminderById(task.id)
        assertNotNull(savedTask)
        assertTrue(savedTask!!.isActive)
        assertEquals(plan.id, savedTask.planId)

        val savedOcc = dao.getOccurrenceById(occ.id)
        assertNotNull(savedOcc)
        assertTrue(savedOcc!!.isPending())

        // Reopen plan
        val reopened = dao.reopenPlanTransaction(plan.id)
        assertNotNull(reopened)
        assertEquals(Plan.STATUS_ACTIVE, reopened!!.status)
        assertNull(reopened.completedAtMs)
        assertTrue(reopened.isActive())

        assertEquals(listOf(plan.id), dao.getActivePlansFlow().first().map { it.id })
        assertTrue(dao.getCompletedPlansFlow().first().isEmpty())

        // Progress and tasks still intact after reopen
        assertEquals(2, dao.getStepsForPlan(plan.id).size)
        assertTrue(dao.getReminderById(task.id)!!.isActive)
    }

    @Test
    fun completeAndReopenPlanTransaction_areIdempotent() = runBlocking {
        val plan = Plan(id = "plan-idem", name = "Idempotent Plan")
        dao.insertPlan(plan)

        val ts1 = 1765000001000L
        val ts2 = 1765000009000L

        val firstComplete = dao.completePlanTransaction(plan.id, completedAtMs = ts1)
        val secondComplete = dao.completePlanTransaction(plan.id, completedAtMs = ts2)
        assertEquals(ts1, firstComplete?.completedAtMs)
        assertEquals(ts1, secondComplete?.completedAtMs)
        assertEquals(Plan.STATUS_COMPLETED, dao.getPlanById(plan.id)?.status)

        val firstReopen = dao.reopenPlanTransaction(plan.id)
        val secondReopen = dao.reopenPlanTransaction(plan.id)
        assertEquals(Plan.STATUS_ACTIVE, firstReopen?.status)
        assertNull(firstReopen?.completedAtMs)
        assertEquals(Plan.STATUS_ACTIVE, secondReopen?.status)
        assertNull(secondReopen?.completedAtMs)
    }

    @Test
    fun completedPlansFlow_sortsByCompletionTimestampNewestFirst() = runBlocking {
        val p1 = Plan(id = "p1", name = "Older Completed", createdAtMs = 1000L)
        val p2 = Plan(id = "p2", name = "Newest Completed", createdAtMs = 500L)
        val p3 = Plan(id = "p3", name = "Still Active", createdAtMs = 2000L)
        dao.insertPlan(p1)
        dao.insertPlan(p2)
        dao.insertPlan(p3)

        dao.completePlanTransaction("p1", completedAtMs = 5000L)
        dao.completePlanTransaction("p2", completedAtMs = 9000L)

        val completed = dao.getCompletedPlansFlow().first()
        assertEquals(listOf("p2", "p1"), completed.map { it.id })

        val active = dao.getActivePlansFlow().first()
        assertEquals(listOf("p3"), active.map { it.id })
    }

    @Test
    fun planWithZeroSteps_canBeCompletedAndReopened() = runBlocking {
        val plan = Plan(id = "plan-empty", name = "Zero Steps Plan")
        dao.insertPlan(plan)

        val completed = dao.completePlanTransaction(plan.id, completedAtMs = 1765000000000L)
        assertNotNull(completed)
        assertTrue(completed!!.isCompleted())

        val reopened = dao.reopenPlanTransaction(plan.id)
        assertNotNull(reopened)
        assertTrue(reopened!!.isActive())
    }

    @Test
    fun reminderBloc_completeAndReopenPlan_updatesStateAndHandlesMissingPlanFailure() = runBlocking {
        val bloc = ReminderBloc(dao, ReminderScheduler(context), context, db.workPeriodDao())
        val plan = Plan(id = "plan-bloc", name = "Bloc Test Plan")
        dao.insertPlan(plan)

        suspend fun awaitCondition(predicate: () -> Boolean) {
            repeat(50) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                if (predicate()) return
                delay(20)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        awaitCondition { bloc.state.value?.plans?.any { it.id == plan.id } == true }

        bloc.onEvent(ReminderEvent.CompletePlan(plan.id))
        awaitCondition { bloc.state.value?.plans?.firstOrNull { it.id == plan.id }?.isCompleted() == true && bloc.state.value?.userMessage == "Plan completed" }

        val completedState = bloc.state.value
        assertNotNull(completedState)
        assertTrue(completedState!!.plans.first { it.id == plan.id }.isCompleted())
        assertEquals("Plan completed", completedState.userMessage)
        assertEquals("Undo", completedState.userMessageActionLabel)
        assertEquals(plan.id, completedState.undoPlanId)
        assertNull(completedState.errorMessage)

        bloc.onEvent(ReminderEvent.ReopenPlan(plan.id))
        awaitCondition { bloc.state.value?.plans?.firstOrNull { it.id == plan.id }?.isActive() == true && bloc.state.value?.userMessage == "Plan reopened" }

        val reopenedState = bloc.state.value
        assertTrue(reopenedState!!.plans.first { it.id == plan.id }.isActive())
        assertEquals("Plan reopened", reopenedState.userMessage)
        assertNull(reopenedState.undoPlanId)

        // Failure case: non-existent plan ID must NOT falsely report success
        bloc.onEvent(ReminderEvent.ClearUserMessage)
        awaitCondition { bloc.state.value?.userMessage == null }
        bloc.onEvent(ReminderEvent.CompletePlan("missing-plan-id"))
        awaitCondition { bloc.state.value?.errorMessage != null }

        val errorState = bloc.state.value
        assertNull(errorState?.userMessage)
        assertNotNull(errorState?.errorMessage)
    }

    @Test
    fun incompletePlanWarning_formatsStepsAndTasksAccurately() {
        assertNull(buildIncompletePlanWarning(0, 0))
        assertEquals(
            "This plan contains 1 unfinished step. Completing the plan will not automatically complete them.",
            buildIncompletePlanWarning(1, 0)
        )
        assertEquals(
            "This plan contains 2 unfinished steps and 1 incomplete connected task. Completing the plan will not automatically complete them.",
            buildIncompletePlanWarning(2, 1)
        )
        assertEquals(
            "This plan contains 3 incomplete connected tasks. Completing the plan will not automatically complete them.",
            buildIncompletePlanWarning(0, 3)
        )
    }

    @Test
    fun formatPlanCompletionDate_handlesNullAndValidTimestamp() {
        assertNull(formatPlanCompletionDate(null))
        assertNull(formatPlanCompletionDate(0L))
        assertNotNull(formatPlanCompletionDate(1765000000000L))
    }
}
