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
        assertNull(
            HandoffSnapshotCodec.decode(
                mapOf(
                    HandoffSnapshotCodec.KEY_RESOLVED to "true",
                    HandoffSnapshotCodec.KEY_SCHEDULES_JSON to "not-json",
                    HandoffSnapshotCodec.KEY_FALLBACK to "com.android.launcher/.Launcher",
                ),
            ),
        )
    }

    @Test
    fun markingAvailabilityMatchesResolvedFallbackComponent() {
        val cache = HandoffCache(MemoryHandoffStore())
        cache.write(
            LauncherSettings(
                fallbackLauncherComponent = "com.android.launcher/.Launcher",
                hasPromptedDefaultHome = true,
            ),
        )
        cache.markFallbackAvailability("com.android.launcher/.Launcher", available = false)
        assertFalse(cache.snapshot().fallbackAvailable)
        cache.markFallbackAvailability(cache.snapshot().resolvedFallbackComponent, available = true)
        assertTrue(cache.snapshot().fallbackAvailable)
    }

    @Test
    fun concurrentWritesAndAvailabilityMarksKeepFocusState() {
        val cache = HandoffCache(MemoryHandoffStore())
        val fallback = "com.android.launcher/.Launcher"
        cache.write(
            LauncherSettings(
                schedules = listOf(weekdayHours()),
                fallbackLauncherComponent = fallback,
                hasPromptedDefaultHome = true,
            ),
        )
        val pause = 1_800_000_000_000L
        val writer = Thread {
            repeat(200) {
                cache.write(
                    LauncherSettings(
                        schedules = listOf(weekdayHours()),
                        fallbackLauncherComponent = fallback,
                        suppressedUntilEpochMillis = pause,
                        hasPromptedDefaultHome = true,
                    ),
                )
            }
        }
        val marker = Thread {
            repeat(200) { index ->
                cache.markFallbackAvailability(fallback, available = index % 2 == 0)
            }
        }
        writer.start()
        marker.start()
        writer.join()
        marker.join()
        val snapshot = cache.snapshot()
        assertTrue(snapshot.resolved)
        assertEquals(listOf(weekdayHours()), snapshot.schedules)
        assertEquals(fallback, snapshot.fallbackLauncherComponent)
        assertEquals(fallback, snapshot.resolvedFallbackComponent)
        assertEquals(pause, snapshot.suppressedUntilEpochMillis)
        assertTrue(snapshot.hasPromptedDefaultHome)
    }

    @Test
    fun corruptSchedulesJsonLeavesCacheUnresolved() {
        val store = MemoryHandoffStore(
            mapOf(
                HandoffSnapshotCodec.KEY_RESOLVED to "true",
                HandoffSnapshotCodec.KEY_SCHEDULES_JSON to "{bad",
                HandoffSnapshotCodec.KEY_FALLBACK to "com.android.launcher/.Launcher",
                HandoffSnapshotCodec.KEY_HAS_PROMPTED_DEFAULT_HOME to "true",
            ),
        )
        val snapshot = HandoffCache(store).snapshot()
        assertFalse(snapshot.resolved)
        assertNull(snapshot.fallbackLauncherComponent)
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
