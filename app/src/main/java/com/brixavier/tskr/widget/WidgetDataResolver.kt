package com.brixavier.tskr.widget

import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodEligibility
import com.brixavier.tskr.model.WorkPeriodStatus
import com.brixavier.tskr.model.combinedPlanProgress
import com.brixavier.tskr.model.isPointTaskOverdue
import com.brixavier.tskr.model.workPeriodState
import com.brixavier.tskr.personality.ActionType
import com.brixavier.tskr.personality.BehavioralContextResolver
import com.brixavier.tskr.personality.MessagePools
import com.brixavier.tskr.personality.PersonalityContext
import com.brixavier.tskr.personality.PersonalityIntensity
import com.brixavier.tskr.ui.getRelativeTimeSpan
import java.text.SimpleDateFormat
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlin.math.round

/**
 * Presentation model for task items displayed in the Glance widget.
 * Carries occurrenceId for occurrence-level action targeting.
 */
data class WidgetTaskItem(
    val reminderId: String,
    val occurrenceId: String,
    val title: String,
    val date: String,
    val time: String,
    val priority: String,
    val isRecurring: Boolean,
    val planId: String? = null,
    val planName: String? = null,
    val planIcon: String? = null,
    val isOverdue: Boolean = false,
    val workPeriodLabel: String? = null
) {
    fun isImportant(): Boolean = Reminder.isImportant(priority)

    fun getPriorityEmoji(): String = if (isImportant()) "🔥" else "🙂"
}

/**
 * Representation of the Widget UI state for rendering.
 */
data class WidgetUiState(
    val pendingTasks: List<WidgetTaskItem> = emptyList(),
    val overdueCount: Int = 0,
    val totalPendingCount: Int = 0,
    val personalityQuote: String = "Stay focused. Get your tasks done today.",
    val activePlanName: String? = null,
    val activePlanIcon: String? = null,
    val activePlanTotalTasks: Int = 0,
    val activePlanCompletedTasks: Int = 0
) {
    fun hasActivePlan(): Boolean = !activePlanName.isNullOrBlank() && activePlanTotalTasks > 0

    fun getPlanProgressPercent(): Int {
        if (activePlanTotalTasks <= 0) return 0
        return round((activePlanCompletedTasks.toFloat() / activePlanTotalTasks.toFloat()) * 100).toInt()
    }
}

private val widgetPeriodDayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

internal fun formatWidgetWorkPeriodLabel(period: WorkPeriod): String = when (period) {
    is WorkPeriod.DateOnly -> {
        if (period.start == period.endInclusive) period.start.format(widgetPeriodDayFormat)
        else "${period.start.format(widgetPeriodDayFormat)} – ${period.endInclusive.format(widgetPeriodDayFormat)}"
    }
    is WorkPeriod.Timed -> {
        val startDay = period.start.toLocalDate()
        val endDay = if (period.endExclusive.toLocalTime() == java.time.LocalTime.MIDNIGHT &&
            period.endExclusive.toLocalDate().isAfter(startDay)
        ) {
            period.endExclusive.toLocalDate().minusDays(1)
        } else {
            period.endExclusive.toLocalDate()
        }
        if (startDay == endDay) startDay.format(widgetPeriodDayFormat)
        else "${startDay.format(widgetPeriodDayFormat)} – ${endDay.format(widgetPeriodDayFormat)}"
    }
}

/**
 * Formats a concise, consistent schedule label for a [WidgetTaskItem], ensuring overdue tasks
 * never show a future "Starts in less than a minute" string during the first 59 seconds past due.
 */
internal fun formatWidgetTaskSchedule(item: WidgetTaskItem, now: Date = Date()): String {
    if (item.workPeriodLabel != null) {
        return if (item.isOverdue) "Overdue · ${item.workPeriodLabel}" else item.workPeriodLabel
    }
    val raw = getRelativeTimeSpan(item.date, item.time, now)
    if (item.isOverdue && !raw.startsWith("Overdue") && raw != "Yesterday") {
        return "Overdue"
    }
    return raw
}

/**
 * Read-only resolver that constructs occurrence-aware widget presentation state from Room.
 */
object WidgetDataResolver {

    private val completingOccurrenceIds = MutableStateFlow<Set<String>>(emptySet())

    fun markCompleting(occurrenceId: String): Boolean =
        occurrenceId !in completingOccurrenceIds.getAndUpdate { it + occurrenceId }

    fun clearCompleting(occurrenceId: String) {
        completingOccurrenceIds.update { it - occurrenceId }
    }

    fun isCompleting(occurrenceId: String): Boolean = occurrenceId in completingOccurrenceIds.value

    fun clearAllCompleting() {
        completingOccurrenceIds.value = emptySet()
    }

