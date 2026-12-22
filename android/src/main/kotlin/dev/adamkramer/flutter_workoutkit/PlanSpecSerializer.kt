package dev.adamkramer.flutter_workoutkit

/**
 * Rebuilds Dart workout JSON from a plan read back from Health Connect.
 *
 * Only used when the original JSON is gone, i.e. after the app was
 * reinstalled or its data was cleared. Everything comes back as a custom
 * workout in metric units.
 */
internal object PlanSpecSerializer {
    fun json(spec: PlanSpec): Map<String, Any> {
        val (activity, place) = ActivityTypes.nameOf(
            ActivityTypes.Types(spec.sessionType, spec.blocks.first().steps.first().segmentType),
        )
        val location = when (place) {
            ActivityTypes.Place.INDOOR, ActivityTypes.Place.POOL -> "indoor"
            ActivityTypes.Place.OUTDOOR, ActivityTypes.Place.OPEN_WATER -> "outdoor"
            ActivityTypes.Place.UNKNOWN -> "unknown"
        }
        val warmup = spec.blocks.firstOrNull()?.takeIf { it.isSingle(Phase.WARMUP) }
        val cooldown = spec.blocks.lastOrNull()?.takeIf { it.isSingle(Phase.COOLDOWN) }
        return buildMap {
            put("workoutType", "customWorkout")
            put("activityType", activity)
            put("location", location)
            put("displayName", spec.title ?: "")
            put("blocks", spec.blocks.filter { it !== warmup && it !== cooldown }.map(::block))
            warmup?.let { put("warmup", step(it.steps.single())) }
            cooldown?.let { put("cooldown", step(it.steps.single())) }
        }
    }

    private fun BlockSpec.isSingle(phase: Phase) = repetitions == 1 && steps.singleOrNull()?.phase == phase

    private fun block(block: BlockSpec) = mapOf(
        "iterations" to block.repetitions,
        "steps" to block.steps.map {
            mapOf("purpose" to if (it.phase == Phase.RECOVERY) "recovery" else "work", "step" to step(it))
        },
    )

    private fun step(step: StepSpec): Map<String, Any> = buildMap {
        put("goal", goal(step.goal))
        step.target?.let { put("alert", alert(it)) }
        step.description?.let { put("displayName", it) }
    }

    private fun goal(goal: GoalSpec): Map<String, Any> = when (goal) {
        GoalSpec.Open -> mapOf("type" to "open")
        is GoalSpec.Distance -> mapOf("type" to "distance", "targetValue" to goal.meters, "unit" to "meters")
        is GoalSpec.Time -> mapOf("type" to "time", "targetDuration" to seconds(goal.seconds), "unit" to "seconds")
        is GoalSpec.DistanceInTime -> mapOf(
            "type" to "poolSwimDistanceWithTime",
            "targetValue" to goal.meters,
            "unit" to "meters",
            "targetDuration" to seconds(goal.seconds),
            "durationUnit" to "seconds",
        )
        is GoalSpec.ActiveEnergy ->
            mapOf("type" to "energy", "targetValue" to goal.kilocalories, "unit" to "kilocalories")
    }

    /** Whole seconds travel as integers, as in Dart's `toJson`. */
    private fun seconds(value: Double): Number = if (value % 1.0 == 0.0) value.toLong() else value

    private fun alert(target: TargetSpec): Map<String, Any> = when (target) {
        is TargetSpec.HeartRate -> range("heartRateRange", target.min, target.max)
        is TargetSpec.Cadence -> range("cadenceRange", target.min, target.max)
        is TargetSpec.Power -> range("powerRange", target.minWatts, target.maxWatts) + ("metric" to "current")
        is TargetSpec.Speed -> range("speedRange", target.minMetersPerSecond, target.maxMetersPerSecond) +
            mapOf("unitSpeed" to "metersPerSecond", "metric" to "current")
    }

    private fun range(type: String, lower: Number, upper: Number): Map<String, Any> =
        mapOf("type" to type, "lowerBound" to lower, "upperBound" to upper)
}
