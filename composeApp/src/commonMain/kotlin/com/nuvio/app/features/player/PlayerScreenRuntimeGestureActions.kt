package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

internal data class PlayerSurfaceGestureCallbacks(
    val onSurfaceTap: State<(Offset) -> Unit>,
    val onSurfaceDoubleTap: State<(Offset, Boolean) -> Unit>,
    val activateHoldToSpeed: State<() -> Unit>,
    val deactivateHoldToSpeed: State<() -> Unit>,
    val showHorizontalSeekPreview: State<(Long, Long) -> Unit>,
    val showBrightnessFeedback: State<(Float) -> Unit>,
    val showVolumeFeedback: State<(PlayerAudioLevel) -> Unit>,
    val clearLiveGestureFeedback: State<() -> Unit>,
    val revealLockedOverlay: State<() -> Unit>,
    val isHoldToSpeedGestureActive: State<Boolean>,
    val touchGesturesEnabled: State<Boolean>,
    val playerControlsLocked: State<Boolean>,
    val currentPositionMs: State<Long>,
    val currentDurationMs: State<Long>,
    val commitHorizontalSeek: State<(Long) -> Unit>,
)

internal fun PlayerScreenRuntime.showGestureFeedback(feedback: GestureFeedbackState) {
    gestureMessageJob?.cancel()
    gestureFeedback = feedback
    gestureMessageJob = scope.launch {
        delay(900)
        gestureFeedback = null
    }
}

internal fun PlayerScreenRuntime.showGestureMessage(message: String) {
    showGestureFeedback(GestureFeedbackState(message = message))
}

internal fun PlayerScreenRuntime.clearLiveGestureFeedback() {
    liveGestureFeedback = null
}

internal fun PlayerScreenRuntime.revealLockedOverlay() {
    controlsVisible = false
    lockedOverlayVisible = true
}

internal fun PlayerScreenRuntime.lockPlayerControls() {
    playerControlsLocked = true
    controlsVisible = false
    lockedOverlayVisible = false
    pausedOverlayVisible = false
    isScrubbingTimeline = false
    scrubbingPositionMs = null
    gestureMessageJob?.cancel()
    gestureFeedback = null
    liveGestureFeedback = null
    renderedGestureFeedback = null
    showAudioModal = false
    showSubtitleModal = false
    showVideoSettingsModal = false
    showStreamInfo = false
    showPartyPanel = false
    showSourcesPanel = false
    showEpisodesPanel = false
    showChaptersPanel = false
    episodeStreamsPanelState = EpisodeStreamsPanelState()
    PlayerStreamsRepository.clearEpisodeStreams()
}

internal fun PlayerScreenRuntime.unlockPlayerControls() {
    playerControlsLocked = false
    lockedOverlayVisible = false
    controlsVisible = true
}

internal fun PlayerScreenRuntime.showSeekFeedback(direction: PlayerSeekDirection, amountMs: Long) {
    val seconds = amountMs / 1000L
    if (seconds <= 0L) return
    showGestureFeedback(
        GestureFeedbackState(
            messageRes = if (direction == PlayerSeekDirection.Forward) {
                Res.string.compose_player_seek_feedback_forward
            } else {
                Res.string.compose_player_seek_feedback_backward
            },
            messageArgs = listOf(seconds),
            icon = if (direction == PlayerSeekDirection.Forward) {
                GestureFeedbackIcon.SeekForward
            } else {
                GestureFeedbackIcon.SeekBackward
            },
        ),
    )
}

