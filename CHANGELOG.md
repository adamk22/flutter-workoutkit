# Changelog

## [1.2.1]

### Changed

- README: a section for apps that use flutter_workoutkit, with a link to submit yours.

## [1.2.0]

### Added

- **Beta Android support** (Android 14+), with the same Dart code as on iOS:
  - `WorkoutScheduler` saves custom, single goal and pacer workouts as [Health Connect training plans](https://developer.android.com/health-and-fitness/health-connect/features/training-plans), and lists and removes them.
  - `WorkoutKit.validate` reports what a training plan can't hold: zone and threshold alerts, and swim-bike-run workouts.
  - **A plan is only stored.** It waits in Health Connect until another app reads it, and nothing guides the user through it.
  - Apps opt in by declaring a permission. See "Android" in the README.
- Example app: an Android version with the Validate and Schedule tabs.
- README: a table of what works on iOS and Android, an FAQ, Android screenshots, and how to write one workout for both platforms.

### Changed

- On Android, calls that used to throw `MissingPluginException` now work or throw a `WorkoutkitException`: `UNSUPPORTED_PLATFORM` for previews, export/import, `markComplete` and `requestHealthPermissions`, and `UNSUPPORTED_OS` for scheduling below Android 14. The minimum Android version of your app doesn't change.

### Fixed

- The package didn't compile on Flutter 3.27, the oldest version it supports.
- On platforms other than iOS and Android, `WorkoutScheduler.isSupported` now returns `false`, and other calls throw a `WorkoutkitException` with `UNSUPPORTED_PLATFORM` instead of a `MissingPluginException`.
- iOS: a number too large for an integer, such as an absurd number of iterations, is now reported as `INVALID_ARGUMENT` instead of crashing the app.

## [1.1.1]

### Changed

- README: a sponsor note for [Beepo.dev](https://beepo.dev).

## [1.1.0]

### Added

- `WorkoutZones` (**iOS 27+ only**): read the person's preferred heart rate and cycling power zones from HealthKit with `isSupported`, `requestAuthorization` and `preferredZones`. New `WorkoutZoneConfiguration`, `WorkoutZone`, `WorkoutZoneType` and `WorkoutZoneSource` models. Needs the HealthKit capability and `NSHealthShareUsageDescription` in apps that use it, and an app built with Xcode 27. Nothing changes for apps that don't use it.
- `HeartRateZoneAlert.resolve`/`toRangeAlert` and `PowerZoneAlert.resolve`/`toRangeAlert` turn a zone number into the person's bpm or watt range.
- Example app: a "Zones (iOS 27)" tab.
- README: a "Workout zones" section with a new zones diagram.

### Changed

- CI adds an `xcode-27` job (iOS 27 SDK and simulator), so the zones code is compiled and tested, on pull requests, `main` and nightly. The CocoaPods lint stays on the Xcode 26 job.

## [1.0.1]

### Fixed

- A flaky iOS presenter test that timed out on cold CI simulators.
- `flutter analyze` failing on Flutter 3.47+, which deprecates `package:flutter/material.dart`.
- README images, which loaded from an external site that no longer serves them, now ship with the package.

### Changed

- README: new hero image, flow diagram and custom workout illustration, plus pub.dev screenshots.
- CI pins the Flutter version, runs one iOS job on pull requests and the full iOS matrix on `main` and nightly.

## [1.0.0]

First stable release. The public API now follows semantic versioning: breaking changes only in a new major version. Upgrading from 0.0.x? See the README's "Migrating from 0.0.x to 1.0.0" section.

### Breaking

- The minimum iOS version is now 17.0 in the podspec. Apps targeting older versions previously crashed with an unregistered platform view.
- `WorkoutAlert` is abstract, and `WorkoutAlert.fromJson` returns the concrete alert subclass.
- `IntervalBlock.type` is optional and deprecated. WorkoutKit never used it.
- Removed `WorkoutService`. It called a native method that didn't exist.
- `toJson()` omits null fields.
- `WorkoutPreviewButton` no longer shows the Apple logo. Use `sfSymbol` to add an icon.
- `PaceRangeAlert`/`PaceThresholdAlert` have a new API. They were not exported before.
- `sampleSingleGoalEnergyWorkout` now uses 500 kcal instead of 1000 small calories.
- Requires Flutter 3.27+. Tested with Flutter 3.47.7 (Dart 3.13).
- iOS sources moved from `ios/Classes` to `ios/flutter_workoutkit/Sources/flutter_workoutkit` for Swift Package Manager support.
- Dart sources moved to snake_case files and directories (`workout_alerts/`, `workout_parts/`, no `.class.dart`/`.enum.dart` suffixes). Only affects imports of `src/` files; the public import is unchanged.
- `WorkoutActivityType.dance` is deprecated (Apple deprecated `HKWorkoutActivityType.dance` in iOS 14) and is sent as `cardioDance`.

### Added

- `WorkoutKit.presentPreview(workout)` opens Apple's preview sheet from any Flutter UI and completes when it closes. `WorkoutPreviewButton` is unchanged.
- Structured validation issues: `WorkoutValidationResult.details` and `WorkoutkitException.validationIssues` give each problem a `WorkoutValidationIssueCode` and a path such as `blocks[0].steps[1]`.
- `==`, `hashCode` and `copyWith` on all workouts, steps, goals, intervals, alerts and scheduled workouts.
- WorkoutKit's `StateError` is reported as `WATCH_NOT_PAIRED` / `WORKOUT_APP_NOT_INSTALLED` (`WorkoutkitErrorCode`).
- `WorkoutKit` as the entry point name. `Workoutkit` keeps working as an alias.
- Swift Package Manager support, which Flutter now uses by default. CocoaPods is still supported.
- `WorkoutActivityType.cardioDance` and `socialDance`.
- `WorkoutScheduler`: `isSupported`, `authorizationState`, `requestAuthorization`, `schedule`, `scheduledWorkouts`, `remove`, `markComplete`, `removeAll`, `maxAllowedScheduledWorkoutCount`, plus the `ScheduledWorkout` model.
- `Workoutkit.validate`, which runs WorkoutKit's `supportsActivity`, `supportsGoal`, `supportsAlert` and `supportsActivityOrdering` checks.
- `Workoutkit.exportWorkout` / `importWorkout`, using WorkoutKit's `dataRepresentation`.
- The `poolSwimDistanceWithTime` goal (iOS 18).
- Pace alerts (`PaceRangeAlert`, `PaceThresholdAlert`) with a `PaceUnit` (per km or per mile).
- Named `WorkoutGoal` constructors: `.open()`, `.distance()`, `.time()`, `.energy()` and `.poolSwimDistanceWithTime()`.
- `Workout.fromJson`, which returns the right subclass, and an optional `Workout.id`.
- `WorkoutkitException` and `WorkoutkitErrorCode` for native errors.
- `WorkoutPreviewButton.sfSymbol` and `WorkoutPreviewButton.onError`.
- New samples: `sampleTempoPaceRun` and `samplePoolSwimIntervals`.
- Tests:
  - Shared JSON contract fixtures checked by both Dart and Swift tests, plus method channel and widget tests, Swift XCTests, integration tests, and GitHub Actions CI.
  - Regression suites: 0.0.11 source and JSON compatibility, sample goldens, a 300-workout seeded random corpus that must never crash WorkoutKit, simulated iOS 17.0 fallbacks, and a fake scheduler.

### Fixed

- The app crashed when WorkoutKit was given an unsupported workout (WorkoutKit traps). Workouts are now checked before they are built, and failures come back as `UNSUPPORTED_WORKOUT`.
- The app crashed on any malformed or incomplete workout JSON (force unwraps and `fatalError`). These now throw `INVALID_ARGUMENT`.
- `CadenceRangeAlert` didn't send its bounds, which crashed the native side.
- `fromJson` round-trips were broken:
  - `WorkoutAlertType.fromString` and `UnitSpeed.fromString` never matched.
  - Lists were decoded as `List<dynamic>`.
  - Alerts lost their subclass and values.
  - Integer JSON numbers failed `as double` casts.
- Time goals and pacer durations were truncated by integer division, so 90 s shown in minutes became 1 minute.
- Unknown alert types silently became heart rate zone 1.
- The preview button leaked a hosting view controller into the root view controller for every button.
- The preview button didn't update when its workout or style changed.
- Speed alert metrics no longer require iOS 17.4.
- `dart:io` is no longer imported, so the package compiles for web.
- `Color.value` deprecation warnings.
- `pod lib lint` warnings: missing license type and missing source.
- Native code compiles without warnings under complete strict-concurrency checking (Swift 6 readiness).

### Deprecated

- `Workoutkit.requestHealthPermissions` / `hasHealthPermissions`. WorkoutKit doesn't need HealthKit permissions.

## [0.0.11]

- BREAKING: Changed main import from `workoutkit.dart` to `flutter_workoutkit.dart`
- Added display string methods to all workout alert classes and enums

## [0.0.10]

- Added `toJson` and `fromJson` methods to all workout classes
- Added `iconData` property to `WorkoutActivityType` enum

## [0.0.9]

- Added `hasHealthPermissions` method to the Workoutkit class

## [0.0.8]

- Minor fixes

## [0.0.7]

## [0.0.6]

- Added basic customization options for `WorkoutPreviewButton` widget

## [0.0.5]

## [0.0.4]

- Minor fixes

## [0.0.3]

- Minor fixes

## [0.0.2]

- Minor fixes

## [0.0.1]

- Initial release of the Flutter WorkoutKit plugin.
