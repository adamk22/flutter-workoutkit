import 'package:flutter_workoutkit/src/utils/json.dart';
import 'package:flutter_workoutkit/src/utils/json_equality.dart';

/// One zone of a [WorkoutZoneConfiguration]. Maps to HealthKit's
/// `HKWorkoutZone`.
///
/// The thresholds are in the configuration's `WorkoutZoneType.unit` (bpm or
/// watts). The first zone has no [minimum] and the last has no [maximum].
class WorkoutZone with JsonValueEquality {
  /// The zero-based position of the zone, from lowest to highest threshold.
  final int index;

  /// The lower threshold, or `null` for the first (open-ended) zone.
  final double? minimum;

  /// The upper threshold, or `null` for the last (open-ended) zone.
  final double? maximum;

  /// Creates a workout zone.
  const WorkoutZone({required this.index, this.minimum, this.maximum})
      : assert(index >= 0, 'index must be >= 0');

  /// The one-based zone number shown to people, as used by
  /// `HeartRateZoneAlert.zone` and `PowerZoneAlert.zone`.
  int get number => index + 1;

  /// Whether [value] falls in this zone: at or above [minimum] and below
  /// [maximum].
  bool contains(double value) =>
      (minimum == null || value >= minimum!) &&
      (maximum == null || value < maximum!);

  @override
  Map<String, dynamic> toJson() {
    final json = <String, dynamic>{'index': index};
    putIfNotNull(json, 'minimum', minimum);
    putIfNotNull(json, 'maximum', maximum);
    return json;
  }

  /// Creates a workout zone from a JSON object.
  static WorkoutZone fromJson(Map<String, dynamic> json) => WorkoutZone(
        index: (json['index'] as num).toInt(),
        minimum: asDoubleOrNull(json['minimum']),
        maximum: asDoubleOrNull(json['maximum']),
      );

  @override
  String toString() =>
      'WorkoutZone($number: ${minimum ?? '…'}–${maximum ?? '…'})';
}
