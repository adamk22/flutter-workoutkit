package dev.adamkramer.flutter_workoutkit

/**
 * Typed access to the JSON maps sent from Dart, so malformed input becomes an
 * `INVALID_ARGUMENT` error that names the path instead of a cast exception.
 */
internal class JsonReader(value: Any?, val path: String = "$") {
    private val json: Map<*, *> =
        value as? Map<*, *> ?: throw WorkoutkitError.invalidArgument(path, "object")

    private fun fail(key: String, expected: String): Nothing =
        throw WorkoutkitError.invalidArgument("$path.$key", expected)

    fun optionalString(key: String): String? =
        json[key]?.let { it as? String ?: fail(key, "string") }

    fun string(key: String): String = optionalString(key) ?: fail(key, "string")

    fun double(key: String): Double {
        val number = (json[key] as? Number)?.toDouble()
        return if (number != null && number.isFinite()) number else fail(key, "number")
    }

    fun positiveDouble(key: String): Double =
        double(key).also { if (it <= 0) fail(key, "a value > 0") }

    fun int(key: String): Int {
        val number = double(key)
        if (number % 1.0 != 0.0 || number < Int.MIN_VALUE || number > Int.MAX_VALUE) fail(key, "integer")
        return number.toInt()
    }

    fun optionalObject(key: String): JsonReader? = json[key]?.let { JsonReader(it, "$path.$key") }

    fun obj(key: String): JsonReader = optionalObject(key) ?: fail(key, "object")

    fun objects(key: String): List<JsonReader> {
        val list = json[key] as? List<*> ?: fail(key, "array")
        return list.mapIndexed { index, item -> JsonReader(item, "$path.$key[$index]") }
    }

    fun <T> enumValue(key: String, table: Map<String, T>): T =
        table[string(key)] ?: fail(key, "one of ${table.keys.sorted().joinToString()}")
}
