package com.brixavier.tskr.appfunctions

import androidx.appfunctions.AppFunctionData
import androidx.appfunctions.AppFunctionManager
import androidx.appfunctions.ExecuteAppFunctionRequest
import androidx.appfunctions.ExecuteAppFunctionResponse
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlatformProbeTest {
    @Test fun unsupportedTargetLeavesAppFunctionsUnavailable() {
        assumeTrue(expectedTarget == "unsupported")
        assertNull(AppFunctionManager.getInstance(ApplicationProvider.getApplicationContext()))
    }

    @Test fun sameAppCanExecuteOnlyTheFixedProbe() = runBlocking {
        assumeTrue(expectedTarget == "self")
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertEquals("com.brixavier.tskr.debug", context.packageName)
        assertEquals(context.applicationInfo.uid, android.os.Process.myUid())
        val manager = checkNotNull(AppFunctionManager.getInstance(context))
        val response = withTimeout(15_000) {
            manager.executeAppFunction(
                ExecuteAppFunctionRequest(
                    context.packageName,
                    PlatformProbeService.FUNCTION_ID_PING,
                    AppFunctionData.EMPTY,
                ),
            )
        } as ExecuteAppFunctionResponse.Success
        assertEquals(
            "tskr-appfunctions-ok",
            response.returnValue.getString(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE),
        )
    }

    private val expectedTarget: String?
        get() = InstrumentationRegistry.getArguments().getString("appFunctionsTarget")
}
