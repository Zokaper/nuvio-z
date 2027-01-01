package com.nuvio.app.features.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.nuvio.app.core.i18n.localizedEpisodeTitle
import com.nuvio.app.core.i18n.localizedSeasonEpisodeCode
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.RemoteSurface
import com.nuvio.app.features.details.EpisodeRewatchActions
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaScreenSectionKey
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.details.components.DetailSecondaryAction
import com.nuvio.app.features.details.components.RatingSheet
import com.nuvio.app.features.details.components.RatingsRow
import com.nuvio.app.features.details.components.ratingReference
import com.nuvio.app.features.details.components.rememberRatingState
import com.nuvio.app.features.details.isRewatched
import com.nuvio.app.features.settings.SettingsPage
import com.nuvio.app.features.settings.ZSettingsNavigation
import com.nuvio.app.features.social.SocialRecommendedByLine
import com.nuvio.app.features.social.socialRecommendAction
import com.nuvio.app.features.streams.isNothingSetUp
import com.nuvio.app.features.tracking.TrackingRatings
import com.nuvio.app.features.watched.previousReleasedEpisodesBefore
import com.nuvio.app.features.watching.application.WatchingActions
import com.nuvio.app.features.watching.application.WatchingState
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.downloads.DownloadItem
import com.nuvio.app.features.trakt.TraktCommentReview
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** What the buttons of [TvTitlePage] show and do. The page that calls it has worked all of it out already. */
internal class TvTitleActions(
    val playLabel: String,
    val playEnabled: Boolean,
    val minutesLeft: Int?,
    val onPlay: () -> Unit,
    val onChooseSource: (() -> Unit)?,
    val onStartOver: (() -> Unit)?,
    val onTrailer: (() -> Unit)?,
    val isSaved: Boolean,
    val onSave: () -> Unit,
    val onSaveLists: () -> Unit,
    val isWatched: Boolean,
    val onWatched: () -> Unit,
    val download: DetailSecondaryAction,
    val shuffling: Boolean,
    val onShuffle: (() -> Unit)?,
    val onWatchTogether: (() -> Unit)?,
)

/** The same for its episodes. */
internal class TvEpisodeActions(
    val onPlay: (MetaVideo) -> Unit,
    val canChooseSource: (MetaVideo) -> Boolean,
    val onChooseSource: (MetaVideo) -> Unit,
    val onDownload: (MetaVideo) -> Unit,
    val onSeasonOptions: (Int) -> Unit,
    val isWatched: (MetaVideo) -> Boolean,
    val rewatched: Set<Pair<Int, Int>>,
)

/** [TvTitlePage] with its rows worked out. A page of its own for Compose, so a key press stays inside it. */
@Composable
internal fun TvTitleRoute(
    meta: MetaDetails,
    settings: MetaScreenSettingsUiState,
    hasContent: (MetaScreenSectionKey) -> Boolean,
    showImdb: Boolean,
    ratingOrder: List<String>,
    todayIsoDate: String,
    nextEpisode: MetaVideo?,
    openedFor: MetaVideo?,
    progressByVideoId: Map<String, WatchProgressEntry>,
    watchedKeys: Set<String>,
    fullyWatchedSeriesKeys: Set<String>,
    episodeRatings: Map<Pair<Int, Int>, Double>,
    rewatched: Set<Pair<Int, Int>>,
    downloads: List<DownloadItem>,
    comments: List<TraktCommentReview>,
    commentsError: String?,
    actions: TvTitleActions,
    canChooseSource: (MetaVideo) -> Boolean,
    onEpisodeSource: (MetaVideo) -> Unit,
    onEpisodePlay: (MetaVideo) -> Unit,
    onEpisodeDownload: (MetaVideo) -> Unit,
    onSeasonOptions: (Int) -> Unit,
    links: TvTitleLinks,
    modifier: Modifier = Modifier,
) {
    val content = rememberTvTitleContent(
        meta, settings, hasContent, showImdb, ratingOrder, nextEpisode, openedFor, progressByVideoId, watchedKeys,
        fullyWatchedSeriesKeys, episodeRatings, rewatched, downloads, comments, commentsError, onEpisodePlay, links,
    )
    val episodes = TvEpisodeActions(
        onPlay = onEpisodePlay,
        canChooseSource = canChooseSource,
        onChooseSource = onEpisodeSource,
        onDownload = onEpisodeDownload,
        onSeasonOptions = onSeasonOptions,
        isWatched = { WatchingState.isEpisodeSeen(watchedKeys, progressByVideoId, meta.type, meta.id, it) },
        rewatched = rewatched,
    )
    TvTitlePage(meta, content, actions, episodes, todayIsoDate, modifier)
}

