/// The metric a set of workout zones applies to. Maps to the
/// `HKQuantityType` of HealthKit's `HKWorkoutZoneConfiguration`.
enum WorkoutZoneType {
  /// Heart rate zones, in beats per minute.
  heartRate(unit: 'bpm'),

  /// Cycling power zones, in watts.
  cyclingPower(unit: 'W');

  const WorkoutZoneType({required this.unit});

  /// The unit of the zone thresholds: `bpm` or `W`.
  final String unit;
}
