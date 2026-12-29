package com.blankscreen.domain

object DefaultHomePrompt {
    const val ROLE_HOME_SDK = 29

    fun shouldPromptAutomatically(
        sdkInt: Int,
        hasPromptedDefaultHome: Boolean,
        roleAvailable: Boolean,
        roleHeld: Boolean,
    ): Boolean {
        if (sdkInt < ROLE_HOME_SDK) return false
        if (hasPromptedDefaultHome) return false
        if (!roleAvailable) return false
        if (roleHeld) return false
        return true
    }

    fun shouldRequestRoleFromSettings(
        sdkInt: Int,
        roleAvailable: Boolean,
        roleHeld: Boolean,
    ): Boolean {
        if (sdkInt < ROLE_HOME_SDK) return false
        if (!roleAvailable) return false
        if (roleHeld) return false
        return true
    }

    fun shouldRecordPromptWithoutShowing(
        sdkInt: Int,
        hasPromptedDefaultHome: Boolean,
        roleAvailable: Boolean,
        roleHeld: Boolean,
    ): Boolean {
        if (sdkInt < ROLE_HOME_SDK) return false
        if (hasPromptedDefaultHome) return false
        return roleHeld || !roleAvailable
    }
}
