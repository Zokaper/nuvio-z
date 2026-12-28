package com.nuvio.app.features.player

import com.nuvio.app.features.playback.FailoverResume
import androidx.compose.ui.Modifier
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A paused film stays paused when the app replaces its source, and starts when the viewer picks something. */
class PlayerPauseKeptTest {

    @BeforeTest
    @AfterTest
    fun forget() = FailoverResume.clear()

    private fun pausedRuntime() = PlayerScreenRuntime(testPlayerScreenArgs()).apply {
        resetIdentityStateIfNeeded()
        assertTrue(shouldPlay)
        shouldPlay = false
    }

    private fun PlayerScreenRuntime.newSource(url: String) {
        activeSourceUrl = url
        resetIdentityStateIfNeeded()
    }

    @Test fun aSourceTheAppReplacedStaysPaused() {
        val runtime = pausedRuntime()
        runtime.sourceReplacedForVideoId = runtime.activeVideoId
        runtime.newSource("https://example.com/renewed.mp4")
        assertFalse(runtime.shouldPlay)
    }

    @Test fun pressingPlayWhileItIsReplacedCounts() {
        val runtime = pausedRuntime()
        runtime.sourceReplacedForVideoId = runtime.activeVideoId
        runtime.shouldPlay = true
        runtime.newSource("https://example.com/renewed.mp4")
        assertTrue(runtime.shouldPlay)
    }

    @Test fun aSourcePickedByHandStarts() {
        val runtime = pausedRuntime()
        runtime.newSource("https://example.com/picked.mp4")
        assertTrue(runtime.shouldPlay)
    }

    @Test fun thePauseDoesNotReachALaterSourceOrAnotherEpisode() {
        val runtime = pausedRuntime()
        runtime.sourceReplacedForVideoId = runtime.activeVideoId
        runtime.activeVideoId = "tt7654321:1:2"
        runtime.newSource("https://example.com/other-episode.mp4")
        assertTrue(runtime.shouldPlay)

        val again = pausedRuntime()
        again.sourceReplacedForVideoId = again.activeVideoId
        again.newSource("https://example.com/renewed.mp4")
        again.newSource("https://example.com/picked.mp4")
        assertTrue(again.shouldPlay)
    }

    @Test fun aPlayerOpenedForTheNextSourceStartsPausedOnlyAfterAPause() {
        val videoId = PlayerScreenRuntime(testPlayerScreenArgs()).activeVideoId
        FailoverResume.record(videoId, hasStarted = true, lastPlayedMs = 600_000L, paused = true)
        val next = PlayerScreenRuntime(testPlayerScreenArgs()).apply { resetIdentityStateIfNeeded() }
        assertFalse(next.shouldPlay)
        val later = PlayerScreenRuntime(testPlayerScreenArgs()).apply { resetIdentityStateIfNeeded() }
        assertTrue(later.shouldPlay)
    }

    /** The new link of a paused film never delivered, and the startup clock gave up on it. */
    @Test fun aSourceGivenUpOnInSilenceHandsOverThePlaceAndThePause() {
        var handedOver = 0
        val runtime = PlayerScreenRuntime(testPlayerScreenArgs().copy(onFatalPlaybackError = { handedOver++ })).apply {
            resetIdentityStateIfNeeded()
            firstFrameReached = true
            lastPlayedPositionMs = 1_200_000L
            shouldPlay = false
        }
        runtime.giveUpOnSource("never started")
        assertEquals(1, handedOver)
        assertEquals(1_200_000L - FailoverResume.REWIND_MS, FailoverResume.resumePosition(runtime.activeVideoId, 0L))
        assertTrue(FailoverResume.takePaused(runtime.activeVideoId))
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
}
