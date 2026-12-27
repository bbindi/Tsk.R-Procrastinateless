package com.brixavier.tskr.scheduler

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.model.WorkPeriodReminderPurpose
import com.brixavier.tskr.model.WorkPeriodStatus
import com.brixavier.tskr.receiver.NotificationActionReceiver
import com.brixavier.tskr.sound.NotificationChannelManager
import com.brixavier.tskr.sound.SoundType

internal fun workPeriodSoundType(
    purpose: WorkPeriodReminderPurpose?,
    status: WorkPeriodStatus?
): SoundType = if (purpose == WorkPeriodReminderPurpose.END || status == WorkPeriodStatus.OVERDUE) {
    SoundType.TIMER_END
} else {
    SoundType.NORMAL
}

internal fun canPostWorkPeriodReminder(
    context: Context,
    purpose: WorkPeriodReminderPurpose? = null,
    status: WorkPeriodStatus? = null
): Boolean {
    val manager = context.getSystemService(NotificationManager::class.java)
    if (!manager.areNotificationsEnabled()) return false
    val channel = NotificationChannelManager.getOrCreateNotificationChannel(
        context,
        workPeriodSoundType(purpose, status)
    )
    return manager.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE
}

internal fun publishWorkPeriodReminder(
    context: Context,
    delivery: AlarmDelivery,
    title: String,
    status: WorkPeriodStatus?
) {
    val soundType = workPeriodSoundType(delivery.identity.purpose.period, status)
    val channel = NotificationChannelManager.getOrCreateNotificationChannel(context, soundType)
    val message = when {
        status == WorkPeriodStatus.OVERDUE -> "Your Work Period has ended. Is the task complete?"
        delivery.identity.purpose.period == WorkPeriodReminderPurpose.START -> "Your Work Period has begun."
        delivery.identity.purpose.period == WorkPeriodReminderPurpose.CHECK_IN -> "How is your progress?"
        else -> "Your Work Period deadline is approaching or has arrived."
    }
    val open = PendingIntent.getActivity(context, 0, delivery.bind(
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "open-period"
    ), PendingIntent.FLAG_IMMUTABLE)
    val snooze = PendingIntent.getActivity(context, 0, delivery.bind(
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "snooze-period"
    ), PendingIntent.FLAG_IMMUTABLE)
    fun action(name: String, route: String) = PendingIntent.getBroadcast(context, 0,
        delivery.bind(Intent(context, NotificationActionReceiver::class.java).setAction(name), route),
        PendingIntent.FLAG_IMMUTABLE)
    val notification = NotificationCompat.Builder(context, channel)
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle(title)
        .setContentText(message)
        .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setContentIntent(open)
        .setOnlyAlertOnce(true)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setCategory(
            if (soundType == SoundType.TIMER_END) NotificationCompat.CATEGORY_ALARM
            else NotificationCompat.CATEGORY_REMINDER
        )
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .addAction(0, "Start Task", action(NotificationActionReceiver.ACTION_START_PERIOD_TASK, "start-period"))
        .addAction(0, "Complete", action(NotificationActionReceiver.ACTION_COMPLETE, "complete"))
        .addAction(0, "Snooze", snooze)
        .build()
    context.getSystemService(NotificationManager::class.java).notify(
        ReminderScheduler.notificationTag(delivery.identity), 0, notification)
}
