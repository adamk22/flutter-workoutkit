package dev.adamkramer.flutter_workoutkit

import kotlin.math.roundToInt

/** Turns the Dart workout JSON (see `test/fixtures`) into a [PlanSpec]. */
internal object PlanBuilder {
    private val meters =
        mapOf("meters" to 1.0, "kilometers" to 1000.0, "miles" to 1609.344, "yards" to 0.9144)

    /** `calories` are small calories, as on iOS. */
    private val kilocalories = mapOf("calories" to 0.001, "kilocalories" to 1.0)

    private val metersPerSecond = mapOf(
        "metersPerSecond" to 1.0,
        "kilometersPerHour" to 1 / 3.6,
        "milesPerHour" to 0.44704,
        "knots" to 1852.0 / 3600.0,
    )

    private val purposes = mapOf("work" to Phase.ACTIVE, "recovery" to Phase.RECOVERY)

    /** Throws `UNSUPPORTED_WORKOUT` with every issue, or `INVALID_ARGUMENT` for malformed JSON. */
    fun build(json: JsonReader): PlanSpec {
        val issues = mutableListOf<ValidationIssue>()
        val spec = when (json.string("workoutType")) {
            "customWorkout" -> custom(json, issues)
            "singleGoalWorkout" -> singleStep(json, goal(json.obj("goal")))
            "pacerWorkout" -> singleStep(
                json,
                GoalSpec.DistanceInTime(
                    json.positiveDouble("targetValue") * json.enumValue("targetValueUnit", meters),
                    json.positiveDouble("targetDuration"),
                ),
            )
            "swimBikeRunWorkout" -> throw WorkoutkitError.unsupportedWorkout(
                listOf(
                    ValidationIssue(
                        ValidationIssue.Code.unsupportedActivity,
                        "activities",
                        "Health Connect training plans can't combine swimming, cycling and running",
                    ),
                ),
            )
            else -> throw WorkoutkitError.invalidArgument("${json.path}.workoutType", "a known workout type")
        }
        if (issues.isNotEmpty()) throw WorkoutkitError.unsupportedWorkout(issues)
        return spec
    }

    private fun singleStep(json: JsonReader, goal: GoalSpec): PlanSpec {
        val types = ActivityTypes.of(json)
        return PlanSpec(
            types.session,
            title = null,
            blocks = listOf(BlockSpec(1, listOf(StepSpec(types.segment, Phase.ACTIVE, goal)))),
        )
    }

    private fun custom(json: JsonReader, issues: MutableList<ValidationIssue>): PlanSpec {
        val types = ActivityTypes.of(json)

        fun step(path: String, phase: Phase, step: JsonReader, alert: JsonReader?, name: String?) = StepSpec(
            types.segment,
            phase,
            goal(step.obj("goal")),
            alert?.let { target(it, path, issues) },
            name,
        )

        fun single(key: String, phase: Phase): BlockSpec? = json.optionalObject(key)?.let {
            BlockSpec(
                1,
                listOf(step(key, phase, it, it.optionalObject("alert"), it.optionalString("displayName"))),
            )
        }

        val warmup = single("warmup", Phase.WARMUP)
        val intervals = json.objects("blocks").mapIndexed { b, block ->
            val iterations = block.int("iterations")
            if (iterations < 1) throw WorkoutkitError.invalidArgument("${block.path}.iterations", "integer >= 1")
            val steps = block.objects("steps").mapIndexed { s, interval ->
                val nested = interval.optionalObject("step")
                step(
                    "blocks[$b].steps[$s]",
                    interval.enumValue("purpose", purposes),
                    nested ?: interval,
                    interval.optionalObject("alert") ?: nested?.optionalObject("alert"),
                    nested?.optionalString("displayName"),
                )
            }
            if (steps.isEmpty()) {
                issues += ValidationIssue(
                    ValidationIssue.Code.invalidWorkout,
                    "blocks[$b]",
                    "blocks[$b]: an interval block needs at least one step",
                )
            }
            BlockSpec(iterations, steps)
        }
        if (intervals.isEmpty()) {
            issues += ValidationIssue(
                ValidationIssue.Code.missingBlocks,
                "blocks",
                "A custom workout needs at least one interval block",
            )
        }
        val cooldown = single("cooldown", Phase.COOLDOWN)
        return PlanSpec(
            types.session,
            json.optionalString("displayName")?.ifEmpty { null },
            listOfNotNull(warmup) + intervals + listOfNotNull(cooldown),
        )
    }

    private fun goal(json: JsonReader): GoalSpec = when (json.string("type")) {
        "open" -> GoalSpec.Open
        "distance" -> GoalSpec.Distance(json.positiveDouble("targetValue") * json.enumValue("unit", meters))
        "time" -> GoalSpec.Time(json.positiveDouble("targetDuration"))
        "energy" ->
            GoalSpec.ActiveEnergy(json.positiveDouble("targetValue") * json.enumValue("unit", kilocalories))
        "poolSwimDistanceWithTime" -> GoalSpec.DistanceInTime(
            json.positiveDouble("targetValue") * json.enumValue("unit", meters),
            json.positiveDouble("targetDuration"),
        )
        else -> throw WorkoutkitError.invalidArgument("${json.path}.type", "a known goal type")
    }

    /**
     * Health Connect targets always have a minimum and a maximum, so zone and
     * threshold alerts are reported as issues instead of being approximated.
     */
    private fun target(json: JsonReader, path: String, issues: MutableList<ValidationIssue>): TargetSpec? {
        val type = json.string("type")
        return when (type) {
            "heartRateRange" -> range(json).let { (min, max) ->
                TargetSpec.HeartRate(min.roundToInt(), max.roundToInt())
            }
            "cadenceRange" -> range(json).let { (min, max) -> TargetSpec.Cadence(min, max) }
            "powerRange" -> range(json).let { (min, max) -> TargetSpec.Power(min, max) }
            // Pace alerts arrive with precomputed speed fields.
            "speedRange", "paceRange" -> {
                val factor = json.enumValue("unitSpeed", metersPerSecond)
                range(json).let { (min, max) -> TargetSpec.Speed(min * factor, max * factor) }
            }
            "heartRateZone", "powerZone",
            "cadenceThreshold", "powerThreshold", "speedThreshold", "paceThreshold",
            -> {
                issues += ValidationIssue(
                    ValidationIssue.Code.unsupportedAlert,
                    path,
                    "$path: $type alerts are not supported on Android, use a range alert",
                )
                null
            }
            else -> throw WorkoutkitError.invalidArgument("${json.path}.type", "a known alert type")
        }
    }

    private fun range(json: JsonReader): Pair<Double, Double> {
        val lower = json.double("lowerBound")
        val upper = json.double("upperBound")
        if (lower < 0) throw WorkoutkitError.invalidArgument("${json.path}.lowerBound", "a value >= 0")
        if (lower > upper) throw WorkoutkitError.invalidArgument("${json.path}.lowerBound", "a value <= upperBound")
        return lower to upper
    }
}
