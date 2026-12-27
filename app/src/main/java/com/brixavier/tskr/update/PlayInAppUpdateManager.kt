package com.brixavier.tskr.update

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure, testable state transition resolver for Google Play In-App Update checks.
 * Prioritizes [InstallStatus.DOWNLOADED] first so a completed background download
 * always surfaces the restart prompt even if an earlier availability banner was dismissed.
 */
internal fun resolveInAppUpdateStatus(
    currentStatus: InAppUpdateStatus,
    updateAvailability: Int,
    installStatus: Int,
    isFlexibleAllowed: Boolean,
    bytesDownloaded: Long = 0L,
    totalBytesToDownload: Long = 0L
): InAppUpdateStatus {
    if (installStatus == InstallStatus.DOWNLOADED) {
        return InAppUpdateStatus.Downloaded
    }
    if (installStatus == InstallStatus.DOWNLOADING) {
        return InAppUpdateStatus.Downloading(bytesDownloaded, totalBytesToDownload)
    }
    if (currentStatus is InAppUpdateStatus.Dismissed) {
        return currentStatus
    }
    return when (updateAvailability) {
        UpdateAvailability.UPDATE_AVAILABLE -> {
            if (isFlexibleAllowed) InAppUpdateStatus.UpdateAvailable else currentStatus
        }
        UpdateAvailability.UPDATE_NOT_AVAILABLE -> {
            if (currentStatus is InAppUpdateStatus.UpdateAvailable) InAppUpdateStatus.Idle else currentStatus
        }
        else -> currentStatus
    }
}

/**
 * Pure, testable handler for the [ActivityResultLauncher] result returned by Play's update dialog.
 */
internal fun resolveUpdateFlowResult(
    currentStatus: InAppUpdateStatus,
    resultCode: Int
): InAppUpdateStatus = when (resultCode) {
    Activity.RESULT_OK -> if (currentStatus is InAppUpdateStatus.UpdateAvailable) {
        InAppUpdateStatus.Idle
    } else {
        currentStatus
    }
    Activity.RESULT_CANCELED -> InAppUpdateStatus.Dismissed
    else -> InAppUpdateStatus.Failed(resultCode)
}

/**
 * Production implementation of [InAppUpdateManager] interacting with Google Play AppUpdateManager.
 */
class PlayInAppUpdateManager(
    context: Context,
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context.applicationContext)
) : InAppUpdateManager {

    companion object {
        private const val TAG = "InAppUpdateManager"
    }

    private val _updateStatus = MutableStateFlow<InAppUpdateStatus>(InAppUpdateStatus.Idle)
    override val updateStatus: StateFlow<InAppUpdateStatus> = _updateStatus.asStateFlow()

    private var cachedAppUpdateInfo: AppUpdateInfo? = null

    private val installStateUpdatedListener = InstallStateUpdatedListener { state: InstallState ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                val downloaded = state.bytesDownloaded()
                val total = state.totalBytesToDownload()
                Log.d(TAG, "Update downloading: $downloaded / $total bytes")
                _updateStatus.value = InAppUpdateStatus.Downloading(downloaded, total)
            }
            InstallStatus.DOWNLOADED -> {
                Log.d(TAG, "Update downloaded and ready to install.")
                _updateStatus.value = InAppUpdateStatus.Downloaded
            }
            InstallStatus.FAILED -> {
                Log.e(TAG, "Update failed with error code: ${state.installErrorCode()}")
                _updateStatus.value = InAppUpdateStatus.Failed(state.installErrorCode())
            }
            InstallStatus.CANCELED -> {
                Log.d(TAG, "Update canceled by user.")
                _updateStatus.value = InAppUpdateStatus.Canceled
            }
            InstallStatus.INSTALLED -> {
                Log.d(TAG, "Update installed.")
                _updateStatus.value = InAppUpdateStatus.Idle
                unregisterListener()
            }
            else -> {
                // Other statuses
            }
        }
    }

    init {
        try {
            appUpdateManager.registerListener(installStateUpdatedListener)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register InstallStateUpdatedListener", e)
        }
    }

    override fun checkForUpdate() {
        try {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { appUpdateInfo ->
                cachedAppUpdateInfo = appUpdateInfo
                val nextStatus = resolveInAppUpdateStatus(
                    currentStatus = _updateStatus.value,
                    updateAvailability = appUpdateInfo.updateAvailability(),
                    installStatus = appUpdateInfo.installStatus(),
                    isFlexibleAllowed = appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
                    bytesDownloaded = appUpdateInfo.bytesDownloaded(),
                    totalBytesToDownload = appUpdateInfo.totalBytesToDownload()
                )
                if (nextStatus != _updateStatus.value) {
                    Log.d(TAG, "Update status updated: ${_updateStatus.value} -> $nextStatus")
                    _updateStatus.value = nextStatus
                }
            }.addOnFailureListener { e ->
                Log.d(TAG, "Failed to check for app update (Play Store likely unavailable on device): ${e.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during checkForUpdate", e)
        }
    }

    override fun startFlexibleUpdate(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ) {
        val info = cachedAppUpdateInfo
        if (info == null) {
            Log.w(TAG, "Cannot start flexible update: cachedAppUpdateInfo is null; refreshing.")
            _updateStatus.value = InAppUpdateStatus.Idle
            checkForUpdate()
            return
        }

        // Play Core AppUpdateInfo objects are single-use once startUpdateFlowForResult is called.
        cachedAppUpdateInfo = null
        try {
            val started = appUpdateManager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
            )
            if (!started) {
                Log.w(TAG, "Play refused to start flexible update flow; refreshing update info.")
                _updateStatus.value = InAppUpdateStatus.Idle
                checkForUpdate()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting flexible update flow", e)
            _updateStatus.value = InAppUpdateStatus.Idle
            checkForUpdate()
        }
    }

    override fun onUpdateFlowResult(resultCode: Int) {
        val next = resolveUpdateFlowResult(_updateStatus.value, resultCode)
        Log.d(TAG, "In-app update flow result ($resultCode): ${_updateStatus.value} -> $next")
        _updateStatus.value = next
    }

    override fun completeUpdate() {
        try {
            appUpdateManager.completeUpdate().addOnFailureListener { e ->
                Log.e(TAG, "Play failed to complete update install", e)
                _updateStatus.value = InAppUpdateStatus.Failed(-1)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error completing update", e)
            _updateStatus.value = InAppUpdateStatus.Failed(-1)
        }
    }

    override fun dismissUpdatePrompt() {
        _updateStatus.value = InAppUpdateStatus.Dismissed
    }

    override fun unregisterListener() {
        try {
            appUpdateManager.unregisterListener(installStateUpdatedListener)
        } catch (e: Exception) {
            Log.e(TAG, "Error unregistering listener", e)
        }
    }
}
