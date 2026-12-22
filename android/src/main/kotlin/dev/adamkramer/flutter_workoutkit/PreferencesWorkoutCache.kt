package dev.adamkramer.flutter_workoutkit

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Keeps each scheduled workout's Dart JSON in the app's private preferences. */
internal class PreferencesWorkoutCache(context: Context) : WorkoutCache {
    private val preferences = context.getSharedPreferences("flutter_workoutkit.plans", Context.MODE_PRIVATE)

    override val keys: Set<String> get() = preferences.all.keys.toSet()

    override fun get(key: String): Map<String, Any?>? =
        preferences.getString(key, null)?.let { toMap(JSONObject(it)) }

    override fun put(key: String, workout: Map<String, Any?>) =
        preferences.edit().putString(key, JSONObject(workout).toString()).apply()

    override fun remove(keys: Collection<String>) {
        if (keys.isEmpty()) return
        preferences.edit().apply { keys.forEach(::remove) }.apply()
    }

    private fun toMap(json: JSONObject): Map<String, Any?> =
        json.keys().asSequence().associateWith { toValue(json.get(it)) }

    private fun toValue(value: Any?): Any? = when (value) {
        JSONObject.NULL -> null
        is JSONObject -> toMap(value)
        is JSONArray -> (0 until value.length()).map { toValue(value.get(it)) }
        else -> value
    }
}