internal fun PlayerScreenRuntime.showHorizontalSeekPreview(previewPositionMs: Long, baselinePositionMs: Long) {
    val deltaMs = previewPositionMs - baselinePositionMs
    val direction = if (deltaMs < 0L) PlayerSeekDirection.Backward else PlayerSeekDirection.Forward
    liveGestureFeedback = GestureFeedbackState(
        message = formatPlaybackTime(previewPositionMs),
        icon = if (direction == PlayerSeekDirection.Forward) {
            GestureFeedbackIcon.SeekForward
        } else {
            GestureFeedbackIcon.SeekBackward
        },
        secondaryMessageRes = if (deltaMs >= 0L) {
            Res.string.compose_player_seek_delta_forward
        } else {
            Res.string.compose_player_seek_delta_backward
        },
        secondaryMessageArgs = listOf((abs(deltaMs) / 1000f).roundToInt()),
        secondaryMessageColor = if (direction == PlayerSeekDirection.Forward) {
            Color(0xFF6EE7A8)
        } else {
            Color(0xFFFF9A76)
        },
    )
}

internal fun PlayerScreenRuntime.showBrightnessFeedback(level: Float) {
    val percentage = (level.coerceIn(0f, 1f) * 100f).roundToInt()
    showGestureFeedback(
        GestureFeedbackState(
            messageRes = Res.string.compose_player_brightness_level,
            messageArgs = listOf("$percentage%"),
            icon = GestureFeedbackIcon.Brightness,
            level = level.coerceIn(0f, 1f),
        ),
    )
}

internal fun PlayerScreenRuntime.showVolumeFeedback(level: PlayerAudioLevel) {
    val percentage = (level.fraction.coerceIn(0f, 1f) * 100f).roundToInt()
    showGestureFeedback(
        GestureFeedbackState(
            messageRes = if (level.isMuted) {
                Res.string.compose_player_muted
            } else {
                Res.string.compose_player_volume_level
            },
            messageArgs = if (level.isMuted) emptyList() else listOf("$percentage%"),
            icon = if (level.isMuted) GestureFeedbackIcon.VolumeMuted else GestureFeedbackIcon.Volume,
            isDanger = level.isMuted,
            level = if (level.isMuted) 0f else level.fraction.coerceIn(0f, 1f),
        ),
    )
}

internal const val PlayerKeyVolumeStep = 1f / 15f

internal fun PlayerScreenRuntime.changeVolumeBy(delta: Float) {
    val controller = gestureController ?: return
    val current = controller.currentVolume()?.fraction ?: return
    controller.setVolume(current + delta)?.let(::showVolumeFeedback)
}

internal fun PlayerScreenRuntime.togglePlayback() {
    if (isPartyControlLocked) {
        toggleOwnPlayback()
        return
    }
    startWithoutWaiting("play pressed")
    val nextIsPlaying = !playbackSnapshot.isPlaying
    val positionMs = if (nextIsPlaying && playbackSnapshot.isEnded) 0L else playbackSnapshot.positionMs
    // The party performs the transport itself, at an instant every member reaches together, so
    // doing it here as well would start this player early and then have the barrier move it again.
    if (!submitPartyPlayPause(isPlaying = nextIsPlaying, positionMs = positionMs)) {
        if (nextIsPlaying) {
            if (playbackSnapshot.isEnded) playerController?.seekTo(0L)
            shouldPlay = true
            playerController?.play()
        } else {
            shouldPlay = false
            playerController?.pause()
        }
    }
    controlsVisible = true
    publishPartyPlayback(positionMs = if (playbackSnapshot.isEnded) 0L else currentPlaybackPositionMs())
}

/** Sets the requested state; system controls may send pause, skip and play in a row. */
internal fun PlayerScreenRuntime.setPlaybackPlaying(playing: Boolean) {
    if (playing) startWithoutWaiting("play pressed")
    if (playing == shouldPlay) return
    if (isPartyControlLocked) {
        toggleOwnPlayback()
        return
    }
    val restart = playing && playbackSnapshot.isEnded
    if (restart) playerController?.seekTo(0L)
    shouldPlay = playing
    if (playing) playerController?.play() else playerController?.pause()
    // A seek issued just before may not be reflected in the playback snapshot yet.
    val positionMs = pendingSeekTarget
        ?.takeIf { (_, mark) -> mark.elapsedNow() < PendingSeekWindow }
        ?.first
        ?: currentPlaybackPositionMs()
    publishPartyPlayback(positionMs = if (restart) 0L else positionMs)
}

