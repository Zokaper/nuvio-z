package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import com.nuvio.app.core.ui.RemoteInput

/** The selected control disappears with the others, so the picture is selected again. */
@Composable
internal fun PlayerScreenRuntime.BindRemoteSelection(picture: FocusRequester) {
    val covered = RemoteInput.modals > 0
    LaunchedEffect(controlsVisible, covered) {
        if (RemoteInput.isTelevision && !covered && !controlsVisible) picture.requestFocus()
    }
    // A panel that closes takes its selected row with it.
    LaunchedEffect(covered) {
        if (RemoteInput.isTelevision && !covered) picture.requestFocus()
    }
    DisposableEffect(Unit) { onDispose { RemoteInput.pictureSelected = false } }
}

/**
 * Nuvio Z: the player on a TV remote. Null leaves the key to the player's ordinary handling.
 *
 * While the picture itself is selected, OK plays and pauses, left and right seek, and up and down
 * bring up the controls and then move into them. Once a control is selected the arrows only move.
 */
internal fun PlayerScreenRuntime.handleRemoteKey(event: KeyEvent): Boolean? {
    if (!RemoteInput.isTelevision) return null
    controlsActivityTick++
    when (event.key) {
        Key.MediaPlayPause -> return true.also { togglePlayback() }
        Key.MediaPlay -> return true.also { setPlaybackPlaying(true) }
        Key.MediaPause -> return true.also { setPlaybackPlaying(false) }
        Key.MediaFastForward -> return true.also { seekBy(10_000L) }
        Key.MediaRewind -> return true.also { seekBy(-10_000L) }
    }
    if (!RemoteInput.pictureSelected) return false
    return when (event.key) {
        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> true.also { togglePlayback() }
        Key.DirectionUp, Key.DirectionDown -> {
            val justShown = !controlsVisible
            controlsVisible = true
            justShown
        }
        else -> null
    }
}
