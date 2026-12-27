package com.brixavier.tskr.update

import android.app.Activity
import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import com.google.android.play.core.install.model.AppUpdateType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayInAppUpdateManagerHostTest {

    private class RefusingStartAppUpdateManager(
        private val delegate: FakeAppUpdateManager,
        var refuseStart: Boolean = false,
        var failComplete: Boolean = false
    ) : AppUpdateManager by delegate {
        var infoRequests = 0

        override fun getAppUpdateInfo(): Task<AppUpdateInfo> {
            infoRequests++
            return delegate.appUpdateInfo
        }

        override fun startUpdateFlowForResult(
            appUpdateInfo: AppUpdateInfo,
            activityResultLauncher: ActivityResultLauncher<IntentSenderRequest>,
            options: AppUpdateOptions
        ): Boolean {
            if (refuseStart) return false
            return delegate.startUpdateFlowForResult(appUpdateInfo, activityResultLauncher, options)
        }

        override fun completeUpdate(): Task<Void> {
            if (failComplete) {
                return Tasks.forException(RuntimeException("Simulated install failure"))
            }
            return delegate.completeUpdate()
        }
    }

    private fun noOpLauncher(): ActivityResultLauncher<IntentSenderRequest> =
        object : ActivityResultLauncher<IntentSenderRequest>() {
            override fun launch(input: IntentSenderRequest, options: ActivityOptionsCompat?) = Unit
            override fun unregister() = Unit
            override fun getContract() = androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()
        }

    @Test
    fun refusedStartUpdateFlow_refreshesAppUpdateInfoInsteadOfLeavingStaleButton() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fake = FakeAppUpdateManager(context).apply {
            setUpdateAvailable(99, AppUpdateType.FLEXIBLE)
        }
        val wrapper = RefusingStartAppUpdateManager(fake, refuseStart = true)
        val manager = PlayInAppUpdateManager(context, wrapper)

        manager.checkForUpdate()
        Robolectric.flushForegroundThreadScheduler()
        assertEquals(InAppUpdateStatus.UpdateAvailable, manager.updateStatus.value)
        val initialRequests = wrapper.infoRequests

        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        manager.startFlexibleUpdate(activity, noOpLauncher())
        Robolectric.flushForegroundThreadScheduler()

        assertTrue("Expected fresh appUpdateInfo request after refused start", wrapper.infoRequests > initialRequests)
        manager.unregisterListener()
    }

    @Test
    fun completeUpdateFailure_transitionsOutOfStaleDownloadedState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fake = FakeAppUpdateManager(context).apply {
            setUpdateAvailable(99, AppUpdateType.FLEXIBLE)
        }
        val wrapper = RefusingStartAppUpdateManager(fake, failComplete = true)
        val manager = PlayInAppUpdateManager(context, wrapper)

        manager.checkForUpdate()
        Robolectric.flushForegroundThreadScheduler()
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        manager.startFlexibleUpdate(activity, noOpLauncher())
        fake.userAcceptsUpdate()
        fake.downloadStarts()
        fake.downloadCompletes()
        Robolectric.flushForegroundThreadScheduler()
        assertEquals(InAppUpdateStatus.Downloaded, manager.updateStatus.value)

        manager.completeUpdate()
        Robolectric.flushForegroundThreadScheduler()

        assertTrue("Expected failure transition on completeUpdate error", manager.updateStatus.value is InAppUpdateStatus.Failed)
        manager.unregisterListener()
    }
}
