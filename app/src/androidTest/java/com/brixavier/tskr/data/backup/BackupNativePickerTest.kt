package com.brixavier.tskr.data.backup

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.accessibilityservice.AccessibilityServiceInfo
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.data.ReminderDatabase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
