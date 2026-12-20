package com.brixavier.tskr.personality

import androidx.annotation.StringRes
import com.brixavier.tskr.R
import com.brixavier.tskr.model.PersonalInsights

internal enum class InsightsPersonalitySurface { BASIC, ADVANCED, WEEKLY_REVIEW }

internal data class InsightsPersonalityMessages(
    @StringRes val reflection: Int,
    @StringRes val guidance: Int
)

interface MessageRotationStore {
    fun getIndex(poolId: String): Int
    fun setIndex(poolId: String, index: Int)
    fun getOrder(poolId: String): List<Int>?
    fun setOrder(poolId: String, order: List<Int>)
}

interface PersonalityRandomizer {
    fun <T> shuffle(list: List<T>): List<T>
}

class DefaultPersonalityRandomizer : PersonalityRandomizer {
    override fun <T> shuffle(list: List<T>): List<T> = list.shuffled()
}

/**
 * Minimal in-memory storage abstraction.
 * Production phases may provide a SharedPreferences or DataStore backed implementation.
 */
class InMemoryRotationStore : MessageRotationStore {
    private val indices = mutableMapOf<String, Int>()
    private val orders = mutableMapOf<String, List<Int>>()
    
    override fun getIndex(poolId: String): Int = indices[poolId] ?: 0
    override fun setIndex(poolId: String, index: Int) { indices[poolId] = index }
    override fun getOrder(poolId: String): List<Int>? = orders[poolId]
    override fun setOrder(poolId: String, order: List<Int>) { orders[poolId] = order }
}

