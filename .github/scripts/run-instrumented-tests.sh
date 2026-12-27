#!/usr/bin/env bash
set -uo pipefail

TEST_CLASS="${1:-com.example.DevenFilesystemDurabilityInstrumentedTest}"
API_LEVEL="${2:-unknown}"
MAX_ATTEMPTS=2
BOOT_TIMEOUT_SECONDS=120
POLL_INTERVAL_SECONDS=2
ARTIFACTS_ROOT="ci-androidtest-artifacts"
RESULTS_DIR="app/build/outputs/androidTest-results/connected"
REPORTS_DIR="app/build/reports/androidTests/connected"

# Fail closed before starting emulator retries if XML verification tooling is absent.
if ! command -v python3 >/dev/null 2>&1; then
  echo "ERROR: python3 is required for strict connected androidTest XML verification."
  exit 1
fi

rm -rf "$ARTIFACTS_ROOT"
mkdir -p "$ARTIFACTS_ROOT"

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

snapshot_attempt_artifacts() {
  local attempt_dir="$1"
  local log_file="$2"
  local logcat_file="$3"
  mkdir -p "$attempt_dir"
  if [ -d "$RESULTS_DIR" ]; then
    mkdir -p "$attempt_dir/results"
    cp -a "$RESULTS_DIR/." "$attempt_dir/results/" || true
  fi
  if [ -d "$REPORTS_DIR" ]; then
    mkdir -p "$attempt_dir/reports"
    cp -a "$REPORTS_DIR/." "$attempt_dir/reports/" || true
  fi
  if [ -f "$log_file" ]; then
    cp -a "$log_file" "$attempt_dir/" || true
  fi
  if [ -f "$logcat_file" ]; then
    cp -a "$logcat_file" "$attempt_dir/" || true
  fi
}

# Exit codes:
#   0 = XML verified with >= 1 matching test case and 0 failures/errors
#   1 = Infrastructure / missing or empty XML report / target class not executed
#   2 = Deterministic JUnit failure or error present inside executed XML report
verify_executed_test_results() {
  python3 - "$TEST_CLASS" "$RESULTS_DIR" <<'PY'
import glob
import os
import sys
import xml.etree.ElementTree as ET

target_class = sys.argv[1]
results_dir = sys.argv[2]
xml_files = sorted(glob.glob(os.path.join(results_dir, "**", "TEST-*.xml"), recursive=True))
if not xml_files:
    print(f"ERROR: No connected androidTest XML reports found under {results_dir} for {target_class}.")
    sys.exit(1)

total_tests = total_failures = total_errors = total_skipped = 0
matched_target = False
failed_cases = []

for path in xml_files:
    try:
        root = ET.parse(path).getroot()
    except ET.ParseError as exc:
        print(f"ERROR: Malformed XML report {path}: {exc}")
        sys.exit(1)
    suite_tests = int(root.attrib.get("tests", 0))
    suite_failures = int(root.attrib.get("failures", 0))
    suite_errors = int(root.attrib.get("errors", 0))
    suite_skipped = int(root.attrib.get("skipped", 0))
    total_tests += suite_tests
    total_failures += suite_failures
    total_errors += suite_errors
    total_skipped += suite_skipped
    print(
        f"Report: {path} (tests={suite_tests}, failures={suite_failures}, "
        f"errors={suite_errors}, skipped={suite_skipped})"
    )
    for tc in root.findall(".//testcase"):
        cls = tc.attrib.get("classname", "")
        name = tc.attrib.get("name", "")
        if cls == target_class:
            matched_target = True
        for tag in ("failure", "error"):
            elem = tc.find(tag)
            if elem is not None:
                msg = (elem.attrib.get("message") or "").strip()
                detail = (elem.text or "").strip().splitlines()
                first_detail = detail[0].strip() if detail else ""
                summary = msg if msg else first_detail
                failed_cases.append((f"{cls}#{name}", tag.upper(), summary, "\n".join(detail[:6])))

print(
    f"TOTAL: tests={total_tests} failures={total_failures} "
    f"errors={total_errors} skipped={total_skipped}"
)

if failed_cases:
    print("FAILED TEST CASES:")
    for case_id, kind, summary, snippet in failed_cases:
        print(f"  - [{kind}] {case_id}: {summary}")
        if snippet:
            for line in snippet.splitlines():
                print(f"      {line}")
    sys.exit(2)

if total_failures > 0 or total_errors > 0:
    print("ERROR: Instrumentation XML suite reported failures/errors without testcase details.")
    sys.exit(2)

if total_tests <= 0 or not matched_target:
    print(f"ERROR: Target instrumentation class {target_class} did not execute any test cases.")
    sys.exit(1)

sys.exit(0)
PY
}

STATUS=1
for ATTEMPT in 1 2; do
  LOG_FILE="connected-androidtest-attempt-${ATTEMPT}.log"
  LOGCAT_FILE="emulator-logcat-attempt-${ATTEMPT}.txt"
  ATTEMPT_DIR="${ARTIFACTS_ROOT}/attempt-${ATTEMPT}"
  echo "=== connectedDebugAndroidTest attempt ${ATTEMPT}/${MAX_ATTEMPTS} (API ${API_LEVEL}, class=${TEST_CLASS}) ==="

  # Ensure reports evaluated after this attempt cannot come from a previous attempt or stale build output.
  rm -rf "$RESULTS_DIR" "$REPORTS_DIR"

  if ! wait_for_emulator_ready 2>&1 | tee "$LOG_FILE"; then
    STATUS=1
    adb logcat -d > "$LOGCAT_FILE" 2>&1 || true
    snapshot_attempt_artifacts "$ATTEMPT_DIR" "$LOG_FILE" "$LOGCAT_FILE"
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

  verify_executed_test_results 2>&1 | tee -a "$LOG_FILE"
  VERIFY_EXIT="${PIPESTATUS[0]}"

  adb logcat -d > "$LOGCAT_FILE" 2>&1 || true
  snapshot_attempt_artifacts "$ATTEMPT_DIR" "$LOG_FILE" "$LOGCAT_FILE"

  if [ "$GRADLE_EXIT" -eq 0 ] && [ "$VERIFY_EXIT" -eq 0 ]; then
    echo "Attempt ${ATTEMPT} succeeded with verified instrumentation test execution."
    exit 0
  fi

  if [ "$VERIFY_EXIT" -eq 2 ]; then
    STATUS=2
    echo "FINAL STATUS: Deterministic instrumentation test failure detected on attempt ${ATTEMPT}; not retrying."
    exit "$STATUS"
  fi

  if [ "$GRADLE_EXIT" -ne 0 ]; then
    STATUS="$GRADLE_EXIT"
  else
    STATUS="$VERIFY_EXIT"
    echo "ERROR: Gradle exited 0 but test report verification failed (exit ${VERIFY_EXIT})."
  fi

  if [ "$ATTEMPT" -lt "$MAX_ATTEMPTS" ]; then
    echo "Attempt ${ATTEMPT} failed due to infrastructure or missing XML reports (exit ${STATUS}); retrying once..."
    sleep 3
  fi
done

echo "FINAL STATUS: connectedDebugAndroidTest failed after ${MAX_ATTEMPTS} attempts (exit ${STATUS})."
exit "$STATUS"
