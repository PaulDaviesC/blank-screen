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
        AppEntry("f/.F", "f", "नमस्ते"),
    )

    @Test
    fun matchingIsCaseInsensitive() {
        assertTrue(SearchFilter.matches("Camera", "cam"))
        assertTrue(SearchFilter.matches("Camera", "CAMERA"))
        assertFalse(SearchFilter.matches("Camera", "phone"))
    }

    @Test
    fun matchingIgnoresLatinDiacritics() {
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
    fun focusModeAlwaysRequiresTwoNormalizedCharacters() {
        assertEquals(emptyList<AppEntry>(), SearchFilter.filterFocusMode(apps, "c"))
        assertEquals(
            listOf("Cafe Notes", "Café", "Camera"),
            SearchFilter.filterFocusMode(apps, "ca").map { it.label },
        )
        assertEquals(
            listOf("Camera"),
            SearchFilter.filterFocusMode(apps, "cam", 1).map { it.label },
        )
        assertEquals(
            listOf("Camera"),
            SearchFilter.filterFocusMode(apps, "cam", 5).map { it.label },
        )
    }

    @Test
    fun combiningMarkOnlyQueriesDoNotRevealFocusResults() {
        val accents = "\u0301\u0300"
        assertEquals(0, SearchFilter.normalize(accents).count { it.isLetterOrDigit() })
        assertEquals(emptyList<AppEntry>(), SearchFilter.filterFocusMode(apps, accents, 2))
        assertEquals(emptyList<AppEntry>(), SearchFilter.filterFocusMode(apps, "  $accents  ", 1))
        assertFalse(SearchFilter.matches("Camera", accents))
    }

    @Test
    fun focusMinCharsApplyToNormalizedQuery() {
        assertEquals(
            listOf("Cafe Notes", "Café"),
            SearchFilter.filterFocusMode(apps, "café", 2).map { it.label },
        )
        assertEquals(
            emptyList<AppEntry>(),
            SearchFilter.filterFocusMode(apps, "c\u0301", 2),
        )
    }

    @Test
    fun devanagariVowelSignsArePreserved() {
        assertEquals("नमस्ते", SearchFilter.normalize("नमस्ते"))
        assertTrue(SearchFilter.matches("नमस्ते", "नमस्ते"))
        assertEquals(
            listOf("नमस्ते"),
            SearchFilter.filterFocusMode(apps, "नम", 2).map { it.label },
        )
    }
}
