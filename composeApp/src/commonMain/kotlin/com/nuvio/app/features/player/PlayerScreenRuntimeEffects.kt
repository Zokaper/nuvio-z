package com.nuvio.app.features.player

import co.touchlab.kermit.Logger
import com.nuvio.app.core.i18n.localizedSeasonEpisodeCode
import com.nuvio.app.core.network.NetworkCondition
import com.nuvio.app.core.network.NetworkStatusRepository
import com.nuvio.app.core.ui.LocalFold
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.features.party.PartyRepository
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.shuffle.EpisodeShuffleRepository
import com.nuvio.app.features.shuffle.ShuffleSurface
import com.nuvio.app.features.shuffle.watchedShuffleEpisodes
import com.nuvio.app.features.shuffle.shuffleEpisodeProgress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.nuvio.app.core.debug.PlaybackDebugSettings
import com.nuvio.app.core.debug.isDebugBuild
import com.nuvio.app.features.addons.AddonPlayerAction
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.p2p.P2pSettingsRepository
import com.nuvio.app.features.p2p.P2pStreamRequest
import com.nuvio.app.features.p2p.P2pStreamingEngine
import com.nuvio.app.features.p2p.P2pStreamingState
import com.nuvio.app.core.network.NetworkThroughputMeter
import com.nuvio.app.features.playback.PlaybackAttemptLog
import com.nuvio.app.features.playback.PlaybackProbeOutcome
import com.nuvio.app.features.playback.PlaybackProbeVerdict
import com.nuvio.app.features.playback.logKey
import com.nuvio.app.features.playback.probePlaybackSource
import com.nuvio.app.features.playback.PlaybackPosition
import com.nuvio.app.features.playback.PlaybackStartupWatchdog
import com.nuvio.app.features.watchparty.toPartySourceDescriptor
import com.nuvio.app.features.player.skip.AutoSkipSegmentType
import com.nuvio.app.features.player.skip.NextEpisodeInfo
import com.nuvio.app.features.player.skip.PlayerNextEpisodeRules
import com.nuvio.app.features.player.skip.SkipInterval
import com.nuvio.app.features.player.skip.SkipIntroRepository
import com.nuvio.app.features.player.skip.SkipIntervalLookup
import com.nuvio.app.features.player.skip.autoSkipKey
import com.nuvio.app.features.player.skip.autoSkipKeysCompletedBy
import com.nuvio.app.features.player.skip.resolveSkipIntervalLookup
import com.nuvio.app.features.streams.CredentialRefreshDecision
import com.nuvio.app.features.streams.PlaybackLinkAges
import com.nuvio.app.features.streams.credentialRefreshDecision
import com.nuvio.app.features.player.skip.segmentCategory
import com.nuvio.app.features.player.skip.shouldAutoSkip
import com.nuvio.app.features.player.skip.internalSkipAction
import com.nuvio.app.features.player.skip.intervalsAtSeekPositions
import com.nuvio.app.features.servers.ServerPlayback
import com.nuvio.app.features.servers.ServerStreams
import com.nuvio.app.features.streams.BingeGroupCacheRepository
import com.nuvio.app.features.debrid.DirectDebridPlayableResult
import com.nuvio.app.features.debrid.DirectDebridPlaybackResolver
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.streams.StreamsRepository
import com.nuvio.app.features.tracking.TrackingScrobbleAction
import com.nuvio.app.features.usenet.UsenetPlayback
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.isDesktop
import com.nuvio.app.features.watchprogress.buildPlaybackVideoId
import com.nuvio.app.features.watching.application.WatchingState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString
import com.nuvio.app.features.downloads.DownloadTitleMetadataStore
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.downloads.LocalPlaybackPolicy
import com.nuvio.app.features.downloads.OfflineEpisodeList
import kotlin.time.TimeSource
import com.nuvio.app.features.social.rememberSocialEnabled

/**
 * The startup watchdog's own tag, because it is the one thing here that ends a play by itself.
 *
 * `adb logcat -s PlaybackStartup` is the whole diagnosis for "it loads, then it tries again":
 * three lines means the chain burned three sources, and `reason=` says whether the host answered
 * at all. There was no line at all before, which is how the fault survived three releases.
 */
private val startupLog = Logger.withTag("PlaybackStartup")

/** How long a fresh source waits before a duration on the shared snapshot is believed. */
private const val PROBE_SNAPSHOT_SETTLE_MS = 750L
private const val PROBE_ARM_POLL_MS = 250L

private const val SKIP_INTERVAL_RESOLVE_TIMEOUT_MS = 4_000L

/**
 * Coarse view of the playback snapshot. The engine publishes a snapshot every 250ms, while the
 * effects below only care about the state flags and about the position at second granularity.
 */
private data class PlayerSnapshotSignals(
    val isPlaying: Boolean,
    val isLoading: Boolean,
    val isEnded: Boolean,
    val durationMs: Long,
    val positionSeconds: Long,
)

/**
 * True when the app already knows it has no usable connection. Unknown/Checking states are
 * treated as "not offline" so we never suppress work we are not sure about.
 */
internal fun isNetworkOffline(): Boolean =
    NetworkStatusRepository.uiState.value.condition == NetworkCondition.NoInternet

@Composable
private fun rememberNetworkCondition(): NetworkCondition {
    val uiState by remember { NetworkStatusRepository.uiState }.collectAsStateWithLifecycle()
    return uiState.condition
}

