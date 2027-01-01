package com.nuvio.app.features.details.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.People
import androidx.compose.runtime.Composable
import com.nuvio.app.features.downloads.DownloadItem
import com.nuvio.app.features.downloads.TitleDownloadState
import com.nuvio.app.features.settings.SettingsPage
import com.nuvio.app.features.settings.ZSettingsNavigation
import com.nuvio.app.features.social.socialRecommendAction
import com.nuvio.app.features.streams.isNothingSetUp
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.watch_party_title
import nuvio.composeapp.generated.resources.zhome_no_source_action
import org.jetbrains.compose.resources.stringResource

/** Z actions at the same seam in the phone section and upstream's tablet hero. */
@Composable
internal fun ZDetailActions(
    playLabel: String,
    playEnabled: Boolean,
    isSaved: Boolean,
    isWatched: Boolean,
    isTablet: Boolean,
    shuffleEnabled: Boolean,
    contentType: String,
    hasEpisodes: Boolean,
    titleDownloadState: TitleDownloadState,
    onDownloadClick: () -> Unit,
    onDownloadedItemManage: (DownloadItem) -> Unit,
    onWatchTogetherClick: (() -> Unit)?,
    onPlayClick: () -> Unit,
    onPlayLongClick: (() -> Unit)?,
    onShuffleClick: (() -> Unit)?,
    onWatchedClick: () -> Unit,
    onSaveClick: () -> Unit,
    onSaveLongClick: (() -> Unit)?,
) {
    val setUp = !playEnabled && isNothingSetUp()
    DetailActions(
        playLabel = if (setUp) stringResource(Res.string.zhome_no_source_action) else playLabel,
        playEnabled = playEnabled || setUp, isSaved = isSaved, isWatched = isWatched,
        isTablet = isTablet, shuffleEnabled = shuffleEnabled,
        onPlayClick = if (setUp) ({ ZSettingsNavigation.open(SettingsPage.ContentDiscovery) }) else onPlayClick,
        onPlayLongClick = onPlayLongClick.takeUnless { setUp }, onShuffleClick = onShuffleClick,
        onWatchedClick = onWatchedClick, onSaveClick = onSaveClick, onSaveLongClick = onSaveLongClick,
        prefixActions = listOf(titleDownloadSecondaryAction(
            isSeriesLike = isSeriesLikeTitle(contentType, hasEpisodes),
            titleDownloadState = titleDownloadState, onDownloadClick = onDownloadClick,
            onDownloadedItemManage = onDownloadedItemManage,
        )),
        suffixActions = buildList {
            onWatchTogetherClick?.let { action ->
                add(DetailSecondaryAction(
                    label = stringResource(Res.string.watch_party_title),
                    icon = Icons.Rounded.People, onClick = action,
                ))
            }
            socialRecommendAction()?.let(::add)
        },
    )
}
