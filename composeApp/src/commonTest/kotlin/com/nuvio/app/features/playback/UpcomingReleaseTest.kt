package com.nuvio.app.features.playback

import com.nuvio.app.core.time.parseEpisodeReleaseEpochMs
import com.nuvio.app.features.downloads.SourceFacts
import com.nuvio.app.features.streams.StreamItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpcomingReleaseTest {
    private val doomsday = "2026-12-18T00:00:00.000Z"
    private fun at(day: String) = parseEpisodeReleaseEpochMs(day)!!
    private fun film(today: String, vararg dates: String?) = upcomingRelease(dates.toList(), isEpisode = false, nowEpochMs = at(today))

    @Test
    fun aFilmTwoMonthsAwayIsNotOut() = assertEquals(doomsday, film("2026-10-18", doomsday, "2026")?.date)

    @Test
    fun whatHasJustComeOutIsNeverHeldUp() {
        for (today in listOf("2026-12-11", "2026-12-17", "2026-12-18", "2026-12-19", "2027-06-01")) assertNull(film(today, doomsday, "2026"), today)
        // Out somewhere is out.
        assertNull(film("2026-10-18", doomsday, "2026-10-01"))
        assertNull(upcomingRelease(listOf("2026-12-29T02:00:00Z"), isEpisode = true, nowEpochMs = at("2026-12-28")))
    }

    @Test
    fun anUnknownDateHoldsNothingUp() {
        assertNull(film("2026-10-18", null, "2026"))
        assertNull(film("2026-10-18", null, null))
        assertNull(film("2026-10-18", "soon"))
        assertNull(assertNotNull(film("2026-10-18", null, "2028")).date)
        assertNotNull(upcomingRelease(listOf("2027-01-20"), isEpisode = true, nowEpochMs = at("2026-12-28")))
    }

    private fun source(name: String) = PlaybackSourceCandidate(
        stream = StreamItem(name = name, url = "https://example.com/$name", addonName = "a", addonId = "a"),
        facts = SourceFacts(filename = name),
        addonOrder = 0,
    )
    private val asked = RequestedContent(year = 2026, titles = listOf("Avengers: Doomsday"))
    private val context = PlaybackSelectionContext(runtimeMinutes = 150, isEpisode = false, allowTorrentSources = false, identity = asked)

    @Test
    fun manyRightlyNamedSourcesOutweighTheDate() {
        val real = (1..5).map { source("Avengers.Doomsday.2026.1080p.WEB-DL-G$it.mkv") }
        val older = (1..9).map { source("Avengers.Infinity.War.2018.1080p.BluRay-G$it.mkv") }
        assertTrue(looksReleased(real, asked))
        assertFalse(looksReleased(real.take(1) + older, asked))
    }

    @Test
    fun onlyOlderFilmsLeaveNothingToPlay() {
        val older = listOf("Avengers.Infinity.War.2018.1080p.mkv", "Avengers.Infinity.War.1080p.mkv").map(::source)
        for (year in listOf(2026, null)) {
            val asking = context.copy(identity = asked.copy(year = year))
            assertEquals(emptyList(), PlaybackQualityOptions.build(older, asking))
            val right = source("Avengers.Doomsday.2026.1080p.mkv")
            assertEquals(listOf(right), PlaybackSourceSelector.withoutOtherTitles(older + right, asking))
        }
        // Picking by hand is never second-guessed.
        assertTrue(PlaybackQualityOptions.build(older, context.copy(identity = null)).isNotEmpty())
    }

    @Test
    fun anEpisodeNamedInAnotherLanguageStillPlays() {
        val named = listOf(source("Marvels.Daredevil.S02E06.Regrets.Only.1080p.mkv"))
        val asking = context.copy(identity = RequestedContent(2, 6, 2016, listOf("Daredevil"), "Solo arrepentimientos"))
        assertEquals(named, PlaybackSourceSelector.withoutOtherTitles(named, asking))
    }
}
