package com.nuvio.app.features.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.navigation.LocalNativeNavigationBarHidden
import com.nuvio.app.core.ui.NuvioScreenHeader
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.RemoteNoHeadingKey
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioBlockFocus
import com.nuvio.app.core.ui.nuvioPlatformExtraTopPadding
import com.nuvio.app.features.setup.AdvancedPanelPreview
import com.nuvio.app.features.setup.AdvancedPreviewFrame
import com.nuvio.app.features.setup.AdvancedSetupLive
import com.nuvio.app.features.setup.AdvancedSetupPanel
import com.nuvio.app.features.setup.SetupPagePreview
import com.nuvio.app.features.setup.SetupPageValues
import com.nuvio.app.features.setup.SetupStep
import com.nuvio.app.features.setup.desktopControlPaneWidth
import com.nuvio.app.features.setup.previewHeight
import com.nuvio.app.features.setup.previewIsInteractive
import com.nuvio.app.isDesktop
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The picture that goes with a page: one of first setup's, or one of Device Setup's. */
private sealed interface ZPicture {
    data class Step(val step: SetupStep) : ZPicture
    data class Panel(val panel: AdvancedSetupPanel) : ZPicture
}

private fun zPictureFor(page: SettingsPage): ZPicture? = when (page) {
    SettingsPage.ContentDiscovery, SettingsPage.Addons -> ZPicture.Step(SetupStep.Sources)
    SettingsPage.Playback -> ZPicture.Step(SetupStep.PlaybackMode)
    SettingsPage.Downloads -> ZPicture.Step(SetupStep.DownloadMode)
    SettingsPage.Language -> ZPicture.Step(SetupStep.Language)
    SettingsPage.Social -> ZPicture.Step(SetupStep.Social)
    SettingsPage.Subtitles -> ZPicture.Panel(AdvancedSetupPanel.SubtitleLook)
    SettingsPage.SkippingAndControls -> ZPicture.Panel(AdvancedSetupPanel.NextEpisode)
    SettingsPage.Appearance -> ZPicture.Panel(AdvancedSetupPanel.ThemePalette)
    SettingsPage.PosterCustomization -> ZPicture.Panel(AdvancedSetupPanel.PosterShape)
    SettingsPage.Homescreen -> ZPicture.Panel(AdvancedSetupPanel.HomeHero).takeUnless { RemoteInput.isTelevision }
    SettingsPage.MetaScreen -> ZPicture.Panel(AdvancedSetupPanel.DetailLayout)
    SettingsPage.Streams -> ZPicture.Panel(AdvancedSetupPanel.SourceListLook)
    SettingsPage.Navigation -> ZPicture.Panel(AdvancedSetupPanel.NavigationStyle).takeUnless { RemoteInput.isTelevision }
    SettingsPage.Notifications -> ZPicture.Panel(AdvancedSetupPanel.Notifications)
    SettingsPage.Integrations -> ZPicture.Panel(AdvancedSetupPanel.TrackingServices)
    else -> null
}

@Composable
private fun ZPictureView(picture: ZPicture, values: SetupPageValues, live: AdvancedSetupLive, large: Boolean) {
    when (picture) {
        is ZPicture.Step -> SetupPagePreview(step = picture.step, values = values, large = large)
        is ZPicture.Panel -> AdvancedPreviewFrame(Modifier.fillMaxSize(), interactive = picture.panel.previewIsInteractive) {
            AdvancedPanelPreview(panel = picture.panel, facts = live.facts, values = live.values, desktop = large)
        }
    }
}

/**
 * A wide window or a TV: the picture on the left, the same list a phone has on the right. Settings had
 * a second layout for tablets, which every page had to be added to twice.
 *
 * The page's name and Back are at the top left, over the picture: over the list they crowded it and
 * read as part of it. A TV has no Back arrow, since the remote has the button.
 */
