# DEVEN Real-Device QA Checklist

Run this checklist on physical devices before shipping a signed release build. Record device model, Android API level, and pass/fail for each section.

## Device Matrix
- **Legacy path**: Android 7.0–7.1 (API 24–25) — validates `renameTo()` atomic fallback without `ATOMIC_MOVE`
- **Modern path**: Android 14+ (API 34–36) — validates `ATOMIC_MOVE`, scoped storage, runtime permissions, and edge-to-edge insets

## 1. Navigation, RTL & Accessibility
- [ ] Switch language between Persian (RTL) and English (LTR); confirm titles, badges, and buttons do not clip or overlap
- [ ] Open the navigation drawer and Settings on a narrow phone (~360dp width); verify all chips and action buttons are comfortable to tap (`>= 48dp`)
- [ ] Confirm dark and light theme legibility across Home, Archive/Vault, Projects, and Studio

## 2. Persistence Durability & Error Visibility
- [ ] Edit a note, create a task, and send a console message; force-stop and relaunch — verify all changes survive
- [ ] Background the app (`onStop()`) during active runtime work or Vault sync; confirm UI stays responsive (no ANR/hang) and relaunch matches persisted snapshot state
- [ ] Open Settings → Local Storage & Cache; confirm **Flush Disk** updates status honestly (no-op reports no pending writes; **Last successful flush** and **Last runtime snapshot** update atomically and separately only after `commit()` and clean-queue confirmation, persist monotonically across restarts, and display an inline aborted/rolled-back status line plus `lastFlushStatus` in Diagnostics if a concurrent write or commit failure interrupts flush), **Clear Cache** preserves saved user data, and **Copy Diagnostics** / **Share Report** export a secret-free summary with sanitized `failedKeyNames`
- [ ] When a local write fails or a snapshot is pending, confirm the subtle warning dot appears on the top-bar menu icon and the drawer Settings button, the warning card lists a readable reason, inline Vault/NotebookLM banners update live without reopening the screen, and **Retry Failed Writes** resolves or reports the actual outcome

## 3. Vault & NotebookLM Export Feedback
- [ ] Create/edit an Obsidian Vault note and confirm no stray `.tmp` files remain under app storage
- [ ] Compile a fresh NotebookLM bundle; confirm status badge reflects `Saved` / `Queued` / `Partial` / `Failed` accurately (never claiming success before disk write finishes)
- [ ] Trigger **Sync All 3 Storage Tiers**; confirm tier status transitions honestly through `SYNCING` to `SYNCED • 100%` (or `PARTIAL` / `ERROR` on failure)
- [ ] Export and re-import a `.zip` Vault backup via Android SAF picker; confirm counts and note content match

## 4. Artemis Safety Gate & Workflow Approval
- [ ] Trigger a sensitive Artemis action and verify the approval card displays clearly with single-line **Approve Once**, **Reject & Replan**, and **Abort Mission** buttons
- [ ] Confirm rejecting or aborting halts the gated step immediately and never executes it silently
- [ ] Trigger a workflow Human Approval Checkpoint; verify **Approve & Continue** and **Reject & Retry** behave as labeled

## 5. AI Council, Kimi & MCP Boundaries
- [ ] Open AI Council → Fleet; verify the **Selector Calibration Progress** bar (`0 / 10 calibrated` initially), search, **All / Installed / Active / Uncalibrated** filter chips, and the inline **Reset Fleet Filters** button narrow and reset the 10-app fleet cleanly
- [ ] Confirm all **10 built-in AI apps** (including **Kimi**) display **UNVERIFIED • 45%** in both Fleet and Teach Mode prior to real-device calibration, with a one-tap **Calibrate** CTA on every unverified card, **Reset Kimi Calibration**, and confirmed **Reset All** in Teach Mode
- [ ] Export a Teach Mode JSON signature and paste it into **Import JSON**; verify schema validation rejects malformed payloads and mismatched `appId` or `packageName`, valid previews show an explicit **Package matched** verification row, and valid imports stay marked **UNVERIFIED (45%) — Imported — Confirm On Device** until confirmed on device
- [ ] On the **Kimi** card, switch between `kimi.com` and `kimi.ai`, force-stop and relaunch, confirm the selected domain persists and fallback deep-link matches it
- [ ] *(Pending physical device with installed AI APKs)* Tap **Calibrate selectors in Teach Mode** on Kimi and other built-in apps, verify live Accessibility node discovery, prompt injection, response extraction, and generating indicators (incl. `com.moonshot.kimichat`)
- [ ] Verify all chips, toggle pills, and action buttons in Council, Fleet, Teach Mode, Prompt Studio, Skill Studio, Terminal chips, and Archive search rows feel comfortable to tap (`>= 48dp`)
- [ ] Run a Council deliberation; confirm messages persist across app restart and error states show actionable banners
- [ ] Inspect MCP local tools via `UnifiedMcpGateway`; confirm disallowed paths/traversal attempts are rejected cleanly without crashes
- [ ] Run a quick offline check (airplane mode) to verify graceful error messages instead of hangs or blank screens

## 6. Security & Release Signing Readiness
- [ ] Confirm Firebase **App Check** is enforced/configured for the release build without leaking secrets in source control
- [ ] Sign and install the release artifact using a **Private Release Keystore** (never the debug keystore) and confirm clean upgrade over an existing build

## 7. Automated Verification Companion
Before tagging a release, ensure GitHub Actions `.github/workflows/android-ci.yml` passes:
- `Compile & Robolectric Regression Suites` (CI fixture JSON validation, `google-services.json` from secret or `ci/google-services.ci.json`, debug + `androidTest` compile, Waves 35–60 incl. Wave 54 flush truthfulness, Wave 55–59 Compose UI, atomic flush, JSON import & diagnostics tests, Wave 60 post-commit rollback, `packageName` verification, aborted flush diagnostics, Reset All commit-failure handling, architecture & release-readiness UI tests)
- `Earlier Wave Regression Suites` (Phase 3, Waves 17 & 20–34)
- `Instrumented Filesystem Tests` on API 24 and API 34 (keystore prep + APK pre-build + `DevenFilesystemDurabilityInstrumentedTest` with single retry and `attempt-1`/`attempt-2` Gradle + `adb logcat` artifacts on failure)
