package com.blankscreen

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.blankscreen.data.SettingsRepository
import com.blankscreen.domain.DefaultHomePrompt
import com.blankscreen.domain.HomeRoute
import com.blankscreen.domain.HomeRouter
import com.blankscreen.domain.ScheduleEngine
import com.blankscreen.domain.SystemZoneClock
import com.blankscreen.ui.BlankScreenRoot
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.theme.BlankBlack
import com.blankscreen.ui.theme.BlankScreenTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val settingsRepository by lazy { SettingsRepository(this) }
    private val clock = SystemZoneClock()

    private lateinit var homeRoleLauncher: ActivityResultLauncher<Intent>
    private var showLauncherUi by mutableStateOf(true)

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.onTimeTick()
        }
    }

    private var timeReceiverRegistered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        homeRoleLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) {
            // The automatic prompt is one-shot; cancel or deny must not nag again.
        }
        val black = BlankBlack.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(black),
            navigationBarStyle = SystemBarStyle.dark(black),
        )
        showLauncherUi = !intent.hasCategory(Intent.CATEGORY_HOME)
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
        handleLaunch(intent, promptIfNeeded = true)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.resetToHome()
        handleLaunch(intent, promptIfNeeded = false)
    }

    override fun onResume() {
        super.onResume()
        registerTimeReceiver()
        viewModel.onResume()
    }

    override fun onPause() {
        unregisterTimeReceiver()
        super.onPause()
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            viewModel.clearSearchAndHideIme()
        }
        super.onStop()
    }

    private fun handleLaunch(intent: Intent, promptIfNeeded: Boolean) {
        lifecycleScope.launch {
            val settings = settingsRepository.settings.first()
            val promptPending = promptIfNeeded && maybePromptDefaultHome(settings.hasPromptedDefaultHome)
            val focus = ScheduleEngine.evaluate(
                schedules = settings.schedules,
                manualFocusOverride = settings.manualFocusOverride,
                clock = clock,
            )
            val decision = HomeRouter.decide(
                isFocusMode = focus.isFocusMode,
                isHomeIntent = intent.hasCategory(Intent.CATEGORY_HOME),
                fallbackLauncher = settings.fallbackLauncherComponent,
                isFirstLaunchRolePromptPending = promptPending,
            )
            when (decision) {
                HomeRoute.ShowBlankScreen -> showLauncherUi = true
                is HomeRoute.ForwardToLauncher -> {
                    if (launchFallback(decision.componentName)) {
                        finish()
                    } else {
                        showLauncherUi = true
                    }
                }
            }
        }
    }

    private suspend fun maybePromptDefaultHome(hasPromptedDefaultHome: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val roleManager = getSystemService(RoleManager::class.java) ?: return false
        val shouldPrompt = DefaultHomePrompt.shouldPromptAutomatically(
            sdkInt = Build.VERSION.SDK_INT,
            hasPromptedDefaultHome = hasPromptedDefaultHome,
            roleAvailable = roleManager.isRoleAvailable(RoleManager.ROLE_HOME),
            roleHeld = roleManager.isRoleHeld(RoleManager.ROLE_HOME),
        )
        if (!shouldPrompt) return false
        settingsRepository.setHasPromptedDefaultHome(true)
        try {
            homeRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } catch (_: ActivityNotFoundException) {
            // Keep the one-shot flag so a missing handler cannot loop the prompt.
        }
        return true
    }

    private fun launchFallback(componentName: String): Boolean {
        val component = ComponentName.unflattenFromString(componentName) ?: return false
        val launch = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setComponent(component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            startActivity(launch)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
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
}
