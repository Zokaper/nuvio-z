package com.nuvio.app.features.playback

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first

// No imports: decided from plain numbers, so it can be tested without a player.

/**
 * Notices a source that cannot keep up, once it is already playing.
 *
 * `PlaybackStartupWatchdog` ends at the first frame, and nothing looked after that: a source that paused every
 * minute did so for the whole film. Two shapes count: one stop too long to sit through, and several short ones
 * close together. A single short stop is ordinary, and so is any stop the viewer caused by seeking.
 *
 * Clock-free. Give it wall-clock time with each sample; Android and desktop sample at different rates.
 */
object SourceStallWatch {
    /** One stop this long is enough by itself. */
    const val LONG_STOP_MS = 12_000L

    /** Shorter than this is a flicker nobody would count. */
    const val SHORT_STOP_MS = 1_500L

    /** This many short stops inside [WINDOW_MS] is a pattern. */
    const val STOPS_FOR_A_PATTERN = 3
    const val WINDOW_MS = 120_000L

    /** Filling the first buffer, or the one after a seek, is not the source failing. */
    const val SETTLE_MS = 10_000L

    /** Movement the clock does not explain is a seek. */
    private const val SEEK_JUMP_MS = 3_000L

    data class Sample(
        val nowMs: Long,
        val positionMs: Long,
        /** The engine has run out of data. */
        val isWaiting: Boolean,
        /** The viewer wants it to be playing. */
        val wantsToPlay: Boolean,
        /** Something else is holding the picture: scrubbing, no connection, a party. */
        val isExcused: Boolean = false,
    )

    data class State(
        val settledFromMs: Long? = null,
        val stoppedAtMs: Long? = null,
        val recentStops: List<Long> = emptyList(),
        val last: Sample? = null,
        val verdict: Verdict = Verdict.Fine,
    )

    enum class Verdict { Fine, StoppedTooLong, KeepsStopping }

    fun observe(state: State, sample: Sample): State {
        // Said once. Whoever acts on it starts a new watch.
        if (state.verdict != Verdict.Fine) return state
        val last = state.last
        val moved = last?.let { sample.positionMs - it.positionMs } ?: 0L
        val passed = last?.let { sample.nowMs - it.nowMs } ?: 0L
        // Up to double speed, plus slack for a late sample.
        val jumped = moved < -SEEK_JUMP_MS || moved > passed * 2 + SEEK_JUMP_MS
        val settledFrom = when {
            state.settledFromMs == null || jumped || sample.isExcused -> sample.nowMs + SETTLE_MS
            else -> state.settledFromMs
        }
        val base = state.copy(settledFromMs = settledFrom, last = sample)
        if (!sample.wantsToPlay || sample.isExcused || sample.nowMs < settledFrom) return base.copy(stoppedAtMs = null)

        if (sample.isWaiting) {
            val since = state.stoppedAtMs ?: sample.nowMs
            val tooLong = sample.nowMs - since >= LONG_STOP_MS
            return base.copy(stoppedAtMs = since, verdict = if (tooLong) Verdict.StoppedTooLong else Verdict.Fine)
        }
        val since = state.stoppedAtMs ?: return base
        val recent = state.recentStops.filter { sample.nowMs - it < WINDOW_MS }
        if (sample.nowMs - since < SHORT_STOP_MS) return base.copy(stoppedAtMs = null, recentStops = recent)
        val stops = recent + sample.nowMs
        return base.copy(
            stoppedAtMs = null,
            recentStops = stops,
            verdict = if (stops.size >= STOPS_FOR_A_PATTERN) Verdict.KeepsStopping else Verdict.Fine,
        )
    }
}

/**
 * Whether two files keep the same time, so a place in one is the same place in the other.
 *
 * A different cut starts elsewhere, and "at the same spot" would be untrue. Unknown lengths pass: the check runs
 * again once the new file has opened.
 */
fun keepsTheSameTime(durationMs: Long, otherDurationMs: Long): Boolean {
    if (durationMs <= 0L || otherDurationMs <= 0L) return true
    val apart = durationMs - otherDurationMs
    return apart in -SAME_TIME_TOLERANCE_MS..SAME_TIME_TOLERANCE_MS
}

/** What the player says about the file it has open. Both are blank between one file and the next. */
data class OpenedFile(val durationMs: Long, val firstFrame: Boolean)

/**
 * Waits for the file a source was swapped for. True once its picture is up, false as soon as it is a different cut.
 *
 * The first reports after a swap are still the old file's, with its length and its picture. Taken for the new one's,
 * they passed every file as the same cut and raised the notice behind the loading screen, gone before the picture
 * was there. So nothing counts until the player has let go of the old file.
 */
suspend fun awaitSwappedFile(previousDurationMs: Long, reports: Flow<OpenedFile>): Boolean {
    val settled = reports
        .dropWhile { it.durationMs > 0L || it.firstFrame }
        .first { it.durationMs > 0L && (it.firstFrame || !keepsTheSameTime(previousDurationMs, it.durationMs)) }
    return keepsTheSameTime(previousDurationMs, settled.durationMs)
}

private const val SAME_TIME_TOLERANCE_MS = 2_500L
