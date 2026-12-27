package com.blankscreen.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserHandle
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PackageInstallState {
    Installed,
    Uninstalled,
    Unknown,
}

class AppRepository(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val selfPackage = appContext.packageName
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _loadSucceeded = MutableStateFlow(false)
    val loadSucceeded: StateFlow<Boolean> = _loadSucceeded.asStateFlow()

    private val _uninstalledPackages = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val uninstalledPackages: SharedFlow<String> = _uninstalledPackages.asSharedFlow()

    private var consumerStarted = false

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            if (user == Process.myUserHandle()) {
                _uninstalledPackages.tryEmit(packageName)
            }
            refresh()
        }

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
        ensureConsumer()
        refresh()
    }

    fun stop() {
        launcherApps.unregisterCallback(callback)
    }

    fun refresh() {
        ensureConsumer()
        refreshRequests.trySend(Unit)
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

    fun installState(packageName: String): PackageInstallState {
        return try {
            launcherApps.getApplicationInfo(packageName, 0, Process.myUserHandle())
            PackageInstallState.Installed
        } catch (_: PackageManager.NameNotFoundException) {
            PackageInstallState.Uninstalled
        } catch (_: Exception) {
            PackageInstallState.Unknown
        }
    }

    private fun ensureConsumer() {
        if (consumerStarted) return
        consumerStarted = true
        scope.launch {
            for (ignored in refreshRequests) {
                val result = withContext(Dispatchers.IO) { loadApps() }
                if (result != null) {
                    _apps.value = result
                    _loadSucceeded.value = true
                }
                _loaded.value = true
            }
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
        return AppCatalog.withoutSelf(
            activities.map { info ->
                AppEntry(
                    componentName = info.componentName.flattenToString(),
                    packageName = info.applicationInfo.packageName,
                    label = info.label?.toString().orEmpty().ifBlank { info.componentName.packageName },
                )
            },
            selfPackage,
        ).sortedWith { a, b ->
            val byLabel = collator.compare(a.label, b.label)
            if (byLabel != 0) byLabel else a.componentName.compareTo(b.componentName)
        }
    }
}
