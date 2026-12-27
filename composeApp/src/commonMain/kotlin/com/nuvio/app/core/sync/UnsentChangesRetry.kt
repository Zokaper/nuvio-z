package com.nuvio.app.core.sync

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tries again to send what the account, or the tracker, could not be told when it happened.
 *
 * A place was sent once, as it was saved. If the server happened to be down it waited for the app to be opened
 * again, or for the next sync up to 15 minutes later, and another device carried on from the old place meanwhile.
 *
 * One loop for everything that waits, with growing pauses, for as long as something fails.
 */
internal class UnsentChangesRetry(
    private val scope: () -> CoroutineScope,
    private val activeProfileId: () -> Int,
    private val delaysMs: List<Long> = DELAYS_MS,
    /** Sends what is waiting. False when some of it is still waiting. */
    private val send: suspend (profileId: Int) -> Boolean,
) {
    private val lock = SynchronizedObject()
    private var job: Job? = null
    private var jobProfileId: Int? = null
    private var failedMeanwhile = false

    /** Something for [profileId] could not be sent. */
    fun request(profileId: Int) {
        val (previous, next) = synchronized(lock) {
            if (job?.isActive == true && jobProfileId == profileId) {
                failedMeanwhile = true
                return
            }
            val previous = job
            val next = scope().launch(start = CoroutineStart.LAZY) { run(profileId) }
            job = next
            jobProfileId = profileId
            failedMeanwhile = false
            previous to next
        }
        previous?.cancel()
        next.start()
    }

    private suspend fun run(profileId: Int) {
        var step = 0
        while (true) {
            delay(delaysMs[step.coerceAtMost(delaysMs.lastIndex)])
            step += 1
            // Another profile's changes are kept in its own file, and sent when it is opened again.
            if (activeProfileId() != profileId) return
            synchronized(lock) { failedMeanwhile = false }
            val sent = try {
                send(profileId)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                false
            }
            if (!sent) continue
            // Some of it is sent on its own and can fail after this returned, so give that a moment to say so.
            delay(LATE_FAILURE_MS)
            if (synchronized(lock) { !failedMeanwhile }) return
        }
    }

    companion object {
        val DELAYS_MS = listOf(10_000L, 20_000L, 40_000L, 60_000L, 60_000L, 120_000L, 300_000L)
        const val LATE_FAILURE_MS = 5_000L
    }
}
