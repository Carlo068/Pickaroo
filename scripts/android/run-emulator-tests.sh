#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Library/Android/sdk}}"
ADB="$SDK_ROOT/platform-tools/adb"
EMULATOR="$SDK_ROOT/emulator/emulator"
export ANDROID_HOME="${ANDROID_HOME:-$SDK_ROOT}"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$SDK_ROOT}"
AVD_NAME="${ANDROID_AVD_NAME:-Medium_Phone_API_36.1}"
BOOT_TIMEOUT_SECONDS="${ANDROID_BOOT_TIMEOUT_SECONDS:-300}"
COLD_BOOT="${ANDROID_EMULATOR_COLD_BOOT:-0}"
EMULATOR_MEMORY_MB="${ANDROID_EMULATOR_MEMORY_MB:-2048}"
EMULATOR_CORES="${ANDROID_EMULATOR_CORES:-2}"
EMULATOR_GPU_MODE="${ANDROID_EMULATOR_GPU_MODE:-host}"
GRADLE_MAX_WORKERS="${ANDROID_GRADLE_MAX_WORKERS:-1}"
MIN_FREE_DISK_KB="${ANDROID_MIN_FREE_DISK_KB:-2097152}"
APP_ID="${ANDROID_APP_ID:-com.example.pikaroo.qa}"
TEST_APP_ID="${ANDROID_TEST_APP_ID:-${APP_ID}.test}"
LOG_FILE="$REPO_ROOT/build/emulator-test-boot.log"

fail() { printf 'Android emulator test setup: %s\n' "$1" >&2; exit 1; }
[[ "$APP_ID" != "com.example.pikaroo" ]] || fail "QA must use its isolated application ID (com.example.pikaroo.qa), not the production app ID."
[[ "$TEST_APP_ID" != "com.example.pikaroo.test" ]] || fail "QA instrumentation must not target the production test package."
[[ "$MIN_FREE_DISK_KB" =~ ^[0-9]+$ ]] || fail "ANDROID_MIN_FREE_DISK_KB must be a positive integer."
AVAILABLE_DISK_KB="$(df -Pk "$REPO_ROOT" | awk 'NR == 2 { print $4 }')"
[[ "$AVAILABLE_DISK_KB" =~ ^[0-9]+$ ]] || fail "Could not determine available disk space for $REPO_ROOT."
(( AVAILABLE_DISK_KB >= MIN_FREE_DISK_KB )) || fail "At least $((MIN_FREE_DISK_KB / 1024)) MiB free disk space is required; found $((AVAILABLE_DISK_KB / 1024)) MiB. Free space before running instrumentation."
[[ -x "$ADB" ]] || fail "adb not found at $ADB; set ANDROID_SDK_ROOT."
[[ -x "$EMULATOR" ]] || fail "emulator not found at $EMULATOR; install Android Emulator."

AVDS="$("$EMULATOR" -list-avds)"
grep -Fxq "$AVD_NAME" <<<"$AVDS" || {
    printf 'Available AVDs:\n%s\n' "${AVDS:-  (none)}" >&2
    fail "AVD '$AVD_NAME' is missing. Set ANDROID_AVD_NAME to an installed AVD."
}

DEVICE_IDS=()
while IFS= read -r device_id; do
    [[ -n "$device_id" ]] && DEVICE_IDS+=("$device_id")
done < <("$ADB" devices | awk '$1 ~ /^emulator-/ && $2 == "device" { print $1 }')

