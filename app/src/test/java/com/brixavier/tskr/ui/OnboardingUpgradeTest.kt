package com.brixavier.tskr.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnboardingUpgradeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("onboarding-test", Context.MODE_PRIVATE)

    private fun route(preferences: SharedPreferences = prefs, replay: Boolean = false) =
        onboardingDestination(
            preferences.getBoolean("isFirstRun", true),
            hasSeenV3Introduction(preferences),
            replay
        )

    @Test
    fun freshInstallGoesFromWelcomeToV3Introduction() {
        assertEquals(OnboardingDestination.WELCOME, route())
        prefs.edit().putBoolean("isFirstRun", false).commit()
        assertEquals(OnboardingDestination.INTRODUCTION, route())
        assertFalse(hasSeenV3Introduction(prefs))
    }

    @Test
    fun returningV2UserKeepsWelcomeCompletionAndSeesV3() {
        prefs.edit().putBoolean("isFirstRun", false).putBoolean("v2_whats_new_seen", true).commit()
        assertEquals(OnboardingDestination.INTRODUCTION, route())
        assertFalse(prefs.getBoolean("isFirstRun", true))
        assertTrue(prefs.getBoolean("v2_whats_new_seen", false))
    }

    @Test
    fun skipPersistsAndPreventsAutomaticReplay() = verifyExit(V3IntroductionOutcome.SKIPPED)

    @Test
    fun completionPersistsAndPreventsAutomaticReplay() = verifyExit(V3IntroductionOutcome.COMPLETED)

    @Test
    fun explicitSettingsReplayStillOpensAndDismisses() {
        prefs.edit().putBoolean("isFirstRun", false).commit()
        assertTrue(saveV3Introduction(prefs, V3IntroductionOutcome.COMPLETED))
        assertEquals(OnboardingDestination.INTRODUCTION, route(replay = true))
        assertEquals(OnboardingDestination.HOME, route())
    }

    private fun verifyExit(outcome: V3IntroductionOutcome) {
        prefs.edit().putBoolean("isFirstRun", false).putBoolean("v2_whats_new_seen", true)
            .putString("theme_mode", "DARK").commit()
        assertTrue(saveV3Introduction(prefs, outcome))
        val reopened = context.getSharedPreferences("onboarding-test", Context.MODE_PRIVATE)
        assertEquals(outcome.name, reopened.getString("whats_new_v3_outcome", null))
        assertEquals(OnboardingDestination.HOME, route(reopened))
        assertFalse(reopened.getBoolean("isFirstRun", true))
        assertTrue(reopened.getBoolean("v2_whats_new_seen", false))
        assertEquals("DARK", reopened.getString("theme_mode", null))
    }
}
