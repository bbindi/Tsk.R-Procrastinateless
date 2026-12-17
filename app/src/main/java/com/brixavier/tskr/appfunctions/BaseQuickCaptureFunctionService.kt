package com.brixavier.tskr.appfunctions

import android.app.PendingIntent
import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionAccessLevel
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import androidx.appfunctions.ExperimentalAppFunctionsApi
import androidx.appfunctions.metadata.AppFunctionMetadata
import com.brixavier.tskr.bloc.validTaskTitle

@RequiresApi(36)
@OptIn(ExperimentalAppFunctionsApi::class)
@AppFunctionServiceEntryPoint(
    serviceName = "QuickCaptureFunctionService",
    appFunctionXmlFileName = "quick_capture_function",
)
abstract class BaseQuickCaptureFunctionService : AppFunctionService() {
    /**
     * Prepares an unscheduled Tsk.R task for review. The person must explicitly save it in Tsk.R.
     *
     * @param title Plain text for the new task title.
     * @return A one-use action that opens the unsaved draft. No task has been created.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(
        level = AppFunctionMetadata.ACCESS_LEVEL_ANDROID_TRUSTED,
        isCompatEnforcementEnabled = true,
    )
    fun prepareQuickCapture(title: String): PendingIntent {
        if (!validTaskTitle(title)) throw AppFunctionInvalidArgumentException("Enter a task title.")
        return QuickCaptureReviewActivity.prepare(this, title)
    }
}
