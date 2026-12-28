package com.blankscreen.handoff

import android.content.Context
import com.blankscreen.data.LauncherSettings

class HandoffCache(
    private val store: HandoffStore,
) {
    @Volatile
    private var memory: HandoffSnapshot? = null

    fun snapshot(): HandoffSnapshot {
        memory?.let { return it }
        val decoded = HandoffSnapshotCodec.decode(store.load())
        val snapshot = decoded ?: HandoffSnapshot.UNRESOLVED
        memory = snapshot
        return snapshot
    }

    fun write(settings: LauncherSettings) {
        persist(HandoffSnapshot.fromSettings(settings, previous = snapshot().takeIf { it.resolved }))
    }

    fun markFallbackAvailability(componentName: String?, available: Boolean) {
        val current = snapshot()
        if (!current.resolved) return
        val fallback = current.fallbackLauncherComponent
        if (fallback.isNullOrBlank()) return
        if (componentName != null && componentName != fallback) return
        persist(
            current.copy(
                resolvedFallbackComponent = if (available) fallback else current.resolvedFallbackComponent,
                fallbackAvailable = available,
            ),
        )
    }

    fun clear() {
        memory = HandoffSnapshot.UNRESOLVED
        store.save(emptyMap())
    }

    private fun persist(snapshot: HandoffSnapshot) {
        memory = snapshot
        store.save(HandoffSnapshotCodec.encode(snapshot))
    }

    companion object {
        @Volatile
        private var instance: HandoffCache? = null

        fun get(context: Context): HandoffCache {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: HandoffCache(SharedPreferencesHandoffStore(context)).also { instance = it }
            }
        }

        fun resetForTests() {
            instance = null
        }
    }
}
