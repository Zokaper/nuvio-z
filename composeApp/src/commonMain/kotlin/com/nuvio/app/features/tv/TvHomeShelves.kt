package com.nuvio.app.features.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.home.HomeCatalogSection
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.canOpenCatalog
import com.nuvio.app.features.home.components.continueWatchingCardArtworkUrl
import com.nuvio.app.features.home.components.continueWatchingCardBadgeText
import com.nuvio.app.features.home.stableKey
import com.nuvio.app.features.social.FriendActivityHomeGroupLimit
import com.nuvio.app.features.social.RecentActivityRun
import com.nuvio.app.features.social.RecommendedTitle
import com.nuvio.app.features.social.SocialHomeActivityTile
import com.nuvio.app.features.social.SocialHomeLiveTile
import com.nuvio.app.features.social.WatchingNowItem
import com.nuvio.app.features.social.WatchingNowJoinAffordance
import com.nuvio.app.features.social.groupFriendActivity
import com.nuvio.app.features.social.orderWatchingNowForDisplay
import com.nuvio.app.features.social.socialSessionKey
import com.nuvio.app.features.watchprogress.ContinueWatchingItem
import com.nuvio.app.features.watchprogress.continueWatchingItemKey
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.home_view_all
import nuvio.composeapp.generated.resources.social_see_all
import nuvio.composeapp.generated.resources.streams_episode_badge
import org.jetbrains.compose.resources.stringResource

internal val TvWideCardWidth = 264.dp
internal val TvWideCardHeight = 149.dp
private val TvPosterWidth = 138.dp
private val TvPosterHeight = 207.dp

internal fun tvCatalogShelf(
    section: HomeCatalogSection,
    key: String,
    isWatched: (MetaPreview) -> Boolean,
    onOpen: (MetaPreview) -> Unit,
    onHold: (MetaPreview) -> Unit,
    onViewAll: (() -> Unit)?,
): TvShelf {
    val cards = section.items.take(CATALOG_LIMIT).distinctBy(MetaPreview::stableKey).map { item ->
        TvCard(
            key = item.stableKey(),
            preview = item,
            onOpen = { onOpen(item) },
            onHold = { onHold(item) },
        ) { TvPoster(item.poster ?: item.banner, item.name, watched = isWatched(item)) }
    }
    val last = if (onViewAll != null && section.canOpenCatalog(CATALOG_LIMIT)) {
        listOf(TvCard(key = "view-all", preview = null, onOpen = onViewAll) { TvViewAll(stringResource(Res.string.home_view_all)) })
    } else {
        emptyList()
    }
    return TvShelf(key, section.title, TvPosterWidth, TvPosterHeight, cards + last)
}

internal fun tvCollectionShelf(key: String, collection: Collection, onOpen: (CollectionFolder) -> Unit): TvShelf =
    TvShelf(
        key = key,
        title = collection.title,
        cardWidth = TvWideCardWidth,
        cardHeight = TvWideCardHeight,
        cards = collection.folders.distinctBy { it.id }.map { folder ->
            TvCard(key = folder.id, preview = null, onOpen = { onOpen(folder) }) {
                TvPoster(folder.coverImageUrl ?: folder.heroBackdropUrl, folder.title, watched = false, wide = true)
            }
        },
    )

internal fun tvContinueShelf(
    key: String,
    title: String,
    items: List<ContinueWatchingItem>,
    useEpisodeThumbnails: Boolean,
    onOpen: (ContinueWatchingItem) -> Unit,
    onHold: (ContinueWatchingItem) -> Unit,
): TvShelf = TvShelf(
    key = key,
    title = title,
    cardWidth = TvWideCardWidth,
    cardHeight = TvWideCardHeight,
    cards = items.distinctBy(::continueWatchingItemKey).map { item ->
        TvCard(
            key = continueWatchingItemKey(item),
            preview = MetaPreview(
                id = item.parentMetaId,
                type = item.parentMetaType,
                name = item.title,
                poster = item.poster,
                banner = item.background,
                logo = item.logo,
            ),
            onOpen = { onOpen(item) },
            onHold = { onHold(item) },
        ) { TvContinueCard(item, useEpisodeThumbnails) }
    },
)