@Composable
internal fun PlayerScreenRuntime.BindPlayerRuntimeEffects() {
    // ⚠ **Both, or neither.** Presence is what tells friends what you are watching and the party
    // effect is what keeps a party in step; with the social layer off there is nobody to tell and
    // no party to keep. Skipping them here is what stops a heartbeat loop running for a feature
    // the user has switched off.
    //
    // Safe to drop mid-session: turning social off runs `shutdownSocialLayer` *before* the
    // preference flips, so any party has already been departed through the coordinator by the
    // time this stops being composed. Nothing here abandons a live session.
    if (rememberSocialEnabled()) {
        BindSocialPresenceEffect()
        BindWatchPartyEffect()
    }
    BindConnectionHoldEffect()
    BindProblemEffects()
    BindStallSwitchEffect()
    BindPictureCheckEffect()
    val networkCondition = rememberNetworkCondition()
    val currentFeedback = liveGestureFeedback ?: gestureFeedback
    LaunchedEffect(currentFeedback) {
        if (currentFeedback != null) {
            renderedGestureFeedback = currentFeedback
        }
    }

    // "Change" on the reused-link toast. Raised outside the player - the route that reused
    // the link pops itself on the way here - so it arrives as a request rather than a call.
    // Skips the value present on the first composition: that one is history, not a request,
    // and acting on it would open the panel every time the player is entered.
    val sourcePanelRequest by PlayerSourcePanelRequest.requests.collectAsStateWithLifecycle()
    var lastHandledSourcePanelRequest by remember { mutableStateOf(sourcePanelRequest) }
    LaunchedEffect(sourcePanelRequest) {
        if (sourcePanelRequest == lastHandledSourcePanelRequest) return@LaunchedEffect
        lastHandledSourcePanelRequest = sourcePanelRequest
        openSourcesPanel()
    }

    LaunchedEffect(parentMetaType, parentMetaId) {
        playerMeta = MetaDetailsRepository.peek(parentMetaType, parentMetaId)
        playerMetaVideos = playerMeta?.videos.orEmpty()
        if (playerMetaVideos.isEmpty()) {
            MetaDetailsRepository.fetch(parentMetaType, parentMetaId)?.let { meta ->
                playerMeta = meta
                playerMetaVideos = meta.videos
            }
        }
        if (playerMetaVideos.isEmpty()) {
            // Offline after a restart there is no episode list to fetch; the downloads stand in
            // for it so the next episode on disk still autoplays (Phase 9).
            // The snapshot holds every episode of each downloaded season, so it knows where a
            // season ends - autoplay stops at undownloaded last episodes instead of skipping them.
            val seasonEpisodes = runCatching {
                DownloadTitleMetadataStore.ensureLoaded()
                DownloadTitleMetadataStore.titles.value[parentMetaId]?.episodes.orEmpty()
            }.getOrDefault(emptyList())
            playerMetaVideos = OfflineEpisodeList.fromDownloads(
                items = DownloadsRepository.uiState.value.items,
                parentMetaId = parentMetaId,
                currentSeason = activeSeasonNumber,
                currentEpisode = activeEpisodeNumber,
                lastEpisodeOf = { season -> seasonEpisodes.filter { it.season == season }.maxOfOrNull { it.episode } },
            )
        }
    }

    LaunchedEffect(metaUiState.meta, parentMetaType, parentMetaId) {
        val currentMeta = metaUiState.meta ?: return@LaunchedEffect
        if (currentMeta.type == parentMetaType && currentMeta.id == parentMetaId) {
            playerMeta = currentMeta
            playerMetaVideos = currentMeta.videos
        }
    }

    LaunchedEffect(currentStreamBingeGroup, currentStreamFilename, currentStreamInfoHash, parentMetaId) {
        val bg = currentStreamBingeGroup
        if (bg != null && parentMetaId.isNotBlank()) {
            BingeGroupCacheRepository.save(parentMetaId, bg, currentStreamFilename, currentStreamInfoHash)
        }
    }

    LaunchedEffect(activePlaybackKey, activeSourceUrl, activeSourceAudioUrl, activeSourceHeaders, activeSourceResponseHeaders) {
        // A re-mint of the source already playing is a *continuation*, not a new item. Consumed
        // here so it can only excuse the one change it was set for.
        val isContinuation = isCredentialRefreshHandoff
        isCredentialRefreshHandoff = false
        PlaybackLinkAges.noteIfUnknown(activeSourceUrl)
        errorMessage = null
        noticeClipSourceUrl = null
        playerController = null
        playerControllerSourceUrl = null
        reopenedDurationMs = if (isContinuation) playbackSnapshot.durationMs.takeIf { it > 0L } ?: reopenedDurationMs else 0L
        playbackSnapshot = PlayerPlaybackSnapshot()
        playbackSnapshotKey = null
        if (!isContinuation) lastPlayedPositionMs = 0L
        isScrubbingTimeline = false
        scrubbingPositionMs = null
        liveGestureFeedback = null
        renderedGestureFeedback = null
        lockedOverlayVisible = false
        credentialRefreshJob?.cancel()
        credentialRefreshJob = null
        // `credentialRefreshesUsed` and `credentialRefreshAttemptedSourceUrl` deliberately do
        // **not** reset here, for the same reason the swap budget below does not: a successful
        // refresh is itself what changes `activeSourceUrl`, so clearing the budget here handed
        // every re-mint a fresh one. A source that died a second after starting therefore
        // re-minted forever - new URL, `initialLoadCompleted = false` on the line below, the
        // opening overlay again, dead again - and because the refresh swallowed each error, the
        // player's fatal handler was never reached and the failure chain never ran.
        //
        // They reset where a new thing is genuinely being watched: `LaunchedEffect(activeVideoId)`.
        //
        // ⚠ **`initialLoadCompleted` is what puts the opening overlay back up**, so clearing it
        // for a re-mint of the file already playing is the "loads, restarts, loads again" the
        // user sees before a debrid stream begins. The controller above genuinely must be torn
        // down - the URL is different and a new engine instance is coming - but the *presentation*
        // should not start over for a file that never changed.
        if (!isContinuation) {
            initialLoadCompleted = false
            // A new source means a new wait; the surface must come back up for it.
            firstFrameReached = false
        }
        lastProgressPersistEpochMs = 0L
        previousIsPlaying = false
        pendingSeekScrobbleRestart = false
        seekProgressSyncJob?.cancel()
        seekProgressSyncJob = null
        accumulatedSeekResetJob?.cancel()
        accumulatedSeekResetJob = null
        accumulatedSeekState = null
        speedBoostRestoreSpeed = null
        preferredAudioSelectionApplied = false
        appliedAudioPreferences = null
        preferredSubtitleSelectionApplied = false
        isUserExplicitAudioSelection = false
        isUserExplicitSubtitleSelection = false
        hasScannedTextTracksOnce = false
        selectedSubtitleIndex = -1
        selectedAddonSubtitleId = null
        useCustomSubtitles = false
        showSourcesPanel = false
        showEpisodesPanel = false
        showChaptersPanel = false
        chapters = emptyList()
        chaptersLoadedForSourceUrl = null
        clearChapterSkipState()
        episodeStreamsPanelState = EpisodeStreamsPanelState()
        // Both describe the *content*, which a re-mint does not change. Clearing them made the
        // refresh throw away the source list it had just loaded to find the replacement, and
        // dropped subtitles the user had already chosen for a file that is still playing.
        if (!isContinuation) {
            PlayerStreamsRepository.clearEpisodeStreams()
            resetAddonSubtitlesIfSourceChanged()
        }
        WatchProgressRepository.ensureLoaded()
    }

    LaunchedEffect(
        activeTorrentInfoHash,
        activeTorrentFileIdx,
        activeTorrentFilename,
        activeTorrentTrackers,
        p2pSettingsUiState.p2pEnabled,
    ) {
        val infoHash = activeTorrentInfoHash
        if (infoHash == null) {
            p2pResolvedSourceUrl = null
            P2pStreamingEngine.stopStream()
            return@LaunchedEffect
        }
        if (!P2pSettingsRepository.isVisible || !p2pSettingsUiState.p2pEnabled) {
            p2pResolvedSourceUrl = null
            P2pStreamingEngine.stopStream()
            return@LaunchedEffect
        }

        p2pResolvedSourceUrl = null
        val requestedFileIdx = activeTorrentFileIdx
        val requestedFilename = activeTorrentFilename
        val requestedTrackers = activeTorrentTrackers
        errorMessage = null
        playerController = null
        playerControllerSourceUrl = null
        playbackSnapshot = PlayerPlaybackSnapshot()
        initialLoadCompleted = false
        firstFrameReached = false

        try {
            val localUrl = P2pStreamingEngine.startStream(
                P2pStreamRequest(
                    infoHash = infoHash,
                    fileIdx = requestedFileIdx,
                    filename = requestedFilename,
                    trackers = requestedTrackers,
                ),
            )
            if (activeTorrentInfoHash == infoHash && activeTorrentFileIdx == requestedFileIdx) {
                activeSourceAudioUrl = null
                activeSourceHeaders = emptyMap()
                activeSourceResponseHeaders = emptyMap()
                p2pResolvedSourceUrl = localUrl
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            errorMessage = getString(
                Res.string.player_error_failed_start_torrent,
                error.message ?: genericUnknownLabel,
            )
            controlsVisible = !playerControlsLocked
            initialLoadCompleted = true
        }
    }

    LaunchedEffect(p2pStreamingState, activeTorrentInfoHash) {
        val state = p2pStreamingState
        if (activeTorrentInfoHash != null && state is P2pStreamingState.Error) {
            p2pResolvedSourceUrl = null
            playerController = null
            playerControllerSourceUrl = null
            playbackSnapshot = PlayerPlaybackSnapshot()
            initialLoadCompleted = true
            errorMessage = getString(Res.string.player_error_torrent, state.message)
            controlsVisible = !playerControlsLocked
        }
    }

    LaunchedEffect(playbackSession.videoId) {
        subtitleDelayMs = PlayerTrackPreferenceStorage.loadSubtitleDelayMs(playbackSession.videoId) ?: 0
        subtitleAutoSyncState = SubtitleAutoSyncUiState()
    }

    LaunchedEffect(playerController, subtitleDelayMs) {
        playerController?.setSubtitleDelayMs(subtitleDelayMs)
    }

    BindAudioDelayEffects()
    BindAudioAmplificationEffects()
    BindNightModeEffects()

    LaunchedEffect(selectedAddonSubtitleId, useCustomSubtitles, activeSourceUrl) {
        subtitleAutoSyncState = SubtitleAutoSyncUiState()
    }

    val activeStyle = activeSubtitleStyle
    LaunchedEffect(playerController, activeStyle, playerSettingsUiState.useLibass) {
        playerController?.applySubtitleStyle(activeStyle, playerSettingsUiState.useLibass)
    }

    val subtitlePreferenceKey = listOf(
        playerSettingsUiState.preferredSubtitleLanguage,
        playerSettingsUiState.secondaryPreferredSubtitleLanguage.orEmpty(),
        subtitleStyle.useForcedSubtitles,
    ).joinToString("|")
    var lastSubtitlePreferenceKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(
        playerController,
        subtitlePreferenceKey,
        preferredSubtitleSelectionApplied,
        selectedSubtitleIndex,
        selectedAddonSubtitleId,
        useCustomSubtitles,
    ) {
        val controller = playerController ?: return@LaunchedEffect
        val preferenceChanged = lastSubtitlePreferenceKey != null &&
            lastSubtitlePreferenceKey != subtitlePreferenceKey
        lastSubtitlePreferenceKey = subtitlePreferenceKey

        controller.applySubtitlePreferences(
            preferredLanguage = playerSettingsUiState.preferredSubtitleLanguage,
            secondaryPreferredLanguage = playerSettingsUiState.secondaryPreferredSubtitleLanguage,
            useForcedSubtitles = subtitleStyle.useForcedSubtitles,
            autoSelectionApplied = preferredSubtitleSelectionApplied,
            hasActiveSubtitle = selectedSubtitleIndex >= 0 || selectedAddonSubtitleId != null,
            useCustomSubtitles = useCustomSubtitles,
        )

        if (preferenceChanged) {
            preferredSubtitleSelectionApplied = false
            refreshTracks()
        }
    }

    LaunchedEffect(
        playerController,
        playerControllerSourceUrl,
        activeSourceUrl,
        title,
        activeStreamTitle,
        activeSeasonNumber,
        activeEpisodeNumber,
        activeEpisodeTitle,
        poster,
        background,
    ) {
        val controller = playerController ?: return@LaunchedEffect
        if (playerControllerSourceUrl != activeSourceUrl) return@LaunchedEffect
        controller.updateNowPlayingMetadata(buildNowPlayingInfo())
    }

    LaunchedEffect(
        activeSourceUrl,
        p2pResolvedSourceUrl,
        addonSubtitleFetchKey,
        playerSettingsUiState.addonSubtitleStartupMode,
        playerController,
        playerControllerSourceUrl,
        networkCondition,
    ) {
        if (activeSourceUrl.startsWith("file:") && externalSubtitles.isNotEmpty()) return@LaunchedEffect
        val fetchKey = addonSubtitleFetchKey ?: return@LaunchedEffect
        val playerInitialized = playerController != null && playerControllerSourceUrl == activeSourceUrl
        val canFetch = canAutomaticallyFetchAddonSubtitles(
            mode = playerSettingsUiState.addonSubtitleStartupMode,
            playerInitialized = playerInitialized,
        )
        if (!canFetch) return@LaunchedEffect
        // For P2P streams, wait until the local engine URL is available before
        // triggering the fetch so that hash computation can use the real HTTP URL.
        if (activeTorrentInfoHash != null && p2pResolvedSourceUrl == null) return@LaunchedEffect
        val effectiveFetchKey = if (p2pResolvedSourceUrl != null) "$fetchKey|p2p" else fetchKey
        if (autoFetchedAddonSubtitlesForKey == effectiveFetchKey) return@LaunchedEffect
        // Offline: leave the key unset so the fetch can run once connectivity returns.
        if (isNetworkOffline()) return@LaunchedEffect
        autoFetchedAddonSubtitlesForKey = effectiveFetchKey
        fetchAddonSubtitlesForActiveItem()
    }

    LaunchedEffect(playerController, playerControllerSourceUrl, activeSourceUrl, preferredAudioLanguageTargets) {
        if (playerControllerSourceUrl == activeSourceUrl) {
            applyPreferredAudioTrack(preferredAudioLanguageTargets)
        }
    }

    LaunchedEffect(activeSourceUrl, preferredAudioLanguageTargets) {
        refreshServerTracks()
        applyPreferredServerAudioTrack()
    }

    LaunchedEffect(playbackSnapshot.isLoading, playerController, preferredAudioLanguageTargets) {
        if (!playbackSnapshot.isLoading && playerController != null) {
            refreshTracks()
        }
    }

    // A different file starts fresh passive network measurements.
    LaunchedEffect(activeSourceUrl) {
        playbackObservationClock = TimeSource.Monotonic.markNow()
        // A different file is a different bitrate, so the measurement starts over.
        networkEstimateStartPositionMs = null
        networkEstimateStalled = false
        networkEstimateRecorded = false
        networkThroughputState = NetworkThroughputMeter.initial()
    }

    // A session is one thing being watched. Moving to the next episode earns a fresh candidate
    // chain and a fresh credential-refresh budget. Keyed on the *video*, not on the source URL,
    // because re-minting changes the URL and would otherwise refund the budget it just spent.
    LaunchedEffect(activeVideoId) {
        credentialRefreshesUsed = 0
        credentialRefreshAttemptedSourceUrl = null
    }

    LaunchedEffect(
        activeSourceUrl,
        launchSourceChainActive,
        // An auto-played next episode carries its chain here rather than through
        // `PlayerLaunch`, so the budget has to be armed for it too - see
        // `nextEpisodeFallbacks`. Keying on it gives every source in the chain its own
        // deadline instead of sharing the first one's.
        nextEpisodeFallbacks,
        startupRetries,
        PlaybackDebugSettings.hudEnabled,
    ) {
        val hasChain = launchSourceChainActive ||
            episodeSourceChain?.let { it.videoId == activeVideoId } == true
        // Z: a source picked by hand gets the same clock, and an offer instead of a switch.
        val offersOnly = !hasChain && offersStartupHelp()
        if (!hasChain && !offersOnly) return@LaunchedEffect

        // ⚠ **Beside the attach, never before it.** `probePlaybackSource` is unbounded - see its
        // KDoc for why a timeout cannot be enforced over a blocking OkHttp call - so awaiting it on
        // the hand-off added eight seconds to every automatic play. Here it costs nothing: the
        // loading surface covers the player until the first frame, so a source rejected while the
        // probe is still running steps the chain with nothing on screen changing but the attempt
        // number, and a verdict that arrives after the first frame is simply ignored below.
        //
        // Deliberately inside the watchdog's own effect: it is keyed on the same source, it is
        // already gated on there being a chain to step, and the abandon machinery is right here
        // rather than duplicated.
        var probePassed = false
        val probeArmedAt = TimeSource.Monotonic.markNow()
        if (hasChain) launch {
            // ⚠ **Only after the player has opened the file itself.** AIOStreams mints the debrid
            // link when the URL is first fetched, and the debrid host binds it to the fetching IP.
            // This probe is OkHttp and the player is mpv: two independent HTTP stacks that can
            // leave the machine from different addresses (IPv4 against IPv6, or a VPN that routes
            // by process). Racing mpv to that first fetch is how every automatic pick on one
            // machine intermittently came back "Wrong IP" while manual picks - which never probe -
            // never did. A duration means mpv has already fetched and opened the file, so the link
            // is mpv's. The settle interval keeps a snapshot from the previous source, delivered
            // after the reset above, from arming it early.
            while (
                playbackSnapshot.durationMs <= 0L ||
                probeArmedAt.elapsedNow().inWholeMilliseconds < PROBE_SNAPSHOT_SETTLE_MS
            ) {
                delay(PROBE_ARM_POLL_MS)
            }
            startupLog.d { "probe armed: player has opened the source" }
            val outcome = probePlaybackSource(
                url = activeSourceUrl,
                headers = activeSourceHeaders,
                expectedBytes = activeSourceFacts?.sizeBytes,
            )
            startupLog.i {
                val detail = when (outcome) {
                    is PlaybackProbeOutcome.NotApplicable -> "skipped=not_http"
                    is PlaybackProbeOutcome.Failed -> "failed=${outcome.reason}"
                    is PlaybackProbeOutcome.Completed ->
                        "${outcome.result.toLogFields()} verdict=${outcome.result.verdict.logKey()}" +
                            (outcome.result.bodyPreview?.let { " body=\"$it\"" } ?: "")
                }
                "probe $detail"
            }
            val verdict = (outcome as? PlaybackProbeOutcome.Completed)?.result?.verdict
            if (verdict is PlaybackProbeVerdict.Pass) {
                probePassed = true
            }
            // A dead verdict no longer steps the chain. The probe now runs only once mpv has
            // opened the file, so mpv has already proved the source answers; a refusal at this
            // point is a refusal of the probe (a second fetch of an IP-bound link), not of the
            // source. Dead sources are skipped by mpv's own end-file error instead - see
            // `NativePlayerController.handleMpvEndFile` - and by the watchdog.
            if (verdict is PlaybackProbeVerdict.Dead) return@launch
            val rejection = when (verdict) {
                is PlaybackProbeVerdict.Placeholder -> Res.string.playback_source_not_ready
                else -> null
            } ?: return@launch
            // A frame arrived while the probe was in flight. Whatever it thinks, the user is
            // watching something - abandoning it now would be the probe overruling the evidence.
            // Unless the file is as short as it is small: then it is the clip they are watching.
            noticeClipSourceUrl = activeSourceUrl
            if (firstFrameReached && !isPlayingNoticeClip()) {
                noticeClipSourceUrl = null
                return@launch
            }
            val reasonText = getString(rejection)
            StreamsRepository.noteAutoPickFailureReason(reasonText)
            if (tryNextEpisodeFallback()) return@launch
            giveUpOnSource(reasonText)
        }
        // While diagnosing startup/buffering, abandoning the source hides the useful state, so
        // leave the player open for inspection.
        if (isDebugBuild && PlaybackDebugSettings.hudEnabled) return@LaunchedEffect
        // ⚠ **Armed only for automatic picks**, because `onFatalPlaybackError` is only passed by
        // Streamlined and Instant - the same file tapped by hand in Classic has no deadline at
        // all. That asymmetry is why the rule this loop replaced was reported as a mode fault
        // rather than as a player one: it abandoned any auto-picked source that had not started
        // in eight seconds, and it could not see a buffer, so a debrid mint or a large remux
        // doing exactly the right thing was killed, three candidates in a row, and blamed on the
        // catalogue. See `PlaybackStartupWatchdog` for the whole argument.
        var startedAt = TimeSource.Monotonic.markNow()
        var watch = PlaybackStartupWatchdog.initial()
        startupLog.i {
            "watchdog armed: attempt=${activePlaybackAttempt} candidate=$activeStreamTitle " +
                "baselineMs=${args.initialPositionMs}ms"
        }
        var lastLoggedProgressMs = 0L
        var wasEvidenceOfLifeLogged = false
        var lastLoggedHold = partyStartupHold
        while (true) {
            delay(PlaybackStartupWatchdog.POLL_INTERVAL_MS)
            if (connectionLost || !trackersPrepared) {
                // Time spent offline, or answering a tracker's rewatch question, is not this source's, and it starts over when it is reopened.
                startedAt = TimeSource.Monotonic.markNow()
                watch = PlaybackStartupWatchdog.initial()
                lastLoggedProgressMs = 0L
                continue
            }
            val snapshot = playbackSnapshot
            val sample = PlaybackStartupWatchdog.PlaybackStartupSample(
                elapsedMs = startedAt.elapsedNow().inWholeMilliseconds,
                isPlaying = snapshot.isPlaying,
                positionMs = snapshot.positionMs,
                bufferedPositionMs = snapshot.bufferedPositionMs,
                durationMs = snapshot.durationMs,
                // Where this play began. An engine reports a pending seek target as its
                // position immediately, so without this a resumed episode looked like 22
                // minutes of progress on its first sample and any dead source was declared
                // started - see `PlaybackStartupSample.baselineMs`.
                // ⚠ **The fraction path counts too.** This read `activeInitialPositionMs`
                // alone, so a resume carrying only a percentage - which `resolveEpisodeResume`
                // really can return - gave a baseline of 0 while the seek above jumped to
                // `duration × fraction`. The engine reports a pending seek target immediately,
                // so the first sample then read enormous progress against a baseline of zero,
                // `hasEvidenceOfLife` was true, and **a dead source was declared Started** -
                // the startup overlay up forever with the chain unrun.
                // ⚠ **A party seek supersedes the resume point, because it is where this play now
                // begins from.** Watch Together moves the playhead by command, and the engine
                // reports the target immediately, so without this the displacement was counted as
                // progress this source had made - see `partyAlignedBaselineMs` for the run it cost
                // a party. The watchdog rebases onto the new value rather than restarting, so no
                // deadline is reset by a correction.
                baselineMs = partyAlignedBaselineMs
                    ?: PlaybackPosition.resolveStartPositionMs(
                        initialPositionMs = activeInitialPositionMs,
                        progressFraction = activeInitialProgressFraction,
                        durationMs = snapshot.durationMs,
                    ) ?: activeInitialPositionMs.coerceAtLeast(0L),
                hasExternalEvidenceOfLife = probePassed,
                // ⚠ **Watch Together parks this player on purpose, and a parked player does not
                // buffer.** Held time is frozen rather than exempted: see
                // `PlaybackStartupSample.isHeld` for the two-client failure this closes.
                // So does a viewer who pauses in the first seconds: after 15 s the source they paused was taken
                // away as stalled, and the film stood at 0:00.
                isHeld = partyStartupHold.isHeld || !shouldPlayNow,
            )
            // ⚠ **Checked before the watchdog's verdict, because the watchdog would say Started.**
            // A provider's "being prepared" slate plays perfectly: position advances, the buffer
            // fills, and every signal the watchdog reads says this source is healthy. It is - it
            // is just not the film. *The Secret Woman* reported `duration=120960` against a
            // feature and the chain stopped there, satisfied. The only fact that disagrees is the
            // duration, so it has to be read before "it is playing" is allowed to end the check.
            // The probe has dealt with it already.
            if (noticeClipSourceUrl == activeSourceUrl) return@LaunchedEffect
            if (isPlayingNoticeClip()) {
                startupLog.w {
                    "abandoning $activeStreamTitle: reason=ImplausibleDuration " +
                        "attempt=${activePlaybackAttempt} " +
                        "duration=${snapshot.durationMs}ms " +
                        "expectedMinutes=${args.expectedRuntimeMinutes} " +
                        "engine=${snapshot.engineName}"
                }
                val reasonText = getString(Res.string.playback_startup_wrong_length)
                if (offersOnly) {
                    // Z: picked by hand, so it is not switched. The clip would play on under the message.
                    playerController?.pause()
                    errorMessage = reasonText
                    controlsVisible = !playerControlsLocked
                    return@LaunchedEffect
                }
                StreamsRepository.noteAutoPickFailureReason(reasonText)
                if (tryNextEpisodeFallback()) return@LaunchedEffect
                giveUpOnSource(reasonText)
                return@LaunchedEffect
            }
            watch = PlaybackStartupWatchdog.observe(watch, sample)
            // Every transition of the party's grip on this player, beside the deadlines it moves.
            // Without it a source that took thirty seconds to start looks identical in the log
            // whether the party was holding it for twenty of them or not.
            if (partyStartupHold != lastLoggedHold) {
                startupLog.i {
                    "watchdog hold: attempt=${activePlaybackAttempt} held=${partyStartupHold.isHeld} " +
                        "reason=${partyStartupHold.reason} gateReason=${partyStartupHold.gateReason} " +
                        "elapsed=${sample.elapsedMs}ms effective=${watch.effectiveElapsedMs}ms " +
                        // Whether this hold stops the clock at all, which is the whole difference
                        // between a party protecting a slow source and a party hiding a dead one.
                        "proven=${watch.hasProvenViability} " +
                        "heldTotal=${watch.holdMs}ms"
                }
                lastLoggedHold = partyStartupHold
            }
            if (!wasEvidenceOfLifeLogged && watch.hasEvidenceOfLife) {
                wasEvidenceOfLifeLogged = true
                startupLog.i {
                    "watchdog evidence of life: attempt=${activePlaybackAttempt} candidate=$activeStreamTitle " +
                        "elapsed=${sample.elapsedMs}ms duration=${sample.durationMs}ms " +
                        "buffered=${sample.bufferedPositionMs}ms probePassed=$probePassed"
                }
            }
            if (watch.bestProgressMs > lastLoggedProgressMs && watch.bestProgressMs > 0L) {
                lastLoggedProgressMs = watch.bestProgressMs
                startupLog.d {
                    "watchdog progress: attempt=${activePlaybackAttempt} candidate=$activeStreamTitle " +
                        "elapsed=${sample.elapsedMs}ms progress=${watch.bestProgressMs}ms " +
                        "buffered=${sample.bufferedPositionMs}ms position=${sample.positionMs}ms"
                }
            }
            when (watch.verdict) {
                PlaybackStartupWatchdog.Verdict.Waiting -> Unit
                PlaybackStartupWatchdog.Verdict.Started -> {
                    startupLog.i {
                        "watchdog started: attempt=${activePlaybackAttempt} candidate=$activeStreamTitle " +
                            "elapsed=${sample.elapsedMs}ms progress=${watch.bestProgressMs}ms " +
                            "duration=${sample.durationMs}ms engine=${snapshot.engineName}"
                    }
                    return@LaunchedEffect
                }
                PlaybackStartupWatchdog.Verdict.Abandon -> {
                    if (waitOutLostConnection(sourceFailed = true)) {
                        startedAt = TimeSource.Monotonic.markNow()
                        watch = PlaybackStartupWatchdog.initial()
                        lastLoggedProgressMs = 0L
                        continue
                    }
                    val reason = watch.reason
                    // ⚠ **A source abandoned in silence is unfalsifiable from outside a device.**
                    // This is the same rule `NetworkStrengthProbe` carries: "cannot measure" and
                    // "measured badly" look identical on screen. Nothing logged this, so a chain
                    // burning three healthy sources looked exactly like three dead ones.
                    startupLog.w {
                        // The party context is the difference between "this source is dead" and
                        // "the party was holding it and the watchdog counted the hold". The run
                        // that produced the second of those had no line saying a party was
                        // involved at all, so the abandonment read as a source fault for a day.
                        "abandoning $activeStreamTitle: reason=$reason " +
                            "attempt=${activePlaybackAttempt} " +
                            "elapsed=${sample.elapsedMs}ms effective=${watch.effectiveElapsedMs}ms " +
                            "heldTotal=${watch.holdMs}ms " +
                            "progress=${watch.bestProgressMs}ms " +
                            "lastAdvance=${watch.lastAdvanceMs}ms duration=${sample.durationMs}ms " +
                            "evidenceOfLife=${watch.hasEvidenceOfLife} " +
                            "party=${partyAbandonContext()} " +
                            "engine=${snapshot.engineName}"
                    }
                    val reasonText =
                        when (reason) {
                            PlaybackStartupWatchdog.Reason.NeverStarted ->
                                getString(Res.string.playback_startup_never_started)
                            PlaybackStartupWatchdog.Reason.Stalled ->
                                getString(Res.string.playback_startup_stalled)
                            PlaybackStartupWatchdog.Reason.TooSlow ->
                                getString(Res.string.playback_startup_too_slow)
                            null -> null
                        }
                    if (offersOnly) {
                        problemIsTentative = true
                        errorMessage = reasonText
                        controlsVisible = !playerControlsLocked
                        return@LaunchedEffect
                    }
                    StreamsRepository.noteAutoPickFailureReason(reasonText)
                    if (tryNextEpisodeFallback()) return@LaunchedEffect
                    giveUpOnSource(reasonText)
                    return@LaunchedEffect
                }
            }
        }
    }

    LaunchedEffect(playbackSnapshot.isLoading, playerController, playerControllerSourceUrl, activeSourceUrl) {
        if (!playbackSnapshot.isLoading) loadChaptersIfNeeded()
    }

    LaunchedEffect(
        playerController,
        playbackSnapshot.isLoading,
        preferredAudioSelectionApplied,
        preferredSubtitleSelectionApplied,
        trackPreferenceRestoreApplied,
        addonSubtitles,
        isLoadingAddonSubtitles,
    ) {
        if (playerController == null || playbackSnapshot.isLoading) {
            return@LaunchedEffect
        }
        if (trackPreferenceRestoreApplied && preferredAudioSelectionApplied && preferredSubtitleSelectionApplied) {
            // Addon subtitles usually arrive after the first selection pass; one of them may rank higher.
            if (addonSubtitles.isNotEmpty() && !isLoadingAddonSubtitles) refreshTracks()
            return@LaunchedEffect
        }

        repeat(10) {
            refreshTracks()
            if (trackPreferenceRestoreApplied && preferredAudioSelectionApplied && preferredSubtitleSelectionApplied) {
                return@LaunchedEffect
            }
            delay(300)
        }
    }

    // A pending carry-over is re-applied as soon as the new engine exposes its tracks; poll
    // briefly, then give up.
    LaunchedEffect(playerController, pendingEngineSwitchTrackPreference != null) {
        if (playerController == null) return@LaunchedEffect
        if (pendingEngineSwitchTrackPreference == null) return@LaunchedEffect

        repeat(30) {
            refreshTracks()
            if (pendingEngineSwitchTrackPreference == null) return@LaunchedEffect
            delay(300)
        }

        val pending = pendingEngineSwitchTrackPreference ?: return@LaunchedEffect
        if (playerController?.playbackEngine == pending.targetEngine) {
            // The new engine never exposed a matching track: drop the carry-over.
            clearPendingEngineSwitchTrackPreference()
        }    }

    LaunchedEffect(
        playerController,
        playerControllerSourceUrl,
        playbackSnapshot.isLoading,
        playbackSnapshot.durationMs,
        activeInitialPositionMs,
        activeInitialProgressFraction,
        initialSeekApplied,
    ) {
        val controller = playerController ?: return@LaunchedEffect
        if (playerControllerSourceUrl != activeSourceUrl) return@LaunchedEffect
        if (initialSeekApplied || playbackSnapshot.isLoading) return@LaunchedEffect
        if (partyGuestOwnsPosition() || (isPartySynced && PartyRepository.playback.value != null)) {
            initialSeekApplied = true
            return@LaunchedEffect
        }

        // ⚠ **Bounded, and gated on a duration worth believing.** This used to be
        // `durationMs * fraction` with no ceiling, while `PlayerScreenRuntimeUi` bounds the
        // identical computation with `coerceAtMost(durationMs - 1)` two files away. Because the
        // effect is keyed on `durationMs`, a duration that *changes* after playback began fires
        // this mid-play - which is "it plays, then it jumps to the end and sticks".
        val targetPositionMs = PlaybackPosition.resolveStartPositionMs(
            initialPositionMs = activeInitialPositionMs,
            progressFraction = activeInitialProgressFraction,
            durationMs = playbackSnapshot.durationMs,
        )
        if (targetPositionMs == null) {
            val refusal = PlaybackPosition.refusalReason(
                initialPositionMs = activeInitialPositionMs,
                progressFraction = activeInitialProgressFraction,
                durationMs = playbackSnapshot.durationMs,
            )
            if (refusal != null) {
                // Refused, and named. A seek silently not happening and a seek landing on the
                // credits look the same from outside the device.
                startupLog.w {
                    PlaybackAttemptLog.seek(
                        source = "resume",
                        positionMs = 0L,
                        durationMs = playbackSnapshot.durationMs.takeIf { it > 0L },
                        fraction = activeInitialProgressFraction,
                        accepted = false,
                        refusedReason = refusal,
                    )
                }
                // ⚠ **Latch only the refusals that no later duration can fix.** A duration
                // that is unknown, implausible or shorter than the resume point may all be
                // corrected on the next snapshot, so those keep retrying and must not cost the
                // user their position. A non-finite fraction is not going to become finite, and
                // because this effect is keyed on `durationMs`, leaving it unlatched re-entered
                // and re-logged on every duration revision for a seek that can never happen.
                if (refusal == "non_finite_fraction") initialSeekApplied = true
                return@LaunchedEffect
            }
            initialSeekApplied = true
            return@LaunchedEffect
        }
        if (isDesktop && activeInitialPositionMs > 0L) {
            initialSeekApplied = true
            return@LaunchedEffect
        }

        startupLog.i {
            PlaybackAttemptLog.seek(
                source = "resume",
                positionMs = targetPositionMs,
                durationMs = playbackSnapshot.durationMs.takeIf { it > 0L },
                fraction = activeInitialProgressFraction,
                accepted = true,
            )
        }
        controller.seekTo(targetPositionMs)
        initialSeekApplied = true
    }

    BindPlayerUiVisibilityEffects()
    BindPlayerMetadataAndSkipEffects()
    if (com.nuvio.app.core.build.UPSTREAM_PARTY_UI_ENABLED) BindPartyEffects()

    DisposableEffect(activeSourceUrl) {
        val effectSourceUrl = activeSourceUrl
        onDispose {
            ServerPlayback.stop(effectSourceUrl)
            // Only the session that still plays this URL is closed; a newer one keeps playing.
            UsenetPlayback.release(effectSourceUrl)
        }
    }

    DisposableEffect(playbackSession.videoId, activeSourceUrl, activeSourceAudioUrl) {
        val effectVideoId = playbackSession.videoId
        val effectSourceUrl = activeSourceUrl
        val effectSourceAudioUrl = activeSourceAudioUrl
        onDispose {
            if (
                playbackSession.videoId == effectVideoId &&
                activeSourceUrl == effectSourceUrl &&
                activeSourceAudioUrl == effectSourceAudioUrl
            ) {
                flushWatchProgress()
            }
        }
    }

    DisposableEffect(Unit) {
        val streamsTurn = PlayerStreamsRepository.playerOpened()
        onDispose {
            args.launchId?.let { launchId ->
                PlayerLaunchStore.update(launchId) { currentLaunch(it) }
                // The player is gone: release the launch payload once the restore window has
                // passed (a configuration change recreates the composition and the player
                // re-reads its launch from the store).
                PlayerLaunchStore.markExited(launchId)
            }
            playerController?.clearNowPlayingInfo()
            P2pStreamingEngine.shutdown()
            cancelNextEpisodePreload()
            PlayerStreamsRepository.playerClosed(streamsTurn)
        }
    }
}

@Composable
private fun PlayerScreenRuntime.BindPlayerUiVisibilityEffects() {
    val folded = LocalFold.current != null
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (!playbackSnapshot.isPlaying && !playbackSnapshot.isLoading) {
            emitBackgroundStopScrobble()
        }
    }

    // The engine publishes a playback snapshot every 250ms. Reading the raw snapshot here
    // would restart these effects four times per second, so the state flags and the position
    // are read through a derived state that only changes when the values really change.
    val snapshotSignals by remember(this) {
        derivedStateOf {
            val snapshot = playbackSnapshot
            PlayerSnapshotSignals(
                isPlaying = snapshot.isPlaying,
                isLoading = snapshot.isLoading,
                isEnded = snapshot.isEnded,
                durationMs = snapshot.durationMs,
                positionSeconds = snapshot.positionMs / 1000L,
            )
        }
    }

    LaunchedEffect(
        folded,
        controlsVisible,
        controlsActivityTick,
        isScrubbingTimeline,
        snapshotSignals.isPlaying,
        snapshotSignals.isLoading,
        showParentalGuide,
        errorMessage,
    ) {
        if (
            !controlsVisible ||
            isScrubbingTimeline ||
            !playbackSnapshot.isPlaying ||
            playbackSnapshot.isLoading ||
            showParentalGuide ||
            errorMessage != null
        ) {
            return@LaunchedEffect
        }
        delay(if (folded || com.nuvio.app.core.ui.RemoteInput.isTelevision) 5000 else 3500) // Z: remotes are slower
        controlsVisible = false
    }

    LaunchedEffect(playerControlsLocked, lockedOverlayVisible) {
        if (!playerControlsLocked || !lockedOverlayVisible) return@LaunchedEffect
        delay(PlayerLockedOverlayDurationMs)
        lockedOverlayVisible = false
    }

    LaunchedEffect(
        playerSettingsUiState.pauseOverlayEnabled,
        snapshotSignals.isPlaying,
        snapshotSignals.isLoading,
        snapshotSignals.durationMs,
        errorMessage,
        stillWatchingCountdown != null,
    ) {
        pausedOverlayVisible = false
        if (!playerSettingsUiState.pauseOverlayEnabled || playbackSnapshot.isPlaying || playbackSnapshot.isLoading || playbackSnapshot.durationMs <= 0L || errorMessage != null ||
            stillWatchingCountdown != null
        ) {
            return@LaunchedEffect
        }
        delay(5000)
        pausedOverlayVisible = true
    }

    // Keyed on the position in whole seconds: the work below (server progress reporting, the
    // scrobble state machine and the 60s persist tick) does not need the 250ms resolution of
    // the engine snapshot, and restarting it that often steals time from the decoder.
    LaunchedEffect(
        snapshotSignals.positionSeconds,
        snapshotSignals.isPlaying,
        snapshotSignals.isLoading,
        snapshotSignals.isEnded,
        snapshotSignals.durationMs,
    ) {
        ServerPlayback.onPlaybackSnapshot(
            url = activeSourceUrl,
            positionMs = playbackSnapshot.positionMs,
            isPlaying = playbackSnapshot.isPlaying,
            isLoading = playbackSnapshot.isLoading,
            isEnded = playbackSnapshot.isEnded,
        )
        if (playbackSnapshot.isEnded) {
            flushWatchProgress(TrackingScrobbleAction.STOP, completionPercent = 100f)
            previousIsPlaying = false
            pendingSeekScrobbleRestart = false
            return@LaunchedEffect
        }

        if (previousIsPlaying && !playbackSnapshot.isPlaying && !playbackSnapshot.isLoading) {
            pendingSeekScrobbleRestart = false
            flushWatchProgress(TrackingScrobbleAction.PAUSE)
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                emitBackgroundStopScrobble()
            }
        }

        if (!previousIsPlaying && playbackSnapshot.isPlaying) {
            emitAddonPlayerEvent(AddonPlayerAction.START)
        }

        if (playbackSnapshot.isPlaying && pendingSeekScrobbleRestart) {
            pendingSeekScrobbleRestart = false
            if (hasRequestedScrobbleStartForCurrentItem) {
                emitTrackingSeekScrobbleStart()
            } else {
                emitTrackingScrobbleStart()
            }
        } else if (!previousIsPlaying && playbackSnapshot.isPlaying) {
            emitTrackingScrobbleStart()
        }

        if (!playbackSnapshot.isLoading) {
            previousIsPlaying = playbackSnapshot.isPlaying
        }
        if (playbackSnapshot.isPlaying) {
            persistPlaybackProgressTick()
        }
    }
}

