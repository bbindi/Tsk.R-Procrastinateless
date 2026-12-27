package com.brixavier.tskr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionAndReleaseConfigTest {

    @Test
    fun testVersionName_isThreeZeroZero() {
        assertEquals("3.0.0", BuildConfig.VERSION_NAME)
    }

    @Test
    fun testVersionCode_isSixteenForRelease() {
        assertTrue(BuildConfig.VERSION_CODE >= 16)
        assertEquals(16, BuildConfig.VERSION_CODE)
    }

    @Test
    fun testApplicationId_isCorrect() {
        val expected = if (BuildConfig.DEBUG) "com.brixavier.tskr.debug" else "com.brixavier.tskr"
        assertEquals(expected, BuildConfig.APPLICATION_ID)
    }
}
