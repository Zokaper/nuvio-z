package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.features.tv.TvFrameRate
import com.nuvio.app.features.tv.TvKey
import com.nuvio.app.features.tv.TvPlayerList
import com.nuvio.app.features.tv.TvPlayerPlace
import com.nuvio.app.features.tv.TvPlayerState
import com.nuvio.app.features.tv.TvSeasons
import com.nuvio.app.features.tv.tvSeekStep
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The picture has the remote, also again after a panel that closes and takes its selected row with it. */
@Composable
internal fun PlayerScreenRuntime.BindRemoteSelection(picture: FocusRequester) {
    val covered = RemoteInput.modals > 0
    LaunchedEffect(controlsVisible, covered) {
        if (RemoteInput.isTelevision && !covered && !controlsVisible) picture.requestFocus()
    }
    LaunchedEffect(covered) {
        if (RemoteInput.isTelevision && !covered) picture.requestFocus()
    }
    DisposableEffect(picture) {
        tv.picture = picture
        onDispose {
            RemoteInput.pictureSelected = false
            TvFrameRate.release()
        }
    }
}

/** True while something on a TV stands in for the controls. */
internal val PlayerScreenRuntime.tvCovers: Boolean
    get() = RemoteInput.isTelevision && (tv.lists.isNotEmpty() || showEpisodesPanel)

private val PlayerScreenRuntime.tvShelfOpen: Boolean
    get() = showEpisodesPanel && !episodeStreamsPanelState.showStreams

/**
 * Nuvio Z: the player on a TV remote. Null leaves the key to the player's ordinary handling.
 *
 * The picture keeps the remote, and [TvPlayerState] says what a key acts on: the film, the line of
 * time, the words under it, an open list or the row of episodes.
 */
internal fun PlayerScreenRuntime.handleRemoteKey(event: KeyEvent): Boolean? {
    if (!RemoteInput.isTelevision) return null
    val down = event.type == KeyEventType.KeyDown
    val select = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
    val arrow = when (event.key) {
        Key.DirectionUp -> TvKey.Up
        Key.DirectionDown -> TvKey.Down
        Key.DirectionLeft -> TvKey.Left
        Key.DirectionRight -> TvKey.Right
        else -> null
    }
    val transport = event.key in TransportKeys
    if (!select && arrow == null && !transport) return if (down) controlsActivityTick++.let { null } else false
    if (!RemoteInput.pictureSelected && !transport) {
        // A notice's button has the remote. Down leads back to the player.
        if (arrow != TvKey.Down || !down || RemoteInput.modals > 0) return false
        tv.picture?.requestFocus()
        tv.rest()
        return true
    }
    if (!down) {
        val unused = tv.press.up(event.key)
        if (isScrubbingTimeline && tv.seekFrom != null) finishTvSeekSoon(SEEK_AFTER_RELEASE_MS)
        if (unused && select && playsNow) openTvSelection()
        return true
    }
    controlsActivityTick++
    val heldMs = tv.press.down(event.key)
    if (transport) {
        when (event.key) {
            Key.MediaPlayPause -> if (heldMs == null) togglePlayback()
            Key.MediaPlay -> setPlaybackPlaying(true)
            Key.MediaPause -> setPlaybackPlaying(false)
            Key.MediaFastForward -> tvSeek(1, heldMs)
            Key.MediaRewind -> tvSeek(-1, heldMs)
        }
        return true
    }
    // Nothing plays yet, or a page of its own says why.
    if (!playsNow) return false
    if (select) {
        if (heldMs == null && pressTvFilm()) tv.press.used = true
        return true
    }
    return moveTvSelection(arrow ?: return null, heldMs)
}

private val PlayerScreenRuntime.playsNow: Boolean get() = initialLoadCompleted && errorMessage == null

/** What OK does at once: on the film itself. Everything that opens something waits for the release. */
private fun PlayerScreenRuntime.pressTvFilm(): Boolean {
    if (tvCovers) return false
    if (isScrubbingTimeline && tv.seekFrom != null) {
        finishTvSeek()
        return true
    }
    val onPrompt = !controlsVisible || tv.place == TvPlayerPlace.Prompt
    val action = tv.prompt?.actions?.let { it.getOrNull(tv.promptAt) ?: it.firstOrNull() }
    if (onPrompt && action != null) {
        tv.rest()
        action()
        return true
    }
    if (controlsVisible && tv.place != TvPlayerPlace.Timeline) return false
    togglePlayback()
    return true
}

private fun PlayerScreenRuntime.openTvSelection() {
    when {
        tv.lists.isNotEmpty() -> tv.panel?.items?.getOrNull(tv.listAt)?.onPick?.invoke()
        showEpisodesPanel -> pickTvEpisode()
        controlsVisible && tv.place == TvPlayerPlace.Words -> tv.words.getOrNull(tv.wordAt)?.onOpen?.invoke()
    }
}

