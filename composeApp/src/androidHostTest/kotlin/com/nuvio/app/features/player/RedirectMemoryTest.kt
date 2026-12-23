package com.nuvio.app.features.player

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RedirectMemoryTest {
    private class Refused : IOException()

    private val memory = RedirectMemory<String>()
    private val asked = mutableListOf<String>()
    private var file = "cdn/1"
    private var length = 6_000_000_000L
    private var failure: Pair<String, IOException>? = null
    private var opened: String? = null

    private fun open(link: String = "addon"): Long = memory.open(
        requested = link,
        open = { address ->
            asked += address
            failure?.takeIf { it.first == address }?.let { throw it.second }
            opened = if (address == "addon") file else address
            length
        },
        openedUri = { opened },
        isRefusal = { it is Refused },
        beforeRetry = {},
    )

    @Test
    fun `the addon is asked once`() {
        repeat(3) { open() }
        assertEquals(listOf("addon", "cdn/1", "cdn/1"), asked)
    }

    @Test
    fun `an expired address goes back to the addon at once and the new one is remembered`() {
        open()
        file = "cdn/2"
        failure = "cdn/1" to Refused()
        assertEquals(length, open())
        open()
        assertEquals(listOf("addon", "cdn/1", "addon", "cdn/2"), asked)
    }

    @Test
    fun `a lost connection is reported, and the next try asks the addon`() {
        open()
        failure = "cdn/1" to IOException("offline")
        assertFailsWith<IOException> { open() }
        open()
        assertEquals(listOf("addon", "cdn/1", "addon"), asked)
    }

    @Test
    fun `playlists and answers of unknown length are not remembered`() {
        length = 4_000L
        repeat(2) { open() }
        length = -1L
        repeat(2) { open() }
        assertEquals(List(4) { "addon" }, asked)
    }

    @Test
    fun `a link that does not redirect is left as it is`() {
        repeat(2) { open("direct") }
        assertEquals(listOf("direct", "direct"), asked)
    }
}
