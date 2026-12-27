package com.brixavier.tskr.scheduler

import android.app.NotificationManager
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.WorkPeriodReminderPurpose
import com.brixavier.tskr.model.WorkPeriodStatus
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.sound.SoundType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkPeriodNotificationSoundTest {

    @Test
    fun startAndCheckIn_useDefaultReminderSound() {
        assertEquals(
            SoundType.NORMAL,
            workPeriodSoundType(WorkPeriodReminderPurpose.START, WorkPeriodStatus.IN_PERIOD)
        )
        assertEquals(
            SoundType.NORMAL,
            workPeriodSoundType(WorkPeriodReminderPurpose.CHECK_IN, WorkPeriodStatus.IN_PERIOD)
        )
    }

    @Test
    fun periodEndAndOverdue_useTimerEndSound() {
        assertEquals(
            SoundType.TIMER_END,
            workPeriodSoundType(WorkPeriodReminderPurpose.END, WorkPeriodStatus.IN_PERIOD)
        )
        assertEquals(
            SoundType.TIMER_END,
            workPeriodSoundType(WorkPeriodReminderPurpose.END, WorkPeriodStatus.OVERDUE)
        )
        assertEquals(
            SoundType.TIMER_END,
            workPeriodSoundType(WorkPeriodReminderPurpose.CHECK_IN, WorkPeriodStatus.OVERDUE)
        )
    }

    @Test
    fun legacyCheckInMute_isPreservedUntilExplicitCustomSoundIsSet() {
        assertTrue(
            isLegacyCheckInMuted(
                legacyImportances = listOf(NotificationManager.IMPORTANCE_NONE),
                hasExplicitTimerEndSound = false
            )
        )
        assertFalse(
            isLegacyCheckInMuted(
                legacyImportances = listOf(NotificationManager.IMPORTANCE_NONE),
                hasExplicitTimerEndSound = true
            )
        )
        assertFalse(
            isLegacyCheckInMuted(
                legacyImportances = listOf(NotificationManager.IMPORTANCE_HIGH),
                hasExplicitTimerEndSound = false
            )
        )
    }

    @Test
    fun fullScreenMission_onlyAppliesToImportantDueNowAlarms() {
        assertTrue(
            AlarmReceiver.shouldUseFullScreenMission(
                Reminder.PRIORITY_IMPORTANT,
                ReminderScheduler.STAGE_DUE_NOW
            )
        )
        assertFalse(
            AlarmReceiver.shouldUseFullScreenMission(
                Reminder.PRIORITY_IMPORTANT,
                ReminderScheduler.STAGE_24_HOURS
            )
        )
        assertFalse(
            AlarmReceiver.shouldUseFullScreenMission(
                Reminder.PRIORITY_IMPORTANT,
                ReminderScheduler.STAGE_7_DAYS
            )
        )
        assertFalse(
            AlarmReceiver.shouldUseFullScreenMission(
                Reminder.PRIORITY_NORMAL,
                ReminderScheduler.STAGE_DUE_NOW
            )
        )
    }
}
