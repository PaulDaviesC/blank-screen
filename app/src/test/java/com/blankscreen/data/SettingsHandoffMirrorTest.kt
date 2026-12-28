package com.blankscreen.data

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import com.blankscreen.domain.ScheduleEngine
import com.blankscreen.handoff.HandoffCache
import com.blankscreen.handoff.MemoryHandoffStore
import java.io.File
import java.time.DayOfWeek
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsHandoffMirrorTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun fallbackWritesAreMirroredImmediately() = runBlocking {
        withMirroredRepository { repository, cache ->
            repository.setHasPromptedDefaultHome(true)
            repository.setFallbackLauncherComponent("com.android.launcher/.Launcher")
            val snapshot = cache.snapshot()
            assertTrue(snapshot.resolved)
            assertEquals("com.android.launcher/.Launcher", snapshot.fallbackLauncherComponent)
            assertEquals("com.android.launcher/.Launcher", snapshot.resolvedFallbackComponent)
            assertEquals(
                repository.settings.first().fallbackLauncherComponent,
                snapshot.fallbackLauncherComponent,
            )
        }
    }

    @Test
    fun clearingFallbackClearsTheMirror() = runBlocking {
        withMirroredRepository { repository, cache ->
            repository.setFallbackLauncherComponent("com.android.launcher/.Launcher")
            repository.setFallbackLauncherComponent(null)
            assertNull(cache.snapshot().fallbackLauncherComponent)
            assertNull(repository.settings.first().fallbackLauncherComponent)
        }
    }

    @Test
    fun sessionPauseAndScheduleEditsStayConsistentWithDataStore() = runBlocking {
        withMirroredRepository { repository, cache ->
            val schedule = ScheduleEngine.newSchedule(
                id = "work",
                daysOfWeek = setOf(DayOfWeek.MONDAY),
                startMinutes = 9 * 60,
                endMinutes = 18 * 60,
            )
            repository.updateSchedules { listOf(schedule) }
            repository.suppressFocusUntil(1_800_000_000_000L)
            assertEquals(1_800_000_000_000L, cache.snapshot().suppressedUntilEpochMillis)
            assertEquals(
                repository.settings.first().suppressedUntilEpochMillis,
                cache.snapshot().suppressedUntilEpochMillis,
            )

            repository.updateSchedules { current -> current.map { it.copy(enabled = false) } }
            val settings = repository.settings.first()
            assertNull(settings.suppressedUntilEpochMillis)
            assertNull(cache.snapshot().suppressedUntilEpochMillis)
            assertEquals(settings.schedules, cache.snapshot().schedules)
        }
    }

    @Test
    fun claimingDefaultHomePromptUpdatesTheMirror() = runBlocking {
        withMirroredRepository { repository, cache ->
            assertTrue(repository.claimDefaultHomePrompt())
            assertTrue(cache.snapshot().hasPromptedDefaultHome)
            assertTrue(repository.settings.first().hasPromptedDefaultHome)
        }
    }

    @Test
    fun manualFocusClearsSuppressionInBothStores() = runBlocking {
        withMirroredRepository { repository, cache ->
            repository.suppressFocusUntil(1_800_000_000_000L)
            repository.setManualFocusOverride(true)
            val settings = repository.settings.first()
            assertTrue(settings.manualFocusOverride)
            assertNull(settings.suppressedUntilEpochMillis)
            assertTrue(cache.snapshot().manualFocusOverride)
            assertNull(cache.snapshot().suppressedUntilEpochMillis)
        }
    }

    private suspend fun withMirroredRepository(
        block: suspend (SettingsRepository, HandoffCache) -> Unit,
    ) {
        val file = File(temporaryFolder.root, "settings-${System.nanoTime()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { file },
        )
        val cache = HandoffCache(MemoryHandoffStore())
        try {
            block(SettingsRepository(store, cache), cache)
        } finally {
            scope.cancel()
        }
    }
}
