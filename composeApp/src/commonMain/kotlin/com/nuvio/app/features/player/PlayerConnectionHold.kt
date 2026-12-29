package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.nuvio.app.core.network.NetworkStatusRepository
import com.nuvio.app.core.network.PlatformLink
import com.nuvio.app.core.network.PlatformLinkState
import com.nuvio.app.core.network.isBrokenConnection
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.downloads.LocalPlaybackPolicy
import com.nuvio.app.features.playback.PlaybackLoadingController
import com.nuvio.app.features.streams.StreamsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.player_offline_detail
import nuvio.composeapp.generated.resources.player_offline_title
import nuvio.composeapp.generated.resources.player_source_away_detail
import nuvio.composeapp.generated.resources.player_source_away_title
import org.jetbrains.compose.resources.stringResource

/**
 * A lost connection is not a dead source.
 *
 * On a real phone (2026-12-23) a dropped connection failed one source after another: all three were
 * spent in seven seconds and the viewer was left on an error, with nothing wrong but the Wi-Fi. So
 * before any source is blamed the player asks whether anything at all is reachable. If nothing is, it
 * says so, waits, and opens the same source again at the same spot.
 */
private val holdLog = Logger.withTag("PlaybackStartup")

/** How long an engine that is only buffering may take to recover by itself once back online. */
private const val SELF_RECOVERY_MS = 4_000L

/** An ordinary rebuffer ends sooner than this, so it is not worth a network check. */
private const val STALL_CHECK_MS = 6_000L
private const val STALL_CHECK_LINK_DOWN_MS = 1_000L

/** How long a source that was playing may be out of reach before the viewer is asked to choose. */
private const val SOURCE_HOLD_MS = 60_000L
private const val SOURCE_HOLD_AGAIN_MS = 60_000L
private const val SOURCE_POLL_MS = 2_000L
private const val SOURCE_CHECK_MS = 5_000L

/** Hands an engine error on, unless the connection is what failed. */
internal fun PlayerScreenRuntime.handlePlaybackError(message: String?) {
    if (message == null) {
        failPlaybackFatally(null)
        return
    }
    // The answer to the first error covers whatever follows it from the same source.
    if (connectionCheckJob?.isActive == true) return
    val failedKey = activePlaybackKey
    connectionCheckJob = scope.launch {
        if (waitOutLostConnection(sourceFailed = true)) return@launch
        // The check takes a moment, long enough for the viewer to have picked something else.
        if (activePlaybackKey != failedKey) return@launch
        if (waitOutUnreachableSource()) return@launch
        if (activePlaybackKey != failedKey) return@launch
        if (!tryRefreshExpiredLinkAfterError(message)) failPlaybackFatally(message)
    }
}

/**
 * Suspends while there is no connection and then opens the source again.
 *
 * @param sourceFailed the engine has given up, rather than merely run out of buffer.
 * @return false when there is a connection, so the trouble is the source's own.
 */
internal suspend fun PlayerScreenRuntime.waitOutLostConnection(sourceFailed: Boolean): Boolean {
    if (!needsInternet(activeSourceUrl) || activeTorrentInfoHash != null) return false
    val key = activePlaybackKey
    if (!NetworkStatusRepository.isConnectionLost()) return false
    if (connectionLost) {
        // The error and the startup clock can both notice. One of them reopens the source.
        snapshotFlow { connectionLost }.first { !it }
        return true
    }
    if (activePlaybackKey != key) return true
    holdLog.w { "connection lost: holding $activeStreamTitle at ${lastPlayedPositionMs}ms sourceFailed=$sourceFailed" }
    connectionLost = true
    try {
        NetworkStatusRepository.awaitConnection()
        if (activePlaybackKey != key) return true
        if (!sourceFailed) {
            // Cancelled from outside as soon as the buffer fills again.
            connectionLost = false
            delay(SELF_RECOVERY_MS)
        }
        reopenAfterHold()
    } finally {
        connectionLost = false
    }
    return true
}

