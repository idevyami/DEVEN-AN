package com.example

import android.app.Application

class NexusApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: NexusApplication
            private set
    }
}
