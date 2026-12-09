#!/usr/bin/env bash
set -euo pipefail
# UI scenario uses a fresh installation. UTP removes this installation when done.
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=it.lumina.app.OnboardingTest
# Exercise a real package replacement without uninstalling or clearing data.
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
mkdir -p app/build/upgrade-test
trap 'rm -f app/build/upgrade-test/*.apk' EXIT
cp app/build/outputs/apk/debug/app-debug.apk app/build/upgrade-test/before.apk
cp app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk app/build/upgrade-test/tests.apk
adb install -r app/build/upgrade-test/before.apk
adb install -r app/build/upgrade-test/tests.apk
run_phase() {
  adb shell am instrument -w -e class "it.lumina.app.UpgradePersistenceTest#$1" it.lumina.app.test/androidx.test.runner.AndroidJUnitRunner | tee "app/build/upgrade-test/$1.txt"
  grep -q 'OK \(1 test\)' "app/build/upgrade-test/$1.txt"
}
run_phase seedBeforeUpdate
./gradlew :app:assembleDebug -PluminaVersionCode=4
adb shell am force-stop it.lumina.app
adb install -r app/build/outputs/apk/debug/app-debug.apk
run_phase verifyAfterUpdate
# APK binaries are excluded from the uploaded test report.
rm app/build/upgrade-test/*.apk
