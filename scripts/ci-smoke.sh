#!/usr/bin/env bash
# NeblixVPN CI startup smoke test.
# Builds the foss debug APK + test APK, installs both on the emulator and
# runs ONLY StartupSmokeTest via `am instrument -e class ...`.
# (connectedAndroidTest with the AndroidX Test Orchestrator ignored the
# class filter and ran every androidTest, including the Screengrab
# screenshot tests, hanging the job for 30+ minutes.)
# Logcat is always dumped at the end so a failure carries evidence.
set -u

TEST_CLASS="org.torproject.android.StartupSmokeTest"
BUILD_TIMEOUT="15m"
INSTRUMENT_TIMEOUT="5m"

dump_logcat() {
  echo "===== logcat (AndroidRuntime / ActivityManager / NeblixVPN tags) ====="
  adb logcat -d -v time \
    AndroidRuntime:E ActivityManager:I ActivityTaskManager:I \
    OrbotActivity:D OrbotApp:D UpdateChecker:D Settings:E \
    PreferenceProvider:E '*:S' || true
  echo "===== end logcat ====="
}
trap dump_logcat EXIT

adb logcat -c || true

echo "===== Building app + test APKs (timeout $BUILD_TIMEOUT) ====="
timeout --signal=TERM --kill-after=30s "$BUILD_TIMEOUT" \
  ./gradlew :app:assembleFullpermFossDebug \
            :app:assembleFullpermFossDebugAndroidTest
status=$?
if [ "$status" -ne 0 ]; then
  echo "Startup smoke test FAILED: build exit code $status"
  exit "$status"
fi

# Prefer the x86_64 split (emulator arch); fall back to the universal APK.
APP_APK="$(ls app/build/outputs/apk/fullpermFoss/debug/*x86_64*.apk 2>/dev/null | head -n 1)"
if [ -z "$APP_APK" ]; then
  APP_APK="$(ls -S app/build/outputs/apk/fullpermFoss/debug/*.apk | head -n 1)"
fi
TEST_APK="$(ls app/build/outputs/apk/androidTest/fullpermFoss/debug/*.apk | head -n 1)"
echo "App APK:  $APP_APK"
echo "Test APK: $TEST_APK"

adb install -r -t "$APP_APK" || { echo "FAILED: app install"; exit 1; }
adb install -r -t "$TEST_APK" || { echo "FAILED: test install"; exit 1; }

TEST_PKG="$(adb shell pm list packages | tr -d '\r' | sed 's/^package://' \
  | grep -E '^com\.neblixvpn\.app(\.debug)?\.test$' | head -n 1)"
if [ -z "$TEST_PKG" ]; then
  echo "FAILED: test package not found"
  adb shell pm list packages | grep -i neblix || true
  exit 1
fi
echo "Test package: $TEST_PKG"

echo "===== Running ONLY $TEST_CLASS (timeout $INSTRUMENT_TIMEOUT) ====="
OUT="$(mktemp)"
timeout --signal=TERM --kill-after=15s "$INSTRUMENT_TIMEOUT" \
  adb shell am instrument -w -r \
    -e class "$TEST_CLASS" \
    "$TEST_PKG/androidx.test.runner.AndroidJUnitRunner" | tee "$OUT"
status=${PIPESTATUS[0]}

# `am instrument` exits 0 even when tests fail; judge by its output.
if [ "$status" -eq 124 ] || [ "$status" -eq 137 ]; then
  echo "Startup smoke test FAILED: timed out after $INSTRUMENT_TIMEOUT"
  exit 1
fi
if grep -q '^OK (' "$OUT"; then
  echo "Startup smoke test PASSED"
  exit 0
fi
echo "Startup smoke test FAILED (instrument exit code $status)"
exit 1
