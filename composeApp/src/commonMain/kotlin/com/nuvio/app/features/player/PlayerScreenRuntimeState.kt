package com.nuvio.app.features.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.network.NetworkThroughputMeter
import com.nuvio.app.features.addons.AddonPlayerAction
import com.nuvio.app.features.addons.AddonPlayerEventTarget
import com.nuvio.app.features.addons.AddonsUiState
import com.nuvio.app.features.autosync.AutoSyncOverride
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaDetailsUiState
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.p2p.P2pSettingsUiState
import com.nuvio.app.features.p2p.P2pStreamingState
import com.nuvio.app.features.player.skip.NextEpisodeInfo
import com.nuvio.app.features.player.skip.SkipInterval
import com.nuvio.app.features.streams.LinkRenewalBudget
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.streams.StreamsUiState
import com.nuvio.app.features.tracking.TrackingMediaReference
import com.nuvio.app.features.watched.WatchedUiState
import com.nuvio.app.features.watchparty.PartyLifecycleFacts
import com.nuvio.app.features.watchparty.PartyPendingResume
import com.nuvio.app.features.watchparty.PartyPresenceState
import com.nuvio.app.features.watchparty.PartySourceMatch
import com.nuvio.app.features.watchparty.PartySourceTimelineDecision
import com.nuvio.app.features.watchparty.PartyStartupHold
import com.nuvio.app.features.watchparty.PendingPartySeek
import com.nuvio.app.features.watchparty.StallHoldBudget
import com.nuvio.app.features.watchparty.WatchPartyStatus
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.features.watchprogress.WatchProgressUiState
import kotlinx.coroutines.CoroutineScope
import com.nuvio.app.features.usenet.UsenetFallbackSession
import kotlinx.coroutines.Job
import kotlin.time.TimeMark
import kotlin.time.TimeSource

internal data class PlayerSurfaceSource(
    val sourceUrl: String,
    val sourceAudioUrl: String?,
    val sourceHeaders: Map<String, String>,
    val sourceResponseHeaders: Map<String, String>,
    val externalSubtitles: List<com.nuvio.app.features.streams.StreamSubtitle>,
    val streamType: String?,
    val initialPositionMs: Long?,
    val initialPositionRequestKey: String?,
)

internal fun shouldRenderPlayerSurface(
    hasCurrentSource: Boolean,
    hasLifecycleController: Boolean,
    releaseInFlight: Boolean,
    desktop: Boolean,
): Boolean = hasCurrentSource || (desktop && hasLifecycleController && releaseInFlight)

internal class PlayerReleaseSurfaceRetention {
    private var nextAttemptId = 0L
    private var activeAttemptId: Long? = null

    var inFlight by mutableStateOf(false)
        private set

    fun begin(): Long {
        val attemptId = ++nextAttemptId
        activeAttemptId = attemptId
        inFlight = true
        return attemptId
    }

    fun finish(attemptId: Long): Boolean {
        if (activeAttemptId != attemptId) return false
        activeAttemptId = null
        inFlight = false
        return true
    }
}

/**
 * Audio/subtitle selection captured right before the playback engine changes, together with the
 * engine expected to take over. Re-applied as soon as the new engine exposes its track list.
 */
internal data class PendingEngineSwitchTrackPreference(
    val sourceIdentity: String,
    val capturedController: PlayerEngineController?,
    val targetEngine: AndroidPlaybackEngine,
    val preference: PersistedPlayerTrackPreference,
    val hasAudioSelection: Boolean,
    val hasSubtitleSelection: Boolean,
    val audioApplied: Boolean = false,
    val subtitleApplied: Boolean = false,
)