internal fun PlayerScreenRuntime.prepareTogglePlaybackForNativeFallback(revealControls: Boolean = true): Boolean {
    val nextIsPlaying = !playbackSnapshot.isPlaying
    if (nextIsPlaying) startWithoutWaiting("play pressed")
    if (!partyOwnsTransport()) shouldPlay = nextIsPlaying
    // This is the play/pause the desktop user actually presses - the on-screen button and the
    // spacebar both arrive here, and the native controls layer performs the transport itself.
    // `togglePlayback` is the only other way to reach the party, and nothing on desktop calls it,
    // so a host pausing here told the party nothing at all: the change reached the other members
    // only when the next five second heartbeat happened to carry the new status, which is where
    // the whole "Watch Together is five seconds behind" report came from.
    val claimed = submitPartyPlayPause(isPlaying = nextIsPlaying, positionMs = playbackSnapshot.positionMs)
    if (revealControls) {
        controlsVisible = true
    }
    return claimed
}

internal fun PlayerScreenRuntime.seekBy(offsetMs: Long) {
    val fromMs = pendingSeekTarget
        ?.takeIf { (_, mark) -> mark.elapsedNow() < PendingSeekWindow }
        ?.first
        ?: currentPlaybackPositionMs()
    val requestedMs = (fromMs + offsetMs).coerceAtLeast(0L)
        .let { if (playbackSnapshot.durationMs > 0L) it.coerceAtMost(playbackSnapshot.durationMs) else it }
    val targetMs = if (isPartyControlLocked) ownSeekTarget(requestedMs) ?: return else requestedMs
    lastManualSkipSeekPositions = fromMs to targetMs
    pendingSeekTarget = targetMs to kotlin.time.TimeSource.Monotonic.markNow()
    if (!submitPartySeek(targetMs)) {
        if (isPartySynced) playerController?.seekTo(targetMs) else playerController?.seekBy(offsetMs)
        publishPartyPlayback(positionMs = targetMs)
    }
    applySeekByControlFeedback(offsetMs)
}

internal fun PlayerScreenRuntime.prepareSeekByForNativeFallback(
    offsetMs: Long,
    revealControls: Boolean = true,
): Boolean {
    // Same omission as the toggle above, on the same path: `seekBy` submits and nothing on desktop
    // calls it, so a host skipping forward moved only itself until the next heartbeat.
    val claimed = submitPartySeek((playbackSnapshot.positionMs + offsetMs).coerceAtLeast(0L))
    applySeekByControlFeedback(offsetMs, revealControls)
    return claimed
}

private fun PlayerScreenRuntime.applySeekByControlFeedback(
    offsetMs: Long,
    revealControls: Boolean = true,
) {
    scheduleProgressSyncAfterSeek()
    if (revealControls) {
        controlsVisible = true
    }
    when {
        offsetMs > 0L -> showSeekFeedback(PlayerSeekDirection.Forward, offsetMs)
        offsetMs < 0L -> showSeekFeedback(PlayerSeekDirection.Backward, abs(offsetMs))
    }
}

internal fun PlayerScreenRuntime.handleDoubleTapSeek(direction: PlayerSeekDirection) {
    handleDoubleTapSeek(direction, sendToController = true)
}

internal fun PlayerScreenRuntime.prepareDoubleTapSeekForNativeFallback(direction: PlayerSeekDirection): Boolean =
    handleDoubleTapSeek(direction, sendToController = false)

