#!/usr/bin/env bash
set -euo pipefail

chmod +x gradlew
export GRADLE_OPTS="-Xmx6g -Dorg.gradle.daemon=false"

echo "=== Discovering BaselineProfile tasks ==="
ALL_TASKS=$(./gradlew :TMessagesProj:tasks :baselineprofile:tasks --all --stacktrace)
echo "$ALL_TASKS" | grep -iE "baselineprofile|nonminifiedrelease" || true

TARGET_TASK=$(echo "$ALL_TASKS" | grep -oE 'generate[A-Za-z0-9_]*BaselineProfile' | grep -i 'Lite' | grep -i 'X64' | head -n 1 || true)

if [ -n "$TARGET_TASK" ]; then
  echo "=== Running :TMessagesProj:${TARGET_TASK} ==="
  ./gradlew ":TMessagesProj:${TARGET_TASK}" --stacktrace
else
  echo "=== Running :baselineprofile:connectedLiteX64NonMinifiedReleaseAndroidTest ==="
  ./gradlew :baselineprofile:connectedLiteX64NonMinifiedReleaseAndroidTest --stacktrace
fi

mkdir -p TMessagesProj/src/main/baselineProfiles
find TMessagesProj/build TMessagesProj/src baselineprofile/build -type f \( -name "*baseline-prof*.txt" -o -name "*startup-prof*.txt" \) -print0 | while IFS= read -r -d '' file; do
  case "$file" in
    TMessagesProj/src/main/baselineProfiles/*) ;;
    *) cp -fv "$file" TMessagesProj/src/main/baselineProfiles/ ;;
  esac
done
