package com.nuvio.app.features.setup

import androidx.compose.runtime.Immutable
import com.nuvio.app.features.audiosync.AudioSyncSettings
import com.nuvio.app.features.audiosync.ensureAudioSyncInitialized
import com.nuvio.app.features.autosync.AutoSyncPreferencesRepository
import com.nuvio.app.features.settings.SubtitleSyncWaitChoice
import com.nuvio.app.features.mdblist.MdbListSettingsRepository
import com.nuvio.app.features.player.AndroidPlaybackEngine
import com.nuvio.app.features.player.SubtitleRenderer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.build.TrailerPlaybackMode
import com.nuvio.app.core.ui.CardDepthStyleRepository
import com.nuvio.app.core.ui.NuvioSegment
import com.nuvio.app.core.ui.NuvioSegmentedChoice
import com.nuvio.app.core.ui.PosterCardStyleRepository
import com.nuvio.app.core.ui.desktopCatalogShelfPosterBaseWidthDp
import com.nuvio.app.core.ui.floatingNavigationGlowSupported
import com.nuvio.app.core.ui.isLiquidGlassNativeTabBarSupported
import com.nuvio.app.core.ui.labelRes
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.details.EpisodeRatingsVisibility
import com.nuvio.app.features.details.MetaEpisodeCardStyle
import com.nuvio.app.features.details.MetaScreenBackgroundMode
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.downloads.DownloadDeviceSettings
import com.nuvio.app.features.downloads.DownloadMobileDataRule
import com.nuvio.app.features.downloads.DownloadModeCard
import com.nuvio.app.features.downloads.DownloadModeOrder
import com.nuvio.app.features.downloads.DownloadPolicyRepository
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.downloads.downloadMobileDataLabel
import com.nuvio.app.features.downloads.downloadModeName
import com.nuvio.app.features.downloads.forDownloads
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.player.AvailableLanguageOptions
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.SubtitleBackgroundColorSwatches
import com.nuvio.app.features.player.SubtitleColorSwatches
import com.nuvio.app.features.player.skip.AutoSkipSegmentType
import com.nuvio.app.features.player.skip.NextEpisodeThresholdMode
import com.nuvio.app.features.playback.PlaybackMode
import com.nuvio.app.features.playback.PlaybackModeCard
import com.nuvio.app.features.playback.playbackModeName
import com.nuvio.app.features.downloads.AudioPreference
import com.nuvio.app.features.downloads.CodecPreference
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.settings.DesktopNavigationLayout
import com.nuvio.app.features.settings.LanguageSettingsSection
import com.nuvio.app.features.settings.LanguageSelectionDialog
import com.nuvio.app.features.settings.LanguageSelectionOption
import com.nuvio.app.features.settings.NavBarStyle
import com.nuvio.app.features.settings.SettingsPage
import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.features.settings.ZSettingsNavigation
import com.nuvio.app.features.social.SocialFeaturePreferencesRepository
import com.nuvio.app.features.social.SocialIdentityBody
import com.nuvio.app.features.social.SocialRepository
import com.nuvio.app.features.social.WatchJoinPolicy
import com.nuvio.app.features.streams.StreamBackgroundMode
import com.nuvio.app.features.streams.StreamBadgePlacement
import com.nuvio.app.features.streams.StreamBadgeSettingsRepository
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingSectionStyle
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.isDesktop
import com.nuvio.app.isIos
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import androidx.compose.material.icons.rounded.Notifications
import com.nuvio.app.features.notifications.EpisodeReleaseNotificationsRepository
import com.nuvio.app.features.settings.DesktopUiZoom
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.buildHasKeyFor
import nuvio.composeapp.generated.resources.advanced_setup_ui_zoom_detail
import nuvio.composeapp.generated.resources.audio_sync_setting_description
import nuvio.composeapp.generated.resources.audio_sync_setting_title
import nuvio.composeapp.generated.resources.settings_notifications_episode_release_alerts
import nuvio.composeapp.generated.resources.settings_notifications_episode_release_alerts_description
import nuvio.composeapp.generated.resources.settings_appearance_desktop_ui_zoom
import nuvio.composeapp.generated.resources.settings_playback_subtitle_auto_sync
import nuvio.composeapp.generated.resources.settings_playback_subtitle_auto_sync_description
import nuvio.composeapp.generated.resources.zsubsync_wait_description
import nuvio.composeapp.generated.resources.zsubsync_wait_title

// String keys by wildcard, as `SetupWizardScreen.kt` does: this screen reads about a hundred.

/**
 * Everything Device Setup's borrowed steps and the Settings pages draw (Advanced Setup's hub, where
 * these controls started, went on 2027-01-01: Settings has the same rows), read live from the repositories its controls write - also what
 * Device Setup's navigation and player steps render from, so those steps and the panels they borrow
 * cannot disagree.
 */
@Immutable
internal class AdvancedSetupLive(val facts: AdvancedSetupFacts, val values: AdvancedSetupValues)

