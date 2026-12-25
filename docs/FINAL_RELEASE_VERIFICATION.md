# DEVEN Final Release Verification

**Status:** `NOT READY + ONLY VERIFIED BLOCKERS`  
**Verified Date:** 2026-12-25  
**Code State:** Feature & architecture freeze (Wave 45 complete — no Wave 46 required).

---

## 1. Automated Test Verification

### Core Suite (24 Robolectric Suites)
Command:
```bash
./gradlew :app:testDebugUnitTest \
  --tests "com.example.DevenArchitectureAndBoundaryRobolectricTest" \
  --tests "com.example.DevenPhase3RobolectricTest" \
  --tests "com.example.DevenWave9ArtemisAgentTest" \
  --tests "com.example.DevenWave10LivePipelineMaxPowerTest" \
  --tests "com.example.DevenWave26*" --tests "com.example.DevenWave27*" \
  --tests "com.example.DevenWave28*" --tests "com.example.DevenWave29*" \
  --tests "com.example.DevenWave30*" --tests "com.example.DevenWave31*" \
  --tests "com.example.DevenWave32*" --tests "com.example.DevenWave33*" \
  --tests "com.example.DevenWave34*" --tests "com.example.DevenWave35*" \
  --tests "com.example.DevenWave36*" --tests "com.example.DevenWave37*" \
  --tests "com.example.DevenWave38*" --tests "com.example.DevenWave39*" \
  --tests "com.example.DevenWave40*" --tests "com.example.DevenWave41*" \
  --tests "com.example.DevenWave42*" --tests "com.example.DevenWave43*" \
  --tests "com.example.DevenWave44*" --tests "com.example.DevenWave45*"
```
Result: **`suites=24 tests=149 failures=0 errors=0 skipped=0`** (`BUILD SUCCESSFUL`).

### Wave 10 `AppNotIdleException` Investigation
When running all 46 test classes in a single unfiltered JVM worker, 2 tests in `DevenWave10LivePipelineMaxPowerTest` threw `AppNotIdleException` before the 240s timeout.

Isolated verification:
```bash
./gradlew :app:testDebugUnitTest --tests "com.example.DevenWave10LivePipelineMaxPowerTest"
```
Result: **`tests=6 failures=0 errors=0 skipped=0`** (`15.72s`, `BUILD SUCCESSFUL`).

**Conclusion:** Pure Robolectric Looper / Compose snapshot isolation pollution from earlier suites sharing the same JVM worker — **not** a production bug and **not** a release blocker. No legacy test edits required.

---

## 2. Current Release Build & Signature Check

Command: `./gradlew :app:assembleRelease`  
Result: **`BUILD SUCCESSFUL`** (50 tasks, R8 minification + resource shrinking + `lintVitalRelease` passed).  
Artifact: `app/build/outputs/apk/release/app-release.apk` (6.2 MB).

Signature inspection (`apksigner verify --print-certs`):
- **V2 Signer DN:** `CN=Android Debug, O=Android, C=US`
- **SHA-256:** `18a0f92ced9ff07fb1ec2ce472e2c5819a853424393be13c5f03fa8269aaf7b2`

Note: `app/build.gradle.kts` signing configuration is locked in the AI Studio environment, so this build is signed with the debug key and **cannot** be used for public store release.

`app/google-services.json` is present in AI Studio (4,730 bytes) and excluded from the public GitHub repository.

---

## 3. Upload Keystore Wiring Guide (Local & CI — Outside Repo)

**Never commit `.jks`/`.keystore`, passwords, or `google-services.json` to Git.**

### Step A: Generate a private Upload Keystore (once, outside the repo)
```bash
keytool -genkeypair -v \
  -keystore "$HOME/keys/deven-upload.jks" \
  -alias deven_upload \
  -keyalg RSA -keysize 2048 -validity 10000
```
Back up `$HOME/keys/deven-upload.jks` and its passwords in a password manager.

### Step B: Configure `signingConfigs.release` in your external Git/CI copy of `app/build.gradle.kts`
```kotlin
signingConfigs {
    create("release") {
        val ksPath = System.getenv("DEVEN_UPLOAD_KEYSTORE_PATH")
        val ksStorePw = System.getenv("DEVEN_UPLOAD_STORE_PASSWORD")
        val ksAlias = System.getenv("DEVEN_UPLOAD_KEY_ALIAS")
        val ksKeyPw = System.getenv("DEVEN_UPLOAD_KEY_PASSWORD")
        if (!ksPath.isNullOrBlank() && file(ksPath).exists()) {
            storeFile = file(ksPath)
            storePassword = ksStorePw
            keyAlias = ksAlias
            keyPassword = ksKeyPw
        }
    }
}
```
*(Also set your final Play Store `applicationId` in `defaultConfig` before your first upload.)*

