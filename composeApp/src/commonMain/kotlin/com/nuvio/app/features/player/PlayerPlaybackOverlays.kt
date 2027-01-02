package com.nuvio.app.features.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.features.p2p.P2pLoadingStatus
import com.nuvio.app.features.playback.PlaybackLoadingState
import com.nuvio.app.features.playback.PlaybackProblem
import com.nuvio.app.features.playback.PlaybackProblemAction
import com.nuvio.app.features.playback.PlaybackProblemScreen
import com.nuvio.app.features.playback.PlaybackProgressStep
import com.nuvio.app.features.playback.PlaybackSourceSelector
import com.nuvio.app.features.player.skip.NextEpisodeCard
import com.nuvio.app.features.player.skip.NextEpisodeInfo
import com.nuvio.app.features.player.skip.SkipIntroButton
import com.nuvio.app.features.player.skip.SkipInterval
import com.nuvio.app.features.player.skip.nextEpisodeCardStatus
import com.nuvio.app.features.tv.TvPlayerPrompts
import com.nuvio.app.features.tv.TvPlayerState

@Composable
internal fun BoxScope.PlayerPlaybackOverlays(
    tv: TvPlayerState? = null,
    tvCovers: Boolean = false,
    playerControlsLocked: Boolean,
    useLegacyLayout: Boolean,
    lockedOverlayVisible: Boolean,
    showRemainingTime: Boolean = false,
    playbackSnapshot: PlayerPlaybackSnapshot,
    displayedPositionMs: Long,
    metrics: PlayerLayoutMetrics,
    horizontalSafePadding: Dp,
    onUnlock: () -> Unit,
    showOpeningOverlay: Boolean,
    backdropArtwork: String?,
    logo: String?,
    title: String,
    onBackWithProgress: () -> Unit,
    openingLoadingMessage: String?,
    p2pInitialLoadingProgress: Float?,
    showP2pRebufferStats: Boolean,
    p2pRebufferMessage: String?,
    p2pRebufferProgress: Float?,
    currentGestureFeedback: GestureFeedbackState?,
    renderedGestureFeedback: GestureFeedbackState?,
    initialLoadCompleted: Boolean,
    pausedOverlayVisible: Boolean,
    activeSkipInterval: SkipInterval?,
    skipsToPostCredits: Boolean,
    skipIntervalDismissed: Boolean,
    controlsVisible: Boolean,
    onSkipInterval: (SkipInterval) -> Unit,
    onDismissSkipInterval: () -> Unit,
    sliderEdgePadding: Dp,
    overlayBottomPadding: Dp,
    isSeries: Boolean,
    nextEpisodeInfo: NextEpisodeInfo?,
    showNextEpisodeCard: Boolean,
    nextEpisodeResolving: Boolean,
    nextEpisodeSourceName: String?,
    nextEpisodeCountdown: Int?,
    nextEpisodeStarting: Boolean,
    nextEpisodeActionEnabled: Boolean,
    nextEpisodeShowDismiss: Boolean,
    blurUnwatchedEpisodes: Boolean,
    onPlayNextEpisode: () -> Unit,
    onDismissNextEpisode: () -> Unit,
    stillWatchingCountdown: Int?,
    onContinueStillWatching: () -> Unit,
    onExitStillWatching: () -> Unit,
    errorMessage: String?,
    /** Z: what [errorMessage] means for the viewer, and what they can do about it. */
    problem: PlaybackProblem?,
    problemBusy: Boolean,
    problemEpisodeCode: String?,
    onProblemAction: (PlaybackProblemAction) -> Unit,
    /** What the route chose, carried across so the band survives the hand-off unchanged. */
    loadingState: PlaybackLoadingState = PlaybackLoadingState(
        step = PlaybackProgressStep.StartingPlayback,
    ),
    formatSize: (Long) -> String = { it.toString() },
    /** Puts the source label and the engine's message on the clipboard together. */
    onCopyErrorDetails: (() -> Unit)? = null,
    onReportError: (() -> Unit)? = null,
) {
    AnimatedVisibility(
        visible = playerControlsLocked && lockedOverlayVisible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        LockedPlayerOverlay(
            playbackSnapshot = playbackSnapshot,
            displayedPositionMs = displayedPositionMs,
            metrics = metrics,
            horizontalSafePadding = horizontalSafePadding,
            onUnlock = onUnlock,
            useLegacyLayout = useLegacyLayout,
            showRemainingTime = showRemainingTime,
            modifier = Modifier.fillMaxSize(),
        )
    }

    AnimatedVisibility(
        visible = showOpeningOverlay,
        // **No enter transition, deliberately.** This overlay is the continuation of the one
        // the stream route was already drawing, so fading it in cross-fades a screen over an
        // identical screen - the flicker at the hand-off that Phase 2 exists to remove. The
        // exit fade stays: that one is the loading screen giving way to the first frame, which
        // is a real transition between two different things.
        enter = EnterTransition.None,
        exit = fadeOut(),
    ) {
        OpeningOverlay(
            artwork = backdropArtwork,
            logo = logo,
            title = title,
            onBack = onBackWithProgress,
            horizontalSafePadding = horizontalSafePadding,
            modifier = Modifier.fillMaxSize(),
            message = openingLoadingMessage,
            progress = p2pInitialLoadingProgress,
            state = loadingState,
            formatSize = formatSize,
        )
    }

    P2pLoadingStatus(
        visible = showP2pRebufferStats && errorMessage == null,
        message = p2pRebufferMessage,
        progress = p2pRebufferProgress,
        modifier = Modifier
            .align(Alignment.Center)
            .padding(top = 58.dp),
    )

    PlayerGestureOverlay(
        currentFeedback = currentGestureFeedback,
        renderedFeedback = renderedGestureFeedback,
        useLegacyLayout = useLegacyLayout,
        horizontalSafePadding = horizontalSafePadding,
        horizontalPadding = metrics.horizontalPadding,
    )

    if (tv != null) { // Z
        val asks = stillWatchingCountdown != null
        TvPlayerPrompts(
            tv = tv,
            covered = tvCovers,
            controlsVisible = controlsVisible,
            skip = if (!initialLoadCompleted || errorMessage != null || (pausedOverlayVisible && !controlsVisible)) null else activeSkipInterval,
            skipDismissed = skipIntervalDismissed,
            skipsToPostCredits = skipsToPostCredits,
            onSkip = { activeSkipInterval?.let(onSkipInterval) },
            next = nextEpisodeInfo?.takeIf { isSeries && errorMessage == null && (showNextEpisodeCard || asks) },
            nextStatus = nextEpisodeInfo?.let {
                nextEpisodeCardStatus(it, nextEpisodeResolving, nextEpisodeSourceName, nextEpisodeCountdown, nextEpisodeStarting, stillWatchingCountdown)
            },
            nextPlayable = nextEpisodeInfo?.hasAired == true && nextEpisodeActionEnabled,
            stillWatchingIn = stillWatchingCountdown,
            blurred = blurUnwatchedEpisodes && nextEpisodeInfo?.isWatched == false,
            onPlayNext = if (asks) onContinueStillWatching else onPlayNextEpisode,
            onDismissNext = if (asks) onExitStillWatching else onDismissNextEpisode,
        )
    }

    if (!playerControlsLocked && tv == null) {
        val skipButtonBottomPadding by animateDpAsState(
            targetValue = if (controlsVisible) {
                overlayBottomPadding + 16.dp
            } else {
                playerTimelineBottomInsets(metrics).asPaddingValues().calculateBottomPadding() + 16.dp
            },
            animationSpec = tween(durationMillis = 200),
            label = "skipButtonBottomPadding",
        )
        SkipIntroButton(
            interval = if (!initialLoadCompleted || (pausedOverlayVisible && !controlsVisible)) null else activeSkipInterval,
            skipsToPostCredits = skipsToPostCredits,
            dismissed = skipIntervalDismissed,
            controlsVisible = controlsVisible,
            onSkip = {
                activeSkipInterval?.let(onSkipInterval)
            },
            onDismiss = onDismissSkipInterval,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = sliderEdgePadding, bottom = skipButtonBottomPadding),
        )
    }

    if (tv == null && isSeries && (!playerControlsLocked || stillWatchingCountdown != null)) {
        NextEpisodeCard(
            nextEpisode = nextEpisodeInfo,
            visible = showNextEpisodeCard || stillWatchingCountdown != null,
            isResolving = nextEpisodeResolving,
            sourceName = nextEpisodeSourceName,
            countdownSeconds = nextEpisodeCountdown,
            isStarting = nextEpisodeStarting,
            actionEnabled = nextEpisodeActionEnabled,
            showDismiss = nextEpisodeShowDismiss,
            stillWatchingCountdownSec = stillWatchingCountdown,
            blurred = blurUnwatchedEpisodes && nextEpisodeInfo?.isWatched == false,
            onPlayNext = if (stillWatchingCountdown != null) onContinueStillWatching else onPlayNextEpisode,
            onDismiss = if (stillWatchingCountdown != null) onExitStillWatching else onDismissNextEpisode,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = sliderEdgePadding, bottom = overlayBottomPadding),
        )
    }

    if (problem != null) {
        PlaybackProblemScreen(
            problem = problem,
            onAction = onProblemAction,
            isSearching = problemBusy,
            title = title,
            logo = logo,
            artwork = backdropArtwork,
            episodeCode = problemEpisodeCode,
            // The same words the loading screen and the failure chain use, from the same
            // `SourceFacts`, so the three surfaces cannot disagree about what just died.
            sourceLabel = PlaybackSourceSelector.describe(loadingState.facts)
                .takeIf { it.isNotBlank() },
            onCopyDetails = onCopyErrorDetails,
            onReport = onReportError,
        )
    }
}
