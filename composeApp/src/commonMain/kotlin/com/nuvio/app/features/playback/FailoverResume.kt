package com.nuvio.app.features.playback

// No imports: compiled standalone by group 2 of scripts/run-pure-suites.sh.

/**
 * Where the next source in an automatic failure chain starts, when the one before it failed.
 *
 * ⚠ **The route used to relaunch at the launch's own resume point.** That is right for a source
 * that never started - the viewer has not moved - and wrong for one that played forty minutes and
 * then died. The position the dead source reached is carried to the relaunch instead, a few seconds
 * early so the viewer re-enters mid-sentence rather than after it.
 *
 * ⚠ **Held here, not in the route.** More than one path relaunches after a failure, and the route is
 * recomposed underneath the player, so a copy it was meant to pick up was missed on a real phone
 * (2026-12-23: died at 0:49, resumed at 0:06). Keyed by launch and by video, so it can reach neither
 * a later play nor another episode.
 */
object FailoverResume {

    /** Rewound from the failure point so the viewer re-enters with a little context. */
    const val REWIND_MS = 3_000L

    /** Positions this close to the start are no different from starting where the launch said. */
    const val MEANINGFUL_PROGRESS_MS = 10_000L

    data class Noted(val videoId: String, val positionMs: Long)

    private var launch: Any? = null
    private var noted: Noted? = null
    private var pausedVideoId: String? = null

    /** Called by the route for the launch it belongs to. A new launch starts clean. */
    fun beginLaunch(launchId: Any) {
        if (launch == launchId) return
        launch = launchId
        noted = null
        pausedVideoId = null
    }

    /** The viewer left, so nothing is being recovered. */
    fun clear() {
        noted = null
        pausedVideoId = null
    }

    /**
     * A source failed. One that never started leaves the position from the source before it. Whether the
     * viewer had paused is said by every one of them: they can press play or pause while the next one loads.
     */
    fun record(videoId: String?, hasStarted: Boolean, lastPlayedMs: Long, paused: Boolean = false) {
        if (hasStarted) noted = note(videoId, lastPlayedMs)
        pausedVideoId = videoId?.takeIf { paused && it.isNotBlank() }
    }

    /** Whether the viewer had paused [videoId] when its last source failed. True once. */
    fun takePaused(videoId: String?): Boolean {
        val wasPaused = videoId != null && pausedVideoId == videoId
        pausedVideoId = null
        return wasPaused
    }

    private fun note(videoId: String?, lastPlayedMs: Long): Noted? {
        val id = videoId?.takeIf { it.isNotBlank() } ?: return null
        if (lastPlayedMs < MEANINGFUL_PROGRESS_MS) return null
        return Noted(id, (lastPlayedMs - REWIND_MS).coerceAtLeast(0L))
    }

    /** Whether a failure decided where [videoId] starts, rather than the launch. */
    fun appliesTo(videoId: String?): Boolean = videoId != null && noted?.videoId == videoId

    fun resumePosition(videoId: String?, launchResumeMs: Long?): Long? =
        noted?.takeIf { it.videoId == videoId }?.positionMs ?: launchResumeMs
}
