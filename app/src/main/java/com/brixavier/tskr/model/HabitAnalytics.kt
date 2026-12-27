package com.brixavier.tskr.model

import com.brixavier.tskr.personality.MessagePools
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

internal enum class ProductiveWindow(val label: String) {
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    EVENING("Evening"),
    NIGHT("Night");

    companion object {
        fun fromHour(hour: Int): ProductiveWindow = when (hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..20 -> EVENING
            else -> NIGHT
        }
    }
}

internal data class TaskSnoozeCount(val title: String, val count: Int)

internal data class SnoozeHabits(
    val totalSnoozes: Int = 0,
    val mostSnoozedTask: TaskSnoozeCount? = null,
    val cleanFinishes: Int = 0
)

internal data class PunctualityInsights(
    val timedCompletedCount: Int = 0,
    val onTimeCount: Int = 0,
    val onTimeRatePercent: Int? = null,
    val bestWindow: ProductiveWindow? = null,
    val windowCounts: Map<ProductiveWindow, Int> = emptyMap()
)

internal data class FocusSessionSample(
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val outcome: ActivitySessionOutcome?
)

internal data class FocusStats(
    val sessionCount: Int = 0,
    val totalFocusedMinutes: Long = 0,
    val averageSessionMinutes: Int = 0
)

internal data class AgingItem(val title: String, val daysWaiting: Long)

internal data class AgingInsights(
    val oldestLooseEnd: AgingItem? = null,
    val stalledPlan: AgingItem? = null
)

internal data class HabitAnalytics(
    val snoozes: SnoozeHabits = SnoozeHabits(),
    val punctuality: PunctualityInsights = PunctualityInsights(),
    val focus: FocusStats = FocusStats(),
    val aging: AgingInsights = AgingInsights(),
    val coachingTips: List<String> = emptyList()
)

internal fun pickInsightQuip(poolId: String, seedKey: String): String {
    val pool = MessagePools.getPool(poolId)
    if (pool.isEmpty()) return MessagePools.FALLBACK_MESSAGE
    val hash = "$poolId|$seedKey".hashCode()
    val index = (hash and Int.MAX_VALUE) % pool.size
    return pool[index]
}

internal fun windowQuip(window: ProductiveWindow, seedKey: String): String = when (window) {
    ProductiveWindow.MORNING -> pickInsightQuip(MessagePools.INSIGHT_WINDOW_MORNING, seedKey)
    ProductiveWindow.AFTERNOON -> pickInsightQuip(MessagePools.INSIGHT_WINDOW_AFTERNOON, seedKey)
    ProductiveWindow.EVENING -> pickInsightQuip(MessagePools.INSIGHT_WINDOW_EVENING, seedKey)
    ProductiveWindow.NIGHT -> pickInsightQuip(MessagePools.INSIGHT_WINDOW_NIGHT, seedKey)
}

internal fun compareQuip(current: Int, previous: Int, seedKey: String): String = when {
    current > previous -> pickInsightQuip(MessagePools.INSIGHT_COMPARE_UP, seedKey)
    current == previous -> pickInsightQuip(MessagePools.INSIGHT_COMPARE_FLAT, seedKey)
    else -> pickInsightQuip(MessagePools.INSIGHT_COMPARE_DOWN, seedKey)
}

internal fun snoozeMicroLabel(habits: SnoozeHabits): String = when {
    habits.totalSnoozes == 0 && habits.cleanFinishes > 0 -> "First-bell legend"
    habits.totalSnoozes == 0 -> "No snoozes"
    habits.totalSnoozes <= 2 -> "Warm-up stretch"
    else -> "Negotiating"
}

internal fun onTimeMicroLabel(habits: PunctualityInsights): String = when (val rate = habits.onTimeRatePercent) {
    null -> "Timed tasks"
    0 -> "Building rhythm"
    in 80..100 -> "Sharp timing"
    in 40..79 -> "Mostly landed"
    else -> "Loose vibes"
}

internal fun focusMicroLabel(habits: FocusStats): String = when {
    habits.totalFocusedMinutes <= 0L -> "No timer yet"
    habits.totalFocusedMinutes < 15L -> "Short session"
    habits.totalFocusedMinutes < 60L -> "Steady session"
    else -> "Long session"
}

