package com.nuvio.app.core.concurrent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecentValuesTest {
    @Test
    fun aValueStillInUseOutlivesTheOnesThatAreNot() {
        val values = RecentValues<Int, String>(generationSize = 2)
        values[1] = "one"
        values[2] = "two"
        values[3] = "three"
        assertEquals("one", values[1])
        values[4] = "four"

        assertEquals("one", values[1])
        assertNull(values[2])
    }

    @Test
    fun storingAgainReplacesTheValue() {
        val values = RecentValues<Int, String>(generationSize = 1)
        values[1] = "old"
        values[1] = "new"

        assertEquals("new", values[1])
    }
}
