package com.nuvio.app.features.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource

internal enum class SettingsCategory(
    val labelRes: StringResource,
    val icon: ImageVector,
) {
    Account(Res.string.settings_account, Icons.Rounded.AccountCircle),
    General(Res.string.compose_settings_category_general, Icons.Rounded.Settings),
    About(Res.string.compose_settings_category_about, Icons.Rounded.Info),
    Advanced(Res.string.compose_settings_page_advanced, Icons.Rounded.Tune),
}

internal enum class SettingsPage(
    val titleRes: StringResource,
    val category: SettingsCategory,
    val parentPage: SettingsPage?,
) {
    Root(
        titleRes = Res.string.compose_settings_page_root,
        category = SettingsCategory.General,
        parentPage = null,
    ),
    Account(
        titleRes = Res.string.zset_account,
        category = SettingsCategory.Account,
        parentPage = Root,
    ),
    SupportersContributors(
        titleRes = Res.string.compose_settings_page_supporters_contributors,
        category = SettingsCategory.About,
        parentPage = Root,
    ),
    LicensesAttributions(
        titleRes = Res.string.compose_settings_page_licenses_attributions,
        category = SettingsCategory.About,
        parentPage = Root,
    ),
    Playback(
        titleRes = Res.string.zsetup_done_playback_mode,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    // The master control for the whole social layer, and the only route back into it once the
    // layer is off - the Social tab and every other social surface are gone by then.
    Social(
        titleRes = Res.string.settings_social_title,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    // Never rename an existing constant in this enum - saved navigation state and the "Debrid"
    // literal in `App.kt` are matched by name.
    Subtitles(
        titleRes = Res.string.compose_settings_page_subtitles,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    Appearance(
        titleRes = Res.string.zset_colour,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    HoverPreview(
        titleRes = Res.string.compose_settings_page_hover_preview,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    Streams(
        titleRes = Res.string.zset_source_list,
        category = SettingsCategory.General,
        parentPage = Playback,
    ),
    Advanced(
        titleRes = Res.string.zset_advanced,
        category = SettingsCategory.Advanced,
        parentPage = Root,
    ),
    Notifications(
        titleRes = Res.string.compose_settings_page_notifications,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    ContinueWatching(
        titleRes = Res.string.zset_cw_rules,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    PosterCustomization(
        titleRes = Res.string.zset_posters,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    ContentDiscovery(
        titleRes = Res.string.zset_sources,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    Addons(
        titleRes = Res.string.compose_settings_page_addons,
        category = SettingsCategory.General,
        parentPage = ContentDiscovery,
    ),
    Plugins(
        titleRes = Res.string.compose_settings_page_plugins,
        category = SettingsCategory.General,
        parentPage = ContentDiscovery,
    ),
    MediaServers(
        titleRes = Res.string.compose_settings_page_media_servers,
        category = SettingsCategory.General,
        parentPage = ContentDiscovery,
    ),
    MediaServer(
        titleRes = Res.string.compose_settings_page_media_server,
        category = SettingsCategory.General,
        parentPage = MediaServers,
    ),
    Homescreen(
        titleRes = Res.string.zset_home,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    MetaScreen(
        titleRes = Res.string.zset_film_pages,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    Integrations(
        titleRes = Res.string.zset_services,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    TmdbEnrichment(
        titleRes = Res.string.compose_settings_page_tmdb_enrichment,
        category = SettingsCategory.General,
        parentPage = Integrations,
    ),
    MdbListRatings(
        titleRes = Res.string.compose_settings_page_mdblist_ratings,
        category = SettingsCategory.General,
        parentPage = Integrations,
    ),
    Debrid(
        titleRes = Res.string.compose_settings_page_debrid,
        category = SettingsCategory.General,
        parentPage = Integrations,
    ),
    TraktAuthentication(
        // Keep the enum name for saved navigation-state compatibility.
        titleRes = Res.string.compose_settings_page_tracking,
        // Nuvio Z: Trakt & Simkl moved from Account to Integrations (setup + settings pass).
        category = SettingsCategory.General,
        parentPage = Integrations,
    ),
    // Nuvio Z pages, appended - never rename or reorder the constants above (saved state and
    // `SettingsPageRoute` match them by name). See `ZSettingsRoot.kt`.
    Navigation(
        titleRes = Res.string.zset_menu,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    About(
        titleRes = Res.string.zset_about,
        category = SettingsCategory.About,
        parentPage = Root,
    ),
    // Settings -> Downloads as an ordinary page (2026-10-16); it used to be a route of its own.
    Downloads(
        titleRes = Res.string.setup_done_downloads,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    // iPhone builds that sign themselves only (see `isEnabledByPolicy`): KeepNuvioWorkingScreen.kt.
    KeepNuvioWorking(
        titleRes = Res.string.selfsign_title,
        category = SettingsCategory.About,
        parentPage = Root,
    ),
    // The pages of the Settings approved on 2027-01-01 (`ZSettingsPages.kt`, `ZSettingsAdvanced.kt`).
    Language(
        titleRes = Res.string.zsetup_done_language,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    SkippingAndControls(
        titleRes = Res.string.zset_skipping,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    ThisDevice(
        titleRes = Res.string.zset_this_phone,
        category = SettingsCategory.General,
        parentPage = Root,
    ),
    HomeRows(
        titleRes = Res.string.zset_rows,
        category = SettingsCategory.General,
        parentPage = Homescreen,
    ),
    PageParts(
        titleRes = Res.string.zset_parts,
        category = SettingsCategory.General,
        parentPage = MetaScreen,
    ),
    ChoosingFiles(
        titleRes = Res.string.zset_choosing,
        category = SettingsCategory.Advanced,
        parentPage = Advanced,
    ),
    PlayerEngine(
        titleRes = Res.string.zset_engine,
        category = SettingsCategory.Advanced,
        parentPage = Advanced,
    ),
    Buffering(
        titleRes = Res.string.zset_buffering,
        category = SettingsCategory.Advanced,
        parentPage = Advanced,
    ),
    SoundOutput(
        titleRes = Res.string.zset_sound,
        category = SettingsCategory.Advanced,
        parentPage = Advanced,
    ),
    SubtitleLoading(
        titleRes = Res.string.zset_subtitle_loading,
        category = SettingsCategory.Advanced,
        parentPage = Advanced,
    ),
    SkipTimes(
        titleRes = Res.string.zset_skip_times,
        category = SettingsCategory.Advanced,
        parentPage = Advanced,
    ),
    TmdbAndRatings(
        titleRes = Res.string.zset_tmdb,
        category = SettingsCategory.Advanced,
        parentPage = Advanced,
    ),
    PostersAndBadges(
        titleRes = Res.string.zset_badges,
        category = SettingsCategory.Advanced,
        parentPage = Advanced,
    ),
    MoreConnections(
        titleRes = Res.string.zset_connections,
        category = SettingsCategory.Advanced,
        parentPage = Advanced,
    ),
    CrashReports(
        titleRes = Res.string.zset_crash,
        category = SettingsCategory.Advanced,
        parentPage = Advanced,
    ),
}

internal val SettingsPage.opensInlineOnTablet: Boolean
    get() = parentPage != null

/**
 * Where Back goes when the page was not opened from another one. An enum constant cannot name a
 * later one as its parent, so those are here.
 */
internal fun SettingsPage.previousPage(): SettingsPage? = when (this) {
    SettingsPage.ContinueWatching -> SettingsPage.Homescreen
    SettingsPage.HoverPreview -> SettingsPage.ThisDevice
    SettingsPage.MediaServers -> SettingsPage.Integrations
    SettingsPage.TmdbEnrichment -> SettingsPage.TmdbAndRatings
    SettingsPage.Debrid, SettingsPage.Plugins -> SettingsPage.MoreConnections
    else -> parentPage
}
