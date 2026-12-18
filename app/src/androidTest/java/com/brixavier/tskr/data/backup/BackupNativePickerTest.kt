package com.brixavier.tskr.data.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.accessibilityservice.AccessibilityServiceInfo
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.ReminderViewModelFactory
import com.brixavier.tskr.bloc.ReminderBloc
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.receiver.AlarmReceiver
import com.brixavier.tskr.scheduler.AlarmIdentity
import com.brixavier.tskr.scheduler.AlarmPurpose
import com.brixavier.tskr.scheduler.ReminderScheduler
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupNativePickerTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun nativeCreateDocumentWritesAndReadBackVerifiesAnEncryptedSyntheticArchive() {
        exercisePicker(save = true)
    }

    @Test fun nativePickerBackReturnsCancellationAndClearsStaging() {
        exercisePicker(save = false)
    }

    @Test fun nativeDownloadsArchiveRestoresIntoEmptyDevRoom() = runBlocking {
        val context = instrumentation.targetContext
        val sourceDb = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java)
            .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
        val target = ReminderDatabase.getDatabase(context)
        val password = "Synthetic native recovery".toCharArray()
        check(target.isFreshRestoreDestination()) { "DEV recovery test requires an empty install" }
        try {
            sourceDb.populateExportFixture()
            val future = java.time.LocalDate.now().plusDays(16).toString()
            sourceDb.withTransaction {
                val sql = sourceDb.openHelper.writableDatabase
                sql.execSQL("UPDATE reminder_occurrences SET date=?, snoozedUntilMs=NULL WHERE id='bkp-occ'", arrayOf(future))
                sql.execSQL("UPDATE alarm_state SET claimed=4,published=4 WHERE kind='occurrence' AND ownerId='bkp-occ'")
                sql.execSQL("UPDATE alarm_state SET legacySnoozeMs=NULL WHERE kind='template' AND ownerId='bkp-template'")
                sql.execSQL("UPDATE reminders SET isActive=0 WHERE id='bkp-template'")
            }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val destinationResult = CompletableDeferred<BackupDestination?>()
                val sourceResult = CompletableDeferred<BackupSource?>()
                lateinit var saveLauncher: ActivityResultLauncher<String>
                lateinit var openLauncher: ActivityResultLauncher<Unit>
                lateinit var bloc: ReminderBloc
                scenario.onActivity { activity ->
                    bloc = ViewModelProvider(activity, ReminderViewModelFactory(
                        target, ReminderScheduler(context), context.applicationContext,
                    ))[ReminderBloc::class.java]
                    saveLauncher = activity.activityResultRegistry.register(
                        "i04-save", localOnly(CreateBackupDocument(activity)),
                    ) { destinationResult.complete(it) }
                    openLauncher = activity.activityResultRegistry.register(
                        "i04-open", localOnly(OpenBackupDocument(activity)),
                    ) { sourceResult.complete(it) }
                }
                var destination: BackupDestination? = null
                val filename = CompletableDeferred<String>()
                try {
                    val exporting = async {
                        localBackupExport(context, sourceDb).export(password) { name ->
                            filename.complete(name)
                            withContext(Dispatchers.Main.immediate) { saveLauncher.launch(name) }
                            withTimeout(30_000) { destinationResult.await() }.also { destination = it }
                        }
                    }
                    withContext(Dispatchers.IO) { waitForDocuments(); clickSave() }
                    val exported = withTimeout(50_000) { exporting.await() }
                    check(exported is BackupExportResult.Completed && exported.verifiedReadBack)
                    val exactName = filename.await()
                    withContext(Dispatchers.Main.immediate) { openLauncher.launch(Unit) }
                    withContext(Dispatchers.IO) { selectBackup(exactName, sourceResult) }
                    val readOnly = withTimeout(30_000) { sourceResult.await() }
                    val recovery = localBackupRecovery(context, target)
                    val result = recovery.recover(checkNotNull(readOnly), password) { request ->
                        assertTrue(target.isFreshRestoreDestination())
                        assertEquals(1, request.preview.unscheduled)
                        assertEquals(1, request.preview.interruptedSessions)
                        request
                    }
                    assertEquals(RecoveryResult.Committed(false, false), result)
                    val observed = withTimeout(12_000) {
                        bloc.state.filterNotNull().first { state ->
                            state.pendingOccurrences.any { it.id == "bkp-occ" } &&
                                state.plans.any { it.id == "bkp-plan" } && "bkp-period" in state.workPeriods &&
                                state.completedOccurrences.any { it.id == "bkp-done" }
                        }
                    }
                    assertTrue(observed.completedOccurrences.any { it.id == "bkp-done" })
                    assertEquals("bkp-loose", withTimeout(12_000) {
                        bloc.pendingUnscheduledTasks.first { it.isNotEmpty() }
                    }.single().occurrenceId)
                    assertEquals("bkp-loose", target.reminderDao().observePendingUnscheduledTasks().first().single().occurrenceId)
                    assertEquals("bkp-occ", target.reminderDao().getOccurrenceById("bkp-occ")?.id)
                    assertEquals(4, target.alarmDao().state("occurrence", "bkp-occ")?.published)
                    assertEquals("INVALIDATED", target.reminderDao().getActivitySession("bkp-active")?.outcome?.name)
                    assertNull(target.reminderDao().getActiveSession())
                    val due = AlarmIdentity("occurrence", "bkp-occ", AlarmPurpose.DUE)
                    val week = AlarmIdentity("occurrence", "bkp-occ", AlarmPurpose.ADVANCE_WEEK)
                    assertNull(nativeAlarm(context, due))
                    assertNotNull(nativeAlarm(context, week))
                } finally {
                    destination?.let { assertTrue("Synthetic archive cleanup failed", it.discardNewDocument()) }
                    scenario.onActivity { saveLauncher.unregister(); openLauncher.unregister() }
                }
            }
        } finally {
            password.fill('\u0000')
            sourceDb.close()
        }
    }

    private fun nativeAlarm(context: Context, identity: AlarmIdentity): PendingIntent? =
        PendingIntent.getBroadcast(context, 0, Intent(context, AlarmReceiver::class.java)
            .setAction("com.brixavier.tskr.DELIVER_ALARM_V1").setData(identity.uri()),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)

    private fun <I, O> localOnly(delegate: ActivityResultContract<I, O>): ActivityResultContract<I, O> =
        object : ActivityResultContract<I, O>() {
            override fun createIntent(context: Context, input: I): Intent =
                delegate.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)

            override fun parseResult(resultCode: Int, intent: Intent?): O = delegate.parseResult(resultCode, intent)
        }

    private fun selectBackup(name: String, selected: CompletableDeferred<BackupSource?>) {
        waitForDocuments()
        val automation = instrumentation.uiAutomation
        val timeout = SystemClock.uptimeMillis() + 30_000
        while (SystemClock.uptimeMillis() < timeout) {
            val root = automation.rootInActiveWindow
            if (selected.isCompleted) return
            val file = root?.findAccessibilityNodeInfosByText("TskR-Backup-")
                ?.firstOrNull {
                    val title = it.text?.toString()?.trimEnd('.', '…')
                    title != null && title.startsWith("TskR-Backup-") && name.startsWith(title)
                }
            if (file != null) {
                val bounds = Rect()
                file.getBoundsInScreen(bounds)
                if (!bounds.isEmpty) {
                    val now = SystemClock.uptimeMillis()
                    for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                        val event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action,
                            bounds.exactCenterX(), bounds.exactCenterY(), 0)
                        try {
                            event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                            automation.injectInputEvent(event, true)
                        } finally {
                            event.recycle()
                        }
                    }
                    SystemClock.sleep(300)
                    continue
                }
            }
            val downloadsNodes = root?.findAccessibilityNodeInfosByText("Downloads").orEmpty()
            val downloadsRoot = downloadsNodes.firstOrNull {
                it.text?.toString() == "Downloads" && it.viewIdResourceName?.endsWith(":id/title") == true
            }
            val inDownloads = downloadsNodes.any {
                it.text?.toString() == "Downloads" && it.viewIdResourceName?.endsWith(":id/breadcrumb_text") == true
            }
            if (downloadsRoot != null) click(downloadsRoot)
            else if (!inDownloads) root?.let { findDescription(it, "Show roots") }?.let(::click)
            SystemClock.sleep(250)
        }
        error("The native picker did not select the synthetic Downloads archive")
    }

    private fun findDescription(node: AccessibilityNodeInfo, label: String): AccessibilityNodeInfo? {
        if (node.contentDescription?.toString() == label) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findDescription(child, label)?.let { return it }
        }
        return null
    }

    private fun click(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        repeat(5) {
            val candidate = current ?: return false
            if (candidate.isClickable && candidate.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            current = candidate.parent
        }
        return false
    }

    private fun exercisePicker(save: Boolean): Unit = runBlocking {
        val context = instrumentation.targetContext
        val database = Room.inMemoryDatabaseBuilder(context, ReminderDatabase::class.java).build()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val picked = CompletableDeferred<BackupDestination?>()
                var selected: BackupDestination? = null
                lateinit var launcher: ActivityResultLauncher<String>
                scenario.onActivity { activity ->
                    val document = CreateBackupDocument(activity)
                    val localOnly = object : ActivityResultContract<String, BackupDestination?>() {
                        override fun createIntent(context: Context, input: String): Intent =
                            document.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)

                        override fun parseResult(resultCode: Int, intent: Intent?) = document.parseResult(resultCode, intent)
                    }
                    launcher = activity.activityResultRegistry.register("i03-native-picker", localOnly) {
                        selected = it
                        picked.complete(it)
                    }
                }
                val exporter = localBackupExport(context, database)
                var testOwnsDocument = false
                try {
                    val exporting = async {
                        exporter.export("Synthetic picker passphrase".toCharArray()) { name ->
                            withContext(Dispatchers.Main.immediate) { launcher.launch(name) }
                            withTimeout(25_000) { picked.await() }
                        }
                    }
                    withContext(Dispatchers.IO) {
                        waitForDocuments()
                        if (save) clickSave() else instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                    }
                    val result = withTimeout(45_000) { exporting.await() }
                    if (save) {
                        testOwnsDocument = result is BackupExportResult.Completed
                        assertTrue("Expected a verified native document result, got $result",
                            result is BackupExportResult.Completed && result.verifiedReadBack)
                    } else {
                        assertEquals(BackupExportResult.Cancelled(false, false), result)
                    }
                    assertTrue(java.io.File(context.noBackupFilesDir, "portable-backup-export")
                        .listFiles().orEmpty().isEmpty())
                } finally {
                    if (testOwnsDocument) selected?.let {
                        assertTrue("Synthetic document cleanup failed", it.discardNewDocument())
                    }
                    scenario.onActivity { launcher.unregister() }
                }
            }
        } finally {
            database.close()
        }
    }

    private fun waitForDocuments() {
        val automation = instrumentation.uiAutomation
        automation.serviceInfo = automation.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS }
        val deadline = SystemClock.uptimeMillis() + 25_000
        while (SystemClock.uptimeMillis() < deadline) {
            if (instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString()
                    ?.endsWith("documentsui") == true) return
            SystemClock.sleep(100)
        }
        error("Native DocumentsUI did not open")
    }

    private fun clickSave() {
        val root = instrumentation.uiAutomation.rootInActiveWindow ?: error("No document picker window")
        check(root.findAccessibilityNodeInfosByText("Downloads").any {
            it.viewIdResourceName?.endsWith(":id/breadcrumb_text") == true && it.text?.toString() == "Downloads"
        }) { "Synthetic export is restricted to local Downloads" }
        val candidates = root.findAccessibilityNodeInfosByText("SAVE")
        val save = candidates.firstOrNull { it.text?.toString()?.equals("Save", ignoreCase = true) == true }
            ?: error("Save action unavailable in native DocumentsUI")
        val clicked = save.performAction(AccessibilityNodeInfo.ACTION_CLICK) ||
            save.parent?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        check(clicked) { "Native DocumentsUI did not accept Save" }
    }
}
