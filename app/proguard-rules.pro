# Keep DEVEN data models, enums, and state snapshots intact for JSON/Firestore serialization
-keep class com.example.models.** { *; }
-keep class com.example.cloud.** { *; }
-keep class com.example.artemis.** { *; }
-keep class com.example.skills.** { *; }

# Keep AccessibilityService, QuickSettings Tile, Widget Provider, Receivers & Workers referenced from AndroidManifest.xml
-keep class com.example.automation.WorkflowAccessibilityService { *; }
-keep class com.example.nativeops.** { *; }
-keep class * extends androidx.work.ListenableWorker { *; }

# Keep line numbers & source filenames for readable crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Firebase, App Check, Firestore & Google Sign-In / Credential Manager
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**

# CameraX & AndroidX WorkManager
-dontwarn androidx.camera.**
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**

# Preserve Compose & Kotlin Coroutines runtime metadata
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
