// Material moved to package:material_ui in Flutter 3.47; keep the SDK import
// until the minimum Flutter version allows switching.
// ignore: deprecated_member_use
import 'package:flutter/material.dart';
import 'package:flutter_workoutkit/flutter_workoutkit.dart';

/// Shows the person's preferred heart rate and cycling power zones
/// (`WorkoutZones`, iOS 27+ only) and what a zone alert means in real
/// numbers.
class ZonesTab extends StatefulWidget {
  /// Creates the zones tab.
  const ZonesTab({super.key});

  @override
  State<ZonesTab> createState() => _ZonesTabState();
}

class _ZonesTabState extends State<ZonesTab> {
  bool? _supported;
  final Map<WorkoutZoneType, WorkoutZoneConfiguration?> _zones = {};
  bool _loaded = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    WorkoutZones.isSupported().then((supported) {
      if (mounted) setState(() => _supported = supported);
    });
  }

  Future<void> _load() async {
    try {
      await WorkoutZones.requestAuthorization();
      final zones = {
        for (final type in WorkoutZoneType.values)
          type: await WorkoutZones.preferredZones(type),
      };
      if (!mounted) return;
      setState(() {
        _zones
          ..clear()
          ..addAll(zones);
        _loaded = true;
        _error = null;
      });
    } on WorkoutkitException catch (e) {
      if (mounted) setState(() => _error = '${e.code}: ${e.message}');
    }
  }

  @override
  Widget build(BuildContext context) {
    final heartRate = _zones[WorkoutZoneType.heartRate];
    final range = heartRate == null
        ? null
        : HeartRateZoneAlert(zone: 3).toRangeAlert(heartRate);
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        const Card(
          child: Padding(
            padding: EdgeInsets.all(12),
            child: Text(
              'iOS 27+ only. Reads your heart rate and cycling power zones '
              'from Health. Needs the HealthKit capability and '
              'NSHealthShareUsageDescription in the app.',
            ),
          ),
        ),
        Text('Supported: ${_supported ?? '…'}'),
        if (_error != null)
          Text(_error!, style: const TextStyle(color: Colors.red)),
        const SizedBox(height: 8),
        ElevatedButton(
          onPressed: _supported == true ? _load : null,
          child: const Text('Request access and load zones'),
        ),
        if (_loaded) ...[
          for (final type in WorkoutZoneType.values)
            _ZoneList(type: type, configuration: _zones[type]),
          const Divider(),
          ListTile(
            title: const Text('HeartRateZoneAlert(zone: 3)'),
            subtitle: Text(range == null
                ? 'No closed zone 3 in your heart rate zones'
                : 'In your zones: ${range.toDisplayString()}'),
          ),
        ],
      ],
    );
  }
}

class _ZoneList extends StatelessWidget {
  const _ZoneList({required this.type, required this.configuration});

  final WorkoutZoneType type;
  final WorkoutZoneConfiguration? configuration;

  String _bound(double? value) => value == null ? '' : value.round().toString();

  @override
  Widget build(BuildContext context) {
    final configuration = this.configuration;
    final title = switch (type) {
      WorkoutZoneType.heartRate => 'Heart rate zones',
      WorkoutZoneType.cyclingPower => 'Cycling power zones',
    };
    if (configuration == null) {
      return ListTile(title: Text(title), subtitle: const Text('No zones set'));
    }
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        ListTile(
          title: Text(title),
          subtitle: Text('Source: ${configuration.source.name}'),
        ),
        for (final zone in configuration.zones)
          ListTile(
            dense: true,
            leading: Text('Zone ${zone.number}'),
            title: Text(switch ((zone.minimum, zone.maximum)) {
              (null, final max?) => 'Below ${_bound(max)} ${type.unit}',
              (final min?, null) => '${_bound(min)} ${type.unit} and above',
              (final min, final max) =>
                '${_bound(min)}–${_bound(max)} ${type.unit}',
            }),
          ),
      ],
    );
  }
}
