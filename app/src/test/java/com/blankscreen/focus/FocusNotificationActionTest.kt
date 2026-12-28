package com.blankscreen.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class FocusNotificationActionTest {

    @Test
    fun turnOffActionIsScopedToTheInstalledPackage() {
        assertEquals(
            "com.blankscreen.action.TURN_OFF_FOCUS_SESSION",
            FocusNotificationManager.turnOffAction("com.blankscreen"),
        )
        assertEquals(
            "com.blankscreen.debug.action.TURN_OFF_FOCUS_SESSION",
            FocusNotificationManager.turnOffAction("com.blankscreen.debug"),
        )
        assertNotEquals(
            FocusNotificationManager.turnOffAction("com.blankscreen"),
            FocusNotificationManager.turnOffAction("com.blankscreen.debug"),
        )
    }
}
