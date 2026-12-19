import Foundation
import HealthKit

// Workout zones are a HealthKit feature of iOS 27 (WWDC26). The iOS 27 SDK
// ships with Xcode 27 and Swift 6.4, so every use of the new API sits behind
// `#if compiler(>=6.4)`: apps and CI jobs that still build with Xcode 16 or
// 26 compile this file without it and report zones as unsupported.

/// The metrics `WorkoutZones` supports, by their Dart `WorkoutZoneType` name.
enum WorkoutZoneKind: String, CaseIterable, Sendable {
    case heartRate
    case cyclingPower

    var quantityType: HKQuantityType {
        switch self {
        case .heartRate: return HKQuantityType(.heartRate)
        case .cyclingPower: return HKQuantityType(.cyclingPower)
        }
    }

    /// The unit the thresholds are sent to Dart in: bpm or watts.
    var unit: HKUnit {
        switch self {
        case .heartRate: return HKUnit.count().unitDivided(by: .minute())
        case .cyclingPower: return HKUnit.watt()
        }
    }

    init?(quantityType: HKQuantityType) {
        guard let kind = Self.allCases.first(where: { $0.quantityType == quantityType }) else { return nil }
        self = kind
    }

    /// Dart name to kind, for `JSONReader.enumValue`.
    static let names = Dictionary(uniqueKeysWithValues: allCases.map { ($0.rawValue, $0) })
}

/// Reads workout zones, so tests can substitute a fake (the real one needs
/// iOS 27, HealthKit authorization and Health data).
protocol WorkoutZoneProviding: AnyObject {
    /// iOS 27+, built with the iOS 27 SDK, and Health data available.
    var isSupported: Bool { get }
    /// Requests read access to workouts and the quantity types of `kinds`.
    func requestAuthorization(_ kinds: [WorkoutZoneKind]) async throws
    /// The preferred configuration as Dart JSON, or `nil` if there is none.
    func preferredZones(_ kind: WorkoutZoneKind) async throws -> [String: Any]?
}

/// The real provider, backed by `HKHealthStore`.
final class HealthKitWorkoutZones: WorkoutZoneProviding {
    private let healthStore: HKHealthStore
    private let infoDictionary: () -> [String: Any]?

    init(healthStore: HKHealthStore, infoDictionary: @escaping () -> [String: Any]? = { Bundle.main.infoDictionary }) {
        self.healthStore = healthStore
        self.infoDictionary = infoDictionary
    }

    static let unsupportedOS = WorkoutkitError.unsupportedOS(feature: "Workout zones", minimum: "27.0")

    /// Built with an SDK that has the zone API, i.e. Xcode 27 or later.
    static var sdkSupportsZones: Bool {
        #if compiler(>=6.4)
            return true
        #else
            return false
        #endif
    }

    var isSupported: Bool {
        #if compiler(>=6.4)
            if #available(iOS 27.0, *) {
                return HKHealthStore.isHealthDataAvailable()
            }
        #endif
        return false
    }

    private func checkSupported() throws {
        guard Self.sdkSupportsZones else {
            throw WorkoutkitError.unsupportedOS(
                feature: "Workout zones (app built with Xcode 27 or later)", minimum: "27.0"
            )
        }
        guard isSupported else { throw Self.unsupportedOS }
    }

    func requestAuthorization(_ kinds: [WorkoutZoneKind]) async throws {
        try checkSupported()
        // HealthKit raises an Objective-C exception (a crash) when the usage
        // description is missing, so check it first.
        guard infoDictionary()?["NSHealthShareUsageDescription"] != nil else {
            throw WorkoutkitError.healthPermission(
                "Add NSHealthShareUsageDescription to Info.plist to read workout zones"
            )
        }
        var read: Set<HKObjectType> = [HKObjectType.workoutType()]
        for kind in kinds { read.insert(kind.quantityType) }
        do {
            try await healthStore.requestAuthorization(toShare: [], read: read)
        } catch {
            throw Self.map(error)
        }
    }

    func preferredZones(_ kind: WorkoutZoneKind) async throws -> [String: Any]? {
        try checkSupported()
        #if compiler(>=6.4)
            if #available(iOS 27.0, *) {
                let configuration: HKWorkoutZoneConfiguration?
                do {
                    configuration = try await healthStore.preferredWorkoutZoneConfiguration(for: kind.quantityType)
                } catch {
                    throw Self.map(error)
                }
                return try configuration.map(WorkoutZoneSerializer.json)
            }
        #endif
        throw Self.unsupportedOS
    }

    /// HealthKit authorization problems (including a missing HealthKit
    /// entitlement) become `HEALTH_PERMISSION_ERROR`; anything else `UNKNOWN`.
    static func map(_ error: Error) -> WorkoutkitError {
        if let error = error as? WorkoutkitError { return error }
        if let error = error as? HKError {
            switch error.code {
            case .errorAuthorizationDenied, .errorAuthorizationNotDetermined, .errorRequiredAuthorizationDenied:
                return .healthPermission("HealthKit: \(error.localizedDescription)")
            case .errorHealthDataUnavailable, .errorHealthDataRestricted:
                return unsupportedOS
            default:
                break
            }
        }
        return .unknown("HealthKit: \(error.localizedDescription)")
    }
}

#if compiler(>=6.4)
    /// Converts `HKWorkoutZoneConfiguration` to the Dart
    /// `WorkoutZoneConfiguration` JSON (see `test/fixtures/workout_zones.json`).
    @available(iOS 27.0, *)
    enum WorkoutZoneSerializer {
        static func json(_ configuration: HKWorkoutZoneConfiguration) throws -> [String: Any] {
            guard let kind = WorkoutZoneKind(quantityType: configuration.quantityType) else {
                throw WorkoutkitError.unknown("Unsupported workout zone type \(configuration.quantityType.identifier)")
            }
            return [
                "type": kind.rawValue,
                "source": source(configuration.source),
                "zones": configuration.zones.map { zone in
                    var json: [String: Any] = ["index": zone.index]
                    if let minimum = zone.minimum, minimum.is(compatibleWith: kind.unit) {
                        json["minimum"] = minimum.doubleValue(for: kind.unit)
                    }
                    if let maximum = zone.maximum, maximum.is(compatibleWith: kind.unit) {
                        json["maximum"] = maximum.doubleValue(for: kind.unit)
                    }
                    return json
                },
            ]
        }

        static func source(_ source: HKWorkoutZoneConfiguration.Source) -> String {
            switch source {
            case .system: return "system"
            case .user: return "user"
            case .app: return "app"
            @unknown default: return "system"
            }
        }
    }
#endif
