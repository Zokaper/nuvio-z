package com.nuvio.app.features.streams

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The credential-refresh budget, and the loop it exists to stop.
 *
 * A debrid source that died about a second after starting used to re-mint its link forever:
 * the player reopened on the new URL, showed its logo overlay, played a second, died, and went
 * round again. It could not be escaped, and it could not be reported either - the refresh
 * swallowed every error before the player's fatal handler could see one.
 */
class PlaybackUrlCredentialsTest {

    private val signed = "https://cdn.example/file.mkv?token=abc&exp=123"
    private val resigned = "https://cdn.example/file.mkv?token=def&exp=456"
    private val plain = "https://cdn.example/file.mkv"

    @Test
    fun aFirstFailureOnASignedLinkEarnsARefresh() {
        assertEquals(
            CredentialRefreshDecision.Refresh,
            credentialRefreshDecision(
                failedUrl = signed,
                refreshesUsed = 0,
                isRefreshInFlight = false,
                lastAttemptedUrl = null,
            ),
        )
    }

    @Test
    fun aSecondFailureIsDeclinedEvenThoughTheUrlIsDifferent() {
        // The defect, stated exactly. Every re-mint returns a freshly signed URL, so a guard
        // that asked "have I already tried *this* URL?" never matched and the refresh had no
        // end. The budget is what bounds it; the URL cannot.
        assertEquals(
            CredentialRefreshDecision.Decline,
            credentialRefreshDecision(
                failedUrl = resigned,
                refreshesUsed = 1,
                isRefreshInFlight = false,
                lastAttemptedUrl = signed,
            ),
        )
    }

    @Test
    fun decliningIsWhatLetsTheFailureChainRun() {
        // Not a cosmetic distinction: `Decline` is the only answer that lets the error reach
        // `onFatalPlaybackError`, which is where the source gets named and stepped past. While
        // the refresh kept answering, an exhausted chain could never even be reached.
        val decision = credentialRefreshDecision(
            failedUrl = resigned,
            refreshesUsed = MAX_CREDENTIAL_REFRESHES,
            isRefreshInFlight = false,
            lastAttemptedUrl = null,
        )
        assertEquals(CredentialRefreshDecision.Decline, decision)
    }

    @Test
    fun aRefreshInFlightSwallowsTheErrorRatherThanStartingASecond() {
        assertEquals(
            CredentialRefreshDecision.AwaitInFlight,
            credentialRefreshDecision(
                failedUrl = signed,
                refreshesUsed = 0,
                isRefreshInFlight = true,
                lastAttemptedUrl = null,
            ),
        )
    }

    @Test
    fun theSameUrlFailingTwiceIsStillDeclined() {
        // The one case the old URL comparison answered honestly, kept: a mint that handed back
        // the link that just failed must not be retried on.
        assertEquals(
            CredentialRefreshDecision.Decline,
            credentialRefreshDecision(
                failedUrl = signed,
                refreshesUsed = 0,
                isRefreshInFlight = false,
                lastAttemptedUrl = signed,
            ),
        )
    }

    @Test
    fun aLinkWithNoCredentialsIsNeverRefreshed() {
        assertEquals(
            CredentialRefreshDecision.Decline,
            credentialRefreshDecision(
                failedUrl = plain,
                refreshesUsed = 0,
                isRefreshInFlight = false,
                lastAttemptedUrl = null,
            ),
        )
        assertEquals(
            CredentialRefreshDecision.Decline,
            credentialRefreshDecision(
                failedUrl = null,
                refreshesUsed = 0,
                isRefreshInFlight = false,
                lastAttemptedUrl = null,
            ),
        )
    }

    @Test
    fun theCredentialHeuristicRecognisesOrdinaryDebridLinks() {
        // Why the loop was so easy to hit: essentially every debrid link qualifies, including
        // ones whose only signed parameter is a single letter.
        assertTrue(signed.hasLikelyExpiringPlaybackCredentials())
        assertTrue("https://h.example/v.mkv?t=1&e=2".hasLikelyExpiringPlaybackCredentials())
        assertTrue("https://h.example/v.mkv?X-Amz-Signature=zz".hasLikelyExpiringPlaybackCredentials())
        assertFalse(plain.hasLikelyExpiringPlaybackCredentials())
        assertFalse("https://h.example/v.mkv?quality=1080p".hasLikelyExpiringPlaybackCredentials())
    }

