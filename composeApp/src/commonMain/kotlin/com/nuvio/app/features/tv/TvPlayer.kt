package com.nuvio.app.features.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Toc
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.format.formatLocalTime
import com.nuvio.app.core.i18n.localizedEpisodeTitle
import com.nuvio.app.core.i18n.localizedSeasonEpisodeCode
import com.nuvio.app.core.ui.AppIconResource
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.appIconPainter
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.player.ParentalGuideOverlay
import com.nuvio.app.features.player.PlayerChapter
import com.nuvio.app.features.player.PlayerChapters
import com.nuvio.app.features.player.PlayerControlsState
import com.nuvio.app.features.player.PlayerPlaybackSnapshot
import com.nuvio.app.features.player.PlayerScreenRuntime
import com.nuvio.app.features.player.cancelTvSeek
import com.nuvio.app.features.player.closeTvList
import com.nuvio.app.features.player.closeTvShelf
import com.nuvio.app.features.player.formatPlaybackTime
import com.nuvio.app.features.player.mobilePartyStatusActions
import com.nuvio.app.features.player.openTvList
import com.nuvio.app.features.player.tvCovers
import com.nuvio.app.features.player.skip.NextEpisodeInfo
import com.nuvio.app.features.player.skip.SkipInterval
import com.nuvio.app.features.player.skip.internalSkipAction
import com.nuvio.app.features.player.skip.segmentCategory
import com.nuvio.app.features.watching.application.WatchingState
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.watchprogress.buildPlaybackVideoId
import kotlinx.coroutines.delay
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/**
 * Nuvio Z: what the player can do, as the phone's controls already have it. A null one is not
 * offered for this film.
 */
internal class TvPlayerActions(
    val onNextEpisode: (() -> Unit)?,
    val onEpisodes: (() -> Unit)?,
    val onSources: (() -> Unit)?,
    val onSound: () -> Unit,
    val onSubtitleLook: () -> Unit,
    val onWatchTogether: (() -> Unit)?,
    val onStreamInfo: () -> Unit,
    val onExternalPlayer: (() -> Unit)?,
    val onSwitchEngine: (() -> Unit)?,
    val onSubmitIntro: (() -> Unit)?,
)

/** One line of words under a line of time. Nothing here takes the remote, see [TvPlayerState]. */
@Composable
internal fun PlayerScreenRuntime.TvPlayerControls(
    actions: TvPlayerActions,
    snapshot: PlayerPlaybackSnapshot,
    positionMs: Long,
    showControls: Boolean,
) {
    val words = tvPlayerWords(actions)
    SideEffect {
        tv.words = words
        tv.actions = actions
        if (tv.wordAt > words.lastIndex) tv.wordAt = words.lastIndex.coerceAtLeast(0)
    }
    Box(Modifier.fillMaxSize()) {
        ParentalGuideOverlay(
            warnings = parentalWarnings,
            isVisible = showParentalGuide,
            onAnimationComplete = { showParentalGuide = false },
            contentPadding = PaddingValues(horizontal = Margin, vertical = 42.dp),
            modifier = Modifier.align(Alignment.TopStart),
        )
        // A page of the phone's player, such as the stream's details, would stand in the middle of them.
        if (showControls && !isPanelOpen) {
            TvPlayerShade(0.56f)
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = Margin, end = Margin, bottom = 42.dp)) {
                val episode = localizedSeasonEpisodeCode(activeSeasonNumber, activeEpisodeNumber)
                    ?.let { code -> listOfNotNull(code, localizedEpisodeTitle(activeEpisodeTitle, activeEpisodeNumber)?.takeIf { it.isNotBlank() }).joinToString("   ") }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        TvLogo(
                            TvStage(name = title, logo = logo),
                            Modifier.width(325.dp).height(if (episode != null) 62.dp else 80.dp),
                        )
                        episode?.let { Text(it, Modifier.padding(top = 12.dp), style = tvPlayerText(18.5f, FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    TvEndsAt(snapshot, positionMs)
                }
                TvTimeline(snapshot, positionMs, chapters, selected = tv.place == TvPlayerPlace.Timeline, from = tv.seekFrom, Modifier.padding(top = if (tv.seekFrom != null) 62.dp else 16.dp))
                TvTimes(snapshot, positionMs, Modifier.padding(top = 6.dp))
                Row(Modifier.padding(top = 12.dp).offset(x = -WordInset), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    words.forEachIndexed { at, word -> TvPlayerWordPill(word.label, selected = tv.place == TvPlayerPlace.Words && at == tv.wordAt, icon = word.icon, onTap = word.onOpen) }
                }
            }
        }
    }
}

