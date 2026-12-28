package com.blankscreen.domain

import com.blankscreen.data.FocusSchedule
import com.blankscreen.data.LauncherSettings
import com.blankscreen.data.TimeWindow
import com.blankscreen.handoff.HandoffSnapshot
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FastHandoffTest {

    private val zone: ZoneId = ZoneId.of("UTC")
    private val fallbackComponent = "com.android.launcher/.Launcher"
    private val selfPackage = "com.blankscreen"

    @Test
    fun unresolvedCacheUsesSlowPath() {
        val decision = decide(
            snapshot = HandoffSnapshot.UNRESOLVED,
            clock = clockAt(2026, 12, 28, 20, 0),
        )
        assertEquals(FastHandoffDecision.UseSlowPath, decision)
    }

    @Test
    fun firstLaunchPromptUsesSlowPathOnAndroid10Plus() {
        val decision = decide(
            snapshot = snapshot(hasPromptedDefaultHome = false),
            clock = clockAt(2026, 12, 28, 20, 0),
            sdkInt = 35,
        )
        assertEquals(FastHandoffDecision.UseSlowPath, decision)
    }

    @Test
    fun recordedDefaultHomePromptEnablesFastPathWhenRoleWasAlreadyHeld() {
        val decision = decide(
            snapshot = snapshot(hasPromptedDefaultHome = true),
            clock = clockAt(2026, 12, 28, 20, 0),
            sdkInt = 35,
        )
        assertEquals(FastHandoffDecision.ForwardToLauncher(fallbackComponent), decision)
        assertFalse(
            FastHandoff.needsDefaultHomePrompt(
                snapshot(hasPromptedDefaultHome = true),
                sdkInt = 35,
            ),
        )
    }

    @Test
    fun firstLaunchPromptIsSkippedBelowAndroid10() {
        val decision = decide(
            snapshot = snapshot(hasPromptedDefaultHome = false),
            clock = clockAt(2026, 12, 28, 20, 0),
            sdkInt = 28,
        )
        assertEquals(FastHandoffDecision.ForwardToLauncher(fallbackComponent), decision)
    }

    @Test
    fun inactiveFocusHomeIntentForwardsCachedLauncher() {
        val decision = decide(
            snapshot = snapshot(),
            clock = clockAt(2026, 12, 28, 20, 0),
        )
        assertEquals(FastHandoffDecision.ForwardToLauncher(fallbackComponent), decision)
    }

    @Test
    fun scheduledFocusKeepsBlankScreen() {
        val decision = decide(
            snapshot = snapshot(schedules = listOf(weekdayHours())),
            clock = clockAt(2026, 12, 28, 10, 0),
        )
        assertEquals(FastHandoffDecision.ShowBlankScreen, decision)
    }

    @Test
    fun scheduleStartBoundaryTurnsFocusOn() {
        val snapshot = snapshot(schedules = listOf(weekdayHours()))
        assertEquals(
            FastHandoffDecision.ForwardToLauncher(fallbackComponent),
            decide(snapshot, clockAt(2026, 12, 28, 8, 59)),
        )
        assertEquals(
            FastHandoffDecision.ShowBlankScreen,
            decide(snapshot, clockAt(2026, 12, 28, 9, 0)),
        )
    }

    @Test
    fun scheduleEndBoundaryTurnsFocusOff() {
        val snapshot = snapshot(schedules = listOf(weekdayHours()))
        assertEquals(
            FastHandoffDecision.ShowBlankScreen,
            decide(snapshot, clockAt(2026, 12, 28, 17, 59)),
        )
        assertEquals(
            FastHandoffDecision.ForwardToLauncher(fallbackComponent),
            decide(snapshot, clockAt(2026, 12, 28, 18, 0)),
        )
    }

    @Test
    fun overnightWindowUsesPreviousDayAfterMidnight() {
        val snapshot = snapshot(schedules = listOf(overnight()))
        assertEquals(
            FastHandoffDecision.ShowBlankScreen,
            decide(snapshot, clockAt(2026, 12, 29, 6, 30)),
        )
        assertEquals(
            FastHandoffDecision.ForwardToLauncher(fallbackComponent),
            decide(snapshot, clockAt(2026, 12, 29, 7, 0)),
        )
    }

    @Test
    fun sessionPauseForwardsUntilSuppressionExpires() {
        val pauseEnd = ZonedDateTime.of(LocalDateTime.of(2026, 12, 28, 14, 0), zone).toInstant()
        val snapshot = snapshot(
            schedules = listOf(weekdayHours()),
            suppressedUntilEpochMillis = pauseEnd.toEpochMilli(),
        )
        assertEquals(
            FastHandoffDecision.ForwardToLauncher(fallbackComponent),
            decide(snapshot, clockAt(2026, 12, 28, 13, 59)),
        )
        assertEquals(
            FastHandoffDecision.ShowBlankScreen,
            decide(snapshot, clockAt(2026, 12, 28, 14, 0)),
        )
    }

    @Test
    fun sessionPauseThatEndsWithTheScheduleDoesNotReenterFocus() {
        val sessionEnd = ZonedDateTime.of(LocalDateTime.of(2026, 12, 28, 18, 0), zone).toInstant()
        val snapshot = snapshot(
            schedules = listOf(weekdayHours()),
            suppressedUntilEpochMillis = sessionEnd.toEpochMilli(),
        )
        val justBefore = Clock.fixed(
            ZonedDateTime.of(LocalDateTime.of(2026, 12, 28, 17, 59, 59), zone).toInstant(),
            zone,
        )
        assertEquals(
            FastHandoffDecision.ForwardToLauncher(fallbackComponent),
            decide(snapshot, justBefore),
        )
        assertEquals(
            FastHandoffDecision.ForwardToLauncher(fallbackComponent),
            decide(snapshot, clockAt(2026, 12, 28, 18, 0)),
        )
    }

    @Test
    fun manualFocusOverrideKeepsBlankScreenEvenWhenPaused() {
        val end = ZonedDateTime.of(LocalDateTime.of(2026, 12, 28, 18, 0), zone).toInstant()
        val decision = decide(
            snapshot = snapshot(
                schedules = listOf(weekdayHours()),
                manualFocusOverride = true,
                suppressedUntilEpochMillis = end.toEpochMilli(),
            ),
            clock = clockAt(2026, 12, 28, 14, 0),
        )
        assertEquals(FastHandoffDecision.ShowBlankScreen, decision)
    }

    @Test
    fun launcherIntentNeverForwards() {
        val decision = decide(
            snapshot = snapshot(),
            isHomeIntent = false,
            clock = clockAt(2026, 12, 28, 20, 0),
        )
        assertEquals(FastHandoffDecision.ShowBlankScreen, decision)
    }

    @Test
    fun missingFallbackStaysInBlankScreen() {
        val decision = decide(
            snapshot = snapshot(fallback = null),
            clock = clockAt(2026, 12, 28, 20, 0),
        )
        assertEquals(FastHandoffDecision.ShowBlankScreen, decision)
    }

    @Test
    fun unavailableFallbackStaysInBlankScreen() {
        val decision = decide(
            snapshot = snapshot().copy(fallbackAvailable = false),
            clock = clockAt(2026, 12, 28, 20, 0),
        )
        assertEquals(FastHandoffDecision.ShowBlankScreen, decision)
    }

    @Test
    fun selfPackageFallbackNeverForwards() {
        val decision = decide(
            snapshot = snapshot(fallback = "com.blankscreen/.MainActivity"),
            clock = clockAt(2026, 12, 28, 20, 0),
        )
        assertEquals(FastHandoffDecision.ShowBlankScreen, decision)
    }

    @Test
    fun resolvedComponentIsPreferredOverConfiguredName() {
        val decision = decide(
            snapshot = snapshot().copy(
                resolvedFallbackComponent = "com.other.launcher/.Home",
            ),
            clock = clockAt(2026, 12, 28, 20, 0),
        )
        assertEquals(
            FastHandoffDecision.ForwardToLauncher("com.other.launcher/.Home"),
            decision,
        )
    }

    @Test
    fun decisionReevaluatesClockInsteadOfCachingFocusBoolean() {
        val snapshot = snapshot(schedules = listOf(weekdayHours()))
        val morning = decide(snapshot, clockAt(2026, 12, 28, 10, 0))
        val evening = decide(snapshot, clockAt(2026, 12, 28, 20, 0))
        assertEquals(FastHandoffDecision.ShowBlankScreen, morning)
        assertEquals(FastHandoffDecision.ForwardToLauncher(fallbackComponent), evening)
        assertTrue(snapshot.resolved)
    }

    private fun decide(
        snapshot: HandoffSnapshot?,
        clock: Clock,
        isHomeIntent: Boolean = true,
        sdkInt: Int = 35,
    ): FastHandoffDecision = FastHandoff.decide(
        snapshot = snapshot,
        isHomeIntent = isHomeIntent,
        clock = clock,
        selfPackage = selfPackage,
        sdkInt = sdkInt,
    )

    private fun snapshot(
        schedules: List<FocusSchedule> = emptyList(),
        manualFocusOverride: Boolean = false,
        suppressedUntilEpochMillis: Long? = null,
        fallback: String? = fallbackComponent,
        hasPromptedDefaultHome: Boolean = true,
    ): HandoffSnapshot = HandoffSnapshot.fromSettings(
        LauncherSettings(
            schedules = schedules,
            manualFocusOverride = manualFocusOverride,
            fallbackLauncherComponent = fallback,
            suppressedUntilEpochMillis = suppressedUntilEpochMillis,
            hasPromptedDefaultHome = hasPromptedDefaultHome,
        ),
    )

    private fun weekdayHours() = ScheduleEngine.newSchedule(
        id = "work",
        name = "Working Hours",
        daysOfWeek = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        ),
        startMinutes = 9 * 60,
        endMinutes = 18 * 60,
    )

    private fun overnight() = ScheduleEngine.newSchedule(
        id = "night",
        name = "Night",
        daysOfWeek = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        ),
        startMinutes = 22 * 60,
        endMinutes = 7 * 60,
    )

    private fun clockAt(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Clock {
        val instant = ZonedDateTime.of(LocalDateTime.of(year, month, day, hour, minute), zone).toInstant()
        return Clock.fixed(instant, zone)
    }
}