    @Test
    fun ignoresStableFormatHints() {
        assertFalse("https://example.com/proxy?ext=m3u8".hasLikelyExpiringPlaybackCredentials())
        assertFalse("https://example.com/video.mp4?quality=1080p&format=mp4".hasLikelyExpiringPlaybackCredentials())
        assertFalse("https://example.com/video.mkv?api_key=static".hasLikelyExpiringPlaybackCredentials())
    }

    private fun decide(url: String, hasPlayed: Boolean = false, isOldLink: Boolean = false, used: Int = 0) =
        credentialRefreshDecision(url, used, false, null, hasPlayed = hasPlayed, isOldLink = isOldLink)

    @Test
    fun aLinkThatPlayedIsRenewedWhateverItLooksLike() {
        // Most add-ons keep the expiry in the path or on their server.
        assertEquals(CredentialRefreshDecision.Refresh, decide(plain, hasPlayed = true))
        assertEquals(CredentialRefreshDecision.Decline, decide(plain, hasPlayed = true, used = 1))
    }

    @Test
    fun aLinkTheViewerRetriesCountsAsOldUntilItIsHandedOutAgain() {
        val now = 1_800_000_000_000L
        PlaybackLinkAges.noteIfUnknown("https://host/retried", nowMs = now)
        PlaybackLinkAges.noteExpired("https://host/retried")
        assertTrue(PlaybackLinkAges.isOld("https://host/retried", nowMs = now + 1_000L))
        PlaybackLinkAges.note(listOf(StreamItem(url = "https://host/retried", addonName = "A", addonId = "a")), nowMs = now)
        assertFalse(PlaybackLinkAges.isOld("https://host/retried", nowMs = now + 1_000L))
    }

    @Test
    fun aRenewedLinkIsNotOldAndAKnownLinkKeepsItsAge() {
        val url = "https://debrid.example/made-just-now"
        PlaybackLinkAges.noteIfUnknown(url, nowMs = 0L)
        PlaybackLinkAges.noteIfUnknown(url, nowMs = PlaybackLinkAges.OLD_AFTER_MS)
        assertEquals(false, PlaybackLinkAges.isOld(url, nowMs = PlaybackLinkAges.OLD_AFTER_MS - 1))
        assertEquals(true, PlaybackLinkAges.isOld(url, nowMs = PlaybackLinkAges.OLD_AFTER_MS))
    }

    @Test
    fun aLinkHandedOutLongAgoIsRenewedBeforeItEverPlayed() {
        assertEquals(CredentialRefreshDecision.Refresh, decide(plain, isOldLink = true))
        // Renewed to start, paused within the first minute, picked up hours later: nothing was earned back.
        assertEquals(CredentialRefreshDecision.Refresh, decide(plain, hasPlayed = true, isOldLink = true, used = 1))
        assertEquals(CredentialRefreshDecision.Decline, decide(plain))
    }

    @Test
    fun aLinksAgeCountsFromTheLastTimeItWasHandedOut() {
        val stream = StreamItem(name = "1080p", url = "https://cdn.example/age-test.mkv", addonName = "a", addonId = "a")
        assertFalse(PlaybackLinkAges.isOld(stream.url, nowMs = Long.MAX_VALUE))
        PlaybackLinkAges.note(listOf(stream), nowMs = 0L)
        assertFalse(PlaybackLinkAges.isOld(stream.url, nowMs = PlaybackLinkAges.OLD_AFTER_MS - 1))
        assertTrue(PlaybackLinkAges.isOld(stream.url, nowMs = PlaybackLinkAges.OLD_AFTER_MS))
        PlaybackLinkAges.note(listOf(stream), nowMs = PlaybackLinkAges.OLD_AFTER_MS)
        assertFalse(PlaybackLinkAges.isOld(stream.url, nowMs = PlaybackLinkAges.OLD_AFTER_MS + 1))
    }

    @Test
    fun aMinuteOfHealthyPlaybackEarnsTheNextRenewal() {
        val budget = LinkRenewalBudget()
        val earnedAt = (0L..200L).map { it * 500L }.first { budget.observe(isPlaying = true, nowMs = it) }
        assertEquals(LinkRenewalBudget.HEALTHY_MS, earnedAt)
    }

    @Test
    fun aSourceThatKeepsDyingNeverEarnsOne() {
        val budget = LinkRenewalBudget()
        var now = 0L
        repeat(500) {
            budget.restart()
            repeat(4) { now += 500L; assertFalse(budget.observe(isPlaying = true, nowMs = now)) }
        }
        // Nor do ten hours paused or asleep count as playing.
        budget.restart()
        assertFalse(budget.observe(isPlaying = true, nowMs = now))
        assertFalse(budget.observe(isPlaying = true, nowMs = now + 36_000_000L))
    }
}