/**
 * Nuvio Z: a film's or series' page on a TV. The title and its buttons stay where they are, the rows
 * come up under them one at a time, and everything that is not needed at first is behind "More".
 * Opening the page and pressing OK plays it.
 */
@Composable
internal fun TvTitlePage(
    meta: MetaDetails,
    content: TvTitleContent,
    actions: TvTitleActions,
    episodes: TvEpisodeActions,
    todayIsoDate: String,
    modifier: Modifier = Modifier,
) {
    val rows = content.rows
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val selection = content.selection
    val panel = remember { TvPanelState() }
    val resources = tvTitleTexts()
    TvTakeRemote(requester, { focused })

    val ratingMedia = remember(meta) { meta.ratingReference() }
    val rating by rememberRatingState(ratingMedia)
    var rateTitle by remember { mutableStateOf(false) }
    var rateEpisode by remember { mutableStateOf<MetaVideo?>(null) }

    val setUp = !actions.playEnabled && isNothingSetUp()
    val recommend = socialRecommendAction()
    val onPlay = when {
        setUp -> ({ ZSettingsNavigation.open(SettingsPage.ContentDiscovery) })
        actions.playEnabled -> actions.onPlay
        else -> ({})
    }
    val series = content.isSeries
    val watchedAll = actions.isWatched

    fun askWhole() = panel.show(
        TvPanel(
            title = if (watchedAll) resources.askUnwatched else resources.askWatched,
            line = meta.name,
            items = listOf(
                TvPanelItem(resources.cancel, Icons.Rounded.Close) {},
                TvPanelItem(if (watchedAll) resources.markUnwatched else resources.markWatched, Icons.Rounded.CheckCircle, onPick = actions.onWatched),
            ),
        ),
    )

    fun openMore() = panel.show(
        TvPanel(
            title = meta.name,
            line = content.nextLine,
            items = buildList {
                actions.onChooseSource?.takeUnless { setUp }?.let { add(TvPanelItem(resources.chooseSource, Icons.AutoMirrored.Rounded.PlaylistPlay, onPick = it)) }
                actions.onStartOver?.let { add(TvPanelItem(if (series) resources.startEpisodeOver else resources.startOver, Icons.Rounded.RestartAlt, onPick = it)) }
                add(TvPanelItem(actions.download.label, Icons.Rounded.Download, onPick = actions.download.onClick))
                actions.onShuffle?.let { add(TvPanelItem(if (actions.shuffling) resources.stopShuffle else resources.shuffle, Icons.Rounded.Shuffle, onPick = it)) }
                actions.onWatchTogether?.let { add(TvPanelItem(resources.watchTogether, Icons.Rounded.People, onPick = it)) }
                recommend?.let { add(TvPanelItem(it.label, it.icon, onPick = it.onClick)) }
                if (rating.isAvailable) add(TvPanelItem(resources.rate, Icons.Rounded.Star) { rateTitle = true })
                // Last, and it asks: one press too many would undo years of ticks.
                if (series) add(TvPanelItem(if (watchedAll) resources.wholeUnwatched else resources.wholeWatched, Icons.Rounded.DoneAll) { askWhole() })
            },
        ),
    )

    fun openEpisode(episode: MetaVideo) {
        val watched = episodes.isWatched(episode)
        val rewatched = episodes.rewatched.isRewatched(episode)
        val upTo = meta.previousReleasedEpisodesBefore(episode, todayIsoDate) + episode
        val allWatched = upTo.all(episodes.isWatched)
        panel.show(
            TvPanel(
                title = localizedEpisodeTitle(episode.title, episode.episode) ?: episode.title,
                line = localizedSeasonEpisodeCode(episode.season, episode.episode),
                text = episode.overview.takeUnless { content.hidesStory(episode) },
                items = buildList {
                    add(TvPanelItem(resources.play, Icons.Rounded.PlayArrow) { episodes.onPlay(episode) })
                    if (episodes.canChooseSource(episode)) {
                        add(TvPanelItem(resources.chooseSource, Icons.AutoMirrored.Rounded.PlaylistPlay) { episodes.onChooseSource(episode) })
                    }
                    if (watched && episodes.rewatched.isNotEmpty()) {
                        add(
                            TvPanelItem(if (rewatched) resources.notRewatched else resources.rewatched, Icons.Rounded.Refresh) {
                                if (rewatched) EpisodeRewatchActions.unmarkRewatched(meta, episode) else EpisodeRewatchActions.markRewatched(meta, episode)
                            },
                        )
                    }
                    // A recorded rewatch owns the episode until it is removed.
                    if (!rewatched) {
                        add(
                            TvPanelItem(if (watched) resources.markUnwatched else resources.markWatched, Icons.Rounded.CheckCircle) {
                                WatchingActions.toggleEpisodeWatched(meta, episode, isCurrentlyWatched = watched)
                            },
                        )
                    }
                    if (upTo.size > 1) {
                        add(
                            TvPanelItem(if (allWatched) resources.upToUnwatched else resources.upToWatched, Icons.Rounded.DoneAll) {
                                WatchingActions.togglePreviousEpisodesWatched(meta, upTo, areCurrentlyWatched = allWatched)
                            },
                        )
                    }
                    add(TvPanelItem(resources.downloadEpisode, Icons.Rounded.Download) { episodes.onDownload(episode) })
                    if (TrackingRatings.current(meta.ratingReference(episode)).isAvailable) {
                        add(TvPanelItem(resources.rateEpisode, Icons.Rounded.Star) { rateEpisode = episode })
                    }
                },
            ),
        )
    }
    content.onEpisodeOptions = { openEpisode(it) }

    val buttons = buildList {
        add(
            TvTitleButton(
                label = if (setUp) stringResource(Res.string.zhome_no_source_action) else actions.playLabel,
                icon = Icons.Rounded.PlayArrow,
                note = actions.minutesLeft?.let { stringResource(Res.string.download_library_minutes_left, it) }?.takeUnless { setUp },
                enabled = actions.playEnabled || setUp,
                onHold = ::openMore,
                onOpen = onPlay,
            ),
        )
        actions.onTrailer?.let { add(TvTitleButton(resources.trailer, Icons.Rounded.Movie, onOpen = it)) }
        add(
            TvTitleButton(
                label = if (actions.isSaved) resources.inLibrary else resources.library,
                icon = if (actions.isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                onHold = actions.onSaveLists,
                onOpen = actions.onSave,
            ),
        )
        if (!series) {
            add(
                TvTitleButton(
                    label = if (watchedAll) resources.watched else resources.watch,
                    icon = if (watchedAll) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                    onOpen = actions.onWatched,
                ),
            )
        }
        add(TvTitleButton(resources.more, Icons.Rounded.MoreHoriz, onOpen = ::openMore))
    }

    val episodeRow = rows.indexOfFirst { it.key == EPISODES }
    val onTabs = selection.place == TABS && episodeRow >= 0 && content.seasons.size > 1
    val rowAt = when {
        onTabs -> episodeRow
        else -> rows.indexOfFirst { it.key == selection.place }
    }
    val onRows = rowAt >= 0
    val story = if (content.showStory) meta.description?.trim().orEmpty() else ""
    val cut = rememberCutStory(story, StoryWidth, resources.readAll)
    val onStory = selection.place == STORY && cut.isCut

    fun toButtons() {
        selection.place = BUTTONS
        selection.button = 0
        // The row waits on the episode that is next again.
        selection.group = null
        selection.cards.remove(EPISODES)
    }

    fun openSeason(season: Int) {
        if (season !in content.seasons) return
        selection.group = season.toString()
        selection.cards[EPISODES] = content.startEpisode(season).orEmpty()
    }

    fun readStory() = panel.show(TvPanel(title = meta.name, text = story, reading = true))

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .tvSelfDriven(requester, RemoteSurface.Page, { focused = it }) { key ->
                if (panel.onKey(key)) return@tvSelfDriven true
                if (onStory) {
                    when (key) {
                        TvKey.Open -> readStory()
                        TvKey.Down, TvKey.Back -> selection.place = BUTTONS
                        TvKey.Up -> RemoteInput.enterTopBar()
                        else -> Unit
                    }
                    return@tvSelfDriven true
                }
                if (onTabs) {
                    val at = content.seasons.indexOf(content.season)
                    when (key) {
                        TvKey.Left -> if (at > 0) openSeason(content.seasons[at - 1])
                        TvKey.Right -> if (at < content.seasons.lastIndex) openSeason(content.seasons[at + 1])
                        TvKey.Down, TvKey.Open -> selection.place = EPISODES
                        TvKey.Hold -> content.season?.let(episodes.onSeasonOptions)
                        TvKey.Up, TvKey.Back -> toButtons()
                    }
                    return@tvSelfDriven true
                }
                if (!onRows) {
                    val at = selection.button.coerceIn(0, buttons.lastIndex)
                    when (key) {
                        TvKey.Left -> selection.button = (at - 1).coerceAtLeast(0)
                        TvKey.Right -> selection.button = (at + 1).coerceAtMost(buttons.lastIndex)
                        TvKey.Up -> if (cut.isCut) selection.place = STORY else RemoteInput.enterTopBar()
                        TvKey.Down -> rows.firstOrNull()?.let { selection.place = it.key }
                        TvKey.Open -> if (buttons[at].enabled) buttons[at].onOpen()
                        TvKey.Hold -> buttons[at].onHold?.invoke()
                        TvKey.Back -> if (at > 0) selection.button = 0 else return@tvSelfDriven false
                    }
                    return@tvSelfDriven true
                }
                val row = rows[rowAt]
                val card = row.cards.getOrNull(selection.cardIndex(row))
                when (key) {
                    TvKey.Left -> selection.move(row, -1)
                    TvKey.Right -> selection.move(row, 1)
                    TvKey.Down -> rows.getOrNull(rowAt + 1)?.let { selection.place = it.key }
                    TvKey.Up -> when {
                        row.key == EPISODES && content.seasons.size > 1 -> selection.place = TABS
                        rowAt > 0 -> selection.place = rows[rowAt - 1].key
                        else -> selection.place = BUTTONS
                    }
                    TvKey.Open -> card?.onOpen?.invoke()
                    TvKey.Hold -> card?.onHold?.invoke()
                    TvKey.Back -> toButtons()
                }
                true
            },
    ) {
        val card = rows.getOrNull(rowAt)?.let { row -> row.cards.getOrNull(selection.cardIndex(row)) }?.takeUnless { onTabs }
        val other = rememberPreviewStage(card?.preview)
        val stage = card?.stage ?: other ?: content.stage
        TvPagePicture(stage.picture ?: content.stage.picture, maxWidth * 0.742f, dimmed = onRows)

        TvStageText(
            stage = stage,
            Modifier.padding(start = Margin, top = 37.dp),
            ratings = {
                // Scores from several places take the one score's spot.
                if (stage === content.stage && content.ratings.isNotEmpty()) RatingsRow(content.ratings, maxItems = 3, order = content.ratingOrder)
            },
            more = resources.readAll.takeIf { !onRows && stage === content.stage },
            storySelected = onStory && focused && panel.open == null,
            onStoryTap = { readStory() },
        )
        AnimatedVisibility(!onRows, Modifier.padding(start = Margin, top = 285.dp), fadeIn(tween(160)), fadeOut(tween(120)), label = "tv_title_buttons") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                buttons.forEachIndexed { at, button ->
                    TvPill(
                        label = button.label,
                        icon = button.icon,
                        note = button.note,
                        enabled = button.enabled,
                        selected = at == selection.button.coerceIn(0, buttons.lastIndex) && !onStory && panel.open == null && focused,
                        onTap = { selection.place = BUTTONS; selection.button = at; if (button.enabled) button.onOpen() },
                    )
                }
            }
        }
        if (!onRows) {
            SocialRecommendedByLine(meta.id, Modifier.align(Alignment.TopEnd).padding(top = 40.dp, end = Margin).width(300.dp))
        }

        val top by animateDpAsState(if (onRows) 310.dp else 372.dp, tween(240), label = "tv_title_rows_top")
        Box(Modifier.offset(y = top).fillMaxWidth().height(maxHeight - 310.dp)) {
            TvPageRows(
                rows = rows,
                selection = selection,
                rowAt = rowAt,
                start = Margin,
                end = Margin,
                cardSelected = onRows && !onTabs && panel.open == null && focused,
                onTap = { row, tapped ->
                    selection.place = row.key
                    selection.cards[row.key] = tapped.key
                    tapped.onOpen()
                },
                heading = { row ->
                    if (row.key == EPISODES && content.seasons.isNotEmpty()) {
                        TvSeasonTabs(content, selected = onTabs && focused && panel.open == null, onPick = { openSeason(it) })
                    } else {
                        TvRowTitle(row.title)
                    }
                },
            )
        }
        val background = MaterialTheme.colorScheme.background
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(42.dp)
                .background(Brush.verticalGradient(listOf(background.copy(alpha = 0f), background))),
        )
        TvPanelHost(panel)
    }

    // A season opened from its last card, or a card that went away with its row.
    LaunchedEffect(rows.map { it.key }, selection.place) {
        if (selection.place !in PLACES && rows.none { it.key == selection.place }) toButtons()
    }

    if (rateTitle) RatingSheet(media = ratingMedia, title = meta.name, state = rating, onDismiss = { rateTitle = false })
    rateEpisode?.let { episode ->
        val media = remember(meta, episode) { meta.ratingReference(episode) }
        val state by rememberRatingState(media)
        RatingSheet(
            media = media,
            title = localizedEpisodeTitle(episode.title, episode.episode) ?: episode.title,
            subtitle = localizedSeasonEpisodeCode(episode.season, episode.episode),
            state = state,
            onDismiss = { rateEpisode = null },
        )
    }
}

