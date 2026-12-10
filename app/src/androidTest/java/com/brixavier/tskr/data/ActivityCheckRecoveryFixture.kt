package com.brixavier.tskr.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.model.ActivitySessionTime
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.StartActivitySessionResult
import com.brixavier.tskr.scheduler.ReminderScheduler
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Explicit adb fixture for recovery tests across changes to the app process or APK. */
@RunWith(AndroidJUnit4::class)
class ActivityCheckRecoveryFixture {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ReminderDatabase.getDatabase(context)
    private val id = "b03-adb-recovery-fixture"

    @Test fun seed() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("activityRecoveryFixture") == "true")
        val duration = requireNotNull(args.getString("durationMs")?.toLongOrNull()).also { require(it > 0) }
        val dao = db.reminderDao()
        dao.getOccurrenceById(id)?.let { dao.deleteOccurrence(it) }
        check(dao.getActiveSession() == null)
        dao.insertOccurrence(ReminderOccurrence(id = id, title = "B03 recovery witness",
            date = "2037-01-01", time = "12:00", notifyDueNow = false))
        val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        val result = dao.startActivitySession(id, duration, ActivitySessionTime(
            System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot.takeIf { it >= 0 }
        ))
        assertTrue(result is StartActivitySessionResult.Started)
        val session = (result as StartActivitySessionResult.Started).session
        println("B03-FIXTURE id=${session.id} epoch=${session.checkDeadlineEpochMs} boot=${session.checkDeadlineBootCount}")
    }

    @Test fun clean() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("activityRecoveryFixture") == "true")
        db.reminderDao().getOccurrenceById(id)?.let { db.reminderDao().deleteOccurrence(it) }
        ReminderScheduler(context).reconcile()
    }
}
