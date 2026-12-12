package com.brixavier.tskr.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.brixavier.tskr.engine.RecurrenceEngine
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionOutcome
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ActivitySessionToken
import com.brixavier.tskr.model.ChangeActivitySessionResult
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.PlanNoteSection
import com.brixavier.tskr.model.PlanProgress
import com.brixavier.tskr.model.PlanStep
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.StartActivitySessionResult
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

data class PendingUnscheduledTask(
    val taskId: String,
    val occurrenceId: String,
    val title: String,
    val createdAtMs: Long?,
    val planId: String?
)

class WorkPeriodRecurrenceConflict : IllegalStateException("Work Periods require a non-recurring task")

/**
 * Data Access Object (DAO) for Room database operations on Reminders and Occurrences.
 */
@Dao
interface ReminderDao {

    // --- Template Queries ---

    @Query("SELECT * FROM reminders ORDER BY date ASC, time ASC")
    fun getAllRemindersFlow(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getReminderById(id: String): Reminder?

    @Query("""
        SELECT EXISTS(
            SELECT 1 FROM work_periods p
            JOIN reminder_occurrences o ON o.id = p.occurrenceId
            WHERE COALESCE(o.templateId, o.id) = :templateId
        )
    """)
    suspend fun hasWorkPeriod(templateId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM work_periods WHERE occurrenceId = :id)")
    suspend fun occurrenceHasWorkPeriod(id: String): Boolean

    @Upsert
    suspend fun upsertReminder(reminder: Reminder): Long

    @Transaction
    suspend fun insertReminder(reminder: Reminder): Long {
        guardRecurrence(reminder)
        return upsertReminder(reminder)
    }

    private suspend fun guardRecurrence(reminder: Reminder) {
        if (reminder.isRecurring() && hasWorkPeriod(reminder.id)) throw WorkPeriodRecurrenceConflict()
    }

    @Transaction
    suspend fun updateReminder(reminder: Reminder) = update(reminder)

    @Update
    suspend fun writeReminder(reminder: Reminder)

    @Transaction
    suspend fun update(reminder: Reminder) {
        guardRecurrence(reminder)
        writeReminder(reminder.copy(createdAtMs = getReminderById(reminder.id)?.createdAtMs ?: reminder.createdAtMs))
        if (!reminder.isActive) {
            invalidateSessionForTemplate(reminder.id, System.currentTimeMillis())
        }
    }

    @Query("SELECT * FROM reminders WHERE isActive = 1 ORDER BY date ASC, time ASC")
    suspend fun getUpcomingReminders(): List<Reminder>

    @Query("SELECT * FROM reminders WHERE isActive = 1 ORDER BY date ASC, time ASC LIMIT :limit")
    suspend fun getUpcomingRemindersLimit(limit: Int): List<Reminder>

    @Delete
    suspend fun deleteReminderRow(reminder: Reminder)

    @Transaction
    suspend fun deleteReminder(reminder: Reminder) {
        invalidateSessionForTemplate(reminder.id, System.currentTimeMillis())
        deleteReminderRow(reminder)
    }

    // --- Occurrence Queries ---

    @Upsert
    suspend fun insertOccurrence(occurrence: ReminderOccurrence): Long

    @Upsert
    suspend fun insertOccurrences(occurrences: List<ReminderOccurrence>)

    @Update
    suspend fun writeOccurrence(occurrence: ReminderOccurrence)

    @Transaction
    suspend fun updateOccurrence(occurrence: ReminderOccurrence) {
        writeOccurrence(occurrence)
        if (!occurrence.isPending()) {
            val completed = occurrence.isCompleted()
            endSessionForOccurrence(
                occurrence.id,
                occurrence.completedAtMs ?: System.currentTimeMillis(),
                if (completed) ActivitySessionOutcome.COMPLETED else ActivitySessionOutcome.INVALIDATED
            )
        }
    }

    @Query("UPDATE reminder_occurrences SET subTasksRaw = :checklist WHERE id = :id")
    suspend fun updateOccurrenceChecklist(id: String, checklist: String)

    @Transaction
    suspend fun snoozeOccurrenceNotification(id: String, deadlineMs: Long, nowMs: Long): ReminderOccurrence? {
        if (deadlineMs <= nowMs || occurrenceHasWorkPeriod(id)) return null
        val occurrence = getOccurrenceById(id)?.takeIf { it.isPending() } ?: return null
        if (occurrence.date == null || occurrence.time == null) return null
        val snoozed = occurrence.copy(snoozedUntilMs = deadlineMs, snoozeCount = occurrence.snoozeCount + 1)
        writeOccurrence(snoozed)
        return snoozed
    }

    @Transaction
    suspend fun createReminderWithOccurrence(reminder: Reminder, occurrence: ReminderOccurrence) {
        insertReminder(reminder.copy(createdAtMs = reminder.createdAtMs ?: System.currentTimeMillis()))
        insertOccurrence(occurrence)
    }

    @Transaction
    suspend fun rescheduleOccurrence(id: String, date: LocalDate, time: java.time.LocalTime): ReminderOccurrence? {
        val occurrence = getOccurrenceById(id)?.takeIf { it.isPending() } ?: return null
        if (occurrenceHasWorkPeriod(id) || occurrence.date == null || occurrence.time == null) return null
        require(time.second == 0 && time.nano == 0) { "Occurrence schedule has minute precision" }
        val moved = occurrence.copy(date = date.toString(), time = time.toString(), snoozedUntilMs = null)
        writeOccurrence(moved)
        return moved
    }

    @Query("SELECT * FROM reminder_occurrences WHERE id = :id LIMIT 1")
    suspend fun getOccurrenceById(id: String): ReminderOccurrence?

    @Query("SELECT * FROM reminder_occurrences WHERE templateId = :templateId")
    suspend fun getOccurrencesForTemplate(templateId: String): List<ReminderOccurrence>

    @Query("SELECT * FROM reminder_occurrences WHERE status = 'PENDING' ORDER BY date ASC, time ASC")
    fun getPendingOccurrencesFlow(): Flow<List<ReminderOccurrence>>

    @Query("""
        SELECT * FROM reminder_occurrences o WHERE status = 'PENDING' AND date IS NOT NULL AND time IS NOT NULL
            AND NOT EXISTS (SELECT 1 FROM work_periods p WHERE p.occurrenceId = o.id)
        ORDER BY date ASC, time ASC
    """)
    suspend fun getPendingOccurrences(): List<ReminderOccurrence>

    @Query("""
        SELECT r.id AS taskId, MIN(o.id) AS occurrenceId, r.title, r.createdAtMs, r.planId
        FROM reminders r JOIN reminder_occurrences o ON COALESCE(o.templateId, o.id) = r.id
        WHERE r.isActive = 1 AND o.status = 'PENDING'
            AND r.date IS NULL AND r.time IS NULL AND o.date IS NULL AND o.time IS NULL
            AND NOT EXISTS (SELECT 1 FROM work_periods p WHERE p.occurrenceId = o.id)
        GROUP BY r.id
        ORDER BY r.createdAtMs DESC, r.id
    """)
    fun observePendingUnscheduledTasks(): Flow<List<PendingUnscheduledTask>>

    @Query("SELECT * FROM reminder_occurrences WHERE status = 'COMPLETED' ORDER BY completedAtMs DESC")
    fun getCompletedOccurrencesFlow(): Flow<List<ReminderOccurrence>>

    @Delete
    suspend fun deleteOccurrenceRow(occurrence: ReminderOccurrence)

    @Transaction
    suspend fun deleteOccurrence(occurrence: ReminderOccurrence) {
        endSessionForOccurrence(occurrence.id, System.currentTimeMillis(), ActivitySessionOutcome.INVALIDATED)
        deleteOccurrenceRow(occurrence)
    }

    @Query("DELETE FROM reminder_occurrences WHERE templateId = :templateId AND status = 'PENDING'")
    suspend fun deletePendingOccurrenceRows(templateId: String)

    @Transaction
    suspend fun deletePendingOccurrencesForTemplate(templateId: String) {
        invalidateSessionForTemplate(templateId, System.currentTimeMillis())
        deletePendingOccurrenceRows(templateId)
    }

    // --- Activity Mode ---

    @Query("SELECT * FROM activity_sessions WHERE activeSlot = 1")
    fun observeActiveSession(): Flow<ActivitySession?>

    @Query("SELECT * FROM activity_sessions WHERE activeSlot = 1")
    suspend fun getActiveSession(): ActivitySession?

    @Query("SELECT * FROM activity_sessions WHERE id = :id")
    suspend fun getActivitySession(id: String): ActivitySession?

    @Insert
    suspend fun insertActivitySession(session: ActivitySession)

    @Update
    suspend fun updateActivitySession(session: ActivitySession)

    @Query("""
        UPDATE activity_sessions
        SET state = 'ENDED', activeSlot = NULL, endedAtEpochMs = :now, outcome = :outcome,
            revision = revision + 1
        WHERE activeSlot = 1 AND occurrenceId = :occurrenceId
    """)
    suspend fun endSessionForOccurrence(occurrenceId: String, now: Long, outcome: ActivitySessionOutcome)

    @Query("""
        UPDATE activity_sessions
        SET state = 'ENDED', activeSlot = NULL, endedAtEpochMs = :now, outcome = 'INVALIDATED',
            revision = revision + 1
        WHERE activeSlot = 1 AND occurrenceId IN (
            SELECT id FROM reminder_occurrences
            WHERE templateId = :templateId OR (templateId IS NULL AND id = :templateId)
        )
    """)
    suspend fun invalidateSessionForTemplate(templateId: String, now: Long)

    @Transaction
    suspend fun startActivitySession(
        occurrenceId: String,
        durationMs: Long?,
        time: ActivitySessionTime,
        replace: ActivitySessionToken? = null
    ): StartActivitySessionResult {
        if (!isSessionEligible(occurrenceId)) return StartActivitySessionResult.IneligibleOccurrence
        val active = getActiveSession()
        if (replace != null && (active == null || active.id != replace.id || active.revision != replace.revision)) {
            return StartActivitySessionResult.StaleReplacement
        }
        if (active?.occurrenceId == occurrenceId) return StartActivitySessionResult.AlreadyActive(active)
        if (active != null && replace == null) return StartActivitySessionResult.Conflict(active)
        if (!time.accepts(durationMs)) return StartActivitySessionResult.InvalidDuration

        if (active != null) {
            endSessionForOccurrence(active.occurrenceId, time.epochMs, ActivitySessionOutcome.STOPPED)
        }
        val session = ActivitySession(
            id = UUID.randomUUID().toString(),
            occurrenceId = occurrenceId,
            state = ActivitySessionState.WORKING,
            activeSlot = ActivitySession.ACTIVE_SLOT,
            startedAtEpochMs = time.epochMs,
            estimatedDurationMs = durationMs,
            checkDeadlineEpochMs = durationMs?.let { time.epochMs + it },
            checkDeadlineElapsedMs = durationMs?.takeIf { time.bootCount != null }?.let { time.elapsedRealtimeMs + it },
            checkDeadlineBootCount = durationMs?.let { time.bootCount }
        )
        insertActivitySession(session)
        return StartActivitySessionResult.Started(session)
    }

    @Transaction
    suspend fun markActivitySessionCheckDue(
        token: ActivitySessionToken,
        time: ActivitySessionTime
    ): ChangeActivitySessionResult = changeActiveSession(token) { session ->
        if (session.state == ActivitySessionState.WORKING && session.remainingMs(time) == 0L) {
            session.copy(state = ActivitySessionState.CHECK_DUE)
        } else null
    }

    @Transaction
    suspend fun continueActivitySession(token: ActivitySessionToken): ChangeActivitySessionResult =
        changeActiveSession(token) { session ->
            if (session.state == ActivitySessionState.CHECK_DUE || session.checkDeadlineEpochMs != null) {
                session.copy(
                    state = ActivitySessionState.WORKING,
                    estimatedDurationMs = null,
                    checkDeadlineEpochMs = null,
                    checkDeadlineElapsedMs = null,
                    checkDeadlineBootCount = null
                )
            } else null
        }

    @Transaction
    suspend fun extendActivitySession(
        token: ActivitySessionToken,
        durationMs: Long,
        time: ActivitySessionTime
    ): ChangeActivitySessionResult = changeActiveSession(token) { session ->
        if (time.accepts(durationMs)) {
            session.copy(
                state = ActivitySessionState.WORKING,
                estimatedDurationMs = durationMs,
                checkDeadlineEpochMs = time.epochMs + durationMs,
                checkDeadlineElapsedMs = time.bootCount?.let { time.elapsedRealtimeMs + durationMs },
                checkDeadlineBootCount = time.bootCount
            )
        } else null
    }

    @Transaction
    suspend fun stopActivitySession(
        token: ActivitySessionToken,
        time: ActivitySessionTime,
        defer: Boolean = false
    ): ChangeActivitySessionResult = changeActiveSession(token) { session ->
        session.copy(
            state = ActivitySessionState.ENDED,
            activeSlot = null,
            endedAtEpochMs = time.epochMs,
            outcome = if (defer) ActivitySessionOutcome.DEFERRED else ActivitySessionOutcome.STOPPED
        )
    }

    private suspend fun changeActiveSession(
        token: ActivitySessionToken,
        change: (ActivitySession) -> ActivitySession?
    ): ChangeActivitySessionResult {
        val session = getActivitySession(token.id) ?: return ChangeActivitySessionResult.Stale
        if (session.state == ActivitySessionState.ENDED) return ChangeActivitySessionResult.AlreadyEnded(session)
        if (session.revision != token.revision) return ChangeActivitySessionResult.Stale
        if (!isSessionEligible(session.occurrenceId)) return ChangeActivitySessionResult.InvalidTransition

        val updated = change(session)?.copy(revision = session.revision + 1)
            ?: return ChangeActivitySessionResult.InvalidTransition
        updateActivitySession(updated)
        return ChangeActivitySessionResult.Changed(updated)
    }

    suspend fun isSessionEligible(occurrenceId: String): Boolean {
        val occurrence = getOccurrenceById(occurrenceId) ?: return false
        if (!occurrence.isPending()) return false
        val templateId = occurrence.templateId
        return if (templateId != null) getReminderById(templateId)?.isActive == true
        else getReminderById(occurrence.id)?.isActive != false
    }

    @Transaction
    suspend fun completeActivityTransaction(
        token: ActivitySessionToken,
        now: Long
    ): Pair<ChangeActivitySessionResult, ReminderOccurrence?> {
        val session = getActivitySession(token.id) ?: return ChangeActivitySessionResult.Stale to null
        if (session.state == ActivitySessionState.ENDED) return ChangeActivitySessionResult.AlreadyEnded(session) to null
        if (session.revision != token.revision) return ChangeActivitySessionResult.Stale to null
        if (!isSessionEligible(session.occurrenceId)) return ChangeActivitySessionResult.InvalidTransition to null
        val successor = completeOccurrenceTransaction(session.occurrenceId, now)
        return ChangeActivitySessionResult.Changed(checkNotNull(getActivitySession(session.id))) to successor
    }

    @Transaction
    suspend fun editReminderWithSessionGuard(reminder: Reminder): ReminderOccurrence? {
        if (!reminder.isActive) {
            val active = getActiveSession()
            if (active != null) {
                val owner = getOccurrenceById(active.occurrenceId)
                if ((owner?.templateId ?: owner?.id) == reminder.id) throw ActiveSessionEditConflict(active.id)
            }
        }
        return updateReminderTransaction(reminder)
    }

    // --- Plan Queries ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: Plan)

    @Update
    suspend fun updatePlan(plan: Plan)

    @Delete
    suspend fun deletePlanEntity(plan: Plan)

    @Query("SELECT * FROM plans WHERE id = :id LIMIT 1")
    suspend fun getPlanById(id: String): Plan?

    @Query("SELECT * FROM plans ORDER BY createdAtMs DESC")
    fun getAllPlansFlow(): Flow<List<Plan>>

    @Query("SELECT * FROM plans WHERE status = 'ACTIVE' ORDER BY createdAtMs DESC")
    fun getActivePlansFlow(): Flow<List<Plan>>

    @Query("SELECT * FROM plans WHERE status = 'COMPLETED' ORDER BY COALESCE(completedAtMs, createdAtMs) DESC, createdAtMs DESC")
    fun getCompletedPlansFlow(): Flow<List<Plan>>

    @Query("""
        SELECT
            :planId AS planId,
            COUNT(*) AS totalTasks,
            COALESCE(SUM(CASE WHEN isCompleted = 1 THEN 1 ELSE 0 END), 0) AS completedTasks
        FROM plan_steps
        WHERE planId = :planId
    """)
    suspend fun getPlanProgress(planId: String): PlanProgress

    @Query("""
        SELECT
            :planId AS planId,
            COUNT(*) AS totalTasks,
            COALESCE(SUM(CASE WHEN isActive = 0 THEN 1 ELSE 0 END), 0) AS completedTasks
        FROM reminders
        WHERE planId = :planId
    """)
    suspend fun getConnectedTaskProgress(planId: String): PlanProgress

    @Query("""
        SELECT
            p.id AS planId,
            COUNT(s.id) AS totalTasks,
            COALESCE(SUM(CASE WHEN s.isCompleted = 1 THEN 1 ELSE 0 END), 0) AS completedTasks
        FROM plans p
        LEFT JOIN plan_steps s ON p.id = s.planId
        GROUP BY p.id
    """)
    fun getAllPlanProgressFlow(): Flow<List<PlanProgress>>

    // --- Plan Note Section Queries ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNoteSection(section: PlanNoteSection): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNoteSections(sections: List<PlanNoteSection>)

    @Update
    suspend fun updateNoteSection(section: PlanNoteSection)

    @Delete
    suspend fun deleteNoteSection(section: PlanNoteSection)

    @Query("SELECT * FROM plan_note_sections ORDER BY sortOrder ASC, createdAtMs ASC")
    fun getAllNoteSectionsFlow(): Flow<List<PlanNoteSection>>

    @Query("SELECT * FROM plan_note_sections WHERE planId = :planId ORDER BY sortOrder ASC, createdAtMs ASC")
    fun getNoteSectionsForPlanFlow(planId: String): Flow<List<PlanNoteSection>>

    @Query("SELECT * FROM plan_note_sections WHERE id = :id LIMIT 1")
    suspend fun getNoteSectionById(id: String): PlanNoteSection?

    @Query("SELECT * FROM plan_note_sections WHERE planId = :planId ORDER BY sortOrder ASC, createdAtMs ASC")
    suspend fun getNoteSectionsForPlan(planId: String): List<PlanNoteSection>

    @Query("DELETE FROM plan_note_sections WHERE planId = :planId")
    suspend fun deleteNoteSectionsForPlan(planId: String)

    // --- Plan Step Queries ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStep(step: PlanStep): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(steps: List<PlanStep>)

    @Update
    suspend fun updateStep(step: PlanStep)

    @Delete
    suspend fun deleteStep(step: PlanStep)

    @Query("SELECT * FROM plan_steps ORDER BY sortOrder ASC, createdAtMs ASC")
    fun getAllPlanStepsFlow(): Flow<List<PlanStep>>

    @Query("SELECT * FROM plan_steps WHERE planId = :planId ORDER BY sortOrder ASC, createdAtMs ASC")
    fun getStepsForPlanFlow(planId: String): Flow<List<PlanStep>>

    @Query("SELECT * FROM plan_steps WHERE planId = :planId ORDER BY sortOrder ASC, createdAtMs ASC")
    suspend fun getStepsForPlan(planId: String): List<PlanStep>

    @Query("DELETE FROM plan_steps WHERE planId = :planId")
    suspend fun deleteStepsForPlan(planId: String)

    // --- Transactional Operations ---

    /**
     * Atomically completes the target occurrence and generates the single next occurrence if recurring.
     * Enforces single-pending-occurrence invariant, strict recurrence anchoring, and alert stage flag inheritance.
     */
    @Transaction
    suspend fun completeOccurrenceTransaction(
        occurrenceId: String,
        completedAtMs: Long = System.currentTimeMillis()
    ): ReminderOccurrence? {
        // 1. Resolve occurrence by ID or fallback template ID
        var occurrence = getOccurrenceById(occurrenceId)
        if (occurrence == null) {
            val pendingList = getOccurrencesForTemplate(occurrenceId).filter { it.isPending() }
            if (pendingList.isNotEmpty()) {
                occurrence = pendingList.first()
            }
        }

        if (occurrence == null || !occurrence.isPending()) {
            // Idempotent guard: already completed, skipped, or missing
            return null
        }

        // 2. Mark target occurrence as COMPLETED
        val completedOcc = occurrence.copy(
            status = ReminderOccurrence.STATUS_COMPLETED,
            completedAtMs = completedAtMs,
            snoozedUntilMs = null
        )
        updateOccurrence(completedOcc)

        // 3. Resolve parent template
        val template = if (occurrence.templateId != null) {
            getReminderById(occurrence.templateId)
        } else {
            getReminderById(occurrence.id)
        } ?: return null

        // 4. Handle Non-Recurring vs Recurring
        if (!template.isRecurring()) {
            update(template.copy(isActive = false))
            return null
        }

        // 5. Single Pending Occurrence Invariant Guard
        val existingPending = getOccurrencesForTemplate(template.id).filter { it.isPending() }
        if (existingPending.isNotEmpty()) {
            return existingPending.first()
        }

        // 6. Calculate single next future occurrence date using RecurrenceEngine 2.0
        val nextDueDateStr = RecurrenceEngine.calculateNextDueDate(
            baseDateStr = template.date ?: return null,
            rule = template.toRecurrenceRule(),
            afterDateStr = occurrence.nominalRecurrenceDate ?: occurrence.legacyRecurrenceCutoff ?: occurrence.date ?: return null
        ) ?: return null

        // 7. Reset checklist from master template definition
        val resetChecklist = resetChecklistFromTemplate(template.subTasksRaw)

        // 8. Create and insert exactly ONE new PENDING occurrence inheriting template's alert configuration and planId
        val nextOccurrence = ReminderOccurrence(
            id = UUID.randomUUID().toString(),
            templateId = template.id,
            title = template.title,
            priority = template.priority,
            date = nextDueDateStr,
            nominalRecurrenceDate = nextDueDateStr,
            time = template.time,
            status = ReminderOccurrence.STATUS_PENDING,
            completedAtMs = null,
            subTasksRaw = resetChecklist,
            snoozedUntilMs = null,
            notify7Days = template.notify7Days,
            notify24Hours = template.notify24Hours,
            notifyDueNow = template.notifyDueNow,
            planId = template.planId
        )

        insertOccurrence(nextOccurrence)
        return nextOccurrence
    }

    /**
     * Restores a completed occurrence to PENDING if doing so does not violate single-pending invariant.
     */
    @Transaction
    suspend fun restoreOccurrenceTransaction(targetId: String): ReminderOccurrence? {
        val occurrence = getOccurrenceById(targetId)
        if (occurrence != null) {
            if (occurrence.templateId != null) {
                val template = getReminderById(occurrence.templateId)
                if (template != null) {
                    val existingPending = getOccurrencesForTemplate(template.id).filter { it.isPending() }
                    if (existingPending.isNotEmpty()) {
                        return existingPending.first()
                    }
                    update(template.copy(isActive = true))
                }
            }
            val restored = occurrence.copy(
                status = ReminderOccurrence.STATUS_PENDING,
                completedAtMs = null
            )
            updateOccurrence(restored)
            return restored
        }

        val template = getReminderById(targetId)
        if (template != null) {
            update(template.copy(isActive = true))
            val pendingList = getOccurrencesForTemplate(template.id).filter { it.isPending() }
            if (pendingList.isNotEmpty()) {
                return pendingList.first()
            }
            val newOcc = ReminderOccurrence(
                id = UUID.randomUUID().toString(),
                templateId = template.id,
                title = template.title,
                priority = template.priority,
                date = template.date,
                nominalRecurrenceDate = template.date.takeIf { template.isRecurring() },
                time = template.time,
                status = ReminderOccurrence.STATUS_PENDING,
                subTasksRaw = resetChecklistFromTemplate(template.subTasksRaw),
                notify7Days = template.notify7Days,
                notify24Hours = template.notify24Hours,
                notifyDueNow = template.notifyDueNow,
                planId = template.planId
            )
            insertOccurrence(newOcc)
            return newOcc
        }

        return null
    }

    /**
     * Atomically assigns a task (Reminder Template) to a Plan and updates pending occurrences.
     * Preserves completed historical occurrences (they retain their old planId).
     */
    @Transaction
    suspend fun assignTaskToPlanTransaction(taskId: String, newPlanId: String?) {
        val template = getReminderById(taskId) ?: return
        update(template.copy(planId = newPlanId))

        val pendingOccurrences = getOccurrencesForTemplate(taskId).filter { it.isPending() }
        pendingOccurrences.forEach { occ ->
            updateOccurrence(occ.copy(planId = newPlanId))
        }
    }

    /** Changes only membership for the exact pending Work Period selected by the user. */
    @Transaction
    suspend fun changeWorkPeriodPlan(occurrenceId: String, expectedPlanId: String?, newPlanId: String?): Boolean {
        val occurrence = getOccurrenceById(occurrenceId)?.takeIf { it.isPending() } ?: return false
        val template = getReminderById(occurrence.templateId ?: occurrence.id) ?: return false
        if (!template.isActive || template.isRecurring() || !occurrenceHasWorkPeriod(occurrenceId) ||
            template.planId != expectedPlanId || occurrence.planId != expectedPlanId
        ) return false
        if (newPlanId == expectedPlanId) return true
        if (newPlanId != null && getPlanById(newPlanId)?.isActive() != true) return false
        assignTaskToPlanTransaction(template.id, newPlanId)
        return true
    }

    /**
     * Atomically detaches a task from any Plan and nullifies pending occurrence associations.
     */
    @Transaction
    suspend fun detachTaskFromPlanTransaction(taskId: String) {
        assignTaskToPlanTransaction(taskId, null)
    }

    /**
     * Atomically deletes a template, its pending occurrences, and preserves completed history.
     */
    @Transaction
    suspend fun deleteTemplateTransaction(templateId: String) {
        val template = getReminderById(templateId) ?: return
        deletePendingOccurrencesForTemplate(templateId)
        deleteReminder(template)
    }

    /**
     * Atomically deletes a Plan and detaches tasks (Room ON DELETE SET NULL also covers this).
     */
    @Transaction
    suspend fun deletePlanTransaction(planId: String) {
        val plan = getPlanById(planId) ?: return
        deletePlanEntity(plan)
    }

    /**
     * Atomically and idempotently marks a Plan as COMPLETED with a completion timestamp.
     * Preserves all plan steps, notes, documents, and connected tasks without modification.
     */
    @Transaction
    suspend fun completePlanTransaction(
        planId: String,
        completedAtMs: Long = System.currentTimeMillis()
    ): Plan? {
        val plan = getPlanById(planId) ?: return null
        if (plan.isCompleted()) {
            return plan
        }
        val completedPlan = plan.copy(
            status = Plan.STATUS_COMPLETED,
            completedAtMs = completedAtMs
        )
        updatePlan(completedPlan)
        return completedPlan
    }

    /**
     * Atomically and idempotently reactivates a COMPLETED Plan back to ACTIVE,
     * clearing its completion timestamp while preserving all associated data.
     */
    @Transaction
    suspend fun reopenPlanTransaction(planId: String): Plan? {
        val plan = getPlanById(planId) ?: return null
        if (plan.isActive() && plan.completedAtMs == null) {
            return plan
        }
        val activePlan = plan.copy(
            status = Plan.STATUS_ACTIVE,
            completedAtMs = null
        )
        updatePlan(activePlan)
        return activePlan
    }

    /**
     * Atomically updates a Reminder template and reconciles its active PENDING occurrence in-place.
     * Guarantees atomic database mutation without orphaned occurrences or stale schedules.
     */
    @Transaction
    suspend fun updateReminderTransaction(reminder: Reminder, today: LocalDate = LocalDate.now()): ReminderOccurrence? {
        val previous = getReminderById(reminder.id)
        val scheduleChanged = previous == null || previous.date != reminder.date || previous.time != reminder.time ||
            previous.toRecurrenceRule() != reminder.toRecurrenceRule()
        // 1. Assign task to plan and update master template in Room
        assignTaskToPlanTransaction(reminder.id, reminder.planId)
        update(reminder)

        // 2. Query active pending occurrences for template
        val pendingList = getOccurrencesForTemplate(reminder.id).filter { it.isPending() }
        if (pendingList.isEmpty()) {
            if (!reminder.isActive) return null

            // If no pending occurrence exists and task is active, create initial
            val newOcc = ReminderOccurrence(
                id = UUID.randomUUID().toString(),
                templateId = reminder.id,
                title = reminder.title,
                priority = reminder.priority,
                date = reminder.date,
                nominalRecurrenceDate = reminder.date.takeIf { reminder.isRecurring() },
                time = reminder.time,
                status = ReminderOccurrence.STATUS_PENDING,
                subTasksRaw = resetChecklistFromTemplate(reminder.subTasksRaw),
                notify7Days = reminder.notify7Days,
                notify24Hours = reminder.notify24Hours,
                notifyDueNow = reminder.notifyDueNow,
                planId = reminder.planId
            )
            insertOccurrence(newOcc)
            return newOcc
        }

        val existingPending = pendingList.first()

        // 3. Reconcile pending occurrence date using RecurrenceEngine 2.0
        val newDate = if (!scheduleChanged) {
            existingPending.date
        } else if (reminder.isRecurring()) {
            RecurrenceEngine.calculateFirstDueDate(
                baseDateStr = checkNotNull(reminder.date),
                rule = reminder.toRecurrenceRule(),
                searchFromDateStr = today.toString()
            ) ?: reminder.date
        } else {
            reminder.date
        }

        // 4. Reconcile pending occurrence in-place (preserving occurrence ID, clearing stale snooze)
        val updatedPending = existingPending.copy(
            title = reminder.title,
            priority = reminder.priority,
            date = newDate,
            time = if (scheduleChanged) reminder.time else existingPending.time,
            nominalRecurrenceDate = if (scheduleChanged) newDate.takeIf { reminder.isRecurring() } else existingPending.nominalRecurrenceDate,
            legacyRecurrenceCutoff = if (scheduleChanged) null else existingPending.legacyRecurrenceCutoff,
            snoozedUntilMs = if (scheduleChanged) null else existingPending.snoozedUntilMs,
            notify7Days = reminder.notify7Days,
            notify24Hours = reminder.notify24Hours,
            notifyDueNow = reminder.notifyDueNow,
            planId = reminder.planId
        )
        updateOccurrence(updatedPending)
        return updatedPending
    }
}

/**
 * Resets checklist checkmarks from master template raw string.
 */
private fun resetChecklistFromTemplate(templateSubTasksRaw: String): String {
    if (templateSubTasksRaw.isBlank()) return ""
    return templateSubTasksRaw.split("|")
        .filter { it.isNotBlank() }
        .joinToString("|") { rawItem ->
            val trimmed = rawItem.trim()
            val cleanText = when {
                trimmed.startsWith("[x] ") -> trimmed.substring(4)
                trimmed.startsWith("[ ] ") -> trimmed.substring(4)
                else -> trimmed
            }
            "[ ] $cleanText"
        }
}

class ActiveSessionEditConflict(val sessionId: String) : IllegalStateException()
