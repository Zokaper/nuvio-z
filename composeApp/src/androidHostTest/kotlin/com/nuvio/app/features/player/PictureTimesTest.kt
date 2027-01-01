package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertEquals

class PictureTimesTest {
    @Test
    fun aPictureWithAnUnknownTimeGetsTheEarliestOneWaiting() {
        val times = PictureTimes()
        // In the order they are decoded: the third is shown before the second.
        listOf(0L, 83_000L, 41_000L, 166_000L, 125_000L).forEach(times::onQueued)
        assertEquals(listOf(0L, 41_000L, 83_000L, 125_000L, 166_000L), listOf(0L, 20_500L, 83_000L, 83_000L, 166_000L).map(times::timeOf))
    }

    @Test
    fun aKnownTimeSkipsWhatTheDecoderDropped() {
        val times = PictureTimes()
        listOf(0L, 41_000L, 83_000L, 125_000L).forEach(times::onQueued)
        assertEquals(83_000L, times.timeOf(83_000L))
        assertEquals(125_000L, times.timeOf(999_000L))
    }

    @Test
    fun nothingIsKeptAfterASeek() {
        val times = PictureTimes()
        times.onQueued(41_000L)
        times.onFlush()
        assertEquals(7L, times.timeOf(7L))
    }
}
