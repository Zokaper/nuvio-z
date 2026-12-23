package com.nuvio.app.features.playback

import com.nuvio.app.features.playback.SourceStallWatch.Sample
import com.nuvio.app.features.playback.SourceStallWatch.State
import com.nuvio.app.features.playback.SourceStallWatch.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SourceStallWatchTest {
    /** Plays the script a quarter second at a time: `p` plays, `w` waits, one letter per second. */
    private fun run(script: String, wants: Boolean = true, excusedAt: IntRange? = null, seekAt: Int? = null): Verdict {
        var state = State()
        var position = 0L
        var now = 0L
        script.forEachIndexed { second, what ->
            repeat(4) { quarter ->
                if (what == 'p') position += 250L
                if (second == seekAt && quarter == 0) position += 300_000L
                state = SourceStallWatch.observe(
                    state,
                    Sample(now, position, isWaiting = what == 'w', wantsToPlay = wants, isExcused = excusedAt?.contains(second) == true),
                )
                now += 250L
            }
        }
        return state.verdict
    }

    private val warmUp = "p".repeat(20)

    @Test
    fun oneShortStopIsOrdinary() {
        assertEquals(Verdict.Fine, run(warmUp + "wwww" + "p".repeat(60)))
        assertEquals(Verdict.Fine, run(warmUp + "wwww" + "p".repeat(30) + "wwww" + "p".repeat(60)))
    }

    @Test
    fun oneLongStopIsEnough() {
        assertEquals(Verdict.Fine, run(warmUp + "w".repeat(11)))
        assertEquals(Verdict.StoppedTooLong, run(warmUp + "w".repeat(14)))
    }

    @Test
    fun threeShortStopsCloseTogetherAreAPattern() {
        val stop = "www" + "p".repeat(20)
        assertEquals(Verdict.KeepsStopping, run(warmUp + stop + stop + stop))
        val spread = "www" + "p".repeat(70)
        assertEquals(Verdict.Fine, run(warmUp + spread + spread + spread + spread))
    }

    @Test
    fun aFlickerDoesNotCount() {
        assertEquals(Verdict.Fine, run(warmUp + ("w" + "p".repeat(5)).repeat(10)))
    }

    @Test
    fun startingUpIsLeftAlone() {
        assertEquals(Verdict.Fine, run("w".repeat(9) + "p".repeat(20)))
    }

    @Test
    fun waitingAfterASeekIsTheViewersOwn() {
        assertEquals(Verdict.Fine, run(warmUp + "w".repeat(15), seekAt = 20))
        assertEquals(Verdict.StoppedTooLong, run(warmUp + "w".repeat(26), seekAt = 20))
    }

    @Test
    fun pausedOrHeldIsNotStopped() {
        assertEquals(Verdict.Fine, run(warmUp + "w".repeat(40), wants = false))
        assertEquals(Verdict.Fine, run(warmUp + "w".repeat(20) + "p".repeat(5), excusedAt = 20..45))
    }

    @Test
    fun aDifferentCutDoesNotKeepTheSameTime() {
        assertTrue(keepsTheSameTime(2_709_056, 2_709_060))
        assertTrue(keepsTheSameTime(2_709_056, 2_706_700))
        assertFalse(keepsTheSameTime(2_709_056, 2_698_300))
        assertTrue(keepsTheSameTime(2_709_056, 0))
    }
}
