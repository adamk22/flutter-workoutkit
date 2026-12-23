package dev.adamkramer.flutter_workoutkit

import android.content.Context
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.InsertRecordsResponse
import android.health.connect.ReadRecordsRequestUsingIds
import android.health.connect.ReadRecordsResponse
import android.health.connect.RecordIdFilter
import android.health.connect.datatypes.ExerciseSessionRecord
import android.health.connect.datatypes.ExerciseSessionType
import android.health.connect.datatypes.Metadata
import android.health.connect.datatypes.PlannedExerciseSessionRecord
import android.os.OutcomeReceiver
import java.time.Instant

/**
 * Plays the app that records a planned workout.
 *
 * Not part of the test class, which must also load on Android versions without
 * Health Connect.
 */
internal class WorkoutApp(private val context: Context) {
    private val manager = context.getSystemService(HealthConnectManager::class.java)

    fun planId(key: String, done: (Result<String>) -> Unit) = manager.readRecords(
        ReadRecordsRequestUsingIds.Builder(PlannedExerciseSessionRecord::class.java).addClientRecordId(key).build(),
        context.mainExecutor,
        receiver<ReadRecordsResponse<PlannedExerciseSessionRecord>, String>(done) { it.records.single().metadata.id },
    )

    fun recordRun(planId: String, done: (Result<String>) -> Unit) {
        val end = Instant.now().minusSeconds(60)
        val run = ExerciseSessionRecord.Builder(
            Metadata.Builder().build(),
            end.minusSeconds(1800),
            end,
            ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING,
        ).setPlannedExerciseSessionId(planId).build()
        manager.insertRecords(
            listOf(run),
            context.mainExecutor,
            receiver<InsertRecordsResponse, String>(done) { it.records.single().metadata.id },
        )
    }

    fun deleteRun(id: String, done: (Result<Unit>) -> Unit) = manager.deleteRecords(
        listOf(RecordIdFilter.fromId(ExerciseSessionRecord::class.java, id)),
        context.mainExecutor,
        receiver<Void, Unit>(done) { },
    )

    private fun <T, R> receiver(done: (Result<R>) -> Unit, map: (T) -> R) =
        object : OutcomeReceiver<T, HealthConnectException> {
            override fun onResult(result: T) = done(runCatching { map(result) })

            override fun onError(error: HealthConnectException) = done(Result.failure(error))
        }
}
