package com.brixavier.tskr.bloc

import android.content.Context
import com.brixavier.tskr.R
import com.brixavier.tskr.model.QuickSchedule
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.engine.RecurrenceEngine
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.PlanNoteSection
import com.brixavier.tskr.model.PlanProgress
import com.brixavier.tskr.model.PlanStep
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.ReminderUiItem
import com.brixavier.tskr.model.WeeklyProgress
import com.brixavier.tskr.model.WeeklyProgressCalculator
import com.brixavier.tskr.scheduler.AlarmDelivery
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.model.futureOccurrenceEpoch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.brixavier.tskr.widget.WidgetUpdateWorker
import com.brixavier.tskr.widget.refreshTaskWidgets
import com.brixavier.tskr.personality.ActionType
import com.brixavier.tskr.review.InAppReviewEligibilityEngine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Typed action payload bound immutably to a specific [UserNotification] event.
 */
sealed class UserNotificationAction {
    data class UndoPlanCompletion(
        val planId: String,
        val expectedCompletedAtMs: Long
    ) : UserNotificationAction()
}

/**
 * Atomic, immutable snackbar notification event with a unique monotonic [eventId].
 * Policy: Newest notification replaces any previous notification; consuming an event
 * only clears that exact [eventId].
 */
data class UserNotification(
    val eventId: Long,
    val message: String,
    val isError: Boolean = false,
    val personalityAction: ActionType? = null,
    val actionLabel: String? = null,
    val action: UserNotificationAction? = null,
    val snoozeCount: Int = 0
)

/**
 * Representing all possible states of the Reminder Screen.
 */
data class ReminderState(
    val reminders: List<Reminder> = emptyList(),
    val pendingOccurrences: List<ReminderOccurrence> = emptyList(),
    val completedOccurrences: List<ReminderOccurrence> = emptyList(),
    val uiItems: List<ReminderUiItem> = emptyList(),
    val plans: List<Plan> = emptyList(),
    val planProgress: List<PlanProgress> = emptyList(),
    val isLoading: Boolean = false,
    val activeNotification: UserNotification? = null,
    val errorMessage: String? = null,
    val userMessage: String? = null,
    val userMessageAction: ActionType? = null,
    val userMessageActionLabel: String? = null,
    val undoPlanId: String? = null,
    val processingPlanIds: Set<String> = emptySet(),
    val streak: Int = 0,
    val weeklyProgress: WeeklyProgress = WeeklyProgress(),
    val noteSections: List<PlanNoteSection> = emptyList(),
    val pendingNoteSectionIds: Set<String> = emptySet(),
    val planSteps: List<PlanStep> = emptyList(),
    val activeSession: com.brixavier.tskr.model.ActivitySession? = null,
    val workPeriods: Map<String, com.brixavier.tskr.model.WorkPeriodState> = emptyMap()
)

/**
 * Representing all user actions (Events) that can be dispatched to the Bloc.
 */
sealed class ReminderEvent {
    data class AddReminder(
        val title: String,
        val date: String,
        val time: String,
        val priority: String = Reminder.PRIORITY_NORMAL,
        val notes: String = "",
        val subTasksRaw: String = "",
        val motivation: String = "",
        val recurrenceType: String = Reminder.RECURRENCE_NONE,
        val recurrenceInterval: Int = 1,
        val notify7Days: Boolean = false,
        val notify24Hours: Boolean = false,
        val notifyDueNow: Boolean = true,
        val planId: String? = null,
        val recurrenceDaysOfWeek: String = "",
        val recurrenceMonthlyMode: String = Reminder.MONTHLY_MODE_DAY_OF_MONTH,
        val recurrenceYearlyMode: String = Reminder.YEARLY_MODE_SPECIFIC_DATE,
        val recurrenceOrdinal: String = "",
        val recurrenceWeekday: String = "",
        val recurrenceYearlyMonth: Int = 0
    ) : ReminderEvent()
    data class ToggleReminder(val id: String, val isActive: Boolean) : ReminderEvent()
    data class DeleteReminder(val id: String) : ReminderEvent()
    data class ChangeWorkPeriodPlan(val occurrenceId: String, val expectedPlanId: String?, val planId: String?) : ReminderEvent()
    data class UpdateReminder(val reminder: Reminder) : ReminderEvent()
    data class SnoozeReminder(val occurrenceId: String) : ReminderEvent()
    data class ToggleChecklistItem(val occurrenceId: String, val stepIndex: Int, val isChecked: Boolean) : ReminderEvent()

    data class AddPlan(
        val id: String = UUID.randomUUID().toString(),
        val name: String,
        val description: String = "",
        val icon: String = "",
        val deadline: String? = null,
        val category: String = "PERSONAL",
        val categorySource: String = "AUTOMATIC",
        val color: String = "SLATE",
        val colorSource: String = "CATEGORY"
    ) : ReminderEvent()
    data class UpdatePlan(val plan: Plan) : ReminderEvent()
    data class DeletePlan(val id: String) : ReminderEvent()
    data class CompletePlan(val planId: String) : ReminderEvent()
    data class ReopenPlan(val planId: String) : ReminderEvent()

    data class AddNoteSection(val planId: String, val title: String, val content: String = "") : ReminderEvent()
    data class UpdateNoteSection(
        val section: PlanNoteSection,
        val onResult: ((Boolean) -> Unit)? = null
    ) : ReminderEvent()
    data class DeleteNoteSection(val section: PlanNoteSection) : ReminderEvent()
    data class ReorderNoteSections(val sections: List<PlanNoteSection>) : ReminderEvent()

    data class AddPlanStep(val planId: String, val text: String) : ReminderEvent()
    data class UpdatePlanStep(val step: PlanStep) : ReminderEvent()
    data class DeletePlanStep(val step: PlanStep) : ReminderEvent()
    data class ReorderPlanSteps(val steps: List<PlanStep>) : ReminderEvent()

    object ClearUserMessage : ReminderEvent()
    data class ConsumeUserNotification(val eventId: Long) : ReminderEvent()
    data class ExecuteNotificationAction(val eventId: Long, val action: UserNotificationAction) : ReminderEvent()
    object LoadReminders : ReminderEvent()
}

/**
 * Business Logic Component (BLoC) for managing Reminders and Plans.
 * Updated in V2-C C4 to support Plan ↔ Task assignment and movement transactions.
 */