@Composable
private fun PlayerScreenRuntime.tvPlayerWords(actions: TvPlayerActions): List<TvPlayerWord> {
    val subtitles = TvPlayerWord(stringResource(Res.string.compose_player_subtitles), appIconPainter(AppIconResource.PlayerSubtitles)) { openTvList(TvPlayerList.Subtitles) }
    val audio = TvPlayerWord(stringResource(Res.string.compose_player_audio), appIconPainter(AppIconResource.PlayerAudioFilled)) { openTvList(TvPlayerList.Audio) }
    val more = TvPlayerWord(stringResource(Res.string.ztv_more), rememberVectorPainter(Icons.Rounded.MoreHoriz)) { openTvList(TvPlayerList.More) }
    if (isSeries) {
        return listOfNotNull(
            actions.onNextEpisode?.let { TvPlayerWord(stringResource(Res.string.player_next_episode), rememberVectorPainter(Icons.Rounded.SkipNext), it) },
            actions.onEpisodes?.let { TvPlayerWord(stringResource(Res.string.compose_player_episodes), appIconPainter(AppIconResource.PlayerEpisodes), it) },
            subtitles, audio, more,
        )
    }
    return listOfNotNull(
        subtitles,
        audio,
        TvPlayerWord(stringResource(Res.string.compose_player_chapters), rememberVectorPainter(Icons.AutoMirrored.Rounded.Toc)) { openTvList(TvPlayerList.Chapters) }.takeIf { chapters.isNotEmpty() },
        actions.onSources?.let { TvPlayerWord(stringResource(Res.string.compose_player_sources), appIconPainter(AppIconResource.PlayerSource), it) },
        more,
    )
}

/** What stands in for the controls: an open list at the right, or the row of episodes. */
@Composable
internal fun PlayerScreenRuntime.TvPlayerCovers(state: PlayerControlsState, positionMs: Long) {
    tv.hasNotice = state.z.socialNotificationVisible || mobilePartyStatusActions(state.z.partyStatus).isNotEmpty()
    // A list that closes goes back to the word it was opened from.
    LaunchedEffect(controlsVisible) { if (!controlsVisible && !tvCovers) tv.rest() }
    val looking = tv.seekFrom != null
    PlatformBackHandler(enabled = errorMessage == null && (looking || tvCovers || controlsVisible && shouldPlay)) {
        when {
            looking -> cancelTvSeek()
            tv.lists.isNotEmpty() -> closeTvList()
            showEpisodesPanel -> closeTvShelf()
            else -> controlsVisible = false
        }
    }
    // Or the next episode starts on "Next Episode", one press away from being skipped.
    LaunchedEffect(activeVideoId) { tv.rest() }
    // A film that fails or ends takes its lists with it.
    LaunchedEffect(errorMessage != null, activeVideoId, stillWatchingCountdown != null) {
        tv.closeLists()
        if (tv.seekFrom != null) cancelTvSeek()
    }
    Box(Modifier.fillMaxSize()) {
        val shelf = showEpisodesPanel && !episodeStreamsPanelState.showStreams
        AnimatedVisibility(shelf, Modifier.align(Alignment.BottomStart), fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 8 }, fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 8 }, label = "tv_shelf") {
            Box(Modifier.fillMaxSize()) {
                TvPlayerShade(0.68f)
                TvEpisodeShelf(positionMs, Modifier.align(Alignment.BottomStart))
            }
        }
        val panel = tv.lists.lastOrNull()?.let { tvPlayerPanel(it, positionMs) }
        val at = if (tv.listAt == TvPlayerState.START) panel?.start ?: 0 else tv.listAt.coerceIn(0, panel?.items?.lastIndex?.coerceAtLeast(0) ?: 0)
        SideEffect {
            tv.panel = panel
            if (panel != null && tv.listAt != at) tv.listAt = at
        }
        TvPanelHost(panel, at, onPick = { panel?.items?.getOrNull(it)?.onPick?.invoke() }, onClose = { closeTvList() }, veil = 0.25f)
    }
}

