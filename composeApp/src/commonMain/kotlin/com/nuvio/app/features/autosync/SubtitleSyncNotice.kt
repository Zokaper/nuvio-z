package com.nuvio.app.features.autosync

/**
 * Z (2026-12-29): what the player says about subtitle sync. Syncing used to be silent, so nobody could tell
 * whether it was running, had worked, or had given up.
 */
internal enum class SubtitleSyncNotice {
    /** "Syncing subtitles…" */
    Busy,

    /** Still at it: a small turning icon in the corner, out of the way of the picture. */
    BusySmall,
    Synced,

    /** The chosen file did not fit, another one of the same language does. */
    Switched,

    /** Could not be done; the notice offers the subtitle menu. */
    Failed,
}

/**
 * One sync run as the notice sees it. Feed it every status with [on]; ask [notice] what to show and
 * [nextChangeInMs] when to ask again. No clock of its own, so a test can run it.
 */
internal data class SubtitleSyncProgress(
    private val firstUrl: String? = null,
    private val startedAtMs: Long = 0L,
    private val endedAtMs: Long? = null,
    private val outcome: SubtitleSyncNotice? = null,
) {
    fun on(status: AutoSyncSyncedSubtitle.Status?, nowMs: Long): SubtitleSyncProgress {
        if (status == null) return SubtitleSyncProgress()
        val running = firstUrl != null && endedAtMs == null
        if (status.state == AutoSyncState.IN_PROGRESS) {
            // Listening takes over from the first attempt, and may move on to another file: still one run. A
            // file the viewer picks themselves always begins with the first attempt again.
            val continues = running && (status.url == firstUrl || status.via == AutoSyncVia.AUDIO)
            return if (continues) this else SubtitleSyncProgress(firstUrl = status.url, startedAtMs = nowMs)
        }
        val result = when (status.state) {
            AutoSyncState.SYNCED -> if (firstUrl != null && status.url != firstUrl) SubtitleSyncNotice.Switched else SubtitleSyncNotice.Synced
            AutoSyncState.NO_FIT, AutoSyncState.NO_REFERENCE, AutoSyncState.FAILED -> SubtitleSyncNotice.Failed
            else -> null
        }
        // A later touch-up of the same result is not news. Working after all, once it had given up, is.
        if (endedAtMs != null && result == outcome) return this
        return copy(
            firstUrl = firstUrl ?: status.url,
            startedAtMs = if (firstUrl == null) nowMs else startedAtMs,
            endedAtMs = nowMs,
            outcome = result,
        )
    }

    fun notice(nowMs: Long): SubtitleSyncNotice? {
        if (firstUrl == null) return null
        val endedAt = endedAtMs
        if (endedAt == null) {
            return when (nowMs - startedAtMs) {
                in Long.MIN_VALUE until QUIET_MS -> null
                in QUIET_MS until QUIET_MS + BUSY_MS -> SubtitleSyncNotice.Busy
                in QUIET_MS + BUSY_MS until QUIET_MS + BUSY_MS + SMALL_MS -> SubtitleSyncNotice.BusySmall
                // On a slow line it can wait minutes for the film to buffer. How it ends is still said.
                else -> null
            }
        }
        return when (outcome) {
            // Nobody waited for it, so there is nothing to report.
            SubtitleSyncNotice.Synced, SubtitleSyncNotice.Switched ->
                outcome.takeIf { endedAt - startedAtMs >= QUIET_MS && nowMs - endedAt < DONE_MS }
            SubtitleSyncNotice.Failed -> outcome.takeIf { nowMs - endedAt < FAILED_MS }
            else -> null
        }
    }

    /** Null when nothing changes by itself any more. */
    fun nextChangeInMs(nowMs: Long): Long? {
        if (firstUrl == null) return null
        val endedAt = endedAtMs
        val at = if (endedAt == null) {
            listOf(QUIET_MS, QUIET_MS + BUSY_MS, QUIET_MS + BUSY_MS + SMALL_MS).map { startedAtMs + it }
        } else {
            listOf(endedAt + if (outcome == SubtitleSyncNotice.Failed) FAILED_MS else DONE_MS)
        }
        return at.firstOrNull { it > nowMs }?.let { it - nowMs }
    }

    companion object {
        const val QUIET_MS = 2_000L
        const val BUSY_MS = 5_000L
        const val SMALL_MS = 60_000L
        const val DONE_MS = 3_000L
        const val FAILED_MS = 6_000L
    }
}

/** Where the subtitles stand while the start of a film is held for them. */
internal enum class SubtitleStart {
    /** Not known yet whether subtitles turn on, or which. */
    Deciding,
    Syncing,

    /** In sync, not needed, given up, or no subtitles at all: nothing left to wait for. */
    Settled,
}

/**
 * @param picked the player has made its own choice of subtitles for this film.
 * @param addonSubtitleOn that choice is a downloaded file, the only kind that is ever synced.
 * @param pickedForMs how long ago that was; the sync starts a moment later, not in the same instant.
 */
internal fun subtitleStart(
    picked: Boolean,
    addonSubtitleOn: Boolean,
    state: AutoSyncState?,
    pickedForMs: Long,
): SubtitleStart = when {
    state == AutoSyncState.IN_PROGRESS -> SubtitleStart.Syncing
    state != null -> SubtitleStart.Settled
    !picked -> SubtitleStart.Deciding
    pickedForMs < (if (addonSubtitleOn) 1_500L else 500L) -> SubtitleStart.Deciding
    else -> SubtitleStart.Settled
}
