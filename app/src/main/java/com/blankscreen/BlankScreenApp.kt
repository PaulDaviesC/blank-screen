package com.blankscreen

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import com.blankscreen.data.SettingsRepository
import com.blankscreen.handoff.HandoffCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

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

    private fun validateFallback(cache: HandoffCache, fallback: String?) {
        val component = fallback?.trim().orEmpty()
        if (component.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val available = isTargetAvailable(component)
            cache.markFallbackAvailability(component, available)
        }
    }

    private fun isTargetAvailable(componentName: String): Boolean {
        val component = ComponentName.unflattenFromString(componentName) ?: return false
        return try {
            packageManager.getActivityInfo(component, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            true
        }
    }
}
