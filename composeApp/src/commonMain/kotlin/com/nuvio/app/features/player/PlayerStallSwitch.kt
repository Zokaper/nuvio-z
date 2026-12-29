package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.nuvio.app.core.network.NetworkStatusRepository
import com.nuvio.app.features.downloads.LocalPlaybackPolicy
import com.nuvio.app.features.downloads.SourceFactsExtractor
import com.nuvio.app.features.playback.FailoverResume
import com.nuvio.app.features.playback.OpenedFile
import com.nuvio.app.features.playback.PlaybackMode
import com.nuvio.app.features.playback.PlaybackRecoveryRepository
import com.nuvio.app.features.playback.PlaybackSourceSelector
import com.nuvio.app.features.playback.SourceStallWatch
import com.nuvio.app.features.playback.awaitSwappedFile
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.watchparty.WatchPartyRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.stall_not_now
import nuvio.composeapp.generated.resources.stall_offer_detail
import nuvio.composeapp.generated.resources.stall_offer_detail_unnamed
import nuvio.composeapp.generated.resources.stall_offer_title
import nuvio.composeapp.generated.resources.stall_switch
import nuvio.composeapp.generated.resources.stall_switched_title
import nuvio.composeapp.generated.resources.stall_undo
import org.jetbrains.compose.resources.stringResource
import kotlin.time.TimeSource

/**
 * What happens when a source keeps stopping.
 *
 * Instant switches by itself and offers Undo, but only away from a source it picked. Everything else asks,
 * because a source the viewer chose is theirs to give up. The place is kept, quality never goes up, and a file
 * that turns out to be a different cut is put back.
 */
internal sealed interface StallNotice {
    val label: String

    data class Offer(val next: StreamItem, override val label: String) : StallNotice
    data class Switched(val previous: StreamItem, override val label: String) : StallNotice
}

internal data class StallSwap(val previous: StreamItem, val previousDurationMs: Long, val announce: Boolean)

private val stallLog = Logger.withTag("PlaybackStartup")
private val stallClock = TimeSource.Monotonic.markNow()
private fun stallNowMs(): Long = stallClock.elapsedNow().inWholeMilliseconds

private const val SAMPLE_MS = 500L

/** After a no, an undo or an empty search, the same source is left alone this long. */
private const val SNOOZE_MS = 5 * 60_000L

/** Long enough to read and reach for, short enough not to become part of the picture. */
private const val OFFER_VISIBLE_MS = 20_000L
private const val SWITCHED_VISIBLE_MS = 10_000L

private fun PlayerScreenRuntime.canWatchForStalls(): Boolean =
    activeTorrentInfoHash == null &&
        !LocalPlaybackPolicy.isLocalSource(activeSourceUrl) &&
        activeStream != null &&
        // A party moves together, on its own rules.
        WatchPartyRepository.uiState.value.party == null

@Composable
internal fun PlayerScreenRuntime.BindStallSwitchEffect() {
    LaunchedEffect(Unit) { PlaybackRecoveryRepository.ensureLoaded() }
    val preferences by PlaybackRecoveryRepository.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(activePlaybackKey, firstFrameReached, preferences.switchWhenStalling) {
        if (!preferences.switchWhenStalling || !firstFrameReached) return@LaunchedEffect
        var watch = SourceStallWatch.State()
        while (true) {
            delay(SAMPLE_MS)
            val snapshot = playbackSnapshot
            val now = stallNowMs()
            // Live has no length, and no spot to carry on from.
            if (snapshot.durationMs <= 0L || !canWatchForStalls()) continue
            watch = SourceStallWatch.observe(
                watch,
                SourceStallWatch.Sample(
                    nowMs = now,
                    positionMs = snapshot.positionMs,
                    isWaiting = snapshot.isLoading,
                    wantsToPlay = shouldPlayNow && !snapshot.isEnded,
                    isExcused = connectionLost || isScrubbingTimeline || errorMessage != null ||
                        stallNotice != null || showSourcesPanel || now < stallSnoozedUntilMs,
                ),
            )
            if (watch.verdict == SourceStallWatch.Verdict.Fine) continue
            val verdict = watch.verdict
            watch = SourceStallWatch.State()
            if (NetworkStatusRepository.isConnectionLost()) continue
            onSourceStruggling(verdict)
        }
    }
    LaunchedEffect(stallSwap) {
        val swap = stallSwap ?: return@LaunchedEffect
        val sameCut = awaitSwappedFile(
            previousDurationMs = swap.previousDurationMs,
            reports = snapshotFlow { OpenedFile(playbackSnapshot.durationMs, firstFrameReached) },
        )
        stallSwap = null
        // The chain can end up back where it started, and then nothing was switched.
        if (activeStream === swap.previous) return@LaunchedEffect
        if (!sameCut) {
            stallLog.w {
                "stall switch: different cut (${playbackSnapshot.durationMs}ms against ${swap.previousDurationMs}ms), going back"
            }
            stallSnoozedUntilMs = stallNowMs() + SNOOZE_MS
            switchToReplacement(swap.previous)
        } else if (swap.announce) {
            stallNotice = StallNotice.Switched(swap.previous, stallLabel(activeStream))
        }
    }
    LaunchedEffect(stallNotice) {
        when (stallNotice) {
            null -> return@LaunchedEffect
            is StallNotice.Offer -> {
                delay(OFFER_VISIBLE_MS)
                // Still stopped: whoever stepped away has to find it when they are back, not a spinner with no way on.
                snapshotFlow { playbackSnapshot.isLoading && shouldPlay && errorMessage == null && !connectionLost }
                    .first { waiting -> !waiting }
                stallSnoozedUntilMs = stallNowMs() + SNOOZE_MS
            }
            is StallNotice.Switched -> delay(SWITCHED_VISIBLE_MS)
        }
        stallNotice = null
    }
    LaunchedEffect(activeVideoId) {
        stallNotice = null
        stallSwap = null
        stallSnoozedUntilMs = 0L
    }
}

