package com.nuvio.app.features.player

import com.nuvio.app.features.streams.StreamItem

/** What is known about the file whose link expired. */
internal data class RefreshIdentity(
    val addonId: String?,
    val addonName: String,
    val label: String,
    val description: String?,
    val stream: StreamItem?,
)

private enum class RefreshMatch { No, Weak, Strong }

/**
 * Finds a renewed link to the **same file**, or nothing.
 *
 * ⚠ This used to accept any link from the same addon, best score first and no minimum, so when the
 * original file was gone it quietly played a different one under the same episode label. A null here
 * is not a dead end: the caller hands the failure to the normal recovery path.
 *
 * Strong evidence is a matching hash or filename. Many addons send neither, so an identical label
 * and description also counts, but only once the addon has finished ([isComplete]) and only when
 * exactly one link fits.
 */
internal fun findCredentialRefreshCandidate(
    streams: List<StreamItem>,
    failedUrl: String,
    identity: RefreshIdentity,
    isComplete: Boolean,
    /** The same address may be answered again: a fixed one that leads to a new link every time it is opened. */
    acceptsSameUrl: Boolean = false,
    canResolveDebrid: (StreamItem) -> Boolean = { false },
): StreamItem? {
    val matches = streams.mapNotNull { candidate ->
        val url = candidate.playableDirectUrl
        val hasFreshUrl = !url.isNullOrBlank() && (acceptsSameUrl || url != failedUrl)
        // A debrid source needs no fresh link of its own: the caller always asks for a new one.
        if (!hasFreshUrl && !candidate.debridResolved && !canResolveDebrid(candidate)) return@mapNotNull null
        val match = identity.match(candidate)
        if (match == RefreshMatch.No) null else candidate to match
    }
    val strong = matches.filter { it.second == RefreshMatch.Strong }.map { it.first }
    (strong.firstOrNull { it.playableDirectUrl != failedUrl } ?: strong.firstOrNull())?.let { return it }
    if (!isComplete) return null
    return matches.distinctBy { it.first.playableDirectUrl ?: it.first }.singleOrNull()?.first
}

private fun RefreshIdentity.match(candidate: StreamItem): RefreshMatch {
    val sameProvider = if (!addonId.isNullOrBlank()) candidate.addonId == addonId else candidate.addonName == addonName
    if (!sameProvider) return RefreshMatch.No

    val hints = stream?.behaviorHints
    val other = candidate.behaviorHints
    if (hints?.videoSize != null && other.videoSize != null && hints.videoSize != other.videoSize) return RefreshMatch.No

    compare(hints?.videoHash, other.videoHash)?.let { return if (it) RefreshMatch.Strong else RefreshMatch.No }
    if (compare(stream?.p2pInfoHash, candidate.p2pInfoHash) == false) return RefreshMatch.No
    // A pack shares one hash across every episode, so only the file inside it settles anything.
    val fileIdx = stream?.p2pFileIdx
    val candidateFileIdx = candidate.p2pFileIdx
    if (fileIdx != null && candidateFileIdx != null && stream?.p2pInfoHash != null && candidate.p2pInfoHash != null) {
        return if (fileIdx == candidateFileIdx) RefreshMatch.Strong else RefreshMatch.No
    }
    compare(hints?.filename, other.filename)?.let { return if (it) RefreshMatch.Strong else RefreshMatch.No }

    val sameText = candidate.streamLabel == label && candidate.streamSubtitle.orEmpty() == description.orEmpty()
    return if (sameText) RefreshMatch.Weak else RefreshMatch.No
}

/** Null when either side does not say. */
private fun compare(a: String?, b: String?): Boolean? =
    if (a.isNullOrBlank() || b.isNullOrBlank()) null else a.trim().equals(b.trim(), ignoreCase = true)
