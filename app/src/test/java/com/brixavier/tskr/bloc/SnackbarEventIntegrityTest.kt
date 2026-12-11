package com.brixavier.tskr.bloc

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.data.ReminderDao
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.scheduler.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class SnackbarEventIntegrityTest {

    private lateinit var context: Context
    private lateinit var db: ReminderDatabase
    private lateinit var dao: ReminderDao
    private lateinit var bloc: ReminderBloc

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.reminderDao()
        bloc = ReminderBloc(dao, ReminderScheduler(context), context, db.workPeriodDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun awaitCondition(predicate: () -> Boolean) {
        repeat(60) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(15)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun r01_ac01_ac02_sequentialCompletionsProduceDistinctEventIdsAndUndoTargetsNewestPlanOnly() = runBlocking {
        val planA = Plan(id = "plan-a", name = "Plan A")
        val planB = Plan(id = "plan-b", name = "Plan B")
        dao.insertPlan(planA)
        dao.insertPlan(planB)
        awaitCondition { bloc.state.value?.plans?.size == 2 }

        // Complete Plan A
        bloc.onEvent(ReminderEvent.CompletePlan(planA.id))
        awaitCondition {
            val n = bloc.state.value?.activeNotification
            n != null && (n.action as? UserNotificationAction.UndoPlanCompletion)?.planId == planA.id
        }
        val notifA = bloc.state.value!!.activeNotification!!
        assertEquals("Plan completed", notifA.message)
        assertEquals("Undo", notifA.actionLabel)

        // Complete Plan B before Plan A's snackbar expires (identical message text, distinct eventId)
        bloc.onEvent(ReminderEvent.CompletePlan(planB.id))
        awaitCondition {
            val n = bloc.state.value?.activeNotification
            n != null && n.eventId != notifA.eventId
        }
        val notifB = bloc.state.value!!.activeNotification!!
        assertNotEquals(notifA.eventId, notifB.eventId)
        assertEquals("Plan completed", notifB.message)
        assertEquals(planB.id, (notifB.action as UserNotificationAction.UndoPlanCompletion).planId)

        // R01-AC07: Consuming old notifA must NOT clear newer notifB
        bloc.onEvent(ReminderEvent.ConsumeUserNotification(notifA.eventId))
        awaitCondition { true }
        assertEquals(notifB.eventId, bloc.state.value?.activeNotification?.eventId)

        // Execute Undo for notifB -> ONLY Plan B reopens; Plan A remains completed
        bloc.onEvent(ReminderEvent.ExecuteNotificationAction(notifB.eventId, notifB.action!!))
        awaitCondition { bloc.state.value?.plans?.first { it.id == planB.id }?.isActive() == true }
        assertTrue(bloc.state.value!!.plans.first { it.id == planA.id }.isCompleted())
        assertTrue(bloc.state.value!!.plans.first { it.id == planB.id }.isActive())
    }

    @Test
    fun r01_ac03_ac04_ac05_ac06_unrelatedMessagesAndErrorsNeverInheritUndoMetadata() = runBlocking {
        val planA = Plan(id = "plan-a", name = "Plan A")
        val planC = Plan(id = "plan-c", name = "Plan C")
        dao.insertPlan(planA)
        dao.insertPlan(planC)
        awaitCondition { bloc.state.value?.plans?.size == 2 }

        bloc.onEvent(ReminderEvent.CompletePlan(planA.id))
        awaitCondition { bloc.state.value?.activeNotification?.actionLabel == "Undo" }

        // R01-AC03: Create another plan -> no Undo leaked
        bloc.onEvent(ReminderEvent.AddPlan(id = "plan-new", name = "New Plan"))
        awaitCondition { bloc.state.value?.activeNotification?.message == "Plan created successfully." }
        assertNull(bloc.state.value?.activeNotification?.actionLabel)
        assertNull(bloc.state.value?.activeNotification?.action)
        assertNull(bloc.state.value?.undoPlanId)

        // Complete another plan, then update -> no Undo leaked (R01-AC04)
        bloc.onEvent(ReminderEvent.CompletePlan(planC.id))
        awaitCondition { bloc.state.value?.activeNotification?.actionLabel == "Undo" }
        bloc.onEvent(ReminderEvent.UpdatePlan(planC.copy(name = "Plan C Updated")))
        awaitCondition { bloc.state.value?.activeNotification?.message == "Plan updated." }
        assertNull(bloc.state.value?.activeNotification?.actionLabel)
        assertNull(bloc.state.value?.activeNotification?.action)

        // Complete again, then add reminder -> no Undo leaked (R01-AC05)
        bloc.onEvent(ReminderEvent.CompletePlan("plan-new"))
        awaitCondition { bloc.state.value?.activeNotification?.actionLabel == "Undo" }
        bloc.onEvent(ReminderEvent.AddReminder(title = "Task 1", date = "2026-12-20", time = "10:00"))
        awaitCondition { bloc.state.value?.activeNotification?.message == "Task scheduled successfully." }
        assertNull(bloc.state.value?.activeNotification?.actionLabel)
        assertNull(bloc.state.value?.activeNotification?.action)

        // Trigger error -> no Undo leaked (R01-AC06)
        bloc.onEvent(ReminderEvent.CompletePlan("non-existent"))
        awaitCondition { bloc.state.value?.activeNotification?.isError == true }
        assertNull(bloc.state.value?.activeNotification?.actionLabel)
        assertNull(bloc.state.value?.activeNotification?.action)
    }

    @Test
    fun r01_ac08_ac09_staleAndRepeatedUndoCannotReverseNewerCompletion() = runBlocking {
        val plan = Plan(id = "plan-cycle", name = "Cycle Plan")
        dao.insertPlan(plan)
        awaitCondition { bloc.state.value?.plans?.size == 1 }

        // 1st completion
        bloc.onEvent(ReminderEvent.CompletePlan(plan.id))
        awaitCondition { bloc.state.value?.plans?.first { it.id == plan.id }?.isCompleted() == true }
        val firstNotif = bloc.state.value!!.activeNotification!!
        val firstUndoAction = firstNotif.action as UserNotificationAction.UndoPlanCompletion

        // Reopen, wait 5ms so next completion gets a distinct timestamp, then complete a 2nd time
        bloc.onEvent(ReminderEvent.ReopenPlan(plan.id))
        awaitCondition { bloc.state.value?.plans?.first { it.id == plan.id }?.isActive() == true }
        delay(5)
        bloc.onEvent(ReminderEvent.CompletePlan(plan.id))
        awaitCondition { bloc.state.value?.plans?.first { it.id == plan.id }?.isCompleted() == true }
        val secondCompletedAt = bloc.state.value!!.plans.first { it.id == plan.id }.completedAtMs
        assertNotEquals(firstUndoAction.expectedCompletedAtMs, secondCompletedAt)

        // Obsolete 1st Undo must NOT reverse the 2nd completion
        bloc.onEvent(ReminderEvent.ExecuteNotificationAction(firstNotif.eventId, firstUndoAction))
        delay(80)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(bloc.state.value!!.plans.first { it.id == plan.id }.isCompleted())

        // Valid 2nd Undo reopens once; repeating it is idempotent
        val secondNotif = bloc.state.value!!.activeNotification!!
        bloc.onEvent(ReminderEvent.ExecuteNotificationAction(secondNotif.eventId, secondNotif.action!!))
        awaitCondition { bloc.state.value?.plans?.first { it.id == plan.id }?.isActive() == true }
        assertFalse(bloc.state.value!!.plans.first { it.id == plan.id }.isCompleted())

        // Repeat same eventId -> no error, remains active
        bloc.onEvent(ReminderEvent.ExecuteNotificationAction(secondNotif.eventId, secondNotif.action!!))
        delay(50)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(bloc.state.value!!.plans.first { it.id == plan.id }.isActive())
    }
}
