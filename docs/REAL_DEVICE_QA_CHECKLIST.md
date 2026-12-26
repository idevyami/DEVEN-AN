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
- [ ] Open Settings → Local Storage & Cache; confirm **Flush Disk** updates status honestly and **Clear Cache** preserves saved user data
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
- [ ] Open AI Council → Fleet; verify search and **All / Installed / Active** filter chips narrow the 10-app fleet accurately and empty state resets cleanly
- [ ] On the **Kimi** card, switch between `kimi.com` and `kimi.ai`, force-stop and relaunch, confirm the selected domain persists and fallback deep-link matches it
- [ ] Tap the one-tap **Calibrate Kimi selectors in Teach Mode** button and confirm Teach Mode opens with Kimi preselected (`com.moonshot.kimichat`)
- [ ] Verify all chips, toggle pills, and action buttons in Council, Fleet, and Teach Mode feel comfortable to tap (`>= 48dp`)
- [ ] Run a Council deliberation; confirm messages persist across app restart and error states show actionable banners
- [ ] Inspect MCP local tools via `UnifiedMcpGateway`; confirm disallowed paths/traversal attempts are rejected cleanly without crashes
- [ ] Run a quick offline check (airplane mode) to verify graceful error messages instead of hangs or blank screens

## 6. Security & Release Signing Readiness
- [ ] Confirm Firebase **App Check** is enforced/configured for the release build without leaking secrets in source control
- [ ] Sign and install the release artifact using a **Private Release Keystore** (never the debug keystore) and confirm clean upgrade over an existing build

## 7. Automated Verification Companion
Before tagging a release, ensure GitHub Actions `.github/workflows/android-ci.yml` passes:
- `Compile & Robolectric Regression Suites` (debug + `androidTest` compile, Waves 35–53, architecture & release-readiness UI tests)
- `Earlier Wave Regression Suites` (Phase 3, Waves 17 & 20–34)
- `Instrumented Filesystem Tests` on API 24 and API 34 (`DevenFilesystemDurabilityInstrumentedTest`, runs on pushes to `main` too)
