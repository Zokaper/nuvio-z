package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import co.touchlab.kermit.Logger
import com.nuvio.app.features.autosync.AutoSyncPreferencesRepository
import com.nuvio.app.features.autosync.AutoSyncSyncedSubtitle
import com.nuvio.app.features.autosync.SubtitleStart
import com.nuvio.app.features.autosync.SubtitleSyncNotice
import com.nuvio.app.features.autosync.SubtitleSyncProgress
import com.nuvio.app.features.autosync.subtitleStart
import com.nuvio.app.features.watchparty.WatchPartyRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.zsubsync_busy
import nuvio.composeapp.generated.resources.zsubsync_choose_another
import nuvio.composeapp.generated.resources.zsubsync_failed
import nuvio.composeapp.generated.resources.zsubsync_switched
import nuvio.composeapp.generated.resources.zsubsync_synced
import org.jetbrains.compose.resources.stringResource
import kotlin.time.TimeSource

private val syncNoticeLog = Logger.withTag("PlaybackStartup")

/** [PartyStatusBridgeState.kind] of each notice; the phone's pill and desktop's page draw their icons by it. */
internal const val SUBTITLE_SYNC_BUSY = "SubtitleSyncBusy"
internal const val SUBTITLE_SYNC_SMALL = "SubtitleSyncSmall"
internal const val SUBTITLE_SYNC_DONE = "SubtitleSyncDone"
internal const val SUBTITLE_SYNC_FAILED = "SubtitleSyncFailed"

/** The notice's button. Desktop's page opens its own subtitle menu as well as sending this. */
internal const val SUBTITLE_SYNC_CHOOSE = "subtitleSyncChoose"
internal const val SUBTITLE_SYNC_PLAY_NOW = "subtitleSyncPlayNow"

/** Whether a pill keeps its words and buttons while the controls are hidden. */
internal fun PartyStatusBridgeState.standsAlone(): Boolean = action.startsWith("stall") || kind.startsWith("SubtitleSync")

@Composable
internal fun PlayerScreenRuntime.BindSubtitleSyncNotice() {
    LaunchedEffect(Unit) {
        val clock = TimeSource.Monotonic.markNow()
        var progress = SubtitleSyncProgress()
        AutoSyncSyncedSubtitle.status.collectLatest { status ->
            progress = progress.on(status, clock.elapsedNow().inWholeMilliseconds)
            while (true) {
                val now = clock.elapsedNow().inWholeMilliseconds
                subtitleSyncNotice = progress.notice(now)
                delay(progress.nextChangeInMs(now) ?: break)
            }
        }
    }
    val key = subtitleHoldKey
    LaunchedEffect(key, activeSourceUrl) {
        if (!holdsStartForSubtitles) return@LaunchedEffect
        subtitleHoldStartedFor = key
        subtitleHoldSecondsLeft = null
        val limitMs = AutoSyncPreferencesRepository.waitForSyncSeconds.value * 1_000L
        // Opening the source is not part of the wait: a slow one would use it all up.
        while (playbackSnapshot.isLoading || playbackSnapshot.durationMs <= 0L) {
            if (!holdsStartForSubtitles) return@LaunchedEffect
            delay(HOLD_TICK_MS)
        }
        val ready = TimeSource.Monotonic.markNow()
        var pickedAtMs: Long? = null
        while (holdsStartForSubtitles) {
            val waitedMs = ready.elapsedNow().inWholeMilliseconds
            pickedAtMs = if (preferredSubtitleSelectionApplied) pickedAtMs ?: waitedMs else null
            val stage = subtitleStart(
                picked = pickedAtMs != null,
                addonSubtitleOn = selectedAddonSubtitleId != null,
                state = AutoSyncSyncedSubtitle.status.value?.state,
                pickedForMs = waitedMs - (pickedAtMs ?: waitedMs),
            )
            when {
                stage == SubtitleStart.Settled -> startWithoutWaiting("subtitles settled after ${waitedMs}ms")
                waitedMs >= limitMs -> startWithoutWaiting("time is up after ${waitedMs}ms")
                // Most films need no wait at all, and this is over before anybody could read it.
                stage == SubtitleStart.Syncing || waitedMs >= HOLD_QUIET_MS ->
                    subtitleHoldSecondsLeft = ((limitMs - waitedMs + 999L) / 1_000L).toInt()
            }
            delay(HOLD_TICK_MS)
        }
    }
}