    internal fun observeWidgetState(database: ReminderDatabase, limit: Int): Flow<WidgetUiState> =
        combine(
            database.invalidationTracker.createFlow(
                "reminders", "reminder_occurrences", "work_periods", "plans", "plan_steps"
            ),
            completingOccurrenceIds
        ) { _, _ ->
            resolveWidgetState(database, limit)
        }.flowOn(Dispatchers.IO)

    suspend fun resolveWidgetState(
        database: ReminderDatabase,
        limit: Int = 3,
        nowStr: String? = null,
        clock: Clock = Clock.systemDefaultZone()
    ): WidgetUiState {
        val evalClock = resolveEvalClock(nowStr, clock)
        val effectiveNowStr = nowStr ?: DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
            .format(evalClock.instant().atZone(evalClock.zone).toLocalDateTime())
        // Read ALL pending occurrences (including Work Periods; getPendingOccurrences() excludes ranges).
        val pendingOccurrences = database.reminderDao().getPendingOccurrencesFlow().first()
        val allReminders = database.reminderDao().getUpcomingReminders()
        val templateMap = allReminders.associateBy { it.id }
        val activePlanMap = database.reminderDao().getAllPlansFlow().first()
            .filter { it.isActive() }
            .associateBy { it.id }
        val workPeriods = database.workPeriodDao().observeOwners().first()
            .mapNotNull { owner -> owner.record?.range()?.let { owner.id to it } }
            .toMap()

        val items = mapPendingOccurrencesToWidgetItems(
            pendingOccurrences = pendingOccurrences,
            templateMap = templateMap,
            planMap = activePlanMap,
            nowStr = nowStr,
            workPeriods = workPeriods,
            clock = evalClock
        )

        val totalPending = items.size
        val overdueItems = items.filter { it.isOverdue }
        val overdueCount = overdueItems.size
        val oldestOverdueMinutes = overdueItems.maxOfOrNull { item ->
            BehavioralContextResolver.calculateOverdueMinutes(item.date, item.time, effectiveNowStr)
        } ?: 0
        val hasImportant = items.any { it.isImportant() }

        val limitedItems = items.take(limit)

        // Construct PersonalityContext using ActionType.WIDGET
        val intensity = when {
            overdueCount > 0 || hasImportant -> PersonalityIntensity.ACCOUNTABILITY
            items.isEmpty() -> PersonalityIntensity.FRIENDLY
            else -> PersonalityIntensity.PLAYFUL
        }

        val personalityContext = PersonalityContext(
            actionType = ActionType.WIDGET,
            intensity = intensity,
            overdueMinutes = oldestOverdueMinutes,
            oldestOverdueMinutes = oldestOverdueMinutes,
            isAllCaughtUp = items.isEmpty()
        )

        val nowDateStr = effectiveNowStr.substringBefore(" ")
        val quote = getStableWidgetPersonalityQuote(personalityContext, nowDateStr)

        // Resolve active Plan context: only ACTIVE plans are eligible for activePlanName display,
        // combining plan_steps AND connected tasks so plans without manual steps still show progress.
        var activePlanName: String? = null
        var activePlanIcon: String? = null
        var activePlanTotal = 0
        var activePlanCompleted = 0

        val candidatePlanIds = items.mapNotNull { item ->
            item.planId ?: templateMap[item.reminderId]?.planId
        }.distinct()
        for (candidateId in candidatePlanIds) {
            val plan = activePlanMap[candidateId] ?: database.reminderDao().getPlanById(candidateId)
            if (plan != null && plan.isActive()) {
                val stepProgress = database.reminderDao().getPlanProgress(plan.id)
                val connectedProgress = database.reminderDao().getConnectedTaskProgress(plan.id)
                val combined = combinedPlanProgress(plan.id, stepProgress, connectedProgress)
                activePlanName = plan.name
                activePlanIcon = plan.icon
                activePlanTotal = combined.totalTasks
                activePlanCompleted = combined.completedTasks
                break
            }
        }

        return WidgetUiState(
            pendingTasks = limitedItems,
            overdueCount = overdueCount,
            totalPendingCount = totalPending,
            personalityQuote = quote,
            activePlanName = activePlanName,
            activePlanIcon = activePlanIcon,
            activePlanTotalTasks = activePlanTotal,
            activePlanCompletedTasks = activePlanCompleted
        )
    }

