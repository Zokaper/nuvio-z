package com.nuvio.app.core.sync

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.serialization.Serializable

/** Something the viewer removed that the server may not know about yet. */
@Serializable
internal data class PendingRemoval<T>(val item: T, val removedAtEpochMs: Long)

/**
 * Removals waiting to be sent.
 *
 * Without this a removal made with no connection was lost: it stayed on every other device, and the next full
 * download put it back on this one. Kept in the owner's stored payload, so it survives a restart.
 */
internal class PendingRemovals<T>(private val keyOf: (T) -> String) {
    private val lock = SynchronizedObject()
    private val removals = mutableMapOf<String, PendingRemoval<T>>()

    fun snapshot(): List<PendingRemoval<T>> = synchronized(lock) { removals.values.toList() }

    fun replaceAll(stored: Collection<PendingRemoval<T>>) = synchronized(lock) {
        removals.clear()
        stored.forEach { removals[keyOf(it.item)] = it }
    }

    fun record(items: Collection<T>, nowEpochMs: Long): List<PendingRemoval<T>> = synchronized(lock) {
        items.map { item -> PendingRemoval(item, nowEpochMs).also { removals[keyOf(item)] = it } }
    }

    /** The item is back, or the server has removed it too. */
    fun forget(key: String): Boolean = synchronized(lock) { removals.remove(key) != null }

    /** Only what was sent: the same item may have been removed again since. */
    fun confirmSent(sent: Collection<PendingRemoval<T>>): Boolean = synchronized(lock) {
        sent.count { removal ->
            val key = keyOf(removal.item)
            (removals[key]?.removedAtEpochMs == removal.removedAtEpochMs).also { if (it) removals.remove(key) }
        } > 0
    }

    /** Whether the server's copy is the one that was removed here. A newer one was watched elsewhere, and wins. */
    fun hides(key: String, remoteUpdatedAtEpochMs: Long): Boolean = synchronized(lock) {
        val removal = removals[key] ?: return@synchronized false
        if (remoteUpdatedAtEpochMs <= removal.removedAtEpochMs) return@synchronized true
        removals.remove(key)
        false
    }
}

/** Entries sent to the server in one request when catching up. */
internal const val UNSENT_CHANGES_BATCH = 200