private fun PlayerScreenRuntime.handleDoubleTapSeek(
    direction: PlayerSeekDirection,
    sendToController: Boolean,
): Boolean {
    val currentPositionMs = playbackSnapshot.positionMs.coerceAtLeast(0L)
    val currentSeekState = accumulatedSeekState
    val nextState = if (currentSeekState?.direction == direction) {
        currentSeekState.copy(amountMs = currentSeekState.amountMs + PlayerDoubleTapSeekStepMs)
    } else {
        PlayerAccumulatedSeekState(
            direction = direction,
            baselinePositionMs = currentPositionMs,
            amountMs = PlayerDoubleTapSeekStepMs,
        )
    }
    val maxDurationMs = playbackSnapshot.durationMs.takeIf { it > 0L }
    val requestedPositionMs = when (direction) {
        PlayerSeekDirection.Backward -> {
            (nextState.baselinePositionMs - nextState.amountMs).coerceAtLeast(0L)
        }
        PlayerSeekDirection.Forward -> {
            val unclamped = nextState.baselinePositionMs + nextState.amountMs
            maxDurationMs?.let { unclamped.coerceAtMost(it) } ?: unclamped
        }
    }
    val targetPositionMs = if (isPartyControlLocked) ownSeekTarget(requestedPositionMs) ?: return true else requestedPositionMs
    accumulatedSeekState = nextState
    lastManualSkipSeekPositions = currentPositionMs to targetPositionMs
    // The party submit comes first and outside any branch, deliberately: `sendToController = false`
    // is the native-fallback caller, where the controls layer performs the seek itself unless this
    // returns true. Sitting inside the branch meant a host double-tapping to skip moved only itself
    // - the same omission the play button and the seek-by button both had, and the indentation is
    // how it stayed hidden.
    val claimed = submitPartySeek(targetPositionMs)
    if (sendToController && !claimed) {
        playerController?.seekTo(targetPositionMs)
    }
    scheduleProgressSyncAfterSeek()
    publishPartyPlayback(positionMs = targetPositionMs)
    showSeekFeedback(direction, nextState.amountMs)

    accumulatedSeekResetJob?.cancel()
    accumulatedSeekResetJob = scope.launch {
        delay(PlayerDoubleTapSeekResetDelayMs)
        accumulatedSeekState = null
    }
    return claimed
}

internal fun PlayerScreenRuntime.cycleResizeMode() {
    val nextMode = resizeMode.next()
    resizeMode = nextMode
    lastSyncedSettingsResizeMode = nextMode
    PlayerSettingsRepository.setResizeMode(nextMode)
    showGestureMessage(
        when (nextMode) {
            PlayerResizeMode.Fit -> resizeModeFitLabel
            PlayerResizeMode.Fill -> resizeModeFillLabel
            PlayerResizeMode.Zoom -> resizeModeZoomLabel
            PlayerResizeMode.Stretch -> resizeModeStretchLabel
        },
    )
    controlsVisible = true
}

internal fun PlayerScreenRuntime.cyclePlaybackSpeed() {
    if (partyBlocksControl()) return
    val speeds = listOf(1f, 1.25f, 1.5f, 2f)
    val current = nominalPlaybackSpeed
    val next = speeds.firstOrNull { it > current + 0.01f } ?: speeds.first()
    partyRateNudge = null
    if (!submitPartySpeed(next)) {
        playerController?.setPlaybackSpeed(next)
        publishPartyPlayback(rate = next)
    }
    showGestureMessage(formatPlaybackSpeedLabel(next))
    controlsVisible = true
}

internal fun PlayerScreenRuntime.activateHoldToSpeed() {
    if (!playerSettingsUiState.holdToSpeedEnabled) return
    // A private speed boost is a private drift. The party's speed is shared state, and hold-to-speed
    // is by definition not shared, so it is simply unavailable while a party owns this playback.
    if (partyOwnsTransport() || isPartySynced) return
    val controller = playerController ?: return
    if (speedBoostRestoreSpeed != null) return

    val targetSpeed = playerSettingsUiState.holdToSpeedValue
    val currentSpeed = playbackSnapshot.playbackSpeed
    if (abs(currentSpeed - targetSpeed) < 0.01f) return

    isHoldToSpeedGestureActive = true
    speedBoostRestoreSpeed = currentSpeed
    controller.setPlaybackSpeed(targetSpeed)
    liveGestureFeedback = GestureFeedbackState(
        message = formatPlaybackSpeedLabel(targetSpeed),
        icon = GestureFeedbackIcon.Speed,
    )
    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
}