/** What friends are watching or have watched, as on Home elsewhere. The cards open the title. */
internal fun tvFriendsShelf(
    title: String,
    watchingNow: List<WatchingNowItem>,
    activity: List<RecentActivityRun>,
    nowMs: Long,
    onOpen: (type: String, id: String, title: String) -> Unit,
    onSeeAll: (() -> Unit)?,
): TvShelf {
    val live = orderWatchingNowForDisplay(watchingNow).distinctBy { it.socialSessionKey() }.map { item ->
        val open = { onOpen(item.contentType, item.contentId, item.title) }
        TvCard(
            key = "live:${item.socialSessionKey()}",
            preview = MetaPreview(item.contentId, item.contentType, item.title, poster = item.poster, banner = item.background),
            onOpen = open,
        ) { SocialHomeLiveTile(item, WatchingNowJoinAffordance.None, onClick = open, onDetails = open, modifier = Modifier.fillMaxSize()) }
    }
    val recent = groupFriendActivity(activity).take(FriendActivityHomeGroupLimit).distinctBy { it.contentId }.map { group ->
        val open = { onOpen(group.contentType, group.contentId, group.title) }
        TvCard(
            key = "recent:${group.contentId}",
            preview = MetaPreview(group.contentId, group.contentType, group.title, poster = group.poster, banner = group.background),
            onOpen = open,
        ) { SocialHomeActivityTile(group, nowMs, onClick = open, modifier = Modifier.fillMaxSize()) }
    }
    val last = onSeeAll?.let {
        listOf(TvCard(key = "view-all", preview = null, onOpen = it) { TvViewAll(stringResource(Res.string.social_see_all)) })
    }.orEmpty()
    return TvShelf("z-social-friends", title, TvWideCardWidth, TvWideCardHeight, live + recent + last)
}

internal fun tvRecommendedShelf(
    title: String,
    titles: List<RecommendedTitle>,
    onOpen: (type: String, id: String, title: String) -> Unit,
): TvShelf = TvShelf(
    key = "z-social-recommended",
    title = title,
    cardWidth = TvWideCardWidth,
    cardHeight = TvWideCardHeight,
    cards = titles.distinctBy { it.contentId }.map { rec ->
        TvCard(
            key = rec.contentId,
            preview = MetaPreview(rec.contentId, rec.contentType, rec.title, poster = rec.poster, banner = rec.background),
            onOpen = { onOpen(rec.contentType, rec.contentId, rec.title) },
        ) { TvPoster(rec.background ?: rec.poster, rec.title, watched = false, wide = true) }
    },
)

@Composable
internal fun TvPoster(image: String?, title: String, watched: Boolean, wide: Boolean = false) {
    Box(Modifier.fillMaxSize()) {
        // Under the picture, so a title without one still has a name.
        Text(
            text = title,
            modifier = Modifier.align(Alignment.Center).padding(12.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        NuvioAsyncImage(
            model = image,
            contentDescription = title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        if (wide && image != null) {
            TvCardShade()
            Text(
                text = title,
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (watched) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp)) }
        }
    }
}

@Composable
private fun TvContinueCard(item: ContinueWatchingItem, useEpisodeThumbnails: Boolean) {
    Box(Modifier.fillMaxSize()) {
        NuvioAsyncImage(
            model = item.continueWatchingCardArtworkUrl(useEpisodeThumbnails, preferBackdropForNextUp = false),
            contentDescription = item.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        TvCardShade()
        Text(
            text = continueWatchingCardBadgeText(item, airDateText = null),
            modifier = Modifier.align(Alignment.TopEnd).padding(9.dp)
                .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.68f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 14.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.seasonNumber != null && item.episodeNumber != null) {
                val code = stringResource(Res.string.streams_episode_badge, item.seasonNumber, item.episodeNumber)
                Text(
                    text = listOfNotNull(code, item.episodeTitle?.takeIf { it.isNotBlank() }).joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (item.progressFraction > 0f) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(item.progressFraction.coerceIn(0.01f, 1f)).background(Color.White))
            }
        }
    }
}

@Composable
private fun TvCardShade() {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.82f)),
        ),
    )
}

@Composable
private fun TvViewAll(label: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private const val CATALOG_LIMIT = 40
