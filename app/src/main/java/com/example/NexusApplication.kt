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
        com.example.viewmodel.MainUnifiedRuntimeBinder.attachAppContext(this)
    }

    companion object {
        lateinit var instance: NexusApplication
            private set
    }
}
