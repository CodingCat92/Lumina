#!/usr/bin/env bash
set -euo pipefail
# Keep the visual checkpoints for diagnosis even if a later assertion fails.
save_screens() {
  mkdir -p app/build/device-screenshots
  adb pull /sdcard/Pictures/LuminaTests/. app/build/device-screenshots/
}
trap 'save_screens || true' EXIT
# UI scenario uses a fresh installation. UTP removes this installation when done.
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=it.lumina.app.OnboardingTest,it.lumina.app.CinematicDesignTest,it.lumina.app.GuardianRenderTest,it.lumina.app.SoundIntegrationTest,it.lumina.app.KnowledgeTreeTest,it.lumina.app.TrailGuardianTest,it.lumina.app.GrimorioTest,it.lumina.app.ConstellationTest,it.lumina.app.AnswerFlowTest,it.lumina.app.BridgeVaultTest,it.lumina.app.GuidedImportTest,it.lumina.app.DuelUiTest,it.lumina.app.MatchingBoardTest,it.lumina.app.PictureTransferTest
trap - EXIT
save_screens
# Exercise a real package replacement without uninstalling or clearing data.
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
mkdir -p app/build/upgrade-test
# Build the previous version and its own test APK with the same signing
# configuration as this checkout. PRs receive only the runner's debug key.
# The historical test must call the repository API from its own revision.
previous_revision=99174578bfa19e009b145a129bc18d144695bb18
previous_dir=$(mktemp -d)
trap 'rm -rf "$previous_dir"' EXIT
if ! git cat-file -e "$previous_revision^{commit}" 2>/dev/null; then
  git fetch --no-tags --depth=1 origin "$previous_revision"
fi
git archive "$previous_revision" | tar -xf - -C "$previous_dir"
./gradlew -p "$previous_dir" :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r "$previous_dir/app/build/outputs/apk/debug/app-debug.apk"
adb install -r "$previous_dir/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
run_phase() {
  adb shell am instrument -w -e class "it.lumina.app.UpgradePersistenceTest#$1" it.lumina.app.test/androidx.test.runner.AndroidJUnitRunner | tee "app/build/upgrade-test/$1.txt"
  grep -Fq 'OK (1 test)' "app/build/upgrade-test/$1.txt"
}
run_phase seedBeforeUpdate
adb shell am force-stop it.lumina.app
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
run_phase verifyAfterUpdate
# Android intentionally terminates instrumentation during clearApplicationUserData.
# Success is established by the independent verification phase, never by ignoring its exit status.
adb shell am instrument -w -e class "it.lumina.app.UpgradePersistenceTest#requestFactoryReset" it.lumina.app.test/androidx.test.runner.AndroidJUnitRunner > app/build/upgrade-test/requestFactoryReset.txt 2>&1 || true
run_phase verifyFactoryReset