@Composable
internal fun rememberAdvancedSetupLive(): AdvancedSetupLive {
    val player by remember {
        PlayerSettingsRepository.ensureLoaded()
        PlayerSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val posterStyle by remember {
        PosterCardStyleRepository.ensureLoaded()
        PosterCardStyleRepository.uiState
    }.collectAsStateWithLifecycle()
    val depthStyle by remember {
        CardDepthStyleRepository.ensureLoaded()
        CardDepthStyleRepository.uiState
    }.collectAsStateWithLifecycle()
    val homeSettings by remember {
        HomeCatalogSettingsRepository.ensureLoaded()
        HomeCatalogSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val continueWatching by remember {
        ContinueWatchingPreferencesRepository.ensureLoaded()
        ContinueWatchingPreferencesRepository.uiState
    }.collectAsStateWithLifecycle()
    val metaSettings by remember {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val streamSettings by remember {
        StreamBadgeSettingsRepository.ensureLoaded()
        StreamBadgeSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val selectedTheme by remember { ThemeSettingsRepository.selectedTheme }.collectAsStateWithLifecycle()
    val amoledEnabled by remember { ThemeSettingsRepository.amoledEnabled }.collectAsStateWithLifecycle()
    val navBarStyle by remember { ThemeSettingsRepository.navBarStyle }.collectAsStateWithLifecycle()
    val navBarGlow by remember { ThemeSettingsRepository.navBarGlowEnabled }.collectAsStateWithLifecycle()
    val liquidGlass by remember { ThemeSettingsRepository.liquidGlassNativeTabBarEnabled }.collectAsStateWithLifecycle()
    val desktopNavLayout by remember {
        ThemeSettingsRepository.ensureLoaded()
        ThemeSettingsRepository.desktopNavigationLayout
    }.collectAsStateWithLifecycle()
    val downloadPolicy by remember {
        DownloadPolicyRepository.ensureLoaded()
        DownloadPolicyRepository.policy
    }.collectAsStateWithLifecycle()
    // Read, not loaded: loading the download store starts the engine, so that waits for the panel
    // that asks a device question - the wizard's rule.
    val deviceDownloads by remember { DownloadsRepository.deviceSettings }.collectAsStateWithLifecycle()
    val socialPreferences by remember {
        SocialFeaturePreferencesRepository.ensureLoaded()
        SocialFeaturePreferencesRepository.uiState
    }.collectAsStateWithLifecycle()
    val socialState by remember { SocialRepository.uiState }.collectAsStateWithLifecycle()
    val tmdb by remember {
        TmdbSettingsRepository.ensureLoaded()
        TmdbSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val mdbList by remember {
        MdbListSettingsRepository.ensureLoaded()
        MdbListSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val profileState by remember { ProfileRepository.state }.collectAsStateWithLifecycle()
    val randomEpisodeAvailable = rememberAdvancedRandomEpisodeAvailable()
    val episodeAlerts by remember {
        EpisodeReleaseNotificationsRepository.ensureLoaded()
        EpisodeReleaseNotificationsRepository.uiState
    }.collectAsStateWithLifecycle()
    val uiZoom by remember { ThemeSettingsRepository.desktopUiZoom }.collectAsStateWithLifecycle()
    val subtitleAutoSync by remember {
        AutoSyncPreferencesRepository.ensureLoaded()
        AutoSyncPreferencesRepository.preferredSubtitleAutoSyncOnStart
    }.collectAsStateWithLifecycle()

    val effectiveDownloadMode = downloadPolicy.effectiveMode(player.playbackMode.forDownloads())
    val platformFacts = remember(RemoteInput.isTelevision) {
        AdvancedSetupFacts(
            isAndroid = !isIos && !isDesktop,
            isIos = isIos,
            isDesktop = isDesktop,
            isTelevision = RemoteInput.isTelevision,
            navGlowSupported = !isIos && !isDesktop && floatingNavigationGlowSupported,
            liquidGlassSupported = isIos && isLiquidGlassNativeTabBarSupported(),
            downloadsEnabled = AppFeaturePolicy.downloadsEnabled,
            hasTrackingCredentials = TrackingProviderId.entries.any(::buildHasKeyFor),
            inAppTrailers = AppFeaturePolicy.trailerPlaybackMode == TrailerPlaybackMode.IN_APP,
            startupAvailable = AdvancedSetupExtensions.startupAndTray != null,
            alertsAvailable = AdvancedSetupExtensions.alerts != null,
        )
    }
    val facts = platformFacts.copy(
        playbackModeName = player.playbackMode.name,
        downloadModeName = effectiveDownloadMode.name,
        socialEnabled = socialPreferences.enabled,
        offerSocialIdentity = socialState.me == null && !socialPreferences.hasKnownIdentity,
        externalPlayer = player.externalPlayerEnabled,
        subtitleAutoSync = subtitleAutoSync,
    )
    val values = AdvancedSetupValues(
        playbackMode = player.playbackMode,
        player = player,
        posterWidthDp = posterStyle.widthDp,
        posterCornerRadiusDp = posterStyle.cornerRadiusDp,
        landscapeCards = posterStyle.catalogLandscapeModeEnabled,
        hidePosterLabels = posterStyle.hideLabelsEnabled,
        hoverPreview = posterStyle.hoverPreviewEnabled,
        hoverTrailer = posterStyle.hoverPreviewTrailerEnabled,
        hoverTrailerSound = posterStyle.hoverPreviewTrailerSoundEnabled,
        cardDepth = depthStyle.enabled,
        cardDepthEdge = depthStyle.edgeStrength,
        heroEnabled = homeSettings.heroEnabled,
        showCatalogType = homeSettings.showCatalogType,
        continueWatchingVisible = continueWatching.isVisible,
        continueWatchingStyle = continueWatching.style,
        useEpisodeThumbnails = continueWatching.useEpisodeThumbnails,
        blurNextUp = continueWatching.blurNextUp,
        detailBackground = metaSettings.backgroundMode,
        detailTabLayout = metaSettings.tabLayout,
        showOverallRatings = metaSettings.showOverallRatings,
        episodeCardStyle = metaSettings.episodeCardStyle,
        blurUnwatchedEpisodes = metaSettings.blurUnwatchedEpisodes,
        episodeRatings = metaSettings.episodeRatingsVisibility,
        randomEpisodeAvailable = randomEpisodeAvailable,
        mdbListActive = mdbList.isActive,
        streamBackground = streamSettings.backgroundMode,
        streamSizeBadges = streamSettings.showFileSizeBadges,
        streamBadgePlacement = streamSettings.badgePlacement,
        streamAddonLogo = streamSettings.showAddonLogo,
        selectedTheme = selectedTheme,
        amoled = amoledEnabled,
        navBarStyle = navBarStyle,
        navBarGlow = navBarGlow,
        liquidGlass = liquidGlass,
        desktopNavLayout = desktopNavLayout,
        downloadMode = effectiveDownloadMode,
        downloadPolicy = downloadPolicy,
        deviceDownloads = deviceDownloads,
        socialEnabled = socialPreferences.enabled,
        socialSignedIn = profileState.activeProfile?.id?.isNotBlank() == true,
        socialReady = socialState.me != null,
        shareWatchingNow = socialState.me?.shareWatchingNow ?: true,
        shareWatched = socialState.me?.shareRecentlyWatched ?: true,
        joinPolicy = socialState.me?.defaultJoinPolicy ?: WatchJoinPolicy.approval,
        tmdbEnabled = tmdb.enabled,
        tmdbLanguage = tmdb.language,
        episodeAlerts = episodeAlerts.isEnabled,
        uiZoom = uiZoom,
    )
    return AdvancedSetupLive(facts = facts, values = values)
}

/**
 * Every value a panel or preview shows, gathered once by [rememberAdvancedSetupLive] from the live
 * repositories. Bodies and previews read this and nothing else, which is what lets the render
 * harness draw any panel with fixed values.
 */
internal data class AdvancedSetupValues(
    val playbackMode: PlaybackMode = PlaybackMode.Default,
    val player: com.nuvio.app.features.player.PlayerSettingsUiState = com.nuvio.app.features.player.PlayerSettingsUiState(),
    val posterWidthDp: Int = 126,
    val posterCornerRadiusDp: Int = 12,
    val landscapeCards: Boolean = false,
    val hidePosterLabels: Boolean = false,
    val hoverPreview: Boolean = true,
    val hoverTrailer: Boolean = true,
    val hoverTrailerSound: Boolean = false,
    val cardDepth: Boolean = false,
    val cardDepthEdge: Int = 28,
    val heroEnabled: Boolean = true,
    val showCatalogType: Boolean = true,
    val continueWatchingVisible: Boolean = true,
    val continueWatchingStyle: ContinueWatchingSectionStyle = ContinueWatchingSectionStyle.Card,
    val useEpisodeThumbnails: Boolean = true,
    val blurNextUp: Boolean = false,
    val detailBackground: MetaScreenBackgroundMode = MetaScreenBackgroundMode.Default,
    val detailTabLayout: Boolean = false,
    val showOverallRatings: Boolean = true,
    val episodeCardStyle: MetaEpisodeCardStyle = MetaEpisodeCardStyle.Horizontal,
    val blurUnwatchedEpisodes: Boolean = false,
    val episodeRatings: EpisodeRatingsVisibility = EpisodeRatingsVisibility.SHOW_ALL,
    /** Random Episode (mobile only): the detail page's Shuffle action is available. */
    val randomEpisodeAvailable: Boolean = false,
    /** MDBList is configured and on, so the detail page shows its multi-source ratings row. */
    val mdbListActive: Boolean = false,
    val streamBackground: StreamBackgroundMode = StreamBackgroundMode.Normal,
    val streamSizeBadges: Boolean = true,
    val streamBadgePlacement: StreamBadgePlacement = StreamBadgePlacement.BOTTOM,
    val streamAddonLogo: Boolean = false,
    val selectedTheme: com.nuvio.app.core.ui.AppTheme = com.nuvio.app.core.ui.AppTheme.entries.first(),
    val amoled: Boolean = false,
    val navBarStyle: NavBarStyle = NavBarStyle.entries.first(),
    val navBarGlow: Boolean = true,
    val liquidGlass: Boolean = false,
    val desktopNavLayout: DesktopNavigationLayout = DesktopNavigationLayout.entries.first(),
    val downloadMode: com.nuvio.app.features.downloads.DownloadMode = com.nuvio.app.features.downloads.DownloadMode.MANUAL,
    val downloadPolicy: com.nuvio.app.features.downloads.DownloadPolicy = com.nuvio.app.features.downloads.DownloadPolicy(),
    val deviceDownloads: DownloadDeviceSettings = DownloadDeviceSettings(),
    val socialEnabled: Boolean = false,
    val socialSignedIn: Boolean = false,
    val socialReady: Boolean = false,
    val shareWatchingNow: Boolean = true,
    val shareWatched: Boolean = true,
    val joinPolicy: WatchJoinPolicy = WatchJoinPolicy.approval,
    val tmdbEnabled: Boolean = true,
    val tmdbLanguage: String = "en",
    /** Phones: new-episode alerts for this profile on this device. */
    val episodeAlerts: Boolean = false,
    /** Desktop: the interface size. */
    val uiZoom: DesktopUiZoom = DesktopUiZoom.Default,
)

/**
 * Which previews are meant to be **tried** rather than looked at, and so let touches, clicks, hovers
 * and scrolls through the frame: the Touch stage, the real navigation bars, the hover cards, the
 * detail page and metadata miniatures (tabs, rails, a page that scrolls) and the source list. Every other preview stays inert, as before.
 */
internal val AdvancedSetupPanel.previewIsInteractive: Boolean
    get() = when (this) {
        AdvancedSetupPanel.PlayerTouch,
        AdvancedSetupPanel.NavigationStyle,
        AdvancedSetupPanel.PosterHover,
        AdvancedSetupPanel.DetailLayout,
        AdvancedSetupPanel.DetailEpisodes,
        AdvancedSetupPanel.SourceListLook,
        AdvancedSetupPanel.EnhancedMetadata,
        -> true
        else -> false
    }

/** How tall a panel's preview band is on a phone (capped against the window by the caller). */
internal fun AdvancedSetupPanel.previewHeight(desktop: Boolean): Dp = when (this) {
    AdvancedSetupPanel.Languages, AdvancedSetupPanel.OwnLanguageTitles, AdvancedSetupPanel.OtherLanguageTitles -> 250.dp
    AdvancedSetupPanel.PlaybackModeChoice,
    AdvancedSetupPanel.PlaybackSourcePreferences,
    AdvancedSetupPanel.PlaybackSourceFormat,
    AdvancedSetupPanel.DownloadModeChoice,
    AdvancedSetupPanel.DownloadPreferences,
    AdvancedSetupPanel.DownloadDevice,
    -> SetupSpecimen.Diagram.preferredHeight
    AdvancedSetupPanel.PlayerControls -> 300.dp
    AdvancedSetupPanel.PlayerTouch -> 250.dp
    AdvancedSetupPanel.SkipSegments -> 150.dp
    AdvancedSetupPanel.NextEpisode -> 230.dp
    AdvancedSetupPanel.SubtitleSync, AdvancedSetupPanel.SubtitleLook, AdvancedSetupPanel.SubtitlePlacement -> 210.dp
    AdvancedSetupPanel.NavigationStyle -> if (isDesktop) 300.dp else 250.dp
    AdvancedSetupPanel.ThemePalette -> SetupSpecimen.Theme.preferredHeight
    AdvancedSetupPanel.PosterShape, AdvancedSetupPanel.PosterEffects, AdvancedSetupPanel.PosterHover -> 300.dp
    AdvancedSetupPanel.HomeHero, AdvancedSetupPanel.HomeContinueWatching -> 360.dp
    AdvancedSetupPanel.DetailLayout -> 400.dp
    AdvancedSetupPanel.DetailEpisodes -> 360.dp
    AdvancedSetupPanel.SourceListLook -> 300.dp
    AdvancedSetupPanel.SocialSharing, AdvancedSetupPanel.SocialIdentity -> 200.dp
    AdvancedSetupPanel.EnhancedMetadata -> 360.dp
    AdvancedSetupPanel.TrackingServices -> 160.dp
    AdvancedSetupPanel.Notifications -> 200.dp
    AdvancedSetupPanel.StartupTray -> 200.dp
}.let { if (desktop) it * DesktopSpecimenScale else it }

/** The renderer this device's player will draw subtitles with (`SubtitleRenderGeometry.kt`). */
internal fun subtitleRendererFor(player: com.nuvio.app.features.player.PlayerSettingsUiState): SubtitleRenderer = when {
    isIos || isDesktop -> SubtitleRenderer.Mpv
    player.androidPlaybackEngine == AndroidPlaybackEngine.Libmpv -> SubtitleRenderer.AndroidMpv
    else -> SubtitleRenderer.ExoPlayer
}

/**
 * The preview for [panel]. Wizard specimens are drawn through `SetupSpecimenBand` so the two flows
 * show exactly the same drawing for the same setting; the rest are `AdvancedSetupPreviews.kt`,
 * `AdvancedSetupPlayerPreviews.kt` and `AdvancedSetupScreenPreviews.kt`.
 */
@Composable
internal fun AdvancedPanelPreview(
    panel: AdvancedSetupPanel,
    facts: AdvancedSetupFacts,
    values: AdvancedSetupValues,
    desktop: Boolean,
) {
    val scale = if (desktop) DesktopSpecimenScale else 1f
    val p = values.player
    @Composable
    fun band(specimen: SetupSpecimen, step: SetupStep) {
        AdvancedSpecimenBand(panel = panel, specimen = specimen, step = step, values = values, desktop = desktop, scale = scale)
    }
    when (panel) {
        AdvancedSetupPanel.Languages, AdvancedSetupPanel.OwnLanguageTitles, AdvancedSetupPanel.OtherLanguageTitles ->
            AdvancedLanguagePreview(panel = panel, desktop = desktop)
        AdvancedSetupPanel.PlaybackModeChoice,
        AdvancedSetupPanel.PlaybackSourcePreferences,
        AdvancedSetupPanel.PlaybackSourceFormat,
        -> band(SetupSpecimen.Diagram, SetupStep.PlaybackMode)
        AdvancedSetupPanel.DownloadModeChoice,
        AdvancedSetupPanel.DownloadPreferences,
        AdvancedSetupPanel.DownloadDevice,
        -> band(SetupSpecimen.Diagram, SetupStep.DownloadMode)
        AdvancedSetupPanel.PlayerControls -> SpecimenPlayerChrome(
            legacyLayout = p.useLegacyPlayerLayout,
            showLayoutChoice = facts.isMobile,
            pauseOverlay = p.pauseOverlayEnabled,
            loadingOverlay = p.showLoadingOverlay,
            contentWarnings = p.showParentalGuide,
            desktop = desktop || facts.isDesktop,
        )
        AdvancedSetupPanel.PlayerTouch -> SpecimenPlayerTouch(
            legacyLayout = p.useLegacyPlayerLayout,
            showLayoutChoice = facts.isMobile,
            gestures = p.touchGesturesEnabled,
            holdToSpeed = p.holdToSpeedEnabled,
            holdSpeed = p.holdToSpeedValue,
            interactive = true,
        )
        AdvancedSetupPanel.SkipSegments,
        AdvancedSetupPanel.NextEpisode,
        -> SpecimenSkipTimeline(
            skipIntro = p.skipIntroEnabled,
            autoSkip = p.autoSkipSegmentTypes,
            showNextEpisode = panel == AdvancedSetupPanel.NextEpisode,
            autoPlayNext = p.streamAutoPlayNextEpisodeEnabled,
            thresholdMode = p.nextEpisodeThresholdMode,
            thresholdPercent = p.nextEpisodeThresholdPercent,
            thresholdMinutes = p.nextEpisodeThresholdMinutesBeforeEnd,
            scale = scale,
        )
        AdvancedSetupPanel.SubtitleSync,
        AdvancedSetupPanel.SubtitleLook,
        AdvancedSetupPanel.SubtitlePlacement,
        -> SpecimenSubtitles(style = p.subtitleStyle, renderer = subtitleRendererFor(p), desktop = desktop || facts.isDesktop)
        AdvancedSetupPanel.NavigationStyle -> when {
            facts.isDesktop -> SpecimenDesktopNavigation(
                layout = values.desktopNavLayout,
                style = values.navBarStyle,
                heroEnabled = values.heroEnabled,
                socialEnabled = values.socialEnabled,
                glowEnabled = values.navBarGlow,
            )
            facts.isIos -> SpecimenIosTabBar(liquidGlass = values.liquidGlass, scale = scale)
            else -> SpecimenAndroidNavigation(style = values.navBarStyle, glowEnabled = values.navBarGlow)
        }
        AdvancedSetupPanel.ThemePalette -> band(SetupSpecimen.Theme, SetupStep.Theme)
        AdvancedSetupPanel.PosterShape,
        AdvancedSetupPanel.PosterEffects,
        AdvancedSetupPanel.PosterHover,
        -> SpecimenPosterRail(
            landscape = values.landscapeCards,
            hideLabels = values.hidePosterLabels,
            basePosterWidthDp = desktopCatalogShelfPosterBaseWidthDp(values.posterWidthDp),
            showHoverCard = panel == AdvancedSetupPanel.PosterHover,
            hoverEnabled = values.hoverPreview,
            // The stored switch can be on where no trailer can play; the hint must not promise one.
            hoverTrailer = values.hoverTrailer && facts.inAppTrailers,
            hoverSound = values.hoverTrailerSound,
        )
        AdvancedSetupPanel.HomeHero,
        AdvancedSetupPanel.HomeContinueWatching,
        -> SpecimenHomeScreen(
            heroEnabled = values.heroEnabled,
            showCatalogType = values.showCatalogType,
            continueWatchingVisible = values.continueWatchingVisible,
            continueWatchingStyle = values.continueWatchingStyle,
            useEpisodeThumbnails = values.useEpisodeThumbnails,
            blurNextUp = values.blurNextUp,
            focusContinueWatching = panel == AdvancedSetupPanel.HomeContinueWatching,
            desktop = desktop || facts.isDesktop,
        )
        AdvancedSetupPanel.DetailLayout,
        AdvancedSetupPanel.DetailEpisodes,
        -> SpecimenDetailPage(
            focus = if (panel == AdvancedSetupPanel.DetailLayout) DetailPreviewFocus.Layout else DetailPreviewFocus.Episodes,
            mode = values.detailBackground,
            tabLayout = values.detailTabLayout,
            showOverallRatings = values.showOverallRatings,
            mdbListActive = values.mdbListActive,
            episodeCardStyle = values.episodeCardStyle,
            blurUnwatched = values.blurUnwatchedEpisodes,
            episodeRatings = values.episodeRatings,
            randomEpisodeAvailable = !facts.isDesktop && values.randomEpisodeAvailable,
            cornerRadiusDp = values.posterCornerRadiusDp,
            desktop = desktop || facts.isDesktop,
        )
        AdvancedSetupPanel.SourceListLook -> SpecimenSourceList(
            backgroundMode = values.streamBackground,
            showSizeBadges = values.streamSizeBadges,
            badgePlacement = values.streamBadgePlacement,
            showAddonLogo = values.streamAddonLogo,
            scale = scale,
        )
        AdvancedSetupPanel.SocialSharing,
        AdvancedSetupPanel.SocialIdentity,
        -> SpecimenFriendActivity(
            socialEnabled = values.socialEnabled,
            shareWatchingNow = values.shareWatchingNow,
            shareWatched = values.shareWatched,
            scale = scale,
        )
        AdvancedSetupPanel.EnhancedMetadata -> SpecimenMetadata(enriched = values.tmdbEnabled, desktop = desktop || facts.isDesktop)
        AdvancedSetupPanel.TrackingServices -> SpecimenTracking(scale = scale)
        // The platform's own picture of an alert; Friend activity where it has none (alerts only).
        AdvancedSetupPanel.Notifications -> {
            val alerts = AdvancedSetupExtensions.alerts
            if (alerts != null) {
                alerts.preview(desktop)
            } else {
                SpecimenFriendActivity(socialEnabled = true, shareWatchingNow = true, shareWatched = true, scale = scale)
            }
        }
        AdvancedSetupPanel.StartupTray -> AdvancedSetupExtensions.startupAndTray?.preview?.invoke(desktop)
    }
}

/**
 * A wizard specimen in an Advanced Setup preview.
 *
 * On a phone it is the band at the panel's height. On a desktop pane it is drawn exactly as
 * `SetupWizardDesktopLayout` draws it: at the specimen's own desktop budget (`desktopHeight`), capped
 * to the pane, between a `background` filler above and a `surface` filler below that continue the
 * band's own gradient - so the mocks are neither cropped nor stretched, and the pane reads as one
 * surface with no step at either edge.
 */
@Composable
private fun AdvancedSpecimenBand(
    panel: AdvancedSetupPanel,
    specimen: SetupSpecimen,
    step: SetupStep,
    values: AdvancedSetupValues,
    desktop: Boolean,
    scale: Float,
) {
    val tokens = MaterialTheme.nuvio
    @Composable
    fun drawBand(height: Dp) {
        SetupSpecimenBand(
            specimen = specimen,
            step = step,
            playbackMode = values.playbackMode,
            height = height,
            contentPaddingTop = 0.dp,
            posterWidthDp = values.posterWidthDp,
            posterCornerRadiusDp = values.posterCornerRadiusDp,
            landscapeCards = values.landscapeCards,
            showCardTitles = !values.hidePosterLabels,
            heroEnabled = values.heroEnabled,
            continueWatchingStyle = values.continueWatchingStyle,
            useEpisodeThumbnails = values.useEpisodeThumbnails,
            blurNextUp = values.blurNextUp,
            backgroundMode = values.detailBackground,
            episodeCardStyle = values.episodeCardStyle,
            blurUnwatchedEpisodes = values.blurUnwatchedEpisodes,
            tabLayout = values.detailTabLayout,
            nextUpLabel = stringResource(Res.string.setup_specimen_next_up),
            modifier = Modifier.fillMaxWidth(),
            scale = if (specimen == SetupSpecimen.Diagram) {
                if (desktop) DesktopSpecimenScale * 1.8f else 1f
            } else {
                scale
            },
            wide = desktop,
            downloadModeName = values.downloadMode.name,
        )
    }
    if (!desktop) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            drawBand(panel.previewHeight(desktop = false).coerceAtMost(maxHeight))
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = specimen.desktopHeight.coerceAtMost(maxHeight)
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth().background(tokens.colors.background))
            drawBand(height)
            Box(Modifier.weight(1f).fillMaxWidth().background(tokens.colors.surface))
        }
    }
}

// --- panel bodies ------------------------------------------------------------------------

/**
 * The controls of [panel], from `advancedSetupControls` - never a second decision about which rows a
 * platform gets. Every control writes the repository its Settings row writes, with that row's words.
 */
@Composable
internal fun AdvancedPanelBody(
    panel: AdvancedSetupPanel,
    facts: AdvancedSetupFacts,
    values: AdvancedSetupValues,
    onSocialEnabledChange: (Boolean) -> Unit,
    onSocialSharingChange: (Boolean, Boolean) -> Unit = { _, _ -> },
    onJoinPolicyChange: (WatchJoinPolicy) -> Unit = {},
    onOpenSettings: (SettingsPage) -> Unit = ZSettingsNavigation::open,
    /** Draw only these controls instead of the panel's own list (Device Setup's borrowed steps). */
    controlsOverride: List<AdvancedSetupControl>? = null,
) {
    val controls = controlsOverride ?: advancedSetupControls(panel, facts)
    val languageSection = when {
        AdvancedSetupControl.MyLanguage in controls -> LanguageSettingsSection.Languages
        AdvancedSetupControl.OwnTitleSubtitles in controls -> LanguageSettingsSection.OwnTitles
        AdvancedSetupControl.OtherTitleAudio in controls -> LanguageSettingsSection.OtherTitles
        else -> null
    }
    if (languageSection != null) {
        val languagePanel = when (languageSection) {
            LanguageSettingsSection.Languages -> AdvancedSetupPanel.Languages
            LanguageSettingsSection.OwnTitles -> AdvancedSetupPanel.OwnLanguageTitles
            LanguageSettingsSection.OtherTitles -> AdvancedSetupPanel.OtherLanguageTitles
        }
        AdvancedLanguageBody(panel = languagePanel, isTablet = facts.isDesktop)
        return
    }
    when (panel) {
        // Whole-panel bodies shared with the wizard, so the two can never ask differently.
        AdvancedSetupPanel.PlaybackModeChoice -> {
            PlaybackMode.entries.forEach { mode ->
                PlaybackModeCard(
                    mode = mode,
                    isSelected = mode == values.playbackMode,
                    onClick = { PlayerSettingsRepository.setPlaybackMode(mode) },
                    enabled = mode.isSelectable,
                )
            }
            SetupFootnote(stringResource(Res.string.playback_mode_escape_hatch))
            return
        }
        AdvancedSetupPanel.PlaybackSourcePreferences -> {
            SetupPlaybackSetupBody(
                variant = playbackSetupVariant(values.playbackMode.name),
                languageStrictness = values.player.playbackLanguageStrictness,
                dynamicRangePolicy = values.player.playbackDynamicRangePolicy,
                qualityCeilingMbps = values.player.playbackQualityCeilingMbps,
                meteredCapHeight = values.player.playbackMeteredCapHeight.takeIf { AdvancedSetupControl.MeteredCap in controls },
            )
            return
        }
        AdvancedSetupPanel.DownloadModeChoice -> {
            DownloadModeOrder.forEach { mode ->
                DownloadModeCard(
                    mode = mode,
                    isSelected = mode == values.downloadMode,
                    onClick = { DownloadPolicyRepository.setMode(mode) },
                )
            }
            return
        }
        AdvancedSetupPanel.DownloadPreferences -> {
            SetupDownloadSetupBody(
                variant = when (values.downloadMode.name) {
                    "AUTOMATIC" -> DownloadSetupVariant.Automatic
                    "ASSISTED" -> DownloadSetupVariant.Assisted
                    else -> DownloadSetupVariant.None
                },
                policy = values.downloadPolicy,
                mobileDataRule = values.deviceDownloads.mobileData,
                askMobileData = false,
                showNotificationNote = false,
            )
            return
        }
        AdvancedSetupPanel.ThemePalette -> {
            SetupThemeGrid(selected = values.selectedTheme, onSelected = ThemeSettingsRepository::setTheme)
            SetupToggleRow(
                title = stringResource(Res.string.setup_theme_amoled),
                description = stringResource(Res.string.setup_theme_amoled_description),
                checked = values.amoled,
                onCheckedChange = ThemeSettingsRepository::setAmoled,
            )
            return
        }
        AdvancedSetupPanel.SocialIdentity -> {
            AdvancedSocialIdentity(signedIn = values.socialSignedIn)
            return
        }
        AdvancedSetupPanel.DownloadDevice -> {
            // The one panel that needs the download store itself; loading it starts the engine,
            // which is why only this panel does.
            LaunchedEffect(Unit) { DownloadsRepository.ensureLoaded() }
        }
        else -> Unit
    }
    controls.forEach { control ->
        AdvancedControl(
            control = control,
            facts = facts,
            values = values,
            onSocialEnabledChange = onSocialEnabledChange,
            onSocialSharingChange = onSocialSharingChange,
            onJoinPolicyChange = onJoinPolicyChange,
            onOpenSettings = onOpenSettings,
        )
    }
    if (controlsOverride == null) panelFootnote(panel)?.let { SetupFootnote(stringResource(it)) }
}

private fun panelFootnote(panel: AdvancedSetupPanel): StringResource? = when (panel) {
    AdvancedSetupPanel.PlayerControls -> Res.string.advanced_setup_player_more
    AdvancedSetupPanel.SubtitlePlacement -> Res.string.advanced_setup_subtitles_more
    AdvancedSetupPanel.PosterShape -> Res.string.advanced_setup_posters_more
    AdvancedSetupPanel.DetailEpisodes -> Res.string.advanced_setup_detail_more
    else -> null
}

@Composable
private fun AdvancedControl(
    control: AdvancedSetupControl,
    facts: AdvancedSetupFacts,
    values: AdvancedSetupValues,
    onSocialEnabledChange: (Boolean) -> Unit,
    onSocialSharingChange: (Boolean, Boolean) -> Unit,
    onJoinPolicyChange: (WatchJoinPolicy) -> Unit,
    onOpenSettings: (SettingsPage) -> Unit,
) {
    val p = values.player
    when (control) {
        AdvancedSetupControl.MyLanguage,
        AdvancedSetupControl.FallbackLanguage,
        AdvancedSetupControl.SubtitleLanguage,
        AdvancedSetupControl.OwnTitleSubtitles,
        AdvancedSetupControl.OtherTitleAudio,
        AdvancedSetupControl.OtherTitleSubtitles,
        -> Unit // Drawn by AdvancedLanguageBody above.
        AdvancedSetupControl.PlaybackModeCards,
        AdvancedSetupControl.QualityLimit,
        AdvancedSetupControl.LanguageMatching,
        AdvancedSetupControl.DynamicRange,
        AdvancedSetupControl.MeteredCap,
        AdvancedSetupControl.DownloadModeCards,
        AdvancedSetupControl.DownloadResolution,
        AdvancedSetupControl.DownloadSize,
        AdvancedSetupControl.DownloadFallback,
        AdvancedSetupControl.ThemePalette,
        AdvancedSetupControl.AmoledBlack,
        AdvancedSetupControl.SocialHandle,
        -> Unit // Drawn by the whole-panel bodies above.

        AdvancedSetupControl.CodecPreference -> SetupQuestion(
            title = stringResource(Res.string.settings_playback_codec_preference),
            detail = stringResource(Res.string.settings_playback_codec_preference_description),
        ) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.settings_playback_audio_preference_any), CodecPreference.ANY),
                    NuvioSegment("HEVC", CodecPreference.HEVC),
                    NuvioSegment("AV1", CodecPreference.AV1),
                    NuvioSegment("H.264", CodecPreference.AVC),
                ),
                selected = p.playbackCodecPreference,
                onSelected = PlayerSettingsRepository::setPlaybackCodecPreference,
                compact = true,
            )
        }
        AdvancedSetupControl.AudioPreference -> SetupQuestion(
            title = stringResource(Res.string.settings_playback_audio_preference),
            detail = stringResource(Res.string.settings_playback_audio_preference_description),
        ) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.settings_playback_audio_preference_any), AudioPreference.ANY),
                    NuvioSegment(stringResource(Res.string.advanced_setup_audio_surround), AudioPreference.PREFER_SURROUND),
                    NuvioSegment(stringResource(Res.string.advanced_setup_audio_lossless), AudioPreference.PREFER_LOSSLESS),
                    NuvioSegment(stringResource(Res.string.advanced_setup_audio_immersive), AudioPreference.PREFER_IMMERSIVE),
                ),
                selected = p.playbackAudioPreference.takeIf { it != AudioPreference.REQUIRE_LOSSLESS },
                onSelected = PlayerSettingsRepository::setPlaybackAudioPreference,
                compact = true,
            )
        }
        AdvancedSetupControl.PreferEmbeddedSubtitles -> SetupToggleRow(
            title = stringResource(Res.string.settings_playback_prefer_embedded_subtitles),
            description = stringResource(Res.string.advanced_setup_prefer_embedded_short),
            checked = p.playbackPreferEmbeddedSubtitles,
            onCheckedChange = PlayerSettingsRepository::setPlaybackPreferEmbeddedSubtitles,
        )

        AdvancedSetupControl.LegacyPlayerLayout -> SetupQuestion(title = stringResource(Res.string.advanced_setup_layout_title)) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.advanced_setup_layout_current), false),
                    NuvioSegment(stringResource(Res.string.advanced_setup_layout_legacy), true),
                ),
                selected = p.useLegacyPlayerLayout,
                onSelected = PlayerSettingsRepository::setUseLegacyPlayerLayout,
            )
        }
        AdvancedSetupControl.PauseOverlay -> SetupToggleRow(
            title = stringResource(Res.string.settings_playback_pause_overlay),
            description = stringResource(Res.string.settings_playback_pause_overlay_description),
            checked = p.pauseOverlayEnabled,
            onCheckedChange = PlayerSettingsRepository::setPauseOverlayEnabled,
        )
        AdvancedSetupControl.LoadingOverlay -> SetupToggleRow(
            title = stringResource(Res.string.settings_playback_show_loading_overlay),
            description = stringResource(Res.string.settings_playback_show_loading_overlay_description),
            checked = p.showLoadingOverlay,
            onCheckedChange = PlayerSettingsRepository::setShowLoadingOverlay,
        )
        AdvancedSetupControl.ContentWarnings -> SetupToggleRow(
            title = stringResource(Res.string.settings_playback_parental_guide),
            description = stringResource(Res.string.settings_playback_parental_guide_description),
            checked = p.showParentalGuide,
            onCheckedChange = PlayerSettingsRepository::setShowParentalGuide,
        )
        AdvancedSetupControl.TouchGestures -> SetupToggleRow(
            title = stringResource(Res.string.settings_playback_touch_gestures),
            description = stringResource(Res.string.settings_playback_touch_gestures_description),
            checked = p.touchGesturesEnabled,
            onCheckedChange = PlayerSettingsRepository::setTouchGesturesEnabled,
        )
        AdvancedSetupControl.HoldToSpeed -> SetupToggleRow(
            title = stringResource(Res.string.settings_playback_hold_to_speed),
            description = stringResource(Res.string.settings_playback_hold_to_speed_description),
            checked = p.holdToSpeedEnabled,
            onCheckedChange = PlayerSettingsRepository::setHoldToSpeedEnabled,
        )
        AdvancedSetupControl.HoldSpeed -> if (p.holdToSpeedEnabled) {
            SetupQuestion(title = stringResource(Res.string.settings_playback_hold_speed)) {
                val options = listOf(1.5f, 2f, 2.5f, 3f)
                NuvioSegmentedChoice(
                    segments = options.map { NuvioSegment("${formatSpeed(it)}×", it) },
                    selected = options.minByOrNull { abs(it - p.holdToSpeedValue) },
                    onSelected = PlayerSettingsRepository::setHoldToSpeedValue,
                )
            }
        }

        AdvancedSetupControl.SkipIntro -> SetupToggleRow(
            title = stringResource(Res.string.settings_playback_skip_intro_outro_recap),
            description = stringResource(Res.string.advanced_setup_skip_intro_short),
            checked = p.skipIntroEnabled,
            onCheckedChange = PlayerSettingsRepository::setSkipIntroEnabled,
        )
        AdvancedSetupControl.AutoSkipSegments -> SetupQuestion(
            title = stringResource(Res.string.settings_playback_auto_skip_segments),
            detail = stringResource(Res.string.advanced_setup_auto_skip_detail),
        ) {
            AdvancedChipGroup(
                options = listOf(
                    AutoSkipSegmentType.RECAP to Res.string.settings_playback_auto_skip_recap,
                    AutoSkipSegmentType.INTRO to Res.string.settings_playback_auto_skip_intro,
                    AutoSkipSegmentType.OUTRO to Res.string.settings_playback_auto_skip_outro,
                    AutoSkipSegmentType.MOVIE_CREDITS to Res.string.settings_playback_auto_skip_movie_credits,
                ).map { (type, label) -> stringResource(label) to type },
                isSelected = { it in p.autoSkipSegmentTypes },
                onToggle = { type -> PlayerSettingsRepository.setAutoSkipSegmentTypeEnabled(type, type !in p.autoSkipSegmentTypes) },
            )
        }
        AdvancedSetupControl.AutoPlayNextEpisode -> SetupToggleRow(
            title = stringResource(Res.string.settings_playback_auto_play_next_episode),
            description = stringResource(Res.string.settings_playback_auto_play_next_episode_description),
            checked = p.streamAutoPlayNextEpisodeEnabled,
            onCheckedChange = PlayerSettingsRepository::setStreamAutoPlayNextEpisodeEnabled,
        )
        AdvancedSetupControl.NextEpisodeThreshold -> SetupQuestion(
            title = stringResource(Res.string.advanced_setup_threshold_title),
            detail = stringResource(Res.string.settings_playback_threshold_percentage_description),
        ) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.settings_playback_threshold_mode_percentage), NextEpisodeThresholdMode.PERCENTAGE),
                    NuvioSegment(stringResource(Res.string.settings_playback_threshold_mode_minutes_before_end), NextEpisodeThresholdMode.MINUTES_BEFORE_END),
                ),
                selected = p.nextEpisodeThresholdMode,
                onSelected = PlayerSettingsRepository::setNextEpisodeThresholdMode,
            )
            if (p.nextEpisodeThresholdMode == NextEpisodeThresholdMode.PERCENTAGE) {
                val options = listOf(90f, 95f, 98f, 99f)
                NuvioSegmentedChoice(
                    segments = options.map { NuvioSegment("${it.toInt()}%", it) },
                    selected = options.minByOrNull { abs(it - p.nextEpisodeThresholdPercent) },
                    onSelected = PlayerSettingsRepository::setNextEpisodeThresholdPercent,
                    compact = true,
                )
            } else {
                val options = listOf(1f, 2f, 3f, 5f)
                NuvioSegmentedChoice(
                    segments = options.map { NuvioSegment(stringResource(Res.string.advanced_setup_minutes, it.toInt()), it) },
                    selected = options.minByOrNull { abs(it - p.nextEpisodeThresholdMinutesBeforeEnd) },
                    onSelected = PlayerSettingsRepository::setNextEpisodeThresholdMinutesBeforeEnd,
                    compact = true,
                )
            }
        }

        AdvancedSetupControl.SubtitleAutoSync -> {
            val on by AutoSyncPreferencesRepository.preferredSubtitleAutoSyncOnStart.collectAsStateWithLifecycle()
            SetupToggleRow(
                title = stringResource(Res.string.settings_playback_subtitle_auto_sync),
                description = stringResource(Res.string.settings_playback_subtitle_auto_sync_description),
                checked = on,
                onCheckedChange = AutoSyncPreferencesRepository::setPreferredSubtitleAutoSyncOnStart,
            )
        }
        AdvancedSetupControl.SubtitleAudioSync -> {
            val on by remember { ensureAudioSyncInitialized(); AudioSyncSettings.fallbackEnabled }.collectAsStateWithLifecycle()
            SetupToggleRow(
                title = stringResource(Res.string.audio_sync_setting_title),
                description = stringResource(Res.string.audio_sync_setting_description),
                checked = on,
                onCheckedChange = AudioSyncSettings::setFallbackEnabled,
            )
        }
        AdvancedSetupControl.SubtitleSyncWait -> SetupQuestion(
            title = stringResource(Res.string.zsubsync_wait_title),
            detail = stringResource(Res.string.zsubsync_wait_description),
        ) { SubtitleSyncWaitChoice() }
        AdvancedSetupControl.SubtitleSize -> SetupQuestion(title = stringResource(Res.string.settings_playback_subtitle_size)) {
            val sizes = listOf(14, 18, 24, 30)
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.advanced_setup_size_small), 14),
                    NuvioSegment(stringResource(Res.string.advanced_setup_size_medium), 18),
                    NuvioSegment(stringResource(Res.string.advanced_setup_size_large), 24),
                    NuvioSegment(stringResource(Res.string.advanced_setup_size_huge), 30),
                ),
                selected = sizes.minByOrNull { abs(it - p.subtitleStyle.fontSizeSp) },
                onSelected = { PlayerSettingsRepository.setSubtitleStyle(p.subtitleStyle.copy(fontSizeSp = it)) },
            )
        }
        AdvancedSetupControl.SubtitleTextColor -> SetupQuestion(title = stringResource(Res.string.settings_playback_subtitle_text_color)) {
            AdvancedSwatches(
                colors = SubtitleColorSwatches,
                selected = p.subtitleStyle.textColor,
                onSelected = { PlayerSettingsRepository.setSubtitleStyle(p.subtitleStyle.copy(textColor = it)) },
            )
        }
        AdvancedSetupControl.SubtitleBackground -> SetupQuestion(title = stringResource(Res.string.settings_playback_subtitle_background_color)) {
            AdvancedSwatches(
                colors = SubtitleBackgroundColorSwatches,
                selected = p.subtitleStyle.backgroundColor,
                onSelected = { PlayerSettingsRepository.setSubtitleStyle(p.subtitleStyle.copy(backgroundColor = it)) },
            )
        }
        AdvancedSetupControl.SubtitleOutline -> SetupToggleRow(
            title = stringResource(Res.string.settings_playback_subtitle_outline),
            description = stringResource(Res.string.settings_playback_subtitle_outline_description),
            checked = p.subtitleStyle.outlineEnabled,
            onCheckedChange = { PlayerSettingsRepository.setSubtitleStyle(p.subtitleStyle.copy(outlineEnabled = it)) },
        )
        AdvancedSetupControl.SubtitleBold -> SetupToggleRow(
            title = stringResource(Res.string.settings_playback_subtitle_bold),
            description = stringResource(Res.string.settings_playback_subtitle_bold_description),
            checked = p.subtitleStyle.bold,
            onCheckedChange = { PlayerSettingsRepository.setSubtitleStyle(p.subtitleStyle.copy(bold = it)) },
        )
        AdvancedSetupControl.SubtitleOffset -> SetupQuestion(
            title = stringResource(Res.string.settings_playback_subtitle_vertical_offset),
            detail = stringResource(Res.string.advanced_setup_offset_detail),
        ) {
            val offsets = listOf(0, 20, 50, 100)
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.advanced_setup_offset_bottom), 0),
                    NuvioSegment(stringResource(Res.string.advanced_setup_offset_default), 20),
                    NuvioSegment(stringResource(Res.string.advanced_setup_offset_raised), 50),
                    NuvioSegment(stringResource(Res.string.advanced_setup_offset_high), 100),
                ),
                selected = offsets.minByOrNull { abs(it - p.subtitleStyle.bottomOffset) },
                onSelected = { PlayerSettingsRepository.setSubtitleStyle(p.subtitleStyle.copy(bottomOffset = it)) },
            )
        }

        AdvancedSetupControl.DownloadMobileData -> SetupQuestion(title = stringResource(Res.string.download_pref_mobile_data)) {
            NuvioSegmentedChoice(
                segments = DownloadMobileDataRule.entries.map { NuvioSegment(downloadMobileDataLabel(it), it) },
                selected = values.deviceDownloads.mobileData,
                onSelected = { value -> DownloadsRepository.updateDeviceSettings { it.copy(mobileData = value) } },
            )
        }
        AdvancedSetupControl.DownloadsAtOnce -> SetupQuestion(
            title = stringResource(Res.string.download_pref_concurrency),
            detail = stringResource(Res.string.advanced_setup_concurrency_detail),
        ) {
            NuvioSegmentedChoice(
                segments = (DownloadDeviceSettings.MIN_CONCURRENT..DownloadDeviceSettings.MAX_CONCURRENT).map { NuvioSegment(it.toString(), it) },
                selected = values.deviceDownloads.effectiveMaxConcurrent,
                onSelected = { value -> DownloadsRepository.updateDeviceSettings { it.copy(maxConcurrent = value) } },
            )
        }

        AdvancedSetupControl.NavBarStyle -> SetupQuestion(
            title = stringResource(
                when {
                    facts.isDesktop && values.desktopNavLayout == DesktopNavigationLayout.Sidebar -> Res.string.settings_appearance_sidebar_style
                    facts.isDesktop -> Res.string.settings_appearance_top_bar_style
                    else -> Res.string.settings_appearance_nav_bar_style
                },
            ),
        ) {
            val styles = when {
                facts.isDesktop -> listOf(NavBarStyle.ADAPTIVE, NavBarStyle.EXPANDED, NavBarStyle.COMPACT)
                facts.isIos -> NavBarStyle.entries.filter { it != NavBarStyle.CLASSIC }
                else -> NavBarStyle.entries
            }
            NuvioSegmentedChoice(
                segments = styles.map { NuvioSegment(stringResource(it.labelRes), it) },
                selected = values.navBarStyle,
                onSelected = ThemeSettingsRepository::setNavBarStyle,
                compact = styles.size > 3,
            )
        }
        AdvancedSetupControl.NavBarGlow -> if (values.navBarStyle != NavBarStyle.CLASSIC) {
            SetupToggleRow(
                title = stringResource(Res.string.settings_nav_bar_glow),
                description = stringResource(Res.string.advanced_setup_glow_detail),
                checked = values.navBarGlow,
                onCheckedChange = ThemeSettingsRepository::setNavBarGlowEnabled,
            )
        }
        AdvancedSetupControl.DesktopNavigationLayout -> SetupQuestion(
            title = stringResource(Res.string.settings_appearance_desktop_navigation),
            detail = stringResource(Res.string.advanced_setup_desktop_nav_detail),
        ) {
            NuvioSegmentedChoice(
                segments = listOf(DesktopNavigationLayout.Sidebar, DesktopNavigationLayout.TopBar)
                    .filter { it in DesktopNavigationLayout.entries }
                    .map { NuvioSegment(stringResource(it.labelRes), it) },
                selected = values.desktopNavLayout,
                onSelected = ThemeSettingsRepository::setDesktopNavigationLayout,
            )
        }
        AdvancedSetupControl.LiquidGlassTabBar -> SetupToggleRow(
            title = stringResource(Res.string.settings_appearance_liquid_glass),
            description = stringResource(Res.string.advanced_setup_liquid_glass_detail),
            checked = values.liquidGlass,
            onCheckedChange = ThemeSettingsRepository::setLiquidGlassNativeTabBar,
        )

        AdvancedSetupControl.LandscapePosters -> SetupQuestion(title = stringResource(Res.string.setup_cards_shape)) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.setup_cards_shape_poster), false),
                    NuvioSegment(stringResource(Res.string.setup_cards_shape_landscape), true),
                ),
                selected = values.landscapeCards,
                onSelected = PosterCardStyleRepository::setCatalogLandscapeModeEnabled,
            )
        }
        AdvancedSetupControl.PosterWidth -> SetupQuestion(title = stringResource(Res.string.setup_cards_size)) {
            val widths = listOf(112, 126, 140)
            NuvioSegmentedChoice(
                segments = widths.map { NuvioSegment(posterWidthLabel(it), it) },
                selected = widths.minByOrNull { abs(it - values.posterWidthDp) },
                onSelected = PosterCardStyleRepository::setWidthDp,
            )
        }
        AdvancedSetupControl.PosterCorners -> SetupQuestion(title = stringResource(Res.string.settings_poster_card_radius)) {
            val radii = listOf(0, 4, 8, 12, 16)
            NuvioSegmentedChoice(
                segments = radii.map { NuvioSegment(posterRadiusLabel(it), it) },
                selected = radii.minByOrNull { abs(it - values.posterCornerRadiusDp) },
                onSelected = PosterCardStyleRepository::setCornerRadiusDp,
                compact = true,
            )
        }
        AdvancedSetupControl.HidePosterLabels -> SetupToggleRow(
            title = stringResource(Res.string.settings_poster_hide_labels),
            description = stringResource(Res.string.advanced_setup_hide_labels_detail),
            checked = values.hidePosterLabels,
            onCheckedChange = PosterCardStyleRepository::setHideLabelsEnabled,
        )
        AdvancedSetupControl.CardDepth -> SetupToggleRow(
            title = stringResource(Res.string.settings_card_depth_enabled),
            description = stringResource(Res.string.settings_card_depth_description),
            checked = values.cardDepth,
            onCheckedChange = CardDepthStyleRepository::setEnabled,
        )
        AdvancedSetupControl.CardDepthPreset -> if (values.cardDepth) {
            SetupQuestion(title = stringResource(Res.string.settings_card_depth_edge)) {
                val edges = listOf(28, 42, 56)
                NuvioSegmentedChoice(
                    segments = listOf(
                        NuvioSegment(stringResource(Res.string.settings_card_depth_edge_subtle), 28),
                        NuvioSegment(stringResource(Res.string.settings_card_depth_edge_balanced), 42),
                        NuvioSegment(stringResource(Res.string.settings_card_depth_edge_bold), 56),
                    ),
                    selected = edges.minByOrNull { abs(it - values.cardDepthEdge) },
                    onSelected = CardDepthStyleRepository::setEdgeStrength,
                )
            }
        }
        AdvancedSetupControl.HoverPreview -> SetupToggleRow(
            title = stringResource(Res.string.settings_hover_preview_enabled),
            description = stringResource(Res.string.advanced_setup_hover_detail),
            checked = values.hoverPreview,
            onCheckedChange = PosterCardStyleRepository::setHoverPreviewEnabled,
        )
        AdvancedSetupControl.HoverTrailer -> if (values.hoverPreview) {
            SetupToggleRow(
                title = stringResource(Res.string.settings_hover_preview_trailer_enabled),
                checked = values.hoverTrailer,
                onCheckedChange = PosterCardStyleRepository::setHoverPreviewTrailerEnabled,
            )
        }
        AdvancedSetupControl.HoverTrailerSound -> if (values.hoverPreview && values.hoverTrailer) {
            SetupToggleRow(
                title = stringResource(Res.string.settings_hover_preview_trailer_sound_enabled),
                checked = values.hoverTrailerSound,
                onCheckedChange = PosterCardStyleRepository::setHoverPreviewTrailerSoundEnabled,
            )
        }

        AdvancedSetupControl.HeroSection -> SetupToggleRow(
            title = stringResource(Res.string.settings_homescreen_show_hero),
            description = stringResource(Res.string.advanced_setup_hero_detail),
            checked = values.heroEnabled,
            onCheckedChange = HomeCatalogSettingsRepository::setHeroEnabled,
        )
        AdvancedSetupControl.CatalogTypeLabels -> SetupToggleRow(
            title = stringResource(Res.string.layout_catalog_type),
            description = stringResource(Res.string.layout_catalog_type_sub),
            checked = values.showCatalogType,
            onCheckedChange = HomeCatalogSettingsRepository::setShowCatalogType,
        )
        AdvancedSetupControl.ContinueWatchingVisible -> SetupToggleRow(
            title = stringResource(Res.string.settings_continue_watching_show_title),
            checked = values.continueWatchingVisible,
            onCheckedChange = ContinueWatchingPreferencesRepository::setVisible,
        )
        AdvancedSetupControl.ContinueWatchingStyle -> if (values.continueWatchingVisible) {
            SetupQuestion(title = stringResource(Res.string.advanced_setup_cw_style)) {
                NuvioSegmentedChoice(
                    segments = ContinueWatchingSectionStyle.entries.map { NuvioSegment(continueWatchingStyleLabel(it), it) },
                    selected = values.continueWatchingStyle,
                    onSelected = ContinueWatchingPreferencesRepository::setStyle,
                )
            }
        }
        AdvancedSetupControl.EpisodeThumbnails -> if (values.continueWatchingVisible) {
            SetupToggleRow(
                title = stringResource(Res.string.settings_continue_watching_use_episode_thumbnails_title),
                checked = values.useEpisodeThumbnails,
                onCheckedChange = ContinueWatchingPreferencesRepository::setUseEpisodeThumbnails,
            )
        }

        AdvancedSetupControl.DetailBackground -> SetupQuestion(
            title = stringResource(Res.string.settings_meta_background_mode),
            detail = stringResource(Res.string.settings_meta_background_mode_description),
        ) {
            NuvioSegmentedChoice(
                segments = MetaScreenBackgroundMode.entries.map { NuvioSegment(detailBackgroundLabel(it), it) },
                selected = values.detailBackground,
                onSelected = MetaScreenSettingsRepository::setBackgroundMode,
            )
        }
        AdvancedSetupControl.DetailTabLayout -> SetupToggleRow(
            title = stringResource(Res.string.settings_meta_tab_layout),
            description = stringResource(Res.string.advanced_setup_tab_layout_detail),
            checked = values.detailTabLayout,
            onCheckedChange = MetaScreenSettingsRepository::setTabLayout,
        )
        AdvancedSetupControl.OverallRatings -> SetupToggleRow(
            title = stringResource(Res.string.layout_overall_ratings),
            checked = values.showOverallRatings,
            onCheckedChange = MetaScreenSettingsRepository::setShowOverallRatings,
        )
        AdvancedSetupControl.EpisodeCardStyle -> SetupQuestion(title = stringResource(Res.string.settings_meta_episode_cards)) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.settings_meta_episode_style_horizontal), MetaEpisodeCardStyle.Horizontal),
                    NuvioSegment(stringResource(Res.string.settings_meta_episode_style_list), MetaEpisodeCardStyle.List),
                ),
                selected = values.episodeCardStyle,
                onSelected = MetaScreenSettingsRepository::setEpisodeCardStyle,
            )
        }
        AdvancedSetupControl.BlurUnwatchedEpisodes -> SetupToggleRow(
            title = stringResource(Res.string.settings_meta_blur_unwatched_episodes),
            checked = values.blurUnwatchedEpisodes,
            onCheckedChange = MetaScreenSettingsRepository::setBlurUnwatchedEpisodes,
        )
        AdvancedSetupControl.EpisodeRatings -> SetupQuestion(title = stringResource(Res.string.layout_episode_ratings)) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.layout_ratings_show), EpisodeRatingsVisibility.SHOW_ALL),
                    NuvioSegment(stringResource(Res.string.layout_ratings_hide_unwatched), EpisodeRatingsVisibility.HIDE_UNWATCHED_EPISODES),
                    NuvioSegment(stringResource(Res.string.layout_ratings_hide), EpisodeRatingsVisibility.HIDE_EPISODES),
                ),
                selected = values.episodeRatings,
                onSelected = MetaScreenSettingsRepository::setEpisodeRatingsVisibility,
                compact = true,
            )
        }
        // Mobile only (the model never lists it on desktop), and the store behind it exists only in
        // the mobile repository - so the row lives in the per-repo `AdvancedSetupRepoBindings.kt`.
        AdvancedSetupControl.RandomEpisode -> AdvancedRandomEpisodeRow()

        AdvancedSetupControl.SourceBackground -> SetupQuestion(title = stringResource(Res.string.settings_stream_background_title)) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.settings_meta_background_mode_normal), StreamBackgroundMode.Normal),
                    NuvioSegment(stringResource(Res.string.settings_meta_background_mode_cinematic), StreamBackgroundMode.Cinematic),
                ),
                selected = values.streamBackground,
                onSelected = StreamBadgeSettingsRepository::setBackgroundMode,
            )
        }
        AdvancedSetupControl.SourceSizeBadges -> SetupToggleRow(
            title = stringResource(Res.string.settings_stream_size_badges_title),
            description = stringResource(Res.string.advanced_setup_size_badges_detail),
            checked = values.streamSizeBadges,
            onCheckedChange = StreamBadgeSettingsRepository::setShowFileSizeBadges,
        )
        AdvancedSetupControl.SourceBadgePlacement -> SetupQuestion(title = stringResource(Res.string.settings_stream_badge_position_title)) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.settings_stream_badge_position_top), StreamBadgePlacement.TOP),
                    NuvioSegment(stringResource(Res.string.settings_stream_badge_position_bottom), StreamBadgePlacement.BOTTOM),
                ),
                selected = values.streamBadgePlacement,
                onSelected = StreamBadgeSettingsRepository::setBadgePlacement,
            )
        }
        AdvancedSetupControl.SourceAddonLogo -> SetupToggleRow(
            title = stringResource(Res.string.settings_stream_addon_logo_title),
            description = stringResource(Res.string.advanced_setup_addon_logo_detail),
            checked = values.streamAddonLogo,
            onCheckedChange = StreamBadgeSettingsRepository::setShowAddonLogo,
        )

        AdvancedSetupControl.SocialFeatures -> {
            SetupToggleRow(
                title = stringResource(Res.string.setup_social_toggle),
                description = stringResource(Res.string.setup_social_toggle_description),
                checked = values.socialEnabled,
                onCheckedChange = onSocialEnabledChange,
            )
            if (!values.socialEnabled) SetupParagraph(stringResource(Res.string.setup_social_off_body))
        }
        AdvancedSetupControl.ShareWatchingNow -> SetupToggleRow(
            title = stringResource(Res.string.settings_social_share_watching),
            description = stringResource(Res.string.settings_social_share_watching_description),
            checked = values.shareWatchingNow,
            onCheckedChange = { share -> if (values.socialReady) onSocialSharingChange(share, values.shareWatched) },
        )
        AdvancedSetupControl.ShareWatched -> SetupToggleRow(
            title = stringResource(Res.string.settings_social_share_recent),
            description = stringResource(Res.string.settings_social_share_recent_description),
            checked = values.shareWatched,
            onCheckedChange = { share -> if (values.socialReady) onSocialSharingChange(values.shareWatchingNow, share) },
        )
        AdvancedSetupControl.JoinPolicy -> SetupQuestion(
            title = stringResource(Res.string.settings_social_join_policy),
            detail = if (values.socialReady) null else stringResource(Res.string.advanced_setup_social_not_ready),
        ) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.settings_social_join_policy_direct), WatchJoinPolicy.direct),
                    NuvioSegment(stringResource(Res.string.settings_social_join_policy_approval), WatchJoinPolicy.approval),
                    NuvioSegment(stringResource(Res.string.settings_social_join_policy_disabled), WatchJoinPolicy.disabled),
                ),
                selected = values.joinPolicy,
                onSelected = { policy -> if (values.socialReady) onJoinPolicyChange(policy) },
                compact = true,
            )
        }

        AdvancedSetupControl.TmdbEnrichment -> SetupToggleRow(
            title = stringResource(Res.string.advanced_setup_tmdb_toggle),
            description = stringResource(Res.string.advanced_setup_tmdb_detail),
            checked = values.tmdbEnabled,
            onCheckedChange = TmdbSettingsRepository::setEnabled,
        )
        AdvancedSetupControl.TmdbLanguage -> if (values.tmdbEnabled) {
            var showDialog by remember { mutableStateOf(false) }
            SetupLanguageRow(
                title = stringResource(Res.string.settings_tmdb_preferred_language),
                value = languageName(values.tmdbLanguage),
                onClick = { showDialog = true },
            )
            if (showDialog) {
                LanguageSelectionDialog(
                    title = stringResource(Res.string.settings_tmdb_preferred_language),
                    options = AvailableLanguageOptions.map { LanguageSelectionOption(it.code, stringResource(it.labelRes)) },
                    selectedValue = values.tmdbLanguage.substringBefore('-'),
                    onSelect = { value ->
                        if (value != null) TmdbSettingsRepository.setLanguage(value)
                        showDialog = false
                    },
                    onDismiss = { showDialog = false },
                )
            }
        }
        AdvancedSetupControl.MdbListRatingsLink -> AdvancedSettingsLink(
            body = stringResource(Res.string.advanced_setup_mdblist_body),
            action = stringResource(Res.string.advanced_setup_open_in_settings),
            onClick = { onOpenSettings(SettingsPage.MdbListRatings) },
        )
        AdvancedSetupControl.TrackingLink -> AdvancedSettingsLink(
            body = stringResource(Res.string.advanced_setup_tracking_body),
            action = stringResource(Res.string.advanced_setup_open_integrations),
            onClick = { onOpenSettings(SettingsPage.TraktAuthentication) },
        )
        AdvancedSetupControl.StartupAndTray -> AdvancedSetupExtensions.startupAndTray?.controls?.invoke()
        AdvancedSetupControl.PlatformAlerts -> AdvancedSetupExtensions.alerts?.controls?.invoke()
        // The Settings row's own setter: turning it on asks the OS, and only this device's answer counts
        // since Device Setup made alerts device-owned.
        AdvancedSetupControl.EpisodeAlerts -> SetupToggleRow(
            title = stringResource(Res.string.settings_notifications_episode_release_alerts),
            description = stringResource(Res.string.settings_notifications_episode_release_alerts_description),
            checked = values.episodeAlerts,
            onCheckedChange = EpisodeReleaseNotificationsRepository::setEnabled,
        )
        AdvancedSetupControl.UiZoom -> SetupQuestion(
            title = stringResource(Res.string.settings_appearance_desktop_ui_zoom),
            detail = stringResource(Res.string.advanced_setup_ui_zoom_detail),
        ) {
            NuvioSegmentedChoice(
                segments = AdvancedUiZoomChoices.map { NuvioSegment(it.label, it) },
                // Settings offers more steps than fit here; snap to the nearest rather than light none.
                selected = AdvancedUiZoomChoices.minByOrNull { abs(it.percent - values.uiZoom.percent) },
                onSelected = ThemeSettingsRepository::setDesktopUiZoom,
                compact = true,
            )
        }
    }
}

