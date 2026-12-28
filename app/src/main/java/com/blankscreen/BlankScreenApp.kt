package com.blankscreen

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import com.blankscreen.data.SettingsRepository
import com.blankscreen.handoff.HandoffCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BlankScreenApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        val cache = HandoffCache.get(this)
        cache.snapshot()
        val repository = SettingsRepository(this)
        scope.launch {
            repository.settings.collectLatest { settings ->
                cache.write(settings)
                validateFallback(cache, settings.fallbackLauncherComponent)
            }
        }
    }

    private suspend fun validateFallback(cache: HandoffCache, fallback: String?) {
        val component = fallback?.trim().orEmpty()
        if (component.isEmpty()) return
        val available = withContext(Dispatchers.IO) { isTargetAvailable(component) }
        cache.markFallbackAvailability(component, available)
    }

    private fun isTargetAvailable(componentName: String): Boolean {
        val component = ComponentName.unflattenFromString(componentName) ?: return false
        val homeIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setComponent(component)
        return try {
            packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY) != null
        } catch (_: Exception) {
            true
        }
    }
}
