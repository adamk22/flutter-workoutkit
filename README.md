# flutter_workoutkit

<p align="center">
  <img src="doc/images/hero.svg" width="100%" alt="flutter_workoutkit: build workouts once in Dart, for the Workout app on Apple Watch and, in beta, for Health Connect on Android.">
</p>

[![pub points](https://img.shields.io/pub/points/flutter_workoutkit?color=2E8B57&label=pub%20points)](https://pub.dev/packages/flutter_workoutkit/score)
[![pub package](https://img.shields.io/pub/v/flutter_workoutkit.svg)](https://pub.dev/packages/flutter_workoutkit)
[![platform](https://img.shields.io/badge/platform-ios%20%7C%20android%20(beta)-blue.svg)](https://pub.dev/packages/flutter_workoutkit)
[![License: Apache 2.0](https://img.shields.io/badge/license-Apache%202.0-blue?style=flat-square)](https://opensource.org/licenses/Apache-2.0)

A Flutter plugin for Apple's [WorkoutKit](https://developer.apple.com/documentation/workoutkit). Use it to build custom workouts in Dart, then preview, validate, export and schedule them for the Workout app on Apple Watch.

> **Requirements:** iOS 17.0+ and an Apple Watch paired with the iPhone to actually run workouts. Pool swim goals and step names need iOS 18.0+. [Workout zones](#-workout-zones-ios-27-only) need iOS 27+ and HealthKit. [Android support](#-android-beta) is in beta: it saves workouts as Health Connect training plans on Android 14+.

> **Sponsored by [Beepo.dev](https://beepo.dev)** · Beepo delivers cards to your phone and brings back your taps and replies, so your apps and agents can ask a person and get an answer. [Try Beepo →](https://beepo.dev)

## 📦 Stability

1.0.0 is the first stable release; the API follows [semantic versioning](https://semver.org). Upgrading from 0.0.x? See the [migration guide](#-migrating-from-00x-to-100) and the [CHANGELOG](CHANGELOG.md). Please report issues and feature requests on [GitHub](https://github.com/adamk22/flutter-workoutkit).

## 🔑 Key Features

- **Four workout types:** custom interval workouts, single goal, pacer and swim-bike-run.
- **Goals:** distance, time, energy, open, and pool swim distance-within-time.
- **Alerts:** heart rate, cadence, power, speed and pace.
- **Preview** a workout in Apple's native sheet, from which the user adds it to their Watch, either from your own Flutter UI (`WorkoutKit.presentPreview`) or with a ready-made native button.
- **Schedule** workouts directly onto the Watch with `WorkoutScheduler`.
- **Validate** a workout against WorkoutKit's own rules before showing it, with structured issues (code and path) you can localize.
- **Value semantics:** all models support `==`, `hashCode` and `copyWith`.
- **Export and import** workouts in WorkoutKit's binary format.
- **Android (beta):** save workouts as Health Connect training plans with the same Dart code. See [what works where](#-what-works-where).
- **Workout zones (iOS 27+ only):** read the person's own heart rate and cycling power zones from HealthKit, and turn a zone alert into exact bpm or watts.

## 🧭 How it works

<p align="center">
  <img src="doc/images/flow.svg" width="100%" alt="Define a workout in Dart, validate it, then preview it, schedule it to the Apple Watch or (beta) to Health Connect on Android, or export it as data.">
</p>

## 📱 What works where

<p align="center">
  <img src="doc/images/platforms.svg" width="100%" alt="The same Dart call schedules a workout in the Workout app on Apple Watch, which guides the user, or saves it as a Health Connect training plan on Android, where nothing guides the user.">
</p>

| | iOS 17+ | Android 14+ (beta) |
|---|---|---|
| **After scheduling** | | |
| Guided workout on the watch | ✅ Workout app on Apple Watch | ❌ The plan is only stored in Health Connect |
| **Workouts** | | |
| `CustomWorkout`, `SingleGoalWorkout`, `PacerWorkout` | ✅ | ✅ |
| `SwimBikeRunWorkout` | ✅ | ❌ `unsupportedActivity` |
| **Goals** | | |
| Open, distance, time and energy | ✅ | ✅ |
| Pool swim distance within a time | ✅ iOS 18+ | ✅ |
| **Alerts** | | |
| Ranges: heart rate, cadence, power, speed, pace | ✅ | ✅ Without the `current`/`average` metric |
| Heart rate and power zones | ✅ | ❌ `unsupportedAlert` |
| Thresholds: cadence, power, speed, pace | ✅ | ❌ `unsupportedAlert` |
| **Features** | | |
| `WorkoutKit.validate` | ✅ WorkoutKit's rules | ✅ What a training plan can hold |
| Schedule, list and remove | ✅ | ✅ |
| `WorkoutScheduler.markComplete` | ✅ | ❌ Completed when a workout app records the plan |
| `presentPreview` | ✅ | ❌ `UNSUPPORTED_PLATFORM` |
| `WorkoutPreviewButton` | ✅ | ❌ Renders nothing |
| `exportWorkout`, `importWorkout` | ✅ | ❌ `UNSUPPORTED_PLATFORM`. Use `toJson`/`Workout.fromJson` |
| Reading the person's own zones (`WorkoutZones`) | ✅ iOS 27+ | ❌ `isSupported` is `false` |

On iOS, WorkoutKit also limits which activities, goals and alerts go together. `WorkoutKit.validate` tells you on both platforms.

## 🎥 Preview

<p align="center">
  <img src="screenshots/demo.gif" width="30%" alt="Demo: opening the WorkoutKit preview sheet from Flutter">
  &nbsp;
  <img src="screenshots/1.png" width="30%" alt="Preview sheet for a speed cycling workout">
  &nbsp;
  <img src="screenshots/2.png" width="30%" alt="Preview sheet for a 10K training run">
</p>

## 🌟 Apps using flutter_workoutkit

> **Built something with flutter_workoutkit? Get it featured here.** [Submit your app](https://github.com/adamk22/flutter-workoutkit/issues/new?title=Showcase%3A%20%3Cyour%20app%3E&body=%2A%2AApp%20name%3A%2A%2A%0A%2A%2AWhat%20it%20does%20%28one%20sentence%29%3A%2A%2A%0A%2A%2ALink%20%28App%20Store%2C%20Google%20Play%20or%20website%29%3A%2A%2A%0A%2A%2AHow%20it%20uses%20flutter_workoutkit%3A%2A%2A%0A%0AOptional%3A%20attach%20an%20icon%20or%20a%20screenshot.%0A) with its name, a link and one sentence about what it does, or open a pull request that adds it to this section.

## 📥 Installation

```yaml
dependencies:
  flutter_workoutkit: ^1.2.0
```

Set your iOS deployment target to **17.0** or higher in Xcode (Runner target → Minimum Deployments). If your app still uses CocoaPods, set it in `ios/Podfile` too:

```ruby
platform :ios, '17.0'
```

The plugin supports Swift Package Manager, which Flutter uses by default, and CocoaPods.

You don't need a HealthKit entitlement or HealthKit usage descriptions for previewing or scheduling. You only need them if you still call the deprecated `WorkoutKit.requestHealthPermissions`.

## 🚀 Quick start

```dart
import 'package:flutter_workoutkit/flutter_workoutkit.dart';

final tempoRun = CustomWorkout(
  activityType: WorkoutActivityType.running,
  location: WorkoutLocationType.outdoor,
  displayName: 'Tempo Run',
  warmup: WorkoutStep(
    goal: const WorkoutGoal.time(Duration(minutes: 10)),
    alert: HeartRateRangeAlert(lowerBound: 110, upperBound: 135),
  ),
  blocks: [
    IntervalBlock(iterations: 3, steps: [
      IntervalStep(
        purpose: IntervalStepPurpose.work,
        goal: const WorkoutGoal.distance(2, WorkoutGoalUnit.kilometers),
        alert: PaceRangeAlert(
          fastestPace: const Duration(minutes: 5),
          slowestPace: const Duration(minutes: 5, seconds: 30),
        ),
      ),
      IntervalStep(
        purpose: IntervalStepPurpose.recovery,
        goal: const WorkoutGoal.time(Duration(seconds: 90),
            unit: WorkoutGoalUnit.seconds),
      ),
    ]),
  ],
  cooldown: WorkoutStep(goal: const WorkoutGoal.time(Duration(minutes: 5))),
);

// 1. Let the user preview the workout and add it to their Watch from any
//    Flutter button:
FilledButton(
  onPressed: () => WorkoutKit.presentPreview(tempoRun),
  child: const Text('Add to Apple Watch'),
);

// 2. Or use the ready-made native button:
WorkoutPreviewButton(workout: tempoRun);

// 3. Or schedule it directly:
if (await WorkoutScheduler.requestAuthorization() ==
    SchedulerAuthorizationState.authorized) {
  await WorkoutScheduler.schedule(tempoRun, DateTime(2026, 10, 12, 7, 0));
}
```

There are more workouts in [`lib/src/samples`](lib/src/samples). The [example app](example/lib/main.dart) shows every feature: the native button and `presentPreview`, validation with structured issues, customizing a workout with `copyWith`, export/import and scheduling.

## 🏋️ Workouts

<p align="center">
  <img src="doc/images/custom-workout.svg" width="100%" alt="A CustomWorkout: an optional warmup, interval blocks of work and recovery steps repeated a number of times, and an optional cooldown.">
</p>

| Class | Description |
|---|---|
| `CustomWorkout` | An optional warmup, then `IntervalBlock`s of work/recovery `IntervalStep`s repeated `iterations` times, then an optional cooldown. |
| `SingleGoalWorkout` | One goal for the whole workout. Swimming takes a `swimmingLocation`; every other activity takes a `location`. |
| `PacerWorkout` | Cover a distance in a target time. |
| `SwimBikeRunWorkout` | Ordered multisport legs (`MultisportActivity`). |

Not every activity supports every workout type, goal or alert; for example, a pacer workout only supports a few activities. Check up front with [`WorkoutKit.validate`](#-validation).

**Pool swimming:** use a `CustomWorkout` with `activityType: swimming` and `location: indoor`. WorkoutKit does not accept pool swim goals in a `SingleGoalWorkout`.

## 🎯 Goals

| Constructor | Available on |
|---|---|
| `WorkoutGoal.open()` | iOS 17 |
| `WorkoutGoal.distance(5, WorkoutGoalUnit.kilometers)` (meters, kilometers, miles, yards) | iOS 17 |
| `WorkoutGoal.time(Duration(minutes: 30), unit: WorkoutGoalUnit.minutes)` | iOS 17 |
| `WorkoutGoal.energy(400)` (kilocalories by default) | iOS 17 |
| `WorkoutGoal.poolSwimDistanceWithTime(distance: 100, distanceUnit: WorkoutGoalUnit.meters, duration: Duration(minutes: 2))` | **iOS 18** |

Durations are sent exactly; `unit` only controls how the Watch displays them.

`WorkoutGoalUnit.calories` are *small* calories (1000 cal = 1 kcal). Most apps mean `kilocalories`.

## 🔔 Alerts

| Alert | Notes |
|---|---|
| `HeartRateZoneAlert(zone: 1–5)` | Uses the zones configured in the Workout app. On iOS 27+, [`WorkoutZones`](#-workout-zones-ios-27-only) shows them in bpm. |
| `HeartRateRangeAlert(lowerBound:, upperBound:)` | Beats per minute. |
| `CadenceRangeAlert` / `CadenceThresholdAlert` | Steps or revolutions per minute. |
| `PowerZoneAlert` / `PowerRangeAlert` / `PowerThresholdAlert` | Watts. The `average` metric needs iOS 17.4+. |
| `SpeedRangeAlert` / `SpeedThresholdAlert` | m/s, km/h, mph or knots, using the current or average speed. |
| `PaceRangeAlert(fastestPace:, slowestPace:)` / `PaceThresholdAlert(pace:)` | Time per km or per mile. |

WorkoutKit has no separate pace alert. Pace alerts are sent to the Watch as speed alerts, and the Watch shows them as pace. A workout read back from WorkoutKit (from the scheduler or `importWorkout`) therefore returns them as `SpeedRangeAlert`/`SpeedThresholdAlert` in m/s.

`WorkoutStep(displayName: ...)` names a step on the Watch on iOS 18+. On iOS 17 the name is ignored.

## 👀 Previewing workouts

Apple's preview sheet shows the workout and lets the user add it to the Workout app on their Apple Watch. There are two ways to open it.

### From your own UI: `WorkoutKit.presentPreview`

```dart
FilledButton(
  onPressed: () async {
    try {
      await WorkoutKit.presentPreview(tempoRun); // completes when the sheet closes
    } on WorkoutkitException catch (e) {
      // UNSUPPORTED_WORKOUT, UNSUPPORTED_OS, ALREADY_PRESENTING, NO_PRESENTER,
      // or UNSUPPORTED_PLATFORM when not on iOS.
      debugPrint('${e.code}: ${e.message}');
    }
  },
  child: const Text('Add to Apple Watch'),
)
```

Use any widget, gesture or flow, for example right after the user saves a workout in your app. Only one preview can be open at a time.

### Ready-made native button: `WorkoutPreviewButton`

`WorkoutPreviewButton` embeds a native button that opens the same sheet, with no extra code:

```dart
WorkoutPreviewButton(
  workout: tempoRun,
  buttonTitle: 'Add to Apple Watch',
  sfSymbol: 'applewatch',          // optional, no icon by default
  backgroundColor: Colors.black,
  foregroundColor: Colors.white,
  cornerRadiusSize: 10,
  buttonHeight: 54,
  fontSize: 16,
  fontWeight: FontWeight.w600,
  onError: (WorkoutkitException e) => debugPrint('${e.code}: ${e.message}'),
)
```

If the workout can't be built (for example, it's unsupported, or it uses a pool swim goal on iOS 17), the button renders empty and calls `onError`. Changing `workout` or any styling recreates the native view.

## ⌚ Scheduling to Apple Watch

```dart
if (!await WorkoutScheduler.isSupported()) return;

final state = await WorkoutScheduler.requestAuthorization(); // asks once
if (state != SchedulerAuthorizationState.authorized) return;

final scheduled = await WorkoutScheduler.schedule(tempoRun, DateTime(2026, 10, 12, 7, 0));
final all = await WorkoutScheduler.scheduledWorkouts();
await WorkoutScheduler.markComplete(scheduled);
await WorkoutScheduler.remove(scheduled);
await WorkoutScheduler.removeAll();
final max = await WorkoutScheduler.maxAllowedScheduledWorkoutCount();
```

Dates are local time with minute precision. Each scheduled workout has a plan `id` (a UUID). You can set your own `id` on any workout, or let WorkoutKit generate one.

## 🤖 Android (beta)

On Android 14+, `WorkoutScheduler` saves workouts as [training plans in Health Connect](https://developer.android.com/health-and-fitness/health-connect/features/training-plans), with the same Dart code as on iOS.

> **A plan is only stored.** On iOS, the Workout app picks up a scheduled workout and guides the user through it. Android has no such app: the plan waits in Health Connect until another app reads it. We know of no major watch or fitness app that does so today, so don't promise your users a guided workout on their watch.

### Setup

Only needed if you schedule on Android. In `android/app/src/main/AndroidManifest.xml`:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.health.WRITE_PLANNED_EXERCISE"/>

    <application ...>
        <!-- Opened from the permission dialog's privacy policy link. Without it,
             Android denies the permission. Point targetActivity at a screen
             that shows your privacy policy. -->
        <activity-alias
            android:name=".ViewPermissionUsageActivity"
            android:exported="true"
            android:targetActivity=".MainActivity"
            android:permission="android.permission.START_VIEW_PERMISSION_USAGE">
            <intent-filter>
                <action android:name="android.intent.action.VIEW_PERMISSION_USAGE"/>
                <category android:name="android.intent.category.HEALTH_PERMISSIONS"/>
            </intent-filter>
        </activity-alias>
    </application>
</manifest>
```

### One workout for both platforms

Use **range** alerts. A zone or threshold alert compiles, but Android rejects it at runtime. This workout runs on both, and so does the one in the Quick start:

```dart
final intervals = CustomWorkout(
  activityType: WorkoutActivityType.running,
  location: WorkoutLocationType.outdoor,
  displayName: '4 x 400 m',
  warmup: WorkoutStep(goal: const WorkoutGoal.time(Duration(minutes: 10))),
  blocks: [
    IntervalBlock(iterations: 4, steps: [
      IntervalStep(
        purpose: IntervalStepPurpose.work,
        goal: const WorkoutGoal.distance(400, WorkoutGoalUnit.meters),
        alert: HeartRateRangeAlert(lowerBound: 150, upperBound: 170),
      ),
      IntervalStep(
        purpose: IntervalStepPurpose.recovery,
        goal: const WorkoutGoal.time(Duration(seconds: 90)),
      ),
    ]),
  ],
  cooldown: WorkoutStep(goal: const WorkoutGoal.open()),
);

final result = await WorkoutKit.validate(intervals);
if (!result.isValid) return; // result.details says which step, and why

if (await WorkoutScheduler.isSupported() &&
    await WorkoutScheduler.requestAuthorization() ==
        SchedulerAuthorizationState.authorized) {
  await WorkoutScheduler.schedule(
      intervals, DateTime.now().add(const Duration(days: 1)));
}
```

<p align="center">
  <img src="screenshots/android-permission.png" width="30%" alt="Health Connect asks the user to allow the app to write training plans">
  &nbsp;
  <img src="screenshots/android-schedule.png" width="30%" alt="The example app on Android with a tempo run scheduled for 7:00">
  &nbsp;
  <img src="screenshots/android-health-connect.png" width="30%" alt="The same tempo run in Health Connect: warmup, three intervals with a pace range, and cooldown">
</p>

If your app thinks in heart rate zones, turn them into a range with your own zones. This is plain Dart, so it works on Android too:

```dart
const zones = WorkoutZoneConfiguration(
  type: WorkoutZoneType.heartRate,
  source: WorkoutZoneSource.app,
  zones: [
    WorkoutZone(index: 0, maximum: 125),
    WorkoutZone(index: 1, minimum: 125, maximum: 142),
    WorkoutZone(index: 2, minimum: 142, maximum: 156),
    WorkoutZone(index: 3, minimum: 156, maximum: 170),
    WorkoutZone(index: 4, minimum: 170),
  ],
);
final alert = HeartRateZoneAlert(zone: 3).toRangeAlert(zones); // 142–156 bpm
```

### Good to know

- After the user denies twice, Android no longer shows the permission dialog and `requestAuthorization` returns `denied` right away. Ask them to allow your app in the phone's settings, under Health Connect.
- Google Play also asks you to [declare why you use Health Connect data](https://developer.android.com/health-and-fitness/health-connect/publish). The plugin doesn't declare the permission itself, so apps that don't schedule on Android are not affected. Your `minSdk` doesn't change either: on versions without training plans, `WorkoutScheduler.isSupported()` returns `false`.
- Activities without a Health Connect type, such as archery, are saved as "other workout".
- Health Connect needs an end time, so the plugin estimates one from the goals.
- `scheduledWorkouts` returns the workouts exactly as you scheduled them. After the app is reinstalled, it rebuilds them from Health Connect as custom workouts in metric units.

## 💓 Workout zones (iOS 27+ only)

<p align="center">
  <img src="doc/images/zones.svg" width="100%" alt="WorkoutZones reads the person's heart rate zones from HealthKit, so HeartRateZoneAlert zone 3 resolves to their own range, 142 to 156 BPM.">
</p>

> **iOS 27 only.** This is the one feature that needs HealthKit. Everything else in the plugin works without it, and apps that don't call `WorkoutZones` need no changes.

iOS 27 added heart rate and cycling power zones to HealthKit. `WorkoutZones` reads the person's preferred zones: the ones they set in Health settings, or the ones the system calculated.

**Setup** (in your app, only if you use `WorkoutZones`):

1. Enable the **HealthKit** capability for your app target in Xcode.
2. Add `NSHealthShareUsageDescription` to `Info.plist`, e.g. *"Shows your heart rate zones when you build a workout."*
3. Build with **Xcode 27 or later**. Apps built with an older Xcode compile fine, but `isSupported` is `false`.

```dart
if (!await WorkoutZones.isSupported()) return; // false below iOS 27

await WorkoutZones.requestAuthorization(); // heart rate and cycling power
final zones = await WorkoutZones.preferredZones(WorkoutZoneType.heartRate);
if (zones == null) return; // no zones yet (e.g. no age or heart rate data)

for (final zone in zones.zones) {
  print('Zone ${zone.number}: ${zone.minimum ?? '…'}–${zone.maximum ?? '…'} bpm');
}

// What "zone 3" means for this person, in bpm:
final alert = HeartRateZoneAlert(zone: 3);
final range = alert.toRangeAlert(zones); // HeartRateRangeAlert(142–156), or null
zones.zoneFor(150)?.number;              // 3
```

- `preferredZones` returns `null` when the person has no zones for that metric. Cycling power zones need a functional threshold power in Health.
- The first zone has no `minimum` and the last has no `maximum`, so `toRangeAlert` returns `null` for them. Thresholds are in bpm (`WorkoutZoneType.heartRate`) or watts (`WorkoutZoneType.cyclingPower`).
- HealthKit can have 3 to 9 zones, while `HeartRateZoneAlert` accepts zones 1 to 5. A zone the configuration doesn't have resolves to `null`.
- `PowerZoneAlert` has the same `resolve` and `toRangeAlert` helpers for cycling power zones.
- You don't need `WorkoutZones` for zone alerts to work on the Watch. The Workout app already uses the person's zones. Use it to show real numbers in your own UI.
- Below iOS 27 the calls throw `UNSUPPORTED_OS`. A missing capability or usage description throws `HEALTH_PERMISSION_ERROR` instead of crashing.

## ✅ Validation

WorkoutKit **crashes the app** when it is given an unsupported combination, such as an activity a pacer workout doesn't support or a goal that isn't valid for the activity. The plugin runs WorkoutKit's `supports…` checks before building every workout and turns failures into errors. You can also run the checks yourself:

```dart
final result = await WorkoutKit.validate(workout);
if (!result.isValid) {
  for (final issue in result.details) {
    // e.g. unsupportedGoal at blocks[0].steps[1]
    print('${issue.code.name} at ${issue.path}: ${issue.message}');
  }
}
```

Each `WorkoutValidationIssue` has a `code` (`unsupportedActivity`, `unsupportedGoal`, `unsupportedAlert`, `unsupportedActivityOrdering`, `missingBlocks`, `missingActivities`, `unsupportedOS` or `invalidWorkout`) and a `path` into the workout, such as `activityType`, `goal` or `blocks[0].steps[1]`. Use them to show your own (localized) messages or to highlight the step that's wrong. `result.issues` holds the English messages.

The same issues are available on errors: `WorkoutkitException.validationIssues`.

## 🧩 Working with workouts

All models compare by value and can be copied with changes:

```dart
final longer = tempoRun.copyWith(
  displayName: 'Long Tempo Run',
  blocks: [tempoRun.blocks.first.copyWith(iterations: 5)],
);

longer == tempoRun;                                         // false
Workout.fromJson(tempoRun.toJson()) == tempoRun;            // true
{HeartRateZoneAlert(zone: 2), HeartRateZoneAlert(zone: 2)}; // a set of one
```

`copyWith` can't set a nullable field back to `null`; create a new object for that.

## 📦 Export / import

```dart
final Uint8List data = await WorkoutKit.exportWorkout(workout); // WorkoutKit's dataRepresentation
final Workout copy = await WorkoutKit.importWorkout(data);
```

## ⚠️ Error handling

Native failures are thrown as `WorkoutkitException`, which has a `code`, a `message` and, for some codes, `details`:

| `code` | Meaning |
|---|---|
| `INVALID_ARGUMENT` | The workout JSON was malformed (a bug: please report it). |
| `UNSUPPORTED_WORKOUT` | WorkoutKit (or Health Connect) doesn't support this activity/goal/alert combination. See `validationIssues`. |
| `UNSUPPORTED_OS` | The feature needs a newer iOS version, or scheduling needs Android 14+. See `validationIssues`. |
| `NOT_FOUND` | No scheduled workout matched the given id and date. |
| `SERIALIZATION_ERROR` | Export or import failed. |
| `ALREADY_PRESENTING` | `presentPreview` was called while a preview is open. |
| `NO_PRESENTER` | `presentPreview` found no visible screen to present from. |
| `UNSUPPORTED_PLATFORM` | Not available on this platform. See [what works where](#-what-works-where). |
| `WATCH_NOT_PAIRED` | WorkoutKit reported that no Apple Watch is paired. |
| `WORKOUT_APP_NOT_INSTALLED` | WorkoutKit reported that the Workout app isn't installed on the Watch. |
| `HEALTH_PERMISSION_ERROR` | `WorkoutZones` (iOS 27): the HealthKit capability or `NSHealthShareUsageDescription` is missing, or HealthKit refused access. On Android: `WRITE_PLANNED_EXERCISE` is not declared or not granted. |
| `UNKNOWN` | Any other native error; see `message`. |

## ❓ FAQ

**Does a scheduled workout start on the user's watch?**
On Apple Watch, it appears in the Workout app and the user starts it there. On Android, no: the plan waits in Health Connect until another app reads it, and we know of no major watch or fitness app that does.

**Can I use one codebase for iOS and Android?**
Yes. The models, `validate` and `WorkoutScheduler` are the same. Use range alerts, call `validate` before scheduling, and show your own preview on Android. Avoid text such as "Add to Apple Watch" there.

**My workout is valid on iOS but not on Android. Why?**
It probably has a zone or threshold alert, or it is a `SwimBikeRunWorkout`. Health Connect can't store those. `result.details` names the step. See [One workout for both platforms](#one-workout-for-both-platforms).

**Which Android versions work?**
Scheduling needs Android 14 or later with current system updates. On older versions your app still runs, and `WorkoutScheduler.isSupported()` returns `false`.

**`requestAuthorization` returns `denied` on Android without asking. Why?**
The `VIEW_PERMISSION_USAGE` activity is missing from your manifest, or the user has already denied twice. See [Setup](#setup).

**Should I ask again after `denied` on Android?**
Yes, when the user chooses to schedule again. `denied` can also mean they closed the dialog with Back, and Android may still show it once more.

**The user travelled to another time zone. When is the workout?**
On Android, `scheduledWorkouts` keeps returning the local time you scheduled, such as 07:00. Health Connect stores a fixed moment, so its own screen shows that moment in the new time zone. Remove the workout and schedule it again to move it.

**I only use iOS. Does Android support change anything for me?**
No. The plugin adds no permissions to your Android app and doesn't raise its `minSdk`.

**Do I need HealthKit?**
Only for [`WorkoutZones`](#-workout-zones-ios-27-only). Previewing and scheduling don't need it.

**Can I read the results of a finished workout?**
No, this plugin only plans workouts. Read results from HealthKit or Health Connect with a package made for that.

**Why does Health Connect show my 90-second step as "1m"?**
Its screen leaves out the seconds. The plan holds the full 90 seconds.

**How well is Android tested?**
Automatically on Android 15 and 16 emulators, and by hand on Android 17. Not yet on a physical phone or on Android 14, which is one reason it's in beta. Please [report](https://github.com/adamk22/flutter-workoutkit/issues) what you find.

## 🔁 Migrating from 0.0.x to 1.0.0

- **iOS 17.0 is now the minimum.** The podspec requires it, so CocoaPods rejects apps that target an older version. Previously the button crashed on iOS 16.
- **The entry point is now `WorkoutKit`.** `Workoutkit` still works: it's an alias, not deprecated.
- **HealthKit is no longer required.** `WorkoutKit.requestHealthPermissions` and `hasHealthPermissions` are deprecated. Use `WorkoutScheduler.requestAuthorization` instead, and remove the HealthKit capability if nothing else in your app uses it.
- **`IntervalBlock.type` is deprecated and optional.** WorkoutKit never used it; set `IntervalStep.purpose` instead.
- **`WorkoutAlert` is now abstract.** `WorkoutAlert.fromJson` returns the concrete subclass.
- **`WorkoutService` was removed.** It called a native method that never existed.
- **`WorkoutActivityType.dance` is deprecated.** Use `cardioDance` or `socialDance`.
- **`toJson()` omits null fields.**
- **`sampleSingleGoalEnergyWorkout` now uses 500 kilocalories** instead of 1000 small calories.
- **The `WorkoutPreviewButton` no longer shows the Apple logo by default.** Pass `sfSymbol` to show an icon.
- **The `PaceRangeAlert`/`PaceThresholdAlert` API changed.** It was never exported before.

## 🧪 Development

See [CONTRIBUTING.md](CONTRIBUTING.md). Running `just check` runs the analyzer, the Dart tests and the Swift tests.

## 🚧 Roadmap

- ✅ `WorkoutPreviewButton` for previewing workouts, with customization
- ✅ `WorkoutKit.presentPreview` to open the preview from any Flutter UI
- ✅ Structured validation issues
- ✅ Value equality and `copyWith` on all models
- ✅ `WorkoutScheduler` and scheduled workout plans
- ✅ `poolSwimDistanceWithTime` goals
- ✅ Pace alerts
- ✅ Validation, export and import
- ✅ Graceful errors instead of native crashes
- ✅ Tests (Dart, Swift and integration)
- ✅ Swift Package Manager support (CocoaPods still works)
- ✅ Workout zones from HealthKit (iOS 27+)
- ❌ macOS support (WorkoutKit's scheduler and preview exist on macOS 15)
- ✅ Beta Android support (Health Connect training plans)
- ❌ Guided workouts on Android

## 📝 License

This project is licensed under the Apache License 2.0. See the [LICENSE](LICENSE) file for details.

## 📧 Contact

For questions or feedback, please contact me at a@adamkramer.dev

## 💰 Buy me a coffee

If you find this plugin useful, please consider buying me a coffee:

<a href="https://buymeacoffee.com/admkrmr"><img src="screenshots/coffee.png" width="200" alt="Buy me a coffee"></a>
