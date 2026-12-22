package dev.adamkramer.flutter_workoutkit

import android.health.connect.datatypes.ExerciseSegmentType as Segment
import android.health.connect.datatypes.ExerciseSessionType as Session

/**
 * Maps Dart's `WorkoutActivityType` to the closest Health Connect type. The
 * constants are inlined by the compiler, so this is safe on every Android
 * version.
 */
internal object ActivityTypes {
    data class Types(val session: Int, val segment: Int)

    enum class Place { UNKNOWN, INDOOR, OUTDOOR, POOL, OPEN_WATER }

    val locations = mapOf("unknown" to Place.UNKNOWN, "indoor" to Place.INDOOR, "outdoor" to Place.OUTDOOR)

    val swimmingLocations =
        mapOf("unknown" to Place.UNKNOWN, "pool" to Place.POOL, "openWater" to Place.OPEN_WATER)

    private fun session(type: Int) = Types(type, Segment.EXERCISE_SEGMENT_TYPE_OTHER_WORKOUT)

    private val other = session(Session.EXERCISE_SESSION_TYPE_OTHER_WORKOUT)

    /** When several activities share a type, [nameOf] picks the first. */
    private val activities = mapOf(
        "crossTraining" to other,
        "archery" to other,
        "badminton" to session(Session.EXERCISE_SESSION_TYPE_BADMINTON),
        "baseball" to session(Session.EXERCISE_SESSION_TYPE_BASEBALL),
        "basketball" to session(Session.EXERCISE_SESSION_TYPE_BASKETBALL),
        "bowling" to other,
        "boxing" to session(Session.EXERCISE_SESSION_TYPE_BOXING),
        "climbing" to session(Session.EXERCISE_SESSION_TYPE_ROCK_CLIMBING),
        "cycling" to Types(Session.EXERCISE_SESSION_TYPE_BIKING, Segment.EXERCISE_SEGMENT_TYPE_BIKING),
        "cardioDance" to session(Session.EXERCISE_SESSION_TYPE_DANCING),
        "socialDance" to session(Session.EXERCISE_SESSION_TYPE_DANCING),
        "dance" to session(Session.EXERCISE_SESSION_TYPE_DANCING),
        "elliptical" to Types(Session.EXERCISE_SESSION_TYPE_ELLIPTICAL, Segment.EXERCISE_SEGMENT_TYPE_ELLIPTICAL),
        "fitnessGaming" to other,
        "functionalStrengthTraining" to session(Session.EXERCISE_SESSION_TYPE_STRENGTH_TRAINING),
        "golf" to session(Session.EXERCISE_SESSION_TYPE_GOLF),
        "hiking" to Types(Session.EXERCISE_SESSION_TYPE_HIKING, Segment.EXERCISE_SEGMENT_TYPE_WALKING),
        // HealthKit doesn't say which kind of hockey.
        "hockey" to other,
        "jumpRope" to Types(Session.EXERCISE_SESSION_TYPE_OTHER_WORKOUT, Segment.EXERCISE_SEGMENT_TYPE_JUMP_ROPE),
        "martialArts" to session(Session.EXERCISE_SESSION_TYPE_MARTIAL_ARTS),
        "kickboxing" to session(Session.EXERCISE_SESSION_TYPE_MARTIAL_ARTS),
        "pilates" to Types(Session.EXERCISE_SESSION_TYPE_PILATES, Segment.EXERCISE_SEGMENT_TYPE_PILATES),
        "rowing" to session(Session.EXERCISE_SESSION_TYPE_ROWING),
        "rugby" to session(Session.EXERCISE_SESSION_TYPE_RUGBY),
        "running" to Types(Session.EXERCISE_SESSION_TYPE_RUNNING, Segment.EXERCISE_SEGMENT_TYPE_RUNNING),
        "sailing" to session(Session.EXERCISE_SESSION_TYPE_SAILING),
        "skatingSports" to session(Session.EXERCISE_SESSION_TYPE_SKATING),
        "soccer" to session(Session.EXERCISE_SESSION_TYPE_SOCCER),
        "stairs" to
            Types(Session.EXERCISE_SESSION_TYPE_STAIR_CLIMBING, Segment.EXERCISE_SEGMENT_TYPE_STAIR_CLIMBING),
        "swimming" to
            Types(Session.EXERCISE_SESSION_TYPE_SWIMMING_POOL, Segment.EXERCISE_SEGMENT_TYPE_SWIMMING_POOL),
        "tableTennis" to session(Session.EXERCISE_SESSION_TYPE_TABLE_TENNIS),
        "tennis" to session(Session.EXERCISE_SESSION_TYPE_TENNIS),
        "volleyball" to session(Session.EXERCISE_SESSION_TYPE_VOLLEYBALL),
        "walking" to Types(Session.EXERCISE_SESSION_TYPE_WALKING, Segment.EXERCISE_SEGMENT_TYPE_WALKING),
        "waterFitness" to other,
        "waterPolo" to session(Session.EXERCISE_SESSION_TYPE_WATER_POLO),
        "waterSports" to other,
        "wrestling" to session(Session.EXERCISE_SESSION_TYPE_MARTIAL_ARTS),
        "yoga" to Types(Session.EXERCISE_SESSION_TYPE_YOGA, Segment.EXERCISE_SEGMENT_TYPE_YOGA),
    )

    /** Types that depend on where the workout happens. */
    private val byPlace = mapOf(
        ("cycling" to Place.INDOOR) to
            Types(Session.EXERCISE_SESSION_TYPE_BIKING_STATIONARY, Segment.EXERCISE_SEGMENT_TYPE_BIKING_STATIONARY),
        ("running" to Place.INDOOR) to
            Types(Session.EXERCISE_SESSION_TYPE_RUNNING_TREADMILL, Segment.EXERCISE_SEGMENT_TYPE_RUNNING_TREADMILL),
        ("rowing" to Place.INDOOR) to
            Types(Session.EXERCISE_SESSION_TYPE_ROWING_MACHINE, Segment.EXERCISE_SEGMENT_TYPE_ROWING_MACHINE),
        ("swimming" to Place.INDOOR) to
            Types(Session.EXERCISE_SESSION_TYPE_SWIMMING_POOL, Segment.EXERCISE_SEGMENT_TYPE_SWIMMING_POOL),
        ("swimming" to Place.OUTDOOR) to openWater,
        ("swimming" to Place.OPEN_WATER) to openWater,
    )

    private val openWater
        get() = Types(
            Session.EXERCISE_SESSION_TYPE_SWIMMING_OPEN_WATER,
            Segment.EXERCISE_SEGMENT_TYPE_SWIMMING_OPEN_WATER,
        )

    val names: Set<String> get() = activities.keys

    fun of(json: JsonReader): Types {
        val activity = json.string("activityType")
        val types = json.enumValue("activityType", activities)
        val place = when {
            json.optionalString("swimmingLocation") != null -> json.enumValue("swimmingLocation", swimmingLocations)
            json.optionalString("location") != null -> json.enumValue("location", locations)
            else -> Place.UNKNOWN
        }
        return byPlace[activity to place] ?: types
    }

    /** The Dart activity and location for [types]; the reverse of [of]. */
    fun nameOf(types: Types): Pair<String, Place> =
        byPlace.entries.firstOrNull { it.value == types }?.key
            ?: ((activities.entries.firstOrNull { it.value == types }?.key ?: "crossTraining") to Place.UNKNOWN)
}
