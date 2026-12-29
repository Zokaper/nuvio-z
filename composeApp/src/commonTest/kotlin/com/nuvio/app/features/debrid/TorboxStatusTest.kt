package com.nuvio.app.features.debrid

import com.nuvio.app.features.streams.StreamItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TorboxStatusTest {
    private fun page(state: String) = """{"data":{"id":"1","attributes":{"company_name":"TorBox","aggregate_state":"$state"}},"included":[]}"""

    @Test
    fun onlyWhatTorboxSaysIsRepeated() {
        assertEquals(TorboxState.Fine, TorboxStatus.read(page("operational")))
        for (state in listOf("degraded", "downtime", "maintenance")) assertEquals(TorboxState.Trouble, TorboxStatus.read(page(state)))
        for (answer in listOf(page("new word"), "{}", "<html>", "")) assertEquals(TorboxState.Unknown, TorboxStatus.read(answer))
    }

    private fun stream(name: String, url: String = "https://example.com/a.mkv") =
        StreamItem(name = name, url = url, addonName = "a", addonId = "a")

    @Test
    fun torboxSourcesAreRecognised() {
        assertTrue(TorboxStatus.serves(stream("[TB+] Torrentio 4k")))
        assertTrue(TorboxStatus.serves(stream("4k", "https://store-1.tb-cdn.st/x")))
        assertFalse(TorboxStatus.serves(stream("[RD+] Torrentio 4k")))
        assertFalse(TorboxStatus.serves(stream("1 TB of films")))
    }
}
