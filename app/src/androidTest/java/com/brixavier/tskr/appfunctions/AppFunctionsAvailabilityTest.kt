package com.brixavier.tskr.appfunctions

import androidx.appfunctions.AppFunctionManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFunctionsAvailabilityTest {
    @Test fun unsupportedTargetLeavesAppFunctionsUnavailable() {
        assumeTrue(expectedTarget == "unsupported")
        assertNull(AppFunctionManager.getInstance(ApplicationProvider.getApplicationContext()))
    }

    private val expectedTarget: String?
        get() = InstrumentationRegistry.getArguments().getString("appFunctionsTarget")
}
