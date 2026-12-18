package com.brixavier.tskr.data.backup

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.widget.WidgetUpdateWorker
import com.brixavier.tskr.widget.refreshTaskWidgets
import kotlinx.coroutines.CancellationException

/** The actual archive header determines compatibility. Some providers mislabel custom extensions. */
internal class OpenBackupDocument(context: Context) : ActivityResultContract<Unit, BackupSource?>() {
    private val resolver = context.applicationContext.contentResolver
    private val contract = ActivityResultContracts.OpenDocument()

    override fun createIntent(context: Context, input: Unit): Intent =
        contract.createIntent(context, arrayOf("*/*"))

    override fun parseResult(resultCode: Int, intent: Intent?): BackupSource? {
        val uri = contract.parseResult(resultCode, intent) ?: return null
        return BackupSource {
            if (uri.scheme == ContentResolver.SCHEME_CONTENT) resolver.openInputStream(uri) else null
        }
    }
}

internal fun localBackupRecovery(
    context: Context,
    database: ReminderDatabase = ReminderDatabase.getDatabase(context),
): BackupRecovery {
    val app = context.applicationContext
    val scheduler = ReminderScheduler(app, database)
    return BackupRecovery(
        isEmpty = { database.isFreshRestoreDestination() },
        restore = { snapshot, job -> database.restoreFreshSnapshot(snapshot, job) },
        reconcile = {
            val reconciled = try {
                scheduler.drain()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            if (!reconciled) scheduler.enqueue()
            reconciled
        },
        refreshWidgets = {
            val refreshed = refreshTaskWidgets(app)
            if (!refreshed) WidgetUpdateWorker.enqueueRestoreRefresh(app)
            refreshed
        },
    )
}
