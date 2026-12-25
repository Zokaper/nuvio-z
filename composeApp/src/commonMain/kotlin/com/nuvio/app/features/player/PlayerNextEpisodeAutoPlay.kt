package com.nuvio.app.features.player

import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.enabledAddons
import com.nuvio.app.features.debrid.DebridSettingsRepository
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.downloads.DownloadItem
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.downloads.SourceFactsExtractor
import com.nuvio.app.features.player.skip.NextEpisodeInfo
import com.nuvio.app.features.player.skip.PlayerNextEpisodeRules
import com.nuvio.app.features.playback.PlaybackMode
import com.nuvio.app.features.playback.PlaybackProgress
import com.nuvio.app.features.playback.PlaybackQualityOptions
import com.nuvio.app.features.playback.PlaybackSelectionResult
import com.nuvio.app.features.playback.PlaybackSourceCandidate
import com.nuvio.app.features.playback.PlaybackSourceSelector
import com.nuvio.app.core.network.NetworkQualityRepository
import com.nuvio.app.features.streams.StreamAutoPlayMode
import com.nuvio.app.features.streams.StreamAutoPlaySelector
import com.nuvio.app.features.streams.StreamAutoPlaySource
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.usenet.UsenetPlayback
import com.nuvio.app.features.watching.domain.isShortPlaceholderDuration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Upstream's keyed-lifecycle guard (0.5.x): the snapshot describes the item now playing, after its
 * resume seek, with no scrub or error in the way and a real duration. A snapshot still describing
 * the previous episode must never read as this one's threshold.
 */
internal fun PlayerScreenRuntime.isNextEpisodeSnapshotSettled(): Boolean =
    playbackSnapshotKey == activePlaybackKey &&
        !playbackSnapshot.isLoading &&
        initialSeekApplied &&
        !isScrubbingTimeline &&
        errorMessage == null &&
        !isShortPlaceholderDuration(playbackSnapshot.durationMs)

internal fun PlayerScreenRuntime.isAtNextEpisodeThreshold(): Boolean {
    if (!isNextEpisodeSnapshotSettled()) return false
    // Preload: trigger source fetch before the button appears
    if (playerSettingsUiState.preloadNextEpisodeSources && !nextEpisodePreloadTriggered && nextEpisodeInfo != null && !isNetworkOffline()) {
        val preloadLeadMs = maxOf(playerSettingsUiState.streamAutoPlayTimeoutSeconds.toLong() * 1_000L, 10_000L)
            .coerceAtMost(30_000L)
        val shouldPreloadByCard = PlayerNextEpisodeRules.shouldShowNextEpisodeCard(
            positionMs = playbackSnapshot.positionMs + preloadLeadMs,
            durationMs = playbackSnapshot.durationMs,
            skipIntervals = skipIntervals,
            thresholdMode = playerSettingsUiState.nextEpisodeThresholdMode,
            thresholdPercent = playerSettingsUiState.nextEpisodeThresholdPercent,
            thresholdMinutesBeforeEnd = playerSettingsUiState.nextEpisodeThresholdMinutesBeforeEnd,
        )
        val shouldPreloadByEnd = playbackSnapshot.durationMs > 0L &&
            (playbackSnapshot.durationMs - playbackSnapshot.positionMs) <= preloadLeadMs
        val postCreditsSkipStartMs = PlayerNextEpisodeRules.postCreditsSkipStartMs(
            skipIntervals = skipIntervals,
            durationMs = playbackSnapshot.durationMs,
        )
        val shouldPreloadByPostCreditsSkip = postCreditsSkipStartMs != null &&
            playbackSnapshot.positionMs + preloadLeadMs >= postCreditsSkipStartMs
        if (shouldPreloadByCard || shouldPreloadByEnd || shouldPreloadByPostCreditsSkip) {
            preloadNextEpisodeSources()
        }
    }
    return playbackSnapshot.isEnded || PlayerNextEpisodeRules.shouldShowNextEpisodeCard(
        positionMs = playbackSnapshot.positionMs,
        durationMs = playbackSnapshot.durationMs,
        skipIntervals = skipIntervals,
        thresholdMode = playerSettingsUiState.nextEpisodeThresholdMode,
        thresholdPercent = playerSettingsUiState.nextEpisodeThresholdPercent,
        thresholdMinutesBeforeEnd = playerSettingsUiState.nextEpisodeThresholdMinutesBeforeEnd,
    )
}

internal sealed interface PlayerNextEpisodeResolutionResult {
    data class DownloadReady(val item: DownloadItem) : PlayerNextEpisodeResolutionResult
    data class StreamReady(val stream: StreamItem) : PlayerNextEpisodeResolutionResult
    data class ManualSelectionRequired(
        val reason: PlayerNextEpisodeFailureReason,
    ) : PlayerNextEpisodeResolutionResult
}

