package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.nuvio.app.core.deeplink.AppDeepLinkRepository
import com.nuvio.app.core.deeplink.buildDownloadsDeepLinkUrl
import com.nuvio.app.features.debrid.TorboxStatus
import com.nuvio.app.features.details.parseRuntimeMinutes
import com.nuvio.app.features.downloads.LocalPlaybackPolicy
import com.nuvio.app.features.playback.PlaybackDurationPlausibility
import com.nuvio.app.features.playback.PlaybackProblem
import com.nuvio.app.features.playback.PlaybackProblemAction
import com.nuvio.app.features.playback.PlaybackProblemKind
import com.nuvio.app.features.playback.PlaybackSourceSelector
import com.nuvio.app.features.playback.playbackProblemActions
import com.nuvio.app.features.playback.playbackProblemMinutes
import com.nuvio.app.features.report.ProblemReports
import com.nuvio.app.features.report.ReportOrigin
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.watchparty.WatchPartyRepository
import com.nuvio.app.features.watchparty.matchesPlayback
import com.nuvio.app.features.watchprogress.ResumePromptRepository
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.player_no_supported_video_track
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** What the player's own error is, in terms the viewer can act on, or null while nothing is wrong. */
@Composable
internal fun PlayerScreenRuntime.rememberPlaybackProblem(): PlaybackProblem? {
    val cannotDecodeMessage = stringResource(Res.string.player_no_supported_video_track)
    return playbackProblem(cannotDecodeMessage)
}

private fun PlayerScreenRuntime.playbackProblem(cannotDecodeMessage: String): PlaybackProblem? {
    val message = errorMessage ?: return null
    val cannotDecode = message == cannotDecodeMessage
    // A party agrees on its source together, so nothing here may move one member off it alone.
    val inParty = WatchPartyRepository.uiState.value.party?.matchesPlayback(parentMetaId, playbackSession.videoId) == true
    val canSearch = activeVideoId != null && activeTorrentInfoHash == null && !inParty
    // A next episode's own backups. The stream route shows its own screen for the chain it launched with.
    val triedCount = episodeSourceChain?.triedWhenSpent(activeVideoId) ?: 0
    return PlaybackProblem(
        kind = when {
            LocalPlaybackPolicy.isLocalSource(activeSourceUrl) -> PlaybackProblemKind.DamagedDownload
            cannotDecode -> PlaybackProblemKind.CannotDecode
            firstFrameReached && !isPlayingNoticeClip() -> PlaybackProblemKind.StoppedWorking
            triedCount > 0 -> PlaybackProblemKind.NoneWouldPlay
            else -> PlaybackProblemKind.DidNotStart
        },
        triedCount = triedCount,
        minutesIn = playbackProblemMinutes(placeToKeepMs()),
        hasNextSource = canSearch && !replacementSearchFailed,
        canChooseSource = activeVideoId != null,
        fromTorbox = TorboxStatus.serves(activeStream, activeSourceFacts, activeSourceUrl),
    )
}

/** "Report this" on the error screen. */
internal fun PlayerScreenRuntime.reportPlaybackProblem() = ProblemReports.open(
    ReportOrigin.PlaybackError,
    listOfNotNull(
        args.title, activeEpisodeCode(), PlaybackSourceSelector.describe(activeSourceFacts), args.streamTitle, errorMessage,
        "started=$firstFrameReached at=${placeToKeepMs() / 1000}s",
    ).filter { it.isNotBlank() }.joinToString(" | "),
)

