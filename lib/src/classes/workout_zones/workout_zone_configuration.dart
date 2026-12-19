import 'package:collection/collection.dart';
import 'package:flutter_workoutkit/src/enums/workout_zone_source.dart';
import 'package:flutter_workoutkit/src/enums/workout_zone_type.dart';
import 'package:flutter_workoutkit/src/utils/json.dart';
import 'package:flutter_workoutkit/src/utils/json_equality.dart';

import 'workout_zone.dart';

/// A complete set of zones for one metric. Maps to HealthKit's
/// `HKWorkoutZoneConfiguration` (iOS 27+).
///
/// Get the person's own zones with `WorkoutZones.preferredZones`.
class WorkoutZoneConfiguration with JsonValueEquality {
  /// The metric the zones apply to.
  final WorkoutZoneType type;

  /// Where the zones came from.
  final WorkoutZoneSource source;

  /// The zones, ordered from lowest to highest threshold. Contiguous and
  /// non-overlapping.
  final List<WorkoutZone> zones;

  /// Creates a zone configuration.
  const WorkoutZoneConfiguration({
    required this.type,
    required this.source,
    required this.zones,
  });

  /// The zone with the one-based [number] (as in `HeartRateZoneAlert.zone`),
  /// or `null` if there is no such zone.
  WorkoutZone? zoneNumber(int number) =>
      zones.firstWhereOrNull((zone) => zone.number == number);

  /// The zone that [value] (in [type]'s unit) falls in, or `null` if none
  /// does.
  WorkoutZone? zoneFor(double value) =>
      zones.firstWhereOrNull((zone) => zone.contains(value));

  @override
  Map<String, dynamic> toJson() => {
        'type': type.name,
        'source': source.name,
        'zones': zones.map((zone) => zone.toJson()).toList(),
      };

  /// Creates a zone configuration from a JSON object.
  ///
  /// Unknown future sources are read as [WorkoutZoneSource.system].
  static WorkoutZoneConfiguration fromJson(Map<String, dynamic> json) =>
      WorkoutZoneConfiguration(
        type: WorkoutZoneType.values.byName(json['type'] as String),
        source:
            WorkoutZoneSource.values.asNameMap()[json['source'] as String?] ??
                WorkoutZoneSource.system,
        zones: asJsonList(json['zones']).map(WorkoutZone.fromJson).toList()
          ..sort((a, b) => a.index.compareTo(b.index)),
      );
}