@Composable
private fun PlayerScreenRuntime.BindPlayerMetadataAndSkipEffects() {
    val networkCondition = rememberNetworkCondition()
    val shuffleProfile by remember {
        EpisodeShuffleRepository.ensureLoaded()
        EpisodeShuffleRepository.uiState
    }.collectAsStateWithLifecycle()
    val shuffleSettings = remember(shuffleProfile, profileId, parentMetaId, parentMetaType) {
        val profile = if (profileId == com.nuvio.app.features.profiles.ProfileRepository.activeProfileId) shuffleProfile
            else EpisodeShuffleRepository.readProfile(profileId)
        profile.settings(parentMetaId, parentMetaType)
    }

    LaunchedEffect(
        activeVideoId,
        activeSeasonNumber,
        activeEpisodeNumber,
        parentMetaId,
        parentMetaType,
        playerSettingsUiState.showParentalGuide,
        networkCondition,
    ) {
        parentalWarnings = emptyList()
        showParentalGuide = false
        parentalGuideHasShown = false
        playbackStartedForParentalGuide = false

        // The guide is only shown when the setting is enabled, and it needs the network.
        if (!playerSettingsUiState.showParentalGuide) return@LaunchedEffect
        if (networkCondition != NetworkCondition.Online) return@LaunchedEffect

        val imdbId = resolveParentalGuideImdbId() ?: return@LaunchedEffect
        val guide = ParentalGuideRepository.getParentalGuide(imdbId) ?: return@LaunchedEffect
        parentalWarnings = buildParentalWarnings(guide, parentalGuideLabels)

        if (playbackSnapshot.isPlaying) {
            tryShowParentalGuide()
        }
    }

    LaunchedEffect(playbackSnapshot.isPlaying, parentalWarnings) {
        if (playbackSnapshot.isPlaying) {
            tryShowParentalGuide()
        }
    }

    LaunchedEffect(
        activeVideoId, parentMetaId, parentMetaType, contentType, activeSeasonNumber, activeEpisodeNumber,
        playerSettingsUiState.skipIntroEnabled, networkCondition,
    ) {
        skipIntervals = emptyList()
        contentEndIntervals = emptyList()
        apiSkipIntervals = emptyList()
        clearChapterSkipState()
        lastManualSkipSeekPositions = null
        activeSkipInterval = null
        skipIntervalDismissed = false
        autoSkippedIntervalKeys.clear()
        if (!PlayerNextEpisodeTransitionPolicy.isPromptSuppressed(nextEpisodeDismissedForVideoId, activeVideoId)) {
            nextEpisodeDismissedForVideoId = null
        }
        if (
            nextEpisodeTransition.phase != PlayerNextEpisodePhase.STARTING ||
            nextEpisodeTransition.targetVideoId != activeVideoId
        ) {
            cancelNextEpisodeTransition(suppressForCurrentEpisode = false)
        }

        val vid = activeVideoId
        val isMovie = (contentType ?: parentMetaType).equals("movie", ignoreCase = true)

        // The credits marker is resolved whether or not the skip buttons are on, because it also tells
        // the tracker where the content ends. The repository caches the answer, so with skipping on
        // this is the request the skip button makes anyway, not a second one.
        launch {
            contentEndIntervals = resolveCreditsMarkerIntervals(isMovie = isMovie, vid = vid)
        }

        if (!playerSettingsUiState.skipIntroEnabled) return@LaunchedEffect
        if (isMovie) {
            val api = SkipIntroRepository.getMovieSkipIntervals(parentMetaId, vid)
            apiSkipIntervals = api
            recomputeMergedSkipIntervals()
            return@LaunchedEffect
        }
        val lookup = resolveSkipIntervalLookup(
            videoId = activeVideoId,
            season = activeSeasonNumber,
            episode = activeEpisodeNumber,
        ) ?: return@LaunchedEffect
        // Skip intervals come from remote providers: pointless to look them up without a network.
        if (isNetworkOffline()) return@LaunchedEffect

        launch {
            // Bounded so a slow provider never stalls the player.
            val intervals = withTimeoutOrNull(SKIP_INTERVAL_RESOLVE_TIMEOUT_MS) {
            val imdbFromContent = parentMetaId.takeIf { it.startsWith("tt") }
                    ?: (metaUiState.meta ?: playerMeta)
                        ?.takeIf { it.id == parentMetaId }
                        ?.imdbId
                        ?.takeIf { it.startsWith("tt") }
                when (lookup) {
                is SkipIntervalLookup.Imdb -> SkipIntroRepository.getSkipIntervals(
                    imdbId = lookup.imdbId,
                    season = lookup.season,
                    episode = lookup.episode,
                )
                is SkipIntervalLookup.Mal -> SkipIntroRepository.getSkipIntervalsForMal(
                    malId = lookup.malId,
                    episode = lookup.episode,
                    imdbId = imdbFromContent,
                    // MAL/Kitsu episodes are absolute. Let the repository map them through TVDB
                    // before querying IMDb rather than short-circuiting with display S/E values.
                    imdbSeason = null,
                    imdbEpisode = null,
                )
                is SkipIntervalLookup.Kitsu -> SkipIntroRepository.getSkipIntervalsForKitsu(
                    kitsuId = lookup.kitsuId,
                    episode = lookup.episode,
                    imdbId = imdbFromContent,
                    imdbSeason = null,
                    imdbEpisode = null,
                )
            }
            }
            apiSkipIntervals = intervals ?: return@launch
            recomputeMergedSkipIntervals()
        }
    }

    LaunchedEffect(
        playbackSnapshot.positionMs,
        playbackSnapshot.isLoading,
        skipIntervals,
        playerSettingsUiState.autoSkipSegmentTypes,
        playerController,
        initialLoadCompleted,
        activeInitialPositionMs,
        activeInitialProgressFraction,
        playbackSnapshot.durationMs,
        playbackSnapshot.isPlaying,
        playerSettingsUiState.skipIntroEnabled,
        isScrubbingTimeline,
        initialSeekApplied,
        lastManualSkipSeekPositions,
    ) {
        recomputeChapterSkipIntervalsIfNeeded()
        if (skipIntervals.isEmpty()) {
            activeSkipInterval = null
            return@LaunchedEffect
        }
        // The same bounded computation as the resume seek, from the same helper, so the two
        // cannot disagree about where this play began.
        val initialPlaybackPositionMs = PlaybackPosition.resolveStartPositionMs(
            initialPositionMs = activeInitialPositionMs,
            progressFraction = activeInitialProgressFraction,
            durationMs = playbackSnapshot.durationMs,
        ) ?: 0L
        autoSkippedIntervalKeys += skipIntervals.autoSkipKeysCompletedBy(initialPlaybackPositionMs)
        val positionSec = playbackSnapshot.positionMs / 1000.0
        lastManualSkipSeekPositions?.let { (fromMs, toMs) ->
            // A manual skip across a segment settles it, the same as an automatic one.
            autoSkippedIntervalKeys += skipIntervals.intervalsAtSeekPositions(fromMs, toMs).map { it.autoSkipKey() }
        }
        val current = skipIntervals.firstOrNull { interval ->
            positionSec >= interval.startTime && positionSec < interval.endTime &&
                interval.internalSkipAction(skipIntervals, playbackSnapshot.durationMs) != null
        }
        if (current != activeSkipInterval) {
            if (current != null) {
                // Keep dismissed state when replacing same segment type (e.g. API recap -> chapter recap)
                val keepDismissed = activeSkipInterval != null &&
                    segmentCategory(activeSkipInterval?.type ?: "") == segmentCategory(current.type)
            activeSkipInterval = current
                if (!keepDismissed) skipIntervalDismissed = false
            } else if (activeSkipInterval != null) {
                // Position is outside all intervals. Keep the button only if the same type
                // starts within 2s (chapter replacing API with a slightly later start).
                val posSec = playbackSnapshot.positionMs / 1000.0
                val nearby = skipIntervals.firstOrNull {
                    segmentCategory(it.type) == segmentCategory(activeSkipInterval?.type ?: "") &&
                        posSec < it.startTime &&
                        it.startTime - posSec <= 2.0
                }
                if (nearby != null) {
                    activeSkipInterval = nearby
                } else {
                    activeSkipInterval = null
                    skipIntervalDismissed = false
                }
            }
        }
        if (current != null) {
            val segmentType = AutoSkipSegmentType.fromSkipIntervalType(current.type)
            val intervalKey = current.autoSkipKey()
            val controller = playerController
            if (
                // Upstream's guards: the controller belongs to the source now playing, and the
                // resume seek has landed - a resumed episode reads 0:00, inside its intro, until it does.
                playerControllerSourceUrl == activeSourceUrl &&
                playerSettingsUiState.skipIntroEnabled && playbackSnapshot.isPlaying &&
                !isPartyControlLocked &&
                initialSeekApplied &&
                initialLoadCompleted &&
                !playbackSnapshot.isLoading &&
                !isScrubbingTimeline &&
                controller != null &&
                segmentType != null &&
                segmentType in playerSettingsUiState.autoSkipSegmentTypes &&
                intervalKey !in autoSkippedIntervalKeys
            ) {
                // Upstream's target: the segment end, or the post-credits scene a movie keeps.
                val durationMs = playbackSnapshot.durationMs
                val targetMs = current.internalSkipAction(skipIntervals, durationMs)?.targetMs
                    ?: (current.endTime * 1000).toLong()
                val seekPositionMs = if (durationMs > 0L) targetMs.coerceAtMost(durationMs - 1) else targetMs
                // Resource lookup can suspend. Resolve it before seeking, because the seek changes
                // positionMs and cancels this keyed effect before post-seek work can run.
                val notification = getString(
                    when (segmentType) {
                        AutoSkipSegmentType.INTRO -> Res.string.player_auto_skip_intro_notification
                        AutoSkipSegmentType.RECAP -> Res.string.player_auto_skip_recap_notification
                        AutoSkipSegmentType.OUTRO,
                        AutoSkipSegmentType.MOVIE_CREDITS,
                        -> Res.string.player_auto_skip_outro_notification
                    },
                    formatPlaybackTime(seekPositionMs),
                )
                if (!controller.trySeekTo(seekPositionMs)) return@LaunchedEffect
                autoSkippedIntervalKeys.add(intervalKey)
                scheduleProgressSyncAfterSeek()
                publishPartyPlayback(positionMs = seekPositionMs)
                skipIntervalDismissed = true
                playerNotificationMessage = notification
                playerNotificationToken += 1L
            }
        }
    }

    LaunchedEffect(
        playerMetaVideos,
        shuffleSettings,
        profileId,
        parentMetaId,
        activeSeasonNumber,
        activeEpisodeNumber,
        watchProgressUiState.entries,
        watchedUiState.watchedKeys,
    ) {
        if (!isSeries || playerMetaVideos.isEmpty()) {
            nextEpisodeInfo = null
            return@LaunchedEffect
        }
        val curSeason = activeSeasonNumber ?: return@LaunchedEffect
        val curEpisode = activeEpisodeNumber ?: return@LaunchedEffect
        val nextVideo = if (shuffleSettings.enabled) {
            EpisodeShuffleRepository.shuffle.select(
                profileId, parentMetaId, playerMetaVideos, shuffleSettings.includeWatched,
                watchedShuffleEpisodes(parentMetaId, parentMetaType, playerMetaVideos, watchedUiState.watchedKeys),
                shuffleEpisodeProgress(parentMetaId, watchProgressUiState.entries),
                ShuffleSurface.PLAYBACK, current = curSeason to curEpisode,
            )
        } else {
            EpisodeShuffleRepository.shuffle.clearSelection(profileId, parentMetaId, ShuffleSurface.PLAYBACK)
            PlayerNextEpisodeRules.resolveNextEpisode(
                videos = playerMetaVideos,
                currentSeason = curSeason,
                currentEpisode = curEpisode,
            )
        }
        val nextSeason = nextVideo?.season
        val nextEpisode = nextVideo?.episode
        nextEpisodeInfo = if (nextVideo != null && nextSeason != null && nextEpisode != null) {
            val playbackVideoId = buildPlaybackVideoId(
                parentMetaId = parentMetaId,
                seasonNumber = nextSeason,
                episodeNumber = nextEpisode,
                fallbackVideoId = nextVideo.id,
            )
            val isWatched = watchProgressUiState.progressForVideo(
                videoId = playbackVideoId,
                parentMetaId = parentMetaId,
                seasonNumber = nextSeason,
                episodeNumber = nextEpisode,
            )?.isEffectivelyCompleted == true || WatchingState.isEpisodeWatched(
                watchedKeys = watchedUiState.watchedKeys,
                metaType = parentMetaType,
                metaId = parentMetaId,
                episode = nextVideo,
            )
            NextEpisodeInfo(
                videoId = nextVideo.id,
                season = nextSeason,
                episode = nextEpisode,
                title = nextVideo.title,
                thumbnail = nextVideo.thumbnail,
                overview = nextVideo.overview,
                released = nextVideo.released,
                hasAired = PlayerNextEpisodeRules.hasEpisodeAired(nextVideo.released),
                isWatched = isWatched,
                unairedMessage = if (!PlayerNextEpisodeRules.hasEpisodeAired(nextVideo.released)) {
                    "$airsPrefix ${nextVideo.released ?: tbaLabel}"
                } else null,
            )
        } else null
    }

    LaunchedEffect(playbackSnapshot.isEnded) {
        if (playbackSnapshot.isEnded && nextEpisodeDismissedForVideoId == activeVideoId &&
            playerSettingsUiState.streamAutoPlayNextEpisodeEnabled &&
            nextEpisodeInfo?.hasAired == true
        ) {
            nextEpisodeDismissedForVideoId = null
        }
    }

    LaunchedEffect(
        activePlaybackKey,
        playbackSnapshot,
        playbackSnapshotKey,
        initialSeekApplied,
        isScrubbingTimeline,
        errorMessage,
        nextEpisodeInfo,
        skipIntervals,
        playerSettingsUiState.nextEpisodeThresholdMode,
        playerSettingsUiState.nextEpisodeThresholdPercent,
        playerSettingsUiState.nextEpisodeThresholdMinutesBeforeEnd,
        nextEpisodeDismissedForVideoId,
    ) {
        if (nextEpisodeInfo == null || playbackSnapshot.durationMs <= 0L) {
            if (!nextEpisodeTransition.isActive) showNextEpisodeCard = false
            return@LaunchedEffect
        }
        // A guest does not choose the episode, so it must not be shown a countdown it cannot
        // honour. The party's own loading and barrier feedback carries the transition instead.
        if (!ownsNextEpisode) {
            if (!nextEpisodeTransition.isActive) showNextEpisodeCard = false
            return@LaunchedEffect
        }
        if (PlayerNextEpisodeTransitionPolicy.isPromptSuppressed(nextEpisodeDismissedForVideoId, activeVideoId)) {
            if (!nextEpisodeTransition.isActive) showNextEpisodeCard = false
            return@LaunchedEffect
        }
        if (!isNextEpisodeSnapshotSettled()) return@LaunchedEffect
        val shouldShow = PlayerNextEpisodeRules.shouldShowNextEpisodeCard(
            positionMs = playbackSnapshot.positionMs,
            durationMs = playbackSnapshot.durationMs,
            skipIntervals = skipIntervals,
            thresholdMode = playerSettingsUiState.nextEpisodeThresholdMode,
            thresholdPercent = playerSettingsUiState.nextEpisodeThresholdPercent,
            thresholdMinutesBeforeEnd = playerSettingsUiState.nextEpisodeThresholdMinutesBeforeEnd,
        )
        if (shouldShow && !showNextEpisodeCard && !nextEpisodeTransition.isActive) {
            showNextEpisodeCard = true
            autoPlayNextEpisodeOrAsk(nextEpisodeAllowed = !isPartyControlLocked)
        } else if (
            !shouldShow && !nextEpisodeTransition.isActive &&
            (stillWatchingCountdown == null || nextEpisodeInfo == null)
        ) {
            showNextEpisodeCard = false
            cancelStillWatchingPrompt()
        }
    }

    LaunchedEffect(playbackSnapshot, playbackSnapshotKey, activePlaybackKey, initialLoadCompleted, initialSeekApplied, errorMessage, nextEpisodeInfo) {
        if (
            hasCompletedCurrentEpisode() &&
            nextEpisodeInfo != null &&
            // Same rule at the end of the episode: the host advances the party, guests follow.
            ownsNextEpisode &&
            !PlayerNextEpisodeTransitionPolicy.isPromptSuppressed(nextEpisodeDismissedForVideoId, activeVideoId) &&
            !showNextEpisodeCard &&
            !nextEpisodeTransition.isActive
        ) {
            showNextEpisodeCard = true
            autoPlayNextEpisodeOrAsk(nextEpisodeAllowed = true)
        }
    }

    LaunchedEffect(stillWatchingCountdown != null, playbackSnapshot.isPlaying) {
        onStillWatchingPlaybackChanged(playbackSnapshot.isPlaying)
    }
}

