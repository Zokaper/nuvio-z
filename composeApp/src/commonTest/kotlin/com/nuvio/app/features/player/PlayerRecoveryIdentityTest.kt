package com.nuvio.app.features.player

import com.nuvio.app.features.streams.StreamBehaviorHints
import com.nuvio.app.features.streams.StreamItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayerRecoveryIdentityTest {
    private val hash = "a".repeat(40)

    private fun link(
        url: String,
        filename: String? = null,
        size: Long? = null,
        label: String = "1080p",
        description: String? = "Show S01E03",
        infoHash: String? = null,
        fileIdx: Int? = null,
        addon: String = "sample",
    ) = StreamItem(
        name = label,
        description = description,
        url = "https://example.com/$url",
        infoHash = infoHash,
        fileIdx = fileIdx,
        addonId = addon,
        addonName = addon,
        behaviorHints = StreamBehaviorHints(filename = filename, videoSize = size),
    )

    private fun find(original: StreamItem, vararg offered: StreamItem, complete: Boolean = true) =
        findCredentialRefreshCandidate(
            streams = offered.toList(),
            failedUrl = original.url!!,
            identity = RefreshIdentity("sample", "sample", original.streamLabel, original.streamSubtitle, original),
            isComplete = complete,
        )

    @Test
    fun `the same filename renews even when the addon sends no size`() {
        val original = link("old", filename = "Show.S01E03.mkv")
        val renewed = link("new", filename = "Show.S01E03.mkv")
        assertEquals(renewed, find(original, link("x", filename = "Show.S01E04.mkv"), renewed))
    }

    @Test
    fun `another file from the same addon is never a renewal`() {
        val original = link("old", filename = "Show.S01E03.mkv")
        assertNull(find(original, link("x", filename = "Show.S01E04.mkv")))
        assertNull(find(link("old", label = "1080p"), link("x", label = "720p")))
        assertNull(find(original, link("x", filename = "Show.S01E03.mkv", addon = "other")))
    }

    @Test
    fun `a different size is a different file`() {
        assertNull(find(link("old", filename = "a.mkv", size = 1L), link("x", filename = "a.mkv", size = 2L)))
    }

    @Test
    fun `an episode inside a pack keeps its own file`() {
        val original = link("old", infoHash = hash, fileIdx = 2)
        assertNull(find(original, link("x", infoHash = hash, fileIdx = 3)))
        val same = link("new", infoHash = hash, fileIdx = 2)
        assertEquals(same, find(original, same))
    }

    @Test
    fun `matching text alone needs a finished addon and a single answer`() {
        val original = link("old")
        val renewed = link("new")
        assertNull(find(original, renewed, complete = false))
        assertEquals(renewed, find(original, renewed))
        assertNull(find(original, renewed, link("another")))
    }

    @Test
    fun `backups ranked for the next episode never serve the current one`() {
        val next = link("next")
        val chain = EpisodeSourceChain("show:1:4", listOf(next))
        assertEquals(emptyList(), chain.candidatesFor("show:1:3"))
        assertEquals(listOf(next), chain.candidatesFor("show:1:4"))
        assertNull(episodeSourceChainOrNull("show:1:4", emptyList()))
    }

    @Test
    fun `the launch chain stops applying once the binge moves on`() {
        assertTrue(launchChainCoversEpisode(true, "show:1:3", "show:1:3"))
        assertFalse(launchChainCoversEpisode(true, "show:1:3", "show:1:6"))
        assertFalse(launchChainCoversEpisode(false, "show:1:3", "show:1:3"))
        assertTrue(launchChainCoversEpisode(true, null, null))
    }

    @Test
    fun `a chain counts what it tried only once its last backup is playing`() {
        val full = EpisodeSourceChain("e2", listOf(link("b"), link("c")))
        assertEquals(0, full.triedWhenSpent("e2"))
        assertEquals(0, full.advanced().triedWhenSpent("e2"))
        val spent = full.advanced().advanced()
        assertEquals(3, spent.triedWhenSpent("e2"))
        assertEquals(0, spent.triedWhenSpent("e3"))
    }

    @Test
    fun `the same address counts only when it is asked for, and a new one is preferred`() {
        val original = link("same", filename = "Show.S01E03.mkv")
        val renewed = link("new", filename = "Show.S01E03.mkv")
        fun again(vararg offered: StreamItem, accepts: Boolean) = findCredentialRefreshCandidate(
            streams = offered.toList(),
            failedUrl = original.url!!,
            identity = RefreshIdentity("sample", "sample", original.streamLabel, original.streamSubtitle, original),
            isComplete = true,
            acceptsSameUrl = accepts,
        )
        assertEquals(null, again(original, accepts = false))
        assertEquals(original, again(original, accepts = true))
        assertEquals(renewed, again(original, renewed, accepts = true))
    }
}
