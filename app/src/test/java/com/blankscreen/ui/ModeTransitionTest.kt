package com.blankscreen.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeTransitionTest {

    @Test
    fun firstEvaluationDoesNotNavigate() {
        assertNull(
            ModeTransition.onFocusModeChanged(
                previousFocusMode = null,
                currentFocusMode = true,
                screen = LauncherScreen.AppList,
                query = "cam",
            ),
        )
    }

    @Test
    fun enteringFocusWhileBrowsingReturnsHomeAndClearsSearch() {
        val result = ModeTransition.onFocusModeChanged(
            previousFocusMode = false,
            currentFocusMode = true,
            screen = LauncherScreen.AppList,
            query = "cam",
        )
        assertEquals(LauncherScreen.Home, result?.screen)
        assertTrue(result!!.clearQuery)
        assertTrue(result.hideIme)
    }

    @Test
    fun leavingFocusOnSearchScreenReturnsHome() {
        val result = ModeTransition.onFocusModeChanged(
            previousFocusMode = true,
            currentFocusMode = false,
            screen = LauncherScreen.FocusSearch,
            query = "ca",
        )
        assertEquals(LauncherScreen.Home, result?.screen)
        assertTrue(result!!.clearQuery)
    }

    @Test
    fun settingsAndEditorStayOpenAcrossModeChanges() {
        val settings = ModeTransition.onFocusModeChanged(
            previousFocusMode = false,
            currentFocusMode = true,
            screen = LauncherScreen.Settings,
            query = "",
        )
        assertEquals(LauncherScreen.Settings, settings?.screen)
        assertFalse(settings!!.clearQuery)

        val editor = ModeTransition.onFocusModeChanged(
            previousFocusMode = true,
            currentFocusMode = false,
            screen = LauncherScreen.ScheduleEditor,
            query = "",
        )
        assertEquals(LauncherScreen.ScheduleEditor, editor?.screen)
        assertFalse(editor!!.clearQuery)
    }

    @Test
    fun homeSearchQueryIsClearedWhenModeChanges() {
        val result = ModeTransition.onFocusModeChanged(
            previousFocusMode = true,
            currentFocusMode = false,
            screen = LauncherScreen.Home,
            query = "ph",
        )
        assertEquals(LauncherScreen.Home, result?.screen)
        assertTrue(result!!.clearQuery)
    }
}
