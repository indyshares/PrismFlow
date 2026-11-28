#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

MODE="${1:-debug}"
GRADLE_CMD=""

if command -v gradle >/dev/null 2>&1; then
  GRADLE_CMD="gradle"
elif [ -x "./gradlew" ]; then
  GRADLE_CMD="./gradlew"
else
  # Check cached Gradle distributions (e.g. from Android Studio)
  FOUND_CACHED=$(find "$HOME/.gradle/wrapper/dists" -type f -name "gradle" 2>/dev/null | head -n 1 || true)
  if [ -n "$FOUND_CACHED" ] && [ -x "$FOUND_CACHED" ]; then
    GRADLE_CMD="$FOUND_CACHED"
  fi
fi

if [ -z "$GRADLE_CMD" ]; then
  echo "==============================================================" >&2
  echo "[PrismFlow] Gradle was not found on this machine." >&2
  echo "1. Open this folder in Android Studio -> Build -> Build APK(s)" >&2
  echo "2. Or install Gradle (brew install gradle / sdk install gradle)" >&2
  echo "==============================================================" >&2
  exit 1
fi

run_gradle_safe() {
  if "$GRADLE_CMD" "$@"; then
    return 0
  fi
  echo "[PrismFlow] Initial Gradle run failed; retrying cleanly without incremental/configuration cache..." >&2
  "$GRADLE_CMD" "$@" -Pkotlin.incremental=false --no-configuration-cache
}

print_artifact() {
  local dir="$1"
  local ext="$2"
  local found
  found=$(find "$dir" -maxdepth 2 -type f -name "*.${ext}" 2>/dev/null | head -n 1 || true)
  if [ -n "$found" ]; then
    local size_bytes
    size_bytes=$(wc -c < "$found" | tr -d ' ')
    echo "[PrismFlow] Built artifact: $found (${size_bytes} bytes)"
  else
    echo "[PrismFlow] Build completed. Output folder: $dir"
  fi
}

case "$MODE" in
  debug)
    echo "[PrismFlow] Building Debug APK..."
    run_gradle_safe :app:assembleDebug
    print_artifact "app/build/outputs/apk/debug" "apk"
    ;;
  release)
    echo "[PrismFlow] Building Release APK..."
    run_gradle_safe :app:assembleRelease
    print_artifact "app/build/outputs/apk/release" "apk"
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
    print_artifact "app/build/outputs/apk/debug" "apk"
    ;;
  clean)
    echo "[PrismFlow] Cleaning build outputs..."
    "$GRADLE_CMD" :app:clean
    ;;
  *)
    echo "Usage: ./build.sh [debug|release|bundle|test|verify|clean]"
    exit 1
    ;;
esac
