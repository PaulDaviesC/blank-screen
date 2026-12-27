package com.blankscreen.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserHandle
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppRepository(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val selfPackage = appContext.packageName

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _loadSucceeded = MutableStateFlow(false)
    val loadSucceeded: StateFlow<Boolean> = _loadSucceeded.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refresh()
        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refresh()
        override fun onPackagesAvailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean,
        ) = refresh()

        override fun onPackagesUnavailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean,
        ) = refresh()
    }

    fun start() {
        launcherApps.registerCallback(callback)
        refresh()
    }

    fun stop() {
        launcherApps.unregisterCallback(callback)
    }

    fun refresh() {
        scope.launch {
            val result = withContext(Dispatchers.IO) { loadApps() }
            if (result != null) {
                _apps.value = result
                _loadSucceeded.value = true
            }
            _loaded.value = true
        }
    }

    fun launch(componentName: String): Boolean {
        val component = ComponentName.unflattenFromString(componentName) ?: return false
        return try {
            launcherApps.startMainActivity(component, Process.myUserHandle(), null, null)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun loadApps(): List<AppEntry>? {
        val user = Process.myUserHandle()
        val activities = try {
            launcherApps.getActivityList(null, user)
        } catch (_: Exception) {
            return null
        }
        val collator = Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
        }
        return activities
            .asSequence()
            .filter { it.applicationInfo.packageName != selfPackage }
            .map { info ->
                AppEntry(
                    componentName = info.componentName.flattenToString(),
                    packageName = info.applicationInfo.packageName,
                    label = info.label?.toString().orEmpty().ifBlank { info.componentName.packageName },
                )
            }
            .sortedWith { a, b ->
                val byLabel = collator.compare(a.label, b.label)
                if (byLabel != 0) byLabel else a.componentName.compareTo(b.componentName)
            }
            .toList()
    }
}
