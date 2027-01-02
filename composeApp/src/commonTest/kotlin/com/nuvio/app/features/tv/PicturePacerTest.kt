package com.nuvio.app.features.tv

import kotlin.math.abs
import kotlin.math.round
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PicturePacerTest {
    private val turn = 41_708_332L

    /** As ExoPlayer does it: the nearest turn to a time that wavers, for a film that starts [phase] of a turn in. */
    private fun wanted(count: Int, phase: Double, wavering: Long = 6_000_000L, length: Long = turn): List<Long> {
        val random = Random(7)
        return List(count) { i ->
            round((i * length + phase * turn + random.nextLong(-wavering, wavering)) / turn).toLong() * turn
        }
    }

    private fun uneven(times: List<Long>, each: Long = turn) = times.zipWithNext { a, b -> b - a }.count { it != each }

    @Test
    fun halfwayBetweenTwoTurnsEveryPictureStillGetsItsOwn() {
        val wanted = wanted(2_000, phase = 0.5)
        assertTrue(uneven(wanted) > 500, "the clock alone has to fail here")
        val pacer = PicturePacer()
        assertEquals(0, uneven(wanted.map { pacer.next(it, turn, 1) }))
    }

    @Test
    fun nothingIsMovedWhenItAlreadyFits() {
        val wanted = wanted(500, phase = 0.0)
        val pacer = PicturePacer()
        assertEquals(wanted, wanted.map { pacer.next(it, turn, 1) })
        assertEquals(0, pacer.moved)
    }

    /** 24 a second on 23.976: one picture too many every 41 seconds, and no more than that. */
    @Test
    fun aFilmThatIsNotQuiteTheTvsSpeedGivesWayOnceAndStaysWithTheSound() {
        val wanted = wanted(5_000, phase = 0.0, length = 41_666_667L)
        val pacer = PicturePacer()
        val shown = wanted.map { pacer.next(it, turn, 1) }
        assertTrue(uneven(shown) <= 8, "${uneven(shown)}")
        assertTrue(shown.zip(wanted).all { (a, b) -> abs(a - b) <= turn })
    }

    @Test
    fun aJumpIsFollowedAtOnce() {
        val pacer = PicturePacer()
        pacer.next(10 * turn, turn, 1)
        assertEquals(40 * turn, pacer.next(40 * turn, turn, 1))
        assertEquals(20 * turn, pacer.next(20 * turn, turn, 1))
    }

    @Test
    fun twoTurnsForEachPicture() {
        val pacer = PicturePacer()
        val wanted = listOf(0, 2, 3, 6, 9, 10).map { it * turn }
        assertEquals(0, uneven(wanted.map { pacer.next(it, turn, 2) }, each = 2 * turn))
    }
}