private fun PlayerScreenRuntime.reopenAfterHold() {
    val positionMs = lastPlayedPositionMs.takeIf { it > 0L } ?: activeInitialPositionMs.coerceAtLeast(0L)
    holdLog.i { "connection back: reopening $activeStreamTitle at ${positionMs}ms" }
    errorMessage = null
    playerController?.reopen(
        positionMs = partyNativeStartPosition(positionMs, partyGuestOwnsPosition()) ?: 0L,
        playWhenReady = shouldPlayNow,
    )
}

/**
 * Waits for a source that was playing and whose server cannot be reached, when nothing else can be either.
 *
 * The internet can be there while the way to one server is not. An iPhone asked three times in five seconds,
 * blamed the source and closed the player; forty seconds later the same source would have played on, and a
 * friend in a party stayed outside (2026-12-26). A backup that can be reached is the better answer, and a
 * server that answers with a refusal is no connection trouble, so neither of those waits. A backup that is out
 * of reach as well says the trouble is on the way, and going through them all would only end on the problem page.
 *
 * @return true when the source was opened again, or something else is playing by now.
 */
private suspend fun PlayerScreenRuntime.waitOutUnreachableSource(): Boolean {
    if (!firstFrameReached || activeTorrentInfoHash != null || !isOnAnotherMachine(activeSourceUrl)) return false

    val now = Clock.System.now().toEpochMilliseconds()
    // Opened again and gone again within the minute: it is not coming back, and the viewer should be told.
    if (now - sourceHeldAtMs < SOURCE_HOLD_AGAIN_MS) return false
    val key = activePlaybackKey
    val url = activeSourceUrl
    val headers = activeSourceHeaders
    if (canReachServerOf(url, headers) || activePlaybackKey != key) return activePlaybackKey != key
    val backup = (if (launchSourceChainActive) StreamsRepository.nextAutomaticBackup else null)
        ?: nextEpisodeFallbacks.firstOrNull()
    if (backup != null) {
        // A link that still has to be fetched cannot be tried from here, so it gets its turn.
        val backupUrl = backup.playableDirectUrl ?: return false
        val backupHeaders = sanitizePlaybackHeaders(backup.behaviorHints.proxyHeaders?.request)
        if (canReachServerOf(backupUrl, backupHeaders) || activePlaybackKey != key) return activePlaybackKey != key
    }
    holdLog.w { "source out of reach: holding $activeStreamTitle at ${lastPlayedPositionMs}ms" }
    connectionLost = true
    sourceOutOfReach = true
    try {
        val isBack = withTimeoutOrNull(SOURCE_HOLD_MS) {
            do delay(SOURCE_POLL_MS) while (activePlaybackKey == key && !canReachServerOf(url, headers))
            true
        } == true
        if (activePlaybackKey != key) return true
        if (!isBack) return false
        sourceHeldAtMs = Clock.System.now().toEpochMilliseconds()
        reopenAfterHold()
    } finally {
        connectionLost = false
        sourceOutOfReach = false
    }
    return true
}

/** Any answer will do, a refusal too. Silence is not this: a source that hangs has its own clock. */
private suspend fun canReachServerOf(url: String, headers: Map<String, String>): Boolean = try {
    withTimeoutOrNull(SOURCE_CHECK_MS) {
        httpRequestRaw("GET", url, headers + ("Range" to "bytes=0-0"), body = "", maxResponseBodyBytes = 1)
    }
    true
} catch (error: CancellationException) {
    throw error
} catch (error: Throwable) {
    !error.isBrokenConnection()
}

/** Watches for a buffer that ran dry because the connection went, which no engine reports quickly. */
@Composable
internal fun PlayerScreenRuntime.BindConnectionHoldEffect() {
    val link by PlatformLink.state.collectAsStateWithLifecycle()
    val stalled = firstFrameReached && playbackSnapshot.isLoading && errorMessage == null
    LaunchedEffect(activePlaybackKey, stalled) {
        if (!stalled) return@LaunchedEffect
        delay(if (link == PlatformLinkState.Down) STALL_CHECK_LINK_DOWN_MS else STALL_CHECK_MS)
        while (true) {
            if (connectionCheckJob?.isActive != true) waitOutLostConnection(sourceFailed = false)
            delay(STALL_CHECK_MS)
        }
    }
    // Before the first frame the loading surface covers the player, so it has to say it instead.
    val stage = when {
        !connectionLost -> null
        sourceOutOfReach -> stringResource(Res.string.player_source_away_title)
        else -> stringResource(Res.string.player_offline_title)
    }
    DisposableEffect(stage) {
        PlaybackLoadingController.stageNote = stage
        onDispose { PlaybackLoadingController.stageNote = null }
    }
}

