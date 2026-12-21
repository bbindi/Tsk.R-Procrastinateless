package com.brixavier.tskr.ui

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Intent
import android.provider.MediaStore
import androidx.room.Room
import com.brixavier.tskr.data.backup.BackupArchiveCodec
import com.brixavier.tskr.data.backup.BackupResult
import com.brixavier.tskr.data.backup.futureRecoveryFixture
import com.brixavier.tskr.data.backup.readBackupSnapshot
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.widget.LooseEndsWidgetReceiver
import com.brixavier.tskr.widget.TskRWidgetReceiver
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.room.withTransaction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.data.backup.isFreshRestoreDestination
import com.brixavier.tskr.data.backup.populateExportFixture
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class BackupSettingsUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = ReminderDatabase.getDatabase(context)
    private val password = "Synthetic-I05-passphrase"

    @Test fun nativeStandardAndProtectedJourneys() {
        assertTrue(runBlocking { database.isFreshRestoreDestination() })
        val suffix = SystemClock.uptimeMillis()
        val standardName = "I05-Standard-$suffix"
        val protectedName = "I05-Protected-$suffix"
        launch().use { activity ->
            openBackup()
            await("No backup created yet")
            capture("01-main")
            runBlocking { database.populateExportFixture() }
            try {
                press("Create backup")
                await("Standard backup")
                compose.onNode(hasText("Standard backup") and isSelectable()).assertIsSelected()
                capture("02-standard")
                press("Choose where to save")
                documents()
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                await("Backup cancelled.")
                press("Create backup")
                press("Choose where to save")
                save(standardName)
                await("Last backup verified")
                press("Create backup")
                selectProtection()
                await("Confirm passphrase")
                capture("03-protected")
                enter("Passphrase", password)
                enter("Confirm passphrase", "Different")
                await("Passphrases don’t match.")
                compose.onNodeWithText("Choose where to save").assertIsNotEnabled()
                enter("Confirm passphrase", password)
                press("Choose where to save")
                save(protectedName)
                await("Your backup has been saved and verified.")

                press("Restore a backup")
                open(standardName)
                await("This backup can’t be restored while existing commitments or plans are present.")
                clearFixture()

                press("Restore a backup")
                open(standardName)
                await("Backup validated")
                compose.onNodeWithText("Unlock backup").assertDoesNotExist()
                activity.recreate()
                await("Backup validated")
                capture("04-preview")
                press("Restore")
                await("Recovery completed. Your commitments are back.")
                capture("05-recovery")
                assertRestored()
                press("Go to Home")
                compose.waitUntilExactlyOneExists(hasTestTag("home-dashboard"), 15_000)
                compose.onNodeWithTag("home-dashboard").performScrollToNode(hasText("Loose Ends"))
                await("Loose Ends")
                clearFixture()

                openBackup()
                press("Restore a backup")
                open(protectedName)
                await("Unlock backup")
                enter("Passphrase", "Incorrect-synthetic")
                press("Unlock")
                await("Couldn’t unlock this backup. Check your passphrase or choose another file.")
                enter("Passphrase", password)
                press("Try again")
                await("Protected backup authenticated")
                press("Restore")
                await("Recovery completed. Your commitments are back.")
                assertRestored()
            } finally {
                clearFixture()
            }
        }
    }

    @Test fun compactDarkRouteAndKeyboardClearance() {
        val preferences = context.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE)
        val oldTheme = preferences.getString("theme_mode", null)
        preferences.edit().putString("theme_mode", "DARK").commit()
        try {
            launch().use { activity ->
                openBackup()
                await("Keep your progress safe.")
                capture("06-compact-dark")
                press("Create backup")
                selectProtection()
                enter("Passphrase", password)
                enter("Confirm passphrase", password)
                compose.waitUntil(timeoutMillis = 10_000) {
                    var shown = false
                    activity.onActivity { screen ->
                        shown = androidx.core.view.ViewCompat.getRootWindowInsets(screen.window.decorView)
                            ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true
                    }
                    shown
                }
                compose.onNodeWithText("Choose where to save").performScrollTo().assertIsDisplayed().assertIsEnabled()
                compose.onNodeWithContentDescription("Back").performSemanticsAction(SemanticsActions.OnClick)
                compose.waitUntilExactlyOneExists(hasTestTag("backup-main"), 15_000)
                compose.onNodeWithContentDescription("Back").performSemanticsAction(SemanticsActions.OnClick)
                await("Settings")
            }
        } finally {
            preferences.edit().putString("theme_mode", oldTheme).commit()
        }
    }


    @Test fun restoredRecordsAndNotificationsRemainCorrectWhileReconciliationIsPending() {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val notifications = context.getSystemService(NotificationManager::class.java)
        val widgetManager = AppWidgetManager.getInstance(context)
        fun widgetIds(receiver: Class<*>) =
            widgetManager.getAppWidgetIds(ComponentName(context, receiver)).toList()
        val nextUp = widgetIds(TskRWidgetReceiver::class.java)
        val looseEnds = widgetIds(LooseEndsWidgetReceiver::class.java)
        assertEquals(1, nextUp.size)
        assertEquals(1, looseEnds.size)
        assertFalse(alarms.canScheduleExactAlarms())
        assertFalse(notifications.areNotificationsEnabled())
        assertTrue(runBlocking { database.isFreshRestoreDestination() })

        val name = "I09-Local-${SystemClock.uptimeMillis()}"
        val resolver = context.contentResolver
        val archive = runBlocking {
            val source = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
                .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
            try {
                source.populateExportFixture()
                val snapshot = futureRecoveryFixture(source.readBackupSnapshot())
                (BackupArchiveCodec().encodeStandard(snapshot) as BackupResult.Success).value
            } finally {
                source.close()
            }
        }
        val document = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.tskrbackup")
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        val sql = database.openHelper.writableDatabase
        fun releaseFailure() = sql.execSQL("DROP TRIGGER IF EXISTS i09_hold_alarm_reconciliation")

        val handled = AlarmIdentity("occurrence", "bkp-occ", AlarmPurpose.DUE)
        val eligible = AlarmIdentity("occurrence", "i04-point", AlarmPurpose.DUE)
        val unscheduled = AlarmIdentity("occurrence", "bkp-loose", AlarmPurpose.DUE)
        fun assertAlarmEvidence() = runBlocking {
            val receipt = checkNotNull(database.alarmDao().state(handled.kind, handled.ownerId))
            assertEquals(handled.purpose.bit, receipt.published and handled.purpose.bit)
            assertTrue(notifications.activeNotifications.none { it.tag == ReminderScheduler.notificationTag(handled) })
            assertNull(alarmToken(handled))
            assertNull(alarmToken(unscheduled))
            assertNotNull(alarmToken(eligible))
        }

        try {
            checkNotNull(resolver.openOutputStream(document)).use { it.write(archive) }
            resolver.update(document, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            // Fail the real scheduler's durable acknowledgement after the recovery transaction.
            sql.execSQL("""
                CREATE TRIGGER i09_hold_alarm_reconciliation
                BEFORE UPDATE OF dirty ON alarm_state
                WHEN NEW.dirty = 0 AND NEW.kind = 'occurrence' AND NEW.ownerId = 'i04-point'
                BEGIN SELECT RAISE(ABORT, 'I-09 synthetic reconciliation failure'); END
            """.trimIndent())
            launch().use {
                openBackup()
                press("Restore a backup")
                open(name)
                await("Backup validated")
                press("Restore")
                await("Your data is restored. Some reminders are still being set up.")
                capture("i09-pending")
                assertRestored()
                runBlocking {
                    assertEquals("i04-point", database.alarmDao().dirty(32).single().ownerId)
                }
                assertAlarmEvidence()
                releaseFailure()

                // Verify the fallback after the durable acknowledgement can be written again.
                val scheduler = ReminderScheduler(context, database)
                runBlocking {
                    assertTrue(scheduler.drain(recover = true))
                    assertTrue(database.alarmDao().dirty(1).isEmpty())
                }
                assertAlarmEvidence()
                assertFalse(alarms.canScheduleExactAlarms())
                assertFalse(notifications.areNotificationsEnabled())
            }

            val automation = instrumentation.uiAutomation
            automation.executeShellCommand("cmd appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow").close()
            automation.executeShellCommand("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS").close()
            compose.waitUntil(timeoutMillis = 15_000) {
                alarms.canScheduleExactAlarms() && notifications.areNotificationsEnabled()
            }
            runBlocking {
                ReminderScheduler(context, database).recoverOnForeground()
                assertTrue(database.alarmDao().dirty(1).isEmpty())
            }
            assertRestored()
            assertAlarmEvidence()
            assertEquals(nextUp, widgetIds(TskRWidgetReceiver::class.java))
            assertEquals(looseEnds, widgetIds(LooseEndsWidgetReceiver::class.java))
        } finally {
            releaseFailure()
            resolver.delete(document, null, null)
        }
    }

    private fun alarmToken(identity: AlarmIdentity): PendingIntent? = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, AlarmReceiver::class.java).setData(identity.uri()).setAction("com.brixavier.tskr.DELIVER_ALARM_V1"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
    )

    private fun launch(): ActivityScenario<MainActivity> {
        context.getSharedPreferences("tsk_r_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("isFirstRun", false).putString("whats_new_v3_outcome", "COMPLETED").commit()
        return ActivityScenario.launch(MainActivity::class.java)
    }

    private fun openBackup() {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Settings"), 15_000)
        compose.onAllNodesWithContentDescription("Settings").onFirst().performClick()
        val entry = hasText("Backup & recovery") and hasClickAction()
        compose.waitUntilExactlyOneExists(entry, 15_000)
        compose.onNode(entry).performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("backup-main"), 15_000)
    }

    private fun selectProtection() {
        val option = hasText("Password-protected backup") and isSelectable()
        compose.onNode(option).performScrollTo().performClick()
    }

    private fun enter(label: String, value: String) {
        val field = compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo()
        field.performClick()
        field.performTextReplacement(value)
    }

    private fun press(label: String) {
        val matcher = hasText(label) and hasClickAction()
        compose.waitUntilExactlyOneExists(matcher, 20_000)
        val button = compose.onNode(matcher)
        if (!button.isDisplayed()) button.performScrollTo()
        button.performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun await(label: String) {
        compose.waitUntilAtLeastOneExists(hasText(label), 25_000)
    }

    private fun assertRestored() = runBlocking {
        assertEquals("bkp-loose", database.reminderDao().observePendingUnscheduledTasks().first().single().occurrenceId)
        assertEquals("Sample plan", database.reminderDao().getPlanById("bkp-plan")?.name)
        assertEquals("INVALIDATED", database.reminderDao().getActivitySession("bkp-active")?.outcome?.name)
    }

    private fun clearFixture() = runBlocking {
        database.withTransaction {
            val sql = database.openHelper.writableDatabase
            for (table in listOf("activity_sessions", "reminder_occurrences", "reminders", "plans")) {
                sql.execSQL("DELETE FROM $table WHERE id LIKE 'bkp-%'")
            }
        }
    }

    private fun capture(label: String) {
        compose.waitForIdle()
        val folder = checkNotNull(context.getExternalFilesDir(null))
        instrumentation.waitForIdleSync()
        // Compose semantics can update before Android publishes the frame for capture.
        SystemClock.sleep(350)
        val png = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(folder, "i05-$label.png").outputStream().use { png.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            png.recycle()
        }
    }

    private fun save(base: String) {
        localDownloads()
        val title = awaitNode { it.viewIdResourceName == "android:id/title" && it.isEditable }
        assertTrue(title.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "$base.tskrbackup")
        }))
        val button = awaitNode { it.text?.toString()?.equals("Save", ignoreCase = true) == true }
        tap(button)
    }

    private fun open(base: String) {
        localDownloads()
        val list = currentNodes().firstOrNull { it.contentDescription?.toString() == "List view" }
        if (list != null) {
            tap(list)
            awaitNode { it.contentDescription?.toString() == "Grid view" }
        }
        fun title() = awaitNode {
            it.viewIdResourceName == "android:id/title" && it.text?.toString() == "$base.tskrbackup"
        }
        fun returnedToApp() =
            instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString() == context.packageName

        val file = title()
        val row = checkNotNull(generateSequence(file) { it.parent }
            .firstOrNull { it.viewIdResourceName?.endsWith(":id/item_root") == true })
        row.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        if (!runCatching { compose.waitUntil(timeoutMillis = 3_000) { returnedToApp() } }.isSuccess) {
            tap(title())
        }
        compose.waitUntil(timeoutMillis = 25_000) { returnedToApp() }
    }

    private fun localDownloads() {
        documents()
        if (currentNodes().none { it.viewIdResourceName?.endsWith(":id/breadcrumb_text") == true &&
                it.text?.toString() == "Downloads" }) {
            tap(awaitNode { it.contentDescription?.toString() == "Show roots" })
            tap(awaitNode { it.viewIdResourceName == "android:id/title" && it.text?.toString() == "Downloads" })
        }
        awaitNode { it.viewIdResourceName?.endsWith(":id/breadcrumb_text") == true && it.text?.toString() == "Downloads" }
    }

    private fun documents() {
        val automation = instrumentation.uiAutomation
        automation.serviceInfo = automation.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS }
        // Compose's instrumentation clock must keep advancing until the asynchronous picker
        // request reaches LaunchedEffect. UiAutomation alone does not advance that clock.
        compose.waitUntil(timeoutMillis = 45_000) {
            automation.rootInActiveWindow?.packageName?.toString()?.endsWith("documentsui") == true
        }
    }

    private fun awaitNode(predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        val until = SystemClock.uptimeMillis() + 25_000
        while (SystemClock.uptimeMillis() < until) {
            currentNodes().firstOrNull(predicate)?.let { return it }
            SystemClock.sleep(100)
        }
        val info = currentNodes().take(30).map { "${it.viewIdResourceName}:${it.text}" }
        error("Expected native control unavailable: $info")
    }

    private fun currentNodes(): List<AccessibilityNodeInfo> = buildList {
        fun visit(node: AccessibilityNodeInfo) {
            add(node)
            for (i in 0 until node.childCount) node.getChild(i)?.let(::visit)
        }
        instrumentation.uiAutomation.rootInActiveWindow?.let(::visit)
    }

    private fun tap(node: AccessibilityNodeInfo) {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        check(!rect.isEmpty)
        val time = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(time, SystemClock.uptimeMillis(), action,
                rect.exactCenterX(), rect.exactCenterY(), 0)
            try {
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                check(instrumentation.uiAutomation.injectInputEvent(event, true))
            } finally {
                event.recycle()
            }
        }
    }
}