/** The interface sizes Advanced Setup offers; Settings → Appearance has every step. */
private val AdvancedUiZoomChoices: List<DesktopUiZoom> = listOf(
    DesktopUiZoom.P75,
    DesktopUiZoom.P90,
    DesktopUiZoom.P100,
    DesktopUiZoom.P110,
    DesktopUiZoom.P125,
    DesktopUiZoom.P150,
)

/** Explanation + a way to the real Settings page. Never a connect flow of its own (plan §12). */
@Composable
private fun AdvancedSettingsLink(body: String, action: String, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SetupParagraph(body)
        OutlinedButton(onClick = onClick) {
            Text(action)
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun AdvancedSocialIdentity(signedIn: Boolean) {
    val scope = rememberCoroutineScope()
    var handle by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    if (!signedIn) {
        SetupParagraph(stringResource(Res.string.setup_social_identity_signed_out))
        return
    }
    SetupParagraph(stringResource(Res.string.setup_social_identity_body))
    SocialIdentityBody(
        handle = handle,
        onHandleChange = {
            handle = it
            message = null
        },
        message = message,
        busy = busy,
        onSave = {
            saveSocialHandle(
                scope = scope,
                profileId = ProfileRepository.state.value.activeProfile?.id?.takeIf(String::isNotBlank),
                handle = handle,
                setBusy = { busy = it },
                onFailed = { message = it },
            )
        },
        showHeading = false,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> AdvancedChipGroup(
    options: List<Pair<String, T>>,
    isSelected: (T) -> Boolean,
    onToggle: (T) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (label, value) ->
            val selected = isSelected(value)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .then(
                        if (selected) {
                            Modifier.background(tokens.colors.accent)
                        } else {
                            Modifier.border(1.dp, tokens.colors.borderSubtle, RoundedCornerShape(999.dp))
                        },
                    )
                    .selectable(selected = selected, role = Role.Checkbox) { onToggle(value) }
                    .heightIn(min = 36.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = tokens.colors.onAccent, modifier = Modifier.size(14.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) tokens.colors.onAccent else tokens.colors.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdvancedSwatches(
    colors: List<Color>,
    selected: Color,
    onSelected: (Color) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEach { color ->
            val isSelected = color == selected
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tokens.colors.overlayHover)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) tokens.colors.accent else tokens.colors.borderSubtle,
                        shape = CircleShape,
                    )
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelected(color) }
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(color),
                contentAlignment = Alignment.Center,
            ) {
                if (color.alpha == 0f) {
                    // Transparent: a diagonal-free "none" mark, so the swatch is not an empty ring.
                    Box(Modifier.size(12.dp).clip(CircleShape).border(1.5.dp, tokens.colors.textMuted, CircleShape))
                }
            }
        }
    }
}

