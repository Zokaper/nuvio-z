package com.nuvio.app.features.player

import com.nuvio.app.features.downloads.LocalPlaybackPolicy
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Tells a real end of file from a stream that stopped delivering bytes.
 *
 * ⚠ **mpv cannot tell these apart, and the Nuvio side used to believe it every time.** A network
 * read that fails mid-file - a dropped CDN connection, or the HTTP re-read mpv makes when an
 * embedded subtitle track is switched on in a large MKV - is reported as `eof-reached`, and with
 * `keep-open=yes` the player then sits on the last frame. The 2026-09-15 report is exactly that:
 * a subtitle picked at 224 s of a 3,088 s episode, six seconds of buffering, then `ended=true`.
 * The episode was marked watched, the saved position rewritten to the end, the player paused, and
 * no error reached the failure chain, so only switching source got out of it.
 *
 * ⚠ **A failed seek ends at the very end.** With the link gone, mpv cannot fetch the place it was asked
 * for, gives up, and reports the *duration* as its position (2026-12-25: a skip at 25 minutes of 43
 * marked the episode watched and offered the next one). So an end is also judged by where playback was:
 * the last position seen, or the last seek if that had not landed yet. Only engines that report their
 * seeks can be judged this way, because a viewer may well drag to the end themselves. While mpv lets go of
 * such an end it can say for one report that it is neither loading nor ended, still at the duration; taken for
 * the viewer's place, that made the next end look real (2026-12-26), so it is held back like the end itself.
 * **Paused, it can stay there for good:** nothing plays, so mpv never says that it has ended, and holding that back
 * left a paused film under a spinner without end (iPhone, 2026-12-28). After [STRANDED_MS] it is a failure too.
 *
 * **A new link does not clear the old file's end by itself.** For a report or two the engine still stands at the
 * end of the file it is letting go of, and the player has no controller to ask for its seeks. Judged as the new
 * link's own, that end looked real and marked episodes watched after ten minutes (iPhone, 2026-12-27). So the end
 * the last link stood at is held back until the engine reports anything else, and an engine known to keep its
 * seeks is judged like one while its controller is away.
 *
 * An end far short of the duration is therefore treated as a failure: the snapshot is masked
 * (still loading, not ended) so nothing downstream marks the item complete, a bounded number of
 * seeks back to the last position re-open the stream, and when those run out the caller fails
 * the source through the normal error path.
 *
 * Ends at or beyond [COMPLETION_FRACTION] of the duration are more likely real, because containers over-report
 * their duration. They used to pass untouched, and a link that died in the last tenth took the ending with it
 * (2026-12-25). Such an end is now opened once more at the same place: a fresh copy that stops there too is
 * really over ([StreamTailCuts]).
 */