class ReminderBloc(
    database: ReminderDatabase,
    private val reminderScheduler: ReminderScheduler,
    private val context: Context
) : ViewModel() {

    private val reminderDao = database.reminderDao()
    private val taskEditor = TaskEditor(database)
    private val editorSave = Mutex()
    private val workPeriodDao = database.workPeriodDao()
    val workPeriods = WorkPeriodLifecycle(workPeriodDao, reconcile = {
        withContext(Dispatchers.IO) { reminderScheduler.reconcile() }
    })

    internal fun observeCalendarPeriods(range: com.brixavier.tskr.model.CalendarDateRange) =
        workPeriodDao.observeCalendarPeriods(range.startDate.toString(), range.endDate.toString())

    private val capturePresentation = QuickCapturePresentation()
    internal val captureDraft = capturePresentation.state
    internal val captureSharedConflict = capturePresentation.sharedConflict

    internal fun offerSharedCapture(text: String) = capturePresentation.offerShared(text)
    internal fun resolveSharedCapture(replace: Boolean) = capturePresentation.resolveShared(replace)
    internal fun restoreCapture(draft: CaptureDraft?, conflict: String?) = capturePresentation.restore(draft, conflict)

    internal fun openQuickCapture() = capturePresentation.open()
    internal fun editQuickCaptureTitle(title: String) = capturePresentation.edit(title)
    internal fun dismissQuickCapture() = capturePresentation.dismiss()

    private val reviewedCaptureSaved = MutableStateFlow(false)
    internal val captureReviewSaved = reviewedCaptureSaved.asStateFlow()

    internal fun submitQuickCapture(schedule: QuickSchedule? = null) = submitCapture(schedule, null, null)

    internal fun submitReviewedCapture(canConfirm: suspend () -> Boolean, isUnlocked: () -> Boolean) =
        submitCapture(null, isUnlocked, canConfirm)

    private fun submitCapture(
        schedule: QuickSchedule?,
        canCommit: (() -> Boolean)?,
        canConfirm: (suspend () -> Boolean)?
    ) {
        val request = capturePresentation.begin(schedule) ?: return
        viewModelScope.launch {
            val result = if (canConfirm?.invoke() == false) QuickCaptureResult.Conflict else captureTask(request, canCommit)
            if (capturePresentation.finish(request, result)) {
                if (canCommit != null) reviewedCaptureSaved.value = true
                if (schedule == null) {
                    emitNotification(context.getString(R.string.quick_capture_saved), personalityAction = ActionType.TASK_CAPTURED)
                } else {
                    notifyCommitmentScheduled()
                }
            }
        }
    }

    internal val pendingUnscheduledTasks = reminderDao.observePendingUnscheduledTasks()
    internal val pendingUnscheduledCount = pendingUnscheduledTasks.map { it.size }.distinctUntilChanged()

    internal suspend fun captureTask(
        request: QuickCaptureRequest,
        canCommit: (() -> Boolean)? = null
    ): QuickCaptureResult = withContext(Dispatchers.IO) {
        taskEditor.capture(request, canCommit).also {
            if (it is QuickCaptureResult.Created) {
                when {
                    request.schedule != null -> reconcileQuickSchedule()
                    canCommit != null -> {
                        try {
                            WidgetUpdateWorker.enqueueCaptureRefresh(context)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            refreshTaskWidgets(context)
                        }
                    }
                    else -> updateWidget()
                }
            }
        }
    }

    private val firstScheduleSubmission = MutableStateFlow<FirstScheduleSubmission?>(null)
    internal val firstScheduleState = firstScheduleSubmission.asStateFlow()

    internal fun clearFirstScheduleResult(occurrenceId: String) {
        val current = firstScheduleSubmission.value ?: return
        if (current.occurrenceId == occurrenceId && current.result != null) {
            firstScheduleSubmission.compareAndSet(current, null)
        }
    }

    internal fun scheduleCapturedTask(request: FirstTaskSchedule) {
        val previous = firstScheduleSubmission.value
        if (previous != null && previous.result == null) return
        val pending = FirstScheduleSubmission(request.occurrenceId)
        if (!firstScheduleSubmission.compareAndSet(previous, pending)) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    taskEditor.firstSchedule(request).also {
                        if (it == WorkPeriodResult.Success) reconcileQuickSchedule()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    WorkPeriodResult.PersistenceFailure(failure)
                }
            }
            firstScheduleSubmission.value = pending.copy(result = result)
            if (result == WorkPeriodResult.Success) notifyCommitmentScheduled()
        }
    }

    private suspend fun reconcileQuickSchedule() {
        runCatching {
            reminderScheduler.reconcile()
            updateWidget()
        }.onFailure { if (it is CancellationException) throw it }
    }

    private fun notifyCommitmentScheduled() {
        emitNotification(context.getString(R.string.quick_schedule_saved), personalityAction = ActionType.TASK_FIRST_SCHEDULED)
    }

    suspend fun loadTaskEditor(id: String) = withContext(Dispatchers.IO) { taskEditor.target(id) }

    suspend fun saveTaskEditor(request: TaskEditorSave): WorkPeriodResult = withContext(Dispatchers.IO) {
        if (!editorSave.tryLock()) return@withContext WorkPeriodResult.Conflict
        try {
            val result = taskEditor.save(request)
            if (result == WorkPeriodResult.Success) {
                runCatching { reminderScheduler.reconcile(); updateWidget() }
                    .onFailure { if (it is CancellationException) throw it }
                emitNotification(if (request.editingExisting) "Task updated." else "Task scheduled successfully.")
            }
            result
        } finally {
            editorSave.unlock()
        }
    }

    val activityLifecycle = ActivityLifecycle(
        reminderDao,
        { com.brixavier.tskr.model.ActivitySessionTime.now(context) },
        onChanged = { withContext(Dispatchers.IO) { reminderScheduler.reconcile() } }
    ) { _, successor ->
        withContext(Dispatchers.IO) {
            finishOccurrenceCompletion(successor)
            updateWidget()
        }
    }

    private val _state = MutableStateFlow<ReminderState?>(null)
    val state: StateFlow<ReminderState?> = _state.asStateFlow()

    private val sharedPrefs = context.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE)

    // Synchronized set guarding against rapid duplicate completion taps for the same occurrence ID
    private val processingIds = Collections.synchronizedSet(mutableSetOf<String>())

    // Synchronized set guarding against duplicate plan completion/reopen submissions
    private val processingPlanIds = Collections.synchronizedSet(mutableSetOf<String>())

    // Monotonic generator for distinct snackbar notification event IDs
    private val notificationIdGenerator = AtomicLong(0L)

    // Tracks already-executed notification action event IDs for idempotency
    private val executedNotificationActionIds = Collections.synchronizedSet(mutableSetOf<Long>())

    // Latest durable note sections emitted by Room (used to re-apply or roll back pending overlays)
    @Volatile
    private var latestRoomNoteSections: List<PlanNoteSection> = emptyList()

    // Per-document ordered save coordinator guaranteeing deterministic writes, pending-revision overlay, and stale-write rejection
    internal val noteSaveCoordinator = NoteSectionSaveCoordinator(
        existsCheck = { sectionId -> reminderDao.getNoteSectionById(sectionId) != null },
        persistSection = { updated -> reminderDao.updateNoteSection(updated) }
    )

    // Synchronized map guarding against rapid multi-tap completion cascades for the same master template ID (500ms cooldown)
    private val templateCooldownUntil = Collections.synchronizedMap(mutableMapOf<String, Long>())

    init {
        updateStreakState()

        viewModelScope.launch {
            combine(
                combine(
                    reminderDao.getAllRemindersFlow(),
                    reminderDao.getPendingOccurrencesFlow(),
                    reminderDao.getCompletedOccurrencesFlow(),
                    reminderDao.getAllPlansFlow()
                ) { r1, r2, r3, r4 -> arrayOf(r1, r2, r3, r4) },
                reminderDao.getAllPlanProgressFlow(),
                reminderDao.getAllNoteSectionsFlow(),
                reminderDao.getAllPlanStepsFlow(),
                combine(activityLifecycle.activeSession, workPeriods.observe(workPeriodClockChanges(context))) {
                    session, periods -> session to periods
                }
            ) { tuple, progressList, sectionsList, stepsList, (session, periods) ->
                @Suppress("UNCHECKED_CAST") val templates = tuple[0] as List<Reminder>
                @Suppress("UNCHECKED_CAST") val pendingList = tuple[1] as List<ReminderOccurrence>
                @Suppress("UNCHECKED_CAST") val completedList = tuple[2] as List<ReminderOccurrence>
                @Suppress("UNCHECKED_CAST") val plansList = tuple[3] as List<Plan>

                val items = mapToUiItems(templates, pendingList, completedList, plansList, periods)
                val streak = sharedPrefs.getInt("streak_count", 0)

                val (monStr, sunStr) = WeeklyProgressCalculator.getWeekBounds()
                val allOccurrences = pendingList + completedList
                val weeklyProg = WeeklyProgressCalculator.calculate(allOccurrences, monStr, sunStr)

                ReminderState(
                    reminders = templates,
                    pendingOccurrences = pendingList,
                    completedOccurrences = completedList,
                    uiItems = items,
                    plans = plansList,
                    planProgress = progressList,
                    isLoading = false,
                    streak = streak,
                    weeklyProgress = weeklyProg,
                    noteSections = sectionsList,
                    planSteps = stepsList,
                    activeSession = session,
                    workPeriods = periods
                )
            }.collect { newState ->
                latestRoomNoteSections = newState.noteSections
                val reconciledSections = noteSaveCoordinator.reconcileWithRoom(newState.noteSections)
                val pendingIds = noteSaveCoordinator.getPendingSectionIds()
                _state.update { oldState ->
                    newState.copy(
                        noteSections = reconciledSections,
                        pendingNoteSectionIds = pendingIds,
                        activeNotification = oldState?.activeNotification,
                        userMessage = oldState?.userMessage,
                        userMessageAction = oldState?.userMessageAction,
                        userMessageActionLabel = oldState?.userMessageActionLabel,
                        undoPlanId = oldState?.undoPlanId,
                        processingPlanIds = oldState?.processingPlanIds ?: emptySet(),
                        errorMessage = oldState?.errorMessage
                    )
                }
            }
        }
    }

    /**
     * Dispatch an event to be processed by the BLoC.
     */
    fun onEvent(event: ReminderEvent) {
        if (event is ReminderEvent.UpdateNoteSection) {
            val sequence = noteSaveCoordinator.registerPendingSave(event.section)
            refreshPendingNoteOverlayInState()
            viewModelScope.launch {
                handleUpdateNoteSection(event.section, sequence, event.onResult)
            }
            return
        }
        viewModelScope.launch {
            when (event) {
                is ReminderEvent.LoadReminders -> {
                    // Handled automatically by Flow combine in init
                }
                is ReminderEvent.AddReminder -> handleAddReminder(
                    event.title,
                    event.date,
                    event.time,
                    event.priority,
                    event.notes,
                    event.subTasksRaw,
                    event.motivation,
                    event.recurrenceType,
                    event.recurrenceInterval,
                    event.notify7Days,
                    event.notify24Hours,
                    event.notifyDueNow,
                    event.planId,
                    event.recurrenceDaysOfWeek,
                    event.recurrenceMonthlyMode,
                    event.recurrenceYearlyMode,
                    event.recurrenceOrdinal,
                    event.recurrenceWeekday,
                    event.recurrenceYearlyMonth
                )
                is ReminderEvent.ToggleReminder -> handleToggleReminder(event.id, event.isActive)
                is ReminderEvent.DeleteReminder -> handleDeleteReminder(event.id)
                is ReminderEvent.ChangeWorkPeriodPlan -> changeWorkPeriodPlan(event)
                is ReminderEvent.UpdateReminder -> handleUpdateReminder(event.reminder)
                is ReminderEvent.SnoozeReminder -> handleSnoozeReminder(event.occurrenceId)
                is ReminderEvent.ToggleChecklistItem -> handleToggleChecklistItem(event.occurrenceId, event.stepIndex, event.isChecked)

                is ReminderEvent.AddPlan -> handleAddPlan(
                    event.id, event.name, event.description, event.icon, event.deadline,
                    event.category, event.categorySource, event.color, event.colorSource
                )
                is ReminderEvent.UpdatePlan -> handleUpdatePlan(event.plan)
                is ReminderEvent.DeletePlan -> handleDeletePlan(event.id)
                is ReminderEvent.CompletePlan -> handleCompletePlan(event.planId)
                is ReminderEvent.ReopenPlan -> handleReopenPlan(event.planId)

                is ReminderEvent.AddNoteSection -> handleAddNoteSection(event.planId, event.title, event.content)
                is ReminderEvent.UpdateNoteSection -> { /* Handled synchronously above for strict sequence ordering */ }
                is ReminderEvent.DeleteNoteSection -> handleDeleteNoteSection(event.section)
                is ReminderEvent.ReorderNoteSections -> handleReorderNoteSections(event.sections)

                is ReminderEvent.AddPlanStep -> handleAddPlanStep(event.planId, event.text)
                is ReminderEvent.UpdatePlanStep -> handleUpdatePlanStep(event.step)
                is ReminderEvent.DeletePlanStep -> handleDeletePlanStep(event.step)
                is ReminderEvent.ReorderPlanSteps -> handleReorderPlanSteps(event.steps)

                is ReminderEvent.ClearUserMessage -> {
                    clearNotificationState()
                }
                is ReminderEvent.ConsumeUserNotification -> {
                    handleConsumeUserNotification(event.eventId)
                }
                is ReminderEvent.ExecuteNotificationAction -> {
                    handleExecuteNotificationAction(event.eventId, event.action)
                }
            }
        }
    }

    private suspend fun handleAddReminder(
        title: String,
        date: String,
        time: String,
        priority: String = Reminder.PRIORITY_NORMAL,
        notes: String = "",
        subTasksRaw: String = "",
        motivation: String = "",
        recurrenceType: String = Reminder.RECURRENCE_NONE,
        recurrenceInterval: Int = 1,
        notify7Days: Boolean = false,
        notify24Hours: Boolean = false,
        notifyDueNow: Boolean = true,
        planId: String? = null,
        recurrenceDaysOfWeek: String = "",
        recurrenceMonthlyMode: String = Reminder.MONTHLY_MODE_DAY_OF_MONTH,
        recurrenceYearlyMode: String = Reminder.YEARLY_MODE_SPECIFIC_DATE,
        recurrenceOrdinal: String = "",
        recurrenceWeekday: String = "",
        recurrenceYearlyMonth: Int = 0
    ) {
        if (title.isBlank()) {
            emitError("Task name cannot be empty")
            return
        }

        val safeInterval = if (recurrenceInterval < 1) 1 else recurrenceInterval
        val templateId = UUID.randomUUID().toString()

        val newReminder = Reminder(
            id = templateId,
            title = title,
            date = date,
            time = time,
            isActive = true,
            priority = priority,
            notes = notes,
            subTasksRaw = subTasksRaw,
            motivation = motivation,
            recurrenceType = recurrenceType,
            recurrenceInterval = safeInterval,
            notify7Days = notify7Days,
            notify24Hours = notify24Hours,
            notifyDueNow = notifyDueNow,
            planId = planId,
            recurrenceDaysOfWeek = recurrenceDaysOfWeek,
            recurrenceMonthlyMode = recurrenceMonthlyMode,
            recurrenceYearlyMode = recurrenceYearlyMode,
            recurrenceOrdinal = recurrenceOrdinal,
            recurrenceWeekday = recurrenceWeekday,
            recurrenceYearlyMonth = recurrenceYearlyMonth
        )

        val initialOccurrence = initialTaskOccurrence(newReminder)

        withContext(Dispatchers.IO) {
            reminderDao.createReminderWithOccurrence(newReminder, initialOccurrence)

            reminderScheduler.reconcile()
            updateWidget()
        }

        emitNotification(message = "Task scheduled successfully.", personalityAction = ActionType.TASK_CREATED)
    }

    private suspend fun finishOccurrenceCompletion(nextOccurrence: ReminderOccurrence?) {
        reminderScheduler.reconcile()

        if (nextOccurrence != null) {
            emitNotification(
                message = "Task completed — next occurrence: ${nextOccurrence.date} at ${nextOccurrence.time}.",
                personalityAction = ActionType.COMPLETION
            )
        } else {
            emitNotification(
                message = "Task marked as completed.",
                personalityAction = ActionType.COMPLETION
            )
        }

        checkAndIncrementStreak()
        InAppReviewEligibilityEngine.create(context).recordTaskCompletion()
    }

    private suspend fun handleToggleReminder(id: String, isActive: Boolean) {
        if (!processingIds.add(id)) {
            // Guard against rapid duplicate tap for the exact same occurrence ID
            return
        }

        try {
            withContext(Dispatchers.IO) {
                if (!isActive) {
                    // Resolve target occurrence and its templateId to enforce template-scoped cooldown
                    val targetOcc = reminderDao.getOccurrenceById(id)
                        ?: reminderDao.getOccurrencesForTemplate(id).firstOrNull { it.isPending() }
                    val templateId = targetOcc?.templateId ?: targetOcc?.id ?: id

                    val now = System.currentTimeMillis()
                    val cooldownUntil = templateCooldownUntil[templateId] ?: 0L
                    if (now < cooldownUntil) {
                        // Inside 500ms template completion cooldown; safely reject rapid tap
                        return@withContext
                    }
                    templateCooldownUntil[templateId] = now + 500L

                    // Complete task: run atomic transaction
                    val nextOccurrence = reminderDao.completeOccurrenceTransaction(id)

                    finishOccurrenceCompletion(nextOccurrence)
                } else {
                    // Restore task: run atomic restore transaction
                    val restoredOcc = reminderDao.restoreOccurrenceTransaction(id)
                    if (restoredOcc != null) {
                        reminderScheduler.reconcile()
                        emitNotification(
                            message = "Task restored.",
                            personalityAction = ActionType.TASK_RESTORED
                        )
                    } else {
                        emitNotification(
                            message = "An active task for this recurring schedule is already pending.",
                            personalityAction = null
                        )
                    }
                }
                updateWidget()
            }
        } finally {
            processingIds.remove(id)
        }
    }

    private suspend fun handleSnoozeReminder(occurrenceId: String) {
        snoozeOccurrence(occurrenceId, System.currentTimeMillis() + 300_000L)
    }

    suspend fun snoozeOccurrence(id: String, deadlineMs: Long, alert: AlarmDelivery? = null): Boolean =
        withContext(Dispatchers.IO) {
            if (alert != null) {
                if (alert.identity.ownerId != id || (alert.identity.kind != "occurrence" && alert.identity.purpose.period == null) ||
                    !reminderScheduler.performAction(alert, snooze = true, snoozeUntilMs = deadlineMs)
                ) return@withContext false
            } else {
                reminderDao.snoozeOccurrenceNotification(id, deadlineMs, System.currentTimeMillis())
                    ?: return@withContext false
                reminderScheduler.reconcile()
            }
            val updatedSnoozeCount = reminderDao.getOccurrenceById(id)?.snoozeCount ?: 1
            emitNotification(
                message = "Reminder snoozed.",
                personalityAction = ActionType.TASK_SNOOZED,
                snoozeCount = updatedSnoozeCount
            )
            updateWidget()
            true
        }

    suspend fun rescheduleOccurrence(
        id: String,
        date: java.time.LocalDate,
        time: java.time.LocalTime,
        alert: AlarmDelivery? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (alert != null) {
            if (alert.identity.ownerId != id || !reminderScheduler.moveFromAlert(alert, date, time)) return@withContext false
        } else {
            if (futureOccurrenceEpoch(date, time, System.currentTimeMillis()) == null) return@withContext false
            reminderDao.rescheduleOccurrence(id, date, time) ?: return@withContext false
            reminderScheduler.reconcile()
        }
        emitNotification("Task rescheduled.")
        updateWidget()
        true
    }

    private suspend fun handleToggleChecklistItem(occurrenceId: String, stepIndex: Int, isChecked: Boolean) {
        withContext(Dispatchers.IO) {
            val occurrence = reminderDao.getOccurrenceById(occurrenceId) ?: return@withContext
            val steps = occurrence.subTasksRaw.split("|").toMutableList()
            if (stepIndex in steps.indices) {
                val trimmed = steps[stepIndex].trim()
                val text = when {
                    trimmed.startsWith("[x] ") -> trimmed.substring(4)
                    trimmed.startsWith("[ ] ") -> trimmed.substring(4)
                    else -> trimmed
                }
                steps[stepIndex] = if (isChecked) "[x] $text" else "[ ] $text"
                val updatedSubTasks = steps.joinToString("|")
                reminderDao.updateOccurrenceChecklist(occurrenceId, updatedSubTasks)
            }
        }
    }

    private fun updateStreakState() {
        viewModelScope.launch(Dispatchers.IO) {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val lastDate = sharedPrefs.getString("last_streak_date", "")
            val yesterday = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -1)
            }.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it.time) }

            val validStreak = if (lastDate == today || lastDate == yesterday) {
                sharedPrefs.getInt("streak_count", 0)
            } else {
                0
            }

            _state.update { it?.copy(streak = validStreak) }
        }
    }

    private suspend fun checkAndIncrementStreak() {
        withContext(Dispatchers.IO) {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val lastDate = sharedPrefs.getString("last_streak_date", "")
            var currentStreak = sharedPrefs.getInt("streak_count", 0)

            if (lastDate != today) {
                val yesterday = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -1)
                }.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it.time) }

                if (lastDate == yesterday) {
                    currentStreak++
                } else {
                    currentStreak = 1
                }

                sharedPrefs.edit()
                    .putInt("streak_count", currentStreak)
                    .putString("last_streak_date", today)
                    .apply()
                
                _state.update { it?.copy(streak = currentStreak) }
            }
        }
    }

    private suspend fun changeWorkPeriodPlan(event: ReminderEvent.ChangeWorkPeriodPlan) {
        val changed = withContext(Dispatchers.IO) {
            reminderDao.changeWorkPeriodPlan(event.occurrenceId, event.expectedPlanId, event.planId)
        }
        if (changed) emitNotification("Plan membership updated.")
        else emitError("The task or Plan changed. Reopen the Plan picker and try again.")
    }

    private suspend fun handleDeleteReminder(id: String) {
        withContext(Dispatchers.IO) {
            reminderDao.deleteTemplateTransaction(id)
            reminderScheduler.reconcile()
            updateWidget()
        }
        emitNotification(message = "Task deleted.", personalityAction = ActionType.TASK_DELETED)
    }

    private suspend fun handleUpdateReminder(reminder: Reminder) {
        if (reminder.title.isBlank()) {
            emitError("Task name cannot be empty")
            return
        }

        try {
            withContext(Dispatchers.IO) { reminderDao.editReminderWithSessionGuard(reminder) }
        } catch (_: com.brixavier.tskr.data.WorkPeriodRecurrenceConflict) {
            emitError("This task has a Work Period and cannot repeat.")
            return
        } catch (_: com.brixavier.tskr.data.ActiveSessionEditConflict) {
            emitError("Stop the active session before deactivating this task.")
            return
        }

        // Post-Transaction Side Effects (Alarms, Widget, Notifications)
        withContext(Dispatchers.IO) {
            reminderScheduler.reconcile()
            updateWidget()
        }

        emitNotification(message = "Task updated.", personalityAction = ActionType.TASK_UPDATED)
    }

    private suspend fun handleAddPlan(
        id: String,
        name: String,
        description: String,
        icon: String,
        deadline: String?,
        category: String = "PERSONAL",
        categorySource: String = "AUTOMATIC",
        color: String = "SLATE",
        colorSource: String = "CATEGORY"
    ) {
        if (name.isBlank()) {
            emitError("Plan name cannot be empty")
            return
        }

        val newPlan = Plan(
            id = id,
            name = name,
            description = description,
            icon = icon,
            deadline = deadline,
            category = category,
            categorySource = categorySource,
            color = color,
            colorSource = colorSource
        )

        withContext(Dispatchers.IO) {
            reminderDao.insertPlan(newPlan)
        }

        emitNotification(message = "Plan created successfully.")
    }

    private suspend fun handleUpdatePlan(plan: Plan) {
        if (plan.name.isBlank()) {
            emitError("Plan name cannot be empty")
            return
        }

        withContext(Dispatchers.IO) {
            reminderDao.updatePlan(plan)
        }

        emitNotification(message = "Plan updated.")
    }

    private suspend fun handleDeletePlan(id: String) {
        val dbSectionIds = withContext(Dispatchers.IO) {
            reminderDao.getNoteSectionsForPlan(id).map { it.id }
        }
        val trackedSectionIds = noteSaveCoordinator.getPendingSectionIdsForPlan(id)
        val affectedSectionIds = (dbSectionIds + trackedSectionIds).distinct()

        noteSaveCoordinator.beginDeleting(affectedSectionIds)
        try {
            withContext(Dispatchers.IO) {
                reminderDao.deletePlanTransaction(id)
            }
            noteSaveCoordinator.confirmDeleted(affectedSectionIds)
            refreshPendingNoteOverlayInState()
            emitNotification(message = "Plan deleted.")
        } catch (e: CancellationException) {
            val deferred = noteSaveCoordinator.rollbackDeleting(affectedSectionIds)
            refreshPendingNoteOverlayInState()
            resumeDeferredSaves(deferred)
            throw e
        } catch (_: Exception) {
            val deferred = noteSaveCoordinator.rollbackDeleting(affectedSectionIds)
            refreshPendingNoteOverlayInState()
            resumeDeferredSaves(deferred)
            emitError("Failed to delete plan.")
        }
    }

    private fun resumeDeferredSaves(deferred: List<Pair<PlanNoteSection, Long>>) {
        deferred.forEach { (section, sequence) ->
            viewModelScope.launch {
                handleUpdateNoteSection(section, sequence, null)
            }
        }
    }

    private suspend fun handleCompletePlan(planId: String) {
        if (!processingPlanIds.add(planId)) {
            return
        }
        _state.update { it?.copy(processingPlanIds = it.processingPlanIds + planId) }
        try {
            val completedPlan = withContext(Dispatchers.IO) {
                reminderDao.completePlanTransaction(planId)
            }
            if (completedPlan != null) {
                val completedTs = completedPlan.completedAtMs ?: System.currentTimeMillis()
                emitNotification(
                    message = "Plan completed",
                    actionLabel = "Undo",
                    action = UserNotificationAction.UndoPlanCompletion(
                        planId = planId,
                        expectedCompletedAtMs = completedTs
                    )
                )
                updateWidget()
            } else {
                emitError("Could not complete plan.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emitError("Failed to complete plan. Please try again.")
        } finally {
            processingPlanIds.remove(planId)
            _state.update { it?.copy(processingPlanIds = it.processingPlanIds - planId) }
        }
    }

    private suspend fun handleReopenPlan(planId: String) {
        if (!processingPlanIds.add(planId)) {
            return
        }
        _state.update { it?.copy(processingPlanIds = it.processingPlanIds + planId) }
        try {
            val reopenedPlan = withContext(Dispatchers.IO) {
                reminderDao.reopenPlanTransaction(planId)
            }
            if (reopenedPlan != null) {
                emitNotification(message = "Plan reopened")
                updateWidget()
            } else {
                emitError("Could not reopen plan.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emitError("Failed to reopen plan. Please try again.")
        } finally {
            processingPlanIds.remove(planId)
            _state.update { it?.copy(processingPlanIds = it.processingPlanIds - planId) }
        }
    }

    private fun emitNotification(
        message: String,
        personalityAction: ActionType? = null,
        actionLabel: String? = null,
        action: UserNotificationAction? = null,
        snoozeCount: Int = 0
    ) {
        val notification = UserNotification(
            eventId = notificationIdGenerator.incrementAndGet(),
            message = message,
            isError = false,
            personalityAction = personalityAction,
            actionLabel = actionLabel,
            action = action,
            snoozeCount = snoozeCount
        )
        val undoTargetId = (action as? UserNotificationAction.UndoPlanCompletion)?.planId
        _state.update {
            it?.copy(
                activeNotification = notification,
                userMessage = message,
                userMessageAction = personalityAction,
                userMessageActionLabel = actionLabel,
                undoPlanId = undoTargetId,
                errorMessage = null
            )
        }
    }

    private fun emitError(message: String) {
        val notification = UserNotification(
            eventId = notificationIdGenerator.incrementAndGet(),
            message = message,
            isError = true,
            personalityAction = null,
            actionLabel = null,
            action = null
        )
        _state.update {
            it?.copy(
                activeNotification = notification,
                userMessage = null,
                userMessageAction = null,
                userMessageActionLabel = null,
                undoPlanId = null,
                errorMessage = message
            )
        }
    }

    private fun clearNotificationState() {
        _state.update {
            it?.copy(
                activeNotification = null,
                userMessage = null,
                userMessageAction = null,
                userMessageActionLabel = null,
                undoPlanId = null,
                errorMessage = null
            )
        }
    }

    private fun handleConsumeUserNotification(eventId: Long) {
        _state.update { current ->
            if (current?.activeNotification?.eventId == eventId) {
                current.copy(
                    activeNotification = null,
                    userMessage = null,
                    userMessageAction = null,
                    userMessageActionLabel = null,
                    undoPlanId = null,
                    errorMessage = null
                )
            } else {
                // Newer notification already replaced eventId; do not clear it.
                current
            }
        }
    }

    private suspend fun handleExecuteNotificationAction(
        eventId: Long,
        action: UserNotificationAction
    ) {
        if (!executedNotificationActionIds.add(eventId)) {
            return
        }
        when (action) {
            is UserNotificationAction.UndoPlanCompletion -> {
                val currentPlan = withContext(Dispatchers.IO) {
                    reminderDao.getPlanById(action.planId)
                } ?: return
                // Guard against stale Undo: only reopen if still completed with the exact completion timestamp
                if (!currentPlan.isCompleted() || currentPlan.completedAtMs != action.expectedCompletedAtMs) {
                    return
                }
                handleReopenPlan(action.planId)
            }
        }
    }

    private suspend fun handleAddNoteSection(planId: String, title: String, content: String) {
        withContext(Dispatchers.IO) {
            val existing = reminderDao.getNoteSectionsForPlan(planId)
            val nextSortOrder = if (existing.isNotEmpty()) existing.maxOf { it.sortOrder } + 1 else 0
            val section = PlanNoteSection(
                planId = planId,
                title = title,
                content = content,
                sortOrder = nextSortOrder
            )
            reminderDao.insertNoteSection(section)
        }
    }

    private fun refreshPendingNoteOverlayInState() {
        val baseSections = latestRoomNoteSections
        val reconciled = noteSaveCoordinator.reconcileWithRoom(baseSections)
        val pendingIds = noteSaveCoordinator.getPendingSectionIds()
        _state.update { current ->
            current?.copy(
                noteSections = reconciled,
                pendingNoteSectionIds = pendingIds
            )
        }
    }

    private suspend fun handleUpdateNoteSection(
        section: PlanNoteSection,
        sequence: Long,
        onResult: ((Boolean) -> Unit)? = null
    ) {
        val saved = withContext(Dispatchers.IO) {
            noteSaveCoordinator.saveIfLatest(section, sequence)
        }
        refreshPendingNoteOverlayInState()
        if (!saved && !noteSaveCoordinator.isDeletedOrDeleting(section.id) && !noteSaveCoordinator.isSuperseded(section.id, sequence)) {
            emitError("Failed to save note changes.")
        }
        onResult?.invoke(saved)
    }

    private suspend fun handleDeleteNoteSection(section: PlanNoteSection) {
        val ids = listOf(section.id)
        noteSaveCoordinator.beginDeleting(ids)
        try {
            withContext(Dispatchers.IO) {
                reminderDao.deleteNoteSection(section)
            }
            noteSaveCoordinator.confirmDeleted(ids)
            refreshPendingNoteOverlayInState()
        } catch (e: CancellationException) {
            val deferred = noteSaveCoordinator.rollbackDeleting(ids)
            refreshPendingNoteOverlayInState()
            resumeDeferredSaves(deferred)
            throw e
        } catch (_: Exception) {
            val deferred = noteSaveCoordinator.rollbackDeleting(ids)
            refreshPendingNoteOverlayInState()
            resumeDeferredSaves(deferred)
            emitError("Failed to delete note section.")
        }
    }

    private suspend fun handleReorderNoteSections(sections: List<PlanNoteSection>) {
        withContext(Dispatchers.IO) {
            sections.forEachIndexed { index, sec ->
                reminderDao.updateNoteSection(sec.copy(sortOrder = index, updatedAtMs = System.currentTimeMillis()))
            }
        }
    }

    private suspend fun handleAddPlanStep(planId: String, text: String) {
        withContext(Dispatchers.IO) {
            val existing = reminderDao.getStepsForPlan(planId)
            val nextSortOrder = if (existing.isNotEmpty()) existing.maxOf { it.sortOrder } + 1 else 0
            val step = PlanStep(
                planId = planId,
                text = text,
                isCompleted = false,
                sortOrder = nextSortOrder
            )
            reminderDao.insertStep(step)
        }
    }

    private suspend fun handleUpdatePlanStep(step: PlanStep) {
        withContext(Dispatchers.IO) {
            val updated = step.copy(updatedAtMs = System.currentTimeMillis())
            reminderDao.updateStep(updated)
        }
    }

    private suspend fun handleDeletePlanStep(step: PlanStep) {
        withContext(Dispatchers.IO) {
            reminderDao.deleteStep(step)
        }
    }

    private suspend fun handleReorderPlanSteps(steps: List<PlanStep>) {
        withContext(Dispatchers.IO) {
            steps.forEachIndexed { index, st ->
                reminderDao.updateStep(st.copy(sortOrder = index, updatedAtMs = System.currentTimeMillis()))
            }
        }
    }

    private fun updateWidget() {
        viewModelScope.launch(Dispatchers.IO) {
            refreshTaskWidgets(context)
        }
    }
}

/**
 * Maps Room templates and occurrences into unified presentation UI items with plan association.
 */
private fun mapToUiItems(
    templates: List<Reminder>,
    pendingOccurrences: List<ReminderOccurrence>,
    completedOccurrences: List<ReminderOccurrence>,
    plans: List<Plan>,
    periods: Map<String, com.brixavier.tskr.model.WorkPeriodState>
): List<ReminderUiItem> {
    val templateMap = templates.associateBy { it.id }
    val planMap = plans.associateBy { it.id }

    fun buildItem(occ: ReminderOccurrence): ReminderUiItem {
        val tmpl = occ.templateId?.let { templateMap[it] }
        val plan = occ.planId?.let { planMap[it] } ?: tmpl?.planId?.let { planMap[it] }
        return ReminderUiItem(
            occurrenceId = occ.id,
            templateId = occ.templateId,
            title = occ.title,
            date = occ.date,
            time = occ.time,
            priority = occ.priority,
            notes = tmpl?.notes ?: "",
            subTasksRaw = occ.subTasksRaw,
            motivation = tmpl?.motivation ?: "",
            status = occ.status,
            completedAtMs = occ.completedAtMs,
            recurrenceType = tmpl?.recurrenceType ?: Reminder.RECURRENCE_NONE,
            recurrenceInterval = tmpl?.recurrenceInterval ?: 1,
            notify7Days = occ.notify7Days,
            notify24Hours = occ.notify24Hours,
            notifyDueNow = occ.notifyDueNow,
            planId = plan?.id,
            planName = plan?.name,
            planIcon = plan?.icon,
            snoozeCount = occ.snoozeCount,
            workPeriod = periods[occ.id]?.period
        )
    }

    val pendingUiItems = pendingOccurrences.map { buildItem(it) }
    val completedUiItems = completedOccurrences.map { buildItem(it) }

    return pendingUiItems + completedUiItems
}

internal fun initialTaskOccurrence(task: Reminder) = ReminderOccurrence(
    templateId = task.id, title = task.title, priority = task.priority, date = task.date, time = task.time,
    nominalRecurrenceDate = task.date.takeIf { task.isRecurring() },
    subTasksRaw = resetChecklistFromTemplate(task.subTasksRaw),
    notify7Days = task.notify7Days, notify24Hours = task.notify24Hours, notifyDueNow = task.notifyDueNow,
    planId = task.planId
)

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

internal enum class PendingRevisionState {
    PENDING,
    DEFERRED,
    FAILED,
    COMMITTED
}

/**
 * Deterministic per-document write coordinator owned by [ReminderBloc] (`viewModelScope`).
 * Ensures ordered writes per section, maintains a bounded per-section revision overlay
 * distinguishing PENDING, DEFERRED (during tentative deletion), FAILED (recoverable on re-entry),
 * and COMMITTED (evicted when Room Flow catches up with matching content & monotonic timestamp),
 * coordinates parent-plan and section deletion with rollback/resume on failure or cancellation,
 * preserves coroutine [CancellationException] propagation, and reports genuine database write failures.
 */
internal class NoteSectionSaveCoordinator(
    private val existsCheck: suspend (String) -> Boolean,
    private val persistSection: suspend (PlanNoteSection) -> Unit,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private data class PendingEntry(
        val section: PlanNoteSection,
        val sequence: Long,
        val state: PendingRevisionState,
        val committedUpdatedAtMs: Long? = null
    )

    private val sequenceGenerator = AtomicLong(0L)
    private val latestAcceptedSeq = ConcurrentHashMap<String, Long>()
    private val lastCommittedAtMs = ConcurrentHashMap<String, Long>()
    private val sectionMutexes = ConcurrentHashMap<String, Mutex>()
    private val deletedSectionIds = Collections.synchronizedSet(mutableSetOf<String>())
    private val deletingSectionIds = Collections.synchronizedSet(mutableSetOf<String>())
    private val pendingEntries = ConcurrentHashMap<String, PendingEntry>()

    fun nextSequence(sectionId: String): Long {
        val seq = sequenceGenerator.incrementAndGet()
        latestAcceptedSeq.compute(sectionId) { _, prev ->
            if (prev == null || seq > prev) seq else prev
        }
        return seq
    }

    fun registerPendingSave(section: PlanNoteSection): Long {
        val seq = nextSequence(section.id)
        if (!isDeleted(section.id)) {
            val initialState = if (isDeleting(section.id)) {
                PendingRevisionState.DEFERRED
            } else {
                PendingRevisionState.PENDING
            }
            pendingEntries.compute(section.id) { _, prev ->
                if (prev == null || seq >= prev.sequence) {
                    PendingEntry(
                        section = section,
                        sequence = seq,
                        state = initialState,
                        committedUpdatedAtMs = null
                    )
                } else {
                    prev
                }
            }
        }
        return seq
    }

    fun getPendingSectionIdsForPlan(planId: String): List<String> =
        pendingEntries.values.filter { it.section.planId == planId }.map { it.section.id }

    fun getRevisionState(sectionId: String): PendingRevisionState? =
        pendingEntries[sectionId]?.state

    fun hasPendingSave(sectionId: String): Boolean {
        val st = pendingEntries[sectionId]?.state ?: return false
        return st == PendingRevisionState.PENDING || st == PendingRevisionState.DEFERRED
    }

    fun hasFailedSave(sectionId: String): Boolean =
        pendingEntries[sectionId]?.state == PendingRevisionState.FAILED

    fun getPendingSectionIds(): Set<String> =
        pendingEntries.values
            .filter { it.state != PendingRevisionState.COMMITTED }
            .map { it.section.id }
            .toSet()

    fun reconcileWithRoom(roomSections: List<PlanNoteSection>): List<PlanNoteSection> {
        if (pendingEntries.isEmpty() && deletedSectionIds.isEmpty()) return roomSections
        return roomSections.mapNotNull { roomSec ->
            if (roomSec.id in deletedSectionIds) return@mapNotNull null
            val entry = pendingEntries[roomSec.id] ?: return@mapNotNull roomSec
            val committedAt = entry.committedUpdatedAtMs
            if (entry.state == PendingRevisionState.COMMITTED &&
                committedAt != null &&
                roomSec.updatedAtMs >= committedAt &&
                roomSec.content == entry.section.content
            ) {
                // Room Flow has caught up with the committed revision; evict overlay entry
                pendingEntries.remove(roomSec.id, entry)
                roomSec
            } else {
                entry.section
            }
        }
    }

    fun beginDeleting(sectionIds: Collection<String>) {
        if (sectionIds.isEmpty()) return
        deletingSectionIds.addAll(sectionIds)
    }

    fun confirmDeleted(sectionIds: Collection<String>) {
        if (sectionIds.isEmpty()) return
        deletedSectionIds.addAll(sectionIds)
        deletingSectionIds.removeAll(sectionIds.toSet())
        sectionIds.forEach {
            pendingEntries.remove(it)
            lastCommittedAtMs.remove(it)
        }
    }

    /**
     * Rolls back tentative deletion markers and returns any deferred pending revisions
     * whose saves were skipped during the failed/cancelled deletion so callers can safely resume them.
     */
    fun rollbackDeleting(sectionIds: Collection<String>): List<Pair<PlanNoteSection, Long>> {
        if (sectionIds.isEmpty()) return emptyList()
        deletingSectionIds.removeAll(sectionIds.toSet())
        val deferredToResume = mutableListOf<Pair<PlanNoteSection, Long>>()
        sectionIds.forEach { id ->
            pendingEntries.computeIfPresent(id) { _, existing ->
                if (existing.state == PendingRevisionState.DEFERRED && !isDeleted(id)) {
                    deferredToResume.add(existing.section to existing.sequence)
                    existing.copy(state = PendingRevisionState.PENDING)
                } else {
                    existing
                }
            }
        }
        return deferredToResume
    }

    fun markDeleted(sectionId: String) {
        confirmDeleted(listOf(sectionId))
    }

    fun isDeleted(sectionId: String): Boolean = sectionId in deletedSectionIds

    fun isDeleting(sectionId: String): Boolean = sectionId in deletingSectionIds

    fun isDeletedOrDeleting(sectionId: String): Boolean =
        sectionId in deletedSectionIds || sectionId in deletingSectionIds

    fun isSuperseded(sectionId: String, sequence: Long): Boolean {
        val latest = latestAcceptedSeq[sectionId] ?: return false
        return sequence < latest
    }

    private fun clearPendingIfMatches(sectionId: String, sequence: Long) {
        pendingEntries.computeIfPresent(sectionId) { _, existing ->
            if (existing.sequence == sequence) null else existing
        }
    }

    private fun markDeferredIfMatches(sectionId: String, sequence: Long) {
        pendingEntries.computeIfPresent(sectionId) { _, existing ->
            if (existing.sequence == sequence) existing.copy(state = PendingRevisionState.DEFERRED) else existing
        }
    }

    private fun markFailedIfMatches(sectionId: String, sequence: Long) {
        pendingEntries.computeIfPresent(sectionId) { _, existing ->
            if (existing.sequence == sequence) existing.copy(state = PendingRevisionState.FAILED) else existing
        }
    }

    suspend fun saveIfLatest(section: PlanNoteSection, sequence: Long): Boolean {
        if (isDeleted(section.id) || isSuperseded(section.id, sequence)) {
            clearPendingIfMatches(section.id, sequence)
            return false
        }
        if (isDeleting(section.id)) {
            // Tentative deletion in progress: defer without discarding pending content
            markDeferredIfMatches(section.id, sequence)
            return false
        }
        val mutex = sectionMutexes.computeIfAbsent(section.id) { Mutex() }
        return mutex.withLock {
            if (isDeleted(section.id) || isSuperseded(section.id, sequence)) {
                clearPendingIfMatches(section.id, sequence)
                return@withLock false
            }
            if (isDeleting(section.id)) {
                markDeferredIfMatches(section.id, sequence)
                return@withLock false
            }
            try {
                if (!existsCheck(section.id)) {
                    clearPendingIfMatches(section.id, sequence)
                    return@withLock false
                }
                val prevCommitted = lastCommittedAtMs[section.id] ?: 0L
                val commitTimestamp = maxOf(clock(), section.updatedAtMs + 1L, prevCommitted + 1L)
                val updated = section.copy(updatedAtMs = commitTimestamp)
                persistSection(updated)
                lastCommittedAtMs[section.id] = commitTimestamp
                pendingEntries.computeIfPresent(section.id) { _, existing ->
                    if (existing.sequence == sequence) {
                        existing.copy(
                            section = updated,
                            state = PendingRevisionState.COMMITTED,
                            committedUpdatedAtMs = commitTimestamp
                        )
                    } else {
                        existing
                    }
                }
                true
            } catch (e: CancellationException) {
                clearPendingIfMatches(section.id, sequence)
                throw e
            } catch (_: Exception) {
                // Retain latest failed revision in memory for recovery & retry while ViewModel lives
                markFailedIfMatches(section.id, sequence)
                false
            }
        }
    }
}
