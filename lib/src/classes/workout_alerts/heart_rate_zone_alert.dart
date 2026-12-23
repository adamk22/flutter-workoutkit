import 'package:flutter_workoutkit/flutter_workoutkit.dart';

/// Alerts when the user leaves a heart rate zone (1–5) as configured in the
/// Workout app.
///
/// iOS only: Health Connect can't store zones, so Android rejects them.
/// Use [HeartRateRangeAlert] or [toRangeAlert] for both platforms.
class HeartRateZoneAlert extends WorkoutAlert {
  /// The heart rate zone, 1 through 5.
  final int zone;

  /// Creates a new heart rate zone alert.
  HeartRateZoneAlert({required this.zone})
      : assert(zone >= 1 && zone <= 5, 'zone must be between 1 and 5'),
        super(type: WorkoutAlertType.heartRateZone);

  @override
  String toDisplayString() {
    return 'HR Zone $zone';
  }

  @override
  Map<String, dynamic> toJson() {
    return {'type': type.name, 'zone': zone};
  }

  /// This alert's zone in the person's own heart rate [zones], or `null` if
  /// [zones] isn't a heart rate configuration or has no zone [zone].
  ///
  /// Get [zones] with `WorkoutZones.preferredZones(WorkoutZoneType.heartRate)`
  /// (iOS 27+).
  WorkoutZone? resolve(WorkoutZoneConfiguration zones) =>
      zones.type == WorkoutZoneType.heartRate ? zones.zoneNumber(zone) : null;

  /// A [HeartRateRangeAlert] with the bpm range of this alert's zone in
  /// [zones], e.g. to show or store exact numbers, or to schedule it on
  /// Android with a [WorkoutZoneConfiguration] of your own.
  ///
  /// Returns `null` when [resolve] does, or when the zone is open-ended (the
  /// first zone has no lower bound, the last no upper bound).
  HeartRateRangeAlert? toRangeAlert(WorkoutZoneConfiguration zones) {
    final resolved = resolve(zones);
    final minimum = resolved?.minimum, maximum = resolved?.maximum;
    if (minimum == null || maximum == null) return null;
    return HeartRateRangeAlert(lowerBound: minimum, upperBound: maximum);
  }

  /// Returns a copy with the given fields replaced.
  HeartRateZoneAlert copyWith({int? zone}) =>
      HeartRateZoneAlert(zone: zone ?? this.zone);

  /// Creates a new heart rate zone alert from a JSON object.
  static HeartRateZoneAlert fromJson(Map<String, dynamic> json) {
    return HeartRateZoneAlert(zone: (json['zone'] as num).toInt());
  }
}
