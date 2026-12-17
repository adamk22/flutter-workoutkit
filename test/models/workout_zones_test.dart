import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_workoutkit/flutter_workoutkit.dart';

import 'test_helpers.dart';

void main() {
  final fixture =
      (loadFixture('workout_zones.json') as List).cast<Map<String, dynamic>>();
  final heartRate = WorkoutZoneConfiguration.fromJson(fixture[0]);
  final power = WorkoutZoneConfiguration.fromJson(fixture[1]);

  group('WorkoutZoneConfiguration', () {
    test('parses the fixture', () {
      expect(heartRate.type, WorkoutZoneType.heartRate);
      expect(heartRate.source, WorkoutZoneSource.system);
      expect(heartRate.zones, hasLength(5));
      expect(heartRate.zones.first, const WorkoutZone(index: 0, maximum: 128));
      expect(heartRate.zones.last, const WorkoutZone(index: 4, minimum: 170));
      expect(power.type, WorkoutZoneType.cyclingPower);
      expect(power.source, WorkoutZoneSource.user);
      expect(power.zones, hasLength(7));
    });

    test('round-trips through JSON exactly', () {
      for (final json in fixture) {
        expect(
            WorkoutZoneConfiguration.fromJson(json).toJson(), normalize(json));
      }
    });

    test('sorts zones by index and reads unknown sources as system', () {
      final config = WorkoutZoneConfiguration.fromJson({
        'type': 'heartRate',
        'source': 'somethingNew',
        'zones': [
          {'index': 1, 'minimum': 100},
          {'index': 0, 'maximum': 100},
        ],
      });
      expect(config.source, WorkoutZoneSource.system);
      expect(config.zones.map((z) => z.index), [0, 1]);
      expect(config.zones.first.maximum, 100.0);
    });

    test('has value equality', () {
      expect(WorkoutZoneConfiguration.fromJson(fixture[0]), heartRate);
      expect(heartRate, isNot(power));
      expect({heartRate, WorkoutZoneConfiguration.fromJson(fixture[0])},
          hasLength(1));
    });

    test('zoneNumber uses one-based numbers', () {
      expect(heartRate.zoneNumber(1)!.index, 0);
      expect(heartRate.zoneNumber(5)!.index, 4);
      expect(heartRate.zoneNumber(0), isNull);
      expect(heartRate.zoneNumber(6), isNull);
    });

    test('zoneFor finds the zone containing a value', () {
      expect(heartRate.zoneFor(60)!.number, 1);
      expect(heartRate.zoneFor(128)!.number, 2); // minimum is inclusive
      expect(heartRate.zoneFor(155.9)!.number, 3);
      expect(heartRate.zoneFor(220)!.number, 5);
      expect(
          const WorkoutZoneConfiguration(
            type: WorkoutZoneType.heartRate,
            source: WorkoutZoneSource.app,
            zones: [],
          ).zoneFor(100),
          isNull);
    });
  });

  group('WorkoutZone', () {
    test('contains is inclusive below and exclusive above', () {
      const zone = WorkoutZone(index: 1, minimum: 128, maximum: 142);
      expect(zone.number, 2);
      expect(zone.contains(128), isTrue);
      expect(zone.contains(141.9), isTrue);
      expect(zone.contains(142), isFalse);
      expect(zone.contains(127), isFalse);
      expect(const WorkoutZone(index: 0, maximum: 10).contains(-5), isTrue);
      expect(const WorkoutZone(index: 4, minimum: 10).contains(1e6), isTrue);
    });

    test('toJson omits open bounds', () {
      expect(const WorkoutZone(index: 0, maximum: 1).toJson(),
          {'index': 0, 'maximum': 1.0});
    });
  });

  group('zone alerts', () {
    test('HeartRateZoneAlert resolves against heart rate zones', () {
      final alert = HeartRateZoneAlert(zone: 3);
      expect(alert.resolve(heartRate), heartRate.zones[2]);
      expect(alert.resolve(power), isNull, reason: 'wrong metric');
      expect(alert.toRangeAlert(heartRate),
          HeartRateRangeAlert(lowerBound: 142, upperBound: 156));
      expect(alert.toRangeAlert(power), isNull);
    });

    test('open-ended zones have no range alert', () {
      expect(HeartRateZoneAlert(zone: 1).toRangeAlert(heartRate), isNull);
      expect(HeartRateZoneAlert(zone: 5).toRangeAlert(heartRate), isNull);
      expect(HeartRateZoneAlert(zone: 1).resolve(heartRate)!.maximum, 128);
    });

    test('zones missing from the configuration resolve to null', () {
      final threeZones = WorkoutZoneConfiguration(
        type: WorkoutZoneType.heartRate,
        source: WorkoutZoneSource.user,
        zones: heartRate.zones.take(3).toList(),
      );
      expect(HeartRateZoneAlert(zone: 4).resolve(threeZones), isNull);
      expect(HeartRateZoneAlert(zone: 4).toRangeAlert(threeZones), isNull);
    });

    test('PowerZoneAlert resolves against cycling power zones', () {
      final alert = PowerZoneAlert(zone: 4);
      expect(alert.resolve(power), power.zones[3]);
      expect(alert.resolve(heartRate), isNull);
      expect(
          alert.toRangeAlert(power),
          PowerRangeAlert(
              lowerBound: 225,
              upperBound: 263,
              metric: WorkoutAlertMetric.current));
      expect(PowerZoneAlert(zone: 7).toRangeAlert(power), isNull);
      expect(PowerZoneAlert(zone: 8).resolve(power), isNull);
    });
  });

  test('WorkoutZoneType units', () {
    expect(WorkoutZoneType.heartRate.unit, 'bpm');
    expect(WorkoutZoneType.cyclingPower.unit, 'W');
  });
}
