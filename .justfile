# Analyze, format-check and run every test suite.
check: analyze test test-ios

analyze:
  dart format --output=none --set-exit-if-changed lib test example/lib
  flutter analyze --fatal-infos

# Dart unit, model, channel and widget tests (plugin + example).
test:
  flutter test
  cd example && flutter test

# Swift unit tests against the shared JSON fixtures (needs Xcode).
test-ios:
  tool/ios_test.sh

# Integration tests on a booted simulator or connected device.
test-integration:
  cd example && flutter test integration_test/plugin_integration_test.dart

# Kotlin unit tests against the shared JSON fixtures (needs the Android SDK).
test-android:
  cd example && flutter build apk --config-only --debug
  cd example/android && ./gradlew :flutter_workoutkit:testDebugUnitTest

# Tests against Health Connect on a running Android 15+ emulator.
test-android-integration:
  tool/android_integration_test.sh

refresh-example:
  cd example && flutter clean && flutter pub get

start-example:
  cd example && flutter pub get && flutter run -t lib/main.dart --debug