internal fun habitSnapshotQuip(habits: HabitAnalytics, seedKey: String): String {
    val topSnooze = habits.snoozes.mostSnoozedTask
    val onTimeRate = habits.punctuality.onTimeRatePercent
    return when {
        topSnooze != null && topSnooze.count >= 3 ->
            pickInsightQuip(MessagePools.INSIGHT_SNOOZE_HEAVY, "$seedKey|${topSnooze.title}")
        onTimeRate != null && habits.punctuality.timedCompletedCount >= 1 && onTimeRate < 40 ->
            pickInsightQuip(MessagePools.INSIGHT_ON_TIME_LOW, seedKey)
        onTimeRate != null && habits.punctuality.timedCompletedCount >= 2 && onTimeRate >= 80 ->
            pickInsightQuip(MessagePools.INSIGHT_ON_TIME_HIGH, seedKey)
        habits.snoozes.totalSnoozes == 0 && habits.snoozes.cleanFinishes >= 2 ->
            pickInsightQuip(MessagePools.INSIGHT_SNOOZE_CLEAN, seedKey)
        habits.focus.totalFocusedMinutes >= 60 ->
            pickInsightQuip(MessagePools.INSIGHT_FOCUS_LONG, seedKey)
        habits.focus.totalFocusedMinutes >= 15 ->
            pickInsightQuip(MessagePools.INSIGHT_FOCUS_MEDIUM, seedKey)
        habits.focus.totalFocusedMinutes > 0 ->
            pickInsightQuip(MessagePools.INSIGHT_FOCUS_SHORT, seedKey)
        habits.snoozes.totalSnoozes in 1..2 ->
            pickInsightQuip(MessagePools.INSIGHT_SNOOZE_LIGHT, seedKey)
        onTimeRate != null ->
            pickInsightQuip(MessagePools.INSIGHT_ON_TIME_MID, seedKey)
        else -> "Log a couple tasks and I'll start roasting your rhythms affectionately."
    }
}

/**
 * Shared local calendar-day age calculation used by both Home (Loose Ends) and Insights
 * so item ages never diverge by 1 day across midnight boundaries.
 */
internal fun calendarDaysSince(createdAtMs: Long, asOf: Instant, zone: ZoneId): Long? {
    val nowMs = asOf.toEpochMilli()
    if (createdAtMs <= 0L || createdAtMs > nowMs) return null
    val createdDate = Instant.ofEpochMilli(createdAtMs).atZone(zone).toLocalDate()
    val today = asOf.atZone(zone).toLocalDate()
    return ChronoUnit.DAYS.between(createdDate, today).coerceAtLeast(0L)
}

internal fun looseEndNudge(item: AgingItem, seedKey: String): String {
    val ageLabel = when (item.daysWaiting) {
        0L -> "today"
        1L -> "1 day"
        else -> "${item.daysWaiting} days"
    }
    val quip = if (item.daysWaiting >= 3) {
        pickInsightQuip(MessagePools.INSIGHT_LOOSE_END_AGED, "$seedKey|${item.title}")
    } else {
        pickInsightQuip(MessagePools.INSIGHT_LOOSE_END_FRESH, "$seedKey|${item.title}")
    }
    return "'${item.title}' ($ageLabel) — $quip"
}

internal fun stalledPlanNudge(item: AgingItem, seedKey: String): String {
    val ageLabel = when (item.daysWaiting) {
        0L -> "started today"
        1L -> "1 day"
        else -> "${item.daysWaiting} days"
    }
    val quip = pickInsightQuip(MessagePools.INSIGHT_PLAN_ZERO_STEPS, "$seedKey|${item.title}")
    return "'${item.title}' ($ageLabel, 0 steps) — $quip"
}

internal fun mostSnoozedQuip(item: TaskSnoozeCount, seedKey: String): String =
    if (item.count >= 3) {
        pickInsightQuip(MessagePools.INSIGHT_SNOOZE_HEAVY, "$seedKey|${item.title}")
    } else {
        pickInsightQuip(MessagePools.INSIGHT_SNOOZE_LIGHT, "$seedKey|${item.title}")
    }

internal fun weeklyBestDayShoutout(dayName: String, count: Int, seedKey: String): String {
    val taskWord = if (count == 1) "task" else "tasks"
    val templates = listOf(
        "$dayName carried the week with $count completed $taskWord.",
        "$dayName did the heavy lifting — $count $taskWord cleared.",
        "Shoutout to $dayName for pulling $count $taskWord across the finish line.",
        "MVP trophy goes to $dayName ($count $taskWord knocked out)."
    )
    val index = ("weekly_best_day|$seedKey|$dayName".hashCode() and Int.MAX_VALUE) % templates.size
    return templates[index]
}

