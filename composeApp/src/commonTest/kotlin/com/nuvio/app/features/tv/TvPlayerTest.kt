package com.nuvio.app.features.tv

import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.player.AddonSubtitle
import com.nuvio.app.features.player.SubtitleSelectionOption
import com.nuvio.app.features.player.SubtitleTrack
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TvPlayerTest {
    private fun episode(season: Int, number: Int) = MetaVideo(id = "s$season-$number", title = "E$number", season = season, episode = number)
    private val seasons = TvSeasons(listOf(episode(0, 1), episode(2, 2), episode(2, 1), episode(1, 1), episode(1, 2), episode(1, 3)))

    @Test
    fun theRowOpensOnWhatIsPlayingAndRunsOnIntoTheNextSeason() {
        assertEquals(listOf(1, 2, 0), seasons.numbers)
        val shelf = TvPlayerShelf()
        shelf.start(seasons, 1, 3)
        assertEquals(1 to 2, shelf.season to shelf.at)
        assertFalse(shelf.move(seasons, 1, repeated = true, 1, 3), "a held key stops at the end")
        assertTrue(shelf.move(seasons, 1, repeated = false, 1, 3))
        assertEquals(2 to 0, shelf.season to shelf.at)
        assertTrue(shelf.move(seasons, -1, repeated = false, 1, 3))
        assertEquals(1 to 2, shelf.season to shelf.at)
        shelf.onSeasons = true
        shelf.move(seasons, 1, repeated = false, 1, 3)
        assertEquals(2 to 0, shelf.season to shelf.at)
        shelf.move(seasons, -1, repeated = false, 1, 3)
        assertEquals(1 to 2, shelf.season to shelf.at, "back on the playing season it is the playing episode again")
    }

    @Test
    fun aListComesBackToWhereItWas() {
        val tv = TvPlayerState()
        tv.open(TvPlayerList.More)
        tv.listAt = 3
        tv.open(TvPlayerList.Speed)
        assertEquals(TvPlayerState.START, tv.listAt)
        assertTrue(tv.back())
        assertEquals(3, tv.listAt)
        assertFalse(tv.back())
    }

    @Test
    fun aHeldKeyGoesFurtherButNotThroughAShortClip() {
        val film = 7_200_000L
        assertEquals(10_000L, tvSeekStep(null, film))
        assertTrue(tvSeekStep(5_000, film) > tvSeekStep(500, film))
        assertEquals(1_000L, tvSeekStep(5_000, 60_000L))
    }

    @Test
    fun theTvGetsARateTheFilmFitsIn() {
        val tv = listOf(23.976f, 24f, 25f, 29.97f, 30f, 50f, 59.94f, 60f)
        assertEquals(23.976f, TvFrameRate.best(23.976f, tv, 59.94f))
        assertEquals(50f, TvFrameRate.best(25f, tv, 59.94f))
        assertEquals(59.94f, TvFrameRate.best(29.97f, tv, 59.94f), "no change, as it fits already")
        assertEquals(50f, TvFrameRate.best(25f, tv, 50f))
        assertEquals(119.88f, TvFrameRate.best(23.976f, tv + 119.88f, 119.88f))
        assertNull(TvFrameRate.best(23.976f, listOf(50f, 60f), 60f))
    }

    @Test
    fun theRateIsReadFromRoundedTimesInTheOrderOfTheFile() {
        fun times(rate: Double) = LongArray(TvFrameRate.MEASURED) { at ->
            // Every second pair is stored the other way round, and mkv keeps whole milliseconds.
            val shown = if (at % 4 == 1) at + 1 else if (at % 4 == 2) at - 1 else at
            (shown * 1000.0 / rate).roundToLong() * 1000L
        }
        assertEquals(23.976f, TvFrameRate.measure(times(24000 / 1001.0), TvFrameRate.MEASURED))
        assertEquals(25f, TvFrameRate.measure(times(25.0), TvFrameRate.MEASURED))
        assertEquals(59.94f, TvFrameRate.measure(times(60000 / 1001.0), TvFrameRate.MEASURED))
        assertNull(TvFrameRate.measure(times(12.5), TvFrameRate.MEASURED))
        assertNull(TvFrameRate.measure(times(25.0), 10))
    }

    @Test
    fun theFirstListOfSubtitlesIsShort() {
        fun added(language: String, count: Int) = List(count) {
            SubtitleSelectionOption.Addon(AddonSubtitle(id = "$language$it", url = "https://x/$language$it.srt", language = language, display = language))
        }
        val own = SubtitleSelectionOption.BuiltIn(SubtitleTrack(index = 0, id = "0", label = "English", language = "en"))
        val all = mapOf("en" to listOf(own) + added("en", 40), "fr" to added("fr", 30), "ar" to added("ar", 20))
        val short = tvShortSubtitles(listOf("en", "ar", "fr"), listOf("en", "ar"), "__off__") { all[it].orEmpty() }
        assertEquals(own, short.first())
        assertEquals(9, short.size)
        assertEquals(3, tvShortSubtitles(listOf("fr"), emptyList(), "__off__") { all[it].orEmpty().take(3) }.size)
    }

    @Test
    fun aTrackSaysItsLanguageFirst() {
        assertEquals("English" to "SDH", tvTrackName("SDH", "English"))
        assertEquals("English" to null, tvTrackName("English", "English"))
        assertEquals("English" to "SDH", tvTrackName("English (SDH)", "English"))
        assertEquals("Russian" to "Stereo (AC-3) - MVO [x]", tvTrackName("Russian, Stereo (AC-3) - MVO [x]", "Russian"))
        assertEquals("Commentary" to null, tvTrackName("Commentary", null))
    }
}
