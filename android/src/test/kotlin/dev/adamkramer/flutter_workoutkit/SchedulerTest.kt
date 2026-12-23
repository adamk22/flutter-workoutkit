package dev.adamkramer.flutter_workoutkit

import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ID = "6F1D5A3E-2B7C-4E8A-9D10-3C5B7A9E1F24"

private class FakeStore : PlanStore {
    data class Saved(val spec: PlanSpec, val start: ZonedDateTime, val duration: Duration)

    val plans = linkedMapOf<String, Saved>()
    var failure: Throwable? = null
    var deleteError: Exception? = null

    override val isSupported = true
    override val hasPermission = true

    private fun <T> result(value: () -> T): Result<T> =
        failure?.let { Result.failure(it) } ?: Result.success(value())

    override fun save(
        key: String, spec: PlanSpec, start: ZonedDateTime, duration: Duration, done: (Result<Unit>) -> Unit,
    ) = done(result { plans[key] = Saved(spec, start, duration) })

    override fun list(done: (Result<List<StoredPlan>>) -> Unit) =
        done(result { plans.map { StoredPlan(it.key, it.value.spec, complete = false) } })

    override fun delete(keys: List<String>, done: (Result<Unit>) -> Unit) {
        deleteError?.let { throw it }
        done(result { plans.keys.removeAll(keys.toSet()) }.map { })
    }
}

private class FakeCache : WorkoutCache {
    val workouts = mutableMapOf<String, Map<String, Any?>>()
    override val keys get() = workouts.keys.toSet()
    override fun get(key: String) = workouts[key]
    override fun put(key: String, workout: Map<String, Any?>) {
        workouts[key] = workout
    }
    override fun remove(keys: Collection<String>) {
        workouts.keys.removeAll(keys.toSet())
    }
}

class SchedulerTest {
    private val store = FakeStore()
    private val cache = FakeCache()
    private val scheduler = Scheduler(store, cache, { ZoneId.of("Europe/Amsterdam") }, { ID.lowercase() })
    private val pacer = Fixtures.workout("pacer_workout.json")

    private fun date(day: Int, hour: Int = 7, minute: Int = 0, month: Int = 10) =
        mapOf("year" to 2027, "month" to month, "day" to day, "hour" to hour, "minute" to minute)

    private fun <T> await(call: ((Result<T>) -> Unit) -> Unit): T {
        var result: Result<T>? = null
        call { result = it }
        return result!!.getOrThrow()
    }

    private fun schedule(workout: Map<String, Any?>, date: Map<String, Int>) =
        await { scheduler.schedule(mapOf("workout" to workout, "date" to date), it) }

    private fun list() = await(scheduler::list)

    @Test
    fun reportsAnErrorThrownWhileRemoving() {
        await { scheduler.schedule(mapOf("workout" to pacer, "date" to date(1)), it) }
        store.deleteError = SecurityException("refused")
        assertThrows(SecurityException::class.java) { await(scheduler::removeAll) }
        assertThrows(SecurityException::class.java) {
            await { scheduler.remove(mapOf("id" to ID, "date" to date(1)), it) }
        }
    }

    @Test
    fun returnsWhatWasScheduled() {
        val scheduled = schedule(pacer, date(12))
        assertEquals(
            mapOf("workout" to pacer + ("id" to ID), "date" to date(12), "complete" to false),
            scheduled,
        )
        assertEquals(listOf(scheduled), list())
        val saved = store.plans.values.single()
        assertEquals("2027-10-12T07:00+02:00", saved.start.toOffsetDateTime().toString())
        assertEquals(Duration.ofMinutes(25), saved.duration)
    }

    @Test
    fun oneWorkoutCanBeScheduledOnSeveralDates() {
        val workout = pacer + ("id" to ID)
        schedule(workout, date(13))
        schedule(workout, date(12))
        schedule(workout, date(12))
        assertEquals(listOf(date(12), date(13)), list().map { it["date"] })

        await<Unit> { scheduler.remove(mapOf("id" to ID.lowercase(), "date" to date(12)), it) }
        assertEquals(listOf(date(13)), list().map { it["date"] })
        assertEquals(1, cache.workouts.size)
    }

    @Test
    fun removingAnUnknownWorkoutFails() {
        schedule(pacer, date(12))
        val error = assertThrows(WorkoutkitError::class.java) {
            await<Unit> { scheduler.remove(mapOf("id" to ID, "date" to date(14)), it) }
        }
        assertEquals("NOT_FOUND", error.code)
    }

    @Test
    fun leavesPlansTheAppSavedElsewhereAlone() {
        schedule(pacer, date(12))
        store.plans["made-by-another-package"] = store.plans.values.first()
        assertEquals(1, list().size)
        await(scheduler::removeAll)
        assertEquals(setOf("made-by-another-package"), store.plans.keys)
        await(scheduler::removeAll)
    }

    @Test
    fun rebuildsWorkoutsWhenTheOriginalIsGone() {
        schedule(pacer, date(12))
        cache.workouts.clear()
        @Suppress("UNCHECKED_CAST")
        val workout = list().single()["workout"] as Map<String, Any?>
        assertEquals("customWorkout", workout["workoutType"])
        assertEquals(ID, workout["id"])
    }

    @Test
    fun forgetsPlansDeletedInHealthConnect() {
        schedule(pacer, date(12))
        store.plans.clear()
        assertTrue(list().isEmpty())
        assertTrue(cache.workouts.isEmpty())
    }

    @Test
    fun aFailedSaveKeepsNothing() {
        store.failure = WorkoutkitError.unknown("nope")
        assertThrows(WorkoutkitError::class.java) { schedule(pacer, date(12)) }
        assertTrue(cache.workouts.isEmpty())
    }

    @Test
    fun rejectsInvalidIdsAndDates() {
        for ((workout, date) in listOf(pacer + ("id" to "nope") to date(12), pacer to date(31, month = 2))) {
            val error = assertThrows(WorkoutkitError::class.java) { schedule(workout, date) }
            assertEquals("INVALID_ARGUMENT", error.code)
        }
    }

    @Test
    fun aTimeSkippedByDaylightSavingMovesForward() {
        // 28 March 2027, 02:30 doesn't exist in Amsterdam.
        val scheduled = schedule(pacer, date(28, hour = 2, minute = 30, month = 3))
        assertEquals(date(28, hour = 3, minute = 30, month = 3), scheduled["date"])
        await<Unit> { scheduler.remove(mapOf("id" to ID, "date" to scheduled["date"]), it) }
        assertTrue(store.plans.isEmpty())
    }

    @Test
    fun estimatesTheDuration() {
        fun estimate(goal: Map<String, Any?>, alert: Map<String, Any?>? = null) =
            Scheduler.estimatedDuration(build(customWorkout(goal, alert))).seconds

        val kilometer = mapOf("type" to "distance", "targetValue" to 1, "unit" to "kilometers")
        val speed = mapOf(
            "type" to "speedRange", "lowerBound" to 4, "upperBound" to 6, "unitSpeed" to "metersPerSecond",
        )
        assertEquals(400, estimate(kilometer))
        assertEquals(200, estimate(kilometer, speed))
        assertEquals(600, estimate(mapOf("type" to "open")))
        assertEquals(60, estimate(mapOf("type" to "time", "targetDuration" to 5)))
    }
}
