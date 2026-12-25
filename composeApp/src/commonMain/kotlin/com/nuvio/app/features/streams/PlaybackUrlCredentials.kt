package com.nuvio.app.features.streams

private val credentialQueryKeys = setOf(
    "accesskey",
    "accesssignature",
    "accesssig",
    "access_token",
    "accesstoken",
    "auth",
    "authkey",
    "authsig",
    "authsignature",
    "auth_token",
    "authtoken",
    "e",
    "exp",
    "expiration",
    "expire",
    "expires",
    "expiresat",
    "expiresin",
    "expires_in",
    "expiry",
    "hmac",
    "jwt",
    "keypairid",
    "policy",
    "sig",
    "signature",
    "signed",
    "st",
    "t",
    "token",
)

private val credentialKeyFragments = listOf(
    "token",
    "signature",
    "expires",
    "expiry",
)

/**
 * How many times one playing item may re-mint an expiring link before the failure is real.
 *
 * One, and the premise is the whole argument: this exists for a link that expired *while
 * playing*, so a fresh one fixes it. If the replacement also dies, the link was never the
 * problem - the source is - and the right answer is the failure chain, which will name it and
 * move to the next candidate.
 *
 * ⚠ **One per healthy stretch, not one per film.** [LinkRenewalBudget] gives it back once the renewed
 * link has played for a while. Pausing twice for a few hours is two expiries of a perfectly good source,
 * and the second one used to end it.
 */
internal const val MAX_CREDENTIAL_REFRESHES = 1

/** What to do with a playback error on a URL that carries expiring credentials. */
internal enum class CredentialRefreshDecision {
    /** Re-mint and swap the source in place. */
    Refresh,

    /** One is already running. Swallow this error; the running one will answer. */
    AwaitInFlight,

    /**
     * Let the error through to the player's fatal handler.
     *
     * Which is the point: that handler is where the failure chain lives, so declining here is
     * how a genuinely dead source gets named and stepped past.
     */
    Decline,
}

/**
 * Whether a failed playback URL earns another mint.
 *
 * **The budget, not the URL, is what bounds this.** The guard used to be "have I already tried
 * *this* URL?", which cannot work for two independent reasons: a re-mint returns a freshly
 * signed URL every time, so the comparison never matches; and swapping the source in place is
 * itself what resets the player state the guard lived in. So a debrid source that died a second
 * after starting re-minted forever, the opening overlay reappearing on each new URL, and the
 * player's fatal handler was never reached because the refresh swallowed every error.
 *
 * ⚠ **How the address looks decides nothing once the source has played** ([hasPlayed]). Most debrid and
 * add-on links keep their expiry in the path or on the server, with nothing in the query to recognise,
 * so a source that had been fine for twenty minutes was dropped after a long pause without anyone asking
 * for a fresh link to it (2026-12-25). The same goes for a link handed out long ago ([isOldLink]): a
 * backup is often hours old by the time it is needed.
 *
 * ⚠ **An old link is renewed even when the budget is spent.** A link needs ten minutes to grow old, so this cannot
 * loop, and the budget is only earned back by playing: an episode paused in its first minute and picked up hours
 * later had none left (2026-12-25).
 *
 * [lastAttemptedUrl] is kept for the one case it does answer honestly - the same URL failing
 * twice without a successful mint in between - but it can only ever refuse, never permit.
 */
internal fun credentialRefreshDecision(
    failedUrl: String?,
    refreshesUsed: Int,
    isRefreshInFlight: Boolean,
    lastAttemptedUrl: String?,
    hasPlayed: Boolean = false,
    isOldLink: Boolean = false,
): CredentialRefreshDecision {
    if (failedUrl == null) return CredentialRefreshDecision.Decline
    if (!hasPlayed && !isOldLink && !failedUrl.hasLikelyExpiringPlaybackCredentials()) {
        return CredentialRefreshDecision.Decline
    }
    if (isRefreshInFlight) return CredentialRefreshDecision.AwaitInFlight
    if (!isOldLink && refreshesUsed >= MAX_CREDENTIAL_REFRESHES) return CredentialRefreshDecision.Decline
    if (lastAttemptedUrl == failedUrl) return CredentialRefreshDecision.Decline
    return CredentialRefreshDecision.Refresh
}

internal fun String.hasLikelyExpiringPlaybackCredentials(): Boolean {
    val query = substringAfter('?', missingDelimiterValue = "")
        .substringBefore('#')
        .takeIf { it.isNotBlank() }
        ?: return false

    return query
        .split('&', ';')
        .any { rawParameter ->
            val rawKey = rawParameter
                .substringBefore('=', missingDelimiterValue = "")
                .trim()
                .lowercase()
            if (rawKey.isBlank()) return@any false

            val compactKey = rawKey
                .replace("-", "")
                .replace("_", "")
                .replace(".", "")

            rawKey in credentialQueryKeys ||
                compactKey in credentialQueryKeys ||
                credentialKeyFragments.any { fragment ->
                    rawKey.contains(fragment) || compactKey.contains(fragment)
                }
        }
}

internal fun String.redactedForLogs(): String = substringBefore('?').substringBefore('#')
