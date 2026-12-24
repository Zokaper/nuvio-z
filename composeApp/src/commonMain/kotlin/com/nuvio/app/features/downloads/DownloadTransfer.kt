package com.nuvio.app.features.downloads

/**
 * Shared transfer rules used by every platform downloader.
 *
 * The Android, desktop and iOS downloaders each run their own byte loop, but the
 * decisions around them - how large the file is meant to be, whether the bytes on
 * disk actually add up to a finished download, and whether a failure is worth
 * retrying - must agree. Keeping them here means one implementation to reason
 * about and one to test.
 */

/** Progress is reported at most this often, to keep persistence off the hot path. */
internal const val PROGRESS_MIN_INTERVAL_MS = 500L

/** ...and at most once per this many bytes, whichever comes first. */
internal const val PROGRESS_MIN_BYTE_DELTA = 512L * 1024L

/** The partial file is flushed at least this often so a process kill loses little. */
internal const val PARTIAL_FLUSH_BYTE_DELTA = 8L * 1024L * 1024L

/**
 * How long a transfer may receive nothing at all before it is treated as stalled.
 *
 * Reaching the end of a body is not the only way a transfer ends; a connection
 * that simply goes quiet without closing is the other, and it is the one that has
 * no natural end. Whoever owns the socket has to impose this bound, because a
 * blocking read on a silent connection never returns on its own and cannot be
 * interrupted by cancelling the coroutine around it.
 */
internal const val TRANSFER_STALL_TIMEOUT_MS = 60_000L

/**
 * How long the queue waits before deciding a transfer it can still see is stuck.
 *
 * The platform watchdog above is the first line; this is the backstop for a
 * transfer whose watchdog never fired at all. Deliberately several times the
 * stall timeout so a slow-but-alive source is never mistaken for a dead one.
 */
internal const val TRANSFER_WATCHDOG_TIMEOUT_MS = 5L * TRANSFER_STALL_TIMEOUT_MS

/** A provider API call must not reserve a transfer slot forever. */
internal const val SOURCE_RESOLVE_TIMEOUT_MS = 60_000L
internal const val CONNECTIVITY_REFRESH_INTERVAL_MS = 10_000L

/**
 * The two deadlines above, as the running app reads them.
 *
 * They exist as variables only so an integration test can shorten them. Everything
 * they guard - a connection that goes quiet, a transfer the queue lost, the recovery
 * that follows - takes minutes to reach at the shipped values, which is the reason
 * those paths were only ever exercised by hand against a real download. A harness
 * that can drive them in seconds is what makes them testable at all; the shipped
 * defaults are never changed outside of one.
 */
internal object DownloadsTiming {
    var stallTimeoutMs: Long = TRANSFER_STALL_TIMEOUT_MS
    var queueWatchdogTimeoutMs: Long = TRANSFER_WATCHDOG_TIMEOUT_MS
    var sourceResolveTimeoutMs: Long = SOURCE_RESOLVE_TIMEOUT_MS
    var connectivityRefreshIntervalMs: Long = CONNECTIVITY_REFRESH_INTERVAL_MS

    fun reset() {
        stallTimeoutMs = TRANSFER_STALL_TIMEOUT_MS
        queueWatchdogTimeoutMs = TRANSFER_WATCHDOG_TIMEOUT_MS
        sourceResolveTimeoutMs = SOURCE_RESOLVE_TIMEOUT_MS
        connectivityRefreshIntervalMs = CONNECTIVITY_REFRESH_INTERVAL_MS
    }
}


/**
 * How often a platform downloader's stall watchdog should look, given [stallTimeoutMs].
 *
 * A quarter of the deadline, floored, so a harness that turns the deadline down to seconds
 * still gets several checks inside it.
 */
internal fun stallCheckIntervalMs(stallTimeoutMs: Long): Long =
    (stallTimeoutMs / 4).coerceAtLeast(50L)

/**
 * The socket read timeout that goes with [stallTimeoutMs].
 *
 * **The watchdog must decide first.** Both mechanisms end the same silent connection, but only
 * the watchdog knows *why* it ended - it sets the flag that makes the failure report as a
 * stall rather than as a pause the user never asked for. A read timeout that fires first
 * produces a bare IO error and the queue waits for a resume that is never coming.
 *
 * So this always lands one check interval past the point the watchdog would have acted, and
 * exists only as a backstop for the case where cancelling the call does not unblock the read.
 * Android hardcoded 60 seconds here and consulted [DownloadsTiming] not at all, which is why
 * its stall path could be neither shortened nor tested.
 */