/**
 * Resolves the credits marker of the current item for the tracker, without regard for the skip
 * buttons: a playback that reached the credits is over, whatever the skip settings say. The repository
 * caches the answer, so with skipping on this is the same request the skip button makes, not a second
 * one.
 */
private suspend fun PlayerScreenRuntime.resolveCreditsMarkerIntervals(
    isMovie: Boolean,
    vid: String?,
): List<SkipInterval> {
    if (isMovie) {
        return SkipIntroRepository.getMovieSkipIntervals(
            contentId = parentMetaId,
            videoId = vid,
            requireSkipIntroEnabled = false,
        )
    }
    val lookup = resolveSkipIntervalLookup(
        videoId = vid,
        season = activeSeasonNumber,
        episode = activeEpisodeNumber,
    ) ?: return emptyList()
    val imdbFromContent = parentMetaId.takeIf { it.startsWith("tt") }
        ?: (metaUiState.meta ?: playerMeta)
            ?.takeIf { it.id == parentMetaId }
            ?.imdbId
            ?.takeIf { it.startsWith("tt") }
    // The same lookup as the skip buttons use, so the repository answers both from one request.
    return when (lookup) {
        is SkipIntervalLookup.Imdb -> SkipIntroRepository.getSkipIntervals(
            imdbId = lookup.imdbId,
            season = lookup.season,
            episode = lookup.episode,
            requireSkipIntroEnabled = false,
        )
        is SkipIntervalLookup.Mal -> SkipIntroRepository.getSkipIntervalsForMal(
            malId = lookup.malId,
            episode = lookup.episode,
            requireSkipIntroEnabled = false,
            imdbId = imdbFromContent,
            imdbSeason = null,
            imdbEpisode = null,
        )
        is SkipIntervalLookup.Kitsu -> SkipIntroRepository.getSkipIntervalsForKitsu(
            kitsuId = lookup.kitsuId,
            episode = lookup.episode,
            requireSkipIntroEnabled = false,
            imdbId = imdbFromContent,
            imdbSeason = null,
            imdbEpisode = null,
        )
    }
}

