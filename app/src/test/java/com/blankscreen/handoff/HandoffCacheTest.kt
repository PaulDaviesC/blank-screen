package com.blankscreen.handoff

import com.blankscreen.data.LauncherSettings
import com.blankscreen.domain.ScheduleEngine
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HandoffCacheTest {

    @Test
    fun emptyStoreIsUnresolved() {
        val cache = HandoffCache(MemoryHandoffStore())
        val snapshot = cache.snapshot()
        assertFalse(snapshot.resolved)
        assertNull(snapshot.fallbackLauncherComponent)
    }

    @Test
    fun writeThenReadRoundTripsHandoffFields() {
        val store = MemoryHandoffStore()
        val cache = HandoffCache(store)
        val settings = LauncherSettings(
            schedules = listOf(weekdayHours()),
            manualFocusOverride = true,
            fallbackLauncherComponent = "com.android.launcher/.Launcher",
            suppressedUntilEpochMillis = 1_800_000_000_000L,
            hasPromptedDefaultHome = true,
        )
        cache.write(settings)

        val reloaded = HandoffCache(store).snapshot()
        assertTrue(reloaded.resolved)
        assertEquals(settings.schedules, reloaded.schedules)
        assertTrue(reloaded.manualFocusOverride)
        assertEquals("com.android.launcher/.Launcher", reloaded.fallbackLauncherComponent)
        assertEquals("com.android.launcher/.Launcher", reloaded.resolvedFallbackComponent)
        assertEquals(1_800_000_000_000L, reloaded.suppressedUntilEpochMillis)
        assertTrue(reloaded.hasPromptedDefaultHome)
        assertTrue(reloaded.fallbackAvailable)
    }

    @Test
    fun memorySnapshotStaysInSyncWithStoreWrites() {
        val store = MemoryHandoffStore()
        val cache = HandoffCache(store)
        cache.write(
            LauncherSettings(
                fallbackLauncherComponent = "com.android.launcher/.Launcher",
                hasPromptedDefaultHome = true,
            ),
        )
        cache.write(
            LauncherSettings(
                fallbackLauncherComponent = "com.other.launcher/.Home",
                hasPromptedDefaultHome = true,
                manualFocusOverride = true,
            ),
        )
        val snapshot = cache.snapshot()
        assertEquals("com.other.launcher/.Home", snapshot.fallbackLauncherComponent)
        assertEquals("com.other.launcher/.Home", snapshot.resolvedFallbackComponent)
        assertTrue(snapshot.manualFocusOverride)
        assertEquals(snapshot, HandoffSnapshotCodec.decode(store.load()))
    }

    @Test
    fun changingFallbackResetsAvailabilityAndResolvedComponent() {
        val cache = HandoffCache(MemoryHandoffStore())
        cache.write(
            LauncherSettings(
                fallbackLauncherComponent = "com.android.launcher/.Launcher",
                hasPromptedDefaultHome = true,
            ),
        )
        cache.markFallbackAvailability("com.android.launcher/.Launcher", available = false)
        assertFalse(cache.snapshot().fallbackAvailable)

        cache.write(
            LauncherSettings(
                fallbackLauncherComponent = "com.other.launcher/.Home",
                hasPromptedDefaultHome = true,
            ),
        )
        val snapshot = cache.snapshot()
        assertEquals("com.other.launcher/.Home", snapshot.fallbackLauncherComponent)
        assertEquals("com.other.launcher/.Home", snapshot.resolvedFallbackComponent)
        assertTrue(snapshot.fallbackAvailable)
    }

    @Test
    fun clearingFallbackRemovesResolvedTarget() {
        val cache = HandoffCache(MemoryHandoffStore())
        cache.write(
            LauncherSettings(
                fallbackLauncherComponent = "com.android.launcher/.Launcher",
                hasPromptedDefaultHome = true,
            ),
        )
        cache.write(LauncherSettings(hasPromptedDefaultHome = true))
        val snapshot = cache.snapshot()
        assertNull(snapshot.fallbackLauncherComponent)
        assertNull(snapshot.resolvedFallbackComponent)
        assertTrue(snapshot.fallbackAvailable)
    }

    @Test
    fun sessionPauseAndResumeStayMirrored() {
        val cache = HandoffCache(MemoryHandoffStore())
        cache.write(
            LauncherSettings(
                schedules = listOf(weekdayHours()),
                fallbackLauncherComponent = "com.android.launcher/.Launcher",
                hasPromptedDefaultHome = true,
            ),
        )
        cache.write(
            LauncherSettings(
                schedules = listOf(weekdayHours()),
                fallbackLauncherComponent = "com.android.launcher/.Launcher",
                suppressedUntilEpochMillis = 1_800_000_000_000L,
                hasPromptedDefaultHome = true,
            ),
        )
        assertEquals(1_800_000_000_000L, cache.snapshot().suppressedUntilEpochMillis)

        cache.write(
            LauncherSettings(
                schedules = listOf(weekdayHours()),
                fallbackLauncherComponent = "com.android.launcher/.Launcher",
                hasPromptedDefaultHome = true,
            ),
        )
        assertNull(cache.snapshot().suppressedUntilEpochMillis)
    }

    @Test
    fun scheduleEditsReplaceCachedWindows() {
        val cache = HandoffCache(MemoryHandoffStore())
        cache.write(
            LauncherSettings(
                schedules = listOf(weekdayHours()),
                hasPromptedDefaultHome = true,
            ),
        )
        val updated = weekdayHours().copy(
            dayWindows = mapOf(DayOfWeek.MONDAY to com.blankscreen.data.TimeWindow(10 * 60, 12 * 60)),
        )
        cache.write(
            LauncherSettings(
                schedules = listOf(updated),
                hasPromptedDefaultHome = true,
            ),
        )
        assertEquals(listOf(updated), cache.snapshot().schedules)
    }

    @Test
    fun markingAvailabilityIgnoresStaleComponent() {
        val cache = HandoffCache(MemoryHandoffStore())
        cache.write(
            LauncherSettings(
                fallbackLauncherComponent = "com.other.launcher/.Home",
                hasPromptedDefaultHome = true,
            ),
        )
        cache.markFallbackAvailability("com.android.launcher/.Launcher", available = false)
        assertTrue(cache.snapshot().fallbackAvailable)
        cache.markFallbackAvailability("com.other.launcher/.Home", available = false)
        assertFalse(cache.snapshot().fallbackAvailable)
    }

    @Test
    fun codecRejectsUnresolvedOrCorruptPayloads() {
        assertNull(HandoffSnapshotCodec.decode(emptyMap()))
        assertNull(HandoffSnapshotCodec.decode(mapOf(HandoffSnapshotCodec.KEY_RESOLVED to "false")))
        val decoded = HandoffSnapshotCodec.decode(
            mapOf(
                HandoffSnapshotCodec.KEY_RESOLVED to "true",
                HandoffSnapshotCodec.KEY_SCHEDULES_JSON to "not-json",
                HandoffSnapshotCodec.KEY_FALLBACK to "com.android.launcher/.Launcher",
            ),
        )
        assertEquals(emptyList<com.blankscreen.data.FocusSchedule>(), decoded?.schedules)
        assertEquals("com.android.launcher/.Launcher", decoded?.resolvedFallbackComponent)
    }

    @Test
    fun snapshotSettingsPreserveFocusInputs() {
        val settings = LauncherSettings(
            schedules = listOf(weekdayHours()),
            manualFocusOverride = false,
            fallbackLauncherComponent = "com.android.launcher/.Launcher",
            suppressedUntilEpochMillis = 42L,
            hasPromptedDefaultHome = true,
        )
        val restored = HandoffSnapshot.fromSettings(settings).toLauncherSettings()
        assertEquals(settings.schedules, restored.schedules)
        assertEquals(settings.manualFocusOverride, restored.manualFocusOverride)
        assertEquals(settings.fallbackLauncherComponent, restored.fallbackLauncherComponent)
        assertEquals(settings.suppressedUntilEpochMillis, restored.suppressedUntilEpochMillis)
        assertEquals(settings.hasPromptedDefaultHome, restored.hasPromptedDefaultHome)
    }

    private fun weekdayHours() = ScheduleEngine.newSchedule(
        id = "work",
        name = "Working Hours",
        daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY),
        startMinutes = 9 * 60,
        endMinutes = 18 * 60,
    )
}