internal fun CoroutineScope.launchPlayerNextEpisodeAutoPlay(
    previousJob: Job?,
    nextEpisodeInfo: NextEpisodeInfo?,
    targetEpisode: MetaVideo? = null,
    allEpisodes: List<MetaVideo>,
    parentMetaId: String,
    parentMetaType: String,
    contentType: String?,
    settings: PlayerSettingsUiState,
    currentStreamBingeGroup: String?,
    /**
     * The ranked remainder behind the chosen source, for the in-player failure chain.
     *
     * The next episode switches source *inside* the running player rather than relaunching
     * through `PlayerLaunch`, so `autoPickedWithFailureChain` - which is how the stream route
     * arms its chain - cannot reach here. The player holds these instead.
     */
    onFallbacksChanged: (List<StreamItem>) -> Unit,
    showTitle: String? = null,
    isRequestCurrent: () -> Boolean,
    shouldCountDownBeforePlayback: () -> Boolean,
    onResult: (PlayerNextEpisodeResolutionResult, MetaVideo) -> Unit,
    onResolving: () -> Unit,
    onCountdown: (sourceName: String?, seconds: Int) -> Unit,
    onStarting: (sourceName: String?) -> Unit,
): Job? {
    val nextVideo = targetEpisode ?: nextEpisodeInfo?.videoId?.let { nextVideoId ->
        allEpisodes.firstOrNull { video -> video.id == nextVideoId }
    } ?: return null
    if (targetEpisode == null && nextEpisodeInfo?.hasAired != true) return null

    // Offline: the auto-play fan-out is a network search, so skip it entirely.
    if (isNetworkOffline()) return null

    previousJob?.cancel()
    onResolving()

    val type = contentType ?: parentMetaType
    val shouldAutoSelectInManualMode =
        settings.streamAutoPlayMode == StreamAutoPlayMode.MANUAL &&
            (
                settings.streamAutoPlayNextEpisodeEnabled ||
                    settings.streamAutoPlayPreferBingeGroup
                )

    val bingeGroupOnlyManualMode =
        shouldAutoSelectInManualMode &&
            (!settings.streamAutoPlayNextEpisodeEnabled ||
                !settings.streamAutoPlayNextEpisodeFallbackEnabled) &&
            settings.streamAutoPlayPreferBingeGroup

    val effectiveMode = if (shouldAutoSelectInManualMode) {
        StreamAutoPlayMode.FIRST_STREAM
    } else {
        settings.streamAutoPlayMode
    }
    val effectiveSource = if (shouldAutoSelectInManualMode) {
        StreamAutoPlaySource.ALL_SOURCES
    } else {
        settings.streamAutoPlaySource
    }
    val effectiveSelectedAddons = if (shouldAutoSelectInManualMode) {
        emptySet()
    } else {
        settings.streamAutoPlaySelectedAddons
    }
    val effectiveSelectedPlugins = if (shouldAutoSelectInManualMode) {
        emptySet()
    } else {
        settings.streamAutoPlaySelectedPlugins
    }
    val effectiveRegex = if (shouldAutoSelectInManualMode) {
        ""
    } else {
        settings.streamAutoPlayRegex
    }
    val preferredBingeGroup = if (settings.streamAutoPlayPreferBingeGroup) {
        currentStreamBingeGroup
    } else {
        null
    }

    return launch {
        // A failure chain belongs only to the episode it was ranked for.
        onFallbacksChanged(emptyList())
        val downloadedNextEpisode = DownloadsRepository.findPlayableDownload(
            parentMetaId = parentMetaId,
            seasonNumber = nextVideo.season,
            episodeNumber = nextVideo.episode,
            videoId = nextVideo.id,
        )
        if (downloadedNextEpisode != null) {
            if (!isRequestCurrent()) return@launch
            if (shouldCountDownBeforePlayback()) {
                for (second in 3 downTo 1) {
                    if (!shouldCountDownBeforePlayback() || !isRequestCurrent()) break
                    onCountdown(downloadedNextEpisode.providerName.takeIf { it.isNotBlank() }, second)
                    waitForNextEpisodeCountdownTick {
                        shouldCountDownBeforePlayback() && isRequestCurrent()
                    }
                }
            }
            if (!isRequestCurrent()) return@launch
            onStarting(downloadedNextEpisode.providerName.takeIf { it.isNotBlank() })
            onResult(PlayerNextEpisodeResolutionResult.DownloadReady(downloadedNextEpisode), nextVideo)
            return@launch
        }

        PlayerStreamsRepository.loadEpisodeStreams(
            type = type,
            parentMetaId = parentMetaId,
            videoId = nextVideo.id,
            season = nextVideo.season,
            episode = nextVideo.episode,
        )

        val installedAddonNames = AddonRepository.uiState.value.addons
            .enabledAddons()
            .map { it.displayTitle }
            .toSet() + UsenetPlayback.autoPlayAddonNames()
        val debridSettings = DebridSettingsRepository.snapshot()

        val timeoutSeconds = settings.streamAutoPlayTimeoutSeconds
        var autoSelectTriggered = false
        var selectedStream: StreamItem? = null
        val autoSelectSettled = CompletableDeferred<Unit>()

        fun settleAutoSelect() {
            if (!autoSelectSettled.isCompleted) {
                autoSelectSettled.complete(Unit)
            }
        }

        fun selectStream(stream: StreamItem) {
            autoSelectTriggered = true
            selectedStream = stream
            settleAutoSelect()
        }

        var failureReason = PlayerNextEpisodeFailureReason.NO_SAFE_CANDIDATE

        fun finishWithoutSelection(reason: PlayerNextEpisodeFailureReason) {
            failureReason = reason
            autoSelectTriggered = true
            settleAutoSelect()
        }

        fun tryModeSourceSelection(streams: List<StreamItem>): StreamItem? {
            if (settings.playbackMode == PlaybackMode.CLASSIC) return null
            // Cleared on every attempt: a stale chain from the previous episode would send
            // a failure here to a source for the wrong video.
            onFallbacksChanged(emptyList())
            // The episode's own runtime, so a derived option's bitrate is honest here too.
            // This context used to omit it and always assumed the 45-minute fallback.
            // The same preferences the first episode was picked with. Applying them only at the
            // stream route would mean a user's codec or HDR choice held until the next episode
            // auto-played and then quietly stopped. Shared with the in-player Streamlined chooser.
            val selectionContext = streamlinedEpisodeSelectionContext(settings, nextVideo, showTitle = showTitle)
            val candidates = streams.mapIndexed { index, stream ->
                PlaybackSourceCandidate(
                    stream = stream,
                    facts = SourceFactsExtractor.extract(stream),
                    addonOrder = index,
                )
            }
            // The same derived options the quality sheet would show, picked the way the sheet
            // itself would pick within a row - one selector over one candidate set.
            val options = PlaybackQualityOptions.build(candidates, selectionContext)
            val option = PlaybackQualityOptions.stickyAffordable(
                options = options,
                pinnedHeight = null,
                estimatedMbps = NetworkQualityRepository.current().estimatedMbps,
                context = selectionContext,
            ) ?: return null
            return when (val result = PlaybackSourceSelector.selectWithLowerRows(option, options, selectionContext, unattended = true)) {
                is PlaybackSelectionResult.Play -> {
                    // The rest of the ranked row, so a source that dies mid-binge advances
                    // instead of dropping the user into a manual list. Capped at the same
                    // budget the stream route's chain runs to, so the two cannot disagree
                    // about how many tries the user gets.
                    onFallbacksChanged(result.fallbacks.take(PlaybackProgress.MAX_ATTEMPTS - 1))
                    result.stream
                }
                // AskUncached lands here too: never start a "preparing" placeholder
                // unattended, and there is no one watching to answer a dialog mid-binge.
                else -> null
            }
        }

        fun trySelectStream(streams: List<StreamItem>): StreamItem? =
            if (settings.playbackMode != PlaybackMode.CLASSIC) {
                tryModeSourceSelection(streams)
            } else StreamAutoPlaySelector.selectAutoPlayStream(
                streams = streams,
                mode = effectiveMode,
                regexPattern = effectiveRegex,
                source = effectiveSource,
                installedAddonNames = installedAddonNames,
                selectedAddons = effectiveSelectedAddons,
                selectedPlugins = effectiveSelectedPlugins,
                preferredBingeGroup = preferredBingeGroup,
                preferBingeGroupInSelection = settings.streamAutoPlayPreferBingeGroup,
                bingeGroupOnly = bingeGroupOnlyManualMode,
                debridEnabled = debridSettings.canResolvePlayableLinks,
                activeResolverProviderId = debridSettings.activeResolverProviderId,
            )

        fun tryBingeGroupOnly(streams: List<StreamItem>): StreamItem? {
            if (settings.playbackMode != PlaybackMode.CLASSIC) return tryModeSourceSelection(streams)
            if (preferredBingeGroup == null || !settings.streamAutoPlayPreferBingeGroup) return null
            return StreamAutoPlaySelector.selectAutoPlayStream(
                streams = streams,
                mode = effectiveMode,
                regexPattern = effectiveRegex,
                source = effectiveSource,
                installedAddonNames = installedAddonNames,
                selectedAddons = effectiveSelectedAddons,
                selectedPlugins = effectiveSelectedPlugins,
                preferredBingeGroup = preferredBingeGroup,
                preferBingeGroupInSelection = true,
                bingeGroupOnly = true,
                debridEnabled = debridSettings.canResolvePlayableLinks,
                activeResolverProviderId = debridSettings.activeResolverProviderId,
            )
        }

        val selectionCoordinator = NextEpisodeStreamSelectionCoordinator(
            selectAfterDelay = ::trySelectStream,
            selectPreferred = ::tryBingeGroupOnly,
        )

        fun applySelectionDecision(
            decision: NextEpisodeStreamSelectionDecision,
            streamsState: com.nuvio.app.features.streams.StreamsUiState,
        ) {
            if (autoSelectTriggered) return
            when (decision) {
                is NextEpisodeStreamSelectionDecision.Selected -> selectStream(decision.stream)
                NextEpisodeStreamSelectionDecision.ManualSelection -> finishWithoutSelection(
                    if (streamsState.groups.flatMap { it.streams }.isEmpty()) {
                        PlayerNextEpisodeFailureReason.EMPTY_RESULTS
                    } else {
                        PlayerNextEpisodeFailureReason.NO_SAFE_CANDIDATE
                    },
                )
                NextEpisodeStreamSelectionDecision.Waiting -> Unit
            }
        }

        val innerJob = launch {
            PlayerStreamsRepository.episodeStreamsState.collectLatest { state ->
                applySelectionDecision(selectionCoordinator.onStreamsChanged(state), state)
            }
        }

        val timeoutMs = timeoutSeconds * 1_000L
        val isBoundedClassicTimeout = settings.playbackMode == PlaybackMode.CLASSIC && timeoutSeconds in 1..30
        if (isBoundedClassicTimeout) {
            withTimeoutOrNull(timeoutMs) { autoSelectSettled.await() }
        }
        val latestStreamsState = PlayerStreamsRepository.episodeStreamsState.value
        applySelectionDecision(
            selectionCoordinator.onSelectionDelayElapsed(latestStreamsState),
            latestStreamsState,
        )
        val selectionTimeoutMs = if (settings.playbackMode == PlaybackMode.CLASSIC) {
            NEXT_EPISODE_HARD_TIMEOUT_MS
        } else {
            com.nuvio.app.features.playback.STREAMLINED_SELECTION_TIMEOUT_MS
        }
        val completed = withTimeoutOrNull(selectionTimeoutMs) { autoSelectSettled.await() }
        innerJob.cancel()
        if (completed == null && !autoSelectTriggered) {
            val allStreams = PlayerStreamsRepository.episodeStreamsState.value.groups.flatMap { it.streams }
            trySelectStream(allStreams)?.let(::selectStream)
                ?: finishWithoutSelection(PlayerNextEpisodeFailureReason.TIMED_OUT)
        }

        if (!isRequestCurrent()) return@launch
        val selected = selectedStream
        if (selected != null) {
            if (shouldCountDownBeforePlayback()) {
                for (second in 3 downTo 1) {
                    if (!shouldCountDownBeforePlayback() || !isRequestCurrent()) break
                    onCountdown(selected.addonName, second)
                    waitForNextEpisodeCountdownTick {
                        shouldCountDownBeforePlayback() && isRequestCurrent()
                    }
                }
            }
            if (!isRequestCurrent()) return@launch
            onStarting(selected.addonName)
            onResult(PlayerNextEpisodeResolutionResult.StreamReady(selected), nextVideo)
        } else {
            onResult(PlayerNextEpisodeResolutionResult.ManualSelectionRequired(failureReason), nextVideo)
        }
    }
}

private suspend fun waitForNextEpisodeCountdownTick(shouldContinue: () -> Boolean) {
    repeat(10) {
        if (!shouldContinue()) return
        delay(100L)
    }
}
internal fun PlayerScreenRuntime.preloadNextEpisodeSources() {
    if (nextEpisodePreloadTriggered) return
    val nextEp = nextEpisodeInfo ?: return
    if (nextEp.hasAired != true) return
    val type = contentType ?: return
    // Offline: preloading streams is a network search; retry once connectivity returns.
    if (isNetworkOffline()) return

    nextEpisodePreloadTriggered = true
    nextEpisodePreloadJob?.cancel()
    nextEpisodePreloadJob = scope.launch {
        PlayerStreamsRepository.loadEpisodeStreams(
            type = type,
            parentMetaId = parentMetaId,
            videoId = nextEp.videoId,
            season = nextEp.season,
            episode = nextEp.episode
        )
    }
}

internal fun PlayerScreenRuntime.cancelNextEpisodePreload() {
    nextEpisodePreloadJob?.cancel()
    nextEpisodePreloadJob = null
    nextEpisodePreloadTriggered = false
}
