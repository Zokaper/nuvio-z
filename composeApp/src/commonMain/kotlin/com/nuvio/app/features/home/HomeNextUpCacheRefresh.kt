package com.nuvio.app.features.home

import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingEnrichmentCache
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.nuvio.app.features.watchprogress.CurrentDateProvider
import com.nuvio.app.features.watchprogress.WatchProgressClock
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.features.watchprogress.continueWatchingEntries

/**
 * Works out the next episode as soon as one is finished, instead of the next time Home is on screen.
 *
 * Home saves its "next up" cards and shows them at once on launch, but only updated them while it was visible.
 * Finish an episode and close the app from the player, and the saved card belonged to the episode before: Home
 * threw it away and showed nothing for that show until the account had synced and its details had loaded.
 */
internal object HomeNextUpCacheRefresh {
    /** The last episode that turned out to have nothing after it. There is no saved card to recognise it by. */
    private var lastWithNothingNext: Triple<Int, String, Pair<Int?, Int?>>? = null

    suspend fun onEpisodeCompleted(
        entry: WatchProgressEntry,
        resolve: suspend (CompletedSeriesCandidate) -> HomeNextUpResolutionAttempt = ::resolveNow,
    ) {
        val profileId = ProfileRepository.activeProfileId
        // Reported again and again while the credits run.
        val handled = Triple(profileId, entry.parentMetaId, entry.seasonNumber to entry.episodeNumber)
        if (lastWithNothingNext == handled) return
        val source = WatchProgressRepository.uiState.value.source
        val alreadySaved = ContinueWatchingEnrichmentCache.getNextUpSnapshot(profileId, source).any {
            it.contentId == entry.parentMetaId && it.seedSeason == entry.seasonNumber && it.seedEpisode == entry.episodeNumber
        }
        if (alreadySaved) return
        val candidate = seedFor(entry.parentMetaId) ?: return
        // With "furthest episode" on, watching an old one again does not move what comes next.
        if (candidate.seasonNumber != entry.seasonNumber || candidate.episodeNumber != entry.episodeNumber) return

        val now = WatchProgressClock.nowEpochMs()
        val attempt = resolve(candidate)
        if (!attempt.isConclusive || ProfileRepository.activeProfileId != profileId) return

        // Read after the lookup, so nothing Home saved meanwhile is lost.
        val kept = ContinueWatchingEnrichmentCache.getNextUpSnapshot(profileId, source)
            .filterNot { it.contentId == candidate.content.id }
        saveContinueWatchingSnapshots(
            profileId = profileId,
            source = source,
            cacheGeneration = ContinueWatchingEnrichmentCache.generation.value,
            nextUpItemsBySeries = kept.associate { cached ->
                cached.contentId to
                    (cached.sortTimestamp to cached.toContinueWatchingItem(CachedNextUpRelease(cached).epochMs(), now))
            } + listOfNotNull(attempt.resolved),
            visibleContinueWatchingEntries = WatchProgressRepository.uiState.value.entries
                .continueWatchingEntries(limit = HomeContinueWatchingMaxRecentProgressItems),
            todayIsoDate = CurrentDateProvider.todayIsoDate(),
            seedLastWatchedMap = kept.associate { it.contentId to it.lastWatched } +
                (candidate.content.id to candidate.markedAtEpochMs),
        )
        lastWithNothingNext = handled.takeIf { attempt.resolved == null }
    }

    private fun seedFor(contentId: String): CompletedSeriesCandidate? {
        val ownsHistory = WatchProgressRepository.activeProviderOwnsCompletedHistoryProjection()
        val progress = WatchProgressRepository.uiState.value
        return buildHomeNextUpSeedCandidates(
            progressEntries = progress.entries.filter { it.parentMetaId == contentId },
            watchedItems = if (ownsHistory) emptyList() else WatchedRepository.uiState.value.items.filter { it.id == contentId },
            providerOwnsCompletedHistory = ownsHistory,
            preferFurthestEpisode = ContinueWatchingPreferencesRepository.uiState.value.upNextFromFurthestEpisode,
            nowEpochMs = WatchProgressClock.nowEpochMs(),
            shouldUseProgressSeed = WatchProgressRepository::shouldUseAsNextUpSeed,
            isContentHidden = { it in progress.hiddenContentIds || WatchProgressRepository.isDroppedShow(it) },
        ).firstOrNull()
    }

    private suspend fun resolveNow(candidate: CompletedSeriesCandidate): HomeNextUpResolutionAttempt {
        val preferences = ContinueWatchingPreferencesRepository.uiState.value
        val ownsHistory = WatchProgressRepository.activeProviderOwnsCompletedHistoryProjection()
        return resolveHomeNextUpCandidate(
            completedEntry = candidate,
            watchProgressEntries = WatchProgressRepository.uiState.value.entries,
            watchedItems = if (ownsHistory) emptyList() else WatchedRepository.uiState.value.items,
            cachedFallbackItem = null,
            todayIsoDate = CurrentDateProvider.todayIsoDate(),
            preferFurthestEpisode = preferences.upNextFromFurthestEpisode,
            showUnairedNextUp = preferences.showUnairedNextUp,
            dismissedNextUpKeys = preferences.dismissedNextUpKeys,
            providerOwnsCompletedHistory = ownsHistory,
        )
    }
}
