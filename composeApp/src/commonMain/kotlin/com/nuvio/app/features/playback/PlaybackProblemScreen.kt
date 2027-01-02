package com.nuvio.app.features.playback

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.nuvioConsumePointerEvents
import com.nuvio.app.core.ui.nuvioRemoteModal
import com.nuvio.app.core.ui.nuvioRemoteStart
import com.nuvio.app.core.ui.nuvioTypeScale
import com.nuvio.app.features.debrid.TorboxState
import com.nuvio.app.features.debrid.TorboxStatus
import com.nuvio.app.features.debrid.rememberTorboxState
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** What the screen says, in words. Desktop's native controls page draws the same ones. */
data class PlaybackProblemText(val title: String, val body: String)

@Composable
fun playbackProblemText(problem: PlaybackProblem, episodeCode: String? = null): PlaybackProblemText = when (problem.kind) {
    PlaybackProblemKind.NoneWouldPlay -> when {
        problem.triedCount <= 1 -> PlaybackProblemText(
            stringResource(Res.string.problem_single_title),
            stringResource(Res.string.problem_single_body),
        )
        episodeCode.isNullOrBlank() -> PlaybackProblemText(
            stringResource(Res.string.problem_none_title),
            stringResource(Res.string.problem_none_body, problem.triedCount),
        )
        else -> PlaybackProblemText(
            stringResource(Res.string.problem_none_title),
            stringResource(Res.string.problem_none_body_episode, problem.triedCount, episodeCode),
        )
    }
    PlaybackProblemKind.StoppedWorking -> PlaybackProblemText(
        stringResource(Res.string.problem_stopped_title),
        when {
            problem.minutesIn < 1 -> stringResource(Res.string.problem_start_body)
            problem.minutesIn == 1 -> stringResource(Res.string.problem_stopped_body_one)
            else -> stringResource(Res.string.problem_stopped_body, problem.minutesIn)
        },
    )
    PlaybackProblemKind.DidNotStart -> PlaybackProblemText(
        stringResource(Res.string.problem_start_title),
        stringResource(Res.string.problem_start_body),
    )
    PlaybackProblemKind.CannotDecode -> PlaybackProblemText(
        stringResource(Res.string.problem_decode_title),
        stringResource(Res.string.problem_decode_body),
    )
    PlaybackProblemKind.DamagedDownload -> PlaybackProblemText(
        stringResource(Res.string.problem_download_title),
        stringResource(Res.string.problem_download_body),
    )
    PlaybackProblemKind.NotOutYet -> PlaybackProblemText(
        stringResource(Res.string.problem_unreleased_title),
        problem.releaseDate?.let { stringResource(Res.string.problem_unreleased_body, it) }
            ?: stringResource(Res.string.problem_unreleased_body_no_date),
    )
    PlaybackProblemKind.OnlyOtherTitles -> PlaybackProblemText(
        stringResource(Res.string.problem_other_titles_title),
        stringResource(Res.string.problem_other_titles_body),
    )
}

/** What TorBox reports about itself, or null when it said nothing. */
@Composable
internal fun torboxStatusText(state: TorboxState): String? = when (state) {
    TorboxState.Trouble -> stringResource(Res.string.problem_torbox_trouble)
    TorboxState.Fine -> stringResource(Res.string.problem_torbox_fine)
    TorboxState.Checking, TorboxState.Unknown -> null
}

@Composable
fun playbackProblemActionLabel(action: PlaybackProblemAction, kind: PlaybackProblemKind? = null): String = stringResource(
    when (action) {
        PlaybackProblemAction.NextSource -> Res.string.problem_action_next
        PlaybackProblemAction.ChooseSource -> when (kind) {
            // Nothing was tried yet, so there is no "another".
            PlaybackProblemKind.NotOutYet, PlaybackProblemKind.OnlyOtherTitles -> Res.string.problem_action_show_sources
            else -> Res.string.problem_action_choose
        }
        PlaybackProblemAction.TryAgain -> Res.string.problem_action_retry
        PlaybackProblemAction.StreamInstead -> Res.string.problem_action_stream
        PlaybackProblemAction.OpenDownloads -> Res.string.problem_action_downloads
        PlaybackProblemAction.GoBack -> Res.string.compose_player_go_back
    },
)

