package dev.adamkramer.flutter_workoutkit

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertThrows

/** Loads the JSON contract fixtures from `<repo>/test/fixtures`. */
internal object Fixtures {
    private val directory = File(System.getProperty("fixtures")!!)

    @Suppress("UNCHECKED_CAST")
    fun workout(name: String) = toValue(JSONObject(read(name))) as Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    fun list(name: String) = toValue(JSONArray(read(name))) as List<Map<String, Any?>>

    fun legacyNames(): List<String> =
        File(directory, "legacy_0.0.11").list()!!.filter { it.endsWith(".json") }.map { "legacy_0.0.11/$it" }

    private fun read(name: String) = File(directory, name).readText()

    private fun toValue(value: Any?): Any? = when (value) {
        JSONObject.NULL -> null
        is JSONObject -> value.keys().asSequence().associateWith { toValue(value.get(it)) }
        is JSONArray -> (0 until value.length()).map { toValue(value.get(it)) }
        else -> value
    }
}

internal fun build(workout: Map<String, Any?>) = PlanBuilder.build(JsonReader(workout))

internal fun buildError(workout: Map<String, Any?>): WorkoutkitError =
    assertThrows(WorkoutkitError::class.java) { build(workout) }

internal fun customWorkout(goal: Map<String, Any?>, alert: Map<String, Any?>? = null) = mapOf(
    "workoutType" to "customWorkout",
    "activityType" to "running",
    "location" to "outdoor",
    "displayName" to "Test",
    "blocks" to listOf(
        mapOf(
            "iterations" to 1,
            "steps" to listOf(mapOf("purpose" to "work", "goal" to goal, "alert" to alert)),
        ),
    ),
)