internal class PrematureEndOfStreamGuard(
    private val maxRecoveries: Int = MAX_RECOVERIES,
    private val recoveryTimeoutMs: Long = RECOVERY_TIMEOUT_MS,
    private val progressResetMs: Long = PROGRESS_RESET_MS,
    private val tailCuts: StreamTailCuts = StreamTailCuts.shared,
) {
    sealed interface Decision {
        /** Deliver the snapshot unchanged. */
        data object Pass : Decision

        /** Deliver a masked snapshot; a recovery is in flight or the source has already failed. */
        data object Suppress : Decision

        /** Seek to [targetMs] (and resume when [resume]) to re-open the stream. */
        data class Recover(
            val targetMs: Long,
            val resume: Boolean,
            val attempt: Int,
            val positionMs: Long,
            val durationMs: Long,
        ) : Decision

        /** Recoveries are exhausted; fail the source. Returned once per source. */
        data class Fail(val positionMs: Long, val durationMs: Long, val attempts: Int) : Decision
    }

    private var sourceKey: String? = null
    private var recoveries = 0
    private var recoveryAnchorMs = 0L
    private var recoveryStartedAtMs: Long? = null
    private var failed = false

    /** Since when the engine stands at an end it never got to, without saying that it has ended. */
    private var strandedSinceMs: Long? = null
    private var wasActive = true
    private var lastLiveMs: Long? = null
    private var lastLiveWasPlaying = false
    private var seenSeek: PlayerSeekMark? = null
    private var seekSeenAtMs = 0L
    private var seekHasLanded = true
    private var lastSeenAtMs: Long? = null
    private var lastSeenWasStuck = false

    /** How long playback can have moved on since the place it is judged from. A stalled stream does not move. */
    private var mayHavePlayedMs = 0L
    private var wentUnseen = false

    /** The end the file before this one was left at, until the engine has let go of it. */
    private var leftoverEnd: PlayerPlaybackSnapshot? = null
    private var lastReport: PlayerPlaybackSnapshot? = null
    private var knowsSeeks = false

    /** Where the viewer is, whatever the engine claims while an end is being held back. */
    var placeMs = 0L
        private set

    fun evaluate(
        sourceKey: String,
        snapshot: PlayerPlaybackSnapshot,
        nowMs: Long,
        seeks: PlayerSeekLog? = null,
    ): Decision {
        if (sourceKey != this.sourceKey) {
            leftoverEnd = lastReport?.takeIf { this.sourceKey != null && it.isAtTheEnd() } ?: leftoverEnd
            reset(sourceKey, seeks?.last)
        }
        lastReport = snapshot
        leftoverEnd?.let { end ->
            if (snapshot.isAtTheEnd() && abs(snapshot.durationMs - end.durationMs) <= SAME_END_MS) return Decision.Suppress
            leftoverEnd = null
        }
        if (seeks != null) knowsSeeks = true
        notePassingTime(snapshot, nowMs)
        val seek = seeks?.last
        if (seek != null && seek !== seenSeek) {
            seenSeek = seek
            seekSeenAtMs = nowMs
            seekHasLanded = false
            strandedSinceMs = null
            startCounting()
        }

        if (!snapshot.isEnded) {
            if (knowsSeeks && !isShortOfTheEnd(snapshot) && jumpedToTheEnd(snapshot)) {
                placeMs = intendedMs() ?: snapshot.positionMs
                val since = strandedSinceMs ?: nowMs.also { strandedSinceMs = it }
                if (failed || nowMs - since < STRANDED_MS) return Decision.Suppress
                failed = true
                return Decision.Fail(positionMs = placeMs, durationMs = snapshot.durationMs, attempts = recoveries)
            }
            strandedSinceMs = null
            recoveryStartedAtMs = null
            noteLivePosition(snapshot, nowMs)
            if (snapshot.durationMs > 0L) {
                wasActive = snapshot.isPlaying || snapshot.isLoading
            }
            if (recoveries > 0 && snapshot.positionMs >= recoveryAnchorMs + progressResetMs) {
                // Real playback resumed well past the failure: a later, unrelated drop gets a
                // fresh budget instead of inheriting this one.
                recoveries = 0
            }
            // Opened again after it was given up on, so another end is a new failure to report.
            if (snapshot.isPlaying) failed = false
            tailCuts.noteAlive(snapshot)
            return Decision.Pass
        }

        strandedSinceMs = null
        val jumped = knowsSeeks && jumpedToTheEnd(snapshot)
        // Reading a file on this device cannot be cut short, and a player that keeps no seeks reports its own errors.
        val isCutTail = !jumped && !isPremature(snapshot) && knowsSeeks && isShortOfTheEnd(snapshot) &&
            !LocalPlaybackPolicy.isLocalSource(sourceKey) && !tailCuts.isSameEnd(snapshot, sourceKey)
        if (!jumped && !isPremature(snapshot) && !isCutTail) return Decision.Pass
        val isLost = jumped || !seekHasLanded
        placeMs = if (isLost) intendedMs() ?: snapshot.positionMs else snapshot.positionMs
        if (failed) return Decision.Suppress

        val startedAt = recoveryStartedAtMs
        if (startedAt != null && nowMs - startedAt < recoveryTimeoutMs) {
            // The seek has not been processed yet; mpv still reports the end until it is.
            return Decision.Suppress
        }

        // The server has just refused the place asked for, so asking the same link again only costs time.
        // Failing at once reaches the fresh link, or the next source, within a second or two.
        if (jumped || isCutTail || recoveries >= maxRecoveries) {
            if (isCutTail) tailCuts.note(snapshot, sourceKey)
            failed = true
            recoveryStartedAtMs = null
            return Decision.Fail(
                positionMs = placeMs,
                durationMs = snapshot.durationMs,
                attempts = recoveries,
            )
        }

        recoveries += 1
        recoveryAnchorMs = placeMs
        recoveryStartedAtMs = nowMs
        return Decision.Recover(
            targetMs = if (isLost) placeMs else (placeMs - RECOVERY_REWIND_MS).coerceAtLeast(0L),
            resume = wasActive,
            attempt = recoveries,
            positionMs = placeMs,
            durationMs = snapshot.durationMs,
        )
    }

    private fun noteLivePosition(snapshot: PlayerPlaybackSnapshot, nowMs: Long) {
        if (snapshot.durationMs <= 0L || snapshot.isLoading) return
        lastLiveMs = snapshot.positionMs
        if (seekHasLanded) startCounting()
        lastLiveWasPlaying = snapshot.isPlaying
        val target = seenSeek?.targetMs ?: return
        // Or it landed somewhere else, on a keyframe, and playback has carried on from there.
        val isThere = snapshot.positionMs in (target - SEEK_LANDED_MS)..(target + SEEK_LANDED_MS)
        if (!seekHasLanded && (isThere || nowMs - seekSeenAtMs > SEEK_SETTLED_MS)) {
            seekHasLanded = true
            startCounting()
        }
    }

    private fun startCounting() {
        mayHavePlayedMs = 0L
        wentUnseen = false
    }

    private fun notePassingTime(snapshot: PlayerPlaybackSnapshot, nowMs: Long) {
        val gap = (nowMs - (lastSeenAtMs ?: nowMs)).coerceAtLeast(0L)
        if (gap > MAX_UNSEEN_MS) wentUnseen = true
        // Between two reports far apart a stall may have ended and playback gone on.
        if (!lastSeenWasStuck || gap > MAX_REPORT_GAP_MS) mayHavePlayedMs += gap
        lastSeenAtMs = nowMs
        lastSeenWasStuck = snapshot.isLoading || snapshot.isEnded
    }

    private fun intendedMs(): Long? = if (seekHasLanded) lastLiveMs else seenSeek?.targetMs

    /** Whether this end is further on than playback could have got by itself. */
    private fun jumpedToTheEnd(snapshot: PlayerPlaybackSnapshot): Boolean {
        if (snapshot.durationMs < MIN_REAL_DURATION_MS) return false
        val from = intendedMs() ?: return false
        val mayHaveMoved = !seekHasLanded || lastLiveWasPlaying
        // Nobody was looking for a while, so it may well have played there: a phone in the background.
        if (mayHaveMoved && wentUnseen) return false
        val passed = if (mayHaveMoved) mayHavePlayedMs else 0L
        return snapshot.positionMs - from > passed * MAX_SPEED + JUMP_SLACK_MS
    }

    private fun reset(sourceKey: String, seek: PlayerSeekMark?) {
        lastLiveMs = null
        lastLiveWasPlaying = false
        // Made on the file before this one, so it says nothing about where this one should be.
        seenSeek = seek
        seekHasLanded = true
        lastSeenAtMs = null
        lastSeenWasStuck = false
        startCounting()
        placeMs = 0L
        this.sourceKey = sourceKey
        recoveries = 0
        recoveryAnchorMs = 0L
        recoveryStartedAtMs = null
        failed = false
        strandedSinceMs = null
        wasActive = true
        knowsSeeks = false
    }

    companion object {
        const val COMPLETION_FRACTION = 0.90
        const val FAILURE_MESSAGE = "The stream stopped unexpectedly. The connection to the source was lost."
        const val MAX_RECOVERIES = 2

        /** mpv leaves the end as soon as it takes the seek up, so past this the seek has failed too. */
        const val RECOVERY_TIMEOUT_MS = 4_000L
        const val PROGRESS_RESET_MS = 30_000L

        /** Twice what a seek may take to be taken up. mpv letting go of an end needs one report. */
        const val STRANDED_MS = 8_000L
        const val RECOVERY_REWIND_MS = 2_000L

        private const val SEEK_LANDED_MS = 15_000L
        private const val SEEK_SETTLED_MS = 2_000L
        private const val JUMP_SLACK_MS = 10_000L
        private const val MAX_SPEED = 4L

        /** Longer than any gap between two reports while someone is watching. */
        private const val MAX_UNSEEN_MS = 30_000L

        /** Reports come every quarter of a second while the player is on screen. */
        private const val MAX_REPORT_GAP_MS = 2_000L

        /** Below this a duration is a placeholder clip, which `WatchingPolicies` already ignores. */
        const val MIN_REAL_DURATION_MS = 121_000L

        fun isPremature(snapshot: PlayerPlaybackSnapshot): Boolean =
            snapshot.isEnded &&
                snapshot.durationMs >= MIN_REAL_DURATION_MS &&
                snapshot.positionMs < snapshot.durationMs * COMPLETION_FRACTION

        private const val END_SLACK_MS = 10_000L
        private const val SAME_END_MS = 1_000L

        private fun PlayerPlaybackSnapshot.isAtTheEnd(): Boolean =
            durationMs >= MIN_REAL_DURATION_MS && positionMs >= durationMs - END_SLACK_MS

        private fun isShortOfTheEnd(snapshot: PlayerPlaybackSnapshot): Boolean =
            snapshot.durationMs >= MIN_REAL_DURATION_MS && snapshot.positionMs < snapshot.durationMs - END_SLACK_MS

        /** What everything downstream sees while the guard holds a premature end. */
        fun masked(
            snapshot: PlayerPlaybackSnapshot,
            positionMs: Long = snapshot.positionMs,
        ): PlayerPlaybackSnapshot =
            snapshot.copy(isEnded = false, isPlaying = false, isLoading = true, positionMs = positionMs)
    }
}

