package com.nuvio.app.features.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.format.formatReleaseDateForDisplay
import com.nuvio.app.core.i18n.localizedEpisodeTitle
import com.nuvio.app.core.i18n.localizedMediaStatusLabel
import com.nuvio.app.core.i18n.localizedSeasonEpisodeCode
import com.nuvio.app.core.media.isEpisodicType
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.features.details.EpisodeRatingsVisibility
import com.nuvio.app.features.details.MetaCompany
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaExternalRating
import com.nuvio.app.features.details.MetaPerson
import com.nuvio.app.features.details.MetaScreenSectionKey
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.features.details.MetaTrailer
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.details.components.EpisodeAvailabilityBadge
import com.nuvio.app.features.details.formatMetaReleaseLineForDetails
import com.nuvio.app.features.details.formatRuntimeForDisplay
import com.nuvio.app.features.details.formatRuntimeFromMinutes
import com.nuvio.app.features.details.groupedEpisodesForDisplay
import com.nuvio.app.features.details.normalizeSeasonNumber
import com.nuvio.app.features.details.seasonSortKey
import com.nuvio.app.features.downloads.DownloadItem
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.stableKey
import com.nuvio.app.features.trakt.TraktCommentReview
import com.nuvio.app.features.watching.application.WatchingState
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.watchprogress.buildPlaybackVideoId
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Everything on [TvTitlePage] under its buttons, and what the page says about itself. */
internal class TvTitleContent(
    val selection: TvPageSelection,
    val stage: TvStage,
    val ratings: List<MetaExternalRating>,
    val ratingOrder: List<String>,
    val showStory: Boolean,
    val isSeries: Boolean,
    val rows: List<TvPageRow>,
    val seasons: List<Int>,
    val season: Int?,
    /** "S1 E3 is next". */
    val nextLine: String?,
    /** The episode Play goes on with, once the series has been started. */
    val going: MetaVideo?,
    val seasonCount: String?,
    private val episodeCounts: Map<Int, Int>,
    private val seasonNames: Map<Int, String>,
    private val startEpisodes: (Int) -> String?,
    val hidesStory: (MetaVideo) -> Boolean,
    private val holder: TvEpisodeHolder,
) {
    fun seasonLabel(season: Int): String = seasonNames[season].orEmpty()
    fun startEpisode(season: Int): String? = startEpisodes(season)
    fun episodeCount(season: Int): Int = episodeCounts[season] ?: 0
    var onEpisodeOptions: (MetaVideo) -> Unit by holder::onOptions
}

internal class TvEpisodeHolder {
    var onOptions: (MetaVideo) -> Unit = {}
}

/** What the rows lead to. */
internal class TvTitleLinks(
    val onTrailer: (MetaTrailer) -> Unit,
    val onPerson: ((MetaPerson) -> Unit)?,
    val onCompany: ((MetaCompany, String) -> Unit)?,
    val onTitle: (MetaPreview) -> Unit,
    val onDownloaded: (DownloadItem) -> Unit,
    val onManageDownload: (DownloadItem) -> Unit,
    val onComment: (TraktCommentReview) -> Unit,
    val onRetryComments: () -> Unit,
    val onMoreComments: () -> Unit,
)

