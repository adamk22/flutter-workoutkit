package dev.adamkramer.flutter_workoutkit

import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.InsertRecordsResponse
import android.health.connect.ReadRecordsRequestUsingIds
import android.health.connect.ReadRecordsResponse
import android.health.connect.RecordIdFilter
import android.health.connect.datatypes.ExerciseSegmentType
import android.health.connect.datatypes.ExerciseSessionRecord
import android.health.connect.datatypes.ExerciseSessionType
import android.health.connect.datatypes.Metadata
import android.health.connect.datatypes.PlannedExerciseSessionRecord
import android.os.OutcomeReceiver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Writes plans to the device's real Health Connect and reads them back. */
@RunWith(AndroidJUnit4::class)
class HealthConnectPlanStoreTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val store = HealthConnectPlanStore(instrumentation.targetContext, pageSize = 2)
    private val start = ZonedDateTime.now().plusYears(1).withNano(0)

    private fun <T> await(call: ((Result<T>) -> Unit) -> Unit): T {
        val queue = ArrayBlockingQueue<Result<T>>(1)
        instrumentation.runOnMainSync { call(queue::add) }
        return checkNotNull(queue.poll(30, TimeUnit.SECONDS)) { "Health Connect didn't answer" }.getOrThrow()
    }

    private fun <T> receiver(done: (Result<T>) -> Unit) = object : OutcomeReceiver<T, HealthConnectException> {
        override fun onResult(result: T) = done(Result.success(result))

        override fun onError(error: HealthConnectException) = done(Result.failure(error))
    }

    private fun save(key: String, spec: PlanSpec) =
        await<Unit> { store.save(key, spec, start, Duration.ofMinutes(30), it) }

    private fun list() = await(store::list)

    private fun clear() = list().map { it.key }.let { keys ->
        if (keys.isNotEmpty()) await<Unit> { store.delete(keys, it) }
    }

    private fun plan(title: String?, vararg steps: StepSpec) =
        PlanSpec(ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING, title, listOf(BlockSpec(3, steps.toList())))

    private fun step(goal: GoalSpec, target: TargetSpec? = null, name: String? = null, phase: Phase = Phase.ACTIVE) =
        StepSpec(ExerciseSegmentType.EXERCISE_SEGMENT_TYPE_RUNNING, phase, goal, target, name)

    @Before
    fun setUp() {
        assumeTrue("needs Health Connect training plans", store.isSupported)
        for (permission in listOf(HealthConnectPlanStore.PERMISSION, WRITE_EXERCISE)) {
            instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, permission)
        }
        assertTrue(store.hasPermission)
        clear()
    }

    @After
    fun tearDown() {
        if (store.isSupported) clear()
    }

    @Test
    fun everyGoalTargetAndPhaseSurvivesARoundTrip() {
        val spec = plan(
            "Everything",
            step(GoalSpec.Open, TargetSpec.HeartRate(120, 150), "Named step", Phase.WARMUP),
            step(GoalSpec.Distance(1609.344), TargetSpec.Speed(3.0, 3.5)),
            step(GoalSpec.Time(90.0), TargetSpec.Cadence(80.0, 95.0), phase = Phase.RECOVERY),
            step(GoalSpec.DistanceInTime(100.0, 120.0), TargetSpec.Power(200.0, 250.0)),
            step(GoalSpec.ActiveEnergy(250.0), phase = Phase.COOLDOWN),
        )
        save("a", spec)
        assertEquals(listOf(StoredPlan("a", spec, complete = false)), list())
    }

    @Test
    fun everyActivityIsAccepted() {
        val types = ActivityTypes.names.flatMap { activity ->
            ActivityTypes.locations.keys.map { location ->
                ActivityTypes.of(JsonReader(mapOf("activityType" to activity, "location" to location)))
            }
        }.distinct()
        val specs = types.associate { (session, segment) ->
            "$session-$segment" to
                PlanSpec(session, null, listOf(BlockSpec(1, listOf(StepSpec(segment, Phase.ACTIVE, GoalSpec.Open)))))
        }
        specs.forEach(::save)
        assertEquals(specs, list().associate { it.key to it.spec })
    }

    /** What a workout app does when the user finishes a plan. */
    @Test
    fun aRecordedWorkoutCompletesThePlan() {
        save("a", plan("Done", step(GoalSpec.Open)))
        save("b", plan("Not done", step(GoalSpec.Open)))
        val manager = instrumentation.targetContext.getSystemService(HealthConnectManager::class.java)
        val executor = instrumentation.targetContext.mainExecutor

        val plans = await<ReadRecordsResponse<PlannedExerciseSessionRecord>> { done ->
            manager.readRecords(
                ReadRecordsRequestUsingIds.Builder(PlannedExerciseSessionRecord::class.java)
                    .addClientRecordId("a")
                    .build(),
                executor,
                receiver(done),
            )
        }
        val end = Instant.now().minusSeconds(60)
        val session = ExerciseSessionRecord.Builder(
            Metadata.Builder().build(),
            end.minusSeconds(1800),
            end,
            ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING,
        ).setPlannedExerciseSessionId(plans.records.single().metadata.id).build()
        val inserted = await<InsertRecordsResponse> { manager.insertRecords(listOf(session), executor, receiver(it)) }

        assertEquals(mapOf("a" to true, "b" to false), list().associate { it.key to it.complete })
        await<Void?> {
            manager.deleteRecords(
                listOf(RecordIdFilter.fromId(ExerciseSessionRecord::class.java, inserted.records.single().metadata.id)),
                executor,
                receiver(it),
            )
        }
    }

    @Test
    fun savingUnderTheSameKeyReplacesThePlan() {
        save("a", plan("Before", step(GoalSpec.Open)))
        val after = plan("After", step(GoalSpec.Time(60.0)))
        save("a", after)
        assertEquals(listOf(after), list().map { it.spec })
    }

    @Test
    fun readsEveryPageAndDeletesOnlyTheGivenKeys() {
        for (key in listOf("a", "b", "c")) save(key, plan(key, step(GoalSpec.Open)))
        assertEquals(setOf("a", "b", "c"), list().map { it.key }.toSet())
        await<Unit> { store.delete(listOf("a", "c"), it) }
        assertEquals(listOf("b"), list().map { it.key })
    }

    private companion object {
        const val WRITE_EXERCISE = "android.permission.health.WRITE_EXERCISE"
    }
}