internal class PlayerScreenRuntime(
    args: PlayerScreenArgs,
) {
    var args by mutableStateOf(args)

    val title: String get() = args.title
    val profileId: Int get() = args.profileId
    val sourceUrl: String get() = args.sourceUrl
    val sourceAudioUrl: String? get() = args.sourceAudioUrl
    val sourceHeaders: Map<String, String> get() = args.sourceHeaders
    val sourceResponseHeaders: Map<String, String> get() = args.sourceResponseHeaders
    val streamType: String? get() = args.streamType
    val providerName: String get() = args.providerName
    val streamTitle: String get() = args.streamTitle
    val streamSubtitle: String? get() = args.streamSubtitle
    val initialBingeGroup: String? get() = args.initialBingeGroup
    val pauseDescription: String? get() = args.pauseDescription
    val logo: String? get() = args.logo
    val poster: String? get() = args.poster
    val background: String? get() = args.background
    val seasonNumber: Int? get() = args.seasonNumber
    val episodeNumber: Int? get() = args.episodeNumber
    val episodeTitle: String? get() = args.episodeTitle
    val episodeThumbnail: String? get() = args.episodeThumbnail
    val contentType: String? get() = args.contentType
    val videoId: String? get() = args.videoId
    val parentMetaId: String get() = args.parentMetaId
    val parentMetaType: String get() = args.parentMetaType
    val providerAddonId: String? get() = args.providerAddonId
    val torrentInfoHash: String? get() = args.torrentInfoHash
    val torrentFileIdx: Int? get() = args.torrentFileIdx
    val torrentFilename: String? get() = args.torrentFilename
    val torrentTrackers: List<String> get() = args.torrentTrackers
    val initialPositionMs: Long get() = args.initialPositionMs
    val initialProgressFraction: Float? get() = args.initialProgressFraction
    var externalSubtitles by mutableStateOf(args.externalSubtitles)
    val isSeries: Boolean get() = parentMetaType == "series"
    val initialPartySourceDescriptor get() = args.partySourceDescriptor

    lateinit var scope: CoroutineScope
    lateinit var hapticFeedback: HapticFeedback

    /**
     * Z: what the player reads - [rawPlayerSettingsUiState] with this title's language plan applied
     * (`PlayerTitleLanguagePlan.kt`). Written only by `applyTitleLanguagePlan`.
     */
    var playerSettingsUiState by mutableStateOf(PlayerSettingsUiState())
    var rawPlayerSettingsUiState by mutableStateOf(PlayerSettingsUiState())
    /** Null until the screen hands them over; while null, [playerSettingsUiState] is left as assigned. */
    var languagePreferences by mutableStateOf<com.nuvio.app.core.language.LanguagePreferences?>(null)
    var titleLanguagePlan: com.nuvio.app.core.language.TitleLanguagePlan? = null
    var titleLanguageInputs: Any? = null
    var p2pSettingsUiState by mutableStateOf(P2pSettingsUiState())
    var p2pStreamingState by mutableStateOf<P2pStreamingState>(P2pStreamingState.Idle)
    var metaScreenSettingsUiState: MetaScreenSettingsUiState = MetaScreenSettingsUiState()
    var watchedUiState: WatchedUiState = WatchedUiState()
    var watchProgressUiState: WatchProgressUiState = WatchProgressUiState()
    var sourceStreamsState by mutableStateOf(StreamsUiState())
    var episodeStreamsRepoState by mutableStateOf(StreamsUiState())
    var metaUiState: MetaDetailsUiState = MetaDetailsUiState()
    var addonsUiState by mutableStateOf(AddonsUiState())
    var addonSubtitles by mutableStateOf<List<AddonSubtitle>>(emptyList())
    var isLoadingAddonSubtitles by mutableStateOf(false)

    var horizontalSafePadding: Dp = 0.dp
    var metrics: PlayerLayoutMetrics = PlayerLayoutMetrics.fromWidth(0.dp)
    var sliderEdgePadding: Dp = 0.dp
    var overlayBottomPadding: Dp = 0.dp
    var sideGestureSystemEdgeExclusionPx: Float = 0f
    var horizontalSeekSystemEdgeExclusionPx: Float = 0f
    var resizeModeFitLabel: String = ""
    var resizeModeFillLabel: String = ""
    var resizeModeZoomLabel: String = ""
    var resizeModeStretchLabel: String = ""
    var downloadedLabel: String = ""
    var airsPrefix: String = ""
    var tbaLabel: String = ""
    var genericUnknownLabel: String = ""
    var parentalGuideLabels: ParentalGuideLabels = ParentalGuideLabels("", "", "", "", "", "", "", "")

    var gestureController: PlayerGestureController? = null

    var controlsVisible by mutableStateOf(false)
    var controlsActivityTick by mutableStateOf(0)
    var showRemainingTime by mutableStateOf(false)
    var playerControlsLocked by mutableStateOf(false)
    /** Player-owned presentation state; opening the room never changes route or party identity. */
    var partyRoomOpen by mutableStateOf(false)
    /** Starting a party from this playback, for the panel's Starting / StartFailed states. */
    var partyPromotion by mutableStateOf<PartyPromotionProgress>(PartyPromotionProgress.Idle)
    /** A join-policy change sent and not yet confirmed; the panel shows it optimistically. */
    var joinPolicyPending by mutableStateOf<com.nuvio.app.features.social.WatchJoinPolicy?>(null)
    var joinPolicyError by mutableStateOf<String?>(null)
    /** "End for everyone?" asked inline. */
    var partyEndConfirm by mutableStateOf(false)
    /** One inline, dismissible error row under the panel header, replacing party toasts. */
    var partyPanelError by mutableStateOf<String?>(null)
    /** Friends invited from this panel that the server has not listed yet; they read Sending. */
    var partyInvitedProfileIds by mutableStateOf<Set<String>>(emptySet())
    /** Invite ids withdrawn from this panel that the server still lists; they read Cancelling. */
    var partyCancellingInviteIds by mutableStateOf<Set<String>>(emptySet())
    var activeSourceUrl by mutableStateOf(sourceUrl)
    var activeSourceAudioUrl by mutableStateOf(sourceAudioUrl)
    var activeSourceHeaders by mutableStateOf(sanitizePlaybackHeaders(sourceHeaders))
    var activeSourceResponseHeaders by mutableStateOf(sanitizePlaybackResponseHeaders(sourceResponseHeaders))
    var activeStreamType by mutableStateOf(streamType)
    var activeTorrentInfoHash by mutableStateOf(torrentInfoHash)
    var activeTorrentFileIdx by mutableStateOf(torrentFileIdx)
    var activeTorrentFilename by mutableStateOf(torrentFilename)
    var activeSourceFilename by mutableStateOf(args.sourceFilename ?: torrentFilename)
    var activeTorrentTrackers by mutableStateOf(torrentTrackers)
    var p2pResolvedSourceUrl by mutableStateOf<String?>(null)
    var activeSourceIdentityKey by mutableStateOf(
        torrentInfoHash?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { hash ->
            "torrent:$hash:${torrentFileIdx ?: -1}"
        } ?: sourceUrl.trim().takeIf { it.isNotBlank() }?.let { url -> "url:$url" },
    )
    var activeStreamTitle by mutableStateOf(streamTitle)
    var activeStreamSubtitle by mutableStateOf(streamSubtitle)
    // behaviorHints filename (or URL basename) for the auto engine resolver's HDR/DV detection.
    var activeStreamFilename by mutableStateOf(sourceFilenameFromUrl(sourceUrl))
    var activeProviderName by mutableStateOf(providerName)
    var activeProviderAddonId by mutableStateOf(providerAddonId)
    var activePartySourceDescriptor by mutableStateOf(args.partySourceDescriptor)
    var partyLocalSourceChoice by mutableStateOf(initialPartySourceChoice(args))
    var activeStream by mutableStateOf(args.stream)
    var currentStreamBingeGroup by mutableStateOf(initialBingeGroup)
    var currentStreamFilename by mutableStateOf(args.stream?.behaviorHints?.filename)
    var currentStreamInfoHash by mutableStateOf(args.stream?.infoHash)
    var activeSeasonNumber by mutableStateOf(seasonNumber)
    var activeEpisodeNumber by mutableStateOf(episodeNumber)
    var activeEpisodeTitle by mutableStateOf(episodeTitle)
    var activeEpisodeThumbnail by mutableStateOf(episodeThumbnail)
    var activePauseDescription by mutableStateOf(pauseDescription)
    var activeVideoId by mutableStateOf(videoId)
    var activeSubtitleExtras by mutableStateOf(args.subtitleExtras)
    // A launch position made from a provider's runtime is replaced by the percentage it stands for,
    // which the first seek places on the stream's own duration.
    private val percentOnlyResumeFraction = WatchProgressRepository.progressForVideo(
        videoId = videoId ?: parentMetaId,
        parentMetaId = parentMetaId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
    ).percentOnlyResumeFraction(initialPositionMs)
    var activeInitialPositionMs by mutableStateOf(
        if (percentOnlyResumeFraction != null) 0L else initialPositionMs,
    )
    var activeInitialProgressFraction by mutableStateOf(percentOnlyResumeFraction ?: initialProgressFraction)
    var shouldPlay by mutableStateOf(true)
    var resizeMode by mutableStateOf(playerSettingsUiState.resizeMode.supportedOnCurrentPlatform())
    var layoutSize by mutableStateOf(IntSize.Zero)
    var playbackSnapshot by mutableStateOf(PlayerPlaybackSnapshot())

    /**
     * When [playbackSnapshot] was received, in epoch milliseconds.
     *
     * The snapshot itself does not know its own age, and for Watch Together that age *is* the sync
     * error: a position sampled up to a polling interval ago and stamped with the current time
     * puts the whole of that interval into every guest's arithmetic. Engines that can be asked
     * directly use `PlayerEngineController.samplePositionMs`; this is what the rest pair with.
     */
    var playbackSnapshotAtMs by mutableStateOf(0L)

    /** Monotonic clock shared by the passive playback network measurements. */
    var playbackObservationClock by mutableStateOf(TimeSource.Monotonic.markNow())
    var debugStatusMessage by mutableStateOf<String?>(null)

    /** Per-source state for the passive network measurement; see `observePlaybackForNetworkEstimate`. */
    var networkEstimateStartPositionMs by mutableStateOf<Long?>(null)
    var networkEstimateStalled by mutableStateOf(false)
    var networkEstimateRecorded by mutableStateOf(false)

    /** Per-source state for the buffer-fill throughput measurement; see [NetworkThroughputMeter]. */
    var networkThroughputState by mutableStateOf(NetworkThroughputMeter.initial())
    var playbackSnapshotKey by mutableStateOf<PlaybackKey?>(null)
    var playerController by mutableStateOf<PlayerEngineController?>(null)
    var playerLifecycleController by mutableStateOf<PlayerEngineController?>(null)
    val playerReleaseSurfaceRetention = PlayerReleaseSurfaceRetention()
    var playerControllerSourceUrl by mutableStateOf<String?>(null)
    var errorMessage by mutableStateOf<String?>(null)

    /** Z: the error screen's own state. See `PlayerProblem.kt`. */
    var problemIsTentative = false

    /** Bumped by "Try again", so a source that is still dead is given up on again instead of loading for good. */
    var startupRetries by mutableStateOf(0)

    /** The source that turned out to serve an add-on's clip, a fraction of the size it promised. */
    var noticeClipSourceUrl by mutableStateOf<String?>(null)
    var replacementSearchFailed by mutableStateOf(false)
    var replacementJob by mutableStateOf<kotlinx.coroutines.Job?>(null)
    val failedSourceKeys = mutableSetOf<String>()

    /** Z: a source that keeps stopping. See `PlayerStallSwitch.kt`. */
    var stallNotice by mutableStateOf<StallNotice?>(null)
    var stallSwap by mutableStateOf<StallSwap?>(null)
    var stallSnoozedUntilMs = 0L

    /** Playback is waiting for the connection to come back; see `PlayerConnectionHold.kt`. */
    var connectionLost by mutableStateOf(false)

    /** With [connectionLost]: only this source's server is out of reach, not the internet. */
    var sourceOutOfReach by mutableStateOf(false)
    var sourceHeldAtMs = 0L
    var connectionCheckJob: Job? = null
    val streamEndGuard = PrematureEndOfStreamGuard()

    /**
     * The last position this source really played at.
     *
     * Not the snapshot's: libmpv reports zero once a file has failed, which is exactly when the
     * position is needed.
     */
    var lastPlayedPositionMs = 0L

    /** Where the next source for this episode starts, when the one before it died. Used once. */
    var fallbackResume: Pair<String, Long>? = null

    /**
     * The video whose source the app is replacing on its own (a renewed link, the next source, Undo), so that
     * the new one does not start under a viewer who had paused. Spent by [resetIdentityStateIfNeeded].
     */
    var sourceReplacedForVideoId: String? = null
    var isScrubbingTimeline by mutableStateOf(false)
    var scrubbingPositionMs by mutableStateOf<Long?>(null)
    var pausedOverlayVisible by mutableStateOf(false)
    var gestureFeedback by mutableStateOf<GestureFeedbackState?>(null)
    var liveGestureFeedback by mutableStateOf<GestureFeedbackState?>(null)
    var renderedGestureFeedback by mutableStateOf<GestureFeedbackState?>(null)
    var lockedOverlayVisible by mutableStateOf(false)
    var gestureMessageJob by mutableStateOf<Job?>(null)
    var accumulatedSeekResetJob by mutableStateOf<Job?>(null)
    var seekProgressSyncJob by mutableStateOf<Job?>(null)
    var accumulatedSeekState by mutableStateOf<PlayerAccumulatedSeekState?>(null)
    var initialLoadCompleted by mutableStateOf(false)

    /**
     * A frame has actually been decoded - the stronger sibling of [initialLoadCompleted].
     *
     * ⚠ **Deliberately a second flag rather than a redefinition.** [initialLoadCompleted] means
     * "the engine has opened the media" and the seek, subtitle and startup-watchdog paths all
     * depend on that weaker meaning; tightening it in place would silently move all of them. Only
     * the loading surface reads this one, because it is the only thing that must not give way
     * until there is a picture behind it. See `PlaybackHandover.hasFirstFrame`.
     *
     * Cleared alongside [initialLoadCompleted] on every source change, so a failover puts the
     * surface back up.
     */
    var firstFrameReached by mutableStateOf(false)
    var speedBoostRestoreSpeed by mutableStateOf<Float?>(null)
    var isHoldToSpeedGestureActive by mutableStateOf(false)
    var initialSeekApplied by mutableStateOf(
        initialPositionMs <= 0L && ((initialProgressFraction ?: 0f) <= 0f),
    )
    var lastProgressPersistEpochMs by mutableStateOf(0L)
    var previousIsPlaying by mutableStateOf(false)
    var hasRequestedScrobbleStartForCurrentItem by mutableStateOf(false)
    /** A start was sent for this item while the playback was already past the completion bar. */
    var hasSentStartAboveCompletionBarForCurrentItem by mutableStateOf(false)
    var scrobbleStartRequestGeneration by mutableStateOf(0L)
    var pendingSeekScrobbleRestart by mutableStateOf(false)
    var hasSentCompletionScrobbleForCurrentItem by mutableStateOf(false)
    /** A playback session was opened for this item, even if a pause has since closed it. */
    var hasOpenedScrobbleSessionForCurrentItem by mutableStateOf(false)
    var scrobblePlaybackId by mutableStateOf(0L)
    var scrobbleStartProgressPercent by mutableStateOf<Double?>(null)
    var currentTrackingMedia by mutableStateOf<TrackingMediaReference?>(null)
    var activeAddonPlayerEventTarget: AddonPlayerEventTarget? = null
    var lastAddonPlayerAction: AddonPlayerAction? = null

    var showSourcesPanel by mutableStateOf(false)
    var showEpisodesPanel by mutableStateOf(false)
    var showChaptersPanel by mutableStateOf(false)
    /** The file's chapters, sorted; empty when it has fewer than two. */
    var chapters by mutableStateOf<List<PlayerChapter>>(emptyList())
    /** The source whose chapters [chapters] holds, so a rebuffer does not read them again. */
    var chaptersLoadedForSourceUrl: String? = null
    var showSubmitIntroModal by mutableStateOf(false)
    var showSwitchEngineConfirm by mutableStateOf(false)
    var submitIntroSegmentType by mutableStateOf("intro")
    var submitIntroStartTimeStr by mutableStateOf("00:00")
    var submitIntroEndTimeStr by mutableStateOf("00:00")
    var submitIntroStartTimeSec by mutableStateOf<Double?>(0.0)
    var submitIntroEndTimeSec by mutableStateOf<Double?>(0.0)
    var isSubmitIntroSubmitting by mutableStateOf(false)
    var submitIntroStatusMessage by mutableStateOf<String?>(null)
    var playerControlsPendingP2pSwitch by mutableStateOf<PendingPlayerP2pSwitch?>(null)
    var playerControlsCloseModalsToken by mutableStateOf(0L)
    var playerControlsSubmitIntroSuccessToken by mutableStateOf(0L)
    var playerNotificationMessage by mutableStateOf("")
    var playerNotificationToken by mutableStateOf(0L)
    var episodeStreamsPanelState by mutableStateOf(EpisodeStreamsPanelState())
    var episodeQualitySheetEpisode by mutableStateOf<MetaVideo?>(null)
    var playerMetaVideos by mutableStateOf<List<MetaVideo>>(emptyList())
    var playerMeta by mutableStateOf<MetaDetails?>(null)
    var skipIntervals by mutableStateOf<List<SkipInterval>>(emptyList())
    /**
     * The credits marker of the current item, resolved even when the skip buttons are turned off.
     *
     * It answers a second question, where a playback really ends, so that the tracker does not have to
     * rely on a percentage alone. The repository caches what it finds, so with skipping on this is the
     * same answer the skip button asked for, not another request.
     */
    var contentEndIntervals by mutableStateOf<List<SkipInterval>>(emptyList())
    var chapterSkipIntervals: List<SkipInterval> = emptyList()
    var apiSkipIntervals: List<SkipInterval> = emptyList()
    var skipDetectionChapters: List<PlayerChapter> = emptyList()
    var skipChaptersComputedForDuration: Long = 0L
    var lastManualSkipSeekPositions by mutableStateOf<Pair<Long, Long>?>(null)
    var activeSkipInterval by mutableStateOf<SkipInterval?>(null)
    var skipIntervalDismissed by mutableStateOf(false)
    val autoSkippedIntervalKeys = mutableSetOf<String>()
    var parentalWarnings by mutableStateOf<List<ParentalWarning>>(emptyList())
    var showParentalGuide by mutableStateOf(false)
    var parentalGuideHasShown by mutableStateOf(false)
    var playbackStartedForParentalGuide by mutableStateOf(false)
    var nextEpisodeInfo by mutableStateOf<NextEpisodeInfo?>(null)
    var showNextEpisodeCard by mutableStateOf(false)
    var nextEpisodeTransition by mutableStateOf(PlayerNextEpisodeTransition.Idle)
    var nextEpisodeDismissedForVideoId by mutableStateOf<String?>(null)
    var nextEpisodeAutoPlayJob by mutableStateOf<Job?>(null)

    /**
     * The ranked sources behind the one the next episode is playing, best first.
     *
     * The stream route's failure chain lives in `StreamsRepository` and is armed through
     * `PlayerLaunch.autoPickedWithFailureChain`. Neither reaches an auto-played next episode:
     * that path calls `switchToEpisodeStream` and swaps source inside the running player,
     * without a relaunch. So the chain for it is held here, beside the other `active*` state
     * it belongs to, and consumed by the fatal-error handler.
     *
     * Deliberately **not** routed through `StreamsRepository.seedAutoPlayCandidates`: that
     * store is owned by `StreamRoute`, which is not on the back stack in this flow, and two
     * owners on one chain is how a retry ends up relaunching the wrong video.
     *
     * Cleared whenever a new selection starts and whenever it is spent.
     */
    var episodeSourceChain by mutableStateOf<EpisodeSourceChain?>(null)
    val nextEpisodeFallbacks: List<StreamItem>
        get() = episodeSourceChain?.candidatesFor(activeVideoId).orEmpty()
    var nextEpisodeAutoPlayAutomatic by mutableStateOf(false)
    var nextEpisodePreloadJob by mutableStateOf<Job?>(null)
    var nextEpisodePreloadTriggered by mutableStateOf(false)
    var consecutiveAutoPlayCount by mutableStateOf(0)
    var stillWatchingCountdown by mutableStateOf<Int?>(null)
    var stillWatchingJob by mutableStateOf<Job?>(null)
    var stillWatchingPlaybackPaused by mutableStateOf(false)
    var pendingP2pSwitch by mutableStateOf<PendingPlayerP2pSwitch?>(null)
    var credentialRefreshJob by mutableStateOf<Job?>(null)
    var credentialRefreshAttemptedSourceUrl by mutableStateOf<String?>(null)
    /** Every connected tracker has said it is ready; until then nothing plays (see RenderPlayerRuntimeUi). */
    var trackersPrepared by mutableStateOf(false)
    /** Automatic Usenet fallback of the release playing now, from the stream screen or a source switch. */
    var usenetFallbackSession: UsenetFallbackSession? = null
    var usenetFallbackJob: Job? = null

    /**
     * The next `activeSourceUrl` change is a re-mint of the source already playing, not a new one.
     *
     * **What this fixes: the player appearing to load twice.** `LaunchedEffect(activeSourceUrl)`
     * resets `initialLoadCompleted` to false on every URL change, which is what puts the opening
     * overlay back up - correct for a *different* source, wrong for the same file behind a fresh
     * signature. `hasLikelyExpiringPlaybackCredentials` matches nearly every debrid URL, so any
     * transient error during startup spends the one permitted refresh and the user watches the
     * load complete, restart, and complete again before playback begins.
     *
     * Consumed and cleared by that effect, so it can only ever excuse the one change it was set
     * for. It is deliberately not a URL comparison: a re-mint returns a freshly signed URL every
     * time, which is the same reason `credentialRefreshDecision` stopped comparing them.
     */
    var isCredentialRefreshHandoff by mutableStateOf(false)

    /**
     * Re-mints spent on the item being watched.
     *
     * Scoped to the item rather than to the source URL, because a re-mint *is* a new source
     * URL - budgeting per URL gave every retry a fresh budget and the refresh could never run
     * out. See `credentialRefreshDecision`.
     */
    var credentialRefreshesUsed by mutableStateOf(0)
    val linkRenewalBudget = LinkRenewalBudget()

    /** The length of the file being reopened on a renewed link, so the time bar does not read "ended" until it is reported again. */
    var reopenedDurationMs by mutableStateOf(0L)

    val tv = com.nuvio.app.features.tv.TvPlayerState() // Z
    var showAudioModal by mutableStateOf(false)
    var showSubtitleModal by mutableStateOf(false)
    var showVideoSettingsModal by mutableStateOf(false)
    var showStreamInfo by mutableStateOf(false)
    var showPartyPanel by mutableStateOf(false)
    var showPartyChat by mutableStateOf(false)
    val isPanelOpen: Boolean
        get() = showAudioModal || showSubtitleModal || showVideoSettingsModal || showStreamInfo ||
            showPartyPanel || showSourcesPanel || showEpisodesPanel || showSubmitIntroModal
    var partyBehind by mutableStateOf(false)
    var partyBehindMs by mutableStateOf<Long?>(null)
    var partyRateNudge: Float? = null
    var partyPreviousKey: String? = null
    var partyAppInBackground = false
    var playbackSnapshotMark: TimeMark? = null
    var pendingSeekTarget: Pair<Long, TimeMark>? = null
    var streamMediaInfo by mutableStateOf(PlayerMediaInfo())
    var playbackEngineOverride by mutableStateOf<AndroidPlaybackEngine?>(null)
    var engineFailoverTriggered by mutableStateOf(false)
    var engineFailoverDisarmed by mutableStateOf(false)
    var engineFailoverSourceIdentity: String? = null
    var pendingEngineSwitchTrackPreference by mutableStateOf<PendingEngineSwitchTrackPreference?>(null)
    var audioTracks by mutableStateOf<List<AudioTrack>>(emptyList())
    var serverAudioTracks by mutableStateOf<List<AudioTrack>>(emptyList())
    var serverSubtitleTracks by mutableStateOf<List<SubtitleTrack>>(emptyList())
    var serverTrackSwitchJob by mutableStateOf<Job?>(null)
    var serverAudioPreferenceKey: String? = null
    var subtitleTracks by mutableStateOf<List<SubtitleTrack>>(emptyList())
    var selectedAudioIndex by mutableStateOf(-1)
    var selectedSubtitleIndex by mutableStateOf(-1)
    var selectedAddonSubtitleId by mutableStateOf<String?>(null)
    var useCustomSubtitles by mutableStateOf(false)
    var preferredAudioSelectionApplied by mutableStateOf(false)
    var appliedAudioPreferences: AppliedAudioPreferences? = null
    var preferredSubtitleSelectionApplied by mutableStateOf(false)
    var activeSubtitleTab by mutableStateOf(SubtitleTab.BuiltIn)
    var isUserExplicitAudioSelection by mutableStateOf(false)
    var isUserExplicitSubtitleSelection by mutableStateOf(false)

    /**
     * The source now playing was picked by Streamlined/Instant rather than by the user.
     *
     * Starts from the route's answer and only ever turns false - when the user picks a source from
     * the in-player list. "Prefer built-in subtitles" reads it: a hand-picked source keeps exactly
     * the subtitle behaviour it always had.
     */
    var activeSourceAutoPicked by mutableStateOf(args.automaticSourceSelection)

    /** The source whose embedded-subtitle verification has already been logged, so it logs once. */
    var embeddedSubtitleVerificationLoggedFor by mutableStateOf<String?>(null)

    /**
     * What the loading band and the stall watchdog describe: the source playing *now*. `args` holds the
     * launch's, which used to be read directly, so a next episode or a switched source showed (and
     * watched for) the first source's quality, size and attempt.
     */
    var activeSourceFacts by mutableStateOf(args.sourceFacts)
    var activePlaybackAttempt by mutableStateOf(args.playbackAttempt)

    /** The last `subtitle_pick` line written, so the picker's view is logged only when it changes. */
    var subtitlePickLoggedLine: String? = null
    var hasScannedTextTracksOnce by mutableStateOf(false)
    var autoFetchedAddonSubtitlesForKey by mutableStateOf<String?>(null)
    var trackPreferenceRestoreApplied by mutableStateOf(false)
    var subtitleDelayMs by mutableStateOf(0)
    var audioDelayMs by mutableStateOf(0)
    /** Output the audio delay is remembered for; null while that setting is off. */
    var audioOutputKey: String? = null
    var audioAmplificationDb by mutableStateOf(0)
    var centerMixLevelDb by mutableStateOf(0)
    var centerMixAvailable by mutableStateOf(false)
    var subtitleAutoSyncState by mutableStateOf(SubtitleAutoSyncUiState())
    var subtitleSyncPanel by mutableStateOf<SubtitleSyncPanelState?>(null)
    val autoSyncOverrides = mutableMapOf<String, AutoSyncOverride>()
    var subtitleBeforeToggleOff: SubtitleBeforeToggleOff? = null

    /**
     * The party generation whose start gate has already been released, or null while it still holds.
     *
     * Keyed by party and content generation rather than kept as a bare flag, so a next-episode
     * transition - which returns the party to a readiness lobby - closes the gate again instead of
     * inheriting the previous episode's start.
     */
    var partyStartReleasedKey by mutableStateOf<String?>(null)

    /**
     * The generation whose start barrier has captured this player's playback intent, and that intent.
     *
     * Captured once, the first time the barrier is evaluated for a generation - before the gate itself
     * pauses the player - and changed afterwards only by the user's own play or pause. See
     * `partyStartReleaseResumes`: nothing read later can tell a paused-by-the-barrier host from a host
     * who had paused.
     */
    var partyStartIntentKey: String? = null
    var partyStartIntentPlaying: Boolean? = null

    /**
     * The party source generation this player has already acted on, adopted or already playing.
     *
     * Deliberately not cleared by a failed adoption. A source the party moved to and this client
     * cannot realize stays failed for that generation: retrying it against a catalogue that has
     * already answered is a loop, and the party is told `choosing_fallback` instead. The next real
     * source change advances the generation and arms this again.
     */
    var partyHandledSourceGeneration by mutableStateOf<Int?>(null)

    /** True while this player is realizing the party's new source with the old one still playing. */
    var partySourceHandoffInFlight by mutableStateOf(false)

    /**
     * The party source generation this player has already published a source change for.
     *
     * A pick is one deliberate transition. Without this latch a recomposition, a retry, or a debrid
     * re-resolution of the same pick would advance the generation again, and every other member
     * would tear down a realization they had just finished building.
     */
    var partyPublishedSourceGeneration by mutableStateOf<Int?>(null)

    /**
     * The party content generation this player has already acted on.
     *
     * The content sibling of [partyHandledSourceGeneration], and separate from it on purpose:
     * `party_change_content_v2` advances *both* counters, so a client tracking one for both would
     * either re-adopt a source it already has or miss an episode change that happened to reuse a
     * descriptor. Not cleared by a failed adoption, for the same reason that one is not.
     */
    var partyHandledContentGeneration by mutableStateOf<Int?>(null)

    /** True while this player is realizing the party's new episode with the old one still playing. */
    var partyContentHandoffInFlight by mutableStateOf(false)

    /**
     * The party content generation this host has already published an episode change for.
     *
     * Every way of changing episode - Next episode, autoplay-next, the episode picker - converges
     * on one apply, so this is what keeps one advance to one publish across all three.
     */
    var partyPublishedContentGeneration by mutableStateOf<Int?>(null)

    /** The episode this player went to while it knew of no party. See `owesPartyItsEpisode`. */
    var partyUnannouncedEpisode by mutableStateOf<MetaVideo?>(null)

    /** The party generation whose shared position has already replaced this profile's resume point. */
    var partyStartPositionAppliedKey by mutableStateOf<String?>(null)

    /**
     * The party instant of the most recent barrier this client executed, zero when there has been
     * none.
     *
     * It answers two questions, and it is one field because they are one fact. While the instant is
     * still ahead, this player is parked for it and the drift correction stands off - a barrier is
     * already putting it exactly where it is meant to be. Once the instant has passed, it is the
     * line before which a timeline is about the past: the host's next tick is up to half a second
     * behind its own command, and obeying one captured before the barrier would undo it.
     */
    var partyBarrierAtMs by mutableStateOf(0L)

    /**
     * Whether the party is deliberately parking this player: waiting out a barrier, or waiting for a
     * corrective seek to land.
     *
     * Distinct from both "paused" and "starved", and it has to be, because two different things read
     * it. Desktop drives the engine off `shouldPlay` through a `LaunchedEffect`, so flipping that to
     * `true` at the top of a barrier started playback the moment the state changed rather than at the
     * instant the barrier named. And a client parked on purpose must not tell the party it is
     * buffering, because the host's stall guard would then hold the party for a client that is doing
     * exactly what it was told.
     */
    var partyHoldingForBarrier by mutableStateOf(false)

    /**
     * Whether Watch Together is deliberately keeping this player still, and why.
     *
     * Published by `BindWatchPartyEffect` and read by the startup watchdog, which must not count
     * held time towards a stall deadline. Physically reproduced: a guest held at the readiness gate
     * and then paused by the host before its first frame settled was abandoned twelve seconds
     * later, failed over and popped back to the source list, out of a party that was working.
     */
    var partyStartupHold by mutableStateOf(PartyStartupHold.none)

    /** Z: what the player says about subtitle sync, and the start it may be holding (`PlayerSubtitleSyncNotice.kt`). */
    var subtitleSyncNotice by mutableStateOf<com.nuvio.app.features.autosync.SubtitleSyncNotice?>(null)
    var subtitleHoldStartedFor by mutableStateOf<String?>(null)
    var subtitleHoldOverFor by mutableStateOf<String?>(null)
    /** Whose first picture [firstFrameReached] is about: it still says yes while the next episode is being opened. */
    var subtitleHoldFirstFrameFor by mutableStateOf<String?>(null)
    /** What the loading screen counts down; null while there is nothing to say yet. */
    var subtitleHoldSecondsLeft by mutableStateOf<Int?>(null)

    /** The seek this client has issued and is waiting to see land, or null. Expires on its own. */
    var partyPendingSeek: PendingPartySeek? = null

    /**
     * The speed the party is nominally playing at, while Watch Together is running the engine at a
     * slightly different one to close a drift gap; null the rest of the time.
     *
     * The engine's own rate is the wrong answer to "what speed is this" during a correction: it read
     * `1.0035x` on the S25's speed control on 2026-09-18, and - worse than the label - every party
     * command a guest sent while one was running carried that rate as the party's new speed.
     */
    var partyNominalSpeedDuringCorrection by mutableStateOf<Float?>(null)

    /**
     * The playback speed as the person watching chose it: what the controls show, what a speed
     * gesture steps from, and what this client tells anybody else. Never a transient correction.
     */
    val nominalPlaybackSpeed: Float
        get() = partyNominalSpeedDuringCorrection ?: playbackSnapshot.playbackSpeed

    /** How often this host has held the party for a stalled guest, per content generation. */
    var partyStallHoldBudget: StallHoldBudget = StallHoldBudget()

    /**
     * Whether the party is somewhere this client's own file does not reach.
     *
     * Its source is resolved independently of everyone else's, so it can genuinely be a shorter cut -
     * or a stream whose duration has not settled yet. Held as state because the answer is a banner:
     * a player parked while the rest of the party watches on is otherwise indistinguishable from a
     * player that has broken.
     */
    var partyPositionUnreachable by mutableStateOf(false)

    /** The last status this client told the party about itself, so only changes are published. */
    var partyReportedPeerStatus: WatchPartyStatus? = null

    /**
     * The last buffer-occupancy fact published beside [partyReportedPeerStatus].
     *
     * Held separately because it transitions while the status does not: a guest the host is holding
     * reports `paused` empty and `paused` full, and only the second ends the hold.
     */
    var partyReportedPeerStarved: Boolean = false

    /**
     * Where Watch Together has last commanded this player's playhead, or null when it has not.
     *
     * ⚠ **The startup watchdog measures progress from a baseline, and a party seek moves the
     * playhead without the source having fetched anything.** Left unsaid, the jump reads as
     * progress: the S25 run of 2026-09-19 had a guest aligned from 4339 ms to 12012 ms by the
     * host, which flipped its watchdog onto the shorter post-progress stall deadline and then
     * abandoned the party's only candidate. Published here so the sampler can rebase - see
     * `PlaybackStartupWatchdog.observe`.
     */
    var partyAlignedBaselineMs by mutableStateOf<Long?>(null)

    /**
     * The stalled guests this host paused the party for, empty when it did not.
     *
     * Non-empty *is* the retained playing intent, and that is the whole point of it. A stall hold
     * stops the engine without the party ever having decided to stop watching, so the intent has to
     * outlive the pause somewhere or the party needs a person to press play again to get out of a
     * state nobody chose. Held here so the resume is owned by the same rule that took the pause:
     * without it, a host that paused for a stalled guest and then had them recover would either
     * never start again or would start again over a pause the *user* had taken in the meantime.
     *
     * Cleared by any user transport command, which is how the intent is revoked: a person who
     * pauses during a hold has decided the party is stopped, and the guard must not undo that.
     */
    var partyAutoPausedForGuests: List<String> = emptyList()

    /**
     * The last accepted `pause` still in force, when somebody else issued it.
     *
     * Pause is a condition, not an event: a 900ms toast left a party that stayed paused with nothing
     * on screen saying why. The status pill's "Paused by" row reads this; a `play` clears it.
     */
    var partyLastPauseActor by mutableStateOf<PartyPauseAttribution?>(null)

    /** The generation the host pressed "Don't wait" in; the stall guard comes back on for the next one. */
    var partyDontWaitGenerationKey: String? = null

    /**
     * The last timeline verdict this player logged about its own source.
     *
     * The readiness effect re-runs on every duration and descriptor change, and the verdict is the
     * same one almost every time; a line each would bury the transition that matters - the one where
     * a chain step lands on a release the party is not on.
     */
    var partyReportedTimelineDecision by mutableStateOf<PartySourceTimelineDecision?>(null)

    /**
     * Whether this player is on the party's own release or on a compatible alternate.
     *
     * The same verdict that goes to the party as `source_match`, kept locally because the status
     * line has to say "Using a compatible source" about it and nothing else on this client knows.
     */
    var partyLocalSourceMatch by mutableStateOf<PartySourceMatch?>(null)

    /**
     * The seek this host has issued and not yet resumed the party from.
     *
     * The readiness barrier for deliberate buffering: a seek empties everybody's buffer by
     * construction, so the party parks on the target and the resume waits for positive readiness
     * instead of running on a lead and being pulled back by the stall guard afterwards. Compose
     * state because the effect that does the waiting is keyed on it.
     */
    var partyPendingResume by mutableStateOf<PartyPendingResume?>(null)

    /**
     * Who that resume is still waiting on, for the status pill and the tick the guests read.
     *
     * Kept beside [partyAutoPausedForGuests] rather than inside it: this is a wait the party chose
     * and the stall guard must not read it as a stall it took.
     */
    var partyAwaitingResumeReadiness by mutableStateOf<List<String>>(emptyList())

    /**
     * This client's own presence, and the facts it was decided from. See `PartyPresence.kt`.
     *
     * Held on the runtime rather than inside a `remember` in the effect because the return path
     * needs the presence that was in force when the app went away, and a value scoped to one
     * composition is exactly the thing a backgrounded Android process is least able to promise.
     */
    var partyPresence by mutableStateOf(PartyPresenceState())

    /**
     * How many lifecycle observations have been folded in, so a late one cannot overwrite a newer.
     *
     * Monotonic for the life of the player. See [PartyLifecycleFacts.seq]: Android delivers the
     * callbacks around picture-in-picture in an order that is not guaranteed, and a posted `ON_STOP`
     * landing after the foreground it was overtaken by would otherwise put an active viewer Away.
     */
    var partyLifecycleSeq: Long = 0L

    /**
     * The party generation this client was following when it went away, null when it is not away.
     *
     * The whole of the source-preservation rule lives on this comparison: unchanged on return means
     * the open stream is still the party's stream and nothing may be re-resolved. See
     * [partyReturnAction].
     */
    var partyAwayAtGenerationKey: String? = null

    /**
     * The play intent the party had for this client at the moment it went away.
     *
     * Away pauses the engine, so by the time the member comes back every local signal says "paused"
     * and only this still knows whether the party was running. The same argument
     * [partyStartReleaseResumes] makes about the start barrier, for the same reason.
     */
    var partyAwayIntentPlaying: Boolean = false

    /**
     * Whether this client is catching up after being away, and must not play at its stale position.
     *
     * Read by the peer publisher as well as by the transport: a member seeking minutes forward is
     * doing what the party asked, exactly like a barrier park, so it must not be reported to the
     * host as a stall.
     */
    var partyAwayReturning by mutableStateOf(false)

    /** The away members this host paused the party for, empty when it did not. */
    var partyAutoPausedForAway by mutableStateOf<List<String>>(emptyList())

    var lastSyncedSettingsResizeMode: PlayerResizeMode? = null
    var lastResetPlaybackIdentity: PlaybackKey? = null
    var lastResetSourcePlaybackIdentity: PlaybackKey? = null
    var lastAddonSubtitleSourceIdentity: PlaybackKey? = null
    var lastResetVideoIdentity: String? = null
}
