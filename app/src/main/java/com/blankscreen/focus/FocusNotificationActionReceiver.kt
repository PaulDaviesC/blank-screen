package com.blankscreen.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.blankscreen.data.SettingsRepository
import com.blankscreen.domain.ScheduleEngine
import com.blankscreen.domain.SystemZoneClock
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FocusNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != FocusNotificationManager.ACTION_TURN_OFF) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = SettingsRepository(appContext)
                val settings = repository.settings.first()
                val now = ZonedDateTime.now(SystemZoneClock())
                val end = ScheduleEngine.currentSessionEnd(settings.schedules, now)
                repository.suppressFocusUntil(end?.toEpochMilli())
                FocusNotificationManager.cancel(appContext)
            } finally {
                pending.finish()
            }
        }
    }
}
