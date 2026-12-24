package com.nuvio.app.features.home

import android.app.Application
import android.content.Context
import com.nuvio.app.features.player.PlayerPlaybackSnapshot
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.tracking.WatchProgressSource
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingEnrichmentCache
import com.nuvio.app.features.watchprogress.ContinueWatchingEnrichmentStorage
import com.nuvio.app.features.watchprogress.ContinueWatchingItem
import com.nuvio.app.features.watchprogress.ResumePromptRepository
import com.nuvio.app.features.watchprogress.ResumePromptStorage
import com.nuvio.app.features.watchprogress.CachedNextUpItem
import com.nuvio.app.features.watchprogress.WatchProgressPlaybackSession
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.features.watchprogress.WatchProgressStorage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Finish an episode in the player, close the app from there, open it again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ContinueWatchingAfterABingeTest {
    private val profile get() = ProfileRepository.activeProfileId
    private val source = WatchProgressSource.NUVIO_SYNC

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        WatchProgressStorage.initialize(context)
        ContinueWatchingEnrichmentStorage.initialize(context)
        ResumePromptStorage.initialize(context)
        clear()
    }

    @After
    fun tearDown() = clear()

    private fun clear() {
        WatchProgressRepository.clearLocalState()
        WatchedRepository.clearLocalState()
        ContinueWatchingEnrichmentCache.clearAll(profile)
        ResumePromptRepository.markPlayerExitedNormally()
        RuntimeEnvironment.getApplication().getSharedPreferences("nuvio_watch_progress", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun saved(show: String, seed: Int, watchedAt: Long = 1_000L) = CachedNextUpItem(
        contentId = show, contentType = "series", name = show, poster = "https://example.com/p.jpg",
        videoId = "$show:1:${seed + 1}", season = 1, episode = seed + 1, lastWatched = watchedAt, sortTimestamp = watchedAt,
        seedSeason = 1, seedEpisode = seed,
    )

    private fun finish(episode: Int) = WatchProgressRepository.flushPlaybackProgress(
        session = WatchProgressPlaybackSession(
            profileId = profile, contentType = "series", parentMetaId = "tt1", parentMetaType = "series",
            videoId = "tt1:1:$episode", title = "Show", seasonNumber = 1, episodeNumber = episode,
        ),
        snapshot = PlayerPlaybackSnapshot(positionMs = 2_390_000L, durationMs = 2_400_000L, isLoading = false),
    )

    private suspend fun refresh(finished: Int) = HomeNextUpCacheRefresh.onEpisodeCompleted(
        assertNotNull(WatchProgressRepository.progressForVideo("tt1:1:$finished")),
    ) { candidate ->
        HomeNextUpResolutionAttempt.success(
            "tt1" to (
                candidate.markedAtEpochMs to ContinueWatchingItem(
                    parentMetaId = "tt1", parentMetaType = "series", videoId = "tt1:1:${candidate.episodeNumber + 1}",
                    title = "Show", subtitle = "", imageUrl = "https://example.com/p.jpg", poster = "https://example.com/p.jpg",
                    seasonNumber = 1, episodeNumber = candidate.episodeNumber + 1, episodeTitle = null, isNextUp = true,
                    nextUpSeedSeasonNumber = 1, nextUpSeedEpisodeNumber = candidate.episodeNumber,
                    resumePositionMs = 0L, durationMs = 0L, progressFraction = 0f,
                )
            ),
        )
    }

    @Test
    fun theSavedCardMovesOnWithTheEpisodeAndOtherShowsKeepTheirs() = runBlocking {
        val other = saved("tt2", seed = 5)
        ContinueWatchingEnrichmentCache.saveSnapshots(
            profile, source, ContinueWatchingEnrichmentCache.generation.value, listOf(saved("tt1", seed = 8), other), emptyList(),
        )
        finish(9)
        refresh(finished = 9)

        ContinueWatchingEnrichmentCache.clearLocalState()
        val cards = ContinueWatchingEnrichmentCache.getNextUpSnapshot(profile, source).associateBy { it.contentId }
        assertEquals(10, cards.getValue("tt1").episode)
        assertEquals(9, cards.getValue("tt1").seedEpisode)
        assertEquals(other.episode to other.lastWatched, cards.getValue("tt2").let { it.episode to it.lastWatched })
    }

    @Test
    fun closingInTheFirstSecondsOfTheNextEpisodeStillOffersIt() = runBlocking {
        finish(9)
        refresh(finished = 9)
        ResumePromptRepository.markPlayerEntered("tt1:1:10")

        assertEquals("tt1:1:10", ResumePromptRepository.consumeResumePrompt()?.videoId)
    }
}
