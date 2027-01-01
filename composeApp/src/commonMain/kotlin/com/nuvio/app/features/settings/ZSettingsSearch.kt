package com.nuvio.app.features.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.floatingNavigationGlowSupported
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.rememberOfferedTrackers
import com.nuvio.app.isDesktop
import com.nuvio.app.isIos
import com.nuvio.app.features.tv.TvFrameRate
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Settings search for Nuvio Z's pages.
 *
 * ⚠ **Search fails silently.** A row that moved but was never re-indexed still *finds*, and then lands
 * on the old page, where the row no longer is. So where each row lives is written down once, in
 * [zSearchHome], and `ZSettingsHubTest` fails for a row that is missing from it.
 *
 * Called once, at the end of upstream's `settingsSearchEntries`, so upstream's list stays as it is and
 * a sync only has to keep one line.
 */
@Composable
internal fun zAmendSettingsSearchEntries(
    entries: MutableList<SettingsSearchEntry>,
    liquidGlassNativeTabBarSupported: Boolean,
    runSetupAgainAvailable: Boolean,
) {
    val television = RemoteInput.isTelevision
    val offered = rememberOfferedTrackers()
    entries.removeAll { entry ->
        when (entry.key) {
            // Technical settings have pages of their own now, so nothing is left to show or hide.
            "show-advanced-settings" -> true
            "run-setup-again" -> !runSetupAgainAvailable
            "trakt-authentication" -> TrackingProviderId.TRAKT !in offered
            "simkl-authentication" -> TrackingProviderId.SIMKL !in offered
            "mdblist-authentication" -> TrackingProviderId.MDBLIST !in offered
            in zNotOnTelevision -> television
            else -> offered.isEmpty() && entry.target == SettingsSearchTarget.Page(SettingsPage.TraktAuthentication)
        }
    }

    val titles = SettingsPage.entries.associateWith { zPageTitle(it) }
    val again = stringResource(Res.string.zset_again)
    entries.updateEach { entry ->
        val home = zSearchHome(entry.key) ?: (entry.target as? SettingsSearchTarget.Page)?.page
        when {
            entry.key == "run-setup-again" -> entry.copy(title = again, page = again, section = "", category = "")
            home == null -> entry
            // The page itself: found, and shown, by the name it has on the first page.
            entry.key in zPageKeys -> entry.copy(
                title = titles.getValue(home),
                page = titles.getValue(home),
                section = "",
                category = "",
                target = SettingsSearchTarget.Page(home),
            )
            else -> entry.copy(
                page = titles.getValue(home),
                section = "",
                category = "",
                // An action, such as checking for updates, is done from the result itself.
                target = if (entry.target is SettingsSearchTarget.Page || entry.target == SettingsSearchTarget.Downloads) {
                    SettingsSearchTarget.Page(home)
                } else {
                    entry.target
                },
            )
        }
    }

    fun add(key: String, title: String, page: SettingsPage?, description: String = "", target: SettingsSearchTarget? = null) {
        entries += SettingsSearchEntry(
            key = key,
            title = title,
            description = description,
            page = page?.let(titles::getValue) ?: title,
            section = "",
            category = "",
            icon = if (key == "report-problem") Icons.Rounded.BugReport else Icons.Rounded.Tune,
            target = target ?: SettingsSearchTarget.Page(checkNotNull(page)),
        )
    }

    val player = PlayerSettingsRepository.uiState.value
    val pages = listOf(
        SettingsPage.Language,
        SettingsPage.SkippingAndControls,
        SettingsPage.ThisDevice,
        SettingsPage.About,
        SettingsPage.HomeRows,
        SettingsPage.PageParts,
    ) + zAdvancedPages(player, television).map { it.first }
    pages.forEach { add("page-${it.name}", titles.getValue(it), it) }

    add(
        key = "report-problem",
        title = stringResource(Res.string.report_title),
        page = null,
        description = stringResource(Res.string.report_settings_description),
        target = SettingsSearchTarget.ReportProblem,
    )

    /** Rows upstream's list never had. */
    @Composable
    fun row(key: String, title: StringResource, page: SettingsPage) = add(key, stringResource(title), page)
    row("subtitle-size", Res.string.settings_playback_subtitle_size, SettingsPage.Subtitles)
    row("subtitle-colour", Res.string.settings_playback_subtitle_text_color, SettingsPage.Subtitles)
    row("subtitle-auto-sync", Res.string.settings_playback_subtitle_auto_sync, SettingsPage.Subtitles)
    row("auto-skip", Res.string.settings_playback_auto_skip_segments, SettingsPage.SkippingAndControls)
    row("pause-overlay", Res.string.settings_playback_pause_overlay, SettingsPage.SkippingAndControls)
    row("content-warnings", Res.string.settings_playback_parental_guide, SettingsPage.SkippingAndControls)
    row("stall-switch", Res.string.settings_playback_stall_switch, SettingsPage.ChoosingFiles)
    row("preload-next", Res.string.settings_playback_preload_next_episode, SettingsPage.ChoosingFiles)
    if (AppFeaturePolicy.downloadsEnabled) row("download-sources", Res.string.downloads_allowed_sources, SettingsPage.ChoosingFiles)
    if (television && TvFrameRate.available) row("tv-frame-rate", Res.string.ztv_frame_rate, SettingsPage.ThisDevice)
    if (!television && !isDesktop) {
        row("legacy-layout", Res.string.settings_playback_legacy_layout, SettingsPage.SkippingAndControls)
        row("shake-to-report", Res.string.report_shake_setting, SettingsPage.ThisDevice)
    }

    if (television || !zNavigationPageAvailable()) return
    add("navigation", titles.getValue(SettingsPage.Navigation), SettingsPage.Navigation)
    when {
        isIos -> if (liquidGlassNativeTabBarSupported) {
            row("liquid-glass", Res.string.settings_appearance_liquid_glass, SettingsPage.Navigation)
        }
        isDesktop -> {
            row("desktop-navigation", Res.string.settings_appearance_desktop_navigation, SettingsPage.Navigation)
            row("nav-bar-style", Res.string.settings_appearance_top_bar_style, SettingsPage.Navigation)
        }
        else -> {
            row("nav-bar-style", Res.string.settings_appearance_nav_bar_style, SettingsPage.Navigation)
            if (floatingNavigationGlowSupported) row("nav-bar-glow", Res.string.settings_nav_bar_glow, SettingsPage.Navigation)
        }
    }
}

