/// Where a set of workout zones came from. Maps to HealthKit's
/// `HKWorkoutZoneConfiguration.Source`.
enum WorkoutZoneSource {
  /// The system calculated the zones, e.g. from age and resting heart rate.
  system,

  /// The person set the zones manually in Health settings.
  user,

  /// An app provided the zones for a specific workout.
  app,
}
