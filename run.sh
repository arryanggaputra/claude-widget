#!/usr/bin/env bash
#
# run.sh — Build and install ClaudeWidget on a connected device/emulator.
#
# Usage:
#   ./run.sh              Build debug APK, install, and launch
#   ./run.sh build        Build debug APK only (no install)
#   ./run.sh install      Install previously built APK
#   ./run.sh clean        Clean build outputs
#   ./run.sh cache        Clear all caches (Gradle, build, and optionally device)
#   ./run.sh release      Build release APK
#   ./run.sh logs         Stream ClaudeWidget debug logs (Ctrl+C to stop)
#   ./run.sh logs clear   Clear logs then stream
#
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_DIR="$SCRIPT_DIR/android"
cd "$ANDROID_DIR"

# ── Gradle wrapper ───────────────────────────────────────────────────
WRAPPER_JAR="gradle/wrapper/gradle-wrapper.jar"
if [ ! -f "$WRAPPER_JAR" ]; then
    echo "Gradle wrapper JAR missing — generating..."
    if ! command -v gradle &>/dev/null; then
        echo "ERROR: 'gradle' not on PATH. Install Gradle 8.6+ or open project in Android Studio."
        exit 1
    fi
    gradle wrapper --gradle-version 8.6
fi
chmod +x gradlew

# ── Resolve Android SDK ──────────────────────────────────────────────
if [ -z "${ANDROID_HOME:-}" ]; then
    if [ -d "$HOME/Android/Sdk" ]; then
        export ANDROID_HOME="$HOME/Android/Sdk"
    elif [ -d "$HOME/Library/Android/sdk" ]; then
        export ANDROID_HOME="$HOME/Library/Android/sdk"
    else
        echo "ERROR: ANDROID_HOME not set and SDK not found in default locations."
        echo "       Set ANDROID_HOME to your Android SDK path and retry."
        exit 1
    fi
fi
export ANDROID_SDK_ROOT="$ANDROID_HOME"

# ── Resolve Java ─────────────────────────────────────────────────────
if ! command -v java &>/dev/null; then
    echo "ERROR: java not found. Install JDK 17+ and ensure it is on PATH."
    exit 1
fi

# ── Constants ────────────────────────────────────────────────────────
APP_ID="co.swipey.claudewidget"
MAIN_ACTIVITY="${APP_ID}.MainActivity"
APK_DEBUG="app/build/outputs/apk/debug/app-debug.apk"
APK_RELEASE="app/build/outputs/apk/release/app-release-unsigned.apk"
ADB="${ANDROID_HOME}/platform-tools/adb"
[ ! -x "$ADB" ] && ADB="adb"

# ── Helper functions ─────────────────────────────────────────────────
print_header() {
    echo ""
    echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
    echo "  $1"
    echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
}

check_device() {
    local devices
    devices=$("$ADB" devices 2>/dev/null | grep -w "device" | grep -v "List" || true)
    if [ -z "$devices" ]; then
        echo "WARNING: No device/emulator connected."
        echo "         Connect a device or start an emulator, then re-run."
        return 1
    fi
    local count
    count=$(echo "$devices" | wc -l)
    echo "Found $count device(s):"
    echo "$devices" | sed 's/^/  /'
    return 0
}

do_build() {
    local variant="${1:-debug}"
    print_header "Building $variant APK"
    local first_char="$(echo "${variant:0:1}" | tr '[:lower:]' '[:upper:]')"
    local variant_cap="${first_char}${variant:1}"
    ./gradlew "app:assemble${variant_cap}" --warning-mode=all
    if [ "$variant" = "debug" ]; then
        echo "APK: $APK_DEBUG"
    else
        echo "APK: $APK_RELEASE"
    fi
    echo "Build complete."
}

do_install() {
    print_header "Installing on device"
    if ! check_device; then
        exit 1
    fi
    if [ ! -f "$APK_DEBUG" ]; then
        echo "Debug APK not found. Building first..."
        do_build debug
    fi
    "$ADB" install -r "$APK_DEBUG"
    echo "Installed."
}

do_launch() {
    print_header "Launching app"
    "$ADB" shell am start -n "${APP_ID}/${MAIN_ACTIVITY}" \
        -a android.intent.action.MAIN \
        -c android.intent.category.LAUNCHER
    echo "Launched ${APP_ID}"
}

do_clean() {
    print_header "Cleaning"
    ./gradlew clean
    echo "Clean complete."
}

do_clear_cache() {
    print_header "Clearing all caches"

    echo "→ Running Gradle clean..."
    ./gradlew clean --quiet

    if [ -d ".gradle" ]; then
        echo "→ Removing .gradle directory..."
        rm -rf .gradle
    fi

    echo "→ Removing build directories..."
    find . -type d -name "build" -exec rm -rf {} + 2>/dev/null || true

    echo "→ Stopping Gradle daemons..."
    ./gradlew --stop 2>/dev/null || true

    if check_device >/dev/null 2>&1; then
        echo "→ Clearing app cache on device..."
        "$ADB" shell pm clear "$APP_ID" 2>/dev/null || echo "  (app not installed on device)"
    fi

    echo ""
    echo "✓ Cache cleared. Next build will take longer as caches rebuild."
}

CW_TAGS="ClaudeWidget AuthRepo AnthropicClient UsageRepo UsageWidget WidgetWorker"

do_logs() {
    if ! check_device; then
        exit 1
    fi
    local clear_first="${1:-}"
    if [ "$clear_first" = "clear" ]; then
        "$ADB" logcat -c
        echo "Logs cleared."
    fi
    print_header "Streaming ClaudeWidget logs (Ctrl+C to stop)"
    echo "Tags: $CW_TAGS"
    echo ""
    local filter=""
    for tag in $CW_TAGS; do
        filter="$filter $tag:V"
    done
    exec "$ADB" logcat $filter *:S
}

# ── Main ─────────────────────────────────────────────────────────────
CMD="${1:-run}"

case "$CMD" in
    build)
        do_build debug
        ;;
    release)
        do_build release
        ;;
    install)
        do_install
        ;;
    clean)
        do_clean
        ;;
    cache|clear-cache)
        do_clear_cache
        ;;
    logs)
        do_logs "${2:-}"
        ;;
    run|"")
        do_build debug
        do_install
        do_launch
        ;;
    *)
        echo "Usage: $0 {run|build|install|clean|cache|release|logs [clear]}"
        exit 1
        ;;
esac
