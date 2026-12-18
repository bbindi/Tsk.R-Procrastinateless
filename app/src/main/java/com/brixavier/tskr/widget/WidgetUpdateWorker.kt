package com.brixavier.tskr.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import kotlinx.coroutines.CancellationException
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class WidgetUpdateWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): androidx.work.ListenableWorker.Result {
        return if (refreshTaskWidgets(applicationContext)) Result.success() else Result.retry()
    }

    companion object {
        internal suspend fun enqueueCaptureRefresh(context: Context) {
            WorkManager.getInstance(context)
                .enqueue(OneTimeWorkRequestBuilder<WidgetUpdateWorker>().build())
                .await()
        }

        fun enqueueRestoreRefresh(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "TaskWidgetRestoreRefresh",
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<WidgetUpdateWorker>().build()
            )
        }
    }
}

internal suspend fun refreshTaskWidgets(context: Context): Boolean {
    var success = true
    for (widget in listOf(TskRWidget(), LooseEndsWidget())) {
        try {
            widget.updateAll(context)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            success = false
        }
    }
    return success
}
