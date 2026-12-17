package com.brixavier.tskr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionAndReleaseConfigTest {

    @Test
    fun testVersionName_isTwoTwoZero() {
        assertEquals("2.2.0", BuildConfig.VERSION_NAME)
    }

    @Test
    fun testVersionCode_isThirteenForRelease() {
        assertTrue(BuildConfig.VERSION_CODE >= 13)
        assertEquals(13, BuildConfig.VERSION_CODE)
    }

    @Test
    fun testApplicationId_isCorrect() {
        val expected = if (BuildConfig.DEBUG) "com.brixavier.tskr.debug" else "com.brixavier.tskr"
        assertEquals(expected, BuildConfig.APPLICATION_ID)
    }
}
