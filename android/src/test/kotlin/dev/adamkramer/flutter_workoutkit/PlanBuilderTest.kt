package dev.adamkramer.flutter_workoutkit

import android.health.connect.datatypes.ExerciseSegmentType as Segment
import android.health.connect.datatypes.ExerciseSessionType as Session
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DELTA = 1e-9

class PlanBuilderTest {
    private val open = mapOf("type" to "open")

    private fun goalOf(json: Map<String, Any?>) = build(customWorkout(json)).blocks.single().steps.single().goal

    private fun targetOf(json: Map<String, Any?>) =
        build(customWorkout(open, json)).blocks.single().steps.single().target

    /** The contract fixture without its one zone alert, which Android rejects. */
    private fun customFixture(): Map<String, Any?> {
        val workout = Fixtures.workout("custom_workout.json")
        return workout + ("warmup" to (workout["warmup"] as Map<*, *>) - "alert")
    }

    @Test
    fun buildsACustomWorkout() {
        val running = Segment.EXERCISE_SEGMENT_TYPE_RUNNING
        assertEquals(
            PlanSpec(
                Session.EXERCISE_SESSION_TYPE_RUNNING,
                "Intervals",
                listOf(
                    BlockSpec(
                        1,
                        listOf(StepSpec(running, Phase.WARMUP, GoalSpec.Time(300.0), description = "Easy warmup")),
                    ),
                    BlockSpec(
                        4,
                        listOf(
                            StepSpec(running, Phase.ACTIVE, GoalSpec.Distance(1000.0), TargetSpec.HeartRate(150, 170)),
                            StepSpec(running, Phase.RECOVERY, GoalSpec.Time(90.0)),
                        ),
                    ),
                    BlockSpec(
                        1,
                        listOf(
                            StepSpec(
                                running, Phase.ACTIVE, GoalSpec.Open, TargetSpec.Cadence(170.0, 185.0), "Strides",
                            ),
                        ),
                    ),
                    BlockSpec(1, listOf(StepSpec(running, Phase.COOLDOWN, GoalSpec.Time(300.0)))),
                ),
            ),
            build(customFixture()),
        )
    }

    @Test
    fun reportsWhereAnUnsupportedAlertIs() {
        val error = buildError(Fixtures.workout("custom_workout.json"))
        assertEquals("UNSUPPORTED_WORKOUT", error.code)
        val issue = error.issues.single()
        assertEquals(ValidationIssue.Code.unsupportedAlert, issue.code)
        assertEquals("warmup", issue.path)
    }

    @Test
    fun buildsSingleGoalPacerAndPoolWorkouts() {
        val energy = build(Fixtures.workout("single_goal_workout.json"))
        assertEquals(Session.EXERCISE_SESSION_TYPE_BIKING, energy.sessionType)
        assertEquals(GoalSpec.ActiveEnergy(500.0), energy.blocks.single().steps.single().goal)

        val swim = build(Fixtures.workout("single_goal_swimming_workout.json"))
        assertEquals(Session.EXERCISE_SESSION_TYPE_SWIMMING_POOL, swim.sessionType)

        val pacer = build(Fixtures.workout("pacer_workout.json"))
        assertEquals(GoalSpec.DistanceInTime(5000.0, 1500.0), pacer.blocks.single().steps.single().goal)

        val pool = build(Fixtures.workout("pool_swim_workout.json"))
        assertEquals(GoalSpec.DistanceInTime(100.0, 120.0), pool.blocks.single().steps.first().goal)
    }

    @Test
    fun convertsGoalUnits() {
        val goals = Fixtures.list("goals.json").map(::goalOf)
        assertEquals(
            listOf(
                GoalSpec.Open,
                GoalSpec.Distance(5000.0),
                GoalSpec.Distance(400 * 0.9144),
                GoalSpec.Time(90.0),
                GoalSpec.Time(7200.0),
                GoalSpec.Time(45.0),
                GoalSpec.ActiveEnergy(250.0),
                // 1000 small calories.
                GoalSpec.ActiveEnergy(1.0),
            ),
            goals,
        )
    }

    @Test
    fun mapsRangesAndRejectsZonesAndThresholds() {
        for (alert in Fixtures.list("alerts.json")) {
            val type = alert["type"] as String
            if (type.endsWith("Range")) {
                assertTrue(type, targetOf(alert) != null)
            } else {
                val issue = buildError(customWorkout(open, alert)).issues.single()
                assertEquals(type, ValidationIssue.Code.unsupportedAlert, issue.code)
                assertEquals("blocks[0].steps[0]", issue.path)
            }
        }
    }

