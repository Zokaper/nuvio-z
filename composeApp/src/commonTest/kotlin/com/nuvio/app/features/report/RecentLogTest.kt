package com.nuvio.app.features.report

import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecentLogTest {
    private fun folder() = Path(SystemTemporaryDirectory, "nuvio-report-test-${Random.nextInt().toUInt()}")

    @Test
    fun itNeverOutgrowsItsTwoHalvesAndKeepsTheNewest() {
        val files = RecentLogFiles(folder(), halfBytes = 1_000)
        files.beginSession("start")
        repeat(500) { files.append(listOf("line number $it")) }
        val text = files.read().current
        assertTrue(text.length <= 2_000, "${text.length}")
        assertTrue(text.endsWith("line number 499\n"))
        assertFalse(text.contains("line number 10\n"))
    }

    @Test
    fun theSessionBeforeIsKeptAndTheOneBeforeThatIsNot() {
        val folder = folder()
        listOf("first", "second", "third").forEach { name ->
            RecentLogFiles(folder).run { beginSession("=== $name"); append(listOf("said in $name")) }
        }
        val text = RecentLogFiles(folder).read()
        assertTrue("said in third" in text.current)
        assertTrue("said in second" in text.previous)
        assertFalse("said in first" in text.previous)
        SystemFileSystem.list(folder).forEach { SystemFileSystem.delete(it) }
    }

    @Test
    fun aRepeatingLineIsCountedNotWritten() {
        val filter = RepeatFilter(allowed = 2, windowMs = 1_000)
        assertEquals(listOf(0, 0, null, null), (0L..3L).map { filter.skippedBefore("failed after $it ms", it) })
        assertEquals(0, filter.skippedBefore("something else", 4))
        assertEquals(2, filter.skippedBefore("failed after 9 ms", 1_500))
        assertEquals(0, filter.skippedBefore("failed after 9 ms", 1_501))
    }

    @Test
    fun timesAreReadable() {
        assertEquals("00:00:00.000", clockTime(0))
        assertEquals("13:46:39.123", clockTime(1_700_055_999_123))
    }

    @Test
    fun aStackIsShortAndKeepsItsCause() {
        val error = IllegalStateException("outer https://sam.example.net/k", IllegalArgumentException("inner"))
        val lines = stackLines(error)
        assertTrue(lines.size <= 28)
        assertTrue(lines.any { "inner" in it } && lines.none { "sam.example" in it })
    }
}