private suspend fun PlayerScreenRuntime.onSourceStruggling(verdict: SourceStallWatch.Verdict) {
    val struggling = activeStream ?: return
    val next = findReplacementSource()
    // The search takes a moment, long enough for the viewer to have done something about it.
    if (activeStream !== struggling || errorMessage != null) return
    val switchesItself = playerSettingsUiState.playbackMode == PlaybackMode.INSTANT && activeSourceAutoPicked
    stallLog.w {
        "stall switch: $verdict at ${playbackSnapshot.positionMs}ms source=${stallLabel(struggling)} " +
            "next=${next?.let(::stallLabel) ?: "none"} automatic=$switchesItself"
    }
    when {
        next == null -> stallSnoozedUntilMs = stallNowMs() + SNOOZE_MS
        switchesItself -> swapStalledSource(struggling, next, announce = true)
        else -> stallNotice = StallNotice.Offer(next, stallLabel(next))
    }
}

private fun PlayerScreenRuntime.swapStalledSource(from: StreamItem, to: StreamItem, announce: Boolean) {
    stallNotice = null
    stallSwap = StallSwap(from, playbackSnapshot.durationMs, announce)
    // If the new one dies before its first frame, the chain behind it still starts from here.
    if (launchSourceChainActive) {
        FailoverResume.record(
            videoId = activeVideoId,
            hasStarted = true,
            lastPlayedMs = placeToKeepMs(),
            paused = isPausedByViewer,
        )
    }
    switchToReplacement(to)
}

private fun stallLabel(stream: StreamItem?): String =
    stream?.let { PlaybackSourceSelector.describe(SourceFactsExtractor.extract(it)) }.orEmpty()

/** The pill's buttons, from the phone's overlay and desktop's controls page alike. */
internal fun PlayerScreenRuntime.handleStallAction(type: String): Boolean {
    val notice = stallNotice
    stallNotice = null
    when {
        type == "stallSwitch" && notice is StallNotice.Offer ->
            activeStream?.let { swapStalledSource(it, notice.next, announce = false) }
        type == "stallUndo" && notice is StallNotice.Switched -> {
            stallSnoozedUntilMs = stallNowMs() + SNOOZE_MS
            failedSourceKeys -= replacementKey(notice.previous)
            scope.launch { switchToReplacement(notice.previous) }
        }
        type == "stallNotNow" -> stallSnoozedUntilMs = stallNowMs() + SNOOZE_MS
    }
    return true
}

@Composable
internal fun PlayerScreenRuntime.rememberStallStatus(): PartyStatusBridgeState? = when (val notice = stallNotice) {
    null -> null
    is StallNotice.Offer -> PartyStatusBridgeState(
        visible = true,
        kind = "SourceNotFound",
        text = stringResource(Res.string.stall_offer_title),
        detail = if (notice.label.isBlank()) {
            stringResource(Res.string.stall_offer_detail_unnamed)
        } else {
            stringResource(Res.string.stall_offer_detail, notice.label)
        },
        tone = "warning",
        action = "stallSwitch",
        actionLabel = stringResource(Res.string.stall_switch),
        secondaryAction = "stallNotNow",
        secondaryActionLabel = stringResource(Res.string.stall_not_now),
    )
    is StallNotice.Switched -> PartyStatusBridgeState(
        visible = true,
        kind = "SourceActivity",
        text = stringResource(Res.string.stall_switched_title),
        detail = notice.label,
        tone = "neutral",
        action = "stallUndo",
        actionLabel = stringResource(Res.string.stall_undo),
    )
}
