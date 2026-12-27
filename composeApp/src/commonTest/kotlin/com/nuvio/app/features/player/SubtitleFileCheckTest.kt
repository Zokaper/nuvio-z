package com.nuvio.app.features.player

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SubtitleFileCheckTest {
    private val headers = mapOf("Referer" to "https://source.example")

    @Test
    fun aFileThatIsThereIsLeftAlone() = runTest {
        assertTrue(subtitleFileCanBeFetched(headers) { 200 })
    }

    @Test
    fun aServerThatDislikesTheFilmsHeadersIsAskedWithoutThem() = runTest {
        assertTrue(subtitleFileCanBeFetched(headers) { if (it.isEmpty()) 200 else 403 })
    }

    @Test
    fun aRefusedFileIsGone() = runTest {
        var asked = 0
        assertFalse(subtitleFileCanBeFetched(emptyMap()) { asked += 1; 500 })
        assertEquals(1, asked)
    }

    @Test
    fun oneBrokenConnectionIsNoAnswer() = runTest {
        var asked = 0
        assertTrue(subtitleFileCanBeFetched(emptyMap()) { asked += 1; if (asked == 1) throw Exception("reset") else 200 })
    }
}
