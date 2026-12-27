package com.blankscreen.domain

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo

data class HomeLauncherCandidate(
    val componentName: String,
    val packageName: String,
    val className: String,
    val label: String,
)

object FallbackLauncherResolver {
    fun eligible(
        candidates: List<HomeLauncherCandidate>,
        selfPackage: String,
    ): List<HomeLauncherCandidate> = candidates
        .filter { it.packageName != selfPackage }
        .filterNot { isFallbackHomeStub(it) }
        .distinctBy { it.componentName }
        .sortedBy { it.label.lowercase() }

    fun isFallbackHomeStub(candidate: HomeLauncherCandidate): Boolean {
        val className = candidate.className
        if (className.contains("FallbackHome", ignoreCase = true)) return true
        return candidate.packageName == "com.android.settings" &&
            className.contains("Fallback", ignoreCase = true)
    }

    fun query(context: Context): List<HomeLauncherCandidate> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = try {
            context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        } catch (_: Exception) {
            emptyList()
        }
        return eligible(resolved.map { it.toCandidate(context.packageManager) }, context.packageName)
    }

    private fun ResolveInfo.toCandidate(packageManager: PackageManager): HomeLauncherCandidate {
        val packageName = activityInfo.packageName
        val className = activityInfo.name
        return HomeLauncherCandidate(
            componentName = "$packageName/$className",
            packageName = packageName,
            className = className,
            label = loadLabel(packageManager)?.toString().orEmpty().ifBlank { packageName },
        )
    }
}