// --- labels ------------------------------------------------------------------------------

@Composable
private fun posterWidthLabel(widthDp: Int): String = stringResource(
    when (listOf(112, 126, 140).minByOrNull { abs(it - widthDp) }) {
        112 -> Res.string.settings_poster_width_dense
        140 -> Res.string.settings_poster_width_large
        else -> Res.string.settings_poster_width_balanced
    },
)

@Composable
private fun posterRadiusLabel(radiusDp: Int): String = stringResource(
    when (listOf(0, 4, 8, 12, 16).minByOrNull { abs(it - radiusDp) }) {
        0 -> Res.string.settings_poster_radius_sharp
        4 -> Res.string.settings_poster_radius_subtle
        8 -> Res.string.settings_poster_radius_classic
        16 -> Res.string.settings_poster_radius_pill
        else -> Res.string.settings_poster_radius_rounded
    },
)

@Composable
private fun continueWatchingStyleLabel(style: ContinueWatchingSectionStyle): String = stringResource(
    when (style.name) {
        "Poster" -> Res.string.settings_continue_watching_style_poster
        "Wide" -> Res.string.settings_continue_watching_style_wide
        else -> Res.string.settings_continue_watching_style_card
    },
)

@Composable
private fun detailBackgroundLabel(mode: MetaScreenBackgroundMode): String = stringResource(
    when (mode) {
        MetaScreenBackgroundMode.Normal -> Res.string.settings_meta_background_mode_normal
        MetaScreenBackgroundMode.Cinematic -> Res.string.settings_meta_background_mode_cinematic
        MetaScreenBackgroundMode.DominantColor -> Res.string.settings_meta_background_mode_dominant
    },
)

@Composable
private fun languageName(code: String): String =
    AvailableLanguageOptions.firstOrNull { it.code.equals(code.substringBefore('-'), ignoreCase = true) }
        ?.let { stringResource(it.labelRes) }
        ?: code
