package com.brixavier.tskr.scheduler

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.receiver.NotificationActionReceiver
import com.brixavier.tskr.sound.NotificationChannelManager
import com.brixavier.tskr.sound.SharedPreferencesSoundStore
import com.brixavier.tskr.sound.SoundType
import com.brixavier.tskr.ui.ActivityCheckActivity

internal fun isLegacyCheckInMuted(
    legacyImportances: Collection<Int>,
    hasExplicitTimerEndSound: Boolean
): Boolean = !hasExplicitTimerEndSound && legacyImportances.any { it == NotificationManager.IMPORTANCE_NONE }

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
    private val LEGACY_CHANNELS = listOf("activity_check_ins", "activity_check_ins_v2")

    private fun isMutedByLegacyChannel(context: Context, manager: NotificationManager): Boolean {
        val storedUri = SharedPreferencesSoundStore(context).getSoundUri(SoundType.TIMER_END)
        val hasCustomTimerEnd = !storedUri.isNullOrBlank() && runCatching {
            !RingtoneManager.isDefault(storedUri.toUri())
        }.getOrDefault(false)
        val legacyImportances = LEGACY_CHANNELS.mapNotNull { id ->
            manager.getNotificationChannel(id)?.importance
        }
        return isLegacyCheckInMuted(legacyImportances, hasCustomTimerEnd)
    }

    private fun cleanupIdleLegacyChannels(manager: NotificationManager) {
        // Fail closed: if active notifications cannot be inspected, skip deleting any legacy channel.
        val activeChannelIds = runCatching {
            manager.activeNotifications.mapNotNull { it.notification?.channelId }.toSet()
        }.getOrNull() ?: return
        for (legacyId in LEGACY_CHANNELS) {
            val channel = manager.getNotificationChannel(legacyId) ?: continue
            // Never delete a channel with an active check-in notification or a user-set mute preference.
            if (legacyId !in activeChannelIds && channel.importance != NotificationManager.IMPORTANCE_NONE) {
                runCatching { manager.deleteNotificationChannel(legacyId) }
            }
        }
    }

    fun canPost(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return false
        if (isMutedByLegacyChannel(context, manager)) return false
        val channelId = NotificationChannelManager.getOrCreateNotificationChannel(context, SoundType.TIMER_END)
        return manager.getNotificationChannel(channelId)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun publish(context: Context, delivery: AlarmDelivery, session: ActivitySession, taskTitle: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (isMutedByLegacyChannel(context, manager)) return
        val channelId = NotificationChannelManager.getOrCreateNotificationChannel(context, SoundType.TIMER_END)
        cleanupIdleLegacyChannels(manager)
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
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Activity check-in")
            .setContentText(prompt)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$prompt Tap to extend."))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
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
