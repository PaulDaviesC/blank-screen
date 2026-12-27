package com.blankscreen.domain

import com.blankscreen.data.AppEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFilterTest {

    private val apps = listOf(
        AppEntry("a/.A", "a", "Cafe Notes"),
        AppEntry("b/.B", "b", "Café"),
        AppEntry("c/.C", "c", "Camera"),
        AppEntry("d/.D", "d", "Phone"),
        AppEntry("e/.E", "e", "Messages"),
    )

    @Test
    fun matchingIsCaseInsensitive() {
        assertTrue(SearchFilter.matches("Camera", "cam"))
        assertTrue(SearchFilter.matches("Camera", "CAMERA"))
        assertFalse(SearchFilter.matches("Camera", "phone"))
    }

    @Test
    fun matchingIgnoresDiacritics() {
        assertTrue(SearchFilter.matches("Café", "cafe"))
        assertTrue(SearchFilter.matches("Cafe Notes", "café"))
        assertEquals(
            listOf("Cafe Notes", "Café"),
            SearchFilter.filterNormalMode(apps, "cafe").map { it.label },
        )
    }

    @Test
    fun queryIsTrimmedBeforeMatching() {
        assertTrue(SearchFilter.matches("Phone", "  pho  "))
        assertEquals(
            listOf("Phone"),
            SearchFilter.filterNormalMode(apps, "  phone ").map { it.label },
        )
    }

    @Test
    fun normalModeEmptyQueryReturnsFullList() {
        assertEquals(apps, SearchFilter.filterNormalMode(apps, "   "))
    }

    @Test
    fun focusModeHidesResultsUntilMinChars() {
        assertEquals(emptyList<AppEntry>(), SearchFilter.filterFocusMode(apps, "", 2))
        assertEquals(emptyList<AppEntry>(), SearchFilter.filterFocusMode(apps, "c", 2))
        assertEquals(emptyList<AppEntry>(), SearchFilter.filterFocusMode(apps, "  c  ", 2))
        assertEquals(
            listOf("Cafe Notes", "Café", "Camera"),
            SearchFilter.filterFocusMode(apps, "ca", 2).map { it.label },
        )
    }

    @Test
    fun focusModeMinCharsAreClamped() {
        assertEquals(
            listOf("Camera"),
            SearchFilter.filterFocusMode(apps, "cam", 0).map { it.label },
        )
        assertEquals(
            emptyList<AppEntry>(),
            SearchFilter.filterFocusMode(apps, "came", 9),
        )
        assertEquals(
            listOf("Camera"),
            SearchFilter.filterFocusMode(apps, "camer", 5).map { it.label },
        )
    }
}
