package com.blankscreen.handoff

import android.content.Context
import com.blankscreen.data.LauncherSettings

class HandoffCache(
    private val store: HandoffStore,
) {
    private val lock = Any()

    @Volatile
    private var memory: HandoffSnapshot? = null

    fun snapshot(): HandoffSnapshot = synchronized(lock) { snapshotLocked() }

    fun write(settings: LauncherSettings) {
        synchronized(lock) {
            persistLocked(
                HandoffSnapshot.fromSettings(
                    settings,
                    previous = snapshotLocked().takeIf { it.resolved },
                ),
            )
        }
    }

    fun markFallbackAvailability(componentName: String?, available: Boolean) {
        synchronized(lock) {
            val current = snapshotLocked()
            if (!current.resolved) return
            val fallback = current.fallbackLauncherComponent
            val resolved = current.resolvedFallbackComponent
            if (fallback.isNullOrBlank() && resolved.isNullOrBlank()) return
            if (componentName != null &&
                componentName != fallback &&
                componentName != resolved
            ) {
                return
            }
            persistLocked(
                current.copy(
                    resolvedFallbackComponent = if (available) {
                        fallback ?: resolved
                    } else {
                        current.resolvedFallbackComponent
                    },
                    fallbackAvailable = available,
                ),
            )
        }
    }

    fun clear() {
        synchronized(lock) {
            memory = HandoffSnapshot.UNRESOLVED
            store.save(emptyMap())
        }
    }

    private fun snapshotLocked(): HandoffSnapshot {
        memory?.let { return it }
        val decoded = HandoffSnapshotCodec.decode(store.load())
        val snapshot = decoded ?: HandoffSnapshot.UNRESOLVED
        memory = snapshot
        return snapshot
    }

    private fun persistLocked(snapshot: HandoffSnapshot) {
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