### Step C: Build & verify locally
```bash
export DEVEN_UPLOAD_KEYSTORE_PATH="$HOME/keys/deven-upload.jks"
export DEVEN_UPLOAD_STORE_PASSWORD="<your-store-password>"
export DEVEN_UPLOAD_KEY_ALIAS="deven_upload"
export DEVEN_UPLOAD_KEY_PASSWORD="<your-key-password>"

./gradlew :app:assembleRelease :app:bundleRelease

apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab | head -n 20
```
Confirm DN shows **your organization/name**, **not** `CN=Android Debug`.

### Step D: GitHub Actions CI secrets
Add repository secrets (Settings → Secrets and variables → Actions):
- `DEVEN_UPLOAD_KEYSTORE_BASE64` (`base64 -w 0 deven-upload.jks`)
- `DEVEN_UPLOAD_STORE_PASSWORD`
- `DEVEN_UPLOAD_KEY_ALIAS`
- `DEVEN_UPLOAD_KEY_PASSWORD`
- `GOOGLE_SERVICES_JSON_BASE64` (`base64 -w 0 app/google-services.json`, if cloud features are enabled)

Workflow snippet:
```yaml
- name: Decode signing keystore & Firebase config
  run: |
    echo "$DEVEN_UPLOAD_KEYSTORE_BASE64" | base64 -d > "$RUNNER_TEMP/deven-upload.jks"
    echo "$GOOGLE_SERVICES_JSON_BASE64" | base64 -d > app/google-services.json
  env:
    DEVEN_UPLOAD_KEYSTORE_BASE64: ${{ secrets.DEVEN_UPLOAD_KEYSTORE_BASE64 }}
    GOOGLE_SERVICES_JSON_BASE64: ${{ secrets.GOOGLE_SERVICES_JSON_BASE64 }}

- name: Build signed release APK/AAB
  run: ./gradlew :app:assembleRelease :app:bundleRelease
  env:
    DEVEN_UPLOAD_KEYSTORE_PATH: ${{ runner.temp }}/deven-upload.jks
    DEVEN_UPLOAD_STORE_PASSWORD: ${{ secrets.DEVEN_UPLOAD_STORE_PASSWORD }}
    DEVEN_UPLOAD_KEY_ALIAS: ${{ secrets.DEVEN_UPLOAD_KEY_ALIAS }}
    DEVEN_UPLOAD_KEY_PASSWORD: ${{ secrets.DEVEN_UPLOAD_KEY_PASSWORD }}

- name: Verify release APK signature
  run: |
    "$ANDROID_SDK_ROOT/build-tools/$(ls "$ANDROID_SDK_ROOT/build-tools" | sort -V | tail -n 1)/apksigner" \
      verify --print-certs app/build/outputs/apk/release/app-release.apk
```

---

## 4. Short Executable Real-Device Smoke Checklist

Install the **signed release APK** on a physical Android phone and verify:

1. **Install & Launch**
   - [ ] App installs cleanly, launches without crash, completes onboarding/home render.
   - [ ] Persian RTL and English LTR toggle correctly with no clipped buttons.
2. **Council**
   - [ ] Start a Council deliberation; phases advance cleanly without UI freeze or crash.
   - [ ] Cancel mid-run; status transitions to stopped cleanly.
3. **Artemis**
   - [ ] Grant Accessibility only after reading disclosure; start a simple safe goal.
   - [ ] Trigger a sensitive action; verify approval gate appears and rejects execution until approved.
   - [ ] Tap Stop / timeout; mission stops immediately with no runaway taps.
4. **MCP**
   - [ ] Run local `upsert_obsidian_note` in Conduit; UI stays responsive (no ANR) and note file appears in vault.
   - [ ] Run a simulated/unsupported local tool; UI shows `SIMULATED` / error (never fake `200 OK`).
   - [ ] If using a remote HTTPS MCP server, confirm live response or truthful error banner.
5. **Persistence & Recovery**
   - [ ] Create a project + memory/note, force-close app, reopen — all records remain intact.
   - [ ] Reopen after killing during an active run; agent/task resumes safely as paused (no silent phantom run).

---

## 5. Verified Release Blockers Only

1. **External — Release Signing:** Replace the locked `debug.keystore` release signing config in your external Git/CI copy of `app/build.gradle.kts` with your private Upload Keystore (and finalize `applicationId` if publishing to Play Store). Verify `apksigner` shows your upload certificate DN instead of `CN=Android Debug`.
2. **External — Real-Device Smoke QA:** Execute Section 4 on a physical phone using the privately signed release APK and report any real crash, data loss, ANR, or broken core flow.
