package com.nuvio.app.core.sync

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class UnsentChangesRetryTest {
    @Test
    fun aServerThatComesBackHearsOfItWithinAMinuteAndIsThenLeftAlone() = runTest {
        var up = false
        var tries = 0
        val retry = UnsentChangesRetry({ backgroundScope }, { 1 }) { tries++; up }

        retry.request(1)
        retry.request(1)
        advanceTimeBy(75_000L)
        assertEquals(3, tries)

        up = true
        advanceTimeBy(61_000L)
        assertEquals(4, tries)
        advanceTimeBy(3_600_000L)
        assertEquals(4, tries)

        retry.request(1)
        advanceTimeBy(11_000L)
        assertEquals(5, tries)
    }

    @Test
    fun aFailureThatIsReportedAfterwardsKeepsItGoing() = runTest {
        var tries = 0
        lateinit var retry: UnsentChangesRetry
        retry = UnsentChangesRetry({ backgroundScope }, { 1 }) { tries++; if (tries == 1) retry.request(1); true }
        retry.request(1)
        advanceTimeBy(3_600_000L)
        assertEquals(2, tries)
    }

    @Test
    fun anotherProfileIsNotTouched() = runTest {
        var profile = 1
        val sentFor = mutableListOf<Int>()
        val retry = UnsentChangesRetry({ backgroundScope }, { profile }) { sentFor += it; true }
        retry.request(1)
        profile = 2
        advanceTimeBy(60_000L)
        assertEquals(emptyList(), sentFor)
        retry.request(2)
        advanceTimeBy(60_000L)
        assertEquals(listOf(2), sentFor)
    }
}
