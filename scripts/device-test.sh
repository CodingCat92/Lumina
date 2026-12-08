#!/usr/bin/env bash
set -uo pipefail
./gradlew :app:connectedDebugAndroidTest
result=$?
mkdir -p app/build/device-screenshots
adb pull /sdcard/Android/data/it.lumina.app/files/tablet-adventure.png app/build/device-screenshots/ || true
exit "$result"
