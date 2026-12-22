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
    }

    companion object {
        lateinit var instance: NexusApplication
            private set
    }
}