/** Starts the next episode on its own, or first asks whether anyone is still watching. */
private fun PlayerScreenRuntime.autoPlayNextEpisodeOrAsk(nextEpisodeAllowed: Boolean) {
    // Only the party host advances episodes, so guests get neither autoplay nor the prompt.
    if (!nextEpisodeAllowed) return
    val autoPlayNextEpisode = playerSettingsUiState.streamAutoPlayNextEpisodeEnabled
    val nextEpisodeHasAired = nextEpisodeInfo?.hasAired == true
    when {
        shouldEnterStillWatchingPrompt(
            stillWatchingEnabled = playerSettingsUiState.stillWatchingEnabled,
            autoPlayNextEpisodeEnabled = autoPlayNextEpisode,
            nextEpisodeHasAired = nextEpisodeHasAired,
            consecutiveAutoPlayCount = consecutiveAutoPlayCount,
            threshold = playerSettingsUiState.stillWatchingEpisodeThreshold,
        ) -> enterStillWatchingPrompt()
        autoPlayNextEpisode && nextEpisodeHasAired -> playNextEpisode()
    }
}

private fun PlayerScreenRuntime.buildNowPlayingInfo(): PlayerNowPlayingInfo {
    val isEpisode = activeSeasonNumber != null && activeEpisodeNumber != null
    return PlayerNowPlayingInfo(
        title = title.ifBlank { activeStreamTitle },
        subtitle = buildNowPlayingSubtitle(
            isEpisode = isEpisode,
            seasonNumber = activeSeasonNumber,
            episodeNumber = activeEpisodeNumber,
            episodeTitle = activeEpisodeTitle,
        ),
        artworkUrl = firstNonBlankUrl(poster, background),
    )
}

