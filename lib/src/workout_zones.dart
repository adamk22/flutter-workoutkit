import 'package:flutter/foundation.dart';

import 'classes/index.dart';
import 'enums/index.dart';
import 'workoutkit_exception.dart';
import 'workoutkit_platform_interface.dart';

/// Reads the person's preferred heart rate and cycling power zones from
/// HealthKit. **iOS 27+ only.**
///
/// Unlike the rest of this plugin, zones need HealthKit. Apps that use this
/// class must:
///
/// - enable the HealthKit capability (entitlement) for the app target, and
/// - add `NSHealthShareUsageDescription` to `Info.plist`.
///
/// Check [isSupported] first: it is `false` below iOS 27, on devices without
/// Health data (some iPads), and in apps built with Xcode older than 27.
/// The other methods then throw a [WorkoutkitException] with code
/// [WorkoutkitErrorCode.unsupportedOS].
///
/// ```dart
/// if (await WorkoutZones.isSupported()) {
///   await WorkoutZones.requestAuthorization();
///   final zones = await WorkoutZones.preferredZones(WorkoutZoneType.heartRate);
///   final range = HeartRateZoneAlert(zone: 3).toRangeAlert(zones!);
/// }
/// ```
abstract final class WorkoutZones {
  static WorkoutkitPlatform get _platform => WorkoutkitPlatform.instance;

  static bool get _isIOS =>
      !kIsWeb && defaultTargetPlatform == TargetPlatform.iOS;

  static void _checkPlatform() {
    if (!_isIOS) {
      throw const WorkoutkitException(
        WorkoutkitErrorCode.unsupportedPlatform,
        'Workout zones are only available on iOS',
      );
    }
  }

  /// Whether this device and build can read workout zones: iOS 27+, Health
  /// data available, and the app built with the iOS 27 SDK (Xcode 27+).
  ///
  /// Always `false` on other platforms.
  static Future<bool> isSupported() async =>
      _isIOS && await _platform.zonesIsSupported();

  /// Asks the person for read access to their workouts and to the Health
  /// data behind [types] (heart rate and/or cycling power). HealthKit shows
  /// its sheet only for types not asked about before.
  ///
  /// Completes when the person has answered. HealthKit doesn't tell apps
  /// whether read access was granted; if it wasn't, [preferredZones] returns
  /// `null` or throws [WorkoutkitErrorCode.healthPermission].
  ///
  /// Throws [WorkoutkitErrorCode.healthPermission] when the HealthKit
  /// capability or `NSHealthShareUsageDescription` is missing.
  static Future<void> requestAuthorization({
    Set<WorkoutZoneType> types = const {
      WorkoutZoneType.heartRate,
      WorkoutZoneType.cyclingPower,
    },
  }) async {
    _checkPlatform();
    if (types.isEmpty) {
      throw ArgumentError.value(types, 'types', 'must not be empty');
    }
    return _platform.zonesRequestAuthorization(types);
  }

  /// The person's preferred zones for [type]: the ones they set in Health
  /// settings, otherwise the ones the system calculated.
  ///
  /// Returns `null` if no zones exist for [type], for example when no
  /// heart rate data or age is known, or for cycling power when no
  /// functional threshold power is set.
  ///
  /// Call [requestAuthorization] first. Wraps HealthKit's
  /// `HKHealthStore.preferredWorkoutZoneConfiguration(for:)`.
  static Future<WorkoutZoneConfiguration?> preferredZones(
      WorkoutZoneType type) async {
    _checkPlatform();
    return _platform.zonesPreferred(type);
  }
}
