package com.nuvio.app.features.player

import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Modifier
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.streams.StreamsUiState
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayerScreenRuntimeStateTest {

    @Test fun aGuestNeverSeedsMpvWithAHostPositionBeyondItsOwnFile() {
        val party = resumeParty()
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs().copy(
            initialPositionMs = 99_000_000L, initialProgressFraction = 0.99f,
        ))
        runtime.applyWatchPartyStartPosition(party, viewerProfileId = "guest")
        // Host is 40 min in; this guest's source turns out to be only 30 min. The native
        // load command runs before that duration is available, bypassing the sync seek guard.
        assertEquals(0L, runtime.activeInitialPositionMs)
        assertNull(runtime.activeInitialProgressFraction)
        assertFalse(runtime.shouldPlay, "wait for the first duration-checked party alignment")
        assertTrue(runtime.initialSeekApplied, "the generic bookmark effect must not seek afterwards")
        assertNull(partyNativeStartPosition(runtime.activeInitialPositionMs, guestOwnsPosition = true))
        runtime.updatePlaybackSnapshot(PlayerPlaybackSnapshot(isLoading = false, durationMs = 1_800_000L))
        runtime.applyWatchPartyStartPosition(party, viewerProfileId = "guest")
        assertEquals(0L, runtime.activeInitialPositionMs, "a later duration cannot restore the unsafe native seed")
    }

    @Test fun guestSourceHandoffsAlsoLeaveTheNativeStartToTheSynchronizer() {
        assertNull(partyNativeStartPosition(2_400_000L, guestOwnsPosition = true))
        assertEquals(2_400_000L, partyNativeStartPosition(2_400_000L, guestOwnsPosition = false))
        val party = resumeParty()
        assertTrue(partyGuestOwnsPosition(party, "guest", "tt1234567", "tt1234567"))
        assertFalse(partyGuestOwnsPosition(party, "host", "tt1234567", "tt1234567"))
        assertFalse(partyGuestOwnsPosition(party, "guest", "another-title", "another-title"))
        assertFalse(partyGuestOwnsPosition(party.copy(status = com.nuvio.app.features.watchparty.WatchPartyStatus.ended), "guest", "tt1234567", "tt1234567"))
        assertFalse(partyGuestOwnsPosition(party, null, "tt1234567", "tt1234567"))
    }

    @Test fun theHostStillStartsAtItsRecordedPartyPosition() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs().copy(initialPositionMs = 123L))
        runtime.applyWatchPartyStartPosition(resumeParty(), viewerProfileId = "host")
        assertEquals(2_400_000L, runtime.activeInitialPositionMs)
        assertFalse(runtime.initialSeekApplied)
    }

    private fun resumeParty() = com.nuvio.app.features.watchparty.WatchPartyState(
        id = "party", hostProfileId = "host", status = com.nuvio.app.features.watchparty.WatchPartyStatus.playing,
        controlMode = com.nuvio.app.features.watchparty.WatchPartyControlMode.host_only,
        contentGeneration = 1,
        content = com.nuvio.app.features.watchparty.PartyContent("tt1234567", "movie", "tt1234567", "Title"),
        positionMs = 2_400_000L, durationMs = 3_000_000L,
        playbackSpeed = 1f, sequence = 1, stateUpdatedAt = "2026-10-29T00:00:00Z",
    )

    @Test fun anInPlaceGuestChoiceCompletesRealizationAndRetainsTheCurrentEpisodeInsteadOfTheOldLaunch() {
        val descriptor = com.nuvio.app.features.watchparty.PartySourceDescriptorV2(
            originKind = com.nuvio.app.features.watchparty.PartySourceOriginKind.addon,
            originId = "org.example", releaseFingerprint = com.nuvio.app.features.watchparty.partyReleaseFingerprint("host-release"),
        )
        val local = descriptor.copy(releaseFingerprint = com.nuvio.app.features.watchparty.partyReleaseFingerprint("guest-release"))
        val party = com.nuvio.app.features.watchparty.WatchPartyState(
            id = "party", hostProfileId = "host", status = com.nuvio.app.features.watchparty.WatchPartyStatus.playing,
            controlMode = com.nuvio.app.features.watchparty.WatchPartyControlMode.host_only,
            contentGeneration = 2, sourceGeneration = 3,
            content = com.nuvio.app.features.watchparty.PartyContent("tt1234567", "series", "tt1234567:1:9", "Title", season = 1, episode = 9),
            sourceFingerprint = descriptor, positionMs = 40_000L, durationMs = 3_000_000L,
            playbackSpeed = 1f, sequence = 1, stateUpdatedAt = "2026-10-28T00:00:00Z",
        )
        val key = com.nuvio.app.features.watchparty.partyLocalSourceChoiceForLaunch(
            party, "tt1234567", party.content.videoId, local, userSelectedSource = true,
        )!!
        val realizer = com.nuvio.app.features.watchparty.PartySourceRealizer
        try {
            realizer.updateAuthority(key.key)
            realizer.fallbackRequired(key.key)
            val launchId = PlayerLaunchStore.put(testPlayerLaunch())
            val runtime = PlayerScreenRuntime(testPlayerScreenArgs().copy(launchId = launchId)).apply {
                activeVideoId = party.content.videoId
                activeSeasonNumber = 1
                activeEpisodeNumber = 9
                activeSourceUrl = "https://example.com/guest-episode-9.mp4"
                activePartySourceDescriptor = local
                partyLocalSourceChoice = key
            }
            runtime.retainCurrentPartySource(party)
            val retained = kotlin.test.assertNotNull(realizer.reusable(key.key))
            assertEquals(party.content.videoId, retained.videoId)
            assertEquals(9, retained.episodeNumber)
            assertEquals(runtime.activeSourceUrl, retained.sourceUrl)
            assertEquals(local, retained.partySourceDescriptor)
            assertFalse(realizer.claimAutomaticLaunch(key.key), "returning to the lobby must not reopen the player automatically")
        } finally {
            realizer.clear()
            PlayerLaunchStore.clear()
        }
    }

    @Test
    fun manualSourceEndedDuringOpeningCannotStartAutomaticNextEpisodeSelection() {
        val runtime = completedEpisodeRuntime().apply { initialLoadCompleted = false }
        assertFalse(runtime.hasCompletedCurrentEpisode())
        assertEquals("https://example.com/video.mp4", runtime.activeSourceUrl)
        assertNull(runtime.args.onFatalPlaybackError)
    }

    @Test
    fun failedManualSourceKeepsTheSourceAndItsActionableError() {
        val runtime = completedEpisodeRuntime()
        runtime.failPlaybackFatally("Unable to open this source. Choose another source or retry.")
        assertFalse(runtime.hasCompletedCurrentEpisode())
        assertEquals("https://example.com/video.mp4", runtime.activeSourceUrl)
        assertEquals("Unable to open this source. Choose another source or retry.", runtime.errorMessage)
        assertTrue(runtime.controlsVisible)
    }

    @Test
    fun zeroDurationEofCannotStartAnUnrelatedAutomaticPicker() {
        val runtime = completedEpisodeRuntime().apply {
            playbackSnapshot = playbackSnapshot.copy(durationMs = 0)
        }
        assertFalse(runtime.hasCompletedCurrentEpisode())
    }

    @Test
    fun oldSourceEofCannotAdvanceAReopenedTitle() {
        val runtime = completedEpisodeRuntime().apply { activeSourceUrl = "https://example.com/retry.mp4" }
        assertFalse(runtime.hasCompletedCurrentEpisode())
    }

    @Test
    fun endedSnapshotMustFinishLoadingAndResumeBeforeAdvancing() {
        val runtime = completedEpisodeRuntime().apply { initialSeekApplied = false }
        assertFalse(runtime.hasCompletedCurrentEpisode())
        runtime.initialSeekApplied = true
        runtime.playbackSnapshot = runtime.playbackSnapshot.copy(isLoading = true)
        assertFalse(runtime.hasCompletedCurrentEpisode())
    }

    @Test
    fun genuineCompletedEpisodeStillAdvancesInEveryPlaybackMode() {
        for (mode in com.nuvio.app.features.playback.PlaybackMode.entries) {
            val runtime = completedEpisodeRuntime().apply {
                playerSettingsUiState = playerSettingsUiState.copy(playbackMode = mode)
            }
            assertTrue(runtime.hasCompletedCurrentEpisode(), "mode=$mode")
        }
    }

    private fun completedEpisodeRuntime() = PlayerScreenRuntime(testPlayerScreenArgs()).apply {
        initialSeekApplied = true
        initialLoadCompleted = true
        updatePlaybackSnapshot(PlayerPlaybackSnapshot(isLoading = false, isEnded = true,
            positionMs = 1_200_000L, durationMs = 1_200_000L))
    }

    @AfterTest
    fun tearDown() {
        WatchProgressRepository.clearLocalState()
    }

    @Test
    fun controlsStartHidden() {
        assertFalse(PlayerScreenRuntime(testPlayerScreenArgs()).controlsVisible)
    }

    @Test
    fun subtitleAppearanceUpdatesWithoutAPlaybackSnapshot() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        val visibleStyle = derivedStateOf { runtime.subtitleStyle }
        assertEquals(SubtitleAppearance(), visibleStyle.value.appearance)
        val style = runtime.subtitleStyle.copy(appearance = SubtitleAppearance(fontId = "serif", shadowEnabled = true))
        runtime.playerSettingsUiState = runtime.playerSettingsUiState.copy(subtitleStyle = style)
        assertEquals(style, visibleStyle.value)
    }

    @Test
    fun endedSnapshotRetainsDurationOnlyForTheSamePlayback() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        runtime.updatePlaybackSnapshot(PlayerPlaybackSnapshot(durationMs = 30_000L))
        runtime.updatePlaybackSnapshot(PlayerPlaybackSnapshot(isLoading = false, isEnded = true))
        assertEquals(30_000L, runtime.playbackSnapshot.durationMs)
        assertFalse(runtime.isAtNextEpisodeThreshold())

        runtime.activeSourceUrl = "https://example.com/another.mp4"
        runtime.updatePlaybackSnapshot(PlayerPlaybackSnapshot())
        assertEquals(0L, runtime.playbackSnapshot.durationMs)

        runtime.updatePlaybackSnapshot(PlayerPlaybackSnapshot(durationMs = 121_000L))
        runtime.updatePlaybackSnapshot(PlayerPlaybackSnapshot(isLoading = false, isEnded = true))
        assertTrue(runtime.isAtNextEpisodeThreshold())
    }

    @Test
    fun shortErrorClipsDoNotStartOrCompleteScrobbling() = runTest {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs()).apply { scope = backgroundScope }
        runtime.updatePlaybackSnapshot(PlayerPlaybackSnapshot(
            isLoading = false, isPlaying = true, positionMs = 29_000L, durationMs = 30_000L,
        ))
        runtime.emitTrackingScrobbleStart()
        assertFalse(runtime.hasRequestedScrobbleStartForCurrentItem)
        runtime.emitStopScrobbleForCurrentProgress()
        assertFalse(runtime.hasSentCompletionScrobbleForCurrentItem)

        runtime.hasRequestedScrobbleStartForCurrentItem = true
        runtime.scrobbleStartRequestGeneration = 1L
        runtime.emitTrackingScrobblePause()
        runtime.emitTrackingScrobbleStop()
        assertEquals(1L, runtime.scrobbleStartRequestGeneration)
    }

    @Test
    fun bufferedScrubKeepsReleasedPositionUntilThePlayerAcknowledgesIt() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        val buffering = PlayerPlaybackSnapshot(isLoading = true, positionMs = 30_000L, durationMs = 120_000L)
        runtime.playbackSnapshot = buffering
        runtime.isScrubbingTimeline = true
        runtime.scrubbingPositionMs = 80_000L

        runtime.finishTimelineScrub(80_000L)
        assertFalse(runtime.isScrubbingTimeline)
        assertEquals(80_000L, runtime.scrubbingPositionMs)
        runtime.updatePlaybackSnapshot(buffering)
        assertEquals(80_000L, runtime.scrubbingPositionMs)
        runtime.updatePlaybackSnapshot(buffering.copy(positionMs = 30_250L))
        assertEquals(80_000L, runtime.scrubbingPositionMs)

        runtime.updatePlaybackSnapshot(buffering.copy(positionMs = 80_000L))
        assertNull(runtime.scrubbingPositionMs)
        assertEquals(80_000L, runtime.playbackSnapshot.positionMs)
    }

    @Test
    fun backwardScrubAlsoKeepsTheTargetDuringBuffering() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        val buffering = PlayerPlaybackSnapshot(isLoading = true, positionMs = 90_000L, durationMs = 120_000L)
        runtime.playbackSnapshot = buffering

        runtime.finishTimelineScrub(20_000L)
        runtime.updatePlaybackSnapshot(buffering)
        assertEquals(20_000L, runtime.scrubbingPositionMs)

        runtime.updatePlaybackSnapshot(buffering.copy(positionMs = 20_100L))
        assertNull(runtime.scrubbingPositionMs)
    }

    @Test
    fun bufferingEndReleasesThePreviewEvenWhenThePlayerLandsOnAnotherKeyframe() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        runtime.playbackSnapshot = PlayerPlaybackSnapshot(isLoading = true, positionMs = 30_000L)
        runtime.finishTimelineScrub(80_000L)

        runtime.updatePlaybackSnapshot(PlayerPlaybackSnapshot(isLoading = false, positionMs = 78_000L))

        assertNull(runtime.scrubbingPositionMs)
        assertEquals(78_000L, runtime.playbackSnapshot.positionMs)
    }

    @Test
    fun activePlaybackKeepsItsExistingScrubReleaseBehavior() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        runtime.playbackSnapshot = PlayerPlaybackSnapshot(isLoading = false, isPlaying = true, positionMs = 30_000L)
        runtime.isScrubbingTimeline = true
        runtime.scrubbingPositionMs = 80_000L

        runtime.finishTimelineScrub(80_000L)

        assertFalse(runtime.isScrubbingTimeline)
        assertNull(runtime.scrubbingPositionMs)
        assertEquals(30_000L to 80_000L, runtime.lastManualSkipSeekPositions)
    }

    @Test
    fun oldSeekUpdatesDoNotOverrideANewerScrub() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        runtime.playbackSnapshot = PlayerPlaybackSnapshot(isLoading = true, positionMs = 30_000L)
        runtime.finishTimelineScrub(80_000L)
        runtime.isScrubbingTimeline = true
        runtime.scrubbingPositionMs = 100_000L

        runtime.updatePlaybackSnapshot(PlayerPlaybackSnapshot(isLoading = false, positionMs = 80_000L))

        assertTrue(runtime.isScrubbingTimeline)
        assertEquals(100_000L, runtime.scrubbingPositionMs)
    }

    @Test
    fun parentalGuideDoesNotRevealPlaybackControls() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        runtime.parentalWarnings = listOf(ParentalWarning(label = "Violence", severity = "Mild"))

        runtime.tryShowParentalGuide()

        assertTrue(runtime.showParentalGuide)
        assertFalse(runtime.controlsVisible)
    }

    @Test
    fun sourceFilterUpdatesInvalidateUiWithoutPlaybackUpdates() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        val selectedFilter = derivedStateOf { runtime.sourceStreamsState.selectedFilter }

        assertNull(selectedFilter.value)

        runtime.sourceStreamsState = StreamsUiState(selectedFilter = "addon-id")

        assertEquals("addon-id", selectedFilter.value)
    }

    @Test
    fun addonSubtitleUpdatesInvalidateUiWithoutPlaybackUpdates() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        val visible = derivedStateOf { runtime.addonSubtitles.map { it.id } to runtime.isLoadingAddonSubtitles }

        assertEquals(emptyList<String>() to false, visible.value)

        runtime.isLoadingAddonSubtitles = true
        runtime.addonSubtitles = listOf(AddonSubtitle(id = "ro", url = "https://example.com/ro.srt", language = "ro", display = "Romanian"))

        assertEquals(listOf("ro") to true, visible.value)
    }

    @Test
    fun episodeFilterUpdatesInvalidateUiWithoutPlaybackUpdates() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        val selectedFilter = derivedStateOf { runtime.episodeStreamsRepoState.selectedFilter }

        assertNull(selectedFilter.value)

        runtime.episodeStreamsRepoState = StreamsUiState(selectedFilter = "addon-id")

        assertEquals("addon-id", selectedFilter.value)
    }

    @Test
    fun restoredLaunchResumesFromTheCurrentPosition() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs().copy(initialPositionMs = 351_000L))

        assertEquals(351_000L, runtime.currentLaunch(testPlayerLaunch()).initialPositionMs)

        runtime.initialSeekApplied = true
        runtime.updatePlaybackSnapshot(
            PlayerPlaybackSnapshot(isPlaying = true, positionMs = 442_000L, durationMs = 1_200_000L),
        )

        assertEquals(442_000L, runtime.currentLaunch(testPlayerLaunch()).initialPositionMs)
    }

    @Test
    fun restoredLaunchFollowsTheActiveEpisode() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        runtime.updatePlaybackSnapshot(
            PlayerPlaybackSnapshot(isPlaying = true, positionMs = 442_000L, durationMs = 1_200_000L),
        )
        runtime.activeSourceUrl = "https://example.com/episode-2.mp4"
        runtime.activeVideoId = "tt1234567:1:2"
        runtime.activeSeasonNumber = 1
        runtime.activeEpisodeNumber = 2
        runtime.activeInitialPositionMs = 60_000L

        val launch = runtime.currentLaunch(testPlayerLaunch())

        assertEquals("https://example.com/episode-2.mp4", launch.sourceUrl)
        assertEquals("tt1234567:1:2", launch.videoId)
        assertEquals(1, launch.seasonNumber)
        assertEquals(2, launch.episodeNumber)
        assertEquals(60_000L, launch.initialPositionMs)
    }

    @Test
    fun seekScrobbleUpdate_requiresActiveIncompletePlayback() {
        assertTrue(
            shouldUpdateTrackingScrobbleAfterSeek(
                hasActiveScrobble = true,
                progressPercent = 50f,
            ),
        )
        assertFalse(
            shouldUpdateTrackingScrobbleAfterSeek(
                hasActiveScrobble = false,
                progressPercent = 50f,
            ),
        )
        assertFalse(
            shouldUpdateTrackingScrobbleAfterSeek(
                hasActiveScrobble = true,
                progressPercent = 80f,
            ),
        )
    }

    @Test
    fun stopScrobble_closesActiveSessionBelowOnePercent() {
        assertTrue(
            shouldSendStopScrobble(
                hasActiveScrobble = true,
                progressPercent = 0f,
            ),
        )
        assertTrue(
            shouldSendStopScrobble(
                hasActiveScrobble = true,
                progressPercent = 0.5f,
            ),
        )
    }

    @Test
    fun stopScrobble_skipsEarlyProgressWithoutActiveSession() {
        assertFalse(
            shouldSendStopScrobble(
                hasActiveScrobble = false,
                progressPercent = 0.5f,
            ),
        )
        assertFalse(
            shouldSendStopScrobble(
                hasActiveScrobble = false,
                progressPercent = 79.99f,
            ),
        )
    }

    @Test
    fun stopScrobble_allowsCompletionWithoutActiveSession() {
        assertTrue(
            shouldSendStopScrobble(
                hasActiveScrobble = false,
                progressPercent = 80f,
            ),
        )
        assertTrue(
            shouldSendStopScrobble(
                hasActiveScrobble = false,
                progressPercent = 100f,
            ),
        )
    }

    @Test
    fun stillWatchingPromptPausesLikeAManualPause() = runTest {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs()).apply { scope = backgroundScope }
        runtime.enterStillWatchingPrompt()
        assertFalse(runtime.shouldPlay)
        assertEquals(STILL_WATCHING_COUNTDOWN_SECONDS, runtime.stillWatchingCountdown)
    }

    @Test
    fun stillWatchingPromptIgnoresThePlayingSnapshotFromBeforeItsPause() = runTest {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs()).apply { scope = backgroundScope }
        runtime.enterStillWatchingPrompt()
        runtime.onStillWatchingPlaybackChanged(isPlaying = true)
        assertEquals(STILL_WATCHING_COUNTDOWN_SECONDS, runtime.stillWatchingCountdown)
    }

    @Test
    fun resumingPlaybackAnswersTheStillWatchingPrompt() = runTest {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs()).apply {
            scope = backgroundScope
            consecutiveAutoPlayCount = 3
            showNextEpisodeCard = true
        }
        runtime.enterStillWatchingPrompt()
        runtime.onStillWatchingPlaybackChanged(isPlaying = false)
        runtime.onStillWatchingPlaybackChanged(isPlaying = true)

        assertNull(runtime.stillWatchingCountdown)
        assertEquals(0, runtime.consecutiveAutoPlayCount)
        assertTrue(runtime.shouldPlay)
        assertEquals(runtime.activeVideoId, runtime.nextEpisodeDismissedForVideoId)
        assertFalse(runtime.showNextEpisodeCard)
    }

    @Test
    fun stillWatchingCountdownClosesThePlayer() = runTest {
        var closed = false
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs().copy(onBack = { _ -> closed = true })).apply {
            scope = backgroundScope
            consecutiveAutoPlayCount = 3
        }
        runtime.enterStillWatchingPrompt()
        advanceTimeBy(STILL_WATCHING_COUNTDOWN_SECONDS * 1_000L - 1L)
        assertFalse(closed)
        assertEquals(1, runtime.stillWatchingCountdown)

        advanceTimeBy(2L)
        assertTrue(closed)
        assertNull(runtime.stillWatchingCountdown)
        assertEquals(0, runtime.consecutiveAutoPlayCount)
    }

    @Test
    fun onlyAutoPlayedEpisodeSwitchesCountTowardsStillWatching() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs())
        val episode = MetaVideo(id = "tt1234567:1:2", title = "Episode 2", season = 1, episode = 2)
        val stream = StreamItem(url = "https://example.com/episode.mp4", addonName = "Addon", addonId = "addon")

        // The transition, not a parameter, says who started the episode in Nuvio Z.
        fun startedBy(origin: PlayerNextEpisodeOrigin) {
            runtime.nextEpisodeTransition = runtime.nextEpisodeTransition.copy(origin = origin)
        }
        startedBy(PlayerNextEpisodeOrigin.AUTOMATIC)
        runtime.switchToEpisodeStream(stream, episode)
        startedBy(PlayerNextEpisodeOrigin.AUTOMATIC)
        runtime.switchToEpisodeStream(stream, episode)
        assertEquals(2, runtime.consecutiveAutoPlayCount)

        startedBy(PlayerNextEpisodeOrigin.MANUAL)
        runtime.switchToEpisodeStream(stream, episode)
        assertEquals(0, runtime.consecutiveAutoPlayCount)
    }

    @Test
    fun runtimeCarriesSubtitleRequestExtrasFromItsLaunch() {
        val extras = SubtitleRequestExtras(filename = "Movie.2024.mkv", videoSize = 42L)
        assertEquals(extras, PlayerScreenRuntime(testPlayerScreenArgs(subtitleExtras = extras)).activeSubtitleExtras)
        assertNull(PlayerScreenRuntime(testPlayerScreenArgs()).activeSubtitleExtras)
    }

    @Test
    fun activeSubtitleExtrasIsMutableForHashEnrichment() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs(
            subtitleExtras = SubtitleRequestExtras(filename = "Movie.mkv", videoSize = 500L),
        ))
        assertEquals("Movie.mkv", runtime.activeSubtitleExtras?.filename)
        assertNull(runtime.activeSubtitleExtras?.videoHash)

        // Simulate hash computation enrichment (as done by onExtrasUpdated callback).
        val enriched = runtime.activeSubtitleExtras!!.copy(videoHash = "0011223344556677")
        runtime.activeSubtitleExtras = enriched

        assertEquals("0011223344556677", runtime.activeSubtitleExtras?.videoHash)
        assertEquals("Movie.mkv", runtime.activeSubtitleExtras?.filename)
        assertEquals(500L, runtime.activeSubtitleExtras?.videoSize)
    }

    @Test
    fun activeSubtitleExtrasCanBeResetToNull() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs(
            subtitleExtras = SubtitleRequestExtras(filename = "Movie.mkv", videoHash = "abc"),
        ))
        assertEquals("abc", runtime.activeSubtitleExtras?.videoHash)

        // Simulate switching to a downloaded episode (no stream extras).
        runtime.activeSubtitleExtras = null
        assertNull(runtime.activeSubtitleExtras)
    }

    @Test
    fun activeSubtitleExtrasCanBeReplacedWithNewStreamExtras() {
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs(
            subtitleExtras = SubtitleRequestExtras(filename = "OldFile.mkv", videoHash = "oldhash", videoSize = 100L),
        ))

        // Simulate switching to a new source with different behavior hints.
        val newExtras = SubtitleRequestExtras(filename = "NewFile.mkv", videoSize = 999L)
        runtime.activeSubtitleExtras = newExtras

        assertEquals("NewFile.mkv", runtime.activeSubtitleExtras?.filename)
        assertEquals(999L, runtime.activeSubtitleExtras?.videoSize)
        assertNull(runtime.activeSubtitleExtras?.videoHash, "Old hash must not carry over")
    }

    private fun testPlayerScreenArgs(subtitleExtras: SubtitleRequestExtras? = null) = PlayerScreenArgs(
        profileId = 1,
        title = "Title",
        sourceUrl = "https://example.com/video.mp4",
        sourceAudioUrl = null,
        sourceHeaders = emptyMap(),
        sourceResponseHeaders = emptyMap(),
        streamType = null,
        providerName = "Provider",
        streamTitle = "Source",
        streamSubtitle = null,
        initialBingeGroup = null,
        pauseDescription = null,
        onBack = {},
        onOpenInExternalPlayer = null,
        onOpenExternalUrl = null,
        modifier = Modifier,
        logo = null,
        poster = null,
        background = null,
        seasonNumber = null,
        episodeNumber = null,
        episodeTitle = null,
        episodeThumbnail = null,
        contentType = "movie",
        videoId = "tt1234567",
        parentMetaId = "tt1234567",
        parentMetaType = "movie",
        providerAddonId = null,
        torrentInfoHash = null,
        torrentFileIdx = null,
        torrentFilename = null,
        torrentTrackers = emptyList(),
        initialPositionMs = 0L,
        initialProgressFraction = null,
        subtitleExtras = subtitleExtras,
    )

    private fun testPlayerLaunch() = PlayerLaunch(
        profileId = 1,
        title = "Title",
        sourceUrl = "https://example.com/video.mp4",
        streamTitle = "Source",
        providerName = "Provider",
        contentType = "movie",
        videoId = "tt1234567",
        parentMetaId = "tt1234567",
        parentMetaType = "movie",
    )
}
