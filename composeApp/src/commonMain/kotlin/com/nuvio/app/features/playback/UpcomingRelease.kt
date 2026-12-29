package com.nuvio.app.features.playback

import com.nuvio.app.core.time.EpisodeReleaseDatePlatform
import com.nuvio.app.core.time.parseEpisodeReleaseEpochMs
import com.nuvio.app.features.details.MetaDetails

/** The title was asked for before it is out. */
internal const val NOT_OUT_YET_SOURCE_LIST_PATH = "not_out_yet"

/** Every source found is a different title. */
internal const val OTHER_TITLES_SOURCE_LIST_PATH = "only_other_titles"

/** Something that is not out yet. [date] is null when only the year is known. */
internal data class UpcomingRelease(val date: String?)

/**
 * Whether a title is not out yet, so that whatever a search finds for it is something else.
 *
 * Two months before "Avengers: Doomsday" came out, playing it opened "Infinity War". Release names can lie, a date
 * cannot be matched by one. [looksReleased] has the last word.
 *
 * Films get a week and episodes two days: dates differ by country, and some things really are early.
 * An unknown date never holds anything up.
 */
internal fun upcomingRelease(
    dates: List<String?>,
    isEpisode: Boolean,
    nowEpochMs: Long = EpisodeReleaseDatePlatform.nowEpochMs(),
): UpcomingRelease? {
    val known = dates.mapNotNull { raw -> parseEpisodeReleaseEpochMs(raw)?.let { it to raw } }
    // The earliest: once it is out anywhere, real sources exist.
    known.minByOrNull { it.first }?.let { (epochMs, raw) ->
        val early = (if (isEpisode) 2 else 7) * DAY_MS
        return UpcomingRelease(raw).takeIf { epochMs - nowEpochMs > early }
    }
    val year = dates.firstNotNullOfOrNull { raw -> raw?.trim()?.takeIf { it.length == 4 }?.toIntOrNull() } ?: return null
    val thisYear = EpisodeReleaseDatePlatform.localIsoDateAtEpochMs(nowEpochMs)?.take(4)?.toIntOrNull() ?: return null
    return UpcomingRelease(null).takeIf { !isEpisode && year > thisYear }
}

/**
 * Whether so many sources carry the title that it must be out, whatever the catalogue's date says.
 *
 * Dates are wrong or late for one country often enough, and holding up something that has just come out is worse than
 * letting a fake through. A fake comes alone; a real release arrives in many versions at once.
 */
internal fun looksReleased(candidates: List<PlaybackSourceCandidate>, requested: RequestedContent?): Boolean {
    if (requested == null) return true
    return candidates.count { candidate ->
        val name = candidate.facts.filename
        ReleaseTitleIdentity.carriesTitle(name, requested.titles) && ContentIdentityGuard.evaluate(
            releaseName = name,
            requestedSeason = requested.season,
            requestedEpisode = requested.episode,
            requestedYear = requested.year,
            requestedTitles = requested.titles,
        ) == null
    } >= VERSIONS_OF_A_REAL_RELEASE
}

private const val VERSIONS_OF_A_REAL_RELEASE = 5

/** The film's own dates, from the add-on and from TMDB where the details page has asked it. */
internal fun upcomingFilm(vararg meta: MetaDetails?): UpcomingRelease? =
    upcomingRelease(meta.flatMap { listOf(it?.released, it?.releaseInfo) }, isEpisode = false)

private const val DAY_MS = 24L * 60L * 60L * 1000L
