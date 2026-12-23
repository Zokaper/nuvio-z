package com.nuvio.app.features.player

import com.nuvio.app.features.downloads.SourceFacts
import com.nuvio.app.features.downloads.VideoResolution
import com.nuvio.app.features.playback.PlaybackSelectionContext
import com.nuvio.app.features.playback.PlaybackSourceCandidate
import com.nuvio.app.features.streams.StreamItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PlayerReplacementSourceTest {
    private val uhd = source("uhd", VideoResolution.UHD_2160, 20.0)
    private val big = source("big", VideoResolution.FULL_HD_1080, 6.0)
    private val small = source("small", VideoResolution.FULL_HD_1080, 3.0)
    private val hd = source("hd", VideoResolution.HD_720, 1.5)
    private val all = listOf(uhd, big, small, hd)

    @Test
    fun `quality may drop but never rise`() {
        assertEquals("small", choose(playing = small.facts, excluded = emptyList()))
        assertEquals("hd", choose(playing = small.facts, excluded = listOf(small)))
        // The same resolution, but a bigger file than the one that could not keep up.
        assertEquals("small", choose(playing = big.facts, excluded = listOf(big)))
    }

    @Test
    fun `a source that already failed is not offered again`() {
        assertEquals("hd", choose(playing = big.facts, excluded = listOf(big, small)))
        assertNull(choose(playing = big.facts, excluded = listOf(big, small, hd)))
    }

    @Test
    fun `a whole-series pack never stands in for an episode`() {
        val pack = source("S01-S07.COMPLETE.480p", VideoResolution.SD, 138.1)
        val notReady = small.copy(facts = small.facts.copy(isDebridReady = false))
        assertEquals("hd", choose(playing = big.facts, excluded = listOf(big), from = listOf(pack, big, notReady, hd)))
        assertNull(choose(playing = big.facts, excluded = listOf(big), from = listOf(pack, big, notReady)))
    }

    @Test
    fun `an unknown quality rules nothing out`() {
        assertNotNull(choose(playing = null, excluded = listOf(uhd)))
        assertNotNull(choose(playing = SourceFacts(), excluded = emptyList()))
    }

    private fun choose(
        playing: SourceFacts?,
        excluded: List<PlaybackSourceCandidate>,
        from: List<PlaybackSourceCandidate> = all,
    ): String? =
        chooseReplacementSource(
            candidates = from,
            context = PlaybackSelectionContext(isEpisode = false),
            playing = playing,
            excluded = excluded.mapTo(mutableSetOf()) { replacementKey(it.stream) },
        )?.name

    private fun source(name: String, resolution: VideoResolution, gigabytes: Double) = PlaybackSourceCandidate(
        stream = StreamItem(name = name, url = "https://cdn.example/$name.mkv", addonName = "addon", addonId = "addon"),
        facts = SourceFacts(resolution = resolution, sizeBytes = (gigabytes * 1_000_000_000).toLong()),
    )
}
