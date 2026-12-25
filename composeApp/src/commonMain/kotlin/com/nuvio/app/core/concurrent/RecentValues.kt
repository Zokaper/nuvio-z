package com.nuvio.app.core.concurrent

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * A small thread-safe cache that forgets what has not been asked for lately.
 *
 * Two generations rather than a per-entry order: once the current one is full it becomes the old
 * one and the previous old one is dropped. At most two [generationSize]s are held, and a value
 * that is still in use is carried forward when it is read.
 */
internal class RecentValues<K : Any, V : Any>(private val generationSize: Int) {
    private val lock = SynchronizedObject()
    private var current = HashMap<K, V>()
    private var previous = HashMap<K, V>()

    operator fun get(key: K): V? = synchronized(lock) {
        current[key] ?: previous[key]?.also { value -> store(key, value) }
    }

    operator fun set(key: K, value: V) {
        synchronized(lock) { store(key, value) }
    }

    private fun store(key: K, value: V) {
        if (current.size >= generationSize && key !in current) {
            previous = current
            current = HashMap()
        }
        current[key] = value
    }
}
