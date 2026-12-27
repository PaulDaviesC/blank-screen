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

    fun cameraIntent(packageManager: PackageManager): Intent? {
        val still = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        if (still.resolveActivity(packageManager) != null) return still
        val capture = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        return if (capture.resolveActivity(packageManager) != null) capture else null
    }

    fun homeSettingsIntent(): Intent = Intent(Settings.ACTION_HOME_SETTINGS)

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
