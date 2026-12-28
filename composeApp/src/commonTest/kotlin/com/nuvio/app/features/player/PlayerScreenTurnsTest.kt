package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerScreenTurnsTest {
    private val turns = PlayerScreenTurns()

    @Test
    fun `a player that leaves alone cleans up`() {
        val only = turns.take()
        assertTrue(turns.giveBack(only))
        assertFalse(turns.isTaken)
    }

    @Test
    fun `a player leaving after the next one came leaves its search alone`() {
        val dying = turns.take()
        val next = turns.take()
        assertFalse(turns.giveBack(dying))
        assertTrue(turns.isTaken)
        assertTrue(turns.giveBack(next))
    }

    @Test
    fun `leaving twice cleans up once`() {
        val only = turns.take()
        assertTrue(turns.giveBack(only))
        assertFalse(turns.giveBack(only))
    }
}
