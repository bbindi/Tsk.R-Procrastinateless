package com.brixavier.tskr.receiver

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.brixavier.tskr.AlarmActivity
import com.brixavier.tskr.MainActivity

import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.personality.ActionType
import com.brixavier.tskr.personality.PersonalityContext
import com.brixavier.tskr.personality.PersonalityEngine
import com.brixavier.tskr.personality.PersonalityIntensity
import com.brixavier.tskr.personality.UrgencyLevel
import com.brixavier.tskr.scheduler.AlarmDelivery
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.sound.NotificationChannelManager
import com.brixavier.tskr.sound.SoundType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * BroadcastReceiver triggered by AlarmManager.
 * Automatically handles displaying highly legible, eye-catching reminder notifications.
 * Configured to instantly open AlarmActivity via Full Screen Intent.
 * Updated in V2 Phase 3 to verify occurrence status and ignore stale/deleted alarms.
 */
class AlarmReceiver : BroadcastReceiver() {

    companion object {
        /**
         * Restrict full-screen Mission Mode delivery strictly to user-configured Important DUE_NOW alarms.
         * Advance 7-day / 24-hour warnings post as standard notifications to comply with Play FSI policy.
         */
        internal fun shouldUseFullScreenMission(priority: String?, stage: String): Boolean =
            Reminder.isImportant(priority) && stage == ReminderScheduler.STAGE_DUE_NOW
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler(context).receive(intent)
            } catch (failure: Exception) {
                Log.e("AlarmReceiver", "Could not process alarm delivery", failure)
                ReminderScheduler(context).enqueue()
            } finally {
                pending.finish()
            }
        }
    }

    internal fun publish(context: Context, delivery: AlarmDelivery, title: String, priority: String) {
        val stage = delivery.identity.purpose.stage
        val warning = when (stage) {
            ReminderScheduler.STAGE_7_DAYS -> "Early Warning: 7 Days Remaining!"
            ReminderScheduler.STAGE_24_HOURS -> "Action Required: 24 Hour Countdown!"
            else -> "Mission Start: It is time!"
        }
        val important = Reminder.isImportant(priority)
        val quote = PersonalityEngine().getMessage(PersonalityContext(
            actionType = if (stage == ReminderScheduler.STAGE_DUE_NOW) ActionType.MISSION_MODE_DUE else ActionType.MISSION_MODE_WARNING,
            intensity = if (important) PersonalityIntensity.MISSION else PersonalityIntensity.PLAYFUL,
            urgency = if (important) UrgencyLevel.IMPORTANT else UrgencyLevel.NORMAL
        )).text
        showNotification(context, delivery, title, "$warning\n\n\"$quote\"", stage, delivery.identity.ownerId, priority)
    }

    private fun showNotification(
        context: Context,
        delivery: AlarmDelivery,
        title: String,
        message: String,
        stage: String,
        reminderId: String,
        priority: String?
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val isImportant = Reminder.isImportant(priority)
        val useFullScreenMission = shouldUseFullScreenMission(priority, stage)
        // Single authoritative audio owner per delivery: the notification channel always plays the
        // configured alert sound, preventing silent races and double-audio overlap with AlarmActivity.
        val soundType = if (isImportant) SoundType.IMPORTANT else SoundType.NORMAL
        val channelId = NotificationChannelManager.getOrCreateNotificationChannel(context, soundType)

        val openAppIntent = if (useFullScreenMission) {
            // IMPORTANT + DUE_NOW: Open full Mission Mode
            Intent(context, AlarmActivity::class.java).apply {
                putExtra(ReminderScheduler.EXTRA_OCCURRENCE_ID, reminderId)
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                putExtra(ReminderScheduler.EXTRA_REMINDER_TITLE, title)
                putExtra(ReminderScheduler.EXTRA_REMINDER_PRIORITY, priority)
                putExtra(ReminderScheduler.EXTRA_ALARM_STAGE, stage)
                putExtra(AlarmActivity.EXTRA_AUDIO_OWNED_BY_NOTIFICATION, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        } else {
            // NORMAL or advance warning: Open app flow (Reminder Detail)
            Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_REMINDER_ID, reminderId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            delivery.bind(openAppIntent, "open"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Attach Full-Screen Intent strictly for Important DUE_NOW alarms
        val fullScreenPendingIntent = if (useFullScreenMission) {
            val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
                putExtra(ReminderScheduler.EXTRA_OCCURRENCE_ID, reminderId)
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                putExtra(ReminderScheduler.EXTRA_REMINDER_TITLE, title)
                putExtra(ReminderScheduler.EXTRA_REMINDER_PRIORITY, priority)
                putExtra(ReminderScheduler.EXTRA_ALARM_STAGE, stage)
                putExtra(AlarmActivity.EXTRA_AUDIO_OWNED_BY_NOTIFICATION, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
            }
            PendingIntent.getActivity(
                context,
                0,
                delivery.bind(fullScreenIntent, "fullscreen"),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            null
        }

        // Personality-driven messaging
        val emoji = when (stage) {
            ReminderScheduler.STAGE_7_DAYS -> "⚠️"
            ReminderScheduler.STAGE_24_HOURS -> "🚨"
            else -> "🎯"
        }
        val notificationTitle = "$emoji $title"
        
        // Android standard application launcher icon is used as the small icon
        val smallIconResId = android.R.drawable.ic_lock_idle_alarm

        val notificationBuilder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIconResId)
            .setContentTitle(notificationTitle)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            .apply {
                if (delivery.identity.kind == "occurrence" && stage == ReminderScheduler.STAGE_DUE_NOW) {
                    val start = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    addAction(0, "Start Task", PendingIntent.getActivity(
                        context, 0, delivery.bind(start, MainActivity.ACTIVITY_START_ROUTE), PendingIntent.FLAG_IMMUTABLE
                    ))
                }
                if (delivery.identity.kind == "occurrence") {
                    val options = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    addAction(0, "Snooze…", PendingIntent.getActivity(
                        context, 0, delivery.bind(options, MainActivity.SCHEDULE_OPTIONS_ROUTE), PendingIntent.FLAG_IMMUTABLE
                    ))
                }
                if (useFullScreenMission && fullScreenPendingIntent != null) {
                    setFullScreenIntent(fullScreenPendingIntent, true)
                }
                if (isImportant) {
                    // Add direct "✓ Complete" Notification Action for Important Reminders (V2-N.2-B)
                    val completeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                        action = NotificationActionReceiver.ACTION_COMPLETE
                        putExtra(NotificationActionReceiver.EXTRA_OCCURRENCE_ID, reminderId)
                        putExtra(NotificationActionReceiver.EXTRA_TEMPLATE_ID, reminderId)
                        putExtra(NotificationActionReceiver.EXTRA_ALARM_STAGE, stage)
                    }

                    val completePendingIntent = PendingIntent.getBroadcast(
                        context,
                        0,
                        delivery.bind(completeIntent, "complete"),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    val completeAction = NotificationCompat.Action.Builder(
                        null,
                        "✓ Complete",
                        completePendingIntent
                    ).build()

                    addAction(completeAction)

                }
                if (isImportant && delivery.identity.kind != "occurrence") {
                    // Add direct "⏰ Snooze (+5m)" Notification Action for Important Reminders (V2-N.2-C)
                    val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                        action = NotificationActionReceiver.ACTION_SNOOZE
                        putExtra(NotificationActionReceiver.EXTRA_OCCURRENCE_ID, reminderId)
                        putExtra(NotificationActionReceiver.EXTRA_TEMPLATE_ID, reminderId)
                        putExtra(NotificationActionReceiver.EXTRA_ALARM_STAGE, stage)
                    }

                    val snoozePendingIntent = PendingIntent.getBroadcast(
                        context,
                        0,
                        delivery.bind(snoozeIntent, "snooze"),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    val snoozeAction = NotificationCompat.Action.Builder(
                        null,
                        "⏰ Snooze (+5m)",
                        snoozePendingIntent
                    ).build()

                    addAction(snoozeAction)
                }
            }
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        val notification = notificationBuilder.build()

        notificationManager.notify(ReminderScheduler.notificationTag(delivery.identity), 0, notification)
    }
}