private class TvTitleButton(
    val label: String,
    val icon: ImageVector,
    val note: String? = null,
    val enabled: Boolean = true,
    val onHold: (() -> Unit)? = null,
    val onOpen: () -> Unit,
)

/** Name, facts and story at the top left of a TV page. */
@Composable
internal fun TvStageText(
    stage: TvStage,
    modifier: Modifier = Modifier,
    width: Dp = StoryWidth,
    ratings: @Composable () -> Unit = {},
    more: String? = null,
    storySelected: Boolean = false,
    onStoryTap: () -> Unit = {},
) {
    Column(modifier) {
        val episode = stage.episode
        if (episode == null) {
            TvLogo(stage, Modifier.width(375.dp).height(105.dp))
        } else {
            TvLogo(stage, Modifier.width(212.dp).height(48.dp), small = true)
            Box(Modifier.height(57.dp).width(780.dp), contentAlignment = Alignment.BottomStart) {
                Text(
                    text = episode,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 32.sp, lineHeight = 39.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            Modifier.padding(top = 14.dp).height(26.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvFacts(stage.facts, stage.age, stage.imdb)
            ratings()
        }
        stage.story?.trim()?.takeIf { it.isNotEmpty() }?.let {
            TvStory(it, width, more, storySelected, Modifier.padding(top = 9.dp).tvTap(onStoryTap))
        }
    }
}

@Composable
internal fun TvLogo(stage: TvStage, modifier: Modifier, small: Boolean = false) {
    var failed by remember(stage.logo) { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.BottomStart) {
        if (!stage.logo.isNullOrBlank() && !failed) {
            NuvioAsyncImage(
                model = stage.logo,
                contentDescription = stage.name,
                modifier = Modifier.fillMaxSize(),
                alignment = Alignment.BottomStart,
                contentScale = ContentScale.Fit,
                onError = { failed = true },
            )
        } else {
            Text(
                text = stage.name,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = if (small) 20.sp else 38.sp,
                    lineHeight = if (small) 24.sp else 44.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = if (small) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TvSeasonTabs(content: TvTitleContent, selected: Boolean, onPick: (Int) -> Unit) {
    if (content.seasons.size == 1) return TvRowTitle(content.seasonLabel(content.seasons.first()))
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val at = content.seasons.indexOf(content.season).coerceAtLeast(0)
    LaunchedEffect(at) { list.animateScrollToItem((at - 2).coerceAtLeast(0)) }
    androidx.compose.foundation.lazy.LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(6.dp), userScrollEnabled = false) {
        items(content.seasons.size) { index ->
            val season = content.seasons[index]
            val open = season == content.season
            TvTab(content.seasonLabel(season), open, selected && open) { onPick(season) }
        }
    }
}

@Composable
internal fun TvTab(label: String, open: Boolean, selected: Boolean, onTap: () -> Unit) {
    Box(
        Modifier
            .height(36.dp)
            .background(
                when {
                    selected -> TvSelected
                    open -> Color.White.copy(alpha = 0.13f)
                    else -> Color.Transparent
                },
                androidx.compose.foundation.shape.CircleShape,
            )
            .tvTap(onTap)
            .padding(horizontal = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.5.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
            color = when {
                selected -> TvOnSelected
                open -> Color.White
                else -> Color(0xFFA6ABB0)
            },
            maxLines = 1,
        )
    }
}

/** The page's texts, read once, because its panels are put together when a key is pressed. */
private class TvTitleTexts(
    val play: String, val trailer: String, val library: String, val inLibrary: String, val watch: String, val watched: String,
    val more: String, val readAll: String, val chooseSource: String, val startEpisodeOver: String, val startOver: String,
    val shuffle: String, val stopShuffle: String, val watchTogether: String, val rate: String, val rateEpisode: String,
    val wholeWatched: String, val wholeUnwatched: String, val askWatched: String, val askUnwatched: String,
    val markWatched: String, val markUnwatched: String, val upToWatched: String, val upToUnwatched: String,
    val rewatched: String, val notRewatched: String, val downloadEpisode: String, val cancel: String,
)

@Composable
private fun tvTitleTexts() = TvTitleTexts(
    play = stringResource(Res.string.action_play),
    trailer = stringResource(Res.string.detail_tab_trailer),
    library = stringResource(Res.string.compose_nav_library),
    inLibrary = stringResource(Res.string.cd_in_library),
    watch = stringResource(Res.string.ztv_mark_watched),
    watched = stringResource(Res.string.episodes_cd_watched),
    more = stringResource(Res.string.ztv_more),
    readAll = stringResource(Res.string.ztv_read_all),
    chooseSource = stringResource(Res.string.download_choose_sources_needs_pick),
    startEpisodeOver = stringResource(Res.string.ztv_start_episode_over),
    startOver = stringResource(Res.string.ztv_start_over),
    shuffle = stringResource(Res.string.ztv_random_episodes),
    stopShuffle = stringResource(Res.string.shuffle_stop),
    watchTogether = stringResource(Res.string.watch_party_title),
    rate = stringResource(Res.string.rating_rate),
    rateEpisode = stringResource(Res.string.rating_rate_episode),
    wholeWatched = stringResource(Res.string.ztv_whole_watched),
    wholeUnwatched = stringResource(Res.string.ztv_whole_unwatched),
    askWatched = stringResource(Res.string.ztv_ask_watched),
    askUnwatched = stringResource(Res.string.ztv_ask_unwatched),
    markWatched = stringResource(Res.string.episode_mark_watched),
    markUnwatched = stringResource(Res.string.episode_mark_unwatched),
    upToWatched = stringResource(Res.string.ztv_up_to_watched),
    upToUnwatched = stringResource(Res.string.ztv_up_to_unwatched),
    rewatched = stringResource(Res.string.episode_mark_rewatched),
    notRewatched = stringResource(Res.string.episode_mark_not_rewatched),
    downloadEpisode = stringResource(Res.string.download_preset_episode),
    cancel = stringResource(Res.string.action_cancel),
)

internal val Margin = 60.dp
internal val StoryWidth = 540.dp
internal const val BUTTONS = "\u0000buttons"
private const val STORY = "\u0000story"
private const val TABS = "\u0000tabs"
private val PLACES = setOf(BUTTONS, STORY, TABS)
internal val EPISODES = MetaScreenSectionKey.EPISODES.name