/** Keeps a stream that stopped early from counting as a finished one. Desktop guards inside its engine. */
internal fun PlayerScreenRuntime.guardStreamEnd(raw: PlayerPlaybackSnapshot): PlayerPlaybackSnapshot =
    when (val decision = streamEndGuard.evaluate(
            activeSourceUrl,
            raw,
            Clock.System.now().toEpochMilliseconds(),
            playerController?.seekLog,
        )) {
        PrematureEndOfStreamGuard.Decision.Pass -> raw
        PrematureEndOfStreamGuard.Decision.Suppress -> PrematureEndOfStreamGuard.masked(raw, streamEndGuard.placeMs)
        is PrematureEndOfStreamGuard.Decision.Recover -> {
            holdLog.w {
                "premature end of stream: position=${decision.positionMs}ms duration=${decision.durationMs}ms " +
                    "attempt=${decision.attempt} recovering seekTo=${decision.targetMs}ms"
            }
            playerController?.seekTo(decision.targetMs)
            if (decision.resume) playerController?.play()
            PrematureEndOfStreamGuard.masked(raw, streamEndGuard.placeMs)
        }
        is PrematureEndOfStreamGuard.Decision.Fail -> {
            holdLog.e { "premature end of stream: position=${decision.positionMs}ms recoveries exhausted" }
            lastPlayedPositionMs = decision.positionMs
            handlePlaybackError(PrematureEndOfStreamGuard.FAILURE_MESSAGE)
            PrematureEndOfStreamGuard.masked(raw, streamEndGuard.placeMs)
        }
    }

/** What the player says while it waits, or null. */
@Composable
internal fun PlayerScreenRuntime.rememberConnectionStatus(): PartyStatusBridgeState? =
    if (!connectionLost) {
        null
    } else {
        PartyStatusBridgeState(
            visible = true,
            kind = "Offline",
            text = stringResource(
                if (sourceOutOfReach) Res.string.player_source_away_title else Res.string.player_offline_title,
            ),
            detail = stringResource(
                if (sourceOutOfReach) Res.string.player_source_away_detail else Res.string.player_offline_detail,
            ),
            tone = "warning",
        )
    }

/** Something the way to can be lost: a source on the internet or a server in the house, not a file or a service on this device. */
internal fun isOnAnotherMachine(url: String): Boolean {
    if (needsInternet(url)) return true
    if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) return false
    val host = url.substringAfter("://").substringBefore('/').substringAfterLast('@').lowercase()
    return !(host.startsWith("127.") || host.startsWith("[::1]") || host.substringBefore(':') == "localhost")
}

/** Downloads, and servers in the house, play without the internet. */
internal fun needsInternet(url: String): Boolean {
    if (LocalPlaybackPolicy.isLocalSource(url)) return false
    val scheme = url.substringBefore("://", "").lowercase()
    if (scheme != "http" && scheme != "https") return false
    val host = url.substringAfter("://").substringBefore('/').substringAfterLast('@').lowercase()
    if (host.startsWith("[")) return !(host.startsWith("[::1]") || host.startsWith("[fe80") || host.startsWith("[fd"))
    val name = host.substringBefore(':')
    if (name == "localhost" || name.endsWith(".local") || '.' !in name) return false
    val octets = name.split('.').map { it.toIntOrNull() ?: return true }
    if (octets.size != 4) return true
    return when (octets[0]) {
        127, 10 -> false
        192 -> octets[1] != 168
        172 -> octets[1] !in 16..31
        169 -> octets[1] != 254
        else -> true
    }
}
