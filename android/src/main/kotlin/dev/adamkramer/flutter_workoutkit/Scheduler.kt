package dev.adamkramer.flutter_workoutkit

import java.time.DateTimeException
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** Small persistent string map; `SharedPreferences` in the app. */
internal interface WorkoutCache {
    val keys: Set<String>
    fun get(key: String): Map<String, Any?>?
    fun put(key: String, workout: Map<String, Any?>)
    fun remove(keys: Collection<String>)
}

/**
 * Schedules workouts as training plans.
 *
 * Health Connect has no field for the original workout (units, exact activity,
 * workout type), so that is kept in [cache] and Health Connect decides which
 * plans exist.
 */
@android.annotation.TargetApi(android.os.Build.VERSION_CODES.O)
internal class Scheduler(
    private val store: PlanStore,
    private val cache: WorkoutCache,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val newId: () -> String = { java.util.UUID.randomUUID().toString() },
) {
    /** Identifies a plan by workout id and local date, since one workout can be scheduled twice. */
    private data class Key(val id: String, val date: LocalDateTime) {
        override fun toString() = "$PREFIX$id@$date"

        companion object {
            const val PREFIX = "flutter_workoutkit:"

            /** Null for plans the app saved some other way; those are left alone. */
            fun parse(value: String): Key? {
                if (!value.startsWith(PREFIX)) return null
                val parts = value.removePrefix(PREFIX).split("@")
                if (parts.size != 2) return null
                return try {
                    Key(parts[0], LocalDateTime.parse(parts[1]))
                } catch (_: DateTimeParseException) {
                    null
                }
            }
        }
    }

    fun schedule(arguments: Any?, done: (Result<Map<String, Any?>>) -> Unit) {
        val json = JsonReader(arguments)
        val workout = json.obj("workout")
        val spec = PlanBuilder.build(workout)
        val id = (workout.optionalString("id") ?: newId()).uppercase()
        if (!UUID.matches(id)) throw WorkoutkitError.invalidArgument("${workout.path}.id", "UUID string")
        // Resolves times skipped by daylight saving to the time that exists.
        val start = date(json.obj("date")).atZone(zone())
        val key = Key(id, start.toLocalDateTime())

        @Suppress("UNCHECKED_CAST")
        val original = ((arguments as Map<String, Any?>)["workout"] as Map<String, Any?>) + ("id" to id)
        store.save(key.toString(), spec, start, estimatedDuration(spec)) { result ->
            done(
                result.mapCatching {
                    cache.put(key.toString(), original)
                    scheduled(key, original, complete = false)
                },
            )
        }
    }

    fun list(done: (Result<List<Map<String, Any?>>>) -> Unit) {
        val cached = cache.keys
        store.list { result ->
            done(
                result.mapCatching { plans ->
                    // Forget plans the user deleted in Health Connect.
                    cache.remove(cached - plans.map { it.key }.toSet())
                    plans.mapNotNull { plan ->
                        val key = Key.parse(plan.key) ?: return@mapNotNull null
                        val workout = cache.get(plan.key) ?: (PlanSpecSerializer.json(plan.spec) + ("id" to key.id))
                        key to scheduled(key, workout, plan.complete)
                    }.sortedBy { it.first.date }.map { it.second }
                },
            )
        }
    }

    fun remove(arguments: Any?, done: (Result<Unit>) -> Unit) {
        val json = JsonReader(arguments)
        val key = Key(json.string("id").uppercase(), date(json.obj("date"))).toString()
        store.list { result ->
            result.fold(
                onSuccess = { plans ->
                    if (plans.any { it.key == key }) {
                        delete(listOf(key), done)
                    } else {
                        done(
                            Result.failure(
                                WorkoutkitError.notFound(
                                    "No scheduled workout with id ${json.string("id")} at that date",
                                ),
                            ),
                        )
                    }
                },
                onFailure = { done(Result.failure(it)) },
            )
        }
    }

    fun removeAll(done: (Result<Unit>) -> Unit) = store.list { result ->
        result.fold(
            onSuccess = { plans ->
                val keys = plans.map { it.key }.filter { Key.parse(it) != null }
                if (keys.isEmpty()) done(Result.success(Unit)) else delete(keys, done)
            },
            onFailure = { done(Result.failure(it)) },
        )
    }

    private fun delete(keys: List<String>, done: (Result<Unit>) -> Unit) = reportingErrors(done) {
        store.delete(keys) { result -> done(result.onSuccess { cache.remove(keys) }) }
    }

    private fun scheduled(key: Key, workout: Map<String, Any?>, complete: Boolean) = mapOf(
        "workout" to workout,
        "date" to mapOf(
            "year" to key.date.year,
            "month" to key.date.monthValue,
            "day" to key.date.dayOfMonth,
            "hour" to key.date.hour,
            "minute" to key.date.minute,
        ),
        "complete" to complete,
    )

    private fun date(json: JsonReader): LocalDateTime = try {
        LocalDateTime.of(json.int("year"), json.int("month"), json.int("day"), json.int("hour"), json.int("minute"))
    } catch (_: DateTimeException) {
        throw WorkoutkitError.invalidArgument(json.path, "a valid date")
    }

    companion object {
        private val UUID = Regex("[0-9A-F]{8}(-[0-9A-F]{4}){3}-[0-9A-F]{12}")

        private const val DEFAULT_SPEED = 2.5 // m/s, about 6:40 per km
        private const val DEFAULT_STEP_SECONDS = 600.0

        /**
         * Health Connect needs an end time. Timed steps are exact, distances
         * use the target speed or an easy run, and other steps count as 10
         * minutes.
         */
        fun estimatedDuration(spec: PlanSpec): Duration {
            val seconds = spec.blocks.sumOf { block -> block.repetitions * block.steps.sumOf(::estimatedSeconds) }
            return Duration.ofSeconds(seconds.toLong().coerceIn(60, Duration.ofDays(1).seconds))
        }

        private fun estimatedSeconds(step: StepSpec): Double = when (val goal = step.goal) {
            is GoalSpec.Time -> goal.seconds
            is GoalSpec.DistanceInTime -> goal.seconds
            is GoalSpec.Distance -> {
                val target = step.target as? TargetSpec.Speed
                val speed = target?.let { (it.minMetersPerSecond + it.maxMetersPerSecond) / 2 } ?: 0.0
                goal.meters / if (speed > 0) speed else DEFAULT_SPEED
            }
            is GoalSpec.ActiveEnergy, GoalSpec.Open -> DEFAULT_STEP_SECONDS
        }
    }
}
