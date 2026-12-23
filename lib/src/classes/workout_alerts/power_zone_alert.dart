import 'package:flutter_workoutkit/flutter_workoutkit.dart';

/// Alerts when the user leaves a power zone as configured in the Workout app.
///
/// iOS only: Health Connect can't store zones, so Android rejects them.
/// Use [PowerRangeAlert] or [toRangeAlert] for both platforms.
class PowerZoneAlert extends WorkoutAlert {
  /// The power zone, starting at 1.
  final int zone;

  /// Kept for backwards compatibility. WorkoutKit power zone alerts always use
  /// the current value, so this is ignored on the native side.
  final WorkoutAlertMetric metric;

  /// Creates a new power zone alert.
  PowerZoneAlert({
    required this.zone,
    this.metric = WorkoutAlertMetric.current,
  })  : assert(zone >= 1, 'zone must be >= 1'),
        super(type: WorkoutAlertType.powerZone);

  @override
  String toDisplayString() {
    return 'Power Zone $zone';
  }

  @override
  Map<String, dynamic> toJson() {
    return {'type': type.name, 'zone': zone, 'metric': metric.name};
  }

  /// This alert's zone in the person's own cycling power [zones], or `null`
  /// if [zones] isn't a cycling power configuration or has no zone [zone].
  ///
  /// Get [zones] with
  /// `WorkoutZones.preferredZones(WorkoutZoneType.cyclingPower)` (iOS 27+).
  WorkoutZone? resolve(WorkoutZoneConfiguration zones) =>
      zones.type == WorkoutZoneType.cyclingPower
          ? zones.zoneNumber(zone)
          : null;

  /// A [PowerRangeAlert] with the watt range of this alert's zone in [zones].
  ///
  /// Returns `null` when [resolve] does, or when the zone is open-ended (the
  /// first zone has no lower bound, the last no upper bound).
  PowerRangeAlert? toRangeAlert(WorkoutZoneConfiguration zones) {
    final resolved = resolve(zones);
    final minimum = resolved?.minimum, maximum = resolved?.maximum;
    if (minimum == null || maximum == null) return null;
    return PowerRangeAlert(
        lowerBound: minimum, upperBound: maximum, metric: metric);
  }

  /// Returns a copy with the given fields replaced.
  PowerZoneAlert copyWith({int? zone, WorkoutAlertMetric? metric}) =>
      PowerZoneAlert(zone: zone ?? this.zone, metric: metric ?? this.metric);

  /// Creates a new power zone alert from a JSON object.
  static PowerZoneAlert fromJson(Map<String, dynamic> json) {
    return PowerZoneAlert(
      zone: (json['zone'] as num).toInt(),
      metric: json['metric'] != null
          ? WorkoutAlertMetric.fromString(json['metric'] as String)
          : WorkoutAlertMetric.current,
    );
  }
}
