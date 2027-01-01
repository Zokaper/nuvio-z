package com.nuvio.app.features.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.network.NetworkStatusRepository
import com.nuvio.app.core.ui.DuplicateSafeLazyEntry
import com.nuvio.app.core.ui.NuvioNetworkOfflineCard
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.enabledAddons
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.home.HomeCatalogSection
import com.nuvio.app.features.home.HomeCatalogSettingsItem
import com.nuvio.app.features.home.HomeRepository
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.components.HomeEmptyStateCard
import com.nuvio.app.features.social.RecentActivityRun
import com.nuvio.app.features.social.RecommendedTitle
import com.nuvio.app.features.social.WatchingNowItem
import com.nuvio.app.features.watching.application.WatchingState
import com.nuvio.app.features.watchprogress.ContinueWatchingItem
import com.nuvio.app.features.watchprogress.WatchProgressClock
import com.nuvio.app.features.settings.SettingsPage
import com.nuvio.app.features.settings.ZSettingsNavigation
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_retry
import nuvio.composeapp.generated.resources.compose_settings_page_continue_watching
import nuvio.composeapp.generated.resources.home_empty_no_rows_message
import nuvio.composeapp.generated.resources.home_empty_no_rows_title
import nuvio.composeapp.generated.resources.zhome_no_source_action
import nuvio.composeapp.generated.resources.zhome_no_source_message
import nuvio.composeapp.generated.resources.zhome_no_source_title
import nuvio.composeapp.generated.resources.home_load_failed_title
import nuvio.composeapp.generated.resources.social_friends
import nuvio.composeapp.generated.resources.social_recommended_to_you
import nuvio.composeapp.generated.resources.upcoming_section_title
import org.jetbrains.compose.resources.stringResource

