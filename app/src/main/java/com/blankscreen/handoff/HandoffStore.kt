package com.blankscreen.handoff

import android.content.Context
import android.content.SharedPreferences

interface HandoffStore {
    fun load(): Map<String, String>
    fun save(values: Map<String, String>)
}

class MemoryHandoffStore(
    initial: Map<String, String> = emptyMap(),
) : HandoffStore {
    private val lock = Any()
    private var values: Map<String, String> = initial.toMap()

    override fun load(): Map<String, String> = synchronized(lock) { values }

    override fun save(values: Map<String, String>) {
        synchronized(lock) {
            this.values = values.toMap()
        }
    }
}

class SharedPreferencesHandoffStore(
    context: Context,
) : HandoffStore {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): Map<String, String> {
        val stored = prefs.all
        if (stored.isEmpty()) return emptyMap()
        return stored.mapNotNull { (key, value) ->
            val encoded = when (value) {
                is String -> value
                is Boolean, is Long, is Int -> value.toString()
                else -> null
            } ?: return@mapNotNull null
            key to encoded
        }.toMap()
    }

    override fun save(values: Map<String, String>) {
        val editor = prefs.edit().clear()
        values.forEach { (key, value) -> editor.putString(key, value) }
        editor.apply()
    }

    companion object {
        const val PREFS_NAME = "blank_screen_handoff"
    }
}
