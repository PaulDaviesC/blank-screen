package com.blankscreen.focus

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.blankscreen.MainActivity
import com.blankscreen.R
import com.blankscreen.domain.FocusState
import com.blankscreen.ui.TimeFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

object FocusNotificationManager {
    const val CHANNEL_ID = "focus_mode_active"
    const val NOTIFICATION_ID = 41
    fun turnOffAction(packageName: String): String =
        "$packageName.action.TURN_OFF_FOCUS_SESSION"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Focus Mode",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows when Focus Mode is active"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun sync(
        context: Context,
        focus: FocusState,
        manualFocus: Boolean,
    ) {
        ensureChannel(context)
        if (!focus.isFocusMode || !canPost(context)) {
            cancel(context)
            return
        }
        val content = when {
            manualFocus -> "Manual Focus Mode"
            focus.sessionEnd != null -> {
                val end = ZonedDateTime.ofInstant(focus.sessionEnd, ZoneId.systemDefault())
                "Active until ${TimeFormat.clock(end, TimeFormat.is24Hour(context), Locale.getDefault())}"
            }
            else -> "Manual Focus Mode"
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val turnOff = PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, FocusNotificationActionReceiver::class.java)
                .setAction(turnOffAction(context.packageName)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_focus)
            .setContentTitle("Focus Mode active")
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(open)
            .addAction(0, "Turn off for this session", turnOff)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
        if (!manualFocus && focus.sessionEnd != null) {
            val timeout = (focus.sessionEnd.toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(1L)
            builder.setTimeoutAfter(timeout)
        }
        val notification = builder.build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            cancel(context)
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun formatPausedUntil(untilEpochMillis: Long, context: Context): String {
        val end = ZonedDateTime.ofInstant(Instant.ofEpochMilli(untilEpochMillis), ZoneId.systemDefault())
        return TimeFormat.clock(end, TimeFormat.is24Hour(context), Locale.getDefault())
    }
}
