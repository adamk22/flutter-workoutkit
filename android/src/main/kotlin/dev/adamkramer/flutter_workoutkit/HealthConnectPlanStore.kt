package dev.adamkramer.flutter_workoutkit

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.InsertRecordsResponse
import android.health.connect.ReadRecordsRequestUsingFilters
import android.health.connect.ReadRecordsResponse
import android.health.connect.RecordIdFilter
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.DataOrigin
import android.health.connect.datatypes.ExerciseCompletionGoal
import android.health.connect.datatypes.ExercisePerformanceGoal
import android.health.connect.datatypes.Metadata
import android.health.connect.datatypes.PlannedExerciseBlock
import android.health.connect.datatypes.PlannedExerciseSessionRecord
import android.health.connect.datatypes.PlannedExerciseStep
import android.health.connect.datatypes.units.Energy
import android.health.connect.datatypes.units.Length
import android.health.connect.datatypes.units.Power
import android.health.connect.datatypes.units.Velocity
import android.os.Build
import android.os.OutcomeReceiver
import android.os.ext.SdkExtensions
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import kotlin.math.roundToLong

/**
 * Stores plans as `PlannedExerciseSessionRecord`s.
 *
 * Uses the Health Connect API built into Android 14+ rather than the Jetpack
 * library: training plans only exist there, and the library would raise the
 * minSdk of every app that uses this plugin.
 */