    /**
     * Constructs a deterministic, stable personality quote for the widget to prevent flickering across recompositions.
     */
    fun getStableWidgetPersonalityQuote(
        context: PersonalityContext,
        dateSeed: String
    ): String {
        val poolId = when {
            context.isAllCaughtUp -> MessagePools.EMPTY_STATE_ALL_CAUGHT_UP
            context.oldestOverdueMinutes > 60 || context.overdueMinutes > 60 -> MessagePools.WIDGET_OVERDUE_LATE
            context.oldestOverdueMinutes > 0 || context.overdueMinutes > 0 -> MessagePools.WIDGET_OVERDUE
            context.intensity == PersonalityIntensity.ACCOUNTABILITY -> MessagePools.TASK_DUE_IMPORTANT
            else -> MessagePools.WIDGET
        }
        val messages = MessagePools.getPool(poolId)
        if (messages.isEmpty()) return MessagePools.FALLBACK_MESSAGE

        val seed = "$dateSeed-${context.intensity.name}-${context.isAllCaughtUp}-${context.oldestOverdueMinutes > 0}"
        val index = (seed.hashCode() and 0x7FFFFFFF) % messages.size
        return messages[index]
    }

    private fun resolveEvalClock(nowStr: String?, baseClock: Clock): Clock {
        if (nowStr == null) return baseClock
        val parsed = runCatching { LocalDateTime.parse(nowStr.replace(" ", "T")) }.getOrNull() ?: return baseClock
        return Clock.fixed(parsed.atZone(baseClock.zone).toInstant(), baseClock.zone)
    }

    /**
     * Maps pending occurrence records to WidgetTaskItems.
     * Preserves the exact [clock] instant and zone during DST transitions when [nowStr] is omitted,
     * and uses canonical [workPeriodState] for Work Periods.
     */
    fun mapPendingOccurrencesToWidgetItems(
        pendingOccurrences: List<ReminderOccurrence>,
        templateMap: Map<String, Reminder>,
        planMap: Map<String, Plan> = emptyMap(),
        nowStr: String? = null,
        workPeriods: Map<String, WorkPeriod> = emptyMap(),
        clock: Clock = Clock.systemDefaultZone()
    ): List<WidgetTaskItem> {
        val evalClock = resolveEvalClock(nowStr, clock)
        val nowInstant = evalClock.instant()
        val zone = evalClock.zone
        val nowZoned = nowInstant.atZone(zone)
        val fallbackNowStr = nowStr ?: DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
            .format(nowZoned.toLocalDateTime())

        val widgetItems = pendingOccurrences.mapNotNull { occ ->
            if (isCompleting(occ.id)) return@mapNotNull null

            val tmpl = occ.templateId?.let { templateMap[it] }
            if (tmpl == null || !tmpl.isActive) return@mapNotNull null

            val period = workPeriods[occ.id]
            val itemDate: String
            val itemTime: String
            val itemOverdue: Boolean
            val periodLabel: String?

            if (period != null) {
                periodLabel = formatWidgetWorkPeriodLabel(period)
                val state = runCatching {
                    workPeriodState(occ.id, WorkPeriodEligibility.ELIGIBLE, period, evalClock)
                }.getOrNull()
                itemOverdue = state?.status == WorkPeriodStatus.OVERDUE
                when (period) {
                    is WorkPeriod.DateOnly -> {
                        itemDate = period.start.toString()
                        itemTime = "23:59"
                    }
                    is WorkPeriod.Timed -> {
                        itemDate = period.start.toLocalDate().toString()
                        itemTime = String.format(Locale.US, "%02d:%02d", period.start.hour, period.start.minute)
                    }
                }
            } else {
                if (occ.date == null || occ.time == null) return@mapNotNull null
                itemDate = occ.date
                itemTime = occ.time
                val dueLocal = runCatching {
                    LocalDateTime.of(LocalDate.parse(itemDate), LocalTime.parse(itemTime))
                }.getOrNull()
                itemOverdue = if (dueLocal != null) {
                    isPointTaskOverdue(dueLocal, nowZoned)
                } else {
                    "$itemDate $itemTime" < fallbackNowStr
                }
                periodLabel = null
            }

            val plan = occ.planId?.let { planMap[it] } ?: tmpl.planId?.let { planMap[it] }

            WidgetTaskItem(
                reminderId = tmpl.id,
                occurrenceId = occ.id,
                title = occ.title,
                date = itemDate,
                time = itemTime,
                priority = occ.priority,
                isRecurring = tmpl.isRecurring(),
                planId = plan?.id,
                planName = plan?.name,
                planIcon = plan?.icon,
                isOverdue = itemOverdue,
                workPeriodLabel = periodLabel
            )
        }

        // Sort chronologically by occurrence date & time, placing overdue tasks first
        return widgetItems.sortedWith(
            compareBy<WidgetTaskItem> { item ->
                if (item.isOverdue) 0 else 1
            }.thenBy { item ->
                if (item.isImportant()) 0 else 1
            }.thenBy { item ->
                "${item.date} ${item.time}"
            }
        )
    }
}
