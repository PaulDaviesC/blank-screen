package com.blankscreen

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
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
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.blankscreen.data.SettingsRepository
import com.blankscreen.domain.DefaultHomePrompt
import com.blankscreen.ui.BlankScreenRoot
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.theme.BlankBlack
import com.blankscreen.ui.theme.BlankScreenTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val settingsRepository by lazy { SettingsRepository(this) }

    private lateinit var homeRoleLauncher: ActivityResultLauncher<Intent>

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
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            BlankScreenTheme {
                BlankScreenRoot(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }
        maybePromptDefaultHome()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.resetToHome()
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

    private fun maybePromptDefaultHome() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        lifecycleScope.launch {
            val settings = settingsRepository.settings.first()
            val roleManager = getSystemService(RoleManager::class.java) ?: return@launch
            val shouldPrompt = DefaultHomePrompt.shouldPromptAutomatically(
                sdkInt = Build.VERSION.SDK_INT,
                hasPromptedDefaultHome = settings.hasPromptedDefaultHome,
                roleAvailable = roleManager.isRoleAvailable(RoleManager.ROLE_HOME),
                roleHeld = roleManager.isRoleHeld(RoleManager.ROLE_HOME),
            )
            if (!shouldPrompt) return@launch
            settingsRepository.setHasPromptedDefaultHome(true)
            try {
                homeRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
            } catch (_: ActivityNotFoundException) {
                // Keep the one-shot flag so a missing handler cannot loop the prompt.
            }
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
