package com.nuvio.app.features.player

import com.nuvio.app.features.downloads.SourceFacts
import com.nuvio.app.features.downloads.SourceFactsExtractor
import com.nuvio.app.features.playback.ContentIdentityGuard
import com.nuvio.app.features.playback.PlaybackQualityOptions
import com.nuvio.app.features.playback.PlaybackSelectionContext
import com.nuvio.app.features.playback.PlaybackSelectionResult
import com.nuvio.app.features.playback.PlaybackSourceCandidate
import com.nuvio.app.features.playback.PlaybackSourceSelector
import com.nuvio.app.features.playback.RequestedContent
import com.nuvio.app.features.playback.playbackSelectionContextOf
import com.nuvio.app.features.streams.PlaybackLinkAges
import com.nuvio.app.features.streams.StreamItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** An addon that has not answered by now is not worth holding a stopped picture for. */
private const val REPLACEMENT_SEARCH_MS = 10_000L

/**
 * The best source to carry on with, or null.
 *
 * Ranked exactly as an automatic pick is, then held to two rules of its own: never one that already failed,
 * and never a higher quality than what was playing. A swap may cost picture quality; it may not start
 * something the line has already shown it cannot carry.
 */
internal fun chooseReplacementSource(
    candidates: List<PlaybackSourceCandidate>,
    context: PlaybackSelectionContext,
    playing: SourceFacts?,
    excluded: Set<String>,
): StreamItem? {
    val factsOf = candidates.associate { it.stream to it.facts }
    return PlaybackQualityOptions.build(candidates, context).asSequence()
        .mapNotNull { PlaybackSourceSelector.select(it, context) as? PlaybackSelectionResult.Play }
        .flatMap { sequenceOf(it.stream) + it.fallbacks }
        .firstOrNull { stream ->
            val facts = factsOf[stream]
            replacementKey(stream) !in excluded && facts?.isDebridReady != false && !raisesQuality(playing, facts)
        }
}

private fun raisesQuality(from: SourceFacts?, to: SourceFacts?): Boolean {
    if (from == null || to == null) return false
    val before = from.resolution?.height
    val after = to.resolution?.height
    if (before != null && after != null && after > before) return true
    // ⚠ Whatever the resolution. The Mentalist's list for every episode ends in "S01-S07 COMPLETE", 138 GB at 480p,
    // under the same release group as the single episodes. Opening that plays one fixed file for all of them.
    val size = from.sizeBytes ?: return false
    // A few percent is the same release packed differently.
    return (to.sizeBytes ?: return false) > size * 105 / 100
}

/** The same file under any of the links an addon may hand out for it. */
internal fun replacementKey(stream: StreamItem): String =
    stream.playerSourceIdentityKey() ?: stream.playableDirectUrl ?: "${stream.addonId}|${stream.streamLabel}"

/** Asks the addons for this episode again and picks from the answer. Never for downloads. */
internal suspend fun PlayerScreenRuntime.findReplacementSource(): StreamItem? {
    val videoId = activeVideoId ?: return null
    activeStream?.let { failedSourceKeys += replacementKey(it) }
    PlayerStreamsRepository.loadSources(
        type = contentType ?: parentMetaType,
        videoId = videoId,
        season = activeSeasonNumber,
        episode = activeEpisodeNumber,
        // After a long pause the list in memory is as stale as the link that just failed.
        forceRefresh = PlaybackLinkAges.isOld(activeSourceUrl),
    )
    val settled = withTimeoutOrNull(REPLACEMENT_SEARCH_MS) {
        PlayerStreamsRepository.sourceState.first { state ->
            !state.isAnyLoading && (state.groups.isNotEmpty() || state.emptyStateReason != null)
        }
    } ?: PlayerStreamsRepository.sourceState.value
    if (activeVideoId != videoId) return null
    val candidates = settled.groups.flatMapIndexed { order, group ->
        group.streams.map { PlaybackSourceCandidate(it, SourceFactsExtractor.extract(it), order) }
    }
    val playing = activeSourceFacts
    return chooseReplacementSource(candidates, replacementContext(), playing, failedSourceKeys + activeSourceUrl)
}

private fun PlayerScreenRuntime.replacementContext(): PlaybackSelectionContext {
    val episode = playerMetaVideos.firstOrNull { it.id == activeVideoId }
    return if (episode != null) {
        streamlinedEpisodeSelectionContext(
            settings = playerSettingsUiState,
            episode = episode,
            contentOriginalLanguage = args.contentLanguage,
            showTitle = title,
        )
    } else {
        playbackSelectionContextOf(
            settings = playerSettingsUiState,
            isEpisode = activeEpisodeNumber != null,
            runtimeMinutes = args.expectedRuntimeMinutes,
            contentOriginalLanguage = args.contentLanguage,
            identity = RequestedContent(
                season = activeSeasonNumber,
                episode = activeEpisodeNumber,
                year = playerMeta?.takeIf { it.type.equals("movie", ignoreCase = true) }
                    ?.let { it.releaseInfo ?: it.released }?.let(ContentIdentityGuard::parseYear),
                titles = listOfNotNull(title, playerMeta?.name).distinct(),
            ),
        )
    }
}

/** Where to carry on. An engine that has failed often reports zero. */
internal fun PlayerScreenRuntime.placeToKeepMs(): Long =
    // Seconds into an add-on's notice clip are nobody's place in the film.
    maxOf(playbackSnapshot.positionMs, lastPlayedPositionMs).takeIf { it > 0L && !isPlayingNoticeClip() }
        ?: activeInitialPositionMs.coerceAtLeast(0L)