@Composable
internal fun ZSettingsSplit(
    page: SettingsPage,
    /** Null on the first page. */
    onBack: (() -> Unit)?,
    topChromePadding: Dp?,
    /** See `MobileSettingsScreen`. */
    opensInPlace: Boolean,
    /** What the picture is of: the open page, or on the first page the row that is pointed at. */
    shown: SettingsPage,
    /** A row that is no page, by its name and a line about it: shown instead of [shown]. */
    action: Pair<String, String>?,
    values: SetupPageValues,
    live: AdvancedSetupLive,
    content: @Composable () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    BoxWithConstraints(Modifier.fillMaxSize().background(tokens.colors.background)) {
        val listWidth = desktopControlPaneWidth(maxWidth)
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                ZWideHeader(page, onBack, topChromePadding, opensInPlace)
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .then(if (RemoteInput.isTelevision) Modifier.nuvioBlockFocus() else Modifier),
                ) {
                    AnimatedContent(
                        targetState = shown to action,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                        label = "settings_picture",
                    ) { (pictured, pointed) ->
                        val picture = zPictureFor(pictured)
                        when {
                            pointed != null -> ZPageCaption(pointed.first, pointed.second)
                            picture != null -> ZPictureView(picture, values, live, large = true)
                            // The open page already has its name at the top; only a row pointed at needs one here.
                            pictured != page -> ZPageCaption(zPageTitle(pictured), zPageLine(pictured)?.let { stringResource(it) })
                        }
                    }
                }
            }
            Box(
                Modifier
                    .width(tokens.borders.hairline)
                    .fillMaxHeight()
                    .background(tokens.colors.borderSubtle.copy(alpha = 0.6f)),
            )
            Box(Modifier.width(listWidth).fillMaxHeight().semantics { this[RemoteNoHeadingKey] = true }) { content() }
        }
    }
}

/** The open page's name over the picture, and for a page with no picture what it is for. */
@Composable
private fun ZWideHeader(page: SettingsPage, onBack: (() -> Unit)?, topChromePadding: Dp?, opensInPlace: Boolean) {
    val tokens = MaterialTheme.nuvio
    val top = topChromePadding
        ?: (WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + nuvioPlatformExtraTopPadding)
    Column(Modifier.fillMaxWidth().padding(horizontal = tokens.spacing.screenHorizontal)) {
        CompositionLocalProvider(
            LocalNativeNavigationBarHidden provides (opensInPlace || LocalNativeNavigationBarHidden.current),
        ) {
            NuvioScreenHeader(
                title = zPageTitle(page),
                topPadding = top + zWideTopGap(),
                onBack = onBack.takeUnless { RemoteInput.isTelevision },
            )
        }
        if (zPictureFor(page) == null) {
            zPageLine(page)?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.colors.textSecondary,
                )
            }
        }
    }
}

/** Above the page's name and above the list beside it, so that both start level. */
@Composable
internal fun zWideTopGap(): Dp = if (RemoteInput.isTelevision) 28.dp else MaterialTheme.nuvio.spacing.screenTop

/** For a row with nothing to draw: its name, and what it is for. */
@Composable
private fun ZPageCaption(title: String, line: String?) {
    val tokens = MaterialTheme.nuvio
    Column(
        Modifier.fillMaxSize().padding(horizontal = 48.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        line?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** On a phone the picture stays above the list, where the window is tall enough to spare it. */
@Composable
internal fun ZNarrowPicture(page: SettingsPage, values: SetupPageValues, live: AdvancedSetupLive, windowHeight: Dp) {
    if (windowHeight < 640.dp) return
    val picture = zPictureFor(page) ?: return
    // Trakt's row of logos and the alerts say nothing their own page does not.
    if (page == SettingsPage.Integrations || page == SettingsPage.Notifications || page == SettingsPage.Addons) return
    // The navigation and social pages draw their own.
    if (page == SettingsPage.Navigation || page == SettingsPage.Social) return
    val height = when (picture) {
        is ZPicture.Step -> 210.dp
        is ZPicture.Panel -> picture.panel.previewHeight(desktop = false)
    }.coerceAtMost(windowHeight * 0.28f)
    Box(Modifier.fillMaxWidth().height(height).clipToBounds()) { ZPictureView(picture, values, live, large = false) }
}

@Composable
internal fun zPageTitle(page: SettingsPage): String = stringResource(
    when {
        page == SettingsPage.ThisDevice && RemoteInput.isTelevision -> Res.string.zset_this_tv
        page == SettingsPage.ThisDevice && isDesktop -> Res.string.zset_this_computer
        page == SettingsPage.MoreConnections && DiscordRichPresenceRepository.isSupported -> Res.string.zset_connections_discord
        else -> page.titleRes
    },
)

private fun zPageLine(page: SettingsPage): StringResource? = when (page) {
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