class PersonalityEngine(
    private val store: MessageRotationStore = InMemoryRotationStore(),
    private val randomizer: PersonalityRandomizer = DefaultPersonalityRandomizer()
) {
    companion object {
        /** Insights keeps the same message for equivalent report facts, independently of action-message rotation. */
        internal fun getInsightsMessages(
            report: PersonalInsights?,
            surface: InsightsPersonalitySurface
        ): InsightsPersonalityMessages? {
            if (report == null) return null

            val completions = report.recordedCompletions
            val reflection = when {
                completions.count > 0 -> when (surface) {
                    InsightsPersonalitySurface.BASIC -> R.string.insights_follow_through
                    InsightsPersonalitySurface.ADVANCED -> R.string.insights_personality_advanced_positive
                    InsightsPersonalitySurface.WEEKLY_REVIEW -> R.string.review_reflection_completed
                }
                completions.retainedWithoutCompletionTime > 0 -> R.string.insights_personality_partial
                surface == InsightsPersonalitySurface.ADVANCED -> R.string.insights_personality_neutral
                report.window.endExclusive?.isAfter(report.window.asOf) == true -> R.string.insights_small_start
                else -> R.string.review_reflection_neutral
            }

            val current = report.outstanding
            val guidance = when {
                current.total == 0 && current.activeWithoutPendingOccurrence == 0 ->
                    R.string.insights_personality_caught_up
                current.overdue > 0 -> R.string.review_reflection_overdue
                current.looseEnds > 0 -> R.string.review_reflection_loose
                else -> R.string.insights_personality_neutral
            }
            return InsightsPersonalityMessages(reflection, guidance)
        }
    }

    fun getMessage(context: PersonalityContext): PersonalityContent {
        return try {
            val poolId = selectPool(context)
            var messages = MessagePools.getPool(poolId)
            
            // Fallback to base mission pools if sub-pool is empty
            if (messages.isEmpty()) {
                val fallbackPoolId = when (context.actionType) {
                    ActionType.TASK_CREATED -> MessagePools.TASK_CREATED
                    ActionType.TASK_CAPTURED -> MessagePools.TASK_CAPTURED
                    ActionType.COMPLETION -> MessagePools.COMPLETION_NORMAL
                    ActionType.MISSION_MODE_WARNING -> MessagePools.MISSION_MODE_WARNING
                    ActionType.MISSION_MODE_DUE -> MessagePools.MISSION_MODE_DUE
                    ActionType.MISSION_MODE_COMPLETION -> MessagePools.MISSION_MODE_COMPLETION
                    else -> MessagePools.FALLBACK_MESSAGE
                }
                messages = MessagePools.getPool(fallbackPoolId)
            }

            if (messages.isEmpty()) {
                return PersonalityContent(MessagePools.FALLBACK_MESSAGE)
            }

            var order = store.getOrder(poolId)
            if (order == null || order.size != messages.size) {
                order = randomizer.shuffle(messages.indices.toList())
                store.setOrder(poolId, order)
                store.setIndex(poolId, 0)
            }

            var index = store.getIndex(poolId)
            if (index >= order.size) {
                order = randomizer.shuffle(messages.indices.toList())
                store.setOrder(poolId, order)
                index = 0
            }

            val messageIndex = order[index]
            store.setIndex(poolId, index + 1)

            if (messageIndex in messages.indices) {
                PersonalityContent(messages[messageIndex])
            } else {
                PersonalityContent(MessagePools.FALLBACK_MESSAGE)
            }
        } catch (e: Exception) {
            PersonalityContent(MessagePools.FALLBACK_MESSAGE)
        }
    }

    private fun selectPool(context: PersonalityContext): String {
        return when (context.actionType) {
            ActionType.ONBOARDING -> MessagePools.ONBOARDING
            ActionType.HOME_GREETING -> MessagePools.HOME_GREETING
            ActionType.TASK_CREATED -> {
                val hour = context.timeOfDayHour
                if (hour != null && (hour >= 22 || hour < 5)) MessagePools.TASK_CREATED_LATE_NIGHT
                else MessagePools.TASK_CREATED
            }
            ActionType.TASK_CAPTURED -> MessagePools.TASK_CAPTURED
            ActionType.UNSCHEDULED_COMMITMENTS -> if (context.outstandingCommitments == 1)
                MessagePools.ONE_UNSCHEDULED_COMMITMENT else MessagePools.MULTIPLE_UNSCHEDULED_COMMITMENTS
            ActionType.TASK_FIRST_SCHEDULED -> MessagePools.TASK_FIRST_SCHEDULED
            ActionType.TASK_UPDATED -> MessagePools.TASK_UPDATED
            ActionType.TASK_DELETED -> MessagePools.TASK_DELETED
            ActionType.TASK_RESTORED -> MessagePools.TASK_RESTORED
            ActionType.TASK_APPROACHING -> MessagePools.TASK_APPROACHING
            ActionType.TASK_PERIOD_IN_PROGRESS -> MessagePools.TASK_PERIOD_IN_PROGRESS
            ActionType.TASK_DUE -> if (context.urgency == UrgencyLevel.IMPORTANT) MessagePools.TASK_DUE_IMPORTANT else MessagePools.TASK_DUE_NORMAL
            ActionType.TASK_OVERDUE -> if (context.overdueMinutes > 60) MessagePools.TASK_OVERDUE_LATE else MessagePools.TASK_OVERDUE_EARLY
            ActionType.TASK_SNOOZED -> {
                when {
                    context.snoozeCount >= 3 -> MessagePools.TASK_SNOOZED_REPEATED_HIGH
                    context.snoozeCount == 2 -> MessagePools.TASK_SNOOZED_REPEATED
                    else -> MessagePools.TASK_SNOOZED
                }
            }
            ActionType.COMPLETION -> {
                when {
                    context.isEarlyCompletion -> MessagePools.COMPLETION_EARLY
                    context.streak >= 3 -> MessagePools.COMPLETION_STREAK
                    context.isRecurring -> MessagePools.COMPLETION_RECURRING
                    else -> MessagePools.COMPLETION_NORMAL
                }
            }
            ActionType.EMPTY_STATE -> {
                if (context.isAllCaughtUp) MessagePools.EMPTY_STATE_ALL_CAUGHT_UP
                else MessagePools.EMPTY_STATE_NO_TASKS
            }
            ActionType.MISSION_MODE_WARNING -> {
                if (context.planProgressRatio >= 0.1f || context.planTotalTasks > 0) MessagePools.MISSION_MODE_WARNING_PLAN
                else MessagePools.MISSION_MODE_WARNING
            }
            ActionType.MISSION_MODE_DUE -> {
                when {
                    context.overdueMinutes > 30 -> MessagePools.MISSION_MODE_DUE_OVERDUE
                    context.snoozeCount >= 2 -> MessagePools.MISSION_MODE_DUE_SNOOZED_REPEATED
                    context.snoozeCount > 0 -> MessagePools.MISSION_MODE_DUE_SNOOZED
                    context.isRecurring -> MessagePools.MISSION_MODE_DUE_RECURRING
                    context.planProgressRatio >= 0.1f || context.planTotalTasks > 0 -> MessagePools.MISSION_MODE_DUE_PLAN
                    else -> MessagePools.MISSION_MODE_DUE
                }
            }
            ActionType.MISSION_MODE_COMPLETION -> {
                when {
                    context.isEarlyCompletion -> MessagePools.MISSION_MODE_COMPLETION_EARLY
                    context.streak >= 3 -> MessagePools.MISSION_MODE_COMPLETION_STREAK
                    context.isRecurring -> MessagePools.MISSION_MODE_COMPLETION_RECURRING
                    else -> MessagePools.MISSION_MODE_COMPLETION
                }
            }
            ActionType.WIDGET -> {
                when {
                    context.isAllCaughtUp -> MessagePools.EMPTY_STATE_ALL_CAUGHT_UP
                    context.oldestOverdueMinutes > 60 || context.overdueMinutes > 60 -> MessagePools.WIDGET_OVERDUE_LATE
                    context.oldestOverdueMinutes > 0 || context.overdueMinutes > 0 -> MessagePools.WIDGET_OVERDUE
                    else -> MessagePools.WIDGET
                }
            }
            ActionType.CALENDAR_EMPTY -> MessagePools.CALENDAR_EMPTY
            ActionType.PLAN_CREATED -> MessagePools.PLAN_CREATED
            ActionType.PLAN_START -> MessagePools.PLAN_START
            ActionType.PLAN_NO_TASKS -> MessagePools.PLAN_NO_TASKS
            ActionType.PLAN_PROGRESS_MILESTONE -> {
                when {
                    context.planProgressRatio >= 1.0f -> MessagePools.PLAN_PROGRESS_COMPLETE
                    context.planProgressRatio >= 0.5f -> MessagePools.PLAN_PROGRESS_MID
                    else -> MessagePools.PLAN_PROGRESS_START
                }
            }
            ActionType.PLAN_DEADLINE -> {
                val days = context.planDaysUntilDeadline ?: 999
                when {
                    days < 0 -> MessagePools.PLAN_DEADLINE_PASSED
                    days == 0 -> MessagePools.PLAN_DEADLINE_TODAY
                    else -> MessagePools.PLAN_DEADLINE_APPROACHING
                }
            }
            ActionType.PLAN_COMPLETED -> MessagePools.PLAN_COMPLETED
            ActionType.PLAN_ARCHIVED -> MessagePools.PLAN_ARCHIVED
            ActionType.PLAN_REOPENED -> MessagePools.PLAN_REOPENED
        }
    }
}
