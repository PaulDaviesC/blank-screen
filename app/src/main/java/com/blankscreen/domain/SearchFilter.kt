package com.blankscreen.domain

import com.blankscreen.data.AppEntry
import com.blankscreen.data.LauncherSettings
import java.text.Normalizer

object SearchFilter {
    fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        val out = StringBuilder(decomposed.length)
        var lastWasLatinLetter = false
        var index = 0
        while (index < decomposed.length) {
            val codePoint = decomposed.codePointAt(index)
            index += Character.charCount(codePoint)
            if (isCombiningDiacriticalMark(codePoint) && lastWasLatinLetter) {
                continue
            }
            out.appendCodePoint(codePoint)
            lastWasLatinLetter = isLatinLetter(codePoint)
        }
        return out.toString().lowercase()
    }

    fun matches(label: String, query: String): Boolean {
        val normalizedQuery = normalize(query.trim())
        if (normalizedQuery.isEmpty()) return false
        return normalize(label).contains(normalizedQuery)
    }

    fun filterNormalMode(apps: List<AppEntry>, query: String): List<AppEntry> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return apps
        val normalizedQuery = normalize(trimmed)
        if (normalizedQuery.isEmpty()) return emptyList()
        return apps.filter { matches(it.label, trimmed) }
    }

    fun filterFocusMode(
        apps: List<AppEntry>,
        query: String,
        minSearchCharsInFocus: Int = LauncherSettings.DEFAULT_MIN_SEARCH_CHARS,
    ): List<AppEntry> {
        val minChars = LauncherSettings.DEFAULT_MIN_SEARCH_CHARS
        val normalizedQuery = normalize(query.trim())
        val searchableLength = normalizedQuery.count { it.isLetterOrDigit() }
        if (normalizedQuery.isEmpty() || searchableLength < minChars) {
            return emptyList()
        }
        return apps.filter { matches(it.label, query) }
    }

    private fun isCombiningDiacriticalMark(codePoint: Int): Boolean =
        Character.UnicodeBlock.of(codePoint) == Character.UnicodeBlock.COMBINING_DIACRITICAL_MARKS

    private fun isLatinLetter(codePoint: Int): Boolean =
        Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.LATIN &&
            Character.isLetter(codePoint)
}