    @Test
    fun convertsSpeedAndPaceToMetersPerSecond() {
        fun speed(type: String) =
            targetOf(Fixtures.list("alerts.json").single { it["type"] == type }) as TargetSpec.Speed

        assertEquals(28 / 3.6, speed("speedRange").minMetersPerSecond, DELTA)
        assertEquals(32 / 3.6, speed("speedRange").maxMetersPerSecond, DELTA)
        // 5:30 and 5:00 per kilometer.
        assertEquals(1000 / 330.0, speed("paceRange").minMetersPerSecond, DELTA)
        assertEquals(1000 / 300.0, speed("paceRange").maxMetersPerSecond, DELTA)
    }

    @Test
    fun anIntervalAlertOverridesTheStepAlert() {
        fun heartRate(max: Int) = mapOf("type" to "heartRateRange", "lowerBound" to 100, "upperBound" to max)
        val workout = customWorkout(open) + mapOf(
            "blocks" to listOf(
                mapOf(
                    "iterations" to 1,
                    "steps" to listOf(
                        mapOf(
                            "purpose" to "work",
                            "step" to mapOf("goal" to open, "alert" to heartRate(120)),
                            "alert" to heartRate(150),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(TargetSpec.HeartRate(100, 150), build(workout).blocks.single().steps.single().target)
    }

    @Test
    fun rejectsMultisportAndEmptyWorkouts() {
        val multisport = buildError(Fixtures.workout("swim_bike_run_workout.json"))
        assertEquals("UNSUPPORTED_WORKOUT", multisport.code)
        assertEquals(ValidationIssue.Code.unsupportedActivity, multisport.issues.single().code)

        val empty = buildError(customWorkout(open) + ("blocks" to emptyList<Any>()))
        assertEquals(ValidationIssue.Code.missingBlocks, empty.issues.single().code)

        val noSteps = mapOf("iterations" to 1, "steps" to emptyList<Any>())
        assertEquals("blocks[0]", buildError(customWorkout(open) + ("blocks" to listOf(noSteps))).issues.single().path)
    }

    @Test
    fun malformedJsonNamesThePath() {
        val error = buildError(customWorkout(mapOf("type" to "distance", "targetValue" to "5", "unit" to "meters")))
        assertEquals("INVALID_ARGUMENT", error.code)
        assertEquals("blocks[0].steps[0].goal.targetValue", error.issues.single().path)

        val reversed = mapOf("type" to "heartRateRange", "lowerBound" to 150, "upperBound" to 100)
        assertEquals("INVALID_ARGUMENT", buildError(customWorkout(open, reversed)).code)
        assertEquals("INVALID_ARGUMENT", buildError(emptyMap()).code)
    }

    @Test
    fun picksTheTypeFromTheLocation() {
        fun type(activity: String, location: String) =
            build(customWorkout(open) + mapOf("activityType" to activity, "location" to location)).sessionType
        assertEquals(Session.EXERCISE_SESSION_TYPE_RUNNING, type("running", "outdoor"))
        assertEquals(Session.EXERCISE_SESSION_TYPE_RUNNING_TREADMILL, type("running", "indoor"))
        assertEquals(Session.EXERCISE_SESSION_TYPE_BIKING_STATIONARY, type("cycling", "indoor"))
        assertEquals(Session.EXERCISE_SESSION_TYPE_SWIMMING_POOL, type("swimming", "indoor"))
        assertEquals(Session.EXERCISE_SESSION_TYPE_SWIMMING_OPEN_WATER, type("swimming", "outdoor"))
    }

    /** Fails when an activity is added to the Dart enum but not here. */
    @Test
    fun mapsEveryDartActivity() {
        val source = File(System.getProperty("fixtures")!!, "../../lib/src/enums/workout_activity_type.dart").readText()
        val body = source.substringAfter("enum WorkoutActivityType {").substringBefore("}").substringBefore(";")
        val dart = body.lines().map { it.trim() }
            .filterNot { it.startsWith("//") || it.startsWith("@") }
            .mapNotNull { Regex("^([a-z][A-Za-z]+)\\s*[,(]?").find(it)?.groupValues?.get(1) }
            .toSet()
        assertTrue("parsed only $dart", dart.size > 30)
        assertEquals(dart, ActivityTypes.names)
    }

    /** Saved and random workouts either build or are rejected with a reason. */
    @Test
    fun neverFailsUnexpectedly() {
        val workouts = Fixtures.list("random_workouts.json") +
            Fixtures.workout("samples.json").values.map {
                @Suppress("UNCHECKED_CAST")
                it as Map<String, Any?>
            }
        var built = 0
        for (workout in workouts) {
            try {
                assertRoundTrips(build(workout))
                built++
            } catch (error: WorkoutkitError) {
                assertEquals("$workout", "UNSUPPORTED_WORKOUT", error.code)
                assertTrue(error.issues.isNotEmpty())
            }
        }
        assertTrue("only $built built", built > 50)
    }

    /** A plan restored without its original JSON describes the same training. */
    private fun assertRoundTrips(spec: PlanSpec) {
        val again = build(PlanSpecSerializer.json(spec))
        assertEquals(spec, again)
    }
}