/** Turns the rows Home already worked out into the shelves of [TvHome]. */
@Composable
internal fun TvHomePage(
    modifier: Modifier,
    continueWatching: List<ContinueWatchingItem>,
    upcoming: List<ContinueWatchingItem>,
    useEpisodeThumbnails: Boolean,
    watchingNow: List<WatchingNowItem>,
    friendActivity: List<RecentActivityRun>,
    recommended: List<RecommendedTitle>,
    rows: List<DuplicateSafeLazyEntry<HomeCatalogSettingsItem>>,
    collections: Map<String, Collection>,
    catalogs: Map<String, HomeCatalogSection>,
    watchedKeys: Set<String>,
    fullyWatchedSeriesKeys: Set<String>,
    loading: Boolean,
    noSources: Boolean,
    errorMessage: String?,
    onPosterClick: ((MetaPreview) -> Unit)?,
    onPosterHold: ((MetaPreview) -> Unit)?,
    onContinueWatchingClick: ((ContinueWatchingItem) -> Unit)?,
    onContinueWatchingHold: ((ContinueWatchingItem) -> Unit)?,
    onCatalogClick: ((HomeCatalogSection) -> Unit)?,
    onFolderClick: ((collectionId: String, folderId: String) -> Unit)?,
    onSeeAllFriends: (() -> Unit)?,
) {
    val continueTitle = stringResource(Res.string.compose_settings_page_continue_watching)
    val upcomingTitle = stringResource(Res.string.upcoming_section_title)
    val friendsTitle = stringResource(Res.string.social_friends)
    val recommendedTitle = stringResource(Res.string.social_recommended_to_you)

    // Read when a card is pressed, so a new callback does not rebuild every shelf.
    val openPoster by rememberUpdatedState(onPosterClick)
    val holdPoster by rememberUpdatedState(onPosterHold)
    val openContinue by rememberUpdatedState(onContinueWatchingClick)
    val holdContinue by rememberUpdatedState(onContinueWatchingHold)
    val openCatalog by rememberUpdatedState(onCatalogClick)
    val openFolder by rememberUpdatedState(onFolderClick)
    val seeAllFriends by rememberUpdatedState(onSeeAllFriends)

    val shelves = remember(
        continueWatching, upcoming, useEpisodeThumbnails, watchingNow, friendActivity, recommended,
        rows, collections, catalogs, watchedKeys, fullyWatchedSeriesKeys,
    ) {
        val openTitle: (String, String, String) -> Unit = { type, id, title ->
            openPoster?.invoke(MetaPreview(id = id, type = type, name = title))
        }
        buildList {
            if (continueWatching.isNotEmpty()) {
                add(
                    tvContinueShelf(
                        "tv-continue", continueTitle, continueWatching, useEpisodeThumbnails,
                        onOpen = { openContinue?.invoke(it) },
                        onHold = { holdContinue?.invoke(it) },
                    ),
                )
            }
            if (upcoming.isNotEmpty()) {
                add(
                    tvContinueShelf(
                        "tv-upcoming", upcomingTitle, upcoming, useEpisodeThumbnails,
                        onOpen = { openContinue?.invoke(it) },
                        onHold = { holdContinue?.invoke(it) },
                    ),
                )
            }
            if (watchingNow.isNotEmpty() || friendActivity.isNotEmpty()) {
                add(
                    tvFriendsShelf(
                        friendsTitle, watchingNow, friendActivity, WatchProgressClock.nowEpochMs(), openTitle,
                        onSeeAll = { seeAllFriends?.invoke() },
                    ),
                )
            }
            if (recommended.isNotEmpty()) add(tvRecommendedShelf(recommendedTitle, recommended, openTitle))
            rows.forEach { row ->
                val collection = collections[row.value.key].takeIf { row.value.isCollection }
                val catalog = catalogs[row.value.key]?.takeIf { !row.value.isCollection && it.items.isNotEmpty() }
                when {
                    collection != null && collection.folders.isNotEmpty() -> add(
                        tvCollectionShelf(row.lazyKey.toString(), collection) { openFolder?.invoke(collection.id, it.id) },
                    )
                    catalog != null -> add(
                        tvCatalogShelf(
                            section = catalog,
                            key = row.lazyKey.toString(),
                            isWatched = { item ->
                                WatchingState.isPosterWatched(
                                    watchedKeys = watchedKeys,
                                    item = item,
                                    fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                                )
                            },
                            onOpen = { openPoster?.invoke(it) },
                            onHold = { holdPoster?.invoke(it) },
                            onViewAll = { openCatalog?.invoke(catalog) },
                        ),
                    )
                }
            }
        }
    }

    val details by remember {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize()) {
        TvHome(shelves = shelves, showImdbRating = details.showOverallRatings) {
            if (!loading) {
                TvHomeEmpty(noSources, errorMessage)
            } else {
                // Where the first shelves are going to be.
                TvSlowSources(Modifier.padding(start = 20.dp, top = 264.dp))
                TvWaitingPosters(Modifier.padding(start = 20.dp, top = 312.dp), rows = 2, columns = 7, width = 138.dp, gap = 16.dp)
            }
        }
    }
}

@Composable
private fun TvHomeEmpty(noSources: Boolean, errorMessage: String?) {
    val network by NetworkStatusRepository.uiState.collectAsStateWithLifecycle()
    val setUp = noSources && errorMessage == null
    val retry = {
        NetworkStatusRepository.requestRefresh(force = true)
        AddonRepository.refreshAll()
        HomeRepository.refresh(AddonRepository.uiState.value.addons.enabledAddons(), force = true)
    }
    if (network.isOfflineLike) {
        NuvioNetworkOfflineCard(condition = network.condition, onRetry = retry)
    } else {
        HomeEmptyStateCard(
            title = stringResource(
                when {
                    errorMessage != null -> Res.string.home_load_failed_title
                    noSources -> Res.string.zhome_no_source_title
                    else -> Res.string.home_empty_no_rows_title
                },
            ),
            message = errorMessage ?: stringResource(
                if (noSources) Res.string.zhome_no_source_message else Res.string.home_empty_no_rows_message,
            ),
            actionLabel = stringResource(if (setUp) Res.string.zhome_no_source_action else Res.string.action_retry),
            onActionClick = if (setUp) ({ ZSettingsNavigation.open(SettingsPage.ContentDiscovery) }) else retry,
        )
    }
}
