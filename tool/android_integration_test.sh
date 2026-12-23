#!/usr/bin/env bash
# Runs the Health Connect tests on the connected emulator or device.
set -euo pipefail
cd "$(dirname "$0")/../example"

# A test app that dies or never starts only shows up as a lost connection or a
# timeout, so say why.
print_device_log() {
  echo '--- Crashes'
  adb logcat -d -b crash -t 200
  echo '--- Flutter'
  adb logcat -d -b main -t 5000 | grep -iE ' flutter |FlutterJNI|FlutterLoader|Dart VM' | tail -n 50
  echo '--- Process starts and deaths'
  adb logcat -d -b events,system -t 20000 |
    grep -E 'workoutkit|am_(crash|anr|kill|low_memory|wtf)|lowmemorykiller' | tail -n 150
}
trap 'print_device_log || true' ERR

flutter build apk --debug

sdk=$(adb shell getprop ro.build.version.sdk | tr -d '\r')

# On old versions, Android sometimes boots with its default 16 MB heap instead
# of the emulator's 512 MB, and the system then dies of an OutOfMemoryError.
# Restarting Android makes it read the heap size again. Needs an emulator, for
# root access.
if [ -n "${CI:-}" ] && [ "$sdk" -lt 30 ]; then
  adb root
  adb wait-for-device
  adb shell 'stop; setprop sys.boot_completed 0; start'
  timeout 3m bash -c \
    'until [ "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1 ]; do sleep 1; done'
  adb shell input keyevent 82 # Unlocks the screen.
fi

# Only takes effect on versions with training plans; the tests expect
# UNSUPPORTED_OS on older ones.
adb install -r build/app/outputs/flutter-apk/app-debug.apk
adb shell pm grant com.example.workoutkit_example \
  android.permission.health.WRITE_PLANNED_EXERCISE || true

# Without a limit, this waits forever when the app doesn't start. Only in CI,
# since macOS has no `timeout`.
${CI:+timeout 10m} flutter test integration_test/android_integration_test.dart

# These call Health Connect directly, so they need a version that has it.
if [ "$sdk" -lt 34 ]; then
  exit 0
fi
cd android
./gradlew :flutter_workoutkit:connectedDebugAndroidTest
