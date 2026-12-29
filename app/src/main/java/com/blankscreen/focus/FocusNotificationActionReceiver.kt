package com.blankscreen.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.blankscreen.data.SettingsRepository
import com.blankscreen.domain.ScheduleEngine
import com.blankscreen.domain.SystemZoneClock
import java.io.IOException
import java.time.ZonedDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FocusNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != FocusNotificationManager.turnOffAction(context.packageName)) return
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
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                // Leave the notification visible if persistence failed.
            } finally {
                pending.finish()
            }
        }
    }
}