// Every entry point is behind isSupported, which lint can't follow.
@SuppressLint("NewApi", "MissingPermission")
internal class HealthConnectPlanStore(
    private val context: Context,
    /** Small in tests, to cover reading several pages. */
    private val pageSize: Int = 1000,
) : PlanStore {
    private val manager by lazy { context.getSystemService(HealthConnectManager::class.java) }

    override val isSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) >= TRAINING_PLANS_EXTENSION &&
            manager != null

    override val hasPermission: Boolean
        get() = context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    override fun save(
        key: String,
        spec: PlanSpec,
        start: ZonedDateTime,
        duration: Duration,
        done: (Result<Unit>) -> Unit,
    ) {
        val metadata = Metadata.Builder()
            .setClientRecordId(key)
            .setClientRecordVersion(nextVersion())
            .build()
        val end = start.plus(duration)
        val record = PlannedExerciseSessionRecord
            .Builder(metadata, spec.sessionType, start.toInstant(), end.toInstant())
            .setStartZoneOffset(start.offset)
            .setEndZoneOffset(end.offset)
            .setTitle(spec.title)
            .setBlocks(spec.blocks.map(::toHealthConnect))
            .build()
        manager.insertRecords(
            listOf(record),
            context.mainExecutor,
            receiver<InsertRecordsResponse> { result -> done(result.map { }) },
        )
    }

    /**
     * Health Connect only replaces a plan by one with a higher version, so keep
     * counting up when the phone's clock is set back.
     */
    private fun nextVersion(): Long {
        val settings = context.getSharedPreferences("flutter_workoutkit", Context.MODE_PRIVATE)
        val version = maxOf(System.currentTimeMillis(), settings.getLong(LAST_VERSION, 0) + 1)
        settings.edit().putLong(LAST_VERSION, version).apply()
        return version
    }

    override fun list(done: (Result<List<StoredPlan>>) -> Unit) = readPage(null, emptyList(), done)

    private fun readPage(pageToken: Long?, previous: List<StoredPlan>, done: (Result<List<StoredPlan>>) -> Unit) {
        val request = ReadRecordsRequestUsingFilters.Builder(PlannedExerciseSessionRecord::class.java)
            .addDataOrigins(DataOrigin.Builder().setPackageName(context.packageName).build())
            .setTimeRangeFilter(
                // Without an explicit end, plans further ahead are left out.
                TimeInstantRangeFilter.Builder()
                    .setStartTime(Instant.EPOCH)
                    .setEndTime(Instant.ofEpochSecond(FAR_FUTURE_SECONDS))
                    .build(),
            )
            .setPageSize(pageSize)
        // A page token already implies the order; setting both is rejected.
        if (pageToken == null) request.setAscending(true) else request.setPageToken(pageToken)
        manager.readRecords(
            request.build(),
            context.mainExecutor,
            receiver<ReadRecordsResponse<PlannedExerciseSessionRecord>> { result ->
                result.mapCatching { response ->
                    previous + response.records.mapNotNull(::fromHealthConnect) to response.nextPageToken
                }.fold(
                    onSuccess = { (plans, next) ->
                        if (next == NO_MORE_PAGES) {
                            done(Result.success(plans))
                        } else {
                            reportingErrors(done) { readPage(next, plans, done) }
                        }
                    },
                    onFailure = { done(Result.failure(it)) },
                )
            },
        )
    }

    override fun delete(keys: List<String>, done: (Result<Unit>) -> Unit) = manager.deleteRecords(
        keys.map { RecordIdFilter.fromClientRecordId(PlannedExerciseSessionRecord::class.java, it) },
        context.mainExecutor,
        receiver<Void> { result -> done(result.map { }) },
    )

    private fun <T> receiver(done: (Result<T>) -> Unit) = object : OutcomeReceiver<T, HealthConnectException> {
        override fun onResult(result: T) = done(Result.success(result))

        override fun onError(error: HealthConnectException) {
            val message = error.message ?: "Health Connect error ${error.errorCode}"
            done(
                Result.failure(
                    if (error.errorCode == HealthConnectException.ERROR_SECURITY) {
                        WorkoutkitError.healthPermission(message)
                    } else {
                        WorkoutkitError.unknown(message)
                    },
                ),
            )
        }
    }

    // region PlanSpec to Health Connect

    private fun toHealthConnect(block: BlockSpec): PlannedExerciseBlock =
        PlannedExerciseBlock.Builder(block.repetitions).setSteps(block.steps.map(::toHealthConnect)).build()

    private fun toHealthConnect(step: StepSpec): PlannedExerciseStep {
        val category = when (step.phase) {
            Phase.WARMUP -> PlannedExerciseStep.EXERCISE_CATEGORY_WARMUP
            Phase.ACTIVE -> PlannedExerciseStep.EXERCISE_CATEGORY_ACTIVE
            Phase.RECOVERY -> PlannedExerciseStep.EXERCISE_CATEGORY_RECOVERY
            Phase.COOLDOWN -> PlannedExerciseStep.EXERCISE_CATEGORY_COOLDOWN
        }
        return PlannedExerciseStep.Builder(step.segmentType, category, toHealthConnect(step.goal))
            .setDescription(step.description)
            .setPerformanceGoals(listOfNotNull(step.target?.let(::toHealthConnect)))
            .build()
    }

    private fun toHealthConnect(goal: GoalSpec): ExerciseCompletionGoal = when (goal) {
        GoalSpec.Open -> ExerciseCompletionGoal.UnspecifiedGoal.INSTANCE
        is GoalSpec.Distance -> ExerciseCompletionGoal.DistanceGoal(Length.fromMeters(goal.meters))
        is GoalSpec.Time -> ExerciseCompletionGoal.DurationGoal(duration(goal.seconds))
        // Jetpack calls this DistanceAndDurationGoal: cover the distance in
        // the time, and rest for whatever is left of it.
        is GoalSpec.DistanceInTime -> ExerciseCompletionGoal.DistanceWithVariableRestGoal(
            Length.fromMeters(goal.meters),
            duration(goal.seconds),
        )
        is GoalSpec.ActiveEnergy ->
            ExerciseCompletionGoal.ActiveCaloriesBurnedGoal(Energy.fromCalories(goal.kilocalories * 1000))
    }

    private fun toHealthConnect(target: TargetSpec): ExercisePerformanceGoal = when (target) {
        is TargetSpec.HeartRate -> ExercisePerformanceGoal.HeartRateGoal(target.min, target.max)
        is TargetSpec.Cadence -> ExercisePerformanceGoal.CadenceGoal(target.min, target.max)
        is TargetSpec.Power ->
            ExercisePerformanceGoal.PowerGoal(Power.fromWatts(target.minWatts), Power.fromWatts(target.maxWatts))
        is TargetSpec.Speed -> ExercisePerformanceGoal.SpeedGoal(
            Velocity.fromMetersPerSecond(target.minMetersPerSecond),
            Velocity.fromMetersPerSecond(target.maxMetersPerSecond),
        )
    }

    private fun duration(seconds: Double) = Duration.ofMillis((seconds * 1000).roundToLong())

    // endregion

    // region Health Connect to PlanSpec

    private fun fromHealthConnect(record: PlannedExerciseSessionRecord): StoredPlan? {
        val key = record.metadata.clientRecordId ?: return null
        val spec = PlanSpec(
            record.exerciseType,
            record.title?.toString(),
            record.blocks.map { block -> BlockSpec(block.repetitions, block.steps.map(::fromHealthConnect)) },
        )
        return StoredPlan(key, spec, complete = record.completedExerciseSessionId != null)
    }

    private fun fromHealthConnect(step: PlannedExerciseStep): StepSpec = StepSpec(
        step.exerciseType,
        when (step.exerciseCategory) {
            PlannedExerciseStep.EXERCISE_CATEGORY_WARMUP -> Phase.WARMUP
            PlannedExerciseStep.EXERCISE_CATEGORY_COOLDOWN -> Phase.COOLDOWN
            PlannedExerciseStep.EXERCISE_CATEGORY_RECOVERY,
            PlannedExerciseStep.EXERCISE_CATEGORY_REST,
            -> Phase.RECOVERY
            else -> Phase.ACTIVE
        },
        when (val goal = step.completionGoal) {
            is ExerciseCompletionGoal.DistanceGoal -> GoalSpec.Distance(goal.distance.inMeters)
            is ExerciseCompletionGoal.DurationGoal -> GoalSpec.Time(seconds(goal.duration))
            is ExerciseCompletionGoal.DistanceWithVariableRestGoal ->
                GoalSpec.DistanceInTime(goal.distance.inMeters, seconds(goal.duration))
            is ExerciseCompletionGoal.ActiveCaloriesBurnedGoal ->
                GoalSpec.ActiveEnergy(goal.activeCalories.inCalories / 1000)
            else -> GoalSpec.Open
        },
        step.performanceGoals.firstNotNullOfOrNull { goal ->
            when (goal) {
                is ExercisePerformanceGoal.HeartRateGoal -> TargetSpec.HeartRate(goal.minBpm, goal.maxBpm)
                is ExercisePerformanceGoal.CadenceGoal -> TargetSpec.Cadence(goal.minRpm, goal.maxRpm)
                is ExercisePerformanceGoal.PowerGoal ->
                    TargetSpec.Power(goal.minPower.inWatts, goal.maxPower.inWatts)
                is ExercisePerformanceGoal.SpeedGoal ->
                    TargetSpec.Speed(goal.minSpeed.inMetersPerSecond, goal.maxSpeed.inMetersPerSecond)
                else -> null
            }
        },
        step.description?.toString(),
    )

    private fun seconds(duration: Duration) = duration.toMillis() / 1000.0

    // endregion

    companion object {
        /** Also lets the app read back the plans it wrote. */
        const val PERMISSION = "android.permission.health.WRITE_PLANNED_EXERCISE"

        private const val TRAINING_PLANS_EXTENSION = 13
        private const val LAST_VERSION = "lastPlanVersion"
        private const val NO_MORE_PAGES = -1L

        /**
         * The year 3000. Not an `Instant`: that would be created when the app
         * starts, which crashes Android versions before 8.
         */
        private const val FAR_FUTURE_SECONDS = 32_503_680_000L
    }
}
