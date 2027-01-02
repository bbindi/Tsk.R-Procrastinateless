package com.brixavier.tskr.scheduler

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.room.withTransaction
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.data.OccurrenceCompletion
import com.brixavier.tskr.data.AlarmState
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ActivitySessionToken
import com.brixavier.tskr.model.ChangeActivitySessionResult
import com.brixavier.tskr.model.futureOccurrenceEpoch
import com.brixavier.tskr.model.ordinaryAdvanceEpoch
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.widget.WidgetUpdateWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import com.brixavier.tskr.data.WorkPeriodReminder
import com.brixavier.tskr.model.WorkPeriodEligibility
import com.brixavier.tskr.model.WorkPeriodReminderPurpose
import com.brixavier.tskr.model.WorkPeriodStatus
import com.brixavier.tskr.model.StartActivitySessionResult
import com.brixavier.tskr.model.workPeriodInstant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

internal const val PERIOD_SKIPPED = 256

class ReminderScheduler(
    context: Context,
    private val database: ReminderDatabase = ReminderDatabase.getDatabase(context),
    private val sessionClock: () -> ActivitySessionTime = { ActivitySessionTime.now(context) },
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val context = context.applicationContext
    private val alarms = this.context.getSystemService(AlarmManager::class.java)
    private val notifications = this.context.getSystemService(NotificationManager::class.java)
    private val alarmDao = database.alarmDao()
    private val reminders = database.reminderDao()
    private val periods = database.workPeriodDao()

    companion object {
        const val EXTRA_OCCURRENCE_ID = "EXTRA_OCCURRENCE_ID"
        const val EXTRA_TEMPLATE_ID = "EXTRA_TEMPLATE_ID"
        const val EXTRA_REMINDER_ID = "EXTRA_REMINDER_ID"
        const val EXTRA_REMINDER_TITLE = "EXTRA_REMINDER_TITLE"
        const val EXTRA_REMINDER_PRIORITY = "EXTRA_REMINDER_PRIORITY"
        const val EXTRA_ALARM_STAGE = "EXTRA_ALARM_STAGE"
        const val STAGE_7_DAYS = "STAGE_7_DAYS"
        const val STAGE_24_HOURS = "STAGE_24_HOURS"
        const val STAGE_DUE_NOW = "STAGE_DUE_NOW"
        private const val TAG = "ReminderScheduler"
        private const val ALARM_ACTION = "com.brixavier.tskr.DELIVER_ALARM_V1"
        private val reconciliation = Mutex()
        private val foregroundConfiguration = java.util.concurrent.atomic.AtomicReference<String>()

        // Retained for legacy diagnostics/tests. Canonical alarms never use this hash as identity.
        fun getRequestCode(id: String, stage: String): Int {
            val offset = when (stage) {
                STAGE_7_DAYS -> 1
                STAGE_24_HOURS -> 2
                STAGE_DUE_NOW -> 3
                else -> 9
            }
            return (id.hashCode() and 0x00ffffff) * 10 + offset
        }

        fun notificationTag(identity: AlarmIdentity): String = identity.uri().toString()
    }

    private data class Desired(
        val title: String,
        val priority: String,
        val date: String,
        val time: String,
        val week: Boolean,
        val day: Boolean,
        val due: Boolean,
        val snooze: Long?
    ) {
        fun deadlines(): Map<AlarmPurpose, Long> = buildMap {
            val local = LocalDateTime.parse("${date}T${time}")
            val zone = ZoneId.systemDefault()
            fun epoch(date: LocalDateTime) = date.atZone(zone).toInstant().toEpochMilli()
            fun ordinary(purpose: AlarmPurpose, delivery: Long) {
                if (snooze == null || delivery > snooze) put(purpose, delivery)
            }
            if (week) ordinary(AlarmPurpose.ADVANCE_WEEK, ordinaryAdvanceEpoch(local, zone, 7))
            if (day) ordinary(AlarmPurpose.ADVANCE_DAY, ordinaryAdvanceEpoch(local, zone, 1))
            if (due) ordinary(AlarmPurpose.DUE, epoch(local))
            snooze?.let { put(AlarmPurpose.SNOOZE, it) }
        }
    }

    private suspend fun desired(state: AlarmState): Desired? {
        if (state.kind == "occurrence") {
            if (reminders.occurrenceHasWorkPeriod(state.ownerId)) return null
            val occurrence = reminders.getOccurrenceById(state.ownerId)?.takeIf { it.isPending() } ?: return null
            val owner = occurrence.templateId?.let { reminders.getReminderById(it) }
                ?: reminders.getReminderById(occurrence.id)
            if (owner?.isActive == false) return null
            return Desired(occurrence.title, occurrence.priority, occurrence.date ?: return null, occurrence.time ?: return null,
                occurrence.notify7Days, occurrence.notify24Hours, occurrence.notifyDueNow, occurrence.snoozedUntilMs)
        }
        val template = reminders.getReminderById(state.ownerId)?.takeIf { it.isActive } ?: return null
        if (alarmDao.hasPendingOccurrence(template.id)) return null
        return Desired(template.title, template.priority, template.date ?: return null, template.time ?: return null,
            template.notify7Days, template.notify24Hours, template.notifyDueNow, state.legacySnoozeMs)
    }

    suspend fun recoverOnForeground() {
        val exact = canScheduleExact()
        val configuration = "${zone().id}:$exact:${ActivityCheckNotification.canPost(context)}:" +
            "${canPostWorkPeriodReminder(context)}:" +
            canPostWorkPeriodReminder(context, WorkPeriodReminderPurpose.END)
        val recover = foregroundConfiguration.getAndSet(configuration) != configuration
        if (recover) {
            // First foreground after process death may follow a commit with no widget callback.
            try {
                WidgetUpdateWorker.enqueueRestoreRefresh(context)
            } catch (failure: Exception) {
                Log.w(TAG, "Widget recovery deferred to periodic refresh", failure)
            }
        }
        reconcile(recover = recover)
    }

    suspend fun requestRecovery() {
        reconciliation.withLock { alarmDao.reapply() }
        enqueue()
    }

    suspend fun isCurrent(delivery: AlarmDelivery): Boolean = database.withTransaction {
        val id = delivery.identity
        if (id.purpose.period != null) return@withTransaction currentPeriod(delivery) != null
        val state = alarmDao.state(id.kind, id.ownerId) ?: return@withTransaction false
        state.generation == delivery.generation && state.claimed and id.purpose.bit != 0 && desired(state) != null
    }

    fun enqueue() {
        val request = OneTimeWorkRequestBuilder<AlarmReconciliationWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("reminder-alarm-reconciliation", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    suspend fun reconcile(recover: Boolean = false) {
        try {
            if (!drain(recover, awaitStatus = recover)) enqueue()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Alarm reconciliation needs retry", e)
            enqueue()
        }
    }

    internal suspend fun drain(recover: Boolean = false, awaitStatus: Boolean = false): Boolean = reconciliation.withLock {
        if (recover) alarmDao.reapply()
        var cursor: AlarmState? = null
        repeat(8) {
            val batch = alarmDao.dirty(32, cursor?.kind.orEmpty(), cursor?.ownerId.orEmpty())
            if (batch.isEmpty()) return@withLock alarmDao.dirty(1).isEmpty()
            for (state in batch) {
                try {
                    applyState(state)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Log.e(TAG, "Could not reconcile an alarm owner", failure)
                }
                cursor = state
            }
        }
        alarmDao.dirty(1).isEmpty()
    }.also {
        if (awaitStatus) ActivityStatusNotification.refreshCurrent(context)
        else ActivityStatusNotification.requestRefresh(context)
    }

    private suspend fun applyState(state: AlarmState) {
        val purpose = AlarmPurpose.entries.find { it.period != null && it.name == state.kind }
        if (purpose != null) {
            applyPeriodState(state, purpose)
            return
        }
        if (state.kind == "activity") {
            applyActivityState(state)
            return
        }
        val current = database.withTransaction {
            if (alarmDao.state(state.kind, state.ownerId) != state) return@withTransaction null
            Pair(Unit, desired(state))
        } ?: return
        val desiredState = current.second
        val deadlines = try {
            desiredState?.deadlines().orEmpty()
        } catch (failure: java.time.format.DateTimeParseException) {
            Log.w(TAG, "Ignoring an invalid local reminder schedule", failure)
            emptyMap()
        }
        retireLegacyAlarms(state.ownerId)
        val now = clock()
        for (purpose in AlarmPurpose.entries.filter { it != AlarmPurpose.ACTIVITY_CHECK && it.period == null }) {
            val id = AlarmIdentity(state.kind, state.ownerId, purpose)
            val deadline = deadlines[purpose]
            val claimed = state.claimed and purpose.bit != 0
            val suppressOrdinary = purpose != AlarmPurpose.SNOOZE &&
                desiredState?.snooze != null && state.claimed and AlarmPurpose.SNOOZE.bit == 0
            if (deadline != null && !claimed && !suppressOrdinary &&
                (deadline > now || purpose == AlarmPurpose.SNOOZE)
            ) {
                schedule(id, state.generation, deadline)
            } else {
                cancel(id)
            }
            if (!claimed) notifications.cancel(notificationTag(id), 0)
            if (desiredState != null && claimed && state.published and purpose.bit == 0) {
                publish(AlarmDelivery(id, state.generation))
            }
        }
        if (desiredState == null) alarmDao.remove(state.kind, state.ownerId, state.generation)
        else alarmDao.applied(state.kind, state.ownerId, state.generation, state.claimed)
    }

    suspend fun receive(intent: Intent) {
        val delivery = AlarmDelivery.read(intent) ?: return
        if (intent.action != ALARM_ACTION || intent.data != delivery.identity.uri()) return
        val id = delivery.identity
        val trigger = intent.getLongExtra(AlarmDelivery.EXTRA_TRIGGER_MS, Long.MIN_VALUE)
        if (id.purpose.period != null) {
            receivePeriod(delivery, trigger)
            return
        }
        if (id.purpose == AlarmPurpose.ACTIVITY_CHECK) {
            receiveActivityCheck(delivery, trigger)
            return
        }
        val claimed = database.withTransaction {
            val state = alarmDao.state(id.kind, id.ownerId) ?: return@withTransaction false
            if (state.generation != delivery.generation || clock() < trigger) return@withTransaction false
            val desired = desired(state) ?: return@withTransaction false
            if (desired.deadlines()[id.purpose] != trigger) return@withTransaction false
            if (id.purpose != AlarmPurpose.SNOOZE && desired.snooze != null &&
                state.claimed and AlarmPurpose.SNOOZE.bit == 0) return@withTransaction false
            alarmDao.claim(id.kind, id.ownerId, state.generation, id.purpose.bit) == 1
        }
        if (claimed) reconcile()
    }

    private data class PeriodAlarm(
        val title: String,
        val status: WorkPeriodStatus?,
        val deadline: Long?
    )

    private suspend fun periodAlarm(id: AlarmIdentity, row: WorkPeriodReminder): PeriodAlarm? {
        val owner = periods.owner(id.ownerId) ?: return null
        if (owner.eligibility() != WorkPeriodEligibility.ELIGIBLE) return null
        val occurrence = reminders.getOccurrenceById(id.ownerId) ?: return null
        val time = Clock.fixed(Instant.ofEpochMilli(clock()), zone())
        val state = owner.state(time)
        val configured = LocalDateTime.parse(row.localTime)
        val deadline = if (state.issue == null) configured.workPeriodInstant(time.zone)?.toEpochMilli() else null
        return PeriodAlarm(occurrence.title, state.status, deadline)
    }

    private suspend fun currentPeriod(delivery: AlarmDelivery): PeriodAlarm? {
        val id = delivery.identity
        val purpose = id.purpose.period ?: return null
        val state = alarmDao.state(id.kind, id.ownerId) ?: return null
        if (state.generation != delivery.generation || state.claimed and id.purpose.bit == 0 ||
            state.published and PERIOD_SKIPPED != 0
        ) return null
        val row = periods.reminder(id.ownerId, purpose) ?: return null
        val current = periodAlarm(id, row) ?: return null
        return current.takeIf { it.deadline != null && it.deadline == row.resolvedMs }
    }

    private suspend fun applyPeriodState(state: AlarmState, purpose: AlarmPurpose) {
        val id = AlarmIdentity(state.kind, state.ownerId, purpose)
        val configured = checkNotNull(purpose.period)
        val resolved = database.withTransaction {
            if (alarmDao.state(id.kind, id.ownerId) != state) return@withTransaction null
            val row = periods.reminder(id.ownerId, configured)
            if (row == null) return@withTransaction Triple(state, null, false)
            val plan = periodAlarm(id, row)
            var current = state
            if (plan?.deadline != row.resolvedMs) {
                periods.rememberResolution(id.ownerId, configured, plan?.deadline)
                alarmDao.rotatePeriodResolution(id.kind, id.ownerId, state.generation)
                current = checkNotNull(alarmDao.state(id.kind, id.ownerId))
            }
            Triple(current, plan, true)
        } ?: return
        val (current, plan, retained) = resolved
        val deadline = plan?.deadline?.let { current.legacySnoozeMs ?: it }
        val expiredStart = configured == WorkPeriodReminderPurpose.START && current.legacySnoozeMs == null &&
            plan?.status == WorkPeriodStatus.OVERDUE && current.published and purpose.bit == 0
        if (expiredStart) {
            cancel(id)
            notifications.cancel(notificationTag(id), 0)
            alarmDao.published(id.kind, id.ownerId, current.generation, PERIOD_SKIPPED)
        } else if (deadline == null || current.published and (purpose.bit or PERIOD_SKIPPED) != 0) {
            cancel(id)
            if (current.claimed and purpose.bit == 0 || current.generation != state.generation || deadline == null) {
                notifications.cancel(notificationTag(id), 0)
            }
        } else if (current.claimed and purpose.bit != 0) {
            cancel(id)
            if (!canPostWorkPeriodReminder(context, configured, plan.status)) {
                // Permission recovery marks this row dirty again without losing its claim.
                alarmDao.applied(id.kind, id.ownerId, current.generation, current.claimed)
                return
            }
            val delivery = AlarmDelivery(id, current.generation)
            val confirmed = database.withTransaction { currentPeriod(delivery) }
            if (confirmed != null) {
                publishWorkPeriodReminder(context, delivery, confirmed.title, confirmed.status)
                if (alarmDao.published(id.kind, id.ownerId, current.generation, purpose.bit) == 0) {
                    notifications.cancel(notificationTag(id), 0)
                }
            }
        } else {
            notifications.cancel(notificationTag(id), 0)
            val elapsed = deadline <= clock()
            val obsolete = elapsed && current.legacySnoozeMs == null &&
                (configured == WorkPeriodReminderPurpose.CHECK_IN ||
                    configured == WorkPeriodReminderPurpose.START && plan.status == WorkPeriodStatus.OVERDUE)
            if (obsolete) {
                cancel(id)
                alarmDao.published(id.kind, id.ownerId, current.generation, PERIOD_SKIPPED)
            } else {
                schedule(id, current.generation, deadline)
            }
        }
        if (retained) alarmDao.applied(id.kind, id.ownerId, current.generation, current.claimed)
        else alarmDao.remove(id.kind, id.ownerId, current.generation)
    }

    private suspend fun receivePeriod(delivery: AlarmDelivery, trigger: Long) {
        val id = delivery.identity
        val claimed = database.withTransaction {
            val state = alarmDao.state(id.kind, id.ownerId) ?: return@withTransaction false
            if (state.generation != delivery.generation || state.published and PERIOD_SKIPPED != 0 ||
                clock() < trigger
            ) return@withTransaction false
            val row = periods.reminder(id.ownerId, checkNotNull(id.purpose.period)) ?: return@withTransaction false
            val plan = periodAlarm(id, row) ?: return@withTransaction false
            val deadline = plan.deadline ?: return@withTransaction false
            if (deadline != row.resolvedMs || trigger != (state.legacySnoozeMs ?: deadline)) return@withTransaction false
            if (id.purpose.period == WorkPeriodReminderPurpose.START &&
                state.legacySnoozeMs == null && plan.status == WorkPeriodStatus.OVERDUE
            ) return@withTransaction false
            alarmDao.claim(id.kind, id.ownerId, state.generation, id.purpose.bit) == 1
        }
        if (claimed) reconcile()
    }

    suspend fun startFromPeriod(delivery: AlarmDelivery, durationMs: Long?): StartActivitySessionResult {
        val result = database.withTransaction {
            if (currentPeriod(delivery) == null) return@withTransaction StartActivitySessionResult.IneligibleOccurrence
            reminders.startActivitySession(delivery.identity.ownerId, durationMs, sessionClock())
        }
        if (result is StartActivitySessionResult.Started) reconcile()
        return result
    }

    private suspend fun applyActivityState(state: AlarmState) {
        val id = AlarmIdentity("activity", state.ownerId, AlarmPurpose.ACTIVITY_CHECK)
        val time = sessionClock()
        val reconciled = database.withTransaction {
            if (alarmDao.state(state.kind, state.ownerId)?.generation != state.generation) return@withTransaction null
            var session = eligibleSession(state.ownerId)
            if (session?.state == ActivitySessionState.WORKING && session.checkDeadlineEpochMs != null) {
                val remaining = checkNotNull(session.remainingMs(time))
                if (remaining == 0L) {
                    reminders.markActivitySessionCheckDue(ActivitySessionToken(session.id, session.revision), time)
                    session = eligibleSession(state.ownerId)
                } else if (time.bootCount != null && time.bootCount != session.checkDeadlineBootCount &&
                    remaining <= Long.MAX_VALUE - time.elapsedRealtimeMs
                ) {
                    session = session.copy(
                        checkDeadlineElapsedMs = time.elapsedRealtimeMs + remaining,
                        checkDeadlineBootCount = time.bootCount
                    )
                    reminders.updateActivitySession(session)
                }
            }
            checkNotNull(alarmDao.state(state.kind, state.ownerId)) to session
        } ?: return
        val (current, session) = reconciled
        when {
            session == null || session.checkDeadlineEpochMs == null && session.state != ActivitySessionState.CHECK_DUE -> {
                cancel(id)
                notifications.cancel(notificationTag(id), 0)
                alarmDao.remove(id.kind, id.ownerId, current.generation)
                return
            }
            session.state == ActivitySessionState.CHECK_DUE -> {
                cancel(id)
                if (current.published and id.purpose.bit == 0 && ActivityCheckNotification.canPost(context)) {
                    val occurrence = reminders.getOccurrenceById(session.occurrenceId)
                    val latest = alarmDao.state(id.kind, id.ownerId)
                    if (occurrence?.isPending() == true && latest?.generation == current.generation &&
                        latest.published and id.purpose.bit == 0
                    ) {
                        ActivityCheckNotification.publish(context, AlarmDelivery(id, current.generation), session, occurrence.title)
                        if (ActivityCheckNotification.canPost(context) &&
                            alarmDao.published(id.kind, id.ownerId, current.generation, id.purpose.bit) == 0
                        ) {
                            notifications.cancel(notificationTag(id), 0)
                        }
                    }
                }
            }
            else -> {
                notifications.cancel(notificationTag(id), 0)
                val elapsed = session.checkDeadlineBootCount != null && session.checkDeadlineBootCount == time.bootCount
                val deadline = if (elapsed) session.checkDeadlineElapsedMs else session.checkDeadlineEpochMs
                schedule(id, current.generation, checkNotNull(deadline), elapsed, time)
            }
        }
        alarmDao.applied(id.kind, id.ownerId, current.generation, current.claimed)
    }

    private suspend fun eligibleSession(id: String): ActivitySession? =
        reminders.getActivitySession(id)?.takeIf {
            it.state != ActivitySessionState.ENDED && reminders.isSessionEligible(it.occurrenceId)
        }

    private suspend fun receiveActivityCheck(delivery: AlarmDelivery, trigger: Long) {
        val id = delivery.identity
        val accepted = database.withTransaction {            val state = alarmDao.state(id.kind, id.ownerId) ?: return@withTransaction false
            val session = eligibleSession(id.ownerId) ?: return@withTransaction false
            if (state.generation != delivery.generation || session.state != ActivitySessionState.WORKING) {
                return@withTransaction false
            }
            val time = sessionClock()
            val elapsed = session.checkDeadlineBootCount != null && session.checkDeadlineBootCount == time.bootCount
            val deadline = if (elapsed) session.checkDeadlineElapsedMs else session.checkDeadlineEpochMs
            if (deadline != trigger) return@withTransaction false
            reminders.markActivitySessionCheckDue(ActivitySessionToken(session.id, session.revision), time)
            alarmDao.markDirty(id.kind, id.ownerId)
            true
        }
        if (accepted) reconcile()
    }

    suspend fun activityCheckSession(request: ActivityCheckRequest): ActivitySession? = database.withTransaction {
        currentActivityCheck(request)
    }

    private suspend fun currentActivityCheck(request: ActivityCheckRequest): ActivitySession? {
        val id = request.delivery.identity
        if (id.kind != "activity" || id.purpose != AlarmPurpose.ACTIVITY_CHECK) return null
        val state = alarmDao.state(id.kind, id.ownerId) ?: return null
        if (state.generation != request.delivery.generation || state.claimed and id.purpose.bit == 0) return null
        return eligibleSession(id.ownerId)?.takeIf {
            it.state == ActivitySessionState.CHECK_DUE && it.revision == request.revision &&
                it.occurrenceId == request.occurrenceId
        }
    }

    suspend fun actOnActivityCheck(request: ActivityCheckRequest, durationMs: Long? = null): Boolean {
        val accepted = database.withTransaction {
            val session = currentActivityCheck(request) ?: return@withTransaction false
            val token = ActivitySessionToken(session.id, session.revision)
            val now = sessionClock()
            when (request.route) {
                "complete" -> reminders.completeActivityTransaction(token, now.epochMs).first is ChangeActivitySessionResult.Changed
                "continue" -> reminders.continueActivitySession(token) is ChangeActivitySessionResult.Changed
                "stop" -> reminders.stopActivitySession(token, now) is ChangeActivitySessionResult.Changed
                "extend" -> durationMs != null &&
                    reminders.extendActivitySession(token, durationMs, now) is ChangeActivitySessionResult.Changed
                "dismiss" -> {
                    val id = request.delivery.identity
                    alarmDao.published(id.kind, id.ownerId, request.delivery.generation, id.purpose.bit) == 1
                }
                else -> false
            }
        }
        if (accepted) reconcile()
        return accepted
    }

    private suspend fun publish(delivery: AlarmDelivery) {
        val id = delivery.identity
        val current = database.withTransaction {
            val state = alarmDao.state(id.kind, id.ownerId) ?: return@withTransaction null
            if (state.generation != delivery.generation || state.claimed and id.purpose.bit == 0 ||
                state.published and id.purpose.bit != 0) return@withTransaction null
            desired(state)
        } ?: return
        if (notifications.areNotificationsEnabled()) {
            AlarmReceiver().publish(context, delivery, current.title, current.priority)
        }
        val applied = alarmDao.published(id.kind, id.ownerId, delivery.generation, id.purpose.bit)
        if (applied == 0) notifications.cancel(notificationTag(id), 0)
    }

    suspend fun performAction(delivery: AlarmDelivery, snooze: Boolean, snoozeUntilMs: Long? = null): Boolean {
        val id = delivery.identity
        val accepted = database.withTransaction {
            if (id.purpose.period != null) {
                if (currentPeriod(delivery) == null) return@withTransaction false
                val now = clock()
                if (snooze) {
                    val until = snoozeUntilMs ?: now + 300_000L
                    if (until <= now) return@withTransaction false
                    alarmDao.snoozePeriod(id.kind, id.ownerId, until)
                } else {
                    return@withTransaction reminders.completeOccurrenceTransaction(id.ownerId, now) is OccurrenceCompletion.Applied
                }
                return@withTransaction true
            }
            val state = alarmDao.state(id.kind, id.ownerId) ?: return@withTransaction false
            if (state.generation != delivery.generation || state.claimed and id.purpose.bit == 0 ||
                desired(state) == null
            ) {
                return@withTransaction false
            }
            val now = clock()
            val until = snoozeUntilMs ?: now + 300_000L
            if (snooze && until <= now) return@withTransaction false
            when {
                id.kind == "occurrence" && snooze ->
                    reminders.snoozeOccurrenceNotification(id.ownerId, until, now) != null
                id.kind == "occurrence" ->
                    reminders.completeOccurrenceTransaction(id.ownerId, now) is OccurrenceCompletion.Applied
                // Legacy template alarms are eligible only when desired() finds no pending occurrence.
                snooze -> alarmDao.snoozeTemplate(id.ownerId, until) == 1
                else -> {
                    val reminder = reminders.getReminderById(id.ownerId) ?: return@withTransaction false
                    reminders.update(reminder.copy(isActive = false))
                    true
                }
            }
        }
        if (accepted) reconcile()
        return accepted
    }

    suspend fun moveFromAlert(delivery: AlarmDelivery, date: java.time.LocalDate, time: java.time.LocalTime): Boolean {
        val moved = database.withTransaction {
            if (delivery.identity.kind != "occurrence" || !isCurrent(delivery) ||
                futureOccurrenceEpoch(date, time, clock()) == null
            ) {
                return@withTransaction false
            }
            reminders.rescheduleOccurrence(delivery.identity.ownerId, date, time) != null
        }
        if (moved) reconcile()
        return moved
    }

    suspend fun dismiss(delivery: AlarmDelivery) = reconciliation.withLock {
        if (isCurrent(delivery)) notifications.cancel(notificationTag(delivery.identity), 0)
    }

    private fun alarmIntent(id: AlarmIdentity) = Intent(context, AlarmReceiver::class.java).apply {
        action = ALARM_ACTION
        data = id.uri()
    }

    private fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    @SuppressLint("ScheduleExactAlarm")
    private fun schedule(
        id: AlarmIdentity,
        generation: String,
        trigger: Long,
        elapsed: Boolean = false,
        sessionTime: ActivitySessionTime? = null
    ) {
        val intent = alarmIntent(id).putExtra(AlarmDelivery.EXTRA_GENERATION, generation)
            .putExtra(AlarmDelivery.EXTRA_TRIGGER_MS, trigger)
        // Cancel the preceding token so an in-flight broadcast keeps its original immutable extras.
        val delivery = PendingIntent.getBroadcast(context, 0, intent,
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val now = if (elapsed) checkNotNull(sessionTime).elapsedRealtimeMs else sessionTime?.epochMs ?: clock()
        val at = maxOf(now, trigger)
        val type = if (elapsed) AlarmManager.ELAPSED_REALTIME_WAKEUP else AlarmManager.RTC_WAKEUP
        val exact = canScheduleExact()
        if (exact) {
            try {
                if (shouldUseAlarmClock(id.purpose, elapsed)) {
                    val showIntent = PendingIntent.getActivity(
                        context,
                        0,
                        Intent(context, MainActivity::class.java).apply {
                            data = id.uri().buildUpon().appendQueryParameter("route", "alarm-clock").build()
                            putExtra(MainActivity.EXTRA_OPEN_REMINDER_ID, id.ownerId)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    alarms.setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent), delivery)
                } else {
                    alarms.setExactAndAllowWhileIdle(type, at, delivery)
                }
                return
            } catch (failure: SecurityException) {
                if (canScheduleExact()) throw failure
            }
        }
        alarms.setAndAllowWhileIdle(type, at, delivery)
    }

    private fun retireLegacyAlarms(ownerId: String) {
        // The old namespace used this private receiver with no action or data.
        // Every alarm in a colliding slot is retired. Canonical alarms use a different identity.
        val legacyIntent = Intent(context, AlarmReceiver::class.java)
        for (stage in listOf(STAGE_7_DAYS, STAGE_24_HOURS, STAGE_DUE_NOW)) {
            PendingIntent.getBroadcast(context, getRequestCode(ownerId, stage), legacyIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let {
                alarms.cancel(it)
                it.cancel()
            }
        }
    }

    private fun cancel(id: AlarmIdentity) {
        PendingIntent.getBroadcast(context, 0, alarmIntent(id),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let {
            alarms.cancel(it)
            it.cancel()
        }
    }
}
internal fun shouldUseAlarmClock(purpose: AlarmPurpose, elapsed: Boolean): Boolean =
    !elapsed && (
        purpose == AlarmPurpose.DUE ||
            purpose == AlarmPurpose.SNOOZE ||
            purpose == AlarmPurpose.WORK_PERIOD_END
        )

class AlarmReconciliationWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        return try {
            if (ReminderScheduler(applicationContext).drain(awaitStatus = true)) Result.success()
            else if (runAttemptCount < 5) Result.retry() else Result.failure()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("ReminderScheduler", "Deferred alarm reconciliation failed", e)
            if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }
}
