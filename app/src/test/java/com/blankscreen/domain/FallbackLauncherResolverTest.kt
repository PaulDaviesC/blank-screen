package com.blankscreen.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FallbackLauncherResolverTest {

    private val self = HomeLauncherCandidate(
        componentName = "com.blankscreen/.MainActivity",
        packageName = "com.blankscreen",
        className = "com.blankscreen.MainActivity",
        label = "Blank Screen",
    )
    private val stock = HomeLauncherCandidate(
        componentName = "com.android.launcher/.Launcher",
        packageName = "com.android.launcher",
        className = "com.android.launcher.Launcher",
        label = "System Launcher",
    )
    private val fallbackHome = HomeLauncherCandidate(
        componentName = "com.android.settings/.FallbackHome",
        packageName = "com.android.settings",
        className = "com.android.settings.FallbackHome",
        label = "Fallback Home",
    )
    private val other = HomeLauncherCandidate(
        componentName = "com.other.launcher/.Home",
        packageName = "com.other.launcher",
        className = "com.other.launcher.Home",
        label = "Other",
    )

    @Test
    fun discoveryExcludesSelfAndFallbackHomeStub() {
        val eligible = FallbackLauncherResolver.eligible(
            candidates = listOf(self, stock, fallbackHome, other),
            selfPackage = "com.blankscreen",
        )
        assertEquals(
            listOf("Other", "System Launcher"),
            eligible.map { it.label },
        )
        assertTrue(eligible.none { it.packageName == "com.blankscreen" })
        assertFalse(eligible.any { FallbackLauncherResolver.isFallbackHomeStub(it) })
    }
}
