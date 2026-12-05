#!/usr/bin/env bash
# Run Pickaroo tests and print a short summary.
# Usage: run-tests.sh unit|instrumented|all [package-filter|class:qualified.Name#method]
#   package-filter (instrumented only), e.g. com.example.pikaroo.ui.orders
#   class-filter (instrumented only), e.g. class:com.example.pikaroo.SpanishPinTest
# Env overrides: JAVA_HOME, ADB
set -u
cd "$(git rev-parse --show-toplevel)"
here="$(cd "$(dirname "$0")" && pwd)"
. "$here/../../../scripts/android-env.sh"
if [ -z "${JAVA_HOME:-}" ]; then
  JAVA_HOME="$(pickaroo_java_home 2>/dev/null || true)"
  [ -z "$JAVA_HOME" ] || export JAVA_HOME
fi
ADB="${ADB:-$(pickaroo_adb 2>/dev/null || true)}"
ANDROID_SDK="$(pickaroo_android_sdk 2>/dev/null || true)"
if [ -z "${ANDROID_HOME:-}" ] && [ -n "$ANDROID_SDK" ]; then export ANDROID_HOME="$ANDROID_SDK"; fi
PYTHON="${PYTHON:-$(command -v python3 || command -v python || true)}"
mode="${1:-all}"
selector="${2:-}"
status=0
log="$(mktemp)"
trap 'rm -f "$log"' EXIT

run_unit() {
  if [ -z "$PYTHON" ]; then
    echo "BLOCKED: Python 3 is required to summarize test results. Set PYTHON."
    status=2
    return
  fi
  if [ -z "$JAVA_HOME" ]; then
    echo "BLOCKED: no Java runtime found. Install Android Studio or set JAVA_HOME."
    status=2
    return
  fi
  if [ -z "$ANDROID_HOME" ]; then
    echo "BLOCKED: Android SDK not found. Set ANDROID_HOME or configure local.properties."
    status=2
    return
  fi
  rm -rf app/build/test-results/testDebugUnitTest   # never count stale results
  ./gradlew :app:testDebugUnitTest --console=plain -q >"$log" 2>&1
  grep -vE '^w:' "$log" | head -20
  "$PYTHON" "$here/summarize_results.py" unit || status=1
}

run_instrumented() {
  if [ -z "$PYTHON" ]; then
    echo "BLOCKED: Python 3 is required to summarize test results. Set PYTHON."
    status=2
    return
  fi
  if [ -z "$ADB" ]; then
    echo "BLOCKED: Android platform-tools (adb) not found. Set ANDROID_HOME or ADB."
    status=2
    return
  fi
  if ! pickaroo_check_host_disk_space; then
    status=2
    return
  fi
  if [ "$(pickaroo_count_ready_devices "$ADB")" -lt 1 ]; then
    echo "BLOCKED: no ready Android device. Start an AVD from Android Studio and retry."
    status=2
    return
  fi
  "$ADB" logcat -b all -c   # Gradle prints the device's *last* crash; clear it so it isn't stale
  args=()
  if [[ "$selector" == class:* ]]; then
    args+=("-Pandroid.testInstrumentationRunnerArguments.class=${selector#class:}")
  elif [ -n "$selector" ]; then
    args+=("-Pandroid.testInstrumentationRunnerArguments.package=$selector")
  fi
  ./gradlew :app:connectedDebugAndroidTest ${args[@]+"${args[@]}"} --console=plain >"$log" 2>&1
  grep -E 'FAILED|BUILD|Finished|^e:|FileSystemException|Could not' "$log" | head -10
  if ! grep -q 'Finished [0-9]* tests' "$log"; then
    echo "RUN DID NOT FINISH: no 'Finished N tests' line, so any result files are stale. See the errors above."
    echo "If it says 'being used by another process', an old gradlew connectedDebugAndroidTest is still alive: see SKILL.md."
    status=1
    return
  fi
  "$PYTHON" "$here/summarize_results.py" instrumented || status=1
}

case "$mode" in
  unit) run_unit ;;
  instrumented) run_instrumented ;;
  all) run_unit; run_instrumented ;;
  *) echo "usage: run-tests.sh unit|instrumented|all [package-filter]"; exit 64 ;;
esac
exit $status