/**
 * The one screen for "this will not play", wherever that is found out.
 *
 * Centred on purpose (the maintainer's choice, 2026-12-23): loading and controls live at the edges, so the
 * eye moving to the middle is itself the signal that something went wrong.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlaybackProblemScreen(
    problem: PlaybackProblem,
    onAction: (PlaybackProblemAction) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    logo: String? = null,
    artwork: String? = null,
    episodeCode: String? = null,
    /** The source it is about, as the loading screen names it. */
    sourceLabel: String? = null,
    onCopyDetails: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null,
    /** Looking for the next source. Only the first button says so; nothing moves. */
    isSearching: Boolean = false,
    torbox: TorboxState = rememberTorboxState(problem.asksTorbox()),
) {
    val text = playbackProblemText(problem, episodeCode)
    val actions = playbackProblemActions(problem)
    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black).nuvioRemoteModal().nuvioConsumePointerEvents()) {
        val roomy = maxWidth >= 840.dp && maxHeight >= 600.dp
        if (!artwork.isNullOrBlank()) {
            NuvioAsyncImage(
                model = artwork,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.86f)))
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ProblemHeading(title, logo, roomy)
            Text(
                text = text.title,
                modifier = Modifier
                    .padding(top = if (roomy) 24.dp else 14.dp)
                    .widthIn(max = 720.dp)
                    .semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                style = MaterialTheme.nuvioTypeScale.displaySm.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (roomy) 34.sp else 25.sp,
                    lineHeight = if (roomy) 40.sp else 30.sp,
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                text = text.body,
                modifier = Modifier.padding(top = 8.dp).widthIn(max = 520.dp),
                style = MaterialTheme.nuvioTypeScale.bodyLg.copy(
                    fontSize = if (roomy) 18.sp else 15.sp,
                    lineHeight = if (roomy) 26.sp else 21.sp,
                ),
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
            )
            if (problem.asksTorbox()) TorboxLine(torbox, roomy)
            FlowRow(
                modifier = Modifier.padding(top = if (roomy) 28.dp else 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEachIndexed { index, action ->
                    ProblemButton(
                        label = if (isSearching && index == 0) {
                            stringResource(Res.string.problem_searching)
                        } else {
                            playbackProblemActionLabel(action, problem.kind)
                        },
                        prominence = when {
                            action == PlaybackProblemAction.GoBack -> Prominence.Quiet
                            index == 0 -> Prominence.Main
                            else -> Prominence.Second
                        },
                        onClick = { onAction(action) },
                        // Else a remote starts on a link above the buttons.
                        modifier = if (index == 0) Modifier.nuvioRemoteStart() else Modifier,
                    )
                }
            }
            ProblemFootnote(sourceLabel, problem.kind, onCopyDetails, onReport, roomy)
        }
    }
}

@Composable
private fun ProblemHeading(title: String?, logo: String?, roomy: Boolean) {
    var logoFailed by remember(logo) { mutableStateOf(false) }
    if (!logo.isNullOrBlank() && !logoFailed) {
        NuvioAsyncImage(
            model = logo,
            contentDescription = title,
            modifier = Modifier.heightIn(max = if (roomy) 72.dp else 44.dp).widthIn(max = if (roomy) 320.dp else 200.dp),
            contentScale = ContentScale.Fit,
            onError = { logoFailed = true },
        )
    } else if (!title.isNullOrBlank()) {
        Text(
            text = title,
            style = MaterialTheme.nuvioTypeScale.titleLg.copy(fontWeight = FontWeight.Bold),
            color = Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Keeps its place while TorBox is being asked, so the buttons never move under a finger. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TorboxLine(state: TorboxState, roomy: Boolean) {
    val uriHandler = LocalUriHandler.current
    val style = MaterialTheme.nuvioTypeScale.bodyLg.copy(fontSize = if (roomy) 16.sp else 14.sp)
    FlowRow(
        modifier = Modifier.padding(top = 4.dp).widthIn(max = 520.dp).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (state == TorboxState.Checking) return@FlowRow
        torboxStatusText(state)?.let { said ->
            Text(
                text = said,
                style = style.copy(fontWeight = if (state == TorboxState.Trouble) FontWeight.SemiBold else FontWeight.Normal),
                color = Color.White.copy(alpha = if (state == TorboxState.Trouble) 1f else 0.78f),
                textAlign = TextAlign.Center,
            )
        }
        // A TV has no browser to open it in.
        if (!RemoteInput.isTelevision) Text(
            text = stringResource(Res.string.problem_torbox_link),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button) { runCatching { uriHandler.openUri(TorboxStatus.PAGE_URL) } }
                .padding(horizontal = 6.dp, vertical = 12.dp),
            style = style.copy(textDecoration = TextDecoration.Underline),
            color = Color.White,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProblemFootnote(
    sourceLabel: String?,
    kind: PlaybackProblemKind,
    onCopyDetails: (() -> Unit)?,
    onReport: (() -> Unit)?,
    roomy: Boolean,
) {
    val label = sourceLabel?.takeIf { it.isNotBlank() }?.let {
        if (kind == PlaybackProblemKind.NoneWouldPlay) stringResource(Res.string.problem_last_tried, it) else it
    }
    if (label == null && onCopyDetails == null && onReport == null) return
    val style = MaterialTheme.nuvioTypeScale.bodyMd.copy(fontSize = if (roomy) 14.sp else 13.sp)
    FlowRow(
        modifier = Modifier.padding(top = if (roomy) 18.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (label != null) {
            Text(text = label, style = style, color = Color.White.copy(alpha = 0.55f), textAlign = TextAlign.Center)
        }
        val links = listOfNotNull(
            onReport?.let { stringResource(Res.string.report_this) to it },
            onCopyDetails?.let { stringResource(Res.string.problem_copy_details) to it },
        )
        links.forEach { (text, onClick) ->
            Text(
                text = text,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 6.dp, vertical = 12.dp),
                style = style.copy(textDecoration = TextDecoration.Underline),
                color = Color.White.copy(alpha = 0.75f),
            )
        }
    }
}

private enum class Prominence { Main, Second, Quiet }

@Composable
private fun ProblemButton(label: String, prominence: Prominence, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                when (prominence) {
                    Prominence.Main -> colors.primary
                    Prominence.Second -> Color.White.copy(alpha = 0.14f)
                    Prominence.Quiet -> Color.Transparent
                },
            )
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.nuvioTypeScale.bodyLg.copy(fontWeight = FontWeight.SemiBold),
            color = when (prominence) {
                Prominence.Main -> colors.onPrimary
                Prominence.Second -> Color.White
                Prominence.Quiet -> Color.White.copy(alpha = 0.75f)
            },
            maxLines = 1,
        )
    }
}
