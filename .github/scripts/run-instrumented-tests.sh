#!/usr/bin/env bash
set -uo pipefail

TEST_CLASS="${1:-com.example.DevenFilesystemDurabilityInstrumentedTest}"
API_LEVEL="${2:-unknown}"
MAX_ATTEMPTS=2
BOOT_TIMEOUT_SECONDS=120
POLL_INTERVAL_SECONDS=2

wait_for_emulator_ready() {
  local elapsed=0
  echo "Waiting for emulator readiness (API ${API_LEVEL}, timeout=${BOOT_TIMEOUT_SECONDS}s)..."
  while [ "$elapsed" -lt "$BOOT_TIMEOUT_SECONDS" ]; do
    local state
    state="$(adb get-state 2>/dev/null | tr -d '\r\n' || true)"
    if [ "$state" = "device" ]; then
      local boot_completed
      boot_completed="$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r\n' || true)"
      if [ "$boot_completed" = "1" ]; then
        if adb shell pm path android >/dev/null 2>&1; then
          echo "Emulator ready after ${elapsed}s (state=device, sys.boot_completed=1, pm ready)."
          return 0
        fi
      fi
    else
      echo "ADB not ready yet (${elapsed}s): state='${state:-unavailable}'"
    fi
    sleep "$POLL_INTERVAL_SECONDS"
    elapsed=$((elapsed + POLL_INTERVAL_SECONDS))
  done

  echo "ERROR: Emulator did not become ready within ${BOOT_TIMEOUT_SECONDS}s."
  adb devices -l 2>&1 || true
  return 1
}

verify_executed_test_results() {
  if ! command -v python3 >/dev/null 2>&1; then
    echo "WARN: python3 unavailable; skipping XML test count inspection."
    return 0
  fi

  python3 - "$TEST_CLASS" <<'PY'
import glob
import sys
import xml.etree.ElementTree as ET

target_class = sys.argv[1]
xml_files = sorted(glob.glob("app/build/outputs/androidTest-results/connected/**/TEST-*.xml", recursive=True))
if not xml_files:
    print(f"ERROR: No connected androidTest XML reports found for {target_class}.")
    sys.exit(1)

total_tests = total_failures = total_errors = total_skipped = 0
matched_target = False
for path in xml_files:
    root = ET.parse(path).getroot()
    total_tests += int(root.attrib.get("tests", 0))
    total_failures += int(root.attrib.get("failures", 0))
    total_errors += int(root.attrib.get("errors", 0))
    total_skipped += int(root.attrib.get("skipped", 0))
    for tc in root.findall(".//testcase"):
        if tc.attrib.get("classname", "") == target_class:
            matched_target = True
    print(f"Report: {path} (tests={root.attrib.get('tests', 0)}, failures={root.attrib.get('failures', 0)}, errors={root.attrib.get('errors', 0)}, skipped={root.attrib.get('skipped', 0)})")

print(f"TOTAL: tests={total_tests} failures={total_failures} errors={total_errors} skipped={total_skipped}")
if total_tests <= 0 or not matched_target:
    print(f"ERROR: Target instrumentation class {target_class} did not execute any test cases.")
    sys.exit(1)
if total_failures > 0 or total_errors > 0:
    print("ERROR: Instrumentation test report contains failures or errors.")
    sys.exit(1)
PY
}

STATUS=1
for ATTEMPT in 1 2; do
  LOG_FILE="connected-androidtest-attempt-${ATTEMPT}.log"
  LOGCAT_FILE="emulator-logcat-attempt-${ATTEMPT}.txt"
  echo "=== connectedDebugAndroidTest attempt ${ATTEMPT}/${MAX_ATTEMPTS} (API ${API_LEVEL}, class=${TEST_CLASS}) ==="

  if ! wait_for_emulator_ready 2>&1 | tee "$LOG_FILE"; then
    STATUS=1
    adb logcat -d > "$LOGCAT_FILE" 2>&1 || true
    if [ "$ATTEMPT" -lt "$MAX_ATTEMPTS" ]; then
      echo "Attempt ${ATTEMPT} failed during emulator readiness; retrying once..."
      sleep 3
      continue
    fi
    exit "$STATUS"
  fi

  adb logcat -c >/dev/null 2>&1 || true

  STATUS=0
  ./gradlew :app:connectedDebugAndroidTest --no-daemon --stacktrace --info \
    "-Pandroid.testInstrumentationRunnerArguments.class=${TEST_CLASS}" \
    2>&1 | tee -a "$LOG_FILE"
  GRADLE_EXIT="${PIPESTATUS[0]}"
  STATUS="$GRADLE_EXIT"

  if [ "$STATUS" -eq 0 ]; then
    if verify_executed_test_results 2>&1 | tee -a "$LOG_FILE"; then
      echo "Attempt ${ATTEMPT} succeeded with verified instrumentation test execution."
      exit 0
    else
      STATUS=$?
      echo "ERROR: Gradle exited 0 but test report verification failed (exit ${STATUS})."
    fi
  fi

  adb logcat -d > "$LOGCAT_FILE" 2>&1 || true
  if [ "$ATTEMPT" -lt "$MAX_ATTEMPTS" ]; then
    echo "Attempt ${ATTEMPT} failed (exit ${STATUS}); retrying once..."
    sleep 3
  fi
done

echo "FINAL STATUS: connectedDebugAndroidTest failed after ${MAX_ATTEMPTS} attempts (exit ${STATUS})."
exit "$STATUS"
