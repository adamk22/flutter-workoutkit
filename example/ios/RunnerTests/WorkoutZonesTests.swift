import Flutter
import HealthKit
import WorkoutKit
import XCTest

@testable import flutter_workoutkit

/// Returns zones from `test/fixtures/workout_zones.json` and records calls.
final class FakeWorkoutZones: WorkoutZoneProviding {
    var isSupported = true
    var error: WorkoutkitError?
    var authorizationRequests: [[WorkoutZoneKind]] = []
    var configurations: [WorkoutZoneKind: [String: Any]] = [:]

    func requestAuthorization(_ kinds: [WorkoutZoneKind]) async throws {
        if let error { throw error }
        authorizationRequests.append(kinds)
    }

    func preferredZones(_ kind: WorkoutZoneKind) async throws -> [String: Any]? {
        if let error { throw error }
        return configurations[kind]
    }
}

final class WorkoutZonesTests: XCTestCase {
    private var fake: FakeWorkoutZones!
    private var plugin: WorkoutkitPlugin!

    override func setUp() {
        super.setUp()
        fake = FakeWorkoutZones()
        plugin = WorkoutkitPlugin(
            scheduler: FakeScheduler(),
            schedulerIsSupported: { true },
            maxAllowedScheduledWorkoutCount: 15,
            zones: fake
        )
    }

    private func fixture() throws -> [[String: Any]] {
        try XCTUnwrap(Fixtures.load("workout_zones.json") as? [[String: Any]])
    }

    // MARK: Method channel

    func testIsSupported() {
        XCTAssertEqual(invoke(plugin, "zones.isSupported") as? Bool, true)
        fake.isSupported = false
        XCTAssertEqual(invoke(plugin, "zones.isSupported") as? Bool, false)
    }

    func testRequestAuthorizationParsesTypes() {
        XCTAssertNil(invoke(plugin, "zones.requestAuthorization", ["types": ["heartRate", "cyclingPower"]]))
        XCTAssertEqual(fake.authorizationRequests, [[.heartRate, .cyclingPower]])
    }

    func testRequestAuthorizationRejectsUnknownTypes() throws {
        let error = try XCTUnwrap(
            invoke(plugin, "zones.requestAuthorization", ["types": ["heartRate", "steps"]]) as? FlutterError
        )
        XCTAssertEqual(error.code, "INVALID_ARGUMENT")
        XCTAssertTrue(error.message?.contains("$.types[1]") ?? false, error.message ?? "")
        XCTAssertTrue(fake.authorizationRequests.isEmpty)
    }

    func testPreferredReturnsTheProviderJSON() throws {
        let zones = try fixture()
        fake.configurations[.heartRate] = zones[0]
        let result = try XCTUnwrap(invoke(plugin, "zones.preferred", ["type": "heartRate"]) as? [String: Any])
        XCTAssertEqual(NSDictionary(dictionary: result), NSDictionary(dictionary: zones[0]))
        XCTAssertNil(invoke(plugin, "zones.preferred", ["type": "cyclingPower"]))
    }

    func testPreferredReportsErrors() throws {
        fake.error = HealthKitWorkoutZones.unsupportedOS
        let error = try XCTUnwrap(invoke(plugin, "zones.preferred", ["type": "heartRate"]) as? FlutterError)
        XCTAssertEqual(error.code, "UNSUPPORTED_OS")
        XCTAssertEqual(error.message, "Workout zones requires iOS 27.0 or later")

        fake.error = .healthPermission("denied")
        let denied = try XCTUnwrap(invoke(plugin, "zones.requestAuthorization", ["types": ["heartRate"]]) as? FlutterError)
        XCTAssertEqual(denied.code, "HEALTH_PERMISSION_ERROR")

        let missing = try XCTUnwrap(invoke(plugin, "zones.preferred", [:]) as? FlutterError)
        XCTAssertEqual(missing.code, "INVALID_ARGUMENT")
    }

    func testUnknownZonesMethod() {
        XCTAssertTrue(invoke(plugin, "zones.nope") as AnyObject === FlutterMethodNotImplemented)
    }

    // MARK: HealthKit provider

    func testKindsMapToHealthKitTypes() {
        XCTAssertEqual(WorkoutZoneKind.heartRate.quantityType, HKQuantityType(.heartRate))
        XCTAssertEqual(WorkoutZoneKind.cyclingPower.quantityType, HKQuantityType(.cyclingPower))
        XCTAssertEqual(WorkoutZoneKind(quantityType: HKQuantityType(.cyclingPower)), .cyclingPower)
        XCTAssertNil(WorkoutZoneKind(quantityType: HKQuantityType(.stepCount)))
        XCTAssertEqual(Set(WorkoutZoneKind.names.keys), ["heartRate", "cyclingPower"])
    }