/** Where a file last stopped close to its end. Kept apart from the guard, which desktop makes anew for every link. */
internal class StreamTailCuts {
    private var url: String? = null
    private var positionMs = 0L
    private var durationMs = 0L
    private var reopened = false

    fun note(snapshot: PlayerPlaybackSnapshot, sourceKey: String) {
        url = sourceKey
        positionMs = snapshot.positionMs
        durationMs = snapshot.durationMs
        reopened = false
    }

    /** Whether the same file, opened again since, has stopped at the same place. */
    fun isSameEnd(snapshot: PlayerPlaybackSnapshot, sourceKey: String): Boolean {
        if (url == null || abs(snapshot.durationMs - durationMs) > SAME_MS || abs(snapshot.positionMs - positionMs) > SAME_MS) return false
        return reopened || sourceKey != url
    }

    /** The same address may be opened again, so a new link is not the only sign of a second attempt. */
    fun noteAlive(snapshot: PlayerPlaybackSnapshot) {
        if (url != null && snapshot.isPlaying && !snapshot.isLoading && snapshot.durationMs > 0L) reopened = true
    }

    companion object {
        val shared = StreamTailCuts()
        private const val SAME_MS = 5_000L
    }
}

/** One seek a player was asked for. A new object each time, so two seeks to one place are still two. */
internal class PlayerSeekMark(val targetMs: Long)

/** The last seek an engine was asked for, for [PrematureEndOfStreamGuard]. */
class PlayerSeekLog {
    @kotlin.concurrent.Volatile
    internal var last: PlayerSeekMark? = null
        private set

    private var lastAt: TimeMark? = null

    fun note(targetMs: Long) {
        last = PlayerSeekMark(targetMs.coerceAtLeast(0L))
        lastAt = TimeSource.Monotonic.markNow()
    }

    /**
     * A skip from wherever the engine is. Held-down skips add up in the engine before it has moved at all,
     * so each one counts from where the last one was going. Guessing too far is the harmless direction.
     */
    fun noteBy(offsetMs: Long, positionMs: Long?) {
        val pending = last?.targetMs?.takeIf { lastAt?.let { at -> at.elapsedNow() < 2.seconds } == true }
        note((pending ?: positionMs ?: return) + offsetMs)
    }
}
