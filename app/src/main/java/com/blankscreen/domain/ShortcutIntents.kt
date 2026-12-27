package com.blankscreen.domain

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.provider.Settings

object ShortcutIntents {
    fun phoneIntent(packageManager: PackageManager): Intent? {
        val intent = Intent(Intent.ACTION_DIAL)
        return if (intent.resolveActivity(packageManager) != null) intent else null
    }

    fun cameraAvailable(packageManager: PackageManager): Boolean {
        val still = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        if (still.resolveActivity(packageManager) != null) return true
        val capture = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        return capture.resolveActivity(packageManager) != null
    }

    fun homeSettingsIntent(): Intent = Intent(Settings.ACTION_HOME_SETTINGS)

    fun startPhone(context: Context): Boolean {
        val intent = phoneIntent(context.packageManager) ?: return false
        return startSafe(context, intent)
    }

    fun startCamera(context: Context): Boolean {
        val still = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        if (startSafe(context, still)) return true
        return startSafe(context, Intent(MediaStore.ACTION_IMAGE_CAPTURE))
    }

    fun startSafe(context: Context, intent: Intent): Boolean {
        return try {
            val launch = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
