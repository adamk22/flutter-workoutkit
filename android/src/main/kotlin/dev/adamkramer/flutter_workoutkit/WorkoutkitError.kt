package dev.adamkramer.flutter_workoutkit

/** A problem that prevents a workout from being saved. Mirrors the Swift `ValidationIssue`. */
internal data class ValidationIssue(val code: Code, val path: String?, val message: String) {
    /** Names mirror Dart's `WorkoutValidationIssueCode`. */
    @Suppress("EnumEntryName")
    enum class Code {
        unsupportedActivity,
        unsupportedAlert,
        missingBlocks,
        unsupportedOS,
        invalidWorkout,
    }

    fun toMap(): Map<String, Any> = buildMap {
        put("code", code.name)
        path?.let { put("path", it) }
        put("message", message)
    }
}

/** An error surfaced to Dart as `WorkoutkitException`. */
internal class WorkoutkitError(
    val code: String,
    override val message: String,
    val issues: List<ValidationIssue> = emptyList(),
) : Exception(message) {
    /** The error as validation issues, for `validate`. */
    val validationIssues: List<ValidationIssue>
        get() = issues.ifEmpty { listOf(ValidationIssue(ValidationIssue.Code.invalidWorkout, null, message)) }

    companion object {
        const val UNSUPPORTED_OS_MESSAGE =
            "Scheduling workouts requires Health Connect training plans (Android 14 or later, with current system updates)"

        /** [path] is a JSON path such as `$.blocks[0].iterations`. */
        fun invalidArgument(path: String, expected: String): WorkoutkitError {
            val message = "Invalid value at '$path': expected $expected"
            val relative = path.removePrefix("$").removePrefix(".").ifEmpty { null }
            return WorkoutkitError(
                "INVALID_ARGUMENT",
                message,
                listOf(ValidationIssue(ValidationIssue.Code.invalidWorkout, relative, message)),
            )
        }

        fun unsupportedWorkout(issues: List<ValidationIssue>) = WorkoutkitError(
            "UNSUPPORTED_WORKOUT",
            "Workout not supported by Health Connect: " + issues.joinToString("; ") { it.message },
            issues,
        )

        fun unsupportedOS() = WorkoutkitError(
            "UNSUPPORTED_OS",
            UNSUPPORTED_OS_MESSAGE,
            listOf(ValidationIssue(ValidationIssue.Code.unsupportedOS, null, UNSUPPORTED_OS_MESSAGE)),
        )

        fun unsupportedPlatform(feature: String) =
            WorkoutkitError("UNSUPPORTED_PLATFORM", "$feature is not available on Android")

        fun healthPermission(message: String) = WorkoutkitError("HEALTH_PERMISSION_ERROR", message)

        fun notFound(message: String) = WorkoutkitError("NOT_FOUND", message)

        fun unknown(message: String) = WorkoutkitError("UNKNOWN", message)
    }
}
