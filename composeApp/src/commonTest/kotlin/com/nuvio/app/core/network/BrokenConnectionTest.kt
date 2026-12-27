package com.nuvio.app.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class SocketClosed : Exception("unexpected end of stream")

class BrokenConnectionTest {
    @Test
    fun oneBrokenConnectionIsNotAnAnswer() = runTest {
        var asked = 0
        assertEquals("sources", askAgainIfBroken("test") { if (++asked < 3) throw SocketClosed() else "sources" })
        assertEquals(3, asked)
    }

    @Test
    fun aLineThatStaysBrokenIsReported() = runTest {
        var asked = 0
        assertFailsWith<SocketClosed> { askAgainIfBroken("test") { asked++; throw SocketClosed() } }
        assertEquals(4, asked)
    }

    @Test
    fun aRefusalIsAnAnswer() = runTest {
        var asked = 0
        assertFailsWith<IllegalStateException> { askAgainIfBroken("test") { asked++; error("Request failed with HTTP 500") } }
        assertEquals(1, asked)
    }

    @Test
    fun whatCountsAsBroken() {
        assertTrue(SocketClosed().isBrokenConnection())
        assertFalse(CancellationException("left the page").isBrokenConnection())
        assertFalse(SerializationException("not JSON").isBrokenConnection())
        assertFalse(IllegalArgumentException("no profile").isBrokenConnection())
    }
}