private fun buildNowPlayingSubtitle(
    isEpisode: Boolean,
    seasonNumber: Int?,
    episodeNumber: Int?,
    episodeTitle: String?,
): String? {
    if (!isEpisode) return null

    val episodeParts = buildList {
        localizedSeasonEpisodeCode(seasonNumber, episodeNumber)?.let { add(it) }
        episodeTitle?.takeIf { it.isNotBlank() }?.let { add(it) }
    }

    return when (episodeParts.size) {
        0 -> null
        1 -> episodeParts.first()
        else -> "${episodeParts[0]} - ${episodeParts[1]}"
    }
}

private fun firstNonBlankUrl(vararg values: String?): String? =
    values.firstOrNull { !it.isNullOrBlank() }?.trim()

/**
 * Ends this play for good, and says so everywhere that has to hear it.
 *
 * ⚠ **Every fatal route has to go through here, including the ones that decide they are fatal
 * only later.** This used to live inline in the `onError` branch of the player surface, which
 * meant the credential refresh had no way to reach it: `tryRefreshCredentialedSourceAfterError`
 * returns `true` the moment it decides to refresh, spending the budget and telling its caller
 * the error is handled, and the work itself happens in a launched job. When that job came back
 * with no candidate - an addon that is down, an item that is gone - it painted `errorMessage`
 * and returned, so `onFatalPlaybackError` never fired and the ranked fallbacks sitting behind it
 * were never tried. A debrid link expiring mid-episode parked the player on a message with a
 * live chain behind it, which is the outcome the `Decline` branch was added to prevent.
 *
 * The debug-HUD guard is deliberate and must stay: diagnostics keeps the failure screen up so a
 * tester can read the engine's real error instead of being returned to details.
 *
 * A null [message] is the engine clearing a previous error rather than reporting one, and it is
 * not a failure at all - it only reaches here because the surface's `onError` hands both through
 * one callback.
 */
