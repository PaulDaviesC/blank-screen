package com.blankscreen.domain

object LauncherUiPolicy {
    fun shouldShowLauncherUi(
        restoredFromConfig: Boolean,
        fastPathResolvedStay: Boolean,
        openedAsHome: Boolean,
        fallbackConfigured: Boolean,
    ): Boolean = restoredFromConfig ||
        fastPathResolvedStay ||
        !openedAsHome ||
        !fallbackConfigured
}
