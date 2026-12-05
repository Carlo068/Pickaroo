#!/usr/bin/env bash
# Shared Android SDK/JDK discovery for Pickaroo's local test and emulator helpers.

pickaroo_android_sdk() {
  local candidate configured
  for candidate in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}"; do
    if [ -n "$candidate" ] && [ -d "$candidate/platform-tools" ]; then
      printf '%s\n' "$candidate"
      return 0
    fi
  done

  if [ -f local.properties ]; then
    configured="$(sed -n 's/^sdk\.dir=//p' local.properties | head -1 | sed 's/\\ / /g')"
    if [ -n "$configured" ] && [ -d "$configured/platform-tools" ]; then
      printf '%s\n' "$configured"
      return 0
    fi
  fi

  for candidate in "${HOME:-}/Library/Android/sdk" "${LOCALAPPDATA:-}/Android/Sdk"; do
    if [ -n "$candidate" ] && [ -d "$candidate/platform-tools" ]; then
      printf '%s\n' "$candidate"
      return 0
    fi
  done

  return 1
}

pickaroo_adb() {
  local sdk adb_name=adb
  case "$(uname -s 2>/dev/null || true)" in MINGW*|MSYS*|CYGWIN*) adb_name=adb.exe ;; esac
  if command -v "$adb_name" >/dev/null 2>&1; then
    command -v "$adb_name"
    return 0
  fi
  sdk="$(pickaroo_android_sdk 2>/dev/null || true)"
  if [ -n "$sdk" ] && [ -x "$sdk/platform-tools/$adb_name" ]; then
    printf '%s\n' "$sdk/platform-tools/$adb_name"
    return 0
  fi
  return 1
}

pickaroo_java_home() {
  local java_path
  if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    printf '%s\n' "$JAVA_HOME"
    return 0
  fi

  if [ "$(uname -s 2>/dev/null || true)" = Darwin ]; then
    for java_path in \
      "/Applications/Android Studio.app/Contents/jbr/Contents/Home"; do
      if [ -x "$java_path/bin/java" ]; then
        printf '%s\n' "$java_path"
        return 0
      fi
    done
    if command -v /usr/libexec/java_home >/dev/null 2>&1; then
      /usr/libexec/java_home
      return $?
    fi
  fi

  case "$(uname -s 2>/dev/null || true)" in
    MINGW*|MSYS*|CYGWIN*)
      java_path="${PROGRAMFILES:-C:/Program Files}/Android/Android Studio/jbr"
      if [ -x "$java_path/bin/java.exe" ] || [ -x "$java_path/bin/java" ]; then
        printf '%s\n' "$java_path"
        return 0
      fi
      ;;
  esac

  if command -v java >/dev/null 2>&1; then
    java_path="$(command -v java)"
    (cd "$(dirname "$java_path")/.." && pwd -P)
    return 0
  fi
  return 1
}

pickaroo_count_ready_devices() {
  "$1" devices | awk 'NR > 1 && $2 == "device" { count++ } END { print count + 0 }'
}
