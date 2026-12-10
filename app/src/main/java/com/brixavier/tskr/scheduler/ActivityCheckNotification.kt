package com.brixavier.tskr.scheduler

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.receiver.NotificationActionReceiver
import com.brixavier.tskr.ui.ActivityCheckActivity

data class ActivityCheckRequest(
    val delivery: AlarmDelivery,
    val occurrenceId: String,
    val revision: Long,
    val route: String
) {
    companion object {
        fun read(intent: Intent): ActivityCheckRequest? {
            val delivery = AlarmDelivery.read(intent) ?: return null
            if (delivery.identity.purpose != AlarmPurpose.ACTIVITY_CHECK) return null
            val uri = intent.data ?: return null
            val occurrence = uri.getQueryParameter("occurrence") ?: return null
            val revision = uri.getQueryParameter("revision")?.toLongOrNull() ?: return null
            val route = uri.getQueryParameter("route") ?: return null
            return ActivityCheckRequest(delivery, occurrence, revision, route)
        }
    }
}

object ActivityCheckNotification {
    const val ACTION = "com.brixavier.tskr.ACTIVITY_CHECK_ACTION"
    private const val CHANNEL = "activity_check_ins"

    fun canPost(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun publish(context: Context, delivery: AlarmDelivery, session: ActivitySession, taskTitle: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Activity check-ins", NotificationManager.IMPORTANCE_DEFAULT))
        fun bound(intent: Intent, route: String) = delivery.bind(intent, route).apply {
            data = data?.buildUpon()?.appendQueryParameter("occurrence", session.occurrenceId)
                ?.appendQueryParameter("revision", session.revision.toString())?.build()
        }
        fun action(route: String) = PendingIntent.getBroadcast(
            context, 0, bound(Intent(context, NotificationActionReceiver::class.java).setAction(ACTION), route),
            PendingIntent.FLAG_IMMUTABLE
        )
        val open = PendingIntent.getActivity(
            context, 0, bound(Intent(context, ActivityCheckActivity::class.java), "extend"),
            PendingIntent.FLAG_IMMUTABLE
        )
        val prompt = "Have you finished $taskTitle?"
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Activity check-in")
            .setContentText(prompt)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$prompt Tap to extend."))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setDeleteIntent(action("dismiss"))
            .addAction(0, "Complete", action("complete"))
            .addAction(0, "Continue", action("continue"))
            .addAction(0, "Stop", action("stop"))
            .build()
        manager.notify(ReminderScheduler.notificationTag(delivery.identity), 0, notification)
    }
}
