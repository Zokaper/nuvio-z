package com.nuvio.app.features.tv

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Info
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
 * Nuvio Z: a film's or series' page on a TV. The picture fills it, and a short menu of words leads to
 * the episodes, similar titles and trailers, each on a screen of their own; the rest is behind "More". Nothing here scrolls. Opening the page and pressing OK plays it.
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

    fun openScreen(screen: TvTitleScreen) {
        rows.firstOrNull { tvTitleScreenOf(it.key) == screen }?.let { selection.place = it.key }
    }

    fun openMore() = panel.show(
        TvPanel(
            title = meta.name,
            line = content.nextLine,
            items = buildList {
                if (rows.any { tvTitleScreenOf(it.key) == TvTitleScreen.Details }) {
                    val cast = rows.any { it.key == MetaScreenSectionKey.CAST.name }
                    add(TvPanelItem(if (cast) resources.castAndDetails else resources.about, Icons.Rounded.Info) { openScreen(TvTitleScreen.Details) })
                }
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
                key = PLAY,
                label = if (setUp) stringResource(Res.string.zhome_no_source_action) else actions.playLabel,
                icon = Icons.Rounded.PlayArrow,
                note = actions.minutesLeft?.let { stringResource(Res.string.download_library_minutes_left, it) }?.takeUnless { setUp },
                enabled = actions.playEnabled || setUp,
                onHold = ::openMore,
                onOpen = onPlay,
            ),
        )
        fun screen(screen: TvTitleScreen, label: String, icon: ImageVector, note: String? = null) =
            add(TvTitleButton(screen.name, label, icon, note) { openScreen(screen) })
        rows.firstOrNull { it.key == EPISODES }?.let {
            screen(TvTitleScreen.Episodes, it.title, Icons.AutoMirrored.Rounded.FormatListBulleted, content.seasonCount)
        }
        // A collection alone goes by its own name.
        rows.filter { tvTitleScreenOf(it.key) == TvTitleScreen.Similar }
            .let { similar -> similar.firstOrNull { it.key == MetaScreenSectionKey.MORE_LIKE_THIS.name } ?: similar.firstOrNull() }
            ?.let { screen(TvTitleScreen.Similar, it.title, Icons.Rounded.AutoAwesomeMotion) }
        val trailers = rows.firstOrNull { tvTitleScreenOf(it.key) == TvTitleScreen.Trailers }
        if (trailers != null) {
            screen(TvTitleScreen.Trailers, trailers.title, Icons.Rounded.Movie)
        } else {
            actions.onTrailer?.let { add(TvTitleButton(TvTitleScreen.Trailers.name, resources.trailer, Icons.Rounded.Movie, onOpen = it)) }
        }
        add(
            TvTitleButton(
                key = "library",
                label = if (actions.isSaved) resources.inLibrary else resources.library,
                icon = if (actions.isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                onHold = actions.onSaveLists,
                onOpen = actions.onSave,
            ),
        )
        if (!series) {
            add(
                TvTitleButton(
                    key = "watched",
                    label = if (watchedAll) resources.watched else resources.watch,
                    icon = if (watchedAll) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                    onOpen = actions.onWatched,
                ),
            )
        }
        add(TvTitleButton(MORE, resources.more, Icons.Rounded.MoreHoriz, onOpen = ::openMore))
    }

    val onTabs = selection.place == TABS && content.seasons.size > 1
    val screen = when (selection.place) {
        TABS -> TvTitleScreen.Episodes
        else -> rows.firstOrNull { it.key == selection.place }?.let { tvTitleScreenOf(it.key) } ?: TvTitleScreen.Menu
    }
    val going = content.going
    val ownStory = if (content.showStory) meta.description?.trim().orEmpty() else ""
    val goingStory = going?.overview?.trim()?.takeIf { it.isNotEmpty() }
    val story = goingStory ?: ownStory
    val storyLines = if (going != null) 2 else 3
    // With an episode's story on the page, the series' own is behind it.
    val alwaysMore = goingStory != null && ownStory.isNotEmpty()
    val cut = rememberCutStory(story, StoryWidth, resources.readAll, storyLines, alwaysMore)
    val onStory = selection.place == STORY && cut.isCut
    val buttonAt = buttons.indexOfFirst { it.key == selection.cards[BUTTONS] }.coerceAtLeast(0)
    val goingName = going?.let { listOfNotNull(localizedSeasonEpisodeCode(it.season, it.episode), localizedEpisodeTitle(it.title, it.episode) ?: it.title).joinToString("  ") }

    fun toMenu() {
        // On the line that leads to where the remote was.
        if (screen != TvTitleScreen.Menu) selection.cards[BUTTONS] = if (screen == TvTitleScreen.Details) MORE else screen.name
        selection.place = BUTTONS
        // The list waits on the episode that is next again.
        selection.group = null
        selection.cards.remove(EPISODES)
    }

    fun openSeason(season: Int) {
        if (season !in content.seasons) return
        selection.group = season.toString()
        selection.cards[EPISODES] = content.startEpisode(season).orEmpty()
    }

    fun readStory() = panel.show(
        TvPanel(
            title = meta.name,
            text = if (goingStory != null) listOf(ownStory, goingName.orEmpty() + "\n" + goingStory).filter { it.isNotBlank() }.joinToString("\n\n") else story,
            reading = true,
        ),
    )

    Box(
        modifier
            .fillMaxSize()
            .tvSelfDriven(requester, RemoteSurface.Page, { focused = it }) { key ->
                if (panel.onKey(key)) return@tvSelfDriven true
                when {
                    onStory -> when (key) {
                        TvKey.Open -> readStory()
                        TvKey.Down, TvKey.Back -> selection.place = BUTTONS
                        TvKey.Up -> RemoteInput.enterTopBar()
                        else -> Unit
                    }
                    screen == TvTitleScreen.Menu -> {
                        val button = buttons[buttonAt]
                        when (key) {
                            TvKey.Up -> when {
                                buttonAt > 0 -> selection.cards[BUTTONS] = buttons[buttonAt - 1].key
                                cut.isCut -> selection.place = STORY
                                else -> RemoteInput.enterTopBar()
                            }
                            TvKey.Down -> buttons.getOrNull(buttonAt + 1)?.let { selection.cards[BUTTONS] = it.key }
                            TvKey.Open -> if (button.enabled) {
                                selection.cards[BUTTONS] = button.key
                                button.onOpen()
                            }
                            TvKey.Hold -> button.onHold?.invoke()
                            TvKey.Left, TvKey.Right -> Unit
                            TvKey.Back -> return@tvSelfDriven false
                        }
                    }
                    onTabs -> {
                        val at = content.seasons.indexOf(content.season)
                        when (key) {
                            TvKey.Up -> if (at > 0) openSeason(content.seasons[at - 1])
                            TvKey.Down -> if (at < content.seasons.lastIndex) openSeason(content.seasons[at + 1])
                            TvKey.Right, TvKey.Open -> selection.place = EPISODES
                            TvKey.Hold -> content.season?.let(episodes.onSeasonOptions)
                            TvKey.Left -> Unit
                            TvKey.Back -> toMenu()
                        }
                    }
                    else -> {
                        val here = rows.filter { tvTitleScreenOf(it.key) == screen }
                        val at = here.indexOfFirst { it.key == selection.place }
                        val row = here.getOrNull(at)
                        val card = row?.let { it.cards.getOrNull(selection.cardIndex(it)) }
                        val list = screen == TvTitleScreen.Episodes
                        when (key) {
                            TvKey.Left -> if (!list) row?.let { selection.move(it, -1) } else if (content.seasons.size > 1) selection.place = TABS
                            TvKey.Right -> if (!list) row?.let { selection.move(it, 1) }
                            TvKey.Up -> if (list) row?.let { selection.move(it, -1) } else here.getOrNull(at - 1)?.let { selection.place = it.key }
                            TvKey.Down -> if (list) row?.let { selection.move(it, 1) } else here.getOrNull(at + 1)?.let { selection.place = it.key }
                            TvKey.Open -> card?.onOpen?.invoke()
                            TvKey.Hold -> card?.onHold?.invoke()
                            TvKey.Back -> toMenu()
                        }
                    }
                }
                true
            },
    ) {
        val card = rows.firstOrNull { it.key == selection.place }?.let { row -> row.cards.getOrNull(selection.cardIndex(row)) }
        val other = rememberPreviewStage(card?.preview)
        val stage = card?.stage ?: other ?: content.stage
        val picture = stage.picture ?: content.stage.picture
        val live = focused && panel.open == null
        TvTitlePicture(picture, rememberTvPageTone(picture), screen)

        Crossfade(screen, Modifier.fillMaxSize(), tween(200), label = "tv_title_screen") { shown ->
            when (shown) {
                TvTitleScreen.Menu -> Box(Modifier.fillMaxSize()) {
                    Box(Modifier.height(MenuTop - 18.dp).padding(start = Margin), contentAlignment = Alignment.BottomStart) {
                        TvStageText(
                            stage = content.stage,
                            heading = goingName,
                            story = story,
                            lines = storyLines,
                            ratings = {
                                // Scores from several places take the one score's spot.
                                if (content.ratings.isNotEmpty()) RatingsRow(content.ratings, maxItems = 3, order = content.ratingOrder)
                            },
                            more = resources.readAll,
                            always = alwaysMore,
                            storySelected = onStory && live,
                            onStoryTap = { if (cut.isCut) readStory() },
                        )
                    }
                    TvTitleMenu(
                        buttons = buttons,
                        selected = if (live && !onStory) buttonAt else -1,
                        onTap = { button ->
                            selection.place = BUTTONS
                            selection.cards[BUTTONS] = button.key
                            if (button.enabled) button.onOpen()
                        },
                        modifier = Modifier.padding(start = Margin - MenuInset, top = MenuTop),
                    )
                    SocialRecommendedByLine(meta.id, Modifier.align(Alignment.TopEnd).padding(top = 40.dp, end = Margin).width(300.dp))
                }
                TvTitleScreen.Episodes -> Box(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(start = Margin, top = 55.dp).width(265.dp)) {
                        TvLogo(content.stage, Modifier.width(250.dp).height(78.dp), small = true)
                        TvSeasonList(
                            content = content,
                            selected = onTabs && live,
                            onPick = { openSeason(it) },
                            modifier = Modifier.padding(top = 32.dp).offset(x = -MenuInset).width(250.dp).height(MenuLine * 9),
                        )
                    }
                    Text(
                        text = stringResource(Res.string.ztv_hold_ok),
                        modifier = Modifier.align(Alignment.BottomStart).padding(start = Margin, bottom = 34.dp),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp),
                        color = Color.White.copy(alpha = 0.5f),
                    )
                    rows.firstOrNull { it.key == EPISODES }?.let { row ->
                        TvEpisodeList(
                            row = row,
                            at = selection.cardIndex(row),
                            selected = live && !onTabs && screen == shown,
                            onTap = { tapped ->
                                selection.place = EPISODES
                                selection.cards[EPISODES] = tapped.key
                                tapped.onOpen()
                            },
                            modifier = Modifier.padding(start = 384.dp, end = Margin - 14.dp),
                        )
                    }
                }
                else -> Box(Modifier.fillMaxSize()) {
                    TvStageText(stage, Modifier.padding(start = Margin, top = 52.dp), logoHeight = 88.dp)
                    val here = rows.filter { tvTitleScreenOf(it.key) == shown }
                    Box(Modifier.fillMaxSize().padding(top = RowsTop)) {
                        TvPageRows(
                            rows = here,
                            selection = selection,
                            rowAt = here.indexOfFirst { it.key == selection.place },
                            start = Margin,
                            end = Margin,
                            cardSelected = live && screen == shown,
                            onTap = { row, tapped ->
                                selection.place = row.key
                                selection.cards[row.key] = tapped.key
                                tapped.onOpen()
                            },
                        )
                    }
                }
            }
        }
        TvPanelHost(panel)
    }
    // A season opened from its last card, or a card that went away with its row.
    LaunchedEffect(rows.map { it.key }, selection.place) {
        if (selection.place !in PLACES && rows.none { it.key == selection.place }) toMenu()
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

/** Name, facts and story on a title's page. */
@Composable
internal fun TvStageText(
    stage: TvStage,
    modifier: Modifier = Modifier,
    logoHeight: Dp = 105.dp,
    /** What [story] is about, when that is not the title itself. */
    heading: String? = null,
    story: String = stage.story?.trim().orEmpty(),
    lines: Int = 3,
    ratings: @Composable () -> Unit = {},
    more: String? = null,
    always: Boolean = false,
    storySelected: Boolean = false,
    onStoryTap: () -> Unit = {},
) {
    Column(modifier) {
        TvLogo(stage, Modifier.width(365.dp).height(logoHeight))
        Row(
            Modifier.padding(top = 18.dp).height(26.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvQuietFacts(stage.facts, stage.age, stage.imdb)
            ratings()
        }
        heading?.let {
            Text(
                text = it,
                modifier = Modifier.padding(top = 13.dp).width(StoryWidth),
                style = TvStoryStyle.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (story.isNotEmpty()) {
            TvStory(story, StoryWidth, more, storySelected, Modifier.padding(top = if (heading == null) 12.dp else 2.dp).tvTap(onStoryTap), lines, always)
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

/** The page's texts, read once, because its panels are put together when a key is pressed. */
private class TvTitleTexts(
    val play: String, val trailer: String, val library: String, val inLibrary: String, val watch: String, val watched: String,
    val more: String, val readAll: String, val chooseSource: String, val startEpisodeOver: String, val startOver: String,
    val shuffle: String, val stopShuffle: String, val watchTogether: String, val rate: String, val rateEpisode: String,
    val wholeWatched: String, val wholeUnwatched: String, val askWatched: String, val askUnwatched: String,
    val markWatched: String, val markUnwatched: String, val upToWatched: String, val upToUnwatched: String,
    val rewatched: String, val notRewatched: String, val downloadEpisode: String, val cancel: String,
    val castAndDetails: String, val about: String,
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
    castAndDetails = stringResource(Res.string.ztv_cast_and_details),
    about = stringResource(Res.string.ztv_about),
)

internal val Margin = 60.dp
internal val StoryWidth = 480.dp

/** Room for six lines under it, and for a logo, the facts and a story above. */
private val MenuTop = 336.dp
private val RowsTop = 322.dp
private const val PLAY = "play"
private const val MORE = "more"
internal const val BUTTONS = "\u0000buttons"
private const val STORY = "\u0000story"
private const val TABS = "\u0000tabs"
private val PLACES = setOf(BUTTONS, STORY, TABS)
internal val EPISODES = MetaScreenSectionKey.EPISODES.name
