#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

MODE="${1:-debug}"

# --- Locate Gradle: global install first, then PATH, wrapper, cached dist ---
GRADLE_CMD=""
if [ -n "${GRADLE_HOME:-}" ] && [ -x "$GRADLE_HOME/bin/gradle" ]; then
  GRADLE_CMD="$GRADLE_HOME/bin/gradle"
elif command -v gradle >/dev/null 2>&1; then
  GRADLE_CMD="$(command -v gradle)"
elif [ -x "./gradlew" ]; then
  GRADLE_CMD="./gradlew"
else
  FOUND_CACHED=$(find "$HOME/.gradle/wrapper/dists" -type f -name "gradle" 2>/dev/null | head -n 1 || true)
  if [ -n "$FOUND_CACHED" ] && [ -x "$FOUND_CACHED" ]; then
    GRADLE_CMD="$FOUND_CACHED"
  fi
fi

if [ -z "$GRADLE_CMD" ]; then
  echo "==============================================================" >&2
  echo "[PrismFlow] Gradle not found. Install Gradle globally and retry." >&2
  echo "  Windows : set GRADLE_HOME to your Gradle folder" >&2
  echo "  macOS/Linux: brew install gradle / sdk install gradle" >&2
  echo "==============================================================" >&2
  exit 1
fi

# --- Make sure Android SDK env vars exist ---
if [ -z "${ANDROID_HOME:-}" ] && [ -z "${ANDROID_SDK_ROOT:-}" ]; then
  for CANDIDATE in "$HOME/AppData/Local/Android/Sdk" "$HOME/Android/Sdk" "/opt/android-sdk"; do
    if [ -d "$CANDIDATE" ]; then
      export ANDROID_HOME="$CANDIDATE"
      export ANDROID_SDK_ROOT="$CANDIDATE"
      break
    fi
  done
else
  export ANDROID_HOME="${ANDROID_HOME:-$ANDROID_SDK_ROOT}"
  export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"
fi

VERSION=$(grep -E '^[[:space:]]*versionName[[:space:]]*=' app/build.gradle.kts \
  | head -n 1 \
  | sed -E 's/.*versionName[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/')

echo "[PrismFlow] Gradle : $GRADLE_CMD"
echo "[PrismFlow] SDK    : ${ANDROID_HOME:-<unset>}"
echo "[PrismFlow] Version: ${VERSION:-<unknown>}"

run_gradle_safe() {
  if "$GRADLE_CMD" "$@"; then
    return 0
  fi
  echo "[PrismFlow] Retrying without incremental/configuration cache..." >&2
  "$GRADLE_CMD" "$@" -Pkotlin.incremental=false --no-configuration-cache
}

print_artifact() {
  local dir="$1"
  local ext="$2"
  local found
  found=$(find "$dir" -maxdepth 2 -type f -name "*.$ext" 2>/dev/null | head -n 1 || true)
  if [ -n "$found" ]; then
    echo "[PrismFlow] Artifact: $found ($(wc -c < "$found" | tr -d ' ') bytes)"
  else
    echo "[PrismFlow] Build done. Output folder: $dir"
  fi
}

publish_apk() {
  local src="$1"
  if [ ! -f "$src" ]; then
    echo "[PrismFlow] APK not found: $src" >&2
    return 1
  fi
  local dir
  dir="$(dirname "$src")"
  local dest="$dir/prism-flow-$VERSION.apk"
  cp "$src" "$dest"
  echo "[PrismFlow] APK ready: $dest ($(wc -c < "$dest" | tr -d ' ') bytes)"
  if command -v sha256sum >/dev/null 2>&1; then
    echo "[PrismFlow] SHA256: $(sha256sum "$dest" | cut -d ' ' -f 1)"
  fi
}

case "$MODE" in
  debug)
    echo "[PrismFlow] Building Debug APK..."
    run_gradle_safe :app:assembleDebug
    publish_apk "app/build/outputs/apk/debug/app-debug.apk"
    ;;
  release)
    echo "[PrismFlow] Building Release APK..."
    run_gradle_safe :app:assembleRelease
    publish_apk "app/build/outputs/apk/release/app-release.apk"
    ;;
  bundle|aab)
    echo "[PrismFlow] Building Release App Bundle (.aab)..."
    run_gradle_safe :app:bundleRelease
    print_artifact "app/build/outputs/bundle/release" "aab"
    ;;
  test)
    echo "[PrismFlow] Running Unit & Robolectric Tests..."
    run_gradle_safe :app:testDebugUnitTest
    ;;
  verify|all)
    echo "[PrismFlow] Running Tests + Building Debug APK..."
    run_gradle_safe :app:testDebugUnitTest :app:assembleDebug
    publish_apk "app/build/outputs/apk/debug/app-debug.apk"
    ;;
  clean)
    echo "[PrismFlow] Cleaning build outputs..."
    "$GRADLE_CMD" :app:clean
    ;;
  *)
    echo "Usage: ./build.sh [debug|release|bundle|test|verify|clean]" >&2
    exit 1
    ;;
esac
