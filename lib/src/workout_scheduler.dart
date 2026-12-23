import 'classes/index.dart';
import 'workoutkit_platform_interface.dart';

/// Schedules workouts in the Workout app on the user's paired Apple Watch, or
/// (beta) as training plans in Health Connect on Android.
///
/// Call [requestAuthorization] first. On iOS, scheduling needs a paired Apple
/// Watch running watchOS 10+. On Android it needs Android 14+, and a scheduled
/// workout waits in Health Connect until another app reads it: nothing guides
/// the user through it. Check [isSupported]. Errors are thrown as
/// `WorkoutkitException`.
abstract final class WorkoutScheduler {
  static WorkoutkitPlatform get _platform => WorkoutkitPlatform.instance;

  /// Whether the device supports scheduling workouts. `false` on platforms
  /// other than iOS and Android.
  static Future<bool> isSupported() => _platform.schedulerIsSupported();

  /// The current authorization state, without prompting the user.
  static Future<SchedulerAuthorizationState> authorizationState() =>
      _platform.schedulerAuthorizationState();

  /// Prompts the user for permission to schedule workouts.
  ///
  /// iOS asks once. Android may ask again after a denial, so call this again
  /// when the user chooses to schedule; it stops asking after two denials.
  static Future<SchedulerAuthorizationState> requestAuthorization() =>
      _platform.schedulerRequestAuthorization();

  /// The maximum number of workouts an app may have scheduled at once.
  ///
  /// Health Connect documents no limit, so on Android this is a very large
  /// number.
  static Future<int> maxAllowedScheduledWorkoutCount() =>
      _platform.schedulerMaxAllowedScheduledWorkoutCount();

  /// Schedules [workout] at [date] (local time, minute precision).
  ///
  /// Returns the scheduled workout including its plan id, which is needed to
  /// [remove] or [markComplete] it later.
  static Future<ScheduledWorkout> schedule(Workout workout, DateTime date) =>
      _platform.schedulerSchedule(workout, date);

  /// The workouts this app has scheduled.
  static Future<List<ScheduledWorkout>> scheduledWorkouts() =>
      _platform.schedulerScheduledWorkouts();

  /// Removes [scheduled] from the Watch, or from Health Connect.
  static Future<void> remove(ScheduledWorkout scheduled) =>
      _platform.schedulerRemove(scheduled.id, scheduled.date);

  /// Marks [scheduled] as complete.
  ///
  /// iOS only: on Android this throws
  /// `WorkoutkitErrorCode.unsupportedPlatform`, because Health Connect
  /// completes a plan itself when a workout app records it.
  static Future<void> markComplete(ScheduledWorkout scheduled) =>
      _platform.schedulerMarkComplete(scheduled.id, scheduled.date);

  /// Removes all workouts this app has scheduled.
  static Future<void> removeAll() => _platform.schedulerRemoveAll();
}
