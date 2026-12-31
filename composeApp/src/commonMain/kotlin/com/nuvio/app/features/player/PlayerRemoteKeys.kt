package com.nuvio.app.features.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import com.nuvio.app.core.ui.RemoteInput

/**
 * Nuvio Z: the player on a TV remote. Null leaves the key to the player's ordinary handling.
 *
 * While the picture itself is selected, OK plays and pauses, left and right seek, and up and down
 * bring up the controls and then move into them. Once a control is selected the arrows only move.
 */
internal fun PlayerScreenRuntime.handleRemoteKey(event: KeyEvent, pictureSelected: Boolean): Boolean? {
    if (!RemoteInput.isTelevision) return null
    controlsActivityTick++
    when (event.key) {
        Key.MediaPlayPause -> return true.also { togglePlayback() }
        Key.MediaPlay -> return true.also { setPlaybackPlaying(true) }
        Key.MediaPause -> return true.also { setPlaybackPlaying(false) }
        Key.MediaFastForward -> return true.also { seekBy(10_000L) }
        Key.MediaRewind -> return true.also { seekBy(-10_000L) }
    }
    if (!pictureSelected) return false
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
