package com.blankscreen.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRouterTest {

    private val fallback = "com.android.launcher/.Launcher"

    @Test
    fun focusModeHomeIntentShowsBlankScreen() {
        val route = HomeRouter.decide(
            isFocusMode = true,
            isHomeIntent = true,
            fallbackLauncher = fallback,
            isFirstLaunchRolePromptPending = false,
        )
        assertEquals(HomeRoute.ShowBlankScreen, route)
    }

    @Test
    fun inactiveFocusHomeIntentWithSelectedFallbackForwards() {
        val route = HomeRouter.decide(
            isFocusMode = false,
            isHomeIntent = true,
            fallbackLauncher = fallback,
            isFirstLaunchRolePromptPending = false,
        )
        assertEquals(HomeRoute.ForwardToLauncher(fallback), route)
    }

    @Test
    fun launcherIntentNeverForwards() {
        val route = HomeRouter.decide(
            isFocusMode = false,
            isHomeIntent = false,
            fallbackLauncher = fallback,
            isFirstLaunchRolePromptPending = false,
        )
        assertEquals(HomeRoute.ShowBlankScreen, route)
    }

    @Test
    fun missingFallbackStaysInBlankScreen() {
        val route = HomeRouter.decide(
            isFocusMode = false,
            isHomeIntent = true,
            fallbackLauncher = null,
            isFirstLaunchRolePromptPending = false,
        )
        assertEquals(HomeRoute.ShowBlankScreen, route)
    }

    @Test
    fun blankFallbackStaysInBlankScreen() {
        val route = HomeRouter.decide(
            isFocusMode = false,
            isHomeIntent = true,
            fallbackLauncher = "   ",
            isFirstLaunchRolePromptPending = false,
        )
        assertEquals(HomeRoute.ShowBlankScreen, route)
    }

    @Test
    fun selfPackageFallbackNeverForwards() {
        val route = HomeRouter.decide(
            isFocusMode = false,
            isHomeIntent = true,
            fallbackLauncher = "com.blankscreen/.MainActivity",
            isFirstLaunchRolePromptPending = false,
            selfPackage = "com.blankscreen",
        )
        assertEquals(HomeRoute.ShowBlankScreen, route)
    }

    @Test
    fun firstLaunchRolePromptPendingShowsBlankScreen() {
        val route = HomeRouter.decide(
            isFocusMode = false,
            isHomeIntent = true,
            fallbackLauncher = fallback,
            isFirstLaunchRolePromptPending = true,
        )
        assertEquals(HomeRoute.ShowBlankScreen, route)
    }
}
