package dev.adamkramer.flutter_workoutkit

import java.time.Duration
import java.time.ZonedDateTime

/** A plan read back from Health Connect. */
internal data class StoredPlan(val key: String, val spec: PlanSpec, val complete: Boolean)

/**
 * Saves training plans under a key chosen by [Scheduler]. Tests use a fake.
 * Callbacks run on the main thread.
 */
internal interface PlanStore {
    val isSupported: Boolean
    val hasPermission: Boolean

    /** Saves the plan, replacing one with the same key. */
    fun save(key: String, spec: PlanSpec, start: ZonedDateTime, duration: Duration, done: (Result<Unit>) -> Unit)

    /** Every plan this app has saved. */
    fun list(done: (Result<List<StoredPlan>>) -> Unit)

    fun delete(keys: List<String>, done: (Result<Unit>) -> Unit)
}

/**
 * Runs [call], and passes on what it throws. Inside a callback, an uncaught
 * exception would crash the app instead of reaching Dart.
 */
internal inline fun <T> reportingErrors(done: (Result<T>) -> Unit, call: () -> Unit) {
    try {
        call()
    } catch (error: Exception) {
        done(Result.failure(error))
    }
}
