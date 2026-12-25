package com.nuvio.app.features.streams

import com.nuvio.app.core.concurrent.RecentValues
import kotlin.time.Clock

/**
 * When each playable link was handed out, so a failure on an old one can be told from a dead source.
 *
 * The clock on the wall, because a phone's other one stops while it sleeps, and a phone left paused overnight
 * is what this is for.
 */
internal object PlaybackLinkAges {
    /** Debrid links last hours, some add-ons' only minutes. Asking again is cheap, so this is short. */
    const val OLD_AFTER_MS = 10 * 60_000L

    private val handedOutAtMs = RecentValues<String, Long>(generationSize = 2_000)

    fun note(streams: List<StreamItem>, nowMs: Long = now()) {
        streams.forEach { stream -> stream.playableDirectUrl?.let { handedOutAtMs[it] = nowMs } }
    }

    /** For a link that came from no list, such as one a debrid service just made. A known link keeps its age. */
    fun noteIfUnknown(url: String?, nowMs: Long = now()) {
        if (!url.isNullOrBlank() && handedOutAtMs[url] == null) handedOutAtMs[url] = nowMs
    }

    /** Known to be dead, whatever its age. A link handed out again counts as new again. */
    fun noteExpired(url: String) {
        handedOutAtMs[url] = 0L
    }

    fun isOld(url: String?, nowMs: Long = now()): Boolean {
        val since = url?.let { handedOutAtMs[it] } ?: return false
        return nowMs - since >= OLD_AFTER_MS
    }

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()
}

/**
 * Gives the link renewal back once playback has been healthy for [HEALTHY_MS].
 *
 * Counted in time actually spent playing, so a source that dies a second after every renewal never earns
 * another one.
 */
internal class LinkRenewalBudget {
    private var playedMs = 0L
    private var lastAtMs: Long? = null

    /** True when the budget is earned back. Call with every report from the player. */
    fun observe(isPlaying: Boolean, nowMs: Long): Boolean {
        val since = lastAtMs
        lastAtMs = nowMs.takeIf { isPlaying }
        if (!isPlaying || since == null) return false
        // A longer gap is a sleeping computer, not playback.
        playedMs += (nowMs - since).coerceIn(0L, MAX_STEP_MS)
        if (playedMs < HEALTHY_MS) return false
        playedMs = 0L
        return true
    }

    /** A renewal was spent, so the healthy stretch starts over. */
    fun restart() {
        playedMs = 0L
        lastAtMs = null
    }

    companion object {
        const val HEALTHY_MS = 60_000L
        private const val MAX_STEP_MS = 2_000L
    }
}