internal fun calculateHabitAnalytics(
    window: InsightsWindow,
    tasks: List<Reminder>,
    occurrences: List<ReminderOccurrence>,
    looseEndTaskIds: Set<String>,
    workPeriodOccurrenceIds: Set<String> = emptySet(),
    plans: List<Plan> = emptyList(),
    planSteps: List<PlanStep> = emptyList(),
    endedSessions: List<FocusSessionSample> = emptyList()
): HabitAnalytics {
    val dedupedOccs = occurrences.distinctBy { it.id }
    val completedInWindow = dedupedOccs.filter { occ ->
        occ.isCompleted() && occ.completedAtMs?.let { window.includes(Instant.ofEpochMilli(it)) } == true
    }

    // Include pending occurrences whose due time or last snooze falls in the selected window
    // (or all pending occurrences for ALL_TIME) so active snooze hotspots surface immediately.
    val snoozePool = dedupedOccs.filter { occ ->
        when {
            occ.isCompleted() -> occ.completedAtMs?.let { window.includes(Instant.ofEpochMilli(it)) } == true
            occ.isPending() -> {
                if (window.startInclusive == null) true
                else {
                    val snoozedInstant = occ.snoozedUntilMs?.let(Instant::ofEpochMilli)
                    val dueInstant = parseLocalDue(occ.date, occ.time, window.zone)
                    (snoozedInstant != null && window.includes(snoozedInstant)) ||
                        (dueInstant != null && window.includes(dueInstant))
                }
            }
            else -> false
        }
    }

    // A. Snooze Habits (group by task/template ID so unrelated tasks sharing a title never merge)
    val totalSnoozes = snoozePool.sumOf { it.snoozeCount.coerceAtLeast(0) }
    val mostSnoozed = snoozePool
        .filter { it.snoozeCount > 0 }
        .groupBy { it.templateId ?: it.id }
        .values
        .map { group ->
            val displayTitle = group.firstOrNull { it.title.isNotBlank() }?.title?.trim() ?: "Untitled task"
            TaskSnoozeCount(displayTitle, group.sumOf { it.snoozeCount })
        }
        .maxByOrNull { it.count }
    val cleanFinishes = completedInWindow.count { it.snoozeCount == 0 }
    val snoozes = SnoozeHabits(
        totalSnoozes = totalSnoozes,
        mostSnoozedTask = mostSnoozed,
        cleanFinishes = cleanFinishes
    )

    // B. Punctuality & Productive Time-of-Day Window
    var timedCount = 0
    var onTimeCount = 0
    val windowCounts = mutableMapOf<ProductiveWindow, Int>()
    for (occ in completedInWindow) {
        val completedMs = occ.completedAtMs ?: continue
        val completedInstant = Instant.ofEpochMilli(completedMs)
        val completedLocal = completedInstant.atZone(window.zone).toLocalDateTime()
        val bucket = ProductiveWindow.fromHour(completedLocal.hour)
        windowCounts[bucket] = (windowCounts[bucket] ?: 0) + 1

        // Exclude date-only / untimed tasks and Work Periods so they never skew punctuality math.
        if (occ.id in workPeriodOccurrenceIds || occ.date.isNullOrBlank() || occ.time.isNullOrBlank()) continue
        val dueInstant = parseLocalDue(occ.date, occ.time, window.zone) ?: continue
        timedCount++
        // Exclusive next-minute boundary so completions anywhere within the due minute count on time.
        if (completedInstant.isBefore(dueInstant.plusSeconds(60))) {
            onTimeCount++
        }
    }
    val onTimeRate = if (timedCount > 0) (onTimeCount * 100f / timedCount).roundToInt() else null
    val bestWindow = windowCounts.entries
        .sortedWith(compareByDescending<Map.Entry<ProductiveWindow, Int>> { it.value }.thenBy { it.key.ordinal })
        .firstOrNull()?.key
    val punctuality = PunctualityInsights(
        timedCompletedCount = timedCount,
        onTimeCount = onTimeCount,
        onTimeRatePercent = onTimeRate,
        bestWindow = bestWindow,
        windowCounts = windowCounts
    )

    // C. Activity Mode Elapsed Session Stats (sum milliseconds before converting to minutes)
    val validSessions = endedSessions.filter { session ->
        session.outcome != ActivitySessionOutcome.INVALIDATED &&
            session.endedAtEpochMs >= session.startedAtEpochMs &&
            window.includes(Instant.ofEpochMilli(session.endedAtEpochMs))
    }
    val totalDurationMs = validSessions.sumOf { it.endedAtEpochMs - it.startedAtEpochMs }
    val totalMinutes = totalDurationMs / 60_000L
    val avgMinutes = if (validSessions.isNotEmpty()) {
        (totalDurationMs.toDouble() / (validSessions.size * 60_000.0)).roundToInt()
    } else 0
    val focus = FocusStats(
        sessionCount = validSessions.size,
        totalFocusedMinutes = totalMinutes,
        averageSessionMinutes = avgMinutes
    )

    // D. Aging Commitments & Stalled Plans (using shared local calendar-day age)
    val tasksById = tasks.associateBy { it.id }
    val oldestLoose = tasks
        .filter { it.isActive && it.id in looseEndTaskIds && it.createdAtMs != null }
        .mapNotNull { task ->
            val days = calendarDaysSince(task.createdAtMs!!, window.asOf, window.zone) ?: return@mapNotNull null
            task.createdAtMs to AgingItem(task.title, days)
        }
        .minByOrNull { it.first }
        ?.second

    val completedStepsByPlan = planSteps
        .filter { it.isCompleted }
        .groupingBy { it.planId }
        .eachCount()
    // Count only current connected tasks in `tasks` (matching ReminderDao.getConnectedTaskProgress)
    // so deleted tasks' preserved completion history does not hide a genuinely stalled plan.
    val completedTasksByPlan = buildMap<String, Int> {
        for (task in tasks) {
            val planId = task.planId ?: continue
            if (!task.isActive) {
                put(planId, (get(planId) ?: 0) + 1)
            }
        }
        val countedTaskIds = tasks.filter { !it.isActive && it.planId != null }.mapTo(mutableSetOf()) { it.id }
        for (occ in dedupedOccs) {
            if (!occ.isCompleted()) continue
            val taskId = occ.templateId ?: occ.id
            val currentTask = tasksById[taskId] ?: continue
            val planId = currentTask.planId ?: continue
            if (countedTaskIds.add(taskId)) {
                put(planId, (get(planId) ?: 0) + 1)
            }
        }
    }
    val stalledPlan = plans
        .filter {
            it.isActive() &&
                (completedStepsByPlan[it.id] ?: 0) == 0 &&
                (completedTasksByPlan[it.id] ?: 0) == 0
        }
        .mapNotNull { plan ->
            val days = calendarDaysSince(plan.createdAtMs, window.asOf, window.zone) ?: return@mapNotNull null
            plan.createdAtMs to AgingItem(plan.name, days)
        }
        .minByOrNull { it.first }
        ?.second
    val aging = AgingInsights(oldestLooseEnd = oldestLoose, stalledPlan = stalledPlan)

    val interim = HabitAnalytics(snoozes, punctuality, focus, aging)
    return interim.copy(coachingTips = buildHabitCoaching(interim))
}

