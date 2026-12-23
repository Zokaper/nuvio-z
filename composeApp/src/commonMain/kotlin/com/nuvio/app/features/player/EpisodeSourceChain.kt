package com.nuvio.app.features.player

import com.nuvio.app.features.streams.StreamItem

/**
 * Ranked backup sources, tied to the one episode they were ranked for.
 *
 * The next episode is resolved while the current one is still playing, so a bare list let the
 * current episode "recover" onto a source belonging to the next one.
 */
internal data class EpisodeSourceChain(val videoId: String, val candidates: List<StreamItem>) {
    fun candidatesFor(activeVideoId: String?): List<StreamItem> =
        if (videoId == activeVideoId) candidates else emptyList()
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
 * Hands a dead source to the launch chain, or says so when that chain is not for this episode.
 * Returning silently would leave the opening screen up for good.
 */
internal fun PlayerScreenRuntime.giveUpOnSource(reason: String?) {
    if (launchSourceChainActive) {
        args.onFatalPlaybackError?.invoke()
    } else {
        errorMessage = reason ?: errorMessage
        controlsVisible = !playerControlsLocked
    }
}
