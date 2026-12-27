package com.brixavier.tskr.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.brixavier.tskr.review.InAppReviewEligibilityEngine
import com.brixavier.tskr.scheduler.ActivityCheckNotification
import com.brixavier.tskr.scheduler.ActivityCheckRequest
import com.brixavier.tskr.scheduler.AlarmDelivery
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.widget.refreshTaskWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_START_PERIOD_TASK = "com.brixavier.tskr.action.START_PERIOD_TASK"
        const val ACTION_COMPLETE = "com.brixavier.tskr.action.COMPLETE_NOTIFICATION_TASK"
        const val ACTION_SNOOZE = "com.brixavier.tskr.action.SNOOZE_NOTIFICATION_TASK"
        const val EXTRA_OCCURRENCE_ID = "EXTRA_OCCURRENCE_ID"
        const val EXTRA_TEMPLATE_ID = "EXTRA_TEMPLATE_ID"
        const val EXTRA_ALARM_STAGE = "EXTRA_ALARM_STAGE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ActivityCheckNotification.ACTION) {
            val request = ActivityCheckRequest.read(intent) ?: return
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (ReminderScheduler(context).actOnActivityCheck(request) && request.route == "complete") {
                        runCatching { InAppReviewEligibilityEngine.create(context).recordTaskCompletion() }
                        refreshTaskWidgets(context)
                    }
                } catch (failure: Exception) {
                    Log.e("NotificationActionRx", "Activity check action failed", failure)
                } finally {
                    pending.finish()
                }
            }
            return
        }
        val route = when (intent.action) {
            ACTION_START_PERIOD_TASK -> "start-period"
            ACTION_COMPLETE -> "complete"
            ACTION_SNOOZE -> "snooze"
            else -> return
        }
        val delivery = AlarmDelivery.read(intent) ?: return
        if (intent.data?.getQueryParameter("route") != route) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val scheduler = ReminderScheduler(context)
                if (route == "start-period") {
                    scheduler.startFromPeriod(delivery, durationMs = null)
                } else if (scheduler.performAction(delivery, snooze = route == "snooze")) {
                    if (route == "complete") {
                        runCatching { InAppReviewEligibilityEngine.create(context).recordTaskCompletion() }
                    }
                    refreshTaskWidgets(context)
                }
            } catch (failure: Exception) {
                Log.e("NotificationActionRx", "Reminder action failed", failure)
            } finally {
                pending.finish()
            }
        }
    }
}
