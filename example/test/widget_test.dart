import 'package:flutter/foundation.dart';
import 'package:flutter_test/flutter_test.dart';

import 'package:workoutkit_example/main.dart';

void main() {
  testWidgets('shows the example tabs', (WidgetTester tester) async {
    await tester.pumpWidget(const MyApp());
    expect(find.text('Preview'), findsOneWidget);
    expect(find.text('Validate'), findsOneWidget);
    expect(find.text('Customize'), findsOneWidget);
    expect(find.text('Schedule'), findsOneWidget);
    expect(find.text('Zones (iOS 27)'), findsOneWidget);
  }, variant: TargetPlatformVariant.only(TargetPlatform.iOS));

  testWidgets('hides the iOS-only tabs on Android', (tester) async {
    await tester.pumpWidget(const MyApp());
    expect(find.text('Validate'), findsOneWidget);
    expect(find.text('Schedule'), findsOneWidget);
    expect(find.text('Preview'), findsNothing);
    expect(find.text('Customize'), findsNothing);
    expect(find.text('Zones (iOS 27)'), findsNothing);
  }, variant: TargetPlatformVariant.only(TargetPlatform.android));
}