private fun PlayerScreenRuntime.moveTvSelection(key: TvKey, heldMs: Long?): Boolean {
    val by = if (key == TvKey.Right || key == TvKey.Down) 1 else -1
    if (tv.lists.isNotEmpty()) {
        val last = tv.panel?.items?.lastIndex ?: return true
        when (key) {
            TvKey.Up, TvKey.Down -> if (tv.listAt >= 0) tv.listAt = (tv.listAt + by).coerceIn(0, last.coerceAtLeast(0))
            TvKey.Left -> if (heldMs == null) closeTvList()
            else -> Unit
        }
        return true
    }
    if (tvShelfOpen) {
        val seasons = TvSeasons(playerMetaVideos)
        when (key) {
            TvKey.Left, TvKey.Right -> tv.shelf.move(seasons, by, heldMs != null, activeSeasonNumber, activeEpisodeNumber)
            TvKey.Up -> if (seasons.numbers.size > 1) tv.shelf.onSeasons = true
            else -> tv.shelf.onSeasons = false
        }
        return true
    }
    val sideways = key == TvKey.Left || key == TvKey.Right
    val choices = tv.prompt?.actions?.size ?: 0
    if (!controlsVisible) {
        if (sideways && choices > 1) {
            tv.promptAt = (tv.promptAt + by).coerceIn(0, choices - 1)
            return true
        }
        tv.rest()
        controlsVisible = true
        if (sideways) tvSeek(by, heldMs)
        return true
    }
    when (tv.place) {
        TvPlayerPlace.Prompt -> when (key) {
            TvKey.Down -> tv.place = TvPlayerPlace.Timeline
            TvKey.Up -> return !tv.hasNotice
            else -> tv.promptAt = (tv.promptAt + by).coerceIn(0, (choices - 1).coerceAtLeast(0))
        }
        TvPlayerPlace.Timeline -> when (key) {
            TvKey.Down -> tv.place = TvPlayerPlace.Words
            // A notice's buttons are ordinary ones, and the remote finds them by itself.
            TvKey.Up -> if (choices > 0) tv.place = TvPlayerPlace.Prompt else return !tv.hasNotice
            else -> tvSeek(by, heldMs)
        }
        TvPlayerPlace.Words -> when (key) {
            TvKey.Up -> tv.place = TvPlayerPlace.Timeline
            TvKey.Down -> Unit
            else -> tv.wordAt = (tv.wordAt + by).coerceIn(0, tv.words.lastIndex.coerceAtLeast(0))
        }
    }
    return true
}

internal fun PlayerScreenRuntime.openTvList(list: TvPlayerList) {
    if (list == TvPlayerList.Subtitles || list == TvPlayerList.Audio) refreshTracks()
    tv.open(list)
    controlsVisible = false
}

/** One list back, and from the first one to the controls. */
internal fun PlayerScreenRuntime.closeTvList() {
    if (!tv.back()) controlsVisible = true
}

/** After a choice: back to the film, with the controls still there. */
internal fun PlayerScreenRuntime.closeTvLists() {
    tv.closeLists()
    controlsVisible = true
}

internal fun PlayerScreenRuntime.closeTvShelf() {
    cancelNextEpisodeTransition(suppressForCurrentEpisode = false)
    showEpisodesPanel = false
    controlsVisible = true
}

private fun PlayerScreenRuntime.pickTvEpisode() {
    if (tv.shelf.onSeasons) {
        tv.shelf.onSeasons = false
        return
    }
    val episode = TvSeasons(playerMetaVideos).of(tv.shelf.season).getOrNull(tv.shelf.at) ?: return
    if (episode.season == activeSeasonNumber && episode.episode == activeEpisodeNumber) {
        closeTvShelf()
        return
    }
    showEpisodesPanel = false
    playEpisodeFromPicker(episode)
}

/**
 * Looking for another place: the line moves with every press, and the film follows once the remote
 * is let go. Seeking on every press would load the film again each time.
 */
private fun PlayerScreenRuntime.tvSeek(direction: Int, heldMs: Long?) {
    val durationMs = playbackSnapshot.durationMs
    if (durationMs <= 0L) {
        seekBy(direction * 10_000L)
        return
    }
    val from = scrubbingPositionMs ?: currentPlaybackPositionMs()
    if (tv.seekFrom == null) tv.seekFrom = from
    tv.place = TvPlayerPlace.Timeline
    controlsVisible = true
    isScrubbingTimeline = true
    scrubbingPositionMs = (from + direction * tvSeekStep(heldMs, durationMs)).coerceIn(0L, (durationMs - 1_000L).coerceAtLeast(0L))
    finishTvSeekSoon(SEEK_WITHOUT_RELEASE_MS)
}

private fun PlayerScreenRuntime.finishTvSeekSoon(afterMs: Long) {
    tv.seekJob?.cancel()
    tv.seekJob = scope.launch {
        delay(afterMs)
        finishTvSeek()
    }
}

private fun PlayerScreenRuntime.finishTvSeek() {
    val positionMs = scrubbingPositionMs
    tv.seekJob?.cancel()
    tv.seekFrom = null
    val targetMs = positionMs?.let { if (isPartyControlLocked) ownSeekTarget(it) else it }
    if (targetMs == null) {
        isScrubbingTimeline = false
        scrubbingPositionMs = null
        return
    }
    finishTimelineScrub(targetMs)
    // Until the film reports its new place, or the line would jump back for a moment.
    scrubbingPositionMs = targetMs
    if (!submitPartySeek(targetMs)) playerController?.seekTo(targetMs)
    scheduleProgressSyncAfterSeek()
    publishPartyPlayback(positionMs = targetMs)
    controlsActivityTick++
}

internal fun PlayerScreenRuntime.cancelTvSeek() {
    tv.seekJob?.cancel()
    tv.seekFrom = null
    isScrubbingTimeline = false
    scrubbingPositionMs = null
}

private val TransportKeys = setOf(Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause, Key.MediaFastForward, Key.MediaRewind)

private const val SEEK_AFTER_RELEASE_MS = 450L

/** For a release that never arrives. Longer than the wait before a held key repeats. */
private const val SEEK_WITHOUT_RELEASE_MS = 1_200L
