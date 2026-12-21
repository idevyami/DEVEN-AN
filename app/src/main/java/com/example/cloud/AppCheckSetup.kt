package com.example.cloud

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp

private const val TAG = "AppCheckInit"

/**
 * Configures Firebase App Check before Compose UI, ViewModels, or Firebase operations run.
 * Delegates to the build-type-specific [installAppCheckProvider] so debug App Check classes
 * are strictly excluded from release binaries.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        installAppCheckProvider(context, intent)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