private const val HOLD_TICK_MS = 200L
private const val HOLD_QUIET_MS = 1_500L

/** The film being started. A new source for the same one is not a new start. */
private val PlayerScreenRuntime.subtitleHoldKey: String get() = playbackSession.videoId

/**
 * "Wait for subtitle sync before playing": the film is loaded and stands at its first picture, behind the
 * loading screen. Never in Watch Together, where everybody starts together.
 *
 * True from the first frame of composition, so the engine is never told to play and then to stop.
 */
internal val PlayerScreenRuntime.holdsStartForSubtitles: Boolean
    get() {
        AutoSyncPreferencesRepository.ensureLoaded()
        if (AutoSyncPreferencesRepository.waitForSyncSeconds.value <= 0) return false
        val key = subtitleHoldKey
        if (subtitleHoldOverFor == key || errorMessage != null) return false
        // Once a film has begun it is not held any more, whatever is learned about it later.
        if (subtitleHoldFirstFrameFor == key && subtitleHoldStartedFor != key) return false
        return AutoSyncPreferencesRepository.preferredSubtitleAutoSyncOnStart.value &&
            activeTorrentInfoHash == null &&
            (activeSourceUrl.startsWith("https://", ignoreCase = true) || activeSourceUrl.startsWith("http://", ignoreCase = true)) &&
            WatchPartyRepository.uiState.value.party == null
    }

internal fun PlayerScreenRuntime.noteFirstFrameForSubtitleHold() {
    // The last word of the episode before can arrive once the next one is being opened. It is not about this one.
    if (!holdsStartForSubtitles) subtitleHoldFirstFrameFor = subtitleHoldKey
}

/** Whether the engine should be playing: the viewer wants it to, and nothing is being waited for. */
internal val PlayerScreenRuntime.shouldPlayNow: Boolean get() = shouldPlay && !holdsStartForSubtitles && !noticeClipRefused

/** Ends the wait. The sync itself goes on. */
internal fun PlayerScreenRuntime.startWithoutWaiting(reason: String) {
    if (!holdsStartForSubtitles) return
    syncNoticeLog.i { "subtitle hold over: $reason" }
    subtitleHoldOverFor = subtitleHoldKey
    subtitleHoldSecondsLeft = null
}

@Composable
internal fun PlayerScreenRuntime.rememberSubtitleSyncStatus(): PartyStatusBridgeState? = subtitleSyncNotice?.let { subtitleSyncStatus(it) }

@Composable
internal fun subtitleSyncStatus(notice: SubtitleSyncNotice): PartyStatusBridgeState = when (notice) {
    SubtitleSyncNotice.Busy, SubtitleSyncNotice.BusySmall -> PartyStatusBridgeState(
        visible = true,
        kind = if (notice == SubtitleSyncNotice.Busy) SUBTITLE_SYNC_BUSY else SUBTITLE_SYNC_SMALL,
        text = stringResource(Res.string.zsubsync_busy),
    )
    SubtitleSyncNotice.Synced, SubtitleSyncNotice.Switched -> PartyStatusBridgeState(
        visible = true,
        kind = SUBTITLE_SYNC_DONE,
        text = stringResource(if (notice == SubtitleSyncNotice.Synced) Res.string.zsubsync_synced else Res.string.zsubsync_switched),
    )
    SubtitleSyncNotice.Failed -> PartyStatusBridgeState(
        visible = true,
        kind = SUBTITLE_SYNC_FAILED,
        text = stringResource(Res.string.zsubsync_failed),
        action = SUBTITLE_SYNC_CHOOSE,
        actionLabel = stringResource(Res.string.zsubsync_choose_another),
    )
}
