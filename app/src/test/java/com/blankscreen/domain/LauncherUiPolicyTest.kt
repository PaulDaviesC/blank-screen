package com.blankscreen.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherUiPolicyTest {

    @Test
    fun coldHomeHandoffHidesUiUntilRoutingFinishes() {
        assertFalse(
            LauncherUiPolicy.shouldShowLauncherUi(
                restoredFromConfig = false,
                fastPathResolvedStay = false,
                openedAsHome = true,
                fallbackConfigured = true,
            ),
        )
    }

    @Test
    fun focusStayKeepsLauncherUiVisibleWhenFallbackIsConfigured() {
        assertTrue(
            LauncherUiPolicy.shouldShowLauncherUi(
                restoredFromConfig = false,
                fastPathResolvedStay = true,
                openedAsHome = true,
                fallbackConfigured = true,
            ),
        )
    }

    @Test
    fun launcherIntentAndMissingFallbackStillShowUi() {
        assertTrue(
            LauncherUiPolicy.shouldShowLauncherUi(
                restoredFromConfig = false,
                fastPathResolvedStay = false,
                openedAsHome = false,
                fallbackConfigured = true,
            ),
        )
        assertTrue(
            LauncherUiPolicy.shouldShowLauncherUi(
                restoredFromConfig = false,
                fastPathResolvedStay = false,
                openedAsHome = true,
                fallbackConfigured = false,
            ),
        )
    }

    @Test
    fun configurationRestoreKeepsUiVisible() {
        assertTrue(
            LauncherUiPolicy.shouldShowLauncherUi(
                restoredFromConfig = true,
                fastPathResolvedStay = false,
                openedAsHome = true,
                fallbackConfigured = true,
            ),
        )
    }
}
