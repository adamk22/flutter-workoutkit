package dev.adamkramer.flutter_workoutkit

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.PluginRegistry

/**
 * Experimental Android support: schedules workouts as Health Connect training
 * plans. Everything WorkoutKit-specific answers with `UNSUPPORTED_PLATFORM`.
 */
class WorkoutkitPlugin :
    FlutterPlugin,
    ActivityAware,
    MethodChannel.MethodCallHandler,
    PluginRegistry.RequestPermissionsResultListener {
    private lateinit var context: Context
    private lateinit var channel: MethodChannel
    private lateinit var store: PlanStore

    // Lazy because it uses java.time, which Android versions before 8 don't have.
    private val scheduler by lazy { Scheduler(store, PreferencesWorkoutCache(context)) }
    private var activityBinding: ActivityPluginBinding? = null
    private var pendingAuthorizations = mutableListOf<MethodChannel.Result>()

    private val settings get() = context.getSharedPreferences("flutter_workoutkit", Context.MODE_PRIVATE)

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        context = binding.applicationContext
        store = HealthConnectPlanStore(context)
        channel = MethodChannel(binding.binaryMessenger, "workoutkit")
        channel.setMethodCallHandler(this)
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel.setMethodCallHandler(null)
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        try {
            handle(call, result)
        } catch (error: Exception) {
            fail(result, error)
        }
    }

    private fun handle(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "getPlatformVersion" -> result.success("Android ${Build.VERSION.RELEASE}")
            "validate" -> result.success(validate(call.arguments))
            "scheduler.isSupported" -> result.success(store.isSupported)
            // Health Connect has no documented limit.
            "scheduler.maxAllowedScheduledWorkoutCount" -> result.success(Int.MAX_VALUE)
            "scheduler.authorizationState" -> {
                requireSupported()
                result.success(authorizationState())
            }
            "scheduler.requestAuthorization" -> {
                requireSupported()
                requestAuthorization(result)
            }
            "scheduler.schedule" -> authorized { scheduler.schedule(call.arguments, reply(result)) }
            "scheduler.scheduledWorkouts" -> authorized { scheduler.list(reply(result)) }
            "scheduler.remove" -> authorized { scheduler.remove(call.arguments, replyUnit(result)) }
            "scheduler.removeAll" -> authorized { scheduler.removeAll(replyUnit(result)) }
            "scheduler.markComplete" -> throw WorkoutkitError.unsupportedPlatform(
                "markComplete (Health Connect completes a plan when a workout app records it)",
            )
            "hasHealthPermissions", "zones.isSupported" -> result.success(false)
            "requestHealthPermissions" -> throw WorkoutkitError.unsupportedPlatform("requestHealthPermissions")
            "exportPlan" -> throw WorkoutkitError.unsupportedPlatform("exportWorkout")
            "importPlan" -> throw WorkoutkitError.unsupportedPlatform("importWorkout")
            "presentPreview" -> throw WorkoutkitError.unsupportedPlatform("presentPreview")
            else -> result.notImplemented()
        }
    }

    private fun validate(workout: Any?): Map<String, Any> {
        val issues = buildList {
            try {
                PlanBuilder.build(JsonReader(workout))
            } catch (error: WorkoutkitError) {
                addAll(error.validationIssues)
            }
            if (!store.isSupported) addAll(WorkoutkitError.unsupportedOS().issues)
        }
        return mapOf(
            "isValid" to issues.isEmpty(),
            "issues" to issues.map { it.message },
            "details" to issues.map { it.toMap() },
        )
    }

    private fun reply(result: MethodChannel.Result): (Result<Any?>) -> Unit = { outcome ->
        outcome.fold(onSuccess = result::success, onFailure = { fail(result, it) })
    }

    private fun replyUnit(result: MethodChannel.Result): (Result<Unit>) -> Unit = { outcome ->
        reply(result)(outcome.map { null })
    }

    private fun fail(result: MethodChannel.Result, error: Throwable) {
        val known = when (error) {
            is WorkoutkitError -> error
            // Health Connect's own range checks, e.g. a distance it considers impossible.
            is IllegalArgumentException -> WorkoutkitError.unsupportedWorkout(
                listOf(ValidationIssue(ValidationIssue.Code.invalidWorkout, null, error.message ?: "$error")),
            )
            else -> WorkoutkitError.unknown(error.message ?: "$error")
        }
        result.error(known.code, known.message, known.issues.map { it.toMap() }.ifEmpty { null })
    }

    // region Authorization

    private fun requireSupported() {
        if (!store.isSupported) throw WorkoutkitError.unsupportedOS()
    }

    private fun authorized(body: () -> Unit) {
        requireSupported()
        if (!store.hasPermission) {
            throw WorkoutkitError.healthPermission(
                "Not allowed to save training plans. Call WorkoutScheduler.requestAuthorization first",
            )
        }
        body()
    }

    private fun authorizationState() = when {
        store.hasPermission -> "authorized"
        settings.getLong(ASKED, 0) == installTime() -> "denied"
        else -> "notDetermined"
    }

    /**
     * Identifies this installation. Android's backup restores the settings on a
     * new phone, where the user hasn't been asked yet.
     */
    private fun installTime() = context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime

    private fun requestAuthorization(result: MethodChannel.Result) {
        if (store.hasPermission) return result.success("authorized")
        // Android denies undeclared permissions without showing anything.
        if (!isPermissionDeclared()) {
            throw WorkoutkitError.healthPermission(
                "Declare ${HealthConnectPlanStore.PERMISSION} in AndroidManifest.xml",
            )
        }
        val activity = activityBinding?.activity
            ?: throw WorkoutkitError.unknown("requestAuthorization needs a visible activity")
        pendingAuthorizations += result
        if (pendingAuthorizations.size == 1) requestPermission(activity)
    }

    private fun requestPermission(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            activity.requestPermissions(arrayOf(HealthConnectPlanStore.PERMISSION), REQUEST_CODE)
        }
    }

    private fun isPermissionDeclared() = context.packageManager
        .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        .requestedPermissions?.contains(HealthConnectPlanStore.PERMISSION) == true

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ): Boolean {
        if (requestCode != REQUEST_CODE) return false
        // Empty results mean the dialog was interrupted, not answered.
        if (grantResults.isNotEmpty()) settings.edit().putLong(ASKED, installTime()).apply()
        finishAuthorization()
        return true
    }

    private fun finishAuthorization() {
        val pending = pendingAuthorizations
        pendingAuthorizations = mutableListOf()
        pending.forEach { it.success(authorizationState()) }
    }

    override fun onAttachedToActivity(binding: ActivityPluginBinding) {
        activityBinding = binding
        binding.addRequestPermissionsResultListener(this)
    }

    override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) = onAttachedToActivity(binding)

    // A rotation keeps the permission dialog open; its result reaches the new activity.
    override fun onDetachedFromActivityForConfigChanges() = detach()

    override fun onDetachedFromActivity() {
        detach()
        finishAuthorization()
    }

    private fun detach() {
        activityBinding?.removeRequestPermissionsResultListener(this)
        activityBinding = null
    }

    // endregion

    private companion object {
        const val REQUEST_CODE = 0x574B // "WK"
        const val ASKED = "askedInInstallation"
    }
}
