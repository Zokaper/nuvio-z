package com.nuvio.app.features.search

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SearchFailureTest {
    private val nothing = NothingFoundException("No search results returned for Popular.")

    @Test
    fun findingNothingIsNotAFailure() {
        assertNull(searchFailure(listOf(nothing, nothing)))
    }

    @Test
    fun aRealFailureIsTheOneThatIsTold() {
        val broken = Exception("timeout")
        assertEquals(broken, searchFailure(listOf(nothing, broken)))
    }
}
