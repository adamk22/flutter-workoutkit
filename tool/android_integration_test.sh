#!/usr/bin/env bash
# Runs the Health Connect tests on the connected emulator or device.
set -euo pipefail
cd "$(dirname "$0")/../example"

flutter build apk --debug

# Only takes effect on versions with training plans; the tests expect
# UNSUPPORTED_OS on older ones.
adb install -r build/app/outputs/flutter-apk/app-debug.apk
adb shell pm grant com.example.workoutkit_example \
  android.permission.health.WRITE_PLANNED_EXERCISE || true

flutter test integration_test/android_integration_test.dart

cd android
./gradlew :flutter_workoutkit:connectedDebugAndroidTest
