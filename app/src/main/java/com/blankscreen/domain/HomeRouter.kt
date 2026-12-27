package com.blankscreen.domain

sealed class HomeRoute {
    data object ShowBlankScreen : HomeRoute()
    data class ForwardToLauncher(val componentName: String) : HomeRoute()
}

object HomeRouter {
    fun decide(
        isFocusMode: Boolean,
        isHomeIntent: Boolean,
        fallbackLauncher: String?,
        isFirstLaunchRolePromptPending: Boolean,
        selfPackage: String = "",
    ): HomeRoute {
        if (isFirstLaunchRolePromptPending) return HomeRoute.ShowBlankScreen
        if (isFocusMode) return HomeRoute.ShowBlankScreen
        if (!isHomeIntent) return HomeRoute.ShowBlankScreen
        val component = fallbackLauncher?.trim().orEmpty()
        if (component.isEmpty()) return HomeRoute.ShowBlankScreen
        val packageName = component.substringBefore('/', missingDelimiterValue = "")
        if (selfPackage.isNotEmpty() && packageName == selfPackage) {
            return HomeRoute.ShowBlankScreen
        }
        return HomeRoute.ForwardToLauncher(component)
    }
}
