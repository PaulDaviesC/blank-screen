package com.blankscreen

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import android.Manifest
import android.app.ActivityOptions
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import com.blankscreen.data.LauncherSettings
import com.blankscreen.data.SettingsRepository
import com.blankscreen.domain.DefaultHomePrompt
import com.blankscreen.domain.FallbackLauncherResolver
import com.blankscreen.domain.FastHandoff
import com.blankscreen.domain.FastHandoffDecision
import com.blankscreen.domain.HomeRoute
import com.blankscreen.domain.HomeRouter
import com.blankscreen.domain.LauncherUiPolicy
import com.blankscreen.domain.ScheduleEngine
import com.blankscreen.domain.ShortcutIntents
import com.blankscreen.domain.SystemZoneClock
import com.blankscreen.focus.FocusNotificationManager
import com.blankscreen.handoff.HandoffCache
import com.blankscreen.ui.BlankScreenRoot
import com.blankscreen.ui.LauncherScreen
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.theme.BlankBlack
import com.blankscreen.ui.theme.BlankScreenTheme
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val settingsRepository by lazy { SettingsRepository(this) }
    private val handoffCache by lazy { HandoffCache.get(this) }
    private val clock = SystemZoneClock()

    private lateinit var homeRoleLauncher: ActivityResultLauncher<Intent>
    private lateinit var notificationPermissionLauncher: ActivityResultLauncher<String>
    private var showLauncherUi by mutableStateOf(true)
    private var routingJob: Job? = null
    private var pendingFirstLaunchPrompt = false
    private var openedAsHome = false
    private var restoredFromConfig = false
    private var cachedSettings: LauncherSettings? = null
    private var lastFocusMode: Boolean? = null
    private var manualRoleRequest = false
    private var manualNotificationRequest = false
    private var notificationPromptInFlight = false
    private var handedOff = false
    private var uiInitialized = false
    private var fastPathResolvedStay = false

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.onTimeTick()
        }
    }

    private var timeReceiverRegistered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerLaunchers()
        restoredFromConfig = savedInstanceState != null
        openedAsHome = savedInstanceState?.getBoolean(STATE_OPENED_AS_HOME)
            ?: intent.hasCategory(Intent.CATEGORY_HOME)
        if (!restoredFromConfig && tryFastHandoff(intent)) {
            return
        }
        initializeLauncherUi()
        if (fastPathResolvedStay) {
            showLauncherUi = true
        }
        if (!restoredFromConfig && !fastPathResolvedStay) {
            handleLaunch(intent, promptIfNeeded = true)
        } else if (!restoredFromConfig && fastPathResolvedStay) {
            pendingFirstLaunchPrompt = false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_OPENED_AS_HOME, openedAsHome)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handedOff = false
        openedAsHome = intent.hasCategory(Intent.CATEGORY_HOME)
        if (uiInitialized) {
            viewModel.resetToHome()
        }
        if (tryFastHandoff(intent)) {
            return
        }
        if (!uiInitialized) {
            initializeLauncherUi()
        }
        if (fastPathResolvedStay) {
            showLauncherUi = true
            return
        }
        if (openedAsHome && fallbackConfigured()) {
            showLauncherUi = false
        }
        handleLaunch(intent, promptIfNeeded = false)
    }

    override fun onResume() {
        super.onResume()
        if (handedOff || isFinishing) return
        if (!uiInitialized) return
        registerTimeReceiver()
        viewModel.onResume()
        viewModel.refreshShortcuts()
        syncFocusNotification()
        if (viewModel.uiState.value.isReady &&
            openedAsHome &&
            viewModel.uiState.value.screen == LauncherScreen.Home &&
            !viewModel.uiState.value.isFocusMode
        ) {
            if (!tryFastHandoff(intent) && !fastPathResolvedStay) {
                handleLaunch(intent, promptIfNeeded = false)
            }
        }
    }

    override fun onPause() {
        unregisterTimeReceiver()
        super.onPause()
    }

    override fun onStop() {
        if (!isChangingConfigurations && uiInitialized) {
            viewModel.clearSearchAndHideIme()
        }
        super.onStop()
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return
        if (notificationPromptInFlight) return
        notificationPromptInFlight = true
        manualNotificationRequest = true
        viewModel.markNotificationsPrompted()
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun requestDefaultLauncher() {
        lifecycleScope.launch {
            try {
                settingsRepository.setHasPromptedDefaultHome(true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                // Continue; the system screen can still open.
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = getSystemService(RoleManager::class.java)
                if (roleManager != null &&
                    DefaultHomePrompt.shouldRequestRoleFromSettings(
                        sdkInt = Build.VERSION.SDK_INT,
                        roleAvailable = roleManager.isRoleAvailable(RoleManager.ROLE_HOME),
                        roleHeld = roleManager.isRoleHeld(RoleManager.ROLE_HOME),
                    )
                ) {
                    try {
                        manualRoleRequest = true
                        homeRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
                        return@launch
                    } catch (_: ActivityNotFoundException) {
                        manualRoleRequest = false
                    }
                }
            }
            openHomeSettingsOrReport()
        }
    }

    private fun registerLaunchers() {
        homeRoleLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) {
            viewModel.refreshShortcuts()
            if (manualRoleRequest && !ShortcutIntents.isDefaultHome(this)) {
                openHomeSettingsOrReport()
            }
            manualRoleRequest = false
        }
        notificationPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            notificationPromptInFlight = false
            viewModel.markNotificationsPrompted()
            if (manualNotificationRequest && !granted) {
                openNotificationSettingsOrReport()
            }
            manualNotificationRequest = false
            syncFocusNotification()
        }
    }

    private fun initializeLauncherUi() {
        if (uiInitialized) return
        val black = BlankBlack.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(black),
            navigationBarStyle = SystemBarStyle.dark(black),
        )
        showLauncherUi = LauncherUiPolicy.shouldShowLauncherUi(
            restoredFromConfig = restoredFromConfig,
            fastPathResolvedStay = fastPathResolvedStay,
            openedAsHome = openedAsHome,
            fallbackConfigured = fallbackConfigured(),
        )
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            BlankScreenTheme {
                if (showLauncherUi) {
                    BlankScreenRoot(
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }
        }
        lifecycleScope.launch {
            settingsRepository.settings.collect { cachedSettings = it }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    if (!state.isReady) return@collect
                    syncFocusNotification()
                    maybeRequestNotificationPermission(state.isFocusMode, state.settings.hasPromptedNotifications)
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    if (!state.isReady) return@collect
                    val previous = lastFocusMode
                    lastFocusMode = state.isFocusMode
                    if (previous == true &&
                        !state.isFocusMode &&
                        openedAsHome &&
                        state.screen == LauncherScreen.Home
                    ) {
                        if (!tryFastHandoff(intent) && !fastPathResolvedStay) {
                            handleLaunch(intent, promptIfNeeded = false)
                        }
                    }
                }
            }
        }
        uiInitialized = true
    }

    private fun tryFastHandoff(intent: Intent): Boolean {
        val snapshot = handoffCache.snapshot()
        cachedSettings = snapshot.takeIf { it.resolved }?.toLauncherSettings() ?: cachedSettings
        return when (
            val decision = FastHandoff.decide(
                snapshot = snapshot,
                isHomeIntent = intent.hasCategory(Intent.CATEGORY_HOME),
                clock = clock,
                selfPackage = packageName,
                sdkInt = Build.VERSION.SDK_INT,
            )
        ) {
            FastHandoffDecision.UseSlowPath -> {
                fastPathResolvedStay = false
                false
            }
            FastHandoffDecision.ShowBlankScreen -> {
                fastPathResolvedStay = true
                showLauncherUi = true
                false
            }
            is FastHandoffDecision.ForwardToLauncher -> {
                fastPathResolvedStay = false
                if (launchFallback(decision.componentName)) {
                    handedOff = true
                    showLauncherUi = false
                    finish()
                    suppressCloseTransitionAfterFinish()
                    true
                } else {
                    handoffCache.markFallbackAvailability(decision.componentName, available = false)
                    false
                }
            }
        }
    }

    private fun fallbackConfigured(): Boolean {
        val snapshot = handoffCache.snapshot()
        if (snapshot.resolved) {
            return !FastHandoff.usableFallback(snapshot, packageName).isNullOrBlank()
        }
        return !cachedSettings?.fallbackLauncherComponent.isNullOrBlank()
    }

    private fun maybeRequestNotificationPermission(focusActive: Boolean, alreadyPrompted: Boolean) {
        if (!focusActive || alreadyPrompted || pendingFirstLaunchPrompt || notificationPromptInFlight) return
        if (Build.VERSION.SDK_INT < 33) return
        if (FocusNotificationManager.canPost(this)) {
            viewModel.markNotificationsPrompted()
            return
        }
        notificationPromptInFlight = true
        viewModel.markNotificationsPrompted()
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun openNotificationSettingsOrReport() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        if (!ShortcutIntents.startSafe(this, intent)) {
            viewModel.reportStatus("Could not open notification settings")
        }
    }

    private fun syncFocusNotification() {
        val state = viewModel.uiState.value
        if (!state.isReady) return
        val focus = ScheduleEngine.evaluate(
            schedules = state.settings.schedules,
            manualFocusOverride = state.settings.manualFocusOverride,
            clock = clock,
            suppressedUntilEpochMillis = state.settings.suppressedUntilEpochMillis,
        )
        FocusNotificationManager.sync(this, focus, state.settings.manualFocusOverride)
    }

    private fun handleLaunch(intent: Intent, promptIfNeeded: Boolean) {
        if (promptIfNeeded) pendingFirstLaunchPrompt = true
        routingJob?.cancel()
        val job = lifecycleScope.launch {
            val settings = try {
                settingsRepository.settings.first()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                LauncherSettings()
            }
            cachedSettings = settings
            handoffCache.write(settings)
            val promptPending = pendingFirstLaunchPrompt && maybePromptDefaultHome(settings)
            if (promptPending) pendingFirstLaunchPrompt = false
            if (routingJob !== coroutineContext[Job]) return@launch
            val focus = ScheduleEngine.evaluate(
                schedules = settings.schedules,
                manualFocusOverride = settings.manualFocusOverride,
                clock = clock,
                suppressedUntilEpochMillis = settings.suppressedUntilEpochMillis,
            )
            val fallback = validatedFallback(settings.fallbackLauncherComponent)
            if (fallback != null) {
                handoffCache.markFallbackAvailability(fallback, available = true)
            } else if (!settings.fallbackLauncherComponent.isNullOrBlank()) {
                handoffCache.markFallbackAvailability(
                    settings.fallbackLauncherComponent,
                    available = false,
                )
            }
            val decision = HomeRouter.decide(
                isFocusMode = focus.isFocusMode,
                isHomeIntent = intent.hasCategory(Intent.CATEGORY_HOME),
                fallbackLauncher = fallback,
                isFirstLaunchRolePromptPending = promptPending,
                selfPackage = packageName,
            )
            if (routingJob !== coroutineContext[Job]) return@launch
            when (decision) {
                HomeRoute.ShowBlankScreen -> showLauncherUi = true
                is HomeRoute.ForwardToLauncher -> {
                    if (launchFallback(decision.componentName)) {
                        handedOff = true
                        finish()
                        suppressCloseTransitionAfterFinish()
                    } else {
                        showLauncherUi = true
                    }
                }
            }
        }
        routingJob = job
    }

    private suspend fun maybePromptDefaultHome(settings: LauncherSettings): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val roleManager = getSystemService(RoleManager::class.java) ?: return false
        val roleAvailable = roleManager.isRoleAvailable(RoleManager.ROLE_HOME)
        val roleHeld = roleManager.isRoleHeld(RoleManager.ROLE_HOME)
        if (
            DefaultHomePrompt.shouldRecordPromptWithoutShowing(
                sdkInt = Build.VERSION.SDK_INT,
                hasPromptedDefaultHome = settings.hasPromptedDefaultHome,
                roleAvailable = roleAvailable,
                roleHeld = roleHeld,
            )
        ) {
            settingsRepository.setHasPromptedDefaultHome(true)
            return false
        }
        val shouldPrompt = DefaultHomePrompt.shouldPromptAutomatically(
            sdkInt = Build.VERSION.SDK_INT,
            hasPromptedDefaultHome = settings.hasPromptedDefaultHome,
            roleAvailable = roleAvailable,
            roleHeld = roleHeld,
        )
        if (!shouldPrompt) return false
        return try {
            lifecycle.withResumed { }
            val claimed = settingsRepository.claimDefaultHomePrompt()
            if (!claimed) return false
            try {
                homeRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
            } catch (_: ActivityNotFoundException) {
                // Keep the one-shot flag so a missing handler cannot loop the prompt.
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            false
        }
    }

    private fun validatedFallback(componentName: String?): String? {
        val component = componentName?.trim().orEmpty()
        if (component.isEmpty()) return null
        val packageName = component.substringBefore('/', missingDelimiterValue = "")
        if (packageName == this.packageName) return null
        val eligible = FallbackLauncherResolver.query(this)
        return if (eligible.any { it.componentName == component }) component else null
    }

    private fun launchFallback(componentName: String): Boolean {
        val component = ComponentName.unflattenFromString(componentName) ?: return false
        if (component.packageName == packageName) return false
        val launch = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setComponent(component)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
        return try {
            val options = ActivityOptions.makeCustomAnimation(this, 0, 0)
            startActivity(launch, options.toBundle())
            suppressHandoffTransitions()
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun suppressHandoffTransitions() {
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun suppressCloseTransitionAfterFinish() {
        if (Build.VERSION.SDK_INT >= 34) return
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun openHomeSettingsOrReport() {
        if (!ShortcutIntents.startSafe(this, ShortcutIntents.homeSettingsIntent())) {
            viewModel.reportStatus("Could not open Home settings")
        }
    }

    private fun registerTimeReceiver() {
        if (timeReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(timeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(timeReceiver, filter)
        }
        timeReceiverRegistered = true
    }

    private fun unregisterTimeReceiver() {
        if (!timeReceiverRegistered) return
        unregisterReceiver(timeReceiver)
        timeReceiverRegistered = false
    }

    companion object {
        private const val STATE_OPENED_AS_HOME = "opened_as_home"
    }
}