internal fun PlayerScreenRuntime.handleProblemAction(action: PlaybackProblemAction) {
    if (replacementJob?.isActive == true && action != PlaybackProblemAction.GoBack) return
    when (action) {
        PlaybackProblemAction.NextSource -> replacementJob = scope.launch {
            val stream = findReplacementSource()
            if (errorMessage == null) return@launch
            if (stream == null) {
                // Nothing suitable is left, so the button goes and the list, which has everything, opens.
                replacementSearchFailed = true
                openSourcesPanel()
            } else {
                shouldPlay = true
                switchToReplacement(stream)
            }
        }
        // The list opens over this screen. Picking from it starts the source and clears the error.
        PlaybackProblemAction.ChooseSource,
        PlaybackProblemAction.StreamInstead,
        -> openSourcesPanel()
        PlaybackProblemAction.TryAgain -> {
            val place = placeToKeepMs()
            errorMessage = null
            problemIsTentative = false
            noticeClipSourceUrl = null
            shouldPlay = true
            startupRetries++
            playerController?.reopen(positionMs = place, playWhenReady = true)
        }
        PlaybackProblemAction.OpenDownloads -> {
            requestBack()
            AppDeepLinkRepository.handleUrl(buildDownloadsDeepLinkUrl())
        }
        PlaybackProblemAction.GoBack -> requestBack()
    }
}

/** An add-on's own clip ("Failed to download", "being prepared") is playing where the title should be. */
internal fun PlayerScreenRuntime.isPlayingNoticeClip(): Boolean = PlaybackDurationPlausibility.isNoticeClip(
    reportedDurationMs = playbackSnapshot.durationMs,
    expectedRuntimeMinutes = args.expectedRuntimeMinutes,
    titleRuntimeMinutes = parseRuntimeMinutes(playerMeta?.runtime),
    isSpecial = activeSeasonNumber == 0,
    servedTooSmall = noticeClipSourceUrl == activeSourceUrl,
)

/** The viewer has been told about the clip, so it does not play on under the message. */
internal val PlayerScreenRuntime.noticeClipRefused: Boolean
    get() = errorMessage != null && noticeClipSourceUrl == activeSourceUrl

/** Moves to [stream] without losing the viewer's place, or starting a film they had paused. */
internal fun PlayerScreenRuntime.switchToReplacement(stream: StreamItem) {
    sourceReplacedForVideoId = activeVideoId
    switchToSource(stream)
}

/** Desktop's controls page sends the button's position. */
internal fun PlayerScreenRuntime.handleProblemActionAt(index: Int): Boolean {
    val cannotDecodeMessage = runBlocking { getString(Res.string.player_no_supported_video_track) }
    val action = playbackProblem(cannotDecodeMessage)?.let(::playbackProblemActions)?.getOrNull(index) ?: return false
    handleProblemAction(action)
    return true
}

/** "S1 E3", or null for a film. */
internal fun PlayerScreenRuntime.activeEpisodeCode(): String? {
    val season = activeSeasonNumber ?: return null
    val episode = activeEpisodeNumber ?: return null
    return "S$season E$episode"
}

/**
 * Whether a source the viewer picked by hand is watched for never starting.
 *
 * Classic used to have no limit at all: a dead source spun until they gave up. It is never switched for them.
 */
internal fun PlayerScreenRuntime.offersStartupHelp(): Boolean =
    args.onFatalPlaybackError == null &&
        activeTorrentInfoHash == null &&
        !LocalPlaybackPolicy.isLocalSource(activeSourceUrl) &&
        WatchPartyRepository.uiState.value.party == null

@Composable
internal fun PlayerScreenRuntime.BindProblemEffects() {
    // The startup clock can be wrong about a very slow source. If the picture arrives after all, get out of its way.
    LaunchedEffect(firstFrameReached, errorMessage) {
        if (errorMessage == null) problemIsTentative = false
        if (firstFrameReached && problemIsTentative) {
            problemIsTentative = false
            errorMessage = null
        }
    }
    // Somebody writing a report is not watching. A party carries on: pausing would stop it for everyone.
    LaunchedEffect(Unit) {
        ProblemReports.state.map { it.isOpen }.distinctUntilChanged().collectLatest { writing ->
            if (!writing || !shouldPlay || errorMessage != null || partyOwnsTransport()) return@collectLatest
            shouldPlay = false
            try {
                awaitCancellation()
            } finally {
                shouldPlay = true
            }
        }
    }
    LaunchedEffect(activeVideoId) {
        failedSourceKeys.clear()
        replacementSearchFailed = false
        // The route notes the episode it opened. After a binge the launch prompt offered one already finished.
        activeVideoId?.let(ResumePromptRepository::markPlayerEntered)
    }
}
