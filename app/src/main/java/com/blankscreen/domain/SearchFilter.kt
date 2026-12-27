package com.blankscreen.domain

import com.blankscreen.data.AppEntry
import com.blankscreen.data.LauncherSettings
import java.text.Normalizer

object SearchFilter {
    fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        return decomposed.replace("\\p{M}+".toRegex(), "").lowercase()
    }

    fun matches(label: String, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        return normalize(label).contains(normalize(trimmed))
    }

    fun filterNormalMode(apps: List<AppEntry>, query: String): List<AppEntry> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return apps
        return apps.filter { matches(it.label, trimmed) }
    }

    fun filterFocusMode(
        apps: List<AppEntry>,
        query: String,
        minSearchCharsInFocus: Int,
    ): List<AppEntry> {
        val minChars = LauncherSettings.clampMinSearchChars(minSearchCharsInFocus)
        val trimmed = query.trim()
        if (trimmed.length < minChars) return emptyList()
        return apps.filter { matches(it.label, trimmed) }
    }
}