@Composable
internal fun rememberTvTitleContent(
    meta: MetaDetails,
    settings: MetaScreenSettingsUiState,
    hasContent: (MetaScreenSectionKey) -> Boolean,
    showImdb: Boolean,
    ratingOrder: List<String>,
    /** The episode Play starts, and one the page was opened for. */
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
    onPlayEpisode: (MetaVideo) -> Unit,
    links: TvTitleLinks,
): TvTitleContent {
    val grouped = remember(meta.videos, meta.type) { meta.groupedEpisodesForDisplay() }
    val seasons = remember(grouped) { grouped.keys.sortedBy(::seasonSortKey) }
    val series = meta.type.isEpisodicType() || seasons.isNotEmpty()
    val openedSeason = openedFor?.let { normalizeSeasonNumber(it.season) }?.takeIf { it in grouped }
    val selection = androidx.compose.runtime.saveable.rememberSaveable(meta.id, saver = TvPageSelection.Saver) {
        if (openedFor != null && openedSeason != null) {
            TvPageSelection(EPISODES, group = openedSeason.toString(), cards = mapOf(EPISODES to openedFor.id))
        } else {
            TvPageSelection(BUTTONS)
        }
    }
    val season = selection.group?.toIntOrNull()?.takeIf { it in grouped }
        ?: nextEpisode?.let { normalizeSeasonNumber(it.season) }?.takeIf { it in grouped }
        ?: seasons.firstOrNull { it > 0 } ?: seasons.firstOrNull()

    fun seen(episode: MetaVideo) = WatchingState.isEpisodeSeen(watchedKeys, progressByVideoId, meta.type, meta.id, episode)
    fun start(of: Int): String? {
        val list = grouped[of].orEmpty()
        return (list.firstOrNull { it.id == nextEpisode?.id } ?: list.firstOrNull { !seen(it) } ?: list.firstOrNull())?.id
    }

    val specials = stringResource(Res.string.episodes_specials)
    val videos = stringResource(Res.string.details_videos)
    val seasonNames = seasons.associateWith { number ->
        when {
            number > 0 -> stringResource(Res.string.episodes_season, number)
            seasons.size == 1 && meta.type != "series" -> videos
            else -> specials
        }
    }
    val holder = remember { TvEpisodeHolder() }
    val hides = { episode: MetaVideo -> settings.blurUnwatchedEpisodes && series && !seen(episode) }
    val story = settings.items.any { it.key == MetaScreenSectionKey.OVERVIEW && it.enabled }
    val mainSeasons = seasons.count { it > 0 }
    val seasonCount = when {
        mainSeasons == 1 -> stringResource(Res.string.ztv_one_season)
        mainSeasons > 1 -> stringResource(Res.string.ztv_seasons, mainSeasons)
        else -> null
    }
    val stage = TvStage(
        name = meta.name,
        logo = meta.logo,
        facts = if (!story) emptyList() else if (series) {
            listOfNotNull(formatMetaReleaseLineForDetails(meta), seasonCount, tvGenres(meta.genres))
        } else {
            listOfNotNull(formatMetaReleaseLineForDetails(meta), formatRuntimeForDisplay(meta.runtime), tvGenres(meta.genres))
        },
        age = meta.ageRating.takeIf { story },
        imdb = tvImdb(meta.imdbRating).takeIf { story && showImdb },
        story = meta.description.takeIf { story },
        picture = meta.background ?: meta.poster,
    )

    val facts = tvTitleFacts(meta, series)
    val order = remember(settings.items, series) { tvSectionOrder(settings, series) }
    val networks = if (series) meta.networks.isNotEmpty() else meta.productionCompanies.isEmpty()
    val companies = (if (networks) meta.networks else meta.productionCompanies)
        .let { all -> if (series) all else all.filter { !it.logo.isNullOrBlank() }.ifEmpty { all } }.take(6)
    val titles = TvRowTitles(
        downloads = stringResource(Res.string.compose_settings_root_downloads_title),
        production = stringResource(if (networks) Res.string.details_networks else Res.string.settings_meta_production),
        cast = stringResource(Res.string.settings_meta_cast),
        comments = stringResource(Res.string.settings_meta_comments),
        trailers = stringResource(Res.string.settings_meta_trailers),
        episodes = stringResource(Res.string.settings_meta_episodes),
        about = stringResource(Res.string.ztv_about),
        more = stringResource(Res.string.settings_meta_more_like_this),
        retry = stringResource(Res.string.action_retry),
        next = stringResource(Res.string.action_next),
    )
    val rows = order.mapNotNull { key ->
        if (!hasContent(key)) return@mapNotNull null
        when (key) {
            MetaScreenSectionKey.ACTIONS, MetaScreenSectionKey.OVERVIEW -> null
            MetaScreenSectionKey.EPISODES -> season?.let { open ->
                val following = seasons.getOrNull(seasons.indexOf(open) + 1)
                val cards = grouped[open].orEmpty().map { episode ->
                    val videoId = buildPlaybackVideoId(meta.id, episode.season, episode.episode, episode.id)
                    val progress = progressByVideoId[videoId]?.takeIf { it.durationMs > 0L && !it.isCompleted }
                    val watched = seen(episode)
                    val number = episode.season?.let { s -> episode.episode?.let { e -> s to e } }
                    val score = (number?.let(episodeRatings::get) ?: episode.rating)
                        ?.takeIf { it > 0.0 && settings.episodeRatingsVisibility.showRating(watched) }
                    val title = localizedEpisodeTitle(episode.title, episode.episode) ?: episode.title
                    TvPageCard(
                        key = episode.id,
                        onOpen = { onPlayEpisode(episode) },
                        onHold = { holder.onOptions(episode) },
                    ) { selected ->
                        TvEpisodeLine(
                            episode = episode,
                            title = title,
                            facts = listOfNotNull(
                                episode.runtime?.takeIf { it > 0 }?.let(::formatRuntimeFromMinutes),
                                episode.released?.let(::formatReleaseDateForDisplay),
                                score?.let { tvImdb(it.toString()) }?.let { "$it IMDb" },
                            ),
                            image = episode.thumbnail ?: meta.background ?: meta.poster,
                            hidden = hides(episode),
                            watched = watched,
                            rewatched = number != null && number in rewatched,
                            progress = progress?.let { (it.lastPositionMs.toFloat() / it.durationMs).coerceIn(0.02f, 1f) },
                            selected = selected,
                        )
                    }
                }
                val last = following?.let { upcoming ->
                    TvPageCard(
                        key = "season-$upcoming",
                        onOpen = {
                            selection.group = upcoming.toString()
                            selection.cards[EPISODES] = start(upcoming).orEmpty()
                        },
                    ) { selected -> TvNextSeasonLine(grouped[upcoming]?.firstOrNull()?.thumbnail ?: meta.background, titles.next, seasonNames[upcoming].orEmpty(), selected) }
                }
                TvPageRow(EPISODES, titles.episodes, WideWidth, cards + listOfNotNull(last), startCard = start(open))
            }
            MetaScreenSectionKey.DOWNLOADS -> TvPageRow(
                key.name, titles.downloads, WideWidth,
                downloads.distinctBy { it.id }.map { item ->
                    TvPageCard(item.id, onOpen = { links.onDownloaded(item) }, onHold = { links.onManageDownload(item) }) { selected ->
                        TvWidePicture(item.episodeThumbnail ?: item.background ?: item.poster, selected)
                        TvCardNames(
                            item.episodeTitle?.takeIf { it.isNotBlank() } ?: item.title,
                            localizedSeasonEpisodeCode(item.seasonNumber, item.episodeNumber) ?: item.streamTitle,
                            selected,
                        )
                    }
                },
            )
            // One trailer is the button above. A row of them needs at least two.
            MetaScreenSectionKey.TRAILERS -> meta.trailers.takeIf { it.size > 1 }?.let { trailers ->
                TvPageRow(
                    key.name, titles.trailers, WideWidth,
                    trailers.sortedBy { if (it.type.equals("Trailer", ignoreCase = true)) 0 else 1 }.mapIndexed { at, trailer ->
                        TvPageCard("$at:${trailer.id}", onOpen = { links.onTrailer(trailer) }) { selected ->
                            TvWidePicture(trailer.picture() ?: meta.background, selected, zoom = if (trailer.url == null) 1.34f else 1f) {
                                Box(
                                    Modifier.align(Alignment.BottomStart).padding(12.dp).size(35.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.66f)),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp)) }
                            }
                            TvCardNames(
                                trailerName(trailer),
                                listOfNotNull(trailer.type.takeIf { it.isNotBlank() && !it.equals(trailerName(trailer), ignoreCase = true) }, trailer.publishedAt?.take(4)).joinToString(" · "),
                                selected,
                            )
                        }
                    },
                )
            }
            MetaScreenSectionKey.COLLECTION -> posterRow(key.name, meta.collectionName.orEmpty(), meta.collectionItems.filterNot { it.id == meta.id }, watchedKeys, fullyWatchedSeriesKeys, links)
            MetaScreenSectionKey.MORE_LIKE_THIS -> posterRow(key.name, titles.more, meta.moreLikeThis, watchedKeys, fullyWatchedSeriesKeys, links)
            MetaScreenSectionKey.CAST -> TvPageRow(
                key.name, titles.cast, PersonWidth, gap = 14.dp, inset = (PersonWidth - PersonPicture) / 2,
                cards = meta.cast.mapIndexed { at, person ->
                    TvPageCard("$at:${person.name}", onOpen = { if ((person.tmdbId ?: 0) > 0) links.onPerson?.invoke(person) }) { selected -> TvPersonCard(person, selected) }
                },
            )
            MetaScreenSectionKey.COMMENTS -> TvPageRow(
                key.name, titles.comments, CommentWidth,
                if (comments.isEmpty()) {
                    listOf(TvPageCard("retry", onOpen = links.onRetryComments) { selected -> TvTextCard(titles.retry, commentsError.orEmpty(), selected) })
                } else {
                    comments.distinctBy { it.id }.mapIndexed { at, comment ->
                        TvPageCard(comment.id.toString(), onOpen = { links.onComment(comment) }) { selected ->
                            // The remote is near the end, so the next ones are fetched before it gets there.
                            if (at >= comments.size - 3) androidx.compose.runtime.LaunchedEffect(comments.size) { links.onMoreComments() }
                            val spoiler = stringResource(Res.string.detail_comments_spoiler_card)
                            TvTextCard(
                                listOfNotNull(comment.authorDisplayName, comment.rating?.let { "$it/10" }).joinToString(" · "),
                                if (comment.hasSpoilerContent) spoiler else comment.comment,
                                selected,
                            )
                        }
                    }
                },
            )
            MetaScreenSectionKey.PRODUCTION -> {
                TvPageRow(
                    key.name, titles.production, CompanyWidth,
                    companies.mapIndexed { at, company ->
                        TvPageCard("$at:${company.name}", onOpen = { if (company.tmdbId != null) links.onCompany?.invoke(company, if (networks) "network" else "company") }) { selected ->
                            TvCompanyCard(company, selected)
                        }
                    },
                )
            }
            MetaScreenSectionKey.DETAILS -> facts.takeIf { it.isNotEmpty() }?.let {
                TvPageRow(key.name, titles.about, 1080.dp, listOf(TvPageCard("about") { selected -> TvAboutCard(it, selected) }))
            }
        }?.takeIf { it.cards.isNotEmpty() }
    }
    val nextCode = nextEpisode?.let { localizedSeasonEpisodeCode(it.season, it.episode) }
    val first = seasons.firstOrNull { it > 0 }?.let { grouped[it]?.firstOrNull() }
    val going = nextEpisode?.takeIf { next ->
        val begun = progressByVideoId[buildPlaybackVideoId(meta.id, next.season, next.episode, next.id)]?.let { it.lastPositionMs > 0L && !it.isCompleted } == true
        series && (begun || next.id != first?.id) && !hides(next)
    }
    return TvTitleContent(
        selection = selection,
        stage = stage,
        ratings = if (story && !showImdb) meta.externalRatings else emptyList(),
        ratingOrder = ratingOrder,
        showStory = story,
        isSeries = series,
        rows = rows,
        seasons = seasons,
        season = season,
        nextLine = nextCode?.let { stringResource(Res.string.ztv_is_next, it) },
        going = going,
        seasonCount = seasonCount,
        episodeCounts = grouped.mapValues { it.value.size },
        seasonNames = seasonNames,
        startEpisodes = ::start,
        hidesStory = hides,
        holder = holder,
    )
}

