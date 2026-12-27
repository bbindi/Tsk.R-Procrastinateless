package com.brixavier.tskr.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

class WidgetUpdateWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): androidx.work.ListenableWorker.Result {
        val refreshed = refreshTaskWidgets(applicationContext)
        if (!refreshed) return Result.retry()
        runCatching { enqueueMidnightRefresh(applicationContext) }
        return Result.success()
    }

    companion object {
        private const val MIDNIGHT_WORK_NAME = "TaskWidgetMidnightRefresh"

        internal fun midnightWorkName(now: ZonedDateTime): String =
            "${MIDNIGHT_WORK_NAME}_${now.toLocalDate().plusDays(1)}"

        internal fun delayUntilNextMidnightMs(now: ZonedDateTime): Long {
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusMinutes(1)
            return Duration.between(now, nextMidnight).toMillis().coerceAtLeast(60_000L)
        }

        fun enqueueMidnightRefresh(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
            val delayMs = delayUntilNextMidnightMs(now)
            val request = OneTimeWorkRequestBuilder<WidgetUpdateWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                midnightWorkName(now),
                ExistingWorkPolicy.KEEP,
                request
            )
        }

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
            enqueueMidnightRefresh(context)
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