internal fun PlayerScreenRuntime.failPlaybackFatally(message: String?) {
    if (message == null) {
        // The engine is content with an add-on's notice clip. The viewer still has to be told.
        if (!isPlayingNoticeClip()) errorMessage = null
        return
    }
    // A scrub target held for a buffering engine will never be acknowledged by a failed one.
    scrubbingPositionMs = null
    startupLog.w {
        "fatal player error: attempt=${activePlaybackAttempt} candidate=$activeStreamTitle error=$message"
    }
    if (isDebugBuild && PlaybackDebugSettings.hudEnabled) {
        errorMessage = message
        controlsVisible = !playerControlsLocked
        return
    }
    // An auto-played next episode advances to its next ranked source rather than showing the
    // user an error mid-binge. The error is deliberately not painted first: the swap is meant
    // to be the only thing they notice.
    if (tryNextEpisodeFallback()) {
        errorMessage = null
        return
    }
    // A downloaded file that will not play is a damaged download, not a network fault - the
    // engine's own wording ("connection lost") is what a user on a plane was shown (Phase 9).
    val shown = if (LocalPlaybackPolicy.isLocalSource(activeSourceUrl)) {
        kotlinx.coroutines.runBlocking { getString(Res.string.downloads_local_file_damaged) }
    } else {
        message
    }
    if (launchSourceChainActive) {
        // The next source is about to take over, or the route has its own screen. Painting the error first
        // flashed it at the viewer for a second. Only if nothing takes over does it need saying.
        val failedKey = activePlaybackKey
        scope.launch {
            delay(CHAIN_TAKEOVER_MS)
            if (activePlaybackKey == failedKey && errorMessage == null) {
                errorMessage = shown
                controlsVisible = !playerControlsLocked
            }
        }
    } else {
        errorMessage = shown
        controlsVisible = !playerControlsLocked
    }
    // The engine's own words, carried to the progress overlay of the *next* attempt. This route
    // bumped the attempt counter in silence, and it is the one that covers the most visible
    // failure there is - a source that opens, plays a second and dies.
    StreamsRepository.noteAutoPickFailureReason(message)
    // Where this source got to, so the next one in the chain opens there rather than back at the
    // launch's resume point (PLAN-unhappy-paths.md S1).
    if (launchSourceChainActive) handOverToLaunchChain()
}