/**
 * The order of the rows. Someone who put the sections in an order of their own gets that order, with
 * the episodes still first: they are what a series' page is opened for. Everyone else gets the TV's.
 */
internal fun tvSectionOrder(settings: MetaScreenSettingsUiState, series: Boolean): List<MetaScreenSectionKey> {
    val enabled = settings.items.sortedBy { it.order }.filter { it.enabled }.map { it.key }
    // Downloads came later than the setting, so an order saved before it has it at the end. The first
    // three have their own places here, whatever their order is elsewhere.
    val all = settings.items.sortedBy { it.order }.map { it.key } - Placed
    val own = all != DefaultOrder.filter { it in all }
    val order = when {
        own -> enabled.sortedBy { if (it == MetaScreenSectionKey.EPISODES) 0 else 1 }
        series -> TvSeriesOrder
        else -> TvFilmOrder
    }
    return order.filter { it in enabled }
}

private val Placed = setOf(
    MetaScreenSectionKey.ACTIONS,
    MetaScreenSectionKey.OVERVIEW,
    MetaScreenSectionKey.EPISODES,
    MetaScreenSectionKey.DOWNLOADS,
)

private val DefaultOrder = listOf(
    MetaScreenSectionKey.ACTIONS,
    MetaScreenSectionKey.OVERVIEW,
    MetaScreenSectionKey.EPISODES,
    MetaScreenSectionKey.DOWNLOADS,
    MetaScreenSectionKey.PRODUCTION,
    MetaScreenSectionKey.CAST,
    MetaScreenSectionKey.COMMENTS,
    MetaScreenSectionKey.TRAILERS,
    MetaScreenSectionKey.DETAILS,
    MetaScreenSectionKey.COLLECTION,
    MetaScreenSectionKey.MORE_LIKE_THIS,
)

