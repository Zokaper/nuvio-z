package com.nuvio.app.features.report

import android.app.Activity
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.AppEnvironment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.lang.ref.WeakReference
import kotlin.coroutines.resume
import kotlin.math.max

/** Android's side of "Report a problem": the log's folder, crashes, the shake, the screenshot, the form over the app. */
object ReportAndroid : SensorEventListener {
    internal var activity = WeakReference<Activity>(null)
    private val detector = ShakeDetector()

    /** After Sentry, whose crash handler is then called by ours. */
    fun start(activity: Activity) {
        this.activity = WeakReference(activity)
        val app = activity.applicationContext
        val before = Thread.getDefaultUncaughtExceptionHandler()
        if (before !is NotingHandler) Thread.setDefaultUncaughtExceptionHandler(NotingHandler(before))
        ProblemReports.start(
            // Not backed up: a log restored on another phone would be about this one.
            directory = app.noBackupFilesDir.resolve("report").path,
            device = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}), ${Build.SUPPORTED_ABIS.firstOrNull()}",
            platformCrash = { store -> systemCrash(app, store) },
        )
    }

    fun resumed(activity: Activity) {
        this.activity = WeakReference(activity)
        val sensors = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    fun paused(activity: Activity) {
        (activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (detector.onSample(event.values[0], event.values[1], event.values[2], SystemClock.elapsedRealtime())) ProblemReports.shaken()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private class NotingHandler(private val next: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, error: Throwable) {
            ProblemReports.noteCrash(error)
            next?.uncaughtException(thread, error)
        }
    }

    /**
     * What Android says ended the app last time: a crash in native code (libmpv) or an app that stopped answering
     * leaves nothing in our own log. Swiping the app away or the system making room are not crashes.
     */
    private fun systemCrash(context: Context, store: ReportStore): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
        val seen = store.remembered(LAST_EXIT)?.toLongOrNull()
        val exits = manager.getHistoricalProcessExitReasons(null, 0, 5)
        store.remember(LAST_EXIT, (exits.maxOfOrNull { it.timestamp } ?: seen ?: System.currentTimeMillis()).toString())
        // The first start with this feature: whatever happened before it is not worth asking about.
        if (seen == null) return null
        val exit = exits.firstOrNull {
            it.timestamp > seen && it.processName == context.packageName &&
                it.reason in setOf(ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR)
        } ?: return null
        val anr = exit.reason == ApplicationExitInfo.REASON_ANR
        val trace = if (anr) runCatching { exit.traceInputStream?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty() else ""
        val main = trace.substringAfter("\"main\"", "").take(6_000)
        return "${if (anr) "Not answering" else "Native crash"}: ${exit.description.orEmpty()}\n$main"
    }

    private const val LAST_EXIT = "last-exit"
}

internal actual object ReportPlatform {
    /** The app's own window only. Video drawn on its own surface comes out black, which is fine. */
    actual suspend fun screenshot(): ByteArray? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val window = ReportAndroid.activity.get()?.window ?: return null
        val view = window.decorView
        if (view.width == 0 || view.height == 0) return null
        val full = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val copied = suspendCancellableCoroutine { next ->
            runCatching {
                PixelCopy.request(window, full, { next.resume(it == PixelCopy.SUCCESS) }, Handler(Looper.getMainLooper()))
            }.onFailure { next.resume(false) }
        }
        if (!copied) return null
        return withContext(Dispatchers.Default) {
            val scale = (1280f / max(full.width, full.height)).coerceAtMost(1f)
            val small = Bitmap.createScaledBitmap(full, (full.width * scale).toInt(), (full.height * scale).toInt(), true)
            ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 72, it) }.toByteArray()
        }
    }
}

/** In its own window, so it is above open sheets, dialogs and the player alike. */
@Composable
fun ReportHost() {
    val state by ProblemReports.state.collectAsStateWithLifecycle()
    if (state.step == null) return
    Dialog(ProblemReports::back, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        // The surface dims by itself, lightly behind a prompt.
        SideEffect { window?.setDimAmount(0f) }
        AppEnvironment { ReportSurface(state, ReportActions.live) }
    }
}
