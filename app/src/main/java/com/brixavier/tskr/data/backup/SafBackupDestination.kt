package com.brixavier.tskr.data.backup

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import com.brixavier.tskr.data.ReminderDatabase
import java.io.File
import java.io.InputStream

/** Register with an Activity Result registry before launching the user-owned document picker. */
internal class CreateBackupDocument(context: Context) : ActivityResultContract<String, BackupDestination?>() {
    private val context = context.applicationContext
    private val contract = ActivityResultContracts.CreateDocument("application/octet-stream")

    override fun createIntent(context: Context, input: String): Intent = contract.createIntent(context, input)

    override fun parseResult(resultCode: Int, intent: Intent?): BackupDestination? {
        val uri = contract.parseResult(resultCode, intent) ?: return null
        return object : BackupDestination {
            override fun openOutput() = if (uri.scheme == ContentResolver.SCHEME_CONTENT &&
                DocumentsContract.isDocumentUri(context, uri)) context.contentResolver.openOutputStream(uri, "wt") else null

            override fun openReadBack(): InputStream? {
                if (((intent?.flags ?: 0) and Intent.FLAG_GRANT_READ_URI_PERMISSION) == 0) return null
                return try {
                    context.contentResolver.openInputStream(uri)
                        ?: throw java.io.IOException("Document provider returned no read stream")
                } catch (_: UnsupportedOperationException) {
                    null
                }
            }

            override fun discardNewDocument(): Boolean =
                uri.scheme == ContentResolver.SCHEME_CONTENT && DocumentsContract.isDocumentUri(context, uri) &&
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
        }
    }
}

internal fun localBackupExport(
    context: Context,
    database: ReminderDatabase = ReminderDatabase.getDatabase(context),
): BackupExport = BackupExport(
    readSnapshot = { database.readBackupSnapshot() },
    stagingDirectory = File(context.noBackupFilesDir, "portable-backup-export"),
)
