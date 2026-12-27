package com.nuvio.app.core.network

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineJudgeTest {
    private var linkDown = false
    private var reaches = false
    private var attemptMs = 0L
    private val answers = MutableStateFlow(0L)
    private val suspected = MutableStateFlow(true)
    private val judge = OfflineJudge(
        linkDown = { linkDown },
        reachesInternet = { delay(attemptMs); reaches },
        answers = answers,
        onReached = {},
    )

    private fun TestScope.after(ms: Long): Boolean {
        advanceTimeBy(ms); runCurrent()
        return judge.offline.value
    }

    @Test fun noLinkAtAllIsSaidAfterAFewSeconds() = runTest {
        linkDown = true
        val job = launch { judge.run(suspected) }
        assertFalse(after(11_000))
        assertTrue(after(2_000))
        job.cancel()
    }

    @Test fun aLinkWithoutInternetTakesLonger() = runTest {
        val job = launch { judge.run(suspected) }
        assertFalse(after(14_000))
        assertTrue(after(2_000))
        job.cancel()
    }

    @Test fun oneAttemptThatGetsThroughOnABadLineIsEnoughToStaySilent() = runTest {
        attemptMs = 4_500
        val line = launch { while (true) { reaches = false; delay(17_000); reaches = true; delay(8_000) } }
        val job = launch { judge.run(suspected) }
        repeat(600) { assertFalse(after(1_000), "after $it s") }
        job.cancel(); line.cancel()
    }

    @Test fun anAnswerToAnybodyMeansOurOwnAttemptsAreBlockedHere() = runTest {
        // A VPN or a school that blocks the addresses we try; the add-ons answer.
        val job = launch { judge.run(suspected) }
        assertFalse(after(5_000))
        answers.value++
        repeat(300) { assertFalse(after(1_000), "after $it s") }
        job.cancel()
    }

    @Test fun switchingFromWifiToMobileDataSaysNothing() = runTest {
        val job = launch { judge.run(suspected) }
        linkDown = true
        assertFalse(after(6_000))
        linkDown = false
        reaches = true
        assertFalse(after(30_000))
        job.cancel()
    }

    @Test fun theFirstAnswerTakesItDown() = runTest {
        linkDown = true
        val job = launch { judge.run(suspected) }
        assertTrue(after(13_000))
        answers.value++
        runCurrent()
        assertFalse(judge.offline.value)
        job.cancel()
    }

    @Test fun leavingTheAppForgetsItAndComingBackStartsOver() = runTest {
        linkDown = true
        val job = launch { judge.run(suspected) }
        assertTrue(after(13_000))
        job.cancel(); runCurrent()
        assertFalse(judge.offline.value)
        val again = launch { judge.run(suspected) }
        assertFalse(after(5_000))
        reaches = true; linkDown = false
        assertFalse(after(60_000))
        again.cancel()
    }

    @Test fun aServerAtHomeSaysNothingAboutTheInternet() {
        listOf("127.0.0.1", "192.168.1.20", "10.0.0.2", "172.20.1.1", "nas.local", "[::1]", "localhost")
            .forEach { assertTrue(isHomeNetworkHost(it), it) }
        listOf("www.gstatic.com", "1.1.1.1", "172.32.0.1", "fd.example.org", "192.169.0.1")
            .forEach { assertFalse(isHomeNetworkHost(it), it) }
    }
}