private val TvSeriesOrder = listOf(
    MetaScreenSectionKey.EPISODES,
    MetaScreenSectionKey.DOWNLOADS,
    MetaScreenSectionKey.MORE_LIKE_THIS,
    MetaScreenSectionKey.TRAILERS,
    MetaScreenSectionKey.CAST,
    MetaScreenSectionKey.COMMENTS,
    MetaScreenSectionKey.PRODUCTION,
    MetaScreenSectionKey.DETAILS,
)

private val TvFilmOrder = listOf(
    MetaScreenSectionKey.EPISODES,
    MetaScreenSectionKey.DOWNLOADS,
    MetaScreenSectionKey.TRAILERS,
    MetaScreenSectionKey.COLLECTION,
    MetaScreenSectionKey.MORE_LIKE_THIS,
    MetaScreenSectionKey.CAST,
    MetaScreenSectionKey.COMMENTS,
    MetaScreenSectionKey.PRODUCTION,
    MetaScreenSectionKey.DETAILS,
)

private class TvRowTitles(
    val downloads: String, val production: String, val cast: String, val comments: String, val trailers: String,
    val episodes: String, val about: String, val more: String, val retry: String, val next: String,
)

private fun posterRow(
    key: String,
    title: String,
    items: List<MetaPreview>,
    watchedKeys: Set<String>,
    fullyWatchedSeriesKeys: Set<String>,
    links: TvTitleLinks,
) = TvPageRow(
    key, title, PosterWidth,
    items.distinctBy(MetaPreview::stableKey).map { item ->
        TvPageCard(item.stableKey(), onOpen = { links.onTitle(item) }, preview = item) { selected ->
            TvPosterCard(item, WatchingState.isPosterWatched(watchedKeys, item, fullyWatchedSeriesKeys), selected)
        }
    },
)

