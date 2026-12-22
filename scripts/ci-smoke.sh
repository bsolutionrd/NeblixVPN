#!/usr/bin/env bash
# NeblixVPN CI startup smoke test.
# Runs the instrumented startup test on the emulator and always dumps the
# relevant logcat (crashes / ANR / our tags) so a failure carries evidence.
set -u

adb logcat -c || true

./gradlew :app:connectedFullpermFossDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=org.torproject.android.StartupSmokeTest
status=$?

echo "===== logcat (AndroidRuntime / ActivityManager / NeblixVPN tags) ====="
adb logcat -d -v time \
  AndroidRuntime:E ActivityManager:I ActivityTaskManager:I \
  OrbotActivity:D OrbotApp:D UpdateChecker:D Settings:E \
  PreferenceProvider:E '*:S' || true
echo "===== end logcat ====="

if [ "$status" -ne 0 ]; then
  echo "Startup smoke test FAILED with exit code $status"
else
  echo "Startup smoke test PASSED"
fi
exit "$status"
