package com.blankscreen.domain

import com.blankscreen.handoff.HandoffSnapshot
import java.time.Clock

sealed class FastHandoffDecision {
    data object UseSlowPath : FastHandoffDecision()
    data object ShowBlankScreen : FastHandoffDecision()
    data class ForwardToLauncher(val componentName: String) : FastHandoffDecision()
}

object FastHandoff {
    fun decide(
        snapshot: HandoffSnapshot?,
        isHomeIntent: Boolean,
        clock: Clock,
        selfPackage: String,
        sdkInt: Int,
    ): FastHandoffDecision {
        if (snapshot == null || !snapshot.resolved) return FastHandoffDecision.UseSlowPath
        if (needsDefaultHomePrompt(snapshot, sdkInt)) return FastHandoffDecision.UseSlowPath

        val focus = ScheduleEngine.evaluate(
            schedules = snapshot.schedules,
            manualFocusOverride = snapshot.manualFocusOverride,
            clock = clock,
            suppressedUntilEpochMillis = snapshot.suppressedUntilEpochMillis,
        )
        val fallback = usableFallback(snapshot, selfPackage)
        return when (
            val route = HomeRouter.decide(
                isFocusMode = focus.isFocusMode,
                isHomeIntent = isHomeIntent,
                fallbackLauncher = fallback,
                isFirstLaunchRolePromptPending = false,
                selfPackage = selfPackage,
            )
        ) {
            HomeRoute.ShowBlankScreen -> FastHandoffDecision.ShowBlankScreen
            is HomeRoute.ForwardToLauncher -> FastHandoffDecision.ForwardToLauncher(route.componentName)
        }
    }

    fun needsDefaultHomePrompt(snapshot: HandoffSnapshot, sdkInt: Int): Boolean =
        sdkInt >= DefaultHomePrompt.ROLE_HOME_SDK && !snapshot.hasPromptedDefaultHome

    fun usableFallback(snapshot: HandoffSnapshot, selfPackage: String): String? {
        if (!snapshot.fallbackAvailable) return null
        val component = snapshot.resolvedFallbackComponent?.trim().orEmpty()
            .ifEmpty { snapshot.fallbackLauncherComponent?.trim().orEmpty() }
        if (component.isEmpty()) return null
        val packageName = component.substringBefore('/', missingDelimiterValue = "")
        if (selfPackage.isNotEmpty() && packageName == selfPackage) return null
        return component
    }
}