internal fun stallReadTimeoutMs(stallTimeoutMs: Long): Long =
    (stallTimeoutMs + stallCheckIntervalMs(stallTimeoutMs)).coerceAtLeast(1_000L)

internal const val MAX_DOWNLOAD_ATTEMPTS = 5

/**
 * How far a retry has to get before it counts as the source working again.
 *
 * The retry budget is reset by progress, which is right - a download that keeps advancing
 * should not be failed for a rough patch hours ago. But *any* forward byte used to do it,
 * so a source dropping after a few hundred KB refreshed the budget every cycle and the row
 * retried forever without ever finishing. Sixteen mebibytes is far more than the dribble a
 * failing connection produces and far less than a working one delivers between hiccups.
 */
internal const val MEANINGFUL_PROGRESS_BYTES = 16L * 1024L * 1024L

/**
 * Bytes that have to arrive in one retry cycle before the budget is refreshed.
 *
 * Scales both ways, because a fixed number is wrong at both ends. On a 60 GB remux 16 MiB is
 * 0.03% - a source could inch through the whole file and never be called stalled - so the bar
 * rises to 1% of the file. On a 300 MB episode the flat figure is most of the download, and a
 * bar the transfer cannot clear is the same stuck row in a different costume, so it is capped
 * at a quarter of the file.
 *
 * With no known total there is nothing to scale against and the flat figure stands.
 */
internal fun meaningfulProgressBytes(totalBytes: Long?): Long {
    val total = totalBytes?.takeIf { it > 0L } ?: return MEANINGFUL_PROGRESS_BYTES
    return minOf(maxOf(total / 100L, MEANINGFUL_PROGRESS_BYTES), total / 4L).coerceAtLeast(1L)
}

/** Why a transfer stopped, which decides whether resuming it is worth attempting. */
internal enum class DownloadFailureReason {
    /** A network blip, timeout or 5xx. Worth retrying from the partial file. */
    Transient,

    /**
     * The request went out and nothing came back - no status, no headers - before the stall
     * deadline. Retried on the [Transient] budget, but kept apart from it for two reasons.
     *
     * It says nothing about the partial file: the server never looked at it. A body that stalls
     * near the end can be the partial file's fault, and the queue answers that by starting over
     * from zero; a request that is never answered cannot be, and treating it the same way is how
     * `.52` threw away 2.47 GB of a Lanterns episode after four unanswered requests.
     *
     * And "stopped part-way through" is the wrong thing to tell someone about a download that
     * never received a byte.
     */
    NoResponse,

    /** The remote bytes changed under us; the partial file was discarded. */
    SourceChanged,

    /** The stream ended before the expected total. The partial file is kept. */
    Incomplete,

    /**
     * The transfer completed, but what arrived is not the file.
     *
     * Debrid providers answer with a small placeholder video - "your download is
     * queued and waiting for a slot" - while they fetch the real thing. It is a
     * valid, complete, playable MP4, so nothing about the transfer looks wrong;
     * only its size gives it away. Worth retrying, but on a much longer schedule
     * than a network blip, because the wait is someone else's queue.
     */
    SourceNotReady,

    /**
     * This URL is dead, but the file behind it may not be.
     *
     * Debrid providers hand out signed, IP-scoped links that expire in minutes,
     * and a download queue that runs two transfers at a time will routinely reach
     * for one hours after it was minted. Retrying the same URL is pointless;
     * minting a new one from the source it came from is not. Only useful for a
     * download that kept the origin needed to ask again - see
     * [DownloadItem.sourceOrigin].
     */
    SourceExpired,

    /**
     * The device filled up. Retrying cannot help until there is room, and the partial file is still good.
     */
    NoSpace,

    /** The source is gone or refuses us. Retrying cannot help. */
    Fatal,
}

/** The verdict on a finished byte loop. */
internal sealed interface DownloadCompletion {
    /** Every expected byte is on disk. */
    data object Complete : DownloadCompletion

    /** The stream ended early. The partial file is still valid to resume from. */
    data class Short(val downloadedBytes: Long, val expectedBytes: Long) : DownloadCompletion

    /** More bytes arrived than the file should hold, so the partial file is poisoned. */
    data class Overrun(val downloadedBytes: Long, val expectedBytes: Long) : DownloadCompletion
}

