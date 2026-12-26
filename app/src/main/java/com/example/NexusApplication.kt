package com.example

import android.app.Application
import com.example.core.DevenSystemEventBus
import com.example.data.DevenPersistenceManager

class NexusApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        val restored = DevenPersistenceManager.loadSystemEventsJson()
        if (restored.isNotBlank()) {
            DevenSystemEventBus.importFromJson(restored)
        }
        DevenSystemEventBus.attachPersistenceSink { json ->
            DevenPersistenceManager.saveSystemEventsJson(json)
        }
        com.example.core.UnifiedAgentRuntime.bootstrapDefaults()
        wireRuntimePersistence()
        com.example.viewmodel.MainUnifiedRuntimeBinder.attachAppContext(this)
    }

    /**
     * Exact production wiring connecting UnifiedAgentRuntime's snapshot persistence contract
     * to DevenPersistenceManager's durable async commit pipeline.
     */
    internal fun wireRuntimePersistence() {
        val persistedRuntimeVersion = DevenPersistenceManager.loadRuntimeSnapshotVersion()
        val restoredRuntime = DevenPersistenceManager.loadRuntimeSnapshotJson()
        if (restoredRuntime.isNotBlank()) {
            com.example.core.UnifiedAgentRuntime.importSnapshotJson(restoredRuntime)
        }
        com.example.core.UnifiedAgentRuntime.seedPersistedSnapshotVersion(persistedRuntimeVersion)
        com.example.core.UnifiedAgentRuntime.attachSnapshotPersistenceSink { version, json, onComplete ->
            onComplete(
                com.example.core.SnapshotPersistOutcome(
                    status = com.example.core.SnapshotPersistStatus.QUEUED
                )
            )
            DevenPersistenceManager.saveRuntimeSnapshotJsonWithAck(json, version) { ok, err ->
                if (ok) {
                    DevenPersistenceManager.saveLastSuccessfulSnapshotPersistAtMs(System.currentTimeMillis())
                }
                onComplete(
                    com.example.core.SnapshotPersistOutcome(
                        status = if (ok) {
                            com.example.core.SnapshotPersistStatus.PERSISTED
                        } else {
                            com.example.core.SnapshotPersistStatus.FAILED
                        },
                        errorMessage = err
                    )
                )
            }
        }
    }

    companion object {
        lateinit var instance: NexusApplication
            private set
    }
}