@Composable
private fun TvPlayerShade(height: Float) {
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(
                Brush.verticalGradient(
                    1f - height to Color.Transparent,
                    1f - height * 0.72f to Color.Black.copy(alpha = 0.28f),
                    1f - height * 0.42f to Color.Black.copy(alpha = 0.72f),
                    1f to Color.Black.copy(alpha = 0.93f),
                ),
            )
        },
    )
}

@Composable
private fun TvEndsAt(snapshot: PlayerPlaybackSnapshot, positionMs: Long) {
    if (snapshot.durationMs <= 0L) return
    val now by produceState(Clock.System.now().toEpochMilliseconds()) {
        while (true) {
            delay(15_000)
            value = Clock.System.now().toEpochMilliseconds()
        }
    }
    val leftMs = ((snapshot.durationMs - positionMs).coerceAtLeast(0L) / snapshot.playbackSpeed.coerceAtLeast(0.25f)).toLong()
    // By the minute, or it would be written anew with every picture.
    val ends = (now + leftMs) / 60_000L
    val text = remember(ends) { formatLocalTime(ends * 60_000L) }
    Text(stringResource(Res.string.ztv_ends_at, text), style = tvPlayerText(16.5f), color = Color.White.copy(alpha = 0.7f), maxLines = 1)
}

