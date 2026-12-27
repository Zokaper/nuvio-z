package com.nuvio.app.features.watchprogress

import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.TrackingScrobbleEvent
import com.nuvio.app.features.tracking.buildTrackingMediaReference
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * Places the tracker in charge has not been told, or has not answered for.
 *
 * With a tracker as the source, the app shows only what the tracker reports. While it was down a place was sent,
 * failed, and nothing remembered it: the title started again from zero and that zero overwrote the good place on
 * the account too (2026-12-26). So until the tracker has heard of a place, the one saved on this device stands in
 * for it, and it is sent again once the tracker answers. Kept in the stored payload, so it survives a restart.
 */
internal class TrackerUnheard {
    private val lock = SynchronizedObject()
    private val keys = mutableSetOf<String>()

    val isEmpty: Boolean get() = synchronized(lock) { keys.isEmpty() }

    fun snapshot(): Set<String> = synchronized(lock) { keys.toSet() }

    fun replaceAll(stored: Collection<String>) = synchronized(lock) {
        keys.clear()
        keys += stored
    }

    fun add(key: String): Boolean = synchronized(lock) { keys.add(key) }

    fun remove(key: String): Boolean = synchronized(lock) { keys.remove(key) }
}

/** The same title or episode, whatever opaque key the server gave its row. */
internal fun WatchProgressEntry.placeKey(): String = buildWatchProgressKey(parentMetaId, seasonNumber, episodeNumber)

/**
 * What the tracker reports, with this device's own places where it has not heard of them.
 *
 * Anything the tracker has that is newer was watched somewhere else since, and wins.
 */
internal fun withUnheardPlaces(
    providerEntries: List<WatchProgressEntry>,
    localEntries: Collection<WatchProgressEntry>,
    unheard: Set<String>,
): List<WatchProgressEntry> {
    if (unheard.isEmpty()) return providerEntries
    val newestAtProvider = providerEntries.groupBy(WatchProgressEntry::placeKey)
        .mapValues { (_, entries) -> entries.maxOf(WatchProgressEntry::lastUpdatedEpochMs) }
    val standIns = localEntries
        .filter { it.placeKey() in unheard }
        .filter { it.lastUpdatedEpochMs > (newestAtProvider[it.placeKey()] ?: Long.MIN_VALUE) }
        .associateBy(WatchProgressEntry::placeKey)
    if (standIns.isEmpty()) return providerEntries
    return providerEntries.filterNot { it.placeKey() in standIns } + standIns.values
}

/** What to tell the tracker about a place it missed, or null when there is nothing to tell. */
internal fun WatchProgressEntry.toMissedScrobble(): TrackingScrobbleEvent? {
    if (durationMs <= 0L) return null
    val media = buildTrackingMediaReference(
        contentType = contentType,
        parentMetaId = parentMetaId,
        videoId = videoId,
        title = title,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        episodeTitle = episodeTitle,
    )
    if (!media.hasResolvableIdentity) return null
    return TrackingScrobbleEvent(
        media = media,
        progressPercent = (lastPositionMs * 100.0 / durationMs).coerceIn(0.0, 100.0),
        hasPlaybackSession = true,
    )
}

/** The tracker could not be reached, or did not take what it was sent. */
internal class TrackerUnreachableException(provider: TrackingProviderId, detail: String) :
    Exception("${provider.storageId} did not take it: $detail")
