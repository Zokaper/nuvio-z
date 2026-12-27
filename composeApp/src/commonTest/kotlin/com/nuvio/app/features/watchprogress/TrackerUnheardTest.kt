package com.nuvio.app.features.watchprogress

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TrackerUnheardTest {
    private fun entry(positionMs: Long, updatedAt: Long, episode: Int = 1, source: String = WatchProgressSourceLocal) =
        WatchProgressEntry(
            contentType = "series", parentMetaId = "tt1196946", parentMetaType = "series",
            videoId = "tt1196946:1:$episode", title = "The Mentalist", seasonNumber = 1, episodeNumber = episode,
            lastPositionMs = positionMs, durationMs = 2_580_000L, lastUpdatedEpochMs = updatedAt, source = source,
        )

    private val place = entry(1_200_000L, updatedAt = 500L)

    @Test
    fun aPlaceTheTrackerNeverHeardOfStaysWhereItWas() {
        assertEquals(listOf(place), withUnheardPlaces(emptyList(), listOf(place), setOf(place.placeKey())))
        val old = entry(60_000L, updatedAt = 100L, source = WatchProgressSourceTraktPlayback)
        assertEquals(listOf(place), withUnheardPlaces(listOf(old), listOf(place), setOf(place.placeKey())))
    }

    @Test
    fun whatTheTrackerHasHeardIsLeftToTheTracker() {
        val other = entry(60_000L, updatedAt = 900L, episode = 2, source = WatchProgressSourceTraktPlayback)
        assertEquals(listOf(other), withUnheardPlaces(listOf(other), listOf(place), emptySet()))
    }

    @Test
    fun aNewerPlaceFromAnotherDeviceWins() {
        val newer = entry(1_800_000L, updatedAt = 900L, source = WatchProgressSourceTraktPlayback)
        assertEquals(listOf(newer), withUnheardPlaces(listOf(newer), listOf(place), setOf(place.placeKey())))
    }

    @Test
    fun aServersOwnRowKeyDoesNotHideThatItIsTheSameEpisode() {
        val renamed = place.copy(progressKey = "opaque")
        assertEquals(listOf(renamed), withUnheardPlaces(emptyList(), listOf(renamed), setOf(place.placeKey())))
    }

    @Test
    fun theMissedPlaceIsToldAsItWas() {
        val event = assertNotNull(place.toMissedScrobble())
        assertEquals(46.5, event.progressPercent, absoluteTolerance = 0.1)
        assertEquals(1, event.media.episode?.number)
        assertEquals("tt1196946", event.media.catalog?.contentId)
        assertNull(place.copy(durationMs = 0L).toMissedScrobble())
    }

    @Test
    fun itSurvivesARestart() {
        val payload = WatchProgressCodec.encodePayload(
            entries = listOf(place), lastSuccessfulPushEpochMs = 0L, deltaCursorEventId = 0L, deltaInitialized = false,
            trackerUnheardKeys = setOf(place.placeKey()),
        )
        assertEquals(setOf(place.placeKey()), WatchProgressCodec.decodePayload(payload).trackerUnheardKeys)
    }
}
