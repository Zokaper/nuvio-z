package com.nuvio.app.features.audiosync

import android.util.Log

/** Debug-only logcat, with stream/subtitle URLs redacted before logging. */
internal object SyncLog {
    private const val TAG = "NuvioAudioSync"
    private val report = co.touchlab.kermit.Logger.withTag(TAG)
    private val url = Regex("""https?://[^\s]+""")

    @Volatile
    var debugEnabled: Boolean = false

    private fun write(level: Int, message: String) {
        if (debugEnabled) Log.println(level, TAG, url.replace(message, "<url>"))
    }

    // Z: these two always, and through the app's own log, so that a bug report says what the sync did.
    fun i(message: String) = report.i { url.replace(message, "<url>") }
    fun w(message: String) = report.w { url.replace(message, "<url>") }
    fun d(message: String) = write(Log.DEBUG, message)
}