/** Entries that are a page, rather than a row on one. */
private val zPageKeys = setOf(
    "account", "tracking", "layout", "advanced", "social", "content-discovery", "downloads", "playback",
    "streams", "integrations", "notifications", "continue-watching", "poster-card-style", "home-layout", "detail-page",
)

/** What a TV has no use for: see the page that would show it. */
private val zNotOnTelevision = setOf(
    "notifications", "episode-release-alerts", "hover-preview", "stream-background", "downloads-mobile-data",
    "playback-touch-gestures", "playback-hold-to-speed", "playback-hold-speed", "playback-remember-brightness",
    "home-hero", "home-hero-sources", "continue-watching-blur-next-up", "continue-watching-resume-prompt",
)

/** The page a row is on. Null for one that stayed on the page upstream's entry names. */
internal fun zSearchHome(key: String): SettingsPage? = when (key) {
    "playback-playback-mode", "playback-playback-prefer-embedded-subtitles", "playback-playback-codec-preference",
    "playback-playback-dynamic-range", "playback-playback-quality-ceiling", "playback-audio-preference",
    "playback-playback-audio-preference",
    -> SettingsPage.Playback
    "playback-playback-language-strictness", "playback-preferred-audio", "playback-secondary-audio",
    "playback-preferred-subtitles", "playback-secondary-subtitles", "app-language",
    -> SettingsPage.Language
    "playback-playback-torrent-autopick", "playback-stream-mode", "playback-regex-pattern", "playback-stream-timeout",
    "playback-source-scope", "playback-allowed-addons", "playback-allowed-plugins", "playback-prefer-binge",
    -> SettingsPage.ChoosingFiles
    "playback-loading-overlay", "playback-remember-brightness", "playback-chapters", "playback-hold-to-speed",
    "playback-touch-gestures", "playback-hold-speed", "playback-night-mode", "playback-skip-intro",
    "playback-auto-play-next", "playback-still-watching", "playback-threshold-mode", "playback-threshold-percent",
    "playback-threshold-minutes",
    -> SettingsPage.SkippingAndControls
    "playback-external-player", "playback-external-player-app", "playback-decoder-priority", "playback-dv7-hevc",
    "playback-tunneled-playback", "desktop-opengl-renderer",
    -> SettingsPage.PlayerEngine
    "playback-audio-sync", "playback-subtitle-sync-wait", "playback-subtitle-font", "playback-subtitle-shadow",
    "playback-subtitle-background-opacity",
    -> SettingsPage.Subtitles
    "playback-subtitle-strip-sdh", "playback-libass", "playback-libass-render", "playback-libass-scale",
    -> SettingsPage.SubtitleLoading
    "playback-remember-audio-delay", "playback-downmix" -> SettingsPage.SoundOutput
    "playback-exo-native-memory", "playback-custom-buffers", "playback-vod-cache" -> SettingsPage.Buffering
    "playback-anime-skip", "playback-anime-skip-client", "playback-intro-submit", "playback-introdb-key",
    -> SettingsPage.SkipTimes
    "remember-last-profile", "switch-profile" -> SettingsPage.Account
    "sentry-crash-reports", "clear-cw-cache" -> SettingsPage.CrashReports
    "stream-badge-urls", "poster-card-depth-sheen" -> SettingsPage.PostersAndBadges
    "recent-searches" -> SettingsPage.ThisDevice
    "check-updates" -> SettingsPage.About
    "collections",
    "continue-watching-show-continue-watching", "continue-watching-episode-thumbnails", "continue-watching-blur-next-up",
    -> SettingsPage.Homescreen
    "home-hero-sources", "home-catalogs" -> SettingsPage.HomeRows
    "meta-overview", "meta-actions", "meta-details", "meta-trailers", "meta-cast", "meta-episodes", "meta-production",
    "meta-more-like-this", "meta-collection", "meta-comments",
    -> SettingsPage.PageParts
    else -> when {
        key.startsWith("downloads") -> SettingsPage.Downloads
        else -> null
    }
}

/**
 * In-place map. Not `MutableList.replaceAll`: that is a JVM API, and on Kotlin/Native it needs an
 * `ExperimentalNativeApi` opt-in - which is what failed the first iOS build of this file.
 */
private inline fun MutableList<SettingsSearchEntry>.updateEach(transform: (SettingsSearchEntry) -> SettingsSearchEntry) {
    for (index in indices) this[index] = transform(this[index])
}
