// Runs against the real Android plugin and Health Connect:
//   tool/android_integration_test.sh
// which grants the Health Connect permission first.
import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_workoutkit/flutter_workoutkit.dart';
import 'package:integration_test/integration_test.dart';

Matcher throwsCode(String code) =>
    throwsA(isA<WorkoutkitException>().having((e) => e.code, 'code', code));

/// Every goal and alert that Health Connect can hold.
final intervals = CustomWorkout(
  activityType: WorkoutActivityType.running,
  location: WorkoutLocationType.outdoor,
  displayName: 'Android intervals',
  warmup: WorkoutStep(
    goal: const WorkoutGoal.time(Duration(minutes: 10)),
    alert: HeartRateRangeAlert(lowerBound: 110, upperBound: 135),
    displayName: 'Easy',
  ),
  blocks: [
    IntervalBlock(iterations: 4, steps: [
      IntervalStep(
        purpose: IntervalStepPurpose.work,
        goal: const WorkoutGoal.distance(1, WorkoutGoalUnit.kilometers),
        alert: PaceRangeAlert(
          fastestPace: const Duration(minutes: 5),
          slowestPace: const Duration(minutes: 5, seconds: 30),
        ),
      ),
      IntervalStep(
        purpose: IntervalStepPurpose.recovery,
        goal: const WorkoutGoal.energy(20),
        alert: CadenceRangeAlert(lowerBound: 150, upperBound: 165),
      ),
    ]),
  ],
  cooldown: WorkoutStep(goal: const WorkoutGoal.open()),
);

void main() {
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  late bool supported;

  setUpAll(() async {
    final version = (await WorkoutKit.getPlatformVersion())!;
    expect(version, startsWith('Android '));
    supported = int.parse(version.split(' ').last.split('.').first) >= 14;
  });

  testWidgets('isSupported matches the Android version', (tester) async {
    expect(await WorkoutScheduler.isSupported(), supported);
  });

  testWidgets('iOS features report UNSUPPORTED_PLATFORM', (tester) async {
    const code = WorkoutkitErrorCode.unsupportedPlatform;
    await expectLater(WorkoutKit.exportWorkout(intervals), throwsCode(code));
    await expectLater(WorkoutKit.presentPreview(intervals), throwsCode(code));
    await expectLater(
        WorkoutScheduler.markComplete(ScheduledWorkout(
            workout:
                intervals.copyWith(id: '6F1D5A3E-2B7C-4E8A-9D10-3C5B7A9E1F24'),
            date: DateTime(2030))),
        throwsCode(code));
    expect(await WorkoutZones.isSupported(), isFalse);
  });

  testWidgets('validate reports zone alerts with their path', (tester) async {
    final result = await WorkoutKit.validate(sampleTempoPaceRun);
    expect(result.isValid, isFalse);
    expect(
        result.details.first.code, WorkoutValidationIssueCode.unsupportedAlert);
    expect(result.details.first.path, 'warmup');
    expect((await WorkoutKit.validate(intervals)).isValid, supported);
  });

  testWidgets('schedules, lists and removes plans', (tester) async {
    final date = DateTime(DateTime.now().year + 1, 3, 4, 7, 30);
    if (!supported) {
      await expectLater(WorkoutScheduler.schedule(intervals, date),
          throwsCode(WorkoutkitErrorCode.unsupportedOS));
      return;
    }
    expect(await WorkoutScheduler.authorizationState(),
        SchedulerAuthorizationState.authorized);
    await WorkoutScheduler.removeAll();

    final scheduled = [
      for (final (index, workout) in [
        intervals,
        samplePacerMinutesWorkout,
        samplePoolSwimIntervals,
        sampleSingleGoalEnergyWorkout,
        sampleSingleGoalSwimmingWorkout,
        sampleSingleOpenWorkout,
      ].indexed)
        await WorkoutScheduler.schedule(
            workout, date.add(Duration(days: index))),
    ];
    expect(scheduled.first.workout, intervals.copyWith(id: scheduled.first.id));
    expect(scheduled.first.date, date);
    expect(await WorkoutScheduler.scheduledWorkouts(), scheduled);

    await WorkoutScheduler.remove(scheduled.first);
    expect(
        await WorkoutScheduler.scheduledWorkouts(), scheduled.skip(1).toList());
    await expectLater(WorkoutScheduler.remove(scheduled.first),
        throwsCode(WorkoutkitErrorCode.notFound));

    await WorkoutScheduler.removeAll();
    expect(await WorkoutScheduler.scheduledWorkouts(), isEmpty);
  });

  // Health Connect limits how often an app may call it, but doesn't document
  // how often that is.
  testWidgets('schedules a long programme with every activity', (tester) async {
    if (!supported) return;
    await WorkoutScheduler.removeAll();
    final date = DateTime(DateTime.now().year + 1, 3, 4, 7, 30);
    // Swimming takes another location type; the test above covers it.
    final activities = WorkoutActivityType.values
        .where((type) => type != WorkoutActivityType.swimming)
        .toList();
    final scheduled = [
      for (var day = 0; day < 100; day++)
        await WorkoutScheduler.schedule(
            SingleGoalWorkout(
              activityType: activities[day % activities.length],
              location: day < activities.length
                  ? WorkoutLocationType.indoor
                  : WorkoutLocationType.outdoor,
              goal: const WorkoutGoal.open(),
            ),
            DateTime(date.year, date.month, date.day + day, 7, 30)),
    ];
    expect(await WorkoutScheduler.scheduledWorkouts(), scheduled);
    await WorkoutScheduler.removeAll();
    expect(await WorkoutScheduler.scheduledWorkouts(), isEmpty);
  });
}
