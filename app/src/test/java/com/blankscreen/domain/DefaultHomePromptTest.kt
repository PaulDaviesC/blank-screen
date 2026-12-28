package com.blankscreen.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultHomePromptTest {

    @Test
    fun firstLaunchOnQPromptsWhenRoleIsAvailableAndNotHeld() {
        assertTrue(
            DefaultHomePrompt.shouldPromptAutomatically(
                sdkInt = 29,
                hasPromptedDefaultHome = false,
                roleAvailable = true,
                roleHeld = false,
            ),
        )
    }

    @Test
    fun promptNeverRepeatsAfterItHasFired() {
        assertFalse(
            DefaultHomePrompt.shouldPromptAutomatically(
                sdkInt = 35,
                hasPromptedDefaultHome = true,
                roleAvailable = true,
                roleHeld = false,
            ),
        )
    }

    @Test
    fun skipsPromptWhenRoleAlreadyHeldOrUnavailable() {
        assertFalse(
            DefaultHomePrompt.shouldPromptAutomatically(
                sdkInt = 34,
                hasPromptedDefaultHome = false,
                roleAvailable = true,
                roleHeld = true,
            ),
        )
        assertFalse(
            DefaultHomePrompt.shouldPromptAutomatically(
                sdkInt = 34,
                hasPromptedDefaultHome = false,
                roleAvailable = false,
                roleHeld = false,
            ),
        )
    }

    @Test
    fun skipsRoleManagerPromptBelowAndroidQ() {
        assertFalse(
            DefaultHomePrompt.shouldPromptAutomatically(
                sdkInt = 28,
                hasPromptedDefaultHome = false,
                roleAvailable = true,
                roleHeld = false,
            ),
        )
        assertFalse(
            DefaultHomePrompt.shouldRequestRoleFromSettings(
                sdkInt = 26,
                roleAvailable = true,
                roleHeld = false,
            ),
        )
    }

    @Test
    fun recordsPromptWhenRoleAlreadyHeldAndFlagIsUnset() {
        assertTrue(
            DefaultHomePrompt.shouldRecordPromptWithoutShowing(
                sdkInt = 35,
                hasPromptedDefaultHome = false,
                roleAvailable = true,
                roleHeld = true,
            ),
        )
        assertTrue(
            DefaultHomePrompt.shouldRecordPromptWithoutShowing(
                sdkInt = 35,
                hasPromptedDefaultHome = false,
                roleAvailable = false,
                roleHeld = false,
            ),
        )
        assertFalse(
            DefaultHomePrompt.shouldRecordPromptWithoutShowing(
                sdkInt = 35,
                hasPromptedDefaultHome = true,
                roleAvailable = true,
                roleHeld = true,
            ),
        )
        assertFalse(
            DefaultHomePrompt.shouldRecordPromptWithoutShowing(
                sdkInt = 35,
                hasPromptedDefaultHome = false,
                roleAvailable = true,
                roleHeld = false,
            ),
        )
        assertFalse(
            DefaultHomePrompt.shouldRecordPromptWithoutShowing(
                sdkInt = 28,
                hasPromptedDefaultHome = false,
                roleAvailable = true,
                roleHeld = true,
            ),
        )
    }

    @Test
    fun settingsButtonMayRequestRoleAnyTimeUntilHeld() {
        assertTrue(
            DefaultHomePrompt.shouldRequestRoleFromSettings(
                sdkInt = 30,
                roleAvailable = true,
                roleHeld = false,
            ),
        )
        assertFalse(
            DefaultHomePrompt.shouldRequestRoleFromSettings(
                sdkInt = 30,
                roleAvailable = true,
                roleHeld = true,
            ),
        )
    }
}
