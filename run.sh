#!/usr/bin/env bash
set -euo pipefail

ANDROID_DIR="$(cd "$(dirname "$0")/android" && pwd)"
WRAPPER_JAR="$ANDROID_DIR/gradle/wrapper/gradle-wrapper.jar"
GRADLEW="$ANDROID_DIR/gradlew"

cd "$ANDROID_DIR"

# Generate wrapper JAR if missing (binary not in repo)
if [[ ! -f "$WRAPPER_JAR" ]]; then
  echo "Gradle wrapper JAR missing — generating..."
  if ! command -v gradle &>/dev/null; then
    echo "ERROR: 'gradle' not on PATH. Install Gradle 8.6+ or open project in Android Studio."
    exit 1
  fi
  gradle wrapper --gradle-version 8.6
fi

chmod +x "$GRADLEW"

TASK="${1:-installDebug}"
echo "Running: ./gradlew $TASK"
"$GRADLEW" "$TASK"