/**
 * Fetches the playing source again from its add-on (re-resolving debrid) and continues from the
 * same position when its link has likely expired:
 * - a link reopened from the reuse-last-link cache, which may have expired since it was saved;
 * - a link with expiring credentials in its URL, which may already be stale when picked from
 *   warmed-up results or may expire during playback.
 * Each failed URL is refreshed at most once.
 */
internal fun PlayerScreenRuntime.tryRefreshExpiredLinkAfterError(message: String?): Boolean {
    if (ServerStreams.isServerSourceId(activeProviderAddonId)) return retryServerSourceAfterError(message)
    val failedUrl = activeSourceUrl
    when (
        credentialRefreshDecision(
            failedUrl = failedUrl,
            refreshesUsed = credentialRefreshesUsed,
            isRefreshInFlight = credentialRefreshJob?.isActive == true,
            lastAttemptedUrl = credentialRefreshAttemptedSourceUrl,
            hasPlayed = firstFrameReached && !LocalPlaybackPolicy.isLocalSource(failedUrl) && activeTorrentInfoHash == null,
            isOldLink = PlaybackLinkAges.isOld(failedUrl),
        )
    ) {
        CredentialRefreshDecision.AwaitInFlight -> return true
        // Returning false hands the error to `onFatalPlaybackError`, which is where the failure
        // chain lives. That is the fix: this used to swallow every error forever, so a dead
        // source could never be named, stepped past, or given up on.
        CredentialRefreshDecision.Decline -> return false
        CredentialRefreshDecision.Refresh -> Unit
    }

    val currentVideoId = activeVideoId ?: return false
    credentialRefreshesUsed += 1
    linkRenewalBudget.restart()
    startupLog.i { "asking for a fresh link: candidate=$activeStreamTitle played=$firstFrameReached at ${lastPlayedPositionMs}ms" }
    credentialRefreshAttemptedSourceUrl = failedUrl

    val savedPositionMs = lastPlayedPositionMs.takeIf { it > 0L } ?: activeInitialPositionMs.coerceAtLeast(0L)
    val identity = RefreshIdentity(
        addonId = activeProviderAddonId,
        addonName = activeProviderName,
        label = activeStreamTitle,
        description = activeStreamSubtitle,
        stream = activeStream,
    )
    // The search below takes up to fifteen seconds, long enough to pick another source or start
    // the next episode. Its answer is for this playback only.
    val failedPlaybackKey = activePlaybackKey
    val hadPlayed = firstFrameReached
    val type = contentType ?: parentMetaType
    val season = activeSeasonNumber
    val episode = activeEpisodeNumber

    errorMessage = null
    controlsVisible = !playerControlsLocked

    credentialRefreshJob = scope.launch {
        try {
            PlayerStreamsRepository.loadSources(
                type = type,
                parentMetaId = parentMetaId,
                videoId = currentVideoId,
                season = season,
                episode = episode,
                forceRefresh = true,
            )

            var refreshedStream: StreamItem? = null
            var pollCount = 0
            while (pollCount < CREDENTIAL_REFRESH_POLL_COUNT && refreshedStream == null) {
                if (activePlaybackKey != failedPlaybackKey) return@launch
                val state = PlayerStreamsRepository.sourceState.value
                val isComplete = state.emptyStateReason != null ||
                    (!state.isAnyLoading && state.groups.isNotEmpty())
                refreshedStream = findCredentialRefreshCandidate(
                    streams = state.groups.flatMap { it.streams },
                    failedUrl = failedUrl,
                    identity = identity,
                    isComplete = isComplete,
                    acceptsSameUrl = hadPlayed,
                    canResolveDebrid = DirectDebridPlaybackResolver::shouldResolveToPlayableStream,
                )
                if (refreshedStream != null || isComplete) break
                delay(CREDENTIAL_REFRESH_POLL_INTERVAL_MS)
                pollCount++
            }

        // ⚠ **Both of these are fatal, not merely disappointing.** The caller was told `true`
        // before this job ran, so nothing else will treat this error as unhandled: if the
        // re-fetch found no candidate, or found only the URL that just died, the failure chain
        // has to be advanced from here or it never runs at all. Painting `errorMessage` and
        // returning left the player parked on a message with live ranked fallbacks behind it.
        if (activePlaybackKey != failedPlaybackKey) return@launch
        val candidate = refreshedStream
        if (candidate == null) {
            failPlaybackFatally(message)
            return@launch
        }
            // Debrid links are always requested anew; a prepared or in-memory one may be the expired link.
            val unresolved = if (candidate.debridResolved) candidate.copy(url = null, debridResolved = false) else candidate
            val stream = when (
                val resolved = DirectDebridPlaybackResolver.resolveToPlayableStream(
                    stream = unresolved,
                    season = season,
                    episode = episode,
                    forceRefresh = true,
                )
            ) {
                is DirectDebridPlayableResult.Success -> resolved.stream
                else -> {
                    if (activePlaybackKey == failedPlaybackKey) failPlaybackFatally(message)
                    return@launch
                }
            }
            if (activePlaybackKey != failedPlaybackKey) return@launch

        val refreshedUrl = stream.playableDirectUrl
        if (!refreshedUrl.isNullOrBlank() && refreshedUrl == failedUrl && hadPlayed) {
            // The engine kept using wherever this address led the first time. Opening it again asks anew.
            startupLog.i { "same address again: reopening $activeStreamTitle at ${savedPositionMs}ms" }
            // It was just handed out anew. Once it is old again it may be asked for again.
            credentialRefreshAttemptedSourceUrl = null
            playerController?.reopen(positionMs = savedPositionMs, playWhenReady = shouldPlayNow)
                ?: failPlaybackFatally(message)
            return@launch
        }
        if (refreshedUrl.isNullOrBlank() || refreshedUrl == failedUrl) {
            failPlaybackFatally(message)
            return@launch
        }

        flushWatchProgress()
        stopActiveP2pStream()
        // Same file, new signature. Set before the assignment below, because that assignment is
        // what wakes the reset effect that reads it.
        isCredentialRefreshHandoff = true
        sourceReplacedForVideoId = activeVideoId
        activeSourceUrl = refreshedUrl
        activeSourceAudioUrl = null
        activeSourceHeaders = sanitizePlaybackHeaders(stream.behaviorHints.proxyHeaders?.request)
        activeSourceResponseHeaders = sanitizePlaybackResponseHeaders(stream.behaviorHints.proxyHeaders?.response)
        activeStreamType = stream.streamType
        activeStreamTitle = stream.streamLabel
        activeStreamSubtitle = stream.streamSubtitle
        activeProviderName = stream.addonName
        activeProviderAddonId = stream.addonId
        activeStream = stream
        currentStreamFilename = stream.behaviorHints.filename
        currentStreamInfoHash = stream.infoHash
        continuePartySourceChoice(activePartySourceDescriptor, stream.toPartySourceDescriptor())
        activePartySourceDescriptor = stream.toPartySourceDescriptor()
        currentStreamBingeGroup = stream.behaviorHints.bingeGroup
        activeInitialPositionMs = savedPositionMs
        activeInitialProgressFraction = null
        showSourcesPanel = false
        controlsVisible = true
        } finally {
            PlayerStreamsRepository.stopSourcesLoading()
        }
    }
    return true
}

private fun PlayerScreenRuntime.retryServerSourceAfterError(message: String?): Boolean {
    if (credentialRefreshJob?.isActive == true) return true
    val failedUrl = activeSourceUrl
    if (credentialRefreshAttemptedSourceUrl == failedUrl) return false
    credentialRefreshAttemptedSourceUrl = failedUrl
    val savedPositionMs = lastPlayedPositionMs.takeIf { it > 0L } ?: activeInitialPositionMs.coerceAtLeast(0L)
    errorMessage = null
    credentialRefreshJob = scope.launch {
        val playback = ServerPlayback.fallback(failedUrl)
        if (playback == null) {
            errorMessage = message
            controlsVisible = !playerControlsLocked
            return@launch
        }
        externalSubtitles = playback.subtitles
        sourceReplacedForVideoId = activeVideoId
        activeSourceUrl = playback.url
        activeSourceHeaders = playback.headers
        activeInitialPositionMs = savedPositionMs
        activeInitialProgressFraction = null
    }
    return true
}

/** The route pops the player at once; past this it has not, and the viewer must not be left waiting. */
private const val CHAIN_TAKEOVER_MS = 4_000L
private const val CREDENTIAL_REFRESH_POLL_COUNT = 30
private const val CREDENTIAL_REFRESH_POLL_INTERVAL_MS = 500L