@Composable
private fun TvTimes(snapshot: PlayerPlaybackSnapshot, positionMs: Long, modifier: Modifier = Modifier) {
    val style = tvPlayerText(17f, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum")
    Row(modifier.fillMaxWidth().height(23.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!snapshot.isPlaying && !snapshot.isLoading) {
            Icon(Icons.Rounded.Pause, contentDescription = null, tint = Color.White, modifier = Modifier.offset(x = (-3).dp).size(22.dp))
        }
        Text(formatPlaybackTime(positionMs), Modifier.weight(1f), style = style, color = Color.White, maxLines = 1)
        if (snapshot.durationMs > 0L) {
            Text("-" + formatPlaybackTime((snapshot.durationMs - positionMs).coerceAtLeast(0L)), style = style, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
        }
    }
}

/** The line of time. Selected it is thicker and has a knob, and while looking for a place the time stands over it. */
@Composable
private fun TvTimeline(
    snapshot: PlayerPlaybackSnapshot,
    positionMs: Long,
    chapters: List<PlayerChapter>,
    selected: Boolean,
    from: Long?,
    modifier: Modifier = Modifier,
) {
    val duration = snapshot.durationMs.toFloat()
    fun share(ms: Long) = if (duration > 0f) (ms / duration).coerceIn(0f, 1f) else 0f
    val thick by animateDpAsState(if (selected) 10.dp else 5.dp, tween(140), label = "tv_line")
    val knob by animateDpAsState(if (selected) 25.dp else 0.dp, tween(140), label = "tv_knob")
    val played = share(positionMs)
    val loaded = share(snapshot.bufferedPositionMs.coerceAtLeast(positionMs))
    val marks = remember(chapters, duration) { chapters.map { share(it.startMs) }.filter { it > 0.002f && it < 0.998f } }
    Box(
        modifier.fillMaxWidth().height(25.dp).drawBehind {
            val high = thick.toPx()
            val top = (size.height - high) / 2
            val round = CornerRadius(high / 2)
            fun line(to: Float, color: Color) = drawRoundRect(color, Offset(0f, top), Size(size.width * to, high), round)
            line(1f, Color.White.copy(alpha = 0.26f))
            line(loaded, Color.White.copy(alpha = 0.3f))
            line(played, Color.White)
            val gap = 3.dp.toPx()
            marks.forEach { drawRect(Color.Black.copy(alpha = 0.72f), Offset(size.width * it - gap / 2, top), Size(gap, high)) }
            from?.let {
                val over = 5.dp.toPx()
                drawRoundRect(Color.White.copy(alpha = 0.78f), Offset(size.width * share(it) - gap / 2, top - over), Size(gap, high + over * 2), CornerRadius(gap / 2))
            }
            if (knob > 0.dp) {
                val middle = Offset((size.width * played).coerceIn(0f, size.width), size.height / 2)
                drawCircle(Color.Black.copy(alpha = 0.28f), knob.toPx() / 2 + 2.dp.toPx(), middle)
                drawCircle(Color.White, knob.toPx() / 2, middle)
            }
        },
    ) {
        if (from != null) {
            Column(
                Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
                    layout(constraints.maxWidth, 0) {
                        val x = (constraints.maxWidth * played - placeable.width / 2f).toInt()
                        placeable.place(x.coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0)), -placeable.height - 4.dp.roundToPx())
                    }
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                chapters.getOrNull(PlayerChapters.indexAt(chapters, positionMs))?.title?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = tvPlayerText(15.5f, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.72f), maxLines = 1)
                }
                Text(formatPlaybackTime(positionMs), style = tvPlayerText(31f, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), color = Color.White, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun TvPlayerWordPill(label: String, selected: Boolean, icon: Painter? = null, current: Boolean = false, onTap: () -> Unit) {
    val color = if (selected) TvOnSelected else Color.White.copy(alpha = if (current) 1f else 0.84f)
    Row(
        Modifier
            .height(47.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color.White else if (current) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .tvTap(onTap)
            .padding(horizontal = WordInset),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(23.dp)) }
        Text(label, style = tvPlayerText(18.5f, FontWeight.SemiBold), color = color, maxLines = 1)
    }
}

/** The episodes as pictures, over a film that goes on. */
@Composable
private fun PlayerScreenRuntime.TvEpisodeShelf(positionMs: Long, modifier: Modifier = Modifier) {
    val seasons = remember(playerMetaVideos) { TvSeasons(playerMetaVideos) }
    LaunchedEffect(seasons) { tv.shelf.start(seasons, activeSeasonNumber, activeEpisodeNumber) }
    val season = tv.shelf.season
    val progress = watchProgressUiState.byVideoIdForContent(parentMetaId)
    Column(modifier.fillMaxWidth().padding(bottom = 30.dp)) {
        Column(Modifier.padding(horizontal = Margin)) {
            TvTimeline(playbackSnapshot, positionMs, chapters, selected = false, from = null)
            TvTimes(playbackSnapshot, positionMs, Modifier.padding(top = 2.dp))
        }
        if (seasons.numbers.size > 1) {
            val tabs = rememberLazyListState()
            val open = seasons.numbers.indexOf(season).coerceAtLeast(0)
            LaunchedEffect(open) { tabs.animateScrollToItem((open - 3).coerceAtLeast(0)) }
            LazyRow(Modifier.padding(top = 16.dp), tabs, PaddingValues(start = Margin - WordInset, end = Margin), horizontalArrangement = Arrangement.spacedBy(6.dp), userScrollEnabled = false) {
                itemsIndexed(seasons.numbers) { _, number ->
                    TvPlayerWordPill(
                        label = if (number == 0) stringResource(Res.string.episodes_specials) else stringResource(Res.string.episodes_season, number),
                        selected = tv.shelf.onSeasons && number == season,
                        current = number == season,
                    ) { tv.shelf.season = number; tv.shelf.at = 0 }
                }
            }
        }
        val episodes = seasons.of(season)
        if (episodes.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(ShelfHeight).padding(horizontal = Margin), contentAlignment = Alignment.CenterStart) {
                Text(
                    // The list may still be on its way, and then it is not empty.
                    text = if (playerMetaVideos.isEmpty()) "" else stringResource(Res.string.compose_player_no_episodes_available),
                    style = tvPlayerText(18.5f),
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
        } else {
            val row = remember(season) { androidx.compose.foundation.lazy.LazyListState(firstVisibleItemIndex = (tv.shelf.at - 1).coerceAtLeast(0)) }
            LaunchedEffect(tv.shelf.at, row) { row.animateScrollToItem((tv.shelf.at - 1).coerceAtLeast(0)) }
            LazyRow(Modifier.fillMaxWidth().height(ShelfHeight), row, PaddingValues(start = Margin, end = 700.dp, top = 20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), userScrollEnabled = false) {
                itemsIndexed(episodes, key = { at, episode -> "${episode.id}#$at" }) { at, episode ->
                    val watched = WatchingState.isEpisodeSeen(watchedUiState.watchedKeys, progress, parentMetaType, parentMetaId, episode)
                    TvShelfEpisode(
                        episode = episode,
                        selected = !tv.shelf.onSeasons && at == tv.shelf.at,
                        playing = episode.season == activeSeasonNumber && episode.episode == activeEpisodeNumber,
                        watched = watched,
                        hidden = metaScreenSettingsUiState.blurUnwatchedEpisodes && !watched,
                        progress = progress[buildPlaybackVideoId(parentMetaId, episode.season, episode.episode, episode.id)],
                        fallback = background,
                    )
                }
            }
        }
    }
}

@Composable
private fun TvShelfEpisode(episode: MetaVideo, selected: Boolean, playing: Boolean, watched: Boolean, hidden: Boolean, progress: WatchProgressEntry?, fallback: String?) {
    Column(Modifier.width(238.dp)) {
        Box(Modifier.fillMaxWidth().height(134.dp).tvRing(selected, 9.dp)) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp)).background(Color(0xFF24262A))) {
                NuvioAsyncImage(
                    model = episode.thumbnail ?: fallback,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().then(if (hidden && !playing) Modifier.blur(18.dp) else Modifier),
                    contentScale = ContentScale.Crop,
                )
                if (playing) {
                    Text(
                        text = stringResource(Res.string.compose_player_playing),
                        modifier = Modifier.padding(10.dp).clip(RoundedCornerShape(5.dp)).background(Color.White).padding(horizontal = 9.dp, vertical = 1.dp),
                        style = tvPlayerText(14f, FontWeight.Bold),
                        color = TvOnSelected,
                    )
                } else if (watched) {
                    TvTick(Modifier.align(Alignment.TopEnd).padding(6.dp))
                } else if (progress != null && progress.durationMs > 0L && !progress.isCompleted) {
                    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = 0.6f))) {
                        Box(Modifier.fillMaxWidth((progress.lastPositionMs.toFloat() / progress.durationMs).coerceIn(0.02f, 1f)).height(4.dp).background(Color.White))
                    }
                }
            }
        }
        val name = localizedEpisodeTitle(episode.title, episode.episode) ?: episode.title
        Text(
            text = listOfNotNull(episode.episode?.toString(), name).joinToString(". "),
            modifier = Modifier.padding(top = 12.dp),
            style = tvPlayerText(16.5f, FontWeight.SemiBold),
            color = Color.White.copy(alpha = if (selected) 1f else 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Skip, the next episode and "still watching?". With the controls away OK presses them at once. */
@Composable
internal fun BoxScope.TvPlayerPrompts(
    tv: TvPlayerState,
    covered: Boolean,
    controlsVisible: Boolean,
    skip: SkipInterval?,
    skipDismissed: Boolean,
    skipsToPostCredits: Boolean,
    onSkip: () -> Unit,
    next: NextEpisodeInfo?,
    nextStatus: String?,
    nextPlayable: Boolean,
    stillWatchingIn: Int?,
    blurred: Boolean,
    onPlayNext: () -> Unit,
    onDismissNext: () -> Unit,
) {
    val asking = next != null && stillWatchingIn != null
    val kind = skip?.takeIf { it.internalSkipAction(emptyList()) != null }?.let { segmentCategory(it.type) ?: it.type }
    var expired by remember(kind) { mutableStateOf(false) }
    val skipShown = next == null && kind != null && !covered && (controlsVisible || !skipDismissed && !expired)
    LaunchedEffect(kind, skipShown, controlsVisible) {
        if (!skipShown || controlsVisible) return@LaunchedEffect
        delay(10_000)
        expired = true
    }
    val nextShown = next != null && (!covered || asking)
    val actions = when {
        asking -> listOf(onPlayNext, onDismissNext)
        nextShown && nextPlayable -> listOf(onPlayNext)
        skipShown -> listOf(onSkip)
        else -> emptyList()
    }
    LaunchedEffect(asking, nextShown, skipShown) { tv.promptAt = 0 }
    SideEffect {
        tv.prompt = actions.takeIf { it.isNotEmpty() }?.let(::TvPlayerPrompt)
        if (actions.isEmpty() && tv.place == TvPlayerPlace.Prompt) tv.place = TvPlayerPlace.Timeline
    }
    PlatformBackHandler(enabled = nextShown && tv.seekFrom == null, onBack = onDismissNext)
    val selected = !controlsVisible || tv.place == TvPlayerPlace.Prompt
    val bottom by animateDpAsState(if (controlsVisible) 212.dp else 54.dp, tween(200), label = "tv_prompt")
    val place = Modifier.align(Alignment.BottomEnd).padding(end = Margin, bottom = bottom)
    AnimatedVisibility(skipShown, place, fadeIn(tween(200)), fadeOut(tween(160)), label = "tv_skip") {
        var label by remember { mutableStateOf("") }
        if (skip != null) label = tvSkipLabel(skip.type, skipsToPostCredits)
        TvPromptPill(label, selected, Icons.Rounded.SkipNext, onSkip)
    }
    // While the next episode loads it is already the current one, and the next one is another.
    val last = remember { arrayOfNulls<NextEpisodeInfo>(1) }
    val held = remember(nextShown) { if (nextShown) next.also { last[0] = it } else last[0] }
    AnimatedVisibility(nextShown, place, fadeIn(tween(200)), fadeOut(tween(160)), label = "tv_next") {
        (next?.takeIf { it.episode == held?.episode && it.season == held?.season } ?: held)?.let { episode ->
            Row(
                Modifier.width(540.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xF017181A)).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NuvioAsyncImage(
                    model = episode.thumbnail,
                    contentDescription = null,
                    modifier = Modifier.width(210.dp).height(118.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF24262A)).then(if (blurred) Modifier.blur(18.dp) else Modifier),
                    contentScale = ContentScale.Crop,
                )
                Column(Modifier.weight(1f)) {
                    Text(stringResource(if (asking) Res.string.player_still_watching_title else Res.string.player_next_episode), style = tvPlayerText(15.5f), color = Color.White.copy(alpha = 0.7f), maxLines = 1)
                    Text("${episode.episode}. ${episode.title}", style = tvPlayerText(18.5f, FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    nextStatus?.let { Text(it, style = tvPlayerText(15.5f), color = Color.White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (asking || nextPlayable) TvPromptPill(stringResource(Res.string.detail_btn_play), selected && tv.promptAt == 0, null, onPlayNext, small = true)
                        if (asking) TvPromptPill(stringResource(Res.string.player_still_watching_exit), selected && tv.promptAt == 1, null, onDismissNext, small = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun TvPromptPill(label: String, selected: Boolean, icon: ImageVector?, onTap: () -> Unit, small: Boolean = false) {
    val color = if (selected) TvOnSelected else Color.White
    Row(
        Modifier.height(if (small) 42.dp else 54.dp).clip(RoundedCornerShape(8.dp)).background(if (selected) Color.White else Color(0xD92A2C30)).tvTap(onTap).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(25.dp)) }
        Text(label, style = tvPlayerText(if (small) 17f else 19f, FontWeight.SemiBold), color = color, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun tvSkipLabel(type: String, toPostCredits: Boolean): String = stringResource(
    when (type.lowercase()) {
        "intro", "op", "mixed-op" -> Res.string.player_skip_intro
        "outro", "ed", "mixed-ed", "credits" -> if (toPostCredits) Res.string.player_skip_to_post_credits else Res.string.player_skip_outro
        "recap" -> Res.string.player_skip_recap
        "movie-credits" -> if (toPostCredits) Res.string.player_skip_to_post_credits else Res.string.player_skip_movie_credits
        else -> Res.string.player_skip
    },
)

@Composable
internal fun tvPlayerText(size: Float, weight: FontWeight = FontWeight.Normal): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(fontSize = size.sp, lineHeight = (size * 1.28f).sp, fontWeight = weight)

private val WordInset: Dp = 19.dp
private val ShelfHeight = 190.dp