/**
 * Decides whether a finished byte loop actually produced a whole file.
 *
 * Reaching the end of the response body is not the same as finishing the download:
 * a dropped connection, an expired source URL serving a short error body, or a
 * truncated proxy response all end the stream cleanly. Only a byte count that
 * matches the authoritative total may be treated as complete.
 *
 * When no total is known there is nothing to check against, so the transfer is
 * accepted - refusing it would strand the download forever - but callers must then
 * record the real file length rather than inventing a total from it.
 */
internal fun evaluateCompletion(
    downloadedBytes: Long,
    totalBytes: Long?,
): DownloadCompletion {
    val expected = totalBytes?.takeIf { it > 0L } ?: return DownloadCompletion.Complete
    return when {
        downloadedBytes == expected -> DownloadCompletion.Complete
        downloadedBytes > expected -> DownloadCompletion.Overrun(downloadedBytes, expected)
        else -> DownloadCompletion.Short(downloadedBytes, expected)
    }
}

/** Attempts allowed while a debrid provider works through its own queue. */
internal const val MAX_SOURCE_NOT_READY_ATTEMPTS = 8

/**
 * Attempts allowed at minting a fresh link for an expired source.
 *
 * Small on purpose. A link that cannot be re-minted three times running is not an
 * expiry, it is a file that is genuinely gone, and the download should say so
 * rather than reissuing API calls forever.
 */
internal const val MAX_SOURCE_RERESOLVE_ATTEMPTS = 3

/**
 * How long a resolved source URL is assumed to still work.
 *
 * Matches the resolver's own cache lifetime: playback already treats a link older
 * than this as worth re-minting, and a download has no reason to be more
 * optimistic. Downloads were the one place that kept a link forever, which is how
 * a season batch ended up handing hours-old links to the queue.
 */
internal const val SOURCE_URL_FRESHNESS_MS = 15L * 60L * 1000L

/**
 * No real episode or film is this small.
 *
 * The floor only has to be above placeholder videos and error bodies, and far
 * below any genuine download, so it does not need to be clever.
 */
internal const val MIN_PLAUSIBLE_MEDIA_BYTES = 1L * 1024L * 1024L

/** How far under the advertised size a finished file may land before it is suspect. */
internal const val MIN_EXPECTED_SIZE_RATIO = 0.25

/**
 * Whether another attempt is worth making after [reason] on attempt number [attempt].
 *
 * [canReresolveSource] says whether the download kept enough of its origin to ask
 * for a fresh link. Without it an expired URL is as dead as a fatal one, because
 * every retry would replay the same dead URL - which is exactly what used to leave
 * a debrid download failed with a retry button that could never work.
 */
internal fun shouldRetry(
    reason: DownloadFailureReason,
    attempt: Int,
    canReresolveSource: Boolean = false,
): Boolean = when (reason) {
    DownloadFailureReason.Fatal, DownloadFailureReason.NoSpace -> false
    DownloadFailureReason.SourceExpired ->
        canReresolveSource && attempt <= MAX_SOURCE_RERESOLVE_ATTEMPTS
    DownloadFailureReason.SourceNotReady -> attempt < MAX_SOURCE_NOT_READY_ATTEMPTS
    else -> attempt < MAX_DOWNLOAD_ATTEMPTS
}

/** Less free than this and a transfer that broke off did so for want of room, whatever the error says. */
private const val OUT_OF_SPACE_BYTES = 32L * 1024L * 1024L

private val OUT_OF_SPACE_WORDS = listOf("enospc", "no space left", "not enough space", "disk full", "out of space")

/**
 * Whether a transfer failed because the device is full.
 *
 * Every platform reports it as an ordinary failed write, in the system's own language on Windows, so the free
 * space is asked as well. [freeBytes] below zero means it is not known.
 */
internal fun failedForSpace(reason: DownloadFailureReason, message: String, freeBytes: Long): Boolean {
    if (reason != DownloadFailureReason.Transient) return false
    val words = message.lowercase()
    return OUT_OF_SPACE_WORDS.any { it in words } || freeBytes in 0L until OUT_OF_SPACE_BYTES
}