if [[ "$COLD_BOOT" == "1" && ${#DEVICE_IDS[@]} -gt 0 ]]; then
    [[ -z "${ANDROID_SERIAL:-}" ]] || fail "Unset ANDROID_SERIAL when using the default cold boot, or set ANDROID_EMULATOR_COLD_BOOT=0 to reuse that device."
    if (( ${#DEVICE_IDS[@]} > 1 )); then
        fail "More than one emulator is connected (${DEVICE_IDS[*]}). Close extras or set ANDROID_EMULATOR_COLD_BOOT=0 and ANDROID_SERIAL."
    fi
    CURRENT_AVD="$("$ADB" -s "${DEVICE_IDS[0]}" emu avd name 2>/dev/null | sed -n '1p' | tr -d '\r')"
    [[ "$CURRENT_AVD" == "$AVD_NAME" ]] || fail "Connected emulator is '$CURRENT_AVD', expected '$AVD_NAME'; close it or set ANDROID_EMULATOR_COLD_BOOT=0."
    printf 'Restarting %s for a clean Android session…\n' "$AVD_NAME"
    "$ADB" -s "${DEVICE_IDS[0]}" emu kill >/dev/null
    for ((second = 0; second < 30; second++)); do
        if ! "$ADB" devices | awk '$1 == "'"${DEVICE_IDS[0]}"'" && $2 == "device" { found = 1 } END { exit !found }'; then
            break
        fi
        sleep 1
    done
    DEVICE_IDS=()
fi

if [[ -n "${ANDROID_SERIAL:-}" ]]; then
    [[ "$ANDROID_SERIAL" == emulator-* ]] || fail "ANDROID_SERIAL must name an Android emulator (for example emulator-5554)."
    (( ${#DEVICE_IDS[@]} > 0 )) || fail "Emulator '$ANDROID_SERIAL' is not connected and ready in adb."
    [[ " ${DEVICE_IDS[*]} " == *" $ANDROID_SERIAL "* ]] || fail "Emulator '$ANDROID_SERIAL' is not connected and ready in adb."
    SERIAL="$ANDROID_SERIAL"
elif (( ${#DEVICE_IDS[@]} == 1 )); then
    SERIAL="${DEVICE_IDS[0]}"
elif (( ${#DEVICE_IDS[@]} > 1 )); then
    fail "More than one emulator is connected (${DEVICE_IDS[*]}). Set ANDROID_SERIAL explicitly."
else
    mkdir -p "$(dirname "$LOG_FILE")"
    printf 'Starting %s (cold boot, no saved snapshot)…\n' "$AVD_NAME"
    nohup "$EMULATOR" -avd "$AVD_NAME" -no-snapshot -no-boot-anim -crash-report-mode never \
        -gpu "$EMULATOR_GPU_MODE" -memory "$EMULATOR_MEMORY_MB" -cores "$EMULATOR_CORES" \
        >"$LOG_FILE" 2>&1 < /dev/null &
    EMULATOR_PID=$!
    "$ADB" wait-for-device
    SERIAL="$("$ADB" devices | awk '$1 ~ /^emulator-/ && $2 == "device" { print $1; exit }')"
    [[ -n "$SERIAL" ]] || fail "The emulator process $EMULATOR_PID did not register with adb. See $LOG_FILE."
fi

printf 'Waiting for Android boot on %s…\n' "$SERIAL"
for ((second = 0; second < BOOT_TIMEOUT_SECONDS; second++)); do
    BOOTED="$("$ADB" -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')"
    [[ "$BOOTED" == "1" ]] && break
    sleep 1
done
[[ "${BOOTED:-}" == "1" ]] || fail "Android did not finish booting in ${BOOT_TIMEOUT_SECONDS}s. Inspect the emulator and $LOG_FILE."
RUNNING_AVD="$("$ADB" -s "$SERIAL" emu avd name 2>/dev/null | sed -n '1p' | tr -d '\r')"
[[ "$RUNNING_AVD" == "$AVD_NAME" ]] || fail "Connected emulator is '$RUNNING_AVD', expected '$AVD_NAME'. Close it or set ANDROID_AVD_NAME to the intended AVD."

if [[ "${ANDROID_EMULATOR_TEST_DRY_RUN:-0}" == "1" ]]; then
    printf 'Preflight passed: %s is booted on %s. Debug is configured for local fixtures.\n' "$RUNNING_AVD" "$SERIAL"
    exit 0
fi

cleanup_test_runner() {
    local exit_code=$?
    trap - EXIT INT TERM
    "$ADB" -s "$SERIAL" shell am force-stop "$TEST_APP_ID" >/dev/null 2>&1 || true
    "$ADB" -s "$SERIAL" shell am force-stop "$APP_ID" >/dev/null 2>&1 || true
    exit "$exit_code"
}
trap cleanup_test_runner EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

printf 'Running instrumentation on %s with the isolated mock-backed qa build (Gradle workers: %s).\n' "$SERIAL" "$GRADLE_MAX_WORKERS"
cd "$REPO_ROOT"
./gradlew --no-daemon :app:connectedQaAndroidTest -Pandroid.injected.device.serial="$SERIAL" \
    --max-workers="$GRADLE_MAX_WORKERS" "$@" --console=plain
