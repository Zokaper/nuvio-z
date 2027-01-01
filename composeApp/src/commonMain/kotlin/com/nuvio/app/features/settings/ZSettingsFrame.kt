package com.nuvio.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.setup.AdvancedPanelPreview
import com.nuvio.app.features.setup.AdvancedPreviewFrame
import com.nuvio.app.features.setup.AdvancedSetupLive
import com.nuvio.app.features.setup.AdvancedSetupPanel
import com.nuvio.app.features.setup.previewHeight
import com.nuvio.app.features.setup.previewIsInteractive
import com.nuvio.app.isDesktop
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The picture over a page, only where it shows the very thing that is being changed. Most pages had one
 * from the setup wizard, and the maintainer had those removed (2027-01-01).
 */
@Composable
internal fun ZPagePicture(page: SettingsPage, live: AdvancedSetupLive, windowHeight: Dp, wide: Boolean) {
    val panel = when (page) {
        SettingsPage.Subtitles -> AdvancedSetupPanel.SubtitleLook
        SettingsPage.PosterCustomization -> AdvancedSetupPanel.PosterShape
        else -> return
    }
    // A phone that is this short needs the room for the controls.
    if (!wide && windowHeight < 640.dp) return
    // Posters need their titles in it: whether those are shown is one of the choices.
    val share = if (wide && panel == AdvancedSetupPanel.PosterShape) 0.37f else 0.3f
    val height = panel.previewHeight(desktop = false).coerceAtMost(windowHeight * share)
    Box(Modifier.fillMaxWidth().background(MaterialTheme.nuvio.colors.background).padding(bottom = 10.dp).height(height).clipToBounds()) {
        AdvancedPreviewFrame(Modifier.fillMaxSize(), interactive = panel.previewIsInteractive) {
            AdvancedPanelPreview(panel = panel, facts = live.facts, values = live.values, desktop = false)
        }
    }
}

@Composable
internal fun zPageTitle(page: SettingsPage): String = stringResource(
    when {
        page == SettingsPage.ThisDevice && RemoteInput.isTelevision -> Res.string.zset_this_tv
        page == SettingsPage.ThisDevice && isDesktop -> Res.string.zset_this_computer
        page == SettingsPage.Addons -> Res.string.zset_all_addons
        page == SettingsPage.MoreConnections && DiscordRichPresenceRepository.isSupported -> Res.string.zset_connections_discord
        else -> page.titleRes
    },
)

internal fun zPageLine(page: SettingsPage): StringResource? = when (page) {
    SettingsPage.Advanced -> Res.string.zset_advanced_line
    SettingsPage.ChoosingFiles -> Res.string.zset_choosing_line
    SettingsPage.PlayerEngine -> Res.string.zset_engine_line
    SettingsPage.Buffering -> Res.string.zset_buffering_line
    SettingsPage.SoundOutput -> Res.string.zset_sound_line
    SettingsPage.SubtitleLoading -> Res.string.zset_subtitle_loading_line
    SettingsPage.SkipTimes -> Res.string.zset_skip_times_line
    SettingsPage.TmdbAndRatings -> Res.string.zset_tmdb_line
    SettingsPage.PostersAndBadges -> Res.string.zset_badges_line
    SettingsPage.MoreConnections -> Res.string.zset_connections_line
    SettingsPage.CrashReports -> Res.string.zset_crash_line
    SettingsPage.ThisDevice -> Res.string.zset_device_line
    SettingsPage.About -> Res.string.zset_about_line
    SettingsPage.Account -> Res.string.zset_account_line
    SettingsPage.Homescreen, SettingsPage.HomeRows -> Res.string.zset_home_line
    SettingsPage.ContinueWatching -> Res.string.zset_cw_line
    SettingsPage.PageParts -> Res.string.zset_parts_line
    SettingsPage.KeepNuvioWorking -> Res.string.selfsign_root_description
    else -> null
}
