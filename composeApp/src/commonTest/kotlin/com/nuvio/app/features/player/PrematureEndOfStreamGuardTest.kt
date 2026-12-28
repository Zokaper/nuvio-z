package com.nuvio.app.features.player

import com.nuvio.app.features.player.PrematureEndOfStreamGuard.Decision
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PrematureEndOfStreamGuardTest {
    private val source = "https://example.test/episode.mkv"
    private val durationMs = 3_087_776L

    private fun playing(positionMs: Long) = PlayerPlaybackSnapshot(
        isLoading = false,
        isPlaying = true,
        durationMs = durationMs,
        positionMs = positionMs,
    )

    private fun ended(positionMs: Long, duration: Long = durationMs) = PlayerPlaybackSnapshot(
        isLoading = false,
        isPlaying = false,
        isEnded = true,
        durationMs = duration,
        positionMs = positionMs,
    )

    @Test
    fun theReportedFailureRecoversInsteadOfEnding() {
        // 2026-09-15: ended=true at 224 s of a 3,088 s episode, right after a subtitle switch.
        val guard = PrematureEndOfStreamGuard()
        assertEquals(Decision.Pass, guard.evaluate(source, playing(223_890L), nowMs = 0L))

        val decision = guard.evaluate(source, ended(224_558L), nowMs = 500L)

        val recover = assertIs<Decision.Recover>(decision)
        assertEquals(222_558L, recover.targetMs)
        assertTrue(recover.resume)
        assertEquals(1, recover.attempt)
    }

    @Test
    fun maskedSnapshotIsNeverEndedSoNothingMarksItWatched() {
        val masked = PrematureEndOfStreamGuard.masked(ended(224_558L))
        assertFalse(masked.isEnded)
        assertFalse(masked.isPlaying)
        assertTrue(masked.isLoading)
        assertEquals(224_558L, masked.positionMs)
    }

    @Test
    fun aSourceReopenedAfterFailingIsReportedWhenItFailsAgain() {
        val guard = PrematureEndOfStreamGuard(maxRecoveries = 0)
        assertIs<Decision.Fail>(guard.evaluate(source, ended(224_558L), nowMs = 0L))
        assertEquals(Decision.Suppress, guard.evaluate(source, ended(224_558L), nowMs = 500L))

        assertEquals(Decision.Pass, guard.evaluate(source, playing(224_600L), nowMs = 30_000L))
        assertIs<Decision.Fail>(guard.evaluate(source, ended(230_000L), nowMs = 40_000L))
    }

    @Test
    fun aRealEndPassesThrough() {
        val guard = PrematureEndOfStreamGuard()
        assertEquals(Decision.Pass, guard.evaluate(source, ended(durationMs - 400L), nowMs = 0L))
    }

    @Test
    fun anEndPastTheCompletionThresholdPassesForOverReportedDurations() {
        val guard = PrematureEndOfStreamGuard()
        assertEquals(Decision.Pass, guard.evaluate(source, ended((durationMs * 0.91).toLong()), nowMs = 0L))
    }

    @Test
    fun aLinkThatDiesNearTheEndIsOpenedOnceMoreAndASecondStopThereIsTheEnd() {
        val tail = StreamTailCuts()
        val place = durationMs - 20_000L
        val first = PrematureEndOfStreamGuard(tailCuts = tail)
        first.evaluate("https://host/one", playing(place - 500L), nowMs = 0L, seeks = PlayerSeekLog())
        val fail = assertIs<Decision.Fail>(first.evaluate("https://host/one", ended(place), nowMs = 500L, seeks = PlayerSeekLog()))
        assertEquals(place, fail.positionMs)
        assertEquals(Decision.Suppress, first.evaluate("https://host/one", ended(place), nowMs = 750L, seeks = PlayerSeekLog()))

        // A new link and, on desktop, a new guard. It plays on, so the real end is an end.
        val second = PrematureEndOfStreamGuard(tailCuts = tail)
        second.evaluate("https://host/two", playing(place), nowMs = 3_000L, seeks = PlayerSeekLog())
        assertEquals(Decision.Pass, second.evaluate("https://host/two", ended(durationMs - 40L), nowMs = 24_000L, seeks = PlayerSeekLog()))
        // Or it stops there again, because the file is shorter than it says.
        assertEquals(Decision.Pass, second.evaluate("https://host/two", ended(place + 60L), nowMs = 24_000L, seeks = PlayerSeekLog()))
        // The same address opened again counts as well.
        val same = StreamTailCuts()
        val again = PrematureEndOfStreamGuard(tailCuts = same)
        assertIs<Decision.Fail>(again.evaluate("https://host/one", ended(place), nowMs = 0L, seeks = PlayerSeekLog()))
        again.evaluate("https://host/one", playing(place - 1_000L), nowMs = 3_000L, seeks = PlayerSeekLog())
        assertEquals(Decision.Pass, again.evaluate("https://host/one", ended(place), nowMs = 4_000L, seeks = PlayerSeekLog()))
        // A download that ends early simply ends.
        assertEquals(
            Decision.Pass,
            PrematureEndOfStreamGuard(tailCuts = StreamTailCuts()).evaluate("file:///a.mkv", ended(place), nowMs = 0L, seeks = PlayerSeekLog()),
        )
    }

    @Test
    fun placeholderLengthClipsAreLeftAlone() {
        val guard = PrematureEndOfStreamGuard()
        assertEquals(Decision.Pass, guard.evaluate(source, ended(5_000L, duration = 60_000L), nowMs = 0L))
    }

    @Test
    fun anUnknownDurationIsNotJudged() {
        val guard = PrematureEndOfStreamGuard()
        assertEquals(Decision.Pass, guard.evaluate(source, ended(5_000L, duration = 0L), nowMs = 0L))
    }

    @Test
    fun anInFlightRecoveryIsNotRepeatedEveryPoll() {
        val guard = PrematureEndOfStreamGuard()
        assertIs<Decision.Recover>(guard.evaluate(source, ended(224_558L), nowMs = 0L))
        assertEquals(Decision.Suppress, guard.evaluate(source, ended(224_558L), nowMs = 500L))
        assertEquals(Decision.Suppress, guard.evaluate(source, ended(224_558L), nowMs = 3_000L))
    }

    @Test
    fun aRecoveryThatNeverClearsTheEndTimesOutIntoTheNextAttemptThenFails() {
        val guard = PrematureEndOfStreamGuard()
        assertIs<Decision.Recover>(guard.evaluate(source, ended(224_558L), nowMs = 0L))
        val second = guard.evaluate(source, ended(224_558L), nowMs = 10_000L)
        assertEquals(2, assertIs<Decision.Recover>(second).attempt)

        val fail = guard.evaluate(source, ended(224_558L), nowMs = 20_000L)
        assertEquals(2, assertIs<Decision.Fail>(fail).attempts)

        // Failed once, reported once: the source stays masked until it is replaced.
        assertEquals(Decision.Suppress, guard.evaluate(source, ended(224_558L), nowMs = 30_000L))
    }

    @Test
    fun repeatedDropsWithoutRealProgressExhaustTheBudget() {
        val guard = PrematureEndOfStreamGuard()
        assertIs<Decision.Recover>(guard.evaluate(source, ended(224_558L), nowMs = 0L))
        guard.evaluate(source, playing(223_000L), nowMs = 1_000L)
        assertIs<Decision.Recover>(guard.evaluate(source, ended(225_000L), nowMs = 2_000L))
        guard.evaluate(source, playing(223_500L), nowMs = 3_000L)
        assertIs<Decision.Fail>(guard.evaluate(source, ended(225_200L), nowMs = 4_000L))
    }

    @Test
    fun realProgressAfterARecoveryRefundsTheBudget() {
        val guard = PrematureEndOfStreamGuard()
        assertIs<Decision.Recover>(guard.evaluate(source, ended(224_558L), nowMs = 0L))
        guard.evaluate(source, playing(223_000L), nowMs = 1_000L)
        assertIs<Decision.Recover>(guard.evaluate(source, ended(225_000L), nowMs = 2_000L))
        guard.evaluate(source, playing(300_000L), nowMs = 80_000L)

        val later = guard.evaluate(source, ended(900_000L), nowMs = 700_000L)
        assertEquals(1, assertIs<Decision.Recover>(later).attempt)
    }

    @Test
    fun aUserPausedStreamIsNotResumedByRecovery() {
        val guard = PrematureEndOfStreamGuard()
        guard.evaluate(
            source,
            PlayerPlaybackSnapshot(isLoading = false, isPlaying = false, durationMs = durationMs, positionMs = 224_000L),
            nowMs = 0L,
        )
        val recover = assertIs<Decision.Recover>(guard.evaluate(source, ended(224_558L), nowMs = 500L))
        assertFalse(recover.resume)
    }

    @Test
    fun aNewSourceStartsWithAFreshBudget() {
        val guard = PrematureEndOfStreamGuard()
        guard.evaluate(source, ended(224_558L), nowMs = 0L)
        guard.evaluate(source, ended(224_558L), nowMs = 10_000L)
        assertIs<Decision.Fail>(guard.evaluate(source, ended(224_558L), nowMs = 20_000L))

        val next = guard.evaluate("https://example.test/other.mkv", ended(224_558L), nowMs = 21_000L)
        assertEquals(1, assertIs<Decision.Recover>(next).attempt)
    }

    @Test
    fun aSeekThatFailsAndLandsOnTheVeryEndIsNotTheEnd() {
        // 2026-12-25: every link had expired, a skip to 25:39 of 43:00 reported the end, and the episode
        // was marked watched.
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate(source, playing(1_200_000L), nowMs = 0L, seeks = seeks)
        seeks.note(1_539_000L)

        // The link is refused, so it is given up at once rather than asked again.
        val fail = assertIs<Decision.Fail>(guard.evaluate(source, ended(durationMs), nowMs = 500L, seeks = seeks))

        assertEquals(1_539_000L, fail.positionMs)
        assertEquals(1_539_000L, guard.placeMs)
        assertEquals(Decision.Suppress, guard.evaluate(source, ended(durationMs), nowMs = 1_000L, seeks = seeks))
    }

    private fun loading(positionMs: Long) = PlayerPlaybackSnapshot(
        isLoading = true,
        isPlaying = false,
        durationMs = durationMs,
        positionMs = positionMs,
    )

    @Test
    fun aGlimpseOfTheEndDuringAnOutageIsNotWhereTheViewerIs() {
        // 2026-12-26, internet gone for 40 s: the end was held back, then mpv let go of it for one report, still at the
        // very end. That passed for the viewer's place, and the end after it marked the episode watched.
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate(source, playing(604_000L), nowMs = 0L, seeks = seeks)
        seeks.note(900_000L)
        for (now in 250L..20_000L step 250L) guard.evaluate(source, loading(900_000L), nowMs = now, seeks = seeks)
        assertIs<Decision.Fail>(guard.evaluate(source, ended(durationMs), nowMs = 20_250L, seeks = seeks))
        for (now in 20_500L..24_000L step 250L) {
            assertEquals(Decision.Suppress, guard.evaluate(source, ended(durationMs), nowMs = now, seeks = seeks))
        }

        assertEquals(Decision.Suppress, guard.evaluate(source, playing(durationMs), nowMs = 24_250L, seeks = seeks))
        assertEquals(900_000L, guard.placeMs)
        assertEquals(Decision.Suppress, guard.evaluate(source, loading(durationMs), nowMs = 24_500L, seeks = seeks))
        assertEquals(Decision.Suppress, guard.evaluate(source, ended(durationMs), nowMs = 24_750L, seeks = seeks))
        assertEquals(900_000L, guard.placeMs)
    }

    private fun pausedAt(positionMs: Long) = playing(positionMs).copy(isPlaying = false)

    @Test
    fun aPausedStreamStrandedAtTheEndIsReportedOnce() {
        // iPhone, 2026-12-28: paused, the new link lost its connection on the way to 20:00. mpv stood at the very end
        // and, with nothing playing, never said that it had ended. The spinner stayed for good.
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate(source, loading(0L), nowMs = 0L, seeks = seeks)
        seeks.note(1_200_000L)
        guard.evaluate(source, loading(1_200_000L), nowMs = 250L, seeks = seeks)
        val decisions = (12_000L..32_000L step 250L).map { now ->
            guard.evaluate(source, pausedAt(durationMs), nowMs = now, seeks = seeks)
        }

        val fail = assertIs<Decision.Fail>(decisions.single { it != Decision.Suppress })
        assertEquals(1_200_000L, fail.positionMs)
        assertEquals(32, decisions.indexOf(fail))
        assertEquals(1_200_000L, guard.placeMs)
    }

    @Test
    fun aNewSkipFromAStrandedStreamGetsItsOwnTime() {
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate(source, pausedAt(600_000L), nowMs = 0L, seeks = seeks)
        seeks.note(1_200_000L)
        for (now in 250L..7_000L step 250L) {
            assertEquals(Decision.Suppress, guard.evaluate(source, pausedAt(durationMs), nowMs = now, seeks = seeks))
        }
        seeks.note(900_000L)
        for (now in 7_250L..15_000L step 250L) {
            assertEquals(Decision.Suppress, guard.evaluate(source, pausedAt(durationMs), nowMs = now, seeks = seeks))
        }
        assertEquals(Decision.Pass, guard.evaluate(source, pausedAt(900_000L), nowMs = 15_100L, seeks = seeks))
    }

    @Test
    fun aSkipThatWaitsOutALongOutageIsStillNotTheEnd() {
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate(source, playing(604_000L), nowMs = 0L, seeks = seeks)
        seeks.note(900_000L)
        for (now in 250L..600_000L step 250L) guard.evaluate(source, loading(900_000L), nowMs = now, seeks = seeks)
        val fail = assertIs<Decision.Fail>(guard.evaluate(source, ended(durationMs), nowMs = 600_250L, seeks = seeks))
        assertEquals(900_000L, fail.positionMs)
    }

    @Test
    fun theOldFilesEndIsNotTheEndOfTheNewLink() {
        // iPhone, 2026-12-27: six minutes in, the link broke; the engine still stood at the old file's end when the
        // new link took over, before its controller was back, and the episode was marked watched.
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate("https://host/one", playing(359_851L), nowMs = 0L, seeks = seeks)
        val fail = assertIs<Decision.Fail>(guard.evaluate("https://host/one", ended(durationMs), nowMs = 250L, seeks = seeks))
        assertEquals(359_851L, fail.positionMs)

        assertEquals(Decision.Suppress, guard.evaluate("https://host/two", ended(durationMs), nowMs = 700L, seeks = null))
        assertEquals(0L, guard.placeMs)
        // Letting go of it, it can stand there without calling it the end.
        assertEquals(Decision.Suppress, guard.evaluate("https://host/two", playing(durationMs - 40L), nowMs = 950L, seeks = null))
        assertEquals(Decision.Pass, guard.evaluate("https://host/two", loading(0L), nowMs = 1_200L, seeks = seeks))
        assertEquals(Decision.Pass, guard.evaluate("https://host/two", playing(359_851L), nowMs = 1_450L, seeks = seeks))
        guard.evaluate("https://host/two", playing(durationMs - 5_000L), nowMs = 2_800_000L, seeks = seeks)
        assertEquals(Decision.Pass, guard.evaluate("https://host/two", ended(durationMs), nowMs = 2_805_000L, seeks = seeks))
    }

    @Test
    fun aFinishedEpisodeSaysNothingAboutTheNextOne() {
        val guard = PrematureEndOfStreamGuard()
        guard.evaluate("https://host/e1", playing(durationMs - 1_000L), nowMs = 0L, seeks = PlayerSeekLog())
        assertEquals(Decision.Pass, guard.evaluate("https://host/e1", ended(durationMs), nowMs = 1_000L, seeks = PlayerSeekLog()))
        assertEquals(Decision.Suppress, guard.evaluate("https://host/e2", ended(durationMs), nowMs = 1_250L, seeks = null))
    }

    @Test
    fun aFalseEndStaysFalseWhenThePlayerIsClosed() {
        // The second sighting: back was pressed, the controller was gone, and with it the seeks the end was judged by.
        val guard = PrematureEndOfStreamGuard()
        guard.evaluate(source, playing(600_186L), nowMs = 0L, seeks = PlayerSeekLog())
        assertIs<Decision.Fail>(guard.evaluate(source, ended(durationMs), nowMs = 250L, seeks = PlayerSeekLog()))
        assertEquals(Decision.Suppress, guard.evaluate(source, ended(durationMs), nowMs = 750L, seeks = null))
        assertEquals(600_186L, guard.placeMs)
    }

    @Test
    fun watchingTheLastSecondsIsLeftAlone() {
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate(source, playing(600_000L), nowMs = 0L, seeks = seeks)
        seeks.note(durationMs - 5_000L)
        assertEquals(Decision.Pass, guard.evaluate(source, playing(durationMs - 5_000L), nowMs = 500L, seeks = seeks))
        assertEquals(Decision.Pass, guard.evaluate(source, playing(durationMs - 500L), nowMs = 5_000L, seeks = seeks))
        assertEquals(Decision.Pass, guard.evaluate(source, ended(durationMs), nowMs = 5_500L, seeks = seeks))
        // Back from the background, right at the end.
        val away = PrematureEndOfStreamGuard()
        away.evaluate(source, playing(600_000L), nowMs = 0L, seeks = PlayerSeekLog())
        assertEquals(Decision.Pass, away.evaluate(source, playing(durationMs - 1_000L), nowMs = 2_500_000L, seeks = PlayerSeekLog()))
    }

    @Test
    fun anEndFarAheadOfWherePlaybackWasIsNotTheEnd() {
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate(source, playing(1_200_000L), nowMs = 0L, seeks = seeks)
        val fail = assertIs<Decision.Fail>(guard.evaluate(source, ended(durationMs), nowMs = 500L, seeks = seeks))
        assertEquals(1_200_000L, fail.positionMs)
    }

    @Test
    fun anEndReachedWhileNobodyWasLookingIsBelieved() {
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate(source, playing(600_000L), nowMs = 0L, seeks = seeks)
        assertEquals(Decision.Pass, guard.evaluate(source, ended(durationMs), nowMs = 2_500_000L, seeks = seeks))
    }

    @Test
    fun draggingToTheEndStillEnds() {
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate(source, playing(1_200_000L), nowMs = 0L, seeks = seeks)
        seeks.note(durationMs - 3_000L)
        assertEquals(Decision.Pass, guard.evaluate(source, ended(durationMs), nowMs = 500L, seeks = seeks))
    }

    @Test
    fun holdingTheSkipKeyToTheEndStillEnds() {
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        val from = durationMs - 180_000L
        guard.evaluate(source, playing(from), nowMs = 0L, seeks = seeks)
        repeat(20) { seeks.noteBy(10_000L, from) }
        assertEquals(Decision.Pass, guard.evaluate(source, ended(durationMs), nowMs = 500L, seeks = seeks))
    }

    @Test
    fun playingIntoTheEndStillEndsAtAnySpeedAndAfterASkip() {
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        seeks.note(durationMs - 60_000L)
        guard.evaluate(source, playing(durationMs - 60_000L), nowMs = 0L, seeks = seeks)
        guard.evaluate(source, playing(durationMs - 3_000L), nowMs = 20_000L, seeks = seeks)
        assertEquals(Decision.Pass, guard.evaluate(source, ended(durationMs), nowMs = 21_000L, seeks = seeks))
    }

    @Test
    fun aSeekThatLandedElsewhereDoesNotCountForever() {
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        guard.evaluate(source, playing(100_000L), nowMs = 0L, seeks = seeks)
        seeks.note(1_000_000L)
        guard.evaluate(source, playing(940_000L), nowMs = 500L, seeks = seeks)
        guard.evaluate(source, playing(durationMs - 5_000L), nowMs = 2_200_000L, seeks = seeks)
        assertEquals(Decision.Pass, guard.evaluate(source, ended(durationMs), nowMs = 2_205_000L, seeks = seeks))
    }

    @Test
    fun aSeekMadeInTheLastEpisodeSaysNothingAboutThisOne() {
        val guard = PrematureEndOfStreamGuard()
        val seeks = PlayerSeekLog()
        seeks.note(60_000L)
        guard.evaluate(source, playing(durationMs - 2_000L), nowMs = 0L, seeks = seeks)
        assertEquals(Decision.Pass, guard.evaluate(source, ended(durationMs), nowMs = 1_000L, seeks = seeks))
    }
}