/**
 * Whether a download whose retry budget is spent may discard its partial file and run once more
 * from byte zero.
 *
 * That last resort exists for one fault: a stall pinned near the end, where a partial file the
 * server will not resume correctly is the likeliest explanation. It is never the answer when the
 * failure says nothing about the bytes on disk:
 * - [DownloadFailureReason.NoResponse] - the request was never answered, the file never touched;
 * - [DownloadFailureReason.SourceExpired] - the *link* is dead. The file behind it is not, and a
 *   partial download outlives any number of links (a long pause, then Resume, mints a fresh one
 *   and range-resumes). Discarding gigabytes because a URL expired is the one thing a pause must
 *   never cost;
 * - [DownloadFailureReason.Fatal] - nothing will be fetched again anyway.
 */
internal fun canRestartFromZero(
    reason: DownloadFailureReason,
    alreadyRestarted: Boolean,
    downloadedBytes: Long,
): Boolean = !alreadyRestarted &&
    downloadedBytes > 0L &&
    reason != DownloadFailureReason.Fatal &&
    reason != DownloadFailureReason.NoSpace &&
    reason != DownloadFailureReason.NoResponse &&
    reason != DownloadFailureReason.SourceExpired

/**
 * Backoff before attempt number [attempt] (1-based), capped so the queue keeps moving.
 *
 * A source that is still preparing the file waits far longer than a network blip:
 * retrying a debrid queue every few seconds neither helps nor is polite, and the
 * whole budget would be gone inside a minute.
 */
internal fun retryBackoffMs(attempt: Int, reason: DownloadFailureReason): Long = when (reason) {
    DownloadFailureReason.SourceNotReady -> when {
        attempt <= 1 -> 60_000L
        attempt == 2 -> 180_000L
        attempt == 3 -> 300_000L
        else -> 600_000L
    }
    // Nothing is being waited on here - the link is dead and a new one is a couple
    // of API calls away - so this only exists to keep a re-resolve loop from
    // spinning against a provider that is having a bad minute.
    DownloadFailureReason.SourceExpired -> when {
        attempt <= 1 -> 1_000L
        attempt == 2 -> 5_000L
        else -> 15_000L
    }
    else -> when {
        attempt <= 1 -> 2_000L
        attempt == 2 -> 5_000L
        attempt == 3 -> 15_000L
        else -> 30_000L
    }
}

/**
 * Whether a finished transfer is too small to be the media it claims to be.
 *
 * A debrid placeholder is a complete, valid, playable file, so byte counting and
 * content types both pass it. Size against what the source advertised is the only
 * thing that catches it. When nothing was advertised, the absolute floor still
 * rules out placeholders and error bodies.
 */
internal fun isImplausiblySmallForMedia(finalBytes: Long, expectedBytes: Long?): Boolean {
    val expected = expectedBytes?.takeIf { it > 0L }
        ?: return finalBytes < MIN_PLAUSIBLE_MEDIA_BYTES
    if (finalBytes < MIN_PLAUSIBLE_MEDIA_BYTES) return true
    return finalBytes < (expected * MIN_EXPECTED_SIZE_RATIO)
}

/**
 * Classifies an HTTP status so a dead source is not retried five times over.
 *
 * The statuses a signed link answers with once it expires, is bound to a different
 * address, or has its token rotated are [DownloadFailureReason.SourceExpired]:
 * this URL is finished, but the file behind it can be asked for again. Anything
 * that condemns the request itself rather than the link is
 * [DownloadFailureReason.Fatal]. Overload and server faults are transient.
 */
internal fun failureReasonForHttpStatus(statusCode: Int): DownloadFailureReason = when (statusCode) {
    401, 403, 404, 410 -> DownloadFailureReason.SourceExpired
    400, 405, 451 -> DownloadFailureReason.Fatal
    408, 425, 429 -> DownloadFailureReason.Transient
    else -> if (statusCode >= 500) DownloadFailureReason.Transient else DownloadFailureReason.Fatal
}

/**
 * Resolves the authoritative size of the whole file for the current attempt.
 *
 * `Content-Range` carries the total directly and is preferred. `Content-Length` only
 * describes the bytes still to come, so on a partial resume the bytes already on
 * disk have to be added back in.
 */
internal fun resolveTotalBytes(
    startingBytes: Long,
    isPartialResume: Boolean,
    contentRangeHeader: String?,
    contentLength: Long?,
): Long? {
    parseContentRangeTotal(contentRangeHeader)?.let { return it }
    val normalizedLength = contentLength?.takeIf { it > 0L } ?: return null
    return if (isPartialResume && startingBytes > 0L) {
        startingBytes + normalizedLength
    } else {
        normalizedLength
    }
}