internal fun buildHabitCoaching(habits: HabitAnalytics): List<String> {
    val tips = mutableListOf<String>()

    val topSnooze = habits.snoozes.mostSnoozedTask
    if (topSnooze != null && topSnooze.count >= 3) {
        val suggestion = habits.punctuality.bestWindow?.let {
            "consider shifting its time to your ${it.label.lowercase()} window."
        } ?: "try breaking it into a smaller first step."
        tips += "You've snoozed '${topSnooze.title}' ${topSnooze.count} times recently — $suggestion"
    }

    val onTimeRate = habits.punctuality.onTimeRatePercent
    if (onTimeRate != null && habits.punctuality.timedCompletedCount >= 2 && onTimeRate >= 80) {
        tips += "Sharp timing — $onTimeRate% of your timed tasks were finished on time."
    }

    val oldestLoose = habits.aging.oldestLooseEnd
    if (oldestLoose != null && oldestLoose.daysWaiting >= 3) {
        val dayWord = if (oldestLoose.daysWaiting == 1L) "day" else "days"
        tips += "'${oldestLoose.title}' has been waiting ${oldestLoose.daysWaiting} $dayWord. Give it a date or let it go."
    }

    val stalled = habits.aging.stalledPlan
    if (stalled != null && stalled.daysWaiting >= 7) {
        tips += "'${stalled.title}' is ready for its first small step."
    }

    if (habits.focus.totalFocusedMinutes > 0) {
        val sessionWord = if (habits.focus.sessionCount == 1) "session" else "sessions"
        tips += "You logged ${habits.focus.totalFocusedMinutes} elapsed minutes across ${habits.focus.sessionCount} $sessionWord."
    }

    if (tips.isEmpty()) {
        tips += "Keep logging a few completions and I'll spot your strongest rhythm here."
    }
    return tips
}

private fun parseLocalDue(date: String?, time: String?, zone: ZoneId): Instant? {
    if (date.isNullOrBlank() || time.isNullOrBlank()) return null
    return try {
        val local = LocalDateTime.parse("${date}T$time").truncatedTo(ChronoUnit.MINUTES)
        zone.rules.getValidOffsets(local).firstOrNull()?.let { local.toInstant(it) }
    } catch (_: DateTimeException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
