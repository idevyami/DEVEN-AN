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
        val restoredRuntime = DevenPersistenceManager.loadRuntimeSnapshotJson()
        if (restoredRuntime.isNotBlank()) {
            com.example.core.UnifiedAgentRuntime.importSnapshotJson(restoredRuntime)
        }
        com.example.core.UnifiedAgentRuntime.attachSnapshotSink { json ->
            DevenPersistenceManager.saveRuntimeSnapshotJson(json)
        }
        com.example.viewmodel.MainUnifiedRuntimeBinder.attachAppContext(this)
    }

    companion object {
        lateinit var instance: NexusApplication
            private set
    }
}
