#!/usr/bin/env bash
set -euo pipefail
# Keep the visual checkpoints for diagnosis even if a later assertion fails.
save_screens() {
  mkdir -p app/build/device-screenshots
  adb pull /sdcard/Pictures/LuminaTests/. app/build/device-screenshots/
}
trap 'save_screens || true' EXIT
# UI scenario uses a fresh installation. UTP removes this installation when done.
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=it.lumina.app.OnboardingTest,it.lumina.app.CinematicDesignTest,it.lumina.app.GuardianRenderTest,it.lumina.app.SoundIntegrationTest,it.lumina.app.KnowledgeTreeTest,it.lumina.app.TrailGuardianTest,it.lumina.app.GrimorioTest,it.lumina.app.ConstellationTest,it.lumina.app.AnswerFlowTest,it.lumina.app.BridgeVaultTest,it.lumina.app.GuidedImportTest
trap - EXIT
save_screens
# Exercise a real package replacement without uninstalling or clearing data.
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
mkdir -p app/build/upgrade-test
trap 'rm -f app/build/upgrade-test/*.apk' EXIT
curl -fLsS https://github.com/CodingCat92/Lumina/releases/download/v0.13.0-alpha/Lumina-0.13.0-alpha-debug.apk -o app/build/upgrade-test/before.apk
cp app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk app/build/upgrade-test/tests.apk
adb install -r app/build/upgrade-test/before.apk
adb install -r app/build/upgrade-test/tests.apk
run_phase() {
  adb shell am instrument -w -e class "it.lumina.app.UpgradePersistenceTest#$1" it.lumina.app.test/androidx.test.runner.AndroidJUnitRunner | tee "app/build/upgrade-test/$1.txt"
  grep -Fq 'OK (1 test)' "app/build/upgrade-test/$1.txt"
}
run_phase seedBeforeUpdate
./gradlew :app:assembleDebug
adb shell am force-stop it.lumina.app
adb install -r app/build/outputs/apk/debug/app-debug.apk
run_phase verifyAfterUpdate
# Android intentionally terminates instrumentation during clearApplicationUserData.
# Success is established by the independent verification phase, never by ignoring its exit status.
adb shell am instrument -w -e class "it.lumina.app.UpgradePersistenceTest#requestFactoryReset" it.lumina.app.test/androidx.test.runner.AndroidJUnitRunner > app/build/upgrade-test/requestFactoryReset.txt 2>&1 || true
run_phase verifyFactoryReset
# APK binaries are excluded from the uploaded test report.
rm app/build/upgrade-test/*.apk
