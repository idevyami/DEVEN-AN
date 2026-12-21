# DEVEN Real-Device QA Checklist / چک‌لیست تست روی دستگاه واقعی

This checklist verifies capabilities that **cannot** be honestly marked `LIVE` from local JVM/Robolectric tests alone. Every item below must be executed on a physical Android device (Android 10–15+) before promoting its status in `CapabilityTruthMatrix`.

این چک‌لیست قابلیت‌هایی را پوشش می‌دهد که تنها با تست روی **دستگاه واقعی اندروید** (نسخه ۱۰ تا ۱۵+) قابل تایید نهایی هستند و نباید بر اساس تست شبیه‌ساز یا JVM برچسب `LIVE` بگیرند.

---

## 1. Clean Install & Simulator Isolation / نصب تمیز و ایزوله بودن ابزارهای شبیه‌ساز
- [ ] Fresh install shows clean production UI with Developer Diagnostics **OFF** by default.
- [ ] No simulated panels, mock telemetry cards, or `CapabilityTruthMatrixCard` appear until the user explicitly enables Developer Diagnostics in Settings.
- [ ] Switch language Persian (RTL) ↔ English (LTR) and Dark ↔ Light mode: verify zero clipped text, no hardcoded colors, and proper alignment.

## 2. Multi-App AI Council (9 External Apps) / شورای چند‌اپلیکیشنی
- [ ] Verify installed detection and launch intents for ChatGPT, Claude, Gemini, NotebookLM, Perplexity, DeepSeek, Copilot, Grok, and Qwen.
- [ ] Test **Assisted Intent + Clipboard** handoff on at least 3 installed apps: prompt copies cleanly, returns without losing active project context.
- [ ] Enable Accessibility Service **after** reading and accepting the explicit disclosure dialog; test text injection and response capture.
- [ ] Verify fallback prompt banner appears cleanly if the target app is missing or blocks Accessibility input.

## 3. Teach Mode & UI Version Drift / حالت آموزش و تشخیص تغییر نسخه
- [ ] Record a fresh Teach Mode selector signature on an installed AI app.
- [ ] Confirm selector health reports `VALIDATED` and persists across app restart.
- [ ] Trigger a stale/mismatched selector check and confirm automation pauses (`LOW_CONFIDENCE_PAUSED`) instead of blindly tapping wrong controls.

## 4. Real HTTPS MCP Gateway / درگاه واقعی MCP روی HTTPS
- [ ] Attempt to add a non-HTTPS or malformed URL (`http://` without approval or invalid scheme): confirm `UnifiedMcpGateway` rejects it and emits `MCP_FAILED` on `DevenSystemEventBus`.
- [ ] Connect to a real remote HTTPS MCP JSON-RPC server with `tools/list` and verify discovered tools display accurately.
- [ ] Execute `tools/call` with permission granted, and verify timeout/HTTP error/tool-level `isError=true` paths show clear bilingual banners and record latency.
- [ ] Disable permission for the server and confirm `UnifiedMcpGateway` blocks execution before network dispatch.

## 5. Google Sign-In & Firestore Multi-Device Sync / ورود با گوگل و همگام‌سازی ابری
- [ ] Sign in via Credential Manager (`GetSignInWithGoogleOption`) on Device A and Device B using the same account.
- [ ] Create/edit a project, memory pack, and locked decision on Device A; verify sync arrives on Device B without cross-project leakage.
- [ ] Test offline edit → reconnect conflict handling and sign-out data separation.
- [ ] Confirm unauthorized/unauthenticated Firestore reads/writes are denied by security rules.

## 6. Project Context Isolation / ایزوله بودن بافت پروژه‌ها
- [ ] Create two distinct projects (e.g., `ASTRO` and `DASTIVO`) with separate memories, channels, and Obsidian notes.
- [ ] Enable Developer Diagnostics → open `CapabilityTruthMatrixCard` → verify **Excluded foreign items > 0** when switching between projects.
- [ ] Verify `DevenSystemEventBus` logs `PROJECT_SELECTED` and `CONTEXT_SCOPED` events for each switch.

## 7. Voice, Camera & Runtime Permissions / صوت، دوربین و مجوزها
- [ ] Deny `RECORD_AUDIO` and confirm Voice input degrades gracefully with no crash.
- [ ] Grant `RECORD_AUDIO` and verify STT/TTS in both Persian and English.
- [ ] Test Android Photo Picker (`PickVisualMedia`) selection with zero broad storage permissions requested.

## 8. Android Surfaces (Widget, Tile, Shortcuts, Share Sheet) / ویجت و میانبرها
- [ ] Pin the Home Screen command widget and verify quick actions open the intended screen and survive process death.
- [ ] Add the Quick Settings tile and verify launch/toggle behavior.
- [ ] Share a small text snippet and an oversized text payload (> 16,000 chars) into DEVEN via `ACTION_SEND`; confirm truncation cap and zero crash.

## 9. Backup, Export & Reinstall Restore / بکاپ، خروجی و بازیابی
- [ ] Export a portable project/workspace bundle and verify readable Markdown + JSON contents.
- [ ] Uninstall and reinstall the APK; verify Android backup rules only allow `deven_hybrid_vault_prefs.xml` (no unencrypted caches/temp leaks).
- [ ] Import the exported bundle and confirm projects, memories, and locked decisions restore intact.

## 10. External Pre-Release Security Actions (Outside AI Studio) / اقدامات امنیتی پیش از انتشار
- [ ] **Private Release Keystore**: Replace `debug.keystore` signing in your private CI/local release pipeline with a dedicated production upload keystore stored outside Git (never commit `.jks` or passwords).
- [ ] **Firebase App Check**: Enable Play Integrity attestation and enforce App Check for Firestore and Firebase AI Logic in the Firebase Console.
- [ ] **API Key Restrictions**: Restrict every Google Cloud / Firebase API key by Android package name (`com.aistudio.orchestrator.kxmpzq`) and release SHA-256 certificate fingerprint.
- [ ] **Play Policy & Data Safety**: Finalize Play Console Data Safety declarations and Accessibility Service prominent disclosure video before submitting to production.
