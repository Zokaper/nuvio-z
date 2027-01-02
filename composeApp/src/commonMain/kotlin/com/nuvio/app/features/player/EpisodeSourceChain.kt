package com.nuvio.app.features.player

import com.nuvio.app.features.playback.FailoverResume
import com.nuvio.app.features.streams.StreamItem

/**
 * Ranked backup sources, tied to the one episode they were ranked for.
 *
 * The next episode is resolved while the current one is still playing, so a bare list let the
 * current episode "recover" onto a source belonging to the next one.
 */
internal data class EpisodeSourceChain(
    val videoId: String,
    val candidates: List<StreamItem>,
    /** Sources of this chain already given up on, not counting the one playing now. */
    val failedCount: Int = 0,
) {
    fun candidatesFor(activeVideoId: String?): List<StreamItem> =
        if (videoId == activeVideoId) candidates else emptyList()

    /** The chain after the playing source died and the first backup took over. */
    fun advanced(): EpisodeSourceChain = copy(candidates = candidates.drop(1), failedCount = failedCount + 1)

    /** How many sources were tried once the last backup has failed too, or 0 while that is not so. */
    fun triedWhenSpent(activeVideoId: String?): Int =
        if (videoId == activeVideoId && candidates.isEmpty() && failedCount > 0) failedCount + 1 else 0
}

/** A chain is only worth arming when it has something to fall back to. */
internal fun episodeSourceChainOrNull(videoId: String, candidates: List<StreamItem>): EpisodeSourceChain? =
    candidates.takeIf { it.isNotEmpty() }?.let { EpisodeSourceChain(videoId, it) }

/**
 * Whether the stream route's own failure chain still describes what is playing.
 *
 * ⚠ **That chain relaunches the episode the player was opened with.** After a binge has moved on
 * inside the player, handing a failure to it replays the original episode, whatever is on screen.
 */
internal fun launchChainCoversEpisode(
    hasLaunchChain: Boolean,
    launchVideoId: String?,
    activeVideoId: String?,
): Boolean = hasLaunchChain && launchVideoId == activeVideoId

internal val PlayerScreenRuntime.launchSourceChainActive: Boolean
    get() = launchChainCoversEpisode(args.onFatalPlaybackError != null, videoId, activeVideoId)

/**
 * Lets the launch chain open its next source, where this one got to and paused if the viewer had paused.
 *
 * ⚠ **The only way to it.** A source that was given up on in silence used to say neither, so a film paused at
 * 20:00 whose new link stalled played on from 0:00 (iPhone, 2026-12-28).
 */
internal fun PlayerScreenRuntime.handOverToLaunchChain() {
    FailoverResume.record(
        videoId = activeVideoId,
        hasStarted = firstFrameReached && !isPlayingNoticeClip(),
        lastPlayedMs = lastPlayedPositionMs,
        paused = isPausedByViewer,
    )
    args.onFatalPlaybackError?.invoke()
}

/**
 * Hands a dead source to the launch chain, or says so when that chain is not for this episode.
 * Returning silently would leave the opening screen up for good.
 */
internal fun PlayerScreenRuntime.giveUpOnSource(reason: String?) {
    if (launchSourceChainActive) {
        handOverToLaunchChain()
    } else {
        errorMessage = reason ?: errorMessage
        controlsVisible = !playerControlsLocked
    }
}