/**
 * Reads the total size out of a `Content-Range` header.
 *
 * Handles both the satisfied form (`bytes 100-199/1000`) and the unsatisfied form a
 * 416 response carries (`bytes  * /1000`), which is what lets a complete partial file
 * be recognised instead of thrown away.
 */
internal fun parseContentRangeTotal(headerValue: String?): Long? {
    val value = headerValue?.trim().orEmpty()
    if (value.isBlank()) return null
    val slashIndex = value.lastIndexOf('/')
    if (slashIndex == -1 || slashIndex == value.lastIndex) return null
    val totalPart = value.substring(slashIndex + 1).trim()
    if (totalPart == "*") return null
    return totalPart.toLongOrNull()?.takeIf { it > 0L }
}

/**
 * Picks the validator sent as `If-Range` when resuming.
 *
 * Without one, a source that changed between pause and resume answers the range
 * request with fresh bytes that get appended onto the old partial file, silently
 * corrupting it. Debrid links are re-signed often enough that this is routine. With
 * a validator the server answers `200` instead and the download restarts cleanly.
 */
internal fun resumeValidator(etag: String?, lastModified: String?): String? =
    etag?.trim()?.takeIf { it.isNotBlank() }
        ?: lastModified?.trim()?.takeIf { it.isNotBlank() }

/** Whether enough has changed since the last report to publish progress again. */
internal fun shouldReportProgress(
    downloadedBytes: Long,
    lastReportedBytes: Long,
    nowEpochMs: Long,
    lastReportedAtEpochMs: Long,
): Boolean =
    downloadedBytes - lastReportedBytes >= PROGRESS_MIN_BYTE_DELTA ||
        nowEpochMs - lastReportedAtEpochMs >= PROGRESS_MIN_INTERVAL_MS

/**
 * The two response decisions the Android (OkHttp) and desktop (`java.net.http`) transfer loops
 * used to make in two copies (Phase 9, stage 4). The loops still differ in their HTTP stacks and
 * in how they unblock a stalled read; what a status code *means* is decided once, here.
 */
internal enum class RangeNotSatisfiableOutcome {
    /** The partial file already holds every byte: finalize it, fetch nothing. */
    PartialIsComplete,

    /** The range really is past the end of a different object: start over from zero. */
    RestartFromZero,
}

/**
 * A 416 to a range request. The range starts past the end of the object; if that is because the
 * partial file already holds every byte, the download is finished and re-fetching it would be
 * pure waste.
 */
internal fun rangeNotSatisfiableOutcome(reportedTotalBytes: Long?, partialBytes: Long): RangeNotSatisfiableOutcome =
    if (reportedTotalBytes != null && partialBytes == reportedTotalBytes) {
        RangeNotSatisfiableOutcome.PartialIsComplete
    } else {
        RangeNotSatisfiableOutcome.RestartFromZero
    }

/**
 * Whether the bytes of this response continue the partial file. Only a 206 to a range request
 * that starts exactly where the file ends does: a 200 means the server ignores ranges or, via If-Range, that the object changed - either
 * way the bytes on disk no longer belong to this response.
 */
internal fun responseAppendsToPartial(
    attemptedRangeRequest: Boolean,
    statusCode: Int,
    resumeFromBytes: Long,
    contentRangeHeader: String?,
): Boolean =
    attemptedRangeRequest && statusCode == 206 && resumeFromBytes > 0L &&
        parseContentRangeStart(contentRangeHeader) == resumeFromBytes

/**
 * Whether this 206 carries bytes from somewhere other than where the transfer stands. Its bytes
 * belong neither after the partial file nor at the start of a new one, so the only safe use of it
 * is to ask again from zero. A resume needs the server to say where the range starts; a request
 * from zero only has to not contradict it.
 */
internal fun responseIsMisplacedRange(statusCode: Int, resumeFromBytes: Long, contentRangeHeader: String?): Boolean {
    if (statusCode != 206) return false
    val start = parseContentRangeStart(contentRangeHeader)
    return if (resumeFromBytes > 0L) start != resumeFromBytes else start != null && start != 0L
}

/** Reads the offset a satisfied `Content-Range` (`bytes 100-199/1000`) starts at. */
internal fun parseContentRangeStart(headerValue: String?): Long? {
    val value = headerValue?.trim().orEmpty()
    if (!value.startsWith("bytes ", ignoreCase = true)) return null
    return value.substringAfter(' ').substringBefore('/').substringBefore('-')
        .trim().toLongOrNull()?.takeIf { it >= 0L }
}
