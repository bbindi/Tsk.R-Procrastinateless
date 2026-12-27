package com.brixavier.tskr.scheduler

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.model.WorkPeriodReminderPurpose
import com.brixavier.tskr.sound.NotificationChannelManager
import com.brixavier.tskr.sound.SoundType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkPeriodEndRecoveryHostTest {

    @Test
    fun workPeriodEndGate_recoversIndependentlyWhileLegacyCheckInRemainsMuted() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(NotificationManager::class.java)

        // Simulate an upgraded user who previously muted the legacy activity check-in channel.
        manager.createNotificationChannel(
            NotificationChannel("activity_check_ins_v2", "Activity check-ins", NotificationManager.IMPORTANCE_NONE)
        )

        val timerEndChannelId = NotificationChannelManager.getOrCreateNotificationChannel(context, SoundType.TIMER_END)
        // Simulate the user muting the Timer End channel in Android Notification Settings.
        manager.getNotificationChannel(timerEndChannelId)!!.importance = NotificationManager.IMPORTANCE_NONE

        assertFalse(ActivityCheckNotification.canPost(context))
        assertFalse(canPostWorkPeriodReminder(context, WorkPeriodReminderPurpose.END))

        // Simulate the user re-enabling the Timer End channel while leaving legacy activity_check_ins_v2 muted.
        manager.getNotificationChannel(timerEndChannelId)!!.importance = NotificationManager.IMPORTANCE_HIGH

        // Legacy check-in mute stays respected, while Work Period End gate independently flips true for recovery.
        assertFalse(ActivityCheckNotification.canPost(context))
        assertTrue(canPostWorkPeriodReminder(context, WorkPeriodReminderPurpose.END))
    }
}
