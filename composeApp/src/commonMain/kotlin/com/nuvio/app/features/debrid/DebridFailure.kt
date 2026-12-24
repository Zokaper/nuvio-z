package com.nuvio.app.features.debrid

/**
 * What an unsuccessful answer from a debrid service means for the viewer.
 *
 * These statuses used to read as "could not open this link" or "this link expired", so an ended plan looked like
 * every source being broken. Real-Debrid also answers 403 for a file it has taken down, which is about the file.
 */
internal fun DebridApiResponse<*>.failure(providerId: String): DirectDebridResolveResult = when {
    status !in ACCOUNT_STATUSES -> DirectDebridResolveResult.Stale
    "infring" in rawBody.lowercase() -> DirectDebridResolveResult.Error
    else -> DirectDebridResolveResult.AccountRefused(providerId)
}

private val ACCOUNT_STATUSES = setOf(401, 402, 403)