@Composable
private fun tvTitleFacts(meta: MetaDetails, series: Boolean): List<Pair<String, String>> = buildList {
    if (meta.director.isNotEmpty()) add(stringResource(Res.string.details_director) to meta.director.take(3).joinToString(", "))
    if (meta.writer.isNotEmpty()) add(stringResource(Res.string.details_writer) to meta.writer.take(3).joinToString(", "))
    (meta.released ?: meta.releaseInfo)?.let { add(stringResource(Res.string.details_release_info) to formatReleaseDateForDisplay(it)) }
    formatRuntimeForDisplay(meta.runtime)?.let { add(stringResource(Res.string.details_runtime) to it) }
    meta.status?.let { add(stringResource(Res.string.details_status) to localizedMediaStatusLabel(it, series)) }
    meta.ageRating?.let { add(stringResource(Res.string.details_certification) to it) }
    meta.country?.let { add(stringResource(Res.string.details_origin_country) to it) }
    meta.language?.let { add(stringResource(Res.string.details_original_language) to it.uppercase()) }
}.filter { it.second.isNotBlank() }

/** Some sources only say what kind of clip it is, in one of the two. */
private fun trailerName(trailer: MetaTrailer): String =
    listOfNotNull(trailer.displayName, trailer.name).firstOrNull { it.isNotBlank() && !it.equals(trailer.type, ignoreCase = true) } ?: trailer.type

private fun MetaTrailer.picture(): String? = if (url != null) thumbnail else "https://img.youtube.com/vi/$key/hqdefault.jpg"

@Composable
internal fun TvPosterCard(item: MetaPreview, watched: Boolean, selected: Boolean, marked: Boolean = false) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(2f / 3f).tvRing(selected || marked, Corner, if (selected) Color.White else Color(0xFF8B9095)).clip(CardCorner).background(CardColor),
    ) { TvPoster(item.poster ?: item.banner, item.name, watched) }
}

@Composable
private fun TvWidePicture(
    image: String?,
    selected: Boolean,
    zoom: Float = 1f,
    hidden: Boolean = false,
    over: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {},
) {
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).tvRing(selected, Corner).clip(CardCorner).background(CardColor)) {
        if (!image.isNullOrBlank()) {
            NuvioAsyncImage(
                model = image,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (zoom != 1f) Modifier.graphicsLayer { scaleX = zoom; scaleY = zoom } else Modifier)
                    .then(if (hidden) Modifier.blur(18.dp) else Modifier),
                contentScale = ContentScale.Crop,
            )
        }
        over()
    }
}