    func testProviderSupportMatchesTheOSAndSDK() {
        let provider = HealthKitWorkoutZones(healthStore: HKHealthStore())
        var expected = false
        #if compiler(>=6.4)
            if #available(iOS 27.0, *) { expected = HKHealthStore.isHealthDataAvailable() }
        #endif
        XCTAssertEqual(provider.isSupported, expected)
    }

    func testProviderThrowsBelowIOS27() async throws {
        let provider = HealthKitWorkoutZones(healthStore: HKHealthStore())
        try XCTSkipIf(provider.isSupported, "Runs on iOS 26 and older, or builds without the iOS 27 SDK")
        do {
            _ = try await provider.preferredZones(.heartRate)
            XCTFail("Expected UNSUPPORTED_OS")
        } catch let error as WorkoutkitError {
            XCTAssertEqual(error.code, "UNSUPPORTED_OS")
        }
        do {
            try await provider.requestAuthorization([.heartRate])
            XCTFail("Expected UNSUPPORTED_OS")
        } catch let error as WorkoutkitError {
            XCTAssertEqual(error.code, "UNSUPPORTED_OS")
        }
    }

    func testProviderRequiresTheUsageDescription() async throws {
        let provider = HealthKitWorkoutZones(healthStore: HKHealthStore(), infoDictionary: { [:] })
        try XCTSkipUnless(provider.isSupported, "Needs iOS 27 and the iOS 27 SDK")
        do {
            try await provider.requestAuthorization([.heartRate])
            XCTFail("Expected HEALTH_PERMISSION_ERROR")
        } catch let error as WorkoutkitError {
            XCTAssertEqual(error.code, "HEALTH_PERMISSION_ERROR")
            XCTAssertTrue(error.description.contains("NSHealthShareUsageDescription"))
        }
    }

    func testHealthKitErrorsAreMapped() {
        XCTAssertEqual(
            HealthKitWorkoutZones.map(HKError(.errorAuthorizationDenied)).code, "HEALTH_PERMISSION_ERROR"
        )
        XCTAssertEqual(HealthKitWorkoutZones.map(HKError(.errorHealthDataUnavailable)).code, "UNSUPPORTED_OS")
        XCTAssertEqual(HealthKitWorkoutZones.map(HKError(.errorInvalidArgument)).code, "UNKNOWN")
        XCTAssertEqual(HealthKitWorkoutZones.map(WorkoutkitError.noPresenter), .noPresenter)
    }

    // MARK: Serializer (iOS 27 SDK and runtime only)

    func testSerializerMatchesTheFixtureShape() throws {
        #if compiler(>=6.4)
            guard #available(iOS 27.0, *) else { throw XCTSkip("Needs an iOS 27 simulator") }
            let fixture = try fixture()
            for (kind, unit, boundaries, json) in [
                (WorkoutZoneKind.heartRate, HKUnit.count().unitDivided(by: .minute()), [128.0, 142, 156, 170], fixture[0]),
                (.cyclingPower, HKUnit.watt(), [138.0, 188, 225, 263, 300, 375], fixture[1]),
            ] {
                let configuration = try HKWorkoutZoneConfiguration(
                    quantityType: kind.quantityType,
                    zoneBoundaries: boundaries.map { HKQuantity(unit: unit, doubleValue: $0) }
                )
                let result = try WorkoutZoneSerializer.json(configuration)
                XCTAssertEqual(result["type"] as? String, kind.rawValue)
                XCTAssertEqual(result["source"] as? String, "app", "init(quantityType:zoneBoundaries:) sets .app")

                let zones = try XCTUnwrap(result["zones"] as? [[String: Any]])
                let expected = try XCTUnwrap(json["zones"] as? [[String: Any]])
                XCTAssertEqual(zones.count, configuration.zones.count)
                XCTAssertEqual(zones.map { $0["index"] as? Int }, Array(0 ..< zones.count))
                XCTAssertNil(zones.first?["minimum"], "the first zone is open below")
                XCTAssertNil(zones.last?["maximum"], "the last zone is open above")
                for (lower, upper) in zip(zones, zones.dropFirst()) {
                    XCTAssertEqual(lower["maximum"] as? Double, upper["minimum"] as? Double, "zones are contiguous")
                }
                // Every boundary we passed in is a threshold, in bpm or watts.
                let thresholds = Set(zones.compactMap { $0["maximum"] as? Double })
                XCTAssertEqual(thresholds, Set(boundaries))
                // The keys match the Dart contract.
                let keys = Set(zones.flatMap(\.keys))
                XCTAssertTrue(keys.isSubset(of: Set(expected.flatMap(\.keys))), "\(keys)")
            }
            XCTAssertEqual(WorkoutZoneSerializer.source(.system), "system")
            XCTAssertEqual(WorkoutZoneSerializer.source(.user), "user")
            XCTAssertEqual(WorkoutZoneSerializer.source(.app), "app")
        #else
            throw XCTSkip("Built without the iOS 27 SDK (Xcode 27)")
        #endif
    }
}