internal fun PlayerScreenRuntime.deactivateHoldToSpeed() {
    isHoldToSpeedGestureActive = false
    val restoreSpeed = speedBoostRestoreSpeed ?: return
    playerController?.setPlaybackSpeed(restoreSpeed)
    speedBoostRestoreSpeed = null
    liveGestureFeedback = null
}

@Composable
internal fun PlayerScreenRuntime.rememberSurfaceGestureCallbacks(): PlayerSurfaceGestureCallbacks {
    val onSurfaceTap = rememberUpdatedState { offset: Offset ->
        if (playerControlsLocked) {
            revealLockedOverlay()
            return@rememberUpdatedState
        }
        val centerStart = layoutSize.width * PlayerLeftGestureBoundary
        val centerEnd = layoutSize.width * PlayerRightGestureBoundary
        if (controlsVisible && offset.x in centerStart..centerEnd) {
            controlsVisible = false
        } else {
            controlsVisible = !controlsVisible
        }
    }
    val onSurfaceDoubleTap = rememberUpdatedState { offset: Offset, controlsBeforeFirstTap: Boolean ->
        controlsVisible = controlsBeforeFirstTap
        if (playerControlsLocked) {
            revealLockedOverlay()
            return@rememberUpdatedState
        }
        when {
            offset.x < layoutSize.width * PlayerLeftGestureBoundary -> {
                handleDoubleTapSeek(PlayerSeekDirection.Backward)
            }
            offset.x > layoutSize.width * PlayerRightGestureBoundary -> {
                handleDoubleTapSeek(PlayerSeekDirection.Forward)
            }
            else -> controlsVisible = !controlsVisible
        }
    }
    return PlayerSurfaceGestureCallbacks(
        onSurfaceTap = onSurfaceTap,
        onSurfaceDoubleTap = onSurfaceDoubleTap,
        activateHoldToSpeed = rememberUpdatedState(::activateHoldToSpeed),
        deactivateHoldToSpeed = rememberUpdatedState(::deactivateHoldToSpeed),
        showHorizontalSeekPreview = rememberUpdatedState(::showHorizontalSeekPreview),
        showBrightnessFeedback = rememberUpdatedState(::showBrightnessFeedback),
        showVolumeFeedback = rememberUpdatedState(::showVolumeFeedback),
        clearLiveGestureFeedback = rememberUpdatedState(::clearLiveGestureFeedback),
        revealLockedOverlay = rememberUpdatedState(::revealLockedOverlay),
        isHoldToSpeedGestureActive = rememberUpdatedState(isHoldToSpeedGestureActive),
        touchGesturesEnabled = rememberUpdatedState(playerSettingsUiState.touchGesturesEnabled),
        playerControlsLocked = rememberUpdatedState(playerControlsLocked),
        currentPositionMs = rememberUpdatedState(playbackSnapshot.positionMs.coerceAtLeast(0L)),
        currentDurationMs = rememberUpdatedState(playbackSnapshot.durationMs),
        commitHorizontalSeek = rememberUpdatedState { requestedPositionMs: Long ->
            val targetPositionMs = if (isPartyControlLocked) {
                ownSeekTarget(requestedPositionMs) ?: return@rememberUpdatedState
            } else {
                requestedPositionMs
            }
            lastManualSkipSeekPositions = playbackSnapshot.positionMs to targetPositionMs
            if (!submitPartySeek(targetPositionMs)) playerController?.seekTo(targetPositionMs)
            scheduleProgressSyncAfterSeek()
            publishPartyPlayback(positionMs = targetPositionMs)
        },
    )
}

private val PendingSeekWindow = 1_500.milliseconds
