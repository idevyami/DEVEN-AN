# Security Hardening & Reproducible Build Guide (DEVEN Command OS)

This document details the production security posture for Firebase / Google Cloud configuration and the standalone reproducible build procedure using the bundled Gradle Wrapper.

---

## 1. Firebase Configuration & Release Hardening Checklist

### What Is Already Enforced in Source Code
1. **Firebase App Check Initialization (`AppCheckSetup.kt` & `MainActivity.kt`)**:
   - `configureAppCheck(this, intent)` runs in `MainActivity.onCreate` **before** Compose UI, ViewModels, or any Firebase SDK requests execute.
   - Debug builds install `DebugAppCheckProviderFactory` (with synchronous `SharedPreferences.commit()` for debug token injection).
   - Release builds install `RecaptchaAppCheckProviderFactory` using the `recaptcha_site_key` string resource (or Play Integrity if switched for Play Store distribution).
2. **Zero-Trust Firestore Security Rules (`/firestore.rules`)**:
   - Default-deny catch-all (`match /{document=**} { allow read, write: if false; }`).
   - Strict owner-only access (`request.auth != null && request.auth.uid == userId`) for all private workspace collections under `users/{userId}/...` (`workspace_snapshots`, `obsidian_notes`, `steroids_sessions`, `recorded_skills`, `chat_threads`, `projects`).
   - Explicit schema validation (`keys().hasOnly(...)`), immutable `userId` (private collections) and `authorUid` (`shared_skills`) verification on updates, `createdAt` immutability, type checks, and string length limits across every document type.
   - Authenticated-only read + author-verified update/delete (plus validated `+1` `installsCount` increment) on `shared_skills/{skillId}`.
3. **Authentication Gate**:
   - Cloud sync requires Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption`). Anonymous auth is not used.
4. **No Private Secrets in Source Code**:
   - The `api_key` in `app/google-services.json` is an Android client identifier used by Firebase SDKs (not a privileged backend service account key), but **must still be locked down** in Google Cloud Console before public release.

### Required Console Actions Before Public Production Release
Because API key restrictions and backend App Check enforcement live in Google Cloud / Firebase Console rather than client code, complete these steps before shipping a release APK/AAB:

1. **Restrict the Android API Key (Google Cloud Console → APIs & Services → Credentials)**:
   - **Application restriction**: Select **Android apps** and bind the key exclusively to:
     - Package name: `com.aistudio.orchestrator.kxmpzq`
     - Release signing certificate **SHA-1** and **SHA-256** fingerprints (from Play App Signing / release keystore).
   - **API restrictions**: Select **Restrict key** and allow only the APIs actually required by this app:
     - Firebase Installations API
     - Cloud Firestore API
     - Firebase App Check API
     - Firebase AI Logic / Vertex AI in Firebase API (if using Gemini features)
     - Identity Toolkit API / Token Service API (for Firebase Auth)
2. **Enforce Firebase App Check (Firebase Console → App Check)**:
   - Register the release Android app with **Play Integrity** (recommended for Google Play) and/or **reCAPTCHA Enterprise** (matching `recaptcha_site_key` in release resources).
   - Turn on **Enforce** for:
     - **Cloud Firestore**
     - **Firebase AI Logic (Gemini API)**
3. **Deploy Verified Security Rules**:
   - Confirm `/firestore.rules` is deployed to the target Firestore database (`firebase deploy --only firestore:rules`) and never weakened to `if true`.
4. **Release Signing**:
   - The cloud template `app/build.gradle.kts` keeps `debug.keystore` (`androiddebugkey`) strictly for in-workspace preview builds. Before uploading to Google Play, export the project (ZIP or GitHub) and sign the release AAB externally with your private production upload keystore (stored outside Git) and enable Play App Signing.
5. **MCP Transport Security**:
   - `UnifiedMcpGateway` and `RealMcpHttpJsonRpcClient` enforce `HTTPS` by default; plain `HTTP` is permitted strictly for local loopback development (`localhost`, `127.0.0.1`, `::1`, `10.0.2.2`), and cross-origin/protocol-change redirects strip the `Authorization` header.

---

## 2. Reproducible Standalone Build (Gradle Wrapper)

This repository includes the full **Gradle Wrapper** pinned to **Gradle 9.3.1** (`gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`, `gradlew`, `gradlew.bat`) and centralized dependency versions in `gradle/libs.versions.toml`.

### Prerequisites
- **JDK**: Java 17 or Java 21 (`JAVA_HOME` configured)
- **Android SDK**: `ANDROID_SDK_ROOT` / `ANDROID_HOME` configured with **Compile SDK 36** and matching Build-Tools

### Verification Commands (Standalone Checkout / ZIP Export)
From the project root:

```bash
# Make gradlew executable on Linux/macOS (if extracted from ZIP without exec bit)
chmod +x ./gradlew

# 1. Verify Gradle Wrapper & toolchain version
./gradlew --version

# 2. Build debug APK
./gradlew :app:assembleDebug

# 3. Run full local JVM + Robolectric unit test suite
./gradlew :app:testDebugUnitTest

# 4. Run Android Lint checks (optional)
./gradlew :app:lintDebug
```

On Windows PowerShell / CMD:
```bat
gradlew.bat :app:assembleDebug
gradlew.bat :app:testDebugUnitTest
```

---

## 3. Architectural Modularity & Real-vs-Simulated Safety Boundary

- **Modularized Persistence Layer**: Split across `DevenPersistenceManager.kt` (facade & SharedPreferences/File I/O), `DevenJsonSerializationCodec.kt` (JSON codecs), and `DevenPromptAndEvaluationEngine.kt` (prompt compiler, MCP RPC, NotebookLM & diagnostics).
- **Modularized Advanced Systems Engine**: Split across `DevenAdvancedSystemsEngine.kt` (facade & terminal/FTS/GitHub/backup/pipeline), `DevenSecurityAndPipelineEngine.kt`, `DevenCodeAndSimulationEngine.kt`, `DevenGovernanceAndIntegrityEngine.kt`, and `DevenSteroidsAutomationEngine.kt`.
- **Modularized ViewModel Layer**: `MainViewModel.kt` acts as a thin MVVM facade delegating to 8 focused internal modules (`MainInitialStateFactory`, `MainCouncilAndVaultCoordinator`, `MainConsoleAndProjectsCoordinator`, `MainWorkflowAndGovernanceCoordinator`, `MainAdvancedEnginesCoordinator`, `MainSteroidsCoordinator`, `MainCloudAndBackupCoordinator`, `MainSkillStudioCoordinator`).
- **Strict Real-Capture Boundary (`AccessibilityController.kt` & `DevenSteroidsAutomationEngine.kt`)**:
  - `AccessibilityController.extractResponseStrict(...)` returns `ExtractedAppResponse` tagged with `ExtractedResponseOrigin` (`LIVE_ACCESSIBILITY`, `LIVE_CLIPBOARD`, `UNAVAILABLE`, or `EXPLICIT_TEST_FIXTURE`).
  - Outbound DEVEN prompt echoes in the clipboard are detected and ignored (`isDevenOutboundPromptEcho`).
  - Autonomous Steroids cycles **halt before Stage 6 MCP tool execution** (`AWAITING_REAL_RESPONSE`, `toolName = "none.awaiting_real_capture"`, `diffProposal = null`) whenever `!extraction.isRealCapture`, preventing fabricated or test payloads from entering live execution.