/** An episode as a line: its picture, its name and what happens in it. */
@Composable
private fun TvEpisodeLine(
    episode: MetaVideo,
    title: String,
    facts: List<String>,
    image: String?,
    hidden: Boolean,
    watched: Boolean,
    rewatched: Boolean,
    progress: Float?,
    selected: Boolean,
) = TvLine(
    selected = selected,
    name = episode.episode?.let { "$it. $title" } ?: title,
    facts = facts,
    story = episode.overview.takeUnless { hidden },
) {
    TvWidePicture(image, selected = false, hidden = hidden) {
        if (watched) TvTick(Modifier.align(Alignment.TopEnd).padding(5.dp))
        if (rewatched) {
            Text(
                text = stringResource(Res.string.episode_cd_rewatched),
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
            )
        } else {
            EpisodeAvailabilityBadge(episode, Modifier.align(Alignment.TopStart).padding(8.dp))
        }
        progress?.let {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(10.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.32f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(it).background(Color.White))
            }
        }
    }
}

@Composable
private fun TvNextSeasonLine(image: String?, next: String, season: String, selected: Boolean) =
    TvLine(selected, name = season, facts = listOf(next), story = null) { TvWidePicture(image, selected = false) }

@Composable
private fun TvLine(selected: Boolean, name: String, facts: List<String>, story: String?, picture: @Composable () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(Color.White.copy(alpha = 0.13f), shape).border(2.5.dp, Color.White, shape) else Modifier)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(25.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(220.dp)) { picture() }
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold), color = Color.White.copy(alpha = if (selected) 1f else 0.88f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (facts.isNotEmpty()) {
                Row(Modifier.padding(top = 1.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    facts.forEach { Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp), color = Color.White.copy(alpha = 0.58f), maxLines = 1) }
                }
            }
            story?.trim()?.takeIf { it.isNotEmpty() }?.let {
                Text(it, Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.5.sp, lineHeight = 23.5.sp), color = Color.White.copy(alpha = if (selected) 0.86f else 0.66f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun TvPersonCard(person: MetaPerson, selected: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(PersonPicture).tvRing(selected, PersonPicture / 2).clip(CircleShape).background(CardColor),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = person.name.split(' ').filter { it.isNotBlank() }.let { listOfNotNull(it.firstOrNull(), it.drop(1).lastOrNull()) }.joinToString("") { it.take(1).uppercase() },
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 30.sp, fontWeight = FontWeight.SemiBold),
                color = Color(0xFF8C9298),
            )
            if (!person.photo.isNullOrBlank()) {
                NuvioAsyncImage(model = person.photo, contentDescription = person.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        TvCardNames(person.name, person.role, selected, centred = true, nameLines = 2)
    }
}

@Composable
private fun TvTextCard(title: String, text: String, selected: Boolean) {
    Column(
        Modifier.fillMaxWidth().height(206.dp).tvRing(selected, Corner).clip(CardCorner).background(CardColor).padding(horizontal = 20.dp, vertical = 17.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.5.sp, lineHeight = 23.sp), color = Color(0xFFC9CDD1), maxLines = 6, overflow = TextOverflow.Ellipsis)
    }
}

/** Logos are drawn for light paper, so they get some. */
@Composable
private fun TvCompanyCard(company: MetaCompany, selected: Boolean) {
    val logo = !company.logo.isNullOrBlank()
    Box(
        Modifier.fillMaxWidth().height(104.dp).tvRing(selected, Corner).clip(CardCorner).background(if (logo) Color(0xFFE9EBED) else CardColor).padding(horizontal = 28.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (logo) {
            NuvioAsyncImage(model = company.logo, contentDescription = company.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            Text(company.name, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold), color = Color.White, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TvAboutCard(facts: List<Pair<String, String>>, selected: Boolean) {
    Column(
        Modifier.fillMaxWidth().tvRing(selected, 15.dp).clip(RoundedCornerShape(15.dp)).background(CardColor).padding(horizontal = 34.dp, vertical = 27.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        facts.chunked(3).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                repeat(3) { at ->
                    Column(Modifier.weight(1f)) {
                        line.getOrNull(at)?.let { (label, value) ->
                            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp, lineHeight = 21.sp), color = Color(0xFF9AA0A6), maxLines = 1)
                            Text(value, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFFF5F6F7), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

private val CardColor = Color(0xFF1C1D1F)
private val Corner: Dp = 11.dp
private val CardCorner = RoundedCornerShape(Corner)
private val WideWidth = 255.dp
private val PosterWidth = 163.dp
private val PersonWidth = 148.dp
private val PersonPicture = 120.dp
private val CommentWidth = 346.dp
private val CompanyWidth = 200.dp
