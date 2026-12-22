package dev.adamkramer.flutter_workoutkit

/**
 * A training plan in Health Connect's terms and SI units, without using its
 * classes. Those only exist on recent Android versions, so [PlanBuilder] and
 * its unit tests work with this and [HealthConnectPlanStore] converts it.
 */
internal data class PlanSpec(
    /** An `ExerciseSessionType` constant. */
    val sessionType: Int,
    val title: String?,
    val blocks: List<BlockSpec>,
)

internal data class BlockSpec(val repetitions: Int, val steps: List<StepSpec>)

internal data class StepSpec(
    /** An `ExerciseSegmentType` constant. */
    val segmentType: Int,
    val phase: Phase,
    val goal: GoalSpec,
    val target: TargetSpec? = null,
    val description: String? = null,
)

internal enum class Phase { WARMUP, ACTIVE, RECOVERY, COOLDOWN }

internal sealed interface GoalSpec {
    /** Not a `data object`, which Kotlin 1.8 (the Flutter 3.27 default) lacks. */
    object Open : GoalSpec {
        override fun toString() = "Open"
    }

    data class Distance(val meters: Double) : GoalSpec
    data class Time(val seconds: Double) : GoalSpec
    data class DistanceInTime(val meters: Double, val seconds: Double) : GoalSpec
    data class ActiveEnergy(val kilocalories: Double) : GoalSpec
}

internal sealed interface TargetSpec {
    data class HeartRate(val min: Int, val max: Int) : TargetSpec
    data class Cadence(val min: Double, val max: Double) : TargetSpec
    data class Power(val minWatts: Double, val maxWatts: Double) : TargetSpec
    data class Speed(val minMetersPerSecond: Double, val maxMetersPerSecond: Double) : TargetSpec
}
