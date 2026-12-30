package com.nuvio.app.features.autosync

import com.nuvio.app.features.player.SubtitleSyncCue
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AutoSyncStepAlignerTest {
    private fun film(seed: Int, lines: Int = 700): List<SubtitleSyncCue> {
        val random = Random(seed)
        var at = 5_000L
        return List(lines) {
            val length = random.nextLong(900, 3_200)
            val cue = SubtitleSyncCue(at, at + length, "line $it")
            at += length + random.nextLong(80, 2_600)
            cue
        }
    }

    private val breaks = listOf(120 to 200L, 260 to 1_600L, 430 to -1_200L, 560 to -2_400L, 700 to -4_600L)
    private fun shiftOf(line: Int) = breaks.first { line < it.first }.second

    @Test
    fun aSubtitleOfAnotherCutFitsPartByPart() {
        val video = film(1)
        val random = Random(2)
        val kept = video.indices.filter { random.nextInt(100) < 80 }
        val other = kept.map { line ->
            val by = random.nextLong(-90, 90) - shiftOf(line)
            video[line].copy(startTimeMs = video[line].startTimeMs + by, endTimeMs = video[line].endTimeMs + by)
        }
        val result = assertNotNull(AutoSyncStepAligner.align(video, other))
        assertTrue(result.confident)
        assertEquals(kept.size, result.cues.size)
        val off = kept.mapIndexed { index, line -> abs(result.cues[index].startTimeMs - video[line].startTimeMs) }
        assertTrue(off.count { it <= 250 } >= off.size * 97 / 100, "right: ${off.count { it <= 250 }} of ${off.size}")
        assertTrue(result.cues.zipWithNext().all { (a, b) -> a.startTimeMs <= b.startTimeMs })
        val apart = other.zipWithNext().map { (a, b) -> a.endTimeMs <= b.startTimeMs }
        val overlaps = result.cues.zipWithNext().filterIndexed { index, (a, b) -> apart[index] && a.endTimeMs > b.startTimeMs }
        assertEquals(emptyList(), overlaps, "lines that were apart stay apart")
        assertEquals(other.map { it.startTimeMs }, result.cues.map { it.originalStartTimeMs })
    }

    @Test
    fun aSubtitleOfAnotherFilmIsLeftAlone() {
        for (seed in 10..30) assertNull(AutoSyncStepAligner.align(film(seed), film(seed + 100)), "film $seed")
    }

    @Test
    fun aHandfulOfLinesProvesNothing() {
        val video = film(1)
        assertNull(AutoSyncStepAligner.align(video, video.take(40)))
        assertNull(AutoSyncStepAligner.align(video.take(40), video))
    }
}
