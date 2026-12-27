package com.nuvio.app.core.network

import co.touchlab.kermit.Logger
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Whether the connection broke, as opposed to the other side answering with something we do not like.
 *
 * Our HTTP helpers report a refused status as [IllegalStateException] on every platform, and Supabase reports one
 * as [RestException]. What is left comes from the socket: refused, reset, cut off halfway, timed out.
 */
internal fun Throwable.isBrokenConnection(): Boolean = when (this) {
    is CancellationException -> false
    is HttpRequestException -> true
    is RestException, is IllegalStateException, is IllegalArgumentException, is SerializationException -> false
    else -> this is Exception
}

private val log = Logger.withTag("BrokenConnection")

/** Pauses between tries. Together shorter than anybody waits before pressing the button again. */
private val PAUSES_MS = listOf(400L, 1_200L, 3_000L)

/** After this long it was not a hiccup, and the screen has to say so instead. */
private val LONGEST_WAIT = 15.seconds

/**
 * Asks again when the connection broke, because one lost connection is no answer.
 *
 * A single failed request left the viewer at "Could not load streams", a friend outside a party and a download
 * without a source, while the next request would have worked (S20+, 3 of 3 on a line that drops one in ten).
 *
 * Only for what may safely arrive twice: the break can come after the other side has already done it.
 */
internal suspend fun <T> askAgainIfBroken(what: String, pausesMs: List<Long> = PAUSES_MS, ask: suspend () -> T): T {
    val started = TimeSource.Monotonic.markNow()
    for (pauseMs in pausesMs) {
        try {
            return ask()
        } catch (error: Throwable) {
            if (!error.isBrokenConnection() || started.elapsedNow() > LONGEST_WAIT) throw error
            log.w { "$what: the connection broke, asking again in ${pauseMs}ms (${error::class.simpleName})" }
        }
        delay(pauseMs)
    }
    return ask()
}
