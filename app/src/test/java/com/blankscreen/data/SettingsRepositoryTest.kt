package com.blankscreen.data

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun concurrentFavoriteUpdatesAreAtomic() = runBlocking {
        withRepository { repository ->
            val jobs = (1..20).map { index ->
                async {
                    repository.updateFavorites { current -> current + "app/$index" }
                }
            }
            jobs.awaitAll()
            val favorites = repository.settings.first().favoriteComponents
            assertEquals(20, favorites.size)
            assertEquals((1..20).map { "app/$it" }.toSet(), favorites.toSet())
        }
    }

    @Test
    fun minSearchCharsAreClampedOnReadAndWrite() = runBlocking {
        withRepository { repository ->
            repository.setMinSearchCharsInFocus(99)
            assertEquals(5, repository.settings.first().minSearchCharsInFocus)

            repository.setMinSearchCharsInFocus(0)
            assertEquals(1, repository.settings.first().minSearchCharsInFocus)
        }
    }

    @Test
    fun storedOutOfRangeMinCharsAreClampedOnRead() = runBlocking {
        val file = temporaryFolder.newFile("clamp.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { file },
        )
        try {
            store.edit { it[SettingsRepository.MIN_SEARCH_CHARS] = 42 }
            val repository = SettingsRepository(store)
            assertEquals(5, repository.settings.first().minSearchCharsInFocus)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun corruptPreferencesFileFallsBackToDefaults() = runBlocking {
        val file = temporaryFolder.newFile("corrupt.preferences_pb")
        file.writeBytes(byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x7F, 0x11, 0x22))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { file },
        )
        try {
            val repository = SettingsRepository(store)
            val settings = repository.settings.first()
            assertEquals(emptyList<FocusSchedule>(), settings.schedules)
            assertEquals(emptyList<String>(), settings.favoriteComponents)
            assertEquals(LauncherSettings.DEFAULT_MIN_SEARCH_CHARS, settings.minSearchCharsInFocus)
            assertTrue(!settings.manualFocusOverride)
            assertTrue(!settings.hasPromptedDefaultHome)
            assertEquals(null, settings.fallbackLauncherComponent)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun fallbackLauncherDefaultsNullAndPersistsExplicitChoice() = runBlocking {
        withRepository { repository ->
            assertEquals(null, repository.settings.first().fallbackLauncherComponent)
            repository.setFallbackLauncherComponent("com.android.launcher/.Launcher")
            assertEquals(
                "com.android.launcher/.Launcher",
                repository.settings.first().fallbackLauncherComponent,
            )
            repository.setFallbackLauncherComponent(null)
            assertEquals(null, repository.settings.first().fallbackLauncherComponent)
        }
    }

    @Test
    fun hasPromptedDefaultHomeDefaultsFalseAndPersistsTrue() = runBlocking {
        withRepository { repository ->
            assertTrue(!repository.settings.first().hasPromptedDefaultHome)
            repository.setHasPromptedDefaultHome(true)
            assertTrue(repository.settings.first().hasPromptedDefaultHome)
        }
    }

    private suspend fun withRepository(block: suspend (SettingsRepository) -> Unit) {
        val file = File(temporaryFolder.root, "settings-${System.nanoTime()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { file },
        )
        try {
            block(SettingsRepository(store))
        } finally {
            scope.cancel()
        }
    }
}
