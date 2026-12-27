package com.brixavier.tskr.widget

import android.content.Context
import android.content.SharedPreferences
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import androidx.room.withTransaction
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.review.InAppReviewEligibilityEngine
import com.brixavier.tskr.scheduler.ReminderScheduler
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal suspend fun confirmWidgetOccurrenceCompletion(
    database: ReminderDatabase,
    occurrenceId: String
): Boolean = database.withTransaction {
    val dao = database.reminderDao()
    val occurrence = dao.getOccurrenceById(occurrenceId)
        ?: dao.getOccurrencesForTemplate(occurrenceId).firstOrNull { it.isPending() }
        ?: return@withTransaction false
    if (!occurrence.isPending()) return@withTransaction false
    val targetId = occurrence.id
    // Keep ReminderDao's recurrence-successor return contract; verify transition directly inside transaction.
    dao.completeOccurrenceTransaction(targetId)
    dao.getOccurrenceById(targetId)?.isCompleted() == true
}

internal fun incrementStreakIfNeeded(
    prefs: SharedPreferences,
    today: LocalDate = LocalDate.now()
): Int {
    val todayStr = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
    val lastDate = prefs.getString("last_streak_date", "")
    var currentStreak = prefs.getInt("streak_count", 0)
    if (lastDate != todayStr) {
        val yesterdayStr = today.minusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE)
        currentStreak = if (lastDate == yesterdayStr) currentStreak + 1 else 1
        prefs.edit()
            .putInt("streak_count", currentStreak)
            .putString("last_streak_date", todayStr)
            .apply()
    }
    return currentStreak
}

class CompleteTaskActionCallback : ActionCallback {

    companion object {
        val TargetOccurrenceIdKey = ActionParameters.Key<String>("TARGET_OCCURRENCE_ID")
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val occurrenceId = parameters[TargetOccurrenceIdKey] ?: return

        // Intercept rapid duplicate taps immediately at entry level
        if (!WidgetDataResolver.markCompleting(occurrenceId)) {
            return
        }

        try {
            // Immediate visual acknowledgement refresh
            TskRWidget().updateAll(context)

            val database = ReminderDatabase.getDatabase(context)
            val scheduler = ReminderScheduler(context)

            // Atomically confirm this surface transitioned the occurrence from PENDING -> COMPLETED
            if (!confirmWidgetOccurrenceCompletion(database, occurrenceId)) {
                return
            }
            runCatching {
                val prefs = context.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE)
                incrementStreakIfNeeded(prefs)
            }
            runCatching { InAppReviewEligibilityEngine.create(context).recordTaskCompletion() }
            scheduler.reconcile()
        } finally {
            // Guarantee cleanup and reconcile with authoritative Room state
            WidgetDataResolver.clearCompleting(occurrenceId)
            refreshTaskWidgets(context)
        }
    }
}
