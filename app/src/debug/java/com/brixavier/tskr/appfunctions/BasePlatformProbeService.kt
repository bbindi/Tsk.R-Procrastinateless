package com.brixavier.tskr.appfunctions

import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionAccessLevel
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import androidx.appfunctions.ExperimentalAppFunctionsApi
import androidx.appfunctions.metadata.AppFunctionMetadata

/** Verifies dispatch in the isolated development package. */
@RequiresApi(36)
@OptIn(ExperimentalAppFunctionsApi::class)
@AppFunctionServiceEntryPoint(
    serviceName = "PlatformProbeService",
    appFunctionXmlFileName = "platform_probe_service",
)
abstract class BasePlatformProbeService : AppFunctionService() {
    /** Returns a fixed status for development verification. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(
        level = AppFunctionMetadata.ACCESS_LEVEL_SELF,
        isCompatEnforcementEnabled = true,
    )
    fun ping(): String = "tskr-appfunctions-ok"
}
